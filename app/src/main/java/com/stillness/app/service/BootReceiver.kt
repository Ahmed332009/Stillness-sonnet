package com.stillness.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.stillness.app.data.Graph
import com.stillness.app.work.MaintenanceWorker

/** Re-arms the notification + daily job after reboot / app update. The Accessibility service itself is restarted by Android. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        Graph.init(context)
        MaintenanceWorker.schedule(context)
        try {
            GuardService.start(context)
        } catch (_: Exception) {
        }
    }
}
