package com.zukydeveloper.kerbshield

import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.ParkingSessionStore
import com.zukydeveloper.kerbshield.data.PromptFlags
import com.zukydeveloper.kerbshield.data.ScheduledAlarm
import com.zukydeveloper.kerbshield.data.ScheduledAlarmLedger
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.notifications.AlarmScheduler
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import com.zukydeveloper.kerbshield.notifications.ReminderRequest
import com.zukydeveloper.kerbshield.notifications.ReminderTextProvider
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class InMemoryParkingSessionStore(
    var snapshot: ParkingSessionSnapshot? = null,
) : ParkingSessionStore {
    var saveCount = 0
    val saved = mutableListOf<ParkingSessionSnapshot>()

    override suspend fun load(): ParkingSessionSnapshot? = snapshot

    override suspend fun save(snapshot: ParkingSessionSnapshot) {
        saveCount++
        saved += snapshot
        this.snapshot = snapshot
    }

    override suspend fun clear() {
        snapshot = null
    }
}

class RecordingSessionReminders(
    private val events: MutableList<String>? = null,
) : SessionReminderScheduler {
    var scheduleCount = 0
    var cancelCount = 0
    var reconciledCount = 0
    var lastTarget: Instant? = null
    var lastForced: Boolean? = null
    var lastReconciledTarget: Instant? = null

    override suspend fun scheduleSessionNotifications(restrictionStart: Instant, now: Instant) {
        scheduleCount++
        lastTarget = restrictionStart
    }

    override suspend fun cancelSessionNotifications() {
        cancelCount++
    }

    override suspend fun reconcile(
        restrictionStart: Instant?,
        now: Instant,
        rescheduleAll: Boolean,
    ) {
        reconciledCount++
        lastForced = rescheduleAll
        lastReconciledTarget = restrictionStart
        events?.add("reconcile")
    }
}

class RecordingAlarmScheduler : AlarmScheduler {
    val scheduled = mutableListOf<ReminderRequest>()
    val cancelled = mutableListOf<Pair<String, Int>>()

    override fun schedule(request: ReminderRequest) {
        scheduled += request
    }

    override fun cancel(id: String, notificationId: Int) {
        cancelled += id to notificationId
    }

    val cancelledDisplayed = mutableListOf<Int>()

    override fun cancelDisplayedNotification(notificationId: Int) {
        cancelledDisplayed += notificationId
    }
}

class InMemoryAlarmLedger(
    private val events: MutableList<String>? = null,
) : ScheduledAlarmLedger {
    var alarms: List<ScheduledAlarm> = emptyList()
    var saveCount = 0
    var purgeCount = 0

    override suspend fun load(): List<ScheduledAlarm> = alarms

    override suspend fun save(alarms: List<ScheduledAlarm>) {
        saveCount++
        events?.add("save")
        this.alarms = alarms
    }

    override suspend fun purgeLegacy() {
        purgeCount++
        events?.add("purge")
    }
}

class FakePermissionManager(
    var state: NotificationPermissionState = NotificationPermissionState.Authorized,
) : NotificationPermissionManager {
    override fun status(didAsk: Boolean): NotificationPermissionState = state

    override fun ensureChannel() = Unit

    override fun openSettings() = Unit
}

class FakeAppPreferences(
    initial: PromptFlags = PromptFlags(),
) : AppPreferences {
    private val state = MutableStateFlow(initial)
    override val flags: Flow<PromptFlags> = state

    override suspend fun flagsOnce(): PromptFlags = state.value

    override suspend fun setDidAskNotificationPermission(value: Boolean) {
        state.value = state.value.copy(didAsk = value)
    }

    override suspend fun setDidShowDeniedNotificationAlert(value: Boolean) {
        state.value = state.value.copy(didShowDeniedAlert = value)
    }

    override suspend fun setDidDismissNotificationPermissionPrompt(value: Boolean) {
        state.value = state.value.copy(didDismissPrompt = value)
    }
}

class FakeReminderTextProvider : ReminderTextProvider {
    override fun expiringTitle(): String = "expiring-title"
    override fun expiringBody(): String = "expiring-body"
    override fun expiredTitle(): String = "expired-title"
    override fun expiredBody(): String = "expired-body"
    override fun remindersOn(): String = "on"
    override fun remindersOff(): String = "off"
    override fun remindersHint(): String = "hint"
}

class MutableClock(
    var current: Instant,
    private val zone: ZoneId,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(current, zone)

    override fun instant(): Instant = current
}
