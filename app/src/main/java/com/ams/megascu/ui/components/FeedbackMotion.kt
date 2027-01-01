package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ams.megascu.ui.viewmodel.ManualRefreshConfirmation
import com.ams.megascu.ui.viewmodel.UssdUiState
import kotlin.math.cos
import kotlin.math.sin

/** Only use platform feedback, honoring the system's touch feedback settings. */
internal enum class MegasFeedback(val type: HapticFeedbackType) {
    Action(HapticFeedbackType.ContextClick),
    Selection(HapticFeedbackType.SegmentTick),
    Confirm(HapticFeedbackType.Confirm),
    Reject(HapticFeedbackType.Reject),
    ToggleOn(HapticFeedbackType.ToggleOn),
    ToggleOff(HapticFeedbackType.ToggleOff),
    LongPress(HapticFeedbackType.LongPress)
}

internal fun HapticFeedback.megasFeedback(feedback: MegasFeedback) = performHapticFeedback(feedback.type)

internal fun Modifier.simSelectionSemantics(slot: Int): Modifier = semantics {
    stateDescription = "SIM $slot seleccionada"
}

internal enum class QueryFeedbackPhase(val description: String?) {
    Idle(null), Running("Consultando…"), Success("Consulta completada"), Failure("Error · reintentar")
}

