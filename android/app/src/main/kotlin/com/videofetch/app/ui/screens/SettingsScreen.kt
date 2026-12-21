package com.videofetch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.videofetch.app.data.APPEARANCE_PRESETS
import com.videofetch.app.data.AccentTheme
import com.videofetch.app.data.AppFont
import com.videofetch.app.data.AppSettings
import com.videofetch.app.data.AppTab
import com.videofetch.app.data.AppearancePreset
import com.videofetch.app.data.GlassStyle
import com.videofetch.app.data.UiDensity
import com.videofetch.app.ui.backdrop.backdrops.layerBackdrop
import com.videofetch.app.ui.backdrop.backdrops.rememberLayerBackdrop
import com.videofetch.app.ui.components.GlassCard
import com.videofetch.app.ui.components.LiquidPillButton
import com.videofetch.app.ui.components.convxLiquidGlass
import com.videofetch.app.ui.components.formatBytes
import com.videofetch.app.ui.theme.LocalVfTokens
import java.util.Locale

private enum class SettingsPage {
    ROOT,
    APPEARANCE,
    THEME,
    PRESETS,
    CUSTOM_THEME,
    LIQUID_GLASS,
    FONT,
    LAYOUT,
    ADVANCED_APPEARANCE,
    DOWNLOADS_ENGINE,
    PRIVACY_STORAGE
}

