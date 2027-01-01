@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ams.megascu.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

@Composable
fun MegasBottomBar(
    onOpenPlanes: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onShowAbout: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
    isRefreshing: Boolean = false,
    useWavyProgress: Boolean = false,
    refreshIndicatorType: String = "loading_indicator",
    disableBlur: Boolean = false,
    hasPurchaseAlert: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extraBottomPadding = if (navBottomPadding > 20.dp) 2.dp else 6.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = extraBottomPadding),
        contentAlignment = Alignment.Center
    ) {
        val fontScale = LocalDensity.current.fontScale
        val motion = LocalMotionPolicy.current
        val scheme = MaterialTheme.motionScheme
        val comprarInteraction = remember { MutableInteractionSource() }
        val refreshInteraction = remember { MutableInteractionSource() }
        val consejosInteraction = remember { MutableInteractionSource() }
        val buyPressed by comprarInteraction.collectIsPressedAsState()
        val refreshPressed by refreshInteraction.collectIsPressedAsState()
        val guidePressed by consejosInteraction.collectIsPressedAsState()
        val available = (minOf(maxWidth, 312.dp) - 32.dp).coerceAtLeast(144.dp)
        val sideBase = (available - 52.dp) / 2
        val elasticity = if (motion.loopsEnabled && maxWidth >= 280.dp && fontScale <= 1.2f) .15f else 0f
        val buyWeight by animateFloatAsState(if (buyPressed) 1f + elasticity else 1f,
            if (motion.loopsEnabled) scheme.fastSpatialSpec() else snap(), label = "navBuy")
        val refreshWeight by animateFloatAsState(if (refreshPressed) 1f + elasticity else 1f,
            if (motion.loopsEnabled) scheme.fastSpatialSpec() else snap(), label = "navRefresh")
        val guideWeight by animateFloatAsState(if (guidePressed) 1f + elasticity else 1f,
            if (motion.loopsEnabled) scheme.fastSpatialSpec() else snap(), label = "navGuide")
        val buy = buyWeight.coerceIn(.8f, 1.3f)
        val refresh = refreshWeight.coerceIn(.8f, 1.3f)
        val guide = guideWeight.coerceIn(.8f, 1.3f)
        val total = sideBase * buy + 52.dp * refresh + sideBase * guide
        val refreshWidth = (available * (52.dp * refresh / total)).coerceIn(48.dp, available - 96.dp)
        val sideSpace = available - refreshWidth
        val buyWidth = (sideSpace * (buy / (buy + guide))).coerceIn(48.dp, sideSpace - 48.dp)
        val guideWidth = sideSpace - buyWidth
        val labels = maxWidth >= 320.dp && fontScale <= 1.10f
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 6.dp,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier.testTag("megas_bottom_bar")
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left - Comprar button
                    Box(contentAlignment = Alignment.TopEnd, modifier = Modifier.r21NavSink(comprarInteraction)) {
                        Button(
                            onClick = onOpenPlanes,
                            interactionSource = comprarInteraction,
                            shape = CircleShape,
                            modifier = Modifier
                                .width(buyWidth)
                                .height(48.dp)
                                .hideFromGuidedCoach()
                                .testTag("bottom_nav_planes_button")
                                .semantics { if (hasPurchaseAlert) stateDescription = "Aviso de compra o recarga pendiente" }
                                .guidedAnchor(GuidedTarget.Purchase, 24),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = if (labels) null else "Comprar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            if (labels) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Comprar",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            }
                        }

                        if (hasPurchaseAlert) {
                            val pulseScale by rememberLoopFloat(
                                initialValue = 0.98f,
                                targetValue = 1.12f,
                                restValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(2000, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "pulse"
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp, end = 5.dp)
                                    .size(11.dp)
                                    .graphicsLayer {
                                        scaleX = pulseScale
                                        scaleY = pulseScale
                                    }
                                    .background(Color(0xFFE53935), CircleShape)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    .testTag("purchase_alert_badge_dot")
                            )
                        }
                    }

                    // Center item - Actualizar (Enlarged)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.zIndex(2f)
                    ) {
                        Surface(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            interactionSource = refreshInteraction,
                            modifier = Modifier
                                .testTag("bottom_nav_refresh_button")
                                .r21NavSink(refreshInteraction)
                                .width(refreshWidth).height(52.dp)
                                .guidedAnchor(GuidedTarget.Refresh, 26),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                R28RefreshGlyph(isRefreshing, useWavyProgress, refreshIndicatorType,
                                    MaterialTheme.colorScheme.onPrimary, 26.dp)
                            }
                        }
                    }

                    // Right - Consejos button
                    Button(
                        onClick = onOpenGuide,
                        interactionSource = consejosInteraction,
                        shape = CircleShape,
                        modifier = Modifier
                            .width(guideWidth)
                            .height(48.dp)
                            .hideFromGuidedCoach()
                            .testTag("bottom_nav_guide_button")
                            .r21NavSink(consejosInteraction)
                            .guidedAnchor(GuidedTarget.Guide, 24),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = if (labels) null else "Consejos",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        if (labels) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Consejos",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.r21NavSink(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val sink by animateFloatAsState(
        targetValue = if (pressed && LocalMotionPolicy.current.loopsEnabled) R21MotionPolicy.PressSinkPx else 0f,
        animationSpec = tween(100), label = "R21NavPressSink"
    )
    return graphicsLayer { translationY = sink }
}
