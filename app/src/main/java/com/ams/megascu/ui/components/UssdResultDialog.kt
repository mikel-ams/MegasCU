package com.ams.megascu.ui.components

import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ams.megascu.ui.viewmodel.UssdUiState

private val ResultCookieShape = GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) / 2f
    repeat(144) { index ->
        val angle = index * 2.0 * Math.PI / 144.0
        val r = radius * (0.91 + 0.09 * kotlin.math.cos(8.0 * angle))
        val x = size.width / 2f + (r * kotlin.math.cos(angle)).toFloat()
        val y = size.height / 2f + (r * kotlin.math.sin(angle)).toFloat()
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
internal fun ExpressiveStatusIcon(icon: ImageVector, error: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(64.dp), shape = ResultCookieShape,
        color = if (error) colors.errorContainer else colors.primaryContainer,
        contentColor = if (error) colors.onErrorContainer else colors.onPrimaryContainer
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(30.dp))
        }
    }
}

/** Shared result presentation. MainActivity deliberately keeps executing USSD inline. */
@Composable
fun UssdResultDialog(state: UssdUiState, onDismiss: () -> Unit, onBuyPlan: () -> Unit) {
    if (state is UssdUiState.Idle) return
    val success = state as? UssdUiState.Success
    val error = state as? UssdUiState.Error
    val executing = state as? UssdUiState.Executing
    val response = success?.message?.ifBlank { success.rawResponse }.orEmpty()
    val canOpenPlans = success != null &&
        (success.code == "*222*732#" || success.title?.contains("Historial", ignoreCase = true) == true) &&
        (response.contains("puede recargar", ignoreCase = true) ||
            response.contains("monto de recarga", ignoreCase = true))
    val code = success?.code ?: error?.code ?: executing?.code.orEmpty()
    val title = success?.title ?: error?.title ?: executing?.title
    var showRaw by remember(state) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(error) {
        if (error != null) com.ams.megascu.utils.Diagnostics.record(com.ams.megascu.utils.Diagnostics.Event.IN_APP_ALERT)
    }
    R21AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.expressiveModalEntrance().testTag("ussd_result_dialog"),
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            OperationFeedbackIcon(
                phase = when {
                    executing != null -> QueryFeedbackPhase.Running
                    error != null -> QueryFeedbackPhase.Failure
                    else -> QueryFeedbackPhase.Success
                },
                idleIcon = Icons.Rounded.CheckCircle,
                size = 64.dp,
                glyphSize = 30.dp,
                idleRadius = 32.dp,
                idleContainer = MaterialTheme.colorScheme.primaryContainer,
                idleForeground = MaterialTheme.colorScheme.onPrimaryContainer
            )
        },
        title = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.semantics {
                    liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                }
            ) {
                Text(when {
                    executing != null -> "Consultando tus recursos"
                    error != null -> "No se pudo completar"
                    else -> "Consulta completada"
                }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(title?.takeIf { it.isNotBlank() }, code.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(),
                    color = if (error != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (error != null) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface) {
                    Text(when {
                        error != null -> error.errorMessage
                        executing != null -> "Esperando la respuesta de la red móvil."
                        else -> response
                    }, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
                if (success != null && success.rawResponse.isNotBlank() && success.rawResponse != response) {
                    ExpressiveTextButton(onClick = { showRaw = !showRaw }) {
                        Text(if (showRaw) "Ocultar respuesta original" else "Ver respuesta original de Cubacel")
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = showRaw,
                        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ExpressiveMotion.Fade)) +
                            androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(ExpressiveMotion.Expand)),
                        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ExpressiveMotion.Fade)) +
                            androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(ExpressiveMotion.Expand))) {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface) {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(success.rawResponse, Modifier.fillMaxWidth().padding(12.dp),
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (executing == null) ExpressiveButton(onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (error == null) "Aceptar" else "Entendido", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = if (canOpenPlans) {
            {
                ExpressiveFilledTonalButton(onClick = onBuyPlan, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.ShoppingCart, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ir a Compras")
                }
            }
        } else null
    )
}
