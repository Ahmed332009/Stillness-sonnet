package com.stillness.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Tiny SharedPreferences wrapper: onboarding flag, global pause, friction access grants. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("stillness_prefs", Context.MODE_PRIVATE)

    private val _pausedUntil = MutableStateFlow(sp.getLong(KEY_PAUSED_UNTIL, 0L))
    val pausedUntil: StateFlow<Long> = _pausedUntil

    var onboarded: Boolean
        get() = sp.getBoolean(KEY_ONBOARDED, false)
        set(value) {
            sp.edit().putBoolean(KEY_ONBOARDED, value).apply()
        }

    fun isPaused(now: Long = System.currentTimeMillis()): Boolean = _pausedUntil.value > now

    fun pauseFor(minutes: Int) {
        val until = System.currentTimeMillis() + minutes * 60_000L
        sp.edit().putLong(KEY_PAUSED_UNTIL, until).apply()
        _pausedUntil.value = until
    }

    fun resume() {
        sp.edit().putLong(KEY_PAUSED_UNTIL, 0L).apply()
        _pausedUntil.value = 0L
    }

    /** Friction mode: the user may use [pkg] until now + [minutes]. */
    fun grantAccess(pkg: String, minutes: Int) {
        sp.edit().putLong(KEY_GRANT + pkg, System.currentTimeMillis() + minutes * 60_000L).apply()
    }

    fun hasAccess(pkg: String, now: Long = System.currentTimeMillis()): Boolean =
        sp.getLong(KEY_GRANT + pkg, 0L) > now

    fun clearGrants() {
        val editor = sp.edit()
        sp.all.keys.filter { it.startsWith(KEY_GRANT) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private companion object {
        const val KEY_PAUSED_UNTIL = "paused_until"
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_GRANT = "grant_"
    }
}
