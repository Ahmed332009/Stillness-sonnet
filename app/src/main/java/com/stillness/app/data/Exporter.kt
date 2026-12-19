package com.stillness.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Local-only export: the user picks a destination via the system file picker (SAF). */
object Exporter {
    suspend fun buildJson(): String = withContext(Dispatchers.IO) {
        val db = Graph.db
        val root = JSONObject()
        root.put("app", "Stillness")
        root.put("exportedAt", System.currentTimeMillis())

        val rules = JSONArray()
        db.ruleDao().getAll().forEach { r ->
            rules.put(
                JSONObject()
                    .put("packageName", r.packageName)
                    .put("appLabel", r.appLabel)
                    .put("targetType", r.targetType.name)
                    .put("mode", r.mode.name)
                    .put("enabled", r.enabled)
                    .put("frictionDelaySec", r.frictionDelaySec)
                    .put("accessWindowMin", r.accessWindowMin)
                    .put("scheduleStartMin", r.scheduleStartMin)
                    .put("scheduleEndMin", r.scheduleEndMin)
                    .put("activeDays", r.activeDays)
                    .put("dailyBudgetMin", r.dailyBudgetMin ?: JSONObject.NULL)
            )
        }
        root.put("rules", rules)

        val logs = JSONArray()
        db.logDao().getAll().forEach { l ->
            logs.put(
                JSONObject()
                    .put("timestamp", l.timestamp)
                    .put("packageName", l.packageName)
                    .put("appLabel", l.appLabel)
                    .put("action", l.action.name)
                    .put("detail", l.detail)
            )
        }
        root.put("logs", logs)

        val usage = JSONArray()
        db.usageDao().getAll().forEach { u ->
            usage.put(
                JSONObject()
                    .put("date", u.date)
                    .put("packageName", u.packageName)
                    .put("usedMillis", u.usedMillis)
            )
        }
        root.put("dailyUsage", usage)
        root.toString(2)
    }

    suspend fun writeTo(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val json = buildJson()
        try {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) } != null
        } catch (e: Exception) {
            false
        }
    }
}
