package cc.moeshare.app.ui

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

object ResponsiveUtils {

    fun gridSpanCount(context: Context): Int {
        val widthDp = context.resources.configuration.screenWidthDp
        return when {
            widthDp >= 900 -> 3
            widthDp >= 580 -> 2
            else -> 1
        }
    }

    /**
     * Constrain long-form reading / profile columns on wide screens (>= 640dp)
     * so lines stay centered and readable while remaining full-width on standard phones.
     */
    fun applyReadableWidthPadding(view: View, baseHorizontalPx: Int) {
        val widthDp = view.resources.configuration.screenWidthDp
        if (widthDp >= 640) {
            val density = view.resources.displayMetrics.density
            val maxContentPx = (680 * density).toInt()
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
        val initialBottomPad = bottomView?.paddingBottom ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(topView) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = initialTopPad + sysBars.top)
            insets
        }

        if (bottomView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(bottomView) { v, insets ->
                val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
                v.updatePadding(bottom = initialBottomPad + sysBars.bottom)
                insets
            }
        }
    }
}
