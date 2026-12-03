package com.zukydeveloper.kerbshield.di

import com.zukydeveloper.kerbshield.data.AppPreferences
import com.zukydeveloper.kerbshield.data.DataStoreAppPreferences
import com.zukydeveloper.kerbshield.data.DataStoreParkingSessionStore
import com.zukydeveloper.kerbshield.data.DataStoreScheduledAlarmLedger
import com.zukydeveloper.kerbshield.data.ParkingSessionStore
import com.zukydeveloper.kerbshield.data.ScheduledAlarmLedger
import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.notifications.AlarmScheduler
import com.zukydeveloper.kerbshield.notifications.AndroidAlarmScheduler
import com.zukydeveloper.kerbshield.notifications.AndroidNotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.AndroidReminderTextProvider
import com.zukydeveloper.kerbshield.notifications.NotificationPermissionManager
import com.zukydeveloper.kerbshield.notifications.ReminderTextProvider
import com.zukydeveloper.kerbshield.notifications.SessionNotifier
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {

    @Binds
    @Singleton
    abstract fun bindParkingSessionStore(impl: DataStoreParkingSessionStore): ParkingSessionStore

    @Binds
    @Singleton
    abstract fun bindAppPreferences(impl: DataStoreAppPreferences): AppPreferences

    @Binds
    @Singleton
    abstract fun bindAlarmLedger(impl: DataStoreScheduledAlarmLedger): ScheduledAlarmLedger

    @Binds
    @Singleton
    abstract fun bindAlarmScheduler(impl: AndroidAlarmScheduler): AlarmScheduler

    @Binds
    @Singleton
    abstract fun bindPermissionManager(
        impl: AndroidNotificationPermissionManager,
    ): NotificationPermissionManager

    @Binds
    @Singleton
    abstract fun bindReminderTextProvider(impl: AndroidReminderTextProvider): ReminderTextProvider

    @Binds
    @Singleton
    abstract fun bindSessionReminders(impl: SessionNotifier): SessionReminderScheduler
}

@Module
@InstallIn(SingletonComponent::class)
object AppProvidesModule {

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    fun provideZoneId(): ZoneId = ZoneId.systemDefault()

    @Provides
    @Singleton
    fun provideRuleEngine(): RuleEngine = RuleEngine()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
