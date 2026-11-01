package com.ayoubzulfiqar.watchit.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.domain.model.WatchHistory
import com.ayoubzulfiqar.watchit.presentation.screens.player.PlayerScreen
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

class HistoryScreen : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val historyRepository = remember { HistoryRepository() }
        val historyList by historyRepository.historyFlow.collectAsState()
        var showClearConfirm by remember { mutableStateOf(false) }
        val theme = WatchItTheme.colors

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "WATCH HISTORY",
                            color = theme.primary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { if (navigator.canPop) navigator.pop() }) {
                            Icon(
                                imageVector = CyberIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = theme.textPrimary
                            )
                        }
                    },
                    actions = {
                        if (historyList.isNotEmpty()) {
                            IconButton(onClick = { showClearConfirm = true }) {
                                Icon(
                                    imageVector = CyberIcons.Delete,
                                    contentDescription = "Clear All",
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
            if (historyList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        Icon(
                            imageVector = CyberIcons.History,
                            contentDescription = "Empty History",
                            tint = theme.textMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No Watch History Yet",
                            color = theme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Websites and videos you open will appear here for one-tap resuming.",
                            color = theme.textMuted,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { if (navigator.canPop) navigator.pop() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Browse Catalog", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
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
                                if (navigator.lastItem !is PlayerScreen) {
                                    navigator.push(
                                        PlayerScreen(
                                            siteId = item.siteId,
                                            initialUrl = item.videoUrl
                                        )
                                    )
                                }
                            },
                            onDelete = {
                                historyRepository.deleteHistory(item.id)
                            }
                        )
                    }
                }
            }

            // Confirm Clear Modal
            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = {
                        Text(
                            text = "Clear Watch History?",
                            color = theme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = "This will permanently remove all recent video watch history entries.",
                            color = theme.textSecondary,
                            fontSize = 13.sp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                historyRepository.clearAll()
                                showClearConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accentPink)
                        ) {
                            Text("Clear All", color = Color.White)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearConfirm = false }) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                    },
                    containerColor = theme.surface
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
    val theme = WatchItTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.siteName.uppercase(),
                        color = theme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(theme.primary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(
                        text = item.getRelativeTime(),
                        color = theme.textMuted,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = item.videoTitle,
                    color = theme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = item.videoUrl,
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
                IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = CyberIcons.Play,
                        contentDescription = "Resume Watching",
                        tint = theme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = CyberIcons.Delete,
                        contentDescription = "Delete",
                        tint = theme.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
