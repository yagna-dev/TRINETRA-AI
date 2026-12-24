package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.background.NotificationHelper
import com.example.data.cloud.CloudSyncRepository
import com.example.ui.MainViewModel
import com.example.ui.TrinetraApp
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.TrinetraSplashScreen
import com.example.ui.theme.TrinetraTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    private val pendingAlertId = mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        // STEP 2: Ensure high-priority heads-up notification channels are ready.
        NotificationHelper.createNotificationChannels(this)

        extractAlertId(intent)

        enableEdgeToEdge()
        setContent {
            TrinetraTheme {
                val auth = Firebase.auth
                val currentUser by auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = auth.currentUser)
                val user = currentUser
                val prefs = remember { getSharedPreferences("trinetra_splash_prefs", MODE_PRIVATE) }
                val isReturningUser = remember {
                    prefs.getBoolean("has_completed_intro_once", false)
                }
                var showSplash by rememberSaveable { mutableStateOf(true) }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Mount destination immediately underneath so Firestore sync, auth,
                    // WorkManager, EmailJS, and background listeners initialize without waiting for splash.
                    if (user == null) {
                        AuthScreen(onAuthSuccess = { })
                    } else {
                        val uid = user.uid
                        key(uid) {
                            val userViewModel: MainViewModel = viewModel(
                                key = uid,
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        MainViewModel(
                                            app = app,
                                            currentUserId = uid,
                                            cloudRepository = CloudSyncRepository(db, auth),
                                            initialUser = user
                                        )
                                    }
                                }
                            )
                            LaunchedEffect(uid) {
                                userViewModel.ensureSessionStarted(user)
                            }
                            TrinetraApp(
                                viewModel = userViewModel,
                                userDisplayName = user.displayName.orEmpty(),
                                userEmail = user.email.orEmpty(),
                                pendingAlertId = pendingAlertId.longValue,
                                onAlertConsumed = { pendingAlertId.longValue = -1L }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                        ) + scaleOut(
                            targetScale = 1.03f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                        )
                    ) {
                        TrinetraSplashScreen(
                            showSkipButton = isReturningUser,
                            onFinished = {
                                prefs.edit().putBoolean("has_completed_intro_once", true).apply()
                                showSplash = false
                            },
                            onSkip = {
                                prefs.edit().putBoolean("has_completed_intro_once", true).apply()
                                showSplash = false
                            }
                        )
                    }
                }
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
