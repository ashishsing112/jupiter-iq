# Jupiter IQ v0.30.1 No walks

Build date: 11 December 2026  
Package: `com.jupiteriq.app`  
Version code: 61  
Database schema: 8 (unchanged)

## Why

On 11 December two walks were recorded as rides, with the scooter not connected:

- **Ride 37, 06:28:** GPS at 6.5 km/h, 3 m. It ended at once.
- **Ride 39, 13:26:** 0.24 km, with GPS reading up to 13.4 km/h on four fixes in a row at 19–42 m accuracy.

A ride started on two readings at 1.4 m/s (5 km/h). That's walking pace, and with only GPS to go on, a walk looks the same as pulling away.

## What changed

- **Scooter not connected:** a ride starts only when GPS reads **15 km/h or more on two fixes in a row** (`RideDetector.GPS_ONLY_START_SPEED_MPS`). A reading under 15 starts the count again.
- **Scooter connected:** unchanged. Two readings at 5 km/h still start a ride, whether the speed comes from the speedometer or GPS.
- **Once a ride is going:** walking pace still counts as moving, so slow traffic doesn't end it. Ending rules are unchanged.
- Resuming a ride after a short stop goes through the same start, so walking away from the parked scooter doesn't resume one.

## Checked against the recorded rides

Replaying every ride's GPS speeds through each candidate rule:

| Rule (scooter not connected) | Walks that would start | Real rides over 500 m missed |
|---|---|---|
| 12 km/h, 3 fixes | ride 39 (and short ride 33, a real ride with the scooter connected) | none |
| **15 km/h, 2 fixes** | **none** | **none** |
| 15 km/h, 3 fixes | none | none |
| 18 km/h, 3 fixes | none | ride 25 |

15 km/h on 2 fixes keeps every real ride and drops both walks. Detection comes a little later on a GPS-only ride, median 14 s after the first moving fix, so the first few tens of metres of pulling away aren't counted.

## Verification

- 121/121 JVM tests. Four are new in `RideDetectorTest`, including a replay of ride 39's real GPS speeds that must not start a ride. Lint: 0 errors.
- Installed by USB. Monitoring is running.
- Not yet tested on a real walk or ride with this version.
