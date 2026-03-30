# Test Rules Feature — Design Spec

## Overview

Add a "Test Rules" screen to verify regex rules against real or manually-entered SMS messages, with optional push to Feishu.

## Entry Point

FAB on the Rules screen navigates to the Test screen. The existing "Add Rule" FAB becomes a speed dial or the Test button is placed as a secondary action (e.g., outlined FAB or top-bar icon).

## Test Screen

Two input modes:

1. **Pick from inbox** — Reads SMS via `content://sms/inbox` content provider. Shows a scrollable list of recent messages (last 50). Tap one to populate the test fields.
2. **Manual input** — Two text fields: Sender and Body. Always visible at the top.

**Flow:**
1. User provides SMS (from inbox or manual input) → taps "Test"
2. `RuleEngine.evaluate()` runs against all enabled rules
3. Results displayed: matched rules (green, with "Push" button) and unmatched rules (gray)
4. Tapping "Push" on a matched rule sends the Feishu card and shows inline success/fail

## Permissions

- `READ_SMS` added to manifest
- Runtime permission requested only when user taps "Pick from Inbox"
- If denied, only manual input is available

## Window Insets

All screens must respect system window insets (status bar, navigation bar) — no content behind the status bar. Apply `WindowInsets.systemBars` padding to top-level layouts.

## Files

- Create: `ui/test/TestScreen.kt`
- Create: `ui/test/TestViewModel.kt`
- Modify: `ui/rules/RulesScreen.kt` — change FAB to navigate to Test screen (move "Add Rule" to a top-bar action or secondary FAB)
- Modify: `ui/navigation/AppNavigation.kt` — add Test route
- Modify: `AndroidManifest.xml` — add `READ_SMS` permission
- Modify: `MainActivity.kt` — apply system bar insets to Scaffold
