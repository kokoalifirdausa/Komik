package com.komikreader.app.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.komikreader.app.data.local.ApiPreferences
import com.komikreader.app.data.source.remote.ApiComic
import com.komikreader.app.data.source.remote.ApiHomeResult
import com.komikreader.app.data.source.remote.ApiSource
import com.komikreader.app.data.source.remote.ComicApiSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreTab(val label: String) {
    HOME("Beranda"),
    RANKING("Peringkat"),
    SEARCH("Cari")
}

enum class ExplorePeriod(val apiValue: String, val label: String) {
    DAILY("daily", "Harian"),
    WEEKLY("weekly", "Mingguan"),
    MONTHLY("monthly", "Bulanan"),
    ALL("all", "Sepanjang Masa")
}

enum class ExploreSearchSort(val apiValue: String, val label: String) {
    LATEST("latest", "Terbaru"),
    POPULAR("popular", "Populer"),
    RATING("rating", "Rating"),
    TITLE("title", "Judul A–Z")
}

data class ExploreUiState(
    val apiUrl: String = ApiPreferences.DEFAULT_BASE_URL,
    val source: String = "shinigami",
    val sources: List<ApiSource> = defaultSources,
    val tab: ExploreTab = ExploreTab.HOME,
    val home: ApiHomeResult? = null,
    val ranking: List<ApiComic> = emptyList(),
    val rankingPeriod: ExplorePeriod = ExplorePeriod.DAILY,
    val rankingHasNext: Boolean = false,
    val rankingPage: Int = 1,
    val searchQuery: String = "",
    val searchResults: List<ApiComic> = emptyList(),
    val searchSort: ExploreSearchSort = ExploreSearchSort.LATEST,
    val searchHasNext: Boolean = false,
    val searchPage: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
) {
    companion object {
        val defaultSources = listOf(
            ApiSource(id = "shinigami", name = "Shinigami"),
            ApiSource(id = "komikindo", name = "KomikIndo")
        )
    }
}

