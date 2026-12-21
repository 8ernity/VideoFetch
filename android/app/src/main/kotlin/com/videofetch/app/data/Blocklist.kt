package com.videofetch.app.data

import java.net.URI

/**
 * Port of server/src/utils/blocklist.js — DRM-protected and restricted platforms.
 */
object Blocklist {
    private val BLOCKED_DOMAINS = listOf(
        "netflix.com",
        "primevideo.com",
        "amazon.com/gp/video",
        "disneyplus.com",
        "hulu.com",
        "hbomax.com",
        "max.com",
        "peacocktv.com",
        "paramountplus.com",
        "apple.com/tv",
        "tv.apple.com",
        "crunchyroll.com",
        "funimation.com",
        "showtime.com",
        "starz.com",
        "britbox.com",
        "mubi.com",
        "curiositystream.com"
    )

    data class Result(val blocked: Boolean, val platform: String? = null)

    fun check(url: String): Result {
        return try {
            val uri = URI(url.trim())
            val host = (uri.host ?: return Result(false)).lowercase()
            val full = (host + (uri.path ?: "")).lowercase()
            for (domain in BLOCKED_DOMAINS) {
                val baseHost = domain.substringBefore('/')
                if (domain.contains('/')) {
                    if (full.contains(domain)) return Result(true, domain)
                } else if (host == baseHost || host.endsWith(".$baseHost")) {
                    return Result(true, domain)
                }
            }
            Result(false)
        } catch (_: Exception) {
            Result(false)
        }
    }

    fun isValidHttpUrl(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun extractFirstUrl(text: String): String? {
        val regex = Regex("""https?://[^\s"'<>]+""")
        return regex.find(text)?.value?.trimEnd('.', ',', ')', ']')
    }
}
