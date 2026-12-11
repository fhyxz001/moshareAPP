package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThreadItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val searchType: String = "thread",
    val items: List<ThreadItem> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val pageUrls: Map<Int, String> = emptyMap(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val noticeMessage: String? = null,
    val challengeUrl: String? = null,
    val history: List<String> = emptyList(),
    val coverMap: Map<String, List<String>> = emptyMap(),
    val checkedTids: Set<String> = emptySet()
)

class SearchViewModel(
    private val repository: MoeRepository,
    private val prefs: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState(history = prefs.searchHistory.value))
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private val coverJobs = mutableMapOf<String, Job>()

    init {
        viewModelScope.launch {
            prefs.searchHistory.collect { list ->
                _uiState.value = _uiState.value.copy(history = list)
            }
        }
        viewModelScope.launch {
            prefs.settings
                .map { Triple(it.bangumiEnabled, it.bangumiApiBase, it.bangumiToken) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    _uiState.value = _uiState.value.copy(coverMap = emptyMap(), checkedTids = emptySet())
                }
        }
    }

    fun updateQuery(q: String) {
        _uiState.value = _uiState.value.copy(query = q)
    }

    fun setSearchType(type: String) {
        if (_uiState.value.searchType != type) {
            _uiState.value = _uiState.value.copy(searchType = type)
        }
    }

    fun submitSearch(overrideQuery: String? = null) {
        val kw = (overrideQuery ?: _uiState.value.query).trim()
        if (kw.isEmpty()) {
            _uiState.value = _uiState.value.copy(noticeMessage = "请输入搜索关键词")
            return
        }
        _uiState.value = _uiState.value.copy(query = kw)
        executeSearch(kw = kw, searchType = _uiState.value.searchType, pageUrl = null)
    }

    fun loadPage(page: Int) {
        val url = _uiState.value.pageUrls[page] ?: return
        executeSearch(kw = _uiState.value.query, searchType = _uiState.value.searchType, pageUrl = url)
    }

    private fun executeSearch(kw: String, searchType: String, pageUrl: String?) {
        searchJob?.cancel()
        coverJobs.values.forEach { it.cancel() }
        coverJobs.clear()

        _uiState.value = _uiState.value.copy(
            isLoading = true,
            hasSearched = true,
            noticeMessage = null,
            challengeUrl = null
        )

        searchJob = viewModelScope.launch {
            when (val res = repository.search(kw, searchType, pageUrl)) {
                is RepoResult.Success -> {
                    val data = res.data
                    val preChecked = mutableSetOf<String>()
                    val preMap = mutableMapOf<String, List<String>>()
                    for (t in data.items) {
                        val cached = repository.getCachedImages(t.tid)
                        if (cached != null) {
                            preMap[t.tid] = cached
                            preChecked.add(t.tid)
                        }
                    }
                    _uiState.value = _uiState.value.copy(
                        items = data.items,
                        currentPage = data.currentPage,
                        totalPages = data.totalPages,
                        pageUrls = data.pageUrls,
                        isLoading = false,
                        noticeMessage = data.noticeMessage ?: if (data.items.isEmpty()) "未找到相关结果，可尝试更换简/繁体关键词或确认已登录" else null,
                        coverMap = preMap,
                        checkedTids = preChecked
                    )
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        challengeUrl = res.targetUrl,
                        noticeMessage = res.message
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        noticeMessage = res.message
                    )
                }
            }
        }
    }

    fun requestCover(item: ThreadItem) {
        if (item.tid.isEmpty() || item.isAnnouncement) return
        val cur = _uiState.value
        if (cur.checkedTids.contains(item.tid) || coverJobs.containsKey(item.tid)) return

        coverJobs[item.tid] = viewModelScope.launch {
            try {
                val imgs = repository.loadPreviewForThread(item)
                val latest = _uiState.value
                _uiState.value = latest.copy(
                    coverMap = latest.coverMap + (item.tid to imgs),
                    checkedTids = latest.checkedTids + item.tid
                )
            } finally {
                coverJobs.remove(item.tid)
            }
        }
    }

    fun removeHistory(item: String) = prefs.removeSearchHistory(item)
    fun clearHistory() = prefs.clearSearchHistory()

    class Factory(
        private val repository: MoeRepository,
        private val prefs: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository, prefs) as T
        }
    }
}
