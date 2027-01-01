@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ams.megascu.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateBounds
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.animateSizeAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

internal enum class GuidedTarget(val title: String, val explanation: String) {
    Refresh("Actualiza tu información", "Consulta el saldo y tus paquetes sin escribir códigos."),
    Resources("Tus recursos disponibles", "Consulta saldo, datos, bono .CU, llamadas y mensajes."),
    Expiry("Días de vigencia", "Mira cuánto tiempo queda antes del vencimiento."),
    Calendar("Calendario de vencimientos", "Revisa las fechas de expiración de tus paquetes."),
    Usage("Controla tu consumo", "Compara el consumo de hoy con el límite recomendado."),
    History("Tu historial de datos", "Revisa tu evolución y los registros anteriores."),
    Queries("Consultas rápidas", "Accede a tus consultas habituales sin escribir códigos."),
    Purchase("Compra de paquetes", "Encuentra los planes disponibles desde Comprar."),
    Guide("Consejos para aprovechar MegasCU", "Descubre consejos y aprende a aprovechar todas las funciones de MegasCU."),
    Settings("Personaliza MegasCU", "Cambia el tema, las alertas y otras opciones en Ajustes.")
}

internal fun guidedTargets(simple: Boolean): List<GuidedTarget> = if (simple) {
    listOf(GuidedTarget.Refresh, GuidedTarget.Resources, GuidedTarget.Expiry, GuidedTarget.Calendar, GuidedTarget.Settings)
} else GuidedTarget.entries

internal data class GuidedAnchor(val requester: BringIntoViewRequester, val bounds: Rect, val radiusDp: Int)
internal class GuidedAnchors {
    val entries = mutableStateMapOf<GuidedTarget, GuidedAnchor>()
}
internal val LocalGuidedAnchors = compositionLocalOf<GuidedAnchors?> { null }
internal val LocalGuidedCoach = compositionLocalOf { false }

internal fun Modifier.hideFromGuidedCoach(): Modifier = composed {
    if (LocalGuidedCoach.current) clearAndSetSemantics {} else this
}

internal fun Modifier.guidedAnchor(target: GuidedTarget, radiusDp: Int): Modifier = composed {
    val registry = LocalGuidedAnchors.current ?: return@composed this
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(registry, requester, target) {
        onDispose {
            if (registry.entries[target]?.requester === requester) registry.entries.remove(target)
        }
    }
    bringIntoViewRequester(requester).onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            registry.entries[target] = GuidedAnchor(requester, coordinates.boundsInRoot(), radiusDp)
        }
    }
}

