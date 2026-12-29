package com.komikreader.app.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.repository.LocalComicRepository
import com.komikreader.app.data.source.remote.ApiChapter
import com.komikreader.app.data.source.remote.ApiComic
import com.komikreader.app.data.source.remote.ComicApiSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreDetailUiState(
    val isLoading: Boolean = true,
    val comic: ApiComic? = null,
    val chapters: List<ApiChapter> = emptyList(),
    val chapterPage: Int = 1,
    val chaptersHasNext: Boolean = false,
    val chaptersOrder: String = "desc",
    val isLoadingMoreChapters: Boolean = false,
    val openingChapterId: String? = null,
    val errorMessage: String? = null
)

class ExploreDetailViewModel(
    private val source: String,
    private val comicId: String,
    private val apiSource: ComicApiSource,
    private val repository: LocalComicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreDetailUiState())
    val uiState: StateFlow<ExploreDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                coroutineScope {
                    val comicDeferred = async { apiSource.fetchComic(source, comicId) }
                    val chaptersDeferred = async {
                        apiSource.fetchChapters(source, comicId, page = 1, limit = 50, order = "desc")
                    }
                    comicDeferred.await() to chaptersDeferred.await()
                }
            }.onSuccess { (comic, chapters) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        comic = comic,
                        chapters = chapters.items,
                        chapterPage = 1,
                        chaptersHasNext = chapters.hasNext,
                        chaptersOrder = "desc"
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = throwable.message ?: "Gagal memuat detail komik.")
                }
            }
        }
    }

    fun toggleChapterOrder() {
        val newOrder = if (_uiState.value.chaptersOrder == "desc") "asc" else "desc"
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreChapters = true, errorMessage = null) }
            runCatching { apiSource.fetchChapters(source, comicId, page = 1, limit = 50, order = newOrder) }
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            chaptersOrder = newOrder,
                            chapters = result.items,
                            chapterPage = 1,
                            chaptersHasNext = result.hasNext,
                            isLoadingMoreChapters = false
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoadingMoreChapters = false,
                            errorMessage = throwable.message ?: "Gagal memuat daftar chapter."
                        )
                    }
                }
        }
    }

    fun loadMoreChapters() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMoreChapters || !state.chaptersHasNext) return
        val nextPage = state.chapterPage + 1
        val order = state.chaptersOrder
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreChapters = true, errorMessage = null) }
            runCatching { apiSource.fetchChapters(source, comicId, page = nextPage, limit = 50, order = order) }
                .onSuccess { result ->
                    _uiState.update { current ->
                        if (current.chaptersOrder != order) {
                            return@update current.copy(isLoadingMoreChapters = false)
                        }
                        current.copy(
                            chapters = (current.chapters + result.items).distinctBy { it.id },
                            chapterPage = nextPage,
                            chaptersHasNext = result.hasNext,
                            isLoadingMoreChapters = false
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoadingMoreChapters = false,
                            errorMessage = throwable.message ?: "Gagal memuat daftar chapter."
                        )
                    }
                }
        }
    }

    fun openChapter(chapter: ApiChapter, onReady: (String) -> Unit) {
        val state = _uiState.value
        if (state.openingChapterId != null) return
        val comic = state.comic ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(openingChapterId = chapter.id, errorMessage = null) }
            runCatching {
                val detail = apiSource.fetchChapter(source, chapter.id)
                if (detail.pages.isEmpty()) error("Chapter tidak memiliki halaman gambar.")
                val cover = comic.cover?.takeIf { it.isNotBlank() }?.let { apiSource.imageProxyUrl(it, source) }
                repository.importOnlineChapter(
                    source = source,
                    comicId = comic.id,
                    comicTitle = comic.title,
                    coverUrl = cover,
                    chapterId = chapter.id,
                    chapterTitle = detail.title ?: chapter.title,
                    chapterNumber = detail.number ?: chapter.number,
                    pageCount = detail.pages.size,
                    type = comic.type
                )
            }.onSuccess { savedComic ->
                _uiState.update { it.copy(openingChapterId = null) }
                onReady(savedComic.id)
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        openingChapterId = null,
                        errorMessage = throwable.message ?: "Gagal membuka chapter."
                    )
                }
            }
        }
    }

    fun proxiedCover(comic: ApiComic): String? {
        val cover = comic.cover?.takeIf { it.isNotBlank() } ?: return null
        return apiSource.imageProxyUrl(cover, source)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val source: String,
        private val comicId: String,
        private val apiSource: ComicApiSource,
        private val repository: LocalComicRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExploreDetailViewModel(source, comicId, apiSource, repository) as T
        }
    }
}
