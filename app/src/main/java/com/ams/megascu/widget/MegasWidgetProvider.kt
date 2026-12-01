package com.ams.megascu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.ams.megascu.MainActivity
import com.ams.megascu.MegasApplication
import com.ams.megascu.R
import com.ams.megascu.data.db.MegasDatabase
import com.ams.megascu.data.db.PlanStatusEntity
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

open class MegasWidgetProvider(
    private val layoutResId: Int = R.layout.widget_megas_4x2
) : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_WIDGET_REFRESH) return

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        com.ams.megascu.service.WidgetRefreshWorker.enqueue(context, appWidgetId)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? MegasApplication ?: return
        val pendingResult = goAsync()
        app.appScope.launch(Dispatchers.IO) {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateAppWidgetInternal(context, appWidgetManager, appWidgetId, layoutResId)
                }
            } catch (e: Exception) {
                android.util.Log.e("MegasWidgetProvider", "Widget onUpdate failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val app = context.applicationContext as? MegasApplication ?: return
        val pendingResult = goAsync()
        app.appScope.launch(Dispatchers.IO) {
            try {
                updateAppWidgetInternal(context, appWidgetManager, appWidgetId, layoutResId)
            } catch (e: Exception) {
                android.util.Log.e("MegasWidgetProvider", "Widget options update failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_REFRESH = "com.ams.megascu.ACTION_WIDGET_REFRESH"

        data class WidgetParamData(
            val label: String,
            val value: String,
            val badgeText: String?,
            val showBadge: Boolean,
            val daysText: String? = null
        )

        fun getParamData(type: String, plan: PlanStatusEntity?, isWide: Boolean = false): WidgetParamData {
            val shortTitle = when (type) {
                "saldo" -> "Saldo"
                "llamadas" -> "Minutos"
                "mensajes" -> "SMS"
                else -> "Datos"
            }
            val longTitle = when (type) {
                "saldo" -> "Saldo Principal"
                "llamadas" -> "Llamadas (Voz)"
                "mensajes" -> "Mensajes (SMS)"
                else -> "Datos Disponibles"
            }
            val label = if (isWide) longTitle else shortTitle

            if (plan == null) {
                return WidgetParamData(
                    label = label,
                    value = "—",
                    badgeText = null,
                    showBadge = false,
                    daysText = null
                )
            }
            return when (type) {
                "saldo" -> {
                    val daysText = if (plan.nextRechargeDays > 0) {
                        if (isWide) "Recarga en ${plan.nextRechargeDays} días" else "${plan.nextRechargeDays}d"
                    } else if (!plan.nextRechargeDateStr.isNullOrBlank()) {
                        if (isWide) "Recarga el ${plan.nextRechargeDateStr}" else plan.nextRechargeDateStr
                    } else null

                    WidgetParamData(
                        label = label,
                        value = String.format(Locale.US, "%.2f CUP", plan.balanceCup),
                        badgeText = null,
                        showBadge = false,
                        daysText = daysText
                    )
                }
                "llamadas" -> {
                    val daysText = if (plan.minutesDays > 0) {
                        if (isWide) "Vence en ${plan.minutesDays} días" else "${plan.minutesDays}d"
                    } else null

                    WidgetParamData(
                        label = label,
                        value = plan.minutesStr.ifEmpty { "0 Min" },
                        badgeText = null,
                        showBadge = false,
                        daysText = daysText
                    )
                }
                "mensajes" -> {
                    val daysText = if (plan.smsDays > 0) {
                        if (isWide) "Vence en ${plan.smsDays} días" else "${plan.smsDays}d"
                    } else null

                    WidgetParamData(
                        label = label,
                        value = "${plan.smsCount} SMS",
                        badgeText = null,
                        showBadge = false,
                        daysText = daysText
                    )
                }
                else -> { // "megas"
                    val totalDataMb = plan.dataMb + plan.dataLteMb
                    val formattedData = if (totalDataMb >= 1024L) {
                        String.format(Locale.US, "%.2f GB", totalDataMb / 1024f)
                    } else {
                        String.format(Locale.US, "%d MB", totalDataMb)
                    }
                    val daysText = if (plan.dataDays > 0) {
                        if (isWide) "Vence en ${plan.dataDays} días" else "${plan.dataDays}d"
                    } else null

                    WidgetParamData(
                        label = label,
                        value = formattedData,
                        badgeText = null,
                        showBadge = false,
                        daysText = daysText
                    )
                }
            }
        }

        private fun saveCachedPlan(context: Context, plan: PlanStatusEntity, simSlot: Int = 1) {
            val prefs = context.getSharedPreferences("megas_widget_plan_cache", Context.MODE_PRIVATE)
            val prefix = if (simSlot > 1) "sim_${simSlot}_" else ""
            prefs.edit()
                .putInt("${prefix}subscriptionId", plan.subscriptionId ?: -1)
                .putLong("${prefix}dataMb", plan.dataMb)
                .putLong("${prefix}dataLteMb", plan.dataLteMb)
                .putLong("${prefix}bonusDataMb", plan.bonusDataMb)
                .putFloat("${prefix}balanceCup", plan.balanceCup.toFloat())
                .putInt("${prefix}smsCount", plan.smsCount)
                .putString("${prefix}minutesStr", plan.minutesStr)
                .putInt("${prefix}dataDays", plan.dataDays)
                .putInt("${prefix}smsDays", plan.smsDays)
                .putInt("${prefix}minutesDays", plan.minutesDays)
                .putString("${prefix}nextRechargeDateStr", plan.nextRechargeDateStr)
                .putInt("${prefix}nextRechargeDays", plan.nextRechargeDays)
                .putLong("${prefix}dataExpirationTimestamp", plan.dataExpirationTimestamp)
                .putLong("${prefix}lastUpdatedTimestamp", plan.lastUpdatedTimestamp)
                .apply()
        }

        private fun getCachedPlan(context: Context, simSlot: Int = 1): PlanStatusEntity? {
            val prefs = context.getSharedPreferences("megas_widget_plan_cache", Context.MODE_PRIVATE)
            val prefix = if (simSlot > 1) "sim_${simSlot}_" else ""
            val currentSubId = com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot)
            if (!prefs.contains("${prefix}subscriptionId") || !WidgetRestorePolicy.canUseSnapshot(
                    currentSubId, prefs.getInt("${prefix}subscriptionId", -1), prefs.getLong("${prefix}lastUpdatedTimestamp", 0L)
                )) return null
            return PlanStatusEntity(
                id = simSlot,
                subscriptionId = currentSubId,
                balanceCup = prefs.getFloat("${prefix}balanceCup", 0f).toDouble(),
                dataMb = prefs.getLong("${prefix}dataMb", 0L),
                dataLteMb = prefs.getLong("${prefix}dataLteMb", 0L),
                bonusDataMb = prefs.getLong("${prefix}bonusDataMb", 0L),
                minutesStr = prefs.getString("${prefix}minutesStr", "") ?: "",
                smsCount = prefs.getInt("${prefix}smsCount", 0),
                dataDays = prefs.getInt("${prefix}dataDays", 0),
                minutesDays = prefs.getInt("${prefix}minutesDays", 0),
                smsDays = prefs.getInt("${prefix}smsDays", 0),
                dataExpirationTimestamp = prefs.getLong("${prefix}dataExpirationTimestamp", 0L),
                nextRechargeDateStr = prefs.getString("${prefix}nextRechargeDateStr", "") ?: "",
                nextRechargeDays = prefs.getInt("${prefix}nextRechargeDays", 0),
                lastUpdatedTimestamp = prefs.getLong("${prefix}lastUpdatedTimestamp", 0L)
            )
        }

        internal fun renderContent(
            context: Context,
            layoutResId: Int,
            plan: PlanStatusEntity?,
            type: String,
            minWidthDp: Int
        ): Pair<RemoteViews, Int> {
            val fixedColors = !context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)
                .getBoolean("pref_use_dynamic_colors", false)
            val themedLayout = if (fixedColors) {
                if (layoutResId == R.layout.widget_megas_2x1) R.layout.widget_megas_2x1_fixed else R.layout.widget_megas_4x2_fixed
            } else layoutResId
            val views = RemoteViews(context.packageName, themedLayout)

            if (layoutResId == R.layout.widget_megas_2x1) {
                val isWide = minWidthDp >= 180

                val paramData = getParamData(type, plan, isWide)
                views.setTextViewText(R.id.widget_label, paramData.label)
                views.setTextViewText(R.id.widget_value, paramData.value)

                // Adjust days remaining badge position based on widget size
                val isNarrowWidget = minWidthDp < 240

                if (!paramData.daysText.isNullOrBlank()) {
                    if (isNarrowWidget) {
                        // 1x2 and 1x3: Badge in the top row, in front of the refresh button
                        views.setViewVisibility(R.id.widget_badge, android.view.View.VISIBLE)
                        views.setTextViewText(R.id.widget_badge, paramData.daysText)
                        views.setViewVisibility(R.id.widget_days, android.view.View.GONE)
                    } else {
                        // 1x4 and 1x5: Keep current layout (Badge next to value in bottom row)
                        views.setViewVisibility(R.id.widget_badge, android.view.View.GONE)
                        views.setViewVisibility(R.id.widget_days, android.view.View.VISIBLE)
                        views.setTextViewText(R.id.widget_days, paramData.daysText)
                    }
                } else {
                    views.setViewVisibility(R.id.widget_badge, android.view.View.GONE)
                    views.setViewVisibility(R.id.widget_days, android.view.View.GONE)
                }
            } else {
                // Standard 4x2 layout
                if (plan != null) {
                    val totalDataMb = plan.dataMb + plan.dataLteMb
                    val formattedData = if (totalDataMb >= 1024L) {
                        String.format(Locale.US, "%.2f GB", totalDataMb / 1024f)
                    } else {
                        String.format(Locale.US, "%d MB", totalDataMb)
                    }

                    val bonusMb = plan.bonusDataMb
                    val formattedBonus = if (bonusMb >= 1024L) {
                        String.format(Locale.US, "%.2f GB", bonusMb / 1024f)
                    } else {
                        String.format(Locale.US, "%d MB", bonusMb)
                    }

                    views.setTextSafely(R.id.widget_data_value, formattedData)
                    views.setTextSafely(
                        R.id.widget_balance_cup,
                        String.format(Locale.US, "%.2f CUP", plan.balanceCup)
                    )
                    views.setTextSafely(R.id.widget_bonus_value, formattedBonus)
                    views.setTextSafely(R.id.widget_calls_value, plan.minutesStr.ifEmpty { "0 Min" })
                    views.setTextSafely(R.id.widget_sms_value, "${plan.smsCount} SMS")

                    // Update badges
                    views.setBadgeSafely(R.id.widget_data_days_badge, plan.dataDays)
                    views.setBadgeSafely(R.id.widget_bonus_days_badge, if (plan.bonusDataMb > 0) plan.dataDays else 0)
                    views.setBadgeSafely(R.id.widget_calls_days_badge, plan.minutesDays)
                    views.setBadgeSafely(R.id.widget_sms_days_badge, plan.smsDays)

                    val dateStr = plan.nextRechargeDateStr
                    if (!dateStr.isNullOrBlank()) {
                        views.setVisibilitySafely(R.id.widget_recharge_layout, android.view.View.VISIBLE)
                        views.setTextSafely(R.id.widget_recharge_text, "Puede recargar el $dateStr")
                        views.setBadgeSafely(R.id.widget_recharge_days_badge, plan.nextRechargeDays)
                    } else {
                        views.setVisibilitySafely(R.id.widget_recharge_layout, android.view.View.GONE)
                    }

                    // Backwards compatible fields
                    views.setTextSafely(R.id.widget_sub_details, "LTE: ${plan.dataLteMb} MB")

                    val expText = if (plan.dataDays > 0) {
                        "Vence en ${plan.dataDays} días"
                    } else if (plan.dataExpirationTimestamp > 0) {
                        val diffDays = ((plan.dataExpirationTimestamp - System.currentTimeMillis()) / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(0)
                        "Vence en $diffDays días"
                    } else {
                        "Sin plan activo"
                    }
                    views.setTextSafely(R.id.widget_expiration, expText)

                    val progressPercent = (((totalDataMb + bonusMb) / 5120f) * 100).toInt().coerceIn(5, 100)
                    views.setProgressBarSafely(R.id.widget_progress_bar, 100, progressPercent, false)

                    val updatedTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(plan.lastUpdatedTimestamp))
                    views.setTextSafely(R.id.widget_last_updated, "Act. $updatedTime")
                } else {
                    views.setTextSafely(R.id.widget_data_value, "—")
                    views.setTextSafely(R.id.widget_balance_cup, "—")
                    views.setTextSafely(R.id.widget_bonus_value, "—")
                    views.setTextSafely(R.id.widget_calls_value, "—")
                    views.setTextSafely(R.id.widget_sms_value, "—")

                    views.setVisibilitySafely(R.id.widget_data_days_badge, android.view.View.GONE)
                    views.setVisibilitySafely(R.id.widget_bonus_days_badge, android.view.View.GONE)
                    views.setVisibilitySafely(R.id.widget_calls_days_badge, android.view.View.GONE)
                    views.setVisibilitySafely(R.id.widget_sms_days_badge, android.view.View.GONE)
                    views.setVisibilitySafely(R.id.widget_recharge_layout, android.view.View.GONE)

                    views.setTextSafely(R.id.widget_sub_details, "Presiona para actualizar")
                    views.setTextSafely(R.id.widget_expiration, "--")
                    views.setProgressBarSafely(R.id.widget_progress_bar, 100, 0, false)
                    views.setTextSafely(R.id.widget_last_updated, "Sin datos")
                }
            }
            return views to themedLayout
        }

        private suspend fun updateAppWidgetInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            layoutResId: Int = R.layout.widget_megas_4x2
        ): Boolean {
                try {
                    val widgetPrefs = context.getSharedPreferences("megas_widget_prefs", Context.MODE_PRIVATE)
                    val simSlot = widgetPrefs.getInt("widget_${appWidgetId}_sim_slot", 1).coerceIn(1, 2)
                    val currentSubId = com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, simSlot)
                    val dbPlanRaw = try {
                        MegasDatabase.getDatabase(context).planDao().getPlanStatusDirect(simSlot)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        android.util.Log.w("MegasWidgetProvider", "Database unavailable; trying verified cache", error)
                        null
                    }
                    val dbPlan = if (dbPlanRaw != null && WidgetRestorePolicy.canUseSnapshot(
                        currentSubId, dbPlanRaw.subscriptionId, dbPlanRaw.lastUpdatedTimestamp)) {
                        dbPlanRaw
                    } else null

                    val plan = if (dbPlan != null) {
                        saveCachedPlan(context, dbPlan, simSlot)
                        dbPlan
                    } else {
                        if (currentSubId != null) getCachedPlan(context, simSlot) else null
                    }

                    val compact = layoutResId == R.layout.widget_megas_2x1
                    val type = if (compact) widgetPrefs.getString("widget_${appWidgetId}_type", "megas") ?: "megas" else "megas"
                    val minWidthDp = if (compact) {
                        appWidgetManager.getAppWidgetOptions(appWidgetId)
                            .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110)
                    } else 0
                    val (views, themedLayout) = renderContent(context, layoutResId, plan, type, minWidthDp)

                    // Refresh button logic (only in layouts with the refresh button)
                    val refreshIntent = Intent(context, MegasWidgetProvider::class.java).apply {
                        action = ACTION_WIDGET_REFRESH
                        data = android.net.Uri.parse("megascu://widget/$appWidgetId/refresh")
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    }
                    val refreshPendingIntent = PendingIntent.getBroadcast(
                        context,
                        appWidgetId,
                        refreshIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPendingIntent)

                    // Click on card opens MainActivity
                    val mainIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("selected_sim_slot", simSlot)
                    }
                    val mainPendingIntent = PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        mainIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, mainPendingIntent)

                    appWidgetManager.updateAppWidget(appWidgetId, WidgetTextRenderer.render(context, appWidgetManager, appWidgetId, views, themedLayout))
                    // A missing snapshot is a valid rendered empty state; the RemoteViews update succeeded.
                    return true
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    android.util.Log.e("MegasCU", "Unhandled exception", e)
                    return false
                }

        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            layoutResId: Int = R.layout.widget_megas_4x2
        ) {
            val app = context.applicationContext as? MegasApplication ?: return
            app.appScope.launch(Dispatchers.IO) {
                updateAppWidgetInternal(context, appWidgetManager, appWidgetId, layoutResId)
            }
        }

        internal suspend fun updateAllWidgetsSuspend(context: Context): Boolean {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            var restored = true

            val standardComp = ComponentName(context, MegasWidgetProvider::class.java)
            for (id in appWidgetManager.getAppWidgetIds(standardComp)) {
                if (!updateAppWidgetInternal(context, appWidgetManager, id, R.layout.widget_megas_4x2)) restored = false
            }

            val widget2x1Comp = ComponentName(context, MegasWidget2x1Provider::class.java)
            for (id in appWidgetManager.getAppWidgetIds(widget2x1Comp)) {
                if (!updateAppWidgetInternal(context, appWidgetManager, id, R.layout.widget_megas_2x1)) restored = false
            }

            val chartComp = ComponentName(context, MegasChartWidgetProvider::class.java)
            for (id in appWidgetManager.getAppWidgetIds(chartComp)) {
                if (!MegasChartWidgetProvider.updateAppWidgetInternal(context, appWidgetManager, id)) restored = false
            }
            return restored
        }

        fun updateAllWidgets(context: Context) {
            val app = context.applicationContext as? MegasApplication ?: return
            app.appScope.launch(Dispatchers.IO) {
                try {
                    updateAllWidgetsSuspend(context)
                } catch (e: Exception) {
                    android.util.Log.e("MegasWidgetProvider", "Failed to update all widgets", e)
                }
            }
        }
    }
}

