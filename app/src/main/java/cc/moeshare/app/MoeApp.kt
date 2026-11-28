package cc.moeshare.app

import android.app.Application
import android.webkit.CookieManager
import androidx.appcompat.app.AppCompatDelegate
import cc.moeshare.app.net.WebSessionManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class MoeApp : Application(), ImageLoaderFactory {

    lateinit var session: WebSessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        session = WebSessionManager(this)
        session.restoreSavedCookiesIfAny()

        AppCompatDelegate.setDefaultNightMode(
            if (session.isDarkMode()) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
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
                    .header("User-Agent", session.getEffectiveUserAgent())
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
