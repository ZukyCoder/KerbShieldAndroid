package com.zukydeveloper.kerbshield.ui

import com.zukydeveloper.kerbshield.FakeAppPreferences
import com.zukydeveloper.kerbshield.FakePermissionManager
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionState
import com.zukydeveloper.kerbshield.ui.permission.PermissionViewModel
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PermissionViewModelTest {

    @Test
    fun `a denied request is reported as denied and marks the user as asked`() = runTest {
        val preferences = FakeAppPreferences()
        val viewModel = PermissionViewModel(
            permissionManager = FakePermissionManager(NotificationPermissionState.NotDetermined),
            appPreferences = preferences,
        )

        assertEquals(
            NotificationPermissionState.Denied,
            viewModel.completeRequest(granted = false),
        )
        assertEquals(NotificationPermissionState.Denied, viewModel.status.value)
        assertTrue(preferences.flagsOnce().didAsk)
    }

    @Test
    fun `an already-decided status marks the user as asked`() = runTest {
        val preferences = FakeAppPreferences()
        val viewModel = PermissionViewModel(
            permissionManager = FakePermissionManager(NotificationPermissionState.Denied),
            appPreferences = preferences,
        )

        viewModel.refreshStatus()

        assertTrue(preferences.flagsOnce().didAsk)
    }

    @Test
    fun `a granted request refreshes the platform status`() = runTest {
        val permission = FakePermissionManager(NotificationPermissionState.Authorized)
        val viewModel = PermissionViewModel(permission, FakeAppPreferences())

        assertEquals(
            NotificationPermissionState.Authorized,
            viewModel.completeRequest(granted = true),
        )
    }

    @Test
    fun `refresh maps the platform status`() = runTest {
        val viewModel = PermissionViewModel(
            permissionManager = FakePermissionManager(NotificationPermissionState.Denied),
            appPreferences = FakeAppPreferences(),
        )

        assertEquals(NotificationPermissionState.Denied, viewModel.refreshStatus())
    }
}
