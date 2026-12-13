package cc.moeshare.app.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BangumiClientTest {

    @Test
    fun extractSearchKeyword_stripsForumTagsVolumesAndHosts() {
        assertEquals(
            "葬送的芙莉莲",
            BangumiClient.extractSearchKeyword("[汉化] [自扫] 葬送的芙莉莲 Vol.01-12 [百度/夸克]")
        )
        assertEquals(
            "迷宫饭",
            BangumiClient.extractSearchKeyword("[简体中文] 迷宫饭 全14卷完结 [PDF]")
        )
        assertEquals(
            "电锯人",
            BangumiClient.extractSearchKeyword("【日文原版】电锯人 第1-15卷 (完结)")
        )
        assertEquals(
            "测试漫画",
            BangumiClient.extractSearchKeyword("[汉化] [测试漫画]")
        )
    }

    @Test
    fun normalizeApiBase_handlesSchemeAndTrailingSlashes() {
        assertEquals("https://api.bgm.tv", BangumiClient.normalizeApiBase(""))
        assertEquals("https://api.bgm.tv", BangumiClient.normalizeApiBase("https://api.bgm.tv/"))
        assertEquals("https://bgm.example.com", BangumiClient.normalizeApiBase("bgm.example.com/"))
        assertEquals("http://localhost:8080", BangumiClient.normalizeApiBase("http://localhost:8080/"))
    }

    @Test
    fun parsePosterUrls_selectsBestHttpsImage() {
        val v0Json = """
            {
              "data": [
                {
                  "id": 123,
                  "images": {
                    "small": "http://lain.bgm.tv/pic/cover/s/12.jpg",
                    "common": "http://lain.bgm.tv/pic/cover/c/12.jpg"
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("https://lain.bgm.tv/pic/cover/c/12.jpg", BangumiClient.parseV0PosterUrl(v0Json))

        val legacyJson = """
            {
              "list": [
                {
                  "images": {
                    "medium": "https://lain.bgm.tv/pic/cover/m/99.jpg"
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("https://lain.bgm.tv/pic/cover/m/99.jpg", BangumiClient.parseLegacyPosterUrl(legacyJson))
        assertNull(BangumiClient.parseV0PosterUrl(""))
    }
}
