# WakeCoach

**An Android alarm clock that keeps ringing until you prove you are awake by solving a wake-up mission.**

<img src="docs/screenshots/icon.png" width="128" align="right" alt="WakeCoach icon: a red megaphone with an angry face"/>

A common way to oversleep is not sleeping through the alarm but switching it off half-asleep and going back to bed. WakeCoach removes the easy off switch and puts a coach in its place: a talking megaphone who shouts until you solve your mission (math, memory or typing), then tells nobody how proud he is. The ring screen appears over the lock screen, and the Back button and the volume keys do nothing. If you allowed it, you can snooze, a limited number of times. For emergencies there is a 30-second hold. Left alone, it rings for 10 minutes three times with 5-minute breaks, then leaves a "missed" notice.

The second focus is reliability. "My alarm didn't ring" is the top complaint in reviews of the leading challenge-alarm app. So a ringing alarm is saved on disk and survives a killed process, a restart and a locked phone; the app checks the settings that can silence it; and it keeps a record of the last 30 alarms, so whether it rang on time is a fact and not a guess. The planned signature feature is a recorded coach voice; in this version the Coach sound pack is still a placeholder tone.

**Status:** v0.1.0 · Android only (Kotlin, Jetpack Compose) · development stopped on 29 December 2026, never released. The reasons are in [MARKET-RESEARCH.md](MARKET-RESEARCH.md), section 10 (Turkish). A 36-second walkthrough is in [docs/nasil-calisir](docs/nasil-calisir).

<p align="center">
  <a href="docs/nasil-calisir/nasil-calisir.mp4"><img src="docs/nasil-calisir/demo.webp" width="280" alt="The alarm rings, a wrong answer keeps it ringing, two right answers stop it"/></a><br/>
  <sub>The alarm rings, a wrong answer does not stop it, two right ones do. Click for the whole walkthrough (Turkish).</sub>
</p>

---

## Screenshots

Captured on an Android 16 emulator (1080×2400). The app speaks English and Turkish.

**The alarm**

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/ring-math.png" width="190" alt="Ring screen, the coach shouts above a math problem"/><br/><sub>Shouting: math</sub></td>
    <td align="center"><img src="docs/screenshots/ring-memory.png" width="190" alt="Ring screen with the memory mission"/><br/><sub>Memory</sub></td>
    <td align="center"><img src="docs/screenshots/ring-typing.png" width="190" alt="Ring screen with the typing mission"/><br/><sub>Typing</sub></td>
    <td align="center"><img src="docs/screenshots/wake-up.png" width="190" alt="Yellow screen after the mission is solved"/><br/><sub>Up! Time, duration, streak</sub></td>
  </tr>
</table>

**Around it**

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/onboarding-welcome.png" width="190" alt="First onboarding page"/><br/><sub>Meeting the coach</sub></td>
    <td align="center"><img src="docs/screenshots/alarm-list.png" width="190" alt="Alarm list with the next alarm on top"/><br/><sub>Alarm list</sub></td>
    <td align="center"><img src="docs/screenshots/alarm-edit.png" width="190" alt="Alarm editor"/><br/><sub>Editor</sub></td>
    <td align="center"><img src="docs/screenshots/quick-alarm.png" width="190" alt="Sheet with nap lengths"/><br/><sub>Quick alarm</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/will-it-ring.png" width="190" alt="Reliability checks and the steps for a Samsung phone"/><br/><sub>"Will it ring?"</sub></td>
    <td align="center"><img src="docs/screenshots/settings.png" width="190" alt="Settings page"/><br/><sub>Settings</sub></td>
    <td align="center"><img src="docs/screenshots/alarm-list-dark.png" width="190" alt="Alarm list in the dark theme"/><br/><sub>Dark theme</sub></td>
    <td align="center"><img src="docs/screenshots/ring-tr.png" width="190" alt="Turkish ring screen"/><br/><sub>Turkish</sub></td>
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

