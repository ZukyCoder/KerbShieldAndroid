package com.zukydeveloper.kerbshield.domain.model

import kotlinx.serialization.Serializable

/**
 * A parking restriction: days plus a minute-of-day window.
 * Minute-of-day is zone-free and matches the iOS `DateComponents(hour:minute:)` semantics.
 */
@Serializable
data class ParkingRule(
    val selectedDays: Set<Weekday> = emptySet(),
    val startMinutes: Int = 0,
    val endMinutes: Int = 0,
) {
    val isOvernight: Boolean get() = startMinutes > endMinutes

    val validationError: ValidationError?
        get() = when {
            selectedDays.isEmpty() -> ValidationError.NoSelectedDays
            startMinutes == endMinutes -> ValidationError.EmptyTimeWindow
            else -> null
        }

    val isValid: Boolean get() = validationError == null

    val startHour: Int get() = startMinutes / 60
    val startMinuteOfHour: Int get() = startMinutes % 60
    val endHour: Int get() = endMinutes / 60
    val endMinuteOfHour: Int get() = endMinutes % 60

    enum class ValidationError { NoSelectedDays, EmptyTimeWindow }
}
