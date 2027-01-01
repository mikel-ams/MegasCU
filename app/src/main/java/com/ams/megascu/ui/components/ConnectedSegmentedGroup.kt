@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ams.megascu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SegmentOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ConnectedSegmentedGroup(
    items: List<SegmentOption<T>>,
    selectedValue: T,
    onItemSelected: (T) -> Unit,
    useConnectedStyle: Boolean = true,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    height: Dp = 44.dp,
    showDotIndicator: Boolean = true,
    tonalUnselected: Boolean = false
) {
    val haptic = LocalHapticFeedback.current

    if (!useConnectedStyle) {
        // Standard M3 SingleChoiceSegmentedButtonRow
        SingleChoiceSegmentedButtonRow(
            modifier = modifier.fillMaxWidth()
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = item.value == selectedValue
                SegmentedButton(
                    selected = isSelected,
                    onClick = {
                        if (!isSelected) {
                            haptic.megasFeedback(MegasFeedback.Selection)
                            onItemSelected(item.value)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.70f),
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                    ),
                    icon = {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            SegmentedButtonDefaults.Icon(active = isSelected)
                        }
                    }
                ) {
                    Text(
                        text = item.label,
                        fontSize = fontSize,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    } else {
        // Material 3 Expressive Connected Button Group con componentes nativos ToggleButton y formas oficiales
        val total = items.size
        if (total == 0) return
        val motion = LocalMotionPolicy.current
        val fontScale = LocalDensity.current.fontScale
        val sources = remember(items.map { it.value }) { List(total) { MutableInteractionSource() } }
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val expand = if (total > 1 && maxWidth >= 84.dp * total && fontScale <= 1.2f && motion.loopsEnabled) 0.15f else 0f
        val pressed = sources.map { it.collectIsPressedAsState().value }
        val weights = elasticSegmentWeights(pressed, expand)
        val scheme = MaterialTheme.motionScheme
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxOf(height, 48.dp))
                .height(IntrinsicSize.Min)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val isAmoled = MaterialTheme.colorScheme.background == Color.Black || MaterialTheme.colorScheme.surface == Color.Black
            val unselectedBg = if (tonalUnselected) {
                MaterialTheme.colorScheme.r133Raised
            } else if (isAmoled) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
            } else if (isDark) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            }

            items.forEachIndexed { index, item ->
                val isSelected = item.value == selectedValue
                val buttonShapes = when {
                    total == 1 -> ToggleButtonDefaults.shapesFor(buttonHeight = maxOf(height, 48.dp))
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == total - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }

                val widthWeight by animateFloatAsState(
                    targetValue = weights[index],
                    animationSpec = if (motion.loopsEnabled) scheme.fastSpatialSpec() else snap(),
                    label = "connectedElasticWeight"
                )
                ToggleButton(
                    checked = isSelected,
                    interactionSource = sources[index],
                    onCheckedChange = {
                        if (!isSelected) {
                            haptic.megasFeedback(MegasFeedback.Selection)
                            onItemSelected(item.value)
                        }
                    },
                    modifier = Modifier
                        .weight(widthWeight.coerceAtLeast(0.1f))
                        .fillMaxHeight(),
                    shapes = buttonShapes,
                    colors = ToggleButtonDefaults.colors(
                        containerColor = unselectedBg,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    if (showDotIndicator) {
                        val dotAlpha by animateFloatAsState(
                            targetValue = if (isSelected) 1f else 0f,
                            animationSpec = if (motion.loopsEnabled) MaterialTheme.motionScheme.fastEffectsSpec() else snap(),
                            label = "segmentSelectionDot"
                        )
                        Text(
                            text = "•",
                            fontWeight = FontWeight.Black,
                            fontSize = fontSize,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .clearAndSetSemantics {}
                                .graphicsLayer { alpha = dotAlpha }
                        )
                        Spacer(Modifier.width(3.dp))
                    }

                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = fontSize
                        )
                    )
                }
            }
        }
        }
    }
}

