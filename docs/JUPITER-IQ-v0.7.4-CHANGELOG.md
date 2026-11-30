# Jupiter IQ v0.7.4 Ride Resume

Build date: 30 November 2026  
Package: `com.jupiteriq.app`  
Version code: 17  
Database schema: 5 (unchanged)

## Why

The 30 November trip (09:47:50–10:09:51 IST, about 3.56 km) was saved as two rides. Ride 8 ended at 10:03 by stationary timeout, with last movement at 10:00:19. Ride 9 started at 10:04:29. Between them the scooter crawled and nearly stopped: 13 m in the 95 s before ride 9.

## What changed

- When a ride ends because the scooter stopped (`stationary_timeout` or `ble_disconnected_stationary`) and movement resumes within **5 minutes** of the last movement, the same ride is reopened instead of creating a new one.
- The stop is added to stationary time. No route or distance is invented across it: the first fix after resuming starts a new distance segment.
- A manual stop (`monitoring_stopped`) never resumes, because that is the user's decision. Neither does signal loss (`gps_unavailable_timeout`, `gps_and_ble_unavailable`), because joining across it would bridge an unknown gap.
- A `RIDE_RESUME` diagnostic records the gap, the previous end reason and the distance so far.
- Resume works within one monitoring session. After the service restarts, a new ride starts as before.
- Rides 8 and 9 already in the database are left unchanged.

## Verification

- 19/19 JVM tests pass, including two new resume-rule tests that use the real ride 8 → 9 timings (4 min 10 s gap). Android lint: 0 errors, 10 warnings.
- Installed over v0.7.3 on 30 November 2026. Backup: `outputs/backups/jupiter-iq-20261130-104517.db` (laptop only).
- Not yet road-tested.
