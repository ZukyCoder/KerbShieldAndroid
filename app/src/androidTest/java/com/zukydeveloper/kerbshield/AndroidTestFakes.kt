package com.zukydeveloper.kerbshield

import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.ParkingSessionStore
import com.zukydeveloper.kerbshield.data.PromptFlags
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class AndroidTestStore(var snapshot: ParkingSessionSnapshot? = null) : ParkingSessionStore {
    override suspend fun load(): ParkingSessionSnapshot? = snapshot

    override suspend fun save(snapshot: ParkingSessionSnapshot) {
        this.snapshot = snapshot
    }

    override suspend fun clear() {
        snapshot = null
    }
}

class AndroidTestReminders : SessionReminderScheduler {
    var cancelCount = 0

    override suspend fun scheduleSessionNotifications(restrictionStart: Instant, now: Instant) = Unit

    override suspend fun cancelSessionNotifications() {
        cancelCount++
    }

    override suspend fun reconcile(
        restrictionStart: Instant?,
        now: Instant,
        rescheduleAll: Boolean,
    ) = Unit
}

class AndroidTestPreferences(initial: PromptFlags = PromptFlags()) : AppPreferences {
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

class AndroidTestPermissionManager(
    var state: NotificationPermissionState = NotificationPermissionState.Authorized,
) : NotificationPermissionManager {
    override fun status(didAsk: Boolean): NotificationPermissionState = state

    override fun ensureChannel() = Unit

    override fun openSettings() = Unit
}
