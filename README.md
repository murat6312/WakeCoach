# WakeCoach

**An Android alarm clock that keeps ringing until you prove you are awake by solving a wake-up mission.**

A common way to oversleep is not sleeping through the alarm but switching it off half-asleep and going back to bed. WakeCoach removes the easy off switch. When an alarm fires, a full-screen ring screen appears (also over the lock screen), the sound loops on the alarm stream, and the Back button does nothing. The alarm only stops when you solve the mission configured for it (math, memory or typing), when you use the optional 5-minute snooze, or after a 10-minute safety timeout.

The second focus is reliability. "My alarm didn't ring" is the top complaint in reviews of the leading challenge-alarm app, so the scheduling and ringing path is built on Android's exact-alarm, full-screen-intent, foreground-service and Direct Boot APIs, and the app actively checks the device settings that can silently break an alarm. The planned signature feature is a recorded coach voice; in this version the Coach sound pack is still a placeholder tone.

**Status:** v0.1.0 · Android only (Kotlin, Jetpack Compose) · pre-release, not yet available on Google Play.

---

## Screenshots

Captured on an Android 16 emulator (1080×2400, dark theme, English locale, 12-hour clock).

**Setup and alarms**

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/onboarding-welcome.png" width="190" alt="Onboarding welcome screen"/><br/><sub>Onboarding</sub></td>
    <td align="center"><img src="docs/screenshots/onboarding-checks.png" width="190" alt="Reliability permission checklist with one warning"/><br/><sub>Reliability checklist</sub></td>
    <td align="center"><img src="docs/screenshots/alarm-list.png" width="190" alt="Alarm list with three alarms"/><br/><sub>Alarm list</sub></td>
    <td align="center"><img src="docs/screenshots/alarm-edit.png" width="190" alt="Alarm editor"/><br/><sub>Alarm editor</sub></td>
  </tr>
</table>

**Ring screen: the alarm stops only when the mission is solved**

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/ring-math.png" width="190" alt="Ring screen with math mission"/><br/><sub>Math (Hard: 3 problems)</sub></td>
    <td align="center"><img src="docs/screenshots/ring-memory.png" width="190" alt="Ring screen with memory mission"/><br/><sub>Memory (Medium: 2 rounds)</sub></td>
    <td align="center"><img src="docs/screenshots/ring-typing.png" width="190" alt="Ring screen with typing mission"/><br/><sub>Typing (Medium: 2 phrases)</sub></td>
  </tr>
</table>

---

## Features

### Wake-up missions

Each alarm has one mission and one difficulty level.

| Mission | Easy | Medium | Hard |
|---|---|---|---|
| **Math** | 1 problem: `a + b` (two-digit numbers) | 2 problems: `a × b + c` | 3 problems: `a × b − c` |
| **Memory** | 3×3 grid, 3 cells, 1 round | 4×4 grid, 4 cells, 2 rounds | 4×4 grid, 6 cells, 3 rounds |
| **Typing** | 1 phrase | 2 phrases | 3 phrases |

- **Math:** answers are always positive integers, so a numeric keypad without a minus key is never a problem. A wrong answer clears the field.
- **Memory:** the pattern is shown for 1.8 seconds, then the user taps the cells from memory. A wrong tap restarts the round with a new pattern.
- **Typing:** phrases are drawn from a set of six original motivational lines (localized in English and Turkish). The comparison ignores letter case and extra whitespace.
- **Progress survives rotation and process death.** Problems, patterns and phrases are derived from a saved random seed, and the progress counter is kept in `rememberSaveable`, so rotating the phone mid-mission does not reset it.

### Alarm options

- Time picker that follows the device's 12/24-hour setting (also used in the alarm list).
- Repeat days (Monday to Sunday). An alarm with no repeat days is a one-time alarm and switches itself off when it fires.
- Three sound packs, **Classic**, **Hardcore** and **Coach**, each with a preview button in the editor. They are 4-second WAV files in `res/raw` that loop while ringing; the Coach pack is currently a placeholder tone, not a recorded voice.
- **Ring at maximum volume:** raises the alarm stream to its maximum while ringing and restores the previous level afterwards.
- **Vibrate** on/off.
- **Allow snooze** (off by default): shows a "Snooze (5 min)" button on the ring screen.
- Optional label (up to 40 characters).
- Saving an alarm also enables it, and a toast shows how long until it rings ("Alarm set — rings in 7h 12m").

