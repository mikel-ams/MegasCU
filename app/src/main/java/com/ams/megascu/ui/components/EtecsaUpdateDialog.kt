package com.ams.megascu.ui.components

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ams.megascu.etecsa.*
import java.io.File
import kotlinx.coroutines.*

/** Single manual/automatic update flow; the R17 download and installer validators remain authoritative. */
@Composable
internal fun EtecsaUpdateDialog(spec: EtecsaApp, prefs: SharedPreferences, visible: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rows by EtecsaEngine.rows.collectAsState()
    val liveRow = rows.firstOrNull { it.app.id == spec.id }
    val nowMs = rememberR181EtecsaTime()
    var refreshing by remember(spec) { mutableStateOf(!r18Fresh(EtecsaEngine.cached(spec), System.currentTimeMillis())) }
    var download by remember(spec) { mutableStateOf<Job?>(null) }
    var downloading by remember(spec) { mutableStateOf(false) }
    var file by remember(spec) { mutableStateOf<File?>(null) }
    var error by remember(spec) { mutableStateOf<String?>(null) }
    var bytes by remember(spec) { mutableLongStateOf(0L) }
    var total by remember(spec) { mutableLongStateOf(-1L) }
    var installing by remember(spec) { mutableStateOf(false) }
    var refreshAttempt by remember(spec) { mutableIntStateOf(0) }
    // The selected release is frozen while downloading, validating or installing a file.
    var operationRow by remember(spec) { mutableStateOf<EtecsaRow?>(null) }
    var shownUpdate by remember(spec) { mutableStateOf<Pair<EtecsaRow, Long>?>(null) }

    LaunchedEffect(spec, refreshAttempt) {
        // A fresh R17 cache already passes the same 15-minute gate; do not spend mobile data twice.
        if (refreshAttempt > 0 || !r18Fresh(EtecsaEngine.cached(spec), System.currentTimeMillis())) {
            refreshing = true
            if (EtecsaEngine.checking.value) {
                while (EtecsaEngine.checking.value) delay(100)
            } else EtecsaEngine.refresh()
            while (EtecsaEngine.checking.value) delay(100)
        }
        refreshing = false
    }
    DisposableEffect(spec) {
        onDispose { download?.cancel(); file?.delete() }
    }
    val presented = operationRow ?: liveRow
    val cache = presented?.cache ?: EtecsaCache(spec.seed)
    val fresh = r18Fresh(cache, nowMs)
    val update = presented?.r18FreshUpdate(nowMs) == true
    val native = !refreshing && liveRow != null && EtecsaDownloads.canDownload(context, spec, cache.release)
    val busy = downloading || installing
    LaunchedEffect(visible, presented, refreshing, update) {
        if (visible && !refreshing && update && presented != null) shownUpdate = presented to nowMs
    }
    fun acknowledge() {
        shownUpdate?.let { (row, time) -> R18EtecsaNoticeState.markPresented(prefs, row, time) }
    }
    val colors = MaterialTheme.colorScheme
    val close: () -> Unit = {
        if (!installing && visible) {
            acknowledge()
            download?.cancel()
            file?.delete()
            file = null
            onDismiss()
        }
    }

    // Keep the operation composed while a higher-priority window temporarily hides this dialog.
    if (visible) Dialog(onDismissRequest = close, properties = DialogProperties(
        dismissOnBackPress = !installing, dismissOnClickOutside = !installing
    )) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth().expressiveModalEntrance(),
            shape = RoundedCornerShape(28.dp), color = colors.surface,
            contentColor = colors.onSurface, border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f))) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), color = colors.primaryContainer,
                    contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
                    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                        Icon(if (file != null) Icons.Rounded.CheckCircle else Icons.Rounded.SystemUpdate,
                            null, Modifier.size(30.dp))
                    }
                }
                if (update && !busy && file == null) {
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer,
                        contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
                        Text("NUEVA VERSIÓN DETECTADA", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                val heading = when {
                    installing -> "Preparando instalación"
                    downloading && total > 0L && bytes >= total -> "Verificando APK…"
                    downloading -> "Descargando…"
                    file != null -> "APK verificado"
                    update -> "Nueva actualización"
                    else -> "Aplicación ETECSA"
                }
                Text(heading, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text(spec.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.r133Raised,
                    contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val installed = when {
                            presented?.installed?.known != true -> if (spec.id == EtecsaCatalog.services.id) "Desconocida" else "No verificable"
                            !presented.installed.present -> "No instalada"
                            else -> presented.installed.version?.let { "v${it.trimStart('v', 'V')}" } ?: "Desconocida"
                        }
                        R18EtecsaDetail("Instalada", installed)
                        R18EtecsaDetail(when {
                            update -> "Nueva versión"
                            cache.success <= 0L -> "Versión de referencia"
                            !fresh -> "Versión guardada"
                            else -> "Disponible"
                        }, "v${cache.release.version}", emphasis = update)
                        R18EtecsaDetail("Tamaño", cache.release.size)
                        R18EtecsaDetail(if (fresh) "Publicada" else "Fecha registrada", cache.release.date)
                        R18EtecsaDetail("Fuente", "etecsa.cu")
                    }
                }
                if (refreshing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Comprobando enlace oficial…", style = MaterialTheme.typography.bodySmall)
                } else if (downloading) {
                    if (total > 0L) LinearProgressIndicator(progress = { (bytes.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (total > 0L) "${(bytes.toDouble() / total * 100).toInt().coerceIn(0, 100)} % · ${bytes / 1024} KiB"
                        else "${bytes / 1024} KiB descargados", style = MaterialTheme.typography.bodySmall)
                    Text("El APK se verificará antes de ofrecer su instalación.", style = MaterialTheme.typography.bodySmall)
                } else if (file != null) {
                    Text("Firma APK comprobada y compatible con la identidad de confianza disponible. Android realizará la validación final.",
                        style = MaterialTheme.typography.bodySmall)
                } else if (!native) {
                    Text(if (spec.id == EtecsaCatalog.services.id) "Descarga desde la página oficial de ETECSA."
                        else "No se ha confirmado una versión reciente o falta una identidad de firma confiable. Abre la página oficial para continuar.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(if (spec.id == EtecsaCatalog.services.id) "Se comprobará la compatibilidad de la firma con la aplicación instalada antes de ofrecer la instalación."
                        else "La descarga se comprobará con la firma instalada. Esta comprobación local no certifica el origen oficial de la firma.",
                        style = MaterialTheme.typography.bodySmall)
                }
                error?.let {
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.errorContainer,
                        contentColor = colors.onErrorContainer) {
                        Text(it, Modifier.fillMaxWidth().padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                when {
                    file != null && !installing -> Button(onClick = {
                        if (!context.packageManager.canRequestPackageInstalls()) {
                            error = "Autoriza esta fuente en Android y vuelve a pulsar Instalar."
                            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))) }
                                .onFailure { error = "No se pudieron abrir los ajustes de instalación de Android." }
                        } else {
                            installing = true
                            val ready = requireNotNull(file)
                            val release = requireNotNull(operationRow).cache.release
                            scope.launch {
                                try {
                                    EtecsaDownloads.install(context, spec, release, ready)
                                    file = null // Android owns a read grant; R17 cache cleanup handles old files.
                                    acknowledge()
                                    onDismiss()
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { error = e.message ?: "No se pudo instalar"; ready.delete(); file = null; operationRow = null }
                                finally { installing = false }
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Instalar") }
                    !refreshing && !busy -> {
                        Button(onClick = {
                            if (!native) {
                                runCatching { EtecsaDownloads.openOfficial(context, spec) }
                                    .onFailure { error = "No se pudo abrir el navegador" }
                            } else if (!EtecsaDownloads.canDownload(context, spec, cache.release)) {
                                // Re-check at the click, not only at composition time.
                                error = "La versión o su comprobación ha cambiado. Verifica de nuevo."
                                refreshing = true
                                refreshAttempt++
                            } else {
                                error = null; bytes = 0; total = -1; downloading = true
                                operationRow = requireNotNull(liveRow)
                                val release = requireNotNull(operationRow).cache.release
                                download = scope.launch {
                                    try { file = EtecsaDownloads.download(context, spec, release) { b, t -> bytes = b; total = t } }
                                    catch (e: CancellationException) { throw e }
                                    catch (e: Exception) { error = e.message ?: "Descarga no válida" }
                                    finally { downloading = false; if (file == null) operationRow = null }
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            if (native) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (!native) "Abrir página oficial" else if (update) "Descargar actualización" else "Descargar APK",
                                textAlign = TextAlign.Center)
                        }
                        if (!native) TextButton(onClick = { refreshing = true; error = null; refreshAttempt++ },
                            modifier = Modifier.fillMaxWidth()) { Text("Verificar de nuevo") }
                        if (native && error != null) TextButton(onClick = {
                            runCatching { EtecsaDownloads.openOfficial(context, spec) }
                                .onFailure { error = "No se pudo abrir el navegador" }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Abrir página oficial") }
                    }
                }
                TextButton(onClick = close, enabled = !installing, modifier = Modifier.fillMaxWidth()) {
                    Text(if (downloading) "Cancelar descarga" else if (update && file == null) "Más tarde" else "Cerrar")
                }
            }
        }
    }
}

@Composable
private fun R18EtecsaDetail(label: String, value: String, emphasis: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasis) FontWeight.Bold else FontWeight.Medium,
            color = if (emphasis) r133ReadableForeground(colors.r133Raised, colors.primary) else LocalContentColor.current,
            textAlign = TextAlign.End)
    }
}

/** Shared clock for the card and dialog: expiry is reflected even without a new network emission. */
@Composable
internal fun rememberR181EtecsaTime(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(5_000) }
    }
    return now
}
