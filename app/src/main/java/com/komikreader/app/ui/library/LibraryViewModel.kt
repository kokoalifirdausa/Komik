package com.komikreader.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.model.ReadingMode
import com.komikreader.app.data.repository.LocalComicRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryStatusFilter(val label: String) {
    ALL("Semua"),
    UNREAD("Belum Dibaca"),
    IN_PROGRESS("Sedang Dibaca"),
    COMPLETED("Selesai"),
    FAVORITE("Favorit")
}

enum class LibrarySortOption(val label: String) {
    LAST_READ("Terakhir Dibaca"),
    NEWEST_ADDED("Terbaru Ditambahkan"),
    TITLE_ASC("Judul (A–Z)"),
    PAGE_COUNT_DESC("Halaman Terbanyak")
}

data class LibraryFilterState(
    val searchQuery: String = "",
    val selectedCategory: String = CATEGORY_ALL,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val sortOption: LibrarySortOption = LibrarySortOption.LAST_READ
) {
    companion object {
        const val CATEGORY_ALL = "Semua"
    }
}

data class LibraryUiState(
    val comics: List<Comic> = emptyList(),
    val totalComicCount: Int = 0,
    val availableCategories: List<String> = defaultCategories,
    val filter: LibraryFilterState = LibraryFilterState(),
    val isImporting: Boolean = false,
    val errorMessage: String? = null
) {
    val hasActiveFilter: Boolean
        get() = filter.statusFilter != LibraryStatusFilter.ALL ||
            filter.selectedCategory != LibraryFilterState.CATEGORY_ALL ||
            filter.searchQuery.isNotBlank()

    companion object {
        val defaultCategories = listOf("Lokal", "Manga", "Manhwa", "Manhua", "Komik Barat")
    }
}

class LibraryViewModel(
    private val repository: LocalComicRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(LibraryFilterState())
    private val isImporting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val _openComicEvent = MutableSharedFlow<String>()
    val openComicEvent = _openComicEvent.asSharedFlow()

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeComics(),
        filterState,
        isImporting,
        errorMessage
    ) { allComics, filter, importing, error ->
        val categories = buildList {
            add(LibraryFilterState.CATEGORY_ALL)
            val combined = (LibraryUiState.defaultCategories + allComics.map { it.category })
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            addAll(combined)
        }

        val query = filter.searchQuery.trim()
        val filtered = allComics
            .asSequence()
            .filter { comic ->
                if (filter.selectedCategory == LibraryFilterState.CATEGORY_ALL) true
                else comic.category.equals(filter.selectedCategory, ignoreCase = true)
            }
            .filter { comic ->
                when (filter.statusFilter) {
                    LibraryStatusFilter.ALL -> true
                    LibraryStatusFilter.UNREAD -> comic.isUnread
                    LibraryStatusFilter.IN_PROGRESS -> comic.isInProgress
                    LibraryStatusFilter.COMPLETED -> comic.isCompleted
                    LibraryStatusFilter.FAVORITE -> comic.isFavorite
                }
            }
            .filter { comic ->
                if (query.isEmpty()) true
                else comic.title.contains(query, ignoreCase = true) ||
                    comic.category.contains(query, ignoreCase = true)
            }
            .toList()

        val sorted = when (filter.sortOption) {
            LibrarySortOption.LAST_READ ->
                filtered.sortedByDescending { if (it.lastReadAt > 0L) it.lastReadAt else it.addedAt }
            LibrarySortOption.NEWEST_ADDED ->
                filtered.sortedByDescending { it.addedAt }
            LibrarySortOption.TITLE_ASC ->
                filtered.sortedBy { it.title.lowercase() }
            LibrarySortOption.PAGE_COUNT_DESC ->
                filtered.sortedByDescending { it.pageCount }
        }

        LibraryUiState(
            comics = sorted,
            totalComicCount = allComics.size,
            availableCategories = categories,
            filter = filter,
            isImporting = importing,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: String) {
        filterState.update { it.copy(selectedCategory = category) }
    }

    fun selectStatusFilter(status: LibraryStatusFilter) {
        filterState.update { it.copy(statusFilter = status) }
    }

    fun selectSortOption(sort: LibrarySortOption) {
        filterState.update { it.copy(sortOption = sort) }
    }

    fun resetFilters() {
        filterState.value = LibraryFilterState()
    }

    fun importAndOpenCbz(uri: Uri) {
        viewModelScope.launch {
            isImporting.value = true
            errorMessage.value = null
            runCatching {
                repository.importCbz(uri)
            }.onSuccess { comic ->
                _openComicEvent.emit(comic.id)
            }.onFailure { throwable ->
                errorMessage.value = throwable.message ?: "Gagal membuka file CBZ."
            }
            isImporting.value = false
        }
    }

    fun updateCategory(comicId: String, category: String) {
        viewModelScope.launch {
            repository.updateCategory(comicId, category)
        }
    }

    fun toggleFavorite(comic: Comic) {
        viewModelScope.launch {
            repository.updateFavorite(comic.id, !comic.isFavorite)
        }
    }

    fun updateReadingMode(comicId: String, mode: ReadingMode) {
        viewModelScope.launch {
            repository.updateReadingMode(comicId, mode)
        }
    }

    fun updateTitle(comicId: String, title: String) {
        viewModelScope.launch {
            repository.updateTitle(comicId, title)
        }
    }

    fun deleteComic(comicId: String) {
        viewModelScope.launch {
            repository.deleteComic(comicId)
        }
    }

    fun clearError() {
        errorMessage.value = null
    }

    class Factory(
        private val repository: LocalComicRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
