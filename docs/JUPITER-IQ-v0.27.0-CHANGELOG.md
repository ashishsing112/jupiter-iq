# Jupiter IQ v0.27.0 Stats tab

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 56  
Database schema: 8 (unchanged)

## Why

The rider asked for the charts in a tab of their own, for a simple view with a button for the detailed one, and whether the sentences under the charts follow the data. History had grown into totals, three chart cards and the ride list, and its totals repeated Home's trip card.

## What changed

- **Tab bar:** Home · Rides · Stats · Navigate · More. History is now **Rides**.
- **Stats** (new tab):
  - a Week / Month / All time switch, remembered between visits;
  - a totals card: distance, rides, riding time and top speed for the period;
  - three headline cards, each a big figure, one line of detail and a small chart:
    - **% of riding time stopped**, with a mini ring;
    - **best economy and the speed it comes at**, with mini bars;
    - **minutes to warm up from cold** and how many cold starts ended before 80 °C, with mini warm-up lines;
  - **Detailed stats ›**, which opens the full charts for the same period.
- **Detailed stats** (new screen): the full ring with each band's time, the tappable economy bars with their sentence, and the warm-up chart with its key and sentence.
- **Rides:** only the ride list grouped by day. The totals tiles and charts moved to Stats.

Every figure and sentence is worked out again from the period's rides each time Stats or Detailed stats opens, and when the period changes. A slow load finishing after the period has changed is dropped. A period without enough readings says so instead of showing a card. Checked on the phone:

| | Week | Month |
|---|---|---|
| Distance | 31 km, 14 rides | 113 km, 25 rides |
| Stopped | 20% | 24% |
| Best economy | 50 km/l at 30–39 km/h, 16% more | 57 km/l at 40–49 km/h, 23% more |
| Warm-up | 7 min, 4 of 10 cold starts ended before 80 °C | 6 min, 4 of 16 |

## Verification

- 117/117 JVM tests. Lint: 0 errors.
- Installed by USB. Checked the tab bar, Stats for Month and Week, Detailed stats for Week, and Rides.