- **Math:** the mission has its own large digit pad, so the phone's keyboard never covers it. Answers are always positive integers. A wrong answer clears the field.
- **Memory:** the pattern is shown for 1.8 seconds, then the user taps the cells from memory. A wrong tap says so and restarts the round with a new pattern. With a screen reader on, math takes its place, because a pattern that flashes cannot be explored by ear.
- **Typing:** phrases are drawn from a set of six original motivational lines (localized in English and Turkish). The comparison is kind to a sleepy thumb: letter case, extra spaces, punctuation and the special letters of Turkish do not matter.
- **Every window size.** The screen has two columns when the window is wide, and everything stays reachable in landscape, on tablets, on foldables and with the largest font.
- **Progress survives rotation and process death.** Problems, patterns and phrases are derived from a saved random seed, and the progress is saved with it.

### The coach

He is drawn by the app itself, frame by frame, from about thirty numbers (`CoachPose`): where the hands are, how far the brows drop, how wide the horn opens. Eight moods are functions of time, and any mood melts into any other in a third of a second, so he never jumps from one picture to the next. He shouts while it rings, leans in and watches while you solve, shakes his head at a wrong answer, cheers when you are up, and sleeps with a night cap in the alarm list. With system animations turned off he stands still.

The icon, the start screen and the status bar icon show the same head.

### Alarm options

- Repeat days with shortcuts for weekdays and every day; the week starts where the phone's region expects it. An alarm without repeat days is a one-time alarm: it keeps the day it was set for and switches itself off when it fires.
- **Sound:** Coach, Hardcore or Classic, one of the phone's own melodies, or any sound file (copied, so it still rings when the original is gone). The preview plays on the alarm channel, starts quietly and stops by itself. The three packs are short tones that loop; the Coach pack is a placeholder until a voice is recorded.
- **Ring at maximum volume:** raises the alarm volume while ringing, keeps it there, and gives the user's own level back afterwards.
- **Start quietly:** from a whisper to full volume within a minute.
- **Snooze** (off by default): 1 to 15 minutes, one to five times or without limit. The ring screen says how many are left, and the button disappears after the last one. A notice and the list show when it rings again. The only way out of a running snooze is the mission; a plain "cancel" would be the off switch this app exists to avoid.
- **Check on me 5 minutes later:** asks "Still awake?". No answer within two minutes, and it rings again.
- **Skip this one:** the next ring of a repeating alarm does not happen; one tap takes it back.
- **Quick alarm:** 10 to 60 minutes from now, in two taps.
- Difficulty, vibration, and a label of up to 40 characters.

### App

- **Alarm list** with the next alarm on top ("Tomorrow, 06:30, in 7 h 12 min"). A swipe deletes, "Undo" brings the alarm back exactly as it was. A banner appears when something can keep the alarm from being heard, and only then.
- **Editor** with "Save" always in reach. Leaving with changes asks first.
- **Onboarding** in four steps: meet the coach, choose a time, let him ring, try him. It ends with a first alarm that is already on.
- **Trial alarm,** loud or quiet, that can be ended with one tap.
- **"Will it ring?"** shows every check with what it means, the steps for the user's phone brand with a small drawing for each, and the last 30 alarms with how many rang on time.
- **Settings:** what new alarms start with, bedtime reminder (off by default; after three evenings without any reaction it stays quiet until the app is opened again), low battery warning on the evening before an alarm, light, dark or system theme, language, problem report, privacy, terms, licences.
- **Problem report:** opens the user's own mail app. Version, phone, checks, last alarms and the last error stand in the message, where each line can be read and deleted before sending.
- **Voice assistants and other apps** can set an alarm through Android's own `SET_ALARM` intent. Whatever they send is checked. They cannot turn an alarm off.
- No ads, no account and no network access: the manifest does not request `INTERNET`.

---

## How it works

