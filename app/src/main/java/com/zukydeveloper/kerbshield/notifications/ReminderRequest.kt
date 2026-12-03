package com.zukydeveloper.kerbshield.notifications

import java.time.Instant

data class ReminderRequest(
    val id: String,
    val notificationId: Int,
    val triggerAt: Instant,
    val title: String,
    val body: String,
)

interface AlarmScheduler {
    fun schedule(request: ReminderRequest)

    fun cancel(id: String, notificationId: Int)

    fun cancelDisplayedNotification(notificationId: Int)
}

interface SessionReminderScheduler {
    suspend fun scheduleSessionNotifications(restrictionStart: Instant, now: Instant)

    suspend fun cancelSessionNotifications()

    /**
     * Restores the reminders for an active session.
     *
     * [rescheduleAll] must be `true` whenever the OS may have dropped the alarms behind our
     * back - reboot, force-stop, wall-clock or timezone change, or an app update. Android cannot
     * enumerate pending alarms, so the persisted ledger is only evidence of intent, never proof
     * that an alarm still exists. Re-setting an alarm for the same [android.app.PendingIntent]
     * replaces it, which makes a forced pass idempotent.
     */
    suspend fun reconcile(
        restrictionStart: Instant?,
        now: Instant,
        rescheduleAll: Boolean = false,
    )
}

object ReminderIds {
    const val NOTIFICATION_TAG = "parking_reminders"
    const val EXPIRING = "parking_10min"
    const val EXPIRED = "parking_expired"
    const val EXPIRING_NOTIFICATION_ID = 1
    const val EXPIRED_NOTIFICATION_ID = 2
    const val EXPIRING_LEAD_TIME_SECONDS = 600L
}
