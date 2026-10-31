package com.ayoubzulfiqar.watchit.presentation.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme

class HomeScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val theme = WatchItTheme.colors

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

        // Hoisted stable callbacks for high-FPS LazyGrid recycling
        val onOpenSite = remember(navigator) {
            { site: SiteConfig ->
                navigator.push(PlayerScreen(siteId = site.id, initialUrl = site.url))
            }
        }
        val onToggleFav = remember(siteRepository) {
            { siteId: String ->
                siteRepository.toggleFavorite(siteId)
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "WATCHIT",
                                color = theme.primary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PRO",
                                color = if (theme.isDark) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(theme.gradientPrimary, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    },
                    actions = {
                        // Light / Dark Theme Switcher Button
                        IconButton(onClick = { ThemeManager.toggle() }) {
                            Icon(
                                imageVector = if (theme.isDark) CyberIcons.LightMode else CyberIcons.DarkMode,
                                contentDescription = if (theme.isDark) "Switch to Light Mode" else "Switch to Dark Mode",
                                tint = theme.primary
                            )
                        }

                        // Add Site Dialog Trigger
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(
                                imageVector = CyberIcons.Add,
                                contentDescription = "Add Site",
                                tint = theme.primary
                            )
                        }

                        // History Badge Button
                        BadgedBox(
                            badge = {
                                if (history.isNotEmpty()) {
                                    Badge(
                                        containerColor = theme.secondary,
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
                                    tint = theme.textPrimary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = theme.background
                    )
                )
            },
            containerColor = theme.background,
            modifier = Modifier.navigationBarsPadding() // Protects bottom content from system navigation buttons
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val screenWidth = maxWidth

                // Responsive grid columns based on screen width
                val columnCount = when {
                    screenWidth < 600.dp -> 2         // Phone portrait
                    screenWidth < 840.dp -> 3         // Phone landscape / Foldable
                    screenWidth < 1200.dp -> 4        // Tablet
                    else -> 6                         // Large screen / Desktop
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Unified single-coordinator LazyVerticalGrid for buttery 60 FPS scrolling
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1400.dp) // Constrain on ultra-wide screens
                    ) {
                        // 1. Continue Watching Hero Rail Header
                        if (history.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "rail") {
                                ContinueWatchingRail(
                                    history = history,
                                    onResume = { item ->
                                        navigator.push(PlayerScreen(siteId = item.siteId, initialUrl = item.videoUrl))
                                    }
                                )
                            }
                        }

                        // 2. Search Bar Header
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        "Search 100+ streaming sites...",
                                        color = theme.textMuted,
                                        fontSize = 13.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = CyberIcons.Search,
                                        contentDescription = "Search",
                                        tint = theme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = CyberIcons.Clear,
                                                contentDescription = "Clear",
                                                tint = theme.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = theme.primary,
                                    unfocusedBorderColor = theme.border,
                                    focusedContainerColor = theme.surface,
                                    unfocusedContainerColor = theme.surface,
                                    focusedTextColor = theme.textPrimary,
                                    unfocusedTextColor = theme.textPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }

                        // 3. Category Filter Chips Header
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "categories") {
                            CategoryFilterRow(
                                selectedCategory = selectedCategory,
                                onSelect = { selectedCategory = it }
                            )
                        }

                        // 4. Section Counter Header
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CATALOG (${filteredSites.size} SITES)",
                                    color = theme.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        // 5. Empty State or Sites Grid Items
                        if (filteredSites.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No websites found matching \"$searchQuery\"",
                                        color = theme.textMuted,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredSites,
                                key = { it.id },
                                contentType = { "site_card" }
                            ) { site ->
                                SiteCard(
                                    site = site,
                                    onOpen = { onOpenSite(site) },
                                    onToggleFavorite = { onToggleFav(site.id) }
                                )
                            }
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
