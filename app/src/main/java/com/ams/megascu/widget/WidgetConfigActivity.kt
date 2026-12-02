package com.ams.megascu.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ams.megascu.ui.theme.MegasTheme
import com.ams.megascu.ui.components.ExpressiveButton
import com.ams.megascu.ui.components.ExpressiveOutlinedButton
import com.ams.megascu.R

private val widgetMetrics = setOf("megas", "saldo", "llamadas", "mensajes")

abstract class BaseWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0.30f)
        val appearance = getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !appearance.getBoolean("pref_disable_blur_effects", false)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = (24 * resources.displayMetrics.density).toInt()
            }
        }

        val extras = intent.extras
        if (extras != null) {
            appWidgetId = extras.getInt(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        }

        val manager = AppWidgetManager.getInstance(this)
        fun validId(): Boolean = appWidgetId > 0 &&
            manager.getAppWidgetInfo(appWidgetId)?.provider?.className == MegasWidget2x1Provider::class.java.name

        if (!validId()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_CANCELED, resultValue)

        val widgetPrefs = getSharedPreferences("megas_widget_prefs", Context.MODE_PRIVATE)
        val key = "widget_${appWidgetId}"
        val initialMetric = sequenceOf(widgetPrefs.getString("${key}_type", null), widgetPrefs.getString("${key}_param1", null))
            .filterNotNull().firstOrNull { it in widgetMetrics } ?: "megas"
        var saving = false

        setContent {
            val mode = appearance.getString("theme_mode", "LIGHT")
            MegasTheme(
                darkTheme = when (mode) {
                    "DARK", "AMOLED" -> true
                    "LIGHT" -> false
                    else -> isSystemInDarkTheme()
                },
                isAmoled = mode == "AMOLED" || appearance.getBoolean("pref_use_amoled", false),
                useMonospace = appearance.getBoolean("pref_use_monospace", true),
                useDynamicColors = appearance.getBoolean("pref_use_dynamic_colors", false),
                paletteStyle = appearance.getString("pref_palette_style", "Tonal Spot") ?: "Tonal Spot"
            ) {
                WidgetConfigScreen(
                    initialMetric = initialMetric,
                    onSave = save@{ metric ->
                        if (saving || metric !in widgetMetrics) return@save
                        if (!validId()) {
                            finish()
                            return@save
                        }
                        saving = true
                        savePreferences(metric)
                        MegasWidgetProvider.updateAppWidget(applicationContext, manager, appWidgetId, R.layout.widget_megas_2x1)
                        setResult(Activity.RESULT_OK, resultValue)
                        finish()
                    },
                    onCancel = { finish() }
                )
            }
        }
    }

    private fun savePreferences(param1: String) {
        val prefs = getSharedPreferences("megas_widget_prefs", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("widget_${appWidgetId}_param1", param1)
            putString("widget_${appWidgetId}_type", param1)
            apply()
        }
    }
}

class WidgetConfigActivity : BaseWidgetConfigActivity()

class Widget2x1ConfigActivity : BaseWidgetConfigActivity()

@Composable
fun WidgetConfigScreen(
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
    initialMetric: String = "megas"
) {
    var selectedParam by rememberSaveable { mutableStateOf(initialMetric) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = (maxHeight - 32.dp).coerceAtLeast(0.dp)),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column {
                        Text("Configurar widget", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                        Text("MegasCU · 2×1", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(
                    "Elige la información que quieres tener siempre a mano.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Vista previa · 2×1", style = MaterialTheme.typography.labelLarge)
                        WidgetLivePreviewCard(selectedParam)
                        Text("Así se mostrará la métrica seleccionada.", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text("Información del widget", style = MaterialTheme.typography.labelLarge)
                ExpressiveOptionGrid(selectedId = selectedParam, onSelected = { selectedParam = it })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExpressiveOutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }
                    ExpressiveButton(
                        onClick = { onSave(selectedParam) },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Guardar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetLivePreviewCard(selectedParam: String) {
    val context = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = maxWidth.coerceAtMost(172.dp)
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val height = (52.dp * fontScale + 32.dp).coerceAtLeast(84.dp)
        val preview = remember(context, selectedParam, width, height) {
            runCatching { WidgetPreviews.compact(context, selectedParam, width.value.toInt().coerceAtLeast(1), height.value.toInt()) }
                .getOrElse { return@remember null }
        }
        if (preview != null) {
            key(preview) {
                AndroidView(
                    modifier = Modifier.size(width, height),
                    factory = { host ->
                        android.widget.FrameLayout(host).apply {
                            addView(preview.apply(host, this))
                        }
                    }
                )
            }
        } else {
            Text("Vista previa no disponible", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ExpressiveOptionGrid(
    selectedId: String,
    onSelected: (String) -> Unit
) {
    val options = listOf(
        WidgetOption("megas", "Datos", Icons.Rounded.DataUsage, "Datos móviles disponibles"),
        WidgetOption("saldo", "Saldo", Icons.Rounded.MonetizationOn, "Saldo de tu cuenta"),
        WidgetOption("llamadas", "Minutos", Icons.Rounded.PhoneInTalk, "Tiempo de llamadas"),
        WidgetOption("mensajes", "SMS", Icons.AutoMirrored.Rounded.Chat, "Mensajes disponibles")
    )

    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { option ->
                    ExpressiveOptionCard(option, selectedId == option.id, { onSelected(option.id) }, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveOptionCard(
    option: WidgetOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 8.dp else if (isSelected) 24.dp else 18.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "cardCorner"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        label = "cardBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        label = "cardFg"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .selectable(
                selected = isSelected, role = Role.RadioButton, interactionSource = interactionSource,
                indication = null, onClick = onSelect
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            option.icon, contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (isSelected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(option.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = contentColor)
            Text(option.description, style = MaterialTheme.typography.bodySmall, color = contentColor)
        }
    }
}

data class WidgetOption(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val description: String
)
