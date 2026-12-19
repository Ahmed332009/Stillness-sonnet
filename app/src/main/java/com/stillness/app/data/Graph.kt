package com.stillness.app.data

import android.content.Context

/** Manual "DI": process-wide singletons. No Hilt/Dagger needed. */
object Graph {
    lateinit var db: StillnessDatabase
        private set
    lateinit var prefs: Prefs
        private set

    @Synchronized
    fun init(context: Context) {
        if (::db.isInitialized) return
        val app = context.applicationContext
        db = StillnessDatabase.build(app)
        prefs = Prefs(app)
    }
}
