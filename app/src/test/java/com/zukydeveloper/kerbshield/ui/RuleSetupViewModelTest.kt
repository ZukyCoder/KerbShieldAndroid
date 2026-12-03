package com.zukydeveloper.kerbshield.ui

import app.cash.turbine.test
import com.zukydeveloper.kerbshield.InMemoryParkingSessionStore
import com.zukydeveloper.kerbshield.MutableClock
import com.zukydeveloper.kerbshield.RecordingSessionReminders
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.Weekday
import com.zukydeveloper.kerbshield.ui.rules.RuleSetupViewModel
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RuleSetupViewModelTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val monday0800 = LocalDateTime.of(2026, 12, 7, 8, 0).atZone(zone).toInstant()

    private lateinit var store: InMemoryParkingSessionStore
    private lateinit var reminders: RecordingSessionReminders
    private lateinit var repository: ParkingSessionRepository
    private lateinit var viewModel: RuleSetupViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        store = InMemoryParkingSessionStore()
        reminders = RecordingSessionReminders()
        repository = ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = store,
            notifier = reminders,
            clock = MutableClock(monday0800, zone),
        )
        viewModel = RuleSetupViewModel(
            repository = repository,
            clock = MutableClock(monday0800, zone),
            zone = zone,
        )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial form has no days and equal times`() {
        val state = viewModel.uiState.value
        assertTrue(state.selectedDays.isEmpty())
        assertEquals(state.startMinutes, state.endMinutes)
        assertEquals(8 * 60, state.startMinutes)
        assertNull(state.validationError)
    }

    @Test
    fun `submitting the initial form reports no selected days`() = runTest {
        viewModel.submit()

        assertEquals(
            ParkingRule.ValidationError.NoSelectedDays,
            viewModel.uiState.value.validationError,
        )
    }

    @Test
    fun `selecting a day clears a no-days error`() = runTest {
        viewModel.submit()
        assertEquals(
            ParkingRule.ValidationError.NoSelectedDays,
            viewModel.uiState.value.validationError,
        )

        viewModel.toggleDay(Weekday.MONDAY)

        assertNull(viewModel.uiState.value.validationError)
    }

    @Test
    fun `submitting with days and equal times reports an empty window`() = runTest {
        viewModel.toggleDay(Weekday.MONDAY)

        viewModel.submit()

        assertEquals(
            ParkingRule.ValidationError.EmptyTimeWindow,
            viewModel.uiState.value.validationError,
        )
    }

    @Test
    fun `changing a time clears only the empty-window error`() = runTest {
        viewModel.toggleDay(Weekday.MONDAY)
        viewModel.submit()

        viewModel.setEndMinutes(10 * 60)

        assertNull(viewModel.uiState.value.validationError)
    }

    @Test
    fun `changing a time keeps a no-days error`() = runTest {
        viewModel.submit()
        assertEquals(
            ParkingRule.ValidationError.NoSelectedDays,
            viewModel.uiState.value.validationError,
        )

        viewModel.setStartMinutes(10 * 60)

        assertEquals(
            ParkingRule.ValidationError.NoSelectedDays,
            viewModel.uiState.value.validationError,
        )
    }

    @Test
    fun `changing days keeps an empty-window error`() = runTest {
        viewModel.toggleDay(Weekday.MONDAY)
        viewModel.submit()
        assertEquals(
            ParkingRule.ValidationError.EmptyTimeWindow,
            viewModel.uiState.value.validationError,
        )

        viewModel.toggleDay(Weekday.TUESDAY)

        assertEquals(
            ParkingRule.ValidationError.EmptyTimeWindow,
            viewModel.uiState.value.validationError,
        )
    }

    @Test
    fun `a valid submit applies the rule and emits saved`() = runTest {
        viewModel.toggleDay(Weekday.MONDAY)
        viewModel.setStartMinutes(9 * 60)
        viewModel.setEndMinutes(10 * 60)

        viewModel.saved.test {
            viewModel.submit()
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        val rule = repository.state.value!!.rule
        assertEquals(setOf(Weekday.MONDAY), rule?.selectedDays)
        assertEquals(9 * 60, rule?.startMinutes)
        assertEquals(10 * 60, rule?.endMinutes)
    }

    @Test
    fun `a rejected submit leaves the previous rule untouched`() = runTest {
        viewModel.toggleDay(Weekday.MONDAY)
        viewModel.setStartMinutes(9 * 60)
        viewModel.setEndMinutes(10 * 60)
        viewModel.submit()
        val applied = repository.state.value!!.rule

        viewModel.toggleDay(Weekday.MONDAY) // no days again
        viewModel.submit()

        assertEquals(applied, repository.state.value!!.rule)
    }
}
