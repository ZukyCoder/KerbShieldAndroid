package com.zukydeveloper.kerbshield.data

import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Restores persisted state and then repairs the reminders for it.
 *
 * Runs on every app start and on boot/clock/timezone broadcasts. Hydration must finish first:
 * reconciliation reads the restored countdown target, and a null target would cancel the alarms
 * of a session that is still running. `rescheduleAll` is always true here because these entry
 * points follow events that clear or invalidate OS alarms (reboot, force-stop, time change).
 */
@Singleton
class SessionStartup @Inject constructor(
    private val repository: ParkingSessionRepository,
    private val reminders: SessionReminderScheduler,
    private val ledger: ScheduledAlarmLedger,
    private val clock: Clock,
) {
    suspend fun run() {
        repository.hydrate()
        // Drop ledger rows left in the session store by older versions; that file is backed up
        // and the rows describe alarms that do not exist on the restoring device.
        ledger.purgeLegacy()
        reminders.reconcile(
            restrictionStart = repository.state.value?.restrictionStartDate,
            now = clock.instant(),
            rescheduleAll = true,
        )
    }
}
