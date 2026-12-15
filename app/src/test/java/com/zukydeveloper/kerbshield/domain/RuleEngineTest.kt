package com.zukydeveloper.kerbshield.domain

import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RuleEngineTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val engine = RuleEngine(zone)

    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute, second).atZone(zone).toInstant()

    private fun weekdayRule() = ParkingRule(
        selectedDays = setOf(
            Weekday.MONDAY,
            Weekday.TUESDAY,
            Weekday.WEDNESDAY,
            Weekday.THURSDAY,
            Weekday.FRIDAY,
        ),
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
    )

    private fun overnightRule(days: Set<Weekday> = setOf(Weekday.MONDAY)) = ParkingRule(
        selectedDays = days,
        startMinutes = 20 * 60,
        endMinutes = 6 * 60,
    )

    @Test
    fun `same-day window uses inclusive start and exclusive end`() {
        val rule = weekdayRule()
        assertTrue(engine.canPark(at(7, 8, 59), rule))
        assertFalse(engine.canPark(at(7, 9, 0), rule))
        assertFalse(engine.canPark(at(7, 9, 0, 59), rule))
        assertFalse(engine.canPark(at(7, 16, 59), rule))
        assertTrue(engine.canPark(at(7, 17, 0), rule))
    }

    @Test
    fun `unselected days are always allowed`() {
        // 2026-12-05 is a Saturday.
        assertTrue(engine.canPark(at(5, 10, 0), weekdayRule()))
    }

    @Test
    fun `overnight window attributes the tail to the previous day`() {
        val rule = overnightRule()
        assertTrue(engine.canPark(at(7, 19, 59), rule)) // Monday before start
        assertFalse(engine.canPark(at(7, 20, 0), rule)) // Monday start
        assertFalse(engine.canPark(at(7, 23, 59), rule))
        assertFalse(engine.canPark(at(8, 2, 0), rule)) // Tuesday tail, Monday selected
        assertFalse(engine.canPark(at(8, 5, 59), rule))
        assertTrue(engine.canPark(at(8, 6, 0), rule)) // end exclusive
        assertTrue(engine.canPark(at(8, 19, 59), rule))
    }

    @Test
    fun `overnight tail is free when the previous day is not selected`() {
        val rule = overnightRule()
        assertTrue(engine.canPark(at(6, 0, 30), rule)) // Sunday tail, Saturday not selected
        assertTrue(engine.canPark(at(7, 0, 30), rule)) // Monday tail, Sunday not selected
    }

    @Test
    fun `friday to monday overnight covers selected previous days`() {
        val rule = overnightRule(
            setOf(Weekday.FRIDAY, Weekday.SATURDAY, Weekday.SUNDAY, Weekday.MONDAY),
        )
        assertFalse(engine.canPark(at(5, 2, 0), rule)) // Saturday tail from Friday
        assertFalse(engine.canPark(at(6, 2, 0), rule)) // Sunday tail from Saturday
    }

    @Test
    fun `invalid rules never restrict`() {
        assertTrue(engine.canPark(at(7, 10, 0), ParkingRule(emptySet(), 540, 1020)))
        assertTrue(
            engine.canPark(
                at(7, 10, 0),
                ParkingRule(setOf(Weekday.MONDAY), 540, 540),
            ),
        )
    }

    @Test
    fun `one minute window is restricted only in that minute`() {
        val rule = ParkingRule(setOf(Weekday.MONDAY), 9 * 60, 9 * 60 + 1)
        assertTrue(engine.canPark(at(7, 8, 59), rule))
        assertFalse(engine.canPark(at(7, 9, 0), rule))
        assertTrue(engine.canPark(at(7, 9, 1), rule))
    }

    @Test
    fun `next restriction start is strictly after now`() {
        val rule = weekdayRule()
        assertEquals(at(7, 9, 0), engine.nextRestrictionStartDate(at(7, 8, 59), rule))
        // At exactly 09:00 the current minute is not "upcoming".
        assertEquals(at(8, 9, 0), engine.nextRestrictionStartDate(at(7, 9, 0), rule))
    }

    @Test
    fun `next restriction start skips unselected days`() {
        val rule = weekdayRule()
        // Friday 18:00 -> Monday 09:00.
        assertEquals(at(7, 9, 0), engine.nextRestrictionStartDate(at(4, 18, 0), rule))
    }

    @Test
    fun `next restriction start is nil without a valid rule`() {
        assertNull(engine.nextRestrictionStartDate(at(7, 8, 0), ParkingRule()))
        assertNull(
            engine.nextRestrictionStartDate(
                at(7, 8, 0),
                ParkingRule(setOf(Weekday.MONDAY), 60, 60),
            ),
        )
    }

    @Test
    fun `next restriction start handles overnight rules`() {
        val rule = overnightRule()
        assertEquals(at(7, 20, 0), engine.nextRestrictionStartDate(at(7, 10, 0), rule))
        // Monday-only rule: the current minute is skipped, so the next start is next Monday.
        assertEquals(at(14, 20, 0), engine.nextRestrictionStartDate(at(7, 20, 0), rule))
    }

    @Test
    fun `next status change while free is the upcoming start`() {
        val rule = weekdayRule()
        assertEquals(at(7, 9, 0), engine.nextStatusChangeDate(at(7, 8, 0), rule))
    }

    @Test
    fun `next status change while restricted is the window end`() {
        val rule = weekdayRule()
        assertEquals(at(7, 17, 0), engine.nextStatusChangeDate(at(7, 10, 0), rule))
    }

    @Test
    fun `next status change for an overnight tail is the end of the window`() {
        assertEquals(at(8, 6, 0), engine.nextStatusChangeDate(at(8, 2, 0), overnightRule()))
    }

    @Test
    fun `status flips exactly at the computed boundary`() {
        val rule = weekdayRule()
        val samples = listOf(
            at(7, 8, 0),
            at(7, 10, 0),
            at(7, 16, 59),
            at(4, 18, 0),
            at(5, 12, 0),
        )
        for (sample in samples) {
            val boundary = engine.nextStatusChangeDate(sample, rule)
            assertNotNull(boundary)
            val before = boundary!!.minusSeconds(1)
            assertTrue(
                engine.canPark(before, rule) != engine.canPark(boundary, rule),
                "expected a flip at $boundary sampled from $sample",
            )
        }
    }
}
