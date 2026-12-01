# Jupiter IQ v0.9.1 Coverage

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 21  
Database schema: 7

Includes v0.9.0 (scooter auto-start), which was never installed on its own.

## Why: rides 13 and 14 (1 December 2026)

Two rides on v0.8.1 recorded the whole trip from the scooter, but both were marked "partial":

| Ride | Time | GPS | Odometer | Scooter distance |
|---|---|---|---|---|
| 13 | 13:28–14:59 | 25.64 km | 1244.8 → 1270.4 | 25.6 km |
| 14 | 15:04–16:05 | 22.19 km | 1270.4 → 1292.7 | 22.3 km |

- Ride 13: the scooter was switched off at 14:57:49 and the rider walked away at about 5 km/h. The walk kept the ride open for another 73 s and 117 m, so the last reading was more than 60 s before the ride's end. Ride 14 also ends with 34 m of walking, from 16:04:41 until monitoring was stopped.
- Ride 14: the background auto-connect found the scooter at 15:05:42, 71 s after the ride started. GPS had moved 83 m at up to 7 km/h by then. The first reading, 1270.4, equals ride 13's last.

Neither gap could move the odometer's 0.1 km step.

## What changed

- A ride's scooter distance also counts as complete when the GPS track before the first reading and after the last one adds up to 0.2 km or less. Only points between the ride's start and end count. Points recorded while confirming the stop are left out. The 60 s time margin still applies as well.
- Schema 7 re-checks every earlier ride on first open. On the 16:18 backup this makes rides 13 and 14 complete (0.118 km uncovered each). Ride 12 stays partial (3.99 km uncovered).
- `RIDE_NATIVE_DISTANCE` diagnostics include `uncovered_gps_km`.
- 2 new unit tests.

## Road results for v0.7.4 and v0.8.1 (from rides 13 and 14)

- **Auto-reconnect works.** At 13:27:49 the link dropped with status 8, the same failure as the morning's ride 12. A background auto-connect restored it 3 s later with the screen off. Ride 12 had scanned for 15 minutes without finding the scooter.
- **Ride resume works.** Ride 13 stopped for 4.5 minutes at 14:36 and was rejoined at 14:40:45.
- **Auto-connect can be slow.** Reconnecting after the scooter was switched back on took up to about 90 s. With v0.9.0 standby, GPS starts only when the link comes up, so a slow connect delays the GPS start of the ride. The scooter distance only misses what happens before the first reading.

## Known issue: walking after parking counts as riding

Walking speed (about 5 km/h) is above the ride-start threshold of 1.4 m/s. Once the scooter is switched off, a walk keeps the ride open and adds the walk to its GPS distance and duration. With monitoring on all day, a walk within 5 minutes of parking could also rejoin the ride. On 1 December this added about 0.1 km to each ride. The scooter distance is unaffected. Fixed in v0.9.2.

## Verification

- 33/33 JVM tests pass. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Installed by USB on 1 December 2026 over v0.8.1. Backups: `outputs/backups/jupiter-iq-20261201-161509.db` and `jupiter-iq-20261201-161854.db` (laptop only).
- The schema 7 re-check runs when History is opened or monitoring is turned on. It was simulated on the backup, not yet observed on the phone.
