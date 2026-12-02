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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sugerencias", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            suggestions.forEach { (title, icon) ->
                AssistChip(
                    onClick = { onChoose(title) },
                    label = { Text(title) },
                    leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = colors.r133Raised),
                    border = null
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Búsquedas recientes", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (recent.isNotEmpty()) TextButton(onClick = onClear) { Text("Borrar todo") }
        }
        if (recent.isEmpty()) Text("No hay búsquedas recientes.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            recent.forEach { query ->
                Surface(shape = androidx.compose.foundation.shape.CircleShape, color = colors.r133Card) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                        TextButton(onClick = { onChoose(query) }) {
                            Icon(Icons.Rounded.History, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(query, modifier = Modifier.widthIn(max = 180.dp))
                        }
                        IconButton(onClick = { onRemove(query) }) { Icon(Icons.Rounded.Close, "Eliminar búsqueda $query", Modifier.size(18.dp)) }
                    }
                }
            }
        }
    }
}