// Convx-inspired squircle badge colors
private val BadgePurple = Color(0xFFAF52DE)
private val BadgePink = Color(0xFFFF2D55)
private val BadgeOrange = Color(0xFFFF9500)
private val BadgeCyan = Color(0xFF5AC8FA)
private val BadgeGreen = Color(0xFF34C759)
private val BadgeBlue = Color(0xFF007AFF)
private val BadgeYellow = Color(0xFFFFCC00)
private val BadgeGray = Color(0xFF8E8E93)
private val BadgeRed = Color(0xFFFF453A)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    historyCount: Int,
    cacheSizeBytes: Long,
    isUpdatingEngine: Boolean,
    engineUpdateMessage: String?,
    onAccentChange: (AccentTheme) -> Unit,
    onCustomAccentChange: (Long, Long) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onGlassChange: (Boolean) -> Unit,
    onNavBarGlassChange: (Boolean) -> Unit,
    onAmbientOrbsChange: (Boolean) -> Unit,
    onGlassStyleChange: (GlassStyle) -> Unit,
    onGlassVibrancyChange: (Float) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
    onGlassLensHeightChange: (Float) -> Unit,
    onGlassLensAmountChange: (Float) -> Unit,
    onGlassChromaticChange: (Boolean) -> Unit,
    onGlassDepthChange: (Boolean) -> Unit,
    onGlassSurfaceTintChange: (Long) -> Unit,
    onGlassSurfaceOpacityChange: (Float) -> Unit,
    onGlassPuckColorChange: (Long) -> Unit,
    onGlassPuckOpacityChange: (Float) -> Unit,
    onGlassHighlightColorChange: (Long) -> Unit,
    onGlassHighlightOpacityChange: (Float) -> Unit,
    onGlassAdaptiveContrastChange: (Boolean) -> Unit,
    onApplyPreset: (AppearancePreset) -> Unit,
    onFontChange: (AppFont) -> Unit,
    onDensityChange: (UiDensity) -> Unit,
    onDefaultTabChange: (String) -> Unit,
    onDefaultQualityChange: (String) -> Unit,
    onAutoPasteChange: (Boolean) -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onHighBlurChange: (Boolean) -> Unit,
    onResetAppearance: () -> Unit,
    onUpdateEngine: () -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onNavigateToTab: (AppTab) -> Unit,
    contentPadding: PaddingValues
) {
    var currentPage by remember { mutableStateOf(SettingsPage.ROOT) }

    val goBack: () -> Unit = {
        currentPage = when (currentPage) {
            SettingsPage.ROOT -> SettingsPage.ROOT
            SettingsPage.APPEARANCE,
            SettingsPage.DOWNLOADS_ENGINE,
            SettingsPage.PRIVACY_STORAGE -> SettingsPage.ROOT
            SettingsPage.THEME,
            SettingsPage.PRESETS,
            SettingsPage.CUSTOM_THEME,
            SettingsPage.LIQUID_GLASS,
            SettingsPage.FONT,
            SettingsPage.LAYOUT,
            SettingsPage.ADVANCED_APPEARANCE -> SettingsPage.APPEARANCE
        }
    }

    BackHandler(enabled = currentPage != SettingsPage.ROOT) { goBack() }

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            if (targetState.ordinal >= initialState.ordinal) {
                (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "settings_nav"
    ) { page ->
        when (page) {
            SettingsPage.ROOT -> SettingsRootPage(
                settings = settings,
                historyCount = historyCount,
                cacheSizeBytes = cacheSizeBytes,
                onOpen = { currentPage = it },
                onNavigateToTab = onNavigateToTab,
                contentPadding = contentPadding
            )
            SettingsPage.APPEARANCE -> AppearanceHubPage(
                onBack = goBack,
                onOpen = { currentPage = it },
                contentPadding = contentPadding
            )
            SettingsPage.THEME -> ThemePage(
                settings = settings,
                onBack = goBack,
                onAccentChange = onAccentChange,
                onDarkModeChange = onDarkModeChange,
                onPureBlackChange = onPureBlackChange,
                contentPadding = contentPadding
            )
            SettingsPage.PRESETS -> PresetsPage(
                settings = settings,
                onBack = goBack,
                onApplyPreset = onApplyPreset,
                contentPadding = contentPadding
            )
            SettingsPage.CUSTOM_THEME -> CustomThemePage(
                settings = settings,
                onBack = goBack,
                onSaveCustom = onCustomAccentChange,
                contentPadding = contentPadding
            )
            SettingsPage.LIQUID_GLASS -> LiquidGlassPage(
                settings = settings,
                onBack = goBack,
                onGlassChange = onGlassChange,
                onNavBarGlassChange = onNavBarGlassChange,
                onAmbientOrbsChange = onAmbientOrbsChange,
                onStyleChange = onGlassStyleChange,
                onVibrancyChange = onGlassVibrancyChange,
                onBlurChange = onGlassBlurChange,
                onLensHeightChange = onGlassLensHeightChange,
                onLensAmountChange = onGlassLensAmountChange,
                onChromaticChange = onGlassChromaticChange,
                onDepthChange = onGlassDepthChange,
                onSurfaceTintChange = onGlassSurfaceTintChange,
                onSurfaceOpacityChange = onGlassSurfaceOpacityChange,
                onPuckColorChange = onGlassPuckColorChange,
                onPuckOpacityChange = onGlassPuckOpacityChange,
                onHighlightColorChange = onGlassHighlightColorChange,
                onHighlightOpacityChange = onGlassHighlightOpacityChange,
                onAdaptiveContrastChange = onGlassAdaptiveContrastChange,
                contentPadding = contentPadding
            )
            SettingsPage.FONT -> FontPage(
                settings = settings,
                onBack = goBack,
                onFontChange = onFontChange,
                contentPadding = contentPadding
            )
            SettingsPage.LAYOUT -> LayoutPage(
                settings = settings,
                onBack = goBack,
                onDensityChange = onDensityChange,
                onDefaultTabChange = onDefaultTabChange,
                onAutoPasteChange = onAutoPasteChange,
                contentPadding = contentPadding
            )
            SettingsPage.ADVANCED_APPEARANCE -> AdvancedAppearancePage(
                settings = settings,
                onBack = goBack,
                onCornerRadiusChange = onCornerRadiusChange,
                onHighBlurChange = onHighBlurChange,
                onResetAppearance = onResetAppearance,
                contentPadding = contentPadding
            )
            SettingsPage.DOWNLOADS_ENGINE -> DownloadsEnginePage(
                settings = settings,
                isUpdatingEngine = isUpdatingEngine,
                engineUpdateMessage = engineUpdateMessage,
                onBack = goBack,
                onDefaultQualityChange = onDefaultQualityChange,
                onAutoPasteChange = onAutoPasteChange,
                onUpdateEngine = onUpdateEngine,
                contentPadding = contentPadding
            )
            SettingsPage.PRIVACY_STORAGE -> PrivacyStoragePage(
                historyCount = historyCount,
                cacheSizeBytes = cacheSizeBytes,
                onBack = goBack,
                onClearCache = onClearCache,
                onClearHistory = onClearHistory,
                contentPadding = contentPadding
            )
        }
    }
}

/* ── Root Settings (Convx Layout) ── */
@Composable
private fun SettingsRootPage(
    settings: AppSettings,
    historyCount: Int,
    cacheSizeBytes: Long,
    onOpen: (SettingsPage) -> Unit,
    onNavigateToTab: (AppTab) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Settings", onBack = null, contentPadding = contentPadding) {
        item {
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    badgeColor = BadgePurple,
                    title = "Appearance",
                    subtitle = "Theme, presets, Liquid Glass, font & layout",
                    onClick = { onOpen(SettingsPage.APPEARANCE) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.HighQuality,
                    badgeColor = BadgeOrange,
                    title = "Downloads & Engine",
                    subtitle = "Default ${settings.defaultQuality} · Auto-paste · yt-dlp",
                    onClick = { onOpen(SettingsPage.DOWNLOADS_ENGINE) }
                )
            }
        }

        item {
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.Security,
                    badgeColor = BadgeBlue,
                    title = "Privacy & Storage",
                    subtitle = "Cache: ${formatBytes(cacheSizeBytes).ifBlank { "0.0 MB" }} · DRM blocklist active",
                    onClick = { onOpen(SettingsPage.PRIVACY_STORAGE) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.History,
                    badgeColor = BadgeCyan,
                    title = "History",
                    subtitle = "$historyCount saved downloads",
                    onClick = { onNavigateToTab(AppTab.HISTORY) }
                )
            }
        }

        item {
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.Update,
                    badgeColor = BadgeGray,
                    title = "Software Update",
                    subtitle = "Update embedded yt-dlp extractor",
                    onClick = { onOpen(SettingsPage.DOWNLOADS_ENGINE) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.Info,
                    badgeColor = BadgeGray,
                    title = "Help & About",
                    subtitle = "FAQ, legal notice & Convx glass credits",
                    onClick = { onNavigateToTab(AppTab.HELP) }
                )
            }
        }

        item {
            Text(
                text = "VideoFetch Android v1.0 · Liquid Glass UI inspired by Convx",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.muted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/* ── Appearance Hub (Exact Match to Convx Screenshot #2) ── */
@Composable
private fun AppearanceHubPage(
    onBack: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
    contentPadding: PaddingValues
) {
    SettingsScaffold(title = "Appearance", onBack = onBack, contentPadding = contentPadding) {
        item {
            SectionHeader("Theme & colors")
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    badgeColor = BadgePurple,
                    title = "Theme",
                    subtitle = "Accent, dark mode and pure black",
                    onClick = { onOpen(SettingsPage.THEME) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.ColorLens,
                    badgeColor = BadgePink,
                    title = "Presets",
                    subtitle = "Ready-made looks",
                    onClick = { onOpen(SettingsPage.PRESETS) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.Edit,
                    badgeColor = BadgeOrange,
                    title = "Make your own",
                    subtitle = "Design a theme from scratch",
                    onClick = { onOpen(SettingsPage.CUSTOM_THEME) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.BlurOn,
                    badgeColor = BadgeCyan,
                    title = "Liquid Glass",
                    subtitle = "Blur, tint, highlights and lens",
                    onClick = { onOpen(SettingsPage.LIQUID_GLASS) }
                )
            }
        }

        item {
            SectionHeader("App")
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.FontDownload,
                    badgeColor = BadgeGray,
                    title = "Font",
                    subtitle = "App typeface",
                    onClick = { onOpen(SettingsPage.FONT) }
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.ViewQuilt,
                    badgeColor = BadgeGreen,
                    title = "Layout & home",
                    subtitle = "Default tab, density & auto-paste",
                    onClick = { onOpen(SettingsPage.LAYOUT) }
                )
            }
        }

        item {
            SectionHeader("Advanced")
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    badgeColor = BadgeGray,
                    title = "Advanced appearance",
                    subtitle = "Corners, blur quality & reset",
                    onClick = { onOpen(SettingsPage.ADVANCED_APPEARANCE) }
                )
            }
        }
    }
}

