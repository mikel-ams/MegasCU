package com.ams.megascu.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared durations; the Compose animation clock respects the system animation scale. */
internal object ExpressiveMotion {
    const val Fade = 280
    const val Expand = 340
    const val Stagger = 30
    const val Edge = 180
}

/** Alpha of top and bottom edges; 0 at boundaries, no fade before measurement. */
@Composable
internal fun expressiveScrollEdges(state: ScrollState, distance: Dp): Pair<Float, Float> {
    val px = with(LocalDensity.current) { distance.toPx() }.coerceAtLeast(1f)
    val edges by remember(state, px) {
        derivedStateOf {
            val max = state.maxValue
            if (max == Int.MAX_VALUE || max <= 0) 0f to 0f
            else edgeFadeFraction(state.value.toFloat(), px) to edgeFadeFraction((max - state.value).toFloat(), px)
        }
    }
    return edges
}

@Composable
internal fun expressiveScrollEdges(state: LazyListState, distance: Dp): Pair<Float, Float> {
    val px = with(LocalDensity.current) { distance.toPx() }.coerceAtLeast(1f)
    val edges by remember(state, px) {
        derivedStateOf {
            val layout = state.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()
            val top = when {
                !state.canScrollBackward -> 0f
                state.firstVisibleItemIndex > 0 -> 1f
                else -> edgeFadeFraction(state.firstVisibleItemScrollOffset.toFloat(), px)
            }
            val bottom = when {
                !state.canScrollForward || last == null -> 0f
                last.index < layout.totalItemsCount - 1 -> 1f
                else -> edgeFadeFraction((last.offset + last.size + layout.afterContentPadding - layout.viewportEndOffset).toFloat(), px)
            }
            top to bottom
        }
    }
    return edges
}

@Composable
internal fun ExpressiveThemeSelector(themeMode: String, onSelect: (String) -> Unit, includeAmoled: Boolean = false) {
    val compact = LocalDensity.current.fontScale > 1.2f || includeAmoled
    val options = buildList {
        add(SegmentOption("SYSTEM", "Sistema", Icons.Rounded.Smartphone.takeUnless { compact }))
        add(SegmentOption("LIGHT", "Claro", Icons.Rounded.LightMode.takeUnless { compact }))
        add(SegmentOption("DARK", "Oscuro", Icons.Rounded.DarkMode.takeUnless { compact }))
        if (includeAmoled) add(SegmentOption("AMOLED", "AMOLED", null))
    }
    ConnectedSegmentedGroup(items = options, selectedValue = if (!includeAmoled && themeMode == "AMOLED") "DARK" else themeMode,
        onItemSelected = onSelect, showDotIndicator = false, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun ExpressiveGuideCard(title: String, icon: ImageVector, disableBlur: Boolean, content: @Composable ColumnScope.() -> Unit) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(ExpressiveMotion.Fade), label = "guideArrow")
    val colors = MaterialTheme.colorScheme
    val radius by androidx.compose.animation.core.animateDpAsState(if (expanded) 28.dp else 20.dp,
        tween(ExpressiveMotion.Expand), label = "guideCorner")
    val container by androidx.compose.animation.animateColorAsState(
        if (expanded) colors.secondaryContainer else colors.surfaceContainerHigh,
        tween(ExpressiveMotion.Fade), label = "guideColor")
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(radius),
        color = container,
        contentColor = if (expanded) colors.onSecondaryContainer else colors.onSurface) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).expressiveClick { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = colors.primary, modifier = Modifier.size(24.dp))
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.KeyboardArrowDown, if (expanded) "Contraer consejo" else "Ampliar consejo", Modifier.rotate(rotation))
            }
            androidx.compose.animation.AnimatedVisibility(visible = expanded,
                enter = fadeIn(tween(ExpressiveMotion.Fade)) + expandVertically(tween(ExpressiveMotion.Expand)),
                exit = fadeOut(tween(ExpressiveMotion.Fade)) + shrinkVertically(tween(ExpressiveMotion.Expand))) {
                val blur by transition.animateDp(transitionSpec = { tween(ExpressiveMotion.Fade) }, label = "guideBlur") { state ->
                    if (disableBlur || android.os.Build.VERSION.SDK_INT < 31 || !android.animation.ValueAnimator.areAnimatorsEnabled() || state == EnterExitState.Visible) 0.dp else 6.dp
                }
                Column(Modifier.fillMaxWidth().blur(blur), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

/** Visual only: shared masked PIN indicator. No PIN digits are rendered. */
internal val ResultPinIndicatorShape = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) / 2f
    repeat(96) { i ->
        val angle = i * 2.0 * Math.PI / 96.0
        val r = radius * (0.92 + 0.08 * kotlin.math.cos(8.0 * angle))
        val x = size.width / 2f + (r * kotlin.math.cos(angle)).toFloat()
        val y = size.height / 2f + (r * kotlin.math.sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
