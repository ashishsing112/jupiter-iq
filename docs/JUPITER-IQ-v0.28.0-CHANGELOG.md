# Jupiter IQ v0.28.0 Simpler More

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 57  
Database schema: 8 (unchanged)

## Why

More had 16 buttons in one list: everyday actions, five on/off settings, data tools and diagnostics. Ride details still used the older look, with uppercase captions and bare charts. This is the second of the agreed steps: Stats tab, then simpler More and Ride details, then a light theme.

## What changed

- **More** is a short list of tappable cards, each with a line saying what it holds or its current state:
  - Fuel log and running cost;
  - Let TVS Connect use the scooter, which shows until when it is lent;
  - Your data ›, which shows the last backup;
  - Settings ›, which shows whether monitoring is on;
  - Advanced ›;
  - Stop monitoring and exit, in amber;
  - then the about text and version.
- **Your data** (new): Back up (with the last backup), Restore a backup, Export all data, Free up space. The code moved unchanged. Home's "No backup in two weeks" warning now opens this screen directly.
- **Settings** (new): Monitoring, GPS, Speed and Maps under routes, each showing its current value and changing when tapped, plus Battery and background. The light/dark theme choice will go here.
- **Advanced** (new): Choose scooter, Bluetooth intelligence, Trip A distance check.
- **Ride details:**
  - the route map on a rounded card;
  - figures on two cards, "Time and speed" and "Distance and recording", with ordinary captions;
  - each chart (speed, engine, engine temperature) on its own card with its heading and key;
  - a note about missing data, in amber.
- **Charts:** no longer paint their own dark rectangle, so they sit on whatever card holds them, which the light theme will need. `Ui.navRow`, `Ui.detail` and `Ui.section` added for list rows.

## Verification

- 117/117 JVM tests. Lint: 0 errors.
- Installed by USB. Checked More, Settings, Your data, Advanced, and the 18:11 ride's details on the phone.
- Settings shows "Speed: GPS" on this phone: `ride_speed_from_scooter` is false in its settings from before this version. This version didn't change it.
