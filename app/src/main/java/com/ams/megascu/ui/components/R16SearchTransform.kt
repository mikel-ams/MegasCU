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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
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
        val heightPx = with(density) { maxHeight.toPx() }
        val fallback = with(density) { Rect(20.dp.toPx(), 80.dp.toPx(), widthPx - 20.dp.toPx(), 136.dp.toPx()) }
        val start = anchor ?: fallback
        val bounds = r16SearchBounds(start.left, start.top, start.right, start.bottom, widthPx, heightPx, p)
        val left = with(density) { bounds[0].toDp() }
        val top = with(density) { bounds[1].toDp() }
        val width = with(density) { (bounds[2] - bounds[0]).toDp() }
        val height = with(density) { (bounds[3] - bounds[1]).toDp() }
        val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val tone = lerp(colors.r133Raised, colors.r133Page, p)
        Surface(
            modifier = Modifier.absoluteOffset(x = left, y = top).size(width, height),
            shape = RoundedCornerShape((28f * (1f - p)).dp), color = tone,
            contentColor = r133ReadableForeground(tone, colors.onSurface)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize()
                    .padding(top = statusTop * p).then(if (editable) Modifier.navigationBarsPadding().imePadding() else Modifier)) {
                    val barTone = colors.r133Raised
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(barTone).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { clearInput(); onBack() }, enabled = editable) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Search, null, Modifier.alpha(1f - p), tint = r133ReadableForeground(barTone, colors.primary))
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", Modifier.alpha(p), tint = r133ReadableForeground(barTone, colors.primary))
                            }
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
                                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) Text("Buscar ajustes", color = r133ReadableForeground(barTone, colors.onSurfaceVariant), style = MaterialTheme.typography.bodyLarge)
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
                                color = r133ReadableForeground(barTone, colors.onSurface), modifier = Modifier.weight(1f))
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }, enabled = editable) { Icon(Icons.Rounded.Close, "Limpiar búsqueda") }
                        } else Spacer(Modifier.width(12.dp))
                    }
                    if (p > 0.25f) {
                        Column(Modifier.fillMaxWidth().weight(1f).alpha(((p - 0.25f) / 0.75f).coerceIn(0f, 1f))
                            .r15AlphaEdges(scrollState).verticalScroll(scrollState).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            content(clearInput)
                        }
                    }
                }
            }
        }
    }
}
