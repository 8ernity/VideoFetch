package com.videofetch.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LIQUID_GLASS = booleanPreferencesKey("liquid_glass_enabled")
        val AUTO_PASTE = booleanPreferencesKey("auto_paste_clipboard")
        val HIGH_BLUR = booleanPreferencesKey("high_blur_strength")
        val HISTORY = stringPreferencesKey("download_history_json")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            accentTheme = AccentTheme.fromId(prefs[Keys.ACCENT] ?: AccentTheme.CYBER_CYAN.id),
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS] ?: true,
            autoPasteClipboard = prefs[Keys.AUTO_PASTE] ?: true,
            highBlurStrength = prefs[Keys.HIGH_BLUR] ?: true
        )
    }

    val history: Flow<List<HistoryEntry>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.HISTORY] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<HistoryEntry>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun setAccent(theme: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT] = theme.id }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setLiquidGlass(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIQUID_GLASS] = enabled }
    }

    suspend fun setAutoPaste(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PASTE] = enabled }
    }

    suspend fun setHighBlur(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_BLUR] = enabled }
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
