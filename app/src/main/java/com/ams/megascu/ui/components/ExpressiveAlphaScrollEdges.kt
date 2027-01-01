package com.ams.megascu.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val R15ScrollFadeDistance = 28.dp

/** Use outside verticalScroll or directly on a lazy viewport, never on its fixed header. */
@Composable
internal fun Modifier.r15AlphaEdges(state: ScrollState, distance: Dp = R15ScrollFadeDistance): Modifier {
    val (top, bottom) = expressiveScrollEdges(state, distance)
    return r15AlphaEdges(top, bottom, distance)
}

@Composable
internal fun Modifier.r15AlphaEdges(state: LazyListState, distance: Dp = R15ScrollFadeDistance): Modifier {
    val (top, bottom) = expressiveScrollEdges(state, distance)
    return r15AlphaEdges(top, bottom, distance)
}

/** DstOut erases only the local content layer's alpha; it never paints an RGB overlay. */
internal fun Modifier.r15AlphaEdges(top: Float, bottom: Float, distance: Dp = R15ScrollFadeDistance): Modifier {
    val topAlpha = r15UnitAlpha(top)
    val bottomAlpha = r15UnitAlpha(bottom)
    if (topAlpha == 0f && bottomAlpha == 0f) return this
    return graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        clip = true
    }.drawWithContent {
        drawContent()
        val edge = distance.toPx().coerceAtLeast(0f).coerceAtMost(size.height / 2f)
        if (edge > 0f && topAlpha > 0f) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = topAlpha), Color.Black.copy(alpha = topAlpha * .32f), Color.Transparent), 0f, edge),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstOut
            )
        }
        if (edge > 0f && bottomAlpha > 0f) {
            val start = size.height - edge
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = bottomAlpha * .32f), Color.Black.copy(alpha = bottomAlpha)), start, size.height),
                topLeft = Offset(0f, start),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstOut
            )
        }
    }
}

/** Outgoing Shared Axis pages are visual only; don't dispatch a second navigation or USSD action. */
internal fun Modifier.r15DestinationInput(active: Boolean): Modifier = if (active) this else
    clearAndSetSemantics { }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

/** System bar icons follow the currently displayed color, not the destination theme. */
internal fun r15DarkSystemBars(background: Color): Boolean = background.luminance() <= 0.179f
