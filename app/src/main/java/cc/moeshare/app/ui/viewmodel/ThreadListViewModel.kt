package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.TopicFilter
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ThreadListUiState(
    val fid: String = "",
    val boardTitle: String = "",
    val currentBaseUrl: String = "",
    val subBoards: List<ForumBoard> = emptyList(),
    val filters: List<TopicFilter> = emptyList(),
    val threads: List<ThreadItem> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val noticeMessage: String? = null,
    val challengeUrl: String? = null,
    val coverMap: Map<String, List<String>> = emptyMap(),
    val checkedTids: Set<String> = emptySet()
)

class ThreadListViewModel(
    private val fid: String,
    initialTitle: String,
    private val repository: MoeRepository,
    private val session: WebSessionManager,
    private val prefs: AppPreferences
) : ViewModel() {

    private val defaultBaseUrl = "https://moeshare.cc/thread-htm-fid-$fid.html"
    private val _uiState = MutableStateFlow(
        ThreadListUiState(
            fid = fid,
            boardTitle = initialTitle,
            currentBaseUrl = defaultBaseUrl
        )
    )
    val uiState: StateFlow<ThreadListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val coverJobs = mutableMapOf<String, Job>()

    init {
        loadPage(1, showSkeleton = true)
        viewModelScope.launch {
            session.sessionState
                .drop(1)
                .distinctUntilChanged()
                .collect {
                    loadPage(_uiState.value.currentPage, showSkeleton = false)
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

    fun selectFilter(filterUrl: String) {
        _uiState.value = _uiState.value.copy(currentBaseUrl = filterUrl)
        loadPage(1, showSkeleton = true)
    }

    fun refresh() {
        loadPage(_uiState.value.currentPage, showSkeleton = false)
    }

    fun loadPage(page: Int, showSkeleton: Boolean = true) {
        loadJob?.cancel()
        coverJobs.values.forEach { it.cancel() }
        coverJobs.clear()

        val cur = _uiState.value
        _uiState.value = cur.copy(
            isInitialLoading = showSkeleton && cur.threads.isEmpty() && cur.subBoards.isEmpty(),
            isRefreshing = !showSkeleton || cur.threads.isNotEmpty(),
            noticeMessage = null,
            challengeUrl = null
        )

        loadJob = viewModelScope.launch {
            when (val res = repository.loadThreadList(_uiState.value.currentBaseUrl, page)) {
                is RepoResult.Success -> {
                    val data = res.data
                    val preChecked = mutableSetOf<String>()
                    val preMap = mutableMapOf<String, List<String>>()
                    for (t in data.threads) {
                        val cached = repository.getCachedImages(t.tid)
                        if (cached != null) {
                            preMap[t.tid] = cached
                            preChecked.add(t.tid)
                        }
                    }
                    val mergedFilters = (data.tabs + data.topicTypes).take(16)
                    val emptyNotice = if (data.threads.isEmpty() && data.subBoards.isEmpty()) {
                        data.noticeMessage ?: "当前版块暂无可显示的主题（若需登录或权限，请先登录或用原网页打开）。"
                    } else null

                    _uiState.value = _uiState.value.copy(
                        boardTitle = data.boardTitle.ifEmpty { _uiState.value.boardTitle },
                        subBoards = data.subBoards,
                        filters = mergedFilters,
                        threads = data.threads,
                        currentPage = data.currentPage,
                        totalPages = data.totalPages,
                        isInitialLoading = false,
                        isRefreshing = false,
                        noticeMessage = emptyNotice,
                        coverMap = preMap,
                        checkedTids = preChecked
                    )
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        challengeUrl = res.targetUrl,
                        noticeMessage = res.message
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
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

    class Factory(
        private val fid: String,
        private val initialTitle: String,
        private val repository: MoeRepository,
        private val session: WebSessionManager,
        private val prefs: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ThreadListViewModel(fid, initialTitle, repository, session, prefs) as T
        }
    }
}
