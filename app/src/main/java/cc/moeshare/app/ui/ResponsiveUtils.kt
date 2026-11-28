package cc.moeshare.app.ui

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

object ResponsiveUtils {

    /**
     * Compact board cards look great in 2 columns on 7.0" wide phones (e.g. Mate 70 Air ~440-480dp)
     * and 3 columns on landscape/tablet widths.
     */
    fun boardSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 840 -> 3
            widthDp >= 420 -> 2
            else -> 1
        }
    }

    /**
     * Thread cards (with wide cover previews) stay 1 column on portrait phones (up to 599dp)
     * and switch to 2-3 columns in landscape / foldable / tablet widths.
     */
    fun gridSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 960 -> 3
            widthDp >= 600 -> 2
            else -> 1
        }
    }

    /**
     * Dynamically adapts GridLayoutManager spanCount when window width changes
     * (rotation, split-screen, or HarmonyOS floating windows).
     */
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
                    glm.spanCount = newSpan
                }
            }
        }
    }

    /**
     * Constrain long-form reading / profile columns on wide screens (>= 680dp)
     * so lines stay centered and comfortable while remaining full-width on Mate 70 Air portrait.
     */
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
        topView: View,
        bottomView: View? = null
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val initialTopPad = topView.paddingTop
        val initialLeftPad = topView.paddingLeft
        val initialRightPad = topView.paddingRight
        val initialBottomPad = bottomView?.paddingBottom ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(topView) { v, insets ->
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
}
