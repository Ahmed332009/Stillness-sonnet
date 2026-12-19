package com.stillness.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RuleEntity::class, BlockLogEntity::class, DailyUsageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class StillnessDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao
    abstract fun logDao(): LogDao
    abstract fun usageDao(): UsageDao

    companion object {
        fun build(context: Context): StillnessDatabase =
            Room.databaseBuilder(context, StillnessDatabase::class.java, "stillness.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
