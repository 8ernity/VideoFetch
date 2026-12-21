package com.videofetch.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.videofetch.app.data.HistoryEntry
import com.videofetch.app.ui.components.GlassCard
import com.videofetch.app.ui.components.formatBytes
import com.videofetch.app.ui.theme.LocalVfTokens

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    val context = LocalContext.current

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.headlineLarge,
                        color = tokens.title
                    )
                    Text(
                        text = "${history.size} saved items",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted
                    )
                }
                if (history.isNotEmpty()) {
                    Text(
                        text = "Clear all",
                        color = tokens.danger,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onClearAll)
                    )
                }
            }
        }

        if (history.isEmpty()) {
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = tokens.muted,
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No downloads yet", style = MaterialTheme.typography.titleMedium, color = tokens.title)
                        Spacer(Modifier.height(4.dp))
                        Text("Fetched videos and MP3s will appear here.", color = tokens.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(history, key = { it.id }) { entry ->
                GlassCard(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 86.dp, height = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!entry.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = entry.thumbnailUrl,
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (entry.ext == "mp3") Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = tokens.accent
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = buildString {
                                    append(entry.formatLabel)
                                    val size = formatBytes(entry.fileSizeBytes)
                                    if (size.isNotBlank()) append(" · $size")
                                    if (entry.trimmed) append(" · Trimmed")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.muted
                            )
                        }
                        IconButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(
                                            Uri.parse(entry.savedUri),
                                            if (entry.ext == "mp3") "audio/*" else "video/*"
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open", tint = tokens.accent)
                        }
                        IconButton(onClick = { onDelete(entry.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = tokens.muted)
                        }
                    }
                }
            }
        }
    }
}
