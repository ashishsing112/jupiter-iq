# Jupiter IQ v0.24.0 Slim (and v0.24.1, v0.24.2)

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 51  
Database schema: 8 (unchanged)

## Why

The rider wanted the app lighter. The app itself is about 0.3 MB; its data was about 170 MB on 10 December:

| What | Size |
|---|---|
| Raw Bluetooth research log (`ble_raw_packets`: each packet as bytes and as text, with two indexes) | ≈ 88 MB |
| Decoded scooter frames (`telemetry`), used by rides, charts and stats | ≈ 27 MB |
| `files/before-restore.db`, written by the 3 Dec restore and never read | 51 MB |
| Rides, routes and diagnostics | ≈ 2 MB |

The rider chose to slim down on the phone rather than move storage to the cloud.

## What changed

- **The raw research log is off by default.** Bluetooth intelligence has a switch, "Raw packet research log", for capturing something new. Sessions, events and GATT inventories, which are small, are still recorded. `telemetry` keeps every decoded frame, so rides, charts, stats and exports lose nothing.
- **More → Your data → "Free up space":**
  - shows what the app stores, the number of raw packets and the leftover copy's size;
  - asks before deleting, with "Back up first" offered;
  - refuses while a ride records;
  - pauses monitoring, empties `ble_raw_packets` and `ble_frame_statistics`, deletes the leftover copy, `VACUUM`s the database, restarts monitoring and reports the new size.
- The raw log is still read only when an old pre-schema-7 backup is restored and upgraded, and that uses the backup's own copy.

## Verification

- 105/105 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 10 December 2026. Laptop backups of everything Free up space removes: `outputs/backups/jupiter-iq-20261210-120741.db`, the full database with the raw log, and `before-restore-20261203-from-phone.db`, the leftover copy, intact with 16 rides.
- The dialog on the phone read: "Jupiter IQ stores 169 MB … 265,829 packets … Leftover copy from a restore: 50 MB".

## Result on the phone (10 December 2026)

After the rider confirmed, Free up space took the database from 118 MB to 29 MB and removed the 51 MB leftover copy: from 169 MB down to about 30 MB. The phone copy afterwards passed `quick_check`, with all 32 rides, 229,126 decoded frames and 0 raw packets.

## v0.24.1: monitoring resumes after Free up space

Version code 52. Monitoring stopped at 13:35 for the cleanup and was still off 90 minutes later. The restart ran only from the More screen's callback once compaction ended, and Home turns monitoring on only on a fresh launch, so nothing else brought it back.

- Free up space now records that it paused monitoring (`monitoring_resume_pending`) before stopping it.
- When the cleanup ends, monitoring restarts from the application context, whether or not More is still open; the result dialog is skipped if the screen has closed.
- If Android refuses the start because the rider has left the app, Home restarts monitoring the next time it is shown.

Verified: 105/105 tests, lint 0 errors (38 warnings), installed by USB, monitoring running in the foreground afterwards.

## v0.24.2: every screen change is a cut

Version code 53. Tapping another ride in the ride screen's "Today so far" bars still slid in with Android's default animation, as did opening a ride from History, "Ride details ›", Done and Back. The theme's `windowAnimationStyle` of `@null` did not remove it; only the tab bar, which asks for no animation itself, cut.

- The theme now names its own activity animations (`JupiterIQ.Cut`), each a zero-length `@anim/cut`, so every screen opens and closes without motion.
- Switching rides from the day bars also asks for no animation directly, as the tab bar does.

Verified on the phone by screen recording: the switch from the 19:10 ride to the 18:11 ride, and Done back to History, each change in a single frame. 105/105 tests, lint 0 errors (38 warnings).
