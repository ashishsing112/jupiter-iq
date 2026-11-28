# Jupiter IQ v0.7.0 Telemetry Foundation

Build date: 28 November 2026  
Package: `com.jupiteriq.app`  
Version code: 13  
Database schema: 5

## What changed

- Added a decoder-independent raw BLE recorder. Every application-visible characteristic callback is handed to storage before compatibility decoding.
- Added separate BLE connection sessions with UTC time, monotonic time, vehicle address, recording mode, end reason, packet count and byte count.
- Added structured GATT inventory tables for services, characteristics and descriptors.
- Added connection-event timelines and structured records for standard CCCD subscription operations.
- Added one-row-per-occurrence raw packet storage. Duplicates are intentionally retained.
- Added automatic frame-family statistics using direction, first two bytes and payload length.
- Added an evidence-labelled decoder registry. The `5A 10` bytes 4–5 / 10 odometer mapping remains **provisional**, not production truth.
- Added an in-app **Bluetooth intelligence** area with session and frame-family views.
- Added offline import for the exact five-column v0.5 CSV format: `timestamp,event,uuid,hex,detail`.
- Extended JSON export with sessions, GATT inventory, events, raw packets, frame statistics, decoded-value scaffolding and dashboard-observation scaffolding.
- Added seven capture/decoder/import regression tests, bringing the local JVM test total to 13.

## Safety boundary

This build does not transmit proprietary scooter commands. In particular, it does not send or replay legacy `5B 4A` phone-status packets. The only remote write is the standard Bluetooth CCCD notification/indication configuration needed to receive notifications.

Historical imports are offline-only. Importing a CSV cannot connect to or transmit to the scooter.

## Verification state

Verified locally:

- Debug APK builds successfully.
- 13/13 JVM tests pass.
- Android lint completes with zero errors.
- Existing v0.5 CSV shape is covered by parser tests.

Still requiring the connected phone:

- In-place installation and schema 4 → 5 migration against the real phone database.
- Import of the two real CSV captures from the phone Downloads folder.
- Live notification reception during an ordinary ride.
- Verification of the native odometer candidate against start/end dashboard photographs.

No scooter visit or special test ride is required for installation. One ordinary ride is enough for the first live-capture validation.
