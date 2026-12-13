package cc.moeshare.app.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Entities
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

object MoeParser {
    const val BASE_URL = "https://moeshare.cc/"

    private val TID_REGEX = Regex("""(?:read-htm-tid-|read\.php\?[^"']*tid=|simple/\?t)(\d+)""")
    private val FID_REGEX = Regex("""(?:thread-htm-fid-|thread\.php\?[^"']*fid=|simple/\?f)(\d+)""")
    private val UID_REGEX = Regex("""(?:u/|uid=)(\d+)""")
    private val WINDID_REGEX = Regex("""var\s+windid\s*=\s*['"]([^'"]*)['"]""")
    private val WINDUID_REGEX = Regex("""var\s+winduid\s*=\s*['"]([^'"]*)['"]""")
    private val VERIFY_REGEX = Regex("""\bverifyhash\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
    private val TOTAL_PAGE_REGEX = Regex("""共\s*(\d+)\s*页""")
    private val SEARCH_COUNTS = Regex("""([\d,]+)\s*条回复\s*-\s*([\d,]+)\s*次浏览""")
    private val BUY_URL_REGEX = Regex("""['"]((?:https://(?:www\.)?moeshare\.cc/|/)?(?:pw_ajax|job)\.php\?[^'"\s)]+)['"]""")
    private val PRICE_HINT_REGEX = Regex("""(?:售[价價]|需要)[：:\s]*([0-9]+\s*(?:[国國][库庫][券卷]|[a-zA-Z\u4e00-\u9fa5]+))""")
    private val CDATA_REGEX = Regex("""<!\[CDATA\[(.*?)]]>""", RegexOption.DOT_MATCHES_ALL)
    private val PAN_URL_REGEX = Regex(
        """https?://(?:pan\.baidu\.com|pan\.quark\.cn|mega\.nz|115\.com|115cdn\.com|mypikpak\.com|www\.aliyundrive\.com|www\.alipan\.com|aliyundrive\.com|alipan\.com|drive\.uc\.cn|cloud\.189\.cn|www\.123pan\.com|123pan\.com|www\.123684\.com|123684\.com|www\.123865\.com|123865\.com|pan\.xunlei\.com|[a-z0-9-]*\.?lanzou[a-z]*\.com|terabox\.com|www\.terabox\.com|1024tera\.com|drive\.google\.com|1drv\.ms|onedrive\.live\.com|gofile\.io|pixeldrain\.com|www\.mediafire\.com)[^\s"'<>)\]}，。；：、（）【】\u4e00-\u9fa5]+""",
        RegexOption.IGNORE_CASE
    )
    private val MAGNET_REGEX = Regex("""magnet:\?xt=urn:btih:[a-zA-Z0-9]+[^\s"'<>)\]}，。；：、（）【】\u4e00-\u9fa5]*""")
    private val CODE_REGEX = Regex(
        """(?:提取码|访问码|(?<!解压)密码|pwd)[：:\s]*([a-zA-Z0-9]{3,8})""",
        RegexOption.IGNORE_CASE
    )
    private val DECOMPRESS_REGEX = Regex(
        """(?:解压密码|解压码)[：:\s]*([^\s"'<>，,。；;]{2,28})""",
        RegexOption.IGNORE_CASE
    )

