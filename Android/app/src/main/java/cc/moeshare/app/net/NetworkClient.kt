package cc.moeshare.app.net

data class FetchResult(
    val html: String,
    val finalUrl: String,
    val statusCode: Int,
    val needsChallenge: Boolean,
    val error: String? = null
)

interface NetworkClient {
    suspend fun fetchHtml(url: String): FetchResult
    suspend fun postForm(url: String, fields: Map<String, String>): FetchResult
}
