# Jupiter IQ v0.32.0 Never miss a ride

Build date: 18 December 2026  
Package: `com.jupiteriq.app`  
Version code: 65  
Database schema: 9 (unchanged)

## Why

Between 11 and 18 December the odometer went up 45.5 km but rides covered only 25.6 km. The diagnostics show two causes.

**1. GPS went quiet, and the speedometer wasn't allowed to take over (about 7.5 km).** The phone was in power saving on 13, 14 and 15 December. With the screen off, GPS stopped reporting for 10 minutes or more while the scooter stayed connected and kept sending its speed:

- **15 Dec:** 3.6 km at up to 70 km/h on the speedometer, and no ride started.
- **14 Dec:** the ride ended after 6 minutes and 1.3 km as "stationary", and the scooter went on for another 3 km.
- **13 Dec:** 0.9 km, no ride.

v0.14 already starts and continues rides on the speedometer when GPS fails, but only when **Settings → Speed** is set to the scooter. This phone had it set to GPS, which switched that cover off.

**2. Monitoring wasn't running (about 12 km).** It was turned off on four days and the app was force-stopped on 15 December, which lost a 4.9 km ride on 16 December. The phone also restarted on 18 December, and monitoring stayed off until the app was opened.

## What changed

- **The speedometer covers for quiet GPS whatever the Speed setting says.** After three missed GPS fixes (6 s, `SpeedSource.GPS_QUIET_MS`), with the scooter connected, its speedometer drives ride starts, stops and top speed. GPS takes back over with its next fix. Speed set to GPS now reads "GPS (speedometer while GPS drops out)". Each hand-over is logged as `SPEED_SOURCE`.
- **Monitoring comes back after a restart or an update.** `MonitoringRestartReceiver` listens for `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`. If monitoring was on, it starts again, logged as `MONITORING_RESTARTED`. Turning monitoring off in Settings still keeps it off, and a paused Free up space is resumed.
- **Starting without location.** After a restart Android may not let the app use location until it is opened. Monitoring then runs on the scooter's Bluetooth alone (foreground type `connectedDevice`): the speedometer starts rides and the odometer measures them, but there's no route. GPS shows "off until Jupiter IQ is opened", and opening the app turns location on (`LOCATION_ALLOWED`). New permissions: `RECEIVE_BOOT_COMPLETED` and `FOREGROUND_SERVICE_CONNECTED_DEVICE`.

## Verification

- 123/123 JVM tests. `SpeedSourceTest` checks the 6 s threshold and the 15 December case. Lint: 0 errors.
- Installed by USB. The install itself restarted monitoring: `MONITORING_RESTARTED after=app_update location=true`.
- Phone restarted on 18 December: monitoring was back within a second of boot (`MONITORING_RESTARTED after=boot location=false`, foreground on Bluetooth alone, GPS "off until Jupiter IQ is opened"). Opening the app logged `LOCATION_ALLOWED`, the service's types became location and connected device, and GPS was healthy 3 s later.
- Not yet tested: a ride in power saving with Speed set to GPS.
