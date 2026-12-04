package com.zukydeveloper.kerbshield.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

internal val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "kerb_shield")

/**
 * Device-scoped alarm records live in their own file so they can be excluded from cloud backup
 * and device transfer without dropping the user's parking rule.
 */
internal val Context.scheduledAlarmsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "scheduled_alarms")

internal object PreferenceKeys {
    val parkingSession = stringPreferencesKey("parkingSession")
    val didAskNotificationPermission = booleanPreferencesKey("didAskNotificationPermission")
    val didShowDeniedNotificationAlert = booleanPreferencesKey("didShowDeniedNotificationAlert")
    val didDismissNotificationPermissionPrompt =
        booleanPreferencesKey("didDismissNotificationPermissionPrompt")
}

internal object AlarmPreferenceKeys {
    val scheduledAlarms = stringPreferencesKey("scheduledAlarms")
}

internal object LegacyPreferenceKeys {
    /**
     * Written by app versions that kept the alarm ledger in the session store. Purged at startup
     * so upgraded installs stop carrying device-scoped ledger rows into backups.
     */
    val scheduledAlarms = stringPreferencesKey("scheduledAlarms")
}
