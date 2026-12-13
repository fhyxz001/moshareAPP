package cc.moeshare.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class ScreenWidthClass {
    COMPACT,    // < 360dp
    STANDARD,   // 360dp - 419dp
    PHABLET,    // 420dp - 599dp
    MEDIUM,     // 600dp - 839dp
    EXPANDED;   // >= 840dp

    companion object {
        fun fromWidth(widthDp: Dp): ScreenWidthClass = when {
            widthDp >= 840.dp -> EXPANDED
            widthDp >= 600.dp -> MEDIUM
            widthDp >= 420.dp -> PHABLET
            widthDp >= 360.dp -> STANDARD
            else -> COMPACT
        }
    }

    val isCompact: Boolean get() = this == COMPACT
    val useNavigationRail: Boolean get() = this == MEDIUM || this == EXPANDED

    val pagePadding: Dp
        get() = when (this) {
            COMPACT -> 12.dp
            STANDARD -> 16.dp
            PHABLET -> 18.dp
            MEDIUM -> 20.dp
            EXPANDED -> 24.dp
        }

    val itemSpacing: Dp
        get() = when (this) {
            COMPACT -> 8.dp
            STANDARD -> 12.dp
            PHABLET -> 12.dp
            MEDIUM -> 12.dp
            EXPANDED -> 14.dp
        }

    val boardColumns: Int
        get() = when (this) {
            COMPACT, STANDARD -> 1
            PHABLET, MEDIUM -> 2
            EXPANDED -> 3
        }

    fun threadListColumns(widthDp: Dp): Int = when {
        widthDp >= 960.dp -> 3
        widthDp >= 600.dp -> 2
        else -> 1
    }

    fun waterfallColumns(widthDp: Dp): Int = when {
        widthDp >= 960.dp -> 4
        widthDp >= 600.dp -> 3
        else -> 2
    }
}

/**
 * Tactile spring press scale micro-interaction for cards and interactive surfaces.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.987f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Smooth staggered fade-and-rise entrance animation when cards first appear.
 */
fun Modifier.staggeredEntrance(
    key: Any,
    index: Int,
    slideOffsetPx: Float = 10f
): Modifier = composed {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        if (progress.value < 1f) {
            val delayMs = if (index in 0..5) index * 16L else 0L
            if (delayMs > 0L) delay(delayMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
        }
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * slideOffsetPx
    }
}
