package com.zukydeveloper.kerbshield.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zukydeveloper.kerbshield.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class NotificationPermissionState { NotDetermined, Denied, Authorized }

interface NotificationPermissionManager {
    fun status(didAsk: Boolean): NotificationPermissionState

    fun ensureChannel()

    fun openSettings()
}

@Singleton
class AndroidNotificationPermissionManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : NotificationPermissionManager {

    override fun status(didAsk: Boolean): NotificationPermissionState {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        // On API 33+ areNotificationsEnabled() is false before POST_NOTIFICATIONS is granted,
        // so the runtime permission must be checked first. Android has no "not determined"
        // state; before the first ask the permission is simply absent.
        if (!runtimeGranted) {
            return if (didAsk) {
                NotificationPermissionState.Denied
            } else {
                NotificationPermissionState.NotDetermined
            }
        }

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return NotificationPermissionState.Denied
        }

        return NotificationPermissionState.Authorized
    }

    override fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    override fun openSettings() {
        val notificationSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(notificationSettings)
        } catch (exception: ActivityNotFoundException) {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "parking_reminders"
    }
}
