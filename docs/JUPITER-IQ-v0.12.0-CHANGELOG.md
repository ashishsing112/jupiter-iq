# Jupiter IQ v0.12.0 Fuel

Build date: 3 December 2026  
Package: `com.jupiteriq.app`  
Version code: 27  
Database schema: 8

## Why

Fuel records could be entered but added up to nothing: no mileage, no cost per km, and the odometer had to be typed by hand even though the scooter reports it. This continues the roadmap's product-experience phase (Phase C).

## What changed

- **The fuel screen is rebuilt.** At the top:
  - **Mileage**, measured from full tank to full tank: the distance between two full-tank fill-ups over the litres put in after the first, up to and including the second. Partial top-ups in between count towards the litres and need no odometer.
  - **Cost per km** over the same intervals.
  - **Fuel price**, the average ₹ per litre across all fill-ups.
  - **Since last reading:** km ridden since the latest fill-up with an odometer, and roughly how many litres that is.
  - **The scooter's own reading:** its economy and range figures, shown beside the measured mileage for comparison.
- **Before two full tanks exist,** the screen says what is needed. If two or more fill-ups have odometer readings but not two full tanks, it shows a **rough** figure, labelled as such: distance between the first and last readings over the litres in between, which assumes the tank is at the same level each time.
- **The odometer fills itself in** from the scooter's latest reading, with when it was seen. Each fill-up records whether its reading came "from scooter" or was "entered".
- **New "Filled to a full tank" box,** off by default so partial fill-ups don't skew the mileage.
- **Tap a fill-up to edit or delete it.** Deleting asks first.
- **Checks:** litres above 8 are refused as a typing slip (the tank holds about 5.1). An odometer that goes backwards or jumps more than 1000 km from the previous full tank is not used, and the screen says which fill-up to correct.

## Database

- Schema 8 adds `fuel_records.full_tank` (1, 0, or null for fill-ups saved before v0.12.0: not recorded) and `fuel_records.odometer_source` ("scooter" or "entered").
- The JSON export includes both columns and reports `database_schema` 8. Backups from earlier versions are upgraded when restored. A schema-8 backup cannot be restored by an older app, which refuses it.

## Code

- New `FuelLog`: full-to-full intervals, combined mileage (by totals, not an average of ratios), the rough figure, average price and distance since the last reading.
- `RideDatabase`: `saveFuel` (add or update), `deleteFuel`, `fuelFills`, `latestOdometer`. `addFuel` and `fuelSummaries` are replaced.
- `FuelActivity` rewritten with the shared `Ui` helpers.
- 6 new unit tests in `FuelLogTest`, including the one real fill-up so far (28 Nov 2026, 3.32 L for ₹339.04, ₹102.12/L, no odometer).

## Verification

- 63/63 JVM tests pass. Android lint: 0 errors, 22 warnings (hard-coded UI text, as elsewhere in the app).
- Installed by USB on 3 December 2026 over v0.11.1, after the phone came back on adb (laptop backup `outputs/backups/jupiter-iq-20261203-111310.db`). The database upgraded to schema 8, with the 28 Nov fill-up unchanged and its new fields blank (not recorded); all 16 rides were kept. The fuel screen showed fuel price ₹102.12/L, mileage and cost per km "not yet" with the two-full-tanks guidance, the scooter's reading (38 km/l, range 63 km), and the odometer pre-filled with 1309.2 km from the scooter at 10:02. The edit dialog opened with the fill-up's values and was cancelled without saving.
- Fixed after that first look: the scooter's "range 63 km" split across lines; the units now stay with their numbers.
- Not yet exercised on the phone: saving, editing or deleting a fill-up (no test entries were added to the real log), and measured mileage, which needs two full-tank fill-ups.
