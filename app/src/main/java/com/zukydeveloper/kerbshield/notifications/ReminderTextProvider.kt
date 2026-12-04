package com.zukydeveloper.kerbshield.notifications

import android.content.Context
import com.zukydeveloper.kerbshield.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface ReminderTextProvider {
    fun expiringTitle(): String

    fun expiringBody(): String

    fun expiredTitle(): String

    fun expiredBody(): String

    fun remindersOn(): String

    fun remindersOff(): String

    fun remindersHint(): String
}

class AndroidReminderTextProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReminderTextProvider {
    override fun expiringTitle(): String = context.getString(R.string.notification_title_expiring)
    override fun expiringBody(): String = context.getString(R.string.notification_body_expiring)
    override fun expiredTitle(): String = context.getString(R.string.notification_title_expired)
    override fun expiredBody(): String = context.getString(R.string.notification_body_expired)
    override fun remindersOn(): String = context.getString(R.string.active_session_notifications_on)
    override fun remindersOff(): String = context.getString(R.string.active_session_notifications_off)
    override fun remindersHint(): String = context.getString(R.string.active_session_notifications_hint)
}
