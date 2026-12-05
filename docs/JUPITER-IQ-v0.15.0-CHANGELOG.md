# Jupiter IQ v0.15.0 Navigate

Build date: 5 December 2026  
Package: `com.jupiteriq.app`  
Version code: 31  
Database schema: 8 (unchanged)

## Why

This starts Phase D (navigation). Two parts: directions on the phone, which can be built now, and turn arrows on the scooter's cluster, which need research first. See [JUPITER-IQ-NAVIGATION-RESEARCH.md](JUPITER-IQ-NAVIGATION-RESEARCH.md).

## What changed

- **Dashboard → Navigate:** type a place or address, and Google Maps opens turn-by-turn directions in two-wheeler mode, with traffic and arrival time. The screen says whether monitoring is on, so the ride is recorded. The last five destinations are listed for one tap, and backups carry them. Without Google Maps, any maps app is asked to search for the place.
- The dashboard row is now **History | Fuel | Navigate**.
- **Nothing navigation-related is sent to the scooter.**

## Research

- TVS Connect's code for the Jupiter's cluster was read: two 20-byte frames per update. `5A 4E` carries the distance to the turn, minutes and distance left, the arrow ID and a navigation flag. `5B 4F` carries 17 characters of instruction text. The full layout is in the research note.
- The arrow numbering depends on the Jupiter variant (U279, U566 or U745), the cluster software version and the map provider, so it is not yet known for this scooter. One capture ride with TVS Connect navigating will settle it.
- New laptop tool `tools/btsnoop_nav.py`. It reads an Android HCI snoop log, or the bug report holding one (`--pull` takes it over adb), and lists the ATT traffic with navigation frames decoded. It also reads Linux btmon logs: on the 27 Nov laptop capture it lists the scooter's `5A 10` notifications on handle `0x001E` and the subscription writes on `0x001F`.

## Code

- New `NavigateActivity` and `Destinations` (link building and the recent list; no Android types).
- `BackupManager.SETTINGS` carries `recent_destinations`.
- 3 new unit tests (`DestinationsTest`); 4 for the tool (`tools/test_btsnoop_nav.py`).

## Verification

- 77/77 JVM tests and 12/12 tool tests pass. Android lint: 0 errors; warnings unchanged in kind.
- Installed by USB on 5 December 2026 over v0.14.1 (laptop backup `outputs/backups/jupiter-iq-20261205-150445.db`). The dashboard shows History, Fuel and Navigate. Navigate opened with "Monitoring is off: turn it on from the dashboard to record this ride", the destination field and the empty recent list. The phone resolves the app's navigation link to Google Maps' `MapsActivity`. Uber also handles such links, but the app names Maps explicitly, so no chooser appears. Directions were not started from the app, to keep test trips out of Google Maps history.
