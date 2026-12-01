# Jupiter IQ v0.9.2 Walk Guard

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 22  
Database schema: 7 (unchanged)

## Why

After rides 13 and 14 on 1 December the rider switched the scooter off and walked away at about 5 km/h. That is above the ride-start threshold of 1.4 m/s, so the app counted the walk as riding:

- Ride 13: 117 m and 73 s of walking after the 14:57:49 switch-off, until GPS faded indoors.
- Ride 14: 34 m of walking after the 16:04:41 switch-off, until monitoring was stopped.

With monitoring on all day (v0.9.0), a longer walk would be added to the ride and keep GPS running. A walk within 5 minutes of parking could even rejoin the ride.

Every Bluetooth drop that day (18:31 on 30 Nov; 09:48, 13:27, 14:57 and 16:04 on 1 Dec) came with the scooter reporting 0 km/h. Two of them were not switch-offs:

- **09:48:** a brief stop. The rider moved off at 20 km/h 16 s later.
- **13:27:** just before setting off.

So a drop at 0 km/h cannot end a ride by itself.

## What changed

- New `ScooterOffGuard`. Once the link drops within 10 s of the scooter last reporting 0 km/h, GPS speeds below 15 km/h read as standstill:
  - Walking cannot start a ride, rejoin a ride, or keep one open.
  - Distance covered meanwhile is held aside.
- **Scooter still running:** the guard ends when the scooter reconnects, when GPS reads 15 km/h or more twice in a row, or when Bluetooth is switched off. The held distance goes back into the ride.
- **Scooter really off:** the existing rule ends the ride 60 s after the drop, at the scooter's last real movement. If monitoring is stopped or GPS is lost first, the ride still ends at that last movement.
- Diagnostics: `SCOOTER_OFF` and `SCOOTER_OFF_CLEARED` events. `RIDE_STOP` gains `scooter_off` and `walk_excluded_m`.
- 5 new unit tests.

## Replay on 1 December data

| Ride | Guard | Effect |
|---|---|---|
| 12 | On at the 09:48:44 drop, off at 20 km/h at 09:49:02 | Unchanged; the 16 m held went back into the ride |
| 13 | On at 14:57:49 | Ends at 14:56:51 (scooter last moved) instead of 14:59:02; 77 m of walking left out |
| 14 | On at 16:04:41 | 33 m of walking left out; manual stop ends at the last movement |

The stored rides 13 and 14 were not rewritten; their GPS figures still include the walks.

## Limitations

- If the scooter really is running after a drop at 0 km/h and does not reconnect, riding below 15 km/h reads as standstill. After 60 s the ride ends, then rejoins when the scooter reconnects or reaches 15 km/h. Auto-connect has reconnected in 3 s.

## Verification

- 38/38 JVM tests pass. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Installed by USB on 1 December 2026 over v0.9.1. Backup: `outputs/backups/jupiter-iq-20261201-162843.db` (laptop only).
- Not yet road-tested.
