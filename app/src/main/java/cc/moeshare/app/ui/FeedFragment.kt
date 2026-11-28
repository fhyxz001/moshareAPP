package cc.moeshare.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.ThreadPreviewLoader
import cc.moeshare.app.databinding.FragmentFeedBinding
import cc.moeshare.app.ui.adapters.ThreadAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FeedFragment : Fragment() {

    private var _b: FragmentFeedBinding? = null
    private val b get() = _b!!

    private var currentUrl = "https://moeshare.cc/thread-htm-fid-9.html"
    private var isWaterfall = true

    private val adapter = ThreadAdapter { item ->
        ThreadDetailActivity.open(requireContext(), item.tid, item.title)
    }

    private var previewLoader: ThreadPreviewLoader? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentFeedBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        isWaterfall = MoeApp.instance.session.isWaterfallMode()
        b.recyclerFeed.adapter = adapter
        applyLayoutMode()

        b.btnToggleLayout.setOnClickListener {
            isWaterfall = !isWaterfall
            MoeApp.instance.session.setWaterfallMode(isWaterfall)
            applyLayoutMode()
        }

        previewLoader = ThreadPreviewLoader(viewLifecycleOwner.lifecycleScope) { tid, imgs ->
            if (_b != null) adapter.updatePreviewImages(tid, imgs)
        }

        if (MoeApp.instance.session.hasLoginCookie()) {
            b.chipNew.isChecked = true
            currentUrl = "https://moeshare.cc/searcher.php?sch_time=newatc"
        } else {
            b.chipQna.isChecked = true
            currentUrl = "https://moeshare.cc/thread-htm-fid-9.html"
        }

        b.chipGroupFeed.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            currentUrl = when (id) {
                R.id.chipNew -> "https://moeshare.cc/searcher.php?sch_time=newatc"
                R.id.chipToday -> "https://moeshare.cc/searcher.php?sch_time=today"
                R.id.chipDigest -> "https://moeshare.cc/searcher.php?digest=1"
                R.id.chipQna -> "https://moeshare.cc/thread-htm-fid-9.html"
                else -> "https://moeshare.cc/thread-htm-fid-9.html"
            }
            loadFeed(showSkeleton = true)
        }

        b.btnNoticeLogin.setOnClickListener {
            (activity as? MainActivity)?.openWebLogin()
        }

        b.swipeRefresh.setColorSchemeResources(R.color.moe_accent_orange, R.color.moe_accent_teal)
        b.swipeRefresh.setOnRefreshListener { loadFeed(showSkeleton = false) }
        loadFeed(showSkeleton = true)
    }

    override fun onResume() {
        super.onResume()
        val savedMode = MoeApp.instance.session.isWaterfallMode()
        if (_b != null && savedMode != isWaterfall) {
            isWaterfall = savedMode
            applyLayoutMode()
        }
    }

    private fun applyLayoutMode() {
        val binding = _b ?: return
        ResponsiveUtils.updateLayoutTogglePill(binding.ivToggleLayout, binding.tvToggleLayout, isWaterfall)
        ResponsiveUtils.applyThreadLayoutMode(binding.recyclerFeed, adapter, isWaterfall)
    }

    private fun loadFeed(showSkeleton: Boolean) {
        val binding = _b ?: return
        if (showSkeleton || adapter.itemCount == 0) {
            ResponsiveUtils.setSkeletonVisible(binding.skeletonOverlay.root, true)
        } else {
            binding.swipeRefresh.isRefreshing = true
        }
        binding.cardNotice.visibility = View.GONE
        previewLoader?.cancel()

        viewLifecycleOwner.lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml(currentUrl)
            if (_b == null) return@launch
            binding.swipeRefresh.isRefreshing = false
            ResponsiveUtils.setSkeletonVisible(binding.skeletonOverlay.root, false)

            if (res.needsChallenge) {
                binding.cardNotice.visibility = View.VISIBLE
                binding.tvNoticeText.text = "当前请求触发了 Cloudflare 验证，请点击下方按钮完成验证后自动同步。"
                adapter.submitList(emptyList())
                return@launch
            }
            if (res.html.isEmpty()) {
                binding.cardNotice.visibility = View.VISIBLE
                binding.tvNoticeText.text = res.error ?: "加载失败，请下拉刷新重试或登录。"
                adapter.submitList(emptyList())
                return@launch
            }

            if (currentUrl.contains("thread-htm-fid-")) {
                val parsed = withContext(Dispatchers.Default) { MoeParser.parseThreadList(res.html) }
                if (parsed.threads.isEmpty()) {
                    binding.cardNotice.visibility = View.VISIBLE
                    binding.tvNoticeText.text = parsed.noticeMessage ?: "暂无帖子，请下拉刷新或登录重试。"
                    adapter.submitList(emptyList())
                } else {
                    adapter.submitList(parsed.threads)
                    binding.recyclerFeed.scrollToPosition(0)
                    previewLoader?.startForThreads(parsed.threads)
                }
            } else {
                val (items, notice) = withContext(Dispatchers.Default) { MoeParser.parseSearchResults(res.html) }
                if (items.isEmpty()) {
                    binding.cardNotice.visibility = View.VISIBLE
                    binding.tvNoticeText.text = notice ?: "全站新帖/热帖需登录后查看。"
                    adapter.submitList(emptyList())
                } else {
                    adapter.submitList(items)
                    binding.recyclerFeed.scrollToPosition(0)
                    previewLoader?.startForThreads(items)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        previewLoader?.cancel()
        _b = null
    }
}
