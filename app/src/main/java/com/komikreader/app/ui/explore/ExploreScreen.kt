package com.komikreader.app.ui.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.komikreader.app.data.source.remote.ApiComic
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    onOpenComic: (source: String, comicId: String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Jelajah Online",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sumber: comic-api",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.apiUrl,
                    onValueChange = viewModel::updateApiUrl,
                    label = { Text("URL server comic-api") },
                    placeholder = { Text("http://10.0.2.2:4100") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = viewModel::applyApiUrl) {
                    Text("Terapkan")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.sources.forEach { source ->
                    FilterChip(
                        selected = uiState.source == source.id,
                        onClick = { viewModel.selectSource(source.id) },
                        label = { Text(source.name) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploreTab.entries.forEach { tab ->
                    FilterChip(
                        selected = uiState.tab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        label = { Text(tab.label) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (uiState.tab) {
                    ExploreTab.HOME -> HomeTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onOpenComic = onOpenComic
                    )

                    ExploreTab.RANKING -> RankingTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onOpenComic = onOpenComic
                    )

                    ExploreTab.SEARCH -> SearchTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onOpenComic = onOpenComic
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    uiState: ExploreUiState,
    viewModel: ExploreViewModel,
    onOpenComic: (source: String, comicId: String) -> Unit
) {
    val home = uiState.home
    when {
        uiState.isLoading && home == null -> CenteredProgress()

        home == null -> CenteredMessage(
            message = "Belum ada data beranda. Pastikan server comic-api berjalan dan URL sudah benar.",
            actionLabel = "Coba Lagi",
            onAction = viewModel::refresh
        )

        home.sections.isEmpty() -> CenteredMessage(message = "Server tidak mengembalikan bagian beranda.")

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(home.sections, key = { it.key }) { section ->
                Column {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(section.items, key = { "${section.key}_${it.id}" }) { comic ->
                            PosterCard(
                                comic = comic,
                                coverUrl = viewModel.proxiedCover(comic),
                                onClick = { onOpenComic(comic.source.ifBlank { uiState.source }, comic.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingTabContent(
    uiState: ExploreUiState,
    viewModel: ExploreViewModel,
    onOpenComic: (source: String, comicId: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExplorePeriod.entries.forEach { period ->
                FilterChip(
                    selected = uiState.rankingPeriod == period,
                    onClick = { viewModel.selectPeriod(period) },
                    label = { Text(period.label) }
                )
            }
        }

        when {
            uiState.isLoading && uiState.ranking.isEmpty() -> CenteredProgress()

            uiState.ranking.isEmpty() -> CenteredMessage(
                message = "Tidak ada data peringkat untuk periode ini.",
                actionLabel = "Coba Lagi",
                onAction = viewModel::refresh
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(uiState.ranking, key = { _, comic -> comic.id }) { index, comic ->
                    ComicRow(
                        comic = comic,
                        coverUrl = viewModel.proxiedCover(comic),
                        rank = index + 1,
                        onClick = { onOpenComic(comic.source.ifBlank { uiState.source }, comic.id) }
                    )
                }
                if (uiState.rankingHasNext) {
                    item(key = "load_more_ranking") {
                        LoadMoreButton(
                            isLoading = uiState.isLoadingMore,
                            onClick = viewModel::loadMoreRanking
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTabContent(
    uiState: ExploreUiState,
    viewModel: ExploreViewModel,
    onOpenComic: (source: String, comicId: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::updateSearchQuery,
            label = { Text("Cari judul komik...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
            trailingIcon = {
                IconButton(onClick = viewModel::submitSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "Cari")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExploreSearchSort.entries.forEach { sort ->
                FilterChip(
                    selected = uiState.searchSort == sort,
                    onClick = { viewModel.selectSearchSort(sort) },
                    label = { Text(sort.label) }
                )
            }
        }

        when {
            uiState.searchQuery.isBlank() && uiState.searchResults.isEmpty() -> CenteredMessage(
                message = "Ketik judul lalu tekan Enter atau ikon cari untuk mencari komik di server."
            )

            uiState.isLoading && uiState.searchResults.isEmpty() -> CenteredProgress()

            uiState.searchResults.isEmpty() -> CenteredMessage(
                message = "Tidak ada hasil untuk \"${uiState.searchQuery.trim()}\"."
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(uiState.searchResults, key = { _, comic -> comic.id }) { _, comic ->
                    ComicRow(
                        comic = comic,
                        coverUrl = viewModel.proxiedCover(comic),
                        rank = null,
                        onClick = { onOpenComic(comic.source.ifBlank { uiState.source }, comic.id) }
                    )
                }
                if (uiState.searchHasNext) {
                    item(key = "load_more_search") {
                        LoadMoreButton(
                            isLoading = uiState.isLoadingMore,
                            onClick = viewModel::loadMoreSearch
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterCard(
    comic: ApiComic,
    coverUrl: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(124.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
        ) {
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = comic.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = comic.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = comic.metaLine()
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ComicRow(
    comic: ApiComic,
    coverUrl: String?,
    rank: Int?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (rank != null) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 80.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = comic.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = comic.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = comic.metaLine()
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val alt = comic.altTitle
                if (!alt.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = alt,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadMoreButton(isLoading: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        FilledTonalButton(onClick = onClick, enabled = !isLoading) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (isLoading) "Memuat..." else "Muat Lebih Banyak")
        }
    }
}

@Composable
private fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun CenteredMessage(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

internal fun ApiComic.metaLine(): String = listOfNotNull(
    type?.takeIf { it.isNotBlank() },
    status?.takeIf { it.isNotBlank() },
    rating?.let { "★ ${String.format(Locale.US, "%.1f", it)}" },
    latestChapter?.let { "Ch. ${formatNumber(it)}" }
).joinToString(" • ")

internal fun formatNumber(value: Double): String {
    return if (value == Math.floor(value)) value.toLong().toString() else value.toString()
}
