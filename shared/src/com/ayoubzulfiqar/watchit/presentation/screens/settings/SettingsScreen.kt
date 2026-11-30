package com.ayoubzulfiqar.watchit.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.data.local.rememberFilePicker
import com.ayoubzulfiqar.watchit.data.manager.CatalogSyncManager
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.data.shield.FilterListManager
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.domain.settings.AppInfo
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.settings.FloatingButtonMode
import com.ayoubzulfiqar.watchit.domain.settings.PlayerMode
import com.ayoubzulfiqar.watchit.domain.settings.ThemeMode
import com.ayoubzulfiqar.watchit.domain.shield.ShieldFilterList
import com.ayoubzulfiqar.watchit.presentation.components.JsonImportExportDialog
import com.ayoubzulfiqar.watchit.presentation.components.StatusBanner
import com.ayoubzulfiqar.watchit.presentation.screens.history.HistoryScreen
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.Formatters
import com.ayoubzulfiqar.watchit.resources.Res
import kotlinx.coroutines.launch

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    CATALOG("Catalog & Sync"),
    SHIELD("Shield & Privacy"),
    VIDEO("Video & Player"),
    DOWNLOADS("Downloads"),
    BROWSER("Browser & System")
}

class SettingsScreen : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val theme = WatchItTheme.colors
        val coroutineScope = rememberCoroutineScope()
        val clipboardManager = LocalClipboardManager.current

        val siteRepository = remember { SiteRepository() }
        val historyRepository = remember { HistoryRepository() }

        val sites by siteRepository.sitesFlow.collectAsState()
        val history by historyRepository.historyFlow.collectAsState()
        val downloadTasks by DownloadRepository.tasks.collectAsState()

        var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
        var remoteUrlInput by rememberSaveable { mutableStateOf(CatalogSyncManager.remoteUrl) }
        var localPathInput by rememberSaveable { mutableStateOf("") }
        var latencyResult by remember { mutableStateOf<String?>(null) }
        var isPinging by remember { mutableStateOf(false) }

        var showJsonDialog by remember { mutableStateOf(false) }
        var showAddMirrorDialog by remember { mutableStateOf(false) }
        var showRestoreDialog by remember { mutableStateOf(false) }
        var restoreInputText by rememberSaveable { mutableStateOf("") }
        var showClearConfirm by remember { mutableStateOf(false) }
        var showClearHistoryConfirm by remember { mutableStateOf(false) }
        var showClearDownloadsConfirm by remember { mutableStateOf(false) }

        val pickFile = rememberFilePicker { fileName, content ->
            CatalogSyncManager.importFromFileContent(fileName, content)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "SETTINGS & ENGINE",
                            color = theme.primary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { if (navigator.canPop) navigator.pop() }) {
                            Icon(CyberIcons.ArrowBack, contentDescription = "Back", tint = theme.primary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = theme.background)
                )
            },
            containerColor = theme.background,
            modifier = Modifier.navigationBarsPadding()
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedCategory.ordinal,
                    containerColor = theme.background,
                    contentColor = theme.primary,
                    edgePadding = 16.dp,
                    divider = {},
                    indicator = {}
                ) {
                    SettingsCategory.entries.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        Tab(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier
                                .padding(end = 8.dp, bottom = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) theme.primary else theme.surface)
                                .border(1.dp, if (isSelected) theme.primary else theme.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = cat.label,
                                color = if (isSelected) theme.onPrimary else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CatalogSyncManager.lastSyncMessage?.let { msg ->
                        StatusBanner(
                            message = msg,
                            isError = CatalogSyncManager.lastSyncIsError,
                            onDismiss = { CatalogSyncManager.clearMessage() }
                        )
                    }

                    // ==========================================
                    // 1. CATALOG & REMOTE SYNC
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.CATALOG) {
                        SettingsCard(title = "REMOTE JSON SYNC & MIRRORS", icon = CyberIcons.CloudDownload) {
                            Text(
                                text = "Auto-sync from GitHub raw, Gist, Google Drive, Dropbox, Pastebin or any direct HTTP link. Share links are auto-resolved to raw content.",
                                color = theme.textSecondary,
                                fontSize = 12.sp
                            )

                            OutlinedTextField(
                                value = remoteUrlInput,
                                onValueChange = { remoteUrlInput = it },
                                placeholder = { Text("https://raw.githubusercontent.com/.../sites.json", color = theme.textMuted, fontSize = 11.5.sp) },
                                leadingIcon = { Icon(CyberIcons.Link, contentDescription = null, tint = theme.primary, modifier = Modifier.size(16.dp)) },
                                trailingIcon = {
                                    if (remoteUrlInput.isNotEmpty()) {
                                        IconButton(onClick = { remoteUrlInput = "" }) {
                                            Icon(CyberIcons.Clear, contentDescription = "Clear", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = settingsFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        if (remoteUrlInput.isNotBlank()) {
                                            coroutineScope.launch {
                                                isPinging = true
                                                val res = AppSettings.testLatency(remoteUrlInput)
                                                isPinging = false
                                                latencyResult = if (res.isSuccess) {
                                                    "OK ${res.getOrNull()}ms"
                                                } else {
                                                    "Failed: ${res.exceptionOrNull()?.message?.take(32)}"
                                                }
                                            }
                                        }
                                    },
                                    enabled = remoteUrlInput.isNotBlank() && !isPinging,
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.textSecondary),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(if (isPinging) "Pinging..." else (latencyResult ?: "Test Latency"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Auto-sync on startup", color = theme.textPrimary, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = CatalogSyncManager.autoSyncOnLaunch,
                                        onCheckedChange = { CatalogSyncManager.updateAutoSync(it) },
                                        colors = settingsSwitchColors()
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    coroutineScope.launch { CatalogSyncManager.syncFromRemote(remoteUrlInput) }
                                },
                                enabled = !CatalogSyncManager.isSyncing && remoteUrlInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (CatalogSyncManager.isSyncing) {
                                    CircularProgressIndicator(color = theme.onPrimary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Syncing...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                } else {
                                    Icon(CyberIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("FETCH & SYNC CATALOG", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            if (CatalogSyncManager.lastRemoteSyncTime > 0L) {
                                Text(
                                    text = "Last remote sync: ${Formatters.relativeTime(CatalogSyncManager.lastRemoteSyncTime)}",
                                    color = theme.textMuted,
                                    fontSize = 11.sp
                                )
                            }

                            HorizontalDivider(color = theme.borderSubtle)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SAVED CATALOG MIRRORS", color = theme.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { showAddMirrorDialog = true }) {
                                    Text("+ Add Mirror", color = theme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "The primary mirror is used for auto-sync when no explicit URL is set.",
                                color = theme.textMuted,
                                fontSize = 11.sp
                            )

                            if (AppSettings.savedMirrors.isEmpty()) {
                                Text("No mirrors saved yet.", color = theme.textMuted, fontSize = 12.sp)
                            }

                            AppSettings.savedMirrors.forEach { mirror ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(theme.surfaceVariant)
                                        .border(1.dp, if (mirror.isPrimary) theme.primary else theme.borderSubtle, RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = mirror.name,
                                                    color = theme.textPrimary,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (mirror.isPrimary) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        "PRIMARY",
                                                        color = theme.onPrimary,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(theme.primary)
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(mirror.url, color = theme.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = if (mirror.lastSyncedTime > 0L) {
                                                    "Synced ${Formatters.relativeTime(mirror.lastSyncedTime)} • ${mirror.siteCount} sites"
                                                } else {
                                                    "Never synced"
                                                },
                                                color = if (mirror.lastSyncedTime > 0L) theme.accentGreen else theme.textMuted,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { AppSettings.setPrimaryMirror(mirror.id) },
                                                enabled = !mirror.isPrimary,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    CyberIcons.Star,
                                                    contentDescription = "Set as primary",
                                                    tint = if (mirror.isPrimary) theme.accentAmber else theme.textMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    remoteUrlInput = mirror.url
                                                    coroutineScope.launch { CatalogSyncManager.syncFromRemote(mirror.url) }
                                                },
                                                enabled = !CatalogSyncManager.isSyncing,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(CyberIcons.Refresh, contentDescription = "Sync", tint = theme.primary, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { AppSettings.deleteMirror(mirror.id) }, modifier = Modifier.size(30.dp)) {
                                                Icon(CyberIcons.Delete, contentDescription = "Delete", tint = theme.accentPink, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SettingsCard(title = "LOCAL STORAGE & FILES", icon = CyberIcons.FolderOpen) {
                            Button(
                                onClick = { pickFile() },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.primary),
                                border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(CyberIcons.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("PICK JSON FILE FROM DEVICE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            Text("Or enter a device file path:", color = theme.textMuted, fontSize = 11.5.sp)

                            OutlinedTextField(
                                value = localPathInput,
                                onValueChange = { localPathInput = it },
                                placeholder = { Text("/sdcard/Download/sites.json", color = theme.textMuted, fontSize = 11.5.sp) },
                                singleLine = true,
                                colors = settingsFieldColors(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            val commonPaths = remember { PlatformStorage.getCommonDownloadPaths() }
                            if (commonPaths.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    commonPaths.take(2).forEach { path ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(theme.surfaceVariant)
                                                .clickable { localPathInput = path }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(Formatters.shortUrl(path, 36), color = theme.textSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { CatalogSyncManager.importFromLocalPath(localPathInput) },
                                enabled = localPathInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.secondary, contentColor = theme.onSecondary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("LOAD FROM PATH", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        SettingsCard(title = "UNIFIED BACKUP & RESTORE", icon = CyberIcons.Code) {
                            Text(
                                text = "Export or restore everything: sites, favorites, watch history, mirrors and preferences in one JSON file.",
                                color = theme.textSecondary,
                                fontSize = 12.sp
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val backup = AppSettings.exportFullBackupJson()
                                        clipboardManager.setText(AnnotatedString(backup))
                                        CatalogSyncManager.postMessage("Full backup copied to clipboard (${Formatters.bytes(backup.length.toLong())}).")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.primary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Export Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { showRestoreDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.secondary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.secondary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Restore Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showJsonDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.textPrimary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open JSON Modal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        coroutineScope.launch {
                                            try {
                                                val bytes = Res.readBytes("files/sites.json")
                                                val json = bytes.decodeToString()
                                                if (json.isNotBlank() && json.trim() != "[]") {
                                                    val res = siteRepository.importJson(json)
                                                    CatalogSyncManager.postMessage("Reloaded bundled sites.json (${res.getOrNull() ?: 0} sites)")
                                                } else {
                                                    CatalogSyncManager.postMessage("The bundled sites.json is empty.", isError = true)
                                                }
                                            } catch (e: Exception) {
                                                CatalogSyncManager.postMessage("Failed: ${e.message}", isError = true)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceVariant, contentColor = theme.textPrimary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reload Bundled", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // ==========================================
                    // 2. SHIELD & PRIVACY
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.SHIELD) {
                        SettingsCard(title = "AD & TRACKER SHIELD ENGINE", icon = CyberIcons.Shield) {
                            SettingToggleRow(
                                title = "Global Ad & Pop-up Shield",
                                subtitle = "Block ${ShieldFilterList.blockedHostSuffixes.size}+ ad, tracker, miner and push-spam networks",
                                checked = AppSettings.isGlobalShieldEnabled,
                                onCheckedChange = { AppSettings.isGlobalShieldEnabled = it; AppSettings.persistSettings() }
                            )
                            SettingToggleRow(
                                title = "Aggressive Pop-up & Redirect Blocker",
                                subtitle = "Drop every cross-site navigation, pop-under, intent:// hijack and JS alert spam. Turn off to allow tapped external links.",
                                checked = AppSettings.isAggressivePopupBlocking,
                                onCheckedChange = { AppSettings.isAggressivePopupBlocking = it; AppSettings.persistSettings() }
                            )
                            SettingToggleRow(
                                title = "Cosmetic Clutter & Overlay Cleaner",
                                subtitle = "Hide anti-adblock modals, banners, cookie walls and floating covers",
                                checked = AppSettings.isCosmeticFiltering,
                                onCheckedChange = { AppSettings.isCosmeticFiltering = it; AppSettings.persistSettings() }
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.surfaceVariant)
                                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("TOTAL THREATS BLOCKED", color = theme.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${AppSettings.totalBlockedCounter} ads & trackers",
                                            color = theme.accentGreen,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    TextButton(onClick = { AppSettings.resetBlockedCounter() }) {
                                        Text("Reset", color = theme.accentPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        FilterListsCard(coroutineScope = coroutineScope)
                        CustomShieldRulesCard()
                    }

                    // ==========================================
                    // 3. VIDEO SNIFFER & STREAM PLAYER
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.VIDEO) {
                        SettingsCard(title = "VIDEO SNIFFER & STREAM PLAYER", icon = CyberIcons.PlayArrow) {
                            SettingToggleRow(
                                title = "Auto-Sniff Video Streams",
                                subtitle = "Detect direct .mp4/.webm files, HLS and DASH manifests automatically",
                                checked = AppSettings.isAutoSniffEnabled,
                                onCheckedChange = { AppSettings.isAutoSniffEnabled = it; AppSettings.persistSettings() }
                            )
                            SettingToggleRow(
                                title = "Autoplay videos",
                                subtitle = "Let pages start media without a tap (disable to save data)",
                                checked = AppSettings.autoPlayVideos,
                                onCheckedChange = { AppSettings.autoPlayVideos = it; AppSettings.persistSettings() }
                            )

                            OptionSelector(
                                label = "Primary action for captured streams:",
                                options = listOf(
                                    PlayerMode.IN_APP_CYBER to "CyberPlayer",
                                    PlayerMode.WEBVIEW_EMBEDDED to "Download",
                                    PlayerMode.EXTERNAL_APP to "External App"
                                ),
                                selected = AppSettings.defaultPlayerMode,
                                accent = theme.primary,
                                onAccent = theme.onPrimary,
                                onSelect = { AppSettings.defaultPlayerMode = it; AppSettings.persistSettings() }
                            )
                            Text(
                                text = "CyberPlayer opens the raw stream in a clutter-free in-app page. External hands it to VLC / MX Player.",
                                color = theme.textMuted,
                                fontSize = 11.sp
                            )

                            OptionSelector(
                                label = "Stream button in the player bar:",
                                options = listOf(
                                    FloatingButtonMode.ONLY_WHEN_STREAM_FOUND to "When Found",
                                    FloatingButtonMode.ALWAYS to "Always Show",
                                    FloatingButtonMode.HIDDEN to "Hidden"
                                ),
                                selected = AppSettings.floatingSnifferButton,
                                accent = theme.secondary,
                                onAccent = theme.onSecondary,
                                onSelect = { AppSettings.floatingSnifferButton = it; AppSettings.persistSettings() }
                            )

                            SettingToggleRow(
                                title = "Background Audio Playback",
                                subtitle = "Keep playing when the app is minimized or the screen locks",
                                checked = AppSettings.isBackgroundAudioEnabled,
                                onCheckedChange = { AppSettings.isBackgroundAudioEnabled = it; AppSettings.persistSettings() }
                            )
                        }
                    }

                    // ==========================================
                    // 4. DOWNLOAD MANAGER
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.DOWNLOADS) {
                        SettingsCard(title = "DOWNLOAD MANAGER PREFERENCES", icon = CyberIcons.Download) {
                            SettingToggleRow(
                                title = "Download over Wi-Fi only",
                                subtitle = "Transfers wait (paused) on mobile data and resume on Wi-Fi",
                                checked = AppSettings.downloadOverWifiOnly,
                                onCheckedChange = {
                                    AppSettings.downloadOverWifiOnly = it
                                    AppSettings.persistSettings()
                                    if (!it) DownloadRepository.resumeWaitingForNetwork()
                                }
                            )

                            OptionSelector(
                                label = "Max concurrent downloads:",
                                options = listOf(1, 2, 3, 5).map { it to "$it" },
                                selected = AppSettings.maxConcurrentDownloads,
                                accent = theme.primary,
                                onAccent = theme.onPrimary,
                                onSelect = { AppSettings.maxConcurrentDownloads = it; AppSettings.persistSettings() }
                            )

                            SettingToggleRow(
                                title = "Notify on Completion",
                                subtitle = "Post a notification when a download finishes",
                                checked = AppSettings.notifyOnCompletion,
                                onCheckedChange = { AppSettings.notifyOnCompletion = it; AppSettings.persistSettings() }
                            )

                            SettingToggleRow(
                                title = "Auto-Retry Failed Downloads",
                                subtitle = "Retry network errors with HTTP Range resume (up to 3 times)",
                                checked = AppSettings.autoRetryFailedDownloads,
                                onCheckedChange = { AppSettings.autoRetryFailedDownloads = it; AppSettings.persistSettings() }
                            )

                            HorizontalDivider(color = theme.borderSubtle)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Download folder", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = AppSettings.customDownloadDirectory.ifBlank { "Resolved on first download (Downloads/WatchIt when writable)" },
                                    color = theme.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Download records (${downloadTasks.size})", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showClearDownloadsConfirm = true }, enabled = downloadTasks.isNotEmpty()) {
                                    Text("Clear list", color = theme.accentPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // ==========================================
                    // 5. BROWSER & SYSTEM
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.BROWSER) {
                        SettingsCard(title = "BROWSER ENGINE & USER-AGENT", icon = CyberIcons.Settings) {
                            OptionSelector(
                                label = "Default User-Agent Mode:",
                                options = listOf(
                                    UserAgentType.MOBILE to "Mobile Chrome",
                                    UserAgentType.DESKTOP to "Desktop Chrome"
                                ),
                                selected = AppSettings.defaultUserAgentMode,
                                accent = theme.primary,
                                onAccent = theme.onPrimary,
                                onSelect = { AppSettings.defaultUserAgentMode = it; AppSettings.persistSettings() }
                            )

                            SettingToggleRow(
                                title = "JavaScript",
                                subtitle = "Required by nearly every video site and by the stream sniffer",
                                checked = AppSettings.isJavaScriptEnabled,
                                onCheckedChange = { AppSettings.isJavaScriptEnabled = it; AppSettings.persistSettings() }
                            )
                            SettingToggleRow(
                                title = "Hardware acceleration",
                                subtitle = "GPU-composited WebView layers for smoother video (applies to newly opened players)",
                                checked = AppSettings.isHardwareAccelerationEnabled,
                                onCheckedChange = { AppSettings.isHardwareAccelerationEnabled = it; AppSettings.persistSettings() }
                            )

                            OptionSelector(
                                label = "Theme Palette:",
                                options = listOf(
                                    ThemeMode.DARK to "Dark Neon",
                                    ThemeMode.LIGHT to "Light Matrix",
                                    ThemeMode.AMOLED to "AMOLED Black"
                                ),
                                selected = ThemeManager.themeMode,
                                accent = theme.primary,
                                onAccent = theme.onPrimary,
                                onSelect = { AppSettings.setTheme(it) }
                            )

                            HorizontalDivider(color = theme.borderSubtle)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Watch History (${history.size} items)", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Row {
                                    TextButton(onClick = {
                                        if (navigator.lastItem !is HistoryScreen) navigator.push(HistoryScreen())
                                    }) {
                                        Text("Open", color = theme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { showClearHistoryConfirm = true }, enabled = history.isNotEmpty()) {
                                        Text("Clear", color = theme.accentPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            HorizontalDivider(color = theme.borderSubtle)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${AppInfo.NAME} v${AppInfo.VERSION}", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(AppInfo.ENGINE, color = theme.textMuted, fontSize = 10.5.sp)
                                    Text("${sites.size} site${if (sites.size == 1) "" else "s"} in catalog", color = theme.textMuted, fontSize = 10.5.sp)
                                }
                                Button(
                                    onClick = { showClearConfirm = true },
                                    enabled = sites.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = theme.accentPink.copy(alpha = 0.15f),
                                        contentColor = theme.accentPink
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.accentPink),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Clear Sites", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (showJsonDialog) {
                JsonImportExportDialog(
                    onDismiss = { showJsonDialog = false },
                    onImport = { siteRepository.importJson(it) },
                    currentJsonProvider = { siteRepository.exportJson() }
                )
            }

            if (showAddMirrorDialog) {
                var newMirrorName by remember { mutableStateOf("") }
                var newMirrorUrl by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showAddMirrorDialog = false },
                    title = { Text("Add Catalog Mirror", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = newMirrorName,
                                onValueChange = { newMirrorName = it },
                                label = { Text("Mirror Name (optional)") },
                                singleLine = true,
                                colors = settingsFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newMirrorUrl,
                                onValueChange = { newMirrorUrl = it },
                                label = { Text("Remote JSON URL") },
                                singleLine = true,
                                colors = settingsFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (newMirrorUrl.isNotBlank()) {
                                    val existed = AppSettings.findMirrorByUrl(newMirrorUrl) != null
                                    AppSettings.addMirror(newMirrorName, newMirrorUrl)
                                    CatalogSyncManager.postMessage(if (existed) "That mirror already exists." else "Mirror saved.", isError = existed)
                                    showAddMirrorDialog = false
                                }
                            },
                            enabled = newMirrorUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary)
                        ) {
                            Text("Save Mirror")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddMirrorDialog = false }) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                    },
                    containerColor = theme.surface,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            if (showRestoreDialog) {
                AlertDialog(
                    onDismissRequest = { showRestoreDialog = false },
                    title = { Text("Restore Unified Backup", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Paste your exported WatchIt backup JSON below. Existing data is merged, not wiped.", color = theme.textSecondary, fontSize = 12.sp)
                            OutlinedTextField(
                                value = restoreInputText,
                                onValueChange = { restoreInputText = it },
                                placeholder = { Text("{ \"version\": 2, ... }", color = theme.textMuted, fontSize = 11.sp) },
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                colors = settingsFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            )
                            TextButton(onClick = {
                                restoreInputText = clipboardManager.getText()?.text.orEmpty()
                            }) {
                                Icon(CyberIcons.ContentPaste, contentDescription = null, tint = theme.primary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste from clipboard", color = theme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (restoreInputText.isNotBlank()) {
                                    val res = AppSettings.restoreFullBackupJson(restoreInputText)
                                    if (res.isSuccess) {
                                        val stats = res.getOrThrow()
                                        CatalogSyncManager.postMessage(
                                            "Restored ${stats.sitesRestored} sites, ${stats.historyRestored} history entries, ${stats.mirrorsRestored} mirrors" +
                                                (if (stats.preferencesRestored) " and preferences." else ".")
                                        )
                                        restoreInputText = ""
                                        showRestoreDialog = false
                                    } else {
                                        CatalogSyncManager.postMessage("Restore failed: ${res.exceptionOrNull()?.message}", isError = true)
                                    }
                                }
                            },
                            enabled = restoreInputText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary)
                        ) {
                            Text("Restore Now")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRestoreDialog = false }) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                    },
                    containerColor = theme.surface,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            if (showClearConfirm) {
                ConfirmDialog(
                    title = "Clear All Sites?",
                    body = "This will remove all ${sites.size} custom and imported websites from your catalog.",
                    confirmLabel = "Clear All",
                    onConfirm = {
                        CatalogSyncManager.clearCatalog()
                        showClearConfirm = false
                    },
                    onDismiss = { showClearConfirm = false }
                )
            }

            if (showClearHistoryConfirm) {
                ConfirmDialog(
                    title = "Clear Watch History?",
                    body = "Are you sure you want to clear your entire watching history?",
                    confirmLabel = "Clear",
                    onConfirm = {
                        historyRepository.clearAll()
                        showClearHistoryConfirm = false
                    },
                    onDismiss = { showClearHistoryConfirm = false }
                )
            }

            if (showClearDownloadsConfirm) {
                ConfirmDialog(
                    title = "Clear Download Records?",
                    body = "Running transfers are cancelled and all records are removed. Files already saved on the device are kept.",
                    confirmLabel = "Clear",
                    onConfirm = {
                        DownloadRepository.clearAll()
                        showClearDownloadsConfirm = false
                    },
                    onDismiss = { showClearDownloadsConfirm = false }
                )
            }
        }
    }
}

// ---- Reusable settings building blocks -----------------------------------------------------

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = WatchItTheme.colors
    Card(
        colors = CardDefaults.cardColors(containerColor = theme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = WatchItTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = theme.textMuted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = settingsSwitchColors())
    }
}

@Composable
private fun <T> OptionSelector(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    onAccent: Color,
    onSelect: (T) -> Unit
) {
    val theme = WatchItTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                val isSel = selected == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) accent else theme.surfaceVariant)
                        .border(1.dp, if (isSel) accent else theme.border, RoundedCornerShape(8.dp))
                        .clickable { onSelect(value) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        color = if (isSel) onAccent else theme.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = WatchItTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = theme.textSecondary) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = theme.accentPink, contentColor = Color.White)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = theme.textSecondary)
            }
        },
        containerColor = theme.surface,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun settingsSwitchColors(): SwitchColors {
    val theme = WatchItTheme.colors
    return SwitchDefaults.colors(
        checkedThumbColor = theme.onPrimary,
        checkedTrackColor = theme.primary,
        uncheckedThumbColor = theme.textSecondary,
        uncheckedTrackColor = theme.surfaceHigh,
        uncheckedBorderColor = theme.border
    )
}

@Composable
private fun settingsFieldColors(): TextFieldColors {
    val theme = WatchItTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = theme.primary,
        unfocusedBorderColor = theme.border,
        focusedContainerColor = theme.surfaceVariant,
        unfocusedContainerColor = theme.surfaceVariant,
        focusedTextColor = theme.textPrimary,
        unfocusedTextColor = theme.textPrimary,
        focusedLabelColor = theme.primary,
        unfocusedLabelColor = theme.textSecondary,
        cursorColor = theme.primary
    )
}

// ---- Shield: filter lists & custom rules -------------------------------------------------

@Composable
private fun FilterListsCard(coroutineScope: kotlinx.coroutines.CoroutineScope) {
    val theme = WatchItTheme.colors
    var showAddDialog by remember { mutableStateOf(false) }
    val sources = FilterListManager.sources
    val isUpdating = FilterListManager.isUpdating

    SettingsCard(title = "FILTER LISTS", icon = CyberIcons.Block) {
        Text(
            text = "Host block lists in hosts / AdBlock format are downloaded, cached and refreshed weekly. " +
                "${ShieldFilterList.curatedEntryCount} built-in hosts plus ${FilterListManager.activeEntryCount} from lists are active.",
            color = theme.textSecondary,
            fontSize = 12.sp
        )

        FilterListManager.statusMessage?.let { msg ->
            StatusBanner(message = msg, isError = msg.contains("failed", ignoreCase = true) || msg.contains("error", ignoreCase = true), onDismiss = { FilterListManager.clearStatus() })
        }

        SettingToggleRow(
            title = "Auto-update lists weekly",
            subtitle = "Refresh enabled lists in the background on launch",
            checked = FilterListManager.autoUpdate,
            onCheckedChange = { FilterListManager.updateAutoUpdate(it) }
        )

        sources.forEach { source ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surfaceVariant)
                    .border(1.dp, if (source.enabled) theme.primary.copy(alpha = 0.5f) else theme.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(source.name, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Formatters.shortUrl(source.url, 56), color = theme.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val status = when {
                            !source.enabled -> "Disabled"
                            source.lastError != null -> "Error: ${source.lastError}"
                            source.lastUpdated > 0L -> "${source.entryCount} hosts • updated ${Formatters.relativeTime(source.lastUpdated)}"
                            else -> "Not downloaded yet"
                        }
                        Text(
                            text = status,
                            color = when {
                                !source.enabled -> theme.textMuted
                                source.lastError != null -> theme.accentPink
                                source.lastUpdated > 0L -> theme.accentGreen
                                else -> theme.accentAmber
                            },
                            fontSize = 10.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { coroutineScope.launch { FilterListManager.updateSource(source.id) } },
                        enabled = source.enabled && !isUpdating,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(CyberIcons.Update, contentDescription = "Update list", tint = theme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (!source.builtIn) {
                        IconButton(onClick = { FilterListManager.removeSource(source.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(CyberIcons.Delete, contentDescription = "Remove list", tint = theme.accentPink, modifier = Modifier.size(16.dp))
                        }
                    }
                    Switch(
                        checked = source.enabled,
                        onCheckedChange = { FilterListManager.setSourceEnabled(source.id, it) },
                        colors = settingsSwitchColors(),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { coroutineScope.launch { FilterListManager.updateAll(force = true) } },
                enabled = !isUpdating && sources.any { it.enabled },
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(color = theme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Updating...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Icon(CyberIcons.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Update all now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            OutlinedButton(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("+ Add list", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add filter list", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Any hosts-file, AdBlock (||host^) or one-domain-per-line list URL.", color = theme.textSecondary, fontSize = 12.sp)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (optional)") }, singleLine = true, colors = settingsFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("List URL") }, singleLine = true, colors = settingsFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        FilterListManager.addSource(name, url)
                        showAddDialog = false
                    },
                    enabled = url.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary)
                ) { Text("Add & download") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            },
            containerColor = theme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun CustomShieldRulesCard() {
    val theme = WatchItTheme.colors
    var allowText by remember { mutableStateOf(AppSettings.shieldAllowlist.joinToString("\n")) }
    var blockText by remember { mutableStateOf(AppSettings.shieldBlocklist.joinToString("\n")) }
    var saved by remember { mutableStateOf(false) }

    SettingsCard(title = "CUSTOM SHIELD RULES", icon = CyberIcons.Edit) {
        Text(
            text = "One host per line. Allowed hosts are never blocked (use this when a video CDN gets caught); blocked hosts are always dropped. Subdomains match automatically.",
            color = theme.textSecondary,
            fontSize = 12.sp
        )
        OutlinedTextField(
            value = allowText,
            onValueChange = { allowText = it; saved = false },
            label = { Text("Always allow (${AppSettings.shieldAllowlist.size})") },
            placeholder = { Text("cdn.example.com", color = theme.textMuted, fontSize = 12.sp) },
            minLines = 2,
            maxLines = 6,
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
            colors = settingsFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = blockText,
            onValueChange = { blockText = it; saved = false },
            label = { Text("Always block (${AppSettings.shieldBlocklist.size})") },
            placeholder = { Text("annoying-ads.example.net", color = theme.textMuted, fontSize = 12.sp) },
            minLines = 2,
            maxLines = 6,
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
            colors = settingsFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (saved) "Rules saved and active." else "",
                color = theme.accentGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = {
                    AppSettings.setShieldRules(
                        allow = allowText.lines(),
                        block = blockText.lines()
                    )
                    allowText = AppSettings.shieldAllowlist.joinToString("\n")
                    blockText = AppSettings.shieldBlocklist.joinToString("\n")
                    saved = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save rules", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