### App

- Three-step onboarding: welcome → reliability checklist → 15-second test alarm.
- Alarm list sorted by time, with an enable switch, delete button and a summary line (label · days · mission). A warning banner appears while any of the fixable reliability checks (notifications, full-screen intents, exact alarms, battery optimization) is failing.
- English and Turkish UI. Day names come from the device locale.
- Light and dark theme follow the system; the ring screen is always dark.
- No ads, no account and no network access: the manifest does not request `INTERNET`.

---

## How it works

The alarm lifecycle from saving an alarm to stopping it:

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Edit as AlarmEditViewModel
    participant Sched as AlarmScheduler
    participant AM as AlarmManager
    participant Rcv as AlarmReceiver
    participant Svc as AlarmRingService
    participant Ring as RingActivity

    User->>Edit: Save alarm in the editor
    Edit->>Sched: schedule(alarm)
    Sched->>AM: setAlarmClock(triggerAt, PendingIntent)
    Note over AM: Exact delivery, also in Doze
    AM->>Rcv: Broadcast with alarm id
    Rcv->>Svc: startForegroundService(alarm id)
    activate Svc
    Svc->>Svc: startForeground (mediaPlayback) with a full-screen-intent notification
    Svc->>Ring: Full-screen intent opens the ring screen
    Svc->>Svc: Wake lock, arm 10 min timeout
    Svc->>Svc: Load alarm from DPS mirror, reschedule repeating or disable one-time alarm
    Svc->>Svc: Loop sound pack on alarm stream, vibrate
    Svc->>Ring: Direct activity start attempt
    Ring->>User: Ring screen over lock screen, Back disabled
    alt Mission solved
        User->>Ring: Solve mission
        Ring->>Svc: ACTION_STOP (alarm id)
    else Snooze, if enabled for this alarm
        User->>Ring: Tap Snooze
        Ring->>Svc: ACTION_SNOOZE (alarm id)
        Svc->>Sched: scheduleSnooze(alarm id)
        Sched->>AM: setAlarmClock(now + 5 min)
    else Nothing solved within 10 minutes
        Svc->>Svc: Safety timeout
        Svc-->>User: Alarm timed out notification
    end
    Svc->>Svc: Stop audio and vibration, restore volume, stopForeground, stopSelf
    Svc-->>Ring: RING_STOPPED broadcast, ring screen closes if still open
    deactivate Svc
