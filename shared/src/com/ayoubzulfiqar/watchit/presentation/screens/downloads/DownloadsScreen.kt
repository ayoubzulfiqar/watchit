package com.ayoubzulfiqar.watchit.presentation.screens.downloads

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

enum class DownloadTab {
    ACTIVE,
    COMPLETED
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "${(gb * 10).toLong() / 10.0} GB"
        mb >= 1.0 -> "${(mb * 10).toLong() / 10.0} MB"
        kb >= 1.0 -> "${(kb * 10).toLong() / 10.0} KB"
        else -> "$bytes B"
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return "0 KB/s"
    val kb = bytesPerSec / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> "${(mb * 10).toLong() / 10.0} MB/s"
        else -> "${kb.toLong()} KB/s"
    }
}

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
    val activeTasks = remember(allTasks) { allTasks.filter { !it.status.isTerminal } }
    val completedTasks = remember(allTasks) { allTasks.filter { it.status == DownloadStatus.COMPLETED } }

    var selectedTab by remember { mutableStateOf(if (activeTasks.isNotEmpty()) DownloadTab.ACTIVE else DownloadTab.COMPLETED) }
    var showClearConfirm by remember { mutableStateOf(false) }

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
                        Icon(
                            imageVector = CyberIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textPrimary
                        )
                    }
                },
                    actions = {
                        if (completedTasks.isNotEmpty()) {
                            IconButton(onClick = { showClearConfirm = true }) {
                                Icon(
                                    imageVector = CyberIcons.Delete,
                                    contentDescription = "Clear Completed",
                                    tint = theme.accentPink
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = theme.background
                    )
                )
            },
            containerColor = theme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Cyberpunk Tabs Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.surfaceVariant)
                        .padding(4.dp)
                ) {
                    // Active Tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == DownloadTab.ACTIVE) theme.primary else Color.Transparent)
                            .clickable { selectedTab = DownloadTab.ACTIVE }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                color = if (selectedTab == DownloadTab.ACTIVE) Color.Black else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            if (activeTasks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedTab == DownloadTab.ACTIVE) Color.Black else theme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${activeTasks.size}",
                                        color = if (selectedTab == DownloadTab.ACTIVE) theme.primary else Color.Black,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }

                    // Completed Tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedTab == DownloadTab.COMPLETED) theme.primary else Color.Transparent)
                            .clickable { selectedTab = DownloadTab.COMPLETED }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "COMPLETED",
                                color = if (selectedTab == DownloadTab.COMPLETED) Color.Black else theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            if (completedTasks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedTab == DownloadTab.COMPLETED) Color.Black else theme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${completedTasks.size}",
                                        color = if (selectedTab == DownloadTab.COMPLETED) theme.primary else theme.textPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Tab Content
                when (selectedTab) {
                    DownloadTab.ACTIVE -> {
                        if (activeTasks.isEmpty()) {
                            EmptyDownloadsState(
                                message = "No active downloads in progress",
                                subMessage = "Media downloaded from video streams or sites will appear here"
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(activeTasks, key = { it.id }) { task ->
                                    ActiveDownloadCard(task = task)
                                }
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
                                items(completedTasks, key = { it.id }) { task ->
                                    CompletedDownloadCard(task = task)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clear Completed Confirmation Dialog
        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = {
                    Text(
                        text = "CLEAR COMPLETED?",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "This will remove completed records from this list. Local files on your device will remain preserved.",
                        color = theme.textSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            DownloadRepository.clearCompleted()
                            showClearConfirm = false
                        }
                    ) {
                        Text("CLEAR", color = theme.accentPink, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("CANCEL", color = theme.textMuted)
                    }
                },
                containerColor = theme.surface,
                shape = RoundedCornerShape(16.dp)
            )
        }
    }

@Composable
private fun ActiveDownloadCard(task: DownloadTask) {
    val theme = WatchItTheme.colors
    val animatedProgress by animateFloatAsState(targetValue = task.progressFraction)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Title and Control Buttons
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Pause / Resume Button
                    IconButton(
                        onClick = {
                            if (task.status == DownloadStatus.PAUSED) {
                                DownloadRepository.resume(task.id)
                            } else {
                                DownloadRepository.pause(task.id)
                            }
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

                    // Cancel Button
                    IconButton(
                        onClick = { DownloadRepository.cancel(task.id) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(theme.surfaceVariant)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Close,
                            contentDescription = "Cancel",
                            tint = theme.accentPink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Progress Bar
            if (task.totalBytes <= 0) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = theme.primary,
                    trackColor = theme.surfaceVariant
                )
            } else {
                LinearProgressIndicator(
                    progress = animatedProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = when (task.status) {
                        DownloadStatus.PAUSED -> theme.secondary
                        DownloadStatus.FAILED -> theme.accentPink
                        else -> theme.primary
                    },
                    trackColor = theme.surfaceVariant
                )
            }

            // Footer Metrics: Status Badge, Speed, and Downloaded / Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Status Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (task.status) {
                                    DownloadStatus.DOWNLOADING -> theme.accentGreen.copy(alpha = 0.2f)
                                    DownloadStatus.PAUSED -> theme.secondary.copy(alpha = 0.2f)
                                    DownloadStatus.FAILED -> theme.accentPink.copy(alpha = 0.2f)
                                    else -> theme.primary.copy(alpha = 0.2f)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = task.status.name,
                            color = when (task.status) {
                                DownloadStatus.DOWNLOADING -> theme.accentGreen
                                DownloadStatus.PAUSED -> theme.secondary
                                DownloadStatus.FAILED -> theme.accentPink
                                else -> theme.primary
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Speed Badge (when actively downloading)
                    if (task.status == DownloadStatus.DOWNLOADING && task.speedBytesPerSec > 0) {
                        Text(
                            text = formatSpeed(task.speedBytesPerSec),
                            color = theme.accentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Downloaded / Total Amount
                val downloadedStr = formatBytes(task.downloadedBytes)
                val totalStr = if (task.totalBytes > 0) formatBytes(task.totalBytes) else "Unknown"
                val percentStr = if (task.totalBytes > 0) " (${(task.progressFraction * 100).toInt()}%)" else ""
                Text(
                    text = "$downloadedStr / $totalStr$percentStr",
                    color = theme.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun CompletedDownloadCard(task: DownloadTask) {
    val theme = WatchItTheme.colors
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header Row: Media Icon, Title, and File Details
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
                    Icon(
                        imageVector = CyberIcons.Play,
                        contentDescription = null,
                        tint = theme.primary,
                        modifier = Modifier.size(22.dp)
                    )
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
                        text = task.fileName,
                        color = theme.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = formatBytes(task.downloadedBytes),
                            color = theme.accentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!task.mimeType.isNullOrBlank()) {
                            Text(
                                text = "•  ${task.mimeType}",
                                color = theme.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Action Buttons Row: Play, Share, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Play Button
                Button(
                    onClick = {
                        PlatformMediaHandler.openFile(task.filePath, task.mimeType ?: "video/*")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = CyberIcons.Play,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PLAY",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }

                // Share Button
                OutlinedButton(
                    onClick = {
                        PlatformMediaHandler.shareFile(task.filePath, task.mimeType ?: "video/*")
                    },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(theme.border))
                ) {
                    Icon(
                        imageVector = CyberIcons.Share,
                        contentDescription = "Share",
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Delete Button
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.surfaceVariant)
                ) {
                    Icon(
                        imageVector = CyberIcons.Delete,
                        contentDescription = "Delete",
                        tint = theme.accentPink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = "DELETE DOWNLOAD?",
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to remove '${task.fileName}' from your downloads?",
                    color = theme.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadRepository.delete(task.id)
                        showDeleteConfirm = false
                    }
                ) {
                    Text("DELETE", color = theme.accentPink, fontWeight = FontWeight.Bold)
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
private fun EmptyDownloadsState(message: String, subMessage: String) {
    val theme = WatchItTheme.colors
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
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
                Icon(
                    imageVector = CyberIcons.Download,
                    contentDescription = null,
                    tint = theme.textMuted,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = message,
                color = theme.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subMessage,
                color = theme.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
