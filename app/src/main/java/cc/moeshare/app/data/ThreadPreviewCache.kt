package cc.moeshare.app.data

import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap

object ThreadPreviewCache {
    private val imageCache = LruCache<String, List<String>>(240)
    private val detailCache = LruCache<String, ThreadDetailResult>(60)
    private val noImageTids = ConcurrentHashMap<String, Boolean>()

    fun getImages(tid: String): List<String>? {
        if (noImageTids.containsKey(tid)) return emptyList()
        return imageCache.get(tid)
    }

    fun getDetail(tid: String): ThreadDetailResult? = detailCache.get(tid)

    fun putDetail(tid: String, detail: ThreadDetailResult) {
        detailCache.put(tid, detail)
        val firstImgs = detail.posts.firstOrNull()?.images.orEmpty().take(3)
        if (firstImgs.isEmpty()) {
            noImageTids[tid] = true
        } else {
            noImageTids.remove(tid)
            imageCache.put(tid, firstImgs)
        }
    }

    fun markNoImages(tid: String) {
        noImageTids[tid] = true
    }

    fun invalidate(tid: String) {
        detailCache.remove(tid)
        imageCache.remove(tid)
        noImageTids.remove(tid)
    }

    fun clearAll() {
        detailCache.evictAll()
        imageCache.evictAll()
        noImageTids.clear()
    }
}
