package cc.moeshare.app.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.R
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
            val ctx = b.root.context
            b.tvThreadTitle.text = item.title

            when {
                item.isAnnouncement -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "公告"
                    b.tvTagBadge.setBackgroundResource(R.drawable.bg_badge_sticky)
                    b.tvTagBadge.setTextColor(ctx.getColor(R.color.moe_badge_sticky))
                }
                item.isSticky -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "置顶"
                    b.tvTagBadge.setBackgroundResource(R.drawable.bg_badge_orange)
                    b.tvTagBadge.setTextColor(ctx.getColor(R.color.moe_accent_orange))
                }
                item.isDigest -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "精华"
                    b.tvTagBadge.setBackgroundResource(R.drawable.bg_badge_digest)
                    b.tvTagBadge.setTextColor(ctx.getColor(R.color.moe_badge_digest))
                }
                item.hasImage -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "图文"
                    b.tvTagBadge.setBackgroundResource(R.drawable.bg_badge_teal)
                    b.tvTagBadge.setTextColor(ctx.getColor(R.color.moe_accent_teal))
                }
                else -> b.tvTagBadge.visibility = View.GONE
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

            val authorName = item.author.ifEmpty { "MoeShare" }
            b.tvAuthorBadge.text = authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "M"

            val authorLine = buildString {
                append(authorName)
                val time = item.lastTime.ifEmpty { item.authorDate }
                if (time.isNotEmpty()) append(" · $time")
            }
            b.tvThreadAuthor.text = authorLine

            if (item.views.isNotEmpty() && item.views != "0") {
                b.tvThreadStats.visibility = View.VISIBLE
                b.tvThreadStats.text = "💬 ${item.replies}  👁 ${item.views}"
            } else if (item.replies.isNotEmpty() && item.replies != "0") {
                b.tvThreadStats.visibility = View.VISIBLE
                b.tvThreadStats.text = "💬 ${item.replies}"
            } else {
                b.tvThreadStats.visibility = View.GONE
            }

            b.root.setOnClickListener { onThreadClick(item) }
        }
    }
}
