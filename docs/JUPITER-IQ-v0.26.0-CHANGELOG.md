# Jupiter IQ v0.26.0 Engine warm-up

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 55  
Database schema: 8 (unchanged)

## What's new

- **History → "Engine warm-up":**
  - engine temperature over the first 15 minutes after switching on, for the last ten rides, against a dashed amber line at 80 °C;
  - the latest ride is teal, rides that started cold and ended before 80 °C are coral, and the rest are grey;
  - a sentence underneath says how long a cold engine typically takes to reach 80 °C and how many rides ended before it did.
- **Ride details → "Engine temperature":** the ride's whole temperature curve, with "Started at 20 °C · 80 °C after 6.2 min · peak 100 °C", "Started warm at 88 °C · peak 98 °C" or "… ended at 74 °C, before reaching 80 °C".

On the rides to 10 December, History reads: "From cold, the engine takes about 6 min to reach 80 °C (17 cold starts). 4 rides ended before it got there, each 5 min or shorter." Those four are the short morning rides of 7 and 8 December.

## How it is worked out (`WarmUp`)

- **Readings:** engine temperature (`5A 18` byte 8, °C + 40), from 2 minutes before the ride was detected to its end. Time counts from the first reading, which comes when the scooter is switched on. A 0 byte (−40 °C) is unreadable and is skipped.
- **Definitions:**
  - a cold start begins under 50 °C;
  - warm is 80 °C;
  - the typical time is the median over cold starts that got warm.
- **Rides left out:**
  - fewer than 60 readings, or fewer than one every 2 s;
  - readings covering less than 80% of the ride. The 1 Dec 09:48 ride's readings stopped early, which would have made it look as if the engine never warmed.
- **Chart:** readings are kept as the hottest in each 10 s, and lines break where readings stop for more than 30 s.

## Verification

- 117/117 JVM tests (6 new in `WarmUpTest`). Lint: 0 errors.
- Installed by USB and checked on the phone: History's warm-up card and sentence, and the 18:11 ride's temperature chart.
