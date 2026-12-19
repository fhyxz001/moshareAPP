package cc.moeshare.app

import android.app.Application
import android.webkit.CookieManager
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeCache
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.net.MoeDns
import cc.moeshare.app.net.WebSessionManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    val prefs: AppPreferences = AppPreferences(application)
    val dns: MoeDns = MoeDns(prefs, application.cacheDir)
    val proxySelector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> {
            val proxy = MoeApp.parseHttpProxy(prefs.settings.value.proxyAddress)
            return if (proxy != null) listOf(proxy) else listOf(Proxy.NO_PROXY)
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
            // Handled per request
        }
    }
    val sharedHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(dns)
        .proxySelector(proxySelector)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    val cache: MoeCache = MoeCache()
    val session: WebSessionManager = WebSessionManager(application, prefs, sharedHttpClient).apply {
        restoreSavedCookiesIfAny()
    }
    val repository: MoeRepository = MoeRepository(
        network = session,
        prefs = prefs,
        cache = cache
    )
}

class MoeApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    val session: WebSessionManager
        get() = container.session

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .dns(container.dns)
            .proxySelector(container.proxySelector)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    if (!url.host.endsWith("moeshare.cc")) return
                    val cm = CookieManager.getInstance()
                    for (c in cookies) {
                        cm.setCookie(url.toString(), c.toString())
                    }
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    if (!url.host.endsWith("moeshare.cc")) return emptyList()
                    val raw = CookieManager.getInstance().getCookie(url.toString()).orEmpty()
                    if (raw.isEmpty()) return emptyList()
                    return raw.split(";").mapNotNull { part ->
                        val kv = part.trim().split("=", limit = 2)
                        if (kv.size == 2) {
                            Cookie.Builder()
                                .name(kv[0].trim())
                                .value(kv[1].trim())
                                .domain(url.host)
                                .build()
                        } else null
                    }
                }
            })
            .addInterceptor { chain ->
                val reqUrl = chain.request().url
                val builder = chain.request().newBuilder()
                    .header("User-Agent", container.session.getEffectiveUserAgent())
                if (reqUrl.host.endsWith("moeshare.cc")) {
                    builder.header("Referer", "https://moeshare.cc/")
                }
                chain.proceed(builder.build())
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: MoeApp
            private set

        fun parseHttpProxy(raw: String): Proxy? {
            val cleaned = raw.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore('/')
                .trim()
            if (cleaned.isEmpty()) return null
            val idx = cleaned.lastIndexOf(':')
            if (idx <= 0 || idx >= cleaned.lastIndex) return null
            val host = cleaned.substring(0, idx).trim()
            val port = cleaned.substring(idx + 1).trim().toIntOrNull() ?: return null
            if (host.isEmpty() || port !in 1..65535) return null
            return Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
        }
    }
}
