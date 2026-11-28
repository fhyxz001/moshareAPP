package cc.moeshare.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cc.moeshare.app.MoeApp
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.TopicFilter
import cc.moeshare.app.databinding.ActivityThreadListBinding
import cc.moeshare.app.ui.adapters.ThreadAdapter
import com.google.android.material.chip.Chip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ThreadListActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_FID = "extra_fid"
        private const val EXTRA_TITLE = "extra_title"

        fun open(ctx: Context, fid: String, title: String) {
            ctx.startActivity(
                Intent(ctx, ThreadListActivity::class.java)
                    .putExtra(EXTRA_FID, fid)
                    .putExtra(EXTRA_TITLE, title)
            )
        }
    }

    private lateinit var b: ActivityThreadListBinding
    private var fid: String = "9"
    private var currentPage: Int = 1
    private var totalPages: Int = 1
    private var currentBaseUrl: String = ""

    private val adapter = ThreadAdapter { item ->
        ThreadDetailActivity.open(this, item.tid, item.title)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityThreadListBinding.inflate(layoutInflater)
        setContentView(b.root)

        fid = intent.getStringExtra(EXTRA_FID) ?: "9"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "版块"
        currentBaseUrl = "https://moeshare.cc/thread-htm-fid-$fid.html"

        b.tvTitle.text = title
        b.btnBack.setOnClickListener { finish() }
        b.btnOpenWeb.setOnClickListener {
            WebBrowserActivity.open(this, currentBaseUrl, b.tvTitle.text.toString())
        }
        b.btnNoticeWeb.setOnClickListener {
            WebBrowserActivity.open(this, "https://moeshare.cc/login.php", "登录 / 过盾验证")
        }

        b.recyclerThreads.layoutManager = LinearLayoutManager(this)
        b.recyclerThreads.adapter = adapter
        b.swipeRefresh.setOnRefreshListener { loadPage(currentPage) }

        b.btnPrevPage.setOnClickListener {
            if (currentPage > 1) loadPage(currentPage - 1)
        }
        b.btnNextPage.setOnClickListener {
            if (currentPage < totalPages) loadPage(currentPage + 1)
        }

        loadPage(1)
    }

    private fun buildPageUrl(page: Int): String {
        if (page <= 1) return currentBaseUrl
        val clean = currentBaseUrl.substringBefore("#")
        return if (clean.endsWith(".html")) {
            clean.removeSuffix(".html") + "-page-$page.html"
        } else {
            "$clean&page=$page"
        }
    }

    private fun loadPage(page: Int) {
        val url = buildPageUrl(page)
        b.swipeRefresh.isRefreshing = true
        b.cardNotice.visibility = View.GONE

        lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml(url)
            b.swipeRefresh.isRefreshing = false

            if (res.needsChallenge) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = "触发 Cloudflare 验证，点击下方按钮完成验证。"
                return@launch
            }
            if (res.html.isEmpty()) {
                Toast.makeText(this@ThreadListActivity, res.error ?: "加载失败", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val parsed = withContext(Dispatchers.Default) { MoeParser.parseThreadList(res.html) }
            if (parsed.boardTitle.isNotEmpty()) b.tvTitle.text = parsed.boardTitle

            currentPage = parsed.currentPage
            totalPages = parsed.totalPages
            b.tvPageInfo.text = "$currentPage / $totalPages"
            b.btnPrevPage.isEnabled = currentPage > 1
            b.btnNextPage.isEnabled = currentPage < totalPages

            renderFilterChips(parsed.subBoards.map {
                TopicFilter("📁 ${it.name}", "https://moeshare.cc/thread-htm-fid-${it.fid}.html", false)
            } + parsed.tabs + parsed.topicTypes)

            if (parsed.noticeMessage != null && parsed.threads.isEmpty()) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = parsed.noticeMessage
                adapter.submitList(emptyList())
            } else {
                adapter.submitList(parsed.threads)
                b.recyclerThreads.scrollToPosition(0)
            }
        }
    }

    private fun renderFilterChips(filters: List<TopicFilter>) {
        if (filters.isEmpty()) {
            b.scrollFilters.visibility = View.GONE
            return
        }
        b.scrollFilters.visibility = View.VISIBLE
        b.chipGroupFilters.removeAllViews()
        for (f in filters.take(15)) {
            val chip = Chip(this).apply {
                text = f.label
                isCheckable = true
                isChecked = f.selected
                setOnClickListener {
                    if (f.label.startsWith("📁")) {
                        val subFid = Regex("""fid-(\d+)""").find(f.url)?.groupValues?.getOrNull(1)
                        if (subFid != null) {
                            open(this@ThreadListActivity, subFid, f.label.removePrefix("📁").trim())
                            return@setOnClickListener
                        }
                    }
                    currentBaseUrl = f.url
                    loadPage(1)
                }
            }
            b.chipGroupFilters.addView(chip)
        }
    }
}
