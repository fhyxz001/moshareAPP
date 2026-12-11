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
    fun loadPreviewForThread_deduplicatesBangumiLookupForSameKeyword() = runTest {
        val lookupCount = AtomicInteger(0)
        val repo = MoeRepository(
            network = FakeNetwork(onGet = { FetchResult("", it, 200, false) }),
            prefs = FakePrefsStore(),
            cache = MoeCache(),
            posterLookup = { kw, _, _ ->
                lookupCount.incrementAndGet()
                "https://lain.bgm.tv/$kw.jpg"
            }
        )

        val t1 = ThreadItem(tid = "1", title = "[汉化] 迷宫饭 Vol.01", url = "")
        val t2 = ThreadItem(tid = "2", title = "[自扫] 迷宫饭 Vol.02", url = "")

        val d1 = async { repo.loadPreviewForThread(t1) }
        val d2 = async { repo.loadPreviewForThread(t2) }

        assertEquals(listOf("https://lain.bgm.tv/迷宫饭.jpg"), d1.await())
        assertEquals(listOf("https://lain.bgm.tv/迷宫饭.jpg"), d2.await())
        assertEquals(1, lookupCount.get())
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
