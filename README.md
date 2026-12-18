# Jupiter IQ

An independent, local-first Android companion app for the **TVS Jupiter 125 SmartXonnect** scooter.

Jupiter IQ talks directly to the scooter's instrument cluster over its proprietary Bluetooth protocol, worked out by reverse engineering. With no TVS Connect account and no cloud, it provides:

- automatic ride recording;
- the scooter's own speed, odometer, engine and economy readings;
- fuel and riding analytics;
- Google Maps turn arrows on the cluster.

It combines native vehicle telemetry with Android location services, and keeps everything on the phone.

![Status: alpha](https://img.shields.io/badge/status-alpha-orange) ![Android 12+](https://img.shields.io/badge/Android-12%2B%20(API%2031)-3DDC84) ![Java 17](https://img.shields.io/badge/Java-17-007396) ![No runtime libraries](https://img.shields.io/badge/runtime%20libraries-none-informational) ![Local-first](https://img.shields.io/badge/data-local--first-blueviolet)

> **Status:** alpha, v0.31.2, in personal real-world testing on one scooter since 27 November 2026. Ride recording, scooter telemetry and turn arrows on the cluster all work on the road. See [Real-world validation](#real-world-validation) and [Known limitations](#known-limitations).

## Screenshots

Real screenshots from the phone on 11 December 2026. Status bars and times of day are removed, and nothing that shows routes or places is included.

| Home (light) | Home (dark) | Stats |
|---|---|---|
| ![Home in light mode: this week's distance, rides, riding time and fuel cost, riding streak and last seven days](docs/assets/screenshots/home-light.png) | ![Home in dark mode](docs/assets/screenshots/home-dark.png) | ![Stats: week totals and headline cards for time stopped, best economy and warm-up](docs/assets/screenshots/stats-light.png) |

| Detailed stats | Ride charts | Fuel |
|---|---|---|
| ![Detailed stats: time at each speed, fuel economy by speed and engine warm-up](docs/assets/screenshots/detailed-stats.png) | ![A ride's speed, engine RPM and throttle, and engine temperature charts](docs/assets/screenshots/ride-charts.png) | ![Fuel: mileage full tank to full tank, cost per km and the scooter's own reading](docs/assets/screenshots/fuel.png) |

| Navigate | More | Bluetooth intelligence |
|---|---|---|
| ![Navigate: Google Maps directions with turn arrows on the scooter](docs/assets/screenshots/navigate.png) | ![More: fuel log, sharing with TVS Connect, your data, settings, advanced and exit](docs/assets/screenshots/more.png) | ![Bluetooth intelligence: status heartbeat, phone status, raw packet log, sessions and frame families](docs/assets/screenshots/bluetooth-intelligence.png) |

[Stats in dark mode](docs/assets/screenshots/stats-dark.png). A photo of turn arrows on the physical cluster is still to come.

## Why Jupiter IQ?

Jupiter IQ exists to give the rider control over their own vehicle data, and a fuller riding record than a companion app that needs an account and a phone held open. Its aims:

- Independent access to the scooter's own telemetry.
- Rides that record themselves, with no buttons to press.
- Ride distance from the scooter's odometer, not just GPS.
- Ride history, statistics and fuel running costs.
- Google Maps navigation shown on the instrument cluster.
- Data stored on the phone and owned by the rider: no mandatory account, no proprietary cloud.
- A Bluetooth research layer, so more of the protocol can be decoded over time.

## Features

| Feature | What it does | Status |
|---|---|---|
| Automatic rides | Start and stop on the scooter's speedometer when connected, or on GPS without it. Without the scooter, a ride starts only at 15 km/h, so walks aren't recorded. If GPS drops out, the speedometer carries on, and monitoring restarts after a phone reboot | Working |
| Always-on monitoring | Starts whenever the app opens; a foreground service with a GPS watchdog keeps recording in the background | Working |
| Live riding screen | Speed gauge, distance, time, range, top and average speed, RPM, throttle, live economy, engine and air temperature, battery voltage | Working |
| Home | Distance, rides, riding time and fuel cost for today, the week or the month; riding streak; last seven days; next odometer milestone; last ride | Working |
| Rides | Every ride by day, a "Ride saved" summary, and Ride details with a route map and speed, engine and temperature charts | Working |
| Not a ride | Mark a mistaken ride (a walk, say) as not a ride, with Undo; it's left out of totals, stats and streaks | Working |
| Stats | Week, month or all time: time stopped, the speed with the best fuel economy, engine warm-up from cold, and Detailed stats | Working |
| Fuel | Mileage full tank to full tank, cost per km, odometer filled in from the scooter | Working |
| Navigation | Google Maps directions from the app, with the next turn shown as an arrow on the scooter's cluster | Working; arrows seen on the cluster |
| Phone status on the cluster | Battery, signal, network type and missed calls | Built, opt-in; not yet confirmed on the cluster |
| Share with TVS Connect | Frees the scooter's single Bluetooth link for 30 minutes to 2 hours while rides keep recording by GPS | Working |
| Route maps | OpenStreetMap tiles under each route, cached on the phone; can be switched off | Working |
| Your data | Backup and restore of all data and settings, JSON export, Free up space | Working |
| Themes | Light, dark, or follow the phone; icon tab bar | Working |
| Other scooters | Choose another scooter from a Bluetooth scan | Built; decoding checked on one scooter only |
| Bluetooth research | Raw packet log, frame statistics, session diagnostics, offline import of old captures | Working; raw log off by default |

The tabs are **Home · Rides · Stats · Navigate · More**. Version-by-version detail is in the [changelogs](docs/).

## Getting started

Normal use needs no Developer Options or USB debugging.

1. **Install** the APK (see [Build and installation](#build-and-installation)) and open Jupiter IQ.
2. **Grant the permissions it asks for:** nearby devices (Bluetooth), precise location, and notifications. These are required: monitoring can't run without them.
3. **Allow unrestricted battery use** in **More → Settings → Battery and background**, so Android doesn't stop recording mid-ride.
4. **Choose your scooter** in **More → Advanced → Choose scooter**. Switch the scooter on; the screen scans for 15 seconds and lists likely scooters first. Until you choose one, the app looks for the scooter it was developed on.
5. **Turn on the status heartbeat** in **More → Advanced → Bluetooth intelligence**. The scooter sends its readings only after it receives this once-a-second phone-status packet (see [Bluetooth protocol](#bluetooth-protocol)). Without it, rides are recorded by GPS alone.
6. **Ride.** Monitoring is already on: a ride starts when the scooter moves and is saved when it is switched off. Review rides in **Rides** and **Stats**.

**Optional:**

- **Turn arrows on the cluster:** in **Navigate**, switch on turn arrows and allow notification access for "Jupiter IQ turn arrows". The app reads Google Maps' navigation notification.
- **Phone status on the cluster:** in **Bluetooth intelligence**, turn on phone status. It asks for phone-state permission (network type) and call-log permission (missed calls).
- **Using TVS Connect:** the scooter talks to one app at a time. **More → Let TVS Connect use the scooter** frees it for 30 minutes to 2 hours; rides keep recording by GPS.
- **Raw Bluetooth research log:** switch it on in **Bluetooth intelligence**. It uses a lot of storage, so it is off by default.
- **Without Bluetooth or the scooter:** rides are recorded by GPS. A ride starts at 15 km/h on two GPS readings in a row, and distance comes from GPS.
- **Stopping:** **More → Stop monitoring and exit** stops cleanly. Force stop loses a ride in progress. Opening the app turns monitoring back on.

## Reverse-engineering journey

Jupiter IQ began as an experiment to understand how the SmartXonnect cluster and the official app talk over Bluetooth. Turning it into a working companion took these steps; the full record, with tools, file locations and dead ends, is in the [master project context](docs/JUPITER-IQ-MASTER-CONTEXT.md).

1. **Taking the official app apart.** The official Android app was extracted from the phone (a base APK of about 180 MB plus splits) for static analysis, for interoperability.
2. **On the phone first.** Analysis was first tried on the phone itself, with Termux, Ubuntu under PRoot and a reverse-engineering agent with headless JADX. ARM64 host limitations stopped it, so the work moved to a Linux laptop.
3. **Targeted decompilation.** Full decompilation of the APK's **16 DEX files** ran out of memory, so the relevant classes (about 206) were decompiled one by one with JADX. That identified the custom GATT service, its characteristics, and the packet layouts.
4. **Subscription failures.** The first four experimental apps (v0.1–v0.4) connected and subscribed in every way Android allows: modern and legacy CCCD writes, with and without MTU negotiation, and local-only notification registration. The standard CCCD write fails with status 4, and no data arrived.
5. **Capture limits.** Android's Bluetooth HCI logs weren't readable over ordinary adb, and forwarded snoop captures came back empty. Direct Linux experiments (BlueZ, Bleak, btmon, tshark) gave raw captures without Android's restrictions.
6. **The heartbeat.** v0.5 sent the official app's phone-status packet (`5B 4A`), and the scooter began streaming. Captures since confirm that no frame arrives before the first heartbeat, and the first reply comes 48–66 ms after it. The CCCD write isn't needed at all.
7. **From diagnostics to an app.** v0.6 became a GPS ride tracker. v0.7 added a protocol-independent recorder that stores every payload before decoding, and the heartbeat road test on 30 November 2026 produced the first sustained telemetry.
8. **Decoding against the dashboard.** Odometer, range and average economy were matched against dashboard photographs. Speed was correlated with GPS. Engine frames (RPM, throttle, temperatures, battery) followed from the official app's frame parsers, checked against real rides.
9. **Writing to the cluster.** The navigation frame (`5A 4E`) and its turn pictograms were decoded from a Bluetooth snoop log of the official app navigating. Jupiter IQ now drives the cluster's turn arrows from Google Maps.
10. **Quirks found on the road.** The scooter drops a silent link about 11 s after connecting, so the first heartbeat goes out 300 ms after subscribing.

### Milestones

| Version | Date (2026) | Milestone |
|---|---|---|
| v0.1–v0.4 | before 27 Nov | BLE discovery and notification-subscription experiments |
| v0.5 | 27 Nov | First native telemetry, after sending the phone-status heartbeat |
| v0.6 | by 28 Nov | GPS ride tracker with automatic rides and a GPS watchdog |
| v0.7 | 28–30 Nov | Raw Bluetooth recorder; heartbeat road-tested |
| v0.8–v0.9 | 1 Dec | Scooter odometer, speed, range and economy; rides start on the scooter |
| v0.10–v0.13 | 2–3 Dec | Ride history and maps, backup and restore, fuel mileage, dashboard |
| v0.14–v0.17 | 3–6 Dec | Scooter picker, Google Maps navigation, cluster turn arrows, phone status |
| v0.18–v0.19 | 7 Dec | Always-on monitoring; redesigned Home and riding screens |
| v0.20–v0.24 | 10 Dec | Sharing with TVS Connect, OpenStreetMap routes, engine telemetry, storage slimmed |
| v0.25–v0.30 | 10 Dec | Stats tab and charts, simpler menus, light theme, icon tabs |
| v0.30.1–v0.31.2 | 11 Dec | No rides from walks; "Not a ride" with Undo |

## Technical architecture

```mermaid
flowchart TD
    scooter["TVS Jupiter 125 SmartXonnect cluster"]
    ble["BleManager: GATT link, reconnects"]
    heartbeat["StatusPacket + PhoneStatusReader: 5B 4A heartbeat"]
    nav["MapsNavigationListener + ClusterNavigator: 5A 4E turn arrows"]
    maps["Google Maps navigation notification"]
    recorder["BleCaptureRecorder: optional raw packet log"]
    decoder["NativeTelemetry: speed, odometer, engine, economy"]
    gps["Android location: GPS and network, watchdog"]
    service["RideMonitoringService: foreground service"]
    rides["RideDetector, RideDurations, RideEndPolicy"]
    db[("RideDatabase: SQLite")]
    ui["Home, Rides, Stats, Navigate, More"]
    osm["OpenStreetMap tiles: MapTiles cache"]
    data["Backup, restore, JSON export"]
    laptop["tools/ride_data_server.py: adb copy or export"]
    mcp["MCP server"]
    http["Local HTTP API"]

    scooter <--> ble
    heartbeat --> ble
    maps --> nav --> ble
    ble --> recorder --> db
    ble --> decoder --> service
    gps --> service
    service --> rides --> db
    decoder --> db
    db --> ui
    osm --> ui
    db --> data
    db --> laptop
    data --> laptop
    laptop --> mcp
    laptop --> http
```

The service decides speed and ride state from the speedometer when the scooter is connected, and from GPS otherwise. Every decoded frame is stored with its raw hex, so ride figures and charts can be recomputed from the database.

| Component | Technology |
|---|---|
| App | Native Java 17, no runtime libraries (JUnit for tests only) |
| Build | Gradle, Android Gradle Plugin 8.7, compile and target SDK 35 |
| Minimum Android | 12 (API 31) |
| Bluetooth | Android BLE and GATT APIs |
| Location | Android `LocationManager` (GPS, network fallback) |
| Background | Foreground service (location type) |
| Storage | SQLite, schema 9 |
| Maps | OpenStreetMap tiles; Google Maps for navigation |
| Reverse engineering | JADX, targeted DEX decompilation, Bluetooth snoop logs |
| Bluetooth investigation | BlueZ, Bleak, btmon, tshark |
| Laptop analysis | Python 3: MCP server and local HTTP API |
| Data portability | SQLite backups and JSON export |

## Bluetooth protocol

The cluster exposes a custom GATT service, `5456534D-5647-5341-5342-454E544F5251`. Jupiter IQ subscribes to its notifying characteristic, and writes only the heartbeat and, when navigation is on, turn arrows.

**Incoming (scooter → phone):**

| Frame | Decoded fields (0-based bytes) |
|---|---|
| `5A 10` | speed (2), odometer (3–5 ÷ 10), throttle (10 ÷ 2 %), RPM (17–18) |
| `5A 18` | intake air (7 − 40 °C), engine temperature (8 − 40 °C), battery (11 × 0.1 V) |
| `5A 19` | average economy (8), instant economy (9), range (11–12), idle start-stop count (15–17) |
| `5A 11` | service reminder (4), fault code (8) |

**Outgoing (phone → scooter):**

| Frame | Purpose |
|---|---|
| `5B 4A` | Phone-status heartbeat, once a second: time, date, overspeed limit, and optionally battery, signal, network type and missed calls. Required for the scooter to stream. Off until switched on. |
| `5A 4E` | Navigation: the next turn's pictogram and distance, from Google Maps |

Not every field has been checked independently:

- **Matched against the dashboard:** odometer, range and average economy.
- **Correlated with GPS:** speed.
- **Taken from the official app's parsers and checked for plausibility on real rides:** the engine fields.

The [protocol evidence register](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) records how each was checked, and marks earlier offsets that were superseded. No odometer, calibration, firmware, diagnostic or vehicle-control commands are implemented.

### Protocol research tools

**More → Advanced → Bluetooth intelligence** keeps the protocol open to further decoding without dedicated test sessions:

- An optional raw log of every payload in and out, including unknown frame families, stored before any decoding.
- Connection-session diagnostics and per-frame-family statistics.
- Import of v0.5-era captures for offline analysis.
- Decoded frames are always stored with their raw hex, so new decoders can be run over old rides.

Automatic field discovery and versioned re-decoding are ideas, not features.

## Real-world validation

Measured from the phone's database on 11 December 2026: one Android phone and one TVS Jupiter 125 SmartXonnect, 27 November to 11 December 2026.

| Measure | Result |
|---|---|
| Rides recorded | 36 counted (2 more marked "Not a ride") |
| Distance and riding time | 143.3 km, 5.8 hours moving |
| GPS vs scooter odometer | 16 rides with full GPS coverage: 94.3 km by GPS against 94.4 km by odometer; median difference 0.6 %, range −3.6 % to +4.0 % |
| Scooter data on rides | Since 6 Dec, 15 of 17 rides had odometer readings for the whole ride, and 2 partial |
| GPS coverage | Median 100 % across 28 rides over two minutes; 24 of them at 95 % or more |
| Bluetooth connection | Median 0.24 s from connection attempt to link (37 connections since 6 Dec) |
| First telemetry | Median 1.1 s from link to first scooter frame. The slowest tenth took up to 11 s, the silent-link drop |
| Fuel economy | 31.7 and 31.6 km/l on two tanks, full tank to full tank (5 and 18 Dec 2026). The scooter's own figure reads 37–38 |
| Dashboard checks | Odometer, range and average economy matched dashboard photographs |
| Turn arrows | Seen on the physical cluster |
| Storage | Free up space took the app from 169 MB to about 30 MB, with all rides kept |
| Automated tests | 123 JVM tests passing |

**Not yet measured:** battery use, database growth per riding hour, and how often rides start and stop at exactly the right moment. Background reliability also isn't measured. It depends on the phone: on 8 December Force stops lost 13.4 km of rides. Since v0.32.0 monitoring restarts after a reboot or an update.

## Build and installation

Requirements: Java 17, Android SDK Platform 35 and Build Tools 35.

```bash
ANDROID_HOME=$HOME/Android/Sdk ./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It needs Android 12 (API 31) or newer. The repository root opens directly in Android Studio.

To install on a phone connected by USB or wireless debugging:

```bash
scripts/install.sh --build
```

The script backs up the app's existing database to `outputs/backups/`, checks the APK's signing certificate, and updates in place, keeping ride data.

### Signing

Android installs an update only over an app signed with the same key.

- **Maintainer builds:** signed with one permanent key at `~/.config/jupiter-iq/signing.keystore`, which carries the certificate the original installation was made with:

  ```
  SHA-256 c3:0a:8b:1b:c1:6b:b5:4c:2f:bc:f6:03:66:f3:f1:20:6a:bf:d1:b7:25:9f:2a:b9:e1:e2:fa:d1:15:03:83:4a
  ```

  Without this file no build can update that installation, short of uninstalling, which deletes its data. Keep a copy off the laptop. The build stops if the key is missing, and `scripts/install.sh` refuses an APK signed with any other certificate.
- **Contributor builds:** point the build at your own Android debug key. Android Studio creates one with the same default passwords:

  ```bash
  ./gradlew assembleDebug -Pjiq.keystore=$HOME/.android/debug.keystore
  ```

  (`JIQ_KEYSTORE` works too.) Such a build installs as a fresh app. It can't update an installation signed with another key, so move data across with **Back up** and **Restore**.
- **Release builds:** no separate release signing is set up yet. Release builds use the same key as debug.

No signing key or credential is ever committed.

## Data ownership and privacy

Jupiter IQ's own data stays on the phone:

- Rides, routes, scooter readings, fuel records and diagnostics live in a local SQLite database.
- There is no account and no Jupiter IQ server.
- Nothing is uploaded automatically. Exports and backups go only where you save them.
- The raw Bluetooth log, maps and phone status are all optional.

Other services see what they need to work:

- **OpenStreetMap** tile requests reveal the map area being shown, but never the ride. Tiles are cached for 30 days, and **More → Settings → Maps under routes** turns them off.
- **Google Maps** handles navigation under Google's own terms. Jupiter IQ reads only its navigation notification.
- **Backups saved to a cloud drive** are governed by that provider.

Phone-state and call-log permissions are requested only when phone status is turned on, and what they read goes only to the scooter's cluster.

## Backup and restore

Under **More → Your data**:

- **Back up** saves the whole database as one `.db` file wherever you choose. Home warns after two weeks without a backup.
- **Restore a backup** replaces everything on the phone after showing what each side holds. Turn monitoring off first in **More → Settings**.
  - The file is checked first: that it's a Jupiter IQ database, undamaged and not from a newer version.
  - Older backups are upgraded to the current schema, and the swap happens in one transaction.
- **Export all data** writes one JSON file.
- **Free up space** deletes the raw Bluetooth log and a restore's leftover copy, then compacts the database.

A backup carries the app's settings too: status heartbeat and overspeed limit, GPS mode, speed source, scooter, and a Trip A check in progress. Monitoring itself is never restored; it turns on when the app is next opened.

**Moving to a new phone:**

1. Back up on the old phone and copy the file across.
2. Install on the new phone, then **Restore a backup**.
3. Open the app, grant its permissions, and allow unrestricted battery use.

Use **Stop monitoring and exit** on the old phone, since two phones compete for the scooter's single connection.

## Laptop data analysis and MCP integration

`tools/ride_data_server.py` copies the app's database from the phone over adb (USB or wireless debugging), or loads an app export, and answers questions from that copy. It needs only Python 3 and never writes to the phone.

- **MCP server for Claude:** `.mcp.json` registers it as `jupiter-iq` for Claude Code in this folder. Its tools:
  - `sync_from_phone` and `import_export` load the data;
  - `list_rides`, `get_ride` and `get_ride_track` (JSON, GeoJSON or GPX) give rides and routes, with `marked_walk` for rides marked "Not a ride";
  - `get_ride_speeds` compares GPS speed with the speedometer;
  - `get_diagnostics` returns diagnostic events;
  - `query_sql` runs read-only SQL.
- **HTTP API:** `python3 tools/ride_data_server.py --http 8765` serves JSON on `http://127.0.0.1:8765`, answering only on this laptop.
  - `GET`: `/status`, `/rides`, `/rides/{id}`, `/rides/{id}/track?format=gpx`, `/rides/{id}/speeds`, `/diagnostics?ride_id=`
  - `POST`: `/sync`, `/import`, and `/sql` with a body of `{"sql": "..."}`
- **Without adb:** put an app export in `~/Downloads` and run `import_export`, or `python3 tools/ride_data_server.py import`.
- **Command line:** `python3 tools/ride_data_server.py sync` copies the database and prints a summary.

The copy is kept at `outputs/phone/jupiter-iq-latest.db`. Backups can be read directly with `JIQ_DB=path`.

## Known limitations

- **Tested on one scooter.** Other TVS models and cluster firmware versions are untested, and several scooters share one ride and fuel history.
- **Unidentified fields.** Some proprietary Bluetooth fields are still unknown, including the fuel level, whose unit isn't known.
- **Lightly validated fields.** The engine fields come from the official app's parsers and are plausible on real rides, but haven't been compared with an independent instrument. Phone status on the cluster isn't confirmed.
- **Background recording depends on Android.** It needs the permissions and unrestricted battery use. Force stop ends monitoring until the app is opened again. After a reboot monitoring restarts by itself, but Android may hold back GPS until the app is opened, so rides until then have no route.
- **Ride detection is still being refined.** Without the scooter, a GPS ride is detected a median 14 s after pulling away.
- **One connection at a time.** The scooter talks to one app at a time. Lend it to TVS Connect from More rather than force-stopping.
- **Raw log storage.** The raw Bluetooth log uses a lot of storage. Old rides can only be re-analysed from what was captured and kept.
- **Release status.** This is an alpha-stage personal project.

## Roadmap

**Bluetooth and vehicle data**
- [ ] Decode the fuel level and the remaining status flags; investigate ignition and engine state.
- [ ] Interpret fault codes.
- [ ] Validate more fields against physical readings.
- [ ] Re-decode stored frames when decoders improve.

**Rides**
- [x] Restart monitoring after a phone reboot.
- [ ] Improve ride classification and short-ride detection.
- [ ] Add ride confidence measures.
- [ ] Measure ride start and stop accuracy.

**Fuel**
- [ ] Add photo-assisted fill-ups and receipt OCR.
- [ ] Look up nearby petrol prices.
- [ ] Improve range prediction.

**Navigation**
- [ ] Add destination suggestions from Google Places, with request limits ([plan](docs/JUPITER-IQ-PLACES-AUTOCOMPLETE-PLAN.md)).

**Platform**
- [ ] Keep separate histories for several scooters, and validate other SmartXonnect models.
- [ ] Profile battery use and database growth.
- [ ] Set up separate release signing and a stable public release.

## Repository structure

```
app/              Android app module (Java, no runtime libraries)
docs/             Project context, protocol notes, changelogs, ride notes, third-party notices, screenshots
scripts/          install.sh: back up the phone database and install the debug build
tools/            ride_data_server.py: MCP server and local API over the phone's ride data
                  btsnoop_nav.py: decodes the official app's navigation frames from a Bluetooth snoop log
legacy/v0.5/      The v0.5 Bluetooth experiment app, kept for reference
```

APKs, phone databases, captures and photos are deliberately not committed.

## Research and historical documentation

- [Master project context](docs/JUPITER-IQ-MASTER-CONTEXT.md): full history, the reverse-engineering record, findings, roadmap and development rules.
- [BLE protocol evidence register](docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md) and [capture architecture](docs/JUPITER-IQ-BLE-CAPTURE-ARCHITECTURE.md).
- [BLE capability discovery](docs/JUPITER-IQ-BLE-CAPABILITY-DISCOVERY.md) and [navigation research](docs/JUPITER-IQ-NAVIGATION-RESEARCH.md).
- [Latest changelog](docs/JUPITER-IQ-v0.31.0-CHANGELOG.md), covering v0.31.0–v0.31.2. Earlier changelogs are in `docs/`.

## Contributing

This is a personal project in alpha. Issues and suggestions are welcome.

- To build, follow [Contributor builds](#signing).
- Run `./gradlew testDebugUnitTest` before proposing a change.
- Don't include personal data, captures from your own vehicle, or anything taken from the official app.

## License

No license has been chosen yet, so all rights are reserved by default. Third-party assets are listed in [THIRD-PARTY-NOTICES.md](docs/THIRD-PARTY-NOTICES.md): Material Symbols tab icons (Apache 2.0) and OpenStreetMap tiles (ODbL).

## Disclaimer

This is an unofficial personal project, not affiliated with or endorsed by TVS Motor Company. Use it at your own risk, and never interact with the app while riding.
