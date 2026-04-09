# SMS Forwarder — Project Guide

## What This Is

An Android app that monitors incoming SMS, matches against configurable regex rules, and forwards matching messages to Feishu custom bot webhooks as rich card notifications. Personal-use sideloaded APK.

**Device:** OnePlus 15 / Android 16 only. Not tested on other phones or ROMs. Keepalive strategies are tuned for OnePlus/ColorOS aggressive battery management.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Database:** Room (SQLite)
- **HTTP:** OkHttp (shared singleton)
- **Background:** Foreground service + manifest-registered BroadcastReceiver
- **Retry:** WorkManager with exponential backoff
- **Config:** SnakeYAML (local file + remote sync)
- **Navigation:** Navigation Compose
- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 35

## Project Structure

```
app/src/main/java/com/felix021/smsforwarder/
├── SmsForwarderApp.kt          — Application class, singletons (httpClient, configManager, database)
├── MainActivity.kt             — Single activity, Compose host, permission requests
├── model/                      — Data classes: ForwardRule, SmsLogEntry, ReceivedSms
├── config/                     — AppConfig, ConfigManager (YAML read/write/parse)
├── engine/                     — RuleEngine (regex matching with cache), SmsProcessor (dedup-store-evaluate-push pipeline)
├── push/                       — FeishuPusher (card builder + HTTP), PushRetryWorker
├── db/                         — Room: AppDatabase, SmsLogDao, ReceivedSmsDao, Converters
├── receiver/                   — SmsReceiver (SMS_RECEIVED + SMS_DELIVER), SmsNotificationListener (backup SMS via notification listener), BootReceiver (BOOT_COMPLETED + LOCKED_BOOT + USER_PRESENT)
├── service/                    — SmsForwarderService (foreground service + silent audio + in-service catch-up), ServiceKeepAliveWorker (periodic keep-alive), CatchUpScanner (shared scan logic)
└── ui/
    ├── navigation/             — AppNavigation (routes)
    ├── log/                    — LogScreen + LogViewModel
    ├── rules/                  — RulesScreen + RulesViewModel
    ├── settings/               — SettingsScreen + SettingsViewModel
    ├── doc/                    — DocScreen (instructions, battery, SMS protection)
    └── test/                   — TestScreen + TestViewModel
```

## Build & Run

```bash
# Build debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew :app:testDebugUnitTest

# APK output location
app/build/outputs/apk/debug/sms-forwarder-v{version}-debug.apk
```

If building from China, uncomment and configure proxy settings in `gradle.properties`.

## Key Architecture Decisions

- **Foreground service** is required for OnePlus/ColorOS which aggressively kills background apps
- **`goAsync()`** in SmsReceiver to prevent Android from killing the receiver before coroutine completes
- **Shared OkHttpClient** singleton on `SmsForwarderApp` — injected via constructor into `FeishuPusher`
- **`SmsForwarderService.isRunning`** companion flag tracks service state (avoids deprecated `getRunningServices()`)
- **`ReceivedSms` table** captures ALL incoming SMS (not just matched) because OnePlus hides verification codes from the standard SMS inbox
- **Regex cache** via `ConcurrentHashMap` in `RuleEngine` to avoid recompilation
- **`synchronized(configManager)`** in `RulesViewModel` to prevent read-modify-write races on YAML config
- **Room database version 2** with `fallbackToDestructiveMigration()` (acceptable for personal use)
- **Multi-layer keepalive** — foreground service auto-starts from `Application.onCreate()`, `SmsReceiver.onReceive()`, `BootReceiver`, and `ServiceKeepAliveWorker`; receivers are `directBootAware` with max priority. See `docs/keepalive-tricks.md` for escalation path.
- **Time-aware aggressive keepalive** — silent audio MediaPlayer + 5-min in-service catch-up Handler during configurable work hours (default 10:00–21:00). `SmsForwarderService` reads `KeepaliveConfig` from `AppConfig` every minute to adjust behavior.
- **NotificationListenerService** (`SmsNotificationListener`) — backup SMS detection via notification listener, auto-rebinds on disconnect. Requires user to grant notification access in system settings.
- **Shared `CatchUpScanner`** — extracted from `ServiceKeepAliveWorker` for reuse in `SmsForwarderService`'s in-service Handler-based catch-up loop.

## i18n

- Default language: English (`res/values/strings.xml`)
- Chinese: `res/values-zh/strings.xml`
- All user-facing strings use `stringResource(R.string.xxx)` — no hardcoded strings in Compose code
- App name: "SMS Forwarder" (en) / "短信转发" (zh)

## Permissions

- `RECEIVE_SMS` — core functionality, monitor incoming SMS
- `READ_SMS` — test screen inbox picker + periodic catch-up scan for missed SMS
- `INTERNET` — push to Feishu webhooks
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` — keep service alive
- `RECEIVE_BOOT_COMPLETED` — auto-start on boot
- `POST_NOTIFICATIONS` — foreground service notification (Android 13+)
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` — prompt user to disable battery optimization

## Testing

Unit tests exist for:
- `RuleEngineTest` — regex matching, disabled rules, invalid patterns
- `ConfigManagerTest` — YAML round-trip, missing file handling, parsing
- `FeishuPusherTest` — card JSON structure validation

Run: `./gradlew :app:testDebugUnitTest`

## Distribution

Sideloaded APK only. Not published to Play Store (`RECEIVE_SMS` permission requires Play Store review for distribution).

## Development Workflow

For each round of iteration:
1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`
2. Update `CHANGELOG.md` with new version entry
3. Update `CLAUDE.md` if architecture or conventions changed
4. Build and verify: `./gradlew assembleDebug`
