package com.zukydeveloper.kerbshield.ui.permission

import androidx.lifecycle.ViewModel
import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PermissionViewModel @Inject constructor(
    private val permissionManager: NotificationPermissionManager,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val _status = MutableStateFlow(NotificationPermissionState.NotDetermined)
    val status: StateFlow<NotificationPermissionState> = _status.asStateFlow()

    private val _isRequesting = MutableStateFlow(false)
    val isRequesting: StateFlow<Boolean> = _isRequesting.asStateFlow()

    suspend fun refreshStatus(): NotificationPermissionState {
        val resolved = permissionManager.status(appPreferences.flagsOnce().didAsk)
        // Any already-decided status means the user has been asked (mirrors PermissionView).
        if (resolved != NotificationPermissionState.NotDetermined) {
            appPreferences.setDidAskNotificationPermission(true)
        }
        _status.value = resolved
        return resolved
    }

    fun setRequesting(value: Boolean) {
        _isRequesting.value = value
    }

    suspend fun completeRequest(granted: Boolean): NotificationPermissionState {
        _isRequesting.value = false
        // Persist the decision before any lifecycle refresh can observe a notDetermined state.
        appPreferences.setDidAskNotificationPermission(true)
        if (!granted) {
            _status.value = NotificationPermissionState.Denied
            return NotificationPermissionState.Denied
        }
        return refreshStatus()
    }

    fun openSettings() {
        permissionManager.openSettings()
    }
}
