package com.ayoubzulfiqar.watchit.presentation.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.player.PlatformWebPlayer
import com.ayoubzulfiqar.watchit.player.WebPlayerController
import com.ayoubzulfiqar.watchit.presentation.components.FloatingControlBar
import com.ayoubzulfiqar.watchit.presentation.components.ShieldStatsModal
import com.ayoubzulfiqar.watchit.presentation.theme.CyberBackground
import com.ayoubzulfiqar.watchit.presentation.theme.CyberCyan

data class PlayerScreen(
    val siteId: String,
    val initialUrl: String? = null
) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val siteRepository = remember { SiteRepository() }
        val historyRepository = remember { HistoryRepository() }

        val site = remember(siteId) { siteRepository.getSiteById(siteId) }

        var controller by remember { mutableStateOf<WebPlayerController?>(null) }
        var progress by remember { mutableIntStateOf(0) }
        var blockedCount by remember { mutableIntStateOf(0) }
        var canGoBack by remember { mutableStateOf(false) }
        var canGoForward by remember { mutableStateOf(false) }
        var isDesktopMode by remember { mutableStateOf(false) }
        var showShieldStats by remember { mutableStateOf(false) }

        var currentUrl by remember { mutableStateOf(initialUrl ?: site?.url ?: "") }
        var currentTitle by remember { mutableStateOf(site?.name ?: "WatchIt Player") }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CyberBackground)
        ) {
            if (site != null) {
                // Main Embedded Player
                PlatformWebPlayer(
                    site = site,
                    initialUrl = initialUrl ?: site.url,
                    modifier = Modifier.fillMaxSize(),
                    isDesktopMode = isDesktopMode,
                    onTitleChanged = { title ->
                        currentTitle = title
                        historyRepository.recordWatch(
                            siteId = site.id,
                            siteName = site.name,
                            title = title,
                            url = currentUrl,
                            faviconUrl = site.effectiveFaviconUrl
                        )
                    },
                    onUrlChanged = { url ->
                        currentUrl = url
                        historyRepository.recordWatch(
                            siteId = site.id,
                            siteName = site.name,
                            title = currentTitle,
                            url = url,
                            faviconUrl = site.effectiveFaviconUrl
                        )
                    },
                    onProgressChanged = { progress = it },
                    onBlockedCountChanged = { blockedCount = it },
                    canGoBackState = { canGoBack = it },
                    canGoForwardState = { canGoForward = it },
                    controllerRef = { controller = it }
                )

                // Top Glowing Progress Bar
                AnimatedVisibility(
                    visible = progress in 1..99,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    LinearProgressIndicator(
                        progress = progress / 100f,
                        color = CyberCyan,
                        trackColor = CyberBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }

                // Floating Controls Overlay (Docked Bottom Center)
                FloatingControlBar(
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isDesktopMode = isDesktopMode,
                    blockedCount = blockedCount,
                    onBack = { controller?.goBack() },
                    onForward = { controller?.goForward() },
                    onReload = { controller?.reload() },
                    onToggleDesktop = { isDesktopMode = !isDesktopMode },
                    onShowShieldStats = { showShieldStats = true },
                    onClose = { navigator.pop() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                )

                // Shield Stats Modal
                if (showShieldStats) {
                    ShieldStatsModal(
                        site = site,
                        blockedCount = blockedCount,
                        onDismiss = { showShieldStats = false }
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Error: Website configuration not found.", color = CyberCyan, fontSize = 16.sp)
                }
            }
        }
    }
}
