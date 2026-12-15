package com.zukydeveloper.kerbshield.ui.session

import java.time.Duration
import java.time.Instant

data class ReminderStatus(
    val text: String,
    val isOn: Boolean,
    val hint: String?,
)

data class ActiveSessionUiState(
    val remaining: Duration = Duration.ZERO,
    val sessionStartDate: Instant? = null,
    val reminder: ReminderStatus = ReminderStatus("", false, null),
)
