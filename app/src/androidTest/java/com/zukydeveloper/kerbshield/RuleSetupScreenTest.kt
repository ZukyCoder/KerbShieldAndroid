package com.zukydeveloper.kerbshield

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zukydeveloper.kerbshield.data.ParkingSessionStore
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import com.zukydeveloper.kerbshield.ui.rules.RuleSetupScreen
import com.zukydeveloper.kerbshield.ui.rules.RuleSetupViewModel
import com.zukydeveloper.kerbshield.ui.theme.KerbShieldTheme
import java.time.Clock
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RuleSetupScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val zone = ZoneId.systemDefault()

    private fun viewModel(): RuleSetupViewModel {
        val store = object : ParkingSessionStore {
            var snapshot: ParkingSessionSnapshot? = null
            override suspend fun load(): ParkingSessionSnapshot? = snapshot
            override suspend fun save(snapshot: ParkingSessionSnapshot) {
                this.snapshot = snapshot
            }

            override suspend fun clear() {
                snapshot = null
            }
        }
        val reminders = object : SessionReminderScheduler {
            override suspend fun scheduleSessionNotifications(
                restrictionStart: java.time.Instant,
                now: java.time.Instant,
            ) = Unit

            override suspend fun cancelSessionNotifications() = Unit

            override suspend fun reconcile(
                restrictionStart: java.time.Instant?,
                now: java.time.Instant,
                rescheduleAll: Boolean,
            ) = Unit
        }
        val repository = com.zukydeveloper.kerbshield.data.ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = store,
            notifier = reminders,
            clock = Clock.systemDefaultZone(),
        )
        return RuleSetupViewModel(repository, Clock.systemDefaultZone(), zone)
    }

    @Test
    fun initialSubmitReportsNoSelectedDays() {
        composeRule.setContent {
            KerbShieldTheme {
                RuleSetupScreen(onBack = {}, onSaved = {}, viewModel = viewModel())
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.rule_setup_review_button))
            .performClick()

        composeRule.onNodeWithText(context.getString(R.string.rule_setup_error_no_days))
            .assertIsDisplayed()
    }

    @Test
    fun selectingADayClearsTheNoDaysError() {
        composeRule.setContent {
            KerbShieldTheme {
                RuleSetupScreen(onBack = {}, onSaved = {}, viewModel = viewModel())
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.rule_setup_review_button))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.rule_setup_error_no_days))
            .assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.weekday_monday)).performClick()

        composeRule.onNodeWithText(context.getString(R.string.rule_setup_error_no_days))
            .assertDoesNotExist()
    }

    @Test
    fun equalTimesReportTheEmptyWindowError() {
        composeRule.setContent {
            KerbShieldTheme {
                RuleSetupScreen(onBack = {}, onSaved = {}, viewModel = viewModel())
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.weekday_monday)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.rule_setup_review_button))
            .performClick()

        composeRule.onNodeWithText(context.getString(R.string.rule_setup_error_same_time))
            .assertIsDisplayed()
    }
}
