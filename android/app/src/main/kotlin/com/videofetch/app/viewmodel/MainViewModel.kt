package com.videofetch.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.videofetch.app.VideoFetchApp
import com.videofetch.app.data.AccentTheme
import com.videofetch.app.data.AppFont
import com.videofetch.app.data.AppPreferences
import com.videofetch.app.data.AppSettings
import com.videofetch.app.data.AppearancePreset
import com.videofetch.app.data.Blocklist
import com.videofetch.app.data.DownloadState
import com.videofetch.app.data.GlassStyle
import com.videofetch.app.data.HistoryEntry
import com.videofetch.app.data.UiDensity
import com.videofetch.app.data.VideoFormatOption
import com.videofetch.app.data.VideoInfo
import com.videofetch.app.data.VideoRepository
import com.videofetch.app.service.DownloadService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class UiState(
    val urlInput: String = "",
    val clipboardSuggestion: String? = null,
    val engineReady: Boolean = false,
    val isFetching: Boolean = false,
    val videoInfo: VideoInfo? = null,
    val selectedFormat: VideoFormatOption? = null,
    val trimEnabled: Boolean = false,
    val trimRange: ClosedFloatingPointRange<Float> = 0f..1f,
    val errorMessage: String? = null,
    val downloadState: DownloadState = DownloadState(),
    val isUpdatingEngine: Boolean = false,
    val engineUpdateMessage: String? = null,
    val cacheSizeBytes: Long = 0L
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VideoFetchApp
    private val prefs = AppPreferences(application)
    private val repo = VideoRepository(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = prefs.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings()
    )

    val history: StateFlow<List<HistoryEntry>> = prefs.history.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    private var activeProcessId: String? = null

    init {
        viewModelScope.launch {
            app.engineReady.collect { ready ->
                _uiState.update { it.copy(engineReady = ready) }
            }
        }
        viewModelScope.launch {
            app.engineError.collect { err ->
                if (err != null) _uiState.update { it.copy(errorMessage = err) }
            }
        }
        refreshCacheSize()
    }

    fun onUrlChange(url: String) {
        _uiState.update { it.copy(urlInput = url, errorMessage = null) }
    }

    fun onClipboardDetected(text: String?) {
        if (!settings.value.autoPasteClipboard || text.isNullOrBlank()) return
        val extracted = Blocklist.extractFirstUrl(text) ?: return
        if (Blocklist.check(extracted).blocked) return
        _uiState.update { it.copy(clipboardSuggestion = extracted) }
    }

    fun handleIncomingSharedText(text: String?) {
        if (text.isNullOrBlank()) return
        val url = Blocklist.extractFirstUrl(text) ?: text.trim()
        _uiState.update { it.copy(urlInput = url, errorMessage = null) }
        if (app.engineReady.value) {
            fetchVideoInfo()
        }
    }

    fun fetchVideoInfo() {
        val url = _uiState.value.urlInput.trim()
        if (!Blocklist.isValidHttpUrl(url)) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid http:// or https:// URL.") }
            return
        }
        val block = Blocklist.check(url)
        if (block.blocked) {
            _uiState.update {
                it.copy(errorMessage = "Downloads from ${block.platform} are blocked (DRM-protected platform).")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFetching = true,
                    errorMessage = null,
                    downloadState = DownloadState()
                )
            }
            runCatching { repo.fetchInfo(url) }
                .onSuccess { info ->
                    val preferred = settings.value.defaultQuality
                    val defaultFormat = info.formats.firstOrNull { it.label.equals(preferred, ignoreCase = true) }
                        ?: info.formats.firstOrNull { !it.isAudio }
                        ?: info.formats.firstOrNull()
                    val duration = info.durationSeconds.coerceAtLeast(1L).toFloat()
                    _uiState.update {
                        it.copy(
                            isFetching = false,
                            videoInfo = info,
                            selectedFormat = defaultFormat,
                            trimEnabled = false,
                            trimRange = 0f..duration
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isFetching = false,
                            errorMessage = err.message?.take(220) ?: "Failed to extract video info."
                        )
                    }
                }
        }
    }

    fun selectFormat(format: VideoFormatOption) {
        _uiState.update { it.copy(selectedFormat = format) }
    }

    fun setTrimEnabled(enabled: Boolean) {
        _uiState.update { it.copy(trimEnabled = enabled) }
    }

    fun setTrimRange(range: ClosedFloatingPointRange<Float>) {
        _uiState.update { it.copy(trimRange = range) }
    }

    fun startDownload() {
        val state = _uiState.value
        val info = state.videoInfo ?: return
        val format = state.selectedFormat ?: return
        if (state.downloadState.isRunning) return

        val processId = UUID.randomUUID().toString()
        activeProcessId = processId

        val trimStart = if (state.trimEnabled) state.trimRange.start.toLong() else null
        val trimEnd = if (state.trimEnabled) state.trimRange.endInclusive.toLong() else null

        _uiState.update {
            it.copy(
                downloadState = DownloadState(
                    isRunning = true,
                    title = info.title,
                    progress = 0f
                )
            )
        }
        DownloadService.start(app, info.title)

        viewModelScope.launch {
            runCatching {
                repo.download(
                    info = info,
                    format = format,
                    trimStartSeconds = trimStart,
                    trimEndSeconds = trimEnd,
                    processId = processId
                ) { progress, eta, line ->
                    _uiState.update {
                        it.copy(
                            downloadState = it.downloadState.copy(
                                isRunning = true,
                                progress = progress,
                                etaSeconds = eta,
                                statusLine = line
                            )
                        )
                    }
                    DownloadService.update(app, info.title, progress.toInt())
                }
            }.onSuccess { entry ->
                prefs.addHistory(entry)
                DownloadService.finish(app, "Saved: ${entry.title}")
                _uiState.update {
                    it.copy(
                        downloadState = DownloadState(
                            isRunning = false,
                            title = entry.title,
                            progress = 100f,
                            savedUri = entry.savedUri
                        )
                    )
                }
            }.onFailure { err ->
                DownloadService.stop(app)
                val rawLines = err.message.orEmpty()
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                val meaningful = rawLines.filterNot {
                    it.startsWith("Input #") || it.startsWith("Metadata:") || it.startsWith("Duration:") ||
                        it.startsWith("Stream #") || it.startsWith("major_brand") || it.startsWith("minor_version") ||
                        it.startsWith("compatible_brands") || it.startsWith("encoder")
                }
                val summary = (meaningful.takeLast(3).ifEmpty { rawLines.takeLast(2) })
                    .joinToString("\n")
                    .takeLast(260)
                    .ifBlank { "Download failed." }
                _uiState.update {
                    it.copy(
                        downloadState = DownloadState(
                            isRunning = false,
                            title = info.title,
                            error = summary
                        )
                    )
                }
            }.also {
                activeProcessId = null
            }
        }
    }

    fun cancelDownload() {
        activeProcessId?.let { repo.cancelDownload(it) }
        activeProcessId = null
        DownloadService.stop(app)
        _uiState.update { it.copy(downloadState = DownloadState()) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun removeHistory(id: String) {
        viewModelScope.launch { prefs.removeHistory(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { prefs.clearHistory() }
    }

    fun setAccent(theme: AccentTheme) {
        viewModelScope.launch { prefs.setAccent(theme) }
    }

    fun setCustomAccent(primaryHex: Long, secondaryHex: Long) {
        viewModelScope.launch { prefs.setCustomAccent(primaryHex, secondaryHex) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setDarkMode(enabled) }
    }

    fun setPureBlack(enabled: Boolean) {
        viewModelScope.launch { prefs.setPureBlack(enabled) }
    }

    fun setLiquidGlass(enabled: Boolean) {
        viewModelScope.launch { prefs.setLiquidGlass(enabled) }
    }

    fun setNavBarGlass(enabled: Boolean) {
        viewModelScope.launch { prefs.setNavBarGlass(enabled) }
    }

    fun setAmbientOrbs(enabled: Boolean) {
        viewModelScope.launch { prefs.setAmbientOrbs(enabled) }
    }

    fun setGlassBlurDp(value: Float) {
        viewModelScope.launch { prefs.setGlassBlurDp(value) }
    }

    fun setGlassStyle(style: GlassStyle) {
        viewModelScope.launch { prefs.setGlassStyle(style) }
    }

    fun setGlassVibrancy(value: Float) {
        viewModelScope.launch { prefs.setGlassVibrancy(value) }
    }

    fun setGlassLensHeight(value: Float) {
        viewModelScope.launch { prefs.setGlassLensHeight(value) }
    }

    fun setGlassLensAmount(value: Float) {
        viewModelScope.launch { prefs.setGlassLensAmount(value) }
    }

    fun setGlassChromatic(enabled: Boolean) {
        viewModelScope.launch { prefs.setGlassChromatic(enabled) }
    }

    fun setGlassDepth(enabled: Boolean) {
        viewModelScope.launch { prefs.setGlassDepth(enabled) }
    }

    fun setGlassSurfaceTintHex(hex: Long) {
        viewModelScope.launch { prefs.setGlassSurfaceTintHex(hex) }
    }

    fun setGlassPuckColorHex(hex: Long) {
        viewModelScope.launch { prefs.setGlassPuckColorHex(hex) }
    }

    fun setGlassPuckOpacity(value: Float) {
        viewModelScope.launch { prefs.setGlassPuckOpacity(value) }
    }

    fun setGlassHighlightColorHex(hex: Long) {
        viewModelScope.launch { prefs.setGlassHighlightColorHex(hex) }
    }

    fun setGlassAdaptiveContrast(enabled: Boolean) {
        viewModelScope.launch { prefs.setGlassAdaptiveContrast(enabled) }
    }

    fun setGlassSurfaceOpacity(value: Float) {
        viewModelScope.launch { prefs.setGlassSurfaceOpacity(value) }
    }

    fun setGlassHighlightOpacity(value: Float) {
        viewModelScope.launch { prefs.setGlassHighlightOpacity(value) }
    }

    fun applyPreset(preset: AppearancePreset) {
        viewModelScope.launch { prefs.applyPreset(preset) }
    }

    fun setAppFont(font: AppFont) {
        viewModelScope.launch { prefs.setAppFont(font) }
    }

    fun setUiDensity(density: UiDensity) {
        viewModelScope.launch { prefs.setUiDensity(density) }
    }

    fun setDefaultTab(route: String) {
        viewModelScope.launch { prefs.setDefaultTab(route) }
    }

    fun setDefaultQuality(quality: String) {
        viewModelScope.launch { prefs.setDefaultQuality(quality) }
    }

    fun setHighBlur(enabled: Boolean) {
        viewModelScope.launch { prefs.setHighBlur(enabled) }
    }

    fun setAutoPaste(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoPaste(enabled) }
    }

    fun setCardCornerRadius(value: Float) {
        viewModelScope.launch { prefs.setCardCornerRadius(value) }
    }

    fun resetAppearance() {
        viewModelScope.launch { prefs.resetAppearance() }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) { dirSizeBytes(app.cacheDir) }
            _uiState.update { it.copy(cacheSizeBytes = size) }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { File(app.cacheDir, "vf_downloads").deleteRecursively() }
                runCatching { File(app.cacheDir, "image_cache").deleteRecursively() }
            }
            refreshCacheSize()
        }
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    fun updateYtDlp() {
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingEngine = true, engineUpdateMessage = null) }
            runCatching { repo.updateYtDlp() }
                .onSuccess { status ->
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            engineUpdateMessage = "Status: ${status.replace('_', ' ')}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            engineUpdateMessage = "Update failed: ${err.message?.take(100)}"
                        )
                    }
                }
        }
    }
}
