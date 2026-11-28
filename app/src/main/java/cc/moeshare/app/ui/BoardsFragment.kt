package cc.moeshare.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.BoardCategory
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.databinding.FragmentBoardsBinding
import cc.moeshare.app.ui.adapters.BoardAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BoardsFragment : Fragment() {

    private var _b: FragmentBoardsBinding? = null
    private val b get() = _b!!

    private var lastLoadedLoggedIn: Boolean? = null

    private val adapter = BoardAdapter(
        onBoardClick = { board ->
            if (board.requiresLogin && !MoeApp.instance.session.hasLoginCookie()) {
                Toast.makeText(requireContext(), "该漫画版块需登录后浏览", Toast.LENGTH_SHORT).show()
                (activity as? MainActivity)?.openWebLogin()
            } else {
                ThreadListActivity.open(requireContext(), board.fid, board.name)
            }
        }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentBoardsBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val span = ResponsiveUtils.boardSpanCount(requireContext())
        val glm = GridLayoutManager(requireContext(), span)
        glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (adapter.getItemViewType(position) == 2) 1 else glm.spanCount
            }
        }
        b.recyclerBoards.layoutManager = glm
        b.recyclerBoards.adapter = adapter
        ResponsiveUtils.attachResponsiveSpan(b.recyclerBoards, glm) { wDp ->
            when {
                wDp >= 840 -> 3
                wDp >= 420 -> 2
                else -> 1
            }
        }
        b.swipeRefresh.setColorSchemeResources(R.color.moe_accent_orange, R.color.moe_accent_teal)
        b.swipeRefresh.setOnRefreshListener { loadBoards() }
        adapter.submitCategories(defaultInitialCategories())
        loadBoards()
    }

    override fun onResume() {
        super.onResume()
        val loggedIn = MoeApp.instance.session.hasLoginCookie()
        if (lastLoadedLoggedIn != null && lastLoadedLoggedIn != loggedIn) {
            loadBoards()
        }
    }

    private fun defaultInitialCategories(): List<BoardCategory> {
        val guest = !MoeApp.instance.session.hasLoginCookie()
        return listOf(
            BoardCategory(
                "8",
                "事务版块（公开）",
                listOf(
                    ForumBoard("9", "坛娘相谈室", "各种公告发布 / 疑难求助 / 投诉抹布"),
                    ForumBoard("16", "自由交流区", "ACG 讨论、水区与后花园", requiresLogin = guest),
                    ForumBoard("7", "万事屋", "求漫、悬赏与互助区", requiresLogin = guest)
                )
            ),
            BoardCategory(
                "1",
                "漫画版块" + if (guest) " (需登录浏览)" else "",
                listOf(
                    ForumBoard("34", "自制漫画分享区", "中文漫画原创区 · 自扫自制", requiresLogin = guest),
                    ForumBoard("35", "原创自由分享区", "中文漫画原创区 · 自由分享", requiresLogin = guest),
                    ForumBoard("4", "实体首发补档区", "中文实体分流区 · 首发补档", requiresLogin = guest),
                    ForumBoard("22", "繁体中文电子版", "中文电子发布区 · 繁中电子", requiresLogin = guest),
                    ForumBoard("33", "简体中文电子版", "中文电子发布区 · 简中电子", requiresLogin = guest),
                    ForumBoard("46", "原版漫画分享区", "外文综合分享区 · 原版漫画", requiresLogin = guest),
                    ForumBoard("5", "汉化连载发布区", "汉化连载 / 单话汉化合集", requiresLogin = guest)
                )
            )
        )
    }

    fun loadBoards() {
        val binding = _b ?: return
        binding.swipeRefresh.isRefreshing = true
        viewLifecycleOwner.lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml("https://moeshare.cc/index.php")
            if (_b == null) return@launch
            binding.swipeRefresh.isRefreshing = false

            if (res.needsChallenge) {
                Toast.makeText(requireContext(), "需通过 Cloudflare 验证", Toast.LENGTH_SHORT).show()
                WebBrowserActivity.open(requireContext(), "https://moeshare.cc/index.php", "安全验证")
                return@launch
            }

            if (res.html.isNotEmpty()) {
                val data = withContext(Dispatchers.Default) { MoeParser.parseHome(res.html) }
                lastLoadedLoggedIn = data.isLoggedIn || MoeApp.instance.session.hasLoginCookie()
                if (data.categories.isNotEmpty()) {
                    adapter.submitCategories(data.categories)
                }
                (activity as? MainActivity)?.updateSessionBadge(
                    if (data.isLoggedIn) data.username else null
                )
            } else if (res.error != null) {
                Toast.makeText(requireContext(), res.error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
