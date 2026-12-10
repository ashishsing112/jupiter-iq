# Jupiter IQ v0.24.0 Slim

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
