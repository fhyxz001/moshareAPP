package cc.moeshare.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

object MoeParser {
    const val BASE_URL = "https://moeshare.cc/"

    private val TID_REGEX = Regex("""(?:read-htm-tid-|read\.php\?[^"']*tid=|simple/\?t)(\d+)""")
    private val FID_REGEX = Regex("""(?:thread-htm-fid-|thread\.php\?[^"']*fid=|simple/\?f)(\d+)""")
    private val UID_REGEX = Regex("""(?:u/|uid=)(\d+)""")
    private val WINDID_REGEX = Regex("""var\s+windid\s*=\s*'([^']*)'""")
    private val WINDUID_REGEX = Regex("""var\s+winduid\s*=\s*'([^']*)'""")
    private val VERIFY_REGEX = Regex("""var\s+verifyhash\s*=\s*'([^']*)'""")
    private val TOTAL_PAGE_REGEX = Regex("""共\s*(\d+)\s*页""")
    private val PAN_URL_REGEX = Regex("""https?://(?:pan\.baidu\.com|pan\.quark\.cn|mega\.nz|115\.com|115cdn\.com|mypikpak\.com|www\.aliyundrive\.com|www\.alipan\.com|drive\.uc\.cn|cloud\.189\.cn)[^\s"'<>]+""")
    private val MAGNET_REGEX = Regex("""magnet:\?xt=urn:btih:[a-zA-Z0-9]+[^\s"'<>]*""")
    private val CODE_REGEX = Regex("""(?:提取码|密码|访问码|pwd)[：:\s]*([a-zA-Z0-9]{3,8})""", RegexOption.IGNORE_CASE)

