package com.ams.megascu.ui.components

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import com.ams.megascu.utils.Diagnostics
import com.ams.megascu.utils.DiagnosticPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/** Embedded developer-only workspace; inherits the owning window and its insets. */
@Composable
internal fun DiagnosticsWorkspace(onBack: () -> Unit, active: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by Diagnostics.recording.collectAsState()
    var days by rememberSaveable { mutableIntStateOf(90) }
    var summary by remember { mutableStateOf<Diagnostics.Summary?>(null) }
    var report by remember { mutableStateOf<List<JSONObject>?>(null) }
    var imported by remember { mutableStateOf(false) }
    var showEvents by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Diagnostics.Preview?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme

    fun runAction(error: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = error }
            finally { busy = false }
        }
    }
    fun back() {
        if (busy) return
        when {
            preview != null -> { preview = null; message = null }
            confirm -> confirm = false
            showEvents -> { showEvents = false; message = null }
            else -> onBack()
        }
    }
    BackHandler(enabled = active && (busy || preview != null || confirm || showEvents)) { back() }
    // Read only when a mutation occurred; coalesce bursts to avoid scanning the log per event.
    LaunchedEffect(context) {
        try { report = Diagnostics.local(context) } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "No se pudo leer el registro local." }
        var seen = -1L
        while (true) {
            val rev = Diagnostics.revision.value
            if (rev != seen) {
                try { summary = Diagnostics.summary(context); seen = rev }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "No se pudo leer el estado del registro." }
            }
            delay(4_000)
        }
    }
    DisposableEffect(preview) {
        val prepared = preview
        onDispose { prepared?.let { Diagnostics.discard(context.applicationContext, it) } }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runAction("ZIP inválido, incompatible o demasiado grande.") {
            report = withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openInputStream(uri)).use { Diagnostics.read(it) }
            }
            imported = true
            showEvents = true
        }
    }
    val workspaceHeader: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { back() }, enabled = !busy) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
            Text("Diagnóstico · Desarrollo", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = r133ReadableForeground(colors.r133Page, colors.error), style = MaterialTheme.typography.bodyMedium) }
    }
    val previewPanel: @Composable (Diagnostics.Preview) -> Unit = { prepared ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        DiagnosticHero("Tú decides qué compartir", "El ZIP se ha preparado localmente. No se ha enviado ningún dato.", Icons.Rounded.Lock)
                        DiagnosticPanel {
                            Text("Contenido del informe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            DiagnosticValue("Periodo", "Últimos ${prepared.days} días")
                            DiagnosticValue("Eventos incluidos", "${prepared.count}")
                            DiagnosticValue("Tamaño del ZIP", "${(prepared.bytes + 1023) / 1024} KB")
                            DiagnosticValue("Archivos", "resumen.txt · eventos.jsonl")
                        }
                        DiagnosticPanel {
                            Text("Puede contener", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Versión y build de MegasCU, versión de Android, fechas, tipos de eventos, identificadores aleatorios de sesión y operación, y duración de consultas.")
                            Text("También puede incluir el tipo de consulta, su origen, el intento y la categoría técnica del fallo.", style = MaterialTheme.typography.bodySmall)
                            if (prepared.hasConsumption) Text("Este informe incluye cantidades de consumo, límites y umbrales.")
                            Text("No contiene números telefónicos, comandos ni respuestas USSD, contraseñas o identificadores de SIM en el esquema admitido.", style = MaterialTheme.typography.bodySmall)
                            Text("Los destinatarios pueden conservar una copia del ZIP aunque borres los registros locales.", style = MaterialTheme.typography.bodySmall)
                        }
                        ExpressiveButton(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                            runAction("No se pudo compartir el informe. Vuelve a prepararlo si fue borrado.") {
                                val file = Diagnostics.approve(context, prepared)
                                preview = null
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    clipData = ClipData.newRawUri("Diagnóstico MegasCU", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(send, "Compartir diagnóstico"))
                            }
                        }) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(8.dp)); Text("Compartir informe ZIP") }
                        TextButton(onClick = { back() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
                    }
    }
    val statePanel: @Composable () -> Unit = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(28.dp), color = colors.primaryContainer, contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Registro técnico local", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.Lock, null, Modifier.size(28.dp))
                                }
                                Text(summary?.count?.toString() ?: "—", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                                Text("Eventos registrados · ${summary?.let { (it.bytes + 1023) / 1024 } ?: "—"} KB", style = MaterialTheme.typography.bodyMedium)
                                LinearProgressIndicator(progress = { ((summary?.bytes ?: 0L).toFloat() / DiagnosticPolicy.LIMIT).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                                Text("Hasta 90 días · 20 MB", style = MaterialTheme.typography.labelMedium)
                                if ((summary?.droppedThisProcess ?: 0) > 0) Text("${summary?.droppedThisProcess} eventos no guardados en este proceso", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                            DiagnosticPanel {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Registrar diagnóstico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(if (enabled) "Activado · Solo en este dispositivo" else "Desactivado", style = MaterialTheme.typography.bodySmall)
                                    }
                                    ExpressiveSwitch(checked = enabled, enabled = !busy && preview == null, onCheckedChange = { value ->
                                        runAction("No se pudo cambiar el registro.") { Diagnostics.enable(value); summary = Diagnostics.summary(context) }
                                    })
                                }
                                Text("El registro está activo por defecto y se guarda solo en este dispositivo. Desactivarlo detiene los eventos nuevos; los anteriores se conservan hasta su borrado o vencimiento.", style = MaterialTheme.typography.bodySmall)
                            }
                            DiagnosticEntry("Importar ZIP", subtitle = "Abrir un informe de soporte sin guardarlo", icon = Icons.Rounded.FolderOpen, enabled = !busy && preview == null) {
                                picker.launch(arrayOf("application/zip", "application/octet-stream"))
                            }
                            Text("Periodo del informe", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                DiagnosticPolicy.periods.forEachIndexed { index, period ->
                                    val selected = days == period
                                    val shape = if (selected) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = if (index == 0) 24.dp else 6.dp, bottomStart = if (index == 0) 24.dp else 6.dp, topEnd = if (index == 2) 24.dp else 6.dp, bottomEnd = if (index == 2) 24.dp else 6.dp)
                                    Surface(selected = selected, onClick = { days = period }, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = shape,
                                        color = if (selected) colors.primary else colors.r133Card,
                                        contentColor = if (selected) colors.onPrimary else r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                                        Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) { Text("$period días", style = MaterialTheme.typography.labelLarge) }
                                    }
                                }
                            }
                            DiagnosticPanel {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.Lock, null)
                                    Column { Text("Privacidad", fontWeight = FontWeight.Bold); Text("Revisa el informe antes de elegir con quién compartirlo. No hay envío automático.", style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                            ExpressiveButton(enabled = !busy && preview == null && (summary?.count ?: 0) > 0, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                                runAction("No se pudo preparar el informe.") {
                                    preview = Diagnostics.prepare(context, days)
                                    if (preview == null) message = "No hay eventos en el periodo seleccionado."
                                }
                            }) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(8.dp)); Text("Preparar informe ZIP") }
                            if (summary?.count == 0) Text("Todavía no hay eventos para compartir.", style = MaterialTheme.typography.bodySmall)
                            TextButton(enabled = !busy && summary != null && ((summary?.bytes ?: 0) > 0 || (summary?.exports ?: 0) > 0 || (summary?.droppedThisProcess ?: 0) > 0), onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Delete, null, tint = colors.error); Spacer(Modifier.width(8.dp)); Text("Borrar registros", color = colors.error)
                            }
            Spacer(Modifier.height(16.dp))
        }
    }
    val eventsPanel: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (imported) "Informe importado" else "Registro local", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (imported) TextButton(enabled = !busy, onClick = {
                    runAction("No se pudo leer el registro.") { report = Diagnostics.local(context); imported = false }
                }) { Text("Ver local") }
            }
            val rows = report
            if (rows == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TextButton(enabled = !busy, onClick = { runAction("No se pudo leer el registro.") { report = Diagnostics.local(context); imported = false } }) { Text("Cargar registro") }
            } else DiagnosticTimeline(rows, imported, busy, modifier = Modifier.weight(1f), onRefresh = {
                runAction("No se pudo leer el registro.") { report = Diagnostics.local(context) }
            })
        }
    }
    Column(Modifier.fillMaxSize()) {
        val prepared = preview
        R192AdaptivePanes(Modifier.weight(1f).fillMaxWidth(),
            primary = { Column(Modifier.fillMaxSize()) { workspaceHeader(); Box(Modifier.weight(1f).fillMaxWidth()) { statePanel() } } },
            secondary = {
                if (prepared != null) {
                    previewPanel(prepared)
                } else eventsPanel()
            },
            compact = {
                Column(Modifier.fillMaxSize()) {
                    workspaceHeader()
                    if (prepared != null) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { previewPanel(prepared) }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(false to "Estado", true to "Eventos").forEach { (events, label) ->
                                Surface(selected = showEvents == events, onClick = { showEvents = events }, enabled = !busy,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(24.dp),
                                    color = if (showEvents == events) colors.primary else colors.r133Card,
                                    contentColor = if (showEvents == events) colors.onPrimary else r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                                    Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelLarge) }
                                }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) { if (showEvents) eventsPanel() else statePanel() }
                    }
                }
            })
    }
        if (confirm) R21AlertDialog(onDismissRequest = { confirm = false }, modifier = Modifier.expressiveModalEntrance(),
            title = { Text("¿Borrar registros?") }, text = { Text("Se borrarán los eventos locales y los ZIP generados por MegasCU. Las copias ya compartidas no se pueden recuperar. Si el registro sigue activo, se guardarán eventos nuevos.") },
            confirmButton = { TextButton(onClick = { confirm = false; runAction("No se pudieron borrar todos los registros.") { Diagnostics.clear(context); preview = null; report = Diagnostics.local(context); imported = false; summary = Diagnostics.summary(context) } }) { Text("Borrar", color = colors.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } })
}

