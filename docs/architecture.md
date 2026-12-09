# Architecture

## Layers

```
ui/           Compose screens, ViewModels, design system components
domain/       RuleEngine, CountdownFormatter (pure Kotlin, no Android imports)
data/         ParkingSessionRepository, DataStore stores, ledger, SessionStartup
notifications/ Permission mapping, SessionNotifier, AlarmManager, receivers
```

Dependencies point inward: `ui` and `notifications` depend on `data` and `domain`; `domain` depends
on nothing but `java.time`.

## Single source of truth

`ParkingSessionRepository` is a `@Singleton` holding `StateFlow<ParkingSessionState?>`. Every screen
observes the same flow, so there is no per-screen copy of the rule. A `null` flow value means "not
hydrated yet"; the UI renders a blank surface instead of flashing a wrong "no rule" state.

Persistence is written only when the rule, the countdown target or the session start changes.
Countdown ticks and hydration never write.

## Session state machine

```
        no rule
          │  valid rule submitted
          ▼
     rule applied ── same rule ──▶ (unchanged)
          │  Start Parking
          ▼
      running ── countdown reaches 0 ──▶ rule applied (rule kept)
          │
          ├── Cancel Session ──▶ no rule
          └── different rule submitted ──▶ rule applied (session and reminders cancelled)
```

## Invariants

1. A running session owns its countdown target; a status refresh never replaces it.
2. Status (`canPark`) is derived on every read and never persisted.
3. A session is resumable only with both a start time and a future target.
4. Restoring state never writes back.
5. Reminder cancellation touches exactly the two session identifiers.
6. Scheduling always removes those identifiers first, even when unauthorized.
7. Reconcile only adds reminders; it never removes a valid live one.
8. A rejected rule mutates nothing.
9. Rule equality decides whether a running session is cancelled.
10. An overnight tail belongs to the previous day's selection.
11. The next restriction start is strictly after now.
12. Session completion is idempotent and keeps the rule.

## Reminders

Two local alarms: `parking_10min` at target − 10 minutes and `parking_expired` at the target.
Triggers are truncated to the start of the minute. Each is delivered by `AlarmReceiver` through the
`parking_reminders` channel.

Android cannot enumerate pending alarms, so a DataStore ledger records what should exist. It is
treated as intent, not proof:

| Event | Action |
|---|---|
| Start Parking | Cancel the two ids, then schedule the desired reminders |
| App start | Hydrate, purge legacy ledger rows, then force a reschedule (a force-stop clears alarms) |
| Boot, time change, timezone change, app update | Same forced reschedule |
| Foreground resume | Gap-fill only; the same process still owns live alarms |
| Cancel or Clear Rule | Cancel the two alarms and their displayed notifications |

The ledger lives in `files/datastore/scheduled_alarms.preferences_pb`, which is excluded from cloud
backup and device transfer. The user's rule and session stay in `kerb_shield.preferences_pb` and are
backed up.

## Time handling

`RuleEngine` evaluates against the device time zone, resolved per call so a time-zone change is
picked up while the process is alive. All comparisons are minute-resolution; the current minute is
never returned as the "next" start. Functions take an explicit `Instant` from an injected `Clock`,
which makes every boundary testable without waiting.
