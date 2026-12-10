# Jupiter IQ v0.20.0 Share the scooter with TVS Connect

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 44  
Database schema: 8 (unchanged)

## Why

The scooter accepts one Bluetooth link at a time. To use TVS Connect, the rider force-stopped Jupiter IQ from Settings eight times on 7–9 December (see the v0.19.5 changelog). A Force stop kills monitoring outright, so the rides that followed went unrecorded (13.4 km on the afternoon of 8 Dec), and one stop cut a ride in progress.

## What changed

- **More → Riding → "Let TVS Connect use the scooter":** for 30 minutes, 1 hour or 2 hours. While paused:
  - Jupiter IQ drops its Bluetooth link and stops scanning, so TVS Connect can connect;
  - monitoring keeps running and **GPS stays on whatever the "GPS only while scooter is on" setting says**, so rides are still recorded, by GPS, without the scooter's speedometer or odometer;
  - a link given up on purpose is not treated as the scooter switching off.
- **The scooter is taken back by itself** when the time is up, or when the rider taps **Take it back** (in More, or on Home's card).
- **Home:** the status chip reads "Free for TVS Connect", and a teal card says until when, with a tap to take the scooter back. It is teal rather than amber because nothing is wrong.
- The pause is stored (`Monitoring.PREF_PAUSE_UNTIL`), so it survives the service restarting. The service logs `SCOOTER_PAUSED` and `SCOOTER_RESUMED`.

## Verification

- 101/101 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 10 December 2026 (backup `outputs/backups/jupiter-iq-20261210-102046.db`).
- Tried on the phone through the UI:
  - pausing for 30 minutes logged `SCOOTER_PAUSED`, stopped Bluetooth and kept GPS on;
  - Home showed the chip and "Until 10:51" card;
  - tapping the card logged `SCOOTER_RESUMED` and started scanning again.
- **Not yet tried:** TVS Connect connecting during a pause, and a ride recorded by GPS while paused.
