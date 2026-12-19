package com.stillness.app.util

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.stillness.app.service.StillnessAccessibilityService

data class PermissionStatus(
    val accessibility: Boolean,
    val overlay: Boolean,
    val usage: Boolean,
    val battery: Boolean,
    val notifications: Boolean,
) {
    /** Blocking needs these two. */
    val coreOk: Boolean get() = accessibility && overlay
    val allGranted: Boolean get() = accessibility && overlay && usage && battery && notifications
}

object Permissions {

    fun status(ctx: Context) = PermissionStatus(
        accessibility = isAccessibilityEnabled(ctx),
        overlay = Settings.canDrawOverlays(ctx),
        usage = hasUsageAccess(ctx),
        battery = isIgnoringBatteryOptimizations(ctx),
        notifications = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
    )

    /** Reads the system setting, so it is correct even if our service object is not alive. */
    fun isAccessibilityEnabled(ctx: Context): Boolean {
        val me = ComponentName(ctx, StillnessAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isIgnoringBatteryOptimizations(ctx: Context): Boolean {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(ctx.packageName)
    }

    // ---- Intents ---------------------------------------------------------------------------

    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun overlayIntent(ctx: Context) = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")
    )

    fun usageIntent() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun batteryIntent(ctx: Context) = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")
    )

    fun notificationSettingsIntent(ctx: Context) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)

    /** App-info page; on Android 13+ sideloaded apps need "Allow restricted settings" from here. */
    fun appDetailsIntent(ctx: Context) = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")
    )

    fun launch(ctx: Context, intent: Intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                ctx.startActivity(appDetailsIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }
}
