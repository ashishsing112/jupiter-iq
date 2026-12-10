# Jupiter IQ v0.19.5 TVS arrows and a centred speed

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 43  
Database schema: 8 (unchanged)

## Why

The rider rode with Jupiter IQ on 7–9 December and with TVS Connect, which navigated, on the morning of 10 December. The bug report's snoop log covers the TVS ride, about 09:34–09:50 IST.

**What TVS Connect sends that Jupiter IQ doesn't:**
- **More arrow types.** TVS Connect sent 1 for "Sharp Left" (33 frames), 2 for "Slight Left" (38) and 67 for "At the roundabout" (16). Jupiter IQ sent the plain left arrow (0) for every left and straight on (7) for roundabouts. TVS Connect's `getMMIv2PictogramIdsForCluster` remaps a few of its map provider's ids and passes the rest through, so these are ids the cluster accepts. Its table maps slight right to 5. Sharp right appeared in neither the capture nor the table.
- **`5B 9C`** (3 frames): unread WhatsApp, Facebook and Instagram counts, from TVS Connect's notification listener. Not built.
- **`5A F1`, `5B 52`, `5A 53`** once at connect: a date sync (day 10, month index 11, year 2026), the rider's name, and a settings frame the scooter acknowledges with `5A 54`. Not built. Jupiter IQ's heartbeat already carries the date and time.

**What the scooter sends:** the same frame types to both apps (`5A 10`, `5A 18`, `5A 19`, `5A 11`, `5A 16`, `5A 7D`, `5B 42`). Jupiter IQ's own sessions also hold `5A 37` and one unknown type. No scooter data is missing.

**Heartbeat:** TVS Connect's `5B 4A` and Jupiter IQ's match field for field (signal, battery, network type, time, date, missed calls). The only difference is byte 16, voice assist, where TVS Connect sends 1 and Jupiter IQ 0. TVS Connect sends one every 2 s, Jupiter IQ every 1 s.

**What went wrong with recording:** the odometer shows 16.6 km never recorded (7 Dec 1,349.6 → 1,352.8 and 8 Dec 1,360.7 → 1,374.1).
- **7 Dec:** monitoring was off from 10:43 to 17:52, the mid-trip mis-tap fixed in v0.18.0.
- **8 Dec:** Android's exit records show eight **Force stops from Settings** between 7 and 9 December while the service ran: 7 Dec 19:10, 19:40, 20:01; 8 Dec 13:19; 9 Dec 03:29, 10:19, 19:38, 19:56. None of them were crashes. The 13:19 stop on 8 Dec left nothing running until the app was opened at 20:05, so that afternoon's riding (13.4 km) was missed. The 19:40 stop on 7 Dec cut ride 27 thirty seconds after it resumed, so it was closed as "app was restarted". The 03:29 stop looks like Samsung's nightly auto-optimisation. The daytime ones were most likely stopping Jupiter IQ so TVS Connect could connect.

**Speed alignment:** a 7 December screenshot shows the riding speed "1" and its "km/h · GPS" label left of the arc's centre after the speed dropped from two digits. The wrap-content block kept its old left edge.

## What changed

- **Arrows:** `ClusterNavigator.pictogram` sends sharp left 1, slight left 2, slight right 5 and roundabout 67. Sharp right stays on the right arrow (3). The phone's turn band shows ←, ↖, ↗ and ↻ to match. Tested in `ClusterNavigatorTest`.
- **Speed:** the block inside the arc is now full width with the text centred, and the figures are tabular (`tnum`), so the speed stays centred at any number of digits.

## Not changed

- **Force stops.** Nothing in the app can stop a Force stop. A "pause for TVS Connect" switch that releases the scooter, and resumes later or on the next app open, would avoid needing one.
- **`5B 9C` social counts, rider name and date sync:** not built.

## Verification

- 101/101 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 10 December 2026 (backup `outputs/backups/jupiter-iq-20261210-101747.db`).
- **Not yet seen:** the centred speed and the new arrows. Both need a ride, and the arrows need one with turns of those kinds.
