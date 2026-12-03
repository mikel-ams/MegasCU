package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shared Axis X matches the established R15 About navigation. Reverse on Back. */
internal fun <S> AnimatedContentTransitionScope<S>.r16SharedAxisX(forward: Boolean): ContentTransform {
    val direction = if (forward) 1 else -1
    return (slideInHorizontally(tween(350, easing = FastOutSlowInEasing)) { it / 8 * direction } + fadeIn(tween(280))) togetherWith
        (slideOutHorizontally(tween(350, easing = FastOutSlowInEasing)) { -it / 8 * direction } + fadeOut(tween(220)))
}

/** Eight-lobed decorative emblem; independent of the PIN indicator shape state. */
private val r16AuthCookie = GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) / 2f
    for (i in 0 until 192) {
        val angle = i * 2.0 * PI / 192
        val r = radius * (0.88 + 0.12 * cos(8 * angle))
        val x = size.width / 2f + (r * cos(angle)).toFloat()
        val y = size.height / 2f + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
internal fun R16AuthEmblem(icon: ImageVector, description: String?, compact: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = r16AuthCookie, color = colors.r133Raised,
        contentColor = r133ReadableForeground(colors.r133Raised, colors.primary),
        modifier = Modifier.size(if (compact) 80.dp else 96.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(if (compact) 40.dp else 48.dp))
        }
    }
}
