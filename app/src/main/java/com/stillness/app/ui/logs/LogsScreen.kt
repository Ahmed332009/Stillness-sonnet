package com.stillness.app.ui.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillness.app.data.BlockLogEntity
import com.stillness.app.data.Graph
import com.stillness.app.data.LogAction
import com.stillness.app.util.TimeUtil

private fun describe(action: LogAction): String = when (action) {
    LogAction.HARD_BLOCK -> "🚫 Blocked"
    LogAction.SHORTS_BLOCK -> "🎞️ Short-form feed blocked"
    LogAction.BUDGET_BLOCK -> "⏱️ Daily limit reached"
    LogAction.FRICTION_SHOWN -> "🌬️ Friction screen shown"
    LogAction.FRICTION_GRANTED -> "✅ Continued after friction"
    LogAction.PAUSE_STARTED -> "⏸️ Paused all blocking"
    LogAction.PAUSE_ENDED -> "▶️ Blocking resumed"
}

@Composable
fun LogsScreen() {
    val flow = remember { Graph.db.logDao().observeRecent(500) }
    val logs by flow.collectAsStateWithLifecycle(initialValue = emptyList<BlockLogEntity>())

    Column(Modifier.fillMaxSize()) {
        Text(
            "History",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(16.dp),
        )
        if (logs.isEmpty()) {
            Text(
                "No blocks yet. Entries older than 30 days are pruned automatically.",
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(logs, key = { it.id }) { log ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(log.appLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                describe(log.action) + if (log.detail.isNotBlank()) " · ${log.detail}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            TimeUtil.fmtDateTime(log.timestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
