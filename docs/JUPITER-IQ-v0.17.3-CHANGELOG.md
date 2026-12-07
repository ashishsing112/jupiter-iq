# Jupiter IQ v0.17.3 Switched off

Build date: 7 December 2026  
Package: `com.jupiteriq.app`  
Version code: 36  
Database schema: 8 (unchanged)

## Why

The first two rides on v0.17.2 (7 December 2026, 06:16 and 06:52 IST) confirmed the quick connect: telemetry arrived 1.3–1.4 s after the scooter was found, with no dropped links. Phone status also went out through both rides: signal 1–4 bars, battery level 4, 4G/5G, no missed calls.

Ride 24 showed two faults in how rides end:
- **Saved as "interrupted".** The scooter was switched off at 06:56:45 (link lost reading 0 km/h). The phone lost GPS about 30 s later. The normal switched-off ending (`ble_disconnected_stationary`, link lost and standing for 60 s) needed fresh GPS to prove standstill. So the ride waited two more minutes and ended as `gps_and_ble_unavailable`, low confidence, "interrupted". Its end time was right.
- **Moving time longer than the ride.** Moving time was 215 s in a 209 s ride. After the last riding speed, the scooter rolled at walking pace, faster than the 0.8 m/s standstill line, before it was switched off. That rolling counted as moving, though it came after the ride's end.

## What changed

- **Standstill after a lost link.** Fresh GPS still decides. Without fresh GPS, the scooter reading 0 km/h as its link dropped now counts as standing (`RideEndPolicy.standingAfterLinkLoss`), so the ride ends as switched off 60 s later, ending at its last movement. A link lost while the scooter was moving, with GPS stale, is still left to the signal-loss rules. A false "switched off" (a link drop at a stop with the scooter running) costs nothing: moving again within 5 minutes continues the same ride, as for any switched-off stop. The `RIDE_END_CANDIDATE` diagnostic now records `scooter_off=`.
- **Ride times end where the ride ends.** `RideDurations` remembers its totals at the last sample at riding speed (5 km/h, the ride-start threshold). A ride that ends at its last movement rewinds to that point, instead of assuming everything after the end was standing. As a final guard, moving plus stationary time is capped at the ride's length, taking any excess off stationary time first.

## Tests

3 new tests in `RideDurationsTest`:
- ride 24's slow rolling after the last riding speed;
- the cap;
- the four link-loss standstill cases, including ride 24's.

The 6 December replay now goes through the rewind. 97/97 JVM tests pass. Lint: 0 errors, warnings unchanged (43).

## Verification

- Installed by USB on 7 December 2026 over v0.17.2 (laptop backup `outputs/backups/jupiter-iq-20261207-071505.db`).
- **Not yet checked:** a ride where GPS goes stale after switch-off. Rides already saved keep their old figures.
