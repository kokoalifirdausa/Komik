package com.komikreader.app.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.Page
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.data.repository.LocalComicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val isLoading: Boolean = true,
    val comic: Comic? = null,
    val pages: List<Page> = emptyList(),
    val currentPageIndex: Int = 0,
    val readingMode: ReadingMode = ReadingMode.LEFT_TO_RIGHT,
    val errorMessage: String? = null
)

class ReaderViewModel(
    private val comicId: String,
    private val repository: LocalComicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        loadComic()
    }

    private fun loadComic() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val comic = repository.getComicById(comicId)
                    ?: error("Data komik tidak ditemukan di perpustakaan.")
                val pages = repository.loadPages(comic)
                if (pages.isEmpty()) {
                    error("File CBZ tidak memiliki halaman gambar.")
                }
                val initialPage = comic.lastReadPage.coerceIn(0, pages.lastIndex)
                Triple(comic, pages, initialPage)
            }.onSuccess { (comic, pages, initialPage) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        comic = comic,
                        pages = pages,
                        currentPageIndex = initialPage,
                        readingMode = comic.readingMode
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Gagal memuat halaman CBZ."
                    )
                }
            }
        }
    }

    fun onPageChanged(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0))
        if (clamped == state.currentPageIndex) return

        _uiState.update { it.copy(currentPageIndex = clamped) }
        viewModelScope.launch {
            repository.saveProgress(comicId, clamped)
        }
    }

    fun setReadingMode(mode: ReadingMode) {
        _uiState.update { it.copy(readingMode = mode) }
        viewModelScope.launch {
            repository.updateReadingMode(comicId, mode)
        }
    }

    class Factory(
        private val comicId: String,
        private val repository: LocalComicRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(comicId, repository) as T
        }
    }
}
