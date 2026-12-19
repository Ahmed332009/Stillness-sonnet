package com.stillness.app.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stillness.app.data.BlockLogEntity
import com.stillness.app.data.Graph
import com.stillness.app.data.LogAction
import com.stillness.app.data.RuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BlockKind { HARD, SHORTS, BUDGET, FRICTION }

data class BlockRequest(
    val packageName: String,
    val label: String,
    val kind: BlockKind,
    val delaySec: Int,
    val windowMin: Int,
)

/**
 * Full-screen block screen.
 *  - HARD / SHORTS / BUDGET: only "Go home". Back also goes home. There is no way to continue.
 *  - FRICTION: breathing prompt + countdown, then "Continue for N min" or "Go home".
 */
class BlockActivity : ComponentActivity() {

    companion object {
        /** True while the block screen is visible; the accessibility service uses it to avoid re-triggering. */
        @Volatile
        var visible = false

        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_DELAY = "delay"
        private const val EXTRA_WINDOW = "window"

        fun intent(ctx: Context, rule: RuleEntity, kind: BlockKind): Intent =
            Intent(ctx, BlockActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
                .putExtra(EXTRA_PKG, rule.packageName)
                .putExtra(EXTRA_LABEL, rule.appLabel)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(EXTRA_DELAY, rule.frictionDelaySec)
                .putExtra(EXTRA_WINDOW, rule.accessWindowMin)

        private fun parse(intent: Intent?): BlockRequest? {
            intent ?: return null
            val pkg = intent.getStringExtra(EXTRA_PKG) ?: return null
            val kind = runCatching { BlockKind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: "") }
                .getOrDefault(BlockKind.HARD)
            return BlockRequest(
                packageName = pkg,
                label = intent.getStringExtra(EXTRA_LABEL) ?: pkg,
                kind = kind,
                delaySec = intent.getIntExtra(EXTRA_DELAY, 10),
                windowMin = intent.getIntExtra(EXTRA_WINDOW, 5),
            )
        }
    }

    private var request by mutableStateOf<BlockRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        request = parse(intent)
        if (request == null) {
            finish()
            return
        }
        // Back must not dismiss the block.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        setContent {
            val req = request
            if (req != null) {
                key(req) { BlockScreen(req, onHome = { goHome() }, onContinue = { continueToApp(req) }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = parse(intent)
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        visible = false
        super.onStop()
        // Never linger in the background (e.g. after Home / Recents).
        if (!isChangingConfigurations) finish()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    private fun continueToApp(req: BlockRequest) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                Graph.prefs.grantAccess(req.packageName, req.windowMin)
                Graph.db.logDao().insert(
                    BlockLogEntity(
                        timestamp = System.currentTimeMillis(),
                        packageName = req.packageName,
                        appLabel = req.label,
                        action = LogAction.FRICTION_GRANTED,
                        detail = "${req.windowMin} min",
                    )
                )
            }
            finish() // reveals the app underneath
        }
    }
}

@Composable
private fun BlockScreen(req: BlockRequest, onHome: () -> Unit, onContinue: () -> Unit) {
    val bgTop = Color(0xFF0B1F24)
    val bgBottom = Color(0xFF1B3B44)
    val accent = Color(0xFF8FD3C4)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (req.kind) {
                BlockKind.FRICTION -> FrictionContent(req, accent, onHome, onContinue)
                else -> HardContent(req, accent, onHome)
            }
        }
    }
}

@Composable
private fun HardContent(req: BlockRequest, accent: Color, onHome: () -> Unit) {
    val title = when (req.kind) {
        BlockKind.BUDGET -> "Daily limit reached"
        BlockKind.SHORTS -> "Short-form feed blocked"
        else -> "${req.label} is blocked"
    }
    val body = when (req.kind) {
        BlockKind.BUDGET -> "You've used today's time budget for ${req.label}. It opens again tomorrow."
        BlockKind.SHORTS -> "Stillness is blocking the Shorts/Reels feed in ${req.label}. The rest of the app is still yours."
        else -> "This app is blocked by one of your rules right now. Take a breath and do something else."
    }
    Text("●", color = accent, fontSize = 40.sp)
    Spacer(Modifier.height(20.dp))
    Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Text(body, color = Color(0xFFB8CDD1), fontSize = 16.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(36.dp))
    Button(
        onClick = onHome,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B1F24)),
    ) { Text("Go home", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun FrictionContent(req: BlockRequest, accent: Color, onHome: () -> Unit, onContinue: () -> Unit) {
    var left by remember { mutableIntStateOf(req.delaySec) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            left -= 1
        }
    }
    val transition = rememberInfiniteTransition(label = "breath")
    val scale by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )

    Text("Pause for a moment", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Text(
        "Do you really want to open ${req.label}?",
        color = Color(0xFFB8CDD1), fontSize = 16.sp, textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(36.dp))
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(200.dp)
                .scale(scale)
                .background(accent.copy(alpha = 0.35f), CircleShape)
        )
        Text(
            if (left > 0) "$left" else "✓",
            color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Light,
        )
    }
    Spacer(Modifier.height(12.dp))
    Text(
        if (left > 0) "Breathe in… and out…" else "Take your time. You can still go home.",
        color = Color(0xFFB8CDD1), fontSize = 15.sp,
    )
    Spacer(Modifier.height(36.dp))
    Button(
        onClick = onHome,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B1F24)),
    ) { Text("Go home", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(
        onClick = onContinue,
        enabled = left == 0,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(
            if (left == 0) "Continue for ${req.windowMin} min" else "Continue available in ${left}s",
            color = if (left == 0) Color.White else Color(0xFF7C8F93),
        )
    }
}