/** The visual overlay is a sibling. Only the original Home observes the pointer gate. */
internal fun Modifier.guidedPointerGate(
    allow: () -> Rect?,
    obscureSemantics: Boolean
): Modifier = composed {
    val currentAllow by rememberUpdatedState(allow)
    var root by remember { mutableStateOf(Offset.Zero) }
    val gate = onGloballyPositioned { root = it.positionInRoot() }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val allowed = currentAllow()?.contains(down.position + root) == true
            if (!allowed) down.consume()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { change -> if (!allowed || change.id != down.id) change.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
    if (obscureSemantics) gate.clearAndSetSemantics {} else gate
}

internal class CoachRefreshOnce {
    private var handled = false

    fun run(action: () -> Unit) {
        if (handled) return
        handled = true
        action()
    }
}

internal fun guidedCandidates(steps: List<GuidedTarget>, start: Int, direction: Int): List<Int> =
    if (direction < 0) (start downTo 0).filter { it in steps.indices }
    else (start..steps.lastIndex).filter { it in steps.indices }

@Composable
internal fun GuidedTour(registry: GuidedAnchors, simple: Boolean, disableBlurEffects: Boolean = false, onDismiss: () -> Unit) {
    val steps = remember(simple) { guidedTargets(simple) }
    var index by rememberSaveable(simple) { mutableIntStateOf(0) }
    var requested by rememberSaveable(simple) { mutableIntStateOf(index) }
    var direction by rememberSaveable(simple) { mutableIntStateOf(1) }
    var ready by remember { mutableStateOf(false) }
    val target = steps.getOrNull(index)
    val anchor = target?.let { registry.entries[it] }?.takeIf { it.bounds.width > 0 && it.bounds.height > 0 }
    val dismiss by rememberUpdatedState(onDismiss)
    BackHandler { dismiss() }

    LaunchedEffect(registry, steps, requested, direction) {
        ready = false
        for (candidate in guidedCandidates(steps, requested, direction)) {
            val id = steps[candidate]
            val available = withTimeoutOrNull(450) {
                snapshotFlow { registry.entries[id] }.first { it != null }
            } ?: continue
            val visible = withTimeoutOrNull(900) {
                available.requester.bringIntoView()
                snapshotFlow { registry.entries[id]?.bounds }
                    .first { it != null && it.width > 0 && it.height > 0 }
            } ?: continue
            if (visible.width <= 0f) continue
            index = candidate
            ready = true
            return@LaunchedEffect
        }
        if (direction > 0 || anchor == null) dismiss() else ready = true
    }

    LaunchedEffect(ready, target, anchor != null) {
        if (ready && anchor == null) {
            ready = false
            direction = 1
            requested = index + 1
        }
    }
    val motion = LocalMotionPolicy.current.loopsEnabled
    SpotlightFrame(anchor, coach = false) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().semantics { paneTitle = "Tutorial de MegasCU" }
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val travel = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }
                AnimatedContent(
                    targetState = index,
                    transitionSpec = {
                        val sign = if (targetState > initialState) 1 else -1
                        if (!motion) (EnterTransition.None togetherWith ExitTransition.None) using null
                        else (fadeIn(tween(240)) + slideInVertically(tween(300)) { travel * sign }) togetherWith
                            (fadeOut(tween(140)) + slideOutVertically(tween(160)) { -travel * sign }) using null
                    },
                    label = "guidedStepMotion"
                ) { step ->
                    val item = steps.getOrNull(step) ?: return@AnimatedContent
                    val blurRadius by transition.animateDp(transitionSpec = { tween(180) }, label = "guidedStepBlur") {
                        if (!motion || it == EnterExitState.Visible || disableBlurEffects ||
                            android.os.Build.VERSION.SDK_INT < 31) 0.dp else 4.dp
                    }
                    Column(Modifier.fillMaxWidth().blur(blurRadius).then(
                        if (step == index) Modifier else Modifier.clearAndSetSemantics { }
                    ), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(when (item) {
                                GuidedTarget.Refresh -> Icons.Rounded.Refresh
                                GuidedTarget.Resources -> Icons.Rounded.SimCard
                                GuidedTarget.Expiry -> Icons.Rounded.Schedule
                                GuidedTarget.Calendar -> Icons.Rounded.CalendarMonth
                                GuidedTarget.Usage -> Icons.Rounded.DataUsage
                                GuidedTarget.History -> Icons.Rounded.History
                                GuidedTarget.Queries -> Icons.Rounded.Phone
                                GuidedTarget.Purchase -> Icons.Rounded.ShoppingCart
                                GuidedTarget.Guide -> Icons.Rounded.Lightbulb
                                GuidedTarget.Settings -> Icons.Rounded.Settings
                            }, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Paso ${step + 1} de ${steps.size}", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(item.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        Text(item.explanation, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExpressiveTextButton(onClick = { dismiss() }) { Text("Omitir") }
                    if (index > 0) ExpressiveOutlinedButton(enabled = ready, onClick = {
                        ready = false
                        direction = -1
                        requested = index - 1
                    }) { Text("Atrás") }
                    val final = steps.drop(index + 1).none { registry.entries[it] != null }
                    ExpressiveButton(enabled = ready, onClick = {
                        if (final) dismiss() else {
                            ready = false
                            direction = 1
                            requested = index + 1
                        }
                    }) { Text(if (final) "Finalizar" else "Siguiente") }
                }
            }
        }
    }
}

@Composable
internal fun GuidedRefreshCoach(anchor: GuidedAnchor, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    SpotlightFrame(anchor, coach = true) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().semantics { paneTitle = "Actualizar en MegasCU" }
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Primeros pasos", style = MaterialTheme.typography.labelMedium)
                Text("¡Empecemos!", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                Text("Toca el botón para actualizar tu saldo y tus megas.", style = MaterialTheme.typography.bodyMedium)
                ExpressiveTextButton(onClick = onDismiss) { Text("Omitir") }
            }
        }
    }
}

