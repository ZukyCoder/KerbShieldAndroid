package com.zukydeveloper.kerbshield.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

interface ParkingSessionStore {
    /** Null when absent or unparseable. */
    suspend fun load(): ParkingSessionSnapshot?

    suspend fun save(snapshot: ParkingSessionSnapshot)

    suspend fun clear()
}

@Singleton
class DataStoreParkingSessionStore @Inject constructor(
    @ApplicationContext context: Context,
) : ParkingSessionStore {

    private val dataStore = context.appDataStore
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun load(): ParkingSessionSnapshot? {
        val raw = dataStore.data.first()[PreferenceKeys.parkingSession] ?: return null
        return runCatching { json.decodeFromString<ParkingSessionSnapshot>(raw) }.getOrNull()
    }

    override suspend fun save(snapshot: ParkingSessionSnapshot) {
        val raw = runCatching { json.encodeToString(snapshot) }.getOrNull() ?: return
        dataStore.edit { it[PreferenceKeys.parkingSession] = raw }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(PreferenceKeys.parkingSession) }
    }
}
