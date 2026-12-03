package com.zukydeveloper.kerbshield.notifications

import com.zukydeveloper.kerbshield.FakeAppPreferences
import com.zukydeveloper.kerbshield.FakePermissionManager
import com.zukydeveloper.kerbshield.FakeReminderTextProvider
import com.zukydeveloper.kerbshield.InMemoryAlarmLedger
import com.zukydeveloper.kerbshield.RecordingAlarmScheduler
import com.zukydeveloper.kerbshield.data.ScheduledAlarm
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SessionNotifierTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val now = LocalDateTime.of(2026, 12, 7, 8, 0).atZone(zone).toInstant()

    private lateinit var alarms: RecordingAlarmScheduler
    private lateinit var ledger: InMemoryAlarmLedger
    private lateinit var permission: FakePermissionManager
    private lateinit var prefs: FakeAppPreferences
    private lateinit var notifier: SessionNotifier

    private fun at(hour: Int, minute: Int, second: Int = 0) =
        LocalDateTime.of(2026, 12, 7, hour, minute, second).atZone(zone).toInstant()

    @BeforeEach
    fun setUp() {
        alarms = RecordingAlarmScheduler()
        ledger = InMemoryAlarmLedger()
        permission = FakePermissionManager(NotificationPermissionState.Authorized)
        prefs = FakeAppPreferences()
        notifier = SessionNotifier(
            alarmScheduler = alarms,
            alarmLedger = ledger,
            permissionManager = permission,
            appPreferences = prefs,
            textProvider = FakeReminderTextProvider(),
            zone = zone,
        )
    }

    @Test
    fun `plans the expiring and expired reminders`() {
        val requests = notifier.planRequests(at(8, 15), now)

        assertEquals(2, requests.size)
        assertEquals(ReminderIds.EXPIRING, requests[0].id)
        assertEquals(ReminderIds.EXPIRING_NOTIFICATION_ID, requests[0].notificationId)
        assertEquals(at(8, 5), requests[0].triggerAt)
        assertEquals("expiring-title", requests[0].title)
        assertEquals("expiring-body", requests[0].body)

        assertEquals(ReminderIds.EXPIRED, requests[1].id)
        assertEquals(ReminderIds.EXPIRED_NOTIFICATION_ID, requests[1].notificationId)
        assertEquals(at(8, 15), requests[1].triggerAt)
        assertEquals("expired-title", requests[1].title)
        assertEquals("expired-body", requests[1].body)

        assertNotEquals(requests[0].title, requests[1].title)
    }

    @Test
    fun `a target exactly ten minutes away schedules only the expiry reminder`() {
        val requests = notifier.planRequests(at(8, 10), now)

        assertEquals(1, requests.size)
        assertEquals(ReminderIds.EXPIRED, requests.single().id)
    }

    @Test
    fun `a target one second beyond ten minutes schedules both reminders`() {
        val requests = notifier.planRequests(at(8, 10, 1), now)

        assertEquals(2, requests.size)
    }

    @Test
    fun `past targets schedule nothing`() {
        assertTrue(notifier.planRequests(at(7, 59), now).isEmpty())
    }

    @Test
    fun `triggers are truncated to the start of the minute`() {
        val requests = notifier.planRequests(at(8, 15, 42), now)

        assertEquals(at(8, 5), requests[0].triggerAt)
        assertEquals(at(8, 15), requests[1].triggerAt)
    }

    @Test
    fun `scheduling cancels the two ids first even when unauthorized`() = runTest {
        permission.state = NotificationPermissionState.Denied

        notifier.scheduleSessionNotifications(at(8, 15), now)

        assertEquals(
            listOf(
                ReminderIds.EXPIRING to ReminderIds.EXPIRING_NOTIFICATION_ID,
                ReminderIds.EXPIRED to ReminderIds.EXPIRED_NOTIFICATION_ID,
            ),
            alarms.cancelled,
        )
        assertTrue(alarms.scheduled.isEmpty())
        assertTrue(ledger.alarms.isEmpty())
    }

    @Test
    fun `scheduling while authorized cancels then schedules both reminders`() = runTest {
        notifier.scheduleSessionNotifications(at(8, 15), now)

        assertEquals(2, alarms.cancelled.size)
        assertEquals(2, alarms.scheduled.size)
        assertEquals(
            listOf(ReminderIds.EXPIRING, ReminderIds.EXPIRED),
            alarms.scheduled.map { it.id },
        )
        assertEquals(
            listOf(
                ScheduledAlarm(ReminderIds.EXPIRING, at(8, 5).toEpochMilli()),
                ScheduledAlarm(ReminderIds.EXPIRED, at(8, 15).toEpochMilli()),
            ),
            ledger.alarms,
        )
    }

    @Test
    fun `cancelling targets only the two session ids`() = runTest {
        ledger.alarms = listOf(ScheduledAlarm(ReminderIds.EXPIRED, at(8, 15).toEpochMilli()))

        notifier.cancelSessionNotifications()

        assertEquals(
            listOf(
                ReminderIds.EXPIRING to ReminderIds.EXPIRING_NOTIFICATION_ID,
                ReminderIds.EXPIRED to ReminderIds.EXPIRED_NOTIFICATION_ID,
            ),
            alarms.cancelled,
        )
        assertEquals(
            listOf(
                ReminderIds.EXPIRING_NOTIFICATION_ID,
                ReminderIds.EXPIRED_NOTIFICATION_ID,
            ),
            alarms.cancelledDisplayed,
        )
        assertTrue(ledger.alarms.isEmpty())
    }

    @Test
    fun `reconciling a null target cancels leftovers`() = runTest {
        notifier.reconcile(null, now)

        assertEquals(2, alarms.cancelled.size)
    }

    @Test
    fun `reconciling a past target cancels leftovers`() = runTest {
        notifier.reconcile(at(7, 0), now)

        assertEquals(2, alarms.cancelled.size)
    }

    @Test
    fun `reconciling while unauthorized adds nothing`() = runTest {
        permission.state = NotificationPermissionState.Denied

        notifier.reconcile(at(8, 15), now)

        assertTrue(alarms.scheduled.isEmpty())
        assertTrue(alarms.cancelled.isEmpty())
    }

    @Test
    fun `reconciling adds only the missing reminder`() = runTest {
        ledger.alarms = listOf(ScheduledAlarm(ReminderIds.EXPIRING, at(8, 5).toEpochMilli()))

        notifier.reconcile(at(8, 15), now)

        assertEquals(listOf(ReminderIds.EXPIRED), alarms.scheduled.map { it.id })
        assertEquals(
            setOf(ReminderIds.EXPIRING, ReminderIds.EXPIRED),
            ledger.alarms.map { it.id }.toSet(),
        )
    }

    @Test
    fun `reconciling with an intact ledger adds nothing when not forced`() = runTest {
        ledger.alarms = listOf(
            ScheduledAlarm(ReminderIds.EXPIRING, at(8, 5).toEpochMilli()),
            ScheduledAlarm(ReminderIds.EXPIRED, at(8, 15).toEpochMilli()),
        )

        notifier.reconcile(at(8, 15), now)

        assertTrue(alarms.scheduled.isEmpty())
        assertTrue(alarms.cancelled.isEmpty())
    }

    @Test
    fun `a forced reconcile reschedules both reminders even when the ledger is intact`() = runTest {
        // Reboot: the OS cleared the alarms, but the DataStore ledger still lists them.
        ledger.alarms = listOf(
            ScheduledAlarm(ReminderIds.EXPIRING, at(8, 5).toEpochMilli()),
            ScheduledAlarm(ReminderIds.EXPIRED, at(8, 15).toEpochMilli()),
        )

        notifier.reconcile(at(8, 15), now, rescheduleAll = true)

        assertEquals(
            listOf(ReminderIds.EXPIRING, ReminderIds.EXPIRED),
            alarms.scheduled.map { it.id },
        )
        assertEquals(at(8, 5), alarms.scheduled[0].triggerAt)
        assertEquals(at(8, 15), alarms.scheduled[1].triggerAt)
        assertTrue(alarms.cancelled.isEmpty(), "a forced pass must not cancel live reminders")
        assertEquals(
            listOf(
                ScheduledAlarm(ReminderIds.EXPIRING, at(8, 5).toEpochMilli()),
                ScheduledAlarm(ReminderIds.EXPIRED, at(8, 15).toEpochMilli()),
            ),
            ledger.alarms,
        )
    }

    @Test
    fun `a forced reconcile still schedules only the desired reminders`() = runTest {
        notifier.reconcile(at(8, 9), now, rescheduleAll = true)

        assertEquals(listOf(ReminderIds.EXPIRED), alarms.scheduled.map { it.id })
    }

    @Test
    fun `a forced reconcile with no active session still cancels leftovers`() = runTest {
        notifier.reconcile(null, now, rescheduleAll = true)

        assertEquals(2, alarms.cancelled.size)
        assertTrue(alarms.scheduled.isEmpty())
    }

    @Test
    fun `a forced reconcile while unauthorized adds nothing`() = runTest {
        permission.state = NotificationPermissionState.Denied

        notifier.reconcile(at(8, 15), now, rescheduleAll = true)

        assertTrue(alarms.scheduled.isEmpty())
        assertTrue(alarms.cancelled.isEmpty())
    }

    @Test
    fun `reconciling within ten minutes schedules only the expiry reminder`() = runTest {
        permission.state = NotificationPermissionState.Authorized

        notifier.reconcile(at(8, 9), now)

        assertEquals(listOf(ReminderIds.EXPIRED), alarms.scheduled.map { it.id })
    }

    @Test
    fun `expired ledger entries are pruned and not treated as pending`() = runTest {
        ledger.alarms = listOf(
            ScheduledAlarm(ReminderIds.EXPIRING, at(7, 0).toEpochMilli()),
        )

        notifier.reconcile(at(8, 15), now)

        assertEquals(listOf(ReminderIds.EXPIRING, ReminderIds.EXPIRED), alarms.scheduled.map { it.id })
    }
}
