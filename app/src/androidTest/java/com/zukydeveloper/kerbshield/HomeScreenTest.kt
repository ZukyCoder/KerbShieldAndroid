package com.zukydeveloper.kerbshield

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.data.PromptFlags
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.domain.model.Weekday
import com.zukydeveloper.kerbshield.ui.home.HomeScreen
import com.zukydeveloper.kerbshield.ui.home.HomeViewModel
import com.zukydeveloper.kerbshield.ui.theme.KerbShieldTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val zone = ZoneId.of("Europe/Madrid")

    private fun at(day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant()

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

    private fun viewModel(
        now: Instant,
        snapshot: ParkingSessionSnapshot?,
    ): Pair<HomeViewModel, ParkingSessionRepository> {
        val repository = ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = AndroidTestStore(snapshot),
            notifier = AndroidTestReminders(),
            clock = Clock.fixed(now, zone),
        )
        runBlocking { repository.hydrate() }
        val viewModel = HomeViewModel(
            repository = repository,
            permissionManager = AndroidTestPermissionManager(),
            appPreferences = AndroidTestPreferences(PromptFlags(didAsk = true)),
            clock = Clock.fixed(now, zone),
        )
        return viewModel to repository
    }

    @Test
    fun noRuleShowsCheckTheSignsAndDisablesStart() {
        val (viewModel, _) = viewModel(at(7, 8, 0), null)
        composeRule.setContent {
            KerbShieldTheme {
                HomeScreen(onCheckRules = {}, onOpenActiveSession = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_check_signs))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.button_start))
            .assertIsNotEnabled()
        composeRule.onNodeWithText(context.getString(R.string.button_clear_rule))
            .assertDoesNotExist()
    }

    @Test
    fun allowedRuleShowsCanParkAndEnablesStart() {
        val (viewModel, _) = viewModel(
            at(7, 8, 0),
            ParkingSessionSnapshot(rule = weekdayRule()),
        )
        composeRule.setContent {
            KerbShieldTheme {
                HomeScreen(onCheckRules = {}, onOpenActiveSession = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_can_park))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.button_start))
            .assertIsEnabled()
        composeRule.onNodeWithText(context.getString(R.string.button_clear_rule))
            .assertIsDisplayed()
    }

    @Test
    fun restrictedRuleShowsDoNotParkAndDisablesStart() {
        val (viewModel, _) = viewModel(
            at(7, 10, 0),
            ParkingSessionSnapshot(rule = weekdayRule()),
        )
        composeRule.setContent {
            KerbShieldTheme {
                HomeScreen(onCheckRules = {}, onOpenActiveSession = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.status_do_not_park))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.button_start))
            .assertIsNotEnabled()
    }

    @Test
    fun runningSessionShowsResumeInsteadOfStart() {
        val (viewModel, _) = viewModel(
            at(7, 8, 0),
            ParkingSessionSnapshot(
                rule = weekdayRule(),
                restrictionStartDate = at(7, 9, 0),
                sessionStartDate = at(7, 8, 0),
            ),
        )
        composeRule.setContent {
            KerbShieldTheme {
                HomeScreen(onCheckRules = {}, onOpenActiveSession = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.button_resume))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.button_start))
            .assertDoesNotExist()
    }

    @Test
    fun clearingTheRuleReturnsToCheckTheSigns() {
        val (viewModel, repository) = viewModel(
            at(7, 8, 0),
            ParkingSessionSnapshot(rule = weekdayRule()),
        )
        composeRule.setContent {
            KerbShieldTheme {
                HomeScreen(onCheckRules = {}, onOpenActiveSession = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.button_clear_rule)).performClick()

        composeRule.waitUntil(2_000) { repository.state.value?.rule == null }
        composeRule.onNodeWithText(context.getString(R.string.status_check_signs))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.button_clear_rule))
            .assertDoesNotExist()
    }
}
