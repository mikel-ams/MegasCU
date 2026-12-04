package com.ams.megascu.ui.components

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import org.json.JSONArray

internal object R15SearchHistory {
    private const val Key = "pref_settings_recent_queries_v1"

    fun read(prefs: SharedPreferences): List<String> = runCatching {
        val raw = JSONArray(prefs.getString(Key, "[]") ?: "[]")
        r15RecentQueries(List(minOf(raw.length(), R15RecentLimit)) { raw.optString(it, "") }, "")
    }.getOrDefault(emptyList())

    fun add(previous: List<String>, value: String): List<String> = r15RecentQueries(previous, value)

    fun write(prefs: SharedPreferences, queries: List<String>) {
        val json = JSONArray()
        r15RecentQueries(queries, "").forEach { json.put(it) }
        prefs.edit().putString(Key, json.toString()).apply()
    }
}

// The displayed label may be shorter, but navigation and history use the exact title.
private data class R19SearchSuggestion(val title: String, val label: String, val icon: ImageVector)

@Composable
internal fun R15SettingsSuggestions(
    recent: List<String>,
    onChoose: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    val suggestions = listOf(
        R19SearchSuggestion("Estilo de tarjeta principal", "Tarjeta principal", Icons.Rounded.DashboardCustomize),
        R19SearchSuggestion("Modo de Tema Oscuro/Claro", "Tema oscuro/claro", Icons.Rounded.Palette),
        R19SearchSuggestion("Modo Simple", "Modo Simple", Icons.Rounded.Visibility),
        R19SearchSuggestion("Alerta de Consumo Diario", "Consumo diario", Icons.Rounded.NotificationsActive),
        R19SearchSuggestion("Seguridad y Control Parental", "Control parental", Icons.Rounded.Lock),
        R19SearchSuggestion("Gestor de Actualizaciones", "Actualizaciones", Icons.Rounded.Download),
        R19SearchSuggestion("Soporte Doble SIM", "Doble SIM", Icons.Rounded.SimCard)
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (recent.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Búsquedas recientes", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, "Borrar todas las búsquedas", tint = MaterialTheme.colorScheme.primary)
                }
            }
            R191SearchFlow(recent) { query, maxWidth ->
                R19SearchChip(query, Icons.Rounded.History, maxWidth = maxWidth,
                    onClick = { onChoose(query) }, onRemove = { onRemove(query) })
            }
            Spacer(Modifier.height(8.dp))
        }
        Text("Sugerencias", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        R191SearchFlow(suggestions) { suggestion, maxWidth ->
            R19SearchChip(suggestion.label, suggestion.icon, maxWidth = maxWidth, fullLabel = suggestion.title,
                onClick = { onChoose(suggestion.title) })
        }
    }
}

/** Intrinsic-width chips pack in source order; a third chip fits when space allows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> R191SearchFlow(items: List<T>, content: @Composable (T, Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)) {
            items.forEach { item -> content(item, available) }
        }
    }
}

@Composable
private fun R19SearchChip(label: String, icon: ImageVector, maxWidth: Dp,
    fullLabel: String = label, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val history = onRemove != null
    val tone = if (history) colors.r133Card else colors.r133Page
    val foreground = r133ReadableForeground(tone, colors.onSurface)
    val largeText = LocalDensity.current.fontScale > 1.15f
    // Reserve the remove action before measuring the label. No weighted or full-width
    // children: the pill wraps its actual contents up to the available width.
    val labelMaxWidth = (maxWidth - if (history) 48.dp else 0.dp).coerceAtLeast(0.dp)
    Box(Modifier.widthIn(min = minOf(48.dp, maxWidth), max = maxWidth)
        .heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.matchParentSize().padding(vertical = if (largeText) 4.dp else 9.dp).then(
            if (history) Modifier.background(tone, CircleShape)
            else Modifier.border(1.dp, colors.outlineVariant, CircleShape)
        ))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.widthIn(min = minOf(48.dp, labelMaxWidth), max = labelMaxWidth)
                .heightIn(min = 48.dp)
                .clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
                .padding(start = 8.dp, end = if (history) 2.dp else 8.dp, top = if (largeText) 8.dp else 10.dp, bottom = if (largeText) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, null, Modifier.size(14.dp), tint = foreground)
                Text(label, modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(fullLabel) },
                    color = foreground,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                    maxLines = if (largeText) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
            if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, "Eliminar búsqueda $fullLabel", Modifier.size(14.dp), tint = foreground)
            }
        }
    }
}
