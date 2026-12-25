package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.CornerRadius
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

private const val AboutEnterDuration = 520
private const val AboutExitDuration = 350
internal val LocalR26HomeReady = androidx.compose.runtime.staticCompositionLocalOf { true }
internal val LocalR26AboutProgress = androidx.compose.runtime.staticCompositionLocalOf<State<Float>?> { null }

internal fun Modifier.r22CaptureBounds(onBounds: (Rect) -> Unit): Modifier =
    onGloballyPositioned { onBounds(it.boundsInWindow()) }

internal fun r22Origin(anchor: Rect?, root: Rect?): R22Origin? {
    if (anchor == null || root == null) return null
    return r22NormalizeBounds(anchor.left, anchor.top, anchor.right, anchor.bottom,
        root.left, root.top, root.width, root.height)
}

/** An opaque home and a single circular reveal layer; layout sizes remain unchanged. */
@Composable
internal fun R22AboutTransition(open: Boolean, origin: R22Origin?, modifier: Modifier = Modifier,
    disableBlurEffects: Boolean = false, content: @Composable (Boolean) -> Unit) {
    val motion = LocalMotionPolicy.current
    val radial = !motion.reduceMotion && !motion.powerSaver
    val page = MaterialTheme.colorScheme.r133Page
    val source = MaterialTheme.colorScheme.primaryContainer
    val anchor = origin ?: R22Origin(.88f, .04f, .96f, .10f)
    val duration = if (!radial) 120 else if (open) AboutEnterDuration else AboutExitDuration
    AnimatedContent(targetState = open, modifier = modifier, transitionSpec = {
        // Preserve the underlying destination until the radial reveal covers it.
        (EnterTransition.None togetherWith
            (if (targetState) fadeOut(tween(1, delayMillis = duration)) else ExitTransition.None)).apply {
            targetContentZIndex = if (targetState) 1f else 0f
        }
    }, label = "r22AboutContainer") { about ->
        if (about) {
            val progress = transition.animateFloat(
                transitionSpec = { tween(duration, easing = FastOutSlowInEasing) },
                label = "r26Orbit"
            ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
            val interactive = remember(progress) { derivedStateOf { progress.value >= .98f } }
            val path = remember { Path() }
            Box(Modifier.fillMaxSize().r15DestinationInput(open && interactive.value).graphicsLayer {
                alpha = if (radial) r26OrbitAlpha(progress.value) else r22Progress(progress.value)
            }.drawWithContent {
                val t = r22Progress(progress.value)
                if (!radial || t >= 1f) { drawContent(); return@drawWithContent }
                val x = (anchor.left + anchor.right) * size.width / 2f
                val y = (anchor.top + anchor.bottom) * size.height / 2f
                val initial = minOf((anchor.right - anchor.left) * size.width,
                    (anchor.bottom - anchor.top) * size.height) / 2f
                val radius = r22Mix(initial, r26MaxRadius(x, y, size.width, size.height), t)
                path.reset()
                path.addOval(Rect(x - radius, y - radius, x + radius, y + radius))
                clipPath(path) {
                    drawRect(lerp(source, page, t))
                    this@drawWithContent.drawContent()
                }
            }) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalR26AboutProgress provides (if (radial) progress else null)
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (radial) r22AboutReveal(progress.value) else 1f
                    }) { content(about) }
                }
            }
        } else {
            val progress = transition.animateFloat(
                transitionSpec = { tween(duration, easing = FastOutSlowInEasing) },
                label = "r26Home"
            ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
            val readyState = remember(progress) { derivedStateOf { progress.value <= .02f } }
            val ready = !open && readyState.value
            Box(Modifier.fillMaxSize().r15DestinationInput(ready).drawWithContent {
                drawRect(page)
                drawContent()
                if (radial && !disableBlurEffects)
                    drawRect(Color.Black.copy(alpha = .06f * r22Progress(progress.value)))
            }) {
                androidx.compose.runtime.CompositionLocalProvider(LocalR26HomeReady provides ready) {
                    content(about)
                }
            }
        }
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
