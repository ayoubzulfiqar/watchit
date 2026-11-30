package com.ayoubzulfiqar.watchit.presentation.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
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
import com.ayoubzulfiqar.watchit.data.repository.SiteSortMode
import com.ayoubzulfiqar.watchit.domain.download.DownloadRepository
import com.ayoubzulfiqar.watchit.domain.model.SiteCategory
import com.ayoubzulfiqar.watchit.domain.model.SiteConfig
import com.ayoubzulfiqar.watchit.presentation.components.AddSiteDialog
import com.ayoubzulfiqar.watchit.presentation.components.CategoryChipData
import com.ayoubzulfiqar.watchit.presentation.components.CategoryFilterRow
import com.ayoubzulfiqar.watchit.presentation.components.ContinueWatchingRail
import com.ayoubzulfiqar.watchit.presentation.components.JsonImportExportDialog
import com.ayoubzulfiqar.watchit.presentation.components.SiteCard
import com.ayoubzulfiqar.watchit.presentation.screens.downloads.DownloadsScreen
import com.ayoubzulfiqar.watchit.presentation.screens.history.HistoryScreen
import com.ayoubzulfiqar.watchit.presentation.screens.player.PlayerScreen
import com.ayoubzulfiqar.watchit.presentation.screens.settings.SettingsScreen
import com.ayoubzulfiqar.watchit.presentation.theme.CyberIcons
import com.ayoubzulfiqar.watchit.presentation.theme.WatchItTheme
import com.ayoubzulfiqar.watchit.presentation.util.UndoManager
import kotlinx.coroutines.delay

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
        val activeDownloads by DownloadRepository.activeCount.collectAsState()
        val isSyncing = CatalogSyncManager.isSyncing

        var searchQuery by rememberSaveable { mutableStateOf("") }
        var debouncedQuery by rememberSaveable { mutableStateOf("") }
        var sortModeKey by rememberSaveable { mutableStateOf(SiteSortMode.FAVORITES_FIRST.name) }
        val sortMode = SiteSortMode.entries.firstOrNull { it.name == sortModeKey } ?: SiteSortMode.FAVORITES_FIRST
        var selectedCategory by rememberSaveable { mutableStateOf(SiteCategory.ALL) }

        // Large catalogs: filter on a short debounce instead of on every keystroke.
        LaunchedEffect(searchQuery, sites.size) {
            if (searchQuery.isEmpty() || sites.size < 150) {
                debouncedQuery = searchQuery
            } else {
                delay(120)
                debouncedQuery = searchQuery
            }
        }
        var showAddDialog by remember { mutableStateOf(false) }
        var showJsonDialog by remember { mutableStateOf(false) }
        var siteToEdit by remember { mutableStateOf<SiteConfig?>(null) }

        // Dynamically extract categories from catalog sites with exact counts
        val categoryChips by remember(sites) {
            derivedStateOf {
                val chips = mutableListOf<CategoryChipData>()
                chips.add(CategoryChipData(id = SiteCategory.ALL, label = "All Sites", count = sites.size))

                val favoriteCount = sites.count { it.isFavorite }
                if (favoriteCount > 0) {
                    chips.add(CategoryChipData(id = FAVORITES_FILTER, label = "★ Favorites", count = favoriteCount))
                }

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

                val discovered = categoryMap.values.map { (displayLabel, count) ->
                    CategoryChipData(id = displayLabel, label = displayLabel, count = count)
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

        val filteredSites by remember(debouncedQuery, selectedCategory, sortMode, sites) {
            derivedStateOf {
                if (selectedCategory == FAVORITES_FILTER) {
                    siteRepository.searchSites(debouncedQuery, SiteCategory.ALL, sortMode).filter { it.isFavorite }
                } else {
                    siteRepository.searchSites(debouncedQuery, selectedCategory, sortMode)
                }
            }
        }

        val knownCategories = remember(sites) { siteRepository.getKnownCategories() }

        val onOpenSite = remember(navigator) {
            { site: SiteConfig ->
                if (navigator.lastItem !is PlayerScreen) {
                    navigator.push(PlayerScreen(siteId = site.id, initialUrl = site.url))
                }
            }
        }
        val onToggleFav = remember(siteRepository) {
            { siteId: String -> siteRepository.toggleFavorite(siteId) }
        }
        val onDeleteSite: (SiteConfig) -> Unit = { site ->
            siteRepository.deleteCustomSite(site.id)
            UndoManager.show(
                message = "Removed ${site.name}",
                actionLabel = "UNDO",
                duration = SnackbarDuration.Short
            ) {
                siteRepository.addCustomSite(site)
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
                            if (isSyncing) {
                                Spacer(modifier = Modifier.width(10.dp))
                                CircularProgressIndicator(color = theme.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(CyberIcons.Add, contentDescription = "Add Site", tint = theme.primary)
                        }

                        BadgedBox(
                            badge = {
                                if (history.isNotEmpty()) {
                                    Badge(containerColor = theme.primary, contentColor = theme.onPrimary) {
                                        Text(if (history.size > 99) "99+" else "${history.size}")
                                    }
                                }
                            }
                        ) {
                            IconButton(onClick = {
                                if (navigator.lastItem !is HistoryScreen) navigator.push(HistoryScreen())
                            }) {
                                Icon(CyberIcons.History, contentDescription = "Watch History", tint = theme.primary)
                            }
                        }

                        BadgedBox(
                            badge = {
                                if (activeDownloads > 0) {
                                    Badge(containerColor = theme.primary, contentColor = theme.onPrimary) {
                                        Text("$activeDownloads")
                                    }
                                }
                            }
                        ) {
                            IconButton(onClick = {
                                if (navigator.lastItem !is DownloadsScreen) navigator.push(DownloadsScreen())
                            }) {
                                Icon(CyberIcons.Download, contentDescription = "Downloads", tint = theme.primary)
                            }
                        }

                        IconButton(
                            onClick = {
                                if (navigator.lastItem !is SettingsScreen) navigator.push(SettingsScreen())
                            },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(CyberIcons.Settings, contentDescription = "Settings & Catalog", tint = theme.primary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = theme.background)
                )
            },
            containerColor = theme.background,
            modifier = Modifier.navigationBarsPadding()
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val screenWidth = maxWidth
                val columnCount = when {
                    screenWidth < 600.dp -> 2
                    screenWidth < 840.dp -> 3
                    screenWidth < 1200.dp -> 4
                    else -> 6
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1400.dp)
                    ) {
                        // 1. Search Bar Header
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = if (sites.isEmpty()) "Search your catalog..." else "Search ${sites.size} site${if (sites.size == 1) "" else "s"}...",
                                        color = theme.textMuted,
                                        fontSize = 13.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(CyberIcons.Search, contentDescription = "Search", tint = theme.primary, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }

                        // 2. Continue watching rail (only on the unfiltered home view)
                        if (history.isNotEmpty() && searchQuery.isBlank() && selectedCategory == SiteCategory.ALL) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "continue") {
                                ContinueWatchingRail(
                                    history = history.take(12),
                                    onResume = { item ->
                                        if (navigator.lastItem !is PlayerScreen) {
                                            navigator.push(PlayerScreen(siteId = item.siteId, initialUrl = item.videoUrl))
                                        }
                                    },
                                    horizontalPadding = 0.dp
                                )
                            }
                        }

                        // 3. Category Filter Chips Header
                        if (sites.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "categories") {
                                CategoryFilterRow(
                                    categories = categoryChips,
                                    selectedCategoryId = selectedCategory,
                                    onSelect = { selectedCategory = it },
                                    horizontalPadding = 0.dp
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
                                    text = if (filteredSites.size == sites.size) {
                                        "CATALOG (${sites.size} SITE${if (sites.size == 1) "" else "S"})"
                                    } else {
                                        "CATALOG (${filteredSites.size} OF ${sites.size})"
                                    },
                                    color = theme.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                if (sites.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val modes = SiteSortMode.entries
                                                sortModeKey = modes[(modes.indexOf(sortMode) + 1) % modes.size].name
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = CyberIcons.Sort,
                                            contentDescription = "Change sort order",
                                            tint = theme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = sortMode.label,
                                            color = theme.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Empty State or Sites Grid Items
                        if (filteredSites.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                EmptyCatalogState(
                                    hasQuery = searchQuery.isNotEmpty(),
                                    query = searchQuery,
                                    catalogEmpty = sites.isEmpty(),
                                    onAddSite = { showAddDialog = true },
                                    onImportJson = { showJsonDialog = true },
                                    onOpenSettings = {
                                        if (navigator.lastItem !is SettingsScreen) navigator.push(SettingsScreen())
                                    }
                                )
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
                                    onDelete = { onDeleteSite(site) },
                                    onEdit = { siteToEdit = site }
                                )
                            }
                        }
                    }
                }
            }

            if (showAddDialog) {
                AddSiteDialog(
                    onDismiss = { showAddDialog = false },
                    onAdd = { newSite -> siteRepository.addCustomSite(newSite) },
                    categorySuggestions = knownCategories,
                    onOpenJsonDialog = { showJsonDialog = true }
                )
            }

            siteToEdit?.let { editing ->
                AddSiteDialog(
                    onDismiss = { siteToEdit = null },
                    onAdd = { updated -> siteRepository.updateCustomSite(editing.id, updated) },
                    existing = editing,
                    categorySuggestions = knownCategories
                )
            }

            if (showJsonDialog) {
                JsonImportExportDialog(
                    onDismiss = { showJsonDialog = false },
                    onImport = { siteRepository.importJson(it) },
                    currentJsonProvider = { siteRepository.exportJson() }
                )
            }
        }
    }

    companion object {
        const val FAVORITES_FILTER = "__favorites__"
    }
}

@Composable
private fun EmptyCatalogState(
    hasQuery: Boolean,
    query: String,
    catalogEmpty: Boolean,
    onAddSite: () -> Unit,
    onImportJson: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val theme = WatchItTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (hasQuery) CyberIcons.Search else CyberIcons.Globe,
            contentDescription = null,
            tint = theme.textMuted,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = when {
                hasQuery -> "No websites match \"$query\""
                catalogEmpty -> "Your catalog is empty"
                else -> "Nothing in this category yet"
            },
            color = theme.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = when {
                hasQuery -> "Try a different name, domain or category."
                else -> "Add a website, paste a JSON catalog, or sync one from a remote URL in Settings."
            },
            color = theme.textMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        if (!hasQuery) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddSite,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary, contentColor = theme.onPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(CyberIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add site", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onImportJson,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.primary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(CyberIcons.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import JSON", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            TextButton(onClick = onOpenSettings) {
                Text("Sync from a remote catalog", color = theme.secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
