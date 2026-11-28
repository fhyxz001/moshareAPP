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
import cc.moeshare.app.data.MoeParser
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
        onBuyOrWebClick = {
            WebBrowserActivity.open(this, threadUrl(currentPage), "购买 / 查看完整帖子")
        }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityThreadDetailBinding.inflate(layoutInflater)
        setContentView(b.root)

        tid = intent.getStringExtra(EXTRA_TID) ?: ""
        b.tvTitle.text = intent.getStringExtra(EXTRA_TITLE) ?: "帖子详情"
        b.btnBack.setOnClickListener { finish() }
        b.btnOpenWeb.setOnClickListener {
            WebBrowserActivity.open(this, threadUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeWeb.setOnClickListener {
            WebBrowserActivity.open(this, threadUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeRetry.setOnClickListener { loadThread(currentPage) }

        b.recyclerPosts.layoutManager = LinearLayoutManager(this)
        b.recyclerPosts.adapter = adapter
        b.swipeRefresh.setOnRefreshListener { loadThread(currentPage) }

        b.btnPrevPage.setOnClickListener { if (currentPage > 1) loadThread(currentPage - 1) }
        b.btnNextPage.setOnClickListener { if (currentPage < totalPages) loadThread(currentPage + 1) }
        b.btnQuickReply.setOnClickListener { showReplyDialog() }

        loadThread(1)
    }

    private fun threadUrl(page: Int): String =
        if (page <= 1) "https://moeshare.cc/read-htm-tid-$tid.html"
        else "https://moeshare.cc/read-htm-tid-$tid-page-$page.html"

    private fun loadThread(page: Int) {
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
            }
            adapter.submitList(parsed.posts)
            b.recyclerPosts.scrollToPosition(0)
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
            if (res.html.contains("发帖成功") || res.html.contains("操作完成") || res.finalUrl.contains("read")) {
                Toast.makeText(this@ThreadDetailActivity, "回复成功", Toast.LENGTH_SHORT).show()
                loadThread(totalPages)
            } else {
                Toast.makeText(this@ThreadDetailActivity, "已提交，请刷新或前往原网页确认", Toast.LENGTH_SHORT).show()
                loadThread(currentPage)
            }
        }
    }
}
