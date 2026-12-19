package com.stillness.app.ui.onboarding

import android.Manifest
import android.os.Build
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillness.app.ui.common.rememberPermissionStatus
import com.stillness.app.util.PermissionStatus
import com.stillness.app.util.Permissions

private data class Step(
    val emoji: String,
    val title: String,
    val why: String,
    val extra: String? = null,
    val granted: ((PermissionStatus) -> Boolean)? = null,
    val grantLabel: String = "Grant",
)

private val steps = listOf(
    Step(
        "🌿", "Welcome to Stillness",
        "Stillness blocks or slows down short-form video apps (and any other apps you choose) using rules and schedules you define.\n\n" +
            "It is 100% local: no server, no account, no analytics. The app doesn't even have the internet permission — you can verify that in its manifest.\n\n" +
            "To work, it needs a few permissions. Each next screen explains exactly why.",
    ),
    Step(
        "👁️", "Accessibility service",
        "This is the core of the app. Android tells the service which app just came to the foreground, so Stillness can show the block screen over a blocked app.\n\n" +
            "In the experimental “short-form feed only” mode it also reads view IDs and labels in the target app to spot a Shorts/Reels feed. It doesn't read your messages or typed text, and nothing leaves your device.",
        extra = "Android 13+ note: if the toggle is greyed out because Stillness was installed outside the Play Store, open App info → ⋮ menu → “Allow restricted settings”, then come back.",
        granted = { it.accessibility }, grantLabel = "Open Accessibility settings",
    ),
    Step(
        "🪟", "Display over other apps",
        "The block screen is a full-screen window that must appear on top of the app you're trying to open — even though Stillness is in the background. Android only allows that with this permission.\n\nWithout it, Stillness can only send you to the home screen.",
        granted = { it.overlay }, grantLabel = "Allow display over apps",
    ),
    Step(
        "📊", "Usage access",
        "Lets Stillness read Android's own screen-time statistics to show you which apps ate your day on the dashboard. It's read-only and optional — blocking works without it.",
        granted = { it.usage }, grantLabel = "Open Usage access settings",
    ),
    Step(
        "🔋", "Battery optimisation",
        "Some phones aggressively kill background services to save battery, which would silently turn blocking off. Exempting Stillness makes that much less likely.",
        granted = { it.battery }, grantLabel = "Exempt Stillness",
    ),
    Step(
        "🔔", "Notifications",
        "Stillness keeps a small persistent notification — “Stillness is active” — so you always know it's running (and see a clear warning if protection gets switched off). Android 13+ asks for permission to show notifications.",
        granted = { it.notifications }, grantLabel = "Allow notifications",
    ),
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val status by rememberPermissionStatus()
    var index by remember { mutableIntStateOf(0) }
    val step = steps[index]
    val isLast = index == steps.lastIndex
    val isGranted = step.granted?.invoke(status) ?: true

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Permissions.launch(ctx, Permissions.notificationSettingsIntent(ctx))
    }

    fun grant() {
        when (index) {
            1 -> Permissions.launch(ctx, Permissions.accessibilityIntent())
            2 -> Permissions.launch(ctx, Permissions.overlayIntent(ctx))
            3 -> Permissions.launch(ctx, Permissions.usageIntent())
            4 -> Permissions.launch(ctx, Permissions.batteryIntent(ctx))
            5 -> if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else Permissions.launch(ctx, Permissions.notificationSettingsIntent(ctx))
        }
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        LinearProgressIndicator(
            progress = { (index + 1f) / steps.size },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(24.dp))
            Text(step.emoji, fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            Text(step.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(step.why, style = MaterialTheme.typography.bodyLarge)
            step.extra?.let {
                Spacer(Modifier.height(16.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(it, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (step.granted != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (isGranted) "✓ Granted" else "Not granted yet",
                    color = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
                if (!isGranted) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { grant() }) { Text(step.grantLabel) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index > 0) TextButton(onClick = { index-- }) { Text("Back") } else Spacer(Modifier.height(1.dp))
            if (isLast) {
                Button(onClick = onDone) { Text("Finish") }
            } else if (isGranted) {
                Button(onClick = { index++ }) { Text(if (index == 0) "Get started" else "Next") }
            } else {
                OutlinedButton(onClick = { index++ }) { Text("Skip for now") }
            }
        }
    }
}
