package com.ayoubzulfiqar.watchit.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import com.ayoubzulfiqar.watchit.presentation.screens.player.PlayerScreen
import com.ayoubzulfiqar.watchit.presentation.theme.*

class HistoryScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val historyRepository = remember { HistoryRepository() }
        val historyList by historyRepository.historyFlow.collectAsState()
        var showClearConfirm by remember { mutableStateOf(false) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "WATCH HISTORY",
                            color = CyberCyan,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = CyberIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = CyberTextPrimary
                            )
                        }
                    },
                    actions = {
                        if (historyList.isNotEmpty()) {
                            IconButton(onClick = { showClearConfirm = true }) {
                                Icon(
                                    imageVector = CyberIcons.Delete,
                                    contentDescription = "Clear All",
                                    tint = CyberPink
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CyberBackground
                    )
                )
            },
            containerColor = CyberBackground
        ) { padding ->
            if (historyList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.Delete,
                            contentDescription = "Empty",
                            tint = CyberTextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No watch history recorded yet",
                            color = CyberTextMuted,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    items(historyList, key = { it.id }) { item ->
                        HistoryCard(
                            item = item,
                            onClick = {
                                navigator.push(
                                    PlayerScreen(
                                        siteId = item.siteId,
                                        initialUrl = item.videoUrl
                                    )
                                )
                            },
                            onDelete = {
                                historyRepository.deleteHistory(item.id)
                            }
                        )
                    }
                }
            }

            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text("Clear All History?", color = CyberTextPrimary) },
                    text = { Text("This will permanently remove all watched videos from your local history.", color = CyberTextSecondary) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                historyRepository.clearAll()
                                showClearConfirm = false
                            }
                        ) {
                            Text("Clear All", color = CyberPink, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearConfirm = false }) {
                            Text("Cancel", color = CyberTextSecondary)
                        }
                    },
                    containerColor = CyberSurface
                )
            }
        }
    }
}

@Composable
fun HistoryCard(
    item: WatchHistory,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CyberSurface)
            .border(1.dp, CyberBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.siteName,
                        color = CyberCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "•",
                        color = CyberTextMuted,
                        fontSize = 10.sp
                    )
                    Text(
                        text = item.getRelativeTime(),
                        color = CyberTextMuted,
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = item.videoTitle,
                    color = CyberTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.videoUrl,
                    color = CyberTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = CyberIcons.Delete,
                    contentDescription = "Delete",
                    tint = CyberTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
