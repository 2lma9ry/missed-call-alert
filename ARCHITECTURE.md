# Architecture

Missed Call Alert is a small, view-based Android app (Kotlin, no Compose, no third-party
libraries). It has two modes: it watches the call log for missed calls and texts a report to a
list of numbers, or it forwards every incoming SMS to the same numbers.

Everything below is in `app/src/main/java/com/missedcall/reporter/`.

## The two modes

`Store.mode` is `"calls"` (default) or `"sms"`. It is the only switch between them, and the two
modes share everything else: recipients, SIM, working hours, important numbers, daily cap,
history and the message-template machinery.

| | `calls` | `sms` |
| --- | --- | --- |
| Trigger | call-log observer in `MonitorService`, `PhoneStateReceiver`, `CatchUpJob` | `SmsReceiver` (manifest receiver, woken by the system) |
| Permissions | `SEND_SMS`, `READ_CALL_LOG`, `READ_PHONE_STATE`, `READ_CONTACTS` | `SEND_SMS`, `RECEIVE_SMS`, `READ_PHONE_STATE`, `READ_CONTACTS` |
| Background work | foreground service + periodic job | none |
| Template | `Store.template` | `Store.smsTemplate` (`{text}` is the incoming message) |

The restricted `RECEIVE_SMS` permission is declared in the manifest but only requested when the
user turns SMS mode on (`MainActivity.changeMode` -> `Perms.missing(context, mode)`), so the app
installs and works in call mode without ever asking for it.

## Layers

```
detection        MonitorService, Receivers, CatchUpJob, MonitoringControl
decisions        Policy, Status, Recipients, Template, Perms, Sims, Device
sending          Runner, Reporter, Health
storage          Store, Profile, HistoryModel (parsing), Drafts (unsaved edits)
text             Strings (every user-facing word, Arabic + English)
ui               MainActivity (host) + ui/* (screens, cards, widgets, colours, motion)
```

Detection is the part that has worked since v2.1.0 and is deliberately untouched in 2.2.0.
Anything in the UI talks to it only through `MonitoringControl` and `Runner`.

## File map

| File | What it owns |
| --- | --- |
| `MainActivity.kt` | The only activity. Applies the theme, builds the current screen, handles back, language and theme changes, permission results, the contact picker result, "send test" and "retry failed". Saves the current screen and wizard step across rotation. |
| `ui/Host.kt` | `Host` interface and `Screen` enum: what a screen is allowed to ask the activity for. |
| `Store.kt` | Every persisted setting (SharedPreferences). One property per setting, with its default. |
| `Profile.kt` | `Profile` data class, `ProfileSink` / `LocalOnlySink` / `ProfileRepository`, and `Companies.TOP` (the company dropdown list). |
| `Strings.kt` | All user-facing text. `Strings(ar: Boolean)` returns Arabic when `ar` is true, English otherwise. |
| `Template.kt` | Message template rendering and the "longer than one SMS" check. |
| `Permissions.kt` | Which runtime permissions are missing, and their plain-Arabic names. |
| `Sims.kt` | SIM selection and the SIM line shown under the recipients. |
| `Recipients.kt` | Phone-number normalisation, validation and the recipient list. |
| `ContactNames.kt` | Looks a number up in the contacts and returns a display name. |
| `Policy.kt` | Active hours, the daily cap, and `hhmm()` time formatting. |
| `Status.kt` | `StatusRules.evaluate()` turns store state into one green/amber/red state with one reason and one fix. |
| `HistoryModel.kt` | Parses the stored report log into `CallEntry` / `Delivery` / `Outcome` and groups it into `النهاردة` / `امبارح` / older. |
| `Health.kt` | Last successful check time and the "monitoring was stopped" gap warning. |
| `Runner.kt` | The single entry point for "send a report now": checks policy, picks recipients, calls the reporter. |
| `Reporter.kt` | Builds the SMS and sends it, per recipient, including `retryFailed()`. |
| `Receivers.kt` | `PhoneStateReceiver` and `BootReceiver` (call mode), and `SmsReceiver`, which forwards incoming SMS in SMS mode. |
| `SmsForward.kt` | SMS mode: joins the parts of one message (`merge`), identifies it (`signature`, so a repeated broadcast is never sent twice) and dispatches it through the same recipients, working hours and daily cap as calls. |
| `MonitorService.kt` | The foreground service that watches the call log. |
| `CatchUpJob.kt` | Periodic wake-up so a killed service still catches up. |
| `MonitoringControl.kt` | Starts and stops monitoring; the only thing the UI calls for that. |
| `Device.kt` | `isXiaomi()`; used for the Xiaomi-only first-run step. |
| `ThemeMode.kt` | Resolves Light / Dark / System into a boolean. |
| `ui/Palette.kt` | Reads the colour tokens from `res/values/colors.xml` into one object. No screen uses a hard-coded colour. |
| `ui/Kit.kt` | Shared widgets: cards, buttons, gradient header, text fields, toggles, dividers. |
| `ui/Motion.kt` | The small animations (fade, slide, press) and `SwipeLayout` for moving between screens. |
| `ui/Drafts.kt` | Unsaved edits for Settings and Profile, so typing survives rotation and a language switch. |
| `ui/DashboardScreen.kt` | Main screen: status card, recipients, send test, one-line summary, history, advanced diagnostics. |
| `ui/StatusCard.kt` | The green/amber/red status card with its one fix button and the last-check line. |
| `ui/HistoryList.kt` | Grouped history, one line per call, expand for per-recipient detail, retry on failures. |
| `ui/DiagnosticsCard.kt` | Advanced diagnostics with the copy button. |
| `ui/SettingsScreen.kt` | Settings: profile, recipients, active hours, cap, template, mode, language, theme, advanced. |
| `ui/ProfileForm.kt` | Name, own number, company dropdown. |
| `ui/RecipientsEditor.kt` | One number field plus "Add another number", contacts icon, inline errors. |
| `ui/SimPicker.kt` | SIM choice. |
| `ui/SystemSettings.kt` | Intents to the Xiaomi autostart and battery screens and the app's own settings. |
| `ui/ContactPicker.kt` | Opens the system contact picker and reads the chosen number. |
| `ui/SetupWizard.kt` | First run: permissions, Xiaomi step, recipients, profile, test SMS. |
| `ui/TermsScreen.kt` | The terms & conditions. On first run (and when `Terms.VERSION` changes) the checkbox is required; from Settings it is read-only. The text itself is the single resource `terms_body` in `res/values/strings.xml`. |

