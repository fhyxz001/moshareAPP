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
}
