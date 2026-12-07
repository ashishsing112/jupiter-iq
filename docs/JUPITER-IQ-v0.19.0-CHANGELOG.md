# Jupiter IQ v0.19.0 Mix

Build date: 7 December 2026  
Package: `com.jupiteriq.app`  
Version code: 38  
Database schema: 8 (unchanged)

## Why

The app worked but looked plain: stock buttons and grey text. It was redesigned on a canvas over four rounds of feedback:
- a dark dashboard;
- a black and road-yellow version;
- three light, playful colour schemes;
- a mix of them, the one chosen.

The rider asked for an interface that makes people enthusiastic about the app, so Home now celebrates the rider's own riding instead of listing settings.

## What changed

- **The Mix look.** Dark ground (`#0D1017`), rounded cards, heavy figures, and each accent with one job:
  - teal: live and riding;
  - coral: streaks and achievements;
  - lime: milestones and money;
  - amber: problems.

  The colours and builders live in `Ui`.
- **Home (between rides):**
  - a coral **riding-streak** card with a circle per day, plus "Ride tomorrow to make it 9" (or a "start a streak" card);
  - **last 7 days** in rounded bars, today in teal;
  - a lime card for the **next odometer milestone** (every 50 km, "400 m to 1,350 km") with a progress bar;
  - **range, economy and running cost per km**, which opens the fuel log when tapped;
  - the **last ride** with a mini route.
- **Riding (while a ride records):**
  - the **next turn** as a teal band, when Google Maps is navigating;
  - a **speed arc** (`GaugeView`, 0–80 km/h) that eases to each reading, with a coral dot at the ride's top speed;
  - six tiles: distance, time, range, top, moving average, odometer.
- **Ride saved (new, `RideSummaryActivity`):**
  - opens by itself when a ride is saved with the app in view, and from the last ride on Home;
  - shows the route, the distance counting up in big type, "your longest ride today" when it is, top speed, moving average and fuel cost;
  - a "today so far" card with a bar per ride;
  - **Share ride** (distance, time, top speed and streak only, never the route) and a link to the full ride details.
- **Tab bar:** Home, History, Navigate, More. Fuel moved to More → Riding, and to the range card on Home.
- **Clearer battery warnings:** "Battery saver is on" and "Battery optimisation is on" are separate warnings now, replacing one message that blamed battery saver for both. Warnings are amber cards.
- **New `RidingStats`** (pure, tested) works out the streak, the last seven days, milestones, and cost per km. Cost per km comes from full-tank fill-ups when there are two, otherwise from the average fuel price over the scooter's economy reading.

## Not changed yet

History, ride details, Fuel, Navigate and More keep their old look; they come next. The headings use Android's built-in heavy sans-serif, not the mock-up's Bricolage Grotesque, which would mean bundling a font file.

## Tests

`RidingStatsTest` (4 tests) uses the rides of 27 November to 7 December 2026:
- an 8-day streak, still alive the next morning and broken the day after;
- last 7 days of 56.0, 3.7, 6.9, 3.2, 4.3, 7.7 and 4.1 km;
- 1,349.6 km being 400 m from 1,350;
- ₹3.22 a km measured from the two fill-ups, or ₹2.69 from the fuel price at 38 km/l.

101/101 JVM tests pass. Lint: 0 errors, 36 warnings (down from 43).

## Verification

- Installed by USB on 7 December 2026 over v0.18.0 (laptop backups `outputs/backups/jupiter-iq-20261207-183232.db` and `-183352.db`).
- Checked from screenshots on the phone:
  - **Home:** the 8-day streak card (30 Nov to 7 Dec), last 7 days 86 km with today in teal, "400 m to 1,350 km", range 134 km · 38 km/l · ₹3.2 a km, and the last ride (1.5 km in 7:48) with its route.
  - **Ride saved, from the last ride:** route, 1.5 km, "your longest ride today", top 29.5, moving average 14.4, fuel ≈ ₹5, today so far 4.1 km · 4 rides.
- Fixed after the first look: the streak figure's top was clipped, and the routes ran into the cards' rounded corners.
- **Not yet seen:** the Riding screen, which needs a ride; Ride saved opening by itself when a ride ends; and Share.
