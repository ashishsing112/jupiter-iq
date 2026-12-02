# Jupiter IQ v0.10.0 History

Build date: 2 December 2026  
Package: `com.jupiteriq.app`  
Version code: 24  
Database schema: 7 (unchanged)

## Why

Ride history was a plain text list with no routes, and nothing totalled distance by day, week or month. This is the first step of the roadmap's product-experience phase (Phase C).

## What changed

- **Ride history** is rebuilt:
  - At the top are totals for today, this week (from Monday), this month and all time: distance, rides and moving time.
  - Rides are grouped under day headings ("Today", "Yesterday", "Tue, 1 Dec").
  - Each ride shows a route thumbnail, start and end times, distance, moving time and top speed, and how the ride ended in plain words ("Scooter switched off", "Stopped for 3 minutes").
- **Tapping a ride** opens a new ride screen with:
  - **A route map** coloured by GPS speed (under 20, 20–35, 35–50 and 50+ km/h), with start (green) and end (white) markers and a scale bar. Pinch to zoom, drag to pan when zoomed, and double-tap to zoom in or reset.
  - **Ride numbers:** moving and stopped time, top speed, average while moving, GPS and scooter distance, odometer start and end, fuel economy and range at the end, GPS coverage and how the ride ended.
  - **A speed chart** with the speedometer and GPS on one time axis.
- **Distances** use the scooter's odometer when it covered the whole ride, and GPS otherwise. Each ride says which one it used.

## Design choices

- **The map is drawn from the recorded GPS points alone, with no map tiles.** The app still has no internet permission, so routes never leave the phone. Street tiles could come later as an opt-in.
- **Gaps are left blank.** Where the GPS recording stops for more than 30 s, or jumps more than 0.5 km between fixes, the route is not joined with a straight line. Nothing is drawn that was not recorded. The speed chart breaks the same way.
- Rides recorded before moving time was measured (rides 1–7) say so instead of showing 0 min.

## Code

- New: `RideRecord`, `RideHistory` (period totals and wording), `RouteGeometry` (projection, gap splitting, speed bands, scale bar), `SpeedSeries`, `RouteView`, `SpeedChartView`, `RideDetailActivity` and `Ui`.
- `RideDatabase`: `rideRecords()`, `rideRecord(id)`, `route(rideId)`, `scooterSpeeds(from, to, bucket)` (highest speedometer reading per 5 s, from `telemetry`) and `economyAndRange(from, to)`. These replace the old text-only `rideSummaries()`.
- 10 new unit tests in `RideHistoryTest` and `RouteGeometryTest`.

## Verification

- 51/51 JVM tests pass. Android lint: 0 errors, 16 warnings.
- Not yet installed: the phone was unreachable over adb when this was built, so the screens have not been seen on a device yet.