@Composable
private fun DiagnosticPanel(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.r133Card, contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
private fun DiagnosticHero(title: String, subtitle: String, icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.primaryContainer, contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, Modifier.size(32.dp)); Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(subtitle)
        }
    }
}

@Composable
private fun DiagnosticValue(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
    }
}

@Composable
internal fun DiagnosticEntry(title: String, modifier: Modifier = Modifier, subtitle: String = "Registro local e informes de soporte", icon: ImageVector = Icons.Rounded.Lock, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(24.dp), color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.size(44.dp), shape = RoundedCornerShape(16.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) { Box(contentAlignment = Alignment.Center) { Icon(icon, null) } }
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium); Text(subtitle, style = MaterialTheme.typography.bodySmall) }
            Icon(Icons.Rounded.ChevronRight, null)
        }
    }
}

private data class DiagnosticLabel(val title: String, val group: String, val icon: ImageVector, val error: Boolean = false)
private fun diagnosticLabel(event: String): DiagnosticLabel = when (event) {
    "USSD" -> DiagnosticLabel("Consulta USSD iniciada", "USSD", Icons.Rounded.Phone)
    "USSD_OK" -> DiagnosticLabel("Consulta USSD completada", "USSD", Icons.Rounded.CheckCircle)
    "USSD_ERROR" -> DiagnosticLabel("Error de consulta USSD", "USSD", Icons.Rounded.Error, true)
    "DATA_REFRESH" -> DiagnosticLabel("Consulta de datos solicitada", "USSD", Icons.Rounded.Refresh)
    "DAILY_THRESHOLD" -> DiagnosticLabel("Umbral diario alcanzado", "Alertas", Icons.Rounded.Info)
    "DAILY_ALERT" -> DiagnosticLabel("Aviso de consumo solicitado", "Alertas", Icons.Rounded.Notifications)
    "EXPIRATION_ALERT" -> DiagnosticLabel("Aviso de vencimiento solicitado", "Alertas", Icons.Rounded.Notifications)
    "IN_APP_ALERT" -> DiagnosticLabel("Error mostrado en la app", "Alertas", Icons.Rounded.Error, true)
    "UPDATE_CHECK_CANCELLED" -> DiagnosticLabel("Comprobación cancelada", "Actualizaciones", Icons.Rounded.Close)
    "UPDATE_CHECK_DONE" -> DiagnosticLabel("Comprobación terminada", "Actualizaciones", Icons.Rounded.Refresh)
    "UPDATE_CHECK" -> DiagnosticLabel("Comprobación de actualización", "Actualizaciones", Icons.Rounded.Refresh)
    "UPDATE_FOUND" -> DiagnosticLabel("Actualización detectada", "Actualizaciones", Icons.Rounded.Info)
    "UPDATE_NOTIFICATION" -> DiagnosticLabel("Notificación de actualización", "Actualizaciones", Icons.Rounded.Notifications)
    "UPDATE_ERROR" -> DiagnosticLabel("Error de comprobación", "Actualizaciones", Icons.Rounded.Error, true)
    "DOWNLOAD" -> DiagnosticLabel("Descarga iniciada", "Actualizaciones", Icons.Rounded.Download)
    "DOWNLOAD_OK" -> DiagnosticLabel("APK descargado y validado", "Actualizaciones", Icons.Rounded.CheckCircle)
    "DOWNLOAD_ERROR" -> DiagnosticLabel("Error de descarga o validación", "Actualizaciones", Icons.Rounded.Error, true)
    "DOWNLOAD_CANCELLED" -> DiagnosticLabel("Descarga cancelada", "Actualizaciones", Icons.Rounded.Close)
    "INSTALLER" -> DiagnosticLabel("Instalador de Android abierto", "Actualizaciones", Icons.Rounded.OpenInNew)
    "BACKGROUND" -> DiagnosticLabel("Tarea en segundo plano", "Sistema", Icons.Rounded.History)
    "CANCELLED" -> DiagnosticLabel("Operación cancelada", "USSD", Icons.Rounded.Close)
    else -> DiagnosticLabel("Inicio de MegasCU", "Sistema", Icons.Rounded.Info)
}

