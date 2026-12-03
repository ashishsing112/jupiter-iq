# Jupiter IQ v0.13.0 Dashboard

Build date: 3 December 2026  
Package: `com.jupiteriq.app`  
Version code: 28  
Database schema: 8 (unchanged)

## Why

The main screen was a developer test bench: raw status strings ("BLE: observing telemetry"), a permanent battery notice, and eleven buttons, most of them research tools and settings. This finishes the roadmap's product-experience phase (Phase C) apart from navigation.

## What changed

- **The dashboard is rebuilt around riding:**
  - **Status in plain words:** "Monitoring is off" / "Waiting for scooter" / "Recording ride", with one line below such as "Scooter connected • GPS good" or "Looking for the scooter • GPS sleeping until the scooter is on".
  - **Warnings appear only when something is wrong,** each saying what to tap to fix it: Bluetooth off, battery restrictions, the status heartbeat off (no scooter data), or no backup in two weeks.
  - **A ride card** with large current speed and its source, this ride's distance, time and top speed, and the scooter's odometer, range and economy. With monitoring off it shows them as last seen, with the time.
  - **Today and this week** totals, and the last ride. Tapping the totals opens history, and tapping the last ride opens its ride screen.
  - **Three ways onward:** Ride history, Fuel, and More.
- **New More screen** holding everything else, in sections:
  - **Your data:** back up (with the time of the last backup), restore, JSON export.
  - **Riding:** GPS mode, speed source, battery and background settings.
  - **Scooter and diagnostics:** Bluetooth intelligence (status heartbeat), Trip A distance check.
  - **About:** how the app works, and the installed version and schema.
- **The version lives only in `build.gradle`.** The screen, the export and the `SERVICE_CREATE` diagnostic read it at runtime, and the export reads the schema number from `RideDatabase`.
- **Fix:** mid-sentence day names lower-cased whole dates ("tue, 1 dec"). Only "today" and "yesterday" are lower-cased now.

## Code

- New `DashboardText` (plain-word status and the backup reminder rule) and `MoreActivity`. Backup, restore and export moved from `MainActivity` to `MoreActivity`; the last backup time is kept in the setting `last_backup_ms`, which backups do not carry.
- `Ui.version` and `Ui.card`; `RideHistory.dayInSentence`.
- 6 new unit tests (`DashboardTextTest`, plus one in `RideHistoryTest`).

## Verification

- 69/69 JVM tests pass. Android lint: 0 errors, about 25 warnings (hard-coded UI text, and the known `ViewConstructor` on `RouteView`).
- Installed by USB on 3 December 2026 over v0.12.0 (laptop backup `outputs/backups/jupiter-iq-20261203-112152.db`). On the phone:
  - With monitoring off, the dashboard showed "Monitoring is off / Rides are not being recorded", the ride card with the scooter last seen at 10:02 (odometer 1309.2 km, range 63 km, 38 km/l), today 3.6 km and this week 72 km, and the last ride (09:49–10:01, 3.6 km). Tapping the last ride opened its ride screen.
  - The backup reminder showed (no backup time was recorded before this version). **Back up data** on More saved a backup, More then read "Last backup: today at 11:23", and the reminder disappeared.
  - The GPS mode button switched both ways and saved the setting.
  - Monitoring was turned on briefly. The status read "Waiting for movement / Looking for the scooter • GPS good". It was then turned off again, as found.
- Not seen on the phone: the dashboard during a ride, and the Bluetooth, battery and heartbeat warnings, none of which applied.
