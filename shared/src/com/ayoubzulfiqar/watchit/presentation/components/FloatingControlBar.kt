package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

@Composable
fun FloatingControlBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isDesktopMode: Boolean,
    isImmersiveMode: Boolean = false,
    blockedCount: Int,
    activeDownloadCount: Int = 0,
    hasDetectedStream: Boolean = false,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleImmersive: () -> Unit = {},
    onShowShieldStats: () -> Unit,
    onShowDownloads: () -> Unit = {},
    onDownloadStream: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCollapsed by remember { mutableStateOf(false) }
    val theme = WatchItTheme.colors

    val barBackground = Color.Black.copy(alpha = 0.35f)
    val barBorder = Color.White.copy(alpha = 0.18f)

    Box(
        modifier = modifier
            .widthIn(max = 480.dp) // Responsive: prevents over-stretching on tablets and desktops
            .clip(RoundedCornerShape(24.dp))
            .background(barBackground)
            .border(1.dp, barBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (isCollapsed) {
            // Minimal collapsed pill: Back, [DL if stream detected], Expand, and Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = theme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (hasDetectedStream) {
                    IconButton(
                        onClick = onDownloadStream,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Download,
                            contentDescription = "Download Video",
                            tint = theme.accentGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { isCollapsed = false }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "•••",
                        color = theme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.Close,
                        contentDescription = "Close",
                        tint = theme.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            // Full expanded control bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Back button (Always responsive: navigates web history or pops to home)
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) theme.primary else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Forward
                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (canGoForward) theme.primary else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Reload
                IconButton(
                    onClick = onReload,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.Refresh,
                        contentDescription = "Reload",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Desktop / Mobile UA Switcher Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDesktopMode) theme.secondary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f))
                        .border(1.dp, if (isDesktopMode) theme.secondary else Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleDesktop)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDesktopMode) "PC" else "MOB",
                        color = if (isDesktopMode) theme.secondary else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Immersive / Fullscreen Toggle (Hides status & navigation bars)
                IconButton(
                    onClick = onToggleImmersive,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isImmersiveMode) CyberIcons.FullscreenExit else CyberIcons.Fullscreen,
                        contentDescription = if (isImmersiveMode) "Exit Immersive" else "Immersive Mode",
                        tint = if (isImmersiveMode) theme.primary else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Shield Stats Pill
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(theme.accentGreen.copy(alpha = 0.2f))
                        .border(1.dp, theme.accentGreen.copy(alpha = 0.4f), CircleShape)
                        .clickable(onClick = onShowShieldStats)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Shield,
                            contentDescription = "Shield",
                            tint = theme.accentGreen,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$blockedCount",
                            color = theme.accentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Stream Download Pill (Clean, in-bar video stream download trigger)
                if (hasDetectedStream) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(theme.accentGreen.copy(alpha = 0.28f))
                            .border(1.dp, theme.accentGreen.copy(alpha = 0.8f), CircleShape)
                            .clickable(onClick = onDownloadStream)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = CyberIcons.Download,
                                contentDescription = "Download Video",
                                tint = theme.accentGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "DL",
                                color = theme.accentGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Active Downloads Pill (shows active download count in player without leaving page)
                if (activeDownloadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(theme.primary.copy(alpha = 0.25f))
                            .border(1.dp, theme.primary.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onShowDownloads)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = CyberIcons.Download,
                                contentDescription = "Active Downloads",
                                tint = theme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "$activeDownloadCount",
                                color = theme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Collapse pill button
                IconButton(
                    onClick = { isCollapsed = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Text(
                        text = "▾",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                // Close / Exit
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.Close,
                        contentDescription = "Close",
                        tint = theme.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
