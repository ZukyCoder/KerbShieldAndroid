package com.zukydeveloper.kerbshield

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherIconTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun render(resId: Int, size: Int = 432): Bitmap {
        val drawable = ContextCompat.getDrawable(context, resId)
        assertNotNull("missing drawable", drawable)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable!!.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    @Test
    fun launcherIconsAreAdaptive() {
        assertTrue(
            "ic_launcher must be adaptive on minSdk 26",
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher) is AdaptiveIconDrawable,
        )
        assertTrue(
            "ic_launcher_round must be adaptive on minSdk 26",
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round) is AdaptiveIconDrawable,
        )
    }

    @Test
    fun adaptiveIconDrawsGreenFieldAndWhiteShield() {
        // AdaptiveIconDrawable is not Parcelable-free in tests, so verify by inflating and drawing.
        val bitmap = render(R.mipmap.ic_launcher)
        var white = 0
        var green = 0
        for (y in 0 until bitmap.height step 2) {
            for (x in 0 until bitmap.width step 2) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                if (r > 235 && g > 235 && b > 235) white++
                if (g in 20..120 && r < 60 && b < 80 && g > r && g > b) green++
            }
        }

        assertTrue("expected the green brand field, found $green px", green > 10_000)
        assertTrue("expected white shield ink, found $white px", white > 500)
    }

    @Test
    fun legacyRoundIconIsClippedToACircle() {
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        drawable!!.setBounds(0, 0, 192, 192)
        drawable.draw(canvas)

        assertEquals(0, Color.alpha(bitmap.getPixel(2, 2)))
        assertEquals(0, Color.alpha(bitmap.getPixel(189, 189)))
        assertEquals(
            "the circle must be opaque at its centre",
            255,
            Color.alpha(bitmap.getPixel(96, 96)),
        )
    }

    @Test
    fun legacyIconHasNoWhiteHairlineFrame() {
        val bitmap = render(R.mipmap.ic_launcher_foreground, 108)
        // The foreground layer must be transparent outside the ink.
        assertEquals(0, Color.alpha(bitmap.getPixel(0, 0)))
        assertEquals(0, Color.alpha(bitmap.getPixel(107, 107)))
    }
}