```

Step by step:

1. **Scheduling.** Saving in the editor goes through `AlarmEditViewModel`, which stores the alarm and calls `AlarmScheduler`. The scheduler computes the next trigger time (`Alarm.nextTriggerAt()`) and registers it with `AlarmManager.setAlarmClock()`. The system then shows its next-alarm indicator, and tapping it opens the app.
2. **Firing.** `AlarmManager` delivers a broadcast to `AlarmReceiver`, which immediately starts `AlarmRingService` as a foreground service.
3. **Ringing.** The service calls `startForeground` with type `mediaPlayback` and a notification that carries the full-screen intent, takes a partial wake lock and arms a 10-minute timeout. It then reads the alarm from the device-protected mirror (so this works before the first unlock), advances its persisted state (repeating alarms are rescheduled, one-time alarms are disabled), starts looping playback with `USAGE_ALARM`, updates the notification with the alarm label and also tries to start the ring screen directly.
4. **Ring screen.** `RingActivity` shows over the lock screen, turns the screen on, keeps it on, disables Back and renders the mission for the alarm.
5. **Stopping.** Solving the mission sends `ACTION_STOP`; snoozing sends `ACTION_SNOOZE`, which schedules a new `setAlarmClock` alarm 5 minutes later. Both carry the alarm id, so a stale command for a different alarm never stops the one that is currently ringing. If nothing happens for 10 minutes, the service stops on its own and posts an "Alarm timed out" notification. In every case it broadcasts `ACTION_RING_STOPPED` so the ring screen closes.

---

## Reliability design

An alarm app is only useful if it rings. These are the mechanisms in the current code:

| Mechanism | Where | What it protects against |
|---|---|---|
| `AlarmManager.setAlarmClock()` | `AlarmScheduler` | Late or batched delivery in Doze. Alarm-clock alarms fire exactly and allow starting a foreground service from the background at fire time. |
| `USE_EXACT_ALARM` (API 33+), `SCHEDULE_EXACT_ALARM` (API 31–32 only) | `AndroidManifest.xml` | Losing exact-alarm access. On Android 13+ the permission is granted at install for alarm-clock apps. On 12/12L, if the user revokes it, scheduling falls back to `setAndAllowWhileIdle` so the alarm still fires (inexactly) and the reliability check flags the problem. |
| Foreground service (`mediaPlayback`) + partial wake lock | `AlarmRingService` | The process or CPU being suspended while the alarm is ringing. |
| Full-screen intent + `showWhenLocked` / `turnScreenOn` | `AlarmRingService`, `RingActivity` | The ring screen not appearing on a locked or sleeping phone. The service also attempts a direct activity start, which covers the case where the phone is unlocked and in use. |
| `START_REDELIVER_INTENT` | `AlarmRingService` | The process being killed mid-ring. The system restarts the service with the original alarm id and ringing resumes. Repeated starts for the alarm that is already ringing do not restart the audio. |
| Direct Boot support | `BootReceiver`, `DirectBootCache`, `directBootAware` components | A reboot overnight. `LOCKED_BOOT_COMPLETED` re-registers alarms from a copy in device-protected storage (`DirectBootCache`), so they ring on the lock screen before the first unlock. |
| Rescheduling on system events | `BootReceiver` | Lost or shifted alarms. All enabled alarms are re-registered on `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED` and `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`. Re-registering leaves a pending snooze in place. |
| Re-registration on app open | `MainActivity.onStart()`, `AlarmScheduler.scheduleAll()` | An alarm that shows as "on" but is no longer registered with the system: after a force stop, an OEM "deep sleep" list, or a backup restored onto a new phone. Every time the app comes to the front, all enabled alarms are registered again. |
| State advanced at fire time | `AlarmRingService` | Stale data if the app is killed during the ring. Repeating alarms are rescheduled and one-time alarms disabled before playback starts; the step is idempotent on redelivery. |
| Audio fallback chain | `AlarmRingService.createPlayer()` | A missing or broken sound. Order: selected pack → device default alarm sound → vibration. Playback errors during the ring switch to vibration, and any failure while preparing the ring falls back to vibration instead of crashing. |
| Corrupted-store recovery | `AlarmRepository.decodeOrRecover()` | Losing all alarms to a corrupt DataStore entry. If the JSON cannot be decoded, the device-protected mirror is used instead of an empty list. |
| Background-start fallback | `AlarmReceiver` | The foreground service not being allowed to start (inexact fallback path on API 31–32). The receiver posts a full-screen notification instead, and `RingActivity` starts the service from the foreground. |
| `ReliabilityChecker` | `reliability/`, onboarding, alarm list | Settings that silently block alarms. Five checks: notifications (including the alarm channel's importance), full-screen intents (API 34+), exact alarms (API 31+), battery optimization, and manufacturer autostart. Each line states the current state ("Notifications allowed" or "Notifications not allowed"). Each check that is not OK has an "Open" button that goes to the matching system settings screen (on Android 13+, the first tap on the notifications check in onboarding shows the runtime permission prompt instead). |
| Onboarding test alarm | `OnboardingScreen`, `AlarmScheduler.scheduleTestAlarm()` | Finding out the setup is broken on the first real morning. A 15-second test alarm runs the full ring flow before the first real alarm. |
| OEM battery-killer guidance | `ReliabilityChecker` | Manufacturer task killers. On Xiaomi, Huawei, Honor, Oppo, Vivo, OnePlus and Meizu devices the checklist shows manual instructions (enable Autostart, remove battery limits) and opens the app's settings page. |
| Bounded ringing | `AlarmRingService` | An unattended phone ringing forever. Ringing stops after 10 minutes and the user is told the alarm timed out. |

Known platform limit: **Force stop** in system settings cancels all of an app's alarms. This applies to every Android alarm app and cannot be prevented. WakeCoach registers them again the next time it is opened; until then they will not ring.

---

## Architecture

Single-module app written in Kotlin with Jetpack Compose and Material 3.

- **MVVM:** the alarm list and alarm editor each have a `ViewModel` (`AlarmListViewModel`, `AlarmEditViewModel`, defined next to their screens) that talks to the repository and scheduler. Onboarding and the ring screen keep their small UI state in Compose (`rememberSaveable`).
- **Manual dependency injection:** `AppContainer` (in `WakeCoachApp.kt`) creates `AlarmRepository`, `AlarmScheduler` and `PremiumGate` once per process. Activities, receivers and the service get it through `WakeCoachApp.container(context)`. There is no DI framework.
- **Persistence:** Preferences DataStore stores the alarm list as JSON (kotlinx.serialization) and the onboarding flag; a premium flag is read but not yet written. Every alarm write also updates `DirectBootCache` (SharedPreferences in device-protected storage) inside the same DataStore `edit` block.
- **Navigation:** Navigation Compose with two routes, `list` and `edit/{alarmId}` (`-1` means a new alarm). `MainActivity` shows onboarding until it is completed.
- **Ring path outside navigation:** `RingActivity` is a separate `singleInstance` activity with an empty task affinity, excluded from Recents, so it can appear over the lock screen independently of the main UI. A second alarm firing while one is ringing arrives through `onNewIntent` and restarts the mission for the new alarm.

```mermaid
flowchart TB
    subgraph UI["ui (Jetpack Compose)"]
        MA["MainActivity<br/>NavHost"]
        ONB[OnboardingScreen]
        LIST["AlarmListScreen<br/>AlarmListViewModel"]
        EDIT["AlarmEditScreen<br/>AlarmEditViewModel"]
    end
    subgraph RING["ring"]
        RA[RingActivity]
        MIS["Math, Memory, Typing<br/>missions"]
    end
    subgraph SCHED["scheduling"]
        SCH[AlarmScheduler]
        REC[AlarmReceiver]
        SVC["AlarmRingService<br/>foreground service"]
        BOOT[BootReceiver]
    end
    subgraph DATA["data"]
        REPO["AlarmRepository<br/>DataStore"]
        DPS["DirectBootCache<br/>device-protected storage"]
        PG[PremiumGate]
    end
    subgraph REL["reliability"]
        CHK[ReliabilityChecker]
    end
    APP["WakeCoachApp<br/>AppContainer"]
    SYS[["AlarmManager (system)"]]

    APP -.->|provides| REPO
    APP -.->|provides| SCH
    APP -.->|provides| PG
    MA --> ONB
    MA --> LIST
    MA --> EDIT
    LIST --> REPO
    EDIT --> REPO
    LIST --> SCH
    EDIT --> SCH
    ONB --> CHK
    LIST --> CHK
    ONB -->|test alarm| SCH
    REPO -->|write-through| DPS
    SCH -->|setAlarmClock| SYS
    SYS -->|fires| REC
    REC --> SVC
    SVC -->|full-screen intent| RA
    RA --> MIS
    RA -->|STOP / SNOOZE| SVC
    SVC -->|read alarm| DPS
    SVC -->|reschedule, snooze| SCH
    BOOT -->|read alarms| DPS
    BOOT --> SCH
