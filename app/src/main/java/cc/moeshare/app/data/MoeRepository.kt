package cc.moeshare.app.data

import cc.moeshare.app.net.BangumiClient
import cc.moeshare.app.net.NetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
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
        val formFields: Map<String, String>
    ) : PurchaseOutcome()
    data class NeedsChallenge(val targetUrl: String) : PurchaseOutcome()
    data class Error(val message: String) : PurchaseOutcome()
}

class MoeRepository(
    private val network: NetworkClient,
    private val prefs: MoePrefsStore,
    private val cache: MoeCache,
    private val posterLookup: suspend (keyword: String, apiBase: String, token: String) -> String? =
        { kw, base, tok -> BangumiClient.searchBookPoster(kw, base, tok) },
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    private val bangumiSemaphore = Semaphore(4)
    private val forumPreviewSemaphore = Semaphore(2)
    private val inflightKeywords = ConcurrentHashMap<String, CompletableDeferred<String?>>()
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
        boardNameHint: String = ""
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
        if (page == 1 && parsed.posts.isNotEmpty()) {
            cache.putDetail(tid, parsed)
            val imgs = parsed.posts.first().images.take(3)
            if (imgs.isNotEmpty()) cache.putImages(tid, imgs)
        }
        recordHistory(parsed, boardNameHint)
        return RepoResult.Success(parsed)
    }

    private fun recordHistory(detail: ThreadDetailResult, boardNameHint: String) {
        if (detail.title.isBlank()) return
        val firstPost = detail.posts.firstOrNull()
        prefs.recordReadingHistory(
            SavedThreadEntry(
                tid = detail.tid,
                title = detail.title,
                boardName = boardNameHint,
                author = firstPost?.author.orEmpty(),
                coverUrl = firstPost?.images?.firstOrNull().orEmpty(),
                savedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun purchaseFloor(
        tid: String,
        pid: String,
        page: Int,
        currentVerifyHash: String,
        buyActionUrl: String?
    ): PurchaseOutcome {
        var verify = currentVerifyHash.ifEmpty { cachedVerifyHash }
        var activeUrl = buyActionUrl

        if (verify.isEmpty()) {
            val refreshed = refreshVerifyAndPost(tid, page, pid)
            if (refreshed != null) {
                verify = refreshed.first
                activeUrl = refreshed.second?.buyActionUrl ?: activeUrl
            }
        }

        val baseAction = MoeParser.unescapeHtmlUrl(
            activeUrl ?: "https://moeshare.cc/pw_ajax.php?action=buy&tid=$tid&pid=$pid"
        )
        val buyUrl = MoeParser.buildBuyUrl(baseAction, verify, System.currentTimeMillis())

        var res = network.fetchHtml(buyUrl)
        if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(threadUrl(tid, page))

        var parsed = withContext(computeDispatcher) {
            MoeParser.parseBuyResponse(res.html, baseAction)
        }

        if (parsed.status == BuyStatus.ERROR && parsed.message.contains("非法请求")) {
            cache.invalidateThread(tid)
            val refreshed = refreshVerifyAndPost(tid, page, pid)
            if (refreshed != null) {
                verify = refreshed.first.ifEmpty { verify }
                activeUrl = refreshed.second?.buyActionUrl ?: activeUrl
            }
            val freshBase = MoeParser.unescapeHtmlUrl(
                activeUrl ?: "https://moeshare.cc/pw_ajax.php?action=buy&tid=$tid&pid=$pid"
            )
            val freshUrl = MoeParser.buildBuyUrl(freshBase, verify, System.currentTimeMillis())
            res = network.fetchHtml(freshUrl)
            if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(threadUrl(tid, page))
            parsed = withContext(computeDispatcher) {
                MoeParser.parseBuyResponse(res.html, freshBase)
            }

            if (parsed.status == BuyStatus.ERROR && parsed.message.contains("非法请求")) {
                val postFields = buildMap {
                    put("action", "buy")
                    put("tid", tid)
                    put("pid", pid)
                    if (verify.isNotEmpty()) put("verify", verify)
                }
                res = network.postForm(freshBase, postFields)
                if (res.needsChallenge) return PurchaseOutcome.NeedsChallenge(threadUrl(tid, page))
                parsed = withContext(computeDispatcher) {
                    MoeParser.parseBuyResponse(res.html, freshBase)
                }
            }
        }

        if (res.html.isEmpty()) {
            return PurchaseOutcome.Error(res.error ?: "购买请求失败")
        }

        return when (parsed.status) {
            BuyStatus.SUCCESS -> {
                cache.invalidateThread(tid)
                PurchaseOutcome.Unlocked(parsed.message)
            }
            BuyStatus.NEEDS_CONFIRM -> PurchaseOutcome.NeedsConfirm(
                message = parsed.message,
                formAction = parsed.formAction,
                formFields = parsed.formFields
            )
            BuyStatus.ERROR -> PurchaseOutcome.Error(parsed.message)
        }
    }

    suspend fun confirmPurchase(
        tid: String,
        actionUrl: String,
        fields: Map<String, String>,
        verifyHash: String
    ): PurchaseOutcome {
        val cleanAction = MoeParser.unescapeHtmlUrl(actionUrl)
        val mergedFields = fields.toMutableMap()
        val effectiveVerify = verifyHash.ifEmpty { cachedVerifyHash }
        if (effectiveVerify.isNotEmpty() && mergedFields["verify"].isNullOrEmpty() && !cleanAction.contains("verify=")) {
            mergedFields["verify"] = effectiveVerify
        }
        val res = network.postForm(cleanAction, mergedFields)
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
        cache.invalidateThread(tid)

        return if (res.html.contains("发帖成功") || res.html.contains("操作完成") || res.finalUrl.contains("read")) {
            RepoResult.Success("回复成功")
        } else if (res.html.isEmpty()) {
            RepoResult.Error(res.error ?: "回复提交失败")
        } else {
            RepoResult.Success("已提交，正在刷新楼层")
        }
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

        val settings = prefs.settings.value
        if (settings.bangumiEnabled) {
            val keyword = BangumiClient.extractSearchKeyword(item.title)
            if (keyword.isBlank()) {
                cache.markNoImages(item.tid)
                return emptyList()
            }
            cache.getKeywordPoster(keyword)?.let { cachedPoster ->
                val imgs = if (cachedPoster.isNotBlank()) listOf(cachedPoster) else emptyList()
                cache.putImages(item.tid, imgs)
                return imgs
            }

            var isOwner = false
            val deferred = inflightKeywords.getOrPut(keyword) {
                isOwner = true
                CompletableDeferred()
            }
            val poster = if (isOwner) {
                try {
                    bangumiSemaphore.withPermit {
                        posterLookup(keyword, settings.bangumiApiBase, settings.bangumiToken)
                    }.also { result ->
                        cache.putKeywordPoster(keyword, result)
                        deferred.complete(result)
                    }
                } catch (c: CancellationException) {
                    deferred.cancel(c)
                    throw c
                } catch (_: Throwable) {
                    deferred.complete(null)
                    null
                } finally {
                    inflightKeywords.remove(keyword, deferred)
                }
            } else {
                deferred.await()
            }
            val imgs = if (!poster.isNullOrBlank()) listOf(poster) else emptyList()
            cache.putImages(item.tid, imgs)
            return imgs
        } else {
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
