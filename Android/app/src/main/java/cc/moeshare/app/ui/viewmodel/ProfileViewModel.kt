package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.BuildConfig
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.ThemeMode
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.data.UserProfile
import cc.moeshare.app.data.UserSettings
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseUrl: String,
    val downloadUrl: String?,
    val releaseNotes: String
)

data class ProfileUiState(
    val profile: UserProfile = UserProfile(isLoggedIn = false),
    val hasCookie: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val bookmarksCount: Int = 0,
    val historyCount: Int = 0,
    val cacheSummary: String = "0 项缓存",
    val syncStatusHint: String? = null,
    val isSyncing: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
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
                syncStatusHint = "登录后可浏览更多漫画版块",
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
                        syncStatusHint = "请完成安全验证以更新个人资料"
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

    fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    fun setViewMode(mode: ThreadViewMode) = prefs.setViewMode(mode)

    fun setDohEnabled(enabled: Boolean) = prefs.setDohEnabled(enabled)

    fun setProxyAddress(address: String) {
        val clean = address.trim()
        if (clean.isNotEmpty() && cc.moeshare.app.MoeApp.parseHttpProxy(clean) == null) {
            _uiState.value = _uiState.value.copy(
                toastMessage = "代理格式无效，请使用 IP:端口（如 127.0.0.1:7890）"
            )
            return
        }
        prefs.setProxyAddress(clean)
        _uiState.value = _uiState.value.copy(
            toastMessage = if (clean.isEmpty()) "已切换为直连模式" else "已保存 HTTP 代理: $clean"
        )
    }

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

    fun dismissUpdateDialog() {
        _uiState.value = _uiState.value.copy(updateInfo = null)
    }

    fun checkForUpdate() {
        if (_uiState.value.isCheckingUpdate) return
        _uiState.value = _uiState.value.copy(isCheckingUpdate = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val client = cc.moeshare.app.MoeApp.instance.container.sharedHttpClient
                    fetchLatestRelease(client)
                }
            }

            result.fold(
                onSuccess = { info ->
                    if (isNewerVersion(info.latestVersion, BuildConfig.VERSION_NAME)) {
                        _uiState.value = _uiState.value.copy(
                            isCheckingUpdate = false,
                            updateInfo = info
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isCheckingUpdate = false,
                            toastMessage = "当前已是最新版本 (${BuildConfig.VERSION_NAME})"
                        )
                    }
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        isCheckingUpdate = false,
                        toastMessage = "检查更新失败，请稍后重试"
                    )
                }
            )
        }
    }

    private fun fetchLatestRelease(client: OkHttpClient): AppUpdateInfo {
        val latestReq = Request.Builder()
            .url("https://api.github.com/repos/fhyxz001/moshareAPP/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MoeShareAPP/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(latestReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                if (body.isNotBlank()) {
                    return parseReleaseJson(JSONObject(body))
                }
            }
        }

        // Fallback to releases list (includes pre-releases such as v1.0.17-9139690)
        val listReq = Request.Builder()
            .url("https://api.github.com/repos/fhyxz001/moshareAPP/releases?per_page=10")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MoeShareAPP/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(listReq).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val arr = org.json.JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false)) continue
                return parseReleaseJson(obj)
            }
            error("No release found")
        }
    }

    private fun parseReleaseJson(json: JSONObject): AppUpdateInfo {
        val tag = json.optString("tag_name").trim()
        val cleanLatest = normalizeVersion(tag)
        val htmlUrl = json.optString("html_url")
            .ifBlank { "https://github.com/fhyxz001/moshareAPP/releases" }
        val notes = json.optString("body").trim()
        var apkUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dl = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                    apkUrl = dl
                    break
                }
            }
        }
        return AppUpdateInfo(
            latestVersion = cleanLatest.ifEmpty { tag },
            releaseUrl = htmlUrl,
            downloadUrl = apkUrl,
            releaseNotes = notes
        )
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .trim()
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = normalizeVersion(latest).split('.').mapNotNull { it.toIntOrNull() }
        val cParts = normalizeVersion(current).split('.').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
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
