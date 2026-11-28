package cc.moeshare.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.BuyStatus
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.ThreadDetailResult
import cc.moeshare.app.data.ThreadPreviewCache
import cc.moeshare.app.databinding.ActivityThreadDetailBinding
import cc.moeshare.app.ui.adapters.PostFloorAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ThreadDetailActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_TID = "extra_tid"
        private const val EXTRA_TITLE = "extra_title"

        fun open(ctx: Context, tid: String, title: String) {
            ctx.startActivity(
                Intent(ctx, ThreadDetailActivity::class.java)
                    .putExtra(EXTRA_TID, tid)
                    .putExtra(EXTRA_TITLE, title)
            )
        }
    }

    private lateinit var b: ActivityThreadDetailBinding
    private var tid: String = ""
    private var fid: String = ""
    private var verifyHash: String = ""
    private var currentPage: Int = 1
    private var totalPages: Int = 1

    private val adapter = PostFloorAdapter(
        onImageClick = { imgUrl -> ImageViewerActivity.open(this, imgUrl) },
        onBuyClick = { post -> purchaseFloor(post) },
        onResourceOpenClick = { res -> WebBrowserActivity.open(this, res.url, res.label) }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityThreadDetailBinding.inflate(layoutInflater)
        setContentView(b.root)
        ResponsiveUtils.setupEdgeToEdge(this, b.headerContent, b.bottomBar)

        val basePad = resources.getDimensionPixelSize(R.dimen.page_padding)
        ResponsiveUtils.applyReadableWidthPadding(b.recyclerPosts, basePad)

        tid = intent.getStringExtra(EXTRA_TID) ?: ""
        b.tvTitle.text = intent.getStringExtra(EXTRA_TITLE) ?: "帖子详情"
        b.btnBack.setOnClickListener { finish() }
        b.btnOpenWeb.setOnClickListener {
            WebBrowserActivity.open(this, threadUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeWeb.setOnClickListener {
            WebBrowserActivity.open(this, threadUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeRetry.setOnClickListener { loadThread(currentPage, forceRefresh = true) }

        b.recyclerPosts.layoutManager = LinearLayoutManager(this)
        b.recyclerPosts.adapter = adapter
        b.swipeRefresh.setOnRefreshListener { loadThread(currentPage, forceRefresh = true) }

        b.btnPrevPage.setOnClickListener { if (currentPage > 1) loadThread(currentPage - 1) }
        b.btnNextPage.setOnClickListener { if (currentPage < totalPages) loadThread(currentPage + 1) }
        b.btnQuickReply.setOnClickListener { showReplyDialog() }

        loadThread(1)
    }

    private fun threadUrl(page: Int): String =
        if (page <= 1) "https://moeshare.cc/read-htm-tid-$tid.html"
        else "https://moeshare.cc/read-htm-tid-$tid-page-$page.html"

    private fun loadThread(page: Int, forceRefresh: Boolean = false) {
        if (page == 1 && !forceRefresh) {
            ThreadPreviewCache.getDetail(tid)?.let { cached ->
                applyParsedDetail(cached)
                return
            }
        }

        b.swipeRefresh.isRefreshing = true
        b.cardNotice.visibility = View.GONE
        lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml(threadUrl(page))
            b.swipeRefresh.isRefreshing = false

            if (res.needsChallenge) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = "触发 Cloudflare 验证，请点击「原网页打开 / 登录」完成验证后刷新。"
                return@launch
            }
            if (res.html.isEmpty()) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = res.error ?: "帖子加载失败，请重试或使用原网页打开。"
                return@launch
            }

            val parsed = withContext(Dispatchers.Default) { MoeParser.parseThreadDetail(res.html, tid) }
            if (page == 1 && parsed.posts.isNotEmpty()) {
                ThreadPreviewCache.putDetail(tid, parsed)
            }
            applyParsedDetail(parsed)
        }
    }

    private fun applyParsedDetail(parsed: ThreadDetailResult) {
        if (parsed.title.isNotEmpty()) b.tvTitle.text = parsed.title
        fid = parsed.fid
        verifyHash = parsed.verifyHash
        currentPage = parsed.currentPage
        totalPages = parsed.totalPages

        b.tvPageInfo.text = "$currentPage/$totalPages"
        b.btnPrevPage.isEnabled = currentPage > 1
        b.btnNextPage.isEnabled = currentPage < totalPages

        if (parsed.posts.isEmpty()) {
            b.cardNotice.visibility = View.VISIBLE
            b.tvNoticeText.text = parsed.noticeMessage ?: "暂无可解析的楼层内容，可尝试点击原网页查看。"
        } else {
            b.cardNotice.visibility = View.GONE
        }
        adapter.submitList(parsed.posts)
        b.recyclerPosts.scrollToPosition(0)
    }

    private fun purchaseFloor(post: PostFloor) {
        if (!MoeApp.instance.session.hasLoginCookie()) {
            Toast.makeText(this, "请先登录后再购买下载链接", Toast.LENGTH_SHORT).show()
            WebBrowserActivity.open(this, "https://moeshare.cc/login.php", "登录")
            return
        }
        executeBuy(post, allowRefreshRetry = true)
    }

    private fun executeBuy(post: PostFloor, allowRefreshRetry: Boolean) {
        b.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            var activePost = post
            if (verifyHash.isEmpty()) {
                val refreshed = refreshVerifyAndPost(post.pid)
                if (refreshed != null) activePost = refreshed
            }

            val baseAction = MoeParser.unescapeHtmlUrl(
                activePost.buyActionUrl ?: "https://moeshare.cc/pw_ajax.php?action=buy&tid=$tid&pid=${activePost.pid}"
            )
            val buyUrl = MoeParser.buildBuyUrl(baseAction, verifyHash, System.currentTimeMillis())

            var res = MoeApp.instance.session.fetchHtml(buyUrl)
            if (res.needsChallenge) {
                b.swipeRefresh.isRefreshing = false
                WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "验证并购买")
                return@launch
            }

            var parsed = withContext(Dispatchers.Default) {
                MoeParser.parseBuyResponse(res.html, baseAction)
            }

            // If phpwind reports 非法请求 (stale verifyHash from cache or requires POST), refresh thread state and retry once
            if (parsed.status == BuyStatus.ERROR && parsed.message.contains("非法请求") && allowRefreshRetry) {
                ThreadPreviewCache.invalidate(tid)
                val refreshed = refreshVerifyAndPost(activePost.pid)
                if (refreshed != null) activePost = refreshed
                val freshBase = MoeParser.unescapeHtmlUrl(
                    activePost.buyActionUrl ?: "https://moeshare.cc/pw_ajax.php?action=buy&tid=$tid&pid=${activePost.pid}"
                )
                val freshUrl = MoeParser.buildBuyUrl(freshBase, verifyHash, System.currentTimeMillis())
                res = MoeApp.instance.session.fetchHtml(freshUrl)
                parsed = withContext(Dispatchers.Default) {
                    MoeParser.parseBuyResponse(res.html, freshBase)
                }

                // Fallback: try POST if GET still returns 非法请求
                if (parsed.status == BuyStatus.ERROR && parsed.message.contains("非法请求")) {
                    val postFields = buildMap {
                        put("action", "buy")
                        put("tid", tid)
                        put("pid", activePost.pid)
                        if (verifyHash.isNotEmpty()) put("verify", verifyHash)
                    }
                    res = MoeApp.instance.session.postForm(freshBase, postFields)
                    parsed = withContext(Dispatchers.Default) {
                        MoeParser.parseBuyResponse(res.html, freshBase)
                    }
                }
            }

            b.swipeRefresh.isRefreshing = false
            if (res.needsChallenge) {
                WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "验证并购买")
                return@launch
            }
            if (res.html.isEmpty()) {
                Toast.makeText(this@ThreadDetailActivity, res.error ?: "购买请求失败", Toast.LENGTH_SHORT).show()
                return@launch
            }

            when (parsed.status) {
                BuyStatus.SUCCESS -> {
                    Toast.makeText(this@ThreadDetailActivity, "${parsed.message}，正在刷新下载链接...", Toast.LENGTH_SHORT).show()
                    ThreadPreviewCache.invalidate(tid)
                    loadThread(currentPage, forceRefresh = true)
                }
                BuyStatus.NEEDS_CONFIRM -> {
                    AlertDialog.Builder(this@ThreadDetailActivity)
                        .setTitle("确认购买解锁")
                        .setMessage(parsed.message)
                        .setPositiveButton("确认购买") { _, _ ->
                            confirmPurchase(parsed.formAction, parsed.formFields)
                        }
                        .setNeutralButton("原网页购买") { _, _ ->
                            WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "购买帖子")
                        }
                        .setNegativeButton("取消", null)
                        .show()
                }
                BuyStatus.ERROR -> {
                    AlertDialog.Builder(this@ThreadDetailActivity)
                        .setTitle("购买提示")
                        .setMessage(parsed.message)
                        .setPositiveButton("刷新帖子") { _, _ ->
                            ThreadPreviewCache.invalidate(tid)
                            loadThread(currentPage, forceRefresh = true)
                        }
                        .setNeutralButton("原网页打开") { _, _ ->
                            WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "购买帖子")
                        }
                        .setNegativeButton("关闭", null)
                        .show()
                }
            }
        }
    }

    private suspend fun refreshVerifyAndPost(pid: String): PostFloor? {
        val threadRes = MoeApp.instance.session.fetchHtml(threadUrl(currentPage))
        if (threadRes.html.isEmpty() || threadRes.needsChallenge) return null
        val parsed = withContext(Dispatchers.Default) {
            MoeParser.parseThreadDetail(threadRes.html, tid)
        }
        if (parsed.verifyHash.isNotEmpty()) verifyHash = parsed.verifyHash
        if (parsed.fid.isNotEmpty()) fid = parsed.fid
        if (currentPage == 1 && parsed.posts.isNotEmpty()) {
            ThreadPreviewCache.putDetail(tid, parsed)
        }
        return parsed.posts.firstOrNull { it.pid == pid }
    }

    private fun confirmPurchase(actionUrl: String, fields: Map<String, String>) {
        b.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            val cleanAction = MoeParser.unescapeHtmlUrl(actionUrl)
            val mergedFields = fields.toMutableMap()
            if (verifyHash.isNotEmpty() && mergedFields["verify"].isNullOrEmpty() && !cleanAction.contains("verify=")) {
                mergedFields["verify"] = verifyHash
            }
            val res = MoeApp.instance.session.postForm(cleanAction, mergedFields)
            b.swipeRefresh.isRefreshing = false

            if (res.needsChallenge) {
                WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "验证并购买")
                return@launch
            }
            if (res.html.isEmpty()) {
                Toast.makeText(this@ThreadDetailActivity, res.error ?: "购买确认失败", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val parsed = withContext(Dispatchers.Default) {
                MoeParser.parseBuyResponse(res.html, cleanAction)
            }
            if (parsed.status == BuyStatus.SUCCESS) {
                Toast.makeText(this@ThreadDetailActivity, "购买成功，已解锁下载链接！", Toast.LENGTH_SHORT).show()
                ThreadPreviewCache.invalidate(tid)
                loadThread(currentPage, forceRefresh = true)
            } else {
                AlertDialog.Builder(this@ThreadDetailActivity)
                    .setTitle("购买结果")
                    .setMessage(parsed.message)
                    .setPositiveButton("刷新查看") { _, _ ->
                        ThreadPreviewCache.invalidate(tid)
                        loadThread(currentPage, forceRefresh = true)
                    }
                    .setNeutralButton("原网页购买") { _, _ ->
                        WebBrowserActivity.open(this@ThreadDetailActivity, threadUrl(currentPage), "购买帖子")
                    }
                    .show()
            }
        }
    }

    private fun showReplyDialog() {
        if (!MoeApp.instance.session.hasLoginCookie()) {
            Toast.makeText(this, "请先登录后再回复", Toast.LENGTH_SHORT).show()
            WebBrowserActivity.open(this, "https://moeshare.cc/login.php", "登录")
            return
        }
        val input = EditText(this).apply {
            hint = "输入回复内容..."
            minLines = 3
            setPadding(40, 28, 40, 28)
        }
        AlertDialog.Builder(this)
            .setTitle("快速回复")
            .setView(input)
            .setPositiveButton("发送") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) submitReply(text)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun submitReply(content: String) {
        lifecycleScope.launch {
            val res = MoeApp.instance.session.postForm(
                "https://moeshare.cc/post.php?",
                mapOf(
                    "action" to "reply",
                    "fid" to fid,
                    "tid" to tid,
                    "verify" to verifyHash,
                    "step" to "2",
                    "atc_title" to "Re:${b.tvTitle.text}",
                    "atc_content" to content,
                    "atc_usesign" to "1",
                    "atc_convert" to "1",
                    "atc_autourl" to "1"
                )
            )
            ThreadPreviewCache.invalidate(tid)
            if (res.html.contains("发帖成功") || res.html.contains("操作完成") || res.finalUrl.contains("read")) {
                Toast.makeText(this@ThreadDetailActivity, "回复成功", Toast.LENGTH_SHORT).show()
                loadThread(totalPages, forceRefresh = true)
            } else {
                Toast.makeText(this@ThreadDetailActivity, "已提交，请刷新或前往原网页确认", Toast.LENGTH_SHORT).show()
                loadThread(currentPage, forceRefresh = true)
            }
        }
    }
}
