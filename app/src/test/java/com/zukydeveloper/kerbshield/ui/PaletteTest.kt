package com.zukydeveloper.kerbshield.ui

import androidx.compose.ui.graphics.Color
import com.zukydeveloper.kerbshield.ui.theme.AccentForestGreen
import com.zukydeveloper.kerbshield.ui.theme.ParkingAllowedGreen
import com.zukydeveloper.kerbshield.ui.theme.ParkingDeniedRed
import com.zukydeveloper.kerbshield.ui.theme.SignageYellow
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaletteTest {

    private fun channel(value: Int): Double {
        val srgb = value / 255.0
        return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun contrast(first: Long, second: Long): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    @Test
    fun `brand tokens match the iOS asset catalog`() {
        assertEquals(Color(0xFF266A4A), AccentForestGreen)
        assertEquals(Color(0xFF2E7D32), ParkingAllowedGreen)
        assertEquals(Color(0xFFC62828), ParkingDeniedRed)
        assertEquals(Color(0xFFF2C14E), SignageYellow)
    }

    @Test
    fun `card text combinations meet WCAG AA`() {
        assertTrue(contrast(0xFFFFFFFF, 0xFF2E7D32) >= 4.5, "white on allowed green")
        assertTrue(contrast(0xFFFFFFFF, 0xFFC62828) >= 4.5, "white on denied red")
        assertTrue(contrast(0xFF000000, 0xFFF2C14E) >= 4.5, "black on signage yellow")
    }

    @Test
    fun `allowed green is green dominant and denied red is red dominant`() {
        val allowed = 0xFF2E7D32
        val denied = 0xFFC62828
        val allowedR = (allowed shr 16 and 0xFF).toInt()
        val allowedG = (allowed shr 8 and 0xFF).toInt()
        val allowedB = (allowed and 0xFF).toInt()
        val deniedR = (denied shr 16 and 0xFF).toInt()
        val deniedG = (denied shr 8 and 0xFF).toInt()
        val deniedB = (denied and 0xFF).toInt()

        assertTrue(allowedG > allowedR && allowedG > allowedB)
        assertTrue(deniedR > deniedG && deniedR > deniedB)
    }
}
