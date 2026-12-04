package com.zukydeveloper.kerbshield.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import com.zukydeveloper.kerbshield.notifications.ReminderTextProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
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
class ActiveSessionViewModel @Inject constructor(
    private val repository: ParkingSessionRepository,
    private val permissionManager: NotificationPermissionManager,
    private val appPreferences: AppPreferences,
    private val textProvider: ReminderTextProvider,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ActiveSessionUiState(reminder = reminderFor(NotificationPermissionState.NotDetermined)),
    )
    val uiState: StateFlow<ActiveSessionUiState> = _uiState.asStateFlow()

    private val _navigateHome = Channel<Unit>(Channel.BUFFERED)
    val navigateHome = _navigateHome.receiveAsFlow()

    private var didFinish = false

    init {
        viewModelScope.launch {
            repository.state.collect { state ->
                _uiState.update { it.copy(sessionStartDate = state?.sessionStartDate) }
            }
        }
        viewModelScope.launch { refreshPermission() }
        viewModelScope.launch { ticker() }
    }

    suspend fun onResume() {
        refreshPermission()
    }

    private suspend fun ticker() {
        refreshRemaining()
        if (completeIfFinished()) return
        while (currentCoroutineContext().isActive) {
            delay(TICK_MILLIS)
            refreshRemaining()
            if (completeIfFinished()) return
        }
    }

    private fun refreshRemaining() {
        val state = repository.state.value ?: return
        val target = state.restrictionStartDate
        val remaining = if (target != null) {
            Duration.between(clock.instant(), target).coerceAtLeast(Duration.ZERO)
        } else {
            state.restrictionTimeRemaining ?: Duration.ZERO
        }
        repository.updateRemaining(remaining)
        _uiState.update {
            it.copy(remaining = remaining, sessionStartDate = state.sessionStartDate)
        }
    }

    private suspend fun completeIfFinished(): Boolean {
        if (_uiState.value.remaining > Duration.ZERO || didFinish) return false
        didFinish = true
        repository.completeSession()
        _navigateHome.send(Unit)
        return true
    }

    private suspend fun refreshPermission() {
        val status = permissionManager.status(appPreferences.flagsOnce().didAsk)
        _uiState.update { it.copy(reminder = reminderFor(status)) }
    }

    fun cancelSession() {
        viewModelScope.launch {
            didFinish = true
            repository.cancelSession()
            _navigateHome.send(Unit)
        }
    }

    private fun reminderFor(status: NotificationPermissionState): ReminderStatus =
        when (status) {
            NotificationPermissionState.Authorized -> ReminderStatus(
                text = textProvider.remindersOn(),
                isOn = true,
                hint = null,
            )

            NotificationPermissionState.Denied -> ReminderStatus(
                text = textProvider.remindersOff(),
                isOn = false,
                hint = textProvider.remindersHint(),
            )

            NotificationPermissionState.NotDetermined -> ReminderStatus(
                text = textProvider.remindersOff(),
                isOn = false,
                hint = null,
            )
        }

    private companion object {
        const val TICK_MILLIS = 1_000L
    }
}
