package com.zukydeveloper.kerbshield.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

internal val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "kerb_shield")

internal object PreferenceKeys {
    val parkingSession = stringPreferencesKey("parkingSession")
    val didAskNotificationPermission = booleanPreferencesKey("didAskNotificationPermission")
    val didShowDeniedNotificationAlert = booleanPreferencesKey("didShowDeniedNotificationAlert")
    val didDismissNotificationPermissionPrompt =
        booleanPreferencesKey("didDismissNotificationPermissionPrompt")
    val scheduledAlarms = stringPreferencesKey("scheduledAlarms")
}
