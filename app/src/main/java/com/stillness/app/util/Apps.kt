package com.stillness.app.util

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.stillness.app.data.TargetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(val packageName: String, val label: String)

data class Preset(val label: String, val packageName: String, val target: TargetType, val note: String)

object Presets {
    val all = listOf(
        Preset("YouTube", "com.google.android.youtube", TargetType.SHORTS_ONLY, "Shorts feed only (experimental)"),
        Preset("Instagram", "com.instagram.android", TargetType.SHORTS_ONLY, "Reels feed only (experimental)"),
        Preset("Facebook", "com.facebook.katana", TargetType.SHORTS_ONLY, "Reels feed only (experimental)"),
        Preset("TikTok", "com.zhiliaoapp.musically", TargetType.WHOLE_APP, "Whole app (reliable)"),
    )
}

object InstalledApps {
    /** Launchable apps only, sorted by label. Uses PackageManager.getInstalledApplications. */
    @Suppress("DEPRECATION")
    suspend fun load(ctx: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != ctx.packageName && pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { AppInfo(it.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    @Suppress("DEPRECATION")
    fun labelFor(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
    } catch (e: Exception) {
        pkg
    }

    fun isInstalled(ctx: Context, pkg: String): Boolean =
        ctx.packageManager.getLaunchIntentForPackage(pkg) != null
}

/** Reads system usage stats (needs the PACKAGE_USAGE_STATS special access). */
object UsageStatsRepo {
    suspend fun topToday(ctx: Context, limit: Int): List<Pair<String, Long>> = withContext(Dispatchers.IO) {
        try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            usm.queryAndAggregateUsageStats(TimeUtil.startOfDay(now), now)
                .values
                .filter { it.totalTimeInForeground >= 60_000L && it.packageName != ctx.packageName }
                .filter { ctx.packageManager.getLaunchIntentForPackage(it.packageName) != null }
                .sortedByDescending { it.totalTimeInForeground }
                .take(limit)
                .map { it.packageName to it.totalTimeInForeground }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
