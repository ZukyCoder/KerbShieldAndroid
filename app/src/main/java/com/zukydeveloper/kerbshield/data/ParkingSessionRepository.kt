package com.zukydeveloper.kerbshield.data

import com.zukydeveloper.kerbshield.domain.RuleEngine
import com.zukydeveloper.kerbshield.domain.model.ParkingRule
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionSnapshot
import com.zukydeveloper.kerbshield.domain.model.ParkingSessionState
import com.zukydeveloper.kerbshield.domain.model.Weekday
import com.zukydeveloper.kerbshield.notifications.SessionReminderScheduler
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The single source of truth for rule/session state. Every screen observes [state] and mutates
 * through these methods so the shared-state model of the iOS app is preserved.
 *
 * Persistence rules: only rule, restrictionStartDate and sessionStartDate changes write to the
 * store. Countdown ticks never write and hydration never writes back.
 */
@Singleton
class ParkingSessionRepository @Inject constructor(
    private val engine: RuleEngine,
    private val store: ParkingSessionStore,
    private val notifier: SessionReminderScheduler,
    private val clock: Clock,
) {
    private val _state = MutableStateFlow<ParkingSessionState?>(null)
    val state: StateFlow<ParkingSessionState?> = _state.asStateFlow()

    private val mutex = Mutex()

    /** Null state means "not hydrated yet"; the UI shows a blank surface until this completes. */
    suspend fun hydrate() = mutex.withLock {
        if (_state.value != null) return@withLock

        val snapshot = store.load()
        val rule = snapshot?.rule
        if (snapshot == null || rule == null) {
            _state.value = ParkingSessionState()
            return@withLock
        }

        val now = clock.instant()
        var restored = ParkingSessionState(
            rule = rule,
            canPark = engine.canPark(now, rule),
        )

        val target = snapshot.restrictionStartDate
        val startedAt = snapshot.sessionStartDate
        if (target != null && startedAt != null && target.isAfter(now)) {
            restored = restored.copy(
                restrictionStartDate = target,
                restrictionTimeRemaining = Duration.between(now, target),
                sessionStartDate = startedAt,
            )
        }

        _state.value = restored
    }

    suspend fun refreshStatus(now: Instant = clock.instant()) = mutex.withLock {
        val current = _state.value ?: return@withLock
        val rule = current.rule ?: return@withLock

        var next = current.copy(canPark = engine.canPark(now, rule))
        if (!next.isSessionActive) {
            val target = engine.nextRestrictionStartDate(now, rule)
            next = next.copy(
                restrictionStartDate = target,
                restrictionTimeRemaining = target?.let { Duration.between(now, it) },
            )
        }

        _state.value = next
        persistIfChanged(current, next)
    }

    fun timeUntilNextStatusChange(now: Instant = clock.instant()): Duration? {
        val current = _state.value ?: return null
        val rule = current.rule ?: return null

        return if (current.isSessionActive && current.restrictionStartDate != null) {
            Duration.between(now, current.restrictionStartDate)
        } else {
            engine.nextStatusChangeDate(now, rule)?.let { Duration.between(now, it) }
        }
    }

    suspend fun startParking(now: Instant = clock.instant()): Duration? {
        var target: Instant? = null
        var shouldSchedule = false

        mutex.withLock {
            val current = _state.value ?: return@withLock
            val rule = current.rule ?: return@withLock

            if (current.isSessionActive && current.restrictionStartDate != null) {
                // Resume: never recompute or reschedule.
                target = current.restrictionStartDate
                return@withLock
            }

            val next = engine.nextRestrictionStartDate(now, rule) ?: return@withLock
            target = next
            shouldSchedule = true

            val updated = current.copy(
                restrictionStartDate = next,
                restrictionTimeRemaining = Duration.between(now, next),
                sessionStartDate = now,
            )
            _state.value = updated
            persistIfChanged(current, updated)
        }

        val resolved = target ?: return null
        if (shouldSchedule) {
            notifier.scheduleSessionNotifications(resolved, now)
        }
        return Duration.between(now, resolved)
    }

    suspend fun applyRule(
        selectedDays: Set<Weekday>,
        startMinutes: Int,
        endMinutes: Int,
        now: Instant = clock.instant(),
    ): ParkingRule.ValidationError? {
        val rule = ParkingRule(selectedDays, startMinutes, endMinutes)
        rule.validationError?.let { return it }

        var ruleChanged = false

        mutex.withLock {
            val current = _state.value ?: ParkingSessionState()
            ruleChanged = current.rule != rule

            var next = if (ruleChanged) {
                current.copy(
                    rule = rule,
                    sessionStartDate = null,
                    restrictionStartDate = null,
                    restrictionTimeRemaining = null,
                )
            } else {
                current.copy(rule = rule)
            }

            next = next.copy(canPark = engine.canPark(now, rule))

            if (!next.isSessionActive) {
                val target = engine.nextRestrictionStartDate(now, rule)
                next = next.copy(
                    restrictionStartDate = target,
                    restrictionTimeRemaining = target?.let { Duration.between(now, it) },
                )
            }

            _state.value = next
            persistIfChanged(current, next)
        }

        if (ruleChanged) {
            notifier.cancelSessionNotifications()
        }
        return null
    }

    suspend fun clearRule() {
        notifier.cancelSessionNotifications()
        mutex.withLock {
            val current = _state.value ?: ParkingSessionState()
            val next = ParkingSessionState()
            _state.value = next
            persistIfChanged(current, next)
        }
    }

    /** Called every second by the Active Session screen; never persists. */
    fun updateRemaining(remaining: Duration) {
        val current = _state.value ?: return
        _state.value = current.copy(restrictionTimeRemaining = remaining)
    }

    suspend fun cancelSession() {
        notifier.cancelSessionNotifications()
        mutex.withLock {
            val current = _state.value ?: ParkingSessionState()
            val next = ParkingSessionState()
            _state.value = next
            persistIfChanged(current, next)
        }
    }

    /** Idempotent: keeps the rule and only ends the countdown. */
    suspend fun completeSession() = mutex.withLock {
        val current = _state.value ?: return@withLock
        if (!current.isSessionActive) return@withLock

        val next = current.copy(
            canPark = null,
            restrictionStartDate = null,
            restrictionTimeRemaining = null,
            sessionStartDate = null,
        )
        _state.value = next
        persistIfChanged(current, next)
    }

    private suspend fun persistIfChanged(
        previous: ParkingSessionState,
        next: ParkingSessionState,
    ) {
        val persistedChanged = previous.rule != next.rule ||
            previous.restrictionStartDate != next.restrictionStartDate ||
            previous.sessionStartDate != next.sessionStartDate
        if (!persistedChanged) return

        store.save(
            ParkingSessionSnapshot(
                rule = next.rule,
                restrictionStartDate = next.restrictionStartDate,
                sessionStartDate = next.sessionStartDate,
            ),
        )
    }
}
