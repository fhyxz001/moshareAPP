package cc.moeshare.app.data

import cc.moeshare.app.net.FetchResult
import cc.moeshare.app.net.NetworkClient
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class MoeRepositoryTest {

    private class FakePrefsStore : MoePrefsStore {
        override val settings: StateFlow<UserSettings> = MutableStateFlow(UserSettings())
        val recordedSearch = mutableListOf<String>()
        val recordedHistory = mutableListOf<SavedThreadEntry>()

        override fun addSearchHistory(query: String) {
            recordedSearch.add(query)
        }

        override fun recordReadingHistory(entry: SavedThreadEntry) {
            recordedHistory.add(entry)
        }
    }

    private class FakeNetwork(
        private val onGet: (String) -> FetchResult,
        private val onPost: (String, Map<String, String>) -> FetchResult = { url, _ ->
            FetchResult("", url, 200, false)
        }
    ) : NetworkClient {
        val getUrls = mutableListOf<String>()
        val postCalls = mutableListOf<Pair<String, Map<String, String>>>()

        override suspend fun fetchHtml(url: String): FetchResult {
            getUrls.add(url)
            return onGet(url)
        }

        override suspend fun postForm(url: String, fields: Map<String, String>): FetchResult {
            postCalls.add(url to fields)
            return onPost(url, fields)
        }
    }

    @Test
    fun purchaseFloor_refreshesVerifyAndRetriesOnIllegalRequest() = runTest {
        var buyAttempt = 0
        val net = FakeNetwork(
            onGet = { url ->
                when {
                    url.contains("read-htm-tid-100") -> FetchResult(
                        html = """
                            <html><script>var verifyhash='fresh888';</script>
                            <body><div class="read_t" id="readfloor_tpc"><div class="tpc_content">
                            <a href="pw_ajax.php?action=buy&tid=100&pid=tpc">buy</a>
                            </div></div></body></html>
                        """.trimIndent(),
                        finalUrl = url,
                        statusCode = 200,
                        needsChallenge = false
                    )
                    url.contains("action=buy") -> {
                        buyAttempt++
                        val body = if (buyAttempt == 1) {
                            "<ajax><![CDATA[非法请求]]></ajax>"
                        } else {
                            "<ajax><![CDATA[购买成功!]]></ajax>"
                        }
                        FetchResult(body, url, 200, false)
                    }
                    else -> FetchResult("", url, 404, false)
                }
            }
        )
        val repo = MoeRepository(net, FakePrefsStore(), MoeCache())

        val outcome = repo.purchaseFloor(
            tid = "100",
            pid = "tpc",
            page = 1,
            currentVerifyHash = "stale111",
            buyActionUrl = "https://moeshare.cc/pw_ajax.php?action=buy&tid=100&pid=tpc"
        )

        assertTrue(outcome is PurchaseOutcome.Unlocked)
        assertEquals(2, buyAttempt)
        assertTrue(net.getUrls.any { it.contains("verify=fresh888") })
    }

    @Test
    fun purchaseConfirmationUsesRefreshedVerifyAndPostsOnce() = runTest {
        val action = "https://moeshare.cc/pw_ajax.php?action=buy&tid=100&pid=tpc"
        val net = FakeNetwork(onGet = { url ->
            val html = when {
                "read-htm" in url -> "<script>var uid=1, verifyhash='fresh';</script>"
                "verify=fresh" in url -> """<ajax><![CDATA[<form action="javascript:;" method="post">确认购买？<input name="step" value="2"></form>]]></ajax>"""
                else -> "非法请求"
            }
            FetchResult(html, url, 200, false)
        }, onPost = { url, _ -> FetchResult("购买成功", url, 200, false) })
        val repo = MoeRepository(net, FakePrefsStore(), MoeCache())
        val dialog = repo.purchaseFloor("100", "tpc", 1, "old", action) as PurchaseOutcome.NeedsConfirm
        assertTrue(net.postCalls.isEmpty())
        val result = repo.confirmPurchase("100", dialog.formAction, dialog.formFields, "old", dialog.useGet)
        assertTrue(result is PurchaseOutcome.Unlocked)
        assertEquals(action to mapOf("step" to "2", "verify" to "fresh"), net.postCalls.single())
    }

    @Test
    fun purchaseButtonWaitsForConfirmationAndPreservesServerParameters() = runTest {
        val action = "https://moeshare.cc/job.php?action=buytopic&tid=100&pid=tpc"
        val net = FakeNetwork(onGet = { url ->
            val html = if ("step=2" in url) "积分不足\treload" else
                """<ajax><![CDATA[确定购买？<input type="button" onclick="sendmsg('job.php?action=buytopic&amp;tid=100&amp;pid=tpc&amp;step=2', '', this.id)">]]></ajax>"""
            FetchResult(html, url, 200, false)
        })
        val repo = MoeRepository(net, FakePrefsStore(), MoeCache())
        val dialog = repo.purchaseFloor("100", "tpc", 1, "v1", action) as PurchaseOutcome.NeedsConfirm
        assertEquals(1, net.getUrls.size)
        val result = repo.confirmPurchase("100", dialog.formAction, dialog.formFields, "v1", dialog.useGet)
        assertEquals(PurchaseOutcome.Error("积分不足"), result)
        assertTrue(net.getUrls.last().startsWith("$action&step=2&verify=v1&"))
        assertTrue(net.postCalls.isEmpty())
    }

    @Test
    fun loadPreviewForThread_returnsCachedImagesWithoutNetworkFetch() = runTest {
        val fetchCount = AtomicInteger(0)
        val cache = MoeCache().apply {
            putImages("1", listOf("https://img.moeshare.cc/cover.jpg"))
        }
        val repo = MoeRepository(
            network = FakeNetwork(onGet = { url ->
                fetchCount.incrementAndGet()
                FetchResult("", url, 200, false)
            }),
            prefs = FakePrefsStore(),
            cache = cache
        )

        val t1 = ThreadItem(tid = "1", title = "[汉化] 迷宫饭 Vol.01", url = "")

        val d1 = repo.loadPreviewForThread(t1)
        val d2 = repo.loadPreviewForThread(t1)

        assertEquals(listOf("https://img.moeshare.cc/cover.jpg"), d1)
        assertEquals(listOf("https://img.moeshare.cc/cover.jpg"), d2)
        assertEquals(0, fetchCount.get())
    }

    private fun detailHtml(second: Boolean): String {
        val pid = if (second) "22" else "tpc"
        val name = if (second) "Bob" else "Alice"
        val uid = if (second) 2 else 1
        return """<title>Topic</title><div class="pages"><b>${if (second) 2 else 1}</b></div>
            <div class="read_t" id="readfloor_$pid"><div class="readName"><a href="u/$uid">$name</a></div>
            <div class="tpc_content">Hello<img src="https://img.moeshare.cc/$name.jpg"></div></div>"""
    }

    @Test
    fun historyKeepsOriginalAuthorAndCover() = runTest {
        val prefs = FakePrefsStore()
        val net = FakeNetwork({ url -> FetchResult(detailHtml("page-2" in url), url, 200, false) })
        val repo = MoeRepository(net, prefs, MoeCache())
        repo.loadThreadDetail("1", 1)
        repo.loadThreadDetail("1", 2)
        assertEquals(2, prefs.recordedHistory.size)
        assertEquals("Alice", prefs.recordedHistory.last().author)
        assertEquals("https://img.moeshare.cc/Alice.jpg", prefs.recordedHistory.last().coverUrl)
    }

    @Test
    fun laterPageUsesOriginalForBookmarkAndFilterEvenAfterCacheEviction() = runTest {
        val net = FakeNetwork({ url -> FetchResult(detailHtml("page-2" in url), url, 200, false) })
        val repo = MoeRepository(net, FakePrefsStore(), MoeCache())
        val first = (repo.loadThreadDetail("1", 1) as RepoResult.Success).data
        repo.clearAllCache()
        val second = (repo.loadThreadDetail("1", 2, knownOriginal = first.original) as RepoResult.Success).data
        val original = requireNotNull(second.original)
        val bookmark = original.savedEntry("Board")
        assertEquals("Alice", bookmark.author)
        assertEquals("https://img.moeshare.cc/Alice.jpg", bookmark.coverUrl)
        val reply = second.posts.single()
        assertTrue(!original.matches(reply.copy(author = "Alice")))
        assertTrue(original.matches(reply.copy(uid = "1", author = "Renamed")))
        assertTrue(original.matches(reply.copy(uid = "", author = "Alice")))
        assertTrue(!original.copy(uid = "0", author = "匿名").matches(reply.copy(uid = "0", author = "匿名")))
    }

    @Test
    fun missingOriginalDoesNotOverwriteHistory() = runTest {
        val prefs = FakePrefsStore()
        val net = FakeNetwork({ url -> FetchResult(detailHtml(true), url, 200, false) })
        val repo = MoeRepository(net, prefs, MoeCache())
        repo.loadThreadDetail("1", 2)
        assertTrue(prefs.recordedHistory.isEmpty())
    }

    @Test
    fun rejectedOrUnconfirmedReplyKeepsCache() = runTest {
        val cache = MoeCache()
        cache.putDetail("1", MoeParser.parseThreadDetail(detailHtml(false), "1"))
        for (response in listOf(
            FetchResult("<p>回复失败：内容太短</p>", "post.php", 200, false),
            FetchResult("未知结果", "post.php", 200, false),
            FetchResult("<div class='tpc_content'>回复成功</div>", "read.php?tid=1", 200, false),
            FetchResult("发帖成功", "post.php", 500, false),
            FetchResult("<div class='tip-content'>操作完成失败</div>", "post.php", 200, false)
        )) {
            val net = FakeNetwork({ error("unexpected GET") }, { _, _ -> response })
            val result = MoeRepository(net, FakePrefsStore(), cache).submitReply("1", "2", "Topic", "Hi", "")
            assertTrue(result.toString(), result is RepoResult.Error)
            assertTrue(cache.getDetail("1") != null)
            assertEquals(1, net.postCalls.size)
        }
    }

    @Test
    fun confirmedReplyInvalidatesCache() = runTest {
        val cache = MoeCache()
        cache.putDetail("1", MoeParser.parseThreadDetail(detailHtml(false), "1"))
        val net = FakeNetwork({ error("unexpected GET") }, { url, _ ->
            FetchResult("<div class='tip-content'>回复成功！</div>", url, 200, false)
        })
        val result = MoeRepository(net, FakePrefsStore(), cache).submitReply("1", "2", "Topic", "Hi", "")
        assertEquals(RepoResult.Success("回复成功"), result)
        assertEquals(null, cache.getDetail("1"))
    }

    @Test
    fun search_recordsHistoryAndSubmitsVerifyHash() = runTest {
        val prefs = FakePrefsStore()
        val net = FakeNetwork(
            onGet = { url ->
                FetchResult("<script>var verifyhash='vh999';</script>", url, 200, false)
            },
            onPost = { url, _ ->
                FetchResult(
                    html = """
                        <div id="ajaxtable"><table><tr class="tr3">
                          <td class="subject"><a href="read-htm-tid-77.html" class="subject_t">葬送的芙莉莲</a></td>
                        </tr></table></div>
                    """.trimIndent(),
                    finalUrl = url,
                    statusCode = 200,
                    needsChallenge = false
                )
            }
        )
        val repo = MoeRepository(net, prefs, MoeCache())
        val res = repo.search("芙莉莲", "thread")

        assertTrue(res is RepoResult.Success)
        assertEquals(1, (res as RepoResult.Success).data.items.size)
        assertEquals(listOf("芙莉莲"), prefs.recordedSearch)
        assertEquals("vh999", net.postCalls.first().second["verify"])
    }
}
