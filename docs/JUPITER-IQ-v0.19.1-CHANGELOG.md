# Jupiter IQ v0.19.1 Mix everywhere

Build date: 7 December 2026  
Package: `com.jupiteriq.app`  
Version code: 39  
Database schema: 8 (unchanged)

## Why

v0.19.0 redesigned the dashboard and added Ride saved, but every other screen still had the old grey look.

## What changed

- **App-wide theme** (`res/values/themes.xml`, `colors.xml`, `drawable/button_card.xml`), used by every screen, including the diagnostics screens:
  - dark ground and system bars;
  - every button is a rounded card with a ripple;
  - teal for selected controls and cursors;
  - dark rounded dialogs.
- **One tab bar on all four main screens.** Home, History, Navigate and More share it (`Ui.navBar`). Moving between History, Navigate and More replaces the screen, so Back always returns Home.
- **Shared screen frame** (`Ui.screen`): the page scrolls with the tab bar fixed at the bottom. Headings are big, heavy and in sentence case (`Ui.title`).
- **History:**
  - a 2×2 grid of totals tiles, with today in teal;
  - day headings, and each ride as a rounded card with its route, times, moving time, top speed and distance;
  - an amber note only when something went wrong ("Ended early: GPS and scooter lost", "No GPS: speedometer only", "scooter data partial");
  - tapping a ride opens Ride saved, which links on to the full details.
- **Primary actions in their accent:** "Start in Google Maps" is teal, "Save fill-up" is lime.
- `Ui.card` and `Ui.stat` follow the Mix look, so ride details, fuel and the other older screens pick it up.

## Verification

- 101/101 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 7 December 2026 (laptop backups `outputs/backups/jupiter-iq-20261207-183842.db` and `-183940.db`).
- Checked from screenshots: History, More and Navigate each show the tab bar with their own tab selected.
- Fixed after the first look: Navigate's "Turn off" button blended into its card, and History's note read "Ended on gps and scooter lost".
- **Not checked by screenshot:** Fuel, ride details and the diagnostics screens.
