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
}

@Singleton
class DataStoreScheduledAlarmLedger @Inject constructor(
    @ApplicationContext context: Context,
) : ScheduledAlarmLedger {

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
}
