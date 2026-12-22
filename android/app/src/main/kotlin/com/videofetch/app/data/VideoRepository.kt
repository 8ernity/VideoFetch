package com.videofetch.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class VideoRepository(private val context: Context) {

    private val activeDirectFlags = ConcurrentHashMap<String, Boolean>()
    private val browserUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun fetchInfo(url: String): VideoInfo = withContext(Dispatchers.IO) {
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-check-certificates")
            addOption("--geo-bypass")
            addOption("--socket-timeout", "30")
            addOption("--retries", "3")
        }

        val info = try {
            YoutubeDL.getInstance().getInfo(request)
        } catch (err: Exception) {
            // Fallback to VideoFetch's custom Astro/KVS/HTML extractor if yt-dlp doesn't support the site
            when (val fallback = CustomExtractor.extract(url)) {
                is CustomExtractor.Outcome.Success -> return@withContext fallback.info
                is CustomExtractor.Outcome.Failure -> throw IllegalStateException(
                    "Fallback failed: ${fallback.reason}"
                )
            }
        }

        val rawFormats = info.formats.orEmpty()
        val options = mutableListOf<VideoFormatOption>()

        // Curated resolution tiers matching the VideoFetch web app (4K -> 360p)
        val tiers = listOf(2160 to "4K", 1440 to "1440p", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p")
        val availableHeights = rawFormats.mapNotNull { it.height.takeIf { h -> h > 0 } }
        val maxHeight = availableHeights.maxOrNull() ?: 0

        // Formats that carry both video and audio (single stream, best for preview).
        val progressive = rawFormats.filter {
            hasVideo(it) && hasAudio(it) && !it.url.isNullOrBlank()
        }
        // Video-only streams (YouTube DASH/HLS); preview needs a separate audio stream.
        val videoOnly = rawFormats.filter {
            hasVideo(it) && !hasAudio(it) && !it.url.isNullOrBlank()
        }
        val audioOnly = rawFormats.filter {
            !hasVideo(it) && hasAudio(it) && !it.url.isNullOrBlank()
        }

        for ((targetH, label) in tiers) {
            if (maxHeight > 0 && targetH > maxHeight + 40) continue
            val match = rawFormats
                .filter { it.height in (targetH - 40)..(targetH + 40) && hasVideo(it) }
                .maxByOrNull { it.fileSize }
                ?: if (maxHeight == 0 && targetH == 720) rawFormats.firstOrNull() else null

            if (match != null || targetH == 720 && options.isEmpty()) {
                val previewVideo = pickPreviewVideo(progressive, targetH)
                    ?: pickPreviewVideo(videoOnly, targetH)
                val previewAudio = if (previewVideo != null && hasAudio(previewVideo)) {
                    null
                } else {
                    pickPreviewAudio(audioOnly)
                }

                options += VideoFormatOption(
                    id = "bestvideo[height<=${targetH}]+bestaudio/best[height<=${targetH}]/best",
                    label = label,
                    subLabel = "MP4 · ${targetH}p",
                    ext = "mp4",
                    type = "video",
                    height = targetH,
                    fileSizeBytes = match?.fileSize ?: 0L,
                    streamUrl = previewVideo?.url ?: match?.url,
                    previewAudioUrl = previewAudio?.url
                )
            }
        }

        if (options.isEmpty()) {
            val fallbackVideo = pickPreviewVideo(progressive + videoOnly, maxHeight)
                ?: rawFormats.firstOrNull { !it.url.isNullOrBlank() }
            options += VideoFormatOption(
                id = "best",
                label = "Best",
                subLabel = "MP4 · Auto",
                ext = "mp4",
                type = "video",
                height = maxHeight,
                streamUrl = fallbackVideo?.url,
                previewAudioUrl = if (fallbackVideo != null && hasAudio(fallbackVideo)) null else pickPreviewAudio(audioOnly)?.url
            )
        }

        // MP3 audio extraction option (via bundled FFmpeg)
        val bestAudio = pickPreviewAudio(audioOnly) ?: audioOnly.maxByOrNull { it.abr }
        options += VideoFormatOption(
            id = "bestaudio/best",
            label = "MP3",
            subLabel = "Audio · 320k",
            ext = "mp3",
            type = "audio",
            fileSizeBytes = bestAudio?.fileSize ?: 0L,
            streamUrl = bestAudio?.url
        )

        VideoInfo(
            url = url,
            id = info.id ?: UUID.randomUUID().toString(),
            title = info.title ?: "Untitled Video",
            uploader = info.uploader ?: info.extractor ?: "Unknown",
            durationSeconds = info.duration.toLong().coerceAtLeast(0L),
            viewCount = info.viewCount?.toString()?.toLongOrNull() ?: 0L,
            thumbnailUrl = info.thumbnail,
            extractor = info.extractor ?: "generic",
            formats = options
        )
    }

    private fun hasVideo(f: com.yausername.youtubedl_android.mapper.VideoFormat): Boolean =
        !f.vcodec.isNullOrBlank() && f.vcodec != "none"

    private fun hasAudio(f: com.yausername.youtubedl_android.mapper.VideoFormat): Boolean =
        !f.acodec.isNullOrBlank() && f.acodec != "none"

    /** HLS playlists (YouTube's manifest.googlevideo.com URLs) need the HLS player path. */
    private fun isHlsFormat(f: com.yausername.youtubedl_android.mapper.VideoFormat): Boolean {
        val url = f.url ?: return false
        return url.contains(".m3u8", ignoreCase = true) ||
            url.contains("manifest.googlevideo.com", ignoreCase = true) ||
            url.contains("hls_playlist", ignoreCase = true)
    }

    /** Prefer plain HTTPS streams over HLS for preview; HLS is only used when nothing else exists. */
    private fun pickPreviewVideo(
        candidates: List<com.yausername.youtubedl_android.mapper.VideoFormat>,
        targetHeight: Int
    ): com.yausername.youtubedl_android.mapper.VideoFormat? {
        if (candidates.isEmpty()) return null
        val direct = candidates.filterNot { isHlsFormat(it) }
        val pool = direct.ifEmpty { candidates }
        // Prefer H.264 (avc1): it plays on almost every Android device, while AV1/VP9 may
        // play audio only (or fail) on devices without a decoder for them.
        val avc = pool.filter { it.vcodec?.startsWith("avc", ignoreCase = true) == true }
        val preferred = avc.ifEmpty { pool }
        return preferred.minByOrNull { kotlin.math.abs(it.height - targetHeight) }
    }

    private fun pickPreviewAudio(
        candidates: List<com.yausername.youtubedl_android.mapper.VideoFormat>
    ): com.yausername.youtubedl_android.mapper.VideoFormat? {
        if (candidates.isEmpty()) return null
        val direct = candidates.filterNot { isHlsFormat(it) }
        val pool = direct.ifEmpty { candidates }
        return pool.maxByOrNull { it.abr }
    }

    suspend fun download(
        info: VideoInfo,
        format: VideoFormatOption,
        trimStartSeconds: Long?,
        trimEndSeconds: Long?,
        processId: String,
        onProgress: (progress: Float, etaSeconds: Long, line: String) -> Unit
    ): HistoryEntry = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "vf_downloads/$processId").apply {
            deleteRecursively()
            mkdirs()
        }

        val safeTitle = info.title
            .replace(Regex("""[\\/:*?"<>|]+"""), "_")
            .trim()
            .take(80)
            .ifBlank { "videofetch_${System.currentTimeMillis()}" }

        val outputTemplate = File(tempDir, "$safeTitle.%(ext)s").absolutePath

        val isDirectUrl = format.id.startsWith("http://") || format.id.startsWith("https://")
        val isTrimming = trimStartSeconds != null && trimEndSeconds != null && trimEndSeconds > trimStartSeconds
        val refererHeader = runCatching {
            val u = URI(info.url)
            "${u.scheme}://${u.host}/"
        }.getOrDefault(info.url)

        val resolvedUrl = if (isDirectUrl) resolveRedirects(format.id, refererHeader) else info.url

        try {
            // Use the same proven yt-dlp path for full, trimmed, and MP3 downloads
            // (with direct HTTP fallback only if yt-dlp fails on a non-trimmed direct MP4).
            val targetUrl = if (isDirectUrl) resolvedUrl else info.url
            // Use a clean ASCII filename in tempDir to avoid FFmpeg "Error opening output file file:/..." issues;
            // the real sanitized video title is applied when saving to MediaStore.
            val tempOutName = if (format.isAudio) "output.mp3" else "output.mp4"
            val ytdlpOut = if (isDirectUrl) tempOutName else "output.%(ext)s"

            val request = YoutubeDLRequest(targetUrl).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                addOption("--geo-bypass")
                addOption("--socket-timeout", "30")
                addOption("--retries", "3")
                addOption("--no-part")
                addOption("--force-overwrites")
                addOption("-P", tempDir.absolutePath)
                if (isDirectUrl) {
                    // Direct fallback URLs often use .php redirect scripts; output is always saved as .mp4/.mp3
                    addOption("--compat-options", "allow-unsafe-ext")
                    addOption("--add-header", "Referer:$refererHeader")
                    addOption("--add-header", "User-Agent:$browserUserAgent")
                } else {
                    addOption("-f", format.id)
                }
                addOption("-o", ytdlpOut)

                if (format.isAudio) {
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                    addOption("--audio-quality", "0")
                } else {
                    addOption("--merge-output-format", "mp4")
                }

                if (isTrimming) {
                    val section = "*${formatSectionTime(trimStartSeconds!!)}-${formatSectionTime(trimEndSeconds!!)}"
                    addOption("--download-sections", section)
                    addOption("--downloader-args", "ffmpeg_o:-f ${if (format.isAudio) "mp3" else "mp4"}")
                }
            }

            try {
                YoutubeDL.getInstance().execute(request, processId) { progress, eta, line ->
                    onProgress(progress.coerceIn(0f, 100f), eta, line)
                }
            } catch (ytErr: Exception) {
                val canFallbackHttp = isDirectUrl && !format.isAudio && !isTrimming &&
                    !resolvedUrl.contains(".m3u8", ignoreCase = true)
                if (!canFallbackHttp) throw ytErr
                val destFile = File(tempDir, "output.mp4")
                downloadDirectHttp(
                    urlStr = resolvedUrl,
                    referer = refererHeader,
                    destFile = destFile,
                    processId = processId,
                    onProgress = onProgress
                )
            }

            val outputFile = tempDir.listFiles()
                ?.filter { it.isFile && it.length() > 0 }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("Download completed but no output file was created.")

            val mimeType = if (format.isAudio) "audio/mpeg" else "video/mp4"
            val ext = if (format.isAudio) "mp3" else outputFile.extension.ifBlank { "mp4" }
            val finalName = "$safeTitle.$ext"

            val savedUri = saveToMediaStore(outputFile, finalName, mimeType, format.isAudio)

            HistoryEntry(
                id = UUID.randomUUID().toString(),
                title = info.title,
                url = info.url,
                thumbnailUrl = info.thumbnailUrl,
                formatLabel = format.label,
                ext = ext,
                savedUri = savedUri.toString(),
                fileSizeBytes = outputFile.length(),
                timestampMillis = System.currentTimeMillis(),
                trimmed = isTrimming
            )
        } finally {
            activeDirectFlags.remove(processId)
            tempDir.deleteRecursively()
        }
    }

    fun cancelDownload(processId: String) {
        activeDirectFlags[processId] = true
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    private fun resolveRedirects(startUrl: String, referer: String, maxHops: Int = 8): String {
        var current = startUrl
        repeat(maxHops) {
            val next = runCatching {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("User-Agent", browserUserAgent)
                    setRequestProperty("Referer", referer)
                    setRequestProperty("Range", "bytes=0-0")
                }
                val code = conn.responseCode
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (code in 300..399 && !loc.isNullOrBlank()) {
                    URL(URL(current), loc).toString()
                } else {
                    null
                }
            }.getOrNull() ?: return current
            current = next
        }
        return current
    }

    private fun downloadDirectHttp(
        urlStr: String,
        referer: String,
        destFile: File,
        processId: String,
        onProgress: (progress: Float, etaSeconds: Long, line: String) -> Unit
    ) {
        var currentUrl = urlStr
        var conn: HttpURLConnection? = null
        try {
            var hops = 0
            while (hops < 8) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    setRequestProperty("User-Agent", browserUserAgent)
                    setRequestProperty("Referer", referer)
                    setRequestProperty("Accept", "*/*")
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    hops++
                    continue
                }
                if (code >= 400) {
                    c.disconnect()
                    throw IllegalStateException("Server returned HTTP $code for video file.")
                }
                conn = c
                break
            }

            val active = conn ?: throw IllegalStateException("Too many redirects while downloading.")
            val total = active.contentLengthLong
            var downloaded = 0L
            val startedAt = System.currentTimeMillis()
            var lastNotify = 0L
            val buffer = ByteArray(64 * 1024)

            active.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    while (true) {
                        if (activeDirectFlags[processId] == true) {
                            throw IllegalStateException("Download cancelled.")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        if (now - lastNotify >= 250L) {
                            lastNotify = now
                            val pct = if (total > 0L) (downloaded * 100f / total).coerceIn(0f, 100f) else 0f
                            val elapsedSec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                            val speed = downloaded / elapsedSec
                            val eta = if (total > 0L && speed > 0) ((total - downloaded) / speed).toLong() else -1L
                            onProgress(pct, eta, "")
                        }
                    }
                }
            }
            onProgress(100f, 0L, "Done")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun updateYtDlp(): String = withContext(Dispatchers.IO) {
        val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel._STABLE)
        status?.name ?: "ALREADY_UP_TO_DATE"
    }

    private fun saveToMediaStore(file: File, displayName: String, mimeType: String, isAudio: Boolean): Uri {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isAudio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPath = if (isAudio) {
                "${Environment.DIRECTORY_MUSIC}/VideoFetch"
            } else {
                "${Environment.DIRECTORY_MOVIES}/VideoFetch"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } else {
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            )
            val targetDir = File(baseDir, "VideoFetch").apply { mkdirs() }
            val dest = File(targetDir, displayName)
            file.copyTo(dest, overwrite = true)
            return Uri.fromFile(dest)
        }
    }

    private fun formatSectionTime(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }
}
