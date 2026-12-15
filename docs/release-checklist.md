# Release checklist

## 1. Before building

- [ ] Choose a new Play `versionCode` greater than every version code already uploaded. Never reuse a code.
- [ ] Set `versionName` to the version shown in the store listing.
- [ ] For a manual release, enter both values in **Actions → Release build → Run workflow**.
- [ ] For a tag release, set the repository Actions variable `ANDROID_VERSION_CODE` to the next unused positive integer, then push a tag such as `v1.1.0`. The workflow uses the tag (without the leading `v`) as `versionName`.
- [ ] `./gradlew lintDebug` reports **0 errors**.
- [ ] `./gradlew testDebugUnitTest connectedDebugAndroidTest` is green.
- [ ] Changelog / release notes updated in `app/src/main/play/listings/*/release-notes.txt`.
- [ ] `docs/privacy-policy.md` is current and hosted at a public URL.

## 2. Signing

Upload keystore material lives outside the repository. Configure these GitHub Actions repository secrets:

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded upload keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Upload key alias |
| `ANDROID_KEY_PASSWORD` | Upload key password |
| `ANDROID_UPLOAD_CERT_SHA256` | SHA-256 fingerprint of the upload certificate (64 hexadecimal characters; colons optional) |

Obtain the expected fingerprint with:

```bash
keytool -list -v -keystore upload-keystore.jks -alias YOUR_ALIAS
```

Copy the `SHA256` fingerprint into `ANDROID_UPLOAD_CERT_SHA256`. The release workflow verifies the AAB JAR signature and rejects an AAB whose signer fingerprint does not match this value. It also verifies the APK signature.

For local builds, signing material can still be supplied through the git-ignored `keystore.properties` file or the environment variables:

```
KERB_KEYSTORE_FILE  KERB_KEYSTORE_PASSWORD  KERB_KEY_ALIAS  KERB_KEY_PASSWORD
```

Values in `keystore.properties` are taken literally (UTF-8, no escape processing), so backslashes, `=` and non-ASCII characters are safe. Use environment variables if you prefer not to write credentials to disk.

## 3. Store listing assets

The release workflow validates these files before building:

| Asset | Required dimensions / format | Location |
|---|---|---|
| App icon | 512×512 PNG | `app/src/main/play/icon.png` |
| Feature graphic | 1024×500 PNG | `app/src/main/play/feature-graphic.png` |
| Phone screenshots | 1080×1920 PNG; 2–8 per locale | `app/src/main/play/listings/{en-US,es-ES}/images/phoneScreenshots/` |

The validator checks PNG headers and dimensions, required files, and screenshot counts. Tablet screenshots are not included; tablets are not optimised.

## 4. Build artifacts and device acceptance

```bash
./gradlew clean bundleRelease -PappVersionName=1.1.0 -PappVersionCode=2
./gradlew assembleRelease -PappVersionName=1.1.0 -PappVersionCode=2
```

Alternatively, use the Actions workflow. It runs tests and lint, builds the signed AAB/APK, verifies signatures, and uploads both artifacts.

Install the signed release on a device and walk the acceptance path before uploading:

- [ ] Fresh install shows the permission sheet once.
- [ ] Rule validation shows both messages and auto-clears correctly.
- [ ] Start Parking schedules two reminders (check `adb shell dumpsys alarm`).
- [ ] Reboot the device; both reminders are restored.
- [ ] Cancel restores the "Check the signs" state and removes the alarms.
- [ ] Force-stop then reopen; the session resumes and reminders are restored.
- [ ] Spanish locale renders every screen without truncation.

## 5. Play Console declarations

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

**Exact alarms (`SCHEDULE_EXACT_ALARM`)** — the manifest declares it so reminders fire at the promised minute. In the Play Console declaration, choose *Alarm or timer* and state that reminders must land on a user-chosen time; the app falls back to inexact scheduling when the permission is unavailable, so it degrades gracefully if Google restricts the permission.

## 6. Upload

1. Upload the `.aab` to the **Internal testing** track.
2. Add release notes.
3. Complete the pre-launch report and fix any crashes it finds.
4. Promote to Closed → Open → Production.

## 7. After release

- [ ] Keep the keystore and its passwords backed up; losing them blocks all future updates.
- [ ] Verify the published APK installs over the previous version (same application id and signing key).
