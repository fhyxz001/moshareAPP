package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.PurchaseOutcome
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.SavedThreadEntry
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
    val formAction: String,
    val formFields: Map<String, String>
)

data class ThreadDetailUiState(
    val tid: String = "",
    val fid: String = "",
    val title: String = "",
    val verifyHash: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val posts: List<PostFloor> = emptyList(),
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
            title = initialTitle.ifEmpty { "帖子详情" },
            isBookmarked = prefs.isBookmarked(tid)
        )
    )
    val uiState: StateFlow<ThreadDetailUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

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
    }

    fun loadPage(page: Int, forceRefresh: Boolean = false) {
        loadJob?.cancel()
        val cur = _uiState.value
        _uiState.value = cur.copy(
            isLoading = cur.posts.isEmpty(),
            isRefreshing = cur.posts.isNotEmpty(),
            noticeMessage = null,
            challengeUrl = null
        )

        loadJob = viewModelScope.launch {
            when (val res = repository.loadThreadDetail(tid, page, forceRefresh, boardNameHint)) {
                is RepoResult.Success -> {
                    val d = res.data
                    _uiState.value = _uiState.value.copy(
                        fid = d.fid.ifEmpty { _uiState.value.fid },
                        title = d.title.ifEmpty { _uiState.value.title },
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
                        noticeMessage = res.message
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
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
        val firstPost = st.posts.firstOrNull()
        val added = prefs.toggleBookmark(
            SavedThreadEntry(
                tid = st.tid,
                title = st.title,
                boardName = boardNameHint,
                author = firstPost?.author.orEmpty(),
                coverUrl = firstPost?.images?.firstOrNull().orEmpty(),
                savedAtMillis = System.currentTimeMillis()
            )
        )
        _uiState.value = st.copy(
            isBookmarked = added,
            toastMessage = if (added) "已加入收藏" else "已取消收藏"
        )
    }

    fun purchaseFloor(post: PostFloor, onNeedLogin: () -> Unit) {
        if (!session.hasLoginCookie()) {
            _uiState.value = _uiState.value.copy(toastMessage = "请先登录后再购买隐藏资源")
            onNeedLogin()
            return
        }
        val st = _uiState.value
        _uiState.value = st.copy(isPurchasing = true)
        viewModelScope.launch {
            when (val outcome = repository.purchaseFloor(st.tid, post.pid, st.currentPage, st.verifyHash, post.buyActionUrl)) {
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
                        confirmBuyDialog = ConfirmBuyDialogState(
                            message = outcome.message,
                            formAction = outcome.formAction,
                            formFields = outcome.formFields
                        )
                    )
                }
                is PurchaseOutcome.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        challengeUrl = outcome.targetUrl
                    )
                }
                is PurchaseOutcome.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        errorBuyDialog = outcome.message
                    )
                }
            }
        }
    }

    fun confirmPurchase() {
        val dlg = _uiState.value.confirmBuyDialog ?: return
        val st = _uiState.value
        _uiState.value = st.copy(confirmBuyDialog = null, isPurchasing = true)
        viewModelScope.launch {
            when (val outcome = repository.confirmPurchase(st.tid, dlg.formAction, dlg.formFields, st.verifyHash)) {
                is PurchaseOutcome.Unlocked -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        toastMessage = "购买成功，已解锁下载链接！"
                    )
                    loadPage(st.currentPage, forceRefresh = true)
                }
                is PurchaseOutcome.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isPurchasing = false,
                        challengeUrl = outcome.targetUrl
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
                }
            }
        }
    }

    fun submitReply(content: String, onComplete: () -> Unit) {
        val st = _uiState.value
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
