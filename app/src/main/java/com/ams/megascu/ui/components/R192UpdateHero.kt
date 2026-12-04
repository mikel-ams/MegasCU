package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ams.megascu.BuildConfig
import com.ams.megascu.utils.UpdateCheckResult

@Composable
internal fun R192UpdateHero(checking: Boolean, available: Boolean, lastResult: UpdateCheckResult?, lastCheck: String) {
    val colors = MaterialTheme.colorScheme
    val failed = !checking && lastResult?.isSuccess == false
    val state = when {
        checking -> "Comprobando repositorio…"
        failed -> if (available) "Actualización detectada · última comprobación fallida" else "No se pudo completar la comprobación"
        available -> "Nueva versión disponible"
        lastResult?.isSuccess == true && lastResult.hasReleasesFound -> "Sin actualización disponible"
        lastResult?.isSuccess == true -> "No se encontraron releases elegibles"
        else -> "Estado pendiente de comprobar"
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.primaryContainer,
        contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(48.dp), shape = RoundedCornerShape(16.dp), color = colors.primary, contentColor = colors.onPrimary) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(26.dp)) }
                }
                Text("Versión instalada", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
            Text("Build ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.labelLarge)
            val statusColor = if (failed) colors.errorContainer else colors.r133Raised
            Surface(shape = RoundedCornerShape(16.dp), color = statusColor,
                contentColor = r133ReadableForeground(statusColor, if (failed) colors.onErrorContainer else colors.onSurface)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(when { failed -> Icons.Rounded.Error; available -> Icons.Rounded.CloudDownload
                        lastResult?.isSuccess == true && lastResult.hasReleasesFound -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.Info }, null, Modifier.size(20.dp))
                    Text(state, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.History, null, Modifier.size(20.dp), tint = r133ReadableForeground(colors.r133Card, colors.primary))
        Column(Modifier.weight(1f)) {
            Text("Última comprobación", style = MaterialTheme.typography.labelMedium)
            Text(lastCheck, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
