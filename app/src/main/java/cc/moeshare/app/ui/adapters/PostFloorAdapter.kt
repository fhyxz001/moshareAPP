package cc.moeshare.app.ui.adapters

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.Selection
import android.text.Spannable
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.R
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.ResourceLink
import cc.moeshare.app.databinding.ItemPostFloorBinding
import cc.moeshare.app.ui.WebBrowserActivity
import coil.load
import coil.transform.CircleCropTransformation
import coil.transform.RoundedCornersTransformation
import com.google.android.material.button.MaterialButton

class PostFloorAdapter(
    private val onImageClick: (String) -> Unit,
    private val onBuyClick: (PostFloor) -> Unit,
    private val onResourceOpenClick: ((ResourceLink) -> Unit)? = null
) : RecyclerView.Adapter<PostFloorAdapter.FloorVH>() {

    private val items = mutableListOf<PostFloor>()

    fun submitList(list: List<PostFloor>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FloorVH {
        val b = ItemPostFloorBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return FloorVH(b)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: FloorVH, position: Int) {
        holder.bind(items[position])
    }

    inner class FloorVH(private val b: ItemPostFloorBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(post: PostFloor) {
            val ctx = b.root.context
            b.tvAuthorName.text = post.author
            b.tvAuthorLevel.text = post.level.ifEmpty { "会员" }
            b.tvPostTime.text = post.postTime
            b.tvFloorLabel.text = post.floorLabel

            if (post.floorLabel == "楼主") {
                b.tvFloorLabel.setBackgroundResource(R.drawable.bg_badge_orange)
                b.tvFloorLabel.setTextColor(ctx.getColor(R.color.moe_accent_orange))
            } else {
                b.tvFloorLabel.setBackgroundResource(R.drawable.bg_badge_muted)
                b.tvFloorLabel.setTextColor(ctx.getColor(R.color.moe_text_secondary))
            }

            if (post.avatarUrl.isNotEmpty()) {
                b.ivAuthorAvatar.load(post.avatarUrl) {
                    placeholder(R.mipmap.ic_launcher_round)
                    error(R.mipmap.ic_launcher_round)
                    transformations(CircleCropTransformation())
                }
            } else {
                b.ivAuthorAvatar.setImageResource(R.mipmap.ic_launcher_round)
            }

            val spanned = HtmlCompat.fromHtml(post.contentHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
            b.tvPostContent.text = spanned.trim()
            b.tvPostContent.movementMethod = object : LinkMovementMethod() {
                override fun onTouchEvent(widget: TextView, buffer: Spannable, event: MotionEvent): Boolean {
                    if (event.action == MotionEvent.ACTION_UP) {
                        val x = (event.x - widget.totalPaddingLeft + widget.scrollX).toInt()
                        val y = (event.y - widget.totalPaddingTop + widget.scrollY).toInt()
                        val layout = widget.layout
                        if (layout != null) {
                            val line = layout.getLineForVertical(y)
                            val off = layout.getOffsetForHorizontal(line, x.toFloat())
                            val links = buffer.getSpans(off, off, URLSpan::class.java)
                            if (links.isNotEmpty()) {
                                val url = links[0].url.orEmpty()
                                Selection.removeSelection(buffer)
                                if (url.contains("action=buy", ignoreCase = true) ||
                                    url.contains("pw_ajax.php", ignoreCase = true)
                                ) {
                                    onBuyClick(post)
                                    return true
                                }
                                if (url.contains("moeshare.cc", ignoreCase = true)) {
                                    WebBrowserActivity.open(ctx, url, "萌享")
                                    return true
                                }
                            }
                        }
                    }
                    return super.onTouchEvent(widget, buffer, event)
                }
            }

            b.containerImages.removeAllViews()
            if (post.images.isNotEmpty()) {
                b.containerImages.visibility = View.VISIBLE
                val cornerPx = dp(ctx, 12).toFloat()
                for (imgUrl in post.images.take(12)) {
                    val iv = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(ctx, 8) }
                        adjustViewBounds = true
                        maxHeight = dp(ctx, 420)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setOnClickListener { onImageClick(imgUrl) }
                    }
                    iv.load(imgUrl) {
                        crossfade(true)
                        transformations(RoundedCornersTransformation(cornerPx))
                    }
                    b.containerImages.addView(iv)
                }
            } else {
                b.containerImages.visibility = View.GONE
            }

            b.containerResources.removeAllViews()
            if (post.resourceLinks.isNotEmpty()) {
                b.containerResources.visibility = View.VISIBLE
                val headerTv = TextView(ctx).apply {
                    text = "已解锁资源链接（点击复制 / 下载）"
                    textSize = 11f
                    setTextColor(ctx.getColor(R.color.moe_accent_teal))
                    setPadding(dp(ctx, 4), 0, 0, dp(ctx, 4))
                }
                b.containerResources.addView(headerTv)
                for (res in post.resourceLinks) {
                    val btn = MaterialButton(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(ctx, 4) }
                        val codeHint = if (res.code.isNotEmpty()) " · 提取码 ${res.code}" else ""
                        text = "${res.label}$codeHint"
                        textSize = 12f
                        cornerRadius = dp(ctx, 10)
                        setBackgroundColor(ctx.getColor(R.color.moe_surface))
                        setTextColor(ctx.getColor(R.color.moe_text_primary))
                        setIconResource(R.drawable.ic_copy)
                        setIconTintResource(R.color.moe_accent_teal)
                        setOnClickListener {
                            if (res.isForumAttachment && onResourceOpenClick != null) {
                                onResourceOpenClick.invoke(res)
                            } else {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val copyText = if (res.code.isNotEmpty()) "${res.url} 提取码: ${res.code}" else res.url
                                cm.setPrimaryClip(ClipData.newPlainText("MoeShareResource", copyText))
                                Toast.makeText(ctx, "已复制 ${res.label} 链接", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    b.containerResources.addView(btn)
                }
            } else {
                b.containerResources.visibility = View.GONE
            }

            if (post.hasPayWall) {
                b.btnBuyPost.visibility = View.VISIBLE
                val priceTag = if (post.payHint.isNotEmpty()) " (${post.payHint})" else ""
                b.btnBuyPost.text = "🔓 购买并解锁下载链接$priceTag"
                b.btnBuyPost.setOnClickListener { onBuyClick(post) }
            } else {
                b.btnBuyPost.visibility = View.GONE
            }
        }

        private fun dp(ctx: Context, value: Int): Int =
            (value * ctx.resources.displayMetrics.density).toInt()
    }
}