One class, `AlarmEngine`, decides everything: when an alarm rings, what happens next and what is remembered. It writes to disk before it returns, so the process may die at any point. It reaches the phone only through a small `Phone` interface; `AndroidPhone` is the real one, and the unit tests use a fake phone to play whole nights in milliseconds.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as List and editor
    participant Eng as AlarmEngine
    participant AM as AlarmManager
    participant Svc as AlarmRingService
    participant Ring as RingActivity

    User->>UI: Save the alarm
    UI->>Eng: save(alarm)
    Eng->>AM: setAlarmClock (exact, also in Doze)
    AM->>Eng: AlarmReceiver: fire(MAIN)
    Eng->>Eng: Set the next day, or switch a one-time alarm off, then open a session
    Eng->>AM: A check 8 seconds from now
    Eng->>Svc: Start the sound
    Svc->>Ring: Full-screen intent opens the mission
    loop Every 8 seconds while it rings
        AM->>Eng: Still alive? If the process died, ring again
    end
    alt Mission solved
        Ring->>Eng: solved()
    else Snoozed, if this alarm allows it
        Ring->>Eng: snooze(), rings again after 1 to 15 minutes
    else Emergency stop held for 30 seconds
        Ring->>Eng: emergencyStop()
    else Nobody answers for 10 minutes
        Eng->>AM: 5 minute break, then the next round (3 rounds)
    end
    Eng->>Svc: Stop, give the volume back
    Eng->>Eng: Add a line to the record of the last 30 alarms
