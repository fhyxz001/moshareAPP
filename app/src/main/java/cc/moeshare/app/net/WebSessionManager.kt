package cc.moeshare.app.net

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import cc.moeshare.app.data.MoeParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class FetchResult(
    val html: String,
    val finalUrl: String,
    val statusCode: Int,
    val needsChallenge: Boolean,
    val error: String? = null
)

class WebSessionManager(private val appContext: Context) {

    companion object {
        private const val PREFS_NAME = "moeshare_prefs"
        private const val KEY_COOKIE = "saved_cookie"
        private const val KEY_UA = "saved_ua"
        private const val KEY_DARK_MODE = "ui_dark_mode_v2"
        private const val KEY_WATERFALL_MODE = "thread_waterfall_mode_v2"
        private const val KEY_BANGUMI_ENABLED = "bangumi_cover_enabled"
        private const val KEY_BANGUMI_API_BASE = "bangumi_api_base"
        private const val KEY_BANGUMI_TOKEN = "bangumi_api_token"
        private const val ORIGIN_URL = "https://moeshare.cc/simple/"
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initMutex = Mutex()
    private var webView: WebView? = null
    private var pageReadyDeferred: CompletableDeferred<Boolean>? = null
    private val reqCounter = AtomicLong(1)
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<FetchResult>>()

    var onSessionChanged: (() -> Unit)? = null

    private val fallbackOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val defaultUserAgent: String by lazy {
        try {
            WebSettings.getDefaultUserAgent(appContext)
        } catch (_: Throwable) {
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
    }

    fun getEffectiveUserAgent(): String {
        val custom = prefs.getString(KEY_UA, "")?.trim().orEmpty()
        return custom.ifEmpty { defaultUserAgent }
    }

    fun isDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, false)

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun isWaterfallMode(): Boolean = prefs.getBoolean(KEY_WATERFALL_MODE, false)

    fun setWaterfallMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WATERFALL_MODE, enabled).apply()
    }

    fun isBangumiCoverEnabled(): Boolean = prefs.getBoolean(KEY_BANGUMI_ENABLED, true)

    fun getBangumiApiBase(): String =
        BangumiClient.normalizeApiBase(prefs.getString(KEY_BANGUMI_API_BASE, BangumiClient.DEFAULT_API_BASE).orEmpty())

    fun getBangumiToken(): String = prefs.getString(KEY_BANGUMI_TOKEN, "").orEmpty().trim()

    fun saveBangumiSettings(enabled: Boolean, apiBase: String, token: String) {
        prefs.edit()
            .putBoolean(KEY_BANGUMI_ENABLED, enabled)
            .putString(KEY_BANGUMI_API_BASE, BangumiClient.normalizeApiBase(apiBase))
            .putString(KEY_BANGUMI_TOKEN, token.trim())
            .apply()
    }

    fun getSavedCookieRaw(): String = prefs.getString(KEY_COOKIE, "").orEmpty()

    fun getCurrentCookies(): String {
        return CookieManager.getInstance().getCookie("https://moeshare.cc").orEmpty()
    }

    fun hasLoginCookie(): Boolean {
        return getCurrentCookies().contains("8017a_winduser=")
    }

    fun restoreSavedCookiesIfAny() {
        val saved = getSavedCookieRaw()
        if (saved.isNotBlank()) {
            applyCookieStringToManager(saved)
        }
    }

    fun importCookieString(rawCookie: String, customUserAgent: String? = null) {
        prefs.edit()
            .putString(KEY_COOKIE, rawCookie.trim())
            .putString(KEY_UA, customUserAgent?.trim().orEmpty())
            .apply()
        applyCookieStringToManager(rawCookie)
        mainHandler.post {
            webView?.settings?.userAgentString = getEffectiveUserAgent()
            webView?.loadUrl(ORIGIN_URL)
        }
        onSessionChanged?.invoke()
    }

    private fun applyCookieStringToManager(rawCookie: String) {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        val pairs = rawCookie.split(";").map { it.trim() }.filter { it.contains("=") }
        for (domain in listOf("https://moeshare.cc", "https://www.moeshare.cc")) {
            for (pair in pairs) {
                cm.setCookie(domain, "$pair; path=/; Secure")
            }
        }
        cm.flush()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_COOKIE).remove(KEY_UA).apply()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        mainHandler.post {
            webView?.reload()
        }
        onSessionChanged?.invoke()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureEngineReady(): Boolean = initMutex.withLock {
        val currentUrl = withContext(Dispatchers.Main) { webView?.url.orEmpty() }
        if (webView != null && pageReadyDeferred?.isCompleted == true && currentUrl.startsWith("https://")) {
            return@withLock true
        }
        val ready = withContext(Dispatchers.Main) {
            if (webView == null) {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                restoreSavedCookiesIfAny()

                val wv = WebView(appContext)
                cm.setAcceptThirdPartyCookies(wv, true)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    userAgentString = getEffectiveUserAgent()
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                }
                wv.addJavascriptInterface(JsBridge(), "MoeBridge")
                val deferred = CompletableDeferred<Boolean>()
                pageReadyDeferred = deferred
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url != null && url.startsWith("https://")) {
                            pageReadyDeferred?.let { if (!it.isCompleted) it.complete(true) }
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            pageReadyDeferred?.let { if (!it.isCompleted) it.complete(false) }
                        }
                    }
                }
                webView = wv
                wv.loadUrl(ORIGIN_URL)
            } else if (!currentUrl.startsWith("https://")) {
                val deferred = CompletableDeferred<Boolean>()
                pageReadyDeferred = deferred
                webView?.loadUrl(ORIGIN_URL)
            }
            pageReadyDeferred
        }
        return@withLock withTimeoutOrNull(12_000L) { ready?.await() } ?: false
    }

    fun syncSessionAfterWebLogin() {
        mainHandler.post {
            val wv = webView
            val url = wv?.url.orEmpty()
            wv?.settings?.userAgentString = getEffectiveUserAgent()
            if (wv == null || !url.startsWith("https://moeshare.cc") || pageReadyDeferred?.isCompleted != true) {
                val deferred = CompletableDeferred<Boolean>()
                pageReadyDeferred = deferred
                wv?.loadUrl(ORIGIN_URL)
            }
        }
    }

    fun reloadOriginAnchor() {
        mainHandler.post {
            val deferred = CompletableDeferred<Boolean>()
            pageReadyDeferred = deferred
            webView?.settings?.userAgentString = getEffectiveUserAgent()
            webView?.loadUrl(ORIGIN_URL)
        }
    }

    suspend fun fetchHtml(url: String): FetchResult = executeFetch(url, "GET", null)

    suspend fun postForm(url: String, fields: Map<String, String>): FetchResult =
        executeFetch(url, "POST", fields)

    private suspend fun executeFetch(
        url: String,
        method: String,
        fields: Map<String, String>?
    ): FetchResult {
        val ready = ensureEngineReady()
        val absUrl = MoeParser.resolveUrl(url)
        val relPath = MoeParser.toRelativePath(absUrl)

        if (ready) {
            val wvResult = fetchViaWebView(relPath, absUrl, method, fields)
            if (wvResult.error == null && (wvResult.html.isNotEmpty() || wvResult.needsChallenge)) {
                return wvResult
            }
        }
        // Fallback to OkHttp using CookieManager cookies if WebView JS fetch failed
        return fetchViaOkHttp(absUrl, method, fields)
    }

    private suspend fun fetchViaWebView(
        relPath: String,
        absUrl: String,
        method: String,
        fields: Map<String, String>?
    ): FetchResult {
        val reqId = "req_${reqCounter.getAndIncrement()}"
        val deferred = CompletableDeferred<FetchResult>()
        pendingRequests[reqId] = deferred

        val bodyJs = if (method == "POST" && fields != null) {
            val json = JSONObject(fields).toString()
            "new URLSearchParams($json)"
        } else {
            "undefined"
        }

        val isAjax = absUrl.contains("pw_ajax.php") || absUrl.contains("job.php")
        val headersJs = when {
            method == "POST" && isAjax -> "{'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8', 'X-Requested-With': 'XMLHttpRequest'}"
            method == "POST" -> "{'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8'}"
            isAjax -> "{'X-Requested-With': 'XMLHttpRequest'}"
            else -> "{}"
        }

        // Resolve relative path against window.location.origin to avoid moeshare.cc vs www.moeshare.cc CORS!
        val js = """
            (function() {
                var id = ${JSONObject.quote(reqId)};
                var rel = ${JSONObject.quote(relPath)};
                var target = new URL(rel, window.location.origin).href;
                fetch(target, {
                    method: ${JSONObject.quote(method)},
                    credentials: 'include',
                    headers: $headersJs,
                    body: $bodyJs
                }).then(function(resp) {
                    return resp.text().then(function(txt) {
                        MoeBridge.onResult(id, resp.status, resp.url || target, txt);
                    });
                }).catch(function(err) {
                    MoeBridge.onError(id, String(err));
                });
            })();
        """.trimIndent()

        withContext(Dispatchers.Main) {
            val wv = webView
            if (wv == null) {
                pendingRequests.remove(reqId)
                deferred.complete(FetchResult("", absUrl, 0, false, "WebView 未初始化"))
            } else {
                wv.evaluateJavascript(js, null)
            }
        }

        val result = withTimeoutOrNull(18_000L) { deferred.await() }
        if (result == null) {
            pendingRequests.remove(reqId)
            return FetchResult("", absUrl, 0, false, "WebView 请求超时")
        }
        return result
    }

    private suspend fun fetchViaOkHttp(
        absUrl: String,
        method: String,
        fields: Map<String, String>?
    ): FetchResult = withContext(Dispatchers.IO) {
        try {
            val cookie = getCurrentCookies().ifEmpty { getSavedCookieRaw() }
            val reqBuilder = Request.Builder()
                .url(absUrl)
                .header("User-Agent", getEffectiveUserAgent())
                .header("Referer", MoeParser.BASE_URL)
            if (absUrl.contains("pw_ajax.php") || absUrl.contains("job.php")) {
                reqBuilder.header("X-Requested-With", "XMLHttpRequest")
            }
            if (cookie.isNotEmpty()) {
                reqBuilder.header("Cookie", cookie)
            }
            if (method == "POST" && fields != null) {
                val form = FormBody.Builder().apply {
                    for ((k, v) in fields) add(k, v)
                }.build()
                reqBuilder.post(form)
            }
            fallbackOkHttp.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val challenge = MoeParser.isCloudflareChallenge(body)
                FetchResult(
                    html = body,
                    finalUrl = resp.request.url.toString(),
                    statusCode = resp.code,
                    needsChallenge = challenge
                )
            }
        } catch (e: Throwable) {
            FetchResult("", absUrl, 0, false, "网络请求失败: ${e.message}")
        }
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onResult(reqId: String, status: Int, finalUrl: String, html: String) {
            val d = pendingRequests.remove(reqId) ?: return
            val challenge = MoeParser.isCloudflareChallenge(html)
            d.complete(
                FetchResult(
                    html = html,
                    finalUrl = finalUrl,
                    statusCode = status,
                    needsChallenge = challenge
                )
            )
        }

        @JavascriptInterface
        fun onError(reqId: String, message: String) {
            val d = pendingRequests.remove(reqId) ?: return
            d.complete(
                FetchResult(
                    html = "",
                    finalUrl = "",
                    statusCode = 0,
                    needsChallenge = false,
                    error = message
                )
            )
        }
    }
}
