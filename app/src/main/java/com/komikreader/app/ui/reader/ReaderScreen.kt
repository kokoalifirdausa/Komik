package com.komikreader.app.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.ui.reader.coil.CbzPageRequest
import com.komikreader.app.ui.theme.KomikTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var controlsVisible by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KomikTokens.ReaderBackground)
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }

            uiState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(12.dp))
                    FilterChip(
                        selected = true,
                        onClick = onBack,
                        label = { Text("Kembali") }
                    )
                }
            }

            uiState.pages.isNotEmpty() -> {
                when (uiState.readingMode) {
                    ReadingMode.LEFT_TO_RIGHT,
                    ReadingMode.RIGHT_TO_LEFT -> {
                        PagedReaderContent(
                            pages = uiState.pages,
                            initialPage = uiState.currentPageIndex,
                            reverseLayout = uiState.readingMode == ReadingMode.RIGHT_TO_LEFT,
                            onPageChanged = viewModel::onPageChanged,
                            onToggleControls = { controlsVisible = !controlsVisible }
                        )
                    }

                    ReadingMode.VERTICAL -> {
                        WebtoonReaderContent(
                            pages = uiState.pages,
                            initialPage = uiState.currentPageIndex,
                            onPageChanged = viewModel::onPageChanged,
                            onToggleControls = { controlsVisible = !controlsVisible }
                        )
                    }
                }
            }
        }

        // Top Bar overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(KomikTokens.ScrimStrong, KomikTokens.ScrimSoft, Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = KomikTokens.OverlayTextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.comic?.title ?: "Memuat...",
                        color = KomikTokens.OverlayTextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.pages.isNotEmpty()) {
                        Text(
                            text = "Halaman ${uiState.currentPageIndex + 1} dari ${uiState.pages.size}",
                            color = KomikTokens.OverlayTextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Bottom Bar overlay (mode baca + slider halaman + tombol navigasi cepat)
        AnimatedVisibility(
            visible = controlsVisible && uiState.pages.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, KomikTokens.ScrimSoft, KomikTokens.ScrimStrong)
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.onPageChanged(uiState.currentPageIndex - 1) },
                        enabled = uiState.currentPageIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Halaman sebelumnya",
                            tint = if (uiState.currentPageIndex > 0) KomikTokens.OverlayTextPrimary else KomikTokens.OverlayTextSecondary.copy(alpha = 0.4f)
                        )
                    }
                    Text(
                        text = "${uiState.currentPageIndex + 1}",
                        color = KomikTokens.OverlayTextPrimary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = uiState.currentPageIndex.toFloat(),
                        onValueChange = { viewModel.onPageChanged(it.toInt()) },
                        valueRange = 0f..(uiState.pages.size - 1).coerceAtLeast(1).toFloat(),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    Text(
                        text = "${uiState.pages.size}",
                        color = KomikTokens.OverlayTextPrimary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(
                        onClick = { viewModel.onPageChanged(uiState.currentPageIndex + 1) },
                        enabled = uiState.currentPageIndex < uiState.pages.lastIndex
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Halaman berikutnya",
                            tint = if (uiState.currentPageIndex < uiState.pages.lastIndex) KomikTokens.OverlayTextPrimary else KomikTokens.OverlayTextSecondary.copy(alpha = 0.4f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.readingMode == mode,
                            onClick = { viewModel.setReadingMode(mode) },
                            label = {
                                Text(
                                    text = when (mode) {
                                        ReadingMode.LEFT_TO_RIGHT -> "LTR"
                                        ReadingMode.RIGHT_TO_LEFT -> "RTL"
                                        ReadingMode.VERTICAL -> "Webtoon"
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PagedReaderContent(
    pages: List<Page>,
    initialPage: Int,
    reverseLayout: Boolean,
    onPageChanged: (Int) -> Unit,
    onToggleControls: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, pages.lastIndex),
        pageCount = { pages.size }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { onPageChanged(it) }
    }

    LaunchedEffect(initialPage) {
        val target = initialPage.coerceIn(0, pages.lastIndex)
        if (pagerState.currentPage != target) {
            scope.launch {
                pagerState.scrollToPage(target)
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        reverseLayout = reverseLayout,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize()
    ) { pageIndex ->
        ZoomableComicPage(
            page = pages[pageIndex],
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            onTap = onToggleControls
        )
    }
}

@Composable
private fun WebtoonReaderContent(
    pages: List<Page>,
    initialPage: Int,
    onPageChanged: (Int) -> Unit,
    onToggleControls: () -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialPage.coerceIn(0, pages.lastIndex)
    )

    val firstVisibleIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    LaunchedEffect(firstVisibleIndex) {
        onPageChanged(firstVisibleIndex)
    }

    LaunchedEffect(initialPage) {
        val target = initialPage.coerceIn(0, pages.lastIndex)
        if (listState.firstVisibleItemIndex != target && !listState.isScrollInProgress) {
            listState.scrollToItem(target)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onToggleControls() })
            }
    ) {
        itemsIndexed(pages, key = { idx, page -> "${idx}_${page.entryName}" }) { _, page ->
            val model = page.toCoilModel()
            SubcomposeAsyncImage(
                model = model,
                contentDescription = "Halaman ${page.index + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.LightGray)
                    }
                }
            )
        }
    }
}

@Composable
private fun ZoomableComicPage(
    page: Page,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
    onTap: () -> Unit
) {
    var scale by remember(page.index) { mutableFloatStateOf(1f) }
    var offset by remember(page.index) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .pointerInput(page.index) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    }
                )
            }
            .pointerInput(page.index) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    if (newScale > 1f) {
                        val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                        val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                        offset = Offset(
                            x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                            y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                        )
                    } else {
                        offset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = page.toCoilModel(),
            contentDescription = "Halaman ${page.index + 1}",
            contentScale = contentScale,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            loading = {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.LightGray)
                }
            }
        )
    }
}

private fun Page.toCoilModel(): Any? {
    return if (archiveUri != null && entryName != null) {
        CbzPageRequest(uriString = archiveUri, entryName = entryName)
    } else {
        imageUrl
    }
}
