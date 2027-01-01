package com.ams.megascu.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal const val R134_NEXT_LABEL = "Siguiente"
internal const val R134_FINISH_LABEL = "Comenzar experiencia MegasCU"

/** Variant B: crossfade and 8 dp vertical slide driven by pager position, not elapsed time. */
internal fun r134JourneyLabelBlend(pageProgress: Float): Float =
    ((pageProgress - .35f) / .30f).coerceIn(0f, 1f)

internal fun r134JourneyAnchorFits(top: Float, bottom: Float, y: Float, height: Float): Boolean =
    height > 0f && bottom - top >= height && y >= top && y + height <= bottom + 1f

/** One shared action. Stable enabled/disabled colors and a single accessible label. */
@Composable
internal fun R132JourneyButton(finalPage: Boolean, enabled: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, labelProgress: Float = if (finalPage) 1f else 0f) {
    val colors = MaterialTheme.colorScheme
    val blend = labelProgress.coerceIn(0f, 1f)
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 50.dp),
        shape = CircleShape, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary,
            disabledContainerColor = colors.primary, disabledContentColor = colors.onPrimary)) {
        // Both labels occupy the same measured region. Only their visual layers move.
        Box(Modifier.fillMaxSize().clipToBounds().clearAndSetSemantics {
            contentDescription = if (finalPage) R134_FINISH_LABEL else R134_NEXT_LABEL
        }, contentAlignment = Alignment.Center) {
            Row(Modifier.fillMaxWidth().graphicsLayer {
                alpha = 1f - blend
                translationY = -8.dp.toPx() * blend
            }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(R134_NEXT_LABEL, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(R134_FINISH_LABEL, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = blend
                    translationY = 8.dp.toPx() * (1f - blend)
                })
        }
    }
}

/** Visual geometry only: interpolates the radial silhouette from a circle. */
private fun expressiveCookie(lobes: Int, progress: Float, depth: Float = .13f): Shape = GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) / 2f
    val amount = progress.coerceIn(0f, 1f) * depth
    for (i in 0 until 120) {
        val angle = i * 2.0 * Math.PI / 120.0
        val r = radius * (1f - amount + amount * cos(lobes * angle).toFloat())
        val x = size.width / 2f + r * cos(angle).toFloat()
        val y = size.height / 2f + r * sin(angle).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Variant A: new shape only for a newly filled slot; other occupied slots stay unchanged. */
internal class R133PinShapeState {
    private val pool = listOf(3, 4, 5, 6, 7, 8, 9, 10)
    private val shapes = mutableStateListOf(4, 6, 7, 9)
    private var previousCount = 0
    private var lastShape = -1

    fun update(count: Int) {
        val next = count.coerceIn(0, 4)
        if (next > previousCount) {
            for (i in previousCount until next) {
                val active = shapes.take(i)
                val candidates = pool.filter { it != shapes[i] && it != lastShape && it !in active }
                val chosen = candidates.random()
                shapes[i] = chosen
                lastShape = chosen
            }
        }
        previousCount = next
    }

    fun lobes(index: Int): Int = shapes[index.coerceIn(0, 3)]
}

@Composable
internal fun rememberR133PinShapes(count: Int, phase: Int = 0): R133PinShapeState {
    val state = remember(phase) { R133PinShapeState() }
    SideEffect { state.update(count) }
    return state
}

@Composable
internal fun r133PinShape(index: Int, filled: Boolean, state: R133PinShapeState): Shape {
    val lobes = state.lobes(index)
    val progress by animateFloatAsState(if (filled) 1f else 0f,
        animationSpec = tween(240, easing = FastOutSlowInEasing), label = "pinMorph_$index")
    return remember(lobes, progress) { expressiveCookie(lobes, progress) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun R132FinishCookie(active: Boolean, modifier: Modifier = Modifier) {
    val phase = rememberSaveable { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    val running = active && LocalMotionPolicy.current.loopsEnabled
    LaunchedEffect(running, owner) {
        if (!running) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val start = phase.floatValue
            animate(start, start + 360f, animationSpec = infiniteRepeatable(tween<Float>(12_000, easing = LinearEasing))) { angle, _ ->
                phase.floatValue = angle % 360f
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val cookie = remember { MaterialShapes.Cookie9Sided.toShape() }
    Box(modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Surface(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = phase.floatValue },
            shape = cookie, color = colors.primary, shadowElevation = 4.dp) {}
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(44.dp))
    }
}

/** Do not draw a fade on an edge unless more content exists in that direction. */
@Composable
internal fun Modifier.r132RecordEdges(state: LazyListState): Modifier {
    return r15AlphaEdges(state)
}

/** Shared-axis X with matching timing and a restrained offset. */
internal fun r132CategoryTransition(direction: Int, motion: Boolean = true): ContentTransform =
    r30SharedAxis(direction, motion)

internal data class R132GuideTopic(val id: String, val label: String, val title: String, val icon: ImageVector, val content: @Composable () -> Unit)

@Composable
internal fun R132GuideTopics(topics: List<R132GuideTopic>) {
    if (topics.isEmpty()) return
    var selected by rememberSaveable { mutableStateOf(topics.first().id) }
    val current = topics.firstOrNull { it.id == selected } ?: topics.first()
    val motion = LocalMotionPolicy.current.loopsEnabled
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Consejos útiles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        ConnectedSegmentedGroup(items = topics.map { SegmentOption(it.id, it.label, null) }, selectedValue = current.id,
            onItemSelected = { selected = it }, showDotIndicator = false, tonalUnselected = true,
            modifier = Modifier.fillMaxWidth())
        AnimatedContent(targetState = current.id, transitionSpec = {
            r132CategoryTransition(if (topics.indexOfFirst { it.id == targetState } > topics.indexOfFirst { it.id == initialState }) 1 else -1, motion)
        }, label = "guideTopic") { id ->
            val topic = topics.first { it.id == id }
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.r133Card,
                contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(topic.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    }
                    topic.content()
                }
            }
        }
    }
}
