# SMS Forwarder — Changelog

## v1.9.2 (versionCode 12) — 2026-04-10

### Bug Fixes
- **Duplicate forwarding**: Fixed race condition where SmsReceiver, SmsNotificationListener, and CatchUpScanner could all forward the same SMS. Added Mutex for atomic dedup check+insert in SmsProcessor.
- **All rules matching**: SmsNotificationListener no longer extracts truncated notification text (which matched different rules). Now triggers a CatchUpScanner scan using actual SMS inbox data instead.
- **First-match enforcement**: Added `RuleEngine.evaluateFirst()` — stops at first matching rule in config order instead of evaluating all.
- **Laggy forwarding**: CatchUpScanner now defaults to scanning last hour when received_sms table is empty (previously returned early doing nothing). First catch-up scan runs 30s after service start instead of 5–15 minutes.

## v1.9 (versionCode 10) — 2026-04-09

### Aggressive Keepalive

- **Time-aware aggressive mode**: silent audio playback + 5-min catch-up scan during configurable work hours (default 10:00–21:00)
- **NotificationListenerService**: backup SMS detection when broadcast is missed by OS
- **OnePlus/OPPO auto-start**: deep link to vendor auto-start whitelist settings
- **Keepalive settings UI**: configure aggressive hours, grant notification access, open auto-start settings
- Extracted shared CatchUpScanner utility from ServiceKeepAliveWorker

## v1.8 (versionCode 9) — 2026-03-31

### Bug Fixes
- **SMS not forwarded when UI is closed** — foreground service now auto-starts from `Application.onCreate()` and `SmsReceiver.onReceive()`, so the service self-heals whenever the process is alive (not just when UI opens or device boots).

### Improvements
- **Max intent-filter priority** (`2147483647`) on SMS and boot receivers — receive broadcasts before all other apps.
- **`SMS_DELIVER` action** — second SMS broadcast channel for additional reliability.
- **`directBootAware=true`** on receivers — work even before device unlock after reboot.
- **`LOCKED_BOOT_COMPLETED` + `USER_PRESENT`** boot actions — service restarts earlier on boot and on screen unlock.
- Added `docs/keepalive-tricks.md` documenting escalation path for more aggressive keepalive if needed.
- Added README.md linking to CLAUDE.md for GitHub display.
- Updated CLAUDE.md with device scope (OnePlus 15 only) and keepalive architecture notes.

---

## v1.7 (versionCode 8) — 2026-03-31

### Bug Fixes
- **Inbox picker dedup** — fixed duplicate SMS in "从收件箱选择" list caused by PDU timestamp vs system `date` mismatch. Dedup now uses sender+body only.
- **SMS processing dedup** — replaced exact-timestamp dedup with ±5 min time-window match to handle both broadcast and catch-up scan paths using different timestamp sources.
- **Battery optimization prompt** — now only shows once (persisted via SharedPreferences) instead of every app launch.
- **Service restart crash** — wrapped foreground service restart in try-catch to handle `ForegroundServiceStartNotAllowedException` on Android 12+.

### Improvements
- Updated CLAUDE.md project structure, APK output path, and permission descriptions.

---

## v1.6 (versionCode 7) — 2026-03-31

### New Features
- **Catch-up SMS scan** — periodic WorkManager job (every ~15 min) scans system SMS inbox for messages missed due to Doze mode or killed service. Dedup prevents double-processing.
- **Proactive battery optimization prompt** — automatically requests battery optimization exemption on app start instead of requiring manual action in Doc tab.
- **Service keep-alive** — WorkManager periodically restarts the foreground service if killed by the OS.

### Improvements
- Extracted shared SMS processing logic into `SmsProcessor` for reuse between broadcast receiver and catch-up scanner.
- `READ_SMS` permission now requested on startup (needed for catch-up scan).

---

## v1.5 (versionCode 6) — 2026-03-31

### Bug Fixes
- **Accurate SMS timestamps** — use SMS PDU timestamp (carrier SMSC time) instead of `System.currentTimeMillis()`, so timestamps are correct even when broadcast delivery is delayed by Doze mode.
- **Deduplicate SMS broadcasts** — prevent duplicate entries when Android re-delivers `SMS_RECEIVED` broadcasts after Doze exit. Skips processing if same (sender, body, timestamp) already exists.