```

### Project structure

```
WakeCoach/
├── app/
│   ├── build.gradle.kts                 App module: SDK levels, dependencies, R8 for release and staging builds
│   ├── proguard-rules.pro               Keep rules for kotlinx.serialization
│   ├── src/androidTest/                 Instrumented tests (run on a device or emulator)
│   ├── src/test/                        Unit tests (run on the computer)
│   └── src/main/
│       ├── AndroidManifest.xml          Permissions, Direct Boot aware components, boot receiver
│       ├── java/com/mehmetmetintekin/gorevlialarm/
│       │   ├── WakeCoachApp.kt          Application class, AppContainer, alarm notification channel
│       │   ├── MainActivity.kt          Onboarding gate, Navigation Compose host (list, edit), re-registers alarms on open
│       │   ├── data/
│       │   │   ├── Alarm.kt             Alarm model (@Serializable), enums, next-trigger calculation
│       │   │   ├── AlarmRepository.kt   DataStore persistence, write-through mirror, corrupt-store recovery
│       │   │   ├── DirectBootCache.kt   Alarm copy in device-protected storage, readable before unlock
│       │   │   ├── PremiumGate.kt       Placeholder premium gate (nothing is locked yet)
│       │   │   └── SoundPackRes.kt      Sound pack to raw resource mapping
│       │   ├── scheduling/
│       │   │   ├── AlarmScheduler.kt    setAlarmClock scheduling, snooze, test alarm, cancel
│       │   │   ├── AlarmReceiver.kt     Fire-time receiver, starts the ring service (notification fallback)
│       │   │   ├── AlarmRingService.kt  Foreground service: audio, vibration, wake lock, notification, timeout
│       │   │   └── BootReceiver.kt      Re-registers alarms after boot, update, time/timezone and exact-alarm permission changes
│       │   ├── ring/
│       │   │   ├── RingActivity.kt      Lock-screen ring screen, hosts the mission, sends stop/snooze
│       │   │   └── missions/
│       │   │       ├── MathMission.kt   Arithmetic problems per difficulty
│       │   │       ├── MemoryMission.kt Grid pattern memory game
│       │   │       └── TypingMission.kt Type-the-phrase challenge
│       │   ├── reliability/
│       │   │   └── ReliabilityChecker.kt  Ring preconditions and links to the matching system settings
│       │   └── ui/
│       │       ├── CheckLabels.kt       Reliability check and its state to string resource mapping
│       │       ├── edit/                AlarmEditScreen.kt: alarm editor and AlarmEditViewModel
│       │       ├── list/                AlarmListScreen.kt: alarm list, AlarmListViewModel, reliability banner
│       │       ├── onboarding/          OnboardingScreen.kt: welcome, reliability checklist, test alarm
│       │       └── theme/               Theme.kt: Material 3 light and dark color schemes
│       └── res/
│           ├── drawable/                Vector launcher foreground and notification icon
│           ├── mipmap-anydpi-v26/       Adaptive launcher icon
│           ├── raw/                     Sound pack audio (classic, hardcore, coach)
│           ├── values/                  English strings, typing phrases, themes, launcher background color
│           ├── values-tr/               Turkish strings and typing phrases
│           └── values-night/            Dark window theme
├── docs/
│   ├── SES-DENEMESI.md                  Coach voice trial (Turkish): ten lines, recording and listening guide, draft voice releases
│   └── screenshots/                     Screenshots used in this README
├── gradle/
│   ├── libs.versions.toml               Version catalog
│   └── wrapper/                         Gradle wrapper (Gradle 8.14)
├── build.gradle.kts                     Root build file (plugin declarations)
├── settings.gradle.kts                  Repositories and the :app module
├── gradle.properties                    Gradle and AndroidX settings
├── gradlew, gradlew.bat                 Gradle wrapper scripts
└── MARKET-RESEARCH.md                   Market research and go/no-go analysis (Turkish)
```

---

## Tech stack

| Area | Choice and version |
|---|---|
| Language | Kotlin 2.0.21 (JVM target 11) |
| Build | Android Gradle Plugin 8.13.2, Gradle 8.14 (wrapper), version catalog |
| Android SDK | `minSdk` 26 (Android 8.0), `targetSdk` 36, `compileSdk` 36 |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3 |
| Navigation | Navigation Compose 2.8.5 |
| Architecture | AndroidX Lifecycle / ViewModel 2.8.7, Activity Compose 1.9.3, Core KTX 1.15.0 |
| Persistence | DataStore Preferences 1.1.1 |
| Serialization | kotlinx.serialization JSON 1.7.3 |
| Release build | R8 code shrinking and resource shrinking enabled |
| Tests | JUnit 4, AndroidX Test (ext-junit 1.2.1, runner 1.6.2) |

No third-party SDKs: no analytics, ads or crash reporting.

---

## Build and run

### Prerequisites

- **Android Studio** (a recent release that supports AGP 8.13) with Android SDK Platform 36 installed.
- **JDK 17 or newer.** The JetBrains Runtime (JBR) bundled with Android Studio works.
- A device or emulator running **Android 8.0 (API 26) or newer**. A physical phone with a screen lock is best for testing the lock-screen and Direct Boot behavior.

### Android Studio

Open the `WakeCoach` folder, wait for the Gradle sync, select the `app` run configuration and press Run.

### Command line

Android Studio creates `local.properties` (with `sdk.dir`) on the first sync. When building only from the command line, create it yourself or set `ANDROID_HOME`.

**Windows (PowerShell)**

```powershell
# Only needed if JAVA_HOME is not set:
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat assembleDebug     # build the debug APK
.\gradlew.bat installDebug      # build and install on the connected device/emulator
```

**macOS / Linux**

```bash
# Only needed if JAVA_HOME is not set (macOS path shown):
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"

