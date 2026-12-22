package com.videofetch.app.ui.components

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.videofetch.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

private const val PREVIEW_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private data class PreviewSession(
    val player: ExoPlayer,
    val source: MediaSource
)

private data class ResolvedPreview(
    val url: String,
    val headers: Map<String, String>,
    val statusCode: Int,
    val isHls: Boolean = false,
    val useWebViewFallback: Boolean = false,
    val error: String? = null
)

private fun looksLikeHls(url: String): Boolean =
    url.contains(".m3u8", ignoreCase = true) ||
        url.contains("manifest.googlevideo.com", ignoreCase = true) ||
        url.contains("hls_playlist", ignoreCase = true)

/**
 * Inline video/audio preview player.
 * - Uses native Media3 ExoPlayer when Java HTTP succeeds (200/206).
 * - Automatically falls back to an inline Chromium WebView HTML5 <video> player when a CDN
 *   rejects Java's TLS/HTTP fingerprint with HTTP 403.
 */
@OptIn(UnstableApi::class)
@Composable
fun InlineVideoPreview(
    streamUrl: String,
    pageUrl: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    audioUrl: String? = null
) {
    val context = LocalContext.current
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var playerError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var resolved by remember(streamUrl, pageUrl) { mutableStateOf<ResolvedPreview?>(null) }
    var forceWebView by remember(streamUrl) { mutableStateOf(false) }

    val originReferer = remember(pageUrl) {
        runCatching {
            val u = URI(pageUrl)
            "${u.scheme}://${u.host}/"
        }.getOrDefault(pageUrl)
    }

    LaunchedEffect(streamUrl, pageUrl) {
        isBuffering = true
        playerError = null
        val probe = withContext(Dispatchers.IO) {
            probePlayableStream(streamUrl, listOf(pageUrl, originReferer, null))
        }
        if (probe.useWebViewFallback) {
            isBuffering = false
            resolved = probe
        } else if (probe.error != null) {
            isBuffering = false
            playerError = probe.error
        } else {
            resolved = probe
        }
    }

    val useWebView = resolved?.useWebViewFallback == true || forceWebView
    val session = remember(resolved) {
        val current = resolved ?: return@remember null
        if (current.useWebViewFallback) return@remember null
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(PREVIEW_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(current.headers)

        fun sourceFor(url: String, isHls: Boolean): MediaSource {
            val item = MediaItem.fromUri(url)
            return if (isHls || looksLikeHls(url)) {
                HlsMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            } else {
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            }
        }

        val videoSource = sourceFor(current.url, current.isHls)
        // YouTube-style DASH/HLS splits video and audio; merge the audio track for a complete preview.
        val source: MediaSource = if (!audioUrl.isNullOrBlank() && audioUrl != current.url) {
            MergingMediaSource(videoSource, sourceFor(audioUrl, looksLikeHls(audioUrl)))
        } else {
            videoSource
        }

        PreviewSession(ExoPlayer.Builder(context).build(), source)
    }
    val player = session?.player

    DisposableEffect(player, resolved) {
        val p = player ?: return@DisposableEffect onDispose { }
        val source = session?.source ?: return@DisposableEffect onDispose { p.release() }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = (state == Player.STATE_BUFFERING)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val cause = error.cause
                val http403 = cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException &&
                    cause.responseCode == 403
                if (http403) {
                    // CDN rejected ExoPlayer's request; retry with the WebView player.
                    forceWebView = true
                    return
                }
                val causeMsg = cause?.message?.take(140)
                playerError = if (!causeMsg.isNullOrBlank()) {
                    "${error.errorCodeName}: $causeMsg"
                } else {
                    error.localizedMessage ?: "Preview failed (${error.errorCodeName})"
                }
            }
        }
        p.addListener(listener)
        p.setMediaSource(source)
        p.prepare()
        p.playWhenReady = true
        onDispose {
            p.removeListener(listener)
            p.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (useWebView) {
            WebViewVideoFallback(
                streamUrl = resolved?.url ?: streamUrl,
                referer = originReferer,
                modifier = Modifier.fillMaxSize()
            )
        } else if (player != null) {
            AndroidView(
                factory = { ctx ->
                    // Use the TextureView player layout: a SurfaceView renders black (or behind
                    // the glass layers) when it sits inside Compose clip/RenderEffect layers.
                    (LayoutInflater.from(ctx).inflate(R.layout.view_preview_player, null) as PlayerView).apply {
                        this.player = player
                        useController = true
                    }
                },
                update = { view ->
                    view.player = player
                    view.useController = (playerError == null)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isBuffering && playerError == null && !useWebView) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (playerError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Preview unavailable",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = playerError.orEmpty(),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 4
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.6f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close preview",
                tint = Color.White
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebViewVideoFallback(
    streamUrl: String,
    referer: String,
    modifier: Modifier = Modifier
) {
    val safeUrl = streamUrl.replace("\"", "&quot;")
    val html = """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
          <style>
            html, body { margin:0; padding:0; width:100%; height:100%; background:#000; display:flex; align-items:center; justify-content:center; overflow:hidden; }
            video { width:100%; height:100%; object-fit:contain; background:#000; }
          </style>
        </head>
        <body>
          <video controls autoplay playsinline preload="auto" src="$safeUrl"></video>
        </body>
        </html>
    """.trimIndent()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.userAgentString = PREVIEW_USER_AGENT
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                loadDataWithBaseURL(referer, html, "text/html", "UTF-8", null)
                webViewRef = this
            }
        },
        modifier = modifier
    )
}

private fun probePlayableStream(startUrl: String, refererCandidates: List<String?>): ResolvedPreview {
    var lastStatus = 0
    var lastHost = ""

    for (referer in refererCandidates) {
        val result = followAndCheck(startUrl, referer)
        lastStatus = result.statusCode
        lastHost = runCatching { URI(result.url).host.orEmpty() }.getOrDefault("")
        if (result.statusCode in 200..299) {
            return result
        }
    }

    // If the CDN returned 401/403 to Java's HttpURLConnection (TLS/bot fingerprint),
    // automatically hand off to the inline Chromium WebView HTML5 <video> player.
    if (lastStatus == 401 || lastStatus == 403) {
        return ResolvedPreview(
            url = startUrl,
            headers = emptyMap(),
            statusCode = lastStatus,
            useWebViewFallback = true
        )
    }

    if (lastStatus == 404 || lastStatus == 410) {
        return ResolvedPreview(
            url = startUrl,
            headers = emptyMap(),
            statusCode = lastStatus,
            error = "Video link expired or unavailable (HTTP $lastStatus). Fetch the video again."
        )
    }

    if (lastStatus == 0) {
        return ResolvedPreview(
            url = startUrl,
            headers = emptyMap(),
            statusCode = 0,
            error = "Could not reach the video server ($lastHost)."
        )
    }

    // Other statuses (405, 416, 429, 5xx) can still play in ExoPlayer; let the player try.
    return ResolvedPreview(
        url = startUrl,
        headers = emptyMap(),
        statusCode = lastStatus,
        isHls = looksLikeHls(startUrl)
    )
}

private data class ProbeStep(
    val code: Int,
    val location: String?,
    val cookies: String,
    val contentType: String?
)

private fun followAndCheck(startUrl: String, referer: String?, maxHops: Int = 8): ResolvedPreview {
    var current = startUrl
    var cookies = ""
    repeat(maxHops) {
        val step = runCatching {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", PREVIEW_USER_AGENT)
                setRequestProperty("Range", "bytes=0-1")
                if (!referer.isNullOrBlank()) setRequestProperty("Referer", referer)
                if (cookies.isNotBlank()) setRequestProperty("Cookie", cookies)
            }
            val code = conn.responseCode
            val loc = conn.getHeaderField("Location")
            val contentType = conn.contentType
            val setCookies = conn.headerFields["Set-Cookie"]
                ?.joinToString("; ") { it.substringBefore(";") }
                .orEmpty()
            conn.disconnect()
            ProbeStep(code, loc, setCookies, contentType)
        }.getOrNull() ?: return ResolvedPreview(current, emptyMap(), 0)

        val (code, loc, newCookies, contentType) = step
        if (newCookies.isNotBlank()) {
            cookies = listOf(cookies, newCookies).filter { it.isNotBlank() }.joinToString("; ")
        }
        if (code in 300..399 && !loc.isNullOrBlank()) {
            current = URL(URL(current), loc).toString()
            return@repeat
        }

        val headers = buildMap {
            if (!referer.isNullOrBlank()) put("Referer", referer)
            if (cookies.isNotBlank()) put("Cookie", cookies)
        }
        val isHls = contentType?.contains("mpegurl", ignoreCase = true) == true || looksLikeHls(current)
        return ResolvedPreview(current, headers, code, isHls = isHls)
    }

    val headers = buildMap {
        if (!referer.isNullOrBlank()) put("Referer", referer)
        if (cookies.isNotBlank()) put("Cookie", cookies)
    }
    return ResolvedPreview(current, headers, 0, isHls = looksLikeHls(current))
}
