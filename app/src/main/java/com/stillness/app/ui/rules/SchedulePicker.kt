package com.stillness.app.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stillness.app.data.RuleEntity
import com.stillness.app.util.TimeUtil

/** Time range + day-of-week selector for one rule. start == end means "all day". */
@Composable
fun SchedulePicker(rule: RuleEntity, onChange: (RuleEntity) -> Unit) {
    val allDay = rule.scheduleStartMin == rule.scheduleEndMin
    var editing by remember { mutableStateOf<String?>(null) } // "start" | "end" | null

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("All day", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = allDay,
                onCheckedChange = { on ->
                    onChange(
                        if (on) rule.copy(scheduleStartMin = 0, scheduleEndMin = 0)
                        else rule.copy(scheduleStartMin = 21 * 60, scheduleEndMin = 7 * 60)
                    )
                },
            )
        }
        if (!allDay) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { editing = "start" }) {
                    Text("From ${TimeUtil.fmtMinutes(rule.scheduleStartMin)}")
                }
                OutlinedButton(onClick = { editing = "end" }) {
                    Text("To ${TimeUtil.fmtMinutes(rule.scheduleEndMin)}")
                }
            }
            if (rule.scheduleStartMin > rule.scheduleEndMin) {
                Text(
                    "Overnight window: runs past midnight into the next morning.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Active days", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TimeUtil.DAY_LABELS.forEachIndexed { i, label ->
                val on = (rule.activeDays and (1 shl i)) != 0
                FilterChip(
                    selected = on,
                    onClick = {
                        val next = rule.activeDays xor (1 shl i)
                        // Keep at least one day selected.
                        if (next and 127 != 0) onChange(rule.copy(activeDays = next))
                    },
                    label = { Text(label.take(1), maxLines = 1) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            TimeUtil.daysText(rule.activeDays),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editing?.let { which ->
        TimeDialog(
            initial = if (which == "start") rule.scheduleStartMin else rule.scheduleEndMin,
            onDismiss = { editing = null },
            onConfirm = { minutes ->
                editing = null
                onChange(
                    if (which == "start") rule.copy(scheduleStartMin = minutes)
                    else rule.copy(scheduleEndMin = minutes)
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
    )
}
