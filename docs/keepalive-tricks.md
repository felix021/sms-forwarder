# Aggressive Keepalive Tricks (For Future Reference)

If the current keepalive strategy proves insufficient on OnePlus 15 or other Chinese ROMs, consider these additional techniques (observed in mature SMS forwarder apps):

## Currently Implemented
- Foreground service with `START_STICKY`
- `directBootAware=true` on receivers
- Max intent-filter priority (`2147483647`)
- Multiple SMS broadcast actions (`SMS_RECEIVED` + `SMS_DELIVER`)
- Multiple boot actions (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `USER_PRESENT`)
- WorkManager periodic keep-alive + catch-up scan (15 min)
- Battery optimization exemption prompt
- Auto-start foreground service from `Application.onCreate()` and `SmsReceiver.onReceive()`
- **Silent audio playback** — loops silent WAV via MediaPlayer during aggressive hours to prevent ColorOS process kill
- **NotificationListenerService** — captures SMS notifications as fallback when broadcast is missed; auto-rebinds on disconnect
- **In-service catch-up Handler** — 5-min scan during aggressive hours, 15-min off hours (supplements WorkManager 15-min fallback)
- **Vendor auto-start whitelist** — detects OnePlus/OPPO and opens correct settings activity
- **Time-aware scheduling** — configurable aggressive hours (default 10:00–21:00) to balance reliability vs battery

## Not Yet Implemented (Escalation Path)

### Medium Complexity
- **OPPO/OnePlus-specific broadcast** — register `OppoSpeechAssist.SMS_RECEIVED` for additional delivery channel
- **Back button -> Home** — override back press to minimize instead of exit, keeping the process alive

### High Complexity / Aggressive
- **Cactus dual-process guard** — two processes watch each other and restart the dead one
- **1-pixel invisible Activity** — keep app "in foreground" (Android P and below only)
- **JobScheduler periodic work** — system-level scheduling that survives app kills
- **Exclude from Recents** — reduce visibility to task killers
- **Global exception handler** — catch crashes without losing the service

## Reference
Source: `~/claude/sms-forwarder-tricks.md` — analysis of pppscn/SmsForwarder keepalive strategies.
