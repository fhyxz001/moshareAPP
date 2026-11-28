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
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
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
        private const val KEY_DARK_MODE = "dark_mode"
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

    fun isDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, true)

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun getSavedCookieRaw(): String = prefs.getString(KEY_COOKIE, "").orEmpty()

    fun getCurrentCookies(): String {
        val cm = CookieManager.getInstance()
        return cm.getCookie("https://moeshare.cc").orEmpty()
    }

    fun hasLoginCookie(): Boolean {
        val ck = getCurrentCookies()
        return ck.contains("8017a_winduser=")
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
        val existing = webView
        if (existing != null && pageReadyDeferred?.isCompleted == true) {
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
                    databaseEnabled = true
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
                        if (!deferred.isCompleted) {
                            deferred.complete(true)
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true && !deferred.isCompleted) {
                            deferred.complete(false)
                        }
                    }
                }
                webView = wv
                wv.loadUrl(ORIGIN_URL)
            }
            pageReadyDeferred
        }
        return@withLock withTimeoutOrNull(12_000L) { ready?.await() } ?: false
    }

    fun reloadOriginAnchor() {
        mainHandler.post {
            webView?.settings?.userAgentString = getEffectiveUserAgent()
            webView?.loadUrl(ORIGIN_URL)
        }
    }

    suspend fun fetchHtml(url: String): FetchResult {
        return executeFetch(url, "GET", null)
    }

    suspend fun postForm(url: String, fields: Map<String, String>): FetchResult {
        return executeFetch(url, "POST", fields)
    }

    private suspend fun executeFetch(
        url: String,
        method: String,
        fields: Map<String, String>?
    ): FetchResult {
        ensureEngineReady()
        val absUrl = MoeParser.resolveUrl(url)
        val reqId = "req_${reqCounter.getAndIncrement()}"
        val deferred = CompletableDeferred<FetchResult>()
        pendingRequests[reqId] = deferred

        val bodyJs = if (method == "POST" && fields != null) {
            val json = JSONObject(fields).toString()
            "new URLSearchParams($json)"
        } else {
            "undefined"
        }

        val js = """
            (function() {
                var id = ${JSONObject.quote(reqId)};
                var target = ${JSONObject.quote(absUrl)};
                fetch(target, {
                    method: ${JSONObject.quote(method)},
                    credentials: 'include',
                    headers: ${if (method == "POST") "{'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8'}" else "{}"},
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

        val result = withTimeoutOrNull(20_000L) { deferred.await() }
        if (result == null) {
            pendingRequests.remove(reqId)
            return FetchResult("", absUrl, 0, false, "请求超时，请检查网络或 Cloudflare 验证")
        }
        return result
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onResult(reqId: String, status: Int, finalUrl: String, html: String) {
            val d = pendingRequests.remove(reqId) ?: return
            val challenge = (status == 403 || status == 503) && MoeParser.isCloudflareChallenge(html)
                || MoeParser.isCloudflareChallenge(html)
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
