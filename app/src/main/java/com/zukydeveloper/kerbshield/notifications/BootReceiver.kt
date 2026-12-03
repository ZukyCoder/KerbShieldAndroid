package com.zukydeveloper.kerbshield.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.di.ApplicationScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Alarms do not survive reboot, time changes or app updates; rehydrate and reconcile the same
 * way the app does on launch.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SUPPORTED_ACTIONS) return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BootEntryPoint::class.java,
        )
        val pendingResult = goAsync()
        entryPoint.appScope().launch {
            try {
                val repository = entryPoint.repository()
                repository.hydrate()
                // Reboot, force-stop, wall-clock and timezone changes all clear or invalidate
                // alarms while the ledger survives, so this pass must reschedule everything.
                entryPoint.notifier().reconcile(
                    repository.state.value?.restrictionStartDate,
                    Instant.now(),
                    rescheduleAll = true,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootEntryPoint {
        fun repository(): ParkingSessionRepository

        fun notifier(): SessionNotifier

        @ApplicationScope
        fun appScope(): CoroutineScope
    }

    private companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
