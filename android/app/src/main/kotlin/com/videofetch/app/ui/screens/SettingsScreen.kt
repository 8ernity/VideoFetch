package com.videofetch.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.videofetch.app.data.AccentTheme
import com.videofetch.app.data.AppSettings
import com.videofetch.app.ui.components.GlassCard
import com.videofetch.app.ui.components.LiquidPillButton
import com.videofetch.app.ui.theme.LocalVfTokens

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isUpdatingEngine: Boolean,
    engineUpdateMessage: String?,
    onAccentChange: (AccentTheme) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onGlassChange: (Boolean) -> Unit,
    onHighBlurChange: (Boolean) -> Unit,
    onAutoPasteChange: (Boolean) -> Unit,
    onUpdateEngine: () -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 98.dp,
            start = 18.dp,
            end = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = tokens.title
                )
                Text(
                    text = "Liquid Glass appearance & engine",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )
            }
        }

        // Accent Theme Picker
        item {
            GlassCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Accent Theme", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccentTheme.entries.forEach { theme ->
                            val selected = settings.accentTheme == theme
                            val color = Color(theme.primaryHex)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { onAccentChange(theme) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp)
                                        )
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
        }

        // Glass & Theme Toggles
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                    }
                    SettingToggle("Dark Mode", "Pitch-black ambient backdrop", settings.darkMode, onDarkModeChange)
                    SettingToggle("Liquid Glass", "Frosted blur & specular rims", settings.liquidGlassEnabled, onGlassChange)
                    SettingToggle("High Blur Strength", "Stronger frosted depth (may use more GPU)", settings.highBlurStrength, onHighBlurChange)
                    SettingToggle("Clipboard Auto-Paste", "Suggest copied video URLs on launch", settings.autoPasteClipboard, onAutoPasteChange)
                }
            }
        }

        // yt-dlp Engine Update
        item {
            GlassCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Update, contentDescription = null, tint = tokens.accent)
                        Text("Extractor Engine", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Keep yt-dlp up to date on-device to fix broken sites without reinstalling the APK.",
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
                            .height(46.dp)
                    ) {
                        if (isUpdatingEngine) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = if (tokens.isDark) Color.Black else Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Update yt-dlp",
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

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalVfTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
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
