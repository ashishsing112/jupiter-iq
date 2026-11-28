# Jupiter IQ v0.7.1 Status Heartbeat

Build date: 28 November 2026  
Package: `com.jupiteriq.app`  
Version code: 14  
Database schema: 5 (unchanged from v0.7.0; no migration)

## What changed

- Added an **opt-in phone-status heartbeat**. It is off by default and turned on under **Bluetooth intelligence → Status heartbeat**.
- When on, the app sends the 20-byte `5B 4A` phone-status packet on the legacy outgoing characteristic `00005352-…` (write without response), paced like v0.5: a 10-second passive baseline after subscription, then one packet per second, each sent after the previous write callback.
- The packet layout comes from TVS Connect's `BlePacketsProvider.sendJupiterMobileData()` (decompiled source in `~/jupiter-iq/analysis/deep-v1/jadx-sources/`). Jupiter variants U279, U566 and U745 all use the padded 20-byte form.
- Time and date are real. The overspeed alert limit is user-set (default 120 km/h, the TVS Connect default when the alert is off; allowed range 20–120). Phone battery/signal, missed calls, network type, voice assist and find-my-vehicle are sent as empty, and weather temperature is sent as 0 °C, which matches TVS Connect when it has no data.
- With the default limit, the packet is byte-identical to the v0.5 packet that preceded native telemetry (`5B4A007828000102030100001B0B1A00000000FF` at 13:02:03 on 27 Nov 2026).
- Every outgoing status packet is stored as a `TX` raw packet with its enqueue result, so it appears in frame statistics and the export.
- BLE sessions are labelled `status_heartbeat` or `standard_monitoring`. The JSON export records whether the heartbeat was enabled.
- Added `StatusPacketTest` (4 tests). The local JVM test total is now 17.

## Safety boundary

- Off unless the user turns it on. Disabling it stops sending within a few seconds; enabling it takes effect from the next scooter connection.
- The packet carries only what TVS Connect sends repeatedly during normal use. No odometer, calibration, diagnostic, firmware, vehicle-control or unlock command is implemented.
- The overspeed byte is the one field that may matter: if an overspeed alert is set in TVS Connect, enter the same limit here.
- Historical CSV import remains offline-only and never transmits.

## Verification state

Verified locally:

- 17/17 JVM tests pass.
- Debug APK builds. `aapt2` reports package `com.jupiteriq.app`, version code 14, version name `0.7.1-status-heartbeat`.
- Android lint: 0 errors, 12 warnings.
- The source archive rebuilds and passes its tests.

Not yet verified (needs the phone and one ordinary ride):

- Installation over v0.6.5.1 or v0.7.0 and, from v0.6.5.1, the schema 4 → 5 migration.
- Whether the scooter accepts the writes and starts sending `5A 10` / `5A 18` / `5A 19` frames.
- Whether the native odometer candidate tracks the dashboard.
