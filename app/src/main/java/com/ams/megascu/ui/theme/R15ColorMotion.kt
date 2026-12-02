package com.ams.megascu.ui.theme

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** A value-keyed transition keeps all role animations on the same timeline and retargets in flight. */
@Composable
internal fun r15AnimatedColorScheme(target: ColorScheme): ColorScheme {
    val targetRoles = listOf(
        target.primary,
        target.onPrimary,
        target.primaryContainer,
        target.onPrimaryContainer,
        target.inversePrimary,
        target.secondary,
        target.onSecondary,
        target.secondaryContainer,
        target.onSecondaryContainer,
        target.tertiary,
        target.onTertiary,
        target.tertiaryContainer,
        target.onTertiaryContainer,
        target.background,
        target.onBackground,
        target.surface,
        target.onSurface,
        target.surfaceVariant,
        target.onSurfaceVariant,
        target.surfaceTint,
        target.inverseSurface,
        target.inverseOnSurface,
        target.error,
        target.onError,
        target.errorContainer,
        target.onErrorContainer,
        target.outline,
        target.outlineVariant,
        target.scrim,
        target.surfaceBright,
        target.surfaceDim,
        target.surfaceContainer,
        target.surfaceContainerHigh,
        target.surfaceContainerHighest,
        target.surfaceContainerLow,
        target.surfaceContainerLowest,
        target.primaryFixed,
        target.primaryFixedDim,
        target.onPrimaryFixed,
        target.onPrimaryFixedVariant,
        target.secondaryFixed,
        target.secondaryFixedDim,
        target.onSecondaryFixed,
        target.onSecondaryFixedVariant,
        target.tertiaryFixed,
        target.tertiaryFixedDim,
        target.onTertiaryFixed,
        target.onTertiaryFixedVariant
    )
    val transition = updateTransition(targetRoles, label = "R15 theme colors")
    val animated = targetRoles.indices.map { i ->
        key(i) {
            transition.animateColor(
                transitionSpec = { tween(350, easing = FastOutSlowInEasing) },
                label = "R15 color role $i"
            ) { palette -> palette[i] }.value
        }
    }
    // At rest return the original target exactly. During the transition, maintain readable text.
    if (!transition.isRunning && transition.currentState == transition.targetState) return target
    fun color(index: Int): Color = animated[index]
    fun readable(index: Int, background: Int): Color = r15ReadableDuringMotion(color(index), color(background))
    return target.copy(
        primary = color(0),
        onPrimary = readable(1, 0),
        primaryContainer = color(2),
        onPrimaryContainer = readable(3, 2),
        inversePrimary = color(4),
        secondary = color(5),
        onSecondary = readable(6, 5),
        secondaryContainer = color(7),
        onSecondaryContainer = readable(8, 7),
        tertiary = color(9),
        onTertiary = readable(10, 9),
        tertiaryContainer = color(11),
        onTertiaryContainer = readable(12, 11),
        background = color(13),
        onBackground = readable(14, 13),
        surface = color(15),
        onSurface = readable(16, 15),
        surfaceVariant = color(17),
        onSurfaceVariant = readable(18, 17),
        surfaceTint = color(19),
        inverseSurface = color(20),
        inverseOnSurface = readable(21, 20),
        error = color(22),
        onError = readable(23, 22),
        errorContainer = color(24),
        onErrorContainer = readable(25, 24),
        outline = color(26),
        outlineVariant = color(27),
        scrim = color(28),
        surfaceBright = color(29),
        surfaceDim = color(30),
        surfaceContainer = color(31),
        surfaceContainerHigh = color(32),
        surfaceContainerHighest = color(33),
        surfaceContainerLow = color(34),
        surfaceContainerLowest = color(35),
        primaryFixed = color(36),
        primaryFixedDim = color(37),
        onPrimaryFixed = readable(38, 36),
        onPrimaryFixedVariant = readable(39, 37),
        secondaryFixed = color(40),
        secondaryFixedDim = color(41),
        onSecondaryFixed = readable(42, 40),
        onSecondaryFixedVariant = readable(43, 41),
        tertiaryFixed = color(44),
        tertiaryFixedDim = color(45),
        onTertiaryFixed = readable(46, 44),
        onTertiaryFixedVariant = readable(47, 45)
    )
}

private fun r15ReadableDuringMotion(preferred: Color, surface: Color): Color {
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    return if (contrast(preferred, surface) >= 4.5f) preferred
    else if (contrast(Color.White, surface) > contrast(Color.Black, surface)) Color.White else Color.Black
}
