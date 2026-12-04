package com.ams.megascu.ui.components

import android.Manifest
import android.content.SharedPreferences
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.ams.megascu.etecsa.*
import java.time.ZonedDateTime
import java.text.DateFormat
import java.util.Date
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.ams.megascu.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.layout.Layout

private data class R17EtecsaApp(
    val title: String, val spec: EtecsaApp?, val colorIcon: Int, val darkColorIcon: Int, val vectorIcon: Int
)
private val r17EtecsaApps = listOf(
    R17EtecsaApp(EtecsaCatalog.transfer.title, EtecsaCatalog.transfer, R.drawable.transfermovil_color, R.drawable.transfermovil_color_dark, R.drawable.ic_transfermovil),
    R17EtecsaApp(EtecsaCatalog.services.title, EtecsaCatalog.services, R.drawable.servicios_en_linea_color, R.drawable.servicios_en_linea_color_dark, R.drawable.ic_servicios_en_linea),
    R17EtecsaApp("NautaGo", null, R.drawable.nautago_color, R.drawable.nautago_color_dark, R.drawable.ic_nautago)
)

@Composable
internal fun rememberR17EtecsaIconStyle(prefs: SharedPreferences): R17EtecsaIconStyle {
    fun read() = r17EtecsaIconStyle(prefs.getString(R17EtecsaIconPreference, null))
    var style by remember(prefs) { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == R17EtecsaIconPreference) style = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        style = read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return style
}

@Composable
private fun R17EtecsaBrandIcon(app: R17EtecsaApp, style: R17EtecsaIconStyle, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // Resolve against the actual surrounding surface, not the system night flag.
    val background = colors.r133Raised
    if (style == R17EtecsaIconStyle.Color) {
        val resource = if (background.luminance() < 0.179f) app.darkColorIcon else app.colorIcon
        Image(painterResource(resource), contentDescription = null, modifier = modifier)
    } else {
        Icon(painterResource(app.vectorIcon), contentDescription = null, modifier = modifier,
            tint = r133ReadableForeground(background, colors.primary))
    }
}

@Composable
internal fun rememberR17EtecsaVisible(prefs: SharedPreferences): Boolean {
    fun read() = r17EtecsaVisible(prefs.getBoolean("developer_mode_enabled", false), prefs.getBoolean(R17EtecsaPreference, false))
    var visible by remember(prefs) { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == R17EtecsaPreference || key == "developer_mode_enabled") visible = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        visible = read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return visible
}

@Composable
internal fun R17EtecsaDeveloperOption(prefs: SharedPreferences) {
    var enabled by remember(prefs) { mutableStateOf(prefs.getBoolean(R17EtecsaPreference, false)) }
    val requestAlerts = rememberEtecsaAlertAuthorization()
    val iconStyle = rememberR17EtecsaIconStyle(prefs)
    val colors = MaterialTheme.colorScheme
    Text("Funciones experimentales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = colors.primary, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
    Surface(shape = RoundedCornerShape(24.dp), color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                R18EtecsaSectionIcon()
                Column(Modifier.weight(1f)) {
                    Text("Aplicaciones ETECSA", fontWeight = FontWeight.Bold)
                    Text("Mostrar el catálogo experimental en Inicio.", style = MaterialTheme.typography.bodySmall)
                }
                ExpressiveSwitch(checked = enabled, onCheckedChange = {
                    enabled = it
                    prefs.edit().putBoolean(R17EtecsaPreference, it).apply()
                    if (it) requestAlerts()
                })
            }
            if (enabled) {
                HorizontalDivider()
                Text("Estilo de iconos", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    R17EtecsaIconStyle.entries.forEach { option ->
                        val selected = iconStyle == option
                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                            color = colors.r133Raised, contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
                            Column(Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton,
                                onClick = { prefs.edit().putString(R17EtecsaIconPreference, option.storedValue).apply() })
                                .padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                R17EtecsaBrandIcon(r17EtecsaApps.first(), option, Modifier.size(40.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = selected, onClick = null, modifier = Modifier.size(20.dp))
                                    Text(if (option == R17EtecsaIconStyle.Color) "A color" else "XML nativo",
                                        style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Text(if (iconStyle == R17EtecsaIconStyle.Color) "Identidad cromática de cada aplicación." else "Iconos adaptados al tema de MegasCU.",
                    style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                EtecsaDiagnostics(requestAlerts)
            }
        }
    }
}

@Composable
private fun R18EtecsaSectionIcon() {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.size(48.dp), shape = androidx.compose.foundation.shape.CircleShape,
        color = colors.primary, contentColor = colors.onPrimary) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_etecsa_apps), null, Modifier.size(26.dp))
        }
    }
}

