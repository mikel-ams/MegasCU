package com.ams.megascu.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.ams.megascu.BuildConfig
import com.ams.megascu.R
import com.ams.megascu.data.db.PlanStatusEntity
import kotlinx.coroutines.delay

internal object WidgetPreviews {
    private val pickerSample = PlanStatusEntity(
        balanceCup = 250.0, dataMb = 8704, bonusDataMb = 300, minutesStr = "35:00",
        smsCount = 42, dataDays = 5, minutesDays = 5, smsDays = 5,
        nextRechargeDateStr = "15-12-26", nextRechargeDays = 17, lastUpdatedTimestamp = 0L
    )
    private val configurationSample = pickerSample.copy(
        balanceCup = 1030.64, dataMb = 14879, minutesStr = "17:39", smsCount = 89,
        dataDays = 25, minutesDays = 26, smsDays = 26, nextRechargeDays = 21
    )
    private val chartPoints = listOf(0.83f, 1.37f, 1.02f, 1.58f, 0.91f, 1.64f, 1.15f)
    private val attempts = mutableMapOf<ComponentName, Pair<String, Long>>()

    fun standard(context: Context, width: Int, height: Int): RemoteViews =
        render(context, R.layout.widget_megas_4x2, pickerSample, "megas", width, height)

    fun compact(context: Context, type: String, width: Int, height: Int): RemoteViews =
        render(context, R.layout.widget_megas_2x1, configurationSample, type, width, height)

    private fun render(
        context: Context, layout: Int, sample: PlanStatusEntity, type: String,
        width: Int, height: Int
    ): RemoteViews {
        val (views, _) = MegasWidgetProvider.renderContent(context, layout, sample, type, width)
        return WidgetTextRenderer.renderSize(context, views, width, height)
    }

    @RequiresApi(35)
    fun publish(context: Context, nativeNight: Boolean, dynamic: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val cache = context.getSharedPreferences("widget_picker_preview", Context.MODE_PRIVATE)
        val configuration = context.resources.configuration
        val key = "${BuildConfig.VERSION_CODE}:r8-1:$nativeNight:$dynamic:${configuration.densityDpi}:${configuration.fontScale}:" +
            if (dynamic) context.getColor(android.R.color.system_accent1_200) else 0
        val providers = listOf(
            MegasWidgetProvider::class.java to {
                render(context, R.layout.widget_megas_4x2, pickerSample, "megas", 348, 180)
            },
            MegasWidget2x1Provider::class.java to {
                render(context, R.layout.widget_megas_2x1, pickerSample, "megas", 160, 84)
            },
            MegasChartWidgetProvider::class.java to {
                RemoteViews(context.packageName, if (dynamic) R.layout.widget_megas_chart_3x2 else R.layout.widget_megas_chart_3x2_fixed)
                    .apply {
                        val density = context.resources.displayMetrics.density
                        setImageViewBitmap(R.id.widget_chart_image, MegasChartWidgetProvider.renderChart(
                            context, (280 * density).toInt().coerceAtLeast(600),
                            (170 * density).toInt().coerceAtLeast(360), chartPoints,
                            listOf("L", "M", "X", "J", "V", "S", "D"),
                            chartPoints.sum().toDouble(), nativeNight, false
                        ))
                    }
            }
        )
        for ((provider, create) in providers) {
            val component = ComponentName(context, provider)
            if (cache.getString(component.className, null) == key) continue
            val now = android.os.SystemClock.elapsedRealtime()
            val previous = attempts[component]
            if (previous != null && previous.first == key && now - previous.second < 60_000L) continue
            attempts[component] = key to now
            try {
                if (manager.setWidgetPreview(component, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, create())) {
                    cache.edit().putString(component.className, key).apply()
                }
            } catch (error: RuntimeException) {
                Log.w("WidgetPreviews", "Could not publish preview for ${component.shortClassName}", error)
            }
        }
    }
}

@Composable
internal fun PublishWidgetPickerPreviews() {
    if (Build.VERSION.SDK_INT < 35) return
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val night = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE) }
    var dynamic by remember(prefs) { mutableStateOf(prefs.getBoolean("pref_use_dynamic_colors", false)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
            if (key == null || key == "pref_use_dynamic_colors") dynamic = source.getBoolean("pref_use_dynamic_colors", false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val accent = if (dynamic) colorResource(android.R.color.system_accent1_200) else Color.Unspecified
    LaunchedEffect(night, dynamic, configuration.densityDpi, configuration.fontScale, accent) {
        delay(300)
        WidgetPreviews.publish(context, night, dynamic)
    }
}