class ExploreViewModel(
    private val apiSource: ComicApiSource,
    private val apiPreferences: ApiPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ExploreUiState(
            apiUrl = apiPreferences.baseUrl.value,
            source = apiPreferences.source.value
        )
    )
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    init {
        loadSourcesAndRefresh()
    }

    private fun loadSourcesAndRefresh() {
        viewModelScope.launch {
            runCatching { apiSource.fetchSources() }.onSuccess { sources ->
                if (sources.isNotEmpty()) {
                    _uiState.update { state ->
                        val keepCurrent = sources.any { it.id == state.source }
                        state.copy(
                            sources = sources,
                            source = if (keepCurrent) state.source else sources.first().id
                        )
                    }
                }
            }
            refresh()
        }
    }

    fun updateApiUrl(url: String) {
        _uiState.update { it.copy(apiUrl = url) }
    }

    fun applyApiUrl() {
        apiPreferences.saveBaseUrl(_uiState.value.apiUrl)
        val cleaned = apiPreferences.baseUrl.value
        _uiState.update {
            it.copy(
                apiUrl = cleaned,
                home = null,
                ranking = emptyList(),
                searchResults = emptyList(),
                rankingPage = 1,
                searchPage = 1
            )
        }
        refresh()
    }

    fun selectSource(source: String) {
        if (source == _uiState.value.source) return
        apiPreferences.saveSource(source)
        _uiState.update {
            it.copy(
                source = source,
                home = null,
                ranking = emptyList(),
                rankingPage = 1,
                searchResults = emptyList(),
                searchPage = 1,
                errorMessage = null
            )
        }
        refresh()
    }

    fun selectTab(tab: ExploreTab) {
        _uiState.update { it.copy(tab = tab) }
        when (tab) {
            ExploreTab.HOME -> if (_uiState.value.home == null) loadHome()
            ExploreTab.RANKING -> if (_uiState.value.ranking.isEmpty()) loadRanking(reset = true)
            ExploreTab.SEARCH -> Unit
        }
    }

    fun refresh() {
        when (_uiState.value.tab) {
            ExploreTab.HOME -> loadHome()
            ExploreTab.RANKING -> loadRanking(reset = true)
            ExploreTab.SEARCH -> if (_uiState.value.searchQuery.isNotBlank()) loadSearch(reset = true)
        }
    }

    fun loadHome() {
        val source = _uiState.value.source
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { apiSource.fetchHome(source) }
                .onSuccess { home ->
                    _uiState.update { state ->
                        if (state.source == source) {
                            state.copy(isLoading = false, home = home)
                        } else {
                            state.copy(isLoading = false)
                        }
                    }
                }
                .onFailure { throwable ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = throwable.friendlyMessage()) }
                }
        }
    }

    fun selectPeriod(period: ExplorePeriod) {
        _uiState.update { it.copy(rankingPeriod = period) }
        loadRanking(reset = true)
    }

    private fun loadRanking(reset: Boolean) {
        val state = _uiState.value
        val source = state.source
        val period = state.rankingPeriod
        val page = if (reset) 1 else state.rankingPage + 1

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = reset, isLoadingMore = !reset, errorMessage = null) }
            runCatching { apiSource.fetchRanking(source, period.apiValue, page = page, limit = 20) }
                .onSuccess { result ->
                    _uiState.update { current ->
                        if (current.source != source || current.rankingPeriod != period) {
                            return@update current.copy(isLoading = false, isLoadingMore = false)
                        }
                        val merged = if (reset) result.items else (current.ranking + result.items).distinctBy { it.id }
                        current.copy(
                            ranking = merged,
                            rankingPage = page,
                            rankingHasNext = result.hasNext,
                            isLoading = false,
                            isLoadingMore = false
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update { it.copy(isLoading = false, isLoadingMore = false, errorMessage = throwable.friendlyMessage()) }
                }
        }
    }

    fun loadMoreRanking() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.rankingHasNext || state.ranking.isEmpty()) return
        loadRanking(reset = false)
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectSearchSort(sort: ExploreSearchSort) {
        _uiState.update { it.copy(searchSort = sort) }
        if (_uiState.value.searchQuery.isNotBlank()) loadSearch(reset = true)
    }

    fun submitSearch() {
        if (_uiState.value.searchQuery.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), searchHasNext = false, searchPage = 1) }
            return
        }
        loadSearch(reset = true)
    }

    private fun loadSearch(reset: Boolean) {
        val state = _uiState.value
        val source = state.source
        val query = state.searchQuery.trim()
        val sort = state.searchSort
        if (query.isBlank()) return
        val page = if (reset) 1 else state.searchPage + 1

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = reset, isLoadingMore = !reset, errorMessage = null) }
            runCatching {
                apiSource.fetchComics(source, query = query, page = page, limit = 30, sort = sort.apiValue)
            }.onSuccess { result ->
                _uiState.update { current ->
                    if (current.source != source || current.searchQuery.trim() != query) {
                        return@update current.copy(isLoading = false, isLoadingMore = false)
                    }
                    val merged = if (reset) result.items else (current.searchResults + result.items).distinctBy { it.id }
                    current.copy(
                        searchResults = merged,
                        searchPage = page,
                        searchHasNext = result.hasNext,
                        isLoading = false,
                        isLoadingMore = false
                    )
                }
            }.onFailure { throwable ->
                _uiState.update { it.copy(isLoading = false, isLoadingMore = false, errorMessage = throwable.friendlyMessage()) }
            }
        }
    }

    fun loadMoreSearch() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.searchHasNext || state.searchResults.isEmpty()) return
        loadSearch(reset = false)
    }

    fun proxiedCover(comic: ApiComic): String? {
        val cover = comic.cover?.takeIf { it.isNotBlank() } ?: return null
        val source = comic.source.ifBlank { _uiState.value.source }
        return apiSource.imageProxyUrl(cover, source)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun Throwable.friendlyMessage(): String =
        message?.takeIf { it.isNotBlank() } ?: "Gagal memuat data dari comic-api."

    class Factory(
        private val apiSource: ComicApiSource,
        private val apiPreferences: ApiPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExploreViewModel(apiSource, apiPreferences) as T
        }
    }
}