/** The title is necessary: Saldo and Vigencia can share the same USSD code. */
internal fun queryFeedbackPhase(code: String, title: String, state: UssdUiState?): QueryFeedbackPhase = when (state) {
    is UssdUiState.Executing -> if (state.code == code && state.title == title) QueryFeedbackPhase.Running else QueryFeedbackPhase.Idle
    is UssdUiState.Success -> if (state.code == code && state.title == title) QueryFeedbackPhase.Success else QueryFeedbackPhase.Idle
    is UssdUiState.Error -> if (state.code == code && state.title == title) QueryFeedbackPhase.Failure else QueryFeedbackPhase.Idle
    else -> QueryFeedbackPhase.Idle
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OperationFeedbackIcon(
    phase: QueryFeedbackPhase,
    idleIcon: ImageVector,
    size: Dp,
    glyphSize: Dp,
    idleRadius: Dp,
    idleContainer: Color,
    idleForeground: Color
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionPolicy.current
    val scheme = MaterialTheme.motionScheme
    val terminal = phase == QueryFeedbackPhase.Success || phase == QueryFeedbackPhase.Failure
    val corner by animateDpAsState(
        targetValue = if (phase == QueryFeedbackPhase.Idle) idleRadius else size / 2f,
        animationSpec = if (motion.reduceMotion) snap() else scheme.fastSpatialSpec(),
        label = "operationIconCorner"
    )
    val lobes = remember { Animatable(0f) }
    LaunchedEffect(terminal, motion.reduceMotion) {
        if (!terminal) lobes.snapTo(0f)
        else if (motion.reduceMotion) lobes.snapTo(1f)
        else lobes.animateTo(1f, scheme.fastEffectsSpec())
    }
    // Small isolated surface: no layout-size change, no repeating decoration.
    val lobeAmount = if (motion.reduceMotion && terminal) 1f else lobes.value.coerceIn(0f, 1f)
    val shape = if (terminal) remember(lobeAmount) {
        GenericShape { bounds, _ ->
            val radius = minOf(bounds.width, bounds.height) / 2f
            repeat(144) { i ->
                val a = i * 2.0 * Math.PI / 144.0
                val r = radius * (1.0 - 0.09 * lobeAmount + 0.09 * lobeAmount * cos(8.0 * a))
                val x = bounds.width / 2f + (r * cos(a)).toFloat()
                val y = bounds.height / 2f + (r * sin(a)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    } else RoundedCornerShape((if (motion.reduceMotion) {
        if (phase == QueryFeedbackPhase.Idle) idleRadius else size / 2f
    } else corner).coerceIn(0.dp, size / 2f))
    val background = when (phase) {
            QueryFeedbackPhase.Idle -> idleContainer
            QueryFeedbackPhase.Failure -> colors.errorContainer
            else -> colors.primaryContainer
    }
    val foreground = when (phase) {
        QueryFeedbackPhase.Idle -> idleForeground
        QueryFeedbackPhase.Failure -> colors.onErrorContainer
        else -> colors.onPrimaryContainer
    }
    Surface(modifier = Modifier.size(size), shape = shape, color = background) {
        Box(contentAlignment = Alignment.Center) {
            val glyph: @Composable (QueryFeedbackPhase) -> Unit = { visiblePhase ->
                val tint = foreground
                if (visiblePhase == QueryFeedbackPhase.Running && motion.loopsEnabled && phase == QueryFeedbackPhase.Running) {
                    ShapeMorphingLoadingIndicator(Modifier.size(glyphSize), color = tint)
                } else {
                    Icon(when (visiblePhase) {
                        QueryFeedbackPhase.Idle -> idleIcon
                        QueryFeedbackPhase.Running -> Icons.Rounded.HourglassEmpty
                        QueryFeedbackPhase.Success -> Icons.Rounded.CheckCircle
                        QueryFeedbackPhase.Failure -> Icons.Rounded.Error
                    }, contentDescription = null, tint = tint,
                        modifier = Modifier.size(glyphSize))
                }
            }
            if (!motion.loopsEnabled) glyph(phase)
            else AnimatedContent(targetState = phase, modifier = Modifier.size(glyphSize),
                transitionSpec = {
                    (fadeIn(scheme.fastEffectsSpec()) + scaleIn(scheme.fastSpatialSpec(), initialScale = 0.76f)) togetherWith
                        (fadeOut(scheme.fastEffectsSpec()) + scaleOut(scheme.fastSpatialSpec(), targetScale = 0.82f))
                },
                label = "operationGlyph") { glyph(it) }
        }
    }
}

internal data class ResourceUpdateStamp(val slot: Int, val subscriptionId: Int?, val updatedAt: Long?)
internal val LocalResourceUpdateStamp = compositionLocalOf<ResourceUpdateStamp?> { null }

/** True only after the actual Splash exit; previews and isolated components default to ready. */
internal val LocalHomeEntranceReady = compositionLocalOf { true }

internal fun shouldEmphasizeResource(previous: ResourceUpdateStamp?, current: ResourceUpdateStamp?, changed: Boolean): Boolean =
    changed && previous != null && current != null && previous.slot == current.slot &&
        previous.subscriptionId == current.subscriptionId && previous.updatedAt != null && current.updatedAt != null &&
        previous.updatedAt != current.updatedAt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ResourceValueFeedback(value: AnnotatedString, style: TextStyle, color: Color, modifier: Modifier) {
    val stamp = LocalResourceUpdateStamp.current
    val motion = LocalMotionPolicy.current
    val scheme = MaterialTheme.motionScheme
    key(stamp?.slot, stamp?.subscriptionId, stamp?.updatedAt != null) {
        var previous by remember { mutableStateOf(stamp to value) }
        val emphasis = remember { Animatable(0f) }
        LaunchedEffect(stamp, value, motion.reduceMotion, motion.powerSaver) {
            val changed = shouldEmphasizeResource(previous.first, stamp, previous.second != value)
            previous = stamp to value
            if (changed && motion.loopsEnabled) {
                emphasis.snapTo(1f)
                emphasis.animateTo(0f, scheme.slowEffectsSpec())
            } else emphasis.snapTo(0f)
        }
        val decorated = modifier.drawBehind {
            val amount = emphasis.value.coerceIn(0f, 1f)
            if (amount > 0f) drawRoundRect(color.copy(alpha = 0.14f * amount), cornerRadius = CornerRadius(6.dp.toPx()))
        }
        val prefix = value.text.takeWhile { it.isDigit() || it in ".,-" }
        val suffix = value.text.drop(prefix.length)
        // Non-numeric values, large type, different units or digit counts retain the original text layout.
        if (!motion.loopsEnabled || prefix.isEmpty() || prefix.none { it.isDigit() } ||
            androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f ||
            androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360) {
            Text(value, style = style, color = color, maxLines = 1, softWrap = false, modifier = decorated)
        } else key(prefix.map { if (it.isDigit()) '#' else it }.joinToString(""), suffix) {
            Row(decorated.clearAndSetSemantics { text = value }, verticalAlignment = Alignment.Bottom) {
                prefix.forEachIndexed { index, char ->
                    val part = value.subSequence(index, index + 1)
                    if (!char.isDigit()) {
                        Text(part, style = style, color = color, maxLines = 1, softWrap = false)
                    } else {
                        key(index) {
                            AnimatedContent(
                                targetState = part,
                                modifier = Modifier.clipToBounds(),
                                transitionSpec = {
                                    val direction = if (targetState.text >= initialState.text) 1 else -1
                                    (slideInVertically { it * direction } + fadeIn(scheme.fastEffectsSpec())) togetherWith
                                        (slideOutVertically { -it * direction } + fadeOut(scheme.fastEffectsSpec()))
                                },
                                label = "resourceDigit"
                            ) { digit ->
                                Text(digit, style = style, color = color, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
                if (suffix.isNotEmpty()) Text(value.subSequence(prefix.length, value.length),
                    style = style, color = color, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Preserve the existing initial reveal, but do not replay fake zero values on a SIM switch. */
@Composable
internal fun rememberSimResourceReveal(slot: Int, hasData: Boolean): Boolean {
    val motion = LocalMotionPolicy.current
    val entranceReady = LocalHomeEntranceReady.current
    val firstSlot = rememberSaveable { slot }
    var switched by rememberSaveable { mutableStateOf(false) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val immediate = switched || slot != firstSlot || motion.reduceMotion
    LaunchedEffect(slot, hasData, immediate, entranceReady) {
        if (slot != firstSlot) switched = true
        if (hasData && !revealed && (entranceReady || immediate)) {
            revealed = true
        }
    }
    return immediate || revealed
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveSimLabel(slot: Int, style: TextStyle, color: Color) {
    val motion = LocalMotionPolicy.current
    val scheme = MaterialTheme.motionScheme
    val label: @Composable (Int) -> Unit = { Text("SIM $it", style = style, color = color, maxLines = 1) }
    if (motion.reduceMotion) label(slot)
    else AnimatedContent(targetState = slot,
        transitionSpec = {
            (slideInVertically(scheme.fastSpatialSpec()) { if (targetState > initialState) it / 3 else -it / 3 } + fadeIn(scheme.fastEffectsSpec())) togetherWith
                (slideOutVertically(scheme.fastSpatialSpec()) { if (targetState > initialState) -it / 3 else it / 3 } + fadeOut(scheme.fastEffectsSpec()))
        }, label = "selectedSim") { label(it) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RefreshConfirmationBanner(confirmation: ManualRefreshConfirmation?, onPresented: (Long) -> Unit) {
    val motion = LocalMotionPolicy.current
    val scheme = MaterialTheme.motionScheme
    val content: @Composable (ManualRefreshConfirmation?) -> Unit = { value ->
        value?.let { event ->
            LaunchedEffect(event.id) { onPresented(event.id) }
            Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(24.dp))
                    Text(event.message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    if (motion.reduceMotion) content(confirmation)
    else AnimatedContent(targetState = confirmation,
        transitionSpec = { fadeIn(scheme.fastEffectsSpec()) togetherWith fadeOut(scheme.fastEffectsSpec()) },
        label = "refreshConfirmation") { content(it) }
}
