package com.ayoubzulfiqar.watchit.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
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
import com.ayoubzulfiqar.watchit.presentation.util.Formatters
import com.ayoubzulfiqar.watchit.presentation.util.UndoManager

class HistoryScreen : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val historyRepository = remember { HistoryRepository() }
        val historyList by historyRepository.historyFlow.collectAsState()
        var showClearConfirm by remember { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }
        val theme = WatchItTheme.colors

        val filtered by remember(historyList, query) {
            derivedStateOf {
                val q = query.trim().lowercase()
                if (q.isEmpty()) historyList else historyList.filter {
                    it.videoTitle.lowercase().contains(q) || it.siteName.lowercase().contains(q) || it.videoUrl.lowercase().contains(q)
                }
            }
        }

        // Group by coarse age bucket, preserving newest-first ordering.
        val grouped = remember(filtered) {
            val out = LinkedHashMap<String, MutableList<WatchHistory>>()
            for (item in filtered) {
                out.getOrPut(Formatters.ageBucket(item.timestamp)) { mutableListOf() }.add(item)
            }
            out
        }

        fun open(item: WatchHistory) {
            if (navigator.lastItem !is PlayerScreen) {
                navigator.push(PlayerScreen(siteId = item.siteId, initialUrl = item.videoUrl))
            }
        }

        fun delete(item: WatchHistory) {
            historyRepository.deleteHistory(item.id)
            UndoManager.show(
                message = "Removed from history",
                actionLabel = "UNDO",
                duration = SnackbarDuration.Short
            ) {
                historyRepository.restoreAll(listOf(item))
            }
        }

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
                            Icon(CyberIcons.ArrowBack, contentDescription = "Back", tint = theme.primary)
                        }
                    },
                    actions = {
                        if (historyList.isNotEmpty()) {
                            IconButton(onClick = { showClearConfirm = true }) {
                                Icon(CyberIcons.Delete, contentDescription = "Clear All", tint = theme.accentPink)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = theme.background)
                )
            },
            containerColor = theme.background,
            modifier = Modifier.navigationBarsPadding()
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
                        Icon(CyberIcons.History, contentDescription = "Empty History", tint = theme.textMuted, modifier = Modifier.size(48.dp))
                        Text("No Watch History Yet", color = theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Websites and videos you open will appear here for one-tap resuming.",
                            color = theme.textMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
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
                    item(key = "search") {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search ${historyList.size} entries...", color = theme.textMuted, fontSize = 13.sp) },
                            leadingIcon = { Icon(CyberIcons.Search, contentDescription = null, tint = theme.primary, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(CyberIcons.Clear, contentDescription = "Clear", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.primary,
                                unfocusedBorderColor = theme.border,
                                focusedContainerColor = theme.surface,
                                unfocusedContainerColor = theme.surface,
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                                cursorColor = theme.primary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (filtered.isEmpty()) {
                        item(key = "no_results") {
                            Text(
                                text = "No history matches \"$query\"",
                                color = theme.textMuted,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        }
                    }

                    grouped.forEach { (bucket, entries) ->
                        item(key = "hdr_$bucket") {
                            Text(
                                text = bucket.uppercase(),
                                color = theme.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(entries, key = { it.id }) { item ->
                            HistoryCard(
                                item = item,
                                onClick = { open(item) },
                                onDelete = { delete(item) }
                            )
                        }
                    }
                }
            }

            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text("Clear Watch History?", color = theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
                    text = {
                        Text(
                            text = "This will permanently remove all ${historyList.size} watch history entries.",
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
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accentPink, contentColor = androidx.compose.ui.graphics.Color.White)
                        ) {
                            Text("Clear All")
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = item.siteName.uppercase(),
                        color = theme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .background(theme.primary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(text = item.getRelativeTime(), color = theme.textMuted, fontSize = 10.sp)
                    if (item.watchProgress > 0.02f) {
                        Text(
                            text = "${(item.watchProgress * 100).toInt()}% watched",
                            color = theme.accentGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
                    text = Formatters.shortUrl(item.videoUrl, 80),
                    color = theme.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
                    Icon(CyberIcons.Play, contentDescription = "Resume Watching", tint = theme.primary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(CyberIcons.Delete, contentDescription = "Delete", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (item.watchProgress > 0.02f) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { item.watchProgress.coerceIn(0f, 1f) },
                color = theme.primary,
                trackColor = theme.surfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}
