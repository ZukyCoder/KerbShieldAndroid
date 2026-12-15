package com.zukydeveloper.kerbshield.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ScheduledAlarm(
    val id: String,
    val triggerAtMillis: Long,
)

/**
 * Android cannot enumerate pending alarms, so the app keeps a durable ledger to reconcile.
 * Entries whose trigger instant has passed are treated as delivered.
 *
 * The ledger records intent, not existence: a reboot or force-stop clears the OS alarms while
 * these rows survive, so it must never be used as proof that an alarm is still scheduled.
 */
interface ScheduledAlarmLedger {
    suspend fun load(): List<ScheduledAlarm>

    suspend fun save(alarms: List<ScheduledAlarm>)

    /**
     * Deletes ledger rows written by app versions that kept them in the session store.
     *
     * Nothing is lost: the ledger only records intent, and reconciliation recomputes the desired
     * reminders from the session's countdown target. Removing the rows matters because the
     * session store is backed up, while this device-scoped ledger deliberately is not.
     */
    suspend fun purgeLegacy()
}

@Singleton
class DataStoreScheduledAlarmLedger @Inject constructor(
    @ApplicationContext context: Context,
) : ScheduledAlarmLedger {

    private val appContext = context
    private val dataStore = context.scheduledAlarmsDataStore
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): List<ScheduledAlarm> {
        val raw = dataStore.data.first()[AlarmPreferenceKeys.scheduledAlarms] ?: return emptyList()
        return runCatching { json.decodeFromString<List<ScheduledAlarm>>(raw) }.getOrDefault(emptyList())
    }

    override suspend fun save(alarms: List<ScheduledAlarm>) {
        val raw = json.encodeToString(alarms)
        dataStore.edit { it[AlarmPreferenceKeys.scheduledAlarms] = raw }
    }

    override suspend fun purgeLegacy() {
        // No-op when the transform leaves the preferences unchanged, so this is cheap to run on
        // every launch even though only upgraded installs have anything to delete.
        appContext.appDataStore.edit { preferences ->
            if (preferences.contains(LegacyPreferenceKeys.scheduledAlarms)) {
                preferences.remove(LegacyPreferenceKeys.scheduledAlarms)
            }
        }
    }
}
