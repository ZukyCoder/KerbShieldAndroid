# Release checklist

## 1. Before building

- [ ] `versionCode` incremented in `app/build.gradle.kts` (never reuse a value you uploaded).
- [ ] `versionName` matches the store listing.
- [ ] `./gradlew lintDebug` reports **0 errors**.
- [ ] `./gradlew testDebugUnitTest connectedDebugAndroidTest` is green.
- [ ] Changelog / release notes updated in `app/src/main/play/listings/*/release-notes.txt`.
- [ ] `docs/privacy-policy.md` is current and hosted at a public URL.

## 2. Signing

Upload keystore material lives outside the repository. Either `keystore.properties` (git-ignored) or:

```
KERB_KEYSTORE_FILE  KERB_KEYSTORE_PASSWORD  KERB_KEY_ALIAS  KERB_KEY_PASSWORD
```

Values in `keystore.properties` are taken literally (UTF-8, no escape processing), so backslashes,
`=` and non-ASCII characters are safe. Use the environment variables if you prefer not to write
credentials to disk at all.

Verify the artifact is signed before uploading:

```bash
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

## 3. Build artifacts

```bash
./gradlew clean bundleRelease        # app/build/outputs/bundle/release/app-release.aab
./gradlew assembleRelease            # APK for direct installation testing
```

Alternatively, push a `v*` tag and let `.github/workflows/release.yml` build, verify and upload the
signed AAB and APK as workflow artifacts.

Install the signed release on a device and walk the acceptance path before uploading:

- [ ] Fresh install shows the permission sheet once.
- [ ] Rule validation shows both messages and auto-clears correctly.
- [ ] Start Parking schedules two reminders (check `adb shell dumpsys alarm`).
- [ ] Reboot the device; both reminders are restored.
- [ ] Cancel restores the "Check the signs" state and removes the alarms.
- [ ] Force-stop then reopen; the session resumes and reminders are restored.
- [ ] Spanish locale renders every screen without truncation.

## 4. Play Console declarations

| Item | Value |
|---|---|
| App name | Kerb Shield |
| Package | `com.zukydeveloper.kerbshield` |
| Category | Tools / Utilities |
| Data safety | **No data collected, no data shared** |
| Ads | No ads |
| Content rating | Everyone; complete the questionnaire (no user content, no ads, no purchases) |
| Target audience | 18+ or general; not directed at children |
| Privacy policy URL | Public URL hosting `docs/privacy-policy.md` |
| App access | No login required; all functionality available |

**Exact alarms (`SCHEDULE_EXACT_ALARM`)** — the manifest declares it so reminders fire at the
promised minute. In the Play Console declaration, choose *Alarm or timer* and state that reminders
must land on a user-chosen time; the app falls back to inexact scheduling when the permission is
unavailable, so it degrades gracefully if Google restricts the permission.

## 5. Store listing assets

| Asset | Location |
|---|---|
| App icon 512×512 | `app/src/main/play/icon.png` |
| Feature graphic 1024×500 | `app/src/main/play/feature-graphic.png` |
| Phone screenshots (1080×1920, 9:16) | `app/src/main/play/listings/*/images/phoneScreenshots/` |
| Title, short and full description (en-US, es-ES) | `app/src/main/play/listings/` |
| Tablet screenshots | Not required; tablets are not optimised |

The screenshots were captured on an API 37 emulator at 1080×1920 with the app in its released
state. Replace them if the UI changes before upload.

## 6. Upload

1. Upload the `.aab` to the **Internal testing** track.
2. Add release notes.
3. Complete the pre-launch report and fix any crashes it finds.
4. Promote to Closed → Open → Production.

## 7. After release

- [ ] Tag the release (`git tag -a v1.0 -m "Kerb Shield 1.0"`).
- [ ] Keep the keystore and its passwords backed up; losing them blocks all future updates.
- [ ] Verify the published APK installs over the previous version (same application id and signing key).
