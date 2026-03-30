# SMS Forwarder — Code Reviews

## Review #1 (10 issues) — All Fixed

| # | Issue | Fix |
|---|---|---|
| 1 | Unmanaged coroutine in SmsReceiver | `goAsync()` + `pendingResult.finish()` in `finally` |
| 2 | OkHttpClient per FeishuPusher instance | Shared singleton on `SmsForwarderApp`, constructor injection |
| 3 | Remote sync overwrites local config | `localConfig.copy(rules = remoteConfig.rules)` |
| 4 | Regex compiled on every SMS | `ConcurrentHashMap` regex cache in `RuleEngine` |
| 5 | Read-modify-write race in RulesViewModel | `synchronized(configManager)` blocks |
| 6 | Static `lateinit var instance` | `httpClient` as `val` on Application |
| 7 | `.kotlin/` untracked | Added to `.gitignore` |
| 8 | `gradlew` modified | Acceptable |
| 9 | Release `isMinifyEnabled = false` | Fine for personal use |
| 10 | No Room TypeConverter for PushStatus | `Converters.kt` added |

## Review #2 (3 issues) — All Fixed

| # | Issue | Fix |
|---|---|---|
| 1 | Deprecated `getRunningServices()` | `SmsForwarderService.isRunning` static flag via `onCreate`/`onDestroy` |
| 2 | Optimistic service state toggle | Reads from authoritative `isRunning` flag |
| 3 | Unbounded regex cache | Acceptable — small, infrequent pattern set |

## Review #3 — Test Rules Feature (2026-03-30)

**Range:** `575beee..a11f712` | **Status: Requires Fixes**

### Spec Compliance

All spec requirements implemented: FAB entry point, inbox picker (50 msgs), manual input, rule evaluation with match/unmatch display, push to Feishu, `READ_SMS` runtime permission, `enableEdgeToEdge()`.

### Critical Issues

| # | Issue | Location | Details |
|---|---|---|---|
| C1 | `LazyColumn` nested in scrollable `Column` — will crash | `TestScreen.kt:122-138` | Compose anti-pattern; `IllegalStateException` on nested same-direction scrolling. Fix: single `LazyColumn` with heterogeneous item types, or non-lazy `Column` with `heightIn(max)`. |
| C2 | Race condition in `pushToFeishu` — index-based update | `TestViewModel.kt:102-123` | Captured index becomes stale if user re-tests mid-push. Fix: use unique ID to locate result at update time. |

### Important Issues

| # | Issue | Location | Details |
|---|---|---|---|
| I1 | Redundant `enabled` filter — double-filtering | `TestViewModel.kt:92-100` | `evaluate()` already filters enabled; `runTest()` filters again. Remove one. |
| I2 | Sender not passed to rule engine | `TestViewModel.kt:93-94` | UI collects sender but engine only checks body. Misleading if sender matching expected. |
| I3 | `.gitignore.swp` committed as binary | `.gitignore.swp` | Vim swap file in repo. `git rm` and add `*.swp` to `.gitignore`. |
| I4 | No tests for `TestViewModel` | `app/src/test/` | Non-trivial mapping and state logic untested. |
| I5 | No back navigation on Test screen | `TestScreen.kt` | No top app bar or back button; relies on system back only. |

### Minor Issues

| # | Issue | Location |
|---|---|---|
| M1 | `SimpleDateFormat` allocated on every recomposition | `TestScreen.kt:157` |
| M2 | Hard-coded colors instead of theme attributes | `TestScreen.kt:189,190,214` |
| M3 | Stringly-typed push status (`"pushing"`, `"success"`) | `TestViewModel.kt:28` |
| M4 | Sender field not validated for Test button | `TestScreen.kt:113` |

### Assessment

**Ready to merge?** No — requires fixes.

Ship-blocked by C1 (crash) and C2 (correctness). Fix those plus I3 (.swp cleanup) before merging.
