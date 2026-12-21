package com.videofetch.app.data

import kotlinx.serialization.Serializable

enum class AccentTheme(val id: String, val label: String, val primaryHex: Long, val secondaryHex: Long) {
    CYBER_CYAN("cyan", "Cyber Cyan", 0xFF00E5FF, 0xFF0077FF),
    ELECTRIC_PURPLE("purple", "Electric Purple", 0xFFA855F7, 0xFFEC4899),
    SUNSET_ORANGE("orange", "Sunset Orange", 0xFFFF6B35, 0xFFFFB703),
    NEON_LIME("lime", "Neon Lime", 0xFFA3E635, 0xFF10B981);

    companion object {
        fun fromId(id: String): AccentTheme = entries.firstOrNull { it.id == id } ?: CYBER_CYAN
    }
}

enum class FormatType { VIDEO, AUDIO }

@Serializable
data class VideoFormatOption(
    val id: String,
    val label: String,
    val subLabel: String,
    val ext: String,
    val type: String, // "video" or "audio"
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val streamUrl: String? = null
) {
    val isAudio: Boolean get() = type == "audio"
}

@Serializable
data class VideoInfo(
    val url: String,
    val id: String,
    val title: String,
    val uploader: String,
    val durationSeconds: Long,
    val viewCount: Long,
    val thumbnailUrl: String?,
    val extractor: String,
    val formats: List<VideoFormatOption>
)

@Serializable
data class HistoryEntry(
    val id: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String?,
    val formatLabel: String,
    val ext: String,
    val savedUri: String,
    val fileSizeBytes: Long,
    val timestampMillis: Long,
    val trimmed: Boolean = false
)

data class DownloadState(
    val isRunning: Boolean = false,
    val title: String = "",
    val progress: Float = 0f, // 0..100
    val etaSeconds: Long = -1L,
    val statusLine: String = "",
    val savedUri: String? = null,
    val error: String? = null
)

data class AppSettings(
    val accentTheme: AccentTheme = AccentTheme.CYBER_CYAN,
    val darkMode: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val autoPasteClipboard: Boolean = true,
    val highBlurStrength: Boolean = true
)

enum class AppTab(val route: String, val label: String) {
    HOME("home", "Fetch"),
    HISTORY("history", "History"),
    SETTINGS("settings", "Settings"),
    HELP("help", "Help")
}
