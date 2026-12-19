package com.stillness.app.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stillness.app.data.Exporter
import com.stillness.app.data.Graph
import com.stillness.app.ui.common.SectionTitle
import com.stillness.app.ui.common.rememberPermissionStatus
import com.stillness.app.util.Permissions
import kotlinx.coroutines.launch

private enum class Confirm(val title: String, val text: String) {
    LOGS("Clear history?", "Deletes all block history. Rules are kept."),
    USAGE("Reset today's budgets?", "Deletes tracked usage, so daily budgets start from zero."),
    ALL("Delete everything?", "Deletes all rules, history and usage. This can't be undone."),
}

@Composable
fun SettingsScreen(onReplayOnboarding: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by rememberPermissionStatus()
    var confirm by remember { mutableStateOf<Confirm?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = Exporter.writeTo(ctx, uri)
                Toast.makeText(ctx, if (ok) "Exported" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Permissions.launch(ctx, Permissions.notificationSettingsIntent(ctx))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        SectionTitle("Permissions")
        PermRow("Accessibility service", "Core detection of the foreground app.", status.accessibility) {
            Permissions.launch(ctx, Permissions.accessibilityIntent())
        }
        PermRow("Display over other apps", "Needed to show the block screen.", status.overlay) {
            Permissions.launch(ctx, Permissions.overlayIntent(ctx))
        }
        PermRow("Usage access", "Powers the screen-time dashboard.", status.usage) {
            Permissions.launch(ctx, Permissions.usageIntent())
        }
        PermRow("Battery optimisation exemption", "Helps Android keep Stillness alive.", status.battery) {
            Permissions.launch(ctx, Permissions.batteryIntent(ctx))
        }
        PermRow("Notifications", "Shows the “Stillness is active” notification.", status.notifications) {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else Permissions.launch(ctx, Permissions.notificationSettingsIntent(ctx))
        }
        Text(
            "If Accessibility can't be switched on (Android 13+ sideloaded apps): App info → ⋮ → “Allow restricted settings”.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { Permissions.launch(ctx, Permissions.appDetailsIntent(ctx)) }) {
            Text("Open App info")
        }
        OutlinedButton(onClick = onReplayOnboarding) { Text("Replay permission walkthrough") }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("Your data (stays on this device)")
        Button(onClick = { exportLauncher.launch("stillness-export.json") }, modifier = Modifier.fillMaxWidth()) {
            Text("Export rules & history to JSON file")
        }
        OutlinedButton(onClick = { confirm = Confirm.LOGS }, modifier = Modifier.fillMaxWidth()) { Text("Clear history") }
        OutlinedButton(onClick = { confirm = Confirm.USAGE }, modifier = Modifier.fillMaxWidth()) { Text("Reset today's budgets") }
        OutlinedButton(onClick = { confirm = Confirm.ALL }, modifier = Modifier.fillMaxWidth()) { Text("Delete everything") }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("About")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Privacy", style = MaterialTheme.typography.titleSmall)
                Text(
                    "No internet permission, no accounts, no analytics. Rules and history live in a local database.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("About “Shorts/Reels only” mode", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Experimental. It relies on internal view IDs and tab labels of other apps, which change with every update. " +
                        "Whole-app blocking is the reliable default.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("If you turn Accessibility off", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Stillness doesn't fight Android's permission model. It will show a “Protection is off” banner and notification instead.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(c.title) },
            text = { Text(c.text) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        when (c) {
                            Confirm.LOGS -> Graph.db.logDao().deleteAll()
                            Confirm.USAGE -> Graph.db.usageDao().deleteAll()
                            Confirm.ALL -> {
                                Graph.db.ruleDao().deleteAll()
                                Graph.db.logDao().deleteAll()
                                Graph.db.usageDao().deleteAll()
                                Graph.prefs.clearGrants()
                            }
                        }
                        Toast.makeText(ctx, "Done", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PermRow(title: String, desc: String, granted: Boolean, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (granted) "✓ Granted" else "✗ Not granted",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        if (!granted) OutlinedButton(onClick = onFix) { Text("Fix") }
    }
}
