package cc.moeshare.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import cc.moeshare.app.MoeApp
import cc.moeshare.app.data.BoardCategory
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.ThreadPreviewLoader
import cc.moeshare.app.data.TopicFilter
import cc.moeshare.app.databinding.ActivityThreadListBinding
import cc.moeshare.app.ui.adapters.BoardAdapter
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

    private val subBoardAdapter = BoardAdapter(onBoardClick = { sub ->
        open(this, sub.fid, sub.name)
    })

    private val threadAdapter = ThreadAdapter { item ->
        ThreadDetailActivity.open(this, item.tid, item.title)
    }

    private val concatAdapter = ConcatAdapter(
        ConcatAdapter.Config.Builder().setIsolateViewTypes(false).build(),
        subBoardAdapter,
        threadAdapter
    )

    private lateinit var previewLoader: ThreadPreviewLoader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityThreadListBinding.inflate(layoutInflater)
        setContentView(b.root)
        ResponsiveUtils.setupEdgeToEdge(this, b.headerContent, b.pagerBar)

        fid = intent.getStringExtra(EXTRA_FID) ?: "9"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "版块"
        currentBaseUrl = "https://moeshare.cc/thread-htm-fid-$fid.html"

        b.tvTitle.text = title
        b.btnBack.setOnClickListener { finish() }
        b.btnOpenWeb.setOnClickListener {
            WebBrowserActivity.open(this, buildPageUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeWeb.setOnClickListener {
            WebBrowserActivity.open(this, buildPageUrl(currentPage), b.tvTitle.text.toString())
        }
        b.btnNoticeRetry.setOnClickListener { loadPage(currentPage) }

        val span = ResponsiveUtils.gridSpanCount(this)
        val glm = GridLayoutManager(this, span)
        glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                val subCount = subBoardAdapter.itemCount
                return if (position < subCount && subBoardAdapter.getItemViewType(position) != 2) glm.spanCount else 1
            }
        }
        b.recyclerThreads.layoutManager = glm
        b.recyclerThreads.adapter = concatAdapter
        ResponsiveUtils.attachResponsiveSpan(b.recyclerThreads, glm) { wDp ->
            when {
                wDp >= 960 -> 3
                wDp >= 600 -> 2
                else -> 1
            }
        }
        b.swipeRefresh.setOnRefreshListener { loadPage(currentPage) }

        previewLoader = ThreadPreviewLoader(lifecycleScope) { tid, imgs ->
            threadAdapter.updatePreviewImages(tid, imgs)
        }

        b.btnPrevPage.setOnClickListener {
            if (currentPage > 1) loadPage(currentPage - 1)
        }
        b.btnNextPage.setOnClickListener {
            if (currentPage < totalPages) loadPage(currentPage + 1)
        }

        loadPage(1)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::previewLoader.isInitialized) previewLoader.cancel()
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
        previewLoader.cancel()

        lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml(url)
            b.swipeRefresh.isRefreshing = false

            if (res.needsChallenge) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = "触发了 Cloudflare 安全验证，请点击「网页登录 / 原网页打开」完成一次验证后返回刷新。"
                return@launch
            }
            if (res.html.isEmpty()) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = res.error ?: "页面加载失败，请点击重试或使用原网页打开。"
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

            renderFilterChips(parsed.tabs + parsed.topicTypes)

            if (parsed.subBoards.isNotEmpty()) {
                subBoardAdapter.submitCategories(listOf(BoardCategory("sub", "子版块", parsed.subBoards)))
            } else {
                subBoardAdapter.submitCategories(emptyList())
            }

            if (parsed.noticeMessage != null && parsed.threads.isEmpty() && parsed.subBoards.isEmpty()) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = parsed.noticeMessage
                threadAdapter.submitList(emptyList())
            } else if (parsed.threads.isEmpty() && parsed.subBoards.isEmpty()) {
                b.cardNotice.visibility = View.VISIBLE
                b.tvNoticeText.text = "当前版块暂无可显示的主题（若需登录或权限，请先登录或用原网页打开）。"
                threadAdapter.submitList(emptyList())
            } else {
                threadAdapter.submitList(parsed.threads)
                b.recyclerThreads.scrollToPosition(0)
                previewLoader.startForThreads(parsed.threads)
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
                    currentBaseUrl = f.url
                    loadPage(1)
                }
            }
            b.chipGroupFilters.addView(chip)
        }
    }
}
