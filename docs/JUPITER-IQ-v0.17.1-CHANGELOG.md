# Jupiter IQ v0.17.1 Quick connect

Build date: 6 December 2026  
Package: `com.jupiteriq.app`  
Version code: 34  
Database schema: 8 (unchanged)

## Why

On the 6 December evening ride, turn arrows worked, but Jupiter IQ took 4.5 minutes to start receiving telemetry. Its diagnostics show 21 links between 18:50 and 18:54 IST, each ended by the scooter after about 11 s (`gatt_disconnected_status_19`), with no telemetry.

The bug report's snoop log explains it:
- the scooter streams only after the phone's first write;
- it ends a link that stays silent for about 10.9 s;
- TVS Connect writes 30 ms after subscribing;
- Jupiter IQ waited a 10 s "passive baseline" after its CCCD write before the first heartbeat. Its first write usually landed just after the cutoff. The link that held at 18:54:58 was one where it got in first.

## What changed

- The first `5B 4A` heartbeat now goes out 300 ms after the CCCD write instead of 10 s.
- Nothing else changed. The diagnostic event keeps the name `STATUS_HEARTBEAT_BASELINE` (now `passive_ms=300`), so older exports still read the same.

## Same capture, not changed here

- **Phone status:** the heartbeats had byte 2 = `00`, because the Phone status switch was still off and the phone and call-log permissions were not granted. The code path is unchanged from v0.17.0.
- **Incoming call:** TVS Connect's two test calls are decoded in [JUPITER-IQ-BLE-PROTOCOL-SPEC.md](JUPITER-IQ-BLE-PROTOCOL-SPEC.md) ("Incoming call"). The caller name `5B 43` repeats every 500 ms while ringing, and there is no end frame. Jupiter IQ does not send calls yet.
- **Ride 22 (19:32–20:00):** the phone's GPS gave no fix for 30 minutes. Network fixes kept arriving, so location updates were registered. The ride was stored with 0 km of GPS distance, although the scooter's odometer moved 3.5 km, and as 0 minutes long; v0.17.2 fixes the times.

## Verification

- 88/88 JVM tests pass. Lint: 0 errors, warnings unchanged (43).
- Installed by USB on 6 December 2026 over v0.17.0 (laptop backup `outputs/backups/jupiter-iq-20261206-201316.db`).
- **Not yet checked:** a connect on the scooter. The diagnostics should show `BLE_STATUS_HEARTBEAT first_write` within about a second of `BLE_CCCD_RESULT`, with no `status_19` drops.
