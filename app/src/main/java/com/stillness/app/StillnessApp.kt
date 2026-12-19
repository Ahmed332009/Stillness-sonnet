package com.stillness.app

import android.app.Application
import com.stillness.app.data.Graph
import com.stillness.app.work.MaintenanceWorker

class StillnessApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        MaintenanceWorker.schedule(this)
    }
}
