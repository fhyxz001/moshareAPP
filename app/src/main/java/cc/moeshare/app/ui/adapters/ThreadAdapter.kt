package cc.moeshare.app.ui.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.R
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadPreviewCache
import cc.moeshare.app.databinding.ItemThreadBinding
import cc.moeshare.app.databinding.ItemThreadWaterfallBinding
import coil.load
import coil.transform.RoundedCornersTransformation
import kotlin.math.abs

class ThreadAdapter(
    private val onThreadClick: (ThreadItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val PAYLOAD_PREVIEW = "payload_preview"
        const val VIEW_TYPE_LIST = 10
        const val VIEW_TYPE_WATERFALL = 11
    }

    private val items = mutableListOf<ThreadItem>()
    private var waterfallMode: Boolean = false
    private var lastAnimatedPos = -1

    fun setWaterfallMode(enabled: Boolean) {
        if (waterfallMode != enabled) {
            waterfallMode = enabled
            lastAnimatedPos = -1
            notifyDataSetChanged()
        }
    }

    fun isWaterfallMode(): Boolean = waterfallMode

    fun submitList(list: List<ThreadItem>) {
        items.clear()
        lastAnimatedPos = -1
        for (item in list) {
            val cached = ThreadPreviewCache.getImages(item.tid)
            if (cached != null) {
                items.add(item.copy(previewImages = cached, previewChecked = true))
            } else {
                items.add(item)
            }
        }
        notifyDataSetChanged()
    }

    fun updatePreviewImages(tid: String, images: List<String>) {
        val idx = items.indexOfFirst { it.tid == tid }
        if (idx >= 0) {
            val current = items[idx]
            if (current.previewImages != images || !current.previewChecked) {
                items[idx] = current.copy(previewImages = images, previewChecked = true)
                notifyItemChanged(idx, PAYLOAD_PREVIEW)
            }
        }
    }

    override fun getItemViewType(position: Int): Int =
        if (waterfallMode) VIEW_TYPE_WATERFALL else VIEW_TYPE_LIST

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_WATERFALL) {
            WaterfallVH(ItemThreadWaterfallBinding.inflate(inflater, parent, false))
        } else {
            ListVH(ItemThreadBinding.inflate(inflater, parent, false))
        }
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]
        when (holder) {
            is WaterfallVH -> holder.bind(item)
            is ListVH -> holder.bind(item)
        }
        animateCardEntrance(holder.itemView, position)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_PREVIEW)) {
            val item = items[position]
            when (holder) {
                is WaterfallVH -> holder.bindCover(item)
                is ListVH -> holder.bindPreviews(item.previewImages)
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun animateCardEntrance(view: View, position: Int) {
        if (position <= lastAnimatedPos) return
        lastAnimatedPos = position
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = 20f
        val delay = (position % 6) * 28L
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delay)
            .setDuration(260L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).toInt()

    private fun bindCommonMeta(
        item: ThreadItem,
        tvTitle: TextView,
        tvAuthorBadge: TextView,
        tvThreadAuthor: TextView,
        tvThreadStats: TextView,
        compactStats: Boolean
    ) {
        tvTitle.text = item.title
        val authorName = item.author.ifEmpty { "MoeShare" }
        tvAuthorBadge.text = authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "M"

        tvThreadAuthor.text = if (compactStats) {
            authorName
        } else {
            buildString {
                append(authorName)
                val time = item.lastTime.ifEmpty { item.authorDate }
                if (time.isNotEmpty()) append(" · $time")
            }
        }

        if (compactStats) {
            if (item.replies.isNotEmpty() && item.replies != "0") {
                tvThreadStats.visibility = View.VISIBLE
                tvThreadStats.text = "💬 ${item.replies}"
            } else {
                tvThreadStats.visibility = View.GONE
            }
        } else {
            if (item.views.isNotEmpty() && item.views != "0") {
                tvThreadStats.visibility = View.VISIBLE
                tvThreadStats.text = "💬 ${item.replies}  👁 ${item.views}"
            } else if (item.replies.isNotEmpty() && item.replies != "0") {
                tvThreadStats.visibility = View.VISIBLE
                tvThreadStats.text = "💬 ${item.replies}"
            } else {
                tvThreadStats.visibility = View.GONE
            }
        }
    }

    inner class ListVH(private val b: ItemThreadBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ThreadItem) {
            val ctx = b.root.context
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

            bindCommonMeta(
                item = item,
                tvTitle = b.tvThreadTitle,
                tvAuthorBadge = b.tvAuthorBadge,
                tvThreadAuthor = b.tvThreadAuthor,
                tvThreadStats = b.tvThreadStats,
                compactStats = false
            )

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
    }

    inner class WaterfallVH(private val b: ItemThreadWaterfallBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ThreadItem) {
            when {
                item.isAnnouncement -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "公告"
                }
                item.isSticky -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "置顶"
                }
                item.isDigest -> {
                    b.tvTagBadge.visibility = View.VISIBLE
                    b.tvTagBadge.text = "精华"
                }
                else -> b.tvTagBadge.visibility = View.GONE
            }

            if (item.categoryTag.isNotEmpty()) {
                b.tvCategoryTag.visibility = View.VISIBLE
                b.tvCategoryTag.text = item.categoryTag
            } else if (item.boardName.isNotEmpty()) {
                b.tvCategoryTag.visibility = View.VISIBLE
                b.tvCategoryTag.text = item.boardName
            } else {
                b.tvCategoryTag.visibility = View.GONE
            }

            bindCommonMeta(
                item = item,
                tvTitle = b.tvThreadTitle,
                tvAuthorBadge = b.tvAuthorBadge,
                tvThreadAuthor = b.tvThreadAuthor,
                tvThreadStats = b.tvThreadStats,
                compactStats = true
            )

            bindCover(item)
            b.root.setOnClickListener { onThreadClick(item) }
        }

        fun bindCover(item: ThreadItem) {
            val ctx = b.root.context
            // Deterministic varied heights while loading so the staggered masonry feels organic
            val heightsDp = intArrayOf(158, 196, 228, 174, 212)
            val placeholderH = dp(ctx, heightsDp[abs(item.tid.hashCode()) % heightsDp.size])
            b.viewCoverPlaceholder.layoutParams = b.viewCoverPlaceholder.layoutParams.apply {
                height = placeholderH
            }

            val images = item.previewImages
            if (images.size > 1) {
                b.tvImageCount.visibility = View.VISIBLE
                b.tvImageCount.text = "${images.size}P"
            } else {
                b.tvImageCount.visibility = View.GONE
            }

            if (images.isNotEmpty()) {
                b.layoutTextCover.visibility = View.GONE
                b.shimmerCover.visibility = View.VISIBLE
                b.shimmerCover.startShimmer()
                b.ivCover.animate().cancel()
                b.ivCover.setImageDrawable(null)
                b.ivCover.visibility = View.VISIBLE
                b.ivCover.alpha = 0f
                b.ivCover.scaleX = 1f
                b.ivCover.scaleY = 1f

                b.ivCover.load(images.first()) {
                    crossfade(240)
                    listener(
                        onSuccess = { _, _ ->
                            b.shimmerCover.stopShimmer()
                            b.shimmerCover.visibility = View.GONE
                            b.ivCover.animate().cancel()
                            b.ivCover.scaleX = 0.96f
                            b.ivCover.scaleY = 0.96f
                            b.ivCover.animate()
                                .alpha(1f)
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(260L)
                                .setInterpolator(DecelerateInterpolator())
                                .start()
                        },
                        onError = { _, _ ->
                            showFallbackTextCover(item)
                        }
                    )
                }
            } else if (!item.previewChecked) {
                // Still fetching thread first floor preview
                b.ivCover.visibility = View.GONE
                b.layoutTextCover.visibility = View.GONE
                b.shimmerCover.visibility = View.VISIBLE
                b.shimmerCover.startShimmer()
            } else {
                showFallbackTextCover(item)
            }
        }

        private fun showFallbackTextCover(item: ThreadItem) {
            b.shimmerCover.stopShimmer()
            b.shimmerCover.visibility = View.GONE
            b.ivCover.visibility = View.GONE
            b.tvImageCount.visibility = View.GONE
            b.layoutTextCover.visibility = View.VISIBLE
            b.tvTextCoverBadge.text = item.categoryTag.ifEmpty {
                if (item.boardName.isNotEmpty()) item.boardName else "图文 / 讨论"
            }
            b.tvTextCoverPreview.text = item.title
        }
    }
}
