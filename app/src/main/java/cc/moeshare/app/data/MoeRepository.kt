package cc.moeshare.app.data

import cc.moeshare.app.net.NetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap

sealed class RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>()
    data class NeedsChallenge(
        val targetUrl: String,
        val message: String = "触发 Cloudflare 安全验证，请完成验证后返回刷新"
    ) : RepoResult<Nothing>()
    data class Error(val message: String) : RepoResult<Nothing>()
}

sealed class PurchaseOutcome {
    data class Unlocked(val message: String) : PurchaseOutcome()
    data class NeedsConfirm(
        val message: String,
        val formAction: String,
        val formFields: Map<String, String>,
        val useGet: Boolean = false
    ) : PurchaseOutcome()
    data class NeedsChallenge(val targetUrl: String) : PurchaseOutcome()
    data class Error(val message: String) : PurchaseOutcome()
}

class MoeRepository(
    private val network: NetworkClient,
    private val prefs: MoePrefsStore,
    private val cache: MoeCache,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    private val forumPreviewSemaphore = Semaphore(2)
    private val inflightTids = ConcurrentHashMap<String, CompletableDeferred<List<String>>>()

    @Volatile
    private var cachedVerifyHash: String = ""

    fun clearAllCache() {
        cache.clearAll()
        cachedVerifyHash = ""
    }

    fun clearImageCache() {
        cache.clearImagesOnly()
    }

    fun cacheSummary(): String = cache.statsSummary()

    suspend fun loadHome(): RepoResult<HomeData> {
        val url = "https://moeshare.cc/index.php"
        val res = network.fetchHtml(url)
        if (res.needsChallenge) return RepoResult.NeedsChallenge(url)
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "首页加载失败，请检查网络连接")
        val verify = withContext(computeDispatcher) { MoeParser.extractVerifyHash(res.html) }
        if (verify.isNotEmpty()) cachedVerifyHash = verify
        val data = withContext(computeDispatcher) { MoeParser.parseHome(res.html) }
        return RepoResult.Success(data)
    }

    suspend fun loadThreadList(baseUrl: String, page: Int): RepoResult<ThreadListResult> {
        val url = buildPageUrl(baseUrl, page)
        val res = network.fetchHtml(url)
        if (res.needsChallenge) return RepoResult.NeedsChallenge(url)
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "页面加载失败，请重试")
        val verify = withContext(computeDispatcher) { MoeParser.extractVerifyHash(res.html) }
        if (verify.isNotEmpty()) cachedVerifyHash = verify
        val parsed = withContext(computeDispatcher) { MoeParser.parseThreadList(res.html) }
        return RepoResult.Success(parsed)
    }

    suspend fun loadFeed(feedUrl: String, page: Int, pageUrlOverride: String? = null): RepoResult<SearchResult> {
        val url = when {
            !pageUrlOverride.isNullOrBlank() -> pageUrlOverride
            feedUrl.contains("thread-htm-fid-") || feedUrl.contains("thread.php") -> buildPageUrl(feedUrl, page)
            page <= 1 -> feedUrl
            feedUrl.contains("?") -> "$feedUrl&page=$page"
            else -> "$feedUrl?page=$page"
        }

        val res = network.fetchHtml(url)
        if (res.needsChallenge) return RepoResult.NeedsChallenge(url)
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "动态加载失败，请重试")

        val parsed = withContext(computeDispatcher) {
            if (url.contains("thread-htm-fid-") || url.contains("thread.php")) {
                val tl = MoeParser.parseThreadList(res.html)
                SearchResult(
                    items = tl.threads,
                    currentPage = tl.currentPage,
                    totalPages = tl.totalPages,
                    noticeMessage = tl.noticeMessage
                )
            } else {
                MoeParser.parseSearchResultsPage(res.html)
            }
        }
        return RepoResult.Success(parsed)
    }

    suspend fun search(
        keyword: String,
        searchType: String,
        pageUrlOverride: String? = null
    ): RepoResult<SearchResult> {
        val cleanKw = keyword.trim()
        if (cleanKw.isEmpty()) return RepoResult.Error("请输入搜索关键词")

        if (pageUrlOverride != null) {
            val res = network.fetchHtml(pageUrlOverride)
            if (res.needsChallenge) return RepoResult.NeedsChallenge(pageUrlOverride)
            if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "搜索翻页失败")
            val parsed = withContext(computeDispatcher) { MoeParser.parseSearchResultsPage(res.html) }
            return RepoResult.Success(parsed)
        }

        prefs.addSearchHistory(cleanKw)
        if (cachedVerifyHash.isEmpty()) {
            val idxRes = network.fetchHtml("https://moeshare.cc/index.php")
            if (idxRes.needsChallenge) {
                return RepoResult.NeedsChallenge("https://moeshare.cc/index.php")
            }
            if (idxRes.html.isNotEmpty()) {
                cachedVerifyHash = withContext(computeDispatcher) { MoeParser.extractVerifyHash(idxRes.html) }
            }
        }

        val searchUrl = "https://moeshare.cc/searcher.php"
        val res = network.postForm(
            searchUrl,
            mapOf(
                "verify" to cachedVerifyHash,
                "step" to "2",
                "type" to searchType,
                "keyword" to cleanKw
            )
        )
        if (res.needsChallenge) return RepoResult.NeedsChallenge("https://moeshare.cc/searcher.php")
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "搜索请求失败")

        val parsed = withContext(computeDispatcher) { MoeParser.parseSearchResultsPage(res.html) }
        return RepoResult.Success(parsed)
    }

    suspend fun loadThreadDetail(
        tid: String,
        page: Int,
        forceRefresh: Boolean = false,
        boardNameHint: String = "",
        knownOriginal: ThreadMetadata? = null
    ): RepoResult<ThreadDetailResult> {
        if (page == 1 && !forceRefresh) {
            cache.getDetail(tid)?.let { cached ->
                if (cached.verifyHash.isNotEmpty()) cachedVerifyHash = cached.verifyHash
                recordHistory(cached, boardNameHint)
                return RepoResult.Success(cached)
            }
        }

        val url = threadUrl(tid, page)
        val res = network.fetchHtml(url)
        if (res.needsChallenge) return RepoResult.NeedsChallenge(url)
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "帖子加载失败，请重试")

        val parsed = withContext(computeDispatcher) { MoeParser.parseThreadDetail(res.html, tid) }
        if (parsed.verifyHash.isNotEmpty()) cachedVerifyHash = parsed.verifyHash
        val normalized = if (page == 1) parsed else parsed.copy(
            original = knownOriginal?.takeIf { it.tid == tid } ?: cache.getDetail(tid)?.original ?: parsed.original
        )
        if (page == 1 && normalized.posts.isNotEmpty()) {
            cache.putDetail(tid, normalized)
            val imgs = normalized.posts.first().images.take(3)
            if (imgs.isNotEmpty()) cache.putImages(tid, imgs)
        }
        recordHistory(normalized, boardNameHint)
        return RepoResult.Success(normalized)
    }

    private fun recordHistory(detail: ThreadDetailResult, boardNameHint: String) {
        val original = detail.original ?: return
        if (original.title.isBlank() || detail.posts.isEmpty()) return
        prefs.recordReadingHistory(original.savedEntry(boardNameHint))
    }

    suspend fun purchaseFloor(
        tid: String,
        pid: String,
        page: Int,
        currentVerifyHash: String,
        buyActionUrl: String?,
        freeOnly: Boolean = false
    ): PurchaseOutcome {
        var verify = currentVerifyHash.ifEmpty { cachedVerifyHash }
        var activeUrl = buyActionUrl

        if (freeOnly || verify.isEmpty()) {
            val refreshed = refreshVerifyAndPost(tid, page, pid)
            if (freeOnly && refreshed?.second?.isFreePurchase != true) {
                return PurchaseOutcome.Error("售价已变化或无法确认免费，未提交购买，请查看刷新后的帖子。")
            }
            if (refreshed != null) {
                verify = refreshed.first
                activeUrl = refreshed.second?.buyActionUrl ?: activeUrl
            }
        }

        val baseAction = activeUrl?.takeIf { MoeParser.isPurchaseUrl(it, tid, pid) }
            ?: return PurchaseOutcome.Error("未找到本楼层的购买入口，请刷新帖子")
        val buyUrl = MoeParser.buildBuyUrl(baseAction, verify, System.currentTimeMillis())

        var res = network.fetchHtml(buyUrl)
        if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(threadUrl(tid, page))

        var parsed = withContext(computeDispatcher) {
            MoeParser.parseBuyResponse(res.html, baseAction)
        }

        if (parsed.status == BuyStatus.ERROR && parsed.message.contains("非法请求")) {
            cache.invalidateThread(tid)
            val refreshed = refreshVerifyAndPost(tid, page, pid)
            if (freeOnly && refreshed?.second?.isFreePurchase != true) {
                return PurchaseOutcome.Error("无法确认当前售价为 0 国库券，已停止重试。")
            }
            val freshBase = (refreshed?.second?.buyActionUrl ?: baseAction.takeIf {
                refreshed?.second == null && !refreshed?.first.isNullOrBlank() && it.contains("/pw_ajax.php?")
            })?.takeIf { MoeParser.isPurchaseUrl(it, tid, pid) }
                ?: return PurchaseOutcome.Error("购买入口已变化，请刷新帖子确认")
            verify = refreshed?.first.orEmpty().ifEmpty { verify }
            val freshUrl = MoeParser.buildBuyUrl(freshBase, verify, System.currentTimeMillis())
            res = network.fetchHtml(freshUrl)
            if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(threadUrl(tid, page))
            parsed = withContext(computeDispatcher) {
                MoeParser.parseBuyResponse(res.html, freshBase)
            }
        }

        if (res.html.isEmpty()) {
            return PurchaseOutcome.Error(res.error ?: "购买请求失败")
        }

        if (freeOnly && parsed.status == BuyStatus.NEEDS_CONFIRM && MoeParser.canConfirmFreePurchase(parsed)) {
            return confirmPurchase(tid, parsed.formAction, parsed.formFields, verify, parsed.useGet)
        }
        return when (parsed.status) {
            BuyStatus.SUCCESS -> {
                cache.invalidateThread(tid)
                PurchaseOutcome.Unlocked(parsed.message)
            }
            BuyStatus.NEEDS_CONFIRM -> PurchaseOutcome.NeedsConfirm(
                message = parsed.message,
                formAction = parsed.formAction,
                formFields = parsed.formFields.toMutableMap().apply {
                    // Keep the token used to obtain this dialog, not the stale one in the UI.
                    if (verify.isNotEmpty() && this["verify"].isNullOrBlank() && !parsed.formAction.contains("verify=")) {
                        put("verify", verify)
                    }
                },
                useGet = parsed.useGet
            )
            BuyStatus.ERROR -> PurchaseOutcome.Error(parsed.message)
        }
    }

    suspend fun confirmPurchase(
        tid: String,
        actionUrl: String,
        fields: Map<String, String>,
        verifyHash: String,
        useGet: Boolean = false
    ): PurchaseOutcome {
        val cleanAction = MoeParser.unescapeHtmlUrl(actionUrl)
        val mergedFields = fields.toMutableMap()
        val effectiveVerify = verifyHash.ifEmpty { cachedVerifyHash }
        if (effectiveVerify.isNotEmpty() && mergedFields["verify"].isNullOrEmpty() && !cleanAction.contains("verify=")) {
            mergedFields["verify"] = effectiveVerify
        }
        val res = if (useGet) {
            val url = cleanAction.toHttpUrl().newBuilder()
            mergedFields.forEach { (key, value) -> url.setQueryParameter(key, value) }
            network.fetchHtml(url.setQueryParameter("nowtime", System.currentTimeMillis().toString()).build().toString())
        } else {
            val submitUrl = if (cleanAction.toHttpUrl().encodedPath == "/job.php") {
                MoeParser.buildBuyUrl(cleanAction, mergedFields["verify"].orEmpty())
            } else cleanAction
            network.postForm(submitUrl, mergedFields)
        }
        if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(cleanAction)
        if (res.html.isEmpty()) return PurchaseOutcome.Error(res.error ?: "购买确认失败")

        val parsed = withContext(computeDispatcher) {
            MoeParser.parseBuyResponse(res.html, cleanAction)
        }
        return if (parsed.status == BuyStatus.SUCCESS) {
            cache.invalidateThread(tid)
            PurchaseOutcome.Unlocked(parsed.message)
        } else {
            PurchaseOutcome.Error(parsed.message)
        }
    }

    private suspend fun refreshVerifyAndPost(tid: String, page: Int, pid: String): Pair<String, PostFloor?>? {
        val threadRes = network.fetchHtml(threadUrl(tid, page))
        if (threadRes.html.isEmpty() || threadRes.needsChallenge) return null
        val parsed = withContext(computeDispatcher) { MoeParser.parseThreadDetail(threadRes.html, tid) }
        if (parsed.verifyHash.isNotEmpty()) cachedVerifyHash = parsed.verifyHash
        if (page == 1 && parsed.posts.isNotEmpty()) {
            cache.putDetail(tid, parsed)
        }
        return parsed.verifyHash to parsed.posts.firstOrNull { it.pid == pid }
    }

    suspend fun submitReply(
        tid: String,
        fid: String,
        threadTitle: String,
        content: String,
        verifyHash: String
    ): RepoResult<String> {
        val clean = content.trim()
        if (clean.isEmpty()) return RepoResult.Error("请输入回复内容")

        val effectiveVerify = verifyHash.ifEmpty { cachedVerifyHash }
        val res = network.postForm(
            "https://moeshare.cc/post.php?",
            mapOf(
                "action" to "reply",
                "fid" to fid,
                "tid" to tid,
                "verify" to effectiveVerify,
                "step" to "2",
                "atc_title" to "Re:$threadTitle",
                "atc_content" to clean,
                "atc_usesign" to "1",
                "atc_convert" to "1",
                "atc_autourl" to "1"
            )
        )
        if (res.needsChallenge) return RepoResult.NeedsChallenge(threadUrl(tid, 1))
        val unknown = "未能确认回复结果，请先查看原帖，避免重复提交"
        if (res.statusCode !in 200..299 || res.html.isBlank() || res.error != null) {
            return RepoResult.Error(res.error?.let { "$it。$unknown" } ?: unknown)
        }
        val message = withContext(computeDispatcher) { MoeParser.replyMessage(res.html) }
            ?: return RepoResult.Error(unknown)
        if (!Regex("(?:发帖成功|回复成功|操作完成)[!！。.]*").matches(message)) {
            return RepoResult.Error(message.take(180))
        }
        cache.invalidateThread(tid)
        return RepoResult.Success("回复成功")
    }

    suspend fun loadUserProfile(): RepoResult<UserProfile> {
        val url = "https://moeshare.cc/u.php"
        val res = network.fetchHtml(url)
        if (res.needsChallenge) return RepoResult.NeedsChallenge(url)
        if (res.html.isEmpty()) return RepoResult.Error(res.error ?: "资料同步失败")
        val verify = withContext(computeDispatcher) { MoeParser.extractVerifyHash(res.html) }
        if (verify.isNotEmpty()) cachedVerifyHash = verify
        val profile = withContext(computeDispatcher) { MoeParser.parseUserProfile(res.html) }
        return RepoResult.Success(profile)
    }

    suspend fun loadPreviewForThread(item: ThreadItem): List<String> {
        if (item.isAnnouncement || item.tid.isEmpty()) return emptyList()
        cache.getImages(item.tid)?.let { return it }

        var isOwner = false
        val deferred = inflightTids.getOrPut(item.tid) {
            isOwner = true
            CompletableDeferred()
        }
        return if (isOwner) {
            try {
                forumPreviewSemaphore.withPermit {
                    val res = network.fetchHtml(threadUrl(item.tid, 1))
                    if (res.html.isNotEmpty() && !res.needsChallenge) {
                        val detail = withContext(computeDispatcher) {
                            MoeParser.parseThreadDetail(res.html, item.tid)
                        }
                        if (detail.posts.isNotEmpty()) {
                            cache.putDetail(item.tid, detail)
                            val found = detail.posts.first().images.take(3)
                            cache.putImages(item.tid, found)
                            found
                        } else {
                            cache.markNoImages(item.tid)
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }
                }.also { deferred.complete(it) }
            } catch (c: CancellationException) {
                deferred.cancel(c)
                throw c
            } catch (_: Throwable) {
                deferred.complete(emptyList())
                emptyList()
            } finally {
                inflightTids.remove(item.tid, deferred)
            }
        } else {
            deferred.await()
        }
    }

    fun getCachedImages(tid: String): List<String>? = cache.getImages(tid)

    fun threadUrl(tid: String, page: Int): String =
        if (page <= 1) "https://moeshare.cc/read-htm-tid-$tid.html"
        else "https://moeshare.cc/read-htm-tid-$tid-page-$page.html"

    fun buildPageUrl(baseUrl: String, page: Int): String {
        if (page <= 1) return baseUrl
        val clean = baseUrl.substringBefore("#")
        return if (clean.endsWith(".html")) {
            clean.removeSuffix(".html") + "-page-$page.html"
        } else if (clean.contains("?")) {
            "$clean&page=$page"
        } else {
            "$clean?page=$page"
        }
    }
}
