package cc.moeshare.app.data

import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap

object ThreadPreviewCache {
    private val imageCache = LruCache<String, List<String>>(240)
    private val keywordPosterCache = LruCache<String, String>(240)
    private val detailCache = LruCache<String, ThreadDetailResult>(60)
    private val noImageTids = ConcurrentHashMap<String, Boolean>()
    private val noImageKeywords = ConcurrentHashMap<String, Boolean>()

    fun getImages(tid: String): List<String>? {
        if (noImageTids.containsKey(tid)) return emptyList()
        return imageCache.get(tid)
    }

    fun putImages(tid: String, images: List<String>) {
        if (images.isEmpty()) {
            noImageTids[tid] = true
        } else {
            noImageTids.remove(tid)
            imageCache.put(tid, images)
        }
    }

    fun getKeywordPoster(keyword: String): String? {
        if (noImageKeywords.containsKey(keyword)) return ""
        return keywordPosterCache.get(keyword)
    }

    fun putKeywordPoster(keyword: String, posterUrl: String?) {
        if (posterUrl.isNullOrBlank()) {
            noImageKeywords[keyword] = true
        } else {
            noImageKeywords.remove(keyword)
            keywordPosterCache.put(keyword, posterUrl)
        }
    }

    fun getDetail(tid: String): ThreadDetailResult? = detailCache.get(tid)

    fun putDetail(tid: String, detail: ThreadDetailResult) {
        detailCache.put(tid, detail)
    }

    fun markNoImages(tid: String) {
        noImageTids[tid] = true
    }

    fun invalidate(tid: String) {
        detailCache.remove(tid)
        imageCache.remove(tid)
        noImageTids.remove(tid)
    }

    fun clearImagesOnly() {
        imageCache.evictAll()
        keywordPosterCache.evictAll()
        noImageTids.clear()
        noImageKeywords.clear()
    }

    fun clearAll() {
        detailCache.evictAll()
        clearImagesOnly()
    }
}
