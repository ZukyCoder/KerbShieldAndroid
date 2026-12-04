package com.zukydeveloper.kerbshield.domain

import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Pure status/countdown computations. All status comparisons are minute-resolution and use the
 * device time zone at evaluation time. Do not change the boundary semantics: start is inclusive,
 * end is exclusive, and "next start" is strictly after now.
 */
class RuleEngine(
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
) {
    constructor(zone: ZoneId) : this({ zone })

    // Resolved per call so a timezone change is picked up while the process stays alive.
    private val zone: ZoneId get() = zoneProvider()

    fun canPark(now: Instant, rule: ParkingRule): Boolean {
        val zoned = now.atZone(zone)
        val currentMinutes = zoned.hour * 60 + zoned.minute

        if (!rule.isValid) return true

        if (rule.isOvernight && currentMinutes < rule.endMinutes) {
            val previous = Weekday.from(zoned.minusDays(1).dayOfWeek)
            return !rule.selectedDays.contains(previous)
        }

        if (!rule.selectedDays.contains(Weekday.from(zoned.dayOfWeek))) return true

        if (rule.isOvernight) return currentMinutes < rule.startMinutes

        return !isWithinRestrictedTimes(currentMinutes, rule.startMinutes, rule.endMinutes)
    }

    fun isWithinRestrictedTimes(
        currentMinutes: Int,
        startMinutes: Int,
        endMinutes: Int,
    ): Boolean = if (startMinutes <= endMinutes) {
        currentMinutes in startMinutes until endMinutes
    } else {
        currentMinutes >= startMinutes || currentMinutes < endMinutes
    }

    fun nextRestrictionStartDate(now: Instant, rule: ParkingRule): Instant? {
        if (!rule.isValid) return null
        val today = now.atZone(zone).toLocalDate()
        for (offset in 0..14) {
            val day = today.plusDays(offset.toLong())
            if (!rule.selectedDays.contains(Weekday.from(day.dayOfWeek))) continue
            val candidate = day.atTime(rule.startHour, rule.startMinuteOfHour)
                .atZone(zone)
                .toInstant()
            if (candidate > now) return candidate
        }
        return null
    }

    fun timeUntilNextRestrictionStart(now: Instant, rule: ParkingRule): Duration? =
        nextRestrictionStartDate(now, rule)?.let { Duration.between(now, it) }

    fun nextStatusChangeDate(now: Instant, rule: ParkingRule): Instant? {
        val nextStart = nextRestrictionStartDate(now, rule) ?: return null
        if (canPark(now, rule)) return nextStart

        val today = now.atZone(zone).toLocalDate()
        for (offset in 0..2) {
            val day = today.plusDays(offset.toLong())
            val end = day.atTime(rule.endHour, rule.endMinuteOfHour).atZone(zone).toInstant()
            if (end > now) return minOf(end, nextStart)
        }
        return nextStart
    }
}
