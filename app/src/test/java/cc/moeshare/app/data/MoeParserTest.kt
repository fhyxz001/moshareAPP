package cc.moeshare.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoeParserTest {

    @Test
    fun parseHome_extractsStatsAndFallbackMangaBoards() {
        val html = """
            <html><head><title>萌享|MoeShare</title></head><body>
            <script>var verifyhash = 'abc123';var winduid = '';var windid = '';</script>
            <ul class="pw_ulC cc">
              <li>今日<em><a href="#">159</a></em></li>
              <li>昨日<em class="b s2">1285</em></li>
              <li>主题<em>299328</em></li>
            </ul>
            <div id="t_8"><div class="h"><h3 class="cateT"><a href="index-htm-m-bbs-cateid-8.html">事务版块</a></h3></div>
            <div class="tTable"><table><tbody id="cate_8">
              <tr class="tr3" id="fid_9">
                <th><h2 class="forumT"><a href="thread-htm-fid-9.html">坛娘相谈室</a></h2><p id="desc_9">各种公告发布</p></th>
                <td class="num"><em>872</em>/35154</td>
                <td class="re"><p><a href="read-htm-tid-386271.html" class="s4">测试标题</a></p><p class="fNum">2026-11-19</p></td>
              </tr>
            </tbody></table></div></div>
            </body></html>
        """.trimIndent()

        val home = MoeParser.parseHome(html)
        assertEquals("159", home.stats.todayPosts)
        assertEquals("1285", home.stats.yesterdayPosts)
        assertEquals(false, home.isLoggedIn)
        assertTrue(home.categories.any { it.id == "1" && it.boards.isNotEmpty() })
        assertTrue(home.categories.any { it.id == "8" && it.boards.first().fid == "9" })
    }

    @Test
    fun parseThreadDetail_extractsFloorAndCloudLink() {
        val html = """
            <html><head><title>测试漫画帖 - 萌享|MoeShare</title></head><body>
            <script>var verifyhash = 'xyz';var winduid = '100';var windid = 'tester';</script>
            <h1 id="subject_tpc" class="read_h1">[汉化] 测试漫画 Vol.1</h1>
            <div class="pages"><b>1</b><a href="read-htm-tid-123-page-2.html">2</a><div class="fl">共2页</div></div>
            <div class="read_t" id="readfloor_tpc">
              <div class="readName b"><a href="u/42">Uploader</a></div>
              <div class="readLevel">级别: Lv.5</div>
              <div class="tipTop"><a class="s2">楼主</a> 发表于: 2026-11-28</div>
              <div class="tpc_content">
                分享链接：<a href="https://pan.baidu.com/s/1abcdefg">https://pan.baidu.com/s/1abcdefg</a> 提取码：m123
                <img src="attachment/Mon_2611/sample.jpg" />
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val detail = MoeParser.parseThreadDetail(html, "123")
        assertTrue(detail.isLoggedIn)
        assertEquals(2, detail.totalPages)
        assertEquals(1, detail.posts.size)
        val post = detail.posts.first()
        assertEquals("Uploader", post.author)
        assertEquals("42", post.uid)
        assertEquals(1, post.images.size)
        assertEquals("https://moeshare.cc/attachment/Mon_2611/sample.jpg", post.images.first())
        assertEquals(1, post.resourceLinks.size)
        assertEquals("百度网盘", post.resourceLinks.first().label)
        assertEquals("m123", post.resourceLinks.first().code)
    }
}
