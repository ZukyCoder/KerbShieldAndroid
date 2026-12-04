# Kerb Shield (Android)

An offline Android app that answers one question: **can I park here right now?**

Enter the days and times from the parking sign once. Kerb Shield tells you whether parking is
allowed at this moment, counts down to the next restriction when you start a session, and posts two
local reminders: 10 minutes before the restriction and when it begins.

> Kerb Shield helps interpret parking restrictions. Physical road signage and local regulations
> always take precedence over the app.

## Features

- Tri-state answer: **You can park**, **Do not park**, **Check the signs**
- Same-day and overnight (cross-midnight) restriction windows
- Live countdown with `MM:SS` / `H:MM:SS` formatting
- Two local reminders per session, restored after reboot or force-stop
- Fully offline: no account, no network, no analytics, no third-party SDKs
- English and Spanish

## Screens

| Screen | Purpose |
|---|---|
| Home | Status card plus Check Rules, Start/Resume Parking, Clear Rule |
| Parking Rules | Weekday toggles and From/To pickers with inline validation |
| Active Session | Countdown, session start, reminder status, Cancel |
| Permissions | One-time sheet explaining notifications, adapting to the OS state |

## Requirements

| Tool | Version |
|---|---|
| JDK | 25 (pinned in `gradle/gradle-daemon-jvm.properties`) |
| Android SDK | Platform 37, Build Tools 37.0.0 |
| Gradle | 9.6.0 via the wrapper |

Minimum Android version is 8.0 (API 26); target and compile SDK are 37.

## Build and test

```bash
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # JVM unit tests
./gradlew connectedDebugAndroidTest  # instrumentation tests (device/emulator)
./gradlew lintDebug              # Android Lint
```

The release build enables R8:

```bash
./gradlew assembleRelease        # app-release.apk / -unsigned.apk
./gradlew bundleRelease          # app-release.aab for Play
```

## Release signing

Signing material is never committed. Create `keystore.properties` in the repository root (it is
git-ignored), or provide the equivalent environment variables:

```properties
storeFile=/absolute/path/to/upload-keystore.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

| Property | Environment variable |
|---|---|
| `storeFile` | `KERB_KEYSTORE_FILE` |
| `storePassword` | `KERB_KEYSTORE_PASSWORD` |
| `keyAlias` | `KERB_KEY_ALIAS` |
| `keyPassword` | `KERB_KEY_PASSWORD` |

Values in `keystore.properties` are read **literally**: UTF-8, split on the first `=`, and no
escape processing. A password containing `\`, `=`, spaces or non-ASCII characters therefore works
as written, and a Windows path such as `C:\keys\upload.jks` is not mangled. `java.util.Properties`
is deliberately not used for this file, because it would decode the bytes as ISO-8859-1 and treat
`\` as an escape. Environment variables are the safest option for unusual characters, and take
effect only when the corresponding property is absent.

Without these, `assembleRelease` produces an unsigned APK and CI keeps working. Publishing
artifacts must be built where the secrets are available.

`.github/workflows/release.yml` builds the signed AAB and APK on a `v*` tag or manually. It expects
these repository secrets:

| Secret | Contents |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | The upload keystore, base64-encoded |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias |
| `ANDROID_KEY_PASSWORD` | Key password |

## Architecture

Single-module app using Kotlin, Jetpack Compose and Material 3, organised as:

```
com.zukydeveloper.kerbshield
├── data/            Session repository (single source of truth), DataStore stores, startup
├── domain/          Pure Kotlin rule engine and countdown formatting
├── notifications/   Permission mapping, reminder planning, alarms, receivers
├── navigation/      Navigation Compose graph
└── ui/              Screens, ViewModels, design system
```

- **State:** one `@Singleton ParkingSessionRepository` exposing `StateFlow<ParkingSessionState>`;
  every screen observes it, so no screen holds a private copy of the rule.
- **Persistence:** Preferences DataStore with `kotlinx.serialization`. Only the rule, countdown
  target and session start are stored; status and remaining time are always derived.
- **Time:** all domain functions take an explicit `Instant` from an injected `Clock`, which keeps
  boundary behaviour testable.
- **Notifications:** `AlarmManager` plus a durable ledger. The ledger records intent only, because
  Android cannot enumerate pending alarms; app start and boot/clock broadcasts reschedule.

See [docs/architecture.md](docs/architecture.md) for the state machine and invariants, and
[docs/release-checklist.md](docs/release-checklist.md) for publishing.

## Testing

| Suite | Covers |
|---|---|
| `RuleEngineTest` | Start-inclusive/end-exclusive boundaries, overnight tails, next-start scanning |
| `ParkingSessionRepositoryTest` | Restore, refresh, start, apply, clear, cancel, completion, write counts |
| `SessionNotifierTest` | Reminder planning, 10-minute boundary, scoped cancel, reconcile |
| `SessionStartupTest` | Startup ordering, forced reschedule, legacy purge |
| `RuleSetupViewModelTest`, `PermissionViewModelTest` | Validation and permission state |
| `PaletteTest`, `LocalizationTest` | Brand contrast, en/es catalogue hygiene |
| `HomeScreenTest`, `RuleSetupScreenTest`, `LauncherIconTest`, `StartupWiringTest` | Compose behaviour, adaptive icons, production wiring |

## Known limitations

- **Force-stop:** Android clears alarms when the app is force-stopped. Reminders are restored the
  next time the app is opened, but cannot fire while it remains force-stopped.
- **Exact alarms:** if `SCHEDULE_EXACT_ALARM` is unavailable the app falls back to inexact
  scheduling, so a reminder may be delayed while the device is in Doze.
- **DST gaps:** a restriction start inside a spring-forward gap resolves to a nearby valid instant.
  This is documented but not yet covered by a test.
- **Spanish copy:** ported verbatim from the iOS catalogue; native review is still recommended.

## License

MIT — see [LICENSE](LICENSE).
