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

    override suspend fun reconcile(restrictionStart: Instant?, now: Instant) {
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

        val nowMillis = now.toEpochMilli()
        val live = alarmLedger.load().filter { it.triggerAtMillis > nowMillis }
        val pendingIds = live.map { it.id }.toSet()
        val missing = desired.filter { it.id !in pendingIds }

        if (missing.isEmpty()) {
            alarmLedger.save(live.distinctBy { it.id })
            return
        }

        Log.i(TAG, "Restoring ${missing.size} session reminder(s)")
        missing.forEach(alarmScheduler::schedule)
        alarmLedger.save(
            (live + missing.map { ScheduledAlarm(it.id, it.triggerAt.toEpochMilli()) })
                .distinctBy { it.id },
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
