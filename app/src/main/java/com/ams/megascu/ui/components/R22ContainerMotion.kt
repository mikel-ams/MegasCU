package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

private const val ContainerDuration = 450

internal fun Modifier.r22CaptureBounds(onBounds: (Rect) -> Unit): Modifier =
    onGloballyPositioned { onBounds(it.boundsInWindow()) }

internal fun r22Origin(anchor: Rect?, root: Rect?): R22Origin? {
    if (anchor == null || root == null) return null
    return r22NormalizeBounds(anchor.left, anchor.top, anchor.right, anchor.bottom,
        root.left, root.top, root.width, root.height)
}

/** Both destinations stay inside the Activity. Only drawing is clipped, not measured size. */
@Composable
internal fun R22AboutTransition(open: Boolean, origin: R22Origin?, modifier: Modifier = Modifier,
    disableBlurEffects: Boolean = false, content: @Composable (Boolean) -> Unit) {
    val motion = LocalMotionPolicy.current
    val reduced = motion.reduceMotion
    val anchored = origin != null && !reduced
    val depth = anchored && !motion.powerSaver
    val page = MaterialTheme.colorScheme.r133Page
    val source = MaterialTheme.colorScheme.primaryContainer
    val outline = MaterialTheme.colorScheme.outline
    AnimatedContent(targetState = open, modifier = modifier, transitionSpec = {
        if (anchored) {
            // The About layer remains above Home in both directions. Home stays opaque until covered.
            (if (targetState) EnterTransition.None togetherWith fadeOut(tween(1, delayMillis = ContainerDuration))
                else EnterTransition.None togetherWith ExitTransition.None).apply {
                targetContentZIndex = if (targetState) 1f else 0f
            }
        } else {
            (fadeIn(tween(120)) togetherWith fadeOut(tween(120))).apply {
                targetContentZIndex = if (targetState) 1f else 0f
            }
        }
    }, label = "r22AboutContainer") { about ->
        if (about && anchored && origin != null) {
            // Register clipping with AnimatedContent so the outgoing layer survives until its exit ends.
            val progress = transition.animateFloat(
                transitionSpec = { tween(ContainerDuration, easing = FastOutSlowInEasing) },
                label = "r22AboutBounds"
            ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
            val interactive = remember(progress) { derivedStateOf { progress.value >= 0.98f } }
            // Fade the entire outgoing layer (including its outline and shadow) near the anchor.
            Box(Modifier.fillMaxSize().r15DestinationInput(open && interactive.value).graphicsLayer {
                val t = (r22Progress(progress.value) / 0.30f).coerceIn(0f, 1f)
                alpha = if (open) 1f else t * t * (3f - 2f * t)
            }.drawWithContent {
                val p = r22Progress(progress.value)
                if (p >= 1f) { drawContent(); return@drawWithContent }
                val left = r22Mix(origin.left * size.width, 0f, p)
                val top = r22Mix(origin.top * size.height, 0f, p)
                val right = r22Mix(origin.right * size.width, size.width, p)
                val bottom = r22Mix(origin.bottom * size.height, size.height, p)
                val radius = minOf(right - left, bottom - top) / 2f * (1f - p)
                val path = Path().apply { addRoundRect(RoundRect(Rect(left, top, right, bottom), CornerRadius(radius))) }
                val separation = r22DepthEnvelope(p)
                // Soft, bounded shadow approximation without an offscreen full-screen shadow layer.
                if (depth && separation > 0f) {
                    for (i in 3 downTo 1) {
                        val spread = (i * 3).dp.toPx() * separation
                        drawRoundRect(Color.Black.copy(alpha = 0.055f * separation),
                            topLeft = Offset(left - spread, top - spread + 2.dp.toPx()),
                            size = Size(right - left + 2 * spread, bottom - top + 2 * spread),
                            cornerRadius = CornerRadius(radius + spread))
                    }
                }
                clipPath(path) {
                    drawRect(lerp(source, page, p))
                    this@drawWithContent.drawContent()
                }
                if (separation > 0f) {
                    drawRoundRect(outline.copy(alpha = 0.45f * separation),
                        topLeft = Offset(left, top), size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(radius),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
            }) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = r22AboutReveal(progress.value)
                }) { content(about) }
            }
        } else if (!about && anchored) {
            val homeProgress = transition.animateFloat(
                transitionSpec = { tween(ContainerDuration, easing = FastOutSlowInEasing) },
                label = "r22HomeDepth"
            ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
            val blurRadius = if (depth && !disableBlurEffects) {
                24.dp * r22DepthEnvelope(homeProgress.value)
            } else 0.dp
            // Keep the viewport opaque and stationary; only its contents recede.
            Box(Modifier.fillMaxSize().drawWithContent {
                drawRect(page)
                drawContent()
                drawRect(Color.Black.copy(alpha = if (depth) 0.32f * r22DepthEnvelope(homeProgress.value) else 0f))
            }) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val p = r22Progress(homeProgress.value)
                    val scale = if (depth) 1f - 0.06f * p else 1f
                    scaleX = scale
                    scaleY = scale
                }.then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)) {
                    content(about)
                }
            }
        } else content(about)
    }
}

/** Centered 52dp visual circle; original row keeps its measured height and scroll position. */
internal fun Modifier.r22ActionMask(progress: State<Float>): Modifier = drawWithContent {
    val p = r22Progress(progress.value)
    if (p <= 0f) { drawContent(); return@drawWithContent }
    val diameter = minOf(52.dp.toPx(), size.width, size.height)
    val width = r22Mix(size.width, diameter, p)
    val height = r22Mix(size.height, diameter, p)
    val radius = minOf(r22Mix(28.dp.toPx(), diameter / 2f, p), width / 2f, height / 2f)
    val left = (size.width - width) / 2f
    val top = (size.height - height) / 2f
    val path = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + width, top + height), CornerRadius(radius)))
    }
    clipPath(path) { this@drawWithContent.drawContent() }
}
