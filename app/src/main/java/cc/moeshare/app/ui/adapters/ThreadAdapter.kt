package cc.moeshare.app.ui.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.R
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadPreviewCache
import cc.moeshare.app.databinding.ItemThreadBinding
import coil.load
import coil.transform.RoundedCornersTransformation

class ThreadAdapter(
    private val onThreadClick: (ThreadItem) -> Unit
) : RecyclerView.Adapter<ThreadAdapter.ThreadVH>() {

    companion object {
        private const val PAYLOAD_PREVIEW = "payload_preview"
    }

    private val items = mutableListOf<ThreadItem>()

    fun submitList(list: List<ThreadItem>) {
        items.clear()
        for (item in list) {
            val cached = ThreadPreviewCache.getImages(item.tid)
            if (cached != null && cached.isNotEmpty() && item.previewImages.isEmpty()) {
                items.add(item.copy(previewImages = cached))
            } else {
                items.add(item)
            }
        }
        notifyDataSetChanged()
    }

    fun updatePreviewImages(tid: String, images: List<String>) {
        if (images.isEmpty()) return
        val idx = items.indexOfFirst { it.tid == tid }
        if (idx >= 0 && items[idx].previewImages != images) {
            items[idx] = items[idx].copy(previewImages = images)
            notifyItemChanged(idx, PAYLOAD_PREVIEW)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThreadVH {
        val b = ItemThreadBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ThreadVH(b)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ThreadVH, position: Int) {
        holder.bind(items[position])
    }

    override fun onBindViewHolder(holder: ThreadVH, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_PREVIEW)) {
            holder.bindPreviews(items[position].previewImages)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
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

            bindPreviews(item.previewImages)
            b.root.setOnClickListener { onThreadClick(item) }
        }

        fun bindPreviews(images: List<String>) {
            val ctx = b.root.context
            b.layoutPreviewImages.removeAllViews()
            if (images.isEmpty()) {
                b.layoutPreviewImages.visibility = View.GONE
                return
            }
            b.layoutPreviewImages.visibility = View.VISIBLE
            val shown = images.take(3)
            val cornerPx = dp(ctx, 10).toFloat()

            if (shown.size == 1) {
                val h = ctx.resources.getDimensionPixelSize(R.dimen.thread_cover_single_height)
                val iv = ImageView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundResource(R.drawable.bg_badge_muted)
                }
                iv.load(shown[0]) {
                    crossfade(true)
                    transformations(RoundedCornersTransformation(cornerPx))
                }
                b.layoutPreviewImages.addView(iv)
            } else {
                val h = ctx.resources.getDimensionPixelSize(R.dimen.thread_cover_multi_height)
                val gap = dp(ctx, 6)
                shown.forEachIndexed { index, url ->
                    val iv = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, h, 1f).apply {
                            if (index > 0) marginStart = gap
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundResource(R.drawable.bg_badge_muted)
                    }
                    iv.load(url) {
                        crossfade(true)
                        transformations(RoundedCornersTransformation(cornerPx))
                    }
                    b.layoutPreviewImages.addView(iv)
                }
            }
        }

        private fun dp(ctx: Context, value: Int): Int =
            (value * ctx.resources.displayMetrics.density).toInt()
    }
}
