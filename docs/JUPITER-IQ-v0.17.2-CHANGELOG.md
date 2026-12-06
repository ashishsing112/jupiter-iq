# Jupiter IQ v0.17.2 Speedometer times

Build date: 6 December 2026  
Package: `com.jupiteriq.app`  
Version code: 35  
Database schema: 8 (unchanged)

## Why

On 6 December 2026, 19:32–20:00 IST, the phone's GPS gave no fix for the whole trip (network fixes kept arriving, so location updates were registered). The speedometer streamed throughout, and since v0.14.1 it starts and stops rides, so ride 22 was detected and the scooter's odometer gave its distance (3.5 km). But the ride was saved:
- starting and ending at 19:32:18 (0 minutes long);
- with no moving or stationary time;
- with an average speed of 0.

The end time, moving time and stationary time were only updated on GPS fixes. When the ride ended on signal loss, its end was the last GPS fix, which came before the ride started.

## What changed

- **Moving and stationary time come from both sources.** New `RideDurations` takes GPS fixes and the once-a-second speedometer readings on one timeline: each sample closes the interval since the one before, whichever source it came from. A fix stamped earlier than the last speedometer reading is not counted twice.
- **The saved ride stays current without GPS.** While only the speedometer runs, the ride's row (end, duration, times) is refreshed every 10 s, as GPS fixes already did.
- **Signal-loss ends use the last evidence.** A ride ended by `gps_unavailable_timeout`, `gps_and_ble_unavailable` or `service_destroyed` ends at its last GPS fix or last speedometer frame, whichever is later (`RideEndPolicy.signalLossEnd`). The scooter-off cap (no walking after switch-off) still applies.
- **GPS coverage still means GPS.** `gps_unavailable_duration_ms` and the ride screen's GPS COVERAGE count only time covered by GPS fixes. Ride 22 would still show 0 %, not the speedometer's coverage. A stop joined between two parts of one trip counts as stationary, not as a GPS gap, as before.

Distance is unchanged: the ride screens already use the scooter's odometer distance when its coverage is complete.

## Tests

`RideDurationsTest` (6 tests) covers:
- the shared timeline, with a late fix;
- long gaps;
- taking back the confirmation wait after a stop;
- a joined stop;
- the signal-loss end;
- a replay of ride 22's speedometer readings (`scooter-speed-2026-12-06-evening.csv`, one reading a second, no fixes). The replay gives one trip from 19:32 to 19:58, joined across the 4-minute stop at 19:49–19:53, with about 13½ minutes moving, moving plus stationary time equal to the ride's length, and no GPS coverage.

## Verification

- 94/94 JVM tests pass. Lint: 0 errors, warnings unchanged (43).
- Installed by USB on 6 December 2026 over v0.17.1 (laptop backup `outputs/backups/jupiter-iq-20261206-202340.db`).
- **Not yet checked:** a real ride. Rides already saved, including ride 22, keep their old times.
