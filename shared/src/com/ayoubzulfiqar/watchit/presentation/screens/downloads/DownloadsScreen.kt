package com.ayoubzulfiqar.watchit.presentation.screens.downloads

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadStatus
import com.ayoubzulfiqar.watchit.domain.download.DownloadTask
import com.ayoubzulfiqar.watchit.player.PlatformMediaHandler
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.Formatters

enum class DownloadTab(val label: String) {
    ACTIVE("ACTIVE"),
    COMPLETED("DONE"),
    FAILED("FAILED")
}

fun formatBytes(bytes: Long): String = Formatters.bytes(bytes)

fun formatSpeed(bytesPerSec: Long): String = Formatters.speed(bytesPerSec)

class DownloadsScreen : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        DownloadsView(onBack = { if (navigator.canPop) navigator.pop() })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsView(onBack: () -> Unit) {
    val theme = WatchItTheme.colors

    val allTasks by DownloadRepository.tasks.collectAsState()
    val activeTasks = remember(allTasks) { allTasks.filter { !it.status.isTerminal }.sortedByDescending { it.createdAt } }
    val completedTasks = remember(allTasks) { allTasks.filter { it.status == DownloadStatus.COMPLETED }.sortedByDescending { it.completedAt ?: it.createdAt } }
    val failedTasks = remember(allTasks) {
        allTasks.filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }.sortedByDescending { it.createdAt }
    }

    var selectedTabKey by rememberSaveable {
        mutableStateOf(
            when {
                activeTasks.isNotEmpty() -> DownloadTab.ACTIVE
                completedTasks.isNotEmpty() -> DownloadTab.COMPLETED
                failedTasks.isNotEmpty() -> DownloadTab.FAILED
                else -> DownloadTab.ACTIVE
            }.name
        )
    }
    val selectedTab = DownloadTab.entries.firstOrNull { it.name == selectedTabKey } ?: DownloadTab.ACTIVE
    var showClearConfirm by remember { mutableStateOf(false) }

    val tabCounts = mapOf(
        DownloadTab.ACTIVE to activeTasks.size,
        DownloadTab.COMPLETED to completedTasks.size,
        DownloadTab.FAILED to failedTasks.size
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "DOWNLOADS",
                            color = theme.primary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        )
                        if (activeTasks.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.primary.copy(alpha = 0.2f))
                                    .border(1.dp, theme.primary, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${activeTasks.size} ACTIVE",
                                    color = theme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(CyberIcons.ArrowBack, contentDescription = "Back", tint = theme.primary)
                    }
                },
                actions = {
                    val canClear = when (selectedTab) {
                        DownloadTab.ACTIVE -> activeTasks.isNotEmpty()
                        DownloadTab.COMPLETED -> completedTasks.isNotEmpty()
                        DownloadTab.FAILED -> failedTasks.isNotEmpty()
                    }
                    if (canClear) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(
                                imageVector = CyberIcons.Delete,
                                contentDescription = when (selectedTab) {
                                    DownloadTab.ACTIVE -> "Cancel all"
                                    DownloadTab.COMPLETED -> "Clear completed"
                                    DownloadTab.FAILED -> "Clear failed"
                                },
                                tint = theme.accentPink
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = theme.background)
            )
        },
        containerColor = theme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tabs header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceVariant)
                    .padding(4.dp)
            ) {
                DownloadTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    val count = tabCounts[tab] ?: 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) theme.primary else Color.Transparent)
                            .clickable { selectedTabKey = tab.name }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = tab.label,
                                color = if (selected) theme.onPrimary else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) theme.onPrimary else theme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (count > 99) "99" else "$count",
                                        color = if (selected) theme.primary else theme.textPrimary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                DownloadTab.ACTIVE -> {
                    if (activeTasks.isEmpty()) {
                        EmptyDownloadsState(
                            message = "No active downloads",
                            subMessage = "Streams captured in the player or links you tap will download here"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(activeTasks, key = { it.id }) { task -> ActiveDownloadCard(task = task) }
                        }
                    }
                }
                DownloadTab.COMPLETED -> {
                    if (completedTasks.isEmpty()) {
                        EmptyDownloadsState(
                            message = "No completed downloads yet",
                            subMessage = "Finished media files will be saved and playable here"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(completedTasks, key = { it.id }) { task -> CompletedDownloadCard(task = task) }
                        }
                    }
                }
                DownloadTab.FAILED -> {
                    if (failedTasks.isEmpty()) {
                        EmptyDownloadsState(
                            message = "Nothing failed",
                            subMessage = "Failed or cancelled downloads can be retried from here"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(failedTasks, key = { it.id }) { task -> FailedDownloadCard(task = task) }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        val (title, body, confirmLabel) = when (selectedTab) {
            DownloadTab.ACTIVE -> Triple("CANCEL ALL DOWNLOADS?", "All running and queued transfers will be cancelled. Partial files are kept so they can be retried.", "CANCEL ALL")
            DownloadTab.COMPLETED -> Triple("CLEAR COMPLETED?", "Completed records are removed from this list. The files on your device are kept.", "CLEAR")
            DownloadTab.FAILED -> Triple("CLEAR FAILED?", "Failed and cancelled records are removed from this list.", "CLEAR")
        }
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(body, color = theme.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    when (selectedTab) {
                        DownloadTab.ACTIVE -> activeTasks.forEach { DownloadRepository.cancel(it.id) }
                        DownloadTab.COMPLETED -> DownloadRepository.clearCompleted()
                        DownloadTab.FAILED -> DownloadRepository.clearFailed()
                    }
                    showClearConfirm = false
                }) {
                    Text(confirmLabel, color = theme.accentPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("KEEP", color = theme.textMuted)
                }
            },
            containerColor = theme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun DownloadCardContainer(content: @Composable ColumnScope.() -> Unit) {
    val theme = WatchItTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun TaskHeader(task: DownloadTask, trailing: @Composable () -> Unit) {
    val theme = WatchItTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = task.title,
                color = theme.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = task.fileName,
                color = theme.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing()
    }
}

@Composable
private fun ActiveDownloadCard(task: DownloadTask) {
    val theme = WatchItTheme.colors
    val animatedProgress by animateFloatAsState(targetValue = task.progressFraction)
    val statusColor = when (task.status) {
        DownloadStatus.PAUSED -> theme.secondary
        DownloadStatus.QUEUED -> theme.accentAmber
        else -> theme.primary
    }

    DownloadCardContainer {
        TaskHeader(task) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        if (task.status == DownloadStatus.PAUSED) DownloadRepository.resume(task.id) else DownloadRepository.pause(task.id)
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(theme.surfaceVariant)
                ) {
                    Icon(
                        imageVector = if (task.status == DownloadStatus.PAUSED) CyberIcons.Play else CyberIcons.Pause,
                        contentDescription = if (task.status == DownloadStatus.PAUSED) "Resume" else "Pause",
                        tint = theme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { DownloadRepository.cancel(task.id) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(theme.surfaceVariant)
                ) {
                    Icon(CyberIcons.Close, contentDescription = "Cancel", tint = theme.accentPink, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (task.totalBytes <= 0 && task.status == DownloadStatus.DOWNLOADING) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = theme.surfaceVariant
            )
        } else {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = theme.surfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(text = task.status.name, color = statusColor)
                if (task.status == DownloadStatus.DOWNLOADING && task.speedBytesPerSec > 0) {
                    Text(
                        text = Formatters.speed(task.speedBytesPerSec),
                        color = theme.accentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val eta = Formatters.eta(task.etaSeconds)
                    if (eta.isNotBlank()) {
                        Text(text = "• $eta left", color = theme.textMuted, fontSize = 11.sp)
                    }
                }
            }

            val downloadedStr = Formatters.bytes(task.downloadedBytes)
            val totalStr = if (task.totalBytes > 0) Formatters.bytes(task.totalBytes) else "?"
            val percentStr = if (task.totalBytes > 0) " (${(task.progressFraction * 100).toInt()}%)" else ""
            Text(
                text = "$downloadedStr / $totalStr$percentStr",
                color = theme.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        task.errorReason?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(text = reason, color = theme.accentAmber, fontSize = 11.sp)
        }
    }
}

@Composable
private fun CompletedDownloadCard(task: DownloadTask) {
    val theme = WatchItTheme.colors
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val fileExists = remember(task.localFilePath) {
        task.localFilePath?.let { PlatformMediaHandler.fileExists(it) } ?: false
    }

    DownloadCardContainer {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.primary.copy(alpha = 0.15f))
                    .border(1.dp, theme.primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(CyberIcons.Movie, contentDescription = null, tint = theme.primary, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    color = theme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = task.localFilePath?.let { Formatters.shortUrl(it, 70) } ?: task.fileName,
                    color = theme.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        text = Formatters.bytes(task.downloadedBytes),
                        color = theme.accentGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!task.mimeType.isNullOrBlank()) {
                        Text(text = "•  ${task.mimeType}", color = theme.textMuted, fontSize = 11.sp)
                    }
                    task.completedAt?.let {
                        Text(text = "•  ${Formatters.relativeTime(it)}", color = theme.textMuted, fontSize = 11.sp)
                    }
                }
                if (!fileExists) {
                    Text(text = "File no longer exists on this device", color = theme.accentPink, fontSize = 10.5.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { PlatformMediaHandler.openFile(task.filePath, task.mimeType ?: "video/*") },
                enabled = fileExists,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(CyberIcons.Play, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "PLAY", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }

            OutlinedButton(
                onClick = { PlatformMediaHandler.shareFile(task.filePath, task.mimeType ?: "video/*") },
                enabled = fileExists,
                modifier = Modifier.height(40.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(theme.border))
            ) {
                Icon(CyberIcons.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
            }

            IconButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surfaceVariant)
            ) {
                Icon(CyberIcons.Delete, contentDescription = "Delete", tint = theme.accentPink, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("REMOVE DOWNLOAD?", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "'${task.fileName}' can be removed from this list only, or deleted from your device as well.",
                    color = theme.textSecondary
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        DownloadRepository.delete(task.id, deleteFile = true)
                        showDeleteConfirm = false
                    }) {
                        Text("DELETE FILE", color = theme.accentPink, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        DownloadRepository.delete(task.id, deleteFile = false)
                        showDeleteConfirm = false
                    }) {
                        Text("REMOVE FROM LIST", color = theme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("CANCEL", color = theme.textMuted)
                }
            },
            containerColor = theme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun FailedDownloadCard(task: DownloadTask) {
    val theme = WatchItTheme.colors
    val clipboardManager = LocalClipboardManager.current
    val isCancelled = task.status == DownloadStatus.CANCELLED
    val color = if (isCancelled) theme.textMuted else theme.accentPink

    DownloadCardContainer {
        TaskHeader(task) {
            StatusBadge(text = task.status.name, color = color)
        }

        if (task.downloadedBytes > 0) {
            Text(
                text = "${Formatters.bytes(task.downloadedBytes)} already saved, resume continues from there",
                color = theme.textMuted,
                fontSize = 11.sp
            )
        }
        task.errorReason?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(text = reason, color = color, fontSize = 11.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { DownloadRepository.retry(task.id) },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(CyberIcons.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "RETRY", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            OutlinedButton(
                onClick = { clipboardManager.setText(AnnotatedString(task.url)) },
                modifier = Modifier.height(40.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(theme.border))
            ) {
                Icon(CyberIcons.ContentCopy, contentDescription = "Copy URL", modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = { DownloadRepository.delete(task.id, deleteFile = true) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surfaceVariant)
            ) {
                Icon(CyberIcons.Delete, contentDescription = "Delete", tint = theme.accentPink, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyDownloadsState(message: String, subMessage: String) {
    val theme = WatchItTheme.colors
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(theme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(CyberIcons.Download, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(32.dp))
            }
            Text(text = message, color = theme.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                text = subMessage,
                color = theme.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