./gradlew assembleDebug
./gradlew installDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

No release signing configuration is committed; release builds must be signed locally.

To test the shrunk release build on an emulator, build the `staging` variant (`.\gradlew.bat assembleStaging` or `installStaging`). It is the release build (R8 on, not debuggable) signed with the local debug key, and is never uploaded to a store. The APK is written to `app/build/outputs/apk/staging/app-staging.apk`.

### Automated tests

Unit tests live in `app/src/test` and run on the computer:

```powershell
.\gradlew.bat testDebugUnitTest
```

Instrumented tests live in `app/src/androidTest` and run on a connected device or emulator:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

With several devices attached, set `ANDROID_SERIAL` to the one to use. Run them on an emulator, not on a phone you use: the tests add and remove an alarm in the app's own data.

| Test | What it checks |
|---|---|
| `CheckLabelsTest` (unit) | A reliability check that needs action never shows the same text as when it is fine. |
| `AlarmRegistrationTest` | An alarm saved as "on" but missing from the system (as after a force stop) is registered again as soon as the app is opened, at the right time. |
| `StatusBarTest` | The status bar clock and battery stay readable: dark icons on the light theme, light icons on the dark theme, and before Android 15 a bar color that matches the theme. |

The instrumented tests pass on Android 16 (API 36) and Android 9 (API 28) emulators.

