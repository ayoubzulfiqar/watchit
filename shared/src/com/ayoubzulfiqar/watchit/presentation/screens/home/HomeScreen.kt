package com.ayoubzulfiqar.watchit.presentation.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.components.AddSiteDialog
import com.ayoubzulfiqar.watchit.presentation.components.CategoryFilterRow
import com.ayoubzulfiqar.watchit.presentation.components.ContinueWatchingRail
import com.ayoubzulfiqar.watchit.presentation.components.SiteCard
import com.ayoubzulfiqar.watchit.presentation.screens.history.HistoryScreen
import com.ayoubzulfiqar.watchit.presentation.screens.player.PlayerScreen
import com.ayoubzulfiqar.watchit.presentation.theme.*

class HomeScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        val siteRepository = remember { SiteRepository() }
        val historyRepository = remember { HistoryRepository() }

        val sites by siteRepository.sitesFlow.collectAsState()
        val history by historyRepository.historyFlow.collectAsState()

        var searchQuery by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf(SiteCategory.ALL) }
        var showAddDialog by remember { mutableStateOf(false) }

        // Highly optimized memoized filtering
        val filteredSites by remember(searchQuery, selectedCategory, sites) {
            derivedStateOf {
                siteRepository.searchSites(searchQuery, selectedCategory)
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "WATCHIT",
                                color = CyberCyan,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PRO",
                                color = Color.Black,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(CyberGradientPrimary, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(
                                imageVector = CyberIcons.Add,
                                contentDescription = "Add Site",
                                tint = CyberCyan
                            )
                        }

                        BadgedBox(
                            badge = {
                                if (history.isNotEmpty()) {
                                    Badge(
                                        containerColor = CyberPurple,
                                        contentColor = Color.White
                                    ) {
                                        Text("${history.size}")
                                    }
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            IconButton(onClick = { navigator.push(HistoryScreen()) }) {
                                Icon(
                                    imageVector = CyberIcons.History,
                                    contentDescription = "Watch History",
                                    tint = CyberTextPrimary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CyberBackground
                    )
                )
            },
            containerColor = CyberBackground,
            modifier = Modifier.navigationBarsPadding() // Protects bottom content from system navigation buttons
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Continue Watching Hero Rail
                ContinueWatchingRail(
                    history = history,
                    onResume = { item ->
                        navigator.push(PlayerScreen(siteId = item.siteId, initialUrl = item.videoUrl))
                    }
                )

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search 100+ streaming sites...",
                            color = CyberTextMuted,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = CyberIcons.Search,
                            contentDescription = "Search",
                            tint = CyberCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = CyberIcons.Clear,
                                    contentDescription = "Clear",
                                    tint = CyberTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = CyberBorder,
                        focusedContainerColor = CyberSurface,
                        unfocusedContainerColor = CyberSurface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )

                // Category Chips Row
                CategoryFilterRow(
                    selectedCategory = selectedCategory,
                    onSelect = { selectedCategory = it }
                )

                // Result Count Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CATALOG (${filteredSites.size} SITES)",
                        color = CyberTextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                // Sites Responsive Grid (Optimized with keys and contentTypes)
                if (filteredSites.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No websites found matching \"$searchQuery\"",
                            color = CyberTextMuted,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 145.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = filteredSites,
                            key = { it.id },
                            contentType = { "site_card" }
                        ) { site ->
                            SiteCard(
                                site = site,
                                onOpen = {
                                    navigator.push(PlayerScreen(siteId = site.id, initialUrl = site.url))
                                },
                                onToggleFavorite = {
                                    siteRepository.toggleFavorite(site.id)
                                }
                            )
                        }
                    }
                }
            }

            // Custom Site Dialog
            if (showAddDialog) {
                AddSiteDialog(
                    onDismiss = { showAddDialog = false },
                    onAdd = { newSite ->
                        siteRepository.addCustomSite(newSite)
                    }
                )
            }
        }
    }
}
