package com.zukydeveloper.kerbshield

import android.app.Application
import com.zukydeveloper.kerbshield.data.SessionStartup
import com.zukydeveloper.kerbshield.di.ApplicationScope
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class KerbShieldApplication : Application() {

    @Inject
    lateinit var sessionStartup: SessionStartup

    @Inject
    lateinit var permissionManager: NotificationPermissionManager

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        permissionManager.ensureChannel()
        appScope.launch {
            // App start may follow a force-stop, which clears alarms but keeps the ledger.
            sessionStartup.run()
        }
    }
}
