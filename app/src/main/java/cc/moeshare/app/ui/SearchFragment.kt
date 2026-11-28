package cc.moeshare.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.ThreadPreviewLoader
import cc.moeshare.app.databinding.FragmentSearchBinding
import cc.moeshare.app.ui.adapters.ThreadAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchFragment : Fragment() {

    private var _b: FragmentSearchBinding? = null
    private val b get() = _b!!

    private val adapter = ThreadAdapter { item ->
        ThreadDetailActivity.open(requireContext(), item.tid, item.title)
    }
    private var previewLoader: ThreadPreviewLoader? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentSearchBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val span = ResponsiveUtils.gridSpanCount(requireContext())
        val glm = GridLayoutManager(requireContext(), span)
        b.recyclerSearch.layoutManager = glm
        b.recyclerSearch.adapter = adapter
        ResponsiveUtils.attachResponsiveSpan(b.recyclerSearch, glm) { wDp ->
            when {
                wDp >= 960 -> 3
                wDp >= 600 -> 2
                else -> 1
            }
        }
        previewLoader = ThreadPreviewLoader(viewLifecycleOwner.lifecycleScope) { tid, imgs ->
            if (_b != null) adapter.updatePreviewImages(tid, imgs)
        }

        b.btnDoSearch.setOnClickListener { performSearch() }
        b.etQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else false
        }
    }

    private fun performSearch() {
        val kw = b.etQuery.text.toString().trim()
        if (kw.isEmpty()) {
            Toast.makeText(requireContext(), "请输入关键词", Toast.LENGTH_SHORT).show()
            return
        }
        val searchType = if (b.chipGroupSearchType.checkedChipId == R.id.chipTypeUser) "user" else "thread"
        b.tvSearchHint.text = "正在搜索 \"$kw\"..."
        previewLoader?.cancel()

        viewLifecycleOwner.lifecycleScope.launch {
            val idxRes = MoeApp.instance.session.fetchHtml("https://moeshare.cc/index.php")
            if (_b == null) return@launch
            if (idxRes.needsChallenge) {
                WebBrowserActivity.open(requireContext(), "https://moeshare.cc/index.php", "安全验证")
                return@launch
            }
            val verifyHash = Regex("""var\s+verifyhash\s*=\s*'([^']*)'""").find(idxRes.html)?.groupValues?.getOrNull(1).orEmpty()

            val res = MoeApp.instance.session.postForm(
                "https://moeshare.cc/searcher.php",
                mapOf(
                    "verify" to verifyHash,
                    "step" to "2",
                    "type" to searchType,
                    "keyword" to kw
                )
            )
            if (_b == null) return@launch

            val (items, notice) = withContext(Dispatchers.Default) { MoeParser.parseSearchResults(res.html) }
            if (notice != null && items.isEmpty()) {
                b.tvSearchHint.text = notice
                adapter.submitList(emptyList())
            } else {
                b.tvSearchHint.text = "共找到 ${items.size} 条结果"
                adapter.submitList(items)
                previewLoader?.startForThreads(items)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        previewLoader?.cancel()
        _b = null
    }
}
