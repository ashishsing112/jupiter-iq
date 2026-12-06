# Jupiter IQ v0.17.0 Phone status

Build date: 6 December 2026  
Package: `com.jupiteriq.app`  
Version code: 33  
Database schema: 8 (unchanged)

## Why

TVS Connect's `5B 4A` heartbeat carries the phone's signal, battery, network type and missed calls. Jupiter IQ has sent those fields empty since v0.7.1. TVS Connect's code and the 174 heartbeats in the 6 December capture ride show how each is encoded (see "Phone-status fields" in [JUPITER-IQ-BLE-PROTOCOL-SPEC.md](JUPITER-IQ-BLE-PROTOCOL-SPEC.md)).

## What changed

- **More → Bluetooth intelligence → Phone status on the scooter** is a new switch, off by default. With it on, the heartbeat carries:

  | Field | Byte | Encoding (as TVS Connect) | Needs |
  |---|---|---|---|
  | Signal bars | 2, high half | `SignalStrength.getLevel()` 0–4; 0 with no SIM | nothing extra |
  | Phone battery | 2, low half | 0–9 % → 0, 10–19 → 1, 20–39 → 2, 40–59 → 3, 60–79 → 4, 80–100 → 5 | nothing extra |
  | Missed calls | 10 | unread missed calls in the call log, at most 99 | call-log permission |
  | Network type | 11 | mobile data only: 3 = 2G/3G, 4 = LTE, 5 = 5G; Wi-Fi or offline 0 | phone permission |

- The values are read every 15 s, not every heartbeat, because the missed-call count is a database query. A change is logged to the Bluetooth session as a `PHONE_STATUS` event.
- Turning the switch on asks for the phone and call-log permissions. If either is refused, its field stays 0 and the button says which is missing.
- Temperature, voice assist and find-my-vehicle stay empty.
- Backups carry the switch, and JSON exports record it (`phone_status_in_5B4A`).
- The heartbeat dialog's text now says which fields are empty and why.

## Code

- **`StatusPacket`:**
  - new `Phone` value (signal, battery level, network type, missed calls, each clamped);
  - `batteryLevel(percent)` and `networkType(telephonyType)` give TVS Connect's steps;
  - `build(calendar, limit)` still gives the v0.5 packet byte for byte.
- **New `PhoneStatusReader`** reads `BatteryManager`, `TelephonyManager`, `ConnectivityManager` and the call log. Each value falls back to 0.
- **`BleManager`:** new preference `phone_status_enabled`. The heartbeat uses the cached reading.
- **Manifest:** `ACCESS_NETWORK_STATE` (granted at install), `READ_PHONE_STATE` and `READ_CALL_LOG` (asked for when the switch is turned on).
- **Tests:** 3 new in `StatusPacketTest`. One rebuilds a heartbeat with signal 1, battery 45 %, 5G and 2 missed calls, and checks it against the capture ride's layout. The others check the battery and network steps and the clamping.

## Verification

- 88/88 JVM tests pass. Android lint: 0 errors, warnings unchanged (42 SetTextI18n, 1 ViewConstructor).
- Installed by USB on 6 December 2026 over v0.16.0 (laptop backup `outputs/backups/jupiter-iq-20261206-163730.db`). Bluetooth intelligence shows "Phone status on the scooter: OFF" under the heartbeat button, and its dialog opens and cancels.
- **Not yet checked:**
  - the switch turned on, with the permissions granted;
  - the cluster showing the values on a ride.
