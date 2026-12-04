package com.zukydeveloper.kerbshield.data

import com.zukydeveloper.kerbshield.InMemoryAlarmLedger
import com.zukydeveloper.kerbshield.InMemoryParkingSessionStore
import com.zukydeveloper.kerbshield.MutableClock
import com.zukydeveloper.kerbshield.RecordingSessionReminders
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionState
import com.zukydeveloper.kerbshield.domain.model.Weekday
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SessionStartupTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val monday0800 = LocalDateTime.of(2026, 12, 7, 8, 0).atZone(zone).toInstant()

    private lateinit var store: InMemoryParkingSessionStore
    private lateinit var ledger: InMemoryAlarmLedger
    private lateinit var events: MutableList<String>
    private lateinit var reminders: RecordingSessionReminders
    private lateinit var repository: ParkingSessionRepository
    private lateinit var startup: SessionStartup

    private fun at(day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant()

    private fun weekdayRule() = ParkingRule(
        selectedDays = setOf(Weekday.MONDAY, Weekday.TUESDAY, Weekday.WEDNESDAY),
        startMinutes = 9 * 60,
        endMinutes = 17 * 60,
    )

    @BeforeEach
    fun setUp() {
        store = InMemoryParkingSessionStore()
        events = mutableListOf()
        ledger = InMemoryAlarmLedger(events)
        reminders = RecordingSessionReminders(events)
        val clock = MutableClock(monday0800, zone)
        repository = ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = store,
            notifier = reminders,
            clock = clock,
        )
        startup = SessionStartup(repository, reminders, ledger, clock)
    }

    @Test
    fun `startup hydrates before reconciling a running session`() = runTest {
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 9, 0),
            sessionStartDate = at(7, 8, 0),
        )

        startup.run()

        assertTrue(repository.state.value!!.isSessionActive, "state must be hydrated first")
        assertEquals(at(7, 9, 0), reminders.lastReconciledTarget)
        assertEquals(true, reminders.lastForced)
        assertEquals(1, reminders.reconciledCount)
    }

    @Test
    fun `startup always forces a reschedule so reboot or force-stop is repaired`() = runTest {
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 9, 0),
            sessionStartDate = at(7, 8, 0),
        )

        startup.run()

        assertEquals(true, reminders.lastForced)
    }

    @Test
    fun `startup purges the legacy ledger before reconciling`() = runTest {
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 9, 0),
            sessionStartDate = at(7, 8, 0),
        )

        startup.run()

        assertEquals(1, ledger.purgeCount)
        assertEquals(listOf("purge", "reconcile"), events)
    }

    @Test
    fun `startup with no stored state reconciles a null target`() = runTest {
        startup.run()

        assertNull(reminders.lastReconciledTarget)
        assertEquals(true, reminders.lastForced)
        assertEquals(ParkingSessionState(), repository.state.value)
    }

    @Test
    fun `startup is idempotent across repeated launches`() = runTest {
        store.snapshot = ParkingSessionSnapshot(
            rule = weekdayRule(),
            restrictionStartDate = at(7, 9, 0),
            sessionStartDate = at(7, 8, 0),
        )

        startup.run()
        val writesAfterFirst = store.saveCount
        startup.run()

        assertEquals(at(7, 9, 0), reminders.lastReconciledTarget)
        assertEquals(2, reminders.reconciledCount)
        assertEquals(0, reminders.scheduleCount, "startup must reconcile, not schedule directly")
        assertEquals(writesAfterFirst, store.saveCount, "startup must not write on restore")
    }
}
