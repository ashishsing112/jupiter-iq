# Jupiter IQ v0.23.0 Engine data

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 49  
Database schema: 8 (unchanged)

## Why

The rider asked whether TVS Connect captures RPM. It does, from the speedometer frame Jupiter IQ already receives. Asked to look for anything else missed, I audited every scooter frame against TVS Connect's Jupiter parsers (`JupiterFrameIdentifier` → `JupiterSpeedOMeter1`–`4` for `5A 10`, `5A 11`, `5A 18`, `5A 19`).

## Findings

These fields are live on a Jupiter. Ranges are from the 9 Dec 2026 18:26 ride (3,818 frames of each type):

| Frame | Byte (0-based) | Field | Range | Notes |
|---|---|---|---|---|
| `5A 10` | 17–18 | Engine RPM | 0–5,674 | Idles near 1,800, levels off near 4,500 as the CVT holds it; 0 at stops (idle start-stop) |
| `5A 10` | 10 | Throttle, half-percent | 0–75.5 % | |
| `5A 10` | 7 | Average speed | 7–16 km/h | Not shown |
| `5A 10` | 14–16 | Trip meter, 0.1 km | 170.2 → 174.6 | Matches the 4.4 km ride; not shown |
| `5A 10` | 6 | Fuel level | 68–69 | **Unit unknown.** 68 % doesn't fit 100 km left at 38 km/l, so not shown |
| `5A 18` | 8 | Engine temperature, °C + 40 | 19–99 °C | Offset inferred: same as the heartbeat's temperature, values realistic |
| `5A 18` | 7 | Intake air temperature, °C + 40 | 22–49 °C | |
| `5A 18` | 11 | Battery, 0.1 V | 10.5–14.6 V | Dips when the engine starts, charges at 14.6 V |
| `5A 19` | 9 | Instant economy | 0–76 km/l | |
| `5A 19` | 15–17 | Idle start-stop count | 0–7 | |
| `5A 11` | 4 | Service reminder | 0 | Warned on if it changes |
| `5A 11` | 8 | Engine fault (MIL) blink code | 0 | Warned on if it changes |

Always zero on this Jupiter: engine load, manifold and barometric pressure, injection time and volume, engine running time, distance travelled (`5A 18`); top speed and time to 60 km/h (`5A 10`); idle start-stop duration (`5A 19`); fuel-sensor failure, diagnostics, ISG code, turn indicators (`5A 11`).

**Two latent bugs in existing decoding:**
- the odometer is three bytes (3–5), not two, and would have rolled over at 6,553.5 km;
- range is two bytes (11–12), not one.

**A layout bug:** ride details and the scooter picker scrolled under the status bar, because Android 15 draws apps edge to edge.

## What changed

- `NativeTelemetry` decodes RPM, throttle, engine and intake temperature, battery voltage, instant economy, idle start-stop count, service reminder and engine fault code, and reads all of the odometer's and range's bytes.
- **Riding:** a third row of tiles (RPM, Throttle %, km/l now), and a line under them, "Engine 91 °C · Air 43 °C · Battery 13.8 V". The values are sent only while fresh (5 s) and connected.
- **Ride details:** an **Engine** chart, RPM (teal, scale on the left) and throttle (coral, 0–100 % on the right), with the peak RPM in the key. It is built from stored frames, so **past rides have it too**.
- **Home** warns in amber if the scooter reports an engine fault code or a service reminder. A new fault code is logged as `ENGINE_FAULT_CODE`.
- Ride details and the scooter picker use the shared screen frame, so they no longer scroll under the status bar.

## Tests

`NativeTelemetryTest` gains:
- every new field, decoded from real frames of the 9 Dec ride (30 km/h: 5,047 RPM, 39 % throttle, odometer 1,383.5; idle: 1,960 RPM; warm engine: 91 °C, 43 °C air, 13.8 V; economy frame: 103 km to empty, 5 idle stops; instant: 57 km/l);
- the odometer past 6,553.5 km, and range past 255 km.

105/105 JVM tests pass. Lint: 0 errors, 37 warnings.

## Verification

- Installed by USB on 10 December 2026 (backups `outputs/backups/jupiter-iq-20261210-110134.db` and `-110259.db`).
- Checked from screenshots:
  - the 9 Dec 18:26 ride's details show the Engine chart, peak 5,674 RPM, with RPM at 0 during two stops;
  - ride details now stop at the status bar.
- **Not yet seen:** the Riding screen's engine row (needs a ride), and the fault and service warnings (both 0).

## v0.23.1: Stop monitoring and exit (version code 50)

The rider asked where the exit is. Leaving the screen keeps monitoring running by design, and Force stop loses rides. **More → Exit → "Stop monitoring and exit"** (amber) now asks to confirm, saying when a ride is recording that it will be saved as it is. It then stops monitoring (the notification goes) and closes every screen (`finishAffinity`). Opening the app again turns monitoring back on, as always. Installed by USB on 10 December 2026 (backup `-110858.db`) and tried on the phone through the UI: afterwards the monitoring preference was off, the service was gone, no Jupiter IQ screen was open and the launcher was in front. Reopening the app turned monitoring back on.
