package cc.moeshare.app.net

import cc.moeshare.app.data.AppPreferences
import okhttp3.Cache
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.File
import java.net.InetAddress

class MoeDns(
    private val prefs: AppPreferences,
    cacheDir: File
) : Dns {

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(Cache(File(cacheDir, "doh_dns_cache"), 2L * 1024 * 1024))
            .build()
    }

    private val doh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url("https://dns.alidns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("223.5.5.5"),
                InetAddress.getByName("223.6.6.6")
            )
            .includeIPv6(false)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        if (!prefs.settings.value.dohEnabled) {
            return Dns.SYSTEM.lookup(hostname)
        }
        return try {
            val result = doh.lookup(hostname)
            result.ifEmpty { Dns.SYSTEM.lookup(hostname) }
        } catch (_: Exception) {
            Dns.SYSTEM.lookup(hostname)
        }
    }
}
