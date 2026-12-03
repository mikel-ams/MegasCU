package com.ams.megascu.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun R16CollapsedSearchBar(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = CircleShape, color = colors.r133Raised,
        contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, null, tint = r133ReadableForeground(colors.r133Raised, colors.primary))
            }
            Text("Buscar ajustes", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
        }
    }
}

/** A single progress drives bounds, radius, color and content reveal; no second dialog. */
@Composable
internal fun R16SearchTransform(
    progress: Float, active: Boolean, anchor: Rect?, focusPending: Boolean,
    onFocusConsumed: () -> Unit, query: String, onQuery: (String) -> Unit,
    onSubmit: () -> Unit, onBack: () -> Unit, scrollState: ScrollState,
    content: @Composable ColumnScope.(clearInput: () -> Unit) -> Unit
) {
    val p = progress.coerceIn(0f, 1f)
    val editable = active && p >= 1f
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val clearInput: () -> Unit = { focus.clearFocus(force = true); keyboard?.hide() }
    LaunchedEffect(active) { if (!active) clearInput() }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().r15DestinationInput(editable)) {
        val widthPx = with(density) { maxWidth.toPx() }
        val fallback = with(density) { Rect(20.dp.toPx(), 80.dp.toPx(), widthPx - 20.dp.toPx(), 136.dp.toPx()) }
        val start = anchor ?: fallback
        val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val maxContent = minOf(maxWidth, 680.dp)
        val margin = if (maxContent < 340.dp) 8.dp else 12.dp
        val cancelWidth = minOf(88.dp * density.fontScale.coerceAtLeast(1f), maxContent * 0.40f)
        val gap = 6.dp
        val targetWidth = (maxContent - margin * 2 - cancelWidth - gap).coerceAtLeast(1.dp)
        val targetLeft = (maxWidth - maxContent) / 2 + margin
        val targetTop = statusTop + 8.dp
        val startLeft = with(density) { start.left.toDp() }.coerceIn(0.dp, maxWidth)
        val startTop = with(density) { start.top.toDp() }.coerceIn(0.dp, maxHeight)
        val startWidth = with(density) { start.width.toDp() }.coerceIn(1.dp, maxWidth.coerceAtLeast(1.dp))
        fun mix(a: androidx.compose.ui.unit.Dp, b: androidx.compose.ui.unit.Dp) = a + (b - a) * p
        val left = mix(startLeft, targetLeft)
        val top = mix(startTop, targetTop)
        val width = mix(startWidth, targetWidth).coerceAtLeast(1.dp)
        val barHeight = mix(with(density) { start.height.toDp() }.coerceAtLeast(48.dp), 56.dp)
        val barTone = colors.r133Raised

        // The page and pill are independent layers; the pill never becomes a rectangle.
        Box(Modifier.fillMaxSize().background(colors.r133Page.copy(alpha = p)))
        if (p > 0.25f) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize().align(Alignment.TopCenter)
                .padding(top = targetTop + 64.dp).then(if (editable) Modifier.navigationBarsPadding().imePadding() else Modifier)
                .alpha(((p - 0.25f) / 0.75f).coerceIn(0f, 1f))
                .r15AlphaEdges(scrollState).verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content(clearInput)
            }
        }
        Surface(Modifier.absoluteOffset(x = left, y = top).size(width, barHeight),
            shape = CircleShape, color = barTone,
            contentColor = r133ReadableForeground(barTone, colors.onSurface)) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, null, tint = r133ReadableForeground(barTone, colors.primary))
                }
                if (editable) {
                    BasicTextField(value = query, onValueChange = onQuery,
                        modifier = Modifier.weight(1f).focusRequester(requester).semantics { contentDescription = "Buscar ajustes" },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = r133ReadableForeground(barTone, colors.onSurface)),
                        cursorBrush = SolidColor(r133ReadableForeground(barTone, colors.primary)),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit(); clearInput() }),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text("Buscar ajustes", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = r133ReadableForeground(barTone, colors.onSurfaceVariant), style = MaterialTheme.typography.bodyLarge)
                                inner()
                            }
                        })
                    LaunchedEffect(focusPending) {
                        if (focusPending) {
                            withFrameNanos { }
                            requester.requestFocus()
                            keyboard?.show()
                            onFocusConsumed()
                        }
                    }
                } else {
                    Text(query.ifEmpty { "Buscar ajustes" }, style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                if (query.isNotEmpty() && editable) {
                    IconButton(onClick = { onQuery("") }, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.Close, "Limpiar búsqueda") }
                } else Spacer(Modifier.width(8.dp))
            }
        }
        if (p > 0f) {
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val radius by animateDpAsState(if (pressed) 10.dp else (8f + 20f * p).dp,
                animationSpec = tween(160), label = "r17CancelCorners")
            Surface(onClick = { clearInput(); onBack() }, enabled = editable,
                interactionSource = interaction,
                modifier = Modifier.absoluteOffset(x = targetLeft + targetWidth + gap + cancelWidth * (1f - p),
                    y = targetTop + 4.dp).size(cancelWidth, 48.dp).alpha(p),
                shape = RoundedCornerShape(radius), color = Color.Transparent,
                contentColor = r133ReadableForeground(colors.r133Page, colors.primary)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Cancelar", style = MaterialTheme.typography.labelLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
