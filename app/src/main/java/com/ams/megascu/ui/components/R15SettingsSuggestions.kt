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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (recent.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Búsquedas recientes", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, "Borrar todas las búsquedas", tint = MaterialTheme.colorScheme.primary)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                recent.forEach { query ->
                    R18SearchChip(query, Icons.Rounded.History,
                        onClick = { onChoose(query) }, onRemove = { onRemove(query) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text("Sugerencias", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            suggestions.forEach { (title, icon) ->
                R18SearchChip(title, icon, onClick = { onChoose(title) })
            }
        }
    }
}

@Composable
private fun R18SearchChip(label: String, icon: ImageVector,
    onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val history = onRemove != null
    val tone = if (history) colors.r133Card else colors.r133Page
    val foreground = r133ReadableForeground(tone, colors.onSurface)
    val maxChipWidth = if (LocalDensity.current.fontScale > 1.3f) 280.dp else 220.dp
    // Intrinsic width, capped by available space. The 40dp visual pill sits in a real
    // 48dp hit target; recent-query removal has a separate non-overlapping target.
    Box(Modifier.widthIn(min = 48.dp, max = maxChipWidth).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().padding(vertical = 4.dp).then(
            if (history) Modifier.background(tone, CircleShape)
            else Modifier.border(1.dp, colors.outlineVariant, CircleShape)
        ))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f, fill = false).sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, null, Modifier.size(16.dp), tint = foreground)
                Text(label, modifier = Modifier.weight(1f, fill = false), color = foreground,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, "Eliminar búsqueda $label", Modifier.size(16.dp), tint = foreground)
            }
        }
    }
}
