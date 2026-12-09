package com.ams.megascu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SettingsPhone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainActionButton(
    quickActionCode: String,
    quickActionLabel: String,
    onConfigureClick: () -> Unit,
    onExecuteClick: (String) -> Unit,
    isPinProtected: Boolean = false,
    modifier: Modifier = Modifier,
    loading: Boolean = false
) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current

    val isConfigured = quickActionCode.isNotBlank()
    val motion = LocalMotionPolicy.current
    val morph = animateFloatAsState(
        targetValue = if (loading && !motion.reduceMotion) 1f else 0f,
        animationSpec = if (motion.reduceMotion) snap() else tween(300, easing = FastOutSlowInEasing),
        label = "quickActionMorph"
    )
    val returning = remember(morph) { derivedStateOf { morph.value > 0f } }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val contentColor = Color.White

    val buttonGradient = remember(primaryColor, secondaryColor, tertiaryColor) {
        Brush.horizontalGradient(
            colors = listOf(primaryColor, secondaryColor)
        )
    }

    val cardInteraction = remember { MutableInteractionSource() }
    val cardShape = rememberExpressiveMorphShape(
        defaultRadius = 28.dp,
        pressedRadius = 14.dp,
        interactionSource = cardInteraction
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .r22ActionMask(morph)
            .clip(cardShape)
            .semantics {
                if (loading) {
                    stateDescription = "Consultando"
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    contentDescription = quickActionLabel.ifBlank { "Acción rápida" }
                }
            }
            .combinedClickable(
                enabled = !loading,
                interactionSource = cardInteraction,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    haptic.megasFeedback(MegasFeedback.Action)
                    if (isConfigured) {
                        onExecuteClick(quickActionCode)
                    } else {
                        onConfigureClick()
                    }
                },
                onLongClick = {
                    haptic.megasFeedback(MegasFeedback.LongPress)
                    onConfigureClick()
                }
            )
            .testTag("quick_action_button"),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp
        )
    ) {
        Box(
            modifier = Modifier
                .background(buttonGradient)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .graphicsLayer {
                        alpha = if (loading && motion.reduceMotion) 0f else (1f - 3f * morph.value).coerceIn(0f, 1f)
                    }
                    .then(if (loading) Modifier.clearAndSetSemantics {} else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = contentColor.copy(alpha = 0.15f),
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isConfigured) Icons.Rounded.FlashOn else Icons.Rounded.SettingsPhone,
                            contentDescription = "Acción Rápida",
                            tint = contentColor,
                            modifier = Modifier.size(28.dp)
                        )
                        if (isConfigured && isPinProtected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Protegido por PIN",
                                    tint = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isConfigured) {
                            if (quickActionLabel.isNotBlank()) quickActionLabel else "Ejecutar $quickActionCode"
                        } else {
                            "Configurar Acción Rápida"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = contentColor
                        )
                    )
                    Text(
                        text = if (isConfigured) {
                            "Código: $quickActionCode • Mantén para cambiar"
                        } else {
                            "Toca para asignar un código USSD para comprar un plan"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    )
                }
            }
            if (loading || returning.value) {
                Box(Modifier.matchParentSize().graphicsLayer {
                    alpha = if (motion.reduceMotion) 1f else (3f * morph.value).coerceIn(0f, 1f)
                }.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                    if (loading && motion.loopsEnabled) {
                        ShapeMorphingLoadingIndicator(modifier = Modifier.size(28.dp), color = contentColor)
                    } else if (loading && motion.reduceMotion) {
                        Text("Consultando…", color = contentColor, style = MaterialTheme.typography.titleMedium)
                    } else if (loading) {
                        // Battery saver: a static, recognizable loading state.
                        Text("…", color = contentColor, style = MaterialTheme.typography.headlineSmall)
                    } else {
                        // Return transition: no infinite decorative loop.
                        Icon(Icons.Rounded.FlashOn, null, tint = contentColor, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}