```

- **A session, not a service, is what rings.** The session (which alarm, which round) is on disk. The service reads it and makes the sound; the ring screen shows it. If either dies, the session is still there and brings them back.
- **Rounds.** An alarm nobody answers rings for 10 minutes, rests for 5 and does so three times. Then it stops and leaves a "missed" notice.
- **Late is better than never, up to a point.** If the phone was off or restarting at the alarm time, the alarm still rings when it is at most 10 minutes late. After that it does not wake anyone at the wrong hour: a notice says it was missed.
- **While solving, it gets quieter.** Touching the mission lowers the sound for a few seconds and pauses the vibration. Stop touching, and it is loud again.
- **Emergency stop.** Holding the line at the bottom for 30 seconds ends the alarm without the mission, for someone who is ill, driving or calling for help. A screen reader starts and stops the same countdown with a double tap.

---

## Reliability design

An alarm app is only useful if it rings. These are the mechanisms in the current code:

| Mechanism | Where | What it protects against |
|---|---|---|
| `AlarmManager.setAlarmClock()` | `AndroidPhone` | Late or batched delivery in Doze. It also carries the right to start the ringing service from the background. |
| The alarm's signal is marked as urgent (`FLAG_RECEIVER_FOREGROUND`) | `AlarmReceiver` | Waiting behind other apps. Older Android versions hand out background signals one by one; on an Android 9 phone that had just been restarted the alarm waited 10 seconds, others up to 26. |
| `USE_EXACT_ALARM` (API 33+), `SCHEDULE_EXACT_ALARM` (API 31–32) | `AndroidManifest.xml` | Losing exact alarms. On Android 12, where the user can revoke the permission, the alarm falls back to an inexact one and the app says what to fix. |
| One alarm list in device-protected storage, with a backup copy | `AlarmStore` | A restart overnight: the list is readable before the first unlock. There is no second copy to fall out of step. A damaged file falls back to the backup, and one unreadable alarm does not take the others with it. |
| Everything is put back on restart, update, clock change and app open | `AlarmEngine.restore()` | Lost alarms and lost snoozes, including after a force stop or on a new phone. |
| A one-time alarm remembers its day | `Alarm.day` | An alarm for today turning into one for tomorrow after a restart or a clock change. |
| Next time computed by comparing instants | `Alarm.nextTriggerAt()` | The hour that is skipped or repeated when the clocks change. |
| A check every 8 seconds while ringing | `AlarmEngine`, `FireKind.WATCH` | A killed process. The system alone waits up to a minute before it restarts a service. |
| Repeated crashes only end the process | `WakeCoachApp` | After a second crash within two minutes Android shows "keeps stopping" and delivers nothing more to the app; the alarm would go silent for good. |
| An alarm that was already handled is not handled twice | `AlarmEngine.fire()` | A clock that jumps over an alarm: the system fires it and reports the new clock at once, which used to cost the next day's alarm. |
| Volume checked every second | `RingPlayer` | Turning the alarm down with the volume panel. The side keys do nothing on the ring screen. The user's own volume is on disk, so it comes back even after a crash. |
| Two outputs | `RingPlayer` | Headphones left plugged in: the speaker rings too, and the headphones never get the full volume. During a phone call there is only a quiet hint and vibration. |
| Vibration marked as an alarm | `RingPlayer` | Battery saver and Do Not Disturb, which mute unmarked vibration. |
| Fallback sounds | `RingPlayer` | A broken sound: chosen pack, then the phone's own alarm sound, then vibration. |
| The mission comes first when the app is opened | `MainActivity` | No way to the mission when notifications are off or the ring screen was left. |
| Record of the last 30 alarms | `AlarmEngine.history` | "It did not ring" without a way to check. It stays on the phone; the user can share it. |

### "Will it ring?"

This screen is one tap away from the alarm list and also part of the onboarding.

| Check | If it is not fine | Banner on the list |
|---|---|---|
| Notifications, full-screen alarm, exact alarms | Blocks the alarm or its screen | Red |
| Do Not Disturb silencing alarms, alarm volume too low for an alarm that does not raise it | The alarm may go unheard | Calmer colour |
| Battery limits | A recommendation: `setAlarmClock` alarms ring without it | None |
| The phone brand's own limits (Samsung; Xiaomi, Redmi, POCO; Oppo, Realme, OnePlus; vivo; Huawei, Honor; Tecno, Infinix) | "Check it yourself" with numbered steps for that brand. No app can read these settings, so there is never a green tick | None |

Known platform limits: **Force stop** in system settings cancels all of an app's alarms until the app is opened again. In total silence, Android mutes alarms, and the app can only warn. Both apply to every alarm app.

---

## Architecture

Single-module app written in Kotlin with Jetpack Compose and Material 3.

- **`AlarmEngine`** holds all the rules and has no Android code. It gets its storage, its clock and the phone from outside.
- **`AlarmStore`** keeps the alarm list as JSON (kotlinx.serialization) and offers it as a `StateFlow`. The screens read it directly and send every change through the engine.
- **`DeviceFile`** (SharedPreferences in device-protected storage) is under both. The alarm list is backed up to a new phone; the engine's state belongs to this phone and is not.
- **Manual dependency injection:** `AppContainer` in `WakeCoachApp.kt` creates these once per process.
- **`AppPrefs`** (Preferences DataStore) holds the settings that are not needed before the first unlock.
- **`EveningNotices`** watches when the next alarm rings and looks at the battery the evening before. What to say is decided by one small function with its own tests.
- **`CoachPose`** describes the coach, `Coach` draws him. The time is read only while drawing, so his movement never recomposes a screen.
- **Navigation:** Navigation Compose; `edit/-1` means a new alarm.
- **Ring path outside navigation:** `RingActivity` is a separate `singleInstance` activity, excluded from Recents, so it can appear over the lock screen on its own.

```mermaid
flowchart TB
    subgraph UI["ui"]
        MA["MainActivity"]
        LIST["Alarm list, editor"]
        RELUI["Will it ring?, onboarding,<br/>settings"]
    end
    subgraph RING["ring"]
        RA["RingActivity, RingScreen"]
        MIS["Math, memory, typing"]
    end
    subgraph SCHED["scheduling"]
        ENG["AlarmEngine<br/>all the rules"]
        PHONE["AndroidPhone"]
        SVC["AlarmRingService, RingPlayer"]
        REC["AlarmReceiver, BootReceiver"]
    end
    subgraph DATA["data"]
        STORE["AlarmStore"]
        FILE["DeviceFile<br/>device-protected storage"]
    end
    CHK["ReliabilityChecker"]
    SYS[["AlarmManager"]]

    MA --> LIST
    MA --> RELUI
    LIST --> ENG
    LIST --> STORE
    RELUI --> CHK
    RELUI -->|record| ENG
    ENG --> STORE --> FILE
    ENG -->|session, record| FILE
    ENG --> PHONE
    PHONE -->|register| SYS
    SYS -->|fires| REC --> ENG
    PHONE -->|start, stop| SVC
    SVC --> RA --> MIS
    RA -->|solved, snooze, emergency stop| ENG
