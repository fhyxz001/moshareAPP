package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

enum class FeedChannel(val label: String, val url: String, val requiresLogin: Boolean) {
    NEW("最新发帖", "https://moeshare.cc/searcher.php?sch_time=newatc", true),
    TODAY("今日热帖", "https://moeshare.cc/searcher.php?sch_time=today", true),
    DIGEST("精华推荐", "https://moeshare.cc/searcher.php?digest=1", true),
    QNA("坛娘相谈", "https://moeshare.cc/thread-htm-fid-9.html", false)
}

data class DiscoverUiState(
    val channel: FeedChannel = FeedChannel.NEW,
    val items: List<ThreadItem> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val pageUrls: Map<Int, String> = emptyMap(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val noticeMessage: String? = null,
    val challengeUrl: String? = null,
    val coverMap: Map<String, List<String>> = emptyMap(),
    val checkedTids: Set<String> = emptySet()
)

class DiscoverViewModel(
    private val repository: MoeRepository,
    private val session: WebSessionManager,
    private val prefs: AppPreferences
) : ViewModel() {

    private val initialChannel = if (session.hasLoginCookie()) FeedChannel.NEW else FeedChannel.QNA
    private val _uiState = MutableStateFlow(DiscoverUiState(channel = initialChannel))
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val coverJobs = mutableMapOf<String, Job>()

    init {
        loadPage(1, showSkeleton = true)
        viewModelScope.launch {
            session.sessionState
                .drop(1)
                .distinctUntilChanged()
                .collect { st ->
                    if (st.isLoggedIn && _uiState.value.channel == FeedChannel.QNA && _uiState.value.items.isEmpty()) {
                        selectChannel(FeedChannel.NEW)
                    } else {
                        loadPage(1, showSkeleton = false)
                    }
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

    fun selectChannel(channel: FeedChannel) {
        if (_uiState.value.channel == channel && _uiState.value.items.isNotEmpty()) return
        _uiState.value = _uiState.value.copy(
            channel = channel,
            items = emptyList(),
            currentPage = 1,
            totalPages = 1,
            pageUrls = emptyMap()
        )
        loadPage(1, showSkeleton = true)
    }

    fun refresh() {
        loadPage(_uiState.value.currentPage, showSkeleton = false)
    }

    fun loadPage(page: Int, showSkeleton: Boolean = true) {
        loadJob?.cancel()
        coverJobs.values.forEach { it.cancel() }
        coverJobs.clear()

        val channel = _uiState.value.channel
        _uiState.value = _uiState.value.copy(
            isInitialLoading = showSkeleton && _uiState.value.items.isEmpty(),
            isRefreshing = !showSkeleton || _uiState.value.items.isNotEmpty(),
            noticeMessage = null,
            challengeUrl = null
        )

        val pageUrlOverride = _uiState.value.pageUrls[page]
        loadJob = viewModelScope.launch {
            when (val res = repository.loadFeed(channel.url, page, pageUrlOverride)) {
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
                        pageUrls = data.pageUrls.ifEmpty { _uiState.value.pageUrls },
                        isInitialLoading = false,
                        isRefreshing = false,
                        noticeMessage = data.noticeMessage ?: if (data.items.isEmpty()) {
                            if (channel.requiresLogin && !session.hasLoginCookie()) {
                                "全站新帖 / 热帖 / 精华区需登录后查看，请先登录或切换至「坛娘相谈」。"
                            } else {
                                "暂无可显示的动态内容，请稍后重试。"
                            }
                        } else null,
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
        private val repository: MoeRepository,
        private val session: WebSessionManager,
        private val prefs: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(repository, session, prefs) as T
        }
    }
}
