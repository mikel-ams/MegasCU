package com.ams.megascu.ui.modifiers

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ams.megascu.utils.DeviceUtils
import com.ams.megascu.ui.components.r15AlphaEdges

enum class BlurDirection {
    TOP,
    BOTTOM,
}

/**
 * Compatibility entry point: the previous implementation painted a surface-color gradient,
 * not a true Gaussian blur. Keep the signature, but use the shared transparent alpha mask.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.progressiveBlur(
    blurRadius: Float,
    height: Float,
    direction: BlurDirection = BlurDirection.TOP,
    showGradientOverlay: Boolean = true,
    edgeTreatment: BlurredEdgeTreatment = BlurredEdgeTreatment.Rectangle,
): Modifier = composed {
    if (!showGradientOverlay || !height.isFinite() || height <= 0f) this
    else r15AlphaEdges(
        top = if (direction == BlurDirection.TOP) 1f else 0f,
        bottom = if (direction == BlurDirection.BOTTOM) 1f else 0f,
        distance = with(LocalDensity.current) { height.toDp() }
    )
}

fun Modifier.progressiveBlur(
    maxRadius: Dp = 24.dp,
    direction: BlurDirection = BlurDirection.TOP,
    showGradientOverlay: Boolean = true,
    edgeTreatment: BlurredEdgeTreatment = BlurredEdgeTreatment.Rectangle,
): Modifier = composed {
    val density = LocalDensity.current
    val heightPx = with(density) { 32.dp.toPx() }
    val blurRadiusPx = with(density) { maxRadius.toPx() }
    progressiveBlur(
        blurRadius = blurRadiusPx,
        height = heightPx,
        direction = direction,
        showGradientOverlay = showGradientOverlay,
        edgeTreatment = edgeTreatment
    )
}
