package com.stillness.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.stillness.app.data.BlockLogEntity
import com.stillness.app.data.BlockMode
import com.stillness.app.data.DailyUsageEntity
import com.stillness.app.data.Graph
import com.stillness.app.data.LogAction
import com.stillness.app.data.RuleEntity
import com.stillness.app.data.TargetType
import com.stillness.app.util.TimeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The blocking engine.
 *
 *  - TYPE_WINDOW_STATE_CHANGED  -> which app is in the foreground? Does a rule match?
 *  - TYPE_WINDOW_CONTENT_CHANGED -> only used for "short-form feed only" rules (experimental).
 *  - A 5s loop accumulates per-app usage for budgets and re-evaluates (friction window expiry,
 *    schedule start, budget exhausted) while an app stays open without emitting new events.
 */
class StillnessAccessibilityService : AccessibilityService() {

    companion object {
        /** True while the system has our service connected. */
        val connected = MutableStateFlow(false)

        private val IGNORED_PACKAGES = setOf("com.android.systemui")
        private const val TICK_MS = 5_000L
        private const val DEBOUNCE_MS = 1_500L
        private const val CONTENT_THROTTLE_MS = 500L
        private const val FEED_RECENT_MS = 6_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile private var rules: Map<String, RuleEntity> = emptyMap()
    @Volatile private var foreground: String? = null
    @Volatile private var lastFeedSeenAt = 0L
    private var lastContentCheck = 0L
    private var imePackages: Set<String> = emptySet()
    private val lastBlockAt = HashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        Graph.init(applicationContext)
        connected.value = true
        refreshInputMethods()

        scope.launch {
            Graph.db.ruleDao().observeAll().collect { list ->
                rules = list.filter { it.enabled }.associateBy { it.packageName }
            }
        }
        scope.launch { tickLoop() }

        try {
            GuardService.start(this)
        } catch (_: Exception) {
            // Starting an FGS from here can be refused on some OEM builds; the service still works.
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return

        // Our own windows: the block screen keeps the blocked app as "foreground";
        // anything else of ours (e.g. MainActivity) means no tracked app is in front.
        if (pkg == packageName) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                event.className?.toString()?.contains("BlockActivity") != true
            ) {
                foreground = null
            }
            return
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg in IGNORED_PACKAGES || pkg in imePackages) return
                foreground = pkg
                val rule = rules[pkg] ?: return
                if (rule.targetType == TargetType.SHORTS_ONLY) {
                    checkFeed(rule)
                } else {
                    scope.launch { evaluate(rule, feedVisible = false) }
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (pkg != foreground) return
                val rule = rules[pkg] ?: return
                if (rule.targetType != TargetType.SHORTS_ONLY) return
                val now = SystemClock.elapsedRealtime()
                if (now - lastContentCheck < CONTENT_THROTTLE_MS) return
                lastContentCheck = now
                checkFeed(rule)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        connected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    // ---------------------------------------------------------------------------------------

    /** Experimental: look at the active window and decide whether a short-form feed is showing. */
    private fun checkFeed(rule: RuleEntity) {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != rule.packageName) return
        val feed = try {
            ShortsDetector.isFeedVisible(rule.packageName, root)
        } catch (e: Exception) {
            false
        }
        if (feed) {
            lastFeedSeenAt = SystemClock.elapsedRealtime()
            scope.launch { evaluate(rule, feedVisible = true) }
        }
    }

    /** Applies schedule, budget, pause and mode to decide whether to show a block screen. */
    private suspend fun evaluate(rule: RuleEntity, feedVisible: Boolean) {
        val prefs = Graph.prefs
        if (prefs.isPaused()) return
        if (foreground != rule.packageName) return
        if (BlockActivity.visible) return
        if (!TimeUtil.isScheduledNow(rule)) return
        if (rule.targetType == TargetType.SHORTS_ONLY && !feedVisible) return

        val budget = rule.dailyBudgetMin
        val kind: BlockKind
        if (budget != null) {
            val used = Graph.db.usageDao().get(TimeUtil.todayKey(), rule.packageName)?.usedMillis ?: 0L
            if (used < budget * 60_000L) return // still within today's budget
            kind = BlockKind.BUDGET
        } else if (rule.mode == BlockMode.HARD) {
            kind = if (rule.targetType == TargetType.SHORTS_ONLY) BlockKind.SHORTS else BlockKind.HARD
        } else {
            if (prefs.hasAccess(rule.packageName)) return // friction access window still open
            kind = BlockKind.FRICTION
        }

        synchronized(lastBlockAt) {
            val now = SystemClock.elapsedRealtime()
            val last = lastBlockAt[rule.packageName] ?: 0L
            if (now - last < DEBOUNCE_MS) return
            lastBlockAt[rule.packageName] = now
        }

        val action = when (kind) {
            BlockKind.HARD -> LogAction.HARD_BLOCK
            BlockKind.SHORTS -> LogAction.SHORTS_BLOCK
            BlockKind.BUDGET -> LogAction.BUDGET_BLOCK
            BlockKind.FRICTION -> LogAction.FRICTION_SHOWN
        }
        Graph.db.logDao().insert(
            BlockLogEntity(
                timestamp = System.currentTimeMillis(),
                packageName = rule.packageName,
                appLabel = rule.appLabel,
                action = action,
            )
        )
        withContext(Dispatchers.Main) { showBlock(rule, kind) }
    }

    private fun showBlock(rule: RuleEntity, kind: BlockKind) {
        // Without "display over other apps" Android may refuse a background activity start,
        // so we degrade to sending the user Home (the banner in the app explains why).
        if (!Settings.canDrawOverlays(this)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }
        try {
            startActivity(BlockActivity.intent(this, rule, kind))
        } catch (e: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private suspend fun tickLoop() {
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(TICK_MS)
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - last
            last = now

            val pkg = foreground ?: continue
            val rule = rules[pkg] ?: continue
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isInteractive) continue
            if (BlockActivity.visible) continue // the user is looking at our screen, not the app

            val feedRecent = now - lastFeedSeenAt < FEED_RECENT_MS
            val counts = rule.targetType == TargetType.WHOLE_APP || feedRecent
            if (rule.dailyBudgetMin != null && counts && TimeUtil.isScheduledNow(rule)) {
                addUsage(pkg, elapsed)
            }
            evaluate(rule, feedVisible = feedRecent)
        }
    }

    private suspend fun addUsage(pkg: String, millis: Long) {
        val dao = Graph.db.usageDao()
        val date = TimeUtil.todayKey()
        val current = dao.get(date, pkg)?.usedMillis ?: 0L
        dao.upsert(DailyUsageEntity(date, pkg, current + millis))
    }

    private fun refreshInputMethods() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imePackages = imm.enabledInputMethodList.map { it.packageName }.toSet()
        } catch (_: Exception) {
        }
    }
}