/** Draws only outside the cutout. Nothing in the canvas handles input or clears underlying pixels. */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun SpotlightFrame(anchor: GuidedAnchor?, coach: Boolean, message: @Composable () -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val paddingPx = with(density) { (if (coach) 4.dp else 6.dp).toPx() }
    val target = anchor?.bounds?.translate(-origin)?.inflate(paddingPx)
    val center = target?.center ?: Offset.Zero
    val size = target?.size ?: Size.Zero
    val motion = LocalMotionPolicy.current.loopsEnabled
    val fixed = coach || !motion
    val offset by animateOffsetAsState(center, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "spotlightPosition")
    val extent by animateSizeAsState(size, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "spotlightSize")
    val radius by animateFloatAsState(
        with(density) { (anchor?.radiusDp ?: 0).dp.toPx() + paddingPx },
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "spotlightRadius"
    )
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val opacity by animateFloatAsState(if (entered || !motion) 1f else 0f, tween(300), label = "spotlightEntrance")
    val decorativePulse = remember { Animatable(1f) }
    LaunchedEffect(coach, motion) {
        decorativePulse.snapTo(1f)
        if (coach && motion) repeat(2) {
            decorativePulse.animateTo(0.55f, tween(260))
            decorativePulse.animateTo(1f, tween(300))
        }
    }
    val accent = MaterialTheme.colorScheme.inversePrimary
    val insets = WindowInsets.safeDrawing
    LookaheadScope {
        val bubbleMotion = if (fixed || target == null) Modifier else Modifier.animateBounds(this,
            boundsTransform = { _, _ -> tween(350) })
        Layout(
            modifier = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
                .semantics { isTraversalGroup = true },
            content = {
                Canvas(Modifier.fillMaxSize()) {
                    val drawCenter = if (fixed) center else offset
                    val drawSize = if (fixed) size else extent
                    val rect = Rect(drawCenter - Offset(drawSize.width / 2, drawSize.height / 2), drawSize)
                    if (target == null || rect.width <= 0 || rect.height <= 0) {
                        drawRect(Color.Black.copy(alpha = 0.48f * opacity))
                        return@Canvas
                    }
                    val corner = if (fixed) (anchor?.radiusDp ?: 0).dp.toPx() + paddingPx else radius
                    val opening = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(corner))) }
                    clipPath(opening, clipOp = ClipOp.Difference) {
                        drawRect(Color.Black.copy(alpha = (if (coach) 0.43f else 0.48f) * opacity))
                    }
                    drawPath(
                        opening,
                        accent.copy(alpha = opacity * (if (coach) decorativePulse.value else 1f)),
                        style = Stroke(2.dp.toPx())
                    )
                }
                Box(bubbleMotion) { message() }
            }
        ) { children, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val inset = 16.dp.roundToPx()
            val top = insets.getTop(this) + inset
            val bottom = (height - insets.getBottom(this) - inset).coerceAtLeast(top)
            val horizontalGap = 14.dp.roundToPx()
            val left = insets.getLeft(this, layoutDirection) + inset
            val right = (width - insets.getRight(this, layoutDirection) - inset).coerceAtLeast(left)
            val gap = 14.dp.roundToPx()
            val bounds = target ?: Rect(0f, height / 2f, width.toFloat(), height / 2f)
            val aboveBottom = (bounds.top.roundToInt() - gap).coerceIn(top, bottom)
            val belowTop = (bounds.bottom.roundToInt() + gap).coerceIn(top, bottom)
            val above = aboveBottom - top
            val below = bottom - belowTop
            val placeAbove = above >= below
            val leftSpace = (bounds.left.roundToInt() - horizontalGap - left).coerceAtLeast(0)
            val rightStart = bounds.right.roundToInt() + horizontalGap
            val rightSpace = (right - rightStart).coerceAtLeast(0)
            val sideWidth = maxOf(leftSpace, rightSpace)
            val useSide = maxOf(above, below) < 180.dp.roundToPx() && sideWidth >= 220.dp.roundToPx()
            val maxMessageWidth = (if (useSide) sideWidth else right - left).coerceIn(0, 380.dp.roundToPx())
            val canvas = children[0].measure(Constraints.fixed(width, height))
            val bubble = children[1].measure(Constraints(
                maxWidth = maxMessageWidth,
                maxHeight = if (useSide) bottom - top else maxOf(above, below)
            ))
            val x = if (useSide) {
                if (leftSpace >= rightSpace) bounds.left.roundToInt() - horizontalGap - bubble.width else rightStart
            } else {
                (bounds.center.x.roundToInt() - bubble.width / 2).coerceIn(left, (right - bubble.width).coerceAtLeast(left))
            }
            val y = if (useSide) {
                (bounds.center.y.roundToInt() - bubble.height / 2).coerceIn(top, bottom - bubble.height)
            } else if (placeAbove) aboveBottom - bubble.height else belowTop
            layout(width, height) {
                canvas.place(0, 0)
                bubble.place(x, y)
            }
        }
    }
}
