package cc.moeshare.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import cc.moeshare.app.MoeApp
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

    private val adapter = BoardAdapter { board ->
        if (board.requiresLogin && !MoeApp.instance.session.hasLoginCookie()) {
            Toast.makeText(requireContext(), "该漫画版块需登录后浏览", Toast.LENGTH_SHORT).show()
            (activity as? MainActivity)?.openWebLogin()
        } else {
            ThreadListActivity.open(requireContext(), board.fid, board.name)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentBoardsBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        b.recyclerBoards.layoutManager = LinearLayoutManager(requireContext())
        b.recyclerBoards.adapter = adapter
        b.swipeRefresh.setOnRefreshListener { loadBoards() }
        loadBoards()
    }

    override fun onResume() {
        super.onResume()
        if (adapter.itemCount == 0) loadBoards()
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
                adapter.submitCategories(data.categories)
                (activity as? MainActivity)?.updateSessionBadge(
                    if (data.isLoggedIn) data.username else null
                )
            } else {
                Toast.makeText(requireContext(), res.error ?: "加载失败", Toast.LENGTH_SHORT).show()
                adapter.submitCategories(
                    listOf(
                        BoardCategory(
                            "8",
                            "离线快捷入口",
                            listOf(ForumBoard("9", "坛娘相谈室", "点击尝试刷新或前往网页版"))
                        )
                    )
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
