# Kerb Shield — Privacy Policy

**Last updated:** 2026-12-04
**Applies to:** Kerb Shield for Android (`com.zukydeveloper.kerbshield`), version 1.0

## Summary

Kerb Shield collects no data. It has no account, no analytics, no crash reporting, no advertising,
no third-party SDKs and no network access.

## What the app stores on your device

Kerb Shield saves the following locally, inside the app's private storage:

| Item | Purpose |
|---|---|
| Parking rule (weekday selection and start/end time) | Recompute whether parking is allowed |
| Session start time and countdown target | Resume a running session after relaunch |
| Three one-time prompt flags | Avoid repeating the notification explanation |
| A record of scheduled reminder alarms | Restore reminders after a reboot |

None of this leaves the device. The app has no `INTERNET` permission, so it cannot transmit
anything even in principle.

## Backups

Android's system backup may copy the parking rule, session and prompt flags if you have backup
enabled on your device, so your settings survive a phone upgrade. The reminder-alarm record is
excluded from cloud backup and device transfer, because pending alarms do not exist on a new
device. Backups are handled by your device and your Google account settings, not by this app.

## Permissions

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | Show the two parking reminders. Requested only when you tap Enable Notifications. |
| `SCHEDULE_EXACT_ALARM` | Deliver reminders at the promised minute. If unavailable, the app falls back to inexact scheduling. |
| `RECEIVE_BOOT_COMPLETED` | Restore reminders after the device restarts. |

The app does not request location, camera, microphone, contacts, Bluetooth or any other
sensitive permission, and does not use the network.

## Children

The app is not directed at children and collects no personal information from anyone.

## Changes

If this policy changes, the updated version will be published with the app release.

## Contact

Open an issue at https://github.com/ZukyCoder/KerbShieldAndroid/issues.
