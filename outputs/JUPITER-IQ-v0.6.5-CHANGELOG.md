# Jupiter IQ v0.6.5 Reliability Alpha

Build date: 28 November 2026

## Main reliability changes

- Added a ten-second GPS watchdog that runs independently of location callbacks.
- Added GPS health states: acquiring, healthy, degraded, stale/recovering, and unavailable/recovering.
- Added controlled location-provider re-registration after a stale GPS fix.
- Fixed the v0.6.4 failure where a stale last-known speed could keep a ride open indefinitely.
- Added multi-signal termination for prolonged loss of both usable location and BLE.
- Added a ten-minute fail-safe for a total usable-location outage, even if BLE remains connected.
- Increased BLE-disconnect/stationary confirmation to 60 seconds to reduce traffic-signal ride splitting.
- Added an explicit ride state model and independent timer evaluation.
- Added service-restart recovery: an orphaned recording is preserved and marked interrupted.
- Added a partial wake lock while monitoring to improve screen-off reliability.
- Added an in-app battery/background warning and shortcut to Android battery settings.

## Statistics and data quality

- Separates moving, stationary, and GPS-unavailable duration.
- Uses moving time for the recorded average speed.
- Stores session-close time separately from the estimated physical ride end.
- Stores termination reason and confidence.
- Stores GPS coverage percentage and quality status (`good`, `partial`, or `interrupted`).
- Records rejected location count and rejected distance.
- Rejects cached/stale timestamps, out-of-order points, long-gap bridging, implausible jumps, and stationary drift without fabricating missing distance.
- Ride History now displays moving/session duration, GPS coverage, status, and termination reason.
- Historical v0.6.4 rides are explicitly labelled legacy; unavailable coverage is not displayed as 0%.

## Calibration

- Completes the known Trip A calibration from 1203.0 km to 1230.4 km using the 28 November dashboard observation.
- Preserves the historical GPS distances; no multiplier or correction is applied.
- Calibration history now compares dashboard distance with recorded GPS coverage.

## BLE investigation

- Removes the unnecessary MTU request before CCCD configuration, leaving the GATT queue clear.
- Selects notification or indication according to the characteristic properties.
- Records discovered services, characteristic properties, descriptor permissions, bond state, CCCD enqueue result, and callback result.
- Still sends no scooter-setting or vehicle-control commands. The only remote write remains the standard CCCD subscription request.

## Verification completed

- Android build: successful.
- Unit tests: 5 passed, 0 failed.
- Lint: 0 errors; 12 non-blocking localization/tool-version warnings.
- v3 → v4 database migration replay: integrity `ok`; legacy rides preserved.

## Not yet verified

- v0.6.5 has not yet completed a real road ride.
- Samsung power saving can still restrict hardware/location behaviour; unrestricted battery use is recommended.
- CCCD callback status 4 remains unresolved until the richer v0.6.5 BLE evidence is collected.
- Native scooter telemetry remains unverified and is never shown as authoritative vehicle data.
- Signal-loss ride endings are deliberately labelled low-confidence/interrupted.