/* ── Theme Page ── */
@Composable
private fun ThemePage(
    settings: AppSettings,
    onBack: () -> Unit,
    onAccentChange: (AccentTheme) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Theme", onBack = onBack, contentPadding = contentPadding) {
        item {
            SectionHeader("Accent color")
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AccentTheme.entries.forEach { theme ->
                        val selected = !settings.useCustomAccent && settings.accentTheme == theme
                        val color = Color(theme.primaryHex)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onAccentChange(theme) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = theme.label.substringAfter(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) tokens.accent else tokens.muted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Display mode")
            SettingsGroupCard {
                ToggleRow(
                    title = "Dark Mode",
                    subtitle = "Use dark surfaces across the app",
                    checked = settings.darkMode,
                    onCheckedChange = onDarkModeChange
                )
                GroupDivider()
                ToggleRow(
                    title = "Pure Black (AMOLED)",
                    subtitle = "True #000000 background in dark mode",
                    checked = settings.pureBlack,
                    onCheckedChange = onPureBlackChange
                )
            }
        }
    }
}

/* ── Presets Page ── */
@Composable
private fun PresetsPage(
    settings: AppSettings,
    onBack: () -> Unit,
    onApplyPreset: (AppearancePreset) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Presets", onBack = onBack, contentPadding = contentPadding) {
        items(APPEARANCE_PRESETS.size) { index ->
            val preset = APPEARANCE_PRESETS[index]
            val active = settings.useCustomAccent &&
                settings.customAccentHex == preset.accentHex &&
                settings.darkMode == preset.darkMode &&
                settings.pureBlack == preset.pureBlack
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onApplyPreset(preset) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(preset.accentHex), Color(preset.secondaryHex))
                                )
                            )
                            .border(
                                1.5.dp,
                                if (active) Color.White else Color.White.copy(alpha = 0.2f),
                                RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, style = MaterialTheme.typography.titleMedium, color = tokens.title)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.muted)
                    }
                    Text(
                        text = if (active) "Active" else "Apply",
                        color = if (active) tokens.accent else tokens.muted,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

/* ── Make Your Own Theme Page ── */
@Composable
private fun CustomThemePage(
    settings: AppSettings,
    onBack: () -> Unit,
    onSaveCustom: (Long, Long) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    val initialHsv = remember(settings.customAccentHex) {
        FloatArray(3).also {
            android.graphics.Color.colorToHSV(Color(settings.customAccentHex).toArgb(), it)
        }
    }
    var primaryHue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.35f, 1f)) }
    var gradientSpread by remember { mutableFloatStateOf(40f) }

    val primaryColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(primaryHue, saturation, 1f)))
    val secondaryHue = (primaryHue + gradientSpread) % 360f
    val secondaryColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(secondaryHue, saturation, 0.95f)))

    SettingsScaffold(title = "Make your own", onBack = onBack, contentPadding = contentPadding) {
        item {
            GlassCard(elevation = 10.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Live Preview", style = MaterialTheme.typography.labelMedium, color = tokens.muted)
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(primaryColor, secondaryColor))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Fetch Video", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = String.format(Locale.US, "Primary #%06X  ·  Secondary #%06X", primaryColor.toArgb() and 0xFFFFFF, secondaryColor.toArgb() and 0xFFFFFF),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.muted
                    )
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledSlider("Hue", "${primaryHue.toInt()}°", primaryHue, 0f..360f) { primaryHue = it }
                    LabeledSlider("Saturation", "${(saturation * 100).toInt()}%", saturation, 0.35f..1f) { saturation = it }
                    LabeledSlider("Gradient Spread", "+${gradientSpread.toInt()}°", gradientSpread, 0f..140f) { gradientSpread = it }
                    Spacer(Modifier.height(8.dp))
                    LiquidPillButton(
                        onClick = {
                            onSaveCustom(primaryColor.toArgb().toLong() and 0xFFFFFFFFL, secondaryColor.toArgb().toLong() and 0xFFFFFFFFL)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Apply Custom Theme", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/* ── Liquid Glass Page (Matching Convx Optical Physics Controls + Live Preview) ── */
@Composable
private fun LiquidGlassPage(
    settings: AppSettings,
    onBack: () -> Unit,
    onGlassChange: (Boolean) -> Unit,
    onNavBarGlassChange: (Boolean) -> Unit,
    onAmbientOrbsChange: (Boolean) -> Unit,
    onStyleChange: (GlassStyle) -> Unit,
    onVibrancyChange: (Float) -> Unit,
    onBlurChange: (Float) -> Unit,
    onLensHeightChange: (Float) -> Unit,
    onLensAmountChange: (Float) -> Unit,
    onChromaticChange: (Boolean) -> Unit,
    onDepthChange: (Boolean) -> Unit,
    onSurfaceTintChange: (Long) -> Unit,
    onSurfaceOpacityChange: (Float) -> Unit,
    onPuckColorChange: (Long) -> Unit,
    onPuckOpacityChange: (Float) -> Unit,
    onHighlightColorChange: (Long) -> Unit,
    onHighlightOpacityChange: (Float) -> Unit,
    onAdaptiveContrastChange: (Boolean) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    val previewBackdrop = rememberLayerBackdrop()
    val swatchOptions = listOf(0L, 0xFF00E5FFL, 0xFFA855F7L, 0xFFFF2D55L, 0xFFA3E635L, 0xFFFFFFFFL)

    SettingsScaffold(title = "Liquid Glass", onBack = onBack, contentPadding = contentPadding) {
        // Live interactive preview banner powered by Convx's REAL AGSL RuntimeShader!
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
            ) {
                // Vibrant multi-color artwork-like backdrop captured by LayerBackdrop
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(previewBackdrop)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0F172A),
                                    Color(0xFF2563EB),
                                    Color(0xFFEC4899),
                                    Color(0xFFFFB703),
                                    Color(0xFF10B981)
                                )
                            )
                        )
                ) {
                    // Crisp diagonal/vertical bars so real SDF refraction & RGB dispersion read unmistakably!
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxSize().background(Color(0xAA00E5FF)))
                        Box(Modifier.weight(0.55f).fillMaxSize().background(Color(0xCCFFFFFF)))
                        Box(Modifier.weight(1f).fillMaxSize().background(Color(0xAAFF2D55)))
                        Box(Modifier.weight(0.55f).fillMaxSize().background(Color(0xAAFFB703)))
                        Box(Modifier.weight(1f).fillMaxSize().background(Color(0xCC111111)))
                    }
                }

                // Floating preview pill nav bar + circle button with REAL AGSL lens refraction!
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val pillShape = RoundedCornerShape(percent = 50)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .convxLiquidGlass(
                                backdrop = previewBackdrop,
                                shape = pillShape,
                                enabled = tokens.glassEnabled,
                                style = tokens.glassStyle,
                                vibrancy = tokens.glassVibrancy,
                                blurDp = tokens.glassBlurDp,
                                lensHeight = tokens.glassLensHeight,
                                lensAmount = tokens.glassLensAmount,
                                chromaticAberration = tokens.glassChromaticAberration,
                                depthEffect = tokens.glassDepthEffect,
                                surfaceTint = tokens.glassSurfaceTint,
                                surfaceOpacity = tokens.glassSurfaceOpacity,
                                highlightColor = tokens.glassHighlightColor,
                                highlightOpacity = tokens.glassHighlightOpacity,
                                elevationDp = 12.dp
                            )
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(tokens.glassPuckColor.copy(alpha = tokens.glassPuckOpacity))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Fetch", color = tokens.glassContentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("History", color = tokens.glassContentColor.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("Prefs", color = tokens.glassContentColor.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .convxLiquidGlass(
                                backdrop = previewBackdrop,
                                shape = CircleShape,
                                enabled = tokens.glassEnabled,
                                style = tokens.glassStyle,
                                vibrancy = tokens.glassVibrancy,
                                blurDp = tokens.glassBlurDp,
                                lensHeight = tokens.glassLensHeight,
                                lensAmount = tokens.glassLensAmount,
                                chromaticAberration = tokens.glassChromaticAberration,
                                depthEffect = tokens.glassDepthEffect,
                                surfaceTint = tokens.glassSurfaceTint,
                                surfaceOpacity = tokens.glassSurfaceOpacity,
                                highlightColor = tokens.glassHighlightColor,
                                highlightOpacity = tokens.glassHighlightOpacity,
                                elevationDp = 12.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = tokens.glassContentColor, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        // Quick Blur strength slider matching Convx
        item {
            LabeledSlider(
                label = "Blur strength",
                valueText = "${((settings.glassBlurDp / 30f) * 100).toInt()}%",
                value = settings.glassBlurDp,
                range = 0f..30f,
                onValueChange = onBlurChange
            )
        }

        item {
            SectionHeader("Effects")
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledSlider("Vibrancy", String.format(Locale.US, "%.1fx", settings.glassVibrancy), settings.glassVibrancy, 1f..3f, onVibrancyChange)
                    LabeledSlider("Blur Radius", "${settings.glassBlurDp.toInt()} dp", settings.glassBlurDp, 0f..30f, onBlurChange)
                    LabeledSlider("Lens Refraction Height", "${(settings.glassLensHeight * 100).toInt()}%", settings.glassLensHeight, 0f..1f, onLensHeightChange)
                    LabeledSlider("Lens Refraction Amount", "${(settings.glassLensAmount * 100).toInt()}%", settings.glassLensAmount, 0f..1f, onLensAmountChange)
                }
            }
            Spacer(Modifier.height(10.dp))
            SettingsGroupCard {
                ToggleRow("Chromatic Aberration", "Subtle RGB prism dispersion along glass rim", settings.glassChromaticAberration, onChromaticChange)
                GroupDivider()
                ToggleRow("Depth Effect", "Inner convex lens shading & bevel", settings.glassDepthEffect, onDepthChange)
            }
        }

        item {
            SectionHeader("Appearance")
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Glass style", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.title)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassStyle.entries.forEach { st ->
                            QualityChip(st.label, settings.glassStyle == st, { onStyleChange(st) }, Modifier.weight(1f))
                        }
                    }
                    LabeledSlider("Surface Opacity", "${(settings.glassSurfaceOpacity * 100).toInt()}%", settings.glassSurfaceOpacity, 0f..0.75f, onSurfaceOpacityChange)
                    SwatchRow("Surface Tint", settings.glassSurfaceTintHex, swatchOptions, onSurfaceTintChange)
                    LabeledSlider("Selection Pill Opacity", "${(settings.glassPuckOpacity * 100).toInt()}%", settings.glassPuckOpacity, 0f..1f, onPuckOpacityChange)
                    SwatchRow("Selection Pill Color", settings.glassPuckColorHex, swatchOptions, onPuckColorChange)
                    LabeledSlider("Highlight Opacity", "${(settings.glassHighlightOpacity * 100).toInt()}%", settings.glassHighlightOpacity, 0f..0.85f, onHighlightOpacityChange)
                    SwatchRow("Highlight Color", settings.glassHighlightColorHex, swatchOptions, onHighlightColorChange)
                }
            }
            Spacer(Modifier.height(10.dp))
            SettingsGroupCard {
                ToggleRow("Adaptive Contrast", "Auto-pick readable text & icons on any tint", settings.glassAdaptiveContrast, onAdaptiveContrastChange)
            }
        }

        item {
            SectionHeader("Per Component")
            SettingsGroupCard {
                ToggleRow("Glass Cards", "Apply Liquid Glass to content cards", settings.liquidGlassEnabled, onGlassChange)
                GroupDivider()
                ToggleRow("Glass Navigation Bar", "Apply Liquid Glass to bottom capsule", settings.navBarGlassEnabled, onNavBarGlassChange)
                GroupDivider()
                ToggleRow("Ambient Mesh Orbs", "Colorful glow behind glass surfaces", settings.ambientOrbsEnabled, onAmbientOrbsChange)
            }
        }
    }
}

