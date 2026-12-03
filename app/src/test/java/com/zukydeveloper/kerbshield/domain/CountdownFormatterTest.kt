package com.zukydeveloper.kerbshield.domain

import java.time.Duration
import java.util.Locale
import java.time.Instant
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CountdownFormatterTest {

    private fun text(seconds: Double): String =
        CountdownFormatter.countdownText(Duration.ofMillis((seconds * 1000).toLong()))

    @Test
    fun `formats every verified iOS case`() {
        assertEquals("00:00", text(0.0))
        assertEquals("00:01", text(1.0))
        assertEquals("00:59", text(59.0))
        assertEquals("01:00", text(60.0))
        assertEquals("09:59", text(599.0))
        assertEquals("10:00", text(600.0))
        assertEquals("59:59", text(3599.0))
        assertEquals("1:00:00", text(3600.0))
        assertEquals("15:00:00", text(54000.0))
        assertEquals("24:00:00", text(86400.0))
    }

    @Test
    fun `partial seconds round up`() {
        assertEquals("00:01", text(0.4))
        assertEquals("01:00", text(59.4))
    }

    @Test
    fun `negative durations clamp to zero`() {
        assertEquals("00:00", text(-5.0))
    }

    @Test
    fun `started at text is null without a date`() {
        assertNull(CountdownFormatter.startedAtText(null))
    }

    @Test
    fun `started at text uses the localized short time`() {
        val instant = Instant.parse("2026-12-02T14:35:00Z")
        val formatted = CountdownFormatter.startedAtText(
            instant,
            ZoneId.of("UTC"),
            Locale.US,
        )
        assertTrue(formatted.orEmpty().contains("2:35"))
    }
}
