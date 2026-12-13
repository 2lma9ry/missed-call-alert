# Missed Call Alert

Android app (Kotlin) that watches for missed calls and sends an SMS alert about them to the numbers you choose, or - if you switch it on - forwards every incoming SMS to the same numbers.

**[Download the APK (latest version)](https://github.com/2lma9ry/missed-call-alert/releases/latest)** — install it on the phone and follow the install steps in the release notes. All versions are on the [Releases page](https://github.com/2lma9ry/missed-call-alert/releases).

## Who it's for
Company and office staff who can't pick up the phone at work: busy shifts, meetings, call-center or front-desk duty. When a call is missed, the app texts the caller's name and number to your chosen recipients (for example a colleague, a manager or your own second number), so no missed call goes unnoticed.

## Features
- Two modes from one switch in Settings: **missed calls** (default) or **incoming SMS** forwarding
- Message template with owner, company, caller name, number and time, with a live preview; SMS mode has its own template with `{text}` for the incoming message
- Active working hours, so alerts only go out during your shift
- Merging of repeated missed calls, a daily cap, and an "important callers" list
- Warns recipients if monitoring stops working (for example a revoked permission)
- One status card on the main screen: green when everything is fine, amber or red with a single fix button when it is not, plus the time of the last check
- History grouped by day (today / yesterday), one line per call, tap to see which recipient got it and which failed, retry a failed one
- First-run setup that asks only for what is needed, with a Xiaomi-specific step for autostart and battery, and a test SMS at the end
- Recipients by contact name, one field at a time, with a contacts icon
- OLED dark mode (true black) that follows the phone by default, or Light / Dark / System from Settings
- Terms & conditions on first run with a required checkbox; readable again from Settings
- Extra numbers can be removed again; empty numbers are never saved or messaged
- Arabic and English, switchable from Settings
- Profile (name, own number, company from a list of Egyptian employers) used to fill the message template. It stays on the phone only.
- Concentrix-inspired brand colours and launcher icon

## Structure
`ARCHITECTURE.md` explains the file map, the flow of a missed call, how to build, and how to add a screen or a setting.

- Version: 2.5.0 (versionCode 13)
- Package: com.missedcall.reporter
- Min SDK 26, target/compile SDK 34

## Permissions
SEND_SMS, READ_CALL_LOG, READ_PHONE_STATE, READ_CONTACTS, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (data sync), POST_NOTIFICATIONS, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.

SMS mode also uses RECEIVE_SMS. It is declared in the manifest but only requested when you turn SMS mode on; in missed-call mode the app never asks for it.

## Build
Note: the Gradle wrapper scripts and jar are not in this repo. Open the project in Android Studio (it sets up Gradle itself), or run `gradle wrapper --gradle-version 8.7` once to generate them, then use `./gradlew`.

Requires JDK 17 and the Android SDK (platform 34). Create `local.properties` with `sdk.dir=/path/to/Android/sdk`.

    ./gradlew :app:assembleDebug      # debug build
    ./gradlew :app:assembleRelease    # signed release APK
    ./gradlew :app:testDebugUnitTest  # unit and UI tests

## Signing
The signing key is not in this repo. To sign builds, put your keystore in the project root and create `keystore.properties`:

    storeFile=your-release.jks
    storePassword=...
    keyAlias=...
    keyPassword=...

Without that file the release build is unsigned. Both `*.jks` and `keystore.properties` are git-ignored.
