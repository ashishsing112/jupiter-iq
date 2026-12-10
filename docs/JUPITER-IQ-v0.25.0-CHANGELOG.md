# Jupiter IQ v0.25.0 Riding charts

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 54  
Database schema: 8 (unchanged)

## What's new

Two charts built from the scooter's own frames, which the app already records:

- **Where your riding time goes**, at the top of History, across every ride:
  - a ring split into stopped, under 20, 20–39 and 40+ km/h, with the stopped share in the middle;
  - the time in each band beside it;
  - each ride's Ride details page has its own ring, "Where this ride's time went".
- **Fuel economy by speed**, in History:
  - the scooter's instant km/l averaged for each 10 km/h band, with the best band in lime;
  - a line saying where economy is best and by how much;
  - tapping a bar shows its figure and how many readings it comes from.

On the rides to 10 December: 23% of riding time stopped (1 h 46 min of 7 h 32 min). Economy was best at 40–49 km/h, 57 km/l, 23% more than 46 km/l at 10–19 km/h, and fell to 45 km/l at 60+ km/h.

## How it is worked out (`RidingProfile`)

- **Time:** each speedometer reading (`5A 10` byte 2) counts until the next one. A wait of more than 2 s between readings is the link dropping and is not counted.
- **Economy:** each instant-economy reading (`5A 19` byte 9) goes to the speed band of the latest speedometer reading, if that reading is under 2 s old.
  - Readings of 0 km/l are left out (the scooter reports 0 when idling or off the throttle), as are speeds under 10 km/h, where the figure swings wildly.
  - A band needs 5 readings to be shown.
- Only frames recorded during rides count. History reads them in the background and fills in the charts when ready.
- Bars start a little below the worst band rather than at zero, so an 11 km/l difference is visible. Each bar is labelled with its value.

## Verification

- 111/111 JVM tests (6 new in `RidingProfileTest`). Lint: 0 errors.
- Installed by USB and checked on the phone:
  - History shows both charts, and tapping the 30 km/h bar reads "At 30–39 km/h: 55 km/l, from 288 readings";
  - the 18:11 ride's details show 20% stopped, with 4 + 9 + 5 + 1 minutes making up its 19 minutes.
