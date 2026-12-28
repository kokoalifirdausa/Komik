package com.komikreader.app.ui.server

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.download.OfflineDownloader
import com.komikreader.app.data.local.ServerPreferences
import com.komikreader.app.data.repository.LocalComicRepository
import com.komikreader.app.data.source.remote.PersonalServerSource
import com.komikreader.app.data.source.remote.RemoteComicItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ServerUiState(
    val serverUrl: String = "",
    val isLoading: Boolean = false,
    val items: List<RemoteComicItem> = emptyList(),
    val downloadedIds: Set<String> = emptySet(),
    val downloadingProgress: Map<String, Float> = emptyMap(),
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class ServerViewModel(
    private val serverPreferences: ServerPreferences,
    private val serverSource: PersonalServerSource,
    private val downloader: OfflineDownloader,
    private val repository: LocalComicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ServerUiState(serverUrl = serverPreferences.serverUrl.value)
    )
    val uiState: StateFlow<ServerUiState> = _uiState.asStateFlow()

    fun updateServerUrl(url: String) {
        _uiState.update { it.copy(serverUrl = url) }
    }

    fun fetchCatalog() {
        val rawUrl = _uiState.value.serverUrl.trim()
        serverPreferences.saveServerUrl(rawUrl)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }

            runCatching {
                serverSource.fetchCatalog(rawUrl)
            }.onSuccess { items ->
                val alreadyDownloaded = items
                    .filter { downloader.isDownloaded(it.id) }
                    .map { it.id }
                    .toSet()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = items,
                        downloadedIds = alreadyDownloaded,
                        statusMessage = "Ditemukan ${items.size} komik di server."
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Gagal terhubung ke server pribadi."
                    )
                }
            }
        }
    }

    fun downloadAndImport(item: RemoteComicItem, onReadyToOpen: ((String) -> Unit)? = null) {
        if (_uiState.value.downloadingProgress.containsKey(item.id)) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    errorMessage = null,
                    downloadingProgress = state.downloadingProgress + (item.id to 0f)
                )
            }

            runCatching {
                val localUri = downloader.downloadCbz(item) { progress ->
                    _uiState.update { state ->
                        state.copy(
                            downloadingProgress = state.downloadingProgress + (item.id to progress)
                        )
                    }
                }
                repository.importCbz(
                    uri = localUri,
                    overrideTitle = item.title,
                    overrideCategory = item.category
                )
            }.onSuccess { comic ->
                _uiState.update { state ->
                    state.copy(
                        downloadedIds = state.downloadedIds + item.id,
                        downloadingProgress = state.downloadingProgress - item.id,
                        statusMessage = "\"${comic.title}\" berhasil diunduh untuk baca offline."
                    )
                }
                onReadyToOpen?.invoke(comic.id)
            }.onFailure { throwable ->
                _uiState.update { state ->
                    state.copy(
                        downloadingProgress = state.downloadingProgress - item.id,
                        errorMessage = throwable.message ?: "Gagal mengunduh ${item.title}."
                    )
                }
            }
        }
    }

    fun openDownloadedItem(item: RemoteComicItem, onOpenComic: (String) -> Unit) {
        viewModelScope.launch {
            val file = downloader.getLocalFile(item.id)
            if (file.exists() && file.length() > 0L) {
                runCatching {
                    repository.importCbz(
                        uri = Uri.fromFile(file),
                        overrideTitle = item.title,
                        overrideCategory = item.category
                    )
                }.onSuccess { comic ->
                    onOpenComic(comic.id)
                }.onFailure { throwable ->
                    _uiState.update {
                        it.copy(errorMessage = throwable.message ?: "File unduhan tidak valid.")
                    }
                }
            } else {
                downloadAndImport(item, onReadyToOpen = onOpenComic)
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    class Factory(
        private val serverPreferences: ServerPreferences,
        private val serverSource: PersonalServerSource,
        private val downloader: OfflineDownloader,
        private val repository: LocalComicRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ServerViewModel(
                serverPreferences = serverPreferences,
                serverSource = serverSource,
                downloader = downloader,
                repository = repository
            ) as T
        }
    }
}
