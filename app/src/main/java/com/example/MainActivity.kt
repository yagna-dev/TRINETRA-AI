package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableLongStateOf
import com.example.ai.configureAppCheck
import com.example.background.NotificationHelper
import com.example.ui.MainViewModel
import com.example.ui.TrinetraApp
import com.example.ui.theme.TrinetraTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val pendingAlertId = mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        // STEP 2: Ensure high-priority heads-up notification channel is ready.
        NotificationHelper.createNotificationChannels(this)

        extractAlertId(intent)

        enableEdgeToEdge()
        setContent {
            TrinetraTheme {
                TrinetraApp(
                    viewModel = viewModel,
                    pendingAlertId = pendingAlertId.longValue,
                    onAlertConsumed = { pendingAlertId.longValue = -1L }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractAlertId(intent)
    }

    private fun extractAlertId(intent: Intent?) {
        val alertId = intent?.getLongExtra(NotificationHelper.EXTRA_ALERT_ID, -1L) ?: -1L
        if (alertId > 0L) {
            pendingAlertId.longValue = alertId
            intent?.removeExtra(NotificationHelper.EXTRA_ALERT_ID)
        }
    }
}