```

### Project structure

```
WakeCoach/
├── app/
│   ├── build.gradle.kts                 App module: SDK levels, dependencies, R8 for release and staging builds
│   ├── proguard-rules.pro               Keep rules for kotlinx.serialization
│   ├── src/test/                        Unit tests (run on the computer)
│   ├── src/androidTest/                 Instrumented tests (run on an emulator)
│   └── src/main/
│       ├── AndroidManifest.xml          Permissions, Direct Boot aware components, backup rules
│       ├── java/com/mehmetmetintekin/gorevlialarm/
│       │   ├── WakeCoachApp.kt          Application class, AppContainer, notification channels
│       │   ├── MainActivity.kt          Onboarding or pages, theme, restores alarms when opened
│       │   ├── SetAlarmActivity.kt      Alarms set by voice assistants and other apps
│       │   ├── Support.kt               Problem report through the user's own mail app
│       │   ├── data/                    Alarm model, alarm list on disk, settings, copied sounds
│       │   ├── scheduling/
│       │   │   ├── AlarmEngine.kt       All rules: fire, rounds, snooze, checks, skip, streak, record
│       │   │   ├── AndroidPhone.kt      System alarms, ringing service, notifications
│       │   │   ├── AlarmRingService.kt  Foreground service that rings the current session
│       │   │   ├── RingPlayer.kt        Sound, volume, headphones, calls, vibration
│       │   │   ├── EveningNotices.kt    Bedtime reminder and low battery warning
│       │   │   ├── AlarmReceiver.kt     A system alarm went off: tells the engine
│       │   │   └── BootReceiver.kt      Restart, update, clock change: restores everything
│       │   ├── ring/                    Ring screen, wake-up screen, emergency stop, missions
│       │   ├── reliability/             The checks and the phone brands
│       │   └── ui/
│       │       ├── coach/               The mascot: poses, moods, drawing
│       │       ├── parts/               Page, rows, buttons, speech bubble
│       │       ├── theme/               Colours, typeface, shapes
│       │       └── list, edit, onboarding, reliability, settings
│       └── res/                         English and Turkish texts, sounds, icons, themes
├── docs/
│   ├── SES-DENEMESI.md                  Coach voice trial (Turkish): ten lines, recording and listening guide, draft voice releases
│   ├── gorunus-secenekleri/             The four looks that were proposed (Turkish); number 3, the megaphone, was chosen
│   ├── legal/                           Privacy policy and terms as web pages, made by the script below
│   └── screenshots/                     Pictures used in this README
├── tools/legal-pages.mjs                Turns the texts in the app into those web pages
├── gradle/                              Version catalog and Gradle wrapper (8.14)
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
| Architecture | AndroidX Lifecycle 2.8.7, Activity Compose 1.9.3, Core KTX 1.15.0 |
| Persistence | SharedPreferences in device-protected storage for alarms, DataStore Preferences 1.1.1 for app flags |
| Serialization | kotlinx.serialization JSON 1.7.3 |
| Release build | R8 code shrinking and resource shrinking enabled |
| Tests | JUnit 4, AndroidX Test (ext-junit 1.2.1, runner 1.6.2) |

No third-party SDKs: no analytics, ads or crash reporting. The typeface is Baloo 2 (SIL Open Font License), the small icons are Material Symbols (Apache License 2.0); both licences can be read in the app.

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

With several devices attached, set `ANDROID_SERIAL` to the one to use. Run them on an emulator, not on a phone you use: the tests add and remove an alarm in the app's own data, and they turn off the automatic time zone and the animations and leave them off. (The coach never rests; on a slow emulator a test that waits for the screen to come to rest would wait for ever.)

To judge how the app looks and moves on the Android 9 emulator, start it with `-gpu host -feature GLESDynamicVersion`. Without the second option it offers OpenGL ES 2.0 only: the coach then moves at about 10 frames a second and has soft edges, with it at about 55 and with sharp ones.

