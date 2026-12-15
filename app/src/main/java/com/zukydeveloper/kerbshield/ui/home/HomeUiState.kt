package com.zukydeveloper.kerbshield.ui.home

import com.zukydeveloper.kerbshield.data.PromptFlags
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionState
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState

data class HomeUiState(
    val session: ParkingSessionState? = null,
    val flags: PromptFlags = PromptFlags(),
    val permission: NotificationPermissionState = NotificationPermissionState.NotDetermined,
    val showPermissionSheet: Boolean = false,
    val showDeniedAlert: Boolean = false,
    val showNoRestrictionAlert: Boolean = false,
)

sealed interface HomeEvent {
    data object OpenActiveSession : HomeEvent
}
