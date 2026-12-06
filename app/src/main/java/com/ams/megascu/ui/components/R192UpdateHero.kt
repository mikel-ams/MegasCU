package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ams.megascu.BuildConfig
import com.ams.megascu.R
import com.ams.megascu.utils.UpdateCheckResult
import com.ams.megascu.utils.UpdateChannel

@Composable
internal fun R192InstalledVersionCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = colors.primaryContainer,
        contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
        Box {
            // The launcher foreground includes adaptive-icon padding. Enlarge its original
            // geometry without changing the size of the card or intercepting any input.
            BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) {
                val markSize = minOf(124.dp, maxWidth * 0.38f, maxHeight * 0.75f)
                Icon(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    tint = colors.onPrimaryContainer.copy(alpha = 0.05f),
                    modifier = Modifier.size(markSize).offset(x = 4.dp, y = 16.dp).graphicsLayer {
                        scaleX = 2.4f
                        scaleY = 2.4f
                        rotationZ = -18f
                    }
                )
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Versión instalada", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Surface(Modifier.size(48.dp), shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(26.dp)) }
                    }
                }
                Text(BuildConfig.VERSION_NAME, style = if (BuildConfig.VERSION_NAME.length > 10) MaterialTheme.typography.headlineLarge
                    else MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = colors.r133Raised,
                        contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
                        Text("Build ${BuildConfig.VERSION_CODE}", Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge)
                    }
                    if (BuildConfig.INTERNAL_BUILD) {
                        Surface(shape = CircleShape, color = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer) {
                            Text("DEV · Compilación interna", Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    } else Text("Versión ${UpdateChannel.versionLabel(BuildConfig.VERSION_NAME)}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun R192UpdateStatus(checking: Boolean, available: Boolean, lastResult: UpdateCheckResult?, lastCheck: String) {
    val colors = MaterialTheme.colorScheme
    val failed = !checking && lastResult?.isSuccess == false
    val state = when {
        checking -> "Comprobando GitHub…"
        failed -> if (available) "Actualización detectada · última comprobación fallida" else "No se pudo completar la comprobación"
        available -> "Nueva versión disponible"
        lastResult?.waitingForStable == true -> "Esperando una versión estable compatible"
        lastResult?.isSuccess == true && lastResult.hasReleasesFound -> "Estás al día en tu canal"
        lastResult?.isSuccess == true -> "No hay versiones públicas disponibles"
        else -> "Estado pendiente de comprobar"
    }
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
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.History, null, Modifier.size(20.dp), tint = r133ReadableForeground(colors.r133Card, colors.primary))
        Column(Modifier.weight(1f)) {
            Text("Última comprobación", style = MaterialTheme.typography.labelMedium)
            Text(lastCheck, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