@Composable
private fun SwatchRow(
    label: String,
    selectedHex: Long,
    options: List<Long>,
    onSelect: (Long) -> Unit
) {
    val tokens = LocalVfTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tokens.title)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { hex ->
                val isSelected = selectedHex == hex
                val color = if (hex == 0L) Color.Gray else Color(hex)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (hex == 0L) Color.Transparent else color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) tokens.accent else Color.White.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (hex == 0L) {
                        Text("A", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tokens.title)
                    }
                }
            }
        }
    }
}

/* ── Font Page ── */
@Composable
private fun FontPage(
    settings: AppSettings,
    onBack: () -> Unit,
    onFontChange: (AppFont) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Font", onBack = onBack, contentPadding = contentPadding) {
        item {
            SettingsGroupCard {
                AppFont.entries.forEachIndexed { idx, font ->
                    val selected = settings.appFont == font
                    val family = when (font) {
                        AppFont.DEFAULT -> FontFamily.Default
                        AppFont.SANS -> FontFamily.SansSerif
                        AppFont.SERIF -> FontFamily.Serif
                        AppFont.MONO -> FontFamily.Monospace
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFontChange(font) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(font.label, fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = tokens.title)
                            Text(font.sample, fontFamily = family, fontSize = 13.sp, color = tokens.muted)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.accent)
                    }
                    if (idx < AppFont.entries.lastIndex) GroupDivider()
                }
            }
        }
    }
}

