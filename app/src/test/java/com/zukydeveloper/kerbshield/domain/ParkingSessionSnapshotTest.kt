package com.zukydeveloper.kerbshield.domain

import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.domain.model.Weekday
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ParkingSessionSnapshotTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `snapshot round-trips rule and instants`() {
        val snapshot = ParkingSessionSnapshot(
            rule = ParkingRule(
                selectedDays = setOf(Weekday.MONDAY, Weekday.FRIDAY),
                startMinutes = 9 * 60,
                endMinutes = 17 * 60,
            ),
            restrictionStartDate = Instant.parse("2026-12-07T08:00:00Z"),
            sessionStartDate = Instant.parse("2026-12-07T07:00:00Z"),
        )

        val encoded = json.encodeToString(snapshot)
        val decoded = json.decodeFromString<ParkingSessionSnapshot>(encoded)

        assertEquals(snapshot, decoded)
    }

    @Test
    fun `cleared snapshot round-trips with nulls`() {
        val decoded = json.decodeFromString<ParkingSessionSnapshot>(
            json.encodeToString(ParkingSessionSnapshot()),
        )

        assertNull(decoded.rule)
        assertNull(decoded.restrictionStartDate)
        assertNull(decoded.sessionStartDate)
    }

    @Test
    fun `corrupt json is rejected so it can be treated as absent`() {
        val result = runCatching {
            json.decodeFromString<ParkingSessionSnapshot>("{not json")
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun `rule days persist with the iOS calendar values`() {
        val encoded = json.encodeToString(ParkingRule(setOf(Weekday.SUNDAY), 60, 120))

        assertTrue(
            encoded.contains("\"selectedDays\":[1]"),
            "Sunday must serialize as 1, was: $encoded",
        )
        assertTrue(encoded.contains("\"startMinutes\":60"), encoded)
        val decoded = json.decodeFromString<ParkingRule>(encoded)
        assertEquals(setOf(Weekday.SUNDAY), decoded.selectedDays)
    }
}