    fun resolveUrl(href: String): String {
        val trimmed = href.trim()
        if (trimmed.isEmpty()) return BASE_URL
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed.replace("http://moeshare.cc", "https://moeshare.cc")
                .replace("http://www.moeshare.cc", "https://moeshare.cc")
        }
        return BASE_URL + trimmed.trimStart('/')
    }

    fun toRelativePath(url: String): String {
        val abs = resolveUrl(url)
        return when {
            abs.startsWith("https://moeshare.cc") -> abs.removePrefix("https://moeshare.cc").ifEmpty { "/" }
            abs.startsWith("https://www.moeshare.cc") -> abs.removePrefix("https://www.moeshare.cc").ifEmpty { "/" }
            else -> abs
        }
    }

    fun extractTid(url: String): String? = TID_REGEX.find(url)?.groupValues?.getOrNull(1)

    fun extractFid(url: String): String? = FID_REGEX.find(url)?.groupValues?.getOrNull(1)

    fun isCloudflareChallenge(html: String): Boolean {
        return html.contains("Just a moment...", ignoreCase = true) ||
            html.contains("_cf_chl_opt") ||
            html.contains("cf-challenge-running") ||
            html.contains("Enable JavaScript and cookies to continue")
    }

    fun extractAuth(html: String): Pair<String, String> {
        val uid = WINDUID_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val uname = WINDID_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return uid to uname
    }

    fun extractVerifyHash(html: String): String {
        VERIFY_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { return it }
        val doc = Jsoup.parse(html, BASE_URL)
        return doc.selectFirst("input[name=verify]")?.attr("value")?.takeIf { it.isNotEmpty() }
            ?: Regex("""[?&]verify=([a-zA-Z0-9]+)""").find(html)?.groupValues?.getOrNull(1).orEmpty()
    }

    fun parseHome(html: String): HomeData {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, username) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || username.isNotEmpty()

        val statItems = doc.select("ul.pw_ulC li")
        var today = "-"
        var yesterday = "-"
        var topics = "-"
        for (li in statItems) {
            val txt = li.text()
            val num = li.selectFirst("em")?.text()?.trim().orEmpty()
            when {
                txt.startsWith("今日") -> today = num.ifEmpty { "-" }
                txt.startsWith("昨日") -> yesterday = num.ifEmpty { "-" }
                txt.startsWith("主题") -> topics = num.ifEmpty { "-" }
            }
        }
        val onlineHeader = doc.select("div.h:contains(在线用户)").text()
        val onlineCount = Regex("""共\s*(\d+)\s*人在线""").find(onlineHeader)?.groupValues?.getOrNull(1) ?: "-"
        val stats = SiteStats(today, yesterday, topics, onlineCount)

        val announcements = doc.select("#notice0 li a").mapNotNull { a ->
            val href = a.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            ThreadItem(
                tid = tid,
                title = a.text().trim(),
                url = resolveUrl(href),
                isAnnouncement = true
            )
        }.filter { it.title.isNotEmpty() }

        val categories = mutableListOf<BoardCategory>()
        val cateDivs = doc.select("div[id^=\"t_\"]")
        for (cateDiv in cateDivs) {
            val cateId = cateDiv.id().removePrefix("t_")
            val cateTitle = cateDiv.selectFirst(".cateT a, h3 a, h3")?.text()?.trim().orEmpty()
            if (cateTitle.isEmpty()) continue
            val boards = parseBoardRows(cateDiv.select("tbody tr.tr3"))
            if (boards.isNotEmpty()) {
                categories.add(BoardCategory(cateId, cateTitle, boards))
            }
        }

        val hasMangaBoards = categories.any { it.id == "1" && it.boards.isNotEmpty() }
        if (!hasMangaBoards) {
            val fallbackManga = BoardCategory(
                id = "1",
                title = "漫画版块" + if (!isLoggedIn) " (需登录浏览)" else "",
                boards = defaultMangaBoards(!isLoggedIn)
            )
            val existingIdx = categories.indexOfFirst { it.id == "1" }
            if (existingIdx >= 0) {
                categories[existingIdx] = fallbackManga
            } else {
                categories.add(0, fallbackManga)
            }
        }

        if (categories.none { it.id == "8" }) {
            categories.add(
                BoardCategory(
                    id = "8",
                    title = "事务版块",
                    boards = defaultGeneralBoards(!isLoggedIn)
                )
            )
        }

        return HomeData(
            categories = categories,
            stats = stats,
            username = username.ifEmpty { "访客" },
            uid = uid,
            isLoggedIn = isLoggedIn,
            announcements = announcements
        )
    }

    fun defaultCategories(requiresLogin: Boolean): List<BoardCategory> = listOf(
        BoardCategory(
            id = "8",
            title = if (requiresLogin) "事务版块（公开）" else "事务版块",
            boards = defaultGeneralBoards(requiresLogin)
        ),
        BoardCategory(
            id = "1",
            title = "漫画版块" + if (requiresLogin) " (需登录浏览)" else "",
            boards = defaultMangaBoards(requiresLogin)
        )
    )

    private fun defaultGeneralBoards(requiresLogin: Boolean): List<ForumBoard> = listOf(
        ForumBoard("9", "坛娘相谈室", "各种公告发布 / 疑难求助 / 投诉抹布"),
        ForumBoard("16", "自由交流区", "ACG 讨论、水区与后花园", requiresLogin = requiresLogin),
        ForumBoard("7", "万事屋", "求漫、悬赏与互助区", requiresLogin = requiresLogin)
    )

    private fun defaultMangaBoards(requiresLogin: Boolean): List<ForumBoard> = listOf(
        ForumBoard("34", "自制漫画分享区", "中文漫画原创区 · 自扫自制漫画", requiresLogin = requiresLogin),
        ForumBoard("35", "原创自由分享区", "中文漫画原创区 · 自由分享", requiresLogin = requiresLogin),
        ForumBoard("4", "实体首发补档区", "中文实体分流区 · 首发与补档", requiresLogin = requiresLogin),
        ForumBoard("42", "实体二次分流区", "中文实体分流区 · 二次分流", requiresLogin = requiresLogin),
        ForumBoard("22", "繁体中文电子版", "中文电子发布区 · 繁中电子漫画", requiresLogin = requiresLogin),
        ForumBoard("33", "简体中文电子版", "中文电子发布区 · 简中电子漫画", requiresLogin = requiresLogin),
        ForumBoard("46", "原版漫画分享区", "外文综合分享区 · 日/英等原版漫画", requiresLogin = requiresLogin),
        ForumBoard("5", "汉化连载发布区", "汉化连载发布 / 单话汉化合集", requiresLogin = requiresLogin),
        ForumBoard("6", "漫画研讨区", "研讨活动专区 / 漫画职人交流", requiresLogin = requiresLogin)
    )

    private fun parseBoardRows(rows: List<Element>): List<ForumBoard> {
        val list = mutableListOf<ForumBoard>()
        for (tr in rows) {
            val link = tr.selectFirst("h2.forumT a, h2 a, th a[href*=\"fid\"]") ?: continue
            val href = link.attr("href")
            val fid = FID_REGEX.find(href)?.groupValues?.getOrNull(1)
                ?: tr.id().removePrefix("fid_").takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
                ?: continue
            val name = link.text().trim()
            if (name.isEmpty()) continue
            val desc = tr.selectFirst("p[id^=\"desc_\"]")?.text()?.trim().orEmpty()
            val today = tr.selectFirst("h2 span.s2, h2 + span")?.text()?.replace(Regex("[^0-9]"), "").orEmpty()
            val numCell = tr.selectFirst("td.num")?.text()?.trim().orEmpty()
            val reLink = tr.selectFirst("td.re a.s4, td.re p a")
            val lastTitle = reLink?.text()?.trim().orEmpty()
            val lastTime = tr.selectFirst("td.re p.fNum")?.text()?.trim().orEmpty()
            list.add(
                ForumBoard(
                    fid = fid,
                    name = name,
                    description = desc,
                    todayCount = today,
                    topicAndPostCount = numCell,
                    lastPostTitle = lastTitle,
                    lastPostTime = lastTime
                )
            )
        }
        return list
    }

    fun parseThreadList(html: String): ThreadListResult {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, uname) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || uname.isNotEmpty()

        val rawThreadRows = doc.select("#ajaxtable tr.tr3, #threadlist tr.tr3")
        val simpleLinks = doc.select("ul li a[href*=\"simple/?t\"]")
        val subBoards = parseBoardRows(doc.select("div[id^=\"t_\"] tbody tr.tr3, tbody[id^=\"cate_\"] tr.tr3"))

        val notice = detectNoticeMessage(doc)
        if (notice != null && rawThreadRows.isEmpty() && simpleLinks.isEmpty() && subBoards.isEmpty()) {
            return ThreadListResult(
                boardTitle = doc.title().substringBefore(" - ").trim(),
                subBoards = emptyList(),
                topicTypes = emptyList(),
                tabs = emptyList(),
                threads = emptyList(),
                currentPage = 1,
                totalPages = 1,
                isLoggedIn = isLoggedIn,
                noticeMessage = notice
            )
        }

        val boardTitle = doc.selectFirst("#breadCrumb strong a, #breadCrumb a:last-of-type")?.text()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: doc.title().replace("萌享|MoeShare - Powered by phpwind", "").trim()

        val topicTypes = doc.select("div.pw_ulA > ul > li a").map { a ->
            TopicFilter(
                label = a.text().trim(),
                url = resolveUrl(a.attr("href")),
                selected = a.parent()?.hasClass("current") == true
            )
        }

        val tabs = doc.select("div.tabA ul li a").map { a ->
            TopicFilter(
                label = a.text().trim(),
                url = resolveUrl(a.attr("href")),
                selected = a.parent()?.hasClass("current") == true
            )
        }

        val threads = if (rawThreadRows.isNotEmpty()) {
            parseThreadsFromRows(rawThreadRows)
        } else {
            parseSimpleThreads(doc)
        }

        val (curPage, totalPages) = parsePagination(doc)

        return ThreadListResult(
            boardTitle = boardTitle,
            subBoards = subBoards,
            topicTypes = topicTypes,
            tabs = tabs,
            threads = threads,
            currentPage = curPage,
            totalPages = totalPages,
            isLoggedIn = isLoggedIn
        )
    }

    private fun parseSimpleThreads(doc: Document): List<ThreadItem> {
        return doc.select("ul li").mapNotNull { li ->
            val a = li.selectFirst("a[href*=\"simple/?t\"]") ?: return@mapNotNull null
            val href = a.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            val repliesText = li.selectFirst("span.smalltxt")?.text().orEmpty()
            val replies = Regex("""\d+""").find(repliesText)?.value ?: "0"
            ThreadItem(
                tid = tid,
                title = a.text().trim(),
                url = resolveUrl("read-htm-tid-$tid.html"),
                replies = replies
            )
        }
    }

    fun parseSearchResults(html: String): Pair<List<ThreadItem>, String?> {
        val result = parseSearchResultsPage(html)
        return result.items to result.noticeMessage
    }

    fun parseSearchResultsPage(html: String): SearchResult {
        val doc = Jsoup.parse(html, BASE_URL)
        val notice = detectNoticeMessage(doc)
        val rows = doc.select("#ajaxtable tr.tr3, table tr.tr3")
        val items = mutableListOf<ThreadItem>()
        for (entry in doc.select(".dlA dl[id^=search_]")) {
            val link = entry.selectFirst("dt a.tlink[href]") ?: continue
            val href = link.attr("href")
            val tid = extractTid(href) ?: continue
            val title = link.text().trim()
            if (title.isEmpty()) continue
            val counts = SEARCH_COUNTS.find(entry.selectFirst(".num")?.text().orEmpty())?.groupValues
            val author = entry.selectFirst(".author")
            items += ThreadItem(
                tid = tid, title = title, url = resolveUrl(href),
                author = author?.selectFirst("a[href*=u/], a[href*=u.php]")?.text().orEmpty(),
                boardName = author?.selectFirst("a[href*=thread-htm-fid], a[href*=fid=]")?.text().orEmpty(),
                authorDate = author?.selectFirst("cite")?.text().orEmpty(),
                replies = counts?.get(1).orEmpty(), views = counts?.get(2).orEmpty(),
                hasImage = entry.selectFirst(".text")?.text()?.startsWith("img:", ignoreCase = true) == true
            )
        }
        for (tr in rows) {
            val link = tr.selectFirst("a.subject_t")
                ?: tr.selectFirst(
                    "th a[href*=\"read-htm-tid\"], th a[href*=\"read.php\"], td.subject a[href*=\"read-htm-tid\"], td.subject a[href*=\"read.php\"], td a[href*=\"tid=\"]"
                )
                ?: continue
            val href = link.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: continue
            var title = link.text().trim()
            if (title.isEmpty()) continue
            val catTag = tr.selectFirst("a[href*=\"-type-\"]")?.text()?.trim().orEmpty()
            if (catTag.isNotEmpty() && title.startsWith(catTag)) {
                title = title.removePrefix(catTag).trim()
            }
            val boardName = tr.selectFirst("a[href*=\"thread-htm-fid\"], a[href*=\"fid=\"]")?.text()?.trim().orEmpty()
            val author = tr.selectFirst("td.author a, a[href*=\"u.php\"], a[href*=\"u/\"]")?.text()?.trim().orEmpty()
            val numTxt = tr.selectFirst("td.num")?.text()?.trim().orEmpty()
            val replies = numTxt.substringBefore("/").trim().ifEmpty { "0" }
            val views = numTxt.substringAfter("/", "").trim().ifEmpty { "0" }
            val lastTime = tr.select("td.author p, td.f9, td:last-child").lastOrNull()?.text()
                ?.replace("»", "")?.trim().orEmpty()
            val subjectHtml = tr.selectFirst("td.subject")?.html().orEmpty()
            items.add(
                ThreadItem(
                    tid = tid,
                    title = title,
                    url = resolveUrl(href),
                    categoryTag = catTag,
                    author = author,
                    replies = replies,
                    views = views,
                    lastTime = lastTime,
                    boardName = boardName,
                    isDigest = subjectHtml.contains("digest"),
                    hasImage = subjectHtml.contains("file/img.gif")
                )
            )
        }
        val (curPage, totalPages) = parsePagination(doc)
        val pageUrls = parsePageUrls(doc)
        return SearchResult(
            items = items.distinctBy { it.tid },
            currentPage = curPage,
            totalPages = totalPages,
            noticeMessage = if (items.isEmpty()) notice else null,
            pageUrls = pageUrls
        )
    }

    private fun parsePageUrls(doc: Document): Map<Int, String> {
        val pagesDiv = doc.selectFirst("div.pages") ?: return emptyMap()
        val map = mutableMapOf<Int, String>()
        for (a in pagesDiv.select("a[href]")) {
            val href = a.attr("href")
            val pageNum = a.text().trim().toIntOrNull()
                ?: Regex("""[?&]page=(\d+)""").find(href)?.groupValues?.get(1)?.toIntOrNull()
                ?: continue
            if (href.isNotEmpty() && !href.startsWith("javascript:")) {
                map[pageNum] = resolveUrl(href)
            }
        }
        return map
    }

    private fun parseThreadsFromRows(rows: List<Element>): List<ThreadItem> {
        val result = mutableListOf<ThreadItem>()
        for (tr in rows) {
            val subjectTd = tr.selectFirst("td.subject") ?: continue
            val mainLink = subjectTd.selectFirst("a.subject_t")
                ?: subjectTd.selectFirst("a[href*=\"read-htm-tid\"], a[href*=\"tid=\"]")
                ?: continue
            val href = mainLink.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: continue
            val isAnnouncement = tr.selectFirst("td.icon img[src*=\"anc.gif\"]") != null

            val catTag = subjectTd.selectFirst("a[href*=\"-type-\"]")?.text()?.trim().orEmpty()
            var title = mainLink.text().trim()
            if (catTag.isNotEmpty() && title.startsWith(catTag)) {
                title = title.removePrefix(catTag).trim()
            }
            if (title.isEmpty()) continue

            val iconHtml = tr.selectFirst("td.icon")?.html().orEmpty()
            val isSticky = iconHtml.contains("headtopic_")
            val isDigest = subjectTd.html().contains("digest")
            val hasImage = subjectTd.html().contains("file/img.gif")

            val authors = tr.select("td.author")
            val authorTd = authors.getOrNull(0)
            val authorName = authorTd?.selectFirst("a")?.text()?.trim().orEmpty()
            val authorDate = authorTd?.selectFirst("p")?.text()?.trim().orEmpty()

            val numTd = tr.selectFirst("td.num")
            val replies = numTd?.selectFirst("em")?.text()?.trim()
                ?: numTd?.text()?.substringBefore("/")?.trim().orEmpty()
            val views = numTd?.text()?.substringAfter("/", "")?.trim().orEmpty()

            val lastTd = authors.getOrNull(1)
            val lastPoster = lastTd?.selectFirst("a")?.text()?.trim().orEmpty()
            val lastTime = lastTd?.selectFirst("p")?.text()?.replace("»", "")?.trim().orEmpty()

            result.add(
                ThreadItem(
                    tid = tid,
                    title = title,
                    url = resolveUrl(href),
                    categoryTag = catTag,
                    author = authorName,
                    authorDate = authorDate,
                    replies = replies,
                    views = views,
                    lastPoster = lastPoster,
                    lastTime = lastTime,
                    isSticky = isSticky,
                    isDigest = isDigest,
                    hasImage = hasImage,
                    isAnnouncement = isAnnouncement
                )
            )
        }
        return result
    }

    private fun isForumUiIcon(src: String): Boolean {
        val lower = src.lowercase()
        return lower.contains("images/post/smile/") ||
            lower.contains("emotion/") ||
            lower.contains("images/back.gif") ||
            lower.contains("images/wind8black/") ||
            lower.contains("images/pwicon/") ||
            lower.contains("images/stealth.png") ||
            lower.contains("images/post/down.gif") ||
            (lower.endsWith(".gif") && !lower.contains("attachment/") && !lower.startsWith("http"))
    }

    fun unescapeHtmlUrl(raw: String): String {
        return Parser.unescapeEntities(raw, false).trim()
    }

    fun isPurchaseUrl(raw: String, tid: String, pid: String): Boolean {
        val url = raw.toHttpUrlOrNull() ?: return false
        if (url.scheme != "https" || url.port != 443 || url.host !in setOf("moeshare.cc", "www.moeshare.cc")) return false
        if (url.queryParameterValues("tid") != listOf(tid) || url.queryParameterValues("pid") != listOf(pid)) return false
        val action = url.queryParameterValues("action")
        val type = url.queryParameterValues("type")
        return when (url.encodedPath) {
            "/job.php" -> action == listOf("buytopic") && (type.isEmpty() || type == listOf("buy"))
            "/pw_ajax.php" -> action == listOf("buy") && (type.isEmpty() || type == listOf("buy"))
            else -> false
        }
    }

    fun buildBuyUrl(baseAction: String, verifyHash: String, nowTime: Long = System.currentTimeMillis()): String {
        val cleanBase = unescapeHtmlUrl(baseAction)
        val hasQuery = cleanBase.contains("?")
        val baseWithoutHash = cleanBase.substringBefore("#")
        val cleaned = if (verifyHash.isNotEmpty() && baseWithoutHash.contains("verify=")) {
            baseWithoutHash.replace(Regex("""([?&])verify=[^&]*"""), "$1verify=$verifyHash")
        } else {
            baseWithoutHash
        }
        val sep = if (hasQuery) "&" else "?"
        return buildString {
            append(cleaned)
            if (verifyHash.isNotEmpty() && !cleaned.contains("verify=")) {
                append("${sep}verify=$verifyHash&nowtime=$nowTime")
            } else {
                append("${sep}nowtime=$nowTime")
            }
        }
    }

    fun parseThreadDetail(html: String, tid: String): ThreadDetailResult {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, uname) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || uname.isNotEmpty()
        val verifyHash = VERIFY_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
            ?: doc.selectFirst("input[name=verify]")?.attr("value")?.takeIf { it.isNotEmpty() }
            ?: Regex("""[?&]verify=([a-zA-Z0-9]+)""").find(html)?.groupValues?.getOrNull(1).orEmpty()
        val fid = FID_REGEX.find(doc.selectFirst("#breadCrumb a[href*=\"fid\"]")?.attr("href").orEmpty())
            ?.groupValues?.getOrNull(1).orEmpty()

        val notice = detectNoticeMessage(doc)
        val floorElements = doc.select("div.read_t[id^=\"readfloor_\"]")
        if (notice != null && floorElements.isEmpty()) {
            return ThreadDetailResult(
                tid = tid,
                fid = fid,
                title = doc.title().substringBefore(" - ").trim(),
                verifyHash = verifyHash,
                currentPage = 1,
                totalPages = 1,
                posts = emptyList(),
                isLoggedIn = isLoggedIn,
                noticeMessage = notice
            )
        }

        val h1 = doc.selectFirst("h1#subject_tpc")
        val title = h1?.text()?.trim()
            ?: doc.title().substringBefore(" - ").trim()

        val (curPage, totalPages) = parsePagination(doc)

        val posts = floorElements.mapNotNull { floorEl ->
            val pid = floorEl.id().removePrefix("readfloor_")
            val authorEl = floorEl.selectFirst(".readName a")
            val author = authorEl?.text()?.trim().orEmpty().ifEmpty { "匿名" }
            val authorUid = UID_REGEX.find(authorEl?.attr("href").orEmpty())?.groupValues?.getOrNull(1).orEmpty()
            val avatarSrc = floorEl.selectFirst("a.userCard img.pic, .face_img img.pic")?.attr("src").orEmpty()
            val avatarUrl = if (avatarSrc.isNotEmpty()) resolveUrl(avatarSrc) else ""
            val level = floorEl.selectFirst(".readLevel")?.text()?.replace("级别:", "")?.trim().orEmpty()

            val tipTop = floorEl.selectFirst(".tipTop")
            val floorLabel = tipTop?.selectFirst("a.s2")?.text()?.trim().orEmpty().ifEmpty {
                if (pid == "tpc") "楼主" else "#$pid"
            }
            val postTime = tipTop?.select("span[title]")?.firstOrNull {
                it.text().contains("发表于")
            }?.let { span ->
                span.attr("title").ifEmpty { span.text().removePrefix("发表于:").trim() }
            } ?: tipTop?.text()?.let {
                Regex("""发表于:\s*([^\s]+)""").find(it)?.groupValues?.getOrNull(1)
            }.orEmpty()

            val contentEl = floorEl.selectFirst(".tpc_content") ?: return@mapNotNull null
            val contentCopy = contentEl.clone()
            contentCopy.select("script, style").remove()

            val images = mutableListOf<String>()
            for (img in contentCopy.select("img")) {
                val src = img.attr("src")
                    .ifEmpty { img.attr("data-src") }
                    .ifEmpty { img.attr("data-original") }
                    .ifEmpty { img.attr("file") }
                if (src.isNotEmpty()) {
                    val abs = resolveUrl(src)
                    img.attr("src", abs)
                    if (!isForumUiIcon(src)) {
                        images.add(abs)
                        img.remove() // Display content images in the rich gallery strip instead of broken TextView inline spans
                    }
                }
            }
            for (a in contentCopy.select("a")) {
                val href = a.attr("href")
                if (href.isNotEmpty() && !href.startsWith("javascript:")) {
                    a.attr("href", resolveUrl(href))
                }
            }

            // phpwind renders the record link first and repeats the buy link in the placeholder.
            val controls = contentCopy.select("a[href*=buy], [onclick*=buy]").mapNotNull { el ->
                val raw = el.attr("href").takeUnless { it.isBlank() || it == "#" || it.startsWith("javascript:", true) }
                    ?: BUY_URL_REGEX.find(el.attr("onclick"))?.groupValues?.get(1) ?: return@mapNotNull null
                val url = resolveUrl(unescapeHtmlUrl(raw))
                if (isPurchaseUrl(url, tid, pid)) el to url else null
            }
            val buyActionUrl = controls.firstOrNull()?.second
            val prices = controls.flatMap { (el, _) ->
                PRICE_HINT_REGEX.findAll(el.parent()?.text().orEmpty()).toList()
            }
            val salePrices = prices.filter { it.value.startsWith("售") }
            val payHint = (salePrices.firstOrNull() ?: prices.firstOrNull())?.groupValues?.get(1).orEmpty()
            val isFreePurchase = salePrices.isNotEmpty() && salePrices.all {
                FREE_TREASURY_PRICE.matches(it.groupValues[1])
            }
            for ((el, _) in controls) {
                val quote = el.closest("blockquote, .blockquote, .tips")
                if (quote != null && quote.text().contains("购买后") && quote.select("a[href]").size <= 1) {
                    quote.remove()
                } else el.remove()
            }

            val attachLinks = floorEl.select("a[href*=\"job.php?action=download\"], a.down[href]")
            val resourceLinks = extractResourceLinks(contentCopy, attachLinks)
            val plainText = contentCopy.text().trim()
            val segments = buildContentSegments(contentCopy)

            PostFloor(
                pid = pid,
                author = author,
                uid = authorUid,
                avatarUrl = avatarUrl,
                level = level,
                floorLabel = floorLabel,
                postTime = postTime,
                contentHtml = contentCopy.html(),
                plainText = plainText,
                images = images.distinct(),
                resourceLinks = resourceLinks,
                hasPayWall = buyActionUrl != null,
                payHint = payHint,
                isFreePurchase = isFreePurchase,
                buyActionUrl = buyActionUrl,
                segments = segments
            )
        }

        return ThreadDetailResult(
            tid = tid,
            fid = fid,
            title = title,
            verifyHash = verifyHash,
            currentPage = curPage,
            totalPages = totalPages,
            posts = posts,
            isLoggedIn = isLoggedIn,
            original = (posts.firstOrNull { it.pid == "tpc" }
                ?: posts.firstOrNull { it.floorLabel == "楼主" })?.let {
                ThreadMetadata(tid, title, it.uid, it.author, it.images.firstOrNull().orEmpty())
            }
        )
    }

    private fun buildContentSegments(contentCopy: Element): List<PostContentSegment> {
        val segments = mutableListOf<PostContentSegment>()
        val htmlBuf = StringBuilder()

        fun flushHtml() {
            val h = htmlBuf.toString().trim()
            if (h.isNotEmpty() && Jsoup.parseBodyFragment(h).text().isNotBlank()) {
                segments.add(PostContentSegment.HtmlText(h))
            }
            htmlBuf.clear()
        }

        fun collect(node: Node) {
            when (node) {
                is TextNode -> {
                    val t = node.text()
                    if (t.isNotBlank()) {
                        htmlBuf.append(Entities.escape(t))
                    }
                }
                is Element -> {
                    val isQuoteEl = node.tagName().equals("blockquote", ignoreCase = true) ||
                        node.hasClass("blockquote") ||
                        node.hasClass("quote") ||
                        node.tagName().equals("fieldset", ignoreCase = true)

                    if (isQuoteEl) {
                        val qText = node.text().trim()
                        flushHtml()
                        if (qText.isNotEmpty()) {
                            segments.add(PostContentSegment.Quote(qText, isPaywallHint = false))
                        }
                    } else if (node.selectFirst("blockquote, .blockquote, .quote, fieldset") != null) {
                        for (child in node.childNodes()) {
                            collect(child)
                        }
                    } else {
                        htmlBuf.append(node.outerHtml())
                    }
                }
            }
        }

        for (node in contentCopy.childNodes()) {
            collect(node)
        }
        flushHtml()
        return segments
    }

    private val FREE_TREASURY_PRICE = Regex("""0[\s\u00a0]*[国國][库庫][券卷]""")

    internal fun canConfirmFreePurchase(prompt: BuyResponse): Boolean {
        val url = prompt.formAction.toHttpUrlOrNull() ?: return false
        val priceKeys = setOf("price", "cost", "money", "amount", "fee", "sellprice")
        if (prompt.formFields.any { (k, v) -> k.lowercase() in priceKeys && v != "0" } ||
            url.queryParameterNames.any { k -> k.lowercase() in priceKeys && url.queryParameterValues(k).any { it != "0" } }) return false
        val remaining = FREE_TREASURY_PRICE.replace(prompt.message, "")
        // Accept a standard yes/no prompt or an explicit zero price, never a second amount.
        if (remaining.any { it.isDigit() } || Regex("国库|國庫|[Mm][BDbd]|积分|金钱|余额|元").containsMatchIn(remaining)) return false
        return remaining != prompt.message || Regex("""(?:确认|确定|是否)(?:要)?购买(?:此帖|本帖)?(?:隐藏)?(?:内容)?[？?。!！\s]*""").matches(remaining)
    }

    private fun isBuySuccess(message: String) = message.equals("ok", ignoreCase = true) ||
        message.equals("success", ignoreCase = true) ||
        listOf("购买成功", "成功购买", "已经购买", "已购买", "操作完成", "操作成功").any { it in message }

    fun parseBuyResponse(raw: String, fallbackAction: String): BuyResponse {
        val inner = CDATA_REGEX.find(raw)?.groupValues?.getOrNull(1) ?: run {
            val ajax = if (raw.contains("<ajax>")) Jsoup.parse(raw, "", Parser.xmlParser()).selectFirst("ajax") else null
            if (ajax != null && ajax.childrenSize() == 0) ajax.wholeText() else raw
        }
        if (!inner.contains('<')) {
            val parts = inner.split('\t')
            val msg = parts.firstOrNull()?.trim().orEmpty()
            val action = parts.getOrNull(1)?.trim().orEmpty()
            val isSuccess = isBuySuccess(msg) || (action == "reload" && msg.isBlank())
            return if (isSuccess) {
                BuyResponse(BuyStatus.SUCCESS, msg.ifEmpty { "购买成功" })
            } else {
                BuyResponse(BuyStatus.ERROR, msg.ifEmpty { "购买失败，请检查积分或前往原网页确认" })
            }
        }

        val doc = Jsoup.parse(inner, BASE_URL)
        if (doc.selectFirst(".read_t, input[type=password]") != null) {
            return BuyResponse(BuyStatus.ERROR, "请刷新帖子查看购买状态，或打开原网页确认登录状态")
        }
        val form = doc.selectFirst("form[action*=action=buy], form:has(input[name=action][value^=buy])")
            ?: doc.selectFirst("form:not([action]), form[action=''], form[action^=javascript:], form[action='#']")
        val control = (form ?: doc.body()).select("[onclick], a[href], form[onsubmit]").firstNotNullOfOrNull { el ->
            val script = el.attr("onsubmit").ifBlank { el.attr("onclick") }.ifBlank { el.attr("href") }
            val url = BUY_URL_REGEX.find(script)?.groupValues?.get(1)
                ?: el.attr("href").takeIf { it.contains("action=buy") } ?: return@firstNotNullOfOrNull null
            val resolved = resolveUrl(unescapeHtmlUrl(url))
            val parsed = resolved.toHttpUrlOrNull() ?: return@firstNotNullOfOrNull null
            if (parsed.queryParameter("action") !in setOf("buytopic", "buy") || "record" in parsed.queryParameterValues("type")) {
                return@firstNotNullOfOrNull null
            }
            resolved to !script.contains("ajax.send", ignoreCase = true)
        }
        if (form != null || control != null) {
            val formUrl = form?.attr("action").orEmpty().trim()
            val action = control?.first ?: when {
                formUrl.isBlank() || formUrl == "#" || formUrl.startsWith("javascript:", true) -> fallbackAction
                formUrl.startsWith("?") -> fallbackAction.substringBefore('?') + formUrl
                else -> resolveUrl(unescapeHtmlUrl(formUrl))
            }
            val target = action.toHttpUrlOrNull()
            if (target == null || target.scheme != "https" || target.port != 443 || target.host !in setOf("moeshare.cc", "www.moeshare.cc") ||
                target.encodedPath !in setOf("/pw_ajax.php", "/job.php")) {
                return BuyResponse(BuyStatus.ERROR, "无法识别购买地址，请前往原网页确认")
            }
            val fields = mutableMapOf<String, String>()
            for (input in (form ?: doc.body()).select("input[name]:not([disabled])")) {
                val name = input.attr("name")
                val type = input.attr("type").lowercase()
                if (type == "submit" || type == "button" || type == "reset" || type == "image" || name.isEmpty()) continue
                if ((type == "radio" || type == "checkbox") && !input.hasAttr("checked")) continue
                fields[name] = input.attr("value")
            }
            // Some forms only supply step; the identifiers are on the original purchase URL.
            val original = fallbackAction.toHttpUrlOrNull()
            for (key in listOf("action", "tid", "pid")) {
                val expected = original?.queryParameter(key) ?: continue
                val supplied = target.queryParameterValues(key) + listOfNotNull(fields[key])
                if (supplied.any { it != expected }) {
                    return BuyResponse(BuyStatus.ERROR, "购买目标与当前楼层不一致，请刷新帖子")
                }
                if (supplied.isEmpty()) fields[key] = expected
            }
            val expectedAction = if (target.encodedPath == "/job.php") "buytopic" else "buy"
            if ((fields["action"] ?: target.queryParameter("action")) != expectedAction ||
                "record" in target.queryParameterValues("type") || fields["type"] == "record") {
                return BuyResponse(BuyStatus.ERROR, "无法识别购买操作，请前往原网页确认")
            }
            val useGet = form?.attr("method")?.equals("get", true) ?: (control?.second == true)
            if (form != null && "step" !in fields && target.queryParameter("step") == null) fields["step"] = "2"
            val promptText = doc.body().text().trim().ifEmpty { "确认购买此帖隐藏内容？" }
            return BuyResponse(
                status = BuyStatus.NEEDS_CONFIRM,
                message = promptText,
                formAction = action,
                formFields = fields,
                useGet = useGet
            )
        }

        val text = doc.body().text().trim()
        val isSuccess = isBuySuccess(text)
        return if (isSuccess) {
            BuyResponse(BuyStatus.SUCCESS, text.ifEmpty { "购买成功" })
        } else {
            BuyResponse(BuyStatus.ERROR, text.ifEmpty { "购买失败，请检查积分或前往原网页确认" })
        }
    }

    private fun extractResourceLinks(contentEl: Element, extraAttachLinks: List<Element>): List<ResourceLink> {
        val text = contentEl.text()
        val urls = linkedMapOf<String, String>() // url -> anchor text hint

        contentEl.select("a[href]").forEach { a ->
            val h = a.attr("href")
            if (PAN_URL_REGEX.containsMatchIn(h) || MAGNET_REGEX.containsMatchIn(h) || h.contains("job.php?action=download")) {
                urls.putIfAbsent(h, a.text().trim())
            }
        }
        extraAttachLinks.forEach { a ->
            val h = a.attr("href")
            if (h.isNotEmpty()) urls.putIfAbsent(resolveUrl(h), a.text().trim())
        }
        PAN_URL_REGEX.findAll(text).forEach {
            val clean = it.value.trimEnd(')', ']', '}', '，', '。', '；', ',', ';')
            urls.putIfAbsent(clean, clean)
        }
        MAGNET_REGEX.findAll(text).forEach {
            val clean = it.value.trimEnd(')', ']', '}', '，', '。', '；', ',', ';')
            urls.putIfAbsent(clean, clean)
        }

        val globalCode = CODE_REGEX.find(text)?.groupValues?.getOrNull(1).orEmpty()
        val globalDecompress = DECOMPRESS_REGEX.find(text)?.groupValues?.getOrNull(1).orEmpty()
        val cloudLinkCount = urls.keys.count { !it.contains("job.php?action=download") }

        return urls.entries.map { (u, hintText) ->
            val isAttach = u.contains("job.php?action=download")
            val type = classifyResourceType(u, isAttach)

            val localWindow = if (!isAttach) {
                val anchorIdx = text.indexOf(u).takeIf { it >= 0 }
                    ?: hintText.takeIf { it.length >= 4 }?.let { text.indexOf(it) }
                    ?: -1
                if (anchorIdx >= 0) {
                    val start = anchorIdx
                    val end = minOf(text.length, anchorIdx + maxOf(u.length, hintText.length) + 88)
                    text.substring(start, end)
                } else ""
            } else ""

            val localCode = if (localWindow.isNotEmpty()) {
                CODE_REGEX.find(localWindow)?.groupValues?.getOrNull(1).orEmpty()
            } else ""

            val resolvedCode = when {
                isAttach -> ""
                localCode.isNotEmpty() -> localCode
                cloudLinkCount == 1 -> globalCode
                else -> ""
            }

            val localDecompress = if (localWindow.isNotEmpty()) {
                DECOMPRESS_REGEX.find(localWindow)?.groupValues?.getOrNull(1).orEmpty()
            } else ""
            val resolvedDecompress = if (isAttach) "" else localDecompress.ifEmpty { globalDecompress }

            ResourceLink(
                label = type.displayName,
                url = u,
                code = resolvedCode,
                isForumAttachment = isAttach,
                type = type,
                extractPassword = resolvedDecompress
            )
        }
    }

    private fun classifyResourceType(url: String, isAttach: Boolean): ResourceType {
        if (isAttach) return ResourceType.ATTACHMENT
        val lower = url.lowercase()
        return when {
            lower.contains("pan.baidu.com") -> ResourceType.BAIDU
            lower.contains("quark.cn") -> ResourceType.QUARK
            lower.contains("115.com") || lower.contains("115cdn.com") -> ResourceType.PAN115
            lower.contains("pikpak") -> ResourceType.PIKPAK
            lower.contains("mega.nz") -> ResourceType.MEGA
            lower.contains("alipan") || lower.contains("aliyundrive") -> ResourceType.ALIYUN
            lower.contains("lanzou") -> ResourceType.LANZOU
            lower.contains("123pan") || lower.contains("123684") || lower.contains("123865") -> ResourceType.PAN123
            lower.contains("drive.uc.cn") -> ResourceType.UC
            lower.contains("cloud.189.cn") -> ResourceType.CLOUD189
            lower.contains("xunlei.com") -> ResourceType.XUNLEI
            lower.contains("drive.google.com") -> ResourceType.GOOGLE_DRIVE
            lower.contains("1drv.ms") || lower.contains("onedrive") -> ResourceType.ONEDRIVE
            lower.startsWith("magnet:") -> ResourceType.MAGNET
            else -> ResourceType.OTHER
        }
    }

    private fun parsePagination(doc: Document): Pair<Int, Int> {
        val pagesDiv = doc.selectFirst("div.pages") ?: return 1 to 1
        val cur = pagesDiv.selectFirst("b")?.text()?.trim()?.toIntOrNull() ?: 1
        val totalFromText = TOTAL_PAGE_REGEX.find(pagesDiv.text())?.groupValues?.getOrNull(1)?.toIntOrNull()
        val maxLink = pagesDiv.select("a").mapNotNull {
            it.text().trim().toIntOrNull()
        }.maxOrNull() ?: cur
        return cur to maxOf(cur, totalFromText ?: maxLink)
    }

    fun parseUserProfile(html: String): UserProfile {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, uname) = extractAuth(html)
        if (uid.isEmpty() && uname.isEmpty()) {
            return UserProfile(isLoggedIn = false)
        }
        val text = doc.body().text()
        fun extractStat(label: String): String {
            val m = Regex("""$label[：:\s]*([0-9.]+(?:\s*小时)?)""").find(text)
            return m?.groupValues?.getOrNull(1)?.trim() ?: "-"
        }
        val avatar = doc.selectFirst("img[src*=\"attachment/upload/\"], .user_face img, .face_img img, img.pic")?.attr("src")
            ?.let { resolveUrl(it) }.orEmpty()
        val group = doc.selectFirst(".u_info li:contains(用户组), .user_group")?.text()
            ?.substringAfter(":")?.substringAfter("：")?.trim().orEmpty()

        return UserProfile(
            isLoggedIn = true,
            username = uname.ifEmpty { "会员 #$uid" },
            uid = uid,
            avatarUrl = avatar,
            userGroup = group,
            mb = extractStat("MB"),
            md = extractStat("MD"),
            activeScore = extractStat("活跃度"),
            treasury = extractStat("国库券"),
            yqbd = extractStat("YQBD"),
            postCount = extractStat("发帖"),
            onlineHours = extractStat("在线时间"),
            checkInDays = extractStat("本月打卡")
        )
    }

    internal fun replyMessage(html: String): String? {
        val doc = Jsoup.parse(html, BASE_URL)
        // A redirected thread can contain arbitrary text, including success messages in replies.
        if (doc.selectFirst(".read_t, .tpc_content, textarea") != null) return null
        val notice = doc.selectFirst(".tip-content")?.text()?.trim()
        if (notice != null) return notice.takeIf { it.isNotBlank() }
        val text = doc.body().text().trim()
        return text.takeIf {
            it.length in 1..180 && (it.startsWith("回复") || it.startsWith("发帖") || it.startsWith("操作"))
        }
    }

    private fun detectNoticeMessage(doc: Document): String? {
        if (doc.title().startsWith("提示信息")) {
            val content = doc.selectFirst(".tip-content")?.text()?.trim()
            if (!content.isNullOrEmpty()) return content.take(180)
            return "需要登录或暂无权限访问此页面"
        }
        return null
    }
}
