# Jupiter IQ v0.9.3 Scooter Speed

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 23  
Database schema: 7 (unchanged)

## Why

Rides were detected and measured from GPS speed even while the scooter sent its own speedometer reading. GPS cannot tell walking from slow riding, and it drifts while parked. The scooter's speed (`5A 10` byte 2) reads 0 whenever the wheels are still and showed low values (1–5 km/h) when moving off on 1 December.

## What changed

- **New dashboard toggle**, "Speed: scooter speedometer (GPS if not connected)" or "Speed: GPS". The scooter speedometer is the default.
- **With the scooter selected and connected,** its speed drives:
  - ride start and stop;
  - moving and stationary time;
  - top speed, taken from every scooter frame (about 10 per second) instead of every 2 s GPS fix;
  - the dashboard speed.
- **GPS falls back in** when the scooter's speed is more than 3 s old (link down), with the v0.9.2 walking guard.
- **GPS still records** the route and the GPS distance. While the speedometer reads 0, GPS movement counts as drift and is left out of the GPS distance.
- `RIDE_START` diagnostics include `speed_source`.
- New `SpeedSource` with 3 unit tests.
- **Dashboard fix:** the dashboard now scrolls. The buttons added since v0.9.0 had squeezed the distance, duration and top speed row to 2 pixels, hiding it.

## Notes

- The speedometer reads a little above GPS at speed, so rides recorded from now on will show slightly higher top speeds than earlier ones.
- Ride detection still runs on each GPS fix (every 2 s), so a ride starts after two fixes with the scooter reading 6 km/h or more.

## Verification

- 41/41 JVM tests pass. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Installed by USB on 1 December 2026 over v0.9.2. The toggle switched both ways and saved its setting, and was left on the scooter speedometer. The ride metrics row is visible again. Backup: `outputs/backups/jupiter-iq-20261201-164010.db` (laptop only).
- Road-tested on rides 15 (1 Dec, 4.2 km) and 16 (2 Dec, 3.7 km). Both started on the speedometer (`speed_source=scooter`). Top speed matched the speedometer maximum (73 and 54 km/h). Walking after switch-off was excluded (57 m and 84 m), and the scooter odometer covered both rides completely.
