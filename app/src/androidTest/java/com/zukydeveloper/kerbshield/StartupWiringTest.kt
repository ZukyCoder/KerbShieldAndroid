package com.zukydeveloper.kerbshield

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zukydeveloper.kerbshield.data.AlarmPreferenceKeys
import com.zukydeveloper.kerbshield.data.DataStoreAppPreferences
import com.zukydeveloper.kerbshield.data.DataStoreParkingSessionStore
import com.zukydeveloper.kerbshield.data.DataStoreScheduledAlarmLedger
import com.zukydeveloper.kerbshield.data.LegacyPreferenceKeys
import com.zukydeveloper.kerbshield.data.ParkingSessionRepository
import com.zukydeveloper.kerbshield.data.SessionStartup
import com.zukydeveloper.kerbshield.data.appDataStore
import com.zukydeveloper.kerbshield.data.scheduledAlarmsDataStore
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.Weekday
import com.zukydeveloper.kerbshield.notifications.AndroidAlarmScheduler
import com.zukydeveloper.kerbshield.notifications.AndroidNotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.AndroidReminderTextProvider
import com.zukydeveloper.kerbshield.notifications.BootReceiver
import com.zukydeveloper.kerbshield.notifications.ReminderIds
import com.zukydeveloper.kerbshield.notifications.SessionNotifier
import dagger.hilt.android.EntryPointAccessors
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises the production startup path: the real Hilt graph, the real DataStore files and the
 * real AlarmManager, rather than the test-only abstractions used by the JVM tests.
 */
@RunWith(AndroidJUnit4::class)
class StartupWiringTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @Before
    fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @Test
    fun applicationReceivesInjectedSessionStartup() {
        val application = context.applicationContext as KerbShieldApplication

        // Accessing the lateinit property throws if Hilt did not inject the production shell.
        assertNotNull(application.sessionStartup)
    }

    @Test
    fun bootReceiverCanResolveSessionStartupFromItsEntryPoint() {
        val startup = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BootReceiver.BootEntryPoint::class.java,
        ).sessionStartup()

        assertNotNull(startup)
    }

    @Test
    fun productionStartupPurgesTheLegacyLedgerAndReschedulesReminders() = runBlocking {
        clearStores()

        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val ledger = DataStoreScheduledAlarmLedger(context)
        val notifier = SessionNotifier(
            alarmScheduler = AndroidAlarmScheduler(context),
            alarmLedger = ledger,
            permissionManager = AndroidNotificationPermissionManager(context),
            appPreferences = DataStoreAppPreferences(context),
            textProvider = AndroidReminderTextProvider(context),
            zone = zone,
        )
        val repository = ParkingSessionRepository(
            engine = RuleEngine(zone),
            store = DataStoreParkingSessionStore(context),
            notifier = notifier,
            clock = Clock.systemDefaultZone(),
        )
        val startup = SessionStartup(
            repository = repository,
            reminders = notifier,
            ledger = ledger,
            clock = Clock.systemDefaultZone(),
        )

        val startMinutes = now.atZone(zone).plusHours(2).let { it.hour * 60 + it.minute }
        val endMinutes = now.atZone(zone).plusHours(3).let { it.hour * 60 + it.minute }
        repository.applyRule(Weekday.entries.toSet(), startMinutes, endMinutes, now)
        repository.startParking(now)
        assertTrue("expected a running session", repository.state.value!!.isSessionActive)

        // Simulate a lost ledger plus rows left behind by an older version in the session store.
        ledger.save(emptyList())
        context.appDataStore.edit { prefs ->
            prefs[LegacyPreferenceKeys.scheduledAlarms] = LEGACY_ROWS
        }

        startup.run()

        assertEquals(
            "legacy ledger rows must be purged",
            null,
            context.appDataStore.data.first()[LegacyPreferenceKeys.scheduledAlarms],
        )
        val recorded = context.scheduledAlarmsDataStore.data.first()[AlarmPreferenceKeys.scheduledAlarms]
        assertNotNull("the production reconcile pass must write the ledger", recorded)
        assertTrue(
            "missing expiring reminder in $recorded",
            recorded!!.contains(ReminderIds.EXPIRING),
        )
        assertTrue(
            "missing expired reminder in $recorded",
            recorded.contains(ReminderIds.EXPIRED),
        )

        repository.cancelSession()
        clearStores()
    }

    private suspend fun clearStores() {
        context.appDataStore.edit { it.clear() }
        context.scheduledAlarmsDataStore.edit { it.clear() }
    }

    private companion object {
        const val LEGACY_ROWS =
            """[{"id":"parking_10min","triggerAtMillis":1},{"id":"parking_expired","triggerAtMillis":2}]"""
    }
}
