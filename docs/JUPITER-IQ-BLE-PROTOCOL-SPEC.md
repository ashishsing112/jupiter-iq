# Jupiter IQ BLE Protocol Evidence Register

## Verified transport facts

- Vehicle service: `5456534D-5647-5341-5342-454E544F5251`
- Observed notification candidate: `00005354-0000-1000-8000-00805f9b34fb`
- Legacy outgoing characteristic: `00005352-0000-1000-8000-00805f9b34fb`
- Standard CCCD: `00002902-0000-1000-8000-00805f9b34fb`

These UUIDs came from prior source inspection and v0.5 experiments. The v0.7 recorder inventories the actual live GATT database again for every session.

## Activation

The scooter streams telemetry only after it receives the `5B 4A` phone-status packet. In all five active sessions (two v0.5 captures on 27 Nov, three v0.8 sessions on 30 Nov–1 Dec 2026), no frame arrived before the first `5B 4A`, and the first reply came 48–66 ms after it. The standard CCCD write still fails with status 4 and is not required.

## Frame evidence

| Field | Location | Status | Evidence |
|---|---|---|---|
| Odometer (0.1 km) | `5A 10` bytes 4–5, big-endian ÷ 10 | **Verified** | Matched four dashboard photographs exactly: 1235.0 (30 Nov 18:18), 1238.3 (20:16), 1240.0 (20:25), 1241.1 (1 Dec 09:48). Ride deltas agree with GPS: 3.3 vs 3.28 km, 1.7 vs 1.73 km. Lifetime vs Trip A unresolved: Trip A has never been reset, so both read the same. |
| Speed (km/h) | `5A 10` byte 2 | **GPS-correlated** | r = 0.96 against GPS over 6,214 frames. Reads slightly above GPS at speed (median 37 at 35–40 km/h GPS), as speedometers do. Not yet compared with the dashboard needle. |
| Average economy (km/l) | `5A 19` byte 8 | **Verified** | 37 in every session; the dashboard showed 37 km/l. Also 37 in the 27 Nov v0.5 capture. |
| Driving range (km) | `5A 19` byte 12 | **Verified** | 134 at the start of the 30 Nov 18:18 session and 127 on 1 Dec, both matching dashboard photographs. |
| Possible RPM | `5A 10` bytes 16–17 | Candidate | Varies with riding (r = 0.51 with speed) but not yet mapped. |
| `5A 18` | — | Candidate family | 4,596 frames on 30 Nov–1 Dec; TVS Connect names engine/injection data. Not decoded. |
| `5A 11`, `5A 16`, `5A 7D`, `5B 42` | — | Candidate families | Low-frequency frames; not decoded. |
| `5B 4A` (outgoing) | — | Layout from TVS Connect source | `BlePacketsProvider.sendJupiterMobileData()`: `5B 4A`, signal/battery, overspeed limit (default 120), temperature+40, 0, hh, mm, ss, AM/PM, missed calls, network type, day, month, yy, 0, voice assist, find-my-vehicle, 0 pad, `FF`. Sent only when the user enables the status heartbeat. |

TVS Connect's `JupiterClusterDataReceiver` also reads fuel level, instantaneous economy, engine RPM, battery voltage and the cluster software version from live frames. Their byte positions are not yet known. The scooter is not known to store ride history; TVS Connect builds rides from live frames while connected.

## Phone-status fields and other phone → cluster frames (6 December 2026)

From TVS Connect's code (`BlePacketsProvider.sendJupiterMobileData`, `BluetoothUtil`, `BaseBleConnectHelperService`, `TelephonyUtils`, `JupiterMobileToCluster`). The heartbeat values were checked against the 174 heartbeats in the 6 Dec capture ride.

**`5B 4A` fields TVS Connect fills.** Jupiter IQ sent them empty until v0.17.0; with Phone status on, it fills signal, battery, missed calls and network type the same way:

| Byte | Field | Encoding | 6 Dec capture |
|---|---|---|---|
| 2 high half | Signal bars | `SignalStrength.getLevel()` 0–4, from `TelephonyManager`; 0 with no SIM | 1–4, changing during the ride |
| 2 low half | Phone battery | `BatteryManager` capacity %: 0–9 → 0, 10–19 → 1, 20–39 → 2, 40–59 → 3, 60–79 → 4, 80–100 → 5 | 3 |
| 4 | Temperature | °C + 40, from TVS's weather API | `28` (0 °C, no weather) |
| 10 | Missed calls | Unread missed calls in the call log (`type=3, is_read=0`), capped at 99; needs `READ_CALL_LOG` | 0 |
| 11 | Network type | 0 none/Wi-Fi, 3 = 2G/3G, 4 = LTE, 5 = 5G (from `getDataNetworkType`; needs `READ_PHONE_STATE`) | 5 |
| 16 | Voice assist | high half status, low half the app's voice-assist setting | `01` |
| 17 | Find my vehicle | 1 while ringing the scooter | 0 |

**Other frames TVS Connect sends a Jupiter (none seen in a capture yet):**
- **`5B 43` + caller name:** on an incoming call, `BleEngine.processingJupiterIncomingCallDataToCluster` sends the contact name (or number without +91), up to 17 characters. Letters, digits and spaces only; others become `X`. It is repeated on a timer while the phone rings. With Do Not Disturb set in the app, the call is rejected instead. The cluster can answer back with a call action (1 accept, 2 reject, 3 reject with SMS, 4 voice assistant), handled by `TelephonyUtils.handleCallAcceptRejectAction`.
- **`5B 4C` and `5B 63`:** custom text lines one and two, built the same way (`createMobileToClusterArray`). The capture ride's `5B 63 "REACHED"` was text line two.
- **`5B 9C`:** WhatsApp, Facebook and Instagram unread counts, from TVS Connect's notification listener. Whether a Jupiter cluster shows these was not traced.
- Weather, cricket, football and news screens (`sendWeatherScreenAndWeatherData` and others) use TVS's own online services.

## Decoder policy

- Verified fields (odometer, economy, range) may be shown as scooter data. Speed is shown as scooter speed but labelled GPS-correlated in the evidence register.
- Scooter distance for a ride is the last minus the first odometer reading, stored beside GPS distance and never replacing it. It counts only when readings fall within 60 s of the ride's start and end; otherwise the ride is marked `partial`.
- Unknown frames are never discarded.
- A decoder version must be recorded alongside derived values (`telemetry-2` from v0.8.0).
- Decoder failure cannot alter or delete raw bytes.
- Historical outgoing records may be decoded offline but are never replayed. The heartbeat builds fresh packets from the TVS Connect layout instead.

## Still open

1. Reset Trip A once and compare, to tell lifetime odometer from Trip A.
2. Find fuel level, RPM and battery voltage in `5A 10` / `5A 18`.
3. Explain why the 1 Dec session dropped after 55 s (status 8) and never reconnected while the 30 Nov sessions held for whole rides.