/** Experimental, gated by the developer flag. NautaGo remains a non-actionable placeholder. */
@Composable
internal fun EtecsaAppsCard(prefs: SharedPreferences, onOpenApp: (String) -> Unit, modifier: Modifier = Modifier) {
    val iconStyle = rememberR17EtecsaIconStyle(prefs)
    val colors = MaterialTheme.colorScheme
    val rows by EtecsaEngine.rows.collectAsState()
    val authorized by EtecsaEngine.authorized.collectAsState()
    val checking by EtecsaEngine.checking.collectAsState()
    val manualChecking by EtecsaEngine.manualChecking.collectAsState()
    val requestAlerts = rememberEtecsaAlertAuthorization()
    val nowMs = rememberR181EtecsaTime()
    val updateCount = rows.count { it.r18FreshUpdate(nowMs) }
    val subtitle = when {
        updateCount == 1 -> "1 actualización disponible"
        updateCount > 1 -> "$updateCount actualizaciones disponibles"
        manualChecking -> "Comprobando versiones…"
        rows.size == EtecsaCatalog.apps.size && rows.all { r18Fresh(it.cache, nowMs) && it.installed.present && (it.comparison ?: -1) >= 0 } -> "Tus aplicaciones están al día"
        else -> "Descargas y avisos de nuevas versiones"
    }
    // Same Material role and outer radius as ConsumoYRegistrosCard.
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surfaceVariant,
        contentColor = r133ReadableForeground(colors.surfaceVariant, colors.onSurfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                R18EtecsaSectionIcon()
                Column(Modifier.weight(1f)) {
                    Text("Aplicaciones ETECSA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
            }
            Layout(content = {
                r17EtecsaApps.forEachIndexed { index, app ->
                    val spec = app.spec
                    val row = rows.firstOrNull { it.app.id == spec?.id }
                    val top = if (index == 0) 22.dp else 5.dp
                    val bottom = if (index == r17EtecsaApps.lastIndex) 22.dp else 5.dp
                    // Decorative background and interactive content are each measured once.
                    Box(Modifier.background(colors.r133Raised,
                        RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)))
                    CompositionLocalProvider(LocalContentColor provides r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                            val compact = r194StackActions(maxWidth.value, LocalDensity.current.fontScale)
                            val update = row?.r18FreshUpdate(nowMs) == true
                            val actions: @Composable () -> Unit = {
                                if (spec != null) {
                                    IconButton(onClick = { onOpenApp(spec.id) }, modifier = Modifier.size(48.dp)) {
                                        Box(Modifier.size(36.dp).background(colors.secondaryContainer,
                                            androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                            Icon(if (update) Icons.Rounded.SystemUpdate else Icons.Rounded.Download,
                                                if (update) "Actualizar ${app.title}" else "Descargar ${app.title}",
                                                Modifier.size(20.dp), tint = colors.onSecondaryContainer)
                                        }
                                    }
                                    val enabled = row?.alerts ?: EtecsaEngine.alerts(spec.id)
                                    IconButton(onClick = {
                                        EtecsaEngine.setAlerts(spec.id, !enabled)
                                        if (!enabled) requestAlerts()
                                    }, modifier = Modifier.size(48.dp)) {
                                        Icon(if (enabled && authorized) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                                            "Avisos de ${app.title}: ${when {
                                                !enabled -> "desactivados"
                                                !authorized -> "sin permiso de Android"
                                                else -> "activados"
                                            }}", Modifier.size(20.dp),
                                            tint = if (enabled && authorized) colors.primary else colors.onSurfaceVariant)
                                    }
                                } else {
                                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Schedule, "Próximamente", Modifier.size(24.dp))
                                    }
                                }
                            }
                            val info: @Composable () -> Unit = {
                                Text(app.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (spec == null) {
                                    Text("Proyecto AMS · Próximamente", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    val installedVersion = row?.installed?.version
                                    val published = row?.cache?.release?.version ?: spec.seed.version
                                    Text(if (installedVersion != null) "Instalada: v${installedVersion.trimStart('v', 'V')}"
                                        else if (row?.let { r18Fresh(it.cache, nowMs) } == true) "Disponible: v$published"
                                        else if ((row?.cache?.success ?: 0L) > 0L) "Guardada: v$published" else "Referencia: v$published",
                                        style = MaterialTheme.typography.labelSmall)
                                    if (update) {
                                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = colors.primaryContainer,
                                            contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
                                            Text("Nueva versión", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Text(when {
                                            manualChecking -> "Comprobando…"
                                            spec.id == EtecsaCatalog.services.id -> r193ServicesStatus(row, nowMs)
                                            row?.verified == true && !r18Fresh(row.cache, nowMs) -> "Datos guardados · Verificar"
                                            else -> row?.status ?: "Sin comprobar"
                                        },
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (spec.id != EtecsaCatalog.services.id && row?.verified != true && row?.cache?.error != null) {
                                        Text("Consulta no verificada", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            val infoAction = if (update && spec != null) {
                                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button, onClickLabel = "Actualizar ${app.title}") { onOpenApp(spec.id) }
                            } else Modifier
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    R17EtecsaBrandIcon(app, iconStyle, Modifier.size(36.dp))
                                    Column(Modifier.weight(1f).then(infoAction),
                                        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) { info() }
                                    if (!compact) actions()
                                }
                                if (compact) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically) { actions() }
                                }
                            }
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
                // Inicio and its dual panes supply a bounded width and a scrolling height.
                val width = constraints.maxWidth
                val natural = r17EtecsaApps.indices.map { i ->
                    measurables[i * 2 + 1].measure(Constraints.fixedWidth(width))
                }
                val geometry = r194SegmentGeometry(72.dp.roundToPx(), 3.dp.roundToPx(), natural.map { it.height })
                val backgrounds = r17EtecsaApps.indices.map { i ->
                    measurables[i * 2].measure(Constraints.fixed(width, geometry.height))
                }
                layout(width, constraints.constrainHeight(geometry.totalHeight)) {
                    natural.forEachIndexed { i, content ->
                        backgrounds[i].placeRelative(0, geometry.top(i))
                        content.placeRelative(0, geometry.contentTop(i, content.height))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Función experimental", style = MaterialTheme.typography.labelSmall)
                    val last = rows.maxOfOrNull { it.cache.success } ?: 0L
                    if (last > 0L) Text("Última consulta: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(last))}",
                        style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { EtecsaEngine.requestRefresh(manual = true) }, enabled = !checking) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (manualChecking) "Comprobando…" else "Verificar ahora")
                }
            }
            if (!authorized && rows.any { it.alerts }) {
                TextButton(onClick = requestAlerts, modifier = Modifier.align(Alignment.Start)) {
                    Text("Autorizar avisos de Android")
                }
            }
        }
    }
}

@Composable
private fun rememberEtecsaAlertAuthorization(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        EtecsaEngine.refreshLocal()
        if (it) { EtecsaEngine.onPermissionGranted(); EtecsaEngine.requestRefresh() }
    }
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else EtecsaEngine.onPermissionGranted()
    }
}

@Composable
private fun EtecsaDiagnostics(requestAlerts: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val rows by EtecsaEngine.rows.collectAsState()
    val authorized by EtecsaEngine.authorized.collectAsState()
    val checking by EtecsaEngine.checking.collectAsState()
    val manualChecking by EtecsaEngine.manualChecking.collectAsState()
    val next = nextEtecsaDaily(ZonedDateTime.now(), EtecsaScheduler.completedDay())
    fun date(time: Long) = if (time <= 0) "Sin registro" else DateFormat.getDateTimeInstance().format(Date(time))
    val text = buildString {
        appendLine("Próxima comprobación objetivo: ${next.toLocalDate()} 19:00 (${next.zone.id})")
        appendLine("Permiso de avisos: ${if (authorized) "autorizado" else "no autorizado"}")
        rows.forEach { r ->
            appendLine(r.app.title)
            appendLine("Paquete: ${r.app.packageName ?: "Pendiente de confirmar"}")
            appendLine("Instalada: ${r.installed.version ?: if (r.installed.known) "No instalada" else "No verificable"}; code: ${r.installed.code ?: "—"}")
            val sourceLabel = when {
                r.cache.success <= 0 -> "Versión de referencia"
                r.cache.error != null -> "Última versión guardada"
                else -> "Versión publicada"
            }
            appendLine("$sourceLabel: v${r.cache.release.version} · ${r.cache.release.date} · ${r.cache.release.size}")
            appendLine("Intento: ${date(r.cache.attempt)}; éxito: ${date(r.cache.success)}")
            appendLine("HTTP: ${r.cache.code.takeIf { it > 0 } ?: "—"}; ${r.cache.elapsed} ms; ${r.cache.error ?: "Sin error registrado"}")
        }
    }
    Text("Diagnóstico de actualizaciones", style = MaterialTheme.typography.titleSmall)
    Text(text.trim(), style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { EtecsaEngine.requestRefresh(manual = true) }, enabled = !checking) { Text(if (manualChecking) "Comprobando…" else "Verificar ahora") }
    TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copiar diagnóstico") }
    TextButton(onClick = { EtecsaEngine.clearCache() }, enabled = !checking) { Text("Limpiar caché ETECSA") }
    TextButton(onClick = requestAlerts) { Text("Autorizar avisos") }
    TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) } }) { Text("Ajustes de avisos de Android") }
}
