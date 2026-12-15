package com.zukydeveloper.kerbshield.domain

import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ParkingRuleTest {

    @Test
    fun `empty day set is rejected`() {
        val rule = ParkingRule(emptySet(), 540, 1020)
        assertEquals(ParkingRule.ValidationError.NoSelectedDays, rule.validationError)
        assertFalse(rule.isValid)
    }

    @Test
    fun `equal start and end is rejected including midnight to midnight`() {
        assertEquals(
            ParkingRule.ValidationError.EmptyTimeWindow,
            ParkingRule(setOf(Weekday.MONDAY), 540, 540).validationError,
        )
        assertEquals(
            ParkingRule.ValidationError.EmptyTimeWindow,
            ParkingRule(setOf(Weekday.MONDAY), 0, 0).validationError,
        )
    }

    @Test
    fun `one minute window is valid`() {
        val rule = ParkingRule(setOf(Weekday.MONDAY), 540, 541)
        assertNull(rule.validationError)
        assertTrue(rule.isValid)
    }

    @Test
    fun `derived values mirror the rule`() {
        val rule = ParkingRule(setOf(Weekday.MONDAY), 9 * 60 + 15, 6 * 60 + 5)
        assertEquals(555, rule.startMinutes)
        assertEquals(365, rule.endMinutes)
        assertEquals(9, rule.startHour)
        assertEquals(15, rule.startMinuteOfHour)
        assertEquals(6, rule.endHour)
        assertEquals(5, rule.endMinuteOfHour)
        assertTrue(rule.isOvernight)
    }

    @Test
    fun `default rule is invalid`() {
        assertEquals(ParkingRule.ValidationError.NoSelectedDays, ParkingRule().validationError)
    }

    @Test
    fun `weekday raw values match iOS calendar numbering`() {
        assertEquals(1, Weekday.SUNDAY.calendarValue)
        assertEquals(2, Weekday.MONDAY.calendarValue)
        assertEquals(7, Weekday.SATURDAY.calendarValue)
        assertEquals(Weekday.MONDAY, Weekday.fromCalendarValue(2))
        assertNull(Weekday.fromCalendarValue(8))
        assertEquals(
            listOf(
                Weekday.SUNDAY,
                Weekday.MONDAY,
                Weekday.TUESDAY,
                Weekday.WEDNESDAY,
                Weekday.THURSDAY,
                Weekday.FRIDAY,
                Weekday.SATURDAY,
            ),
            Weekday.entries,
        )
    }
}
