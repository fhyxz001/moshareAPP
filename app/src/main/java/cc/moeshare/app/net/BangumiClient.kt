package cc.moeshare.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object BangumiClient {

    const val DEFAULT_API_BASE = "https://api.bgm.tv"
    private const val BGM_USER_AGENT = "MoeShareAPP/1.0 (https://github.com/fhyxz001/moshareAPP)"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val BRACKET_TAG_REGEX = Regex("""\[[^\]]*]|【[^】]*】""")
    private val PAREN_META_REGEX = Regex(
        """[（(][^）)]*(?:汉化|自扫|自购|原版|简|繁|中文|日文|英文|百度|夸克|115|度盘|MEGA|PikPak|PDF|EPUB|MOBI|AZW3|ZIP|RAR|DL|RAW|Digital|C\d+|完结|合集|单行本|卷|话|全\d+)[^）)]*[）)]""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_VOL_REGEX = Regex(
        """(?:\s*[-~～/|·]*\s*(?:Vol\.?\s*\d+.*|第?\s*\d+\s*[-~～至到]?\s*\d*\s*[卷话回章册期].*|全\s*\d+\s*[卷话回章册期].*|\b[vV]\d+(?:\s*[-~]\s*[vV]?\d+)?\b.*|\d+\s*[-~～]\s*\d+\s*$))""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_NOISE_REGEX = Regex(
        """(?:\s*(?:完结|合集|补档|分流|自扫|自购|汉化|电子版|单行本|连载中?))+$""",
        RegexOption.IGNORE_CASE
    )
    private val META_WORDS_REGEX = Regex(
        """^(?:汉化|自扫|自购|原版|简中|繁中|简体|繁体|中文|日文|英文|百度|夸克|115|度盘|MEGA|PikPak|PDF|EPUB|MOBI|AZW3|ZIP|RAR|补档|分流|单行本|合集|完结|连载|CG|RAW|DL)$""",
        RegexOption.IGNORE_CASE
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun normalizeApiBase(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return DEFAULT_API_BASE
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun extractSearchKeyword(rawTitle: String): String {
        val cleaned = rawTitle.trim()
            .replace(BRACKET_TAG_REGEX, " ")
            .replace(PAREN_META_REGEX, " ")
            .replace(TRAILING_VOL_REGEX, "")
            .replace(TRAILING_NOISE_REGEX, "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '/', '|', '·', '~', ':', '：', '、')

        if (cleaned.length >= 2) {
            return cleaned.take(40).trim()
        }

        // Fallback: check bracketed segments if title itself was enclosed in brackets
        val bracketCandidate = BRACKET_TAG_REGEX.findAll(rawTitle)
            .map { it.value.drop(1).dropLast(1).trim() }
            .firstOrNull { seg -> seg.length >= 2 && !META_WORDS_REGEX.matches(seg) }
        if (!bracketCandidate.isNullOrEmpty()) {
            return bracketCandidate.take(40).trim()
        }

        return rawTitle.trim().take(40)
    }

    suspend fun searchBookPoster(
        keyword: String,
        apiBase: String = DEFAULT_API_BASE,
        accessToken: String = ""
    ): String? = withContext(Dispatchers.IO) {
        if (keyword.isBlank()) return@withContext null
        val base = normalizeApiBase(apiBase)
        try {
            if (base.contains("/search/subject") && !base.contains("/v0/")) {
                return@withContext searchLegacyGet(base, keyword, accessToken)
            }
            val url = if (base.endsWith("/v0/search/subjects")) {
                "$base?limit=3"
            } else {
                "$base/v0/search/subjects?limit=3"
            }
            val bodyJson = JSONObject().apply {
                put("keyword", keyword)
                put("filter", JSONObject().apply {
                    put("type", JSONArray().apply { put(1) })
                })
            }.toString()

            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", BGM_USER_AGENT)
                .header("Accept", "application/json")
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            if (accessToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${accessToken.trim()}")
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                parseV0PosterUrl(raw)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun searchLegacyGet(base: String, keyword: String, accessToken: String): String? {
        val encoded = URLEncoder.encode(keyword, "UTF-8")
        val url = if (base.endsWith("/search/subject")) {
            "$base/$encoded?type=1&responseGroup=medium&max_results=3"
        } else {
            "$base/search/subject/$encoded?type=1&responseGroup=medium&max_results=3"
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", BGM_USER_AGENT)
            .header("Accept", "application/json")
        if (accessToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${accessToken.trim()}")
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            return parseLegacyPosterUrl(raw)
        }
    }

    internal fun parseV0PosterUrl(jsonStr: String): String? {
        if (jsonStr.isBlank()) return null
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("data") ?: return null
        return extractFirstImageFromArray(arr)
    }

    internal fun parseLegacyPosterUrl(jsonStr: String): String? {
        if (jsonStr.isBlank()) return null
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("list") ?: return null
        return extractFirstImageFromArray(arr)
    }

    private fun extractFirstImageFromArray(arr: JSONArray): String? {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val imgs = item.optJSONObject("images") ?: continue
            val picked = listOf("common", "large", "medium", "small", "grid")
                .firstNotNullOfOrNull { key -> imgs.optString(key).takeIf { it.isNotBlank() && it != "null" } }
            if (!picked.isNullOrBlank()) {
                return picked.replace("http://", "https://")
            }
        }
        return null
    }
}