## Flow of a missed call

```
call ends missed
  -> MonitorService content observer on CallLog.Calls
  -> dedup (already reported?)
  -> Runner.send()
       -> Policy: inside active hours? under the daily cap? recipients present?
       -> Reporter: render Template, send one SMS per recipient
       -> Receivers: SMS sent / delivered -> delivery outcome stored
  -> HistoryModel reads the stored log for the dashboard
```

The status card never guesses: it calls `StatusRules.evaluate()` on the same stored state.

## Flow of an incoming SMS (SMS mode)

```
message arrives
  -> SmsReceiver (manifest, android.provider.Telephony.SMS_RECEIVED)
       -> ignored unless setupDone && monitoring && mode == "sms"
  -> SmsForward.merge(): parts of one message joined by sender + timestamp
  -> SmsForward.dispatch()
       -> dedup on the message signature
       -> Policy: inside active hours? under the daily cap?
       -> Reporter: render smsTemplate, send one SMS per recipient
  -> same history list and status card as calls
```

SMS mode has no periodic check, so `StatusRules.evaluateSms()` only looks at monitoring state,
permissions and battery. Skipped messages (outside working hours, or over the daily cap) are
still recorded in the history with their text, so nothing disappears silently.

## Colours and dark mode

`res/values/colors.xml` holds every colour token (teal accent #22E3CE, navy #003B59 / #002432,
surfaces, text, alert, ok, warn, light and OLED dark variants). `ui/Palette.kt` reads them;
`Kit` and the screens use `Palette` only. Dark mode is true OLED: black #000000 background with
near-black #050807 / #0B1214 cards. Red #F02E36 is reserved for alert states. The app is
view-based, so there is no Compose theme: `themes.xml` + `colors.xml` + `Palette` play that
role. `ThemeMode` decides which one applies (System follows the phone).

## Build

Requires JDK 17 and Android SDK 34.

```
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:testDebugUnitTest      # unit + Robolectric UI tests
./gradlew :app:assembleRelease        # signed release APK
```

The release build reads `keystore.properties` (store file, password, alias, key password).
That file and the `.jks` are git-ignored and must never be committed.

## How to add a screen

1. Create `ui/YourScreen.kt` with `fun build(): View`, using `host.kit`, `host.s` and `host.store`.
2. Add a value to `Screen` in `ui/Host.kt`.
3. Add the case to `render()` in `MainActivity.kt`.
4. Add every word to `Strings.kt` (both languages).
5. Add a Robolectric test in `UiTest.kt` that opens it and checks the visible text.

## How to add a setting

1. Add the property and its default to `Store.kt`.
2. If the user edits it on the Settings screen, add the field to `SettingsDraft` in `ui/Drafts.kt`.
3. Add the control in `SettingsScreen.kt`.
4. Add the label to `Strings.kt`.
5. If it changes the status card, teach `StatusRules.evaluate()` about it and add a test in `LogicTest.kt`.

## Tests

`app/src/test/java/com/missedcall/reporter/`

| File | Covers |
| --- | --- |
| `LogicTest.kt` | Policy, recipients, template, status rules, history grouping and parsing, profile. |
| `DetectionTest.kt` | Call-log detection and de-duplication (unchanged since 2.1.0). |
| `FeaturesTest.kt` | Settings and dashboard behaviour end to end through the real activity. |
| `UiTest.kt` | Robolectric UI: navigation, drafts, dialogs, history, theme, language. |
| `SmsModeTest.kt` | SMS mode: part merging, signatures, forwarding, dedup, cap and working hours, mode-specific permissions, the manifest receiver, and the settings/dashboard UI for the mode switch. |
