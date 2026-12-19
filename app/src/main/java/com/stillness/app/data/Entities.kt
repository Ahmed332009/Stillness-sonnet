package com.stillness.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TargetType { WHOLE_APP, SHORTS_ONLY }

enum class BlockMode { HARD, FRICTION }

enum class LogAction {
    HARD_BLOCK,
    SHORTS_BLOCK,
    BUDGET_BLOCK,
    FRICTION_SHOWN,
    FRICTION_GRANTED,
    PAUSE_STARTED,
    PAUSE_ENDED;

    /** Actions that count as a "blocked attempt" on the dashboard. */
    val isBlockAttempt: Boolean
        get() = this == HARD_BLOCK || this == SHORTS_BLOCK || this == BUDGET_BLOCK || this == FRICTION_SHOWN
}

/**
 * One blocking rule per package.
 *
 * Schedule: [scheduleStartMin]/[scheduleEndMin] are minutes after midnight.
 *  - start == end  -> all day
 *  - start > end   -> overnight window (e.g. 22:00 -> 07:00)
 * [activeDays] is a bitmask: bit0 = Monday ... bit6 = Sunday (127 = every day).
 *
 * Budget: when [dailyBudgetMin] is set, the app is ALLOWED until that many minutes
 * were used today (inside the schedule); after that it is hard-blocked until tomorrow.
 */
@Entity(tableName = "rules", indices = [Index(value = ["packageName"], unique = true)])
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val targetType: TargetType = TargetType.WHOLE_APP,
    val mode: BlockMode = BlockMode.HARD,
    val enabled: Boolean = true,
    val frictionDelaySec: Int = 10,
    val accessWindowMin: Int = 5,
    val scheduleStartMin: Int = 0,
    val scheduleEndMin: Int = 0,
    val activeDays: Int = 127,
    val dailyBudgetMin: Int? = null,
)

@Entity(tableName = "block_logs")
data class BlockLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val appLabel: String,
    val action: LogAction,
    val detail: String = "",
)

/** Usage of one app on one calendar day (date = yyyy-MM-dd, local time). */
@Entity(tableName = "daily_usage", primaryKeys = ["date", "packageName"])
data class DailyUsageEntity(
    val date: String,
    val packageName: String,
    val usedMillis: Long,
)
