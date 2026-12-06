@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ams.megascu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.unit.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SheetProgressTracker(
    sheetState: androidx.compose.material3.SheetState,
    geometry: R21SheetGeometry,
    onProgress: (Float) -> Unit
) {
    val reportProgress by rememberUpdatedState(onProgress)
    LaunchedEffect(sheetState, geometry) {
        snapshotFlow {
            val offset = runCatching { sheetState.requireOffset() }.getOrNull()
            val anchors = geometry.anchors()
            if (offset == null || anchors == null) 0f
            else R21MotionPolicy.sheetFraction(offset, anchors.first, anchors.second)
        }.collect { reportProgress(it) }
    }
    // Do not reset the registry here: the host retains an exit fade if a sheet
    // was removed programmatically before reaching its hidden anchor.
}


@Composable
fun BouncySheetContainer(
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        appeared = true
    }

    val targetVisible = appeared && isVisible

    val offscreenY = with(androidx.compose.ui.platform.LocalDensity.current) { 280.dp.toPx() }
    val translationY by animateFloatAsState(
        targetValue = if (targetVisible) 0f else offscreenY,
        animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "BouncySheetTranslation"
    )

    val alpha by animateFloatAsState(
        targetValue = if (targetVisible) 1f else 0f,
        animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "BouncySheetAlpha"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                this.translationY = translationY
                this.alpha = alpha
            },
        content = content
    )
}

@Composable
fun BouncyDialogContainer(
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    content: @Composable () -> Unit
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        appeared = true
    }

    val targetVisible = appeared && isVisible

    val scale by animateFloatAsState(
        targetValue = if (targetVisible) 1f else 0.85f,
        animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "BouncyDialogScale"
    )

    val translationY by animateFloatAsState(
        targetValue = if (targetVisible) 0f else 60f,
        animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "BouncyDialogTranslation"
    )

    val alpha by animateFloatAsState(
        targetValue = if (targetVisible) 1f else 0f,
        animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "BouncyDialogAlpha"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.translationY = translationY
                this.alpha = alpha
            },
        content = { content() }
    )
}
