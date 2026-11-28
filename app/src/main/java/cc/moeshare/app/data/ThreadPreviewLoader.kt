package cc.moeshare.app.data

import cc.moeshare.app.MoeApp
import cc.moeshare.app.net.BangumiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class ThreadPreviewLoader(
    private val scope: CoroutineScope,
    private val onPreviewReady: (tid: String, images: List<String>) -> Unit
) {
    private var currentJob: Job? = null
    private val bangumiSemaphore = Semaphore(6)
    private val forumSemaphore = Semaphore(3)

    fun startForThreads(threads: List<ThreadItem>) {
        currentJob?.cancel()
        val candidates = threads
            .filter { !it.isAnnouncement && it.tid.isNotEmpty() }
            .take(60)

        val session = MoeApp.instance.session
        val useBangumi = session.isBangumiCoverEnabled()
        val apiBase = session.getBangumiApiBase()
        val token = session.getBangumiToken()

        currentJob = scope.launch {
            val inflightKeywords = ConcurrentHashMap<String, Deferred<String?>>()

            for (item in candidates) {
                val cached = ThreadPreviewCache.getImages(item.tid)
                if (cached != null) {
                    onPreviewReady(item.tid, cached)
                    continue
                }

                if (useBangumi) {
                    val keyword = BangumiClient.extractSearchKeyword(item.title)
                    val cachedPoster = if (keyword.isNotEmpty()) {
                        ThreadPreviewCache.getKeywordPoster(keyword)
                    } else {
                        ""
                    }
                    if (cachedPoster != null) {
                        val imgs = if (cachedPoster.isNotBlank()) listOf(cachedPoster) else emptyList()
                        ThreadPreviewCache.putImages(item.tid, imgs)
                        onPreviewReady(item.tid, imgs)
                        continue
                    }

                    launch {
                        val deferred = inflightKeywords.getOrPut(keyword) {
                            async {
                                bangumiSemaphore.withPermit {
                                    BangumiClient.searchBookPoster(keyword, apiBase, token).also { url ->
                                        ThreadPreviewCache.putKeywordPoster(keyword, url)
                                    }
                                }
                            }
                        }
                        val poster = deferred.await()
                        val imgs = if (!poster.isNullOrBlank()) listOf(poster) else emptyList()
                        ThreadPreviewCache.putImages(item.tid, imgs)
                        withContext(Dispatchers.Main) {
                            onPreviewReady(item.tid, imgs)
                        }
                    }
                } else {
                    launch {
                        val imgs = forumSemaphore.withPermit {
                            val res = session.fetchHtml("https://moeshare.cc/read-htm-tid-${item.tid}.html")
                            if (res.html.isNotEmpty() && !res.needsChallenge) {
                                val detail = withContext(Dispatchers.Default) {
                                    MoeParser.parseThreadDetail(res.html, item.tid)
                                }
                                if (detail.posts.isNotEmpty()) {
                                    ThreadPreviewCache.putDetail(item.tid, detail)
                                    val found = detail.posts.first().images.take(3)
                                    ThreadPreviewCache.putImages(item.tid, found)
                                    found
                                } else {
                                    ThreadPreviewCache.markNoImages(item.tid)
                                    emptyList()
                                }
                            } else {
                                emptyList()
                            }
                        }
                        withContext(Dispatchers.Main) {
                            onPreviewReady(item.tid, imgs)
                        }
                    }
                }
            }
        }
    }

    fun cancel() {
        currentJob?.cancel()
    }
}
