# Jupiter IQ v0.14.1 Speedometer rides

Build date: 5 December 2026  
Package: `com.jupiteriq.app`  
Version code: 30  
Database schema: 8 (unchanged)

## Why

On 5 December 2026 two trips went largely unrecorded, although the scooter was connected and streaming its speed the whole time:

- **Morning, 11:05–11:30.** Ride 20 recorded 11:05–11:19 and then ended on the stationary timeout during a 3½-minute stop. The scooter moved again at 11:23 (1324.7 → 1326.4 km) and no ride started.
- **To the pump and back, 12:19–12:42** (1328.9 → 1331.8 km, fill-up at 1329.4 km). No ride at all.

Ride detection was fed only from accepted GPS fixes. The phone was in power saving, and GPS was stale or unavailable for most of both trips (for example 12:25–12:33 and 12:34–12:42), so the speedometer, though live, never reached the detector. A second flaw would have cut such rides short: ten minutes without GPS ended a ride (`gps_unavailable_timeout`) even while the scooter showed it moving.

The app has no data for 11:30–12:19, when about 2.5 km were ridden: the scooter's link had dropped and did not reconnect until monitoring was restarted.

## What changed

- **The speedometer drives ride detection directly,** once a second, whenever it is live (scooter speed source chosen, scooter connected, reading under 3 seconds old). Rides start, pause and resume on it with or without a GPS fix. GPS fixes still record the route, and drive detection only when the speedometer is not live.
- **No GPS-outage end while the speedometer is live.** The ride ends on the scooter's own evidence instead: standing still for 3 minutes, or switched off.
- **Fuel screen:** removed a doubled space in the mileage explanation.

## Code

- `RideMonitoringService.sampleScooterSpeed`, called from `handleNative` at most once a second (`SpeedSource.SCOOTER_SAMPLE_MS`). `onLocationChanged` samples the detector only when the speedometer is not live; the watchdog passes the speedometer's state to `RideDetector.tick` and `RideEndPolicy.signalLossReason`.
- `RideEndPolicy.signalLossReason` takes `scooterSpeedLive` and returns no end while it is true.
- New `ScooterSpeedReplayTest` replays the day's speedometer (`src/test/resources/scooter-speed-2026-12-05.csv`, 2,708 one-second readings, top speed 50 km/h) with no GPS. It finds exactly two trips: 11:05–11:30, joined across the 11:19 stop, and 12:19–12:42, joined across the fill-up.
- One more case in `RideDetectorTest` for the live-speedometer rule.

## Known limits

- Moving and stationary time still come from GPS fixes, so a ride recorded mostly without GPS shows its time largely as "GPS unavailable", and its GPS distance is short. The scooter's odometer distance is recorded as before.
- The two trips of 5 December are not rebuilt: the app does not create rides after the fact.

## Verification

- 74/74 JVM tests pass. Android lint: 0 errors; warnings unchanged in kind (hard-coded UI text, the known `ViewConstructor`).
- Installed by USB on 5 December 2026 over v0.14.0 (laptop backup `outputs/backups/jupiter-iq-20261205-145221.db`). The Fuel screen kept both fill-ups and the 31.7 km/l mileage, with the explanation's spacing fixed. Monitoring started ("Waiting for movement / Looking for the scooter • GPS finding position") and stopped cleanly, with no crash. The fix itself needs a ride to confirm.
