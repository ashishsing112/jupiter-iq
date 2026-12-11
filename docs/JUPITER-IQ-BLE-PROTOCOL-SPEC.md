# Jupiter IQ BLE Protocol Evidence Register

## Verified transport facts

- Vehicle service: `5456534D-5647-5341-5342-454E544F5251`
- Observed notification candidate: `00005354-0000-1000-8000-00805f9b34fb`
- Legacy outgoing characteristic: `00005352-0000-1000-8000-00805f9b34fb`
- Standard CCCD: `00002902-0000-1000-8000-00805f9b34fb`

These UUIDs came from prior source inspection and v0.5 experiments. The v0.7 recorder inventories the actual live GATT database again for every session.

## Activation

The scooter streams telemetry only after it receives the `5B 4A` phone-status packet. In all five active sessions (two v0.5 captures on 27 Nov, three v0.8 sessions on 30 Nov–1 Dec 2026), no frame arrived before the first `5B 4A`, and the first reply came 48–66 ms after it. The standard CCCD write still fails with status 4 and is not required.

**The scooter drops a silent link.** If nothing is written after connecting, the scooter ends the link about 10.9 s later (Android reports `gatt_disconnected_status_19`, remote user terminated). On each new link, before any write, it sends one 18-byte notification (`5A 10 64 01 86 9F 46 64 23 64 96 01 02 64 00 00 2E E0`, no `FF` end); this is not telemetry. TVS Connect writes 30 ms after its CCCD write. Up to v0.17.0, Jupiter IQ waited a 10 s "passive baseline" after the CCCD write before its first `5B 4A`, which landed after that cutoff most of the time.

On 6 December 2026 this cost 4.5 minutes of reconnects (21 links, each dropped at about 11 s, 18:50–18:54 IST) before one link's first heartbeat beat the cutoff. From v0.17.1 the first heartbeat goes out 300 ms after the CCCD write.

## Frame evidence

The table keeps the early findings as they were checked. Where TVS Connect's parsers (10 December 2026, below) gave wider or different offsets, the row says what superseded it. The two-byte odometer and one-byte range readings agree with the wider fields while the odometer is under 6,553.5 km and the range under 256 km, which is why they matched the dashboard.

| Field | Location | Status | Evidence |
|---|---|---|---|
| Odometer (0.1 km) | `5A 10` bytes 3–5, big-endian ÷ 10 (read as bytes 4–5 until 10 Dec 2026; superseded, see below) | **Verified** | Matched four dashboard photographs exactly: 1235.0 (30 Nov 18:18), 1238.3 (20:16), 1240.0 (20:25), 1241.1 (1 Dec 09:48). Ride deltas agree with GPS: 3.3 vs 3.28 km, 1.7 vs 1.73 km. Lifetime vs Trip A unresolved: Trip A has never been reset, so both read the same. |
| Speed (km/h) | `5A 10` byte 2 | **GPS-correlated** | r = 0.96 against GPS over 6,214 frames. Reads slightly above GPS at speed (median 37 at 35–40 km/h GPS), as speedometers do. Not yet compared with the dashboard needle. |
| Average economy (km/l) | `5A 19` byte 8 | **Verified** | 37 in every session; the dashboard showed 37 km/l. Also 37 in the 27 Nov v0.5 capture. |
| Driving range (km) | `5A 19` bytes 11–12, big-endian (read as byte 12 until 10 Dec 2026; superseded, see below) | **Verified** | 134 at the start of the 30 Nov 18:18 session and 127 on 1 Dec, both matching dashboard photographs. |
| Engine RPM | `5A 10` bytes 17–18 | From TVS Connect's parser | First guessed as bytes 16–17 (r = 0.51 with speed); superseded on 10 Dec 2026 by the parser offsets below. Idles near 1,800 and levels off near 4,500 on the 9 Dec ride. |
| `5A 18` | bytes 7, 8, 11 | Partly decoded (10 Dec 2026) | Intake air and engine temperature (°C + 40) and battery (0.1 V), from TVS Connect's parser; the rest read 0 on this scooter. See below. |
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

