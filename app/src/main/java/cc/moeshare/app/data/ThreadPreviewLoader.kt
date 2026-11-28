package cc.moeshare.app.data

import cc.moeshare.app.MoeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class ThreadPreviewLoader(
    private val scope: CoroutineScope,
    private val onPreviewReady: (tid: String, images: List<String>) -> Unit
) {
    private var currentJob: Job? = null
    private val semaphore = Semaphore(4)

    fun startForThreads(threads: List<ThreadItem>) {
        currentJob?.cancel()
        val candidates = threads
            .filter { !it.isAnnouncement && it.tid.isNotEmpty() }
            .sortedByDescending { it.hasImage }
            .take(60)

        currentJob = scope.launch {
            for (item in candidates) {
                val cached = ThreadPreviewCache.getImages(item.tid)
                if (cached != null) {
                    onPreviewReady(item.tid, cached)
                    continue
                }
                launch {
                    val imgs = semaphore.withPermit {
                        val res = MoeApp.instance.session.fetchHtml("https://moeshare.cc/read-htm-tid-${item.tid}.html")
                        if (res.html.isNotEmpty() && !res.needsChallenge) {
                            val detail = withContext(Dispatchers.Default) {
                                MoeParser.parseThreadDetail(res.html, item.tid)
                            }
                            if (detail.posts.isNotEmpty()) {
                                ThreadPreviewCache.putDetail(item.tid, detail)
                                detail.posts.first().images.take(3)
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

    fun cancel() {
        currentJob?.cancel()
    }
}
