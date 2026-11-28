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
    fun parseThreadList_handlesDivAjaxtableAndUnquotedAttrs() {
        val html = """
            <html><head><title>坛娘相谈室 - 萌享|MoeShare - Powered by phpwind</title></head><body>
            <div id="breadCrumb"><a href="thread-htm-fid-9.html">坛娘相谈室</a></div>
            <div class="tabA"><ul class="cc"><li class="current"><a href="thread-htm-fid-9.html#tabA">全部</a></li></ul></div>
            <div id="ajaxtable">
              <div class="pw_ulA"><ul><li><a href="thread-htm-fid-9-type-103.html">疑难询问</a></li></ul></div>
              <table width="100%"><tbody id="threadlist">
                <tr class="tr3">
                  <td class="icon tac"><img src="images/wind8black/file/headtopic_3.gif" /></td>
                  <td class="subject" id="td_4">
                    <a href="thread-htm-fid-9-type-103.html">[疑难询问]</a>
                    <a href="read-htm-tid-4.html" class="subject_t f14">[初心者必读] 积分系统指南</a>
                  </td>
                  <td class="author"><a href="u/2">Maple</a><p>2010-10-12</p></td>
                  <td class="num"><em>1475</em>/322101</td>
                  <td class="author"><a href="u.php?username=test">test</a><p>10-27</p></td>
                </tr>
                <tr class="tr3">
                  <td class="icon tac"></td>
                  <td class="subject"><a href="read.php?tid=386271">没有subject_t类的帖子</a></td>
                  <td class="author"><a href="u/10">user10</a><p>2026-07-05</p></td>
                  <td class="num"><em>22</em>/1200</td>
                  <td class="author"><a href="u/10">user10</a><p>11-28</p></td>
                </tr>
              </tbody></table>
            </div>
            <div class="pages"><b>1</b><a href="thread-htm-fid-9-page-2.html">2</a><div class="fl">共22页</div></div>
            </body></html>
        """.trimIndent()

        val result = MoeParser.parseThreadList(html)
        assertEquals(2, result.threads.size)
        assertEquals("4", result.threads[0].tid)
        assertTrue(result.threads[0].isSticky)
        assertEquals("[疑难询问]", result.threads[0].categoryTag)
        assertEquals("386271", result.threads[1].tid)
        assertEquals(22, result.totalPages)
    }

    @Test
    fun parseThreadList_supportsSimpleHtmlFallback() {
        val html = """
            <html><head><title>坛娘相谈室</title></head><body>
            <ul>
              <li><a href="simple/?t4.html">[初心者必读] 指南</a> <span class="smalltxt">(1475 回复)</span></li>
              <li><a href="simple/?t386271.html">问题请教</a> <span class="smalltxt">(22 回复)</span></li>
            </ul>
            </body></html>
        """.trimIndent()

        val result = MoeParser.parseThreadList(html)
        assertEquals(2, result.threads.size)
        assertEquals("4", result.threads[0].tid)
        assertEquals("1475", result.threads[0].replies)
    }

    @Test
    fun parseThreadDetail_extractsFloorImagesPaywallAndCloudLink() {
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
                <img src="images/back.gif" />
                <img src="images/post/smile/default/1.gif" />
                <img src="attachment/Mon_2611/sample.jpg" />
                <blockquote class="blockquote">本部分内容设定了隐藏,需要购买后才能查看,当前售价: 2 MB
                  <input type="button" value="购买" onclick="sendmsg('pw_ajax.php?action=buy&tid=123&pid=tpc', '', this.id)" />
                </blockquote>
                分享链接：<a href="https://pan.baidu.com/s/1abcdefg">https://pan.baidu.com/s/1abcdefg</a> 提取码：m123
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
        assertTrue(post.hasPayWall)
        assertEquals("2 MB", post.payHint)
        assertEquals("https://moeshare.cc/pw_ajax.php?action=buy&tid=123&pid=tpc", post.buyActionUrl)
        assertEquals(1, post.resourceLinks.size)
        assertEquals("百度网盘", post.resourceLinks.first().label)
        assertEquals("m123", post.resourceLinks.first().code)
    }

    @Test
    fun parseBuyResponse_handlesConfirmFormAndSuccessXml() {
        val confirmXml = """
            <?xml version="1.0" encoding="utf-8"?><ajax><![CDATA[
            <form action="pw_ajax.php?action=buy&tid=123&pid=tpc" method="post">
              <input type="hidden" name="step" value="2" />
              <input type="hidden" name="verify" value="xyz" />
              确定花 2 MB 购买此帖内容？
            </form>
            ]]></ajax>
        """.trimIndent()
        val confirm = MoeParser.parseBuyResponse(confirmXml, "https://moeshare.cc/pw_ajax.php?action=buy")
        assertEquals(BuyStatus.NEEDS_CONFIRM, confirm.status)
        assertEquals("2", confirm.formFields["step"])
        assertEquals("xyz", confirm.formFields["verify"])

        val okXml = """<?xml version="1.0" encoding="utf-8"?><ajax><![CDATA[购买成功!]]></ajax>"""
        val ok = MoeParser.parseBuyResponse(okXml, "")
        assertEquals(BuyStatus.SUCCESS, ok.status)
    }

    @Test
    fun parseThreadDetail_unescapesBuyUrlInJavascriptHrefAndBuildsCleanUrl() {
        val html = """
            <html><head><script>var verifyhash = "v999";</script></head><body>
            <div class="read_t" id="readfloor_tpc">
              <div class="readName b"><a href="u/1">Author</a></div>
              <div class="tpc_content">
                <blockquote class="blockquote">本部分内容需要购买后才能查看,当前售价: 3 MB
                  <a href="javascript:;" onclick="sendmsg('pw_ajax.php?action=buy&amp;tid=555&amp;pid=tpc', '', this.id)">[购买]</a>
                </blockquote>
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val detail = MoeParser.parseThreadDetail(html, "555")
        assertEquals("v999", detail.verifyHash)
        val post = detail.posts.first()
        assertEquals("https://moeshare.cc/pw_ajax.php?action=buy&tid=555&pid=tpc", post.buyActionUrl)
        val built = MoeParser.buildBuyUrl(post.buyActionUrl!!, detail.verifyHash, 123456789L)
        assertEquals(
            "https://moeshare.cc/pw_ajax.php?action=buy&tid=555&pid=tpc&verify=v999&nowtime=123456789",
            built
        )
    }
}
