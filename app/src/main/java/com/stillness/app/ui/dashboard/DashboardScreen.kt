package com.stillness.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillness.app.data.BlockLogEntity
import com.stillness.app.data.Graph
import com.stillness.app.data.LogAction
import com.stillness.app.data.RuleEntity
import com.stillness.app.ui.common.ProtectionBanner
import com.stillness.app.ui.common.SectionTitle
import com.stillness.app.ui.common.fixCoreProtection
import com.stillness.app.ui.common.rememberPermissionStatus
import com.stillness.app.util.InstalledApps
import com.stillness.app.util.Permissions
import com.stillness.app.util.TimeUtil
import com.stillness.app.util.UsageStatsRepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Rough, honest estimate: each prevented attempt is assumed to be ~5 minutes of scrolling. */
private const val MINUTES_SAVED_PER_BLOCK = 5

@Composable
fun DashboardScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by rememberPermissionStatus()

    val since = remember { TimeUtil.startOfDay() }
    val logsFlow = remember(since) { Graph.db.logDao().observeSince(since) }
    val logs by logsFlow.collectAsStateWithLifecycle(initialValue = emptyList<BlockLogEntity>())
    val rulesFlow = remember { Graph.db.ruleDao().observeAll() }
    val rules by rulesFlow.collectAsStateWithLifecycle(initialValue = emptyList<RuleEntity>())

    val pausedUntil by Graph.prefs.pausedUntil.collectAsStateWithLifecycle()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    val paused = pausedUntil > now

    val blocked = logs.count { it.action.isBlockAttempt }
    val granted = logs.count { it.action == LogAction.FRICTION_GRANTED }
    val savedMin = maxOf(0, blocked - granted) * MINUTES_SAVED_PER_BLOCK

    var top by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    LaunchedEffect(status.usage) {
        top = if (status.usage) UsageStatsRepo.topToday(ctx, 6) else emptyList()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Today", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)

        ProtectionBanner(status) { fixCoreProtection(ctx, status) }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Blocked attempts", "$blocked", Modifier.weight(1f))
            StatCard("Time saved (est.)", "~${savedMin}m", Modifier.weight(1f))
        }
        Text(
            "Estimate assumes ~$MINUTES_SAVED_PER_BLOCK min per prevented attempt, minus any friction access you chose to take.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (paused) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    if (paused) "Blocking is paused" else "Need a break from blocking?",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                if (paused) {
                    val left = (pausedUntil - now).coerceAtLeast(0) / 1000
                    Text(
                        "Resumes in ${left / 60}:${(left % 60).toString().padStart(2, '0')}",
                        fontSize = 28.sp, fontWeight = FontWeight.Light,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        Graph.prefs.resume()
                        scope.launch {
                            Graph.db.logDao().insert(
                                BlockLogEntity(
                                    timestamp = System.currentTimeMillis(), packageName = "",
                                    appLabel = "All apps", action = LogAction.PAUSE_ENDED, detail = "Resumed early",
                                )
                            )
                        }
                    }) { Text("Resume blocking now") }
                } else {
                    Text(
                        "An honest escape hatch: pauses every rule for 30 minutes. It's written to your history.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        Graph.prefs.pauseFor(30)
                        scope.launch {
                            Graph.db.logDao().insert(
                                BlockLogEntity(
                                    timestamp = System.currentTimeMillis(), packageName = "",
                                    appLabel = "All apps", action = LogAction.PAUSE_STARTED, detail = "30 min",
                                )
                            )
                        }
                    }) { Text("Pause all blocking for 30 min") }
                }
            }
        }

        val active = rules.count { it.enabled }
        Text(
            "$active of ${rules.size} rules enabled",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle("Screen time today (from Android)")
        if (!status.usage) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Usage access is off, so the dashboard can't show screen time.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { Permissions.launch(ctx, Permissions.usageIntent()) }) {
                        Text("Grant usage access")
                    }
                }
            }
        } else if (top.isEmpty()) {
            Text("Nothing notable yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    top.forEach { (pkg, ms) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(InstalledApps.labelFor(ctx, pkg))
                            Text(TimeUtil.fmtDuration(ms), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, fontSize = 36.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}
