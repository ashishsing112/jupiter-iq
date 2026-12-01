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
