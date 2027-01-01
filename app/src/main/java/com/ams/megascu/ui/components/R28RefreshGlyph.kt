package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun R28RefreshGlyph(refreshing: Boolean, useWavyProgress: Boolean, indicatorType: String,
    color: Color, size: Dp = 26.dp) {
    val motion = LocalMotionPolicy.current
    val scheme = MaterialTheme.motionScheme
    val content: @Composable (Boolean) -> Unit = { loading ->
        // When leaving the state, do not keep an animated loader alive in outgoing content.
        if (loading && refreshing && motion.loopsEnabled) {
            when {
                useWavyProgress && indicatorType == "circular_wavy" ->
                    CircularWavyProgressIndicator(Modifier.size(size), color = color, trackColor = color.copy(alpha = .25f))
                useWavyProgress && indicatorType == "circular_standard" ->
                    CircularProgressIndicator(Modifier.size(size), color = color, strokeWidth = 2.5.dp)
                else -> ShapeMorphingLoadingIndicator(Modifier.size(size), color = color)
            }
        } else {
            Icon(if (loading) Icons.Rounded.HourglassEmpty else Icons.Rounded.Refresh, null,
                modifier = Modifier.size(size), tint = color)
        }
    }
    val semantics = Modifier.size(size).clearAndSetSemantics {
        contentDescription = "Actualizar"
        if (refreshing) {
            stateDescription = "Actualizando datos"
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }
    }
    if (!motion.loopsEnabled) androidx.compose.foundation.layout.Box(semantics) { content(refreshing) }
    else AnimatedContent(refreshing, modifier = semantics, transitionSpec = {
        (fadeIn(scheme.fastEffectsSpec()) + scaleIn(scheme.fastSpatialSpec(), initialScale = .8f)) togetherWith
            (fadeOut(scheme.fastEffectsSpec()) + scaleOut(scheme.fastSpatialSpec(), targetScale = .8f))
    }, label = "refreshGlyph") { content(it) }
}
