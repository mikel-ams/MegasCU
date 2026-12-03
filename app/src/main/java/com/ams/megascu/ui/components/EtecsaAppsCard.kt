package com.ams.megascu.ui.components

import android.Manifest
import android.content.SharedPreferences
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.ams.megascu.etecsa.*
import kotlinx.coroutines.*
import java.io.File
import java.time.ZonedDateTime
import java.text.DateFormat
import java.util.Date
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.ams.megascu.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
                Icon(Icons.Rounded.Apps, null, Modifier.size(24.dp))
                Column(Modifier.weight(1f)) {
                    Text("Aplicaciones ETECSA", fontWeight = FontWeight.Bold)
                    Text("Mostrar el catálogo experimental en Inicio.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = enabled, onCheckedChange = {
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

/** Experimental, gated by the developer flag. NautaGo retains its placeholder actions. */
@Composable
internal fun EtecsaAppsCard(prefs: SharedPreferences, modifier: Modifier = Modifier) {
    val iconStyle = rememberR17EtecsaIconStyle(prefs)
    val colors = MaterialTheme.colorScheme
    val rows by EtecsaEngine.rows.collectAsState()
    val authorized by EtecsaEngine.authorized.collectAsState()
    val checking by EtecsaEngine.checking.collectAsState()
    val requestAlerts = rememberEtecsaAlertAuthorization()
    var pending by remember { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(48.dp), shape = RoundedCornerShape(20.dp), color = colors.r133Raised,
                    contentColor = r133ReadableForeground(colors.r133Raised, colors.primary)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Apps, null, Modifier.size(26.dp)) }
                }
                Column(Modifier.weight(1f)) {
                    Text("Aplicaciones ETECSA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Descargas y avisos de nuevas versiones", style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                r17EtecsaApps.forEachIndexed { index, app ->
                    val spec = app.spec
                    val row = rows.firstOrNull { it.app.id == spec?.id }
                    val top = if (index == 0) 22.dp else 5.dp
                    val bottom = if (index == r17EtecsaApps.lastIndex) 22.dp else 5.dp
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                        color = colors.r133Raised, contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            R17EtecsaBrandIcon(app, iconStyle, Modifier.size(40.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(spec?.let { "v${row?.cache?.release?.version ?: it.seed.version}" } ?: "AMS · Versión pendiente", style = MaterialTheme.typography.labelSmall)
                                if (spec != null) {
                                    row?.installed?.version?.let { Text("Instalada: v${it.trimStart('v', 'V')}", style = MaterialTheme.typography.labelSmall) }
                                    Text(if (checking) "Comprobando…" else row?.status ?: "Sin comprobar", style = MaterialTheme.typography.labelSmall)
                                    if (row?.verified != true) {
                                        val status = if ((row?.cache?.success ?: 0L) > 0) "Datos guardados" else "Datos de referencia"
                                        Text(listOfNotNull(status, row?.cache?.error).joinToString(" · "), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            FilledTonalIconButton(onClick = { if (spec != null) selectedId = spec.id else pending = "Descargar ${app.title}" }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Download, "Descargar ${app.title}", Modifier.size(20.dp))
                            }
                            FilledTonalIconButton(onClick = {
                                if (spec == null) pending = "Avisos de ${app.title}" else {
                                    val activate = !(row?.alerts ?: EtecsaEngine.alerts(spec.id))
                                    EtecsaEngine.setAlerts(spec.id, activate)
                                    if (activate) requestAlerts()
                                }
                            }, modifier = Modifier.size(48.dp)) {
                                val active = spec != null && (row?.alerts ?: EtecsaEngine.alerts(spec.id)) && authorized
                                Icon(if (active) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone,
                                    "Avisos de ${app.title}: ${if (active) "activados" else "desactivados o sin autorización"}", Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
            Text("Función experimental · NautaGo es un proyecto AMS con monitor pendiente.", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = { EtecsaEngine.requestRefresh() }, enabled = !checking) { Text("Verificar ahora") }
            pending?.let { action ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$action · Próximamente", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { pending = null }) { Text("Cerrar") }
                }
            }
        }
    }
    EtecsaCatalog.apps.firstOrNull { it.id == selectedId }?.let { spec ->
        EtecsaDownloadDialog(spec, onDismiss = { selectedId = null })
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
    TextButton(onClick = { EtecsaEngine.requestRefresh() }, enabled = !checking) { Text(if (checking) "Comprobando…" else "Verificar ahora") }
    TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copiar diagnóstico") }
    TextButton(onClick = { EtecsaEngine.clearCache() }, enabled = !checking) { Text("Limpiar caché ETECSA") }
    TextButton(onClick = requestAlerts) { Text("Autorizar avisos") }
    TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) } }) { Text("Ajustes de avisos de Android") }
}

@Composable
private fun EtecsaDownloadDialog(spec: EtecsaApp, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cache by remember(spec) { mutableStateOf(EtecsaEngine.cached(spec)) }
    var refreshing by remember { mutableStateOf(true) }
    var download by remember { mutableStateOf<Job?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var bytes by remember { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(-1L) }
    var installing by remember { mutableStateOf(false) }
    LaunchedEffect(spec) {
        // Refresh before choosing a link. If another check is active, wait for it instead of repeating it.
        if (EtecsaEngine.checking.value) {
            while (EtecsaEngine.checking.value) delay(100)
        } else EtecsaEngine.refresh()
        cache = EtecsaEngine.cached(spec)
        refreshing = false
    }
    DisposableEffect(spec) {
        onDispose { download?.cancel(); file?.delete() }
    }
    val native = EtecsaDownloads.canDownload(context, spec, cache.release)
    val busy = downloading || installing
    AlertDialog(onDismissRequest = { if (!installing) { download?.cancel(); file?.delete(); onDismiss() } },
        title = { Text(spec.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Versión v${cache.release.version} · ${cache.release.size}")
                val dateLabel = when {
                    cache.success <= 0 -> "Fecha de referencia"
                    cache.error != null -> "Última fecha guardada"
                    else -> "Publicada"
                }
                Text("$dateLabel: ${cache.release.date} · www.etecsa.cu")
                if (refreshing) Text("Comprobando enlace oficial…")
                else if (!native) Text("No se ha confirmado una versión reciente o falta una identidad de firma confiable. Abre la página oficial para continuar.")
                if (downloading) {
                    if (total > 0) LinearProgressIndicator(progress = { (bytes.toFloat() / total).coerceIn(0f, 1f) }) else LinearProgressIndicator()
                    Text("${bytes / 1024} KiB descargados")
                }
                if (!refreshing && native && file == null) Text("La actualización se comprueba con la firma instalada. Esta comprobación local no certifica el origen oficial de la firma.")
                if (file != null) Text("Firma APK comprobada y compatible con la identidad de confianza disponible. Android realizará la validación final.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }, confirmButton = {
            when {
                file != null && !installing -> TextButton(onClick = {
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        error = "Autoriza esta fuente en Android y vuelve a pulsar Instalar."
                        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))) }
                    } else {
                        installing = true
                        val ready = requireNotNull(file)
                        scope.launch {
                            try {
                                EtecsaDownloads.install(context, spec, cache.release, ready)
                                file = null // Installer owns a read grant; cache cleanup removes old files later.
                                onDismiss()
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = e.message ?: "No se pudo instalar"; ready.delete(); file = null }
                            finally { installing = false }
                        }
                    }
                }) { Text("Instalar") }
                !refreshing && !busy -> TextButton(onClick = {
                    if (!native) {
                        runCatching { EtecsaDownloads.openOfficial(context, spec) }.onFailure { error = "No se pudo abrir el navegador" }
                    } else {
                        error = null; bytes = 0; total = -1; downloading = true
                        download = scope.launch {
                            try { file = EtecsaDownloads.download(context, spec, cache.release) { b, t -> bytes = b; total = t } }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = e.message ?: "Descarga no válida" }
                            finally { downloading = false }
                        }
                    }
                }) { Text(if (native) "Descargar" else "Abrir página oficial") }
            }
        }, dismissButton = { TextButton(enabled = !installing, onClick = { download?.cancel(); file?.delete(); onDismiss() }) { Text(if (busy) "Cancelar" else "Cerrar") } })
}
