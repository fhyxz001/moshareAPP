package cc.moeshare.app.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.databinding.ItemThreadBinding

class ThreadAdapter(
    private val onThreadClick: (ThreadItem) -> Unit
) : RecyclerView.Adapter<ThreadAdapter.ThreadVH>() {

    private val items = mutableListOf<ThreadItem>()

    fun submitList(list: List<ThreadItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThreadVH {
        val b = ItemThreadBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ThreadVH(b)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ThreadVH, position: Int) {
        holder.bind(items[position])
    }

    inner class ThreadVH(private val b: ItemThreadBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ThreadItem) {
            b.tvThreadTitle.text = item.title

            val badge = when {
                item.isAnnouncement -> "公告"
                item.isSticky -> "置顶"
                item.isDigest -> "精华"
                item.hasImage -> "图文"
                else -> ""
            }
            if (badge.isNotEmpty()) {
                b.tvTagBadge.visibility = View.VISIBLE
                b.tvTagBadge.text = badge
            } else {
                b.tvTagBadge.visibility = View.GONE
            }

            if (item.categoryTag.isNotEmpty()) {
                b.tvCategoryTag.visibility = View.VISIBLE
                b.tvCategoryTag.text = item.categoryTag
            } else {
                b.tvCategoryTag.visibility = View.GONE
            }

            if (item.boardName.isNotEmpty()) {
                b.tvBoardChip.visibility = View.VISIBLE
                b.tvBoardChip.text = item.boardName
            } else {
                b.tvBoardChip.visibility = View.GONE
            }

            val authorLine = buildString {
                if (item.author.isNotEmpty()) append(item.author)
                if (item.lastTime.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(item.lastTime)
                } else if (item.authorDate.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(item.authorDate)
                }
            }
            b.tvThreadAuthor.text = authorLine.ifEmpty { "MoeShare" }

            b.tvThreadStats.text = if (item.views.isNotEmpty() && item.views != "0") {
                "回 ${item.replies} / 阅 ${item.views}"
            } else if (item.replies.isNotEmpty() && item.replies != "0") {
                "回复 ${item.replies}"
            } else {
                ""
            }

            b.root.setOnClickListener { onThreadClick(item) }
        }
    }
}
