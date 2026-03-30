# SMS Forwarder — Design Spec

## Overview

An Android app that runs in the background, monitors incoming SMS messages, matches them against user-configured regex rules, and forwards matching messages to Feishu custom bot webhooks as rich card notifications.

**Target device:** OnePlus 15, Android 16
**Distribution:** Sideloaded APK (personal use only)
**Tech stack:** Kotlin, Jetpack Compose, Material 3

## Architecture

Four layers:

1. **SMS Receiver** — Manifest-registered `BroadcastReceiver` for `SMS_RECEIVED`. Extracts sender and body, passes to the rule engine.
2. **Rule Engine** — Evaluates SMS against all enabled rules. A rule matches if *any* of its regex patterns matches the SMS body.
3. **Push Service** — Foreground service (persistent notification) that stays alive. Sends Feishu rich card via OkHttp. On failure, retries via WorkManager.
4. **UI Layer** — Jetpack Compose: rule management, config sync, message log.

### Data Flow

```
SMS arrives → BroadcastReceiver → Rule Engine (match?)
    → yes → Push to Feishu webhook → Log result (success/fail) to Room DB
    → no  → discard (no log)
```

## Config & Rule Model

Config is stored as YAML in app internal storage (`config.yaml`), managed via in-app UI.

```yaml
rules:
  - name: "Verification Codes"
    patterns:
      - "\\d{4,6}"
      - "验证码"
    webhook: "https://open.feishu.cn/open-apis/bot/v2/hook/xxx-yyy"
    enabled: true
  - name: "Bank Alerts"
    patterns:
      - "余额|转账|消费"
    webhook: "https://open.feishu.cn/open-apis/bot/v2/hook/aaa-bbb"
    enabled: true
remote_config_url: "https://example.com/sms-forwarder.yaml"
```

- Each rule: name, list of regex patterns, webhook URL, enabled flag.
- A rule matches if **any** pattern matches the SMS body.
- Remote config URL is optional — pull to overwrite local config.
- Library: SnakeYAML.

## Feishu Rich Card Format

POST to the webhook URL with an interactive card:

```json
{
  "msg_type": "interactive",
  "card": {
    "header": {
      "title": { "tag": "plain_text", "content": "SMS Forward Alert" },
      "template": "blue"
    },
    "elements": [
      {
        "tag": "div",
        "fields": [
          { "is_short": true, "text": { "tag": "lark_md", "content": "**Sender**\n10086" } },
          { "is_short": true, "text": { "tag": "lark_md", "content": "**Rule**\nVerification Codes" } },
          { "is_short": false, "text": { "tag": "lark_md", "content": "**Content**\nYour code is 123456" } },
          { "is_short": true, "text": { "tag": "lark_md", "content": "**Time**\n2026-03-30 17:30:00" } }
        ]
      }
    ]
  }
}
```

## Retry Strategy

- OkHttp call fails or returns non-2xx → WorkManager enqueues retry.
- Exponential backoff: 30s, 2min, 8min (3 attempts total).
- After 3 failures, mark as failed and log.

## Log Storage

Room database, single table:

| Column         | Type                          |
|----------------|-------------------------------|
| id             | Long (auto-increment PK)     |
| sender         | String                        |
| body           | String                        |
| matched_rule   | String                        |
| webhook_url    | String                        |
| status         | enum: SUCCESS, FAILED, PENDING|
| timestamp      | Long (epoch millis)           |
| error_message  | String? (nullable)            |

Auto-pruned to last 500 entries.

## UI Screens

Three screens, Jetpack Compose + Material 3:

1. **Main / Log Screen** — List of recent forwarded messages with status indicators (green=success, red=failed). Pull-to-refresh.
2. **Rules Screen** — List of rules with add/edit/delete. Each rule form: name, patterns (one per line), webhook URL, enabled toggle.
3. **Settings Screen** — Remote config URL, manual sync button, battery optimization guide link, service status toggle.

## Permissions

**Runtime (requested on first launch):**
- `RECEIVE_SMS`
- `POST_NOTIFICATIONS` (Android 13+)

**Manifest-declared:**
- `RECEIVE_BOOT_COMPLETED`
- `FOREGROUND_SERVICE`
- `FOREGROUND_SERVICE_SPECIAL_USE`
- `INTERNET`

## Boot & Lifecycle

- `BootReceiver` listens for `BOOT_COMPLETED` → starts `SmsForwarderService`.
- `SmsForwarderService` is a foreground service with a persistent notification ("SMS Forwarder is running").
- The service ensures the SMS receiver is active and the app process stays alive despite OnePlus/ColorOS aggressive battery optimization.
- First-launch setup guide prompts user to disable battery optimization for the app.

## Dependencies

- **Jetpack Compose + Material 3** — UI
- **Room** — Local database for logs
- **OkHttp** — HTTP client for Feishu webhooks
- **WorkManager** — Retry scheduling
- **SnakeYAML** — Config parsing
- **Navigation Compose** — Screen navigation
