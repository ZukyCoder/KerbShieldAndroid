package com.zukydeveloper.kerbshield.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import androidx.core.app.NotificationManagerCompat
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidAlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AlarmScheduler {

    private val alarmManager: AlarmManager? =
        context.getSystemService(AlarmManager::class.java)

    override fun schedule(request: ReminderRequest) {
        val manager = alarmManager ?: return
        val pendingIntent = pendingIntentFor(request.notificationId, request)

        val triggerAtMillis = request.triggerAt.toEpochMilli()
        val canScheduleExact =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

        if (canScheduleExact) {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        } else {
            // Exact alarms are unavailable; reminders may be delayed by Doze (documented risk R1).
            Log.w(TAG, "Exact alarms unavailable; scheduling inexact reminder ${request.id}")
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    override fun cancel(id: String, notificationId: Int) {
        val manager = alarmManager ?: return
        val pendingIntent = pendingIntentFor(notificationId, null)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    override fun cancelDisplayedNotification(notificationId: Int) {
        // Scoped to this session's two ids; never cancelAll().
        NotificationManagerCompat.from(context)
            .cancel(ReminderIds.NOTIFICATION_TAG, notificationId)
    }

    private fun pendingIntentFor(
        notificationId: Int,
        request: ReminderRequest?,
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_PARKING_REMINDER
            if (request != null) {
                putExtra(AlarmReceiver.EXTRA_NOTIFICATION_ID, request.notificationId)
                putExtra(AlarmReceiver.EXTRA_TITLE, request.title)
                putExtra(AlarmReceiver.EXTRA_BODY, request.body)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val TAG = "AlarmScheduler"
        const val ACTION_PARKING_REMINDER = "com.zukydeveloper.kerbshield.action.PARKING_REMINDER"
    }
}
