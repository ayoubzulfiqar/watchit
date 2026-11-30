package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.Formatters

@Composable
fun FloatingControlBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isDesktopMode: Boolean,
    isImmersiveMode: Boolean = false,
    blockedCount: Int,
    activeDownloadCount: Int = 0,
    showStreamButton: Boolean = false,
    streamCount: Int = 0,
    currentUrl: String = "",
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleImmersive: () -> Unit = {},
    onShowShieldStats: () -> Unit,
    onShowDownloads: () -> Unit = {},
    onDownloadStream: () -> Unit = {},
    onCopyLink: () -> Unit = {},
    onShareLink: () -> Unit = {},
    onOpenInBrowser: () -> Unit = {},
    onBookmarkPage: () -> Unit = {},
    onRescanStreams: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCollapsed by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val theme = WatchItTheme.colors

    val barBackground = (if (theme.isDark) theme.background else theme.surface).copy(alpha = 0.82f)
    val barBorder = theme.border.copy(alpha = 0.9f)

    Box(
        modifier = modifier
            .widthIn(max = 520.dp) // Responsive: prevents over-stretching on tablets and desktops
            .clip(RoundedCornerShape(24.dp))
            .background(barBackground)
            .border(1.dp, barBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (isCollapsed) {
            // Minimal collapsed pill: Back, [Stream], Expand, and Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(CyberIcons.ArrowBack, contentDescription = "Back", tint = theme.primary, modifier = Modifier.size(18.dp))
                }

                if (showStreamButton) {
                    IconButton(onClick = onDownloadStream, modifier = Modifier.size(48.dp)) {
                        Icon(CyberIcons.Download, contentDescription = "Streams", tint = theme.accentGreen, modifier = Modifier.size(18.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.surfaceHigh.copy(alpha = 0.7f))
                        .clickable { isCollapsed = false }
                        .height(44.dp)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "•••", color = theme.primary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }

                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(CyberIcons.Close, contentDescription = "Close", tint = theme.accentPink, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                // Back button (Always responsive: navigates web history or pops to home)
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = CyberIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) theme.primary else theme.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onForward, enabled = canGoForward, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = CyberIcons.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (canGoForward) theme.primary else theme.textMuted.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onReload, modifier = Modifier.size(48.dp)) {
                    Icon(CyberIcons.Refresh, contentDescription = "Reload", tint = theme.textPrimary, modifier = Modifier.size(18.dp))
                }

                // Desktop / Mobile UA Switcher Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDesktopMode) theme.secondary.copy(alpha = 0.35f) else theme.surfaceHigh.copy(alpha = 0.7f))
                        .border(1.dp, if (isDesktopMode) theme.secondary else theme.border, RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleDesktop)
                        .height(44.dp)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDesktopMode) "PC" else "MOB",
                        color = if (isDesktopMode) theme.secondary else theme.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Immersive / Fullscreen Toggle (Hides status & navigation bars)
                IconButton(onClick = onToggleImmersive, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (isImmersiveMode) CyberIcons.FullscreenExit else CyberIcons.Fullscreen,
                        contentDescription = if (isImmersiveMode) "Exit Immersive" else "Immersive Mode",
                        tint = if (isImmersiveMode) theme.primary else theme.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Shield Stats Pill
                CounterPill(
                    icon = CyberIcons.Shield,
                    text = "$blockedCount",
                    accent = theme.accentGreen,
                    strong = false,
                    contentDescription = "Shield",
                    onClick = onShowShieldStats
                )

                // Stream capture pill
                if (showStreamButton) {
                    CounterPill(
                        icon = CyberIcons.Download,
                        text = if (streamCount > 0) "$streamCount" else "DL",
                        accent = theme.accentGreen,
                        strong = streamCount > 0,
                        contentDescription = "Captured streams",
                        onClick = onDownloadStream
                    )
                }

                // Active Downloads Pill
                if (activeDownloadCount > 0) {
                    CounterPill(
                        icon = CyberIcons.Download,
                        text = "$activeDownloadCount",
                        accent = theme.primary,
                        strong = false,
                        contentDescription = "Active Downloads",
                        onClick = onShowDownloads
                    )
                }

                // More menu
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(CyberIcons.MoreVert, contentDescription = "More", tint = theme.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(theme.surface)
                    ) {
                        if (currentUrl.isNotBlank()) {
                            Text(
                                text = Formatters.shortUrl(currentUrl, 48),
                                color = theme.textMuted,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = theme.borderSubtle)
                        }
                        MenuEntry("Copy link", CyberIcons.ContentCopy) { showMenu = false; onCopyLink() }
                        MenuEntry("Share link", CyberIcons.Share) { showMenu = false; onShareLink() }
                        MenuEntry("Open in browser", CyberIcons.OpenInNew) { showMenu = false; onOpenInBrowser() }
                        MenuEntry("Save page as site", CyberIcons.BookmarkAdd) { showMenu = false; onBookmarkPage() }
                        MenuEntry("Scan for streams", CyberIcons.Search) { showMenu = false; onRescanStreams() }
                        MenuEntry("Downloads", CyberIcons.Download) { showMenu = false; onShowDownloads() }
                        HorizontalDivider(color = theme.borderSubtle)
                        MenuEntry("Collapse bar", CyberIcons.FullscreenExit) { showMenu = false; isCollapsed = true }
                    }
                }

                // Close / Exit
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(CyberIcons.Close, contentDescription = "Close", tint = theme.accentPink, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun MenuEntry(label: String, icon: ImageVector, onClick: () -> Unit) {
    val theme = WatchItTheme.colors
    DropdownMenuItem(
        text = { Text(label, color = theme.textPrimary, fontSize = 13.sp) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = theme.primary, modifier = Modifier.size(18.dp)) },
        onClick = onClick
    )
}

@Composable
private fun CounterPill(
    icon: ImageVector,
    text: String,
    accent: Color,
    strong: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = if (strong) 0.32f else 0.2f))
            .border(1.dp, accent.copy(alpha = if (strong) 0.9f else 0.4f), CircleShape)
            .clickable(onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = accent, modifier = Modifier.size(12.dp))
            Text(text = text, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
