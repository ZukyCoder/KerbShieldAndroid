package com.zukydeveloper.kerbshield.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class PromptFlags(
    val didAsk: Boolean = false,
    val didShowDeniedAlert: Boolean = false,
    val didDismissPrompt: Boolean = false,
)

interface AppPreferences {
    val flags: Flow<PromptFlags>

    suspend fun flagsOnce(): PromptFlags

    suspend fun setDidAskNotificationPermission(value: Boolean)

    suspend fun setDidShowDeniedNotificationAlert(value: Boolean)

    suspend fun setDidDismissNotificationPermissionPrompt(value: Boolean)
}

@Singleton
class DataStoreAppPreferences @Inject constructor(
    @ApplicationContext context: Context,
) : AppPreferences {

    private val dataStore = context.appDataStore

    override val flags: Flow<PromptFlags> = dataStore.data.map { it.toPromptFlags() }

    override suspend fun flagsOnce(): PromptFlags = dataStore.data.first().toPromptFlags()

    override suspend fun setDidAskNotificationPermission(value: Boolean) {
        dataStore.edit { it[PreferenceKeys.didAskNotificationPermission] = value }
    }

    override suspend fun setDidShowDeniedNotificationAlert(value: Boolean) {
        dataStore.edit { it[PreferenceKeys.didShowDeniedNotificationAlert] = value }
    }

    override suspend fun setDidDismissNotificationPermissionPrompt(value: Boolean) {
        dataStore.edit { it[PreferenceKeys.didDismissNotificationPermissionPrompt] = value }
    }

    private fun Preferences.toPromptFlags() = PromptFlags(
        didAsk = this[PreferenceKeys.didAskNotificationPermission] ?: false,
        didShowDeniedAlert = this[PreferenceKeys.didShowDeniedNotificationAlert] ?: false,
        didDismissPrompt = this[PreferenceKeys.didDismissNotificationPermissionPrompt] ?: false,
    )
}
