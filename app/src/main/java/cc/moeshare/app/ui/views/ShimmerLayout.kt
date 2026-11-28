package cc.moeshare.app.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import cc.moeshare.app.R

/**
 * Lightweight 60fps diagonal shimmer overlay that masks strictly to its child shapes.
 */
class ShimmerLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val shaderMatrix = Matrix()
    private var shader: LinearGradient? = null
    private var animator: ValueAnimator? = null
    private var progress: Float = 0f
    private var shimmerActive = true

    private val highlightColor: Int = ContextCompat.getColor(context, R.color.moe_shimmer_highlight)

    fun startShimmer() {
        shimmerActive = true
        if (visibility != View.VISIBLE || !isAttachedToWindow) return
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1250L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopShimmer() {
        shimmerActive = false
        animator?.cancel()
        animator = null
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            val edgeAlpha = Color.argb(
                0,
                Color.red(highlightColor),
                Color.green(highlightColor),
                Color.blue(highlightColor)
            )
            val centerHighlight = Color.argb(
                185,
                Color.red(highlightColor),
                Color.green(highlightColor),
                Color.blue(highlightColor)
            )
            val span = w.toFloat().coerceAtLeast(180f)
            shader = LinearGradient(
                0f,
                0f,
                span * 0.7f,
                span * 0.25f,
                intArrayOf(edgeAlpha, centerHighlight, edgeAlpha),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            shimmerPaint.shader = shader
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (!shimmerActive || shader == null || width <= 0 || height <= 0) {
            super.dispatchDraw(canvas)
            return
        }
        val saveCount = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        super.dispatchDraw(canvas)

        val w = width.toFloat()
        val dx = -w + progress * (w * 2.4f)
        shaderMatrix.setTranslate(dx, 0f)
        shader?.setLocalMatrix(shaderMatrix)
        canvas.drawRect(0f, 0f, w, height.toFloat(), shimmerPaint)
        canvas.restoreToCount(saveCount)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (shimmerActive && visibility == View.VISIBLE) {
            startShimmer()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == View.VISIBLE && shimmerActive) {
            startShimmer()
        } else {
            animator?.cancel()
            animator = null
        }
    }
}
