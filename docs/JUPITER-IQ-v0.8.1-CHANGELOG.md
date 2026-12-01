# Jupiter IQ v0.8.1 Auto Reconnect

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 19  
Database schema: 6 (unchanged)

## Why: the 1 December ride

- At 09:48:44 the link failed with status 8, 5 s after the last frame (09:48:39). The scooter was still running: the ride continued to 10:03. In the final seconds frames arrived in bursts (median 4 ms apart instead of about 110 ms), which suggests a weak radio link.
- The app then scanned every ~55 s for 15 minutes and never saw the scooter.
- Jupiter IQ rediscovered the scooter with an unfiltered scan, which Android pauses while the screen is off. TVS Connect instead uses address-filtered scans and `autoConnect=true` connections.
- The case is not proven. On 27 Nov, v0.6.1 reconnected 16 times mid-ride with the same unfiltered scan, and neither ride logged screen state.

## What changed

- Scans are filtered to the scooter's address, which Android keeps running with the screen off. A low-latency scan mode makes discovery faster.
- After the first successful scan the app keeps the scooter's device reference. After any drop or failed connection, it re-arms a background `autoConnect=true` connection to that device within 1–30 s (backing off on repeated failures) instead of waiting for a scan. The device reference is needed because the scooter uses a random-type Bluetooth address.
- An auto-connect that has not connected after 10 minutes is closed and replaced by a fresh scan, in case the Bluetooth stack has stalled it.
- Diagnostics record whether the screen was on for scan starts and results (with signal strength), connection attempts (direct or auto-connect), link changes, and the minute-by-minute health record. Next time it will be clear whether the scooter stopped advertising or the phone stopped looking.
- New `BleReconnectPolicy` with a unit test for the back-off.

## Verification

- 27/27 JVM tests pass. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Installed over v0.8.0 by USB on 1 December 2026. Backup: `outputs/backups/jupiter-iq-20261201-113327.db` (laptop only).
- Road-tested on 1 December 2026 (ride 13): a status 8 drop at 13:27:49 reconnected by auto-connect in 3 s with the screen off. See the v0.9.1 changelog.
