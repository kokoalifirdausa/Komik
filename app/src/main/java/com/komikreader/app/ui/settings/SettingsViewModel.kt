package com.komikreader.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.backup.BackupManager
import com.komikreader.app.data.repository.LocalComicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val comicCount: Int = 0,
    val historyCount: Int = 0,
    val isBusy: Boolean = false,
    val message: String? = null
)

class SettingsViewModel(
    private val repository: LocalComicRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.observeComics(),
        repository.observeHistory(),
        isBusy,
        message
    ) { comics, history, busy, msg ->
        SettingsUiState(
            comicCount = comics.size,
            historyCount = history.size,
            isBusy = busy,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            message.value = null
            runCatching {
                backupManager.exportToUri(uri)
            }.onSuccess { summary ->
                message.value = "Backup tersimpan (${summary.comicCount} komik, ${summary.historyCount} riwayat)."
            }.onFailure { throwable ->
                message.value = throwable.message ?: "Gagal membuat file backup."
            }
            isBusy.value = false
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            message.value = null
            runCatching {
                backupManager.restoreFromUri(uri)
            }.onSuccess { summary ->
                message.value = "Restore berhasil (${summary.comicCount} komik, ${summary.historyCount} riwayat)."
            }.onFailure { throwable ->
                message.value = throwable.message ?: "Gagal memulihkan file backup."
            }
            isBusy.value = false
        }
    }

    fun clearMessage() {
        message.update { null }
    }

    class Factory(
        private val repository: LocalComicRepository,
        private val backupManager: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository, backupManager) as T
        }
    }
}