| Test | What it checks |
|---|---|
| `AlarmEngineTest` (unit, 30 tests) | The rules, with a fake phone: next day, one-time alarms, rounds and breaks, snooze, a process killed while ringing, a restart, being late, a wrong clock, two alarms at once, the emergency stop and the record. |
| `MorningTest` (unit) | Snooze length and limit, solving during a snooze, skipping once, the five-minute check, the streak, the trial alarm. |
| `EveningNoticesTest` (unit) | What the coach says on the evening before an alarm, and when he keeps quiet. |
| `TimeTextTest` (unit) | "in 7 h 12 min" and its neighbours. |
| `AlarmTimeTest` (unit) | Next ring time, including the nights when the clocks change. |
| `AlarmStoreTest` (unit) | Old lists are read, a damaged file falls back to its backup, one damaged alarm does not take the others with it. |
| `RingLoudnessTest` (unit) | How loud each output is while solving, in a call and with headphones, and how a quiet start rises. |
| `PhraseMatchTest` (unit) | Which typing mistakes are forgiven. |
| `ReliabilityChecksTest`, `CheckLabelsTest` (unit) | What counts as blocking, a warning or advice; brand detection; a check that needs action never shows the same text as when it is fine. |
| `RingingTest` | A real system alarm on the emulator: it rings on time while another app holds up the background queue for 25 seconds, the mission opens and comes back when the app is opened, turning the phone keeps it, the volume cannot be turned down and is given back, also after total silence, vibration is marked as an alarm. |
| `AlarmRegistrationTest` | Alarms missing from the system are registered again when the app is opened and after a restart. |
| `StatusBarTest` | The status bar stays readable on both themes. |
| `SetAlarmTest` | An alarm set by another app is found, checked and saved; every step of the phone brand guides has its picture. |
| `EveningNoticeTest` | The bedtime notice really appears, stops after three evenings nobody reacted to and comes back when the app is opened; the battery warning is silent at night. |

### Manual test checklist

Before each build that goes to testers, check:

- [ ] **Onboarding test alarm:** go through onboarding, tap "Ring in 15 seconds" and lock the phone. The screen turns on and shows the ring screen over the lock screen with an easy problem, at maximum alarm volume and with vibration; with "Quiet trial" it never gets louder than the phone’s own alarm volume. Solving the mission or "End the trial" stops everything and gives the user's own volume back.
- [ ] **Escape routes:** while it rings, press Home, swipe the notification away and press volume down twenty times. The sound goes on at the same level, and the app icon opens the mission.
- [ ] **Force stop:** set an alarm, force-stop WakeCoach (`adb shell am force-stop com.mehmetmetintekin.gorevlialarm`), then open the app. `adb shell dumpsys alarm | grep -i gorevlialarm` lists the alarm again.
- [ ] **Restart, still locked:** with a PIN set, restart the phone and do **not** unlock. The alarm rings. Snooze, unlock and wait 5 minutes: it rings again. Repeat with a one-time alarm: the list shows it as off afterwards.
- [ ] **Crash while ringing:** `adb shell am crash com.mehmetmetintekin.gorevlialarm`, three or four times. The sound is back within seconds each time.
- [ ] **Clock:** move the clock forward over an alarm by more than 10 minutes. It does not ring, a "missed" notice appears, and a repeating alarm is set for the next day, not the day after.
- [ ] **Left alone:** it rings for 10 minutes three times with 5-minute breaks, then leaves a "missed" notice.
- [ ] **Do Not Disturb and battery saver:** the alarm still rings and vibrates. In total silence the list shows a warning.
- [ ] **Large font, landscape, tablet, foldable:** every key of the digit pad, all 16 memory cells and the phrase to type stay visible, also with the keyboard open. Turning the phone keeps the mission.
- [ ] **After the mission:** ask for the check, do not answer: it rings again two minutes after the question.
- [ ] **Own sound:** choose a sound file, delete the file, and let the alarm ring.
- [ ] **Backup:** `adb shell bmgr backupnow com.mehmetmetintekin.gorevlialarm`, uninstall, install and open. The alarms are back and set again.
- [ ] **Locale and theme:** Turkish and English, 12-hour and 24-hour time, light and dark theme.

