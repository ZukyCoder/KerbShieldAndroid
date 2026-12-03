package com.zukydeveloper.kerbshield.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class PreferenceKeysTest {

    @Test
    fun `persistence keys keep the iOS names and stay distinct`() {
        val names = listOf(
            PreferenceKeys.parkingSession.name,
            PreferenceKeys.didAskNotificationPermission.name,
            PreferenceKeys.didShowDeniedNotificationAlert.name,
            PreferenceKeys.didDismissNotificationPermissionPrompt.name,
            PreferenceKeys.scheduledAlarms.name,
        )

        assertEquals(
            listOf(
                "parkingSession",
                "didAskNotificationPermission",
                "didShowDeniedNotificationAlert",
                "didDismissNotificationPermissionPrompt",
                "scheduledAlarms",
            ),
            names,
        )
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `prompt flags default to false`() {
        val flags = PromptFlags()
        assertFalse(flags.didAsk)
        assertFalse(flags.didShowDeniedAlert)
        assertFalse(flags.didDismissPrompt)
    }
}