**Incoming call (captured 6 December 2026, two test calls with TVS Connect):**
- **`5B 43` + caller name**, the contact name zero-padded to 17 bytes, e.g. `5B 43 <name> 00 00 FF`. It is sent every 500 ms while the phone rings: 14 writes over 6.8 s and 19 over 9 s in the two calls. In TVS Connect's code it comes from `BleEngine.processingJupiterIncomingCallDataToCluster`: the name (or number without +91), letters, digits and spaces only, others become `X`. With Do Not Disturb set in TVS Connect, the call is rejected instead.
- **`5A 53 05 00 4A 00 01 01 0A <"Test"> 00… 57 FF`** went out with the first `5B 43` of each call. The scooter echoes it back as `5A 54` with byte 8 zeroed. TVS Connect also sent `5A 53 04 00 4A 00 00 10 05 <"Test"> … 4F FF` right after connecting. Meaning not traced (a settings frame; "Test" may be a name set in TVS Connect).
- **`5B 5D 2D 00…00 FF`** (`2D` = "-") went out once in each call, 2.7 s and 4.1 s after the call started. Meaning not traced.
- **Call end:** no end frame. The `5B 43` repeats just stop, and TVS Connect sends a burst of heartbeats with byte 16 alternating `00`/`01`. In the code, answering (`EXTRA_STATE_OFFHOOK`) cancels the caller timer and sends a heartbeat.
- **Scooter → phone:** neither call produced a call-action notification. The cluster can answer with a call action (1 accept, 2 reject, 3 reject with SMS, 4 voice assistant), handled by `TelephonyUtils.handleCallAcceptRejectAction`, but nothing was pressed in the test.

**Other frames TVS Connect sends a Jupiter (none seen in a capture yet):**
- **`5B 4C` and `5B 63`:** custom text lines one and two, built the same way (`createMobileToClusterArray`). The capture ride's `5B 63 "REACHED"` was text line two.
- **`5B 9C`:** WhatsApp, Facebook and Instagram unread counts, from TVS Connect's notification listener. Whether a Jupiter cluster shows these was not traced.
- Weather, cricket, football and news screens (`sendWeatherScreenAndWeatherData` and others) use TVS's own online services.

## Scooter frame fields from TVS Connect's parsers (10 December 2026)

TVS Connect's `JupiterFrameIdentifier` maps `5A 10` → `JupiterSpeedOMeter1`, `5A 11` → `…2`, `5A 19` → `…3`, `5A 18` → `…4`, and `5A 37` → `JupiterCalibrationResponse`. Their `@ParsingMeta` offsets (1-based in the source; 0-based here), checked against the 9 Dec 2026 ride:
- **`5A 10`:**
  - 2 speed;
  - 3–5 odometer (0.1 km);
  - 6 fuel level (unit unknown);
  - 7 average speed;
  - 8 trip status;
  - 9 top speed (0);
  - 10 throttle (÷ 2, %);
  - 11 backlight / BT pair;
  - 12 location tag;
  - 13 time to 60 km/h (fixed 0 or 150);
  - 14–16 trip meter (0.1 km);
  - 17–18 engine RPM.
- **`5A 18`:**
  - 2 engine load (0);
  - 3–4 accumulated injection time;
  - 5 manifold pressure (0);
  - 7 intake air temperature (°C + 40);
  - 8 engine temperature (°C + 40);
  - 11 battery (0.1 V);
  - 12–13 engine running time (0);
  - 14–15 distance travelled (0);
  - 16–17 injection volume (0).
- **`5A 19`:**
  - 2–4 idle start-stop duration (0);
  - 5 OTA status;
  - 8 average economy;
  - 9 instant economy;
  - 11–12 distance to empty;
  - 15–17 idle start-stop count.
- **`5A 11`:**
  - 2 fuel-sensor failure;
  - 3 vehicle state;
  - 4 service reminder;
  - 6 vehicle state 2 (bit 7: idle start-stop high/low);
  - 7 software version (7);
  - 8 MIL blink code;
  - 9 vehicle model (163);
  - 10 diagnostics;
  - 11 ISG blink code;
  - 12 turn indicators;
  - 13 connector status.

The temperature offset is inferred, not read from the code. Jupiter IQ decodes the live fields from v0.23.0.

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
