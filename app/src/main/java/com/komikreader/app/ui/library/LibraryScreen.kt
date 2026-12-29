package com.komikreader.app.ui.library

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.ui.reader.coil.CbzPageRequest
import com.komikreader.app.ui.theme.KomikTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onOpenComic: (String) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchActive by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedComicForOptions by remember { mutableStateOf<Comic?>(null) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importAndOpenCbz(uri)
        }
    }

    val launchFilePicker: () -> Unit = {
        openDocumentLauncher.launch(
            arrayOf(
                "application/vnd.comicbook+zip",
                "application/x-cbz",
                "application/zip",
                "application/octet-stream"
            )
        )
    }

    LaunchedEffect(Unit) {
        viewModel.openComicEvent.collect { comicId ->
            onOpenComic(comicId)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            if (searchActive) {
                TopAppBar(
                    title = {
                        TextField(
                            value = uiState.filter.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text("Cari judul atau kategori...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                viewModel.updateSearchQuery("")
                                searchActive = false
                            }
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup pencarian")
                        }
                    },
                    actions = {
                        if (uiState.filter.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hapus teks")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Perpustakaan",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${uiState.totalComicCount} komik • Lokal CBZ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { searchActive = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Cari komik")
                        }
                        IconButton(onClick = { showFilterSheet = true }) {
                            val hasStatusFilter = uiState.filter.statusFilter != LibraryStatusFilter.ALL ||
                                uiState.filter.sortOption != LibrarySortOption.LAST_READ
                            BadgedBox(
                                badge = {
                                    if (hasStatusFilter) {
                                        Badge(containerColor = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = "Filter & urutkan",
                                    tint = if (hasStatusFilter) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                        IconButton(onClick = onToggleDarkMode) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkMode) "Aktifkan mode terang" else "Aktifkan mode gelap"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = launchFilePicker,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Buka CBZ") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Baris chip kategori
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.availableCategories.forEach { category ->
                    FilterChip(
                        selected = uiState.filter.selectedCategory == category,
                        onClick = { viewModel.selectCategory(category) },
                        label = { Text(category) }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.totalComicCount == 0 && !uiState.isImporting -> {
                        EmptyLibraryState(onPickFile = launchFilePicker)
                    }

                    uiState.comics.isEmpty() && !uiState.isImporting -> {
                        EmptyFilterResultState(onReset = {
                            viewModel.resetFilters()
                            searchActive = false
                        })
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 4.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.comics, key = { it.id }) { comic ->
                                ComicGridItem(
                                    comic = comic,
                                    onClick = { onOpenComic(comic.id) },
                                    onLongClick = { selectedComicForOptions = comic },
                                    onMoreClick = { selectedComicForOptions = comic }
                                )
                            }
                        }
                    }
                }

                if (uiState.isImporting) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Membaca file CBZ...",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterSortBottomSheet(
            filterState = uiState.filter,
            onSelectStatus = viewModel::selectStatusFilter,
            onSelectSort = viewModel::selectSortOption,
            onReset = {
                viewModel.resetFilters()
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    val activeComic = selectedComicForOptions?.let { chosen ->
        uiState.comics.firstOrNull { it.id == chosen.id } ?: chosen
    }
    if (activeComic != null) {
        ComicOptionsBottomSheet(
            comic = activeComic,
            suggestedCategories = uiState.availableCategories.filter { it != LibraryFilterState.CATEGORY_ALL },
            onContinueReading = {
                selectedComicForOptions = null
                onOpenComic(activeComic.id)
            },
            onToggleFavorite = { viewModel.toggleFavorite(activeComic) },
            onSaveTitle = { newTitle -> viewModel.updateTitle(activeComic.id, newTitle) },
            onSaveCategory = { newCategory -> viewModel.updateCategory(activeComic.id, newCategory) },
            onSelectReadingMode = { mode -> viewModel.updateReadingMode(activeComic.id, mode) },
            onDelete = {
                selectedComicForOptions = null
                viewModel.deleteComic(activeComic.id)
            },
            onDismiss = { selectedComicForOptions = null }
        )
    }
}

@Composable
private fun EmptyLibraryState(onPickFile: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Belum ada komik lokal",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Ketuk tombol \"Buka CBZ\" untuk memilih file .cbz atau .zip dari penyimpanan perangkatmu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onPickFile) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Pilih File CBZ")
        }
    }
}

@Composable
private fun EmptyFilterResultState(onReset: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Tidak ada komik yang cocok",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Coba ubah kata kunci pencarian, kategori, atau filter status baca.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onReset) {
            Text("Reset Filter")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComicGridItem(
    comic: Comic,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
        ) {
            if (comic.coverEntryName != null) {
                AsyncImage(
                    model = CbzPageRequest(
                        uriString = comic.uriString,
                        entryName = comic.coverEntryName
                    ),
                    contentDescription = comic.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!comic.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = comic.coverUrl,
                    contentDescription = comic.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Book,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Badge progres halaman + favorit di pojok kiri atas
            val currentDisplay = (comic.lastReadPage + 1).coerceAtMost(comic.pageCount.coerceAtLeast(1))
            Row(
                modifier = Modifier
                    .padding(8.dp)
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KomikTokens.ScrimStrong)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$currentDisplay/${comic.pageCount}",
                        color = KomikTokens.OverlayTextPrimary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                if (comic.isFavorite) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(KomikTokens.ScrimStrong)
                            .padding(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorit",
                            tint = KomikTokens.FavoriteAccent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Tombol opsi komik: area sentuh 48dp penuh dengan visual pill ringkas
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(KomikTokens.ScrimStrong),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi komik ${comic.title}",
                        tint = KomikTokens.OverlayTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Gradien + kategori + judul + bar progres
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, KomikTokens.ScrimStrong)
                        )
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = comic.category,
                        color = KomikTokens.OverlayAccentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = comic.title,
                        color = KomikTokens.OverlayTextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (comic.lastReadAt > 0L || comic.lastReadPage > 0) {
                    LinearProgressIndicator(
                        progress = { comic.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = KomikTokens.CoverTrackOverlay
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSortBottomSheet(
    filterState: LibraryFilterState,
    onSelectStatus: (LibraryStatusFilter) -> Unit,
    onSelectSort: (LibrarySortOption) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Filter & Urutkan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onReset) {
                    Text("Reset")
                }
            }

            Text(
                text = "Status Baca",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LibraryStatusFilter.entries.forEach { status ->
                    FilterChip(
                        selected = filterState.statusFilter == status,
                        onClick = { onSelectStatus(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = "Urutkan Berdasarkan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LibrarySortOption.entries.forEach { option ->
                    FilterChip(
                        selected = filterState.sortOption == option,
                        onClick = { onSelectSort(option) },
                        label = { Text(option.label) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ComicOptionsBottomSheet(
    comic: Comic,
    suggestedCategories: List<String>,
    onContinueReading: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveTitle: (String) -> Unit,
    onSaveCategory: (String) -> Unit,
    onSelectReadingMode: (ReadingMode) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleInput by remember(comic.id) { mutableStateOf(comic.title) }
    var categoryInput by remember(comic.id) { mutableStateOf(comic.category) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comic.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Halaman ${comic.lastReadPage + 1}/${comic.pageCount} • ${comic.readingMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (comic.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Toggle favorit",
                        tint = if (comic.isFavorite) KomikTokens.FavoriteAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onContinueReading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (comic.lastReadPage > 0) "Lanjut Baca (Hal. ${comic.lastReadPage + 1})" else "Mulai Baca")
            }

            HorizontalDivider()

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Judul Komik") },
                singleLine = true,
                trailingIcon = {
                    if (titleInput.trim() != comic.title && titleInput.isNotBlank()) {
                        TextButton(onClick = { onSaveTitle(titleInput) }) {
                            Text("Simpan")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = categoryInput,
                onValueChange = { categoryInput = it },
                label = { Text("Kategori") },
                singleLine = true,
                trailingIcon = {
                    if (categoryInput.trim() != comic.category && categoryInput.isNotBlank()) {
                        TextButton(onClick = { onSaveCategory(categoryInput) }) {
                            Text("Simpan")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                suggestedCategories.forEach { cat ->
                    FilterChip(
                        selected = comic.category.equals(cat, ignoreCase = true),
                        onClick = {
                            categoryInput = cat
                            onSaveCategory(cat)
                        },
                        label = { Text(cat) }
                    )
                }
            }

            Text(
                text = "Mode Baca Default",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReadingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = comic.readingMode == mode,
                        onClick = { onSelectReadingMode(mode) },
                        label = {
                            Text(
                                when (mode) {
                                    ReadingMode.LEFT_TO_RIGHT -> "LTR"
                                    ReadingMode.RIGHT_TO_LEFT -> "RTL"
                                    ReadingMode.VERTICAL -> "Webtoon"
                                }
                            )
                        }
                    )
                }
            }

            HorizontalDivider()

            TextButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Hapus dari Perpustakaan",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
