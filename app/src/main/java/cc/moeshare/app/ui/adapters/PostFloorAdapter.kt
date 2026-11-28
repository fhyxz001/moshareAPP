package cc.moeshare.app.ui.adapters

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.RecyclerView
import cc.moeshare.app.R
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.databinding.ItemPostFloorBinding
import coil.load
import coil.transform.CircleCropTransformation
import com.google.android.material.button.MaterialButton

class PostFloorAdapter(
    private val onImageClick: (String) -> Unit,
    private val onBuyOrWebClick: (PostFloor) -> Unit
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
            b.tvPostContent.movementMethod = LinkMovementMethod.getInstance()

            // Inline images preview strip
            b.containerImages.removeAllViews()
            if (post.images.isNotEmpty()) {
                b.containerImages.visibility = View.VISIBLE
                for (imgUrl in post.images.take(12)) {
                    val iv = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(ctx, 8) }
                        adjustViewBounds = true
                        maxHeight = dp(ctx, 360)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setOnClickListener { onImageClick(imgUrl) }
                    }
                    iv.load(imgUrl) {
                        crossfade(true)
                    }
                    b.containerImages.addView(iv)
                }
            } else {
                b.containerImages.visibility = View.GONE
            }

            // Cloud / Magnet resource copy buttons
            b.containerResources.removeAllViews()
            if (post.resourceLinks.isNotEmpty()) {
                b.containerResources.visibility = View.VISIBLE
                for (res in post.resourceLinks) {
                    val btn = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(ctx, 4) }
                        val codeHint = if (res.code.isNotEmpty()) " (提取码: ${res.code})" else ""
                        text = "复制 ${res.label}$codeHint"
                        textSize = 12f
                        setOnClickListener {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val copyText = if (res.code.isNotEmpty()) "${res.url} 提取码: ${res.code}" else res.url
                            cm.setPrimaryClip(ClipData.newPlainText("MoeShareResource", copyText))
                            Toast.makeText(ctx, "已复制 ${res.label} 链接", Toast.LENGTH_SHORT).show()
                        }
                    }
                    b.containerResources.addView(btn)
                }
            } else {
                b.containerResources.visibility = View.GONE
            }

            if (post.hasPayWall) {
                b.btnBuyPost.visibility = View.VISIBLE
                b.btnBuyPost.setOnClickListener { onBuyOrWebClick(post) }
            } else {
                b.btnBuyPost.visibility = View.GONE
            }
        }

        private fun dp(ctx: Context, value: Int): Int =
            (value * ctx.resources.displayMetrics.density).toInt()
    }
}