@Composable
private fun DiagnosticTimeline(rows: List<JSONObject>, imported: Boolean, busy: Boolean, modifier: Modifier = Modifier, onRefresh: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Todos") }
    var expanded by remember(rows) { mutableStateOf<Set<Int>>(emptySet()) }
    var raw by remember(rows) { mutableStateOf<Set<Int>>(emptySet()) }
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visible = remember(rows, filter) { rows.withIndex().filter { filter == "Todos" || diagnosticLabel(it.value.getString("event")).group == filter } }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.LONG) }
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${rows.size} eventos recientes · máximo 200", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            if (!imported) IconButton(onClick = onRefresh, enabled = !busy) { Icon(Icons.Rounded.Refresh, "Actualizar registro") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Todos", "USSD", "Alertas", "Actualizaciones", "Sistema").forEach { category -> FilterChip(selected = filter == category, onClick = { filter = category }, label = { Text(category) }) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (visible.isEmpty()) item { DiagnosticPanel { Text("No hay eventos en esta categoría.") } }
            itemsIndexed(visible, key = { _, entry -> entry.index }) { index, entry ->
                val row = entry.value
                val id = entry.index
                val date = dateFormat.format(Date(row.getLong("time")))
                if (index == 0 || date != dateFormat.format(Date(visible[index - 1].value.getLong("time")))) {
                    Text(date, Modifier.padding(vertical = 8.dp, horizontal = 4.dp), style = MaterialTheme.typography.labelLarge, color = r133ReadableForeground(colors.r133Page, colors.primary))
                }
                val label = diagnosticLabel(row.getString("event"))
                Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(), color = colors.r133Card, contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                    Column {
                        Surface(onClick = { expanded = if (id in expanded) expanded - id else expanded + id }, color = colors.r133Card, contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(Modifier.size(40.dp), shape = RoundedCornerShape(14.dp), color = if (label.error) colors.errorContainer else colors.primaryContainer, contentColor = if (label.error) colors.onErrorContainer else colors.onPrimaryContainer) { Box(contentAlignment = Alignment.Center) { Icon(label.icon, null) } }
                                Column(Modifier.weight(1f)) { Text(label.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium); Text(timeFormat.format(Date(row.getLong("time"))), style = MaterialTheme.typography.bodySmall) }
                                Icon(if (id in expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (id in expanded) "Contraer" else "Expandir")
                            }
                        }
                        if (id in expanded) Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiagnosticValue("Identificador", row.getString("event"))
                            DiagnosticValue("Versión y build", "${row.getString("version")} · ${row.getLong("build")}")
                            if (row.has("durationMs")) DiagnosticValue("Duración", "${row.getLong("durationMs")} ms")
                            if (row.has("processCpuMs")) {
                                DiagnosticValue("CPU del proceso", "${row.getLong("processCpuMs")} ms")
                                val discharge = if (row.has("deviceDischargeUah"))
                                    "${row.getLong("deviceDischargeUah") / 1000.0} mAh" else "Sin lectura de descarga"
                                DiagnosticValue("Descarga del teléfono", discharge)
                            }
                            if (row.has("queryType")) {
                                DiagnosticValue("Consulta", when (row.getString("queryType")) {
                                    "BALANCE" -> "Saldo"; "DATA_BALANCE" -> "Datos móviles"; "BONUS" -> "Bonos"
                                    "MINUTES" -> "Minutos"; "SMS" -> "SMS"; "RECHARGE_STATUS" -> "Vigencia de recarga"
                                    else -> "Otra operación"
                                })
                                DiagnosticValue("Origen", when (row.getString("source")) {
                                    "BACKGROUND" -> "Segundo plano"; "WIDGET" -> "Widget"
                                    "FOREGROUND" -> "Al abrir"; else -> "Manual"
                                })
                                DiagnosticValue("Intento", if (row.getInt("retryAttempt") == 0) "Inicial" else "Reintento 1")
                                DiagnosticValue("Tiempo límite de red", "${row.getLong("timeoutMs")} ms")
                                if (row.has("errorType")) DiagnosticValue("Tipo de error", row.getString("errorType"))
                                if (row.has("failureReason")) DiagnosticValue("Causa técnica", row.getString("failureReason"))
                            }
                            if (row.has("usageBytes")) {
                                val used = row.getLong("usageBytes"); val limit = row.getLong("limitBytes")
                                DiagnosticValue("Consumo / límite", "${used / 1048576} / ${limit / 1048576} MB")
                                DiagnosticValue("Umbral", "${row.getInt("thresholdPercent")}%")
                                if (limit > 0) LinearProgressIndicator(progress = { (used.toDouble() / limit).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            }
                            if (row.has("operation")) DiagnosticValue("Operación", row.getString("operation"))
                            TextButton(onClick = { raw = if (id in raw) raw - id else raw + id }) { Text(if (id in raw) "Ocultar JSON" else "Ver JSON original") }
                            if (id in raw) SelectionContainer { Text(row.toString(2), style = MaterialTheme.typography.bodySmall) }
                            TextButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = ClipData.newPlainText("Evento de diagnóstico", row.toString(2))
                                if (android.os.Build.VERSION.SDK_INT >= 24) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                                clipboard.setPrimaryClip(clip)
                            }) { Text("Copiar evento") }
                        }
                    }
                }
            }
        }
    }
}
