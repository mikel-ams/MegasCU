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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun R15SettingsSuggestions(
    recent: List<String>,
    onChoose: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // Use the exact searchable titles already registered by SettingsSearchEntries.
    val suggestions = listOf(
        "Estilo de tarjeta principal" to Icons.Rounded.DashboardCustomize,
        "Modo de Tema Oscuro/Claro" to Icons.Rounded.Palette,
        "Modo Simple" to Icons.Rounded.Visibility,
        "Alerta de Consumo Diario" to Icons.Rounded.NotificationsActive,
        "Seguridad y Control Parental" to Icons.Rounded.Lock,
        "Gestor de Actualizaciones" to Icons.Rounded.Download,
        "Soporte Doble SIM" to Icons.Rounded.SimCard
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Búsquedas recientes", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (recent.isNotEmpty()) TextButton(onClick = onClear) { Text("Borrar todo") }
        }
        if (recent.isEmpty()) Text("No hay búsquedas recientes.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        recent.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { query ->
                    R17SearchChip(query, Icons.Rounded.History, Modifier.weight(1f),
                        onClick = { onChoose(query) }, onRemove = { onRemove(query) })
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Sugerencias", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        suggestions.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { (title, icon) ->
                    R17SearchChip(title, icon, Modifier.weight(1f), onClick = { onChoose(title) })
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun R17SearchChip(label: String, icon: ImageVector, modifier: Modifier,
    onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val tone = if (onRemove == null) colors.r133Raised else colors.r133Card
    // A 32dp tonal pill with independent 48dp touch areas for navigation and removal.
    Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(32.dp).background(tone, CircleShape))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).clickable(onClick = onClick)
                .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val foreground = r133ReadableForeground(tone, colors.onSurface)
                Icon(icon, null, Modifier.size(14.dp), tint = foreground)
                Text(label, modifier = Modifier.weight(1f), color = foreground,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, "Eliminar búsqueda $label", Modifier.size(14.dp), tint = r133ReadableForeground(tone, colors.onSurface))
            }
        }
    }
}
