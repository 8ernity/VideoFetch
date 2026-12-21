package com.videofetch.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.videofetch.app.ui.components.GlassCard
import com.videofetch.app.ui.theme.LocalVfTokens

private data class FaqItem(val q: String, val a: String)

private val FAQ_ITEMS = listOf(
    FaqItem(
        "How do I download a video?",
        "Copy a link from any supported app (or tap Share → VideoFetch), tap Fetch Video, pick your resolution or MP3, optionally enable Trim, and tap Download."
    ),
    FaqItem(
        "Where are downloaded files saved?",
        "Videos are saved to Movies/VideoFetch and extracted MP3 audio files are saved to Music/VideoFetch via Android MediaStore so they appear immediately in your Gallery and Music apps."
    ),
    FaqItem(
        "Does this require a backend server?",
        "No. VideoFetch for Android runs Python, yt-dlp, and FFmpeg directly on your device using your own connection — zero server fees and fewer rate limits."
    ),
    FaqItem(
        "What if a website stops working?",
        "Open Settings and tap Update yt-dlp. That updates the embedded extractor engine without needing a new APK."
    ),
    FaqItem(
        "Why are Netflix, Disney+, or Prime Video blocked?",
        "DRM-protected streaming services are intentionally blocked to respect copyright and platform restrictions."
    )
)

@Composable
fun HelpScreen(contentPadding: PaddingValues) {
    val tokens = LocalVfTokens.current
    var expandedIndex by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 98.dp,
            start = 18.dp,
            end = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Help & FAQ", style = MaterialTheme.typography.headlineLarge, color = tokens.title)
                Text("Everything you need to know", style = MaterialTheme.typography.bodyMedium, color = tokens.muted)
            }
        }

        itemsIndexed(FAQ_ITEMS) { idx, item ->
            val isOpen = expandedIndex == idx
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedIndex = if (isOpen) -1 else idx }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.q,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.title,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = tokens.accent
                        )
                    }
                    AnimatedVisibility(visible = isOpen) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.a,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.body
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard(accentTint = tokens.accent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = tokens.accent)
                    Column {
                        Text("Legal & Responsible Use", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Only download content you have the right to save. Glass UI design inspired by Convx (GPL-3.0).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted
                        )
                    }
                }
            }
        }
    }
}
