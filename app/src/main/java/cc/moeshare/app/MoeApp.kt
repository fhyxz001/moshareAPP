package cc.moeshare.app

import android.app.Application
import android.webkit.CookieManager
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.MoeCache
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.net.WebSessionManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class AppContainer(application: Application) {
    val prefs: AppPreferences = AppPreferences(application)
    val cache: MoeCache = MoeCache()
    val session: WebSessionManager = WebSessionManager(application, prefs).apply {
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
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: MoeApp
            private set
    }
}
