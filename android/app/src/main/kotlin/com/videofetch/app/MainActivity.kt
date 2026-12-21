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
import com.videofetch.app.ui.theme.LocalHazeState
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
            val hazeState = remember { HazeState() }

            LaunchedEffect(Unit) {
                readClipboardText()?.let { viewModel.onClipboardDetected(it) }
            }

            VideoFetchTheme(settings = settings) {
                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Ambient mesh background captured by Haze for Liquid Glass refraction/blur
                        AmbientGlassBackdrop(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState)
                        )

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent
                        ) { innerPadding ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                Crossfade(
                                    targetState = selectedTab,
                                    label = "tab_crossfade",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .hazeSource(state = hazeState)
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
                                            isUpdatingEngine = uiState.isUpdatingEngine,
                                            engineUpdateMessage = uiState.engineUpdateMessage,
                                            onAccentChange = viewModel::setAccent,
                                            onDarkModeChange = viewModel::setDarkMode,
                                            onGlassChange = viewModel::setLiquidGlass,
                                            onHighBlurChange = viewModel::setHighBlur,
                                            onAutoPasteChange = viewModel::setAutoPaste,
                                            onUpdateEngine = viewModel::updateYtDlp,
                                            contentPadding = innerPadding
                                        )
                                        AppTab.HELP -> HelpScreen(contentPadding = innerPadding)
                                    }
                                }

                                // Convx-style floating Liquid Glass bottom navigation capsule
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
