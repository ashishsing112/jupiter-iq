# Jupiter IQ v0.7.3 GPS Standstill

Build date: 30 November 2026  
Package: `com.jupiteriq.app`  
Version code: 16  
Database schema: 5 (unchanged)

## Why: rides 8 and 9 (30 November 2026)

- Bluetooth was off on the phone for the whole session. The app logged "Bluetooth is off; retrying" 36 times, recorded no BLE session and never sent the status heartbeat, so neither telemetry nor the odometer candidate could be tested.
- Ride 8 (09:47–10:00 IST, 2.18 km, max 55.5 km/h) ended automatically by stationary timeout with high confidence. It was the first road test of the v0.6.5 stop logic, and it worked.
- Ride 8 reported 62% GPS coverage and 4 m 43 s "GPS unavailable", but 12 of its 13 gaps over 10 s happened at 0–6 km/h. GPS was requested with a 2 m minimum distance, so Android sent nothing while the scooter was stopped or crawling. The app counted that silence as an outage, recorded zero stationary time and ran needless GPS recovery.
- One gap was a real dropout: 57 s at about 12 km/h at 09:48, while Samsung Power saving was still on.
- Ride 9 (10:04–10:09, 1.38 km) had 94% coverage and ended when monitoring was stopped manually. Whether rides 8 and 9 were one trip with a 4-minute stop is unconfirmed.

## What changed

- GPS updates are requested every 2 s with **no minimum distance**, so a standstill produces fresh zero-speed fixes instead of a false outage. The existing drift filter keeps these fixes from adding distance.
- When Bluetooth is off:
  - the dashboard shows a red **BLUETOOTH IS OFF** warning, and tapping it opens Android's turn-on-Bluetooth prompt;
  - the monitoring notification starts with "Bluetooth is off: no scooter data".
- `scripts/install.sh` now backs up the database by copying it on the phone and using `adb pull`, then checks the MD5. Streaming it through `exec-out` stalled on weak Wi-Fi debugging links.

## Verification

- 17/17 JVM tests pass. Android lint: 0 errors, 10 warnings.
- Installed over v0.7.2 on 30 November 2026. Backup: `outputs/backups/jupiter-iq-20261130-103627.db` (laptop only, checksum-verified).
- Not yet road-tested. The next ride should show stationary time instead of "GPS unavailable" at stops.
