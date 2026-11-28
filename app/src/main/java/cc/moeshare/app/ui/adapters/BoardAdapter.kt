package cc.moeshare.app.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.data.BoardCategory
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.databinding.ItemBoardBinding
import cc.moeshare.app.databinding.ItemBoardCategoryBinding

sealed class BoardListRow {
    data class Header(val title: String) : BoardListRow()
    data class Board(val board: ForumBoard) : BoardListRow()
}

class BoardAdapter(
    private val onBoardClick: (ForumBoard) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<BoardListRow>()

    fun submitCategories(categories: List<BoardCategory>) {
        items.clear()
        for (cat in categories) {
            items.add(BoardListRow.Header(cat.title))
            for (b in cat.boards) {
                items.add(BoardListRow.Board(b))
            }
        }
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is BoardListRow.Header -> 0
        is BoardListRow.Board -> 1
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            HeaderVH(ItemBoardCategoryBinding.inflate(inflater, parent, false))
        } else {
            BoardVH(ItemBoardBinding.inflate(inflater, parent, false))
        }
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = items[position]) {
            is BoardListRow.Header -> (holder as HeaderVH).bind(row.title)
            is BoardListRow.Board -> (holder as BoardVH).bind(row.board)
        }
    }

    inner class HeaderVH(private val b: ItemBoardCategoryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(title: String) {
            b.tvCategoryTitle.text = title
        }
    }

    inner class BoardVH(private val b: ItemBoardBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(board: ForumBoard) {
            b.tvBoardName.text = board.name
            b.tvBoardDesc.text = board.description.ifEmpty { "点击进入版块浏览主题" }

            val badgeText = when {
                board.requiresLogin -> "需登录"
                board.todayCount.isNotEmpty() && board.todayCount != "0" -> "今日 ${board.todayCount}"
                board.topicAndPostCount.isNotEmpty() -> board.topicAndPostCount
                else -> ""
            }
            if (badgeText.isNotEmpty()) {
                b.tvBoardBadge.visibility = View.VISIBLE
                b.tvBoardBadge.text = badgeText
            } else {
                b.tvBoardBadge.visibility = View.GONE
            }

            if (board.lastPostTitle.isNotEmpty()) {
                b.tvBoardLast.visibility = View.VISIBLE
                b.tvBoardLast.text = "最新: ${board.lastPostTitle}"
            } else {
                b.tvBoardLast.visibility = View.GONE
            }

            b.root.setOnClickListener { onBoardClick(board) }
        }
    }
}