class MegasWidget2x1Provider : MegasWidgetProvider(R.layout.widget_megas_2x1)

// Funciones de extensión defensivas y seguras para RemoteViews
private fun RemoteViews.setTextSafely(viewId: Int, text: CharSequence?) {
    try {
        setTextViewText(viewId, text)
    } catch (e: Exception) { android.util.Log.w("MegasWidgetProvider", "RemoteViews operation ignored", e) }
}

private fun RemoteViews.setVisibilitySafely(viewId: Int, visibility: Int) {
    try {
        setViewVisibility(viewId, visibility)
    } catch (e: Exception) { android.util.Log.w("MegasWidgetProvider", "RemoteViews operation ignored", e) }
}

private fun RemoteViews.setProgressBarSafely(viewId: Int, max: Int, progress: Int, indeterminate: Boolean) {
    try {
        setProgressBar(viewId, max, progress, indeterminate)
    } catch (e: Exception) { android.util.Log.w("MegasWidgetProvider", "RemoteViews operation ignored", e) }
}

private fun RemoteViews.setBadgeSafely(viewId: Int, days: Int) {
    try {
        if (days > 0) {
            setViewVisibility(viewId, android.view.View.VISIBLE)
            setTextViewText(viewId, "${days}d")
        } else {
            setViewVisibility(viewId, android.view.View.GONE)
        }
    } catch (e: Exception) { android.util.Log.w("MegasWidgetProvider", "RemoteViews operation ignored", e) }
}
