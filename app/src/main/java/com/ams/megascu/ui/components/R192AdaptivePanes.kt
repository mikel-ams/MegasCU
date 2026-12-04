package com.ams.megascu.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import kotlinx.coroutines.flow.collect
import kotlin.math.roundToInt

private fun Context.r192Activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.r192Activity()
    else -> null
}

/** Only configure the window owned by this Dialog, never its parent sheet/activity. */
@Suppress("DEPRECATION")
@Composable
internal fun R192DialogBars(background: Color = MaterialTheme.colorScheme.r133Page) {
    val view = LocalView.current
    val darkIcons = background.luminance() >= 0.179f
    SideEffect {
        var parent = view.parent
        while (parent != null) {
            if (parent is DialogWindowProvider) {
                val window = parent.window
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = darkIcons
                    isAppearanceLightNavigationBars = darkIcons
                }
                break
            }
            parent = parent.parent
        }
    }
}

/** List-detail workspace. A separating fold takes priority over a virtual wide-screen split. */
@Composable
internal fun R192AdaptivePanes(
    modifier: Modifier = Modifier,
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit,
    compact: @Composable () -> Unit,
    allowSplit: Boolean = true
) {
    val context = LocalContext.current
    val activity = remember(context) { context.r192Activity() }
    val view = LocalView.current
    val density = LocalDensity.current
    var layoutInfo by remember(activity) { mutableStateOf<WindowLayoutInfo?>(null) }
    LaunchedEffect(activity) {
        if (activity != null) WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { layoutInfo = it }
    }
    var origin by remember { mutableStateOf(IntOffset.Zero) }
    BoxWithConstraints(modifier.onGloballyPositioned { coordinates ->
        // FoldingFeature bounds are relative to the Activity window, not a nested Dialog.
        val local = coordinates.positionInWindow()
        val screen = IntArray(2); val inWindow = IntArray(2); val activityScreen = IntArray(2)
        view.getLocationOnScreen(screen); view.getLocationInWindow(inWindow)
        activity?.window?.decorView?.getLocationOnScreen(activityScreen)
        origin = IntOffset((local.x + screen[0] - inWindow[0] - activityScreen[0]).roundToInt(),
            (local.y + screen[1] - inWindow[1] - activityScreen[1]).roundToInt())
    }) {
        val w = constraints.maxWidth; val h = constraints.maxHeight
        val fold = layoutInfo?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull { feature ->
            val b = feature.bounds
            (feature.isSeparating || feature.occlusionType == FoldingFeature.OcclusionType.FULL) &&
                b.right >= origin.x && b.left <= origin.x + w && b.bottom >= origin.y && b.top <= origin.y + h
        }?.let { feature ->
            val b = feature.bounds
            if (feature.orientation == FoldingFeature.Orientation.VERTICAL)
                R192PanePolicy.Fold(R192PanePolicy.Axis.X, b.left - origin.x, b.right - origin.x)
            else R192PanePolicy.Fold(R192PanePolicy.Axis.Y, b.top - origin.y, b.bottom - origin.y)
        }
        val plan = with(density) { R192PanePolicy.plan(w, h, fold, 240.dp.roundToPx(), 180.dp.roundToPx(),
            720.dp.roundToPx(), 16.dp.roundToPx(), allowSplit = allowSplit) }
        if (plan == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { compact() }
        else with(density) {
            val first = plan.before.toDp(); val gap = plan.gap.toDp(); val last = plan.after.toDp()
            if (plan.axis == R192PanePolicy.Axis.X) {
                val direction = LocalLayoutDirection.current
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxSize()) {
                    if (plan.split) {
                        Box(Modifier.width(first).fillMaxHeight()) { CompositionLocalProvider(LocalLayoutDirection provides direction) { primary() } }
                        Spacer(Modifier.width(gap))
                        Box(Modifier.width(last).fillMaxHeight()) { CompositionLocalProvider(LocalLayoutDirection provides direction) { secondary() } }
                    } else if (plan.before >= plan.after) {
                        Box(Modifier.width(first).fillMaxHeight()) { CompositionLocalProvider(LocalLayoutDirection provides direction) { compact() } }
                    } else {
                        Spacer(Modifier.width(first + gap))
                        Box(Modifier.width(last).fillMaxHeight()) { CompositionLocalProvider(LocalLayoutDirection provides direction) { compact() } }
                    }
                }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    if (plan.split) {
                        Box(Modifier.height(first).fillMaxWidth()) { primary() }
                        Spacer(Modifier.height(gap))
                        Box(Modifier.height(last).fillMaxWidth()) { secondary() }
                    } else if (plan.before >= plan.after) {
                        Box(Modifier.height(first).fillMaxWidth()) { compact() }
                    } else {
                        Spacer(Modifier.height(first + gap))
                        Box(Modifier.height(last).fillMaxWidth()) { compact() }
                    }
                }
            }
        }
    }
}

/** Keep the requested pure white/black foreground even with dynamic palettes. */
internal fun r192ContrastBackground(base: Color, foreground: Color): Color {
    fun contrast(bg: Color): Float {
        val a = bg.luminance(); val b = foreground.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }
    if (contrast(base) >= 4.5f) return base
    val target = if (foreground == Color.White) Color.Black else Color.White
    for (step in 1..100) {
        val candidate = lerp(base, target, step / 100f)
        if (contrast(candidate) >= 4.5f) return candidate
    }
    return target
}