---

## v1.4 (versionCode 5) — 2026-03-30

### New Features
- **Doc tab** — new 4th navigation tab merging battery optimization guide, SMS protection instructions, Feishu bot setup, and FAQ into a single "Doc" (文档) screen. Removed redundant content from Settings.
- **First-match rule** — SMS forwarding now stops after the first matching rule. Test screen shows "Will forward (first match)" vs. "Matched (skipped)" for clarity.
- **Export config** — new button on Rules screen generates YAML config and opens Android share sheet for copy/save/share.

### Improvements
- CLAUDE.md now documents the version bump workflow for each iteration.

---

## v1.3 (versionCode 4) — 2026-03-30

### New Features
- **i18n support** — full Chinese/English localization, including app name ("短信转发" / "SMS Forwarder"), all UI screens, dialogs, instructions, and notifications. Language follows system locale.

---

## v1.2 (versionCode 3) — 2026-03-30

### New Features
- **Test Rules screen** — test regex rules against SMS messages with optional push to Feishu
  - Manual input (sender + body) or pick from inbox
  - Shows matched/unmatched rules with "Push" button for end-to-end testing
  - Back navigation via TopAppBar
- **In-app received SMS log** — all incoming SMS captured in `received_sms` Room table, ensuring verification codes hidden by OS still appear in "Pick from Inbox"
- **Broader SMS query** — reads from `content://sms` (all categories) instead of just `content://sms/inbox` to surface verification codes filtered by OS
- **Sync confirmation dialog** — "Sync Now" fetches remote config, shows rule details, requires user confirmation before applying
- **Instructions page** (Chinese) — accessible from Settings, covers Feishu bot setup, rule configuration, testing, remote config YAML format, and troubleshooting
- **SMS protection instruction** — Settings card guiding users to disable 验证码安全保护 in system SMS app
- **Service status toggle** — Switch in Settings to start/stop the forwarding service
- **Custom app icon** — blue circle with message bubble, forward arrows, and sparkles

### Bug Fixes
- **SmsReceiver unmanaged coroutine** — added `goAsync()` + `pendingResult.finish()` to prevent Android from killing the receiver mid-work
- **OkHttpClient per instance** — shared singleton on `SmsForwarderApp`, injected via constructor
- **Remote sync overwrites local config** — now merges only rules, preserves local `remoteConfigUrl`
- **Regex compiled on every SMS** — `ConcurrentHashMap` cache in `RuleEngine`
- **RulesViewModel read-modify-write race** — `synchronized(configManager)` blocks
- **Deprecated `getRunningServices()`** — replaced with `SmsForwarderService.isRunning` companion flag
- **Nested scroll crash in TestScreen** — replaced nested `LazyColumn` with single `LazyColumn` + scrollable `Column` for inbox
- **Push state race condition** — stable ID-based tracking instead of index-based
- **Room TypeConverter** — explicit `Converters` class for `PushStatus` enum
- **Scrollable inbox picker** — inbox message list now scrolls within container

### UI Improvements
- Side-by-side FABs on Rules screen (Test + Add, same size)
- Material3 theme colors throughout (removed hard-coded hex)
- Edge-to-edge display with proper window insets
- Settings screen scrollable for additional cards

---

## v1.0 (versionCode 1) — 2026-03-30

### Initial Release
- Background SMS monitoring via manifest-registered `BroadcastReceiver`
- Foreground service for reliable operation on OnePlus/ColorOS
- Configurable regex rules (multiple patterns per rule, per-rule webhook)
- Feishu rich card notifications via custom bot webhook
- Retry with exponential backoff (WorkManager, 3 attempts)
- YAML config with remote sync support
- Room database for forwarding log (auto-pruned to 500 entries)
- Auto-start on boot via `BOOT_COMPLETED` receiver
- Jetpack Compose + Material 3 UI with 3 screens (Log, Rules, Settings)
- Battery optimization bypass guidance
