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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.ayoubzulfiqar.watchit.domain.model.UserAgentType
import com.ayoubzulfiqar.watchit.domain.settings.AppSettings
import com.ayoubzulfiqar.watchit.domain.settings.FloatingButtonMode
import com.ayoubzulfiqar.watchit.domain.settings.PlayerMode
import com.ayoubzulfiqar.watchit.domain.settings.ThemeMode
import com.ayoubzulfiqar.watchit.presentation.components.JsonImportExportDialog
import com.ayoubzulfiqar.watchit.presentation.screens.history.HistoryScreen
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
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

        var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
        var remoteUrlInput by remember { mutableStateOf(CatalogSyncManager.remoteUrl) }
        var localPathInput by remember { mutableStateOf("") }
        var latencyResult by remember { mutableStateOf<String?>(null) }
        var isPinging by remember { mutableStateOf(false) }

        // Modals state
        var showJsonDialog by remember { mutableStateOf(false) }
        var showAddMirrorDialog by remember { mutableStateOf(false) }
        var showRestoreDialog by remember { mutableStateOf(false) }
        var restoreInputText by remember { mutableStateOf("") }
        var showClearConfirm by remember { mutableStateOf(false) }
        var showClearHistoryConfirm by remember { mutableStateOf(false) }

        // Native file picker hook
        val pickFile = rememberFilePicker { fileName, content ->
            CatalogSyncManager.importFromFileContent(fileName, content)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "SETTINGS & ENGINE",
                            color = theme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { if (navigator.canPop) navigator.pop() }) {
                            Icon(
                                imageVector = CyberIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = theme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = theme.background
                    )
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
                // Category Filter Tabs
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
                                color = if (isSelected) Color.Black else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Scrollable Settings Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Status Feedback Banner
                    CatalogSyncManager.lastSyncMessage?.let { msg ->
                        val isError = CatalogSyncManager.lastSyncIsError
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isError) theme.accentPink.copy(alpha = 0.15f) else theme.accentGreen.copy(alpha = 0.15f))
                                .border(1.dp, if (isError) theme.accentPink else theme.accentGreen, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isError) CyberIcons.Delete else CyberIcons.Check,
                                    contentDescription = null,
                                    tint = if (isError) theme.accentPink else theme.accentGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = msg,
                                    color = if (isError) theme.accentPink else theme.accentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // ==========================================
                    // 1. CATALOG & REMOTE SYNC
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.CATALOG) {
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
                                    Icon(
                                        imageVector = CyberIcons.CloudDownload,
                                        contentDescription = null,
                                        tint = theme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "REMOTE JSON SYNC & MIRRORS",
                                        color = theme.primary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }

                                Text(
                                    text = "Auto-sync from GitHub raw, Google Drive, or direct HTTP. GitHub blob & Drive share links are auto-resolved.",
                                    color = theme.textSecondary,
                                    fontSize = 12.sp
                                )

                                OutlinedTextField(
                                    value = remoteUrlInput,
                                    onValueChange = { remoteUrlInput = it },
                                    placeholder = {
                                        Text("https://raw.githubusercontent.com/.../sites.json", color = theme.textMuted, fontSize = 11.5.sp)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = CyberIcons.Link,
                                            contentDescription = null,
                                            tint = theme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (remoteUrlInput.isNotEmpty()) {
                                                IconButton(onClick = { remoteUrlInput = "" }) {
                                                    Icon(CyberIcons.Clear, contentDescription = "Clear", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = theme.primary,
                                        unfocusedBorderColor = theme.border,
                                        focusedContainerColor = theme.surfaceVariant,
                                        unfocusedContainerColor = theme.surfaceVariant,
                                        focusedTextColor = theme.textPrimary,
                                        unfocusedTextColor = theme.textPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Latency Ping & Auto-sync controls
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
                                                        "⚡ Ping: ${res.getOrNull()}ms (OK)"
                                                    } else {
                                                        "❌ Error: ${res.exceptionOrNull()?.message?.take(30)}"
                                                    }
                                                }
                                            }
                                        },
                                        enabled = remoteUrlInput.isNotBlank() && !isPinging,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = theme.surfaceVariant,
                                            contentColor = theme.textSecondary
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(if (isPinging) "Pinging..." else (latencyResult ?: "Test Latency"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Auto-sync on startup", color = theme.textPrimary, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = CatalogSyncManager.autoSyncOnLaunch,
                                            onCheckedChange = { CatalogSyncManager.updateAutoSync(it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = if (theme.isDark) Color.Black else Color.White,
                                                checkedTrackColor = theme.primary
                                            )
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        coroutineScope.launch {
                                            val res = CatalogSyncManager.syncFromRemote(remoteUrlInput)
                                            if (res.isSuccess) {
                                                AppSettings.addMirror("Imported Remote Mirror", remoteUrlInput)
                                            }
                                        }
                                    },
                                    enabled = !CatalogSyncManager.isSyncing && remoteUrlInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = theme.primary,
                                        contentColor = if (theme.isDark) Color.Black else Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (CatalogSyncManager.isSyncing) {
                                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Syncing...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    } else {
                                        Icon(CyberIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("FETCH & SYNC CATALOG", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }

                                // Saved Mirrors List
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
                                                    Text(mirror.name, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                                    if (mirror.isPrimary) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            "PRIMARY",
                                                            color = Color.Black,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(theme.primary)
                                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                Text(mirror.url, color = theme.textMuted, fontSize = 10.5.sp, maxLines = 1)
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        remoteUrlInput = mirror.url
                                                        coroutineScope.launch {
                                                            CatalogSyncManager.syncFromRemote(mirror.url)
                                                        }
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(CyberIcons.Refresh, contentDescription = "Sync", tint = theme.primary, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = { AppSettings.deleteMirror(mirror.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(CyberIcons.Delete, contentDescription = "Delete", tint = theme.accentPink, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Local Storage & Files Card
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
                                    Icon(CyberIcons.FolderOpen, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("LOCAL STORAGE & FILES", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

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

                                Text("Or enter device file path:", color = theme.textMuted, fontSize = 11.5.sp)

                                OutlinedTextField(
                                    value = localPathInput,
                                    onValueChange = { localPathInput = it },
                                    placeholder = { Text("/sdcard/Download/sites.json", color = theme.textMuted, fontSize = 11.5.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = theme.primary,
                                        unfocusedBorderColor = theme.border,
                                        focusedContainerColor = theme.surfaceVariant,
                                        unfocusedContainerColor = theme.surfaceVariant,
                                        focusedTextColor = theme.textPrimary,
                                        unfocusedTextColor = theme.textPrimary
                                    ),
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
                                                Text(path.substringAfterLast('/'), color = theme.textSecondary, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { CatalogSyncManager.importFromLocalPath(localPathInput) },
                                    enabled = localPathInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.secondary, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("LOAD FROM PATH", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        // Unified Backup & Restore Card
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
                                    Icon(CyberIcons.Code, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("UNIFIED BACKUP & RESTORE", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Text(
                                    text = "Export or restore your full configuration: sites catalog, favorites, watch history, and saved mirrors in one JSON file.",
                                    color = theme.textSecondary,
                                    fontSize = 12.sp
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val backup = AppSettings.exportFullBackupJson()
                                            clipboardManager.setText(AnnotatedString(backup))
                                            CatalogSyncManager.lastSyncMessage = "Full backup copied to clipboard (${backup.length} bytes)!"
                                            CatalogSyncManager.lastSyncIsError = false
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
                                                        CatalogSyncManager.lastSyncMessage = "Reloaded bundled sites.json (${res.getOrNull() ?: 0} sites)"
                                                        CatalogSyncManager.lastSyncIsError = false
                                                    }
                                                } catch (e: Exception) {
                                                    CatalogSyncManager.lastSyncMessage = "Failed: ${e.message}"
                                                    CatalogSyncManager.lastSyncIsError = true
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
                    }

                    // ==========================================
                    // 2. SHIELD & PRIVACY
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.SHIELD) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = theme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(CyberIcons.Shield, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AD & TRACKER SHIELD ENGINE", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Global Ad & Pop-up Shield", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Block trackers, banners, and malicious script domains", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.isGlobalShieldEnabled,
                                        onCheckedChange = {
                                            AppSettings.isGlobalShieldEnabled = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Aggressive Pop-up & Intent Blocker", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Drop unapproved redirects, intent:// ads, and spam tabs", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.isAggressivePopupBlocking,
                                        onCheckedChange = {
                                            AppSettings.isAggressivePopupBlocking = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Cosmetic Clutter & Overlay Cleaner", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Clean anti-adblock modals, overlays, and floating covers", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.isCosmeticFiltering,
                                        onCheckedChange = {
                                            AppSettings.isCosmeticFiltering = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                // Blocked Threats Counter Box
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
                        }
                    }

                    // ==========================================
                    // 3. VIDEO SNIFFER & STREAM PLAYER
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.VIDEO) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = theme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(CyberIcons.PlayArrow, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("VIDEO SNIFFER & STREAM PLAYER", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-Sniff Video Streams", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Detect direct .mp4, .m3u8, and web streams automatically", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.isAutoSniffEnabled,
                                        onCheckedChange = {
                                            AppSettings.isAutoSniffEnabled = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                // Default Player Mode Selection
                                Text("Default Player Experience:", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        PlayerMode.IN_APP_CYBER to "CyberPlayer",
                                        PlayerMode.WEBVIEW_EMBEDDED to "Web Embedded",
                                        PlayerMode.EXTERNAL_APP to "External App"
                                    ).forEach { (mode, label) ->
                                        val isSel = AppSettings.defaultPlayerMode == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) theme.primary else theme.surfaceVariant)
                                                .clickable {
                                                    AppSettings.defaultPlayerMode = mode
                                                    AppSettings.persistSettings()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSel) Color.Black else theme.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Floating Sniffer Button Mode
                                Text("Floating Sniffer Button Visibility:", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        FloatingButtonMode.ONLY_WHEN_STREAM_FOUND to "When Found",
                                        FloatingButtonMode.ALWAYS to "Always Show",
                                        FloatingButtonMode.HIDDEN to "Hidden"
                                    ).forEach { (mode, label) ->
                                        val isSel = AppSettings.floatingSnifferButton == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) theme.secondary else theme.surfaceVariant)
                                                .clickable {
                                                    AppSettings.floatingSnifferButton = mode
                                                    AppSettings.persistSettings()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSel) Color.White else theme.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Background Audio Playback", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Keep playing audio when minimizing app or locking screen", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.isBackgroundAudioEnabled,
                                        onCheckedChange = {
                                            AppSettings.isBackgroundAudioEnabled = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }
                            }
                        }
                    }

                    // ==========================================
                    // 4. DOWNLOAD MANAGER
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.DOWNLOADS) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = theme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(CyberIcons.Download, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("DOWNLOAD MANAGER PREFERENCES", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Download over Wi-Fi only", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Save mobile data by restricting large stream downloads", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.downloadOverWifiOnly,
                                        onCheckedChange = {
                                            AppSettings.downloadOverWifiOnly = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                // Max Concurrent Downloads
                                Text("Max Concurrent Downloads:", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3, 5).forEach { count ->
                                        val isSel = AppSettings.maxConcurrentDownloads == count
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) theme.primary else theme.surfaceVariant)
                                                .clickable {
                                                    AppSettings.maxConcurrentDownloads = count
                                                    AppSettings.persistSettings()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$count",
                                                color = if (isSel) Color.Black else theme.textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Notify on Completion", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Alert when multi-megabyte stream download finishes", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.notifyOnCompletion,
                                        onCheckedChange = {
                                            AppSettings.notifyOnCompletion = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-Retry Failed Downloads", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Automatically resume interrupted chunk downloads", color = theme.textMuted, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = AppSettings.autoRetryFailedDownloads,
                                        onCheckedChange = {
                                            AppSettings.autoRetryFailedDownloads = it
                                            AppSettings.persistSettings()
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primary)
                                    )
                                }
                            }
                        }
                    }

                    // ==========================================
                    // 5. BROWSER & SYSTEM
                    // ==========================================
                    if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.BROWSER) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = theme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(CyberIcons.Settings, contentDescription = null, tint = theme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("BROWSER ENGINE & USER-AGENT", color = theme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Text("Default User-Agent Mode:", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        UserAgentType.MOBILE to "📱 Mobile Chrome",
                                        UserAgentType.DESKTOP to "💻 Desktop Chrome"
                                    ).forEach { (ua, label) ->
                                        val isSel = AppSettings.defaultUserAgentMode == ua
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) theme.primary else theme.surfaceVariant)
                                                .clickable {
                                                    AppSettings.defaultUserAgentMode = ua
                                                    AppSettings.persistSettings()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSel) Color.Black else theme.textSecondary,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Appearance / Themes
                                Text("Cyberpunk Theme Palette:", color = theme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        ThemeMode.DARK to "🌙 Dark Neon",
                                        ThemeMode.LIGHT to "☀️ Light Matrix",
                                        ThemeMode.AMOLED to "🖤 AMOLED Black"
                                    ).forEach { (mode, label) ->
                                        val isSel = ThemeManager.themeMode == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSel) theme.primary else theme.surfaceVariant)
                                                .clickable {
                                                    ThemeManager.themeMode = mode
                                                    AppSettings.themeMode = mode
                                                    AppSettings.persistSettings()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSel) Color.Black else theme.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = theme.borderSubtle)

                                // Watch History section
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Watch History (${history.size} items)", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Row {
                                        TextButton(onClick = {
                                            if (navigator.lastItem !is HistoryScreen) {
                                                navigator.push(HistoryScreen())
                                            }
                                        }) {
                                            Text("Open", color = theme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(onClick = { showClearHistoryConfirm = true }, enabled = history.isNotEmpty()) {
                                            Text("Clear", color = theme.accentPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                HorizontalDivider(color = theme.borderSubtle)

                                // Diagnostics & Reset
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("WatchIt Pro v2.4.0", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("Chromium WebView + OkHttp Engine", color = theme.textMuted, fontSize = 10.5.sp)
                                    }
                                    Button(
                                        onClick = { showClearConfirm = true },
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
            }

            // In-App JSON Dialog Modal
            if (showJsonDialog) {
                JsonImportExportDialog(
                    onDismiss = { showJsonDialog = false },
                    onImport = { siteRepository.importJson(it) },
                    currentJsonProvider = { siteRepository.exportJson() }
                )
            }

            // Add Mirror Dialog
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
                                label = { Text("Mirror Name (e.g. My Gist)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newMirrorUrl,
                                onValueChange = { newMirrorUrl = it },
                                label = { Text("Remote JSON URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (newMirrorUrl.isNotBlank()) {
                                    AppSettings.addMirror(newMirrorName, newMirrorUrl)
                                    showAddMirrorDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = Color.Black)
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

            // Restore Full Backup Dialog
            if (showRestoreDialog) {
                AlertDialog(
                    onDismissRequest = { showRestoreDialog = false },
                    title = { Text("Restore Unified Backup", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Paste your exported WatchIt backup JSON payload below:", color = theme.textSecondary, fontSize = 12.sp)
                            OutlinedTextField(
                                value = restoreInputText,
                                onValueChange = { restoreInputText = it },
                                placeholder = { Text("{ \"version\": 2, ... }", color = theme.textMuted, fontSize = 11.sp) },
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (restoreInputText.isNotBlank()) {
                                    val res = AppSettings.restoreFullBackupJson(restoreInputText)
                                    if (res.isSuccess) {
                                        val stats = res.getOrThrow()
                                        CatalogSyncManager.lastSyncMessage = "Restored ${stats.sitesRestored} sites, ${stats.historyRestored} history, ${stats.mirrorsRestored} mirrors!"
                                        CatalogSyncManager.lastSyncIsError = false
                                        showRestoreDialog = false
                                    } else {
                                        CatalogSyncManager.lastSyncMessage = "Restore failed: ${res.exceptionOrNull()?.message}"
                                        CatalogSyncManager.lastSyncIsError = true
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = Color.Black)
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

            // Clear Sites Confirmation Dialog
            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text("Clear All Sites?", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
                    text = { Text("This will remove all custom and imported websites from your catalog.", color = theme.textSecondary) },
                    confirmButton = {
                        Button(
                            onClick = {
                                CatalogSyncManager.clearCatalog()
                                showClearConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accentPink, contentColor = Color.White)
                        ) {
                            Text("Clear All")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearConfirm = false }) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                    },
                    containerColor = theme.surface,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            // Clear History Confirmation Dialog
            if (showClearHistoryConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearHistoryConfirm = false },
                    title = { Text("Clear Watch History?", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
                    text = { Text("Are you sure you want to clear your entire watching history?", color = theme.textSecondary) },
                    confirmButton = {
                        Button(
                            onClick = {
                                historyRepository.clearAll()
                                showClearHistoryConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accentPink, contentColor = Color.White)
                        ) {
                            Text("Clear")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearHistoryConfirm = false }) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                    },
                    containerColor = theme.surface,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    }
}
