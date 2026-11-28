# Jupiter IQ — Latest Development Release

Latest built candidate: **v0.7.1 Status Heartbeat**, version code 14.  
Currently installed on the phone: **v0.6.5.1 Reliability Alpha**, until USB reconnects.

## Fastest installation

Keep the phone unlocked with USB debugging enabled, connect it to the laptop, then run:

```bash
cd /home/cdot/Documents/Codex/2026-11-27/referenced-chatgpt-conversation-this-is-an/outputs
./install-jupiter-iq-v071.sh
```

The script backs up the existing private Jupiter IQ database, performs an in-place update and launches the app. It stops without installing if it cannot create the backup.

## What v0.7.1 adds

An opt-in **status heartbeat** (Bluetooth intelligence → Status heartbeat) that sends TVS Connect's `5B 4A` phone-status packet once a second while connected. The v0.5 trial received native telemetry only after this packet. It is off by default. See `JUPITER-IQ-v0.7.1-CHANGELOG.md` and `JUPITER-IQ-v0.7.1-NEXT-RIDE.md`.

The v0.7.0 notes below still apply.

## Build from the delivered source

```bash
mkdir -p /tmp/jupiter-iq-v071-build
tar -xzf jupiter-iq-v07.1-status-heartbeat-source.tar.gz -C /tmp/jupiter-iq-v071-build
cd /tmp/jupiter-iq-v071-build/jupiter-iq-v06
./gradlew testDebugUnitTest assembleDebug lintDebug
```

The resulting APK is `app/build/outputs/apk/debug/app-debug.apk`.

## What v0.7 adds

- Decoder-independent storage of application-visible BLE payloads.
- Separate connection sessions, GATT inventory and event timelines.
- Frame-family statistics and a versioned decoder foundation.
- Offline-only import of the original v0.5 CSV captures.
- Integrated **Bluetooth intelligence** screens.
- Schema 5 export of raw and structured diagnostics.

Ride history, GPS recording, fuel records, reconnection and v0.6.5 reliability logic remain in place.

## Safety and evidence

With the heartbeat off (the default), the only remote write is standard CCCD notification/indication configuration. With it on, the app also sends the `5B 4A` phone-status packet and nothing else. Imported historical records are never replayed.

The possible native odometer in `5A 10` bytes 4–5 divided by 10 remains provisional. It will not replace GPS or dashboard ground truth until repeat rides verify it.

## Verification

- 17/17 local tests pass (v0.7.1).
- Debug APK and slim source archive both rebuild successfully.
- Android lint completes with zero errors.
- APK metadata confirms package `com.jupiteriq.app`, version code 13 and target SDK 35.
- Phone installation, real schema migration and the two actual CSV imports remain pending because no USB device was connected at the end of this build.

See `JUPITER-IQ-v0.7-CHANGELOG.md`, `JUPITER-IQ-BLE-CAPTURE-ARCHITECTURE.md`, `JUPITER-IQ-BLE-PROTOCOL-SPEC.md` and `JUPITER-IQ-v0.7-NEXT-RIDE.md` for details.
