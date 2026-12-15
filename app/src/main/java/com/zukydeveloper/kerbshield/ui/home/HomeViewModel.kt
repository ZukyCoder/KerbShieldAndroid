package com.zukydeveloper.kerbshield.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ParkingSessionRepository,
    private val permissionManager: NotificationPermissionManager,
    private val appPreferences: AppPreferences,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var refreshedAfterHydration = false

    init {
        viewModelScope.launch {
            repository.state.collect { session ->
                _uiState.update { it.copy(session = session) }
                // Restore leaves the target unset; refresh once data is available so the Start
                // button enables immediately instead of waiting for the first loop iteration.
                if (session != null && !refreshedAfterHydration) {
                    refreshedAfterHydration = true
                    repository.refreshStatus()
                }
            }
        }
        viewModelScope.launch {
            appPreferences.flags.collect { flags ->
                _uiState.update { it.copy(flags = flags) }
            }
        }
    }

    /**
     * Refreshes at the next status boundary, capped at 30 s so clock/timezone changes are picked
     * up even when the next boundary is far away.
     */
    suspend fun runRefreshLoop() {
        while (currentCoroutineContext().isActive) {
            repository.refreshStatus()
            val untilChange = repository.timeUntilNextStatusChange()?.toMillis()
            val sleep = (untilChange ?: MAX_SLEEP_MILLIS).coerceIn(MIN_SLEEP_MILLIS, MAX_SLEEP_MILLIS)
            delay(sleep)
        }
    }

    suspend fun onResume() {
        repository.refreshStatus()
        refreshPermissionAndPrompt()
    }

    private suspend fun refreshPermissionAndPrompt() {
        val flags = appPreferences.flagsOnce()
        val status = permissionManager.status(flags.didAsk)
        _uiState.update { it.copy(permission = status) }

        if (!flags.didAsk && !flags.didDismissPrompt &&
            status == NotificationPermissionState.NotDetermined &&
            !_uiState.value.showPermissionSheet
        ) {
            _uiState.update { it.copy(showPermissionSheet = true) }
        }

        when {
            status == NotificationPermissionState.Denied && !flags.didShowDeniedAlert -> {
                appPreferences.setDidShowDeniedNotificationAlert(true)
                _uiState.update { it.copy(showDeniedAlert = true) }
            }

            status == NotificationPermissionState.Authorized && flags.didShowDeniedAlert -> {
                appPreferences.setDidShowDeniedNotificationAlert(false)
            }
        }
    }

    fun startParking() {
        viewModelScope.launch {
            repository.refreshStatus()
            val state = repository.state.value
            // Silent no-op if the status flipped to restricted between frames.
            if (state?.canPark != true) return@launch

            val remaining = repository.startParking(clock.instant())
            if (remaining == null) {
                _uiState.update { it.copy(showNoRestrictionAlert = true) }
            } else {
                _events.send(HomeEvent.OpenActiveSession)
            }
        }
    }

    fun resumeSession() {
        viewModelScope.launch { _events.send(HomeEvent.OpenActiveSession) }
    }

    fun clearRule() {
        viewModelScope.launch { repository.clearRule() }
    }

    fun onPermissionDecision(status: NotificationPermissionState) {
        viewModelScope.launch {
            appPreferences.setDidAskNotificationPermission(true)
            if (status == NotificationPermissionState.Denied) {
                appPreferences.setDidShowDeniedNotificationAlert(true)
            } else if (status == NotificationPermissionState.Authorized) {
                appPreferences.setDidShowDeniedNotificationAlert(false)
            }
            _uiState.update { it.copy(permission = status) }
        }
    }

    fun onPermissionDismissed() {
        viewModelScope.launch {
            appPreferences.setDidDismissNotificationPermissionPrompt(true)
            _uiState.update { it.copy(showPermissionSheet = false) }
        }
    }

    fun onPermissionClosed() {
        _uiState.update { it.copy(showPermissionSheet = false) }
    }

    fun dismissDeniedAlert() {
        _uiState.update { it.copy(showDeniedAlert = false) }
    }

    fun dismissNoRestrictionAlert() {
        _uiState.update { it.copy(showNoRestrictionAlert = false) }
    }

    fun openSettings() {
        permissionManager.openSettings()
    }

    private companion object {
        const val MIN_SLEEP_MILLIS = 1_000L
        const val MAX_SLEEP_MILLIS = 30_000L
    }
}
