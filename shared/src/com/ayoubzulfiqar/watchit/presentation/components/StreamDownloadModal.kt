package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.settings.PlayerMode
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.Formatters

/**
 * Bottom sheet listing every stream captured on the current page with per-stream actions.
 * The primary (highlighted) action follows the user's default player mode.
 */
@Composable
fun StreamDownloadModal(
    streams: List<MediaStreamInfo>,
    defaultPlayerMode: PlayerMode,
    onDismiss: () -> Unit,
    onDownload: (MediaStreamInfo) -> Unit,
    onPlayInApp: (MediaStreamInfo) -> Unit,
    onPlayExternal: (MediaStreamInfo) -> Unit,
    onCopyUrl: (MediaStreamInfo) -> Unit,
    onRescan: () -> Unit,
    onClearAll: () -> Unit
) {
    val theme = WatchItTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(theme.surface)
                .border(1.5.dp, theme.accentGreen, RoundedCornerShape(24.dp))
                // Consume taps inside the sheet so they never fall through to the scrim.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(theme.accentGreen.copy(alpha = 0.2f))
                                .border(1.dp, theme.accentGreen, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CyberIcons.Movie,
                                contentDescription = null,
                                tint = theme.accentGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (streams.isEmpty()) "NO STREAMS YET" else "${streams.size} STREAM${if (streams.size == 1) "" else "S"} CAPTURED",
                                color = theme.accentGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = when (defaultPlayerMode) {
                                    PlayerMode.IN_APP_CYBER -> "Primary action: CyberPlayer"
                                    PlayerMode.EXTERNAL_APP -> "Primary action: External player"
                                    PlayerMode.WEBVIEW_EMBEDDED -> "Primary action: Download"
                                },
                                color = theme.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRescan, modifier = Modifier.size(32.dp)) {
                            Icon(CyberIcons.Refresh, contentDescription = "Rescan page", tint = theme.primary, modifier = Modifier.size(18.dp))
                        }
                        if (streams.isNotEmpty()) {
                            IconButton(onClick = onClearAll, modifier = Modifier.size(32.dp)) {
                                Icon(CyberIcons.Delete, contentDescription = "Clear list", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(CyberIcons.Close, contentDescription = "Close", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (streams.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.surfaceVariant)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Play a video on the page and its stream will show up here.",
                            color = theme.textSecondary,
                            fontSize = 12.5.sp
                        )
                        OutlinedButton(
                            onClick = onRescan,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(CyberIcons.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan page now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(streams, key = { it.url }) { stream ->
                            StreamRow(
                                stream = stream,
                                defaultPlayerMode = defaultPlayerMode,
                                onDownload = { onDownload(stream) },
                                onPlayInApp = { onPlayInApp(stream) },
                                onPlayExternal = { onPlayExternal(stream) },
                                onCopyUrl = { onCopyUrl(stream) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamRow(
    stream: MediaStreamInfo,
    defaultPlayerMode: PlayerMode,
    onDownload: () -> Unit,
    onPlayInApp: () -> Unit,
    onPlayExternal: () -> Unit,
    onCopyUrl: () -> Unit
) {
    val theme = WatchItTheme.colors
    val canDownload = !stream.isDash

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.surfaceVariant)
            .border(1.dp, theme.border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stream.formatLabel,
                color = theme.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.primary.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            if (stream.isSegmented) {
                Text(
                    text = "SEGMENTED",
                    color = theme.secondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.secondary.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                text = stream.host,
                color = theme.textMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = stream.title,
            color = theme.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = Formatters.shortUrl(stream.url, 90),
            color = theme.textMuted,
            fontSize = 10.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (!canDownload) {
            Text(
                text = "DASH manifests can't be saved as one file. Play them in the CyberPlayer or an external player.",
                color = theme.accentAmber,
                fontSize = 10.5.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StreamActionButton(
                label = "Download",
                icon = CyberIcons.Download,
                primary = defaultPlayerMode == PlayerMode.WEBVIEW_EMBEDDED,
                enabled = canDownload,
                accent = theme.accentGreen,
                onAccent = theme.onAccentGreen,
                onClick = onDownload,
                modifier = Modifier.weight(1f)
            )
            StreamActionButton(
                label = "CyberPlayer",
                icon = CyberIcons.PlayArrow,
                primary = defaultPlayerMode == PlayerMode.IN_APP_CYBER,
                enabled = true,
                accent = theme.primary,
                onAccent = theme.onPrimary,
                onClick = onPlayInApp,
                modifier = Modifier.weight(1f)
            )
            StreamActionButton(
                label = "External",
                icon = CyberIcons.Cast,
                primary = defaultPlayerMode == PlayerMode.EXTERNAL_APP,
                enabled = true,
                accent = theme.secondary,
                onAccent = theme.onSecondary,
                onClick = onPlayExternal,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onCopyUrl,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surfaceHigh)
            ) {
                Icon(CyberIcons.ContentCopy, contentDescription = "Copy URL", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StreamActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    enabled: Boolean,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = WatchItTheme.colors
    val bg = when {
        !enabled -> theme.surfaceHigh.copy(alpha = 0.5f)
        primary -> accent
        else -> accent.copy(alpha = 0.14f)
    }
    val fg = when {
        !enabled -> theme.textMuted
        primary -> onAccent
        else -> accent
    }
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, if (enabled) accent.copy(alpha = if (primary) 1f else 0.5f) else theme.border, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
