package com.videofetch.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "videofetch_prefs")

class AppPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ACCENT = stringPreferencesKey("accent_theme")
        val USE_CUSTOM_ACCENT = booleanPreferencesKey("use_custom_accent")
        val CUSTOM_ACCENT_HEX = longPreferencesKey("custom_accent_hex")
        val CUSTOM_SECONDARY_HEX = longPreferencesKey("custom_secondary_hex")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black")

        val LIQUID_GLASS = booleanPreferencesKey("liquid_glass_enabled")
        val NAV_BAR_GLASS = booleanPreferencesKey("nav_bar_glass_enabled")
        val AMBIENT_ORBS = booleanPreferencesKey("ambient_orbs_enabled")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val GLASS_VIBRANCY = floatPreferencesKey("glass_vibrancy")
        val GLASS_BLUR = floatPreferencesKey("glass_blur_dp")
        val GLASS_LENS_HEIGHT = floatPreferencesKey("glass_lens_height")
        val GLASS_LENS_AMOUNT = floatPreferencesKey("glass_lens_amount")
        val GLASS_CHROMATIC = booleanPreferencesKey("glass_chromatic_aberration")
        val GLASS_DEPTH = booleanPreferencesKey("glass_depth_effect")
        val GLASS_SURFACE_TINT_HEX = longPreferencesKey("glass_surface_tint_hex")
        val GLASS_SURFACE_OPACITY = floatPreferencesKey("glass_surface_opacity")
        val GLASS_PUCK_COLOR_HEX = longPreferencesKey("glass_puck_color_hex")
        val GLASS_PUCK_OPACITY = floatPreferencesKey("glass_puck_opacity")
        val GLASS_HIGHLIGHT_COLOR_HEX = longPreferencesKey("glass_highlight_color_hex")
        val GLASS_HIGHLIGHT_OPACITY = floatPreferencesKey("glass_highlight_opacity")
        val GLASS_ADAPTIVE_CONTRAST = booleanPreferencesKey("glass_adaptive_contrast")

        val APP_FONT = stringPreferencesKey("app_font")
        val UI_DENSITY = stringPreferencesKey("ui_density")
        val DEFAULT_TAB = stringPreferencesKey("default_tab")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val AUTO_PASTE = booleanPreferencesKey("auto_paste_clipboard")
        val CARD_CORNER_RADIUS = floatPreferencesKey("card_corner_radius_dp")
        val HIGH_BLUR = booleanPreferencesKey("high_blur_strength")

        val HISTORY = stringPreferencesKey("download_history_json")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val dark = prefs[Keys.DARK_MODE] ?: true
        AppSettings(
            accentTheme = AccentTheme.fromId(prefs[Keys.ACCENT] ?: AccentTheme.CYBER_CYAN.id),
            useCustomAccent = prefs[Keys.USE_CUSTOM_ACCENT] ?: false,
            customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: 0xFF00E5FF,
            customSecondaryHex = prefs[Keys.CUSTOM_SECONDARY_HEX] ?: 0xFF0077FF,
            darkMode = dark,
            pureBlack = prefs[Keys.PURE_BLACK] ?: false,
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS] ?: true,
            navBarGlassEnabled = prefs[Keys.NAV_BAR_GLASS] ?: true,
            ambientOrbsEnabled = prefs[Keys.AMBIENT_ORBS] ?: true,
            glassStyle = GlassStyle.fromId(prefs[Keys.GLASS_STYLE] ?: GlassStyle.LIQUID.id),
            glassVibrancy = prefs[Keys.GLASS_VIBRANCY] ?: 2.0f,
            glassBlurDp = prefs[Keys.GLASS_BLUR] ?: 3f,
            glassLensHeight = prefs[Keys.GLASS_LENS_HEIGHT] ?: 0.60f,
            glassLensAmount = prefs[Keys.GLASS_LENS_AMOUNT] ?: 0.69f,
            glassChromaticAberration = prefs[Keys.GLASS_CHROMATIC] ?: false,
            glassDepthEffect = prefs[Keys.GLASS_DEPTH] ?: false,
            glassSurfaceTintHex = prefs[Keys.GLASS_SURFACE_TINT_HEX] ?: 0L,
            glassSurfaceOpacity = prefs[Keys.GLASS_SURFACE_OPACITY] ?: if (dark) 0.50f else 0.40f,
            glassPuckColorHex = prefs[Keys.GLASS_PUCK_COLOR_HEX] ?: 0L,
            glassPuckOpacity = prefs[Keys.GLASS_PUCK_OPACITY] ?: if (dark) 0.80f else 0.67f,
            glassHighlightColorHex = prefs[Keys.GLASS_HIGHLIGHT_COLOR_HEX] ?: 0L,
            glassHighlightOpacity = prefs[Keys.GLASS_HIGHLIGHT_OPACITY] ?: if (dark) 0.33f else 0.60f,
            glassAdaptiveContrast = prefs[Keys.GLASS_ADAPTIVE_CONTRAST] ?: true,
            appFont = AppFont.fromId(prefs[Keys.APP_FONT] ?: AppFont.DEFAULT.id),
            uiDensity = UiDensity.fromId(prefs[Keys.UI_DENSITY] ?: UiDensity.COMFORTABLE.id),
            defaultTabRoute = prefs[Keys.DEFAULT_TAB] ?: AppTab.HOME.route,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "1080p",
            autoPasteClipboard = prefs[Keys.AUTO_PASTE] ?: true,
            cardCornerRadiusDp = prefs[Keys.CARD_CORNER_RADIUS] ?: 26f,
            highBlurStrength = prefs[Keys.HIGH_BLUR] ?: true
        )
    }

    val history: Flow<List<HistoryEntry>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.HISTORY] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<HistoryEntry>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun setAccent(theme: AccentTheme) = context.dataStore.edit {
        it[Keys.ACCENT] = theme.id
        it[Keys.USE_CUSTOM_ACCENT] = false
    }

    suspend fun setCustomAccent(primaryHex: Long, secondaryHex: Long) = context.dataStore.edit {
        it[Keys.USE_CUSTOM_ACCENT] = true
        it[Keys.CUSTOM_ACCENT_HEX] = primaryHex
        it[Keys.CUSTOM_SECONDARY_HEX] = secondaryHex
    }

    suspend fun setDarkMode(enabled: Boolean) = context.dataStore.edit {
        it[Keys.DARK_MODE] = enabled
    }

    suspend fun setPureBlack(enabled: Boolean) = context.dataStore.edit {
        it[Keys.PURE_BLACK] = enabled
    }

    suspend fun setLiquidGlass(enabled: Boolean) = context.dataStore.edit {
        it[Keys.LIQUID_GLASS] = enabled
    }

    suspend fun setNavBarGlass(enabled: Boolean) = context.dataStore.edit {
        it[Keys.NAV_BAR_GLASS] = enabled
    }

    suspend fun setAmbientOrbs(enabled: Boolean) = context.dataStore.edit {
        it[Keys.AMBIENT_ORBS] = enabled
    }

    suspend fun setGlassBlurDp(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_BLUR] = value.coerceIn(0f, 30f)
    }

    suspend fun setGlassStyle(style: GlassStyle) = context.dataStore.edit {
        it[Keys.GLASS_STYLE] = style.id
    }

    suspend fun setGlassVibrancy(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_VIBRANCY] = value.coerceIn(0f, 2f)
    }

    suspend fun setGlassLensHeight(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_LENS_HEIGHT] = value.coerceIn(0f, 2f)
    }

    suspend fun setGlassLensAmount(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_LENS_AMOUNT] = value.coerceIn(0f, 2f)
    }

    suspend fun setGlassChromatic(enabled: Boolean) = context.dataStore.edit {
        it[Keys.GLASS_CHROMATIC] = enabled
    }

    suspend fun setGlassDepth(enabled: Boolean) = context.dataStore.edit {
        it[Keys.GLASS_DEPTH] = enabled
    }

    suspend fun setGlassSurfaceTintHex(hex: Long) = context.dataStore.edit {
        it[Keys.GLASS_SURFACE_TINT_HEX] = hex
    }

    suspend fun setGlassPuckColorHex(hex: Long) = context.dataStore.edit {
        it[Keys.GLASS_PUCK_COLOR_HEX] = hex
    }

    suspend fun setGlassPuckOpacity(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_PUCK_OPACITY] = value.coerceIn(0f, 1f)
    }

    suspend fun setGlassHighlightColorHex(hex: Long) = context.dataStore.edit {
        it[Keys.GLASS_HIGHLIGHT_COLOR_HEX] = hex
    }

    suspend fun setGlassAdaptiveContrast(enabled: Boolean) = context.dataStore.edit {
        it[Keys.GLASS_ADAPTIVE_CONTRAST] = enabled
    }

    suspend fun setGlassSurfaceOpacity(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_SURFACE_OPACITY] = value.coerceIn(0f, 1f)
    }

    suspend fun setGlassHighlightOpacity(value: Float) = context.dataStore.edit {
        it[Keys.GLASS_HIGHLIGHT_OPACITY] = value.coerceIn(0f, 1f)
    }

    suspend fun setAppFont(font: AppFont) = context.dataStore.edit {
        it[Keys.APP_FONT] = font.id
    }

    suspend fun setUiDensity(density: UiDensity) = context.dataStore.edit {
        it[Keys.UI_DENSITY] = density.id
    }

    suspend fun setDefaultTab(route: String) = context.dataStore.edit {
        it[Keys.DEFAULT_TAB] = route
    }

    suspend fun setDefaultQuality(quality: String) = context.dataStore.edit {
        it[Keys.DEFAULT_QUALITY] = quality
    }

    suspend fun setAutoPaste(enabled: Boolean) = context.dataStore.edit {
        it[Keys.AUTO_PASTE] = enabled
    }

    suspend fun setCardCornerRadius(value: Float) = context.dataStore.edit {
        it[Keys.CARD_CORNER_RADIUS] = value.coerceIn(12f, 34f)
    }

    suspend fun setHighBlur(enabled: Boolean) = context.dataStore.edit {
        it[Keys.HIGH_BLUR] = enabled
    }

    suspend fun applyPreset(preset: AppearancePreset) = context.dataStore.edit {
        it[Keys.USE_CUSTOM_ACCENT] = true
        it[Keys.CUSTOM_ACCENT_HEX] = preset.accentHex
        it[Keys.CUSTOM_SECONDARY_HEX] = preset.secondaryHex
        it[Keys.DARK_MODE] = preset.darkMode
        it[Keys.PURE_BLACK] = preset.pureBlack
        it[Keys.LIQUID_GLASS] = preset.glassEnabled
        it[Keys.GLASS_BLUR] = preset.glassBlurDp
        it[Keys.GLASS_SURFACE_OPACITY] = preset.glassSurfaceOpacity
        it[Keys.GLASS_HIGHLIGHT_OPACITY] = preset.glassHighlightOpacity
        it[Keys.AMBIENT_ORBS] = preset.ambientOrbs
    }

    suspend fun resetAppearance() = context.dataStore.edit {
        it.remove(Keys.ACCENT)
        it.remove(Keys.USE_CUSTOM_ACCENT)
        it.remove(Keys.CUSTOM_ACCENT_HEX)
        it.remove(Keys.CUSTOM_SECONDARY_HEX)
        it.remove(Keys.DARK_MODE)
        it.remove(Keys.PURE_BLACK)
        it.remove(Keys.LIQUID_GLASS)
        it.remove(Keys.NAV_BAR_GLASS)
        it.remove(Keys.AMBIENT_ORBS)
        it.remove(Keys.GLASS_STYLE)
        it.remove(Keys.GLASS_VIBRANCY)
        it.remove(Keys.GLASS_BLUR)
        it.remove(Keys.GLASS_LENS_HEIGHT)
        it.remove(Keys.GLASS_LENS_AMOUNT)
        it.remove(Keys.GLASS_CHROMATIC)
        it.remove(Keys.GLASS_DEPTH)
        it.remove(Keys.GLASS_SURFACE_TINT_HEX)
        it.remove(Keys.GLASS_SURFACE_OPACITY)
        it.remove(Keys.GLASS_PUCK_COLOR_HEX)
        it.remove(Keys.GLASS_PUCK_OPACITY)
        it.remove(Keys.GLASS_HIGHLIGHT_COLOR_HEX)
        it.remove(Keys.GLASS_HIGHLIGHT_OPACITY)
        it.remove(Keys.GLASS_ADAPTIVE_CONTRAST)
        it.remove(Keys.APP_FONT)
        it.remove(Keys.UI_DENSITY)
        it.remove(Keys.CARD_CORNER_RADIUS)
        it.remove(Keys.HIGH_BLUR)
    }

    suspend fun addHistory(entry: HistoryEntry) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HISTORY]
                ?.let { runCatching { json.decodeFromString<List<HistoryEntry>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = (listOf(entry) + current.filterNot { it.id == entry.id }).take(100)
            prefs[Keys.HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun removeHistory(id: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HISTORY]
                ?.let { runCatching { json.decodeFromString<List<HistoryEntry>>(it) }.getOrNull() }
                ?: emptyList()
            prefs[Keys.HISTORY] = json.encodeToString(current.filterNot { it.id == id })
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it.remove(Keys.HISTORY) }
    }
}
