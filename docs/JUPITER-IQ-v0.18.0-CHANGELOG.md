# Jupiter IQ v0.18.0 Always monitoring

Build date: 7 December 2026  
Package: `com.jupiteriq.app`  
Version code: 37  
Database schema: 8 (unchanged)

## Why

Monitoring was a button on the dashboard, and it was meant to be left on, but the 7 December log shows it switched on before each ride and off after. On the 10:19 trip, turn arrows reached the scooter while monitoring was on. At 10:29:15 the rider tapped "Turn off monitoring", reading it as a state ("monitoring is off") rather than an action, and monitoring stopped mid-trip. Ride 26 ended there and the arrows stopped.

Three later attempts (10:39:46, 10:40:23, 10:43:54) each stopped the service within a second, so navigation started again from the app never reached the scooter. The last two stops arrived as the service's first command, which points at the notification's Stop action.

## What changed

- **Opening Jupiter IQ turns monitoring on.** This happens on a fresh launch only, so coming back to the dashboard from another screen does not undo the switch in More. If a permission is missing, the launch asks for it.
- **The dashboard has no monitoring button.** When monitoring is off, a red line says so, and tapping it turns monitoring on.
- **More → Riding has the switch:** "Monitoring: on (rides record by themselves)" or "Monitoring: off until Jupiter IQ is next opened". Restoring a backup and scanning for another scooter still need monitoring off, and their messages now point to this switch.
- **The monitoring notification has no Stop action.** Tapping the notification still opens the app.
- New `Monitoring` class holds starting, stopping and the permission check, shared by the dashboard and More.

## Not changed

After a phone restart, monitoring resumes when the app is opened. Starting a location foreground service from boot is restricted on recent Android versions and was not attempted.

## Verification

- 97/97 JVM tests pass. Lint: 0 errors, warnings unchanged (43).
- Installed by USB on 7 December 2026 over v0.17.3 (laptop backup `outputs/backups/jupiter-iq-20261207-175239.db`). After the install, monitoring was on with its foreground service running, the dashboard had no monitoring button, the notification had no Stop action, and More showed "Monitoring: on (rides record by themselves)".
