# Jupiter IQ v0.8.0 Native Telemetry

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 18  
Database schema: 6

## Why

On 30 November 2026, with Bluetooth on and the status heartbeat enabled, the scooter streamed live telemetry for the first time in the MVP. Odometer, range and average economy matched dashboard photographs, and speed tracked GPS. See `JUPITER-IQ-BLE-PROTOCOL-SPEC.md` for the evidence.

## What changed

- **Verified decoders** (`NativeTelemetry`, decoder version `telemetry-2`):
  - odometer: `5A 10` bytes 4–5 ÷ 10
  - speed: `5A 10` byte 2
  - average economy: `5A 19` byte 8
  - range: `5A 19` byte 12

  The decoder registry reports these instead of the old provisional odometer candidate.
- **Scooter ride distance.** Each ride records its first and last odometer readings in four new columns: `native_start_odometer_km`, `native_end_odometer_km`, `native_distance_km` and `native_distance_status`. GPS distance is unchanged.
  - Status is `complete` when readings fall within 60 s of the ride's start and end; only then is a distance stored.
  - Status is `partial` when Bluetooth missed part of the ride, so no scooter distance is shown.
  - A reading up to 2 minutes before ride detection counts as the start, since detection lags the real start.
  - Joined rides keep their original start reading.
- **Schema 6 upgrade** adds the columns and backfills them from packets already captured. On the phone: ride 10 → 3.3 km (GPS 3.28), ride 11 → 1.7 km (GPS 1.73), ride 12 → partial.
- **Dashboard:**
  - Current speed comes from the scooter when a reading is under 3 s old, otherwise from GPS, and the label says which.
  - During a ride, distance shows the scooter odometer distance when available.
  - A new SCOOTER line shows odometer, range, economy and whether the data is live or when it was last seen.
- **Ride history** shows "x.x km scooter (GPS y.yy km)", or flags "scooter data partial".
- The JSON export includes the new ride columns and states the odometer evidence.

## Verification

- 26/26 JVM tests pass, including 7 new `NativeTelemetryTest` cases built from real 30 Nov – 1 Dec frames. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Installed over v0.7.4 by USB on 1 December 2026. Backup: `outputs/backups/jupiter-iq-20261201-112310.db` (laptop only).
- Schema 6 upgrade checked on the phone: integrity ok, all 11 rides, 3,368 GPS points and 16,030 raw packets kept, and backfilled values as above.
- The live dashboard SCOOTER line has not yet been seen with data, because Bluetooth was off at install.

## Known issues

- On 1 December the Bluetooth link dropped after 55 s (status 8) and the app never found the scooter again during the ride.
- Lifetime odometer vs Trip A is unresolved until Trip A is reset once.
