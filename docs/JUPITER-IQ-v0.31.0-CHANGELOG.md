# Jupiter IQ v0.31.0 Mark as walk (and v0.31.1 Not a ride, v0.31.2 Undo)

Build date: 11 December 2026  
Package: `com.jupiteriq.app`  
Version code: 62  
Database schema: **9** (adds `rides.walk`)

## Why

Two walks on 11 December became rides. v0.30.1 stops most of them by needing 15 km/h without the scooter, but GPS can still be fooled, and the rider wanted to mark a ride as a walk rather than delete it.

## What changed

- **Ride saved → "Not a ride? Mark as a walk":**
  - the ride stays in the database and in the Rides list, greyed out, with "Walk: not counted in totals";
  - its screen shows a grey **Walk** badge and no fuel cost;
  - "Count it as a ride" on the same screen undoes it;
  - the link is hidden while a ride is still recording.
- **Walks are left out of everything that counts:** Home (trip card, last seven days, streak, last ride), Stats and Detailed stats, and the day card on Ride saved. All of these read `RideDatabase.rideRecords()`, which now skips walks; the Rides list reads `rideRecordsWithWalks()`.
- **Schema 9** adds `walk INTEGER NOT NULL DEFAULT 0` to `rides`. Existing rides count as rides. Backups from older versions upgrade the same way when restored. The JSON export includes `walk`, and the laptop ride-data tool reports `marked_walk`.
- **Connected rides are unchanged:** with the scooter connected, 5 km/h still starts a ride, and nothing is marked automatically.

## Verification

- 122/122 JVM tests, one new for how a walk reads in the Rides list. Lint: 0 errors.
- Installed by USB. The schema upgrade ran on the phone. `scripts/install.sh` backed the database up first, to `outputs/backups/jupiter-iq-20261211-140359.db`.
- Marked the two walks of 11 December (06:28 and 13:26) from their Ride saved screens:
  - Home's today went from "3 rides, 4.1 km" to "1 ride, 3.8 km", and the week from 35.5 to 35.2 km;
  - Rides lists both greyed as walks.

## v0.31.1: "Not a ride" instead of "Walk"

Version code 63. The rider preferred "Not a ride", since a ride left out of totals isn't always a walk. On screen:

| Where | v0.31.0 | v0.31.1 |
|---|---|---|
| Ride saved link | Not a ride? Mark as a walk | Mark as not a ride |
| Ride saved badge | Walk | Not a ride |
| Once marked | Marked as a walk, so it's left out of … | Marked as not a ride, so it's left out of … |
| Rides list | Walk: not counted in totals | Not a ride: not counted in totals |

The database column stays `rides.walk`, so there's no schema change and the two marked rides keep their mark. Checked on the phone: both list rows, the marked ride's badge and line, and the link on an ordinary ride. 122/122 tests, lint 0 errors.

## v0.31.2: Undo

Version code 64. The rider asked what happens if someone marks a ride by mistake.

- **Undo bar:** straight after "Mark as not a ride" (or "Count it as a ride"), a bar above Share and Done reads "Marked as not a ride · **Undo**" (or "Counted as a ride again · **Undo**"). Undo puts the mark back as it was. The bar fades after 8 seconds. It replaces the short toast.
- **Later:** a marked ride's screen now shows its explanation and a separate teal **Count it as a ride** link, instead of burying the link at the end of a grey sentence.

Checked on the phone with the 10:11 ride: marked it, the bar appeared, Undo turned it back into a ride, and the bar faded. Rides still lists only the two rides that are really marked. 122/122 tests, lint 0 errors.
