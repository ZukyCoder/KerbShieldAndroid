package com.zukydeveloper.kerbshield.notifications

import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.ScheduledAlarm
import com.zukydeveloper.kerbshield.data.ScheduledAlarmLedger
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Log

@Singleton
class SessionNotifier @Inject constructor(
    private val alarmScheduler: AlarmScheduler,
    private val alarmLedger: ScheduledAlarmLedger,
    private val permissionManager: NotificationPermissionManager,
    private val appPreferences: AppPreferences,
    private val textProvider: ReminderTextProvider,
    private val zone: ZoneId,
) : SessionReminderScheduler {

    fun planRequests(restrictionStart: Instant, now: Instant): List<ReminderRequest> {
        val requests = mutableListOf<ReminderRequest>()

        val expiringDate = restrictionStart.minusSeconds(ReminderIds.EXPIRING_LEAD_TIME_SECONDS)
        if (expiringDate > now) {
            requests += ReminderRequest(
                id = ReminderIds.EXPIRING,
                notificationId = ReminderIds.EXPIRING_NOTIFICATION_ID,
                triggerAt = startOfMinute(expiringDate),
                title = textProvider.expiringTitle(),
                body = textProvider.expiringBody(),
            )
        }

        if (restrictionStart > now) {
            requests += ReminderRequest(
                id = ReminderIds.EXPIRED,
                notificationId = ReminderIds.EXPIRED_NOTIFICATION_ID,
                triggerAt = startOfMinute(restrictionStart),
                title = textProvider.expiredTitle(),
                body = textProvider.expiredBody(),
            )
        }

        return requests
    }

    override suspend fun scheduleSessionNotifications(restrictionStart: Instant, now: Instant) {
        // Always clear the two session ids first, even when unauthorized.
        cancelSessionNotifications()
        if (!isAuthorized()) return

        val requests = planRequests(restrictionStart, now)
        if (requests.isEmpty()) return

        requests.forEach(alarmScheduler::schedule)
        alarmLedger.save(
            requests.map { ScheduledAlarm(it.id, it.triggerAt.toEpochMilli()) },
        )
    }

    override suspend fun cancelSessionNotifications() {
        alarmScheduler.cancel(ReminderIds.EXPIRING, ReminderIds.EXPIRING_NOTIFICATION_ID)
        alarmScheduler.cancel(ReminderIds.EXPIRED, ReminderIds.EXPIRED_NOTIFICATION_ID)
        alarmScheduler.cancelDisplayedNotification(ReminderIds.EXPIRING_NOTIFICATION_ID)
        alarmScheduler.cancelDisplayedNotification(ReminderIds.EXPIRED_NOTIFICATION_ID)
        alarmLedger.save(emptyList())
    }

    override suspend fun reconcile(
        restrictionStart: Instant?,
        now: Instant,
        rescheduleAll: Boolean,
    ) {
        if (restrictionStart == null || !restrictionStart.isAfter(now)) {
            cancelSessionNotifications()
            return
        }
        if (!isAuthorized()) return

        val desired = planRequests(restrictionStart, now)
        if (desired.isEmpty()) {
            cancelSessionNotifications()
            return
        }

        // The ledger cannot be trusted as proof of existence: the OS clears alarms on reboot or
        // force-stop while the record survives. Forced passes simply re-set what should exist,
        // which replaces any live alarm for the same PendingIntent.
        val nowMillis = now.toEpochMilli()
        val pendingIds = alarmLedger.load()
            .filter { it.triggerAtMillis > nowMillis }
            .map { it.id }
            .toSet()

        val toSchedule = if (rescheduleAll) {
            desired
        } else {
            desired.filter { it.id !in pendingIds }
        }

        if (toSchedule.isNotEmpty()) {
            Log.i(TAG, "Restoring ${toSchedule.size} session reminder(s)")
            toSchedule.forEach(alarmScheduler::schedule)
        }

        // Record exactly what should now be pending so stale or moved triggers are pruned.
        alarmLedger.save(
            desired.map { ScheduledAlarm(it.id, it.triggerAt.toEpochMilli()) },
        )
    }

    private suspend fun isAuthorized(): Boolean =
        permissionManager.status(appPreferences.flagsOnce().didAsk) ==
            NotificationPermissionState.Authorized

    private fun startOfMinute(instant: Instant): Instant =
        instant.atZone(zone).truncatedTo(ChronoUnit.MINUTES).toInstant()

    private companion object {
        const val TAG = "SessionNotifier"
    }
}
