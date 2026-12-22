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

enum class AppFont(val id: String, val label: String, val sample: String) {
    DEFAULT("default", "System", "Modern geometric default"),
    SANS("sans", "Clean Sans", "Crisp humanist sans-serif"),
    SERIF("serif", "Editorial Serif", "Classic high-contrast serif"),
    MONO("mono", "Tech Mono", "Sharp monospace digits");

    companion object {
        fun fromId(id: String): AppFont = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class GlassStyle(val id: String, val label: String) {
    LIQUID("liquid", "Liquid"),
    BLUR("blur", "Blur"),
    TRANSPARENT("transparent", "Transparent");

    companion object {
        fun fromId(id: String): GlassStyle = when (id) {
            "frosted" -> BLUR
            "clear" -> TRANSPARENT
            else -> entries.firstOrNull { it.id == id } ?: LIQUID
        }
    }
}

enum class UiDensity(val id: String, val label: String, val cardPaddingDp: Float) {
    COMPACT("compact", "Compact", 12f),
    COMFORTABLE("comfortable", "Comfortable", 18f),
    SPACIOUS("spacious", "Spacious", 22f);

    companion object {
        fun fromId(id: String): UiDensity = entries.firstOrNull { it.id == id } ?: COMFORTABLE
    }
}

data class AppearancePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val darkMode: Boolean,
    val pureBlack: Boolean,
    val glassEnabled: Boolean,
    val glassBlurDp: Float,
    val glassSurfaceOpacity: Float,
    val glassHighlightOpacity: Float,
    val ambientOrbs: Boolean
)

val APPEARANCE_PRESETS = listOf(
    AppearancePreset(
        id = "midnight_glass",
        name = "Midnight Glass",
        subtitle = "Deep obsidian + Cyber Cyan lift",
        accentHex = 0xFF00E5FF,
        secondaryHex = 0xFF0077FF,
        darkMode = true,
        pureBlack = false,
        glassEnabled = true,
        glassBlurDp = 22f,
        glassSurfaceOpacity = 0.14f,
        glassHighlightOpacity = 0.28f,
        ambientOrbs = true
    ),
    AppearancePreset(
        id = "stealth_oled",
        name = "Stealth OLED",
        subtitle = "Pure #000 black + subtle rim",
        accentHex = 0xFFA3E635,
        secondaryHex = 0xFF10B981,
        darkMode = true,
        pureBlack = true,
        glassEnabled = true,
        glassBlurDp = 16f,
        glassSurfaceOpacity = 0.11f,
        glassHighlightOpacity = 0.22f,
        ambientOrbs = false
    ),
    AppearancePreset(
        id = "aurora_violet",
        name = "Aurora Violet",
        subtitle = "Electric purple & pink frosted glow",
        accentHex = 0xFFA855F7,
        secondaryHex = 0xFFEC4899,
        darkMode = true,
        pureBlack = false,
        glassEnabled = true,
        glassBlurDp = 26f,
        glassSurfaceOpacity = 0.16f,
        glassHighlightOpacity = 0.34f,
        ambientOrbs = true
    ),
    AppearancePreset(
        id = "sunset_ember",
        name = "Sunset Ember",
        subtitle = "Warm orange glass over charcoal",
        accentHex = 0xFFFF6B35,
        secondaryHex = 0xFFFFB703,
        darkMode = true,
        pureBlack = false,
        glassEnabled = true,
        glassBlurDp = 20f,
        glassSurfaceOpacity = 0.15f,
        glassHighlightOpacity = 0.30f,
        ambientOrbs = true
    ),
    AppearancePreset(
        id = "clean_light",
        name = "Clean Light",
        subtitle = "iOS-style frosted daylight glass",
        accentHex = 0xFF007AFF,
        secondaryHex = 0xFF5AC8FA,
        darkMode = false,
        pureBlack = false,
        glassEnabled = true,
        glassBlurDp = 22f,
        glassSurfaceOpacity = 0.50f,
        glassHighlightOpacity = 0.70f,
        ambientOrbs = true
    )
)

@Serializable
data class VideoFormatOption(
    val id: String,
    val label: String,
    val subLabel: String,
    val ext: String,
    val type: String, // "video" or "audio"
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val streamUrl: String? = null,
    // Separate audio stream used for preview when the video stream has no audio (e.g. YouTube DASH/HLS)
    val previewAudioUrl: String? = null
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
    // Theme & colors
    val accentTheme: AccentTheme = AccentTheme.CYBER_CYAN,
    val useCustomAccent: Boolean = false,
    val customAccentHex: Long = 0xFF00E5FF,
    val customSecondaryHex: Long = 0xFF0077FF,
    val darkMode: Boolean = true,
    val pureBlack: Boolean = false,
    // Liquid Glass (Convx optical physics)
    val liquidGlassEnabled: Boolean = true,
    val navBarGlassEnabled: Boolean = true,
    val ambientOrbsEnabled: Boolean = true,
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val glassVibrancy: Float = 2.0f,
    val glassBlurDp: Float = 3f,
    val glassLensHeight: Float = 0.60f,
    val glassLensAmount: Float = 0.69f,
    val glassChromaticAberration: Boolean = false,
    val glassDepthEffect: Boolean = false,
    val glassSurfaceTintHex: Long = 0L, // 0 = adaptive theme tint
    val glassSurfaceOpacity: Float = 0.50f,
    val glassPuckColorHex: Long = 0L, // 0 = adaptive theme puck
    val glassPuckOpacity: Float = 0.80f,
    val glassHighlightColorHex: Long = 0L, // 0 = default white
    val glassHighlightOpacity: Float = 0.33f,
    val glassAdaptiveContrast: Boolean = true,
    // App & Layout
    val appFont: AppFont = AppFont.DEFAULT,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val defaultTabRoute: String = AppTab.HOME.route,
    val defaultQuality: String = "1080p",
    val autoPasteClipboard: Boolean = true,
    // Advanced Appearance
    val cardCornerRadiusDp: Float = 26f,
    val highBlurStrength: Boolean = true
)

enum class AppTab(val route: String, val label: String) {
    HOME("home", "Fetch"),
    HISTORY("history", "History"),
    SETTINGS("settings", "Settings"),
    HELP("help", "Help")
}
