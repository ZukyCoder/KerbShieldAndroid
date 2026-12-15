package com.zukydeveloper.kerbshield.data

import app.cash.turbine.test
import com.zukydeveloper.kerbshield.InMemoryParkingSessionStore
import com.zukydeveloper.kerbshield.MutableClock
import com.zukydeveloper.kerbshield.RecordingSessionReminders
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionState
import com.zukydeveloper.kerbshield.domain.model.Weekday
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ParkingSessionRepositoryTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val monday0800 = at(7, 8, 0)

    private lateinit var store: InMemoryParkingSessionStore
    private lateinit var reminders: RecordingSessionReminders
    private lateinit var clock: MutableClock
    private lateinit var repository: ParkingSessionRepository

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

    @BeforeEach
    fun setUp() {
        store = InMemoryParkingSessionStore()
        reminders = RecordingSessionReminders()
        clock = MutableClock(monday0800, zone)
        repository = ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = store,
            notifier = reminders,
            clock = clock,
        )
    }

    @Test
    fun `hydration with an empty store starts with no rule and writes nothing`() = runTest {
        repository.hydrate()

        assertEquals(ParkingSessionState(), repository.state.value)
        assertEquals(0, store.saveCount)
    }

    @Test
    fun `hydration restores a future session and recomputes status`() = runTest {
        clock.current = at(7, 8, 30)
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 9, 0),
            sessionStartDate = at(7, 8, 0),
        )

        repository.hydrate()

        val state = repository.state.value!!
        assertTrue(state.isSessionActive)
        assertEquals(true, state.canPark)
        assertEquals(at(7, 9, 0), state.restrictionStartDate)
        assertEquals(Duration.ofMinutes(30), state.restrictionTimeRemaining)
        assertEquals(0, store.saveCount)
    }

    @Test
    fun `hydration discards a session whose target has passed`() = runTest {
        clock.current = at(7, 8, 30)
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 7, 0),
            sessionStartDate = at(7, 6, 0),
        )

        repository.hydrate()

        val state = repository.state.value!!
        assertFalse(state.isSessionActive)
        assertNull(state.restrictionStartDate)
        assertNull(state.sessionStartDate)
        assertEquals(true, state.canPark)
        assertEquals(0, store.saveCount)
    }

    @Test
    fun `hydration without a target keeps the rule but leaves the target unset`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())

        repository.hydrate()

        val state = repository.state.value!!
        assertEquals(weekdayRule(), state.rule)
        assertNull(state.restrictionStartDate)
        assertFalse(state.isSessionActive)
        assertEquals(0, store.saveCount)
    }

    @Test
    fun `hydration recomputes restricted status instead of trusting storage`() = runTest {
        clock.current = at(7, 10, 0)
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())

        repository.hydrate()

        assertEquals(false, repository.state.value!!.canPark)
    }

    @Test
    fun `refresh computes the next target once and persists it`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()

        repository.refreshStatus()

        val state = repository.state.value!!
        assertEquals(true, state.canPark)
        assertEquals(at(7, 9, 0), state.restrictionStartDate)
        assertEquals(Duration.ofHours(1), state.restrictionTimeRemaining)
        assertEquals(1, store.saveCount)

        repository.refreshStatus()
        assertEquals(1, store.saveCount)
    }

    @Test
    fun `refresh never moves a running session target`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val target = repository.state.value!!.restrictionStartDate
        val writesAfterStart = store.saveCount

        clock.current = at(7, 8, 45)
        repository.refreshStatus()

        assertEquals(target, repository.state.value!!.restrictionStartDate)
        assertEquals(writesAfterStart, store.saveCount)
    }

    @Test
    fun `refresh without a rule changes nothing`() = runTest {
        repository.hydrate()

        repository.refreshStatus()

        assertEquals(ParkingSessionState(), repository.state.value)
        assertEquals(0, store.saveCount)
    }

    @Test
    fun `rejected rules mutate nothing`() = runTest {
        repository.hydrate()

        val emptyDays = repository.applyRule(emptySet(), 540, 1020)
        val equalTimes = repository.applyRule(setOf(Weekday.MONDAY), 540, 540)

        assertEquals(ParkingRule.ValidationError.NoSelectedDays, emptyDays)
        assertEquals(ParkingRule.ValidationError.EmptyTimeWindow, equalTimes)
        assertEquals(ParkingSessionState(), repository.state.value)
        assertEquals(0, store.saveCount)
        assertEquals(0, reminders.cancelCount)
    }

    @Test
    fun `applying a valid rule sets the rule status and target`() = runTest {
        repository.hydrate()

        val error = repository.applyRule(weekdayRule().selectedDays, 540, 1020)

        assertNull(error)
        val state = repository.state.value!!
        assertEquals(weekdayRule(), state.rule)
        assertEquals(true, state.canPark)
        assertEquals(at(7, 9, 0), state.restrictionStartDate)
        assertNull(state.sessionStartDate)
        assertEquals(1, store.saveCount)
    }

    @Test
    fun `reapplying the same rule keeps a running session and its reminders`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val target = repository.state.value!!.restrictionStartDate
        val schedules = reminders.scheduleCount

        val error = repository.applyRule(weekdayRule().selectedDays, 540, 1020)

        assertNull(error)
        assertEquals(target, repository.state.value!!.restrictionStartDate)
        assertTrue(repository.state.value!!.isSessionActive)
        assertEquals(schedules, reminders.scheduleCount)
        assertEquals(0, reminders.cancelCount)
    }

    @Test
    fun `a different rule cancels the running session and computes a new target`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()

        val error = repository.applyRule(setOf(Weekday.TUESDAY), 10 * 60, 11 * 60)

        assertNull(error)
        val state = repository.state.value!!
        assertFalse(state.isSessionActive)
        assertNull(state.sessionStartDate)
        assertEquals(at(8, 10, 0), state.restrictionStartDate)
        assertEquals(1, reminders.cancelCount)
    }

    @Test
    fun `a rejected rule leaves a running session untouched`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val before = repository.state.value

        val error = repository.applyRule(emptySet(), 540, 1020)

        assertEquals(ParkingRule.ValidationError.NoSelectedDays, error)
        assertEquals(before, repository.state.value)
        assertEquals(0, reminders.cancelCount)
    }

    @Test
    fun `start parking sets the target and schedules reminders`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()

        val remaining = repository.startParking()

        assertEquals(Duration.ofHours(1), remaining)
        val state = repository.state.value!!
        assertEquals(at(7, 9, 0), state.restrictionStartDate)
        assertEquals(monday0800, state.sessionStartDate)
        assertTrue(state.isSessionActive)
        assertEquals(1, reminders.scheduleCount)
        assertEquals(at(7, 9, 0), reminders.lastTarget)
    }

    @Test
    fun `starting twice resumes without rescheduling`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val target = repository.state.value!!.restrictionStartDate

        clock.current = at(7, 8, 10)
        val remaining = repository.startParking()

        assertEquals(Duration.ofMinutes(50), remaining)
        assertEquals(target, repository.state.value!!.restrictionStartDate)
        assertEquals(1, reminders.scheduleCount)
    }

    @Test
    fun `start parking always recomputes the target from now`() = runTest {
        clock.current = at(7, 10, 0)
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()

        repository.startParking()

        // The current window is already restricted, so the next start is Tuesday 09:00.
        assertEquals(at(8, 9, 0), repository.state.value!!.restrictionStartDate)
    }

    @Test
    fun `start parking without a future restriction returns null`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = ParkingRule())
        repository.hydrate()

        val result = repository.startParking()

        assertNull(result)
        assertFalse(repository.state.value!!.isSessionActive)
        assertEquals(0, reminders.scheduleCount)
    }

    @Test
    fun `clear rule cancels reminders and persists an empty snapshot`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()

        repository.clearRule()

        assertEquals(ParkingSessionState(), repository.state.value)
        assertEquals(1, reminders.cancelCount)
        val saved = store.saved.last()
        assertNull(saved.rule)
        assertNull(saved.restrictionStartDate)
        assertNull(saved.sessionStartDate)
    }

    @Test
    fun `cancel session drops the rule and reminders`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()

        repository.cancelSession()

        assertEquals(ParkingSessionState(), repository.state.value)
        assertEquals(1, reminders.cancelCount)
        assertNull(store.saved.last().rule)
    }

    @Test
    fun `completion keeps the rule and is idempotent`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val writes = store.saveCount

        repository.completeSession()
        val afterFirst = repository.state.value!!

        assertEquals(weekdayRule(), afterFirst.rule)
        assertNull(afterFirst.canPark)
        assertNull(afterFirst.restrictionStartDate)
        assertNull(afterFirst.sessionStartDate)
        assertEquals(writes + 1, store.saveCount)

        repository.completeSession()
        assertEquals(writes + 1, store.saveCount)
    }

    @Test
    fun `countdown ticks never write to the store`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.startParking()
        val writes = store.saveCount

        repository.updateRemaining(Duration.ofSeconds(42))

        assertEquals(Duration.ofSeconds(42), repository.state.value!!.restrictionTimeRemaining)
        assertEquals(writes, store.saveCount)
    }

    @Test
    fun `state emits on mutation`() = runTest {
        repository.hydrate()

        repository.state.test {
            assertEquals(ParkingSessionState(), awaitItem())
            repository.updateRemaining(Duration.ofSeconds(5))
            val emitted = awaitItem()!!
            assertEquals(Duration.ofSeconds(5), emitted.restrictionTimeRemaining)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rehydration is a no-op once hydrated`() = runTest {
        store.snapshot = ParkingSessionSnapshot(rule = weekdayRule())
        repository.hydrate()
        repository.refreshStatus()
        val writes = store.saveCount
        val state = repository.state.value

        repository.hydrate()

        assertNotNull(state)
        assertEquals(state, repository.state.value)
        assertEquals(writes, store.saveCount)
    }
}
