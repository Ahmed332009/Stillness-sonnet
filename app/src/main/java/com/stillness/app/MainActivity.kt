package com.stillness.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.stillness.app.service.GuardService
import com.stillness.app.ui.nav.AppNav
import com.stillness.app.ui.theme.StillnessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StillnessTheme { AppNav() }
        }
    }

    override fun onResume() {
        super.onResume()
        // We're in the foreground, so starting the foreground service is always allowed here.
        try {
            GuardService.start(this)
        } catch (_: Exception) {
        }
    }
}
