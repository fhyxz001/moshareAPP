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
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

data class SessionState(
    val isLoggedIn: Boolean = false,
    val version: Long = 0L
)

class WebSessionManager(
    private val appContext: Context,
    private val prefs: AppPreferences,
    private val baseOkHttpClient: OkHttpClient? = null
) : NetworkClient {

    companion object {
        private const val ORIGIN_URL = "https://moeshare.cc/simple/"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initMutex = Mutex()
    private var webView: WebView? = null
    private var pageReadyDeferred: CompletableDeferred<Boolean>? = null
    private val reqCounter = AtomicLong(1)
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<FetchResult>>()

    private val _sessionState = MutableStateFlow(SessionState(isLoggedIn = hasLoginCookie(), version = 0L))
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val fallbackOkHttp: OkHttpClient by lazy {
        (baseOkHttpClient?.newBuilder() ?: OkHttpClient.Builder())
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
        val custom = prefs.getSavedUserAgent()
        return custom.ifEmpty { defaultUserAgent }
    }

    fun getCurrentCookies(): String {
        return runCatching {
            CookieManager.getInstance().getCookie("https://moeshare.cc").orEmpty()
        }.getOrDefault("")
    }

    fun hasLoginCookie(): Boolean {
        return getCurrentCookies().contains("8017a_winduser=")
    }

    fun restoreSavedCookiesIfAny() {
        val saved = prefs.getSavedCookieRaw()
        if (saved.isNotBlank()) {
            applyCookieStringToManager(saved)
            notifySessionChanged()
        }
    }

    fun importCookieString(rawCookie: String, customUserAgent: String? = null) {
        prefs.saveCookieAndUa(rawCookie, customUserAgent)
        applyCookieStringToManager(rawCookie)
        mainHandler.post {
            webView?.settings?.userAgentString = getEffectiveUserAgent()
            webView?.loadUrl(ORIGIN_URL)
        }
        notifySessionChanged()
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
        prefs.clearCookieAndUa()
        val cm = CookieManager.getInstance()
        cm.removeAllCookies {
            cm.flush()
            mainHandler.post {
                val deferred = CompletableDeferred<Boolean>()
                pageReadyDeferred = deferred
                webView?.loadUrl(ORIGIN_URL)
                notifySessionChanged()
            }
        }
    }

    fun syncSessionAfterWebLogin() {
        mainHandler.post {
            val wv = webView
            val url = wv?.url.orEmpty()
            wv?.settings?.userAgentString = getEffectiveUserAgent()
            if (wv != null && (!url.startsWith("https://moeshare.cc") || pageReadyDeferred?.isCompleted != true)) {
                val deferred = CompletableDeferred<Boolean>()
                pageReadyDeferred = deferred
                wv.loadUrl(ORIGIN_URL)
            }
            notifySessionChanged()
        }
    }

    fun notifySessionChanged() {
        _sessionState.value = SessionState(
            isLoggedIn = hasLoginCookie(),
            version = _sessionState.value.version + 1
        )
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

    override suspend fun fetchHtml(url: String): FetchResult = executeFetch(url, "GET", null)

    override suspend fun postForm(url: String, fields: Map<String, String>): FetchResult =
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
            // An empty response or timeout does not mean the server did not charge the user.
            val isPurchase = absUrl.contains("action=buy") || fields?.get("action")?.startsWith("buy") == true
            if (isPurchase || (wvResult.error == null && (wvResult.html.isNotEmpty() || wvResult.needsChallenge))) {
                return wvResult
            }
        }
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
            return FetchResult("", absUrl, 0, false, "网络请求超时")
        }
        return result
    }

    private suspend fun fetchViaOkHttp(
        absUrl: String,
        method: String,
        fields: Map<String, String>?
    ): FetchResult = withContext(Dispatchers.IO) {
        try {
            val cookie = getCurrentCookies().ifEmpty { prefs.getSavedCookieRaw() }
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
