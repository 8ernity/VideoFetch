package com.videofetch.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID
import kotlin.math.abs

/**
 * Fallback HTML extractor invoked when yt-dlp reports "Unsupported URL".
 * Ported from server/src/services/ytdlp.js:
 * - Full desktop Chrome navigation headers + cookie forwarding across redirects
 * - Astro island props (`<astro-island props="...">` sources array)
 * - KVS (Kernel Video Sharing) `license_code` / `function/0/` URL deobfuscation
 * - JSON-LD VideoObject `contentUrl`
 * - Generic HTML5 `og:video`, `<source>`, `<video>`, and direct `.mp4` / `.m3u8` links
 */
object CustomExtractor {

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    sealed class Outcome {
        data class Success(val info: VideoInfo) : Outcome()
        data class Failure(val reason: String) : Outcome()
    }

    suspend fun extract(pageUrl: String): Outcome = withContext(Dispatchers.IO) {
        val fetch = fetchHtml(pageUrl)
        val html = fetch.html
        if (html == null) {
            return@withContext Outcome.Failure(fetch.error ?: "Failed to load page.")
        }
        val finalUrl = fetch.finalUrl
        val host = runCatching { URI(finalUrl).host.orEmpty() }.getOrDefault("")

        val title = extractMeta(html, "og:title")
            ?: Regex(""""video_title"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.get(1)
            ?: Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)?.trim()?.replace(Regex("""\s+"""), " ")
            ?: "Video from $host"

        val thumbnail = extractMeta(html, "og:image")
            ?: Regex(""""display_url"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.get(1)
            ?: Regex(""""thumbnail_src"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.get(1)
            ?: Regex("""preview_url\s*:\s*['"]([^'"]+)['"]""").find(html)?.groupValues?.get(1)

        val durationSeconds = extractDuration(html)
        val licenseCode = Regex("""license_code\s*[:=]\s*['"]([^'"]+)['"]""").find(html)?.groupValues?.get(1)
            ?: Regex("""["']license_code["']\s*:\s*["']([^"']+)["']""").find(html)?.groupValues?.get(1)

        val found = linkedMapOf<String, VideoFormatOption>()

        fun addCandidate(rawUrl: String?, labelHint: String? = null) {
            if (rawUrl.isNullOrBlank()) return
            var link = decodeHtmlEntities(rawUrl)
                .replace("\\/", "/")
                .replace("\\", "")
                .trim()
            if (link.startsWith("function/0/")) {
                link = if (!licenseCode.isNullOrBlank()) {
                    kvsGetRealUrl(link, licenseCode)
                } else {
                    link.removePrefix("function/0/")
                }
            } else {
                link = link.replace(Regex("""^function/\d+/(https?://)""", RegexOption.IGNORE_CASE), "$1")
            }
            if (link.startsWith("//")) link = "https:$link"
            if (!link.startsWith("http://") && !link.startsWith("https://")) return
            if (link.contains("upgrade=true") || link.contains("_preview.mp4")) return
            if (link.lowercase().endsWith(".jpg") || link.lowercase().endsWith(".webp")) return
            if (found.containsKey(link)) return

            var resLabel = labelHint?.trim().orEmpty()
            val fnameRes = Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(link)?.groupValues?.get(1)
            if (fnameRes != null && (resLabel.isBlank() || resLabel == "SD" || resLabel == "HD")) {
                resLabel = "${fnameRes}p"
            }
            if (resLabel.isBlank()) resLabel = guessQualityLabel(link)
            val height = Regex("""(\d{3,4})""").find(resLabel)?.groupValues?.get(1)?.toIntOrNull()
                ?: if (resLabel.equals("4K", true)) 2160
                else if (resLabel.equals("2K", true)) 1440
                else 720

            found[link] = VideoFormatOption(
                id = link,
                label = resLabel,
                subLabel = if (link.contains(".m3u8")) "HLS · Stream" else "MP4 · Direct",
                ext = "mp4",
                type = "video",
                height = height,
                streamUrl = link
            )
        }

        // 1. Astro island props (mirrors extractAstroProps in server/src/services/ytdlp.js)
        extractAstroSources(html).forEach { (src, label) -> addCandidate(src, label) }

        // 2. Classic KVS player config keys
        val kvsKeys = listOf(
            "video_url" to "360p",
            "video_alt_url" to "SD",
            "video_alt_url2" to "720p",
            "video_alt_url3" to "1080p",
            "video_alt_url4" to "2K",
            "video_alt_url5" to "4K"
        )
        for ((key, label) in kvsKeys) {
            val match = Regex("""${Regex.escape(key)}\s*[:=]\s*['"]([^'"]+)['"]""").find(html)
            if (match != null) addCandidate(match.groupValues[1], label)
        }

        // 3. JSON-LD VideoObject contentUrl
        if (found.isEmpty()) {
            val ldRegex = Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            for (m in ldRegex.findAll(html)) {
                val raw = m.groupValues[1].trim()
                runCatching {
                    val items = if (raw.startsWith("[")) JSONArray(raw) else JSONArray().put(JSONObject(raw))
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        if (obj.optString("@type").equals("VideoObject", ignoreCase = true)) {
                            addCandidate(obj.optString("contentUrl"), "HD")
                        }
                    }
                }
            }
        }

        // 4. og:video / <source src="..."> / <video src="...">
        if (found.isEmpty()) {
            val genericPatterns = listOf(
                Regex("""<meta[^>]+property=["']og:video(?::url|:secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<source[^>]+src=["'](https?://[^"']+\.(?:mp4|m3u8)[^"']*)["']""", RegexOption.IGNORE_CASE),
                Regex("""<video[^>]+src=["'](https?://[^"']+\.(?:mp4|m3u8)[^"']*)["']""", RegexOption.IGNORE_CASE)
            )
            for (p in genericPatterns) {
                for (m in p.findAll(html)) addCandidate(m.groupValues[1])
            }
        }

        // 5. Fallback scan for direct .mp4 URLs anywhere in HTML/JS
        if (found.isEmpty()) {
            val mp4Regex = Regex("""https?://[^\s"'<>]+?\.mp4(?:(?!&quot;|&#0*34;|&#0*39;|&#x27;)[^\s"'<>\]\}])*""", RegexOption.IGNORE_CASE)
            for (m in mp4Regex.findAll(html)) addCandidate(m.value)
        }

        if (found.isEmpty()) {
            val hint = when {
                html.contains("cf-browser-verification", ignoreCase = true) ||
                    html.contains("Just a moment...", ignoreCase = true) ->
                    "Blocked by Cloudflare check (HTTP ${fetch.statusCode})."
                else ->
                    "No playable video link found (HTTP ${fetch.statusCode}, ${html.length} bytes)."
            }
            return@withContext Outcome.Failure(hint)
        }

        val sorted = found.values.sortedByDescending { it.height }.toMutableList()
        sorted.firstOrNull()?.streamUrl?.let { bestUrl ->
            sorted += VideoFormatOption(
                id = bestUrl,
                label = "MP3",
                subLabel = "Audio · 320k",
                ext = "mp3",
                type = "audio",
                streamUrl = bestUrl
            )
        }

        Outcome.Success(
            VideoInfo(
                url = pageUrl,
                id = UUID.randomUUID().toString(),
                title = decodeHtmlEntities(title),
                uploader = host.removePrefix("www."),
                durationSeconds = durationSeconds,
                viewCount = 0L,
                thumbnailUrl = thumbnail?.let { decodeHtmlEntities(it).replace("\\/", "/") },
                extractor = host.removePrefix("www."),
                formats = sorted
            )
        )
    }

    private data class FetchResult(
        val finalUrl: String,
        val statusCode: Int,
        val html: String?,
        val cookies: String,
        val error: String? = null
    )

    private fun fetchHtml(urlStr: String, prevCookies: String = "", redirects: Int = 0): FetchResult {
        if (redirects > 5) return FetchResult(urlStr, 0, null, prevCookies, "Too many redirects.")
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 25_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Referer", "https://www.google.com/")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                setRequestProperty("Cache-Control", "max-age=0")
                setRequestProperty("sec-ch-ua", "\"Google Chrome\";v=\"131\", \"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"")
                setRequestProperty("sec-ch-ua-mobile", "?0")
                setRequestProperty("sec-ch-ua-platform", "\"Windows\"")
                setRequestProperty("sec-fetch-dest", "document")
                setRequestProperty("sec-fetch-mode", "navigate")
                setRequestProperty("sec-fetch-site", "cross-site")
                setRequestProperty("sec-fetch-user", "?1")
                setRequestProperty("upgrade-insecure-requests", "1")
                if (prevCookies.isNotBlank()) {
                    setRequestProperty("Cookie", prevCookies)
                }
            }

            val code = conn.responseCode
            val setCookies = conn.headerFields["Set-Cookie"]
                ?.joinToString("; ") { it.substringBefore(";") }
                .orEmpty()
            val combinedCookies = listOf(prevCookies, setCookies).filter { it.isNotBlank() }.joinToString("; ")

            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    return FetchResult(urlStr, code, null, combinedCookies, "Redirect missing Location header.")
                }
                val next = URL(URL(urlStr), loc).toString()
                return fetchHtml(next, combinedCookies, redirects + 1)
            }

            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code >= 400 && !body.contains("mp4", ignoreCase = true)) {
                return FetchResult(urlStr, code, null, combinedCookies, "Site returned HTTP $code.")
            }
            FetchResult(urlStr, code, body, combinedCookies)
        }.getOrElse { err ->
            FetchResult(urlStr, 0, null, prevCookies, err.message ?: "Network error while loading page.")
        }
    }

    /**
     * Minimal port of decodeAstroValue / extractAstroProps from server/src/services/ytdlp.js.
     */
    private fun extractAstroSources(html: String): List<Pair<String, String?>> {
        val out = mutableListOf<Pair<String, String?>>()
        val islandRegex = Regex("""<astro-island[^>]+props="([^"]+)"[^>]*>""", RegexOption.IGNORE_CASE)
        for (match in islandRegex.findAll(html)) {
            val decoded = decodeHtmlEntities(match.groupValues[1])
            runCatching {
                val root = JSONObject(decoded)
                val sourcesEntry = root.optJSONArray("sources") ?: return@runCatching
                if (sourcesEntry.length() < 2) return@runCatching
                val arr = sourcesEntry.optJSONArray(1) ?: return@runCatching
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONArray(i) ?: continue
                    if (item.length() < 2) continue
                    val obj = item.optJSONObject(1) ?: continue
                    val src = obj.optJSONArray("src")?.optString(1)
                    val label = obj.optJSONArray("name")?.optString(1)
                        ?: obj.optJSONArray("quality")?.optString(1)
                    if (!src.isNullOrBlank()) out.add(src to label)
                }
            }
        }
        return out
    }

    private fun extractMeta(html: String, property: String): String? {
        val patterns = listOf(
            Regex("""<meta[^>]+(?:property|name)=["']${Regex.escape(property)}["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${Regex.escape(property)}["']""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val v = p.find(html)?.groupValues?.get(1)?.trim()
            if (!v.isNullOrBlank()) return decodeHtmlEntities(v)
        }
        return null
    }

    private fun extractDuration(html: String): Long {
        Regex("""<meta[^>]+property=["']video:duration["'][^>]+content=["'](\d+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
        Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE).find(html)?.let { m ->
            val h = m.groupValues[1].toLongOrNull() ?: 0L
            val min = m.groupValues[2].toLongOrNull() ?: 0L
            val s = m.groupValues[3].toLongOrNull() ?: 0L
            val total = h * 3600 + min * 60 + s
            if (total > 0) return total
        }
        Regex("""duration\s*[:=]\s*['"]?(\d+)['"]?""").find(html)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
        return 0L
    }

    private fun guessQualityLabel(url: String): String {
        Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)?.let { return "${it}p" }
        if (url.contains("2160")) return "4K"
        if (url.contains("1440")) return "2K"
        if (url.contains("1080")) return "1080p"
        if (url.contains("720")) return "720p"
        if (url.contains("480")) return "480p"
        if (url.contains("360")) return "360p"
        return if (url.contains(".m3u8")) "HLS" else "MP4"
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&quot;", "\"")
        .replace("&#34;", "\"")
        .replace("&#034;", "\"")
        .replace("&#39;", "'")
        .replace("&#039;", "'")
        .replace("&#x27;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    /**
     * KVS (Kernel Video Sharing) license token generation — ported from server/src/services/ytdlp.js.
     */
    private fun kvsGetLicenseToken(licenseCodeRaw: String): IntArray {
        val licenseCode = licenseCodeRaw.replace("$", "")
        val licenseValues = licenseCode.map { it.digitToIntOrNull() ?: 0 }
        val modLicense = licenseCode.replace('0', '1')
        val center = modLicense.length / 2
        val frontHalf = modLicense.substring(0, center + 1).toLongOrNull() ?: 0L
        val backHalf = modLicense.substring(center).toLongOrNull() ?: 0L
        val modResult = (4L * abs(frontHalf - backHalf)).toString().take(center + 1)
        val token = ArrayList<Int>(modResult.length * 4)
        for (i in modResult.indices) {
            val current = modResult[i].digitToIntOrNull() ?: 0
            for (offset in 0 until 4) {
                if (i + offset < licenseValues.size) {
                    token.add((licenseValues[i + offset] + current) % 10)
                }
            }
        }
        return token.toIntArray()
    }

    /**
     * KVS URL hash unscrambling — ported from server/src/services/ytdlp.js.
     */
    private fun kvsGetRealUrl(videoUrl: String, licenseCode: String): String {
        if (!videoUrl.startsWith("function/0/")) return videoUrl
        val rawUrl = videoUrl.removePrefix("function/0/")
        return runCatching {
            val uri = URI(rawUrl)
            val token = kvsGetLicenseToken(licenseCode)
            val parts = uri.rawPath.split("/").toMutableList()
            val hashLen = 32
            val hashIndex = parts.indexOfFirst { it.length >= hashLen && Regex("""^[a-f0-9]+""").containsMatchIn(it) }
            if (hashIndex < 0) return rawUrl

            val hashStr = parts[hashIndex].substring(0, hashLen)
            val hashRest = parts[hashIndex].substring(hashLen)
            val indices = IntArray(hashLen) { it }
            var accum = 0
            for (src in hashLen - 1 downTo 0) {
                accum += token[src % token.size]
                val dest = (src + accum) % hashLen
                val tmp = indices[src]
                indices[src] = indices[dest]
                indices[dest] = tmp
            }
            val newHash = buildString {
                for (idx in indices) append(hashStr[idx])
            }
            parts[hashIndex] = newHash + hashRest
            val newPath = parts.joinToString("/")
            URI(uri.scheme, uri.authority, newPath, uri.query, uri.fragment).toString()
        }.getOrDefault(rawUrl)
    }
}
