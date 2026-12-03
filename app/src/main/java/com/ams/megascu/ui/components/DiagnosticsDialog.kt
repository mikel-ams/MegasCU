package com.ams.megascu.ui.components

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ams.megascu.utils.Diagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun DiagnosticsDialog(onDismiss: () -> Unit, developer: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(Diagnostics.enabled) }
    var days by rememberSaveable { mutableIntStateOf(90) }
    var summary by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var report by remember { mutableStateOf<List<JSONObject>?>(null) }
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
    LaunchedEffect(Unit) {
        summary = try { Diagnostics.summary(context) } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "No se pudo leer el estado del registro."; null }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (developer && uri != null) runAction("ZIP inválido o demasiado grande.") {
            report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                Diagnostics.read(checkNotNull(context.contentResolver.openInputStream(uri)))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.r133Card,
        titleContentColor = r133ReadableForeground(colors.r133Card, colors.onSurface),
        textContentColor = r133ReadableForeground(colors.r133Card, colors.onSurface),
        title = { Text(if (developer) "Diagnóstico · Desarrollo" else "Diagnóstico y soporte") },
        text = {
            if (report != null) {
                LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (report.isNullOrEmpty()) item { Text("El informe no contiene eventos.") }
                    items(report.orEmpty()) { row ->
                        val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(row.getLong("time")))
                        var expanded by remember(row) { mutableStateOf(false) }
                        Surface(onClick = { expanded = !expanded }, color = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(date + " · " + row.getString("event"))
                                if (expanded) {
                                    Text(row.toString(2), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (developer) {
                    FilledTonalButton(enabled = !busy, onClick = {
                        runAction("No se pudo leer el registro.") { report = Diagnostics.local(context) }
                    }) { Text("Ver registro local") }
                    FilledTonalButton(enabled = !busy, onClick = {
                        picker.launch(arrayOf("application/zip", "application/octet-stream"))
                    }) { Text("Importar ZIP") }
                } else {
                    Text("El registro se guarda en este dispositivo durante un máximo de 90 días o 20 MB.")
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Registrar diagnóstico", Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = {
                            Diagnostics.enable(it)
                            enabled = it
                        })
                    }
                    summary?.let { Text("${it.first} eventos · ${(it.second + 1023) / 1024} KB") }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(7, 30, 90).forEach { period ->
                            FilterChip(selected = days == period, onClick = { days = period }, label = { Text("$period días") })
                        }
                    }
                    TextButton(enabled = !busy && (summary?.first ?: 0) > 0, onClick = { confirm = true }) {
                        Text("Borrar registros")
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                message?.let { Text(it, color = r133ReadableForeground(colors.r133Card, colors.error)) }
            }
        },
        confirmButton = {
            if (!developer) Button(enabled = !busy, onClick = {
                runAction("No se pudo compartir el informe.") {
                    val file = Diagnostics.export(context, days)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("Diagnóstico MegasCU", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Compartir diagnóstico"))
                }
            }) { Text("Compartir diagnóstico") }
        },
        dismissButton = {
            TextButton(onClick = { if (report != null) report = null else onDismiss() }) {
                Text(if (report != null) "Volver" else "Cerrar")
            }
        }
    )
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("¿Borrar el diagnóstico?") },
        text = { Text("Se borrarán los eventos guardados en MegasCU.") },
        confirmButton = { TextButton(onClick = {
            confirm = false
            runAction("No se pudo borrar el registro.") {
                Diagnostics.clear(context)
                summary = Diagnostics.summary(context)
            }
        }) { Text("Borrar registros") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } }
    )
}

@Composable
internal fun DiagnosticEntry(title: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.r133Card,
        contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)
    ) {
        Row(Modifier.padding(16.dp)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("›")
        }
    }
}
