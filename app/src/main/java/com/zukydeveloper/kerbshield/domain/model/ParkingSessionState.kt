package com.zukydeveloper.kerbshield.domain.model

import java.time.Duration
import java.time.Instant

/**
 * `canPark` and `restrictionTimeRemaining` are derived and never persisted.
 */
data class ParkingSessionState(
    val rule: ParkingRule? = null,
    val canPark: Boolean? = null,
    val restrictionStartDate: Instant? = null,
    val restrictionTimeRemaining: Duration? = null,
    val sessionStartDate: Instant? = null,
) {
    val isSessionActive: Boolean
        get() = sessionStartDate != null && restrictionStartDate != null
}
