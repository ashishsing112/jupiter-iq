# Jupiter IQ v0.21.0 Trips first

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 45  
Database schema: 8 (unchanged)

## Why

The rider wanted trip data, not the streak, to lead Home: kilometres ridden, what the riding cost, and trips made. The bar chart on Ride saved didn't do anything: "make it interactive or let it go".

## What changed

- **Home leads with a trip card**, with **Today / Week / Month** tabs:
  - kilometres ridden, in big type;
  - three tiles: **Trips**, **Riding** time (moving, "1h 23m") and **Fuel cost** (≈ ₹, the period's km times the running cost per km, lime).
- **The streak is a slim coral strip** under the trip card ("10 · day riding streak · ride today to keep it going"), shown only while there is a streak.
- **The last-7-days chart is interactive:** tap a day to see its distance and number of trips. New `RidingStats.lastSevenDaysTrips`, tested.
- **Ride saved's "today so far" bars open rides:** tap another ride of the day to see it.
- `Ui.bars` takes an optional tap handler.

## Verification

- 101/101 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 10 December 2026 (backups `outputs/backups/jupiter-iq-20261210-102800.db` and `-102837.db`).
- Checked from screenshots:
  - Week showed 24.7 km, 11 trips, riding and ≈ ₹79;
  - the Today tab switched the card;
  - tapping Wednesday showed "Yesterday · 3 trips · 8.4 km".
- After the first look, "1 h 23 min" wrapped in its tile and was shortened to "1h 23m".
- **Not checked:** tapping a bar on Ride saved.
