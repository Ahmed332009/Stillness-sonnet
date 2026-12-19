package com.stillness.app.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.stillness.app.data.BlockMode
import com.stillness.app.data.Graph
import com.stillness.app.data.RuleEntity
import com.stillness.app.data.TargetType
import com.stillness.app.service.ShortsDetector
import com.stillness.app.ui.common.SectionTitle
import com.stillness.app.util.InstalledApps
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun RuleEditScreen(nav: NavController, id: Long, pkg: String, target: String, label: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rule by remember { mutableStateOf<RuleEntity?>(null) }

    LaunchedEffect(id, pkg) {
        rule = if (id > 0) {
            Graph.db.ruleDao().getById(id)
        } else {
            RuleEntity(
                packageName = pkg,
                appLabel = label.ifBlank { InstalledApps.labelFor(ctx, pkg) },
                targetType = runCatching { TargetType.valueOf(target) }.getOrDefault(TargetType.WHOLE_APP),
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(if (id > 0) "Edit rule" else "New rule", style = MaterialTheme.typography.titleLarge)
        }
        val r = rule
        if (r == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            RuleForm(
                r = r,
                isNew = r.id == 0L,
                onChange = { rule = it },
                onSave = {
                    scope.launch {
                        Graph.db.ruleDao().upsert(r)
                        nav.popBackStack()
                    }
                },
                onDelete = {
                    scope.launch {
                        Graph.db.ruleDao().delete(r)
                        nav.popBackStack()
                    }
                },
            )
        }
    }
}

@Composable
private fun RuleForm(
    r: RuleEntity,
    isNew: Boolean,
    onChange: (RuleEntity) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(r.appLabel, style = MaterialTheme.typography.headlineSmall)
        Text(r.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rule enabled", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = r.enabled, onCheckedChange = { onChange(r.copy(enabled = it)) })
        }
        HorizontalDivider()

        SectionTitle("What to block")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = r.targetType == TargetType.WHOLE_APP,
                onClick = { onChange(r.copy(targetType = TargetType.WHOLE_APP)) },
                label = { Text("Whole app (reliable)") },
            )
            FilterChip(
                selected = r.targetType == TargetType.SHORTS_ONLY,
                onClick = { onChange(r.copy(targetType = TargetType.SHORTS_ONLY)) },
                label = { Text("Shorts/Reels only") },
            )
        }
        if (r.targetType == TargetType.SHORTS_ONLY) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(14.dp)) {
                    Text("⚠️ Experimental and fragile", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Feed detection guesses from view IDs and tab labels inside the other app. " +
                            "Those change whenever the app updates, so this can stop working without warning. " +
                            "Use whole-app blocking if you need a guarantee.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!ShortsDetector.supports(r.packageName)) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "No detection signature exists for ${r.packageName} — this rule will never trigger. " +
                                "Supported: YouTube, Instagram, Facebook, TikTok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        SectionTitle("How to block")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = r.mode == BlockMode.HARD,
                onClick = { onChange(r.copy(mode = BlockMode.HARD)) },
                label = { Text("Hard block") },
            )
            FilterChip(
                selected = r.mode == BlockMode.FRICTION,
                onClick = { onChange(r.copy(mode = BlockMode.FRICTION)) },
                label = { Text("Friction") },
            )
        }
        if (r.mode == BlockMode.HARD) {
            Text(
                "A full-screen overlay covers the app. The only option is “Go home”.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("Breathing delay: ${r.frictionDelaySec} s", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = r.frictionDelaySec.toFloat(),
                onValueChange = { onChange(r.copy(frictionDelaySec = it.roundToInt())) },
                valueRange = 5f..60f,
            )
            Text("Access window afterwards: ${r.accessWindowMin} min", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = r.accessWindowMin.toFloat(),
                onValueChange = { onChange(r.copy(accessWindowMin = it.roundToInt())) },
                valueRange = 1f..30f,
            )
        }

        HorizontalDivider()
        SectionTitle("When")
        SchedulePicker(r, onChange)

        HorizontalDivider()
        SectionTitle("Daily time budget (optional)")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Allow some time per day, then hard-block",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Switch(
                checked = r.dailyBudgetMin != null,
                onCheckedChange = { on -> onChange(r.copy(dailyBudgetMin = if (on) 30 else null)) },
            )
        }
        r.dailyBudgetMin?.let { budget ->
            Text("$budget min per day (counted inside the schedule)", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = budget.toFloat(),
                onValueChange = { onChange(r.copy(dailyBudgetMin = ((it / 5f).roundToInt() * 5).coerceAtLeast(5))) },
                valueRange = 5f..240f,
            )
            Text(
                "While a budget is set it takes priority over the mode above: the app is free until the budget is used up, then blocked until midnight.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save rule") }
        if (!isNew) {
            OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text("Delete rule") }
        }
        Spacer(Modifier.height(24.dp))
    }
}