/* ── Layout & Home Page ── */
@Composable
private fun LayoutPage(
    settings: AppSettings,
    onBack: () -> Unit,
    onDensityChange: (UiDensity) -> Unit,
    onDefaultTabChange: (String) -> Unit,
    onAutoPasteChange: (Boolean) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Layout & home", onBack = onBack, contentPadding = contentPadding) {
        item {
            SectionHeader("Card density")
            SettingsGroupCard {
                UiDensity.entries.forEachIndexed { idx, density ->
                    val selected = settings.uiDensity == density
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDensityChange(density) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(density.label, style = MaterialTheme.typography.bodyLarge, color = tokens.title)
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.accent)
                    }
                    if (idx < UiDensity.entries.lastIndex) GroupDivider()
                }
            }
        }

        item {
            SectionHeader("Startup")
            SettingsGroupCard {
                listOf(AppTab.HOME to "Fetch (default)", AppTab.HISTORY to "History").forEachIndexed { idx, (tab, label) ->
                    val selected = settings.defaultTabRoute == tab.route
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDefaultTabChange(tab.route) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = tokens.title)
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.accent)
                    }
                    if (idx == 0) GroupDivider()
                }
                GroupDivider()
                ToggleRow(
                    title = "Clipboard Auto-Paste",
                    subtitle = "Suggest copied video URLs on launch",
                    checked = settings.autoPasteClipboard,
                    onCheckedChange = onAutoPasteChange
                )
            }
        }
    }
}