### Manual test checklist

Before each build that goes to testers, check:

- [ ] **Onboarding test alarm:** go through onboarding, tap "Ring a test alarm in 15 seconds" and lock the phone. The screen should turn on and show the ring screen over the lock screen (Math, Medium: 2 problems), with sound at maximum alarm volume and vibration. Solving the mission stops everything.
- [ ] **Locked screen:** set an alarm 2 minutes ahead, lock the phone and let the screen turn off. The ring screen must appear. Back does nothing; after pressing Home the sound keeps playing and the ongoing notification reopens the ring screen.
- [ ] **App killed:** schedule an alarm, then swipe WakeCoach away from Recents. The alarm must still ring.
- [ ] **Force stop:** schedule an alarm, force-stop WakeCoach in system settings (`adb shell am force-stop com.mehmetmetintekin.gorevlialarm`), then open the app again. `adb shell dumpsys alarm | grep -i gorevlialarm` lists the alarm again.
- [ ] **Reboot:** schedule an alarm a few minutes ahead, reboot (`adb reboot`) and do **not** unlock. The alarm must ring on the lock screen before the first unlock. `adb shell dumpsys alarm | grep -i gorevlialarm` shows the re-registered alarm.
- [ ] **Rotation mid-mission:** on Medium or Hard, finish one math problem, memory round or phrase, then rotate the phone. Progress must be kept (the memory pattern is shown again).
- [ ] **Snooze:** enable "Allow snooze", let the alarm ring, tap Snooze. It must ring again about 5 minutes later.
- [ ] **Timeout:** leave a ringing alarm alone for 10 minutes. It stops and an "Alarm timed out" notification appears.
- [ ] **Reliability banner:** turn off notifications for WakeCoach in system settings. The alarm list shows the warning banner; Fix → Open leads to the right settings screen.
- [ ] **Locale and time format:** switch the device to Turkish and to 12-hour time; the UI and the alarm list follow.

