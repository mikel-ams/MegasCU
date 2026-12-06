package com.ams.megascu.ui.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ams.megascu.widget.MegasWidget2x1Provider
import com.ams.megascu.widget.MegasWidgetProvider
import kotlinx.coroutines.delay
import kotlin.random.Random

object WidgetPromptManager {
    private const val PREFS_NAME = "megascu_widget_prompt_prefs"
    private const val KEY_FIRST_LAUNCH = "first_launch_timestamp"
    private const val KEY_LAST_PROMPT = "last_prompt_timestamp"

    fun isWidgetInstalled(context: Context): Boolean {
        return try {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val widget4x2 = ComponentName(context, MegasWidgetProvider::class.java)
            val widget2x1 = ComponentName(context, MegasWidget2x1Provider::class.java)
            val ids4x2 = appWidgetManager.getAppWidgetIds(widget4x2)
            val ids2x1 = appWidgetManager.getAppWidgetIds(widget2x1)
            ids4x2.isNotEmpty() || ids2x1.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    fun markPromptShown(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_PROMPT, System.currentTimeMillis()).apply()
    }

    fun shouldShowPrompt(context: Context): Boolean {
        if (isWidgetInstalled(context)) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()

        var firstLaunch = prefs.getLong(KEY_FIRST_LAUNCH, 0L)
        if (firstLaunch == 0L) {
            firstLaunch = now
            prefs.edit().putLong(KEY_FIRST_LAUNCH, firstLaunch).apply()
        }

        val lastPrompt = prefs.getLong(KEY_LAST_PROMPT, 0L)
        val timeSinceFirstLaunch = now - firstLaunch
        val threeDaysMs = 3 * 24 * 60 * 60 * 1000L

        if (lastPrompt == 0L) {
            // First time: trigger after first 1-2 minutes of usage
            return timeSinceFirstLaunch >= 60_000L
        }

        // Subsequent times: check if 3+ days passed
        val timeSinceLastPrompt = now - lastPrompt
        return timeSinceLastPrompt >= threeDaysMs
    }
}

@Composable
fun WidgetPromptController(enabled: Boolean = true, onVisibilityChanged: (Boolean) -> Unit = {}) {
    com.ams.megascu.widget.PublishWidgetPickerPreviews()
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        // Wait 45-75 seconds after app open before checking
        val initialDelay = Random.nextLong(45_000L, 75_000L)
        delay(initialDelay)

        if (WidgetPromptManager.shouldShowPrompt(context)) {
            showDialog = true
            onVisibilityChanged(true)
            WidgetPromptManager.markPromptShown(context)
        }
    }

    if (showDialog) {
        WidgetPromptDialog(
            onDismiss = {
                showDialog = false
                onVisibilityChanged(false)
            }
        )
    }
}

@Composable
fun WidgetPromptDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    R21Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(animationSpec = spring(stiffness = 380f)) + scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 340f)),
            exit = fadeOut() + scaleOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .padding(16.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(20.dp)
                            )
                        }

                        ExpressiveIconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Tus recursos, siempre a mano",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        ),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Consulta tu saldo, megas y bono nacional al instante sin abrir la app.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Stylized Preview Card of MegasCU Widget
                    WidgetCardPreview()

                    Spacer(modifier = Modifier.height(18.dp))

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
                        val myProvider = remember { ComponentName(context, MegasWidgetProvider::class.java) }

                        if (appWidgetManager.isRequestPinAppWidgetSupported) {
                            ExpressiveButton(
                                onClick = {
                                    val requested = appWidgetManager.requestPinAppWidget(myProvider, null, null)
                                    android.widget.Toast.makeText(context,
                                        if (requested) "Confirma el widget en el lanzador" else "El lanzador no aceptó la solicitud",
                                        android.widget.Toast.LENGTH_LONG).show()
                                    if (requested) onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Solicitar widget",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    ExpressiveOutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Ahora no")
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetCardPreview() {
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val palette = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = maxWidth.coerceAtMost(348.dp)
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val height = (180.dp * fontScale.coerceAtLeast(1f)).coerceAtMost(320.dp)
        val preview = remember(context, configuration, palette, width, height) {
            runCatching { com.ams.megascu.widget.WidgetPreviews.standard(context,
                width.value.toInt().coerceAtLeast(1), height.value.toInt().coerceAtLeast(1)) }.getOrNull()
        }
        if (preview != null) {
            key(preview) {
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier.size(width, height),
                    factory = { host -> android.widget.FrameLayout(host).apply { addView(preview.apply(host, this)) } }
                )
            }
        } else {
            Text("Vista previa no disponible", style = MaterialTheme.typography.bodySmall)
        }
    }
}