    fun resolveUrl(href: String): String {
        val trimmed = href.trim()
        if (trimmed.isEmpty()) return BASE_URL
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed.replace("http://moeshare.cc", "https://moeshare.cc")
                .replace("http://www.moeshare.cc", "https://moeshare.cc")
        }
        return BASE_URL + trimmed.trimStart('/')
    }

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

    fun parseHome(html: String): HomeData {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, username) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || username.isNotEmpty()

        // Parse site stats
        val statItems = doc.select("ul.pw_ulC li")
        var today = "-"
        var yesterday = "-"
        var topics = "-"
        for (li in statItems) {
            val txt = li.text()
            val num = li.selectFirst("em")?.text()?.trim().orEmpty()
            when {
                txt.startsWith("今日") -> today = num
                txt.startsWith("昨日") -> yesterday = num
                txt.startsWith("主题") -> topics = num
            }
        }
        val onlineHeader = doc.select("div.h:contains(在线用户)").text()
        val onlineCount = Regex("""共\s*(\d+)\s*人在线""").find(onlineHeader)?.groupValues?.getOrNull(1) ?: "-"
        val stats = SiteStats(today, yesterday, topics, onlineCount)

        // Announcements
        val announcements = doc.select("#notice0 li a").mapNotNull { a ->
            val href = a.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            ThreadItem(
                tid = tid,
                title = a.text().trim(),
                url = resolveUrl(href),
                isAnnouncement = true
            )
        }

        // Parse categories from main index
        val categories = mutableListOf<BoardCategory>()
        val cateDivs = doc.select("div[id^=t_]")
        for (cateDiv in cateDivs) {
            val cateId = cateDiv.id().removePrefix("t_")
            val cateTitle = cateDiv.selectFirst(".cateT a, h3 a, h3")?.text()?.trim().orEmpty()
            if (cateTitle.isEmpty()) continue
            val boards = parseBoardRows(cateDiv.select("tbody tr.tr3"))
            if (boards.isNotEmpty()) {
                categories.add(BoardCategory(cateId, cateTitle, boards))
            }
        }

        // If manga category (t_1) was empty because user isn't logged in yet, provide known board shortcuts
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

        // Ensure 事务版块 exists even on partial pages
        if (categories.none { it.id == "8" }) {
            categories.add(
                BoardCategory(
                    id = "8",
                    title = "事务版块",
                    boards = listOf(
                        ForumBoard("9", "坛娘相谈室", "各种公告发布 / 疑难求助 / 投诉抹布"),
                        ForumBoard("16", "自由交流区", "ACG 讨论、水区与后花园", requiresLogin = !isLoggedIn),
                        ForumBoard("7", "万事屋", "求漫、悬赏与互助区", requiresLogin = !isLoggedIn)
                    )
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

    private fun parseBoardRows(rows: List<Element>): List<ForumBoard> {
        val list = mutableListOf<ForumBoard>()
        for (tr in rows) {
            val link = tr.selectFirst("h2.forumT a, h2 a") ?: continue
            val href = link.attr("href")
            val fid = FID_REGEX.find(href)?.groupValues?.getOrNull(1)
                ?: tr.id().removePrefix("fid_").takeIf { it.all(Char::isDigit) }
                ?: continue
            val name = link.text().trim()
            val desc = tr.selectFirst("p[id^=desc_]")?.text()?.trim().orEmpty()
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

    private fun defaultMangaBoards(requiresLogin: Boolean): List<ForumBoard> = listOf(
        ForumBoard("2", "中文漫画原创区", "自制漫画分享 / 原创自由分享 / 原创内部", requiresLogin = requiresLogin),
        ForumBoard("41", "中文实体分流区", "实体首发补档 / 二次分流 / 自由分流", requiresLogin = requiresLogin),
        ForumBoard("37", "中文电子发布区", "繁体中文电子版 / 简体中文电子版 / 内部", requiresLogin = requiresLogin),
        ForumBoard("3", "外文综合分享区", "原版漫画与外文综合资源", requiresLogin = requiresLogin),
        ForumBoard("5", "汉化连载发布区", "汉化连载 / 单话汉化合集", requiresLogin = requiresLogin),
        ForumBoard("6", "漫画研讨区", "研讨活动 / 漫画职人交流", requiresLogin = requiresLogin)
    )

    fun parseThreadList(html: String): ThreadListResult {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, uname) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || uname.isNotEmpty()

        // Detect phpwind notice/login prompt page
        val notice = detectNoticeMessage(doc)
        if (notice != null && doc.select("table#ajaxtable tr.tr3").isEmpty()) {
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

        // Sub-boards inside a category board (e.g., fid=2 has 34, 35, 13)
        val subBoards = parseBoardRows(doc.select("div[id^=t_] tbody tr.tr3"))

        // Topic types
        val topicTypes = doc.select("div.pw_ulA > ul > li a").map { a ->
            TopicFilter(
                label = a.text().trim(),
                url = resolveUrl(a.attr("href")),
                selected = a.parent()?.hasClass("current") == true
            )
        }

        // Tabs (全部 / 精华 / 投票)
        val tabs = doc.select("div.tabA ul li a").map { a ->
            TopicFilter(
                label = a.text().trim(),
                url = resolveUrl(a.attr("href")),
                selected = a.parent()?.hasClass("current") == true
            )
        }

        val threads = parseThreadsFromRows(doc.select("table#ajaxtable tr.tr3"))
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

    fun parseSearchResults(html: String): Pair<List<ThreadItem>, String?> {
        val doc = Jsoup.parse(html, BASE_URL)
        val notice = detectNoticeMessage(doc)
        val rows = doc.select("table tr.tr3")
        val items = mutableListOf<ThreadItem>()
        for (tr in rows) {
            val link = tr.selectFirst("a.subject_t, th a[href*=read], td.subject a[href*=read], td a[href*=tid]") ?: continue
            val href = link.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: continue
            val title = link.text().trim()
            if (title.isEmpty()) continue
            val boardName = tr.selectFirst("a[href*=thread-htm-fid], a[href*=fid=]")?.text()?.trim().orEmpty()
            val author = tr.selectFirst("td.author a, a[href*=u.php], a[href*=u/]")?.text()?.trim().orEmpty()
            val numTxt = tr.selectFirst("td.num")?.text()?.trim().orEmpty()
            val replies = numTxt.substringBefore("/").trim().ifEmpty { "0" }
            val views = numTxt.substringAfter("/", "").trim().ifEmpty { "0" }
            val lastTime = tr.select("td.author p, td.f9, td:last-child").lastOrNull()?.text()?.trim().orEmpty()
            items.add(
                ThreadItem(
                    tid = tid,
                    title = title,
                    url = resolveUrl(href),
                    author = author,
                    replies = replies,
                    views = views,
                    lastTime = lastTime,
                    boardName = boardName
                )
            )
        }
        return items to (if (items.isEmpty()) notice else null)
    }

    private fun parseThreadsFromRows(rows: List<Element>): List<ThreadItem> {
        val result = mutableListOf<ThreadItem>()
        for (tr in rows) {
            val subjectTd = tr.selectFirst("td.subject") ?: continue
            val mainLink = subjectTd.selectFirst("a.subject_t")
                ?: subjectTd.selectFirst("a[href*=read-htm-tid], a[href*=tid=]")
                ?: continue
            val href = mainLink.attr("href")
            val tid = TID_REGEX.find(href)?.groupValues?.getOrNull(1) ?: continue
            val isAnnouncement = tr.selectFirst("td.icon img[src*=anc.gif]") != null

            // Check optional category prefix like [疑难询问] before subject_t
            val catTag = subjectTd.selectFirst("a[href*=-type-]")?.text()?.trim().orEmpty()
            var title = mainLink.text().trim()
            if (catTag.isNotEmpty() && title.startsWith(catTag)) {
                title = title.removePrefix(catTag).trim()
            }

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

    fun parseThreadDetail(html: String, tid: String): ThreadDetailResult {
        val doc = Jsoup.parse(html, BASE_URL)
        val (uid, uname) = extractAuth(html)
        val isLoggedIn = uid.isNotEmpty() || uname.isNotEmpty()
        val verifyHash = VERIFY_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val fid = FID_REGEX.find(doc.selectFirst("#breadCrumb a[href*=fid]")?.attr("href").orEmpty())
            ?.groupValues?.getOrNull(1).orEmpty()

        val notice = detectNoticeMessage(doc)
        val floorElements = doc.select("div.read_t[id^=readfloor_]")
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

            // Clean up inline scripts/ads inside tpc_content
            val contentCopy = contentEl.clone()
            contentCopy.select("script, style").remove()

            // Fix relative image and link URLs
            val images = mutableListOf<String>()
            for (img in contentCopy.select("img")) {
                val src = img.attr("src").ifEmpty { img.attr("data-src") }
                if (src.isNotEmpty()) {
                    val abs = resolveUrl(src)
                    img.attr("src", abs)
                    if (!src.contains("images/post/smile/") && !src.contains("emotion/") && !abs.endsWith(".gif", true)) {
                        images.add(abs)
                    } else if (src.contains("attachment/") || src.contains("http")) {
                        if (!src.contains("images/post/smile/")) images.add(abs)
                    }
                }
            }
            for (a in contentCopy.select("a")) {
                val href = a.attr("href")
                if (href.isNotEmpty() && !href.startsWith("javascript:")) {
                    a.attr("href", resolveUrl(href))
                }
            }

            // Detect paywall / hidden sale block
            val payLink = contentCopy.selectFirst("a[href*=pw_ajax.php][href*=buy], a[onclick*=buy]")
            val hasPayWall = payLink != null ||
                contentCopy.select(".blockquote").any { it.text().contains("售价") || it.text().contains("购买此帖") }

            val plainText = contentCopy.text().trim()
            val resourceLinks = extractResourceLinks(contentCopy)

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
                hasPayWall = hasPayWall,
                buyActionUrl = payLink?.attr("href")?.takeIf { it.isNotEmpty() }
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
            isLoggedIn = isLoggedIn
        )
    }

    private fun extractResourceLinks(contentEl: Element): List<ResourceLink> {
        val text = contentEl.text()
        val urls = mutableSetOf<String>()
        contentEl.select("a[href]").forEach { a ->
            val h = a.attr("href")
            if (PAN_URL_REGEX.containsMatchIn(h) || MAGNET_REGEX.containsMatchIn(h)) {
                urls.add(h)
            }
        }
        PAN_URL_REGEX.findAll(text).forEach { urls.add(it.value) }
        MAGNET_REGEX.findAll(text).forEach { urls.add(it.value) }

        val code = CODE_REGEX.find(text)?.groupValues?.getOrNull(1).orEmpty()
        return urls.map { u ->
            val label = when {
                u.contains("baidu") -> "百度网盘"
                u.contains("quark") -> "夸克网盘"
                u.contains("115") -> "115网盘"
                u.contains("pikpak", true) -> "PikPak"
                u.contains("mega.nz") -> "MEGA"
                u.contains("ali", true) -> "阿里云盘"
                u.startsWith("magnet:") -> "磁力链接"
                else -> "分享链接"
            }
            ResourceLink(label = label, url = u, code = code)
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
        val avatar = doc.selectFirst("img[src*=attachment/upload/], .user_face img")?.attr("src")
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

    private fun detectNoticeMessage(doc: Document): String? {
        if (doc.title().startsWith("提示信息")) {
            val content = doc.selectFirst(".tip-content")?.text()?.trim()
            if (!content.isNullOrEmpty()) return content.take(180)
            return "需要登录或暂无权限访问此页面"
        }
        return null
    }
}