Last manual run (staging build, December 2026, Android 16 and Android 9 emulators): the onboarding test alarm turned the locked screen on, showed the ring screen over the lock screen with the ringing service in the foreground, and solving the math mission stopped it; after a force stop, opening the app registered the alarm again; on Android 16 a snooze was kept when the app was opened twice and rang again on time; the status bar clock and battery were readable on the light theme; the reliability lines followed the permission state in English and Turkish. Reboot and timeout were not part of this run.

Earlier run (Android 16 emulator, October 2026): alarms fired at the exact second with the screen off and showed the ring screen; all three missions were solved end to end and stopped the sound; Back was blocked while ringing; rotating mid-mission kept the progress; the reliability checklist refreshed after returning from settings. Reboot, snooze and timeout were not part of this run.

---

## Permissions

| Permission | Why it is needed |
|---|---|
| `USE_EXACT_ALARM` | Exact alarms on Android 13+. Granted at install for apps whose core function is an alarm clock. |
| `SCHEDULE_EXACT_ALARM` (`maxSdkVersion` 32) | Exact alarms on Android 12/12L, where `USE_EXACT_ALARM` does not exist. The user can revoke it, so `ReliabilityChecker` monitors it. |
| `POST_NOTIFICATIONS` | The ringing notification, which carries the full-screen intent, and the "Alarm timed out" notice (Android 13+). Requested from the onboarding reliability checklist. |
| `USE_FULL_SCREEN_INTENT` | Shows the ring screen over the lock screen. User-controllable on Android 14+, so it is checked. |
| `FOREGROUND_SERVICE` | Runs `AlarmRingService` as a foreground service while ringing. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required for the `mediaPlayback` foreground service type (Android 14+). |
| `RECEIVE_BOOT_COMPLETED` | Lets `BootReceiver` re-register alarms after a reboot (`BOOT_COMPLETED` and `LOCKED_BOOT_COMPLETED`). |
| `WAKE_LOCK` | Keeps the CPU awake while the alarm rings. |
| `VIBRATE` | Vibration pattern while ringing and as the last audio fallback. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Lets the battery check open the system dialog that exempts WakeCoach from battery optimization. |

Not requested: internet, location, camera, microphone, contacts, storage.

---

## Roadmap

- **Recorded coach voice packs:** the Coach pack becomes real voice lines recorded by original voice talent or produced with commercially licensed TTS. No celebrity audio or speeches. The first step is a cheap trial: ten Turkish lines read by a volunteer and played to five people one by one. Unless at least three of them find it funny and say it would get them out of bed, the project stops. The lines, the recording and listening guide, the exact pass rule and draft voice releases are in [docs/SES-DENEMESI.md](docs/SES-DENEMESI.md) (Turkish).
- **Subscription:** RevenueCat behind `PremiumGate`. The gate already exists, with `EXTRA_VOICE_PACKS` and `MULTI_MISSION` as premium features, but `isLocked()` currently returns `false` for everything and no screen uses it yet.
- **Google Play closed testing**, then a production release.
- **iOS version later**, built natively on Apple's AlarmKit. On iOS the system Stop button cannot be fully blocked, so the "solve to stop" mechanic will be an approximation there.

Current limitations: Android only, the Coach sound pack is a placeholder tone, few automated tests, no paywall.

Product and market background: [Market research (Turkish)](MARKET-RESEARCH.md), written under the earlier working title "DefinitelyWakeUp".

---

## License

All rights reserved — proprietary, not open source. No permission is granted to use, copy, modify or distribute this code.
