package com.ams.megascu.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ams.megascu.utils.UpdateChannel
import com.ams.megascu.utils.UpdateCheckResult
import com.ams.megascu.utils.UpdateHistoryEntry
import java.text.NumberFormat

@Composable
internal fun R20UpdateSectionTitle(title: String) {
    val colors = MaterialTheme.colorScheme
    Text(title, Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleMedium,
        color = r133ReadableForeground(colors.r133Page, colors.primary), fontWeight = FontWeight.Bold)
}

@Composable
internal fun R20UpdateStatusCard(modifier: Modifier = Modifier, checking: Boolean, result: UpdateCheckResult?,
    candidate: UpdateCheckResult?, lastCheck: String, onCheck: () -> Unit, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background = if (candidate != null && !checking) colors.primaryContainer else colors.r133Card
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = background,
        contentColor = r133ReadableForeground(background, if (candidate != null && !checking) colors.onPrimaryContainer else colors.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (candidate != null && !checking) {
                Text("Actualización disponible", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(candidate.latestVersionName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                val size = candidate.apkSizeMb.takeIf { it > 0f }?.let { " · ${NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(it)} MB" }.orEmpty()
                Text("${UpdateChannel.versionLabel(candidate.latestVersionName)} · Build ${candidate.latestVersionCode}$size",
                    style = MaterialTheme.typography.labelLarge)
            }
            R192UpdateStatus(checking, candidate != null, result, lastCheck)
            if (result?.isSuccess == false && !checking) {
                Text(result.errorMessage ?: "No se pudo conectar. Reintenta.", style = MaterialTheme.typography.bodySmall)
            }
            if (result?.waitingForStable == true && !checking) {
                Text("Conservarás la versión instalada y tus datos hasta que exista una estable superior.", style = MaterialTheme.typography.bodySmall)
            }
            if (candidate != null && !checking) {
                ExpressiveButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.CloudDownload, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Ver actualización")
                }
                TextButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) { Text("Comprobar de nuevo") }
            } else {
                ExpressiveButton(onClick = onCheck, enabled = !checking, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Refresh, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp)); Text(if (checking) "Comprobando…" else "Buscar actualización")
                }
            }
        }
    }
}

@Composable
internal fun R20UpdateChannelSwitch(selected: UpdateChannel, enabled: Boolean, onSelect: (UpdateChannel) -> Unit,
    modifier: Modifier = Modifier, onConfirmationVisible: (Boolean) -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val beta = selected == UpdateChannel.BETA
    var confirmingBeta by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { onConfirmationVisible(false) } }
    fun setConfirmingBeta(visible: Boolean) {
        confirmingBeta = visible
        onConfirmationVisible(visible)
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
            value = beta, enabled = enabled, role = Role.Switch,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onValueChange = { checked ->
                if (enabled && checked != beta) {
                    if (checked) setConfirmingBeta(true) else onSelect(UpdateChannel.STABLE)
                }
            }
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Science, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text("Recibir versiones Beta", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface)
            Text(if (beta) "Incluye Beta, RC y versiones estables" else "Solo versiones estables",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        // The parent owns the accessible action without a press ripple; keep the thumb's state icons.
        ExpressiveSwitch(checked = beta, onCheckedChange = null, enabled = enabled, showThumbIcons = true)
    }
    if (confirmingBeta) R21AlertDialog(onDismissRequest = { setConfirmingBeta(false) },
        icon = { Icon(Icons.Rounded.Science, null) }, title = { Text("Recibir versiones preliminares") },
        text = { Text("Las betas y RC pueden contener errores. Podrás volver al canal estable sin borrar tus datos; no se instalarán versiones anteriores.") },
        confirmButton = { Button(onClick = { setConfirmingBeta(false); if (enabled && !beta) onSelect(UpdateChannel.BETA) },
            enabled = enabled && !beta) { Text("Activar Beta") } },
        dismissButton = { TextButton(onClick = { setConfirmingBeta(false) }) { Text("Cancelar") } })
}

@Composable
internal fun R20ReleaseHistoryCard(channel: UpdateChannel, history: List<UpdateHistoryEntry>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    var count by remember(channel) { mutableStateOf(10) }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.History, null); Spacer(Modifier.width(8.dp)); Text("Historial de GitHub · ${channel.label}", Modifier.weight(1f))
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            if (expanded) {
                if (history.isEmpty()) Text("Busca actualizaciones para cargar el catálogo del canal.", style = MaterialTheme.typography.bodySmall)
                history.take(count).forEach { entry ->
                    Surface(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(entry.url))) } },
                        shape = RoundedCornerShape(12.dp), color = colors.r133Raised, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.version, fontWeight = FontWeight.Bold)
                                Text("${UpdateChannel.versionLabel(entry.version)} · Build ${entry.build}", style = MaterialTheme.typography.labelMedium)
                                if (entry.publishedAt.isNotBlank()) Text(entry.publishedAt, style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Rounded.OpenInBrowser, "Ver release en GitHub")
                        }
                    }
                }
                if (history.size > count) TextButton(onClick = { count += 10 }) { Text("Mostrar más versiones") }
                Text("Catálogo de la última comprobación; las versiones anteriores solo se consultan, no se reinstalan.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
