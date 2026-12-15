package com.zukydeveloper.kerbshield

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zukydeveloper.kerbshield.notifications.AlarmReceiver
import com.zukydeveloper.kerbshield.notifications.AndroidNotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.ReminderIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlarmReceiverTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @Before
    fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @Test
    fun postingACategoryNotificationUsesTheSessionIdAndText() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertEquals(
                PackageManager.PERMISSION_GRANTED,
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
            )
        }
        assertTrue(
            "notifications must be enabled for the test app",
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
        )
        AndroidNotificationPermissionManager(context).ensureChannel()

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_NOTIFICATION_ID, ReminderIds.EXPIRING_NOTIFICATION_ID)
            putExtra(AlarmReceiver.EXTRA_TITLE, "Test expiring")
            putExtra(AlarmReceiver.EXTRA_BODY, "Test body")
        }

        AlarmReceiver().onReceive(context, intent)

        val manager = context.getSystemService(NotificationManager::class.java)
        var posted: android.service.notification.StatusBarNotification? = null
        val deadline = SystemClock.uptimeMillis() + 3_000
        while (posted == null && SystemClock.uptimeMillis() < deadline) {
            posted = manager.activeNotifications.firstOrNull {
                it.id == ReminderIds.EXPIRING_NOTIFICATION_ID
            }
            if (posted == null) SystemClock.sleep(100)
        }
        assertNotNull("expected a posted notification", posted)
        assertEquals(
            "Test expiring",
            posted!!.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString(),
        )
        assertEquals(
            "Test body",
            posted.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString(),
        )

        val channel = manager.getNotificationChannel(
            AndroidNotificationPermissionManager.CHANNEL_ID,
        )
        assertNotNull(channel)
        assertTrue(channel.importance >= NotificationManager.IMPORTANCE_HIGH)

        manager.cancel(ReminderIds.NOTIFICATION_TAG, ReminderIds.EXPIRING_NOTIFICATION_ID)
    }
}
