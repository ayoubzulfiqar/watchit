package com.ayoubzulfiqar.watchit.presentation.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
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
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.settings.FloatingButtonMode
import com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList
import com.ayoubzulfiqar.watchit.player.CyberPlayerPage
import com.ayoubzulfiqar.watchit.player.PageLoadError
import com.ayoubzulfiqar.watchit.player.PlatformMediaHandler
import com.ayoubzulfiqar.watchit.player.PlatformWebPlayer
import com.ayoubzulfiqar.watchit.player.ShieldEvent
import com.ayoubzulfiqar.watchit.player.WebPlayerController
import com.ayoubzulfiqar.watchit.presentation.components.AddSiteDialog
import com.ayoubzulfiqar.watchit.presentation.components.FloatingControlBar
import com.ayoubzulfiqar.watchit.presentation.components.PlatformBackHandler
import com.ayoubzulfiqar.watchit.presentation.components.ShieldStatsModal
import com.ayoubzulfiqar.watchit.presentation.components.StreamDownloadModal
import com.ayoubzulfiqar.watchit.presentation.screens.downloads.DownloadsView
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.Formatters
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch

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
        val clipboardManager = LocalClipboardManager.current
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val theme = WatchItTheme.colors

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
        var canGoBack by remember { mutableStateOf(false) }
        var canGoForward by remember { mutableStateOf(false) }
        var isDesktopMode by remember(site) {
            mutableStateOf(site?.userAgentType == UserAgentType.DESKTOP || AppSettings.defaultUserAgentMode == UserAgentType.DESKTOP)
        }
        var showShieldStats by remember { mutableStateOf(false) }
        var showDownloadsOverlay by remember { mutableStateOf(false) }
        var showStreamSheet by remember { mutableStateOf(false) }
        var showBookmarkDialog by remember { mutableStateOf(false) }
        val detectedStreams = remember { mutableStateListOf<MediaStreamInfo>() }
        val blockedHosts = remember { mutableStateMapOf<String, Int>() }
        var cosmeticRemoved by remember { mutableIntStateOf(0) }
        var pageError by remember { mutableStateOf<PageLoadError?>(null) }
        var streamHintShown by remember { mutableStateOf(false) }
        val activeDownloads by DownloadRepository.activeCount.collectAsState()

        // Everything the shield stopped on this page (network, navigation, popups, downloads).
        val blockedCount = blockedHosts.values.sum()

        var currentUrl by remember { mutableStateOf(initialUrl ?: site?.url ?: "") }
        var currentTitle by remember { mutableStateOf(site?.name ?: "WatchIt Player") }

        val snifferMode = AppSettings.floatingSnifferButton
        val showStreamButton = when (snifferMode) {
            FloatingButtonMode.HIDDEN -> false
            FloatingButtonMode.ALWAYS -> true
            FloatingButtonMode.ONLY_WHEN_STREAM_FOUND -> detectedStreams.isNotEmpty()
        }

        fun toast(message: String) {
            scope.launch { snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short) }
        }

        fun pageKey(url: String): String = url.substringBefore('#')

        val onStreamDetected: (MediaStreamInfo) -> Unit = { stream ->
            if (AppSettings.isAutoSniffEnabled &&
                !ShieldFilterList.isBlockedHost(stream.host) &&
                detectedStreams.none { it.url == stream.url }
            ) {
                detectedStreams.add(0, stream)
                while (detectedStreams.size > MAX_TRACKED_STREAMS) {
                    detectedStreams.removeAt(detectedStreams.size - 1)
                }
                if (!streamHintShown && snifferMode != FloatingButtonMode.HIDDEN) {
                    streamHintShown = true
                    toast("Stream captured. Tap the green pill to download or play it.")
                }
            }
        }

        fun enqueueDownload(stream: MediaStreamInfo) {
            if (stream.isDash) {
                toast("DASH manifests can't be downloaded as a file. Use an external player.")
                return
            }
            if (DownloadRepository.hasActiveTaskForUrl(stream.url)) {
                toast("This stream is already downloading.")
                return
            }
            val ext = stream.suggestedExtension
            val base = Formatters.safeFileName(stream.title.ifBlank { site?.name ?: "video" }, 64)
            val fileName = if (base.lowercase().endsWith(".$ext")) base else "$base.$ext"
            DownloadRepository.enqueue(
                url = stream.url,
                fileName = fileName,
                referer = currentUrl,
                mimeType = stream.mimeType
            )
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = "Download started: $fileName",
                    actionLabel = "VIEW",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) showDownloadsOverlay = true
            }
        }

        fun playInCyberPlayer(stream: MediaStreamInfo) {
            val ctrl = controller
            if (ctrl == null) {
                toast("Player is not ready yet.")
                return
            }
            val argb = theme.primary.toArgb()
            val hex = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()
            ctrl.loadHtml(CyberPlayerPage.build(stream, hex), currentUrl.ifBlank { site?.url ?: "https://localhost/" })
            showStreamSheet = false
        }

        fun playExternally(stream: MediaStreamInfo) {
            val ok = PlatformMediaHandler.openExternalUrl(stream.url, stream.mimeType ?: "video/*", currentUrl)
            if (!ok) toast("No external player found for this stream.")
            else showStreamSheet = false
        }

        // Hardware / gesture Back: close overlays first, then web history, then leave the player.
        PlatformBackHandler(enabled = true) {
            when {
                showStreamSheet -> showStreamSheet = false
                showShieldStats -> showShieldStats = false
                controller?.goBack() == true -> Unit
                else -> navigator.pop()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.background)
        ) {
            if (site != null) {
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
                        if (pageKey(url) != pageKey(currentUrl)) {
                            detectedStreams.clear()
                            blockedHosts.clear()
                            cosmeticRemoved = 0
                            streamHintShown = false
                            currentTitle = ""
                        }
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
                    onBlockedCountChanged = { /* per-page count is derived from shield events */ },
                    canGoBackState = { canGoBack = it },
                    canGoForwardState = { canGoForward = it },
                    controllerRef = { controller = it },
                    onMediaDetected = onStreamDetected,
                    onPlaybackProgress = { fraction ->
                        historyRepository.updateProgress(currentUrl, fraction)
                    },
                    onShieldEvent = { event ->
                        if (event.kind == ShieldEvent.Kind.COSMETIC_REMOVED) {
                            cosmeticRemoved += event.count
                        } else if (event.host.isNotBlank()) {
                            blockedHosts[event.host] = (blockedHosts[event.host] ?: 0) + event.count
                        }
                    },
                    onPageError = { pageError = it }
                )

                pageError?.let { error ->
                    PageErrorOverlay(
                        error = error,
                        onRetry = {
                            pageError = null
                            controller?.reload()
                        },
                        onOpenInBrowser = {
                            if (!PlatformMediaHandler.openInBrowser(error.url.ifBlank { currentUrl })) toast("Could not open a browser.")
                        },
                        onDismiss = { pageError = null },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }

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
                        progress = { progress / 100f },
                        color = theme.primary,
                        trackColor = theme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 72.dp)
                )

                FloatingControlBar(
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isDesktopMode = isDesktopMode,
                    isImmersiveMode = controller?.isImmersiveMode() == true,
                    blockedCount = blockedCount,
                    activeDownloadCount = activeDownloads,
                    showStreamButton = showStreamButton,
                    streamCount = detectedStreams.size,
                    currentUrl = currentUrl,
                    onBack = {
                        val handled = controller?.goBack() == true
                        if (!handled && navigator.canPop) navigator.pop()
                    },
                    onForward = { controller?.goForward() },
                    onReload = { controller?.reload() },
                    onToggleDesktop = { isDesktopMode = !isDesktopMode },
                    onToggleImmersive = { controller?.toggleImmersiveMode() },
                    onShowShieldStats = { showShieldStats = true },
                    onShowDownloads = { showDownloadsOverlay = true },
                    onDownloadStream = { showStreamSheet = true },
                    onCopyLink = {
                        clipboardManager.setText(AnnotatedString(currentUrl))
                        toast("Link copied")
                    },
                    onShareLink = {
                        if (!PlatformMediaHandler.shareText(currentUrl, currentTitle)) {
                            clipboardManager.setText(AnnotatedString(currentUrl))
                            toast("Sharing unavailable. Link copied instead.")
                        }
                    },
                    onOpenInBrowser = {
                        if (!PlatformMediaHandler.openInBrowser(currentUrl)) toast("Could not open a browser.")
                    },
                    onBookmarkPage = { showBookmarkDialog = true },
                    onRescanStreams = {
                        controller?.rescanMedia()
                        showStreamSheet = true
                    },
                    onClose = { if (navigator.canPop) navigator.pop() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                )

                if (showShieldStats) {
                    ShieldStatsModal(
                        site = site,
                        blockedCount = blockedCount,
                        blockedHosts = blockedHosts.toMap(),
                        cosmeticRemoved = cosmeticRemoved,
                        onAllowHost = { host ->
                            AppSettings.allowlistHost(host)
                            blockedHosts.remove(host)
                            showShieldStats = false
                            toast("Allowed $host. Reloading page.")
                            controller?.reload()
                        },
                        onDismiss = { showShieldStats = false }
                    )
                }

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

                if (showBookmarkDialog) {
                    AddSiteDialog(
                        onDismiss = { showBookmarkDialog = false },
                        onAdd = { newSite ->
                            siteRepository.addCustomSite(newSite)
                            toast("Saved ${newSite.name} to your catalog")
                        },
                        initialUrl = currentUrl,
                        initialName = currentTitle.takeIf { it.isNotBlank() && it != site.name } ?: "",
                        categorySuggestions = siteRepository.getKnownCategories()
                    )
                }

                if (showStreamSheet) {
                    StreamDownloadModal(
                        streams = detectedStreams.toList(),
                        defaultPlayerMode = AppSettings.defaultPlayerMode,
                        onDismiss = { showStreamSheet = false },
                        onDownload = { stream ->
                            enqueueDownload(stream)
                            showStreamSheet = false
                        },
                        onPlayInApp = { stream -> playInCyberPlayer(stream) },
                        onPlayExternal = { stream -> playExternally(stream) },
                        onCopyUrl = { stream ->
                            clipboardManager.setText(AnnotatedString(stream.url))
                            toast("Stream URL copied")
                        },
                        onRescan = {
                            controller?.rescanMedia()
                            toast("Scanning page for streams...")
                        },
                        onClearAll = { detectedStreams.clear() }
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Website configuration not found.", color = theme.textPrimary, fontSize = 16.sp)
                        TextButton(onClick = { if (navigator.canPop) navigator.pop() }) {
                            Text("Go back", color = theme.primary)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val MAX_TRACKED_STREAMS = 30
    }
}

@Composable
private fun PageErrorOverlay(
    error: PageLoadError,
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = WatchItTheme.colors
    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(theme.surface)
            .border(1.dp, theme.accentPink.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(CyberIcons.Error, contentDescription = null, tint = theme.accentPink, modifier = Modifier.size(40.dp))
        Text("Page could not be loaded", color = theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(error.description, color = theme.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        if (error.url.isNotBlank()) {
            Text(Formatters.shortUrl(error.url, 70), color = theme.textMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(CyberIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenInBrowser,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(CyberIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Browser", fontWeight = FontWeight.Bold)
            }
        }
        TextButton(onClick = onDismiss) {
            Text("Dismiss", color = theme.textMuted, fontSize = 12.sp)
        }
    }
}
