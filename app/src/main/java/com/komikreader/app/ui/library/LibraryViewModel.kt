package com.komikreader.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.model.Comic
import com.komikreader.app.data.repository.LocalComicRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val comics: List<Comic> = emptyList(),
    val isImporting: Boolean = false,
    val errorMessage: String? = null
)

class LibraryViewModel(
    private val repository: LocalComicRepository
) : ViewModel() {

    private val isImporting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val _openComicEvent = MutableSharedFlow<String>()
    val openComicEvent = _openComicEvent.asSharedFlow()

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeComics(),
        isImporting,
        errorMessage
    ) { comics, importing, error ->
        LibraryUiState(
            comics = comics,
            isImporting = importing,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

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
