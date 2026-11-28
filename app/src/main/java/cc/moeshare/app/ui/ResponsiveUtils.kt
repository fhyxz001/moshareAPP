package cc.moeshare.app.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import cc.moeshare.app.R
import cc.moeshare.app.ui.adapters.BoardAdapter
import cc.moeshare.app.ui.adapters.ThreadAdapter
import cc.moeshare.app.ui.views.ShimmerLayout

object ResponsiveUtils {

    fun boardSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 840 -> 3
            widthDp >= 420 -> 2
            else -> 1
        }
    }

    fun gridSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 960 -> 3
            widthDp >= 600 -> 2
            else -> 1
        }
    }

    fun waterfallSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 960 -> 4
            widthDp >= 600 -> 3
            else -> 2
        }
    }

    fun attachResponsiveSpan(
        recyclerView: RecyclerView,
        glm: GridLayoutManager,
        computeSpan: (widthDp: Int) -> Int
    ) {
        recyclerView.addOnLayoutChangeListener { v, left, _, right, _, _, _, _, _ ->
            val widthPx = right - left
            if (widthPx > 0) {
                val widthDp = (widthPx / v.resources.displayMetrics.density).toInt()
                val newSpan = computeSpan(widthDp)
                if (glm.spanCount != newSpan) {
                    v.post {
                        if (glm.spanCount != newSpan) {
                            glm.spanCount = newSpan
                        }
                    }
                }
            }
        }
    }

    fun applyReadableWidthPadding(view: View, baseHorizontalPx: Int) {
        val widthDp = view.resources.configuration.screenWidthDp
        if (widthDp >= 680) {
            val density = view.resources.displayMetrics.density
            val maxContentPx = (700 * density).toInt()
            val screenPx = view.resources.displayMetrics.widthPixels
            val sidePad = ((screenPx - maxContentPx) / 2).coerceAtLeast(baseHorizontalPx)
            view.updatePadding(left = sidePad, right = sidePad)
        } else {
            view.updatePadding(left = baseHorizontalPx, right = baseHorizontalPx)
        }
    }

    fun setupEdgeToEdge(
        activity: Activity,
        topContentView: View,
        bottomView: View? = null
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val nightMode = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !nightMode
        controller.isAppearanceLightNavigationBars = !nightMode

        val initialTopPad = topContentView.paddingTop
        val initialLeftPad = topContentView.paddingLeft
        val initialRightPad = topContentView.paddingRight
        val initialBottomPad = bottomView?.paddingBottom ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(topContentView) { v, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.updatePadding(
                top = initialTopPad + safe.top,
                left = initialLeftPad + safe.left,
                right = initialRightPad + safe.right
            )
            insets
        }

        if (bottomView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(bottomView) { v, insets ->
                val safe = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
                )
                v.updatePadding(
                    bottom = initialBottomPad + safe.bottom,
                    left = safe.left,
                    right = safe.right
                )
                insets
            }
        }
    }

    fun applyThreadLayoutMode(
        recyclerView: RecyclerView,
        threadAdapter: ThreadAdapter,
        isWaterfall: Boolean,
        subBoardAdapter: BoardAdapter? = null
    ) {
        val ctx = recyclerView.context
        threadAdapter.setWaterfallMode(isWaterfall)
        if (isWaterfall) {
            val span = waterfallSpanCount(ctx)
            val sglm = StaggeredGridLayoutManager(span, StaggeredGridLayoutManager.VERTICAL).apply {
                gapStrategy = StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS
            }
            recyclerView.layoutManager = sglm
        } else {
            val span = gridSpanCount(ctx)
            val glm = GridLayoutManager(ctx, span)
            if (subBoardAdapter != null) {
                glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        val subCount = subBoardAdapter.itemCount
                        return if (position < subCount && subBoardAdapter.getItemViewType(position) != 2) glm.spanCount else 1
                    }
                }
            }
            recyclerView.layoutManager = glm
        }
    }

    fun updateLayoutTogglePill(iv: ImageView, tv: TextView, isWaterfall: Boolean) {
        if (isWaterfall) {
            iv.setImageResource(R.drawable.ic_view_waterfall)
            tv.text = "瀑布流"
        } else {
            iv.setImageResource(R.drawable.ic_view_list)
            tv.text = "列表"
        }
    }

    fun setSkeletonVisible(skeletonView: View, show: Boolean) {
        val shimmer = skeletonView as? ShimmerLayout
            ?: skeletonView.findViewById(R.id.shimmerSkeleton)
        if (show) {
            skeletonView.animate().cancel()
            skeletonView.alpha = 1f
            skeletonView.visibility = View.VISIBLE
            shimmer?.startShimmer()
        } else if (skeletonView.visibility == View.VISIBLE) {
            skeletonView.animate().cancel()
            skeletonView.animate()
                .alpha(0f)
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    shimmer?.stopShimmer()
                    skeletonView.visibility = View.GONE
                    skeletonView.alpha = 1f
                }
                .start()
        } else {
            shimmer?.stopShimmer()
            skeletonView.visibility = View.GONE
        }
    }
}
