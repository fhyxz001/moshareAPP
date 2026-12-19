package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.PurchaseOutcome
import cc.moeshare.app.data.ReadingPosition
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThreadMetadata
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

data class ConfirmBuyDialogState(
    val message: String,
    val serverPrompt: PurchaseOutcome.NeedsConfirm? = null,
    val pendingPost: PostFloor? = null
)

data class ThreadDetailUiState(
    val tid: String = "",
    val fid: String = "",
    val title: String = "",
    val verifyHash: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val posts: List<PostFloor> = emptyList(),
    val lastRead: ReadingPosition? = null,
    val pendingJump: ReadingPosition? = null,
    val original: ThreadMetadata? = null,
    val onlyOp: Boolean = false,
    val isBookmarked: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isPurchasing: Boolean = false,
    val isSubmittingReply: Boolean = false,
    val noticeMessage: String? = null,
    val challengeUrl: String? = null,
    val confirmBuyDialog: ConfirmBuyDialogState? = null,
    val errorBuyDialog: String? = null,
    val toastMessage: String? = null
)

class ThreadDetailViewModel(
    private val tid: String,
    initialTitle: String,
    private val boardNameHint: String,
    private val repository: MoeRepository,
    private val session: WebSessionManager,
    private val prefs: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ThreadDetailUiState(
            tid = tid,
            lastRead = prefs.readingHistory.value.firstOrNull { it.tid == tid }?.position,
            title = initialTitle.ifEmpty { "帖子详情" },
            isBookmarked = prefs.isBookmarked(tid)
        )
    )
    val uiState: StateFlow<ThreadDetailUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    // Only for returning to this navigation entry (e.g. closing the image viewer).
    data class Viewport(val page: Int, val index: Int, val offset: Int)
    var viewport = Viewport(1, 0, 0)
        private set

    fun rememberViewport(page: Int, index: Int, offset: Int) {
        viewport = Viewport(page, index, offset)
    }

    init {
        loadPage(1, forceRefresh = false)
        viewModelScope.launch {
            session.sessionState
                .drop(1)
                .distinctUntilChanged()
                .collect {
                    loadPage(_uiState.value.currentPage, forceRefresh = true)
                }
        }
        viewModelScope.launch {
            prefs.bookmarks.collect { list ->
                val marked = list.any { it.tid == tid }
                if (_uiState.value.isBookmarked != marked) {
                    _uiState.value = _uiState.value.copy(isBookmarked = marked)
                }
            }
        }
    }

    fun jumpToLastRead() {
        val state = _uiState.value
        val target = state.lastRead ?: return
        if (state.isRefreshing || state.isLoading) return
        val page = target.page.coerceAtMost(state.totalPages.coerceAtLeast(1))
        if (page == state.currentPage) {
            _uiState.value = state.copy(onlyOp = false, pendingJump = target)
        } else {
            loadPage(page, jump = target)
        }
    }

    fun finishJump(target: ReadingPosition, exact: Boolean) {
        val state = _uiState.value
        if (state.pendingJump != target) return
        _uiState.value = state.copy(
            pendingJump = null, lastRead = null,
            toastMessage = if (exact) null else "原楼层已变动，已跳到第 ${state.currentPage} 页"
        )
    }

    fun recordPosition(page: Int, post: PostFloor) {
        val state = _uiState.value
        if (page != state.currentPage || state.pendingJump != null || state.isRefreshing) return
        prefs.savePosition(tid, ReadingPosition(page, post.pid, post.floorLabel))
    }

    fun loadPage(page: Int, forceRefresh: Boolean = false, jump: ReadingPosition? = null) {
        loadJob?.cancel()
        val cur = _uiState.value
        _uiState.value = cur.copy(
            pendingJump = null,
            isLoading = cur.posts.isEmpty(),
            isRefreshing = cur.posts.isNotEmpty(),
            noticeMessage = null,
            challengeUrl = null
        )

        loadJob = viewModelScope.launch {
            when (val res = repository.loadThreadDetail(tid, page, forceRefresh, boardNameHint, cur.original)) {
                is RepoResult.Success -> {
                    val d = res.data
                    if (jump != null && d.posts.isEmpty()) {
                        _uiState.value = _uiState.value.copy(isRefreshing = false, toastMessage = d.noticeMessage ?: "未找到楼层，请重试")
                        return@launch
                    }
                    _uiState.value = _uiState.value.copy(
                        pendingJump = jump,
                        onlyOp = jump == null && _uiState.value.onlyOp,
                        fid = d.fid.ifEmpty { _uiState.value.fid },
                        title = d.title.ifEmpty { _uiState.value.title },
                        original = d.original ?: _uiState.value.original,
                        verifyHash = d.verifyHash.ifEmpty { _uiState.value.verifyHash },
                        currentPage = d.currentPage,
                        totalPages = d.totalPages,
                        posts = d.posts,
                        isLoading = false,
                        isRefreshing = false,
                        noticeMessage = if (d.posts.isEmpty()) {
                            d.noticeMessage ?: "暂无可解析的楼层内容，可尝试用原网页查看。"
                        } else null
                    )
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isRefreshing = false,
                        challengeUrl = res.targetUrl,
                        toastMessage = if (jump != null) res.message else null,
                        noticeMessage = res.message
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        toastMessage = if (jump != null) res.message else null,
                        isLoading = false,
                        isRefreshing = false,
                        noticeMessage = res.message
                    )
                }
            }
        }
    }

    fun toggleOnlyOp() {
        _uiState.value = _uiState.value.copy(onlyOp = !_uiState.value.onlyOp)
    }

    fun toggleBookmark() {
        val st = _uiState.value
        val added = when {
            prefs.isBookmarked(tid) -> {
                prefs.removeBookmark(tid)
                false
            }
            st.original != null -> prefs.toggleBookmark(st.original.copy(title = st.title).savedEntry(boardNameHint))
            else -> {
                _uiState.value = st.copy(toastMessage = "尚未获取楼主信息，请刷新第一页后再收藏")
                return
            }
        }
        _uiState.value = st.copy(
            isBookmarked = added,
            toastMessage = if (added) "已加入收藏" else "已取消收藏"
        )
    }

    fun purchaseFloor(post: PostFloor, onNeedLogin: () -> Unit) {
        val st = _uiState.value
        if (st.isPurchasing || st.isRefreshing || st.confirmBuyDialog != null || !post.hasPayWall) return
        if (!session.hasLoginCookie()) {
            _uiState.value = _uiState.value.copy(toastMessage = "请先登录后再购买隐藏资源")
            onNeedLogin()
            return
        }
        if (post.isFreePurchase) {
            _uiState.value = st.copy(isPurchasing = true)
            startPurchase(post)
            return
        }
        val price = post.payHint.ifBlank { "售价未知，请先在原网页核实" }
        _uiState.value = st.copy(confirmBuyDialog = ConfirmBuyDialogState(
            "${post.floorLabel} · $price\n确认购买本楼层的出售内容？", pendingPost = post
        ))
    }

    private fun startPurchase(post: PostFloor) {
        val st = _uiState.value
        viewModelScope.launch {
            when (val outcome = repository.purchaseFloor(st.tid, post.pid, st.currentPage, st.verifyHash, post.buyActionUrl, freeOnly = post.isFreePurchase)) {
                is PurchaseOutcome.Unlocked -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        toastMessage = "${outcome.message}，正在刷新下载链接..."
                    )
                    loadPage(st.currentPage, forceRefresh = true)
                }
                is PurchaseOutcome.NeedsConfirm -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        confirmBuyDialog = ConfirmBuyDialogState(outcome.message, serverPrompt = outcome)
                    )
                }
                is PurchaseOutcome.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = "购买需要安全验证。请打开原网页完成验证，返回后先刷新帖子查看购买状态。"
                    )
                }
                is PurchaseOutcome.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = outcome.message
                    )
                    // Some phpwind responses only instruct the browser to reload.
                    loadPage(st.currentPage, forceRefresh = true)
                }
            }
        }
    }

    fun confirmPurchase() {
        val st = _uiState.value
        val dialog = st.confirmBuyDialog ?: return
        if (st.isPurchasing) return
        _uiState.value = st.copy(confirmBuyDialog = null, isPurchasing = true)
        dialog.pendingPost?.let {
            startPurchase(it)
            return
        }
        val dlg = requireNotNull(dialog.serverPrompt)
        viewModelScope.launch {
            when (val outcome = repository.confirmPurchase(st.tid, dlg.formAction, dlg.formFields, st.verifyHash, dlg.useGet)) {
                is PurchaseOutcome.Unlocked -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        toastMessage = "购买成功，正在刷新帖子…"
                    )
                    loadPage(st.currentPage, forceRefresh = true)
                }
                is PurchaseOutcome.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = "购买需要安全验证。请打开原网页完成验证，返回后先刷新帖子查看购买状态。"
                    )
                }
                is PurchaseOutcome.NeedsConfirm -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = outcome.message
                    )
                }
                is PurchaseOutcome.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = outcome.message
                    )
                    loadPage(st.currentPage, forceRefresh = true)
                }
            }
        }
    }

    fun submitReply(content: String, onComplete: () -> Unit) {
        val st = _uiState.value
        if (st.isSubmittingReply) return
        _uiState.value = st.copy(isSubmittingReply = true)
        viewModelScope.launch {
            when (val res = repository.submitReply(st.tid, st.fid, st.title, content, st.verifyHash)) {
                is RepoResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmittingReply = false,
                        toastMessage = res.data
                    )
                    onComplete()
                    loadPage(st.totalPages, forceRefresh = true)
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmittingReply = false,
                        challengeUrl = res.targetUrl
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSubmittingReply = false,
                        toastMessage = res.message
                    )
                }
            }
        }
    }

    fun dismissBuyDialogs() {
        _uiState.value = _uiState.value.copy(confirmBuyDialog = null, errorBuyDialog = null)
    }

    fun consumeToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    fun clearChallenge() {
        _uiState.value = _uiState.value.copy(challengeUrl = null)
    }

    fun currentThreadUrl(): String = repository.threadUrl(tid, _uiState.value.currentPage)

    class Factory(
        private val tid: String,
        private val initialTitle: String,
        private val boardNameHint: String,
        private val repository: MoeRepository,
        private val session: WebSessionManager,
        private val prefs: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ThreadDetailViewModel(tid, initialTitle, boardNameHint, repository, session, prefs) as T
        }
    }
}
