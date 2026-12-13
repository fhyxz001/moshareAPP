package cc.moeshare.app.data

import java.util.concurrent.ConcurrentHashMap

private class SimpleLruMap<K, V>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: K): V? = map[key]

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun remove(key: K) {
        map.remove(key)
    }

    @Synchronized
    fun clear() {
        map.clear()
    }

    @Synchronized
    fun size(): Int = map.size
}

class MoeCache {
    private val imageCache = SimpleLruMap<String, List<String>>(280)
    private val keywordPosterCache = SimpleLruMap<String, String>(280)
    private val detailCache = SimpleLruMap<String, ThreadDetailResult>(80)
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

    fun invalidateThread(tid: String) {
        detailCache.remove(tid)
        imageCache.remove(tid)
        noImageTids.remove(tid)
    }

    fun clearImagesOnly() {
        imageCache.clear()
        keywordPosterCache.clear()
        noImageTids.clear()
        noImageKeywords.clear()
    }

    fun clearAll() {
        detailCache.clear()
        clearImagesOnly()
    }

    fun statsSummary(): String {
        val total = detailCache.size() + imageCache.size() + keywordPosterCache.size()
        return "$total 项缓存"
    }
}
