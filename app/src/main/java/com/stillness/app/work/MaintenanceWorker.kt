package com.stillness.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.stillness.app.data.Graph
import com.stillness.app.util.TimeUtil
import java.util.concurrent.TimeUnit

/**
 * Daily job (first run just after midnight):
 *  - resets budgets (usage rows are keyed by date, so we delete everything before today)
 *  - clears expired friction grants
 *  - prunes block logs older than [LOG_RETENTION_DAYS]
 */
class MaintenanceWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        Graph.init(applicationContext)
        val db = Graph.db
        db.usageDao().deleteBefore(TimeUtil.todayKey())
        db.logDao().deleteOlderThan(System.currentTimeMillis() - LOG_RETENTION_DAYS * 24L * 3_600_000L)
        Graph.prefs.clearGrants()
        return Result.success()
    }

    companion object {
        const val NAME = "stillness_daily_maintenance"
        const val LOG_RETENTION_DAYS = 30

        fun schedule(ctx: Context) {
            val now = System.currentTimeMillis()
            val initialDelay = TimeUtil.nextMidnight(now) + 60_000L - now
            val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
