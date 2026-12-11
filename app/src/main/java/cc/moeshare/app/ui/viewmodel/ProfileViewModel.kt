package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThemeMode
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.data.UserProfile
import cc.moeshare.app.data.UserSettings
import cc.moeshare.app.net.BangumiClient
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: UserProfile = UserProfile(isLoggedIn = false),
    val hasCookie: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val bookmarksCount: Int = 0,
    val historyCount: Int = 0,
    val cacheSummary: String = "0 项缓存",
    val syncStatusHint: String? = null,
    val isSyncing: Boolean = false,
    val toastMessage: String? = null
)

class ProfileViewModel(
    private val repository: MoeRepository,
    private val session: WebSessionManager,
    private val prefs: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            hasCookie = session.hasLoginCookie(),
            settings = prefs.settings.value,
            bookmarksCount = prefs.bookmarks.value.size,
            historyCount = prefs.readingHistory.value.size,
            cacheSummary = repository.cacheSummary()
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null

    init {
        refreshProfile()
        viewModelScope.launch {
            prefs.settings.collect { s ->
                _uiState.value = _uiState.value.copy(settings = s)
            }
        }
        viewModelScope.launch {
            prefs.bookmarks.collect { list ->
                _uiState.value = _uiState.value.copy(bookmarksCount = list.size)
            }
        }
        viewModelScope.launch {
            prefs.readingHistory.collect { list ->
                _uiState.value = _uiState.value.copy(historyCount = list.size)
            }
        }
        viewModelScope.launch {
            session.sessionState
                .drop(1)
                .distinctUntilChanged()
                .collect {
                    refreshProfile()
                }
        }
    }

    fun refreshProfile() {
        val hasCookie = session.hasLoginCookie()
        if (!hasCookie) {
            _uiState.value = _uiState.value.copy(
                profile = UserProfile(isLoggedIn = false),
                hasCookie = false,
                syncStatusHint = "登录或导入 Cookie 解锁全部漫画版块",
                isSyncing = false,
                cacheSummary = repository.cacheSummary()
            )
            return
        }

        syncJob?.cancel()
        _uiState.value = _uiState.value.copy(
            hasCookie = true,
            isSyncing = true,
            syncStatusHint = if (!_uiState.value.profile.isLoggedIn) "正在同步个人资料..." else null
        )

        syncJob = viewModelScope.launch {
            when (val res = repository.loadUserProfile()) {
                is RepoResult.Success -> {
                    val p = res.data
                    _uiState.value = _uiState.value.copy(
                        profile = p,
                        hasCookie = session.hasLoginCookie() || p.isLoggedIn,
                        isSyncing = false,
                        syncStatusHint = if (p.isLoggedIn) null else "会话已失效，请重新登录",
                        cacheSummary = repository.cacheSummary()
                    )
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        syncStatusHint = "触发安全验证，请先通过网页验证后同步"
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        syncStatusHint = res.message
                    )
                }
            }
        }
    }

    fun importCookie(cookie: String, ua: String) {
        val ck = cookie.trim()
        if (ck.isEmpty()) {
            _uiState.value = _uiState.value.copy(toastMessage = "请输入有效的 Cookie 内容")
            return
        }
        repository.clearAllCache()
        session.importCookieString(ck, ua.trim().ifEmpty { null })
        _uiState.value = _uiState.value.copy(
            toastMessage = "Cookie 已导入，正在同步资料...",
            cacheSummary = repository.cacheSummary()
        )
    }

    fun saveBangumiSettings(enabled: Boolean, apiBase: String, token: String) {
        val base = apiBase.trim().ifEmpty { BangumiClient.DEFAULT_API_BASE }
        prefs.saveBangumiSettings(enabled, base, token)
        repository.clearImageCache()
        _uiState.value = _uiState.value.copy(
            toastMessage = "Bangumi 封面设置已更新",
            cacheSummary = repository.cacheSummary()
        )
    }

    fun resetBangumiSettings() {
        prefs.saveBangumiSettings(true, BangumiClient.DEFAULT_API_BASE, "")
        repository.clearImageCache()
        _uiState.value = _uiState.value.copy(
            toastMessage = "已恢复默认 Bangumi API",
            cacheSummary = repository.cacheSummary()
        )
    }

    fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    fun setViewMode(mode: ThreadViewMode) = prefs.setViewMode(mode)

    fun clearAllCache() {
        repository.clearAllCache()
        _uiState.value = _uiState.value.copy(
            toastMessage = "已清理本地帖子与封面缓存",
            cacheSummary = repository.cacheSummary()
        )
    }

    fun logout() {
        session.clearSession()
        repository.clearAllCache()
        _uiState.value = _uiState.value.copy(
            profile = UserProfile(isLoggedIn = false),
            hasCookie = false,
            syncStatusHint = "已清除本地登录状态",
            toastMessage = "已退出登录并清除 Cookie",
            cacheSummary = repository.cacheSummary()
        )
    }

    fun getSavedCookieRaw(): String = prefs.getSavedCookieRaw()
    fun getSavedUaRaw(): String = prefs.getSavedUserAgent()

    fun consumeToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    class Factory(
        private val repository: MoeRepository,
        private val session: WebSessionManager,
        private val prefs: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProfileViewModel(repository, session, prefs) as T
        }
    }
}
