package com.videofetch.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.videofetch.app.data.DownloadState
import com.videofetch.app.data.VideoFormatOption
import com.videofetch.app.data.VideoInfo
import com.videofetch.app.ui.components.GlassCard
import com.videofetch.app.ui.components.InlineVideoPreview
import com.videofetch.app.ui.components.LiquidPillButton
import com.videofetch.app.ui.components.VideoTrimmerCard
import com.videofetch.app.ui.components.formatBytes
import com.videofetch.app.ui.components.formatDuration
import com.videofetch.app.ui.theme.GlassTokens
import com.videofetch.app.ui.theme.LocalVfTokens
import com.videofetch.app.viewmodel.UiState

@Composable
fun HomeScreen(
    state: UiState,
    onUrlChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onFetchClick: () -> Unit,
    onSelectFormat: (VideoFormatOption) -> Unit,
    onTrimEnabledChange: (Boolean) -> Unit,
    onTrimRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismissError: () -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalVfTokens.current
    val context = LocalContext.current
    var showPreview by remember(state.videoInfo?.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 98.dp,
            start = 18.dp,
            end = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "VideoFetch",
                        style = MaterialTheme.typography.headlineLarge,
                        color = tokens.title
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Standalone Liquid Glass Downloader · 1000+ sites",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.muted
                )
            }
        }

        // URL Input Glass Card
        item {
            GlassCard(elevation = 16.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Paste video URL here…", color = tokens.muted)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = tokens.accent)
                        },
                        trailingIcon = {
                            if (state.urlInput.isNotEmpty()) {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = tokens.muted)
                                }
                            } else {
                                IconButton(onClick = onPasteClick) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = tokens.accent)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.accent,
                            unfocusedBorderColor = Color.White.copy(alpha = if (tokens.isDark) 0.16f else 0.35f),
                            focusedTextColor = tokens.title,
                            unfocusedTextColor = tokens.title,
                            cursorColor = tokens.accent,
                            focusedContainerColor = Color.White.copy(alpha = if (tokens.isDark) 0.06f else 0.45f),
                            unfocusedContainerColor = Color.White.copy(alpha = if (tokens.isDark) 0.04f else 0.32f)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onFetchClick() })
                    )

                    if (state.clipboardSuggestion != null && state.clipboardSuggestion != state.urlInput) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tokens.accent.copy(alpha = 0.15f))
                                .border(1.dp, tokens.accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .clickable { onUrlChange(state.clipboardSuggestion) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Paste from clipboard",
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    LiquidPillButton(
                        onClick = onFetchClick,
                        enabled = state.urlInput.isNotBlank() && !state.isFetching && state.engineReady,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isFetching) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = if (tokens.isDark) Color.Black else Color.White,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Extracting metadata…",
                                    color = if (tokens.isDark) Color.Black else Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                text = if (state.engineReady) "Fetch Video" else "Initializing yt-dlp…",
                                color = if (tokens.isDark) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Error Banner
        if (state.errorMessage != null) {
            item {
                GlassCard(accentTint = tokens.danger, contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = tokens.danger
                        )
                        Text(
                            text = state.errorMessage,
                            color = tokens.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Dismiss", tint = tokens.muted)
                        }
                    }
                }
            }
        }

        // Active Download Progress Card
        val dl = state.downloadState
        if (dl.isRunning || dl.savedUri != null || dl.error != null) {
            item {
                DownloadProgressCard(
                    state = dl,
                    onCancel = onCancelDownload,
                    onOpen = { uriStr ->
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(uriStr), if (uriStr.contains("audio")) "audio/*" else "video/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        }
                    }
                )
            }
        }

        // Video Metadata + Format Selector + Trimmer
        val info = state.videoInfo
        if (info != null) {
            item {
                VideoMetadataCard(
                    info = info,
                    previewStreamUrl = state.selectedFormat?.streamUrl,
                    isPlaying = showPreview,
                    onTogglePlay = { showPreview = !showPreview }
                )
            }

            item {
                FormatSelectorCard(
                    formats = info.formats,
                    selected = state.selectedFormat,
                    onSelect = onSelectFormat
                )
            }

            item {
                VideoTrimmerCard(
                    durationSeconds = info.durationSeconds,
                    enabled = state.trimEnabled,
                    range = state.trimRange,
                    onEnabledChange = onTrimEnabledChange,
                    onRangeChange = onTrimRangeChange
                )
            }

            item {
                val selected = state.selectedFormat
                LiquidPillButton(
                    onClick = onDownloadClick,
                    enabled = selected != null && !dl.isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = if (tokens.isDark) Color.Black else Color.White
                        )
                        Text(
                            text = if (selected != null) {
                                val trimSuffix = if (state.trimEnabled) " (Trimmed)" else ""
                                "Download ${selected.label}$trimSuffix"
                            } else {
                                "Select a format"
                            },
                            color = if (tokens.isDark) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoMetadataCard(
    info: VideoInfo,
    previewStreamUrl: String?,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit
) {
    val tokens = LocalVfTokens.current
    val canPreview = !previewStreamUrl.isNullOrBlank()
    GlassCard(contentPadding = 14.dp, elevation = 12.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(enabled = canPreview && !isPlaying, onClick = onTogglePlay)
            ) {
                if (isPlaying && !previewStreamUrl.isNullOrBlank()) {
                    InlineVideoPreview(
                        streamUrl = previewStreamUrl,
                        pageUrl = info.url,
                        onDismiss = onTogglePlay
                    )
                } else {
                    if (!info.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = info.thumbnailUrl,
                            contentDescription = info.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (canPreview) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(54.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Preview",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    if (info.durationSeconds > 0) {
                        Text(
                            text = formatDuration(info.durationSeconds),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = info.title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(info.uploader)
                    if (info.extractor.isNotBlank()) {
                        append("  ·  ")
                        append(info.extractor.replaceFirstChar { it.uppercase() })
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FormatSelectorCard(
    formats: List<VideoFormatOption>,
    selected: VideoFormatOption?,
    onSelect: (VideoFormatOption) -> Unit
) {
    val tokens = LocalVfTokens.current
    GlassCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Quality & Format",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.title
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                formats.forEach { fmt ->
                    val isSelected = selected?.id == fmt.id && selected.type == fmt.type
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .width(96.dp)
                            .clip(shape)
                            .background(
                                if (isSelected) tokens.accent.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = if (tokens.isDark) 0.06f else 0.40f)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) tokens.accent
                                else Color.White.copy(alpha = if (tokens.isDark) 0.14f else 0.35f),
                                shape = shape
                            )
                            .clickable { onSelect(fmt) }
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (fmt.isAudio) Icons.Rounded.MusicNote else Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = if (isSelected) tokens.accent else tokens.body,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = fmt.label,
                            color = if (isSelected) tokens.accent else tokens.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = formatBytes(fmt.fileSizeBytes).ifBlank { fmt.ext.uppercase() },
                            color = tokens.muted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressCard(
    state: DownloadState,
    onCancel: () -> Unit,
    onOpen: (String) -> Unit
) {
    val tokens = LocalVfTokens.current
    GlassCard(
        accentTint = when {
            state.error != null -> tokens.danger
            state.savedUri != null -> GlassTokens.Success
            else -> tokens.accent
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.savedUri != null) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GlassTokens.Success)
                    } else if (state.error != null) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = tokens.danger)
                    }
                    Text(
                        text = when {
                            state.savedUri != null -> "Saved to device!"
                            state.error != null -> "Download failed"
                            else -> "Downloading… ${state.progress.toInt()}%"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.isRunning) {
                    Text(
                        text = "Cancel",
                        color = tokens.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onCancel)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else if (state.savedUri != null) {
                    Text(
                        text = "Open",
                        color = tokens.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpen(state.savedUri) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = state.error ?: state.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.error != null) tokens.title else tokens.muted,
                maxLines = if (state.error != null) 8 else 2,
                overflow = TextOverflow.Ellipsis
            )

            if (state.isRunning) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = tokens.accent,
                    trackColor = tokens.muted.copy(alpha = 0.2f)
                )
                if (state.etaSeconds > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "ETA: ${formatDuration(state.etaSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.muted
                    )
                }
            }
        }
    }
}