/* ── Advanced Appearance Page ── */
@Composable
private fun AdvancedAppearancePage(
    settings: AppSettings,
    onBack: () -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onHighBlurChange: (Boolean) -> Unit,
    onResetAppearance: () -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    SettingsScaffold(title = "Advanced appearance", onBack = onBack, contentPadding = contentPadding) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledSlider("Card Corner Radius", "${settings.cardCornerRadiusDp.toInt()} dp", settings.cardCornerRadiusDp, 12f..34f, onCornerRadiusChange)
                }
            }
        }

        item {
            SettingsGroupCard {
                ToggleRow(
                    title = "High Blur Quality",
                    subtitle = "Turn off on older devices to save battery",
                    checked = settings.highBlurStrength,
                    onCheckedChange = onHighBlurChange
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.RestartAlt,
                    badgeColor = BadgeRed,
                    title = "Reset Appearance",
                    subtitle = "Restore default Convx Liquid Glass settings",
                    onClick = onResetAppearance
                )
            }
        }

        item {
            Text(
                text = "Changes take effect immediately across all screens.",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.muted,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

/* ── Downloads & Engine Page ── */
@Composable
private fun DownloadsEnginePage(
    settings: AppSettings,
    isUpdatingEngine: Boolean,
    engineUpdateMessage: String?,
    onBack: () -> Unit,
    onDefaultQualityChange: (String) -> Unit,
    onAutoPasteChange: (Boolean) -> Unit,
    onUpdateEngine: () -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    val qualities = listOf("4K", "1440p", "1080p", "720p", "480p", "360p", "MP3")

    SettingsScaffold(title = "Downloads & Engine", onBack = onBack, contentPadding = contentPadding) {
        item {
            SectionHeader("Preferred default quality")
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    qualities.take(4).forEach { q ->
                        QualityChip(q, settings.defaultQuality == q, { onDefaultQualityChange(q) }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    qualities.drop(4).forEach { q ->
                        QualityChip(q, settings.defaultQuality == q, { onDefaultQualityChange(q) }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        item {
            SettingsGroupCard {
                ToggleRow(
                    title = "Clipboard Auto-Paste",
                    subtitle = "Detect copied video links automatically",
                    checked = settings.autoPasteClipboard,
                    onCheckedChange = onAutoPasteChange
                )
            }
        }

        item {
            SectionHeader("Extractor engine")
            GlassCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                        Text("yt-dlp On-Device", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Update extractors directly on your phone without reinstalling the APK.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted
                    )
                    if (!engineUpdateMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = engineUpdateMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(tokens.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    LiquidPillButton(
                        onClick = onUpdateEngine,
                        enabled = !isUpdatingEngine,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (isUpdatingEngine) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = if (tokens.isDark) Color.Black else Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                "Update yt-dlp",
                                color = if (tokens.isDark) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ── Privacy & Storage Page ── */
@Composable
private fun PrivacyStoragePage(
    historyCount: Int,
    cacheSizeBytes: Long,
    onBack: () -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    contentPadding: PaddingValues
) {
    SettingsScaffold(title = "Privacy & Storage", onBack = onBack, contentPadding = contentPadding) {
        item {
            SectionHeader("Storage cleanup")
            SettingsGroupCard {
                SettingsRow(
                    icon = Icons.Rounded.CleaningServices,
                    badgeColor = BadgeOrange,
                    title = "Clear Temp Cache",
                    subtitle = "Free ${formatBytes(cacheSizeBytes).ifBlank { "0.0 MB" }} of temp downloads & previews",
                    onClick = onClearCache
                )
                GroupDivider()
                SettingsRow(
                    icon = Icons.Rounded.DeleteOutline,
                    badgeColor = BadgeRed,
                    title = "Clear Download History",
                    subtitle = "$historyCount items saved locally on device",
                    onClick = onClearHistory
                )
            }
        }
        item {
            SectionHeader("Privacy")
            GlassCard {
                Text(
                    "All extraction and downloads happen directly on your device. No URLs, files, or history leave your phone to any VideoFetch server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalVfTokens.current.muted
                )
            }
        }
    }
}

/* ── Reusable Convx UI Building Blocks ── */
@Composable
private fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    contentPadding: PaddingValues,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    val tokens = LocalVfTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 98.dp,
            start = 18.dp,
            end = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (tokens.isDark) 0.14f else 0.72f))
                            .border(1.dp, Color.White.copy(alpha = if (tokens.isDark) 0.24f else 0.55f), CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = "Back",
                            tint = tokens.title,
                            modifier = Modifier
                                .padding(start = 5.dp)
                                .size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = tokens.title
                )
            }
        }
        content()
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalVfTokens.current.muted,
        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(contentPadding = 0.dp) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 16.dp),
        thickness = 0.6.dp,
        color = if (LocalVfTokens.current.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val tokens = LocalVfTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = tokens.title)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.muted)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.muted.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalVfTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = tokens.title)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = tokens.accent
            )
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalVfTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tokens.title)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.muted.copy(alpha = 0.25f)
            )
        )
    }
}

@Composable
private fun QualityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVfTokens.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) tokens.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) tokens.accent else Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) tokens.accent else tokens.body
        )
    }
}
