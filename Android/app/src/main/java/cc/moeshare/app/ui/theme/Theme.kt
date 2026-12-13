package cc.moeshare.app.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import cc.moeshare.app.data.ThemeMode

@Immutable
data class MoeColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val header: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val action: Color,
    val actionSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val sticky: Color,
    val stickySoft: Color,
    val digest: Color,
    val digestSoft: Color,
    val link: Color,
    val accent: Color = MoePalette.Accent
)

private val LightMoeColors = MoeColors(
    isDark = false,
    bg = MoePalette.LightBg,
    surface = MoePalette.LightSurface,
    surfaceAlt = MoePalette.LightSurfaceAlt,
    header = MoePalette.LightHeader,
    border = MoePalette.LightBorder,
    textPrimary = MoePalette.LightTextPrimary,
    textSecondary = MoePalette.LightTextSecondary,
    textMuted = MoePalette.LightTextMuted,
    action = MoePalette.LightAction,
    actionSoft = MoePalette.LightActionSoft,
    teal = MoePalette.LightTeal,
    tealSoft = MoePalette.LightTealSoft,
    sticky = MoePalette.LightSticky,
    stickySoft = MoePalette.LightStickySoft,
    digest = MoePalette.LightDigest,
    digestSoft = MoePalette.LightDigestSoft,
    link = MoePalette.LightLink
)

private val DarkMoeColors = MoeColors(
    isDark = true,
    bg = MoePalette.DarkBg,
    surface = MoePalette.DarkSurface,
    surfaceAlt = MoePalette.DarkSurfaceAlt,
    header = MoePalette.DarkHeader,
    border = MoePalette.DarkBorder,
    textPrimary = MoePalette.DarkTextPrimary,
    textSecondary = MoePalette.DarkTextSecondary,
    textMuted = MoePalette.DarkTextMuted,
    action = MoePalette.DarkAction,
    actionSoft = MoePalette.DarkActionSoft,
    teal = MoePalette.DarkTeal,
    tealSoft = MoePalette.DarkTealSoft,
    sticky = MoePalette.DarkSticky,
    stickySoft = MoePalette.DarkStickySoft,
    digest = MoePalette.DarkDigest,
    digestSoft = MoePalette.DarkDigestSoft,
    link = MoePalette.DarkLink
)

val LocalMoeColors = staticCompositionLocalOf { LightMoeColors }

private val LightColorScheme = lightColorScheme(
    primary = MoePalette.LightAction,
    onPrimary = Color.White,
    primaryContainer = MoePalette.LightActionSoft,
    onPrimaryContainer = MoePalette.LightAction,
    secondary = MoePalette.LightTeal,
    onSecondary = Color.White,
    secondaryContainer = MoePalette.LightTealSoft,
    onSecondaryContainer = MoePalette.LightTeal,
    background = MoePalette.LightBg,
    onBackground = MoePalette.LightTextPrimary,
    surface = MoePalette.LightSurface,
    onSurface = MoePalette.LightTextPrimary,
    surfaceVariant = MoePalette.LightSurfaceAlt,
    onSurfaceVariant = MoePalette.LightTextSecondary,
    outline = MoePalette.LightBorder,
    error = MoePalette.LightSticky
)

private val DarkColorScheme = darkColorScheme(
    primary = MoePalette.DarkAction,
    onPrimary = MoePalette.DarkBg,
    primaryContainer = MoePalette.DarkActionSoft,
    onPrimaryContainer = MoePalette.DarkAction,
    secondary = MoePalette.DarkTeal,
    onSecondary = Color.Black,
    secondaryContainer = MoePalette.DarkTealSoft,
    onSecondaryContainer = MoePalette.DarkTeal,
    background = MoePalette.DarkBg,
    onBackground = MoePalette.DarkTextPrimary,
    surface = MoePalette.DarkSurface,
    onSurface = MoePalette.DarkTextPrimary,
    surfaceVariant = MoePalette.DarkSurfaceAlt,
    onSurfaceVariant = MoePalette.DarkTextSecondary,
    outline = MoePalette.DarkBorder,
    error = MoePalette.DarkSticky
)

object MoeTheme {
    val colors: MoeColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMoeColors.current
}

@Composable
private fun animColor(target: Color): Color {
    val c by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 280),
        label = "theme_color"
    )
    return c
}

@Composable
fun MoeShareTheme(
    themeMode: ThemeMode,
    forceDarkSystemBars: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val target = if (darkTheme) DarkMoeColors else LightMoeColors
    val animatedColors = MoeColors(
        isDark = darkTheme,
        bg = animColor(target.bg),
        surface = animColor(target.surface),
        surfaceAlt = animColor(target.surfaceAlt),
        header = animColor(target.header),
        border = animColor(target.border),
        textPrimary = animColor(target.textPrimary),
        textSecondary = animColor(target.textSecondary),
        textMuted = animColor(target.textMuted),
        action = animColor(target.action),
        actionSoft = animColor(target.actionSoft),
        teal = animColor(target.teal),
        tealSoft = animColor(target.tealSoft),
        sticky = animColor(target.sticky),
        stickySoft = animColor(target.stickySoft),
        digest = animColor(target.digest),
        digestSoft = animColor(target.digestSoft),
        link = animColor(target.link)
    )
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val animatedScheme = baseScheme.copy(
        primary = animatedColors.action,
        primaryContainer = animatedColors.actionSoft,
        onPrimaryContainer = animatedColors.action,
        secondary = animatedColors.teal,
        secondaryContainer = animatedColors.tealSoft,
        onSecondaryContainer = animatedColors.teal,
        background = animatedColors.bg,
        onBackground = animatedColors.textPrimary,
        surface = animatedColors.surface,
        onSurface = animatedColors.textPrimary,
        surfaceVariant = animatedColors.surfaceAlt,
        onSurfaceVariant = animatedColors.textSecondary,
        onPrimary = animColor(baseScheme.onPrimary),
        surfaceTint = animatedColors.action,
        surfaceContainerLowest = animatedColors.surface,
        surfaceContainerLow = animatedColors.header,
        surfaceContainer = animatedColors.surface,
        surfaceContainerHigh = animatedColors.surfaceAlt,
        surfaceContainerHighest = animatedColors.actionSoft,
        outlineVariant = animatedColors.border,
        outline = animatedColors.textMuted,
        error = animatedColors.sticky
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightIcons = !darkTheme && !forceDarkSystemBars
                controller.isAppearanceLightStatusBars = lightIcons
                controller.isAppearanceLightNavigationBars = lightIcons
            }
        }
    }

    CompositionLocalProvider(LocalMoeColors provides animatedColors) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = MoeTypography,
            content = content
        )
    }
}
