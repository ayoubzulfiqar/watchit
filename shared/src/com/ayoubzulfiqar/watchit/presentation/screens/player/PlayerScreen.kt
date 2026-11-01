package com.ayoubzulfiqar.watchit.presentation.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.MediaStreamInfo
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.player.PlatformWebPlayer
import com.ayoubzulfiqar.watchit.player.WebPlayerController
import com.ayoubzulfiqar.watchit.presentation.components.FloatingControlBar
import com.ayoubzulfiqar.watchit.presentation.components.PlatformBackHandler
import com.ayoubzulfiqar.watchit.presentation.components.ShieldStatsModal
import com.ayoubzulfiqar.watchit.presentation.components.StreamDownloadModal
import com.ayoubzulfiqar.watchit.presentation.screens.downloads.DownloadsView
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

data class PlayerScreen(
    val siteId: String,
    val initialUrl: String? = null
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val siteRepository = remember { SiteRepository() }
        val historyRepository = remember { HistoryRepository() }

        val site = remember(siteId, initialUrl) {
            siteRepository.getSiteById(siteId) ?: if (!initialUrl.isNullOrBlank()) {
                val domain = SiteConfig.extractDomain(initialUrl)
                SiteConfig(
                    id = siteId,
                    name = domain.substringBefore(".").replaceFirstChar { it.uppercase() }.ifBlank { "Custom Web" },
                    url = initialUrl,
                    domain = domain,
                    category = SiteCategory.CUSTOM,
                    isCustom = true
                )
            } else null
        }

        var controller by remember { mutableStateOf<WebPlayerController?>(null) }
        var progress by remember { mutableIntStateOf(0) }
        var blockedCount by remember { mutableIntStateOf(0) }
        var canGoBack by remember { mutableStateOf(false) }
        var canGoForward by remember { mutableStateOf(false) }
        var isDesktopMode by remember(site) { mutableStateOf(site?.userAgentType == UserAgentType.DESKTOP) }
        var showShieldStats by remember { mutableStateOf(false) }
        var showDownloadsOverlay by remember { mutableStateOf(false) }
        var detectedStream by remember { mutableStateOf<MediaStreamInfo?>(null) }
        var showDownloadSheet by remember { mutableStateOf(false) }
        val activeDownloads by DownloadRepository.activeCount.collectAsState(0)

        var currentUrl by remember { mutableStateOf(initialUrl ?: site?.url ?: "") }
        var currentTitle by remember { mutableStateOf(site?.name ?: "WatchIt Player") }
        val theme = WatchItTheme.colors

        // Intercept hardware/gesture Back key: go back in WebView history if possible!
        PlatformBackHandler(enabled = true) {
            val handled = controller?.goBack() == true
            if (!handled) {
                navigator.pop()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.background)
        ) {
            if (site != null) {
                // Main Embedded Player fills the entire screen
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
                    controllerRef = { controller = it },
                    onMediaDetected = { stream ->
                        detectedStream = stream
                    }
                )

                // Top Glowing Progress Bar with statusBarsPadding
                AnimatedVisibility(
                    visible = progress in 1..99,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                ) {
                    LinearProgressIndicator(
                        progress = progress / 100f,
                        color = theme.primary,
                        trackColor = theme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }

                // Floating Controls Overlay (Docked safely ABOVE the Android system navigation bar)
                FloatingControlBar(
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isDesktopMode = isDesktopMode,
                    isImmersiveMode = controller?.isImmersiveMode() == true,
                    blockedCount = blockedCount,
                    activeDownloadCount = activeDownloads,
                    hasDetectedStream = detectedStream != null,
                    onBack = {
                        val handled = controller?.goBack() == true
                        if (!handled) {
                            if (navigator.canPop) navigator.pop()
                        }
                    },
                    onForward = { controller?.goForward() },
                    onReload = { controller?.reload() },
                    onToggleDesktop = { isDesktopMode = !isDesktopMode },
                    onToggleImmersive = { controller?.toggleImmersiveMode() },
                    onShowShieldStats = { showShieldStats = true },
                    onShowDownloads = { showDownloadsOverlay = true },
                    onDownloadStream = { showDownloadSheet = true },
                    onClose = { if (navigator.canPop) navigator.pop() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding() // Crucial: lifts floating controls above system navigation buttons!
                        .padding(bottom = 16.dp)
                )

                // Shield Stats Modal
                if (showShieldStats) {
                    ShieldStatsModal(
                        site = site,
                        blockedCount = blockedCount,
                        onDismiss = { showShieldStats = false }
                    )
                }

                // In-player full-screen Downloads modal (keeps player loaded without resetting page)
                if (showDownloadsOverlay) {
                    Dialog(
                        onDismissRequest = { showDownloadsOverlay = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(theme.background)
                        ) {
                            DownloadsView(onBack = { showDownloadsOverlay = false })
                        }
                    }
                }

                // Stream Download Sheet Modal
                if (showDownloadSheet && detectedStream != null) {
                    StreamDownloadModal(
                        stream = detectedStream!!,
                        onDismiss = { showDownloadSheet = false },
                        onConfirmDownload = {
                            val stream = detectedStream!!
                            val ext = when {
                                stream.mimeType?.contains("mp4", ignoreCase = true) == true -> "mp4"
                                stream.mimeType?.contains("webm", ignoreCase = true) == true -> "webm"
                                stream.mimeType?.contains("mpegurl", ignoreCase = true) == true || stream.url.contains(".m3u8") -> "m3u8"
                                else -> "mp4"
                            }
                            val cleanTitle = stream.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
                            val fileName = if (cleanTitle.endsWith(".$ext", ignoreCase = true)) cleanTitle else "$cleanTitle.$ext"
                            DownloadRepository.enqueue(
                                url = stream.url,
                                fileName = fileName,
                                referer = currentUrl,
                                mimeType = stream.mimeType
                            )
                            showDownloadSheet = false
                        }
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Error: Website configuration not found.", color = theme.primary, fontSize = 16.sp)
                }
            }
        }
    }
}

