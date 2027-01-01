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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.ams.megascu.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.layout.Layout

private data class R17EtecsaApp(
    val title: String, val spec: EtecsaApp?, val colorIcon: Int, val darkColorIcon: Int, val vectorIcon: Int,
    val repo: String? = null, val description: String = ""
)
private val r17EtecsaApps = listOf(
    R17EtecsaApp(EtecsaCatalog.transfer.title, EtecsaCatalog.transfer, R.drawable.transfermovil_color, R.drawable.transfermovil_color_dark, R.drawable.ic_transfermovil),
    R17EtecsaApp(EtecsaCatalog.services.title, EtecsaCatalog.services, R.drawable.servicios_en_linea_color, R.drawable.servicios_en_linea_color_dark, R.drawable.ic_servicios_en_linea),
    R17EtecsaApp("NautaGo", null, R.drawable.nautago_color, R.drawable.nautago_color_dark, R.drawable.ic_nautago, "NautaGo", "Gestiona tus cuentas y sesiones de Nauta Hogar."),
    R17EtecsaApp("elCAMBIO", null, R.drawable.elcambio_color, R.drawable.elcambio_color, R.drawable.ic_elcambio, "TasasCUP", "Tasas de cambio y conversión de divisas en Cuba.")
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
private fun R17EtecsaBrandIcon(
    app: R17EtecsaApp,
    style: R17EtecsaIconStyle,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.r133Raised
) {
    val colors = MaterialTheme.colorScheme
    val opticalScale = if (app.title == "elCAMBIO") 1.12f else 1f
    val opticalModifier = modifier.graphicsLayer { scaleX = opticalScale; scaleY = opticalScale }
    // Resolve against the actual surrounding surface, not the system night flag.
    if (style == R17EtecsaIconStyle.Color) {
        val resource = if (containerColor.luminance() < 0.179f) app.darkColorIcon else app.colorIcon
        Image(painterResource(resource), contentDescription = null, modifier = opticalModifier)
    } else {
        Icon(painterResource(app.vectorIcon), contentDescription = null, modifier = opticalModifier,
            tint = r133ReadableForeground(containerColor, colors.primary))
    }
}

@Composable
internal fun rememberR17EtecsaVisible(prefs: SharedPreferences): Boolean {
    fun read() = r17EtecsaVisible(prefs::getBoolean)
    var visible by remember(prefs) { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == R17EtecsaPreference) visible = read()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        visible = read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return visible
}

@Composable
internal fun R17EtecsaOptions(prefs: SharedPreferences, modifier: Modifier = Modifier, showDiagnostics: Boolean = false) {
    val enabled = rememberR17EtecsaVisible(prefs)
    val requestAlerts = rememberEtecsaAlertAuthorization()
    val iconStyle = rememberR17EtecsaIconStyle(prefs)
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionPolicy.current
    val haptic = LocalHapticFeedback.current
    val animDurationMs = if (motion.reduceMotion || motion.powerSaver) 0 else 220
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                R18EtecsaSectionIcon()
                Column(Modifier.weight(1f)) {
                    Text("Otras aplicaciones", fontWeight = FontWeight.Bold)
                    Text("Mostrar el catálogo en Inicio.", style = MaterialTheme.typography.bodySmall)
                }
                ExpressiveSwitch(checked = enabled, onCheckedChange = {
                    prefs.edit().putBoolean(R17EtecsaPreference, it).apply()
                    if (it) requestAlerts()
                })
            }
            if (enabled) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    r17EtecsaApps.forEach { app ->
                        R17EtecsaBrandIcon(app, iconStyle, Modifier.size(36.dp), containerColor = colors.r133Card)
                    }
                }
                HorizontalDivider()
                Text("Estilo de iconos", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    R17EtecsaIconStyle.entries.forEachIndexed { index, option ->
                        val selected = iconStyle == option
                        val inner by animateDpAsState(
                            targetValue = if (selected) 26.dp else 6.dp,
                            animationSpec = tween(animDurationMs),
                            label = "iconShape"
                        )
                        val target = if (selected) colors.secondaryContainer else colors.r133Raised
                        val fill by animateColorAsState(
                            targetValue = target,
                            animationSpec = tween(animDurationMs),
                            label = "iconFill"
                        )
                        val shape = RoundedCornerShape(
                            topStart = if (index == 0) 26.dp else inner,
                            bottomStart = if (index == 0) 26.dp else inner,
                            topEnd = if (index == 0) inner else 26.dp,
                            bottomEnd = if (index == 0) inner else 26.dp
                        )
                        val optionLabel = if (option == R17EtecsaIconStyle.Color) "A color" else "Nativo"
                        Surface(
                            modifier = Modifier.weight(1f).clip(shape),
                            shape = shape,
                            color = fill,
                            contentColor = r133ReadableForeground(fill, colors.onSurface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            if (!selected) haptic.megasFeedback(MegasFeedback.Selection)
                                            prefs.edit().putString(R17EtecsaIconPreference, option.storedValue).apply()
                                        }
                                    )
                                    .semantics {
                                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                                    }
                                    .sizeIn(minHeight = 48.dp)
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    R17EtecsaBrandIcon(r17EtecsaApps.first(), option, Modifier.size(32.dp), containerColor = target)
                                    R17EtecsaBrandIcon(r17EtecsaApps.last(), option, Modifier.size(32.dp), containerColor = target)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                                    Text(
                                        optionLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Text(if (iconStyle == R17EtecsaIconStyle.Color) "Identidad cromática de cada aplicación." else "Iconos adaptados al tema de MegasCU.",
                    style = MaterialTheme.typography.bodySmall)
                if (!showDiagnostics) {
                    val rows by EtecsaEngine.rows.collectAsState()
                    val authorized by EtecsaEngine.authorized.collectAsState()
                    HorizontalDivider()
                    Text("Avisos de aplicaciones", style = MaterialTheme.typography.titleSmall)
                    r17EtecsaApps.filter { it.spec != null }.forEach { app ->
                        val spec = requireNotNull(app.spec)
                        val checked = rows.firstOrNull { it.app.id == spec.id }?.alerts ?: EtecsaEngine.alerts(spec.id)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            R17EtecsaBrandIcon(app, iconStyle, Modifier.size(28.dp), containerColor = colors.r133Card)
                            Column(Modifier.weight(1f)) {
                                Text(app.title, style = MaterialTheme.typography.bodyMedium)
                                if (checked && !authorized) Text("Falta el permiso de notificaciones", style = MaterialTheme.typography.bodySmall)
                            }
                            ExpressiveSwitch(checked = checked, onCheckedChange = {
                                EtecsaEngine.setAlerts(spec.id, it)
                                if (it) requestAlerts()
                            })
                        }
                    }
                }
                if (showDiagnostics) {
                    HorizontalDivider()
                    EtecsaDiagnostics(requestAlerts)
                }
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

/** Optional catalogue, enabled by default. ETECSA and independent AMS releases stay decoupled. */
@Composable
internal fun EtecsaAppsCard(prefs: SharedPreferences, onOpenApp: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ams = rememberAmsReleases(prefs)
    val amsInstalled = rememberAmsInstalled(context)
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
                    Text("Otras aplicaciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                                    val release = ams.versions[app.repo]
                                    IconButton(enabled = release != null && app.repo != null, onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/mikel-ams/${app.repo}/releases"))
                                            )
                                        }
                                    }, modifier = Modifier.size(48.dp)) {
                                        Icon(
                                            if (release == null) Icons.Rounded.Schedule else Icons.Rounded.Download,
                                            if (release == null) "Sin versión pública confirmada" else "Ver versiones de ${app.title}",
                                            Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                            val info: @Composable () -> Unit = {
                                Text(app.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (spec == null) {
                                    Text(app.description, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        amsInstalledLabel(amsInstalled[app.repo], ams.versions[app.repo], ams.loading, app.repo in ams.unavailable),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                } else {
                                    val installedVersion = row?.installed?.version
                                    val published = row?.cache?.release?.version ?: spec.seed.version
                                    Text(
                                        if (installedVersion != null) "Instalada · v${installedVersion.trimStart('v', 'V')}"
                                        else "Disponible · v$published",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    if (update) {
                                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = colors.primaryContainer,
                                            contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
                                            Text("Nueva versión", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (row?.installed?.present == true) {
                                        Text(when {
                                            manualChecking -> "Comprobando…"
                                            spec.id == EtecsaCatalog.services.id -> r193ServicesStatus(row, nowMs)
                                            row.verified && !r18Fresh(row.cache, nowMs) -> "Datos guardados · Verificar"
                                            else -> row.status
                                        },
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (row?.installed?.present == true && spec.id != EtecsaCatalog.services.id && !row.verified && row.cache.error != null) {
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
                TextButton(onClick = { EtecsaEngine.requestRefresh(manual = true); ams.refresh() }, enabled = !checking && !ams.loading) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (manualChecking || ams.loading) "Comprobando…" else "Verificar ahora")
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
