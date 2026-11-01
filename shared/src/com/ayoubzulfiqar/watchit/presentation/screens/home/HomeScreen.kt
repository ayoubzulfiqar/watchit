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
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.ayoubzulfiqar.watchit.data.manager.CatalogSyncManager
import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.components.AddSiteDialog
import com.ayoubzulfiqar.watchit.presentation.components.CategoryChipData
import com.ayoubzulfiqar.watchit.presentation.components.CategoryFilterRow
import com.ayoubzulfiqar.watchit.presentation.components.JsonImportExportDialog
import com.ayoubzulfiqar.watchit.presentation.components.SiteCard
import com.ayoubzulfiqar.watchit.presentation.screens.downloads.DownloadsScreen
import com.ayoubzulfiqar.watchit.presentation.screens.history.HistoryScreen
import com.ayoubzulfiqar.watchit.presentation.screens.player.PlayerScreen
import com.ayoubzulfiqar.watchit.presentation.screens.settings.SettingsScreen
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.ThemeManager
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.resources.Res

class HomeScreen : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val theme = WatchItTheme.colors

        val siteRepository = remember { SiteRepository() }
        val historyRepository = remember { HistoryRepository() }

        val sites by siteRepository.sitesFlow.collectAsState()
        val history by historyRepository.historyFlow.collectAsState()
        val activeDownloads by DownloadRepository.activeCount.collectAsState(0)

        var searchQuery by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf(SiteCategory.ALL) }
        var showAddDialog by remember { mutableStateOf(false) }
        var showJsonDialog by remember { mutableStateOf(false) }

        // Dynamically extract categories from catalog sites with exact counts
        // Memoized with derivedStateOf so O(N) aggregation only computes when sites change
        val categoryChips by remember(sites) {
            derivedStateOf {
                val chips = mutableListOf<CategoryChipData>()
                // 1. All Sites chip with total site count
                chips.add(CategoryChipData(id = SiteCategory.ALL, label = "All Sites", count = sites.size))

                // 2. Single-pass O(N) aggregation: group by unified formatted label
                val categoryMap = LinkedHashMap<String, Pair<String, Int>>()
                for (site in sites) {
                    val cat = site.category.trim()
                    if (cat.isNotBlank() && !cat.equals(SiteCategory.ALL, ignoreCase = true)) {
                        val formattedLabel = SiteCategory.formatLabel(cat)
                        val normalizedKey = formattedLabel.lowercase()
                        val existing = categoryMap[normalizedKey]
                        if (existing == null) {
                            categoryMap[normalizedKey] = Pair(formattedLabel, 1)
                        } else {
                            categoryMap[normalizedKey] = Pair(existing.first, existing.second + 1)
                        }
                    }
                }

                // 3. Sort discovered categories by count descending, then by formatted label
                val discovered = categoryMap.values.map { (displayLabel, count) ->
                    CategoryChipData(
                        id = displayLabel,
                        label = displayLabel,
                        count = count
                    )
                }.sortedWith(
                    compareByDescending<CategoryChipData> { it.count }
                        .thenBy { it.label }
                )

                chips.addAll(discovered)
                chips
            }
        }

        // Auto-reset category selection if the selected category is no longer present in catalog
        LaunchedEffect(categoryChips) {
            if (selectedCategory != SiteCategory.ALL && categoryChips.none { it.id.equals(selectedCategory, ignoreCase = true) }) {
                selectedCategory = SiteCategory.ALL
            }
        }

        // Startup initialization: Auto-sync from remote or load bundled JSON
        LaunchedEffect(Unit) {
            // 1. Auto-sync from remote URL if configured and enabled
            if (CatalogSyncManager.autoSyncOnLaunch && CatalogSyncManager.remoteUrl.isNotBlank()) {
                try {
                    CatalogSyncManager.syncFromRemote(CatalogSyncManager.remoteUrl)
                } catch (_: Exception) {}
            }

            // 2. Auto-load bundled sites.json if present and not empty
            try {
                val bytes = Res.readBytes("files/sites.json")
                val json = bytes.decodeToString()
                if (json.isNotBlank() && json.trim() != "[]") {
                    siteRepository.importJson(json)
                }
            } catch (_: Exception) {
                // Ignore if empty, missing, or failed to read
            }
        }

        // Highly optimized memoized filtering
        val filteredSites by remember(searchQuery, selectedCategory, sites) {
            derivedStateOf {
                siteRepository.searchSites(searchQuery, selectedCategory)
            }
        }

        // Hoisted stable callbacks for high-FPS LazyGrid recycling
        val onOpenSite = remember(navigator) {
            { site: SiteConfig ->
                if (navigator.lastItem !is PlayerScreen) {
                    navigator.push(PlayerScreen(siteId = site.id, initialUrl = site.url))
                }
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
                            Icon(
                                imageVector = CyberIcons.Logo,
                                contentDescription = "WatchIt Logo",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "WatchIt",
                                color = if (theme.isDark) theme.textPrimary else theme.primary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    },
                    actions = {
                        // Add Site Dialog Trigger
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(
                                imageVector = CyberIcons.Add,
                                contentDescription = "Add Site",
                                tint = theme.primary
                            )
                        }

                        // Dedicated Watch History Button with Recent Counter Badge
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
                            }
                        ) {
                            IconButton(
                                onClick = {
                                    if (navigator.lastItem !is HistoryScreen) {
                                        navigator.push(HistoryScreen())
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = CyberIcons.History,
                                    contentDescription = "Watch History",
                                    tint = if (history.isNotEmpty()) theme.secondary else theme.textPrimary
                                )
                            }
                        }

                        // Downloads Badge Button
                        BadgedBox(
                            badge = {
                                if (activeDownloads > 0) {
                                    Badge(
                                        containerColor = theme.primary,
                                        contentColor = Color.Black
                                    ) {
                                        Text("$activeDownloads")
                                    }
                                }
                            }
                        ) {
                            IconButton(onClick = {
                                if (navigator.lastItem !is DownloadsScreen) {
                                    navigator.push(DownloadsScreen())
                                }
                            }) {
                                Icon(
                                    imageVector = CyberIcons.Download,
                                    contentDescription = "Downloads",
                                    tint = if (activeDownloads > 0) theme.primary else theme.textPrimary
                                )
                            }
                        }

                        // Dedicated Settings Button
                        IconButton(
                            onClick = {
                                if (navigator.lastItem !is SettingsScreen) {
                                    navigator.push(SettingsScreen())
                                }
                            },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(
                                imageVector = CyberIcons.Settings,
                                contentDescription = "Settings & Catalog",
                                tint = theme.textPrimary
                            )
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
                        // 1. Search Bar Header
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
                        if (categoryChips.size > 1 || sites.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "categories") {
                                CategoryFilterRow(
                                    categories = categoryChips,
                                    selectedCategoryId = selectedCategory,
                                    onSelect = { selectedCategory = it }
                                )
                            }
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
                                        text = if (searchQuery.isNotEmpty()) {
                                            "No websites found matching \"$searchQuery\""
                                        } else {
                                            "No websites added yet. Tap '+' to add a site or open Settings to sync your JSON catalog!"
                                        },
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
                                    onToggleFavorite = { onToggleFav(site.id) },
                                    onDelete = { siteRepository.deleteCustomSite(site.id) }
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
                    },
                    onOpenJsonDialog = {
                        showJsonDialog = true
                    }
                )
            }

            // JSON Import / Export Dialog
            if (showJsonDialog) {
                JsonImportExportDialog(
                    onDismiss = { showJsonDialog = false },
                    onImport = { siteRepository.importJson(it) },
                    currentJsonProvider = { siteRepository.exportJson() }
                )
            }
        }
    }
}
