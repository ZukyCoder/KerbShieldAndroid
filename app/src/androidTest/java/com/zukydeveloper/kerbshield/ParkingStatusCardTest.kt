package com.zukydeveloper.kerbshield

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zukydeveloper.kerbshield.ui.components.ParkingStatusCard
import com.zukydeveloper.kerbshield.ui.theme.KerbShieldTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.unit.dp

@RunWith(AndroidJUnit4::class)
class ParkingStatusCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun showsCheckTheSignsWhenStatusIsUnknown() {
        composeRule.setContent {
            KerbShieldTheme {
                ParkingStatusCard(canPark = null, height = 200.dp, iconSize = 48.dp)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_check_signs))
            .assertIsDisplayed()
    }

    @Test
    fun showsYouCanParkWhenAllowed() {
        composeRule.setContent {
            KerbShieldTheme {
                ParkingStatusCard(canPark = true, height = 200.dp, iconSize = 48.dp)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_can_park))
            .assertIsDisplayed()
    }

    @Test
    fun showsDoNotParkWhenRestricted() {
        composeRule.setContent {
            KerbShieldTheme {
                ParkingStatusCard(canPark = false, height = 200.dp, iconSize = 48.dp)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_do_not_park))
            .assertIsDisplayed()
    }
}
