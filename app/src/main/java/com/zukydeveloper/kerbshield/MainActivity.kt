package com.zukydeveloper.kerbshield

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.zukydeveloper.kerbshield.navigation.KerbShieldNavHost
import com.zukydeveloper.kerbshield.ui.theme.KerbShieldTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var repository: ParkingSessionRepository

    @Inject
    lateinit var reminders: SessionReminderScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KerbShieldTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    KerbShieldNavHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Foreground reconciliation, mirroring the iOS scenePhase handler. Skip until hydration
        // completes so a null snapshot can never cancel a valid session's alarms.
        lifecycleScope.launch {
            val state = repository.state.value ?: return@launch
            // Same process, so alarms set earlier are still live; only fill in gaps.
            reminders.reconcile(
                state.restrictionStartDate,
                Instant.now(),
                rescheduleAll = false,
            )
        }
    }
}
