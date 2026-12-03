package com.zukydeveloper.kerbshield

import android.app.Application
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.di.ApplicationScope
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class KerbShieldApplication : Application() {

    @Inject
    lateinit var repository: ParkingSessionRepository

    @Inject
    lateinit var reminders: SessionReminderScheduler

    @Inject
    lateinit var permissionManager: NotificationPermissionManager

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        permissionManager.ensureChannel()
        appScope.launch {
            repository.hydrate()
            // App start may follow a force-stop, which clears alarms but keeps the ledger.
            reminders.reconcile(
                repository.state.value?.restrictionStartDate,
                Instant.now(),
                rescheduleAll = true,
            )
        }
    }
}
