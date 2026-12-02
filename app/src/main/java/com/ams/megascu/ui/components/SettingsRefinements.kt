package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ams.megascu.BuildConfig

@Composable
internal fun SettingsPermissionsCard(
    modifier: Modifier = Modifier,
    phoneGranted: Boolean,
    notificationsGranted: Boolean,
    usageGranted: Boolean,
    alternativeEstimator: Boolean,
    onPhone: () -> Unit,
    onNotifications: () -> Unit,
    onUsage: () -> Unit,
    onEstimatorChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val granted = listOf(phoneGranted, notificationsGranted, usageGranted).count { it }
    var expanded by rememberSaveable { mutableIntStateOf(-1) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Estado de permisos", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                    Text("$granted de 3", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(if (granted == 3) "Todos los permisos concedidos."
                         else "Algunas funciones requieren acceso adicional.", style = MaterialTheme.typography.bodySmall)
                }
                CircularProgressIndicator(
                    progress = { granted / 3f },
                    modifier = Modifier.size(56.dp),
                    color = colors.onPrimaryContainer,
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.16f),
                    strokeWidth = 6.dp
                )
            }
        }
        Text("Accesos de MegasCU", Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PermissionAccessRow(
                icon = Icons.Rounded.Phone, title = "Llamadas y USSD",
                description = "Consulta el saldo y los paquetes de Cubacel.",
                explanation = "Permite iniciar consultas USSD desde MegasCU sin escribir los códigos manualmente. Sin este acceso, la aplicación no puede iniciar esas consultas.",
                granted = phoneGranted, expanded = expanded == 0,
                onExpand = { expanded = if (expanded == 0) -1 else 0 },
                onRequest = onPhone, requestLabel = "Conceder permiso",
                shape = RoundedCornerShape(24.dp, 24.dp, 4.dp, 4.dp)
            )
            PermissionAccessRow(
                icon = Icons.Rounded.NotificationsActive, title = "Notificaciones",
                description = "Recibe alertas de consumo y vencimiento.",
                explanation = "Permite mostrar los avisos configurados sobre tus servicios y las notificaciones de actualización. Puedes gestionar los avisos desde Ajustes.",
                granted = notificationsGranted, expanded = expanded == 1,
                onExpand = { expanded = if (expanded == 1) -1 else 1 },
                onRequest = onNotifications, requestLabel = "Conceder permiso",
                shape = RoundedCornerShape(4.dp)
            )
            PermissionAccessRow(
                icon = Icons.Rounded.BarChart, title = "Acceso al uso de datos",
                description = "Consulta las estadísticas de consumo de Android.",
                explanation = "Android permite acceder a las estadísticas de uso mediante un acceso especial del sistema. Si no deseas concederlo, puedes utilizar el estimador alternativo basado en consultas USSD.",
                granted = usageGranted, expanded = expanded == 2,
                onExpand = { expanded = if (expanded == 2) -1 else 2 },
                onRequest = onUsage, requestLabel = "Abrir ajustes de Android",
                shape = RoundedCornerShape(4.dp, 4.dp, 24.dp, 24.dp)
            )
        }
        if (!usageGranted) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.BarChart, null, tint = colors.primary, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Estimador alternativo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Calcula el consumo mediante consultas USSD.", style = MaterialTheme.typography.bodySmall)
                        }
                        ExpressiveSwitch(checked = alternativeEstimator, onCheckedChange = onEstimatorChange)
                    }
                    Text(
                        if (alternativeEstimator) "Estimador alternativo activado. No requiere acceso a las estadísticas del sistema."
                        else "Sin este acceso ni el estimador alternativo, las estadísticas de consumo diario no se mostrarán.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionAccessRow(
    icon: ImageVector,
    title: String,
    description: String,
    explanation: String,
    granted: Boolean,
    expanded: Boolean,
    onExpand: () -> Unit,
    onRequest: () -> Unit,
    requestLabel: String,
    shape: RoundedCornerShape
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = shape, color = colors.r133Card, contentColor = colors.onSurface) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onExpand)
                    .semantics { stateDescription = if (expanded) "Explicación ampliada" else "Explicación contraída" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(40.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null,
                    tint = colors.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val statusColor = if (granted) colors.primary else colors.error
                Icon(if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Info, null,
                    tint = statusColor, modifier = Modifier.size(16.dp))
                Text(if (granted) "Concedido" else "No concedido",
                    color = statusColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            if (!granted) {
                ExpressiveOutlinedButton(onClick = onRequest, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(requestLabel)
                }
            }
            AnimatedVisibility(visible = expanded, enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Text(explanation, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun SettingsHistoryCard(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val versions = remember(context) { ChangelogRepository.getChangelogList(context).take(2) }
    val colors = MaterialTheme.colorScheme
    Card(modifier = modifier, shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.r133Card)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.History, null, tint = colors.primary, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f)) {
                    Text("Historial de cambios", Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Descubre cómo ha evolucionado MegasCU.", style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                versions.forEachIndexed { index, entry ->
                    val shape = if (versions.size == 1) RoundedCornerShape(18.dp)
                    else if (index == 0) RoundedCornerShape(18.dp, 18.dp, 4.dp, 4.dp)
                    else RoundedCornerShape(4.dp, 4.dp, 18.dp, 18.dp)
                    Surface(modifier = Modifier.fillMaxWidth(), shape = shape,
                        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.version, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold)
                                if (entry.version.removePrefix("v") == BuildConfig.VERSION_NAME.removePrefix("v")) {
                                    Text("Instalada", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (entry.version.startsWith("0.10.0")) {
                                Text("Primera versión estable", style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold)
                            }
                            val previewMarkdown = entry.sections.firstOrNull { it.items.isNotEmpty() }?.let { section ->
                                buildString {
                                    append("### ").append(section.category.label).append('\n')
                                    section.items.take(1).forEach { append("- ").append(it).append('\n') }
                                }
                            }
                            if (!previewMarkdown.isNullOrBlank()) {
                                MarkdownChangelog(markdown = previewMarkdown, modifier = Modifier.fillMaxWidth(),
                                    compact = true, foreground = colors.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
            ExpressiveButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Ver historial completo")
            }
        }
    }
}

@Composable
internal fun SettingsTutorialCard(simple: Boolean, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val steps = remember(simple) { guidedTargets(simple).size }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Decorative lightweight illustration; no bitmap, no extra runtime animation.
            Box(Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(22.dp))
                .background(colors.primaryContainer)) {
                Canvas(Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    fun rounded(color: Color, x: Float, y: Float, width: Float, height: Float, r: Float) {
                        drawRoundRect(color, Offset(x*w, y*h), Size(width*w, height*h), CornerRadius(r*h))
                    }
                    rounded(colors.surface, .055f, .09f, .43f, .82f, .12f)
                    rounded(colors.primary.copy(alpha = .25f), .09f, .18f, .22f, .05f, .02f)
                    rounded(colors.primary, .09f, .29f, .36f, .30f, .09f)
                    rounded(colors.onPrimary.copy(alpha = .88f), .13f, .35f, .23f, .05f, .02f)
                    rounded(colors.onPrimary.copy(alpha = .70f), .13f, .44f, .17f, .05f, .02f)
                    rounded(colors.secondaryContainer, .09f, .68f, .36f, .15f, .07f)
                    rounded(Color.Black.copy(alpha = .44f), .055f, .09f, .43f, .82f, .12f)
                    val target = Offset(.27f*w, .76f*h)
                    drawCircle(colors.primaryContainer, radius = .15f*h, center = target)
                    drawCircle(colors.primary, radius = .12f*h, center = target)
                    drawCircle(colors.onPrimary, radius = .08f*h, center = target, style = Stroke(1.5.dp.toPx()))
                }
                Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.63f).padding(end = 10.dp)
                    .clip(RoundedCornerShape(16.dp)).background(colors.r133Card).padding(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Paso 1 de $steps", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                        Text("Actualiza tu información", style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text("GUÍA INTERACTIVA", style = MaterialTheme.typography.labelMedium, color = colors.onSecondaryContainer)
            Text("Domina MegasCU", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Descubre las herramientas de la aplicación con un recorrido visual, paso a paso.",
                style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Info, null, modifier = Modifier.size(20.dp))
                Text("$steps pasos interactivos", style = MaterialTheme.typography.labelLarge)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(steps) {
                    Box(Modifier.weight(1f).height(5.dp)
                        .background(colors.onSecondaryContainer.copy(alpha = .22f), RoundedCornerShape(4.dp)))
                }
            }
            ExpressiveButton(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Iniciar tutorial")
            }
        }
    }
}
