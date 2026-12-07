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

## v0.19.2: turn arrows switch (version code 40)

On Navigate, the turn-arrows card showed a status sentence and a bare "Turn off" button, and the rider couldn't tell what the button was for. The card now reads like a setting:
- the title "Turn arrows on the scooter" with an **on/off switch**;
- one plain line: "The next turn from Google Maps shows on your Jupiter's display";
- a status line: teal when working ("● Ready. Start navigating in Google Maps", "● Showing now: …"), amber with the tap that fixes it when something is missing (notification access, Bluetooth off, status heartbeat, monitoring off);
- "How it works ›" for the details.

Turning the switch on first says why notification access is needed, then opens the settings screen. Installed by USB on 7 December 2026 (backup `outputs/backups/jupiter-iq-20261207-184503.db`). The switch and the amber "Bluetooth is off" line were checked from a screenshot.

## v0.19.3: live odometer milestone (version code 41)

- **Wording:** "400 m to 1,350 km on the clock" read like slang. It is now "400 m · until your odometer reads 1,350 km".
- **Live from the scooter:** Home's lime milestone card now updates from every status broadcast while the scooter is connected, instead of only when Home opens.
- **On Riding:** a lime line under the tiles counts down live from the scooter's odometer. The odometer moves in 0.1 km steps, so it ticks every 100 m.
- **On Ride saved:** a ride that crossed a milestone gets a lime card, "You passed 1,350 km!" with the next one, from the ride's first and last odometer readings (`RidingStats.milestonePassed`, tested on the next ride's likely 1,349.6 → 1,351.2 and the 7 December 10:21 ride, which passed none).
- Installed by USB on 7 December 2026 (backup `outputs/backups/jupiter-iq-20261207-184842.db`). The new Home wording was checked from a screenshot. The Riding line and the passed-milestone card need a ride.

## v0.19.4: labels that say what they measure (version code 42)

"● top 29.5" under the speed, and the tiles "Top 29.5" and "Moving avg 14.4", gave no unit and no scope. The mock-up's "today's best" was ambiguous too. They now read:
- "Top km/h", "Avg km/h" and "Odometer km" on the Riding tiles;
- "Top km/h" and "Avg km/h" on Ride saved.

The top-speed line inside the speed arc was then removed: it was too long for the arc and ran into the ring, and the coral Top km/h tile already explains the coral dot on the arc. The mock-up was changed to match; its top speed is now 36, not below the 32 shown. Installed by USB on 7 December 2026 (backup `outputs/backups/jupiter-iq-20261207-185054.db`). Not checked from a screenshot, because the phone's screen was off.