Last manual run (25 December 2026). The alarm engine: every line up to "Do Not Disturb" was tried with the staging build on the Android 16 emulator, the escape routes, the force stop, repeated crashes and the three 10-minute rounds in real time on the Android 9 emulator. The new look and what came with it: ring screen, wake-up moment, snooze, check, skip, undo, sounds, settings and onboarding on both emulators, in both languages and themes, with 200% text, in landscape, on a small phone and a tablet. Not tried anywhere yet: a real phone call, music and headphones on a real phone, TalkBack, Android 14, how smoothly the coach moves on a cheap phone, and the battery managers of real Samsung, Xiaomi and Realme phones.

---

## Permissions

| Permission | Why it is needed |
|---|---|
| `USE_EXACT_ALARM` | Exact alarms on Android 13+. Granted at install for apps whose core function is an alarm clock. |
| `SCHEDULE_EXACT_ALARM` (`maxSdkVersion` 32) | Exact alarms on Android 12/12L, where `USE_EXACT_ALARM` does not exist. The user can revoke it, so `ReliabilityChecker` monitors it. |
| `POST_NOTIFICATIONS` | The ringing notification, which carries the full-screen intent, and the "missed" notice (Android 13+). Requested from the reliability checks. |
| `USE_FULL_SCREEN_INTENT` | Shows the ring screen over the lock screen. User-controllable on Android 14+, so it is checked. |
| `FOREGROUND_SERVICE` | Runs `AlarmRingService` as a foreground service while ringing. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required for the `mediaPlayback` foreground service type (Android 14+). |
| `RECEIVE_BOOT_COMPLETED` | Lets `BootReceiver` put alarms, snoozes and a ringing alarm back after a restart (`BOOT_COMPLETED` and `LOCKED_BOOT_COMPLETED`). |
| `WAKE_LOCK` | Keeps the CPU awake while the alarm rings. |
| `VIBRATE` | Vibration while ringing, during a call and as the last fallback. |

Not requested: internet, location, camera, microphone, contacts, storage, and the battery optimization exemption. Alarm clocks are not on Google's list of apps that may ask for that exemption, and `setAlarmClock` alarms ring without it.

---

## Roadmap

- **Recorded coach voice packs:** the Coach pack becomes real voice lines recorded by original voice talent or produced with commercially licensed TTS. No celebrity audio or speeches. The first step is a cheap trial: ten Turkish lines read by a volunteer and played to five people one by one. Unless at least three of them find it funny and say it would get them out of bed, the project stops. The lines, the recording and listening guide, the exact pass rule and draft voice releases are in [docs/SES-DENEMESI.md](docs/SES-DENEMESI.md) (Turkish).
- **Pro, a one-time purchase:** RevenueCat behind `PremiumGate`. Ringing itself is never paid. The gate already exists, with `EXTRA_VOICE_PACKS` and `MULTI_MISSION` as premium features, but `isLocked()` currently returns `false` for everything and no screen uses it yet.
- **Google Play closed testing**, then a production release.
- **iOS version later**, built natively on Apple's AlarmKit. On iOS the system Stop button cannot be fully blocked, so the "solve to stop" mechanic will be an approximation there.

Current limitations: Android only, the Coach sound pack is a placeholder tone, no paywall, and the behaviour of Samsung, Xiaomi and similar phones has not been tried on real devices.

Before raising `targetSdk` to 37: Android 17 mutes background sound unless the app runs a proper foreground service, and asks more of apps that target it. `USAGE_ALARM` sound with the exact alarm permission is exempt, which is what WakeCoach uses, but ring a real alarm there first (`adb shell dumpsys audio`, lines with `AudioHardening`).

Product and market background: [Market research (Turkish)](MARKET-RESEARCH.md), written under the earlier working title "DefinitelyWakeUp".

---

## License

All rights reserved — proprietary, not open source. No permission is granted to use, copy, modify or distribute this code.
