package com.ams.megascu.ui.components

import android.os.Build
import android.view.View
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One activity-scoped stack; native dialogs remain separate windows. A layer only
 * affects content below it. An exiting layer retains its contribution until zero. */
private class R21Layer(val isSheet: Boolean) {
    var fraction by mutableFloatStateOf(0f)
    var animation: Job? = null
}

private class R21BackdropController(private val scope: CoroutineScope) {
    private val layers = mutableStateListOf<R21Layer>()
    var disabled by mutableStateOf(false)

    fun attach(layer: R21Layer, modal: Boolean) {
        layer.animation?.cancel()
        layers.remove(layer)
        layers.add(layer)
        if (modal) animateTo(layer, 1f, false)
    }

    fun detach(layer: R21Layer) = animateTo(layer, 0f, true)

    private fun animateTo(layer: R21Layer, target: Float, remove: Boolean) {
        layer.animation?.cancel()
        layer.animation = scope.launch {
            if (layer.fraction != target) {
                animate(layer.fraction, target, animationSpec = tween(R21MotionPolicy.ModalDurationMs)) { value, _ ->
                    layer.fraction = value.coerceIn(0f, 1f)
                }
            }
            layer.fraction = target
            if (remove) layers.remove(layer)
        }
    }

    fun sheetScale(): Float {
        if (disabled) return 1f
        val fraction = layers.asSequence().filter { it.isSheet }
            .maxOfOrNull { it.fraction } ?: 0f
        return 1f - 0.06f * fraction.coerceIn(0f, 1f)
    }

    fun blurAbove(layer: R21Layer?): Dp {
        if (disabled || Build.VERSION.SDK_INT < 31) return 0.dp
        val index = if (layer == null) -1 else layers.indexOf(layer)
        if (layer != null && index < 0) return 0.dp
        return (R21MotionPolicy.MaxBlurDp * R21MotionPolicy.maxAbove(layers.map { it.fraction }, index)).dp
    }
}

private val LocalR21Backdrop = compositionLocalOf<R21BackdropController?> { null }
internal val LocalR21SheetProgress = compositionLocalOf<() -> Float> { { 1f } }

@Composable
private fun Modifier.r21Blur(controller: R21BackdropController?, layer: R21Layer?): Modifier {
    val radius = controller?.blurAbove(layer) ?: 0.dp
    return if (radius > 0.dp) blur(radius) else this
}

@Composable
internal fun R21BackdropHost(disabled: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { R21BackdropController(scope) }
    val reduceMotion = LocalMotionPolicy.current.reduceMotion
    SideEffect { controller.disabled = disabled }
    CompositionLocalProvider(LocalR21Backdrop provides controller) {
        // Only the activity content is scaled, never the sheet window or its anchors.
        Box(modifier.r21Blur(controller, null).graphicsLayer {
            val scale = if (reduceMotion || disabled) 1f else controller.sheetScale()
            scaleX = scale
            scaleY = scale
        }, propagateMinConstraints = true, content = content)
    }
}

@Composable
private fun rememberR21Layer(modal: Boolean): R21Layer {
    val controller = LocalR21Backdrop.current
    val layer = remember(controller, modal) { R21Layer(isSheet = !modal) }
    DisposableEffect(controller, layer) {
        controller?.attach(layer, modal)
        onDispose { controller?.detach(layer) }
    }
    return layer
}

@Composable
internal fun R21Dialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    val controller = LocalR21Backdrop.current
    val layer = rememberR21Layer(modal = true)
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        Box(Modifier.r21Blur(controller, layer), propagateMinConstraints = true) { content() }
    }
}

@Composable
internal fun R21AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    val controller = LocalR21Backdrop.current
    val layer = rememberR21Layer(modal = true)
    AlertDialog(onDismissRequest = onDismissRequest, confirmButton = confirmButton,
        modifier = modifier.r21Blur(controller, layer), dismissButton = dismissButton,
        icon = icon, title = title, text = text, shape = shape, containerColor = containerColor,
        iconContentColor = iconContentColor, titleContentColor = titleContentColor,
        textContentColor = textContentColor, tonalElevation = tonalElevation, properties = properties)
}

/** Measure the same inner sheet layout as Material's anchors. The outer height
 * accounts for caller padding (for example statusBarsPadding + 40.dp). */
internal class R21SheetGeometry {
    var windowHeight by mutableIntStateOf(0)
    var outerHeight by mutableIntStateOf(0)
    var innerHeight by mutableIntStateOf(0)
    fun anchors(): Pair<Float, Float>? = R21MotionPolicy.measuredAnchors(windowHeight, outerHeight, innerHeight)
}

@Composable
private fun R21MeasureSheetWindow(geometry: R21SheetGeometry) {
    // LocalView is resolved INSIDE the modal's own Compose window, not the activity.
    val view = LocalView.current
    DisposableEffect(view, geometry) {
        fun measure() { geometry.windowHeight = view.height }
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> measure() }
        view.addOnLayoutChangeListener(listener)
        measure()
        onDispose { view.removeOnLayoutChangeListener(listener) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun R21ModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    onProgress: (Float) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val controller = LocalR21Backdrop.current
    val layer = rememberR21Layer(modal = false)
    val geometry = remember(sheetState) { R21SheetGeometry() }
    val reportProgress by rememberUpdatedState(onProgress)
    DisposableEffect(sheetState) { onDispose { reportProgress(0f) } }
    SheetProgressTracker(sheetState, geometry) { fraction ->
        layer.fraction = fraction
        reportProgress(fraction)
    }
    val reduceMotion = LocalMotionPolicy.current.reduceMotion
    val progress = remember(layer, reduceMotion) { { if (reduceMotion) 1f else layer.fraction } }
    // Only the common R17 shape is morphed; custom caller shapes are preserved.
    val sheetShape = if (!reduceMotion && shape == r17SheetShape) {
        val radius = (16f + 12f * layer.fraction).dp
        RoundedCornerShape(topStart = radius, topEnd = radius)
    } else shape
    val sheetHandle: (@Composable () -> Unit)? = if (dragHandle == null) null else {
        { CompositionLocalProvider(LocalR21SheetProgress provides progress) { dragHandle() } }
    }
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState,
        modifier = Modifier.onSizeChanged { geometry.outerHeight = it.height }
            .then(modifier)
            .onSizeChanged { geometry.innerHeight = it.height }
            .r21Blur(controller, layer),
        sheetMaxWidth = sheetMaxWidth, shape = sheetShape, containerColor = containerColor,
        contentColor = contentColor, tonalElevation = tonalElevation, dragHandle = sheetHandle,
        // Preserve each sheet's original shade while fading it with the sheet position.
        scrimColor = scrimColor.copy(alpha = scrimColor.alpha * layer.fraction),
        contentWindowInsets = contentWindowInsets) {
        R21MeasureSheetWindow(geometry)
        content()
    }
}

/** Identical progress component for the MegasCU and ETECSA APK dialogs. */
@Composable
internal fun R21UpdateProgress(progress: Float?) {
    val colors = MaterialTheme.colorScheme
    val modifier = Modifier.fillMaxWidth().height(12.dp)
    if (progress != null && progress.isFinite() && progress >= 0f) {
        LinearWavyProgressIndicator(progress = progress.coerceIn(0f, 1f), modifier = modifier,
            color = colors.primary, trackColor = colors.primary.copy(alpha = 0.2f),
            strokeWidth = 4.dp, amplitude = 0.6.dp, waveLength = 20.dp)
    } else {
        LinearProgressIndicator(modifier = modifier, color = colors.primary,
            trackColor = colors.primary.copy(alpha = 0.2f))
    }
}
