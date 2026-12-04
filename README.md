# Missed Call Alert

Android app (Kotlin) that watches for missed calls and sends an SMS alert about them to the numbers you choose.

**[Download the APK (v2.1.0)](https://github.com/2lma9ry/missed-call-alert/releases/latest)** — install it on the phone and follow the install steps in the release notes. All versions are on the [Releases page](https://github.com/2lma9ry/missed-call-alert/releases).

## Who it's for
Company and office staff who can't pick up the phone at work: busy shifts, meetings, call-center or front-desk duty. When a call is missed, the app texts the caller's name and number to your chosen recipients (for example a colleague, a manager or your own second number), so no missed call goes unnoticed.

## Features
- Message template with owner, company, caller name, number and time
- Active working hours, so alerts only go out during your shift
- Merging of repeated missed calls, a daily cap, and an "important callers" list
- Warns recipients if monitoring stops working (for example a revoked permission)

- Version: 2.1.0 (versionCode 9)
- Package: com.missedcall.reporter
- Min SDK 26, target/compile SDK 34

## Permissions
SEND_SMS, READ_CALL_LOG, READ_PHONE_STATE, READ_CONTACTS, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (data sync), POST_NOTIFICATIONS, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.

## Build
Note: the Gradle wrapper scripts and jar are not in this repo. Open the project in Android Studio (it sets up Gradle itself), or run `gradle wrapper --gradle-version 8.7` once to generate them, then use `./gradlew`.

Requires JDK 17 and the Android SDK (platform 34).

    ./gradlew assembleDebug      # unsigned-by-you debug build
    ./gradlew assembleRelease    # output: app/build/outputs/apk/release/MissedCallAlert-v2.1.0.apk
    ./gradlew test               # unit tests

## Signing
The signing key is not in this repo. To sign builds, put your keystore in the project root and create `keystore.properties`:

    storeFile=your-release.jks
    storePassword=...
    keyAlias=...
    keyPassword=...

Without that file the build is unsigned by the release key. Both `*.jks` and `keystore.properties` are git-ignored.
