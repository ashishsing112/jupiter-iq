# Jupiter IQ v0.9.0 Scooter Auto-Start

Build date: 1 December 2026  
Package: `com.jupiteriq.app`  
Version code: 20  
Database schema: 6 (unchanged)

## Why

Monitoring had to be switched on by hand for each ride, and GPS ran the whole time it was on, so rides were missed. The odometer counted about 1.1 km between 30 Nov 20:25 and 1 Dec 09:48 with no ride recorded, and about 1 km more than GPS between 28 and 30 Nov. Rides 10–12 all ended by monitoring being stopped manually.

## What changed

- **Monitoring can stay on all day.** The scooter's Bluetooth link is the trigger:
  - Scooter off: GPS and the CPU wake lock are off. The app waits in Android's background auto-connect (v0.8.1).
  - Scooter switched on: Bluetooth connects, GPS turns on, and rides start on movement as before.
  - Scooter switched off: the existing rule ends the ride (Bluetooth gone plus 60 s of fresh stationary GPS). GPS turns off 3 minutes after the scooter disconnects, once no ride is active.
  - Monitoring started: GPS runs for the same 3-minute grace period, then standby takes over if the scooter has not connected.
- **Fallbacks keep GPS on all the time** when Bluetooth is off (reacting instantly to Bluetooth being toggled) or when the new dashboard setting is changed to "GPS: always on while monitoring".
- GPS health ages count from when GPS was last switched on, so standby is not reported as an outage. Fixes arriving after standby are ignored.
- Diagnostics: `GPS_ON` / `GPS_STANDBY` events with the reason, and `gps_active` in the minute-by-minute health record.
- Dashboard: "Turn on/off monitoring" wording, a "GPS: only while scooter is on / always on" setting, and a status of "Waiting for scooter" in standby.
- New `ScooterPresencePolicy` with 4 unit tests.

Android's companion-device wake-up was not used. A service started from the background cannot reliably use location on current Android, while the monitoring service is started by the user in the foreground and keeps that access.

## Limitations

- After the phone restarts, monitoring resumes only when Jupiter IQ is next opened.
- Rides with Bluetooth on but the scooter link failing for the whole ride will be missed in standby. The scooter normally connects within seconds of being switched on. "GPS: always on" avoids this at the cost of battery.

## Verification

- 31/31 JVM tests pass. Android lint: 0 errors, 14 warnings (all hard-coded UI text).
- Not installed on its own: it reached the phone as part of v0.9.1 on 1 December 2026. Not yet road-tested.
