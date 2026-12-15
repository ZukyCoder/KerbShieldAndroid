package com.zukydeveloper.kerbshield.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RuleSetupUiState(
    val selectedDays: Set<Weekday> = emptySet(),
    val startMinutes: Int = 0,
    val endMinutes: Int = 0,
    val validationError: ParkingRule.ValidationError? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class RuleSetupViewModel @Inject constructor(
    private val repository: ParkingSessionRepository,
    clock: Clock,
    zone: ZoneId,
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState(clock, zone))
    val uiState: StateFlow<RuleSetupUiState> = _uiState.asStateFlow()

    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    fun toggleDay(day: Weekday) {
        _uiState.update { state ->
            val days = if (day in state.selectedDays) {
                state.selectedDays - day
            } else {
                state.selectedDays + day
            }
            val error = if (state.validationError == ParkingRule.ValidationError.NoSelectedDays &&
                days.isNotEmpty()
            ) {
                null
            } else {
                state.validationError
            }
            state.copy(selectedDays = days, validationError = error)
        }
    }

    fun setStartMinutes(minutes: Int) {
        _uiState.update {
            it.copy(
                startMinutes = minutes,
                validationError = clearTimeError(it.validationError),
            )
        }
    }

    fun setEndMinutes(minutes: Int) {
        _uiState.update {
            it.copy(
                endMinutes = minutes,
                validationError = clearTimeError(it.validationError),
            )
        }
    }

    fun submit() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val state = _uiState.value
            val error = repository.applyRule(
                selectedDays = state.selectedDays,
                startMinutes = state.startMinutes,
                endMinutes = state.endMinutes,
            )
            if (error != null) {
                _uiState.update { it.copy(validationError = error, isSubmitting = false) }
            } else {
                _saved.send(Unit)
            }
        }
    }

    private fun clearTimeError(
        error: ParkingRule.ValidationError?,
    ): ParkingRule.ValidationError? =
        if (error == ParkingRule.ValidationError.EmptyTimeWindow) null else error

    private companion object {
        fun initialState(clock: Clock, zone: ZoneId): RuleSetupUiState {
            val now = clock.instant().atZone(zone)
            val minutes = now.hour * 60 + now.minute
            // Both pickers default to "now", so an immediate submit fails validation first.
            return RuleSetupUiState(startMinutes = minutes, endMinutes = minutes)
        }
    }
}
