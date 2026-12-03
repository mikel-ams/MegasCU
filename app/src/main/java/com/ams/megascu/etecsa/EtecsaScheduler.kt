package com.ams.megascu.etecsa

import android.content.Context
import android.net.ConnectivityManager
import androidx.work.*
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

internal object EtecsaScheduler {
    private const val TAG = "EtecsaDailyUpdateCheck"
    private const val LAST_DAY = "daily_completed_day"
    private const val SCHEDULED_WORK = "daily_scheduled_work"

    @Synchronized
    fun ensure(context: Context, replace: Boolean = false) {
        if (!EtecsaEngine.enabled()) return
        val now = ZonedDateTime.now()
        val target = nextEtecsaDaily(now, EtecsaEngine.storage.getString(LAST_DAY, null))
        val day = target.toLocalDate().toString()
        val zone = target.zone.id
        val request = OneTimeWorkRequestBuilder<EtecsaUpdateWorker>()
            .setInputData(workDataOf("day" to day, "zone" to zone))
            .setInitialDelay(Duration.between(now, target).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            // CONNECTED can require INTERNET validation on modern Android; domestic-only Cuban
            // access must still be attempted. Worker checks the active network without that requirement.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(TAG).build()
        val workName = "$TAG/$day/$zone"
        val manager = WorkManager.getInstance(context)
        if (replace) {
            EtecsaEngine.storage.getString(SCHEDULED_WORK, null)?.takeIf { it != workName }
                ?.let { manager.cancelUniqueWork(it) }
        }
        manager.enqueueUniqueWork(workName, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
        EtecsaEngine.storage.edit().putString(SCHEDULED_WORK, workName).apply()
    }
    @Synchronized
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        EtecsaEngine.storage.edit().remove(SCHEDULED_WORK).apply()
    }
    fun complete(context: Context, day: String) {
        EtecsaEngine.storage.edit().putString(LAST_DAY, day).apply()
        ensure(context)
    }
    fun completedDay() = EtecsaEngine.storage.getString(LAST_DAY, null)
}
class EtecsaUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!EtecsaEngine.enabled()) return Result.success()
        val now = ZonedDateTime.now()
        val day = inputData.getString("day") ?: return Result.failure()
        if (day != now.toLocalDate().toString() || inputData.getString("zone") != now.zone.id) {
            EtecsaScheduler.ensure(applicationContext)
            return Result.success()
        }
        if (EtecsaScheduler.completedDay() == day) { EtecsaScheduler.ensure(applicationContext); return Result.success() }
        // A clock rollback might deliver work early. Recalculate its delay from local time.
        if (now.hour < 19) {
            EtecsaScheduler.ensure(applicationContext, replace = true)
            return Result.success()
        }
        val connected = applicationContext.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
        val ok = if (connected) EtecsaEngine.refresh() else false
        if (!EtecsaEngine.enabled()) return Result.success()
        val after = ZonedDateTime.now()
        if (after.toLocalDate().toString() != day || after.zone != now.zone || after.hour < 19) {
            EtecsaScheduler.ensure(applicationContext, replace = true)
            return Result.success()
        }
        if (!ok && runAttemptCount < 2) return Result.retry()
        EtecsaScheduler.complete(applicationContext, day)
        return Result.success()
    }
}
