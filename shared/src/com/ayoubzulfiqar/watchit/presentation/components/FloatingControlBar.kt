package com.ayoubzulfiqar.watchit.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.ayoubzulfiqar.watchit.presentation.theme.*

@Composable
fun FloatingControlBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isDesktopMode: Boolean,
    isImmersiveMode: Boolean = false,
    blockedCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleImmersive: () -> Unit = {},
    onShowShieldStats: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCollapsed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(CyberSurface.copy(alpha = 0.94f))
            .border(1.dp, CyberBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (isCollapsed) {
            // Minimal collapsed pill: Just Back, Expand, and Close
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
                        tint = CyberCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CyberSurfaceHigh)
                        .clickable { isCollapsed = false }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "•••",
                        color = CyberCyan,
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
                        tint = CyberPink,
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
                        tint = if (canGoBack) CyberCyan else CyberTextPrimary,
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
                        tint = if (canGoForward) CyberCyan else CyberTextMuted,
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
                        tint = CyberTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Desktop / Mobile UA Switcher Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDesktopMode) CyberPurple.copy(alpha = 0.25f) else CyberSurfaceHigh)
                        .border(1.dp, if (isDesktopMode) CyberPurple else CyberBorder, RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleDesktop)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDesktopMode) "PC" else "MOB",
                        color = if (isDesktopMode) CyberPurple else CyberTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Immersive / Fullscreen Toggle (Hides Android status & navigation bars)
                IconButton(
                    onClick = onToggleImmersive,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isImmersiveMode) CyberIcons.FullscreenExit else CyberIcons.Fullscreen,
                        contentDescription = if (isImmersiveMode) "Exit Immersive" else "Immersive Mode",
                        tint = if (isImmersiveMode) CyberCyan else CyberTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Shield Stats Pill
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CyberGreen.copy(alpha = 0.15f))
                        .border(1.dp, CyberGreen.copy(alpha = 0.3f), CircleShape)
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
                            tint = CyberGreen,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$blockedCount",
                            color = CyberGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Collapse pill button
                IconButton(
                    onClick = { isCollapsed = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Text(
                        text = "▾",
                        color = CyberTextMuted,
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
                        tint = CyberPink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
