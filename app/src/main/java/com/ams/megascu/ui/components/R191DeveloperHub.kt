package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ams.megascu.BuildConfig

internal enum class R191DevPage(val title: String, val subtitle: String, val icon: ImageVector) {
    HUB("Opciones de desarrollador", "Herramientas avanzadas", Icons.Rounded.BugReport),
    THEME("Temas y estilos", "Paletas, colores y contraste", Icons.Rounded.Palette),
    USSD("Simulador USSD", "Consultas, menús y compras", Icons.Rounded.Dialpad),
    DATA("Datos y estados", "Consumo, vencimiento y saldo", Icons.Rounded.AutoGraph),
    ALERTS("Alertas y segundo plano", "Notificaciones, compras y widgets", Icons.Rounded.Notifications),
    LABS("Laboratorios de interfaz", "Iconos, indicadores y vistas previas", Icons.Rounded.RocketLaunch),
    DIAGNOSTICS("Diagnóstico y soporte", "Registro local e importación ZIP", Icons.Rounded.History),
    ETECSA("Aplicaciones ETECSA", "Configuración y diagnóstico del catálogo", Icons.Rounded.DashboardCustomize)
}

@Composable
internal fun R191DeveloperHub(simulation: Boolean, selected: R191DevPage = R191DevPage.HUB, onOpen: (R191DevPage) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(48.dp), shape = RoundedCornerShape(17.dp), color = colors.primary,
                    contentColor = colors.onPrimary) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.BugReport, null) }
                }
                Column(Modifier.weight(1f)) {
                    Text("Modo de desarrollo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Rounded.CheckCircle, "Modo activo")
            }
            Text(if (simulation) "Simulación forzada activa" else "Simulación forzada desactivada",
                style = MaterialTheme.typography.labelMedium)
        }
    }
    Spacer(Modifier.height(12.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.35f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            R191DevPage.entries.filter { it != R191DevPage.HUB }.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { page ->
                        Surface(onClick = { onOpen(page) }, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 128.dp),
                            shape = RoundedCornerShape(24.dp), color = if (page == selected) colors.primaryContainer else colors.r133Card,
                            contentColor = if (page == selected) colors.onPrimaryContainer else r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(Modifier.size(40.dp), shape = RoundedCornerShape(14.dp), color = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer) {
                                    Box(contentAlignment = Alignment.Center) { Icon(page.icon, null, Modifier.size(22.dp)) }
                                }
                                Text(page.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(page.subtitle, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (group.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun R191DeveloperSection(page: R191DevPage) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(page.icon, null, Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(page.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(page.subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun R191DeveloperWindow(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        R192DialogBars(colors.r133Page)
        Surface(Modifier.fillMaxSize(), color = colors.r133Page,
            contentColor = r133ReadableForeground(colors.r133Page, colors.onSurface)) {
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize().padding(top = 12.dp), content = content)
            }
        }
    }
}
