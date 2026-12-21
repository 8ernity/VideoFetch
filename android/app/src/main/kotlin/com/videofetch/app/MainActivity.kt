package com.videofetch.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.videofetch.app.data.AppTab
import com.videofetch.app.ui.components.AmbientGlassBackdrop
import com.videofetch.app.ui.components.LiquidNavBar
import com.videofetch.app.ui.screens.HelpScreen
import com.videofetch.app.ui.screens.HistoryScreen
import com.videofetch.app.ui.screens.HomeScreen
import com.videofetch.app.ui.screens.SettingsScreen
import com.videofetch.app.ui.backdrop.backdrops.layerBackdrop
import com.videofetch.app.ui.backdrop.backdrops.rememberLayerBackdrop
import com.videofetch.app.ui.theme.LocalHazeState
import com.videofetch.app.ui.theme.LocalLayerBackdrop
import com.videofetch.app.ui.theme.VideoFetchTheme
import com.videofetch.app.viewmodel.MainViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleShareIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val history by viewModel.history.collectAsStateWithLifecycle()

            var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
            var appliedInitialTab by rememberSaveable { mutableStateOf(false) }
            val hazeState = remember { HazeState() }
            // Separate backdrops prevent RenderNode self-sampling cycles:
            // - ambientBackdrop captures only AmbientGlassBackdrop (sampled by GlassCard)
            // - contentBackdrop captures backdrop + scrolling content (sampled by floating LiquidNavBar)
            val ambientBackdrop = rememberLayerBackdrop()
            val contentBackdrop = rememberLayerBackdrop()

            LaunchedEffect(Unit) {
                readClipboardText()?.let { viewModel.onClipboardDetected(it) }
            }
            LaunchedEffect(settings.defaultTabRoute) {
                if (!appliedInitialTab) {
                    appliedInitialTab = true
                    selectedTab = AppTab.entries.firstOrNull { it.route == settings.defaultTabRoute } ?: AppTab.HOME
                }
            }

            VideoFetchTheme(settings = settings) {
                CompositionLocalProvider(
                    LocalHazeState provides hazeState,
                    LocalLayerBackdrop provides ambientBackdrop
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Ambient mesh + scrollable content captured into contentBackdrop (for floating LiquidNavBar)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layerBackdrop(contentBackdrop)
                        ) {
                            AmbientGlassBackdrop(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layerBackdrop(ambientBackdrop)
                                    .hazeSource(state = hazeState)
                            )

                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = Color.Transparent
                            ) { innerPadding ->
                                Crossfade(
                                    targetState = selectedTab,
                                    label = "tab_crossfade",
                                    modifier = Modifier.fillMaxSize()
                                ) { tab ->
                                    when (tab) {
                                        AppTab.HOME -> HomeScreen(
                                            state = uiState,
                                            onUrlChange = viewModel::onUrlChange,
                                            onPasteClick = {
                                                readClipboardText()?.let { viewModel.onUrlChange(it) }
                                            },
                                            onFetchClick = viewModel::fetchVideoInfo,
                                            onSelectFormat = viewModel::selectFormat,
                                            onTrimEnabledChange = viewModel::setTrimEnabled,
                                            onTrimRangeChange = viewModel::setTrimRange,
                                            onDownloadClick = viewModel::startDownload,
                                            onCancelDownload = viewModel::cancelDownload,
                                            onDismissError = viewModel::dismissError,
                                            contentPadding = innerPadding
                                        )
                                        AppTab.HISTORY -> HistoryScreen(
                                            history = history,
                                            onDelete = viewModel::removeHistory,
                                            onClearAll = viewModel::clearHistory,
                                            contentPadding = innerPadding
                                        )
                                        AppTab.SETTINGS -> SettingsScreen(
                                            settings = settings,
                                            historyCount = history.size,
                                            cacheSizeBytes = uiState.cacheSizeBytes,
                                            isUpdatingEngine = uiState.isUpdatingEngine,
                                            engineUpdateMessage = uiState.engineUpdateMessage,
                                            onAccentChange = viewModel::setAccent,
                                            onCustomAccentChange = viewModel::setCustomAccent,
                                            onDarkModeChange = viewModel::setDarkMode,
                                            onPureBlackChange = viewModel::setPureBlack,
                                            onGlassChange = viewModel::setLiquidGlass,
                                            onNavBarGlassChange = viewModel::setNavBarGlass,
                                            onAmbientOrbsChange = viewModel::setAmbientOrbs,
                                            onGlassStyleChange = viewModel::setGlassStyle,
                                            onGlassVibrancyChange = viewModel::setGlassVibrancy,
                                            onGlassBlurChange = viewModel::setGlassBlurDp,
                                            onGlassLensHeightChange = viewModel::setGlassLensHeight,
                                            onGlassLensAmountChange = viewModel::setGlassLensAmount,
                                            onGlassChromaticChange = viewModel::setGlassChromatic,
                                            onGlassDepthChange = viewModel::setGlassDepth,
                                            onGlassSurfaceTintChange = viewModel::setGlassSurfaceTintHex,
                                            onGlassSurfaceOpacityChange = viewModel::setGlassSurfaceOpacity,
                                            onGlassPuckColorChange = viewModel::setGlassPuckColorHex,
                                            onGlassPuckOpacityChange = viewModel::setGlassPuckOpacity,
                                            onGlassHighlightColorChange = viewModel::setGlassHighlightColorHex,
                                            onGlassHighlightOpacityChange = viewModel::setGlassHighlightOpacity,
                                            onGlassAdaptiveContrastChange = viewModel::setGlassAdaptiveContrast,
                                            onApplyPreset = viewModel::applyPreset,
                                            onFontChange = viewModel::setAppFont,
                                            onDensityChange = viewModel::setUiDensity,
                                            onDefaultTabChange = viewModel::setDefaultTab,
                                            onDefaultQualityChange = viewModel::setDefaultQuality,
                                            onAutoPasteChange = viewModel::setAutoPaste,
                                            onCornerRadiusChange = viewModel::setCardCornerRadius,
                                            onHighBlurChange = viewModel::setHighBlur,
                                            onResetAppearance = viewModel::resetAppearance,
                                            onUpdateEngine = viewModel::updateYtDlp,
                                            onClearCache = viewModel::clearCache,
                                            onClearHistory = viewModel::clearHistory,
                                            onNavigateToTab = { selectedTab = it },
                                            contentPadding = innerPadding
                                        )
                                        AppTab.HELP -> HelpScreen(contentPadding = innerPadding)
                                    }
                                }
                            }
                        }

                        // Convx floating Liquid Glass bottom navigation capsule samples contentBackdrop
                        CompositionLocalProvider(LocalLayerBackdrop provides contentBackdrop) {
                            LiquidNavBar(
                                selectedTab = selectedTab,
                                onTabSelected = { selectedTab = it },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.handleIncomingSharedText(sharedText)
        }
    }

    private fun readClipboardText(): String? {
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull()
    }
}
