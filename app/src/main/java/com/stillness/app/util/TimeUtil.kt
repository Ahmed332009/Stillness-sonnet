package com.stillness.app.util

import com.stillness.app.data.BlockMode
import com.stillness.app.data.RuleEntity
import com.stillness.app.data.TargetType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeUtil {
    val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun todayKey(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

    fun startOfDay(now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun nextMidnight(now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = startOfDay(now)
        c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun fmtMinutes(minutesOfDay: Int): String =
        String.format(Locale.US, "%02d:%02d", (minutesOfDay / 60) % 24, minutesOfDay % 60)

    fun fmtDuration(ms: Long): String {
        val totalMin = (ms / 60_000L).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun fmtDateTime(ts: Long): String =
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))

    fun daysText(mask: Int): String =
        if (mask and 127 == 127) "Every day"
        else DAY_LABELS.filterIndexed { i, _ -> (mask and (1 shl i)) != 0 }.joinToString(" ")

    /** Is this rule's schedule (time window + weekday) active right now? */
    fun isScheduledNow(rule: RuleEntity, cal: Calendar = Calendar.getInstance()): Boolean {
        // Calendar: Sunday = 1 ... Saturday = 7  ->  Monday = 0 ... Sunday = 6
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val prevDow = (dow + 6) % 7
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = rule.scheduleStartMin
        val end = rule.scheduleEndMin
        fun dayOn(d: Int) = (rule.activeDays and (1 shl d)) != 0
        return when {
            start == end -> dayOn(dow)
            start < end -> dayOn(dow) && nowMin in start until end
            else -> if (nowMin >= start) dayOn(dow) else (nowMin < end && dayOn(prevDow))
        }
    }

    fun scheduleText(rule: RuleEntity): String {
        val time = if (rule.scheduleStartMin == rule.scheduleEndMin) "All day"
        else "${fmtMinutes(rule.scheduleStartMin)}–${fmtMinutes(rule.scheduleEndMin)}"
        return "$time · ${daysText(rule.activeDays)}"
    }

    fun ruleSummary(rule: RuleEntity): String {
        val target = if (rule.targetType == TargetType.WHOLE_APP) "Whole app" else "Short-form feed (experimental)"
        val mode = when {
            rule.dailyBudgetMin != null -> "${rule.dailyBudgetMin} min/day budget"
            rule.mode == BlockMode.HARD -> "Hard block"
            else -> "Friction ${rule.frictionDelaySec}s → ${rule.accessWindowMin} min"
        }
        return "$target · $mode\n${scheduleText(rule)}"
    }
}
