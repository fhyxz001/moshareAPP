package cc.moeshare.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val viewMode: ThreadViewMode = ThreadViewMode.WATERFALL,
    val dohEnabled: Boolean = true,
    val proxyAddress: String = "",
    val boardOrder: List<String> = emptyList(),
    val hiddenBoardIds: Set<String> = emptySet()
)

interface MoePrefsStore {
    val settings: StateFlow<UserSettings>
    fun addSearchHistory(query: String)
    fun recordReadingHistory(entry: SavedThreadEntry)
}

class AppPreferences(context: Context) : MoePrefsStore {

    companion object {
        private const val PREFS_NAME = "moeshare_prefs"
        private const val KEY_COOKIE = "saved_cookie"
        private const val KEY_UA = "saved_ua"
        private const val KEY_THEME_MODE = "ui_theme_mode_v3"
        private const val KEY_LEGACY_DARK_MODE = "ui_dark_mode_v2"
        private const val KEY_WATERFALL_MODE = "thread_waterfall_mode_v2"
        private const val KEY_DOH_ENABLED = "network_doh_enabled_v1"
        private const val KEY_PROXY_ADDRESS = "network_proxy_address_v1"
        private const val KEY_BOARD_ORDER = "board_order_v1"
        private const val KEY_HIDDEN_BOARDS = "hidden_boards_v1"
        private const val KEY_SEARCH_HISTORY = "search_history_json"
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_HISTORY = "reading_history_json"
        private const val MAX_SEARCH_HISTORY = 12
        private const val MAX_HISTORY = 50
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    override val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private val _searchHistory = MutableStateFlow(readSearchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _bookmarks = MutableStateFlow(readSavedList(KEY_BOOKMARKS))
    val bookmarks: StateFlow<List<SavedThreadEntry>> = _bookmarks.asStateFlow()

    private val _readingHistory = MutableStateFlow(readSavedList(KEY_HISTORY))
    val readingHistory: StateFlow<List<SavedThreadEntry>> = _readingHistory.asStateFlow()

    private fun readSettings(): UserSettings {
        val themeStr = prefs.getString(KEY_THEME_MODE, null)
        val themeMode = if (themeStr != null) {
            runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        } else if (prefs.contains(KEY_LEGACY_DARK_MODE)) {
            if (prefs.getBoolean(KEY_LEGACY_DARK_MODE, false)) ThemeMode.DARK else ThemeMode.LIGHT
        } else {
            ThemeMode.SYSTEM
        }

        val waterfall = prefs.getBoolean(KEY_WATERFALL_MODE, true)
        val dohEnabled = prefs.getBoolean(KEY_DOH_ENABLED, true)
        val proxyAddress = prefs.getString(KEY_PROXY_ADDRESS, "").orEmpty().trim()
        val boardOrder = prefs.getString(KEY_BOARD_ORDER, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val hiddenBoardIds = prefs.getString(KEY_HIDDEN_BOARDS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        return UserSettings(
            themeMode = themeMode,
            viewMode = if (waterfall) ThreadViewMode.WATERFALL else ThreadViewMode.LIST,
            dohEnabled = dohEnabled,
            proxyAddress = proxyAddress,
            boardOrder = boardOrder,
            hiddenBoardIds = hiddenBoardIds
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setViewMode(mode: ThreadViewMode) {
        prefs.edit().putBoolean(KEY_WATERFALL_MODE, mode == ThreadViewMode.WATERFALL).apply()
        _settings.value = _settings.value.copy(viewMode = mode)
    }

    fun setDohEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DOH_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(dohEnabled = enabled)
    }

    fun setProxyAddress(address: String) {
        val clean = address.trim()
        prefs.edit().putString(KEY_PROXY_ADDRESS, clean).apply()
        _settings.value = _settings.value.copy(proxyAddress = clean)
    }

    fun setBoardOrder(order: List<String>) {
        prefs.edit().putString(KEY_BOARD_ORDER, order.joinToString(",")).apply()
        _settings.value = _settings.value.copy(boardOrder = order)
    }

    fun toggleBoardHidden(fid: String) {
        val next = _settings.value.hiddenBoardIds.toMutableSet()
        if (!next.add(fid)) {
            next.remove(fid)
        }
        prefs.edit().putString(KEY_HIDDEN_BOARDS, next.joinToString(",")).apply()
        _settings.value = _settings.value.copy(hiddenBoardIds = next)
    }

    fun getSavedCookieRaw(): String = prefs.getString(KEY_COOKIE, "").orEmpty()

    fun getSavedUserAgent(): String = prefs.getString(KEY_UA, "").orEmpty().trim()

    fun saveCookieAndUa(cookie: String, ua: String?) {
        prefs.edit()
            .putString(KEY_COOKIE, cookie.trim())
            .putString(KEY_UA, ua?.trim().orEmpty())
            .apply()
    }

    fun clearCookieAndUa() {
        prefs.edit().remove(KEY_COOKIE).remove(KEY_UA).apply()
    }

    override fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val next = listOf(clean) + _searchHistory.value.filterNot { it == clean }
        val trimmed = next.take(MAX_SEARCH_HISTORY)
        _searchHistory.value = trimmed
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
    }

    fun removeSearchHistory(query: String) {
        val next = _searchHistory.value.filterNot { it == query }
        _searchHistory.value = next
        val arr = JSONArray()
        next.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun isBookmarked(tid: String): Boolean = _bookmarks.value.any { it.tid == tid }

    fun toggleBookmark(entry: SavedThreadEntry): Boolean {
        val existing = _bookmarks.value
        val added: Boolean
        val next = if (existing.any { it.tid == entry.tid }) {
            added = false
            existing.filterNot { it.tid == entry.tid }
        } else {
            added = true
            listOf(entry.copy(savedAtMillis = System.currentTimeMillis())) + existing
        }
        _bookmarks.value = next
        writeSavedList(KEY_BOOKMARKS, next)
        return added
    }

    fun removeBookmark(tid: String) {
        val next = _bookmarks.value.filterNot { it.tid == tid }
        _bookmarks.value = next
        writeSavedList(KEY_BOOKMARKS, next)
    }

    override fun recordReadingHistory(entry: SavedThreadEntry) {
        if (entry.tid.isBlank() || entry.title.isBlank()) return
        val previous = _readingHistory.value.firstOrNull { it.tid == entry.tid }
        val updated = entry.copy(savedAtMillis = System.currentTimeMillis(), position = previous?.position)
        val next = (listOf(updated) +
            _readingHistory.value.filterNot { it.tid == entry.tid }).take(MAX_HISTORY)
        _readingHistory.value = next
        writeSavedList(KEY_HISTORY, next)
    }

    fun savePosition(tid: String, position: ReadingPosition) {
        val history = _readingHistory.value
        val entry = history.firstOrNull { it.tid == tid } ?: return
        if (entry.position == position) return
        val next = history.map { if (it.tid == tid) it.copy(position = position) else it }
        _readingHistory.value = next
        writeSavedList(KEY_HISTORY, next)
    }

    fun clearReadingHistory() {
        _readingHistory.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    private fun readSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readSavedList(key: String): List<SavedThreadEntry> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tid = obj.optString("tid")
                    val title = obj.optString("title")
                    if (tid.isNotEmpty() && title.isNotEmpty()) {
                        add(
                            SavedThreadEntry(
                                tid = tid,
                                title = title,
                                boardName = obj.optString("boardName"),
                                author = obj.optString("author"),
                                coverUrl = obj.optString("coverUrl"),
                                savedAtMillis = obj.optLong("savedAtMillis"),
                                position = obj.optJSONObject("position")?.toReadingPosition()
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeSavedList(key: String, list: List<SavedThreadEntry>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("tid", item.tid)
                    put("title", item.title)
                    put("boardName", item.boardName)
                    put("author", item.author)
                    put("coverUrl", item.coverUrl)
                    put("savedAtMillis", item.savedAtMillis)
                    item.position?.let { put("position", it.toJson()) }
                }
            )
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}

internal fun ReadingPosition.toJson() = JSONObject()
    .put("page", page).put("pid", pid).put("floorLabel", floorLabel)

internal fun JSONObject.toReadingPosition(): ReadingPosition? =
    ReadingPosition(optInt("page"), optString("pid"), optString("floorLabel"))
        .takeIf { it.page > 0 && it.pid.isNotBlank() }
