# Missed Call Alert

Android app (Kotlin) that watches for missed calls and sends an SMS alert about them.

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
