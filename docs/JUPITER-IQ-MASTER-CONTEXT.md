Below is the consolidated **Jupiter IQ Master Project Context**, combining our original product vision, reverse-engineering history, previous experiments, real-world ride data, latest implementation, development preferences and future roadmap.

It is intended to serve as the single source of project context for ChatGPT, Codex or another development agent. The latest implementation supersedes older application behaviour, but historical research is retained.

# **Jupiter IQ — Master Project Context**

**Last updated:** 6 December 2026\
**Built version:** `0.31.2-undo` (installed 10 December 2026)\
**Version code:** 64 (database schema 9)\
**Package:** `com.jupiteriq.app`\
**Project stage:** MVP development and real-world validation\
**Target vehicle:** TVS Jupiter 125 SmartXonnect\
**Platform:** Native Android

## **Latest update — mark as not a ride, with undo (v0.31.0–v0.31.2, 11 December 2026)**

Ride saved has "Mark as not a ride", called "Mark as a walk" in v0.31.0. Marked rides stay in Rides, greyed, and are left out of Home, Stats and streaks. An Undo bar follows every change, and "Count it as a ride" undoes it later. Schema 9 adds `rides.walk`. The two walks of 11 December are marked. See [JUPITER-IQ-v0.31.0-CHANGELOG.md](JUPITER-IQ-v0.31.0-CHANGELOG.md).

## **Walks no longer become rides (v0.30.1, 11 December 2026)**

Without the scooter connected, a ride starts only when GPS reads 15 km/h on two fixes in a row. With the scooter connected, 5 km/h still starts one. Two walks on 11 December (rides 37 and 39) prompted it. See [JUPITER-IQ-v0.30.1-CHANGELOG.md](JUPITER-IQ-v0.30.1-CHANGELOG.md).

## **Tab icons (v0.30.0, 10 December 2026)**

The tab bar shows icons: house, scooter (Rides), bar chart, arrow and dots. The selected tab is wider and shows its word. The icons are Material Symbols vector drawables (Apache 2.0); see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) and [JUPITER-IQ-v0.30.0-CHANGELOG.md](JUPITER-IQ-v0.30.0-CHANGELOG.md).

## **Light theme (v0.29.0, 10 December 2026)**

Settings → Appearance offers System, Light or Dark. System, the default, follows the phone. Every screen extends `ThemedActivity`, which applies `Ui`'s light or dark palette before building, and rebuilds when the choice changes. Light mode uses plain OpenStreetMap tiles. v0.29.1 gives the streak card two clean lines and puts Stats' totals in Home's divided figure row. See [JUPITER-IQ-v0.29.0-CHANGELOG.md](JUPITER-IQ-v0.29.0-CHANGELOG.md).

## **Simpler More and Ride details (v0.28.0, 10 December 2026)**

More is now six cards: Fuel log, Let TVS Connect use the scooter, Your data, Settings, Advanced, and Stop and exit. Backup, restore, export and free up space are on Your data; the on/off settings on Settings; the scooter picker, Bluetooth intelligence and Trip A check on Advanced. Ride details is all cards. See [JUPITER-IQ-v0.28.0-CHANGELOG.md](JUPITER-IQ-v0.28.0-CHANGELOG.md).

## **Stats tab (v0.27.0, 10 December 2026)**

The tabs are now Home · Rides · Stats · Navigate · More. Stats has a Week / Month / All time switch, totals, and three headline cards with small charts: time stopped, best economy and warm-up. "Detailed stats" opens the full charts. Rides is just the ride list. All the text is recalculated from the chosen period. See [JUPITER-IQ-v0.27.0-CHANGELOG.md](JUPITER-IQ-v0.27.0-CHANGELOG.md).

## **Engine warm-up (v0.26.0, 10 December 2026)**

History shows each recent ride's engine temperature for its first 15 minutes against 80 °C. Ride details show the whole curve. From cold the engine takes about 6 minutes to reach 80 °C, and the four short morning rides of 7–8 December ended before it did. See [JUPITER-IQ-v0.26.0-CHANGELOG.md](JUPITER-IQ-v0.26.0-CHANGELOG.md).

## **Riding charts (v0.25.0, 10 December 2026)**

History shows where riding time goes (stopped, under 20, 20–39, 40+ km/h) and fuel economy by speed, both from the scooter's own frames; each ride's details have their own time ring. Across the rides so far, 23% of riding time was stopped, and economy peaks at 57 km/l at 40–49 km/h. See [JUPITER-IQ-v0.25.0-CHANGELOG.md](JUPITER-IQ-v0.25.0-CHANGELOG.md).

## **Slimmer storage (v0.24.0, 10 December 2026)**

About three quarters of the app's 170 MB was the raw Bluetooth research log, which duplicates the decoded frames, plus a 51 MB leftover from a restore; rides themselves were about 2 MB. The raw log is now off by default (switch in Bluetooth intelligence), and More → "Free up space" removes both after confirming. On the phone that took 169 MB down to about 30 MB. v0.24.1 makes monitoring resume reliably afterwards. v0.24.2 makes every screen change a cut, including switching rides from the day bars. See [JUPITER-IQ-v0.24.0-CHANGELOG.md](JUPITER-IQ-v0.24.0-CHANGELOG.md).

## **Engine data from the scooter's own frames (v0.23.0, 10 December 2026)**

An audit against TVS Connect's Jupiter parsers found live fields we never decoded: engine RPM and throttle (`5A 10`), engine and intake temperature and battery voltage (`5A 18`), instant economy and idle start-stop count (`5A 19`), service reminder and engine fault code (`5A 11`). Riding shows RPM, throttle, km/l and engine health, ride details have an RPM and throttle chart for every past ride, and Home warns on fault or service codes. The odometer (3 bytes) and range (2 bytes) are now read whole; the odometer would otherwise have rolled over at 6,553.5 km. See [JUPITER-IQ-v0.23.0-CHANGELOG.md](JUPITER-IQ-v0.23.0-CHANGELOG.md).

## **Sliding tabs, cuts between screens (v0.22.1, 10 December 2026)**

Screens change with a cut, and the tab bar's highlight slides from the tab left to the tab picked, in that direction, on the main tabs and on Home's Today / Week / Month. See [JUPITER-IQ-v0.22.1-CHANGELOG.md](JUPITER-IQ-v0.22.1-CHANGELOG.md).

## **OpenStreetMap under the routes (v0.22.0, 10 December 2026)**

Ride saved and ride details draw routes over darkened OpenStreetMap tiles, fetched by the app's own small tile loader (no library), cached 30 days, credited, and only for the area in view. This is the app's first internet use; More → "Maps under routes" turns it off. See [JUPITER-IQ-v0.22.0-CHANGELOG.md](JUPITER-IQ-v0.22.0-CHANGELOG.md).

## **Trips first on Home (v0.21.0, 10 December 2026)**

Home now leads with a trip card (Today / Week / Month: km ridden, trips, riding time, fuel cost). The streak is a slim strip, and the last-7-days chart and Ride saved's bars respond to taps. See [JUPITER-IQ-v0.21.0-CHANGELOG.md](JUPITER-IQ-v0.21.0-CHANGELOG.md).

## **Share the scooter with TVS Connect (v0.20.0, 10 December 2026)**

More → Riding → "Let TVS Connect use the scooter" (30 min, 1 h or 2 h) releases the scooter's Bluetooth link so TVS Connect can connect, keeps GPS on so rides still record, and takes the scooter back when the time is up or on request. It replaces force-stopping the app, which lost rides. See [JUPITER-IQ-v0.20.0-CHANGELOG.md](JUPITER-IQ-v0.20.0-CHANGELOG.md).

## **TVS arrows, a centred speed, and why rides went missing (v0.19.5, 10 December 2026)**

A TVS Connect ride on 10 Dec (snoop log) used more arrows than Jupiter IQ: sharp left 1, slight left 2, roundabout 67. Jupiter IQ now sends those, plus slight right 5 from TVS Connect's table. The scooter sends both apps the same frames, and the heartbeats match. TVS Connect also sends social counts (`5B 9C`), the rider's name and a date sync, which are not built. Missing rides on 7–8 Dec came from monitoring being off and from Force stops in Settings, not crashes. The riding speed stays centred when it drops to one digit. See [JUPITER-IQ-v0.19.5-CHANGELOG.md](JUPITER-IQ-v0.19.5-CHANGELOG.md).

## **The Mix redesign (v0.19.0, 7 December 2026)**

The dashboard is redesigned in the "Mix" look chosen on the design canvas: dark ground, rounded cards, heavy figures, and one job per accent (teal live, coral streaks, lime milestones and money, amber problems). Home celebrates the rider's own riding: streak, last 7 days, next odometer milestone, cost per km, last ride. Riding shows the next turn, a speed arc and six tiles. A new Ride saved screen opens when a ride ends. See [JUPITER-IQ-v0.19.0-CHANGELOG.md](JUPITER-IQ-v0.19.0-CHANGELOG.md). v0.19.1 carries the look to every screen: an app-wide theme, one tab bar on Home, History, Navigate and More, and History as day-grouped ride cards ([JUPITER-IQ-v0.19.1-CHANGELOG.md](JUPITER-IQ-v0.19.1-CHANGELOG.md)).

## **Monitoring always on (v0.18.0, 7 December 2026)**

Opening the app turns monitoring on. Its switch moved from the dashboard to More → Riding, and the notification lost its Stop action, after a mid-trip mis-tap on "Turn off monitoring" stopped both the ride and the turn arrows. See [JUPITER-IQ-v0.18.0-CHANGELOG.md](JUPITER-IQ-v0.18.0-CHANGELOG.md).

## **Switched-off rides without GPS (v0.17.3, 7 December 2026)**

The first rides on v0.17.2 confirmed the quick connect (telemetry 1.3–1.4 s after the scooter was found, no drops) and Phone status on the cluster. A ride whose phone lost GPS just after the scooter was switched off was saved as "interrupted": the switched-off ending needed fresh GPS to prove standstill. Now the scooter reading 0 km/h as its link drops counts as standing when GPS is stale. Ride times rewind to the last riding speed, so slow rolling after the end no longer makes moving time longer than the ride. See [JUPITER-IQ-v0.17.3-CHANGELOG.md](JUPITER-IQ-v0.17.3-CHANGELOG.md).

## **Ride times from the speedometer (v0.17.2, 6 December 2026)**

A ride with no GPS fix at all (6 Dec evening, ridden on the speedometer) was saved as 0 minutes long with no moving time, because ride times only advanced on GPS fixes. Moving and stationary time now come from fixes and speedometer readings alike (`RideDurations`), the saved ride stays current without GPS, and a signal-loss end uses the last fix or speedometer frame. GPS coverage still counts GPS alone. See [JUPITER-IQ-v0.17.2-CHANGELOG.md](JUPITER-IQ-v0.17.2-CHANGELOG.md).

## **Quick connect and the call capture (v0.17.1, 6 December 2026)**

The evening ride's snoop log showed the scooter ends any link with no write for about 10.9 s, and streams only after the first write. Jupiter IQ's 10 s wait before the first heartbeat lost that race for 4.5 minutes of reconnects. The first heartbeat now goes out 300 ms after subscribing. The same capture holds TVS Connect's incoming-call frames (`5B 43` caller name every 500 ms while ringing, no end frame), now decoded in the protocol spec. See [JUPITER-IQ-v0.17.1-CHANGELOG.md](JUPITER-IQ-v0.17.1-CHANGELOG.md).

## **Phone status on the cluster (v0.17.0, 6 December 2026)**

More → Bluetooth intelligence → Phone status on the scooter (opt-in) fills the `5B 4A` heartbeat's phone fields as TVS Connect does: signal bars and battery level (byte 2), unread missed calls (byte 10, needs `READ_CALL_LOG`) and mobile network type (byte 11: 3 = 2G/3G, 4 = LTE, 5 = 5G; needs `READ_PHONE_STATE`), read every 15 s. TVS Connect's other Jupiter frames (incoming caller name `5B 43`, custom text lines `5B 4C`/`5B 63`, social counts `5B 9C`) are listed in the protocol spec; the caller frame needs a capture before it is built. See [JUPITER-IQ-v0.17.0-CHANGELOG.md](JUPITER-IQ-v0.17.0-CHANGELOG.md).

## **Turn arrows on the cluster (v0.16.0, 6 December 2026)**

Navigate → Turn arrows on the scooter (opt-in, off by default) reads Google Maps' navigation notification with a `NotificationListenerService` and sends its next turn to the cluster as `5A 4E` + `5B 4F` once a second, then `5B 63 "REACHED"` and a clearing pair on arrival. It needs notification access, monitoring and the status heartbeat; the frames share the heartbeat's write chain. Arrows: left 0, right 3, arrive 8 (confirmed by the capture ride), U-turn 73 and everything else 7 (not yet checked). Not yet seen on the cluster. See [JUPITER-IQ-v0.16.0-CHANGELOG.md](JUPITER-IQ-v0.16.0-CHANGELOG.md).

## **Phase D started: Navigate (v0.15.0, 5 December 2026)**

Dashboard → Navigate opens Google Maps turn-by-turn in two-wheeler mode and keeps five recent destinations. From the decompiled TVS Connect app, the Jupiter cluster's navigation messages are two 20-byte frames, `5A 4E` (distance to turn, minutes and distance left, arrow ID, flag) and `5B 4F` (17 characters of text). The arrow numbering depends on variant, cluster software and map provider, so nothing is sent to the cluster until a capture ride with TVS Connect navigating shows the real bytes. `tools/btsnoop_nav.py` decodes that capture. See [JUPITER-IQ-NAVIGATION-RESEARCH.md](JUPITER-IQ-NAVIGATION-RESEARCH.md) and [JUPITER-IQ-v0.15.0-CHANGELOG.md](JUPITER-IQ-v0.15.0-CHANGELOG.md).

**6 December 2026, capture ride:** TVS Connect (Mappls navigation) sends `5A 4E` then `5B 4F` once a second as write-without-response on handle `0x0022`, alongside the 2-second heartbeat. The arrows came out as left 0, right 3, arrive 8, matching TVS Connect's `getMMIv2PictogramIdsForCluster` table. Arrival sends `5B 63 "REACHED"`, then an empty text frame and an all-zero `5A 4E` clear the display. The flag byte stayed `01`. The ride was in `btsnoop_hci.log.last` (Samsung starts a new log when Bluetooth restarts); `tools/btsnoop_nav.py` now reads both files.

## **Earlier update — first measured mileage, and rides from the speedometer (v0.14.1, 5 December 2026)**

Two full-tank fill-ups now give the first measured mileage: **31.7 km/l over 99.0 km, ₹3.22 per km** (28 Nov, 3.32 L, odometer 1230.4 km from a dashboard photo at 17:47; 5 Dec, 3.12 L for ₹318.61 at ₹102.12/L, odometer 1329.4 km from the scooter's data while stopped at the pump 12:21–12:25). The scooter's trip computer claims 38 km/l. Since the fill-up the scooter has reported range 0 km, apparently resetting its estimate after refuelling, which is a lead for fuel-level research.

The same day showed that ride detection waited for GPS fixes: with the phone in power saving, GPS was stale for most of two trips and they went largely unrecorded although the speedometer was live. v0.14.1 feeds the speedometer to ride detection once a second and no longer ends a ride for lack of GPS while the speedometer is live. A replay of that day's speedometer finds both trips. Needs a ride to confirm on the road. See [JUPITER-IQ-v0.14.1-CHANGELOG.md](JUPITER-IQ-v0.14.1-CHANGELOG.md).

## **Earlier update — scooter picker (v0.14.0, installed 3 December 2026)**

Monitoring no longer has to look for the built-in address `9A:3E:C9:64:E0:58`. More → Choose scooter scans for 15 seconds with monitoring off, lists likely scooters first (TVS service advertised, or a TVS/Jupiter/Ntorq/SmartXonnect name), and saves the tapped device as the scooter; Switch back returns to the previous one. All scooters share one history, and the decoding has only been checked on the original scooter. The phone's Bluetooth log shows the original scooter advertises as `TVSNT0GES5291` (once `TVSHD0GES5291`) and is not paired: the app connects without pairing. Scanning and listing were checked on the phone; seeing the scooter in the list was not, because it was out of range. See [JUPITER-IQ-v0.14.0-CHANGELOG.md](JUPITER-IQ-v0.14.0-CHANGELOG.md).

## **Earlier update — ride-focused dashboard (v0.13.0, installed 3 December 2026)**

The dashboard now shows status in plain words ("Waiting for movement", "Looking for the scooter • GPS good"), warnings only when something needs fixing (Bluetooth off, battery restrictions, status heartbeat off, no backup in two weeks), a ride card with speed and the scooter's last-seen odometer, range and economy, and today and this week's totals with the last ride. Settings, backup and restore, export and the research tools moved to a new More screen. The version is now read from `build.gradle` at runtime everywhere. Phase C is complete apart from navigation. Checked on the phone with monitoring off and briefly on; the dashboard during a ride has not been seen yet. See [JUPITER-IQ-v0.13.0-CHANGELOG.md](JUPITER-IQ-v0.13.0-CHANGELOG.md).

## **Earlier update — fuel analytics (v0.12.0, installed 3 December 2026)**

The fuel screen now works out mileage from full tank to full tank: the distance between two full-tank fill-ups over the litres put in after the first, up to and including the second, with partial top-ups in between counted. It also shows cost per km, average price per litre, km since the last reading, and the scooter's own economy and range for comparison. The odometer fills itself in from the latest scooter reading and is labelled "from scooter" or "entered". A "Filled to a full tank" box (off by default) and tap-to-edit were added. With fewer facts the screen shows a labelled rough figure or says what is needed. Schema 8 adds `fuel_records.full_tank` and `odometer_source`. The one fill-up so far (28 Nov, 3.32 L, ₹339.04) predates scooter odometer data, so its reading was left blank rather than inferred. Installed and checked on the phone: schema 8 upgrade, the existing fill-up, guidance and odometer pre-fill. Measured mileage awaits two full-tank fill-ups. See [JUPITER-IQ-v0.12.0-CHANGELOG.md](JUPITER-IQ-v0.12.0-CHANGELOG.md).

## **Earlier update — backup, restore and a permanent signing key (v0.11.0–0.11.1, 3 December 2026)**

v0.10.0 was installed on 3 December and checked on the phone against ride 17 (3.6 km by odometer, 3.62 km GPS). v0.11.0 starts Phase E. The dashboard can now back up the whole database to a file and restore from one, with checks, an upgrade of older backups, a single transaction and a safety copy. Tested on the phone: the backup matched the live data in all 14 tables, and restoring it left every row identical. The app's existing signing key was kept rather than replaced, so no uninstall was needed. It is copied to `~/.config/jupiter-iq/signing.keystore` and used for every build, the build fails without it, and `scripts/install.sh` checks the certificate (SHA-256 `c30a8b1b…503834a`). The keystore must be backed up off the laptop. v0.11.1 adds the app's settings to backups (status heartbeat, overspeed limit, GPS mode, speed source, scooter address, open Trip A check, but never monitoring), so restoring on a new phone needs no setup beyond permissions and battery exemption; see [JUPITER-IQ-v0.11.1-CHANGELOG.md](JUPITER-IQ-v0.11.1-CHANGELOG.md). Standby auto-start remains untested: ride 17, like rides 14–16, began with monitoring turned on by hand while the scooter was already running. See [JUPITER-IQ-v0.11.0-CHANGELOG.md](JUPITER-IQ-v0.11.0-CHANGELOG.md).

## **Earlier update — ride history and route maps (v0.10.0, installed 3 December 2026)**

v0.9.3 was road-tested on rides 15 and 16: both started on the speedometer, and walking after switch-off was excluded. v0.10.0 starts Phase C. Ride history shows totals for today, this week, this month and all time, and a route thumbnail for each ride. A new ride screen has an offline route map coloured by speed, ride numbers, and a speedometer-vs-GPS speed chart. The map uses no tiles and leaves recording gaps blank. See [JUPITER-IQ-v0.10.0-CHANGELOG.md](JUPITER-IQ-v0.10.0-CHANGELOG.md). Every Bluetooth drop since 30 November follows an 8-second burst of about 190 frames/s at 0 km/h; whether this marks switching off is unresolved. Ride data can be read on the laptop with `tools/ride_data_server.py` (MCP server and localhost API, from adb or an app export).

## **Earlier update — auto-reconnect proven, scooter auto-start installed (v0.9.1, 1 December 2026)**

Rides 13 (25.6 km) and 14 (22.3 km) on 1 December had scooter odometer coverage for the whole trip and matched GPS within 0.1 km. A mid-ride Bluetooth drop reconnected in 3 s with the screen off (v0.8.1). v0.9.1 counts a ride as fully covered when no more than 0.2 km of GPS track falls outside the scooter readings. It also installs v0.9.0's scooter auto-start, so monitoring can stay on all day. See [JUPITER-IQ-v0.9.1-CHANGELOG.md](JUPITER-IQ-v0.9.1-CHANGELOG.md). v0.9.2 stops walking after switching the scooter off from extending or restarting a ride. See [JUPITER-IQ-v0.9.2-CHANGELOG.md](JUPITER-IQ-v0.9.2-CHANGELOG.md). v0.9.3 detects and measures rides with the scooter's speedometer by default, with a dashboard toggle for GPS. See [JUPITER-IQ-v0.9.3-CHANGELOG.md](JUPITER-IQ-v0.9.3-CHANGELOG.md).

## **Earlier update — native telemetry working (v0.8.0, 1 December 2026)**

The status heartbeat unlocked native telemetry on the first ride with Bluetooth on (30 Nov 2026, 18:18). Three sessions returned 7,604 `5A 10`, 4,596 `5A 18` and 151 `5A 19` frames for 1,437 `5B 4A` packets. No frame arrived before the first `5B 4A`.

- **Odometer** `5A 10` bytes 4–5 ÷ 10: verified against four dashboard photographs (1235.0, 1238.3, 1240.0, 1241.1 km). Lifetime vs Trip A is unresolved because Trip A has never been reset.
- **Speed** `5A 10` byte 2 (km/h): r = 0.96 with GPS.
- **Average economy** `5A 19` byte 8 and **range** byte 12: match the dashboard.

v0.8.0 shows these on the dashboard and records each ride's scooter distance (last minus first odometer reading) beside GPS distance. Rides 10 and 11 backfilled to 3.3 km and 1.7 km, against 3.28 and 1.73 km by GPS. Ride 12 is `partial` because Bluetooth dropped after 55 s (status 8) and never reconnected; this is the main open Bluetooth issue.

Other changes since 28 Nov: v0.7.2 import file names, v0.7.3 GPS reported at standstill plus a Bluetooth-off warning, v0.7.4 rides resuming within 5 minutes are joined. The repository is on GitHub at `https://github.com/ashishsing112/jupiter-iq`. See `docs/JUPITER-IQ-BLE-PROTOCOL-SPEC.md` and the changelogs in `docs/`.

## **Earlier update — v0.7.1 status heartbeat**

On 28 November 2026 the `5B 4A` layout was read directly from the existing decompiled TVS Connect source (`~/jupiter-iq/analysis/deep-v1/jadx-sources/com.tvs.bluetooth.core.utils.BlePacketsProvider.java`, `sendJupiterMobileData()`). The v0.5 packet is byte-identical to TVS Connect's default when it has no phone data. Byte 3 is the overspeed alert limit, which defaults to 120 unless the alert is set in TVS Connect. All Jupiter variants (U279, U566, U745) use the padded 20-byte form.

v0.7.1 adds an opt-in, off-by-default heartbeat that sends this packet at v0.5's cadence and stores every write as a TX raw packet. Verified locally: 17/17 tests, build and lint with 0 errors. Not yet verified on the phone or scooter. See `JUPITER-IQ-v0.7.1-CHANGELOG.md`.

## **Earlier candidate update — v0.7.0 telemetry foundation**

On 28 November 2026, source inspection and implementation produced a new locally verified candidate with SQLite schema 5. It preserves the v0.6.5 ride and GPS logic while adding decoder-independent BLE connection sessions, structured GATT inventory, connection events, raw BLOB packet storage, frame statistics, a versioned decoder registry, an integrated Bluetooth Intelligence screen and offline import of the exact v0.5 CSV format.

Every application-visible BLE callback is handed to raw storage before compatibility decoding. Duplicate and unknown packets are retained. Android visibility is limited to callbacks available to Jupiter IQ; this is not a controller-level radio sniffer.

The legacy `5B 4A` phone-status write is not enabled. Historical outgoing records are importable for offline analysis only. The only live remote write remains standard CCCD notification/indication configuration.

The `5A 10` bytes 4–5 big-endian / 10 native odometer candidate is implemented only as provisional evidence. It must not replace GPS or manual ground truth until repeated start/end dashboard comparisons verify whether it is lifetime odometer or Trip A.

Local verification: APK build passed, Android lint had zero errors and 13/13 JVM tests passed. Phone installation, real schema migration, import of the two phone CSVs and live road capture remain pending because the phone was not connected at build completion.

## **1. Project overview**

Jupiter IQ is an independent, intelligent Android companion application for the TVS Jupiter 125 SmartXonnect scooter.

The objective is to build a genuinely useful alternative to the official TVS Connect application, providing better ride analytics, vehicle intelligence, fuel management and navigation.

The application should eventually operate automatically during normal scooter usage, with minimal user interaction.

The project is **not intended to remain a Bluetooth diagnostic application or packet-capture utility**. Reverse engineering and diagnostics are supporting activities for developing the actual product.

### **Motivation**

The official TVS Connect application does not provide sufficient everyday utility for the user.

Specific concerns include:

- Limited useful ride analytics.
- An experience perceived as more beneficial for manufacturer data collection than for the scooter owner.
- Limited instrument-cluster navigation.
- Unsatisfactory Mappls navigation accuracy and ETA.
- Lack of comprehensive fuel and running-cost intelligence.

Jupiter IQ should prioritise the scooter owner's experience, independence and privacy.

## **2. Complete product vision**

[Suzuki Connect RE: Case Study | Arjun.](https://images.openai.com/static-rsc-4/MuI7nlP5IcX8D2skz8x4LJv0TUdn5i40wRkg1zVvVguVRxKdfTmCVGZnx3hAxqv0r7NXTMgDFLzqeDyWueNCb4aBfN71J334gdqp-ZIjyaGcGR8IhL5I1Lu9M9U5Oz0zuX69OpZCuSj7KwfeisXlndJHjNmbISx7KC8g91_APwM?purpose=inline)

**Intelligent vehicle dashboard**

Live speed, RPM, odometer, fuel level, estimated range, mileage, connection status and supported vehicle diagnostics.

[Best Navigation Apps for Chigee: Calimoto vs. Google Maps vs. Waze](https://images.openai.com/static-rsc-4/wD2BeHkToctDG30OyedG7Xr1pohEp_EYq-pl1MS5IZHdKhwBR75EO7ytNsdVb18QS-P9ghObpXln6_IW87nOt8PHs8IwUECaxCNiBl1FXd7KaYkhxZgPJRI1rtnuf8fZcIc6GWTV_N6VmoNfeX32cNTvUU4PM1wT4KkS7xEyPQg?purpose=inline)

**Automatic ride intelligence**

Automatic ride detection, GPS routes, distance, maximum speed, moving duration, stationary duration and historical analytics.

[carFlo — Your Car. Every Mile. Perfectly Tracked.](https://images.openai.com/static-rsc-4/0hfwuOuZHbIzWBNkpp51NTNNfbKlPVvAULEYqREa8ZY4Jbj5fvWK6fQcr3V11LWidSX_SkAaxHXAi9BCpHQ2_WnmlKqALBDDX08qeXqdex08DcJOZyltTDNlXNU3rsCyylHfKAd8s6vpOBhhOSmY1g9HAUS70aWzR_fnvl5xWzA?purpose=inline)

**Fuel intelligence**

Refuelling records, real-world mileage, fuel expenditure, cost per kilometre, estimated remaining range and petrol pump price comparison.

[Poucas pessoas conhecem essa configuração do Google Maps, mas é essencial acompanhar radares ou incidentes de trânsito](https://images.openai.com/static-rsc-4/InaRMIwXBCyckNSBhrnsNlw8AS2m8uaNddJvi3MBUA8XCbBD2mNhlRYOV1PRSz7bhi0S5KeobiMSL91W9dzK9WHpRbMl2P-U7LNoEYyJoIOAsijk296xHv7WRXE8jeKJYIu49Ly85_Exixja1tDeAbkpLfIcpO6B6O-zfm9Mn6k?purpose=inline)

**Smart navigation**

Google Maps navigation, traffic-aware routing, accurate ETA and eventual instrument-cluster navigation integration where technically supported.

[Petrol, diesel prices unchanged in India. Will they rise soon? - India Today](https://images.openai.com/static-rsc-4/YDyyAlBMSPnUkazXeNhQ7nBYYZ4w3tX4wBBjLdn0Czfv2ugT4hg95DkVlUyBgs-LMmtWg3iLNDvfyEtMgkzuKNDshzEeEjEcV3poyS2TYgafNGGLCcm8gVzexYBT9Vozk9Fqc49KityoSKnNPUe_oRj-3I2JXPHoufOhVOhiypw?purpose=inline)

**Intelligent data entry**

Optional extraction of dashboard and refuelling information from photographs, reducing manual entry.

The visual references above illustrate the intended feature categories, not the current Jupiter IQ interface.

### **Functional objectives**

| Feature                | Intended final capability                    |
| ---------------------- | -------------------------------------------- |
| Ride initiation        | Automatic                                    |
| Ride completion        | Automatic                                    |
| Route recording        | GPS                                          |
| Distance measurement   | GPS and validated native telemetry           |
| Live speed             | GPS and native scooter speed                 |
| Odometer               | Native scooter reading                       |
| Fuel level             | Native scooter reading, if available         |
| Mileage                | Native and calculated                        |
| Refuelling             | Manual and optional photo-assisted entry     |
| Running costs          | Automatic calculation                        |
| Ride history           | Persistent local storage                     |
| Ride analytics         | Daily, weekly and monthly                    |
| Navigation             | Google Maps integration                      |
| Cluster navigation     | Subject to protocol and hardware feasibility |
| Background monitoring  | Reliable screen-off operation                |
| Diagnostics            | Integrated into the MVP                      |
| Data export            | JSON and potential additional formats        |
| Account requirement    | None for core functionality                  |
| TVS Connect dependency | None for normal operation                    |

## **3. User preferences and development principles**

These requirements must be preserved across development sessions.

- Build the actual usable application rather than repeatedly creating diagnostic-only applications.
- Minimise dedicated scooter visits and repetitive physical experiments.
- Collect diagnostic information during normal daily rides.
- Use existing captures, APKs and source archives before repeating reverse engineering.
- Prefer consolidated releases containing meaningful improvements.
- Prefer direct laptop-based implementation and automation over lengthy manual command sequences.
- Preserve all historical ride data across application upgrades.
- Keep Developer Options and USB debugging disabled when not needed.
- Avoid unnecessary manual input during normal scooter usage.
- Maintain local-first operation without mandatory accounts or unnecessary external data collection.
- Clearly distinguish measured, manually entered, estimated and unverified data.
- Never fabricate missing route segments or vehicle telemetry.
- Avoid undocumented scooter-control commands and setting-changing operations.
- Continue GPS-based product development independently of unresolved BLE issues.
- Ultimately produce a stable, signed, installable application suitable for daily use.

The user has previously expressed frustration with repeated diagnostic visits and incremental experiments that do not visibly advance the product.

Development agents should take this into account when proposing additional testing.

## **4. Hardware and development environment**

### **Scooter**

| Parameter                       | Value                             |
| ------------------------------- | --------------------------------- |
| Manufacturer                    | TVS Motor Company                 |
| Model                           | TVS Jupiter 125 SmartXonnect      |
| Model year                      | Reported 2026                     |
| Instrument cluster              | Bluetooth-enabled digital cluster |
| Official application            | TVS Connect                       |
| Official Android package        | `com.tvsm.connect`                |
| Previously observed BLE name    | `TVSHD0GES5291`                   |
| Previously observed BLE address | `9A:3E:C9:64:E0:58`               |

The exact cluster hardware variant and display capabilities should be verified before implementing cluster navigation.

### **Smartphone**

| Parameter        | Value                                         |
| ---------------- | --------------------------------------------- |
| Manufacturer     | Samsung                                       |
| Device           | Galaxy S25 Ultra                              |
| Model            | `SM-S938B`                                    |
| Android version  | Reported Android 17                           |
| Android SDK      | 37                                            |
| Connectivity     | USB, Bluetooth LE, GPS                        |
| Power management | Samsung battery optimisation and Power saving |

Samsung Power saving has been observed during a major GPS recording interruption.

Normal application operation must not require USB debugging or Developer Options.

### **Laptop**

| Parameter           | Value                |
| ------------------- | -------------------- |
| Device              | HP ProBook 445       |
| Operating system    | Ubuntu Linux         |
| RAM                 | Approximately 14 GiB |
| Java                | OpenJDK 17           |
| Gradle              | Previously 8.9       |
| Android compile SDK | Previously 35        |
| Android build tools | Previously 35.0.0    |
| ADB platform tools  | Previously 37.0.3    |
| BlueZ               | Previously 5.72      |
| JADX                | 1.5.2                |
| tshark              | Previously 4.2.2     |
| Python BLE library  | Bleak 3.1.0          |

Historical development environment values should be checked against the latest source and installed tools before building.

### **Android SDK location**

```
/home/cdot/Android/Sdk
```

### **Current working source**

Git repository, also on GitHub at `https://github.com/ashishsing112/jupiter-iq`:

```
/home/cdot/Documents/Codex/2026-11-27/
referenced-chatgpt-conversation-this-is-an/
```

The above line breaks are for readability; this is one continuous filesystem path.

Since 28 November 2026 the Gradle project is at the repository root (`app/`, `settings.gradle`, `gradlew`). Docs are in `docs/`, the install script is `scripts/install.sh`, and the v0.5 experiment source is in `legacy/v0.5/`. The former `work/jupiter-iq-v06` folder now holds only ignored leftovers. Release APKs, source archives, phone databases and photos remain in the git-ignored `outputs/` folder, so `outputs/` paths in the historical sections below still refer to files on the laptop.

### **Earlier development workspace**

```
~/jupiter-iq/
```

Previously used directories:

```
~/jupiter-iq/android/
~/jupiter-iq/apks/
~/jupiter-iq/releases/
~/jupiter-iq/tools/jadx/
~/jupiter-iq/analysis/
~/jupiter-iq/analysis/ble-v3/
~/jupiter-iq/runtime/official/
~/jupiter-iq/linux-ble/
~/jupiter-iq/reverse-engineering/
```

## **5. Development history**

| Version      | Purpose and outcome                                                                                |
| ------------ | -------------------------------------------------------------------------------------------------- |
| v0.1         | Initial native Android BLE discovery, connection, service inspection and notification subscription |
| v0.2         | Compared modern and legacy CCCD writes, with and without MTU negotiation                           |
| v0.3         | Tested local notification registration without remote CCCD configuration                           |
| v0.4         | Automated multiple BLE subscription strategies in one physical session                             |
| v0.5         | Active status-packet experiments reportedly produced native telemetry                              |
| v0.6         | Transitioned from diagnostic application to GPS-based MVP                                          |
| v0.6.1       | Added integrated diagnostics, health monitoring and ride-validation export                         |
| v0.6.2–0.6.3 | Intermediate changes; exact changelogs need recovery                                               |
| v0.6.4       | Hybrid GPS and BLE ride termination                                                                |
| v0.6.5       | GPS watchdog, improved lifecycle, statistics and database migration                                |
| v0.6.5.1     | Additional stale-location filtering and reliability improvements                                   |

**Current installed version is v0.6.5.1.**

Older versions should be retained as historical research assets, particularly v0.5 because of its reported telemetry reception.

## **6. Official TVS Connect reverse engineering**

### **APK assets**

The official application was extracted from the user's phone.

Previously available files:

| APK                          | Size              |
| ---------------------------- | ----------------- |
| `base.apk`                   | 179,594,350 bytes |
| `split_config.arm64_v8a.apk` | 112,071,873 bytes |
| `split_config.xxhdpi.apk`    | 30,028,083 bytes  |

Historical base APK SHA-256:

```
9f436755473352c6523737afd9295ba1a340b11ef44565984f9e7cad1d3d8e88
```

Historical ARM64 split SHA-256:

```
bc8df99c1d0392a5b25542ef42c23f3900592f07ef6bed43fc6045a048bc1726
```

Historical XXHDPI split SHA-256:

```
f451b459bdef2adeed57b3289aa0ee6f9c19baf4326d18d7b8c42edf426980d9
```

### **APK location**

```
~/jupiter-iq/apks/
```

Do not request the APK again unless these files are missing or the official application version has changed.

### **Termux and PRoot investigation**

The following environment was previously explored on the Android phone:

- Termux.
- Ubuntu through PRoot-Distro.
- REA reverse-engineering agent v6.10.1.
- JADX headless MCP v0.7.1.
- Node.js.
- APK extraction and targeted class analysis.

Historical JADX MCP location:

```
/opt/rea/jadx/jadx-headless-mcp-0.7.1-all.jar
```

Historical APK location inside PRoot:

```
/root/jupiter-iq/apks/tvs-connect.apk
```

REA encountered unsupported Android ARM64 host limitations. Full desktop reverse-engineering capabilities were therefore moved to the laptop.

### **Laptop reverse-engineering work**

The laptop provided:

- Native Java execution.
- JADX CLI.
- Targeted DEX class extraction.
- Direct Linux Bluetooth communication.
- Raw HCI capture through `btmon`.
- Python BLE experimentation.
- Potential Smali and native library analysis.

Full APK decompilation encountered memory constraints. Targeted class decompilation was subsequently used.

The APK contained 16 DEX files. Historical targeted analysis identified approximately 206 relevant class definitions, although not every class decompiled successfully.

The exact generated sources and logs should be inspected before relying on decompilation results.

### **Additional tools proposed**

| Tool       | Intended use                                              |
| ---------- | --------------------------------------------------------- |
| Apktool    | Smali extraction                                          |
| Androguard | DEX analysis and call graph tracing                       |
| NetworkX   | Call graph processing                                     |
| Graphviz   | Protocol flow visualisation                               |
| Frida      | Runtime instrumentation where feasible                    |
| Ghidra     | Native ARM64 library analysis if protocol logic is native |
| JADX GUI   | Interactive code navigation                               |

Installation or successful use of all these additional tools has not been independently established.

Do not reinstall already available tools unnecessarily.

## **7. BLE protocol knowledge base**

The following information comes from earlier development sessions. Some findings were observed during actual application testing; others were reported from static analysis or packet captures and require revalidation.

### **BLE identifiers**

| Component               | Identifier                             |
| ----------------------- | -------------------------------------- |
| Custom service          | `5456534D-5647-5341-5342-454E544F5251` |
| Incoming characteristic | `00005354-0000-1000-8000-00805f9b34fb` |
| Outgoing characteristic | `00005352-0000-1000-8000-00805f9b34fb` |
| CCCD                    | `00002902-0000-1000-8000-00805f9b34fb` |

### **Previously reported GATT handles**

| Component               | Handle   |
| ----------------------- | -------- |
| Service                 | `0x001C` |
| Incoming characteristic | `0x001E` |
| CCCD                    | `0x001F` |
| Outgoing characteristic | `0x0022` |

Attribute handles are historical observations and should not be hardcoded as universal identifiers.

### **Characteristic properties**

Incoming characteristic reportedly exposes:

```
PROPERTY_WRITE
PROPERTY_NOTIFY
```

Combined decimal property value:

```
24
```

Outgoing characteristic reportedly exposes:

```
PROPERTY_WRITE_NO_RESPONSE
```

Decimal property value:

```
4
```

The official APK reportedly contains a configuration using write type 2, while runtime characteristic properties indicate write without response. This discrepancy requires examination of the actual transmission code.

### **MTU**

Previously reported official configuration:

| Variant        | MTU        |
| -------------- | ---------- |
| `JUPITER_U566` | 515        |
| Other variants | 141 or 512 |

MTU 515 was successfully negotiated in earlier experiments.

The current v0.6.5 implementation removed unnecessary MTU negotiation before CCCD configuration to simplify operation sequencing.

### **Main BLE failure**

```
CCCD callback status = 4
```

The application can discover and connect to the scooter, but the remote notification subscription has repeatedly failed.

Local notification registration alone has not produced telemetry in the current MVP.

Earlier Linux captures reportedly showed an ATT Error Response with error code `0x04`, corresponding to Invalid PDU, following a standard CCCD write. This must be rechecked against the original HCI capture rather than assumed solely from the Android callback.

## **8. BLE packet identifiers and candidate mappings**

| Frame   | Candidate purpose                      | Verification                 |
| ------- | -------------------------------------- | ---------------------------- |
| `5A 10` | Speedometer, odometer and vehicle data | Historical candidate         |
| `5A 11` | Diagnostics                            | Historical candidate         |
| `5A 16` | Unknown response                       | Unverified                   |
| `5A 18` | Engine and injection-related data      | Historical candidate         |
| `5A 19` | Economy and driving range              | Historical candidate         |
| `5A 37` | Calibration response                   | Static-analysis candidate    |
| `5A 54` | Acknowledgement                        | Static-analysis candidate    |
| `5A 7D` | Scooter identification                 | Historical candidate         |
| `5B 42` | Device identification response         | Historical candidate         |
| `5B 4A` | Outgoing mobile status packet          | Historical active experiment |

Do not treat this table as a confirmed production protocol specification.

### **Previously reported stationary packet**

```
5A 10 64 01 86 9F 46 64 23
64 96 01 02 64 00 00 2E E0
```

This 18-byte packet was reportedly received during a direct Linux Bluetooth experiment before CCCD configuration.

Its format differs from later 20-byte packets. Possible explanations include different frame formats, protocol states or capture interpretation. The original captures must be inspected.

### **Previously reported v0.5 speedometer packet**

```
5A 10 00 00 2E DA 43 00 00 00
00 42 30 00 00 02 31 00 00 FF
```

Candidate odometer decoding:

```
Zero-based bytes 4 and 5
Big-endian unsigned integer
Divide by 10

0x2EDA = 11994
11994 / 10 = 1199.4 km
```

This matched the dashboard Trip A reading reported during the corresponding session.

### **Previously reported economy and range packet**

```
5A 19 00 00 00 02 00 00 25 00
00 00 2A 00 00 00 00 00 00 FF
```

Candidate decoding:

| Field           | Zero-based byte offset | Value   |
| --------------- | ---------------------- | ------- |
| Average economy | 8                      | 37 km/l |
| Estimated range | 12                     | 42 km   |

These values matched the earlier physical dashboard and official application readings.

### **Other candidate fields**

| Field                 | Candidate location | Status     |
| --------------------- | ------------------ | ---------- |
| Speed                 | Byte 2 of `5A 10`  | Unverified |
| RPM                   | Bytes 17–18        | Unverified |
| Fuel level            | Unknown            | Unverified |
| Engine temperature    | Unknown            | Unverified |
| Instantaneous economy | Unknown            | Unverified |
| Diagnostic flags      | Unknown            | Unverified |

The original CSV files and source code are required before implementing a verified decoder.

## **8A. Complete Bluetooth telemetry capability discovery**

Native telemetry discovery is a P0 development priority alongside GPS reliability. The objective is to establish the complete verified information capability of the target TVS Jupiter 125 SmartXonnect, rather than limiting investigation to speed, distance, fuel level and mileage.

The current historical candidates include distance, speed and RPM in `5A 10`; engine/injection information in `5A 18`; average economy and range in `5A 19`; and diagnostic, calibration, identification and acknowledgement frames. These are not a production protocol specification.

The investigation must cover vehicle movement, engine state, fuel, electrical state, warnings, maintenance, identification, cluster features and navigation. The presence of a feature in TVS Connect or another scooter variant does not prove that it is supported by this scooter.

Every decoded field must retain explicit evidence classifications. Supported classifications include `UNKNOWN`, `CANDIDATE`, `STATIC_ANALYSIS_SUPPORTED`, `CAPTURE_SUPPORTED`, `DASHBOARD_CORRELATED`, `VERIFIED`, `VARIANT_DEPENDENT`, `UNSUPPORTED` and `CONFLICTING_EVIDENCE`. Only verified fields may be presented as confirmed vehicle telemetry in the production application.

The highest-value task is to recover exactly why v0.5 reportedly received telemetry after sending `5B 4A` mobile-status packets. The complete outgoing bytes, timing, write type, bonding state, initialization sequence and possible configuration side effects must be established before replay. Historical placeholder values, including a possible overspeed threshold, must not be transmitted blindly.

Once verified, native distance should become the preferred physical ride-distance source, calculated from valid starting and ending readings of the same counter. GPS remains responsible for mapping, geographic location, navigation, independent correlation and fallback distance. Both GPS and native distance must be stored independently; historical GPS distances must never be overwritten silently.

The telemetry architecture should preserve separate layers for raw acquisition, frame identification, decoding, validation, normalized values, persistence, ride correlation, analytics and UI. Normalized values must retain source frame, timestamp, unit, freshness, validity, vehicle identity and verification status.

Before requesting more scooter testing, existing captures and source must become offline regression fixtures covering valid, unknown, truncated, stale, duplicate, out-of-order and rollover cases, plus GPS/native disagreement and BLE reconnection. Successful offline decoding does not prove live reception.

Safety boundaries remain strict: do not modify odometers, counters, firmware, engine behaviour, safety settings, warnings, diagnostics or calibration. Standard CCCD subscription must remain clearly distinguished from proprietary commands. Proprietary initialization is permitted only after semantics and side effects are adequately established.

Required research artifacts:

```text
JUPITER-IQ-BLE-PROTOCOL-SPEC.md
JUPITER-IQ-TELEMETRY-CAPABILITIES.md
JUPITER-IQ-BLE-INITIALIZATION.md
JUPITER-IQ-TELEMETRY-EVIDENCE.md
jupiter-ble-packet-schema.json
jupiter-telemetry-field-mapping.json
```

The complete discovery scope, field checklist, protocol schema requirements, testing policy and research priorities are maintained in [JUPITER-IQ-BLE-CAPABILITY-DISCOVERY.md](JUPITER-IQ-BLE-CAPABILITY-DISCOVERY.md).

## **9. Important v0.5 telemetry experiments**

The earlier v0.5 diagnostic application included a status-packet trial.

Unlike the current passive-only MVP, these experiments reportedly produced substantial incoming telemetry.

| Metric                 | Session 1           | Session 2           |
| ---------------------- | ------------------- | ------------------- |
| Incoming packets       | 398                 | 1,660               |
| Outgoing packets       | 59                  | 35                  |
| Duration               | 59.8 seconds        | 29.58 seconds       |
| Passive packets        | 0                   | 0                   |
| First response latency | Approximately 50 ms | Approximately 66 ms |
| Physical movement      | Stationary          | Short ride          |

The second session was intentionally ended abruptly by the user. Its termination must not automatically be classified as a Bluetooth stability failure.

The user reported riding the scooter briefly during the second session.

### **Reported frame distribution**

| Frame   | Session 1 | Session 2 |
| ------- | --------- | --------- |
| `5A 10` | 193       | 1,579     |
| `5A 18` | 193       | 71        |
| `5A 19` | 8         | 5         |
| `5A 11` | 1         | 2         |
| `5A 16` | 1         | 1         |
| `5A 7D` | 1         | 1         |
| `5B 42` | 1         | 1         |

The second session reportedly contained 70 unique `5A 10` payloads and 61 unique `5A 18` payloads.

### **Significance**

This historical experiment is a major research lead.

The current MVP's zero telemetry count does not establish that native telemetry is impossible. The earlier active experiments suggest that a mobile status or initialization sequence may be required.

However:

- The exact transmitted payload must be recovered.
- The complete initialization sequence must be established.
- Its semantics must be verified against the official APK.
- It must be determined whether any fields change scooter settings.
- Unverified or setting-changing fields must not be replayed blindly.
- The original captures must be reopened to confirm the reported results.

### **Relevant files**

```
jupiter-1795768355059.csv
jupiter-1795772101858.csv
jupiter-v05-source.tar.gz
```

The next BLE investigation should start here rather than repeat the same passive subscription experiments.

## **10. Important decompiled classes**

### **Configuration and protocol**

```
com.tvs.bike.core.bikes.JupiterBLEConnectionConfig

com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter1
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter2
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter3
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter4
com.tvs.bike.core.protocol.jupiter.JupiterFrameIdentifier
com.tvs.bike.core.protocol.jupiter.JupiterCalibrationResponse
```

### **BLE service and data flow**

```
com.tvs.ble.feature.bikewiseblehelpers.JupiterBleService

com.tvs.ble.feature.datareceiver.JupiterClusterDataReceiver

com.tvs.ble.feature.datasender.JupiterMobileToCluster
```

Other relevant classes:

```
BlePacketsProvider
BleEngine
BluetoothPeripheral
BluetoothCentralManager
```

### **Navigation**

```
com.tvs.ble.feature.navigation.BleNavigationSendData

com.tvs.ble.feature.navigation.framework.BleNavigationDataSourceImp

com.tvs.bluetooth.core.navigation.usecase.BleNavigationUseCase

ManeuverPictogramMappingState
```

### **Priority method tracing**

```
JupiterBleService.sendInitialDataPacket()

JupiterMobileToCluster.sendMobileData()

BlePacketsProvider.sendJupiterMobileData()

BleEngine.writeCharacteristicToCentral()
```

Trace the actual implementation through to the byte-array construction and GATT transmission.

Earlier analysis suggested that some getter methods merely return stored fields and that constructors delegate parsing to parent classes. Therefore, inspecting getters alone is insufficient to determine the wire protocol.

### **Historical DEX locations**

| DEX             | Relevant classes                                                                         |
| --------------- | ---------------------------------------------------------------------------------------- |
| `classes7.dex`  | Outer BLE engine, data receiver, central manager                                         |
| `classes11.dex` | Jupiter BLE configuration                                                                |
| `classes12.dex` | Jupiter BLE service, packet provider, mobile-to-cluster logic, peripheral implementation |
| `classes14.dex` | Separate legacy TVS Connect BLE manager                                                  |

These are historical APK-specific locations.

## **11. Previous Bluetooth experiments and failed approaches**

| Experiment                             | Historical outcome                         |
| -------------------------------------- | ------------------------------------------ |
| Standard Android CCCD write            | Status 4                                   |
| Legacy descriptor API                  | Status 4                                   |
| Modern descriptor API                  | Status 4                                   |
| MTU 515 before CCCD                    | Subscription still failed                  |
| CCCD before MTU                        | Subscription still failed in earlier tests |
| Local notification listener only       | No telemetry in Android MVP                |
| Forced official app stop               | Did not resolve passive subscription       |
| Bluetooth restart                      | Did not resolve passive subscription       |
| Four automated subscription strategies | No telemetry reported                      |
| ADB HCI snoop socket                   | Zero-byte captures                         |
| Direct Linux BLE connection            | Connection successful                      |
| Direct Linux CCCD write                | Reportedly rejected                        |
| Active v0.5 status-packet trial        | Telemetry reportedly received              |

### **Android Bluetooth capture limitations**

The phone's Bluetooth logs were not directly accessible through ordinary ADB shell permissions.

Previously attempted locations included:

```
/data/misc/bluetooth/logs/
/data/vendor/bluetooth/
/data/log/bt/
```

Access was denied.

Bluetooth HCI snoop logging and its socket option were enabled during earlier investigation, but forwarded socket captures returned zero bytes.

ADB bug reports contained embedded Bluetooth log summaries. Earlier extraction attempts reportedly did not expose the required complete ATT payload sequence.

### **Direct Linux BLE setup**

Previously installed:

```
BlueZ 5.72
Bleak 3.1.0
tshark 4.2.2
btmon
```

Workspace:

```
~/jupiter-iq/linux-ble/
```

Virtual environment:

```
~/jupiter-iq/linux-ble/.venv/
```

Direct Linux testing allowed raw Bluetooth capture without depending on Android's restricted log directories.

The original `btmon` and HCI captures should be reused.

## **12. Current application implementation**

The latest installed application is:

```
Version name: 0.6.5.1-reliability
Version code: 12
Package: com.jupiteriq.app
UI heading: JUPITER IQ / 0.6.5 RELIABILITY ALPHA
```

The update was reportedly installed in place using:

```
adb install -r
```

Historical application data was preserved.

At the last reported device inspection:

- Monitoring was disabled.
- Ride History was open.
- Database migration had completed.
- The new version had not completed a real-world road-validation ride.

### **Implemented capabilities**

| Component                 | Current implementation              |
| ------------------------- | ----------------------------------- |
| Foreground service        | Implemented                         |
| Persistent notification   | Implemented                         |
| Partial wake lock         | Implemented                         |
| GPS ride detection        | Implemented                         |
| GPS watchdog              | Independent ten-second interval     |
| Location recovery         | Controlled provider re-registration |
| BLE discovery             | Implemented                         |
| BLE connection            | Implemented                         |
| BLE reconnection          | Implemented                         |
| Native telemetry          | Unavailable                         |
| Automatic ride completion | Improved; road validation pending   |
| Interrupted ride recovery | Implemented                         |
| SQLite persistence        | Implemented                         |
| Database migration        | Schema version 4                    |
| Ride history              | Implemented                         |
| Fuel records              | Implemented; no recorded entries    |
| Trip A calibration        | Implemented                         |
| Diagnostic export         | Implemented                         |
| GPS quality metadata      | Implemented                         |
| Navigation                | Pending                             |

These implementation details are reported by the latest development handover. They have not been independently verified through inspection of the v0.6.5.1 source code in this conversation.&#x20;

Pasted text(8).txt



## **13. Current ride lifecycle**

Ride initiation requires two valid movement samples at approximately 1.4 m/s or faster.

```
1.4 m/s = 5.04 km/h
```

This threshold may still permit false ride detection during brisk walking. Additional movement classification may be necessary.

### **Current completion rules**

| Condition                                          | Current behaviour                      |
| -------------------------------------------------- | -------------------------------------- |
| Normal stationary behaviour                        | Complete after approximately 3 minutes |
| BLE disconnected and fresh GPS confirms stationary | Complete after 60 seconds              |
| Usable location unavailable and BLE disconnected   | Interrupt after 120 seconds            |
| Complete usable-location outage                    | Ten-minute fail-safe                   |
| User stops monitoring                              | Manual termination                     |
| Temporary BLE loss while moving                    | Continue GPS recording                 |

The BLE-disconnected stationary rule requires that BLE previously connected during the ride.

Missing GPS updates must never be interpreted as zero speed.

### **Conceptual ride state machine**

This diagram represents the intended logical behaviour, not a verified enumeration of the actual Java state classes.

## **14. GPS watchdog and background reliability**

The current watchdog runs independently of location callbacks.

Its responsibilities include:

- Tracking the age of the last valid GPS fix.
- Detecting degraded or unavailable location data.
- Recovering location providers.
- Preventing indefinitely active rides.
- Detecting permission or location-service problems.
- Reporting GPS health to the application UI.

### **GPS states**

```
Acquiring
Healthy
Degraded
Stale and recovering
Unavailable and recovering
Permission required
Location services off
Network fallback
```

Provider recovery is reportedly attempted after approximately 30 seconds without a valid GPS fix.

### **Current filtering**

The latest version rejects or excludes:

- Cached samples older than 15 seconds.
- Excessively future-dated timestamps.
- Out-of-order location points.
- Very poor accuracy.
- Implausible position jumps.
- Stationary GPS drift.
- Artificial route bridging across long GPS outages.

No blanket correction multiplier is applied to recorded distance.

### **Android reliability requirements**

The application must account for:

- Android foreground location service requirements.
- Runtime location permissions.
- Foreground service permissions.
- Samsung sleeping application restrictions.
- Battery optimisation.
- Power saving.
- Android Doze.
- Screen-off location behaviour.
- Process termination.
- Service recreation.
- Location-provider availability.
- Wake-lock lifecycle and battery consumption.

A foreground service and partial wake lock improve reliability but cannot guarantee uninterrupted GPS under every operating-system configuration.

## **15. Current data architecture**

The intended architecture is modular and local-first.

**Android UI**

Dashboard · Live ride · History · Fuel · Calibration · Settings

**Foreground monitoring service**

Lifecycle management and persistent monitoring

**GPS subsystem**

Collector, watchdog, filtering, recovery

**BLE subsystem**

Discovery, connection, queue, telemetry

**Ride intelligence**

State machine, distance, speed, duration, confidence and data quality

**SQLite persistence**

Rides, locations, telemetry, fuel, calibration, diagnostics

**Export and analytics**

JSON export, historical analysis and future visualisations

The actual source directory structure and Java class responsibilities must be documented after inspecting the current project.

### **Historical ride fields**

```
id
start_ms
end_ms
distance_m
duration_ms
max_speed_mps
avg_speed_mps
status
```

### **Location point fields**

```
id
ride_id
timestamp_ms
latitude
longitude
accuracy_m
speed_mps
altitude_m
```

### **Calibration fields**

```
id
start_ms
start_km
end_ms
end_km
distance_km
source
```

### **Diagnostic event fields**

```
id
ride_id
timestamp_ms
event_type
detail
```

### **New ride-quality measurements**

The latest application reportedly records:

```
Moving duration
Stationary duration
GPS-unavailable duration
Session-close time
Estimated physical ride end
Termination reason
Termination confidence
GPS coverage percentage
Data-quality status
Rejected GPS points
Rejected GPS distance
```

Exact database column names and types must be recovered from the current schema rather than inferred.

### **JSON export structure**

```
format
version
device
verification
diagnostic_summary
rides
location_points
telemetry
fuel_records
odometer_checks
diagnostic_events
```

### **Diagnostic event categories**

Historical categories include:

```
SERVICE_CREATE
SERVICE_COMMAND
SERVICE_DESTROY
MONITORING_START
MONITORING_STOP
BLE_STATE
BLE_LINK
GPS_GAP
GPS_POOR_ACCURACY
HEALTH
RIDE_STOP
```

The current version may introduce additional watchdog, filtering and recovery events.

## **16. Historical real-world ride data**

The latest reported database state contains seven historical rides.

Historical rides

# **7**

Recorded GPS distance

# **17.758 km**

Location samples

# **1,884**

Diagnostic events before new testing

# **657**

Native telemetry in MVP database

# **0**

Highest GPS speed

# **41.72 km/h**

### **Ride history**

| Ride | Distance | Session duration | Maximum speed |
| ---- | -------- | ---------------- | ------------- |
| 1    | 0.056 km | 3m 12s           | 9.79 km/h     |
| 2    | 0.963 km | 6m 13s           | 21.64 km/h    |
| 3    | 8.106 km | 34m 03s          | 40.14 km/h    |
| 4    | 1.616 km | 7m 26s           | 39.53 km/h    |
| 5    | 2.688 km | 10m 39s          | 41.72 km/h    |
| 6    | 1.156 km | 7m 09s           | 39.13 km/h    |
| 7    | 3.173 km | 49m 05s          | 41.47 km/h    |

3

GPS distance8.1 km

0 km3 km6 km9 km1234567

All seven historical rides have database status `complete`.

However, this does not guarantee that the complete physical journeys were recorded.

These rides are now labelled legacy because their original application versions did not calculate the newer moving-duration and GPS-coverage measurements.

## **17. Critical historical failure: Ride 7**

Ride 7 exposed the primary reliability problem in v0.6.4.

### **Timeline — 28 November 2026, IST**

1. **16:58:54 — Ride started**

   GPS movement detected.
2. **17:13:46 — Last valid ride location**

   Last recorded speed approximately 19 km/h.
3. **17:17:04 — BLE disconnected**

   The application continued to consider the ride active.
4. **17:47:59 — Monitoring manually stopped**

   Ride marked complete after approximately 49 minutes.
5. **17:48:00 — Monitoring restarted**

   BLE reportedly reconnected.

### **Recorded result**

| Measurement                         | Value                |
| ----------------------------------- | -------------------- |
| Recorded distance                   | 3.17282 km           |
| Recorded session duration           | 49m 05s              |
| Time after last valid ride location | 34m 13s              |
| Time after BLE disconnection        | 30m 55s              |
| Dashboard riding duration           | 26 minutes           |
| Actual termination reason           | `monitoring_stopped` |

### **Observed environmental conditions**

```
Samsung Power saving: active
Battery: approximately 65%
Native BLE telemetry: 0
GPS callbacks: unavailable for prolonged period
Network location callbacks: continuing
BLE reconnection attempts: continuing
```

Example reported health event:

```
battery=65
gps_fixes=514
network_fixes=146
last_gps_gap_ms=2000577
power_save=true
ble_packets=0
ble_state=BLE: reconnecting in 40s
```

The GPS gap was approximately 33 minutes and 21 seconds.

### **Reported software root cause**

The v0.6.4 ride-stop implementation retained the last known moving speed of approximately 19 km/h.

Because fresh stationary GPS samples stopped arriving, the stationary and hybrid BLE-disconnection rules could not complete the ride.

The latest implementation introduces independent watchdog and interrupted-signal timeout logic to address this.

### **Remaining uncertainty**

- The actual physical end time of Ride 7 is unknown.
- The dashboard's riding-duration calculation semantics remain unverified.
- Power saving was active, but its exact causal role has not been established.
- The v0.6.5.1 fix has not yet been validated on a real road ride.

## **18. Dashboard calibration and missing distance**

### **Latest dashboard observation**

Reported photograph timestamp:

```
28 November 2026
17:47:40 IST
```

| Dashboard parameter     | Reading    |
| ----------------------- | ---------- |
| Odometer                | 1,230 km   |
| Trip A                  | 1,230.4 km |
| Average fuel economy    | 37 km/l    |
| Estimated driving range | 140 km     |
| Riding since            | 26 minutes |
| Current speed           | 0 km/h     |

Photograph location:

```
outputs/latest-scooter-dashboard.jpg
```

### **Completed calibration**

| Parameter                              | Value       |
| -------------------------------------- | ----------- |
| Starting Trip A                        | 1,203.0 km  |
| Ending Trip A                          | 1,230.4 km  |
| Dashboard distance                     | 27.4 km     |
| GPS distance during calibration window | 16.73914 km |
| Unaccounted distance                   | 10.66086 km |

### **Calibration distance accounting**

# **61.09%**

Dashboard distance accounted for by recorded GPS rides

Recorded: 16.74 km

Missing: 10.66 km

### **Interpretation**

The application accounted for approximately 61.1% of the dashboard distance during the calibration window.

This is **not proof that the GPS distance algorithm is inaccurate by 38.9%**.

Potential causes include:

- Missed physical rides.
- Monitoring disabled during scooter usage.
- Late ride initiation.
- GPS outages.
- Premature termination.
- Rejected legitimate movement.
- Distance calculation issues.
- Manual reference-reading errors.

Continuous monitoring throughout the calibration window has not been established.

Do not apply a distance multiplier to compensate for this discrepancy.

The latest handover reports that the calibration record has now been completed and persisted without modifying historical ride distances.&#x20;

Pasted text(8).txt



### **Role of Trip A**

Trip A is optional ground truth for occasional validation.

It must not become a mandatory manual step for every ride.

The scooter's main odometer displays whole kilometres, while Trip A provides 0.1 km precision.

The eventual goal is automatic distance recording, with occasional dashboard comparisons for accuracy audits.

### **Native odometer telemetry priority**

**Native odometer telemetry is a high-priority development objective.** Earlier v0.5 BLE experiments identified a strong candidate for the scooter's distance reading in frame `5A 10`, using bytes 4–5 as a big-endian integer divided by 10. The decoded value of 1199.4 km matched the physical dashboard.

Once verified and restored, native odometer readings should become the preferred source for actual ride distance, with GPS primarily responsible for route mapping, location and supplementary statistics. This could eliminate manual Trip A entries and prevent distance loss during GPS outages, provided valid starting and ending readings are available.

The distinction between lifetime odometer and Trip A must still be verified. Until the historical v0.5 source and captures are re-inspected and the initialization sequence is proven safe, this byte mapping remains a strong candidate rather than verified production telemetry.

## **19. Fuel information and analytics**

### **Latest refuelling photograph**

A photograph of a fuel-pump display was retrieved from the phone's Download folder.

Reported readings:

Total amount

# **₹339.04**

Fuel volume

# **3.32 L**

Price per litre

# **₹102.12**

Displayed density

# **746.9 kg/m³**

Photograph location:

```
outputs/latest-phone-dashboard.jpg
```

This transaction has not been inserted into the application's Fuel Records database.

The user requested photograph inspection, not modification of stored data.

### **Future fuel record model**

Suggested fields:

```
Refuelling timestamp
Fuel quantity
Price per litre
Total amount
Odometer
Trip A reference
Petrol pump name
Petrol pump location
Full-tank indicator
Photograph or receipt reference
Data source
```

### **Fuel analytics**

The application should eventually calculate:

- Actual fuel economy between reliable refuelling references.
- Cost per kilometre.
- Monthly fuel expenditure.
- Fuel price trends.
- Average consumption.
- Estimated remaining range.
- Nearby petrol pump comparison.
- Refuelling reminders.

Using the reported dashboard economy and fuel price purely as an illustrative estimate:

\\[ \text{Cost per km}=\frac{102.12}{37}\approx ₹2.76 \\]

### **Future fuel analytics — illustrative calculator**

Fuel price (₹/L)

Mileage (km/L)

Monthly distance (km)

Estimated cost/km

# **₹2.76**

Monthly fuel expense

# **₹1,380**

Illustrative future functionality, not measured monthly consumption.

The fuel gauge photograph cannot establish exact remaining fuel volume.

Reliable full-tank-to-full-tank calculations or validated native telemetry are required for more accurate consumption estimates.

## **20. Navigation and instrument-cluster integration**

### **Phone navigation**

The user prefers Google Maps over the existing Mappls navigation experience.

The intended functionality includes:

- Destination selection.
- Launching navigation.
- Traffic-aware route selection.
- Accurate estimated arrival time.
- Turn-by-turn directions.
- Potential integration with ride recording.

Google Maps intent integration can be considered independently of the scooter's proprietary navigation protocol.

More advanced embedded navigation may require appropriate Google Maps SDK access, licensing and API configuration.

### **Instrument-cluster navigation**

The scooter currently provides limited navigation indications.

Historical research suggested that the cluster may use a hybrid TFT/LCD or reverse-RLCD design depending on variant.

It may support fixed pictograms and alphanumeric fields rather than arbitrary full-screen map rendering.

The following remain unverified:

| Capability                 | Status                                 |
| -------------------------- | -------------------------------------- |
| Left/right turn pictograms | Requires protocol verification         |
| Distance to next turn      | Requires protocol verification         |
| Destination ETA            | Requires protocol verification         |
| Street names               | Hardware-dependent                     |
| Arbitrary text             | Unverified                             |
| Full graphical map         | Unverified and potentially unsupported |
| Custom cluster UI          | Unverified                             |

### **Historical research references**

- [TVS Jupiter 125 TFT cluster manual](https://www.tvsmotor.com/-/media/Feature/User-Manual-New-Folder/TVS-Jupiter-125--TFT-cluster.pdf?utm_source=chatgpt.com)
- [TVS Jupiter 125 DT/SXC manual](https://www.tvsmotor.com/-/media/Feature/Owners/UserManual2026/TVS-Jupiter-125-DT-SXC.pdf?utm_source=chatgpt.com)
- [Instrument cluster patent EP3948165B1](https://patents.google.com/patent/EP3948165B1/en?utm_source=chatgpt.com)

These are historical research leads. Their applicability to the user's exact scooter variant must be established.

Do not attempt firmware modifications, odometer modifications or interference with safety indicators.

## **21. Current BLE implementation in v0.6.5.1**

The latest MVP remains passive with respect to proprietary scooter communication.

### **Working components**

```
Scooter discovery
BLE scanning
GATT connection
Service discovery
Local notification registration
Reconnection attempts
Connection-state diagnostics
```

### **Blocked components**

```
Remote notification subscription
Native scooter telemetry
Native speed extraction
Native odometer extraction
Native fuel extraction
```

### **Latest BLE improvements**

- Removed unnecessary MTU negotiation before CCCD configuration.
- Clears the GATT operation queue before subscription.
- Selects notification or indication according to characteristic properties.
- Records service UUIDs.
- Records characteristic properties.
- Records descriptor permissions.
- Records bond state.
- Records descriptor enqueue result.
- Records descriptor callback result.

The only reported remote BLE write in the current application is standard CCCD notification or indication configuration.

No proprietary vehicle-control writes are implemented.

The revised subscription sequence has not yet been validated during a road ride.

## **22. Build and database verification**

Latest reported build results:

| Verification                     | Result     |
| -------------------------------- | ---------- |
| Android build                    | Successful |
| Regression tests                 | 6 passed   |
| Test failures                    | 0          |
| Android lint errors              | 0          |
| Database migration               | Successful |
| Database integrity               | `ok`       |
| Database schema                  | Version 4  |
| Historical rides preserved       | 7          |
| Historical GPS points preserved  | 1,884      |
| Historical calibration preserved | Yes        |

Non-blocking warnings reportedly relate mainly to hardcoded untranslated UI strings and Android Gradle Plugin availability.

### **Important distinction**

Successful compilation, lint and regression tests do not establish real-world reliability.

The exact six regression tests and their coverage must be documented from the source code.

### **Release requirements**

Future releases should include:

```
Installable APK
Complete source archive
Changelog
Build instructions
Installation instructions
Regression test results
Database migration verification
Artifact checksums
Known limitations
Road-validation instructions
```

The final signing strategy must preserve the ability to update the application without losing historical data.

Transitioning from debug signing to a production signing key may require a deliberate migration strategy.

## **23. Complete historical artifact inventory**

### **Reverse-engineering assets**

| File                              | Purpose                                 |
| --------------------------------- | --------------------------------------- |
| `jupiter-analysis.tar.gz`         | Initial APK analysis                    |
| `jupiter-protocol.tar.gz`         | Early protocol extraction               |
| `jupiter-ble-v3.tar.gz`           | Targeted decompiled BLE classes         |
| `jupiter-runtime.tar.gz`          | Runtime Bluetooth diagnostics           |
| `tvs-official-diagnostics.tar.gz` | Official application Bluetooth session  |
| `tvs-official-bugreport.zip`      | Android system bug report               |
| `jupiter-linux-*.tar.gz`          | Direct Linux Bluetooth and HCI captures |
| `base.apk`                        | Official TVS Connect base APK           |
| `split_config.arm64_v8a.apk`      | Official native libraries               |
| `split_config.xxhdpi.apk`         | Official application resource split     |

### **Historical telemetry and source assets**

| File                                     | Purpose                                      |
| ---------------------------------------- | -------------------------------------------- |
| `jupiter-1795768355059.csv`              | Earlier stationary telemetry session         |
| `jupiter-1795772101858.csv`              | Earlier telemetry session involving movement |
| `jupiter-v05-source.tar.gz`              | Earlier active status-packet implementation  |
| `jupiter-iq-v06-mvp-alpha-source.tar.gz` | Initial GPS MVP source                       |
| `jupiter-iq-v06-mvp-alpha-debug.apk`     | Initial MVP APK                              |

### **Real-world exports**

```
jupiter-iq-export-1795858136133.json
jupiter-iq-export-1795868285901.json
```

The first export contained five rides and 1,493 GPS samples.

The second reportedly contained seven rides and 1,884 GPS samples.

### **Latest deliverables**

```
outputs/jupiter-iq-v06.5-reliability-debug.apk

outputs/jupiter-iq-v06.5-source.tar.gz

outputs/install-jupiter-iq-v065.sh

outputs/JUPITER-IQ-v0.6.5-CHANGELOG.md

outputs/JUPITER-IQ-v0.6.5-NEXT-RIDE.md

outputs/jupiter-iq-pre-v065-phone-backup.db

outputs/jupiter-iq-post-v065-phone-backup.db

outputs/jupiter-iq-v065-live-backup.db

outputs/latest-scooter-dashboard.jpg

outputs/latest-phone-dashboard.jpg
```

The artifact filenames use v0.6.5 naming while the installed version is reported as v0.6.5.1. Verify that the archived source and APK actually correspond to the installed patch version.

### **Artifact preservation policy**

Do not delete earlier research assets simply because the current MVP has superseded their application versions.

The historical captures and v0.5 source may contain the information required to unlock native telemetry.

The current existence and accessibility of every historical file must be checked.

## **24. Current feature readiness**

| Feature                       | Status                       |
| ----------------------------- | ---------------------------- |
| Android application build     | Functional                   |
| SQLite persistence            | Functional                   |
| Database migration            | Verified in reported tests   |
| JSON export                   | Functional                   |
| GPS location recording        | Functional                   |
| GPS speed recording           | Functional                   |
| GPS distance recording        | Coverage concerns            |
| GPS watchdog                  | Road validation pending      |
| Automatic ride initiation     | Needs validation             |
| Automatic ride completion     | Improved, validation pending |
| Screen-off tracking           | Reliability pending          |
| Moving-duration statistics    | Validation pending           |
| Dashboard calibration         | Implemented                  |
| BLE discovery                 | Functional                   |
| BLE connection                | Functional                   |
| BLE reconnection              | Functional in reported tests |
| BLE notification subscription | Blocked                      |
| Native telemetry              | Blocked in MVP               |
| Native speed decoding         | Candidate only               |
| Native odometer decoding      | Candidate only               |
| Fuel telemetry                | Unavailable                  |
| Manual fuel records           | Implemented, unvalidated     |
| Fuel analytics                | Pending                      |
| Petrol pump comparison        | Pending                      |
| Route visualisation           | Pending verification         |
| Google Maps navigation        | Pending                      |
| Cluster navigation            | Research pending             |
| Dashboard OCR                 | Pending                      |
| Production signing            | Pending                      |

## **25. Development roadmap**

### **Phase A — Reliable GPS MVP**

**Immediate priority**

- Validate the v0.6.5.1 watchdog.
- Confirm screen-off GPS continuity.
- Confirm automatic ride completion.
- Verify recovery from GPS outages.
- Verify moving and stationary duration calculations.
- Investigate false rides caused by walking.
- Investigate missing physical ride coverage.
- Measure battery consumption.
- Preserve all historical records.

### **Phase B — Restore native scooter telemetry**

**Parallel research priority**

- Recover the v0.5 source.
- Reanalyse the two historical CSV captures.
- Recover the exact outgoing status-packet construction.
- Trace official TVS Connect initialization methods.
- Establish whether the active sequence is telemetry-only or includes setting changes.
- Resolve the notification subscription failure where necessary.
- Validate odometer, speed, range and economy mappings.
- Integrate only verified and appropriate telemetry operations into the MVP.

### **Phase C — Product experience**

- Improve dashboard design.
- Add useful route visualisation.
- Improve ride history.
- Add daily, weekly and monthly statistics.
- Add data-quality indicators.
- Add manual fuel recording.
- Add fuel economy and running-cost analytics.
- Add optional dashboard and fuel-photo extraction.
- Hide developer diagnostics behind an appropriate advanced section.

### **Phase D — Navigation**

- Integrate Google Maps navigation.
- Support traffic-aware routing and ETA.
- Investigate cluster turn-by-turn protocol.
- Validate supported pictograms and display fields.
- Implement only technically supported navigation functionality.
- **Planned:** destination suggestions on Navigate. History first, then Google Places autocomplete behind in-app safeguards, with a "Search in Google Maps" fallback. Waiting on the rider's Places API key. See [JUPITER-IQ-PLACES-AUTOCOMPLETE-PLAN.md](JUPITER-IQ-PLACES-AUTOCOMPLETE-PLAN.md).

### **Phase E — Final release**

- Complete regression tests.
- Complete real-world validation.
- Resolve critical battery and background issues.
- Establish signing and update strategy.
- Prepare backup and restore functionality.
- Produce a stable installable release.
- Document remaining hardware limitations.

These phases are a proposed organisation of development work, not a commitment to a fixed number of releases.

## **26. Immediate next ride-validation procedure**

The next decisive step is one ordinary ride using v0.6.5.1.

A dedicated diagnostic-only visit is not required.

### **Next ride checklist**

0/15

**Before riding**

Turn Bluetooth and Location on

Disable Samsung Power saving

Allow unrestricted battery use for Jupiter IQ

Open Jupiter IQ and enable monitoring

Optionally record starting Trip A

**During the ride**

Use the scooter normally for 15–25 minutes or approximately 4–8 km

Keep the phone locked if desired

Do not manually stop monitoring

Do not use TVS Connect unless needed for a separate comparison

**At the destination**

Switch off the scooter

Leave the phone stationary

Wait up to three minutes

Check whether the ride completed automatically

Optionally photograph the dashboard

Export the complete JSON

### **Data to analyse after the ride**

```
Ride-start detection
Ride-end detection
Termination reason
Termination confidence
GPS coverage
GPS sampling gaps
Watchdog recovery activity
Moving duration
Stationary duration
Session duration
GPS-unavailable duration
Rejected GPS samples
Rejected GPS distance
Maximum speed
Recorded distance
Optional dashboard distance
Battery consumption
BLE connection stability
CCCD callback status
Native telemetry count
```

Do not request additional dedicated rides unless the resulting evidence identifies a specific unresolved issue requiring controlled testing.

## **27. Final MVP acceptance criteria**

The following are proposed measurable acceptance targets, not current performance claims.

### **Final acceptance checklist**

0/25

**Ride tracking**

Automatically detects genuine scooter movement

Avoids false rides from walking and stationary drift

Avoids splitting rides at ordinary traffic signals

Avoids merging separate physical rides

Automatically closes completed rides

Continues recording with the screen locked

**Accuracy and reliability**

At least 95% physical ride coverage during controlled validation

Distance error within 5% during continuous monitoring

Correct separation of moving and session duration

No indefinitely active rides after signal loss

Recovers from temporary GPS interruptions

Clearly labels incomplete or uncertain rides

Acceptable battery consumption

**Bluetooth and vehicle intelligence**

Reliably discovers and connects to the scooter

Reconnects after temporary disconnection

Receives native telemetry through verified operations

Validates decoded vehicle data against dashboard references

Does not send undocumented scooter-control commands

**Product and persistence**

Preserves historical data across updates

Provides useful ride history and analytics

Supports fuel records and running costs

Provides simple diagnostic export

Does not require TVS Connect for core operation

Does not require Developer Options for normal use

Supports a stable signed installation

A reliable GPS-only MVP can be released before native telemetry is fully solved, provided its capabilities and limitations are clearly represented.

The complete vehicle companion product requires additional telemetry and navigation development.

## **28. Development workflow between ChatGPT and Codex**

### **ChatGPT conversation**

Use this conversation for:

- Maintaining master project context.
- Analysing uploaded JSON exports.
- Comparing historical rides.
- Reviewing packet captures.
- Evaluating implementation decisions.
- Planning features.
- Diagnosing reported failures.
- Maintaining the product roadmap.

### **Laptop development environment**

Use the existing Codex development workspace for:

- Direct filesystem access.
- Source-code inspection.
- APK decompilation.
- ADB communication.
- USB-connected phone access.
- Database retrieval.
- Application modification.
- Gradle builds.
- APK installation.
- Regression testing.
- Database migration verification.

The regular ChatGPT conversation must not claim direct access to the laptop or USB-connected phone unless an appropriate connected execution capability is actually available.

### **Preferred workflow**

User uses the scooter normally

Jupiter IQ records ride and diagnostics

User reports ride completion

Retrieve or upload JSON/database

Analyse failures and identify improvements

Implement consolidated application update

Build, test and install

Continue normal usage

The user should not need to repeatedly explain the project or manually reconstruct previous development decisions.

## **29. Instructions for any future development agent**

When continuing Jupiter IQ:

1. Read this master context.
2. Locate the latest actual source code.
3. Verify the installed application version.
4. Inspect the current project structure and database schema.
5. Review the latest diagnostics before modifying behaviour.
6. Preserve historical data and create appropriate backups.
7. Reuse previous reverse-engineering assets.
8. Do not repeat already unsuccessful experiments without a specific reason.
9. Distinguish historical reported findings from verified evidence.
10. Prioritise product functionality and real-world reliability.
11. Do not introduce undocumented vehicle-control operations.
12. Add regression tests for corrected failures.
13. Build and verify the application.
14. Report exactly what was implemented, tested and left unresolved.
15. Update the master context after significant changes.

### **For BLE-specific development**

Start by inspecting:

```
jupiter-v05-source.tar.gz
jupiter-1795768355059.csv
jupiter-1795772101858.csv
jupiter-ble-v3.tar.gz
```

Then trace:

```
JupiterBleService.sendInitialDataPacket()
JupiterMobileToCluster.sendMobileData()
BlePacketsProvider.sendJupiterMobileData()
BleEngine.writeCharacteristicToCentral()
```

The earlier v0.5 experiment is the highest-value historical lead.

Do not assume that resolving CCCD alone will necessarily enable native telemetry.

### **For GPS-specific development**

Start with:

```
Current v0.6.5.1 source
Seven-ride historical export
Ride 7 failure timeline
GPS watchdog implementation
Location filtering
Ride termination logic
Database schema version 4
```

Do not regress to callback-dependent ride termination.

## **30. Known blockers and unresolved questions**

| Blocker                                     | Required resolution                                       |
| ------------------------------------------- | --------------------------------------------------------- |
| Native telemetry unavailable in current MVP | Recover and verify initialization protocol                |
| CCCD status 4                               | Inspect actual GATT operations and historical ATT capture |
| v0.5 packet semantics                       | Recover source and verify every transmitted field         |
| Speed decoding                              | Correlate raw packets with actual scooter movement        |
| Odometer decoding                           | Validate across multiple readings                         |
| Fuel level decoding                         | Identify field and encoding                               |
| GPS background reliability                  | Validate latest watchdog during normal usage              |
| Missing 10.66 km                            | Separate coverage failure from distance error             |
| Ride-start false positives                  | Improve movement classification                           |
| Battery consumption                         | Measure latest watchdog and wake-lock overhead            |
| Navigation protocol                         | Inspect official application and hardware capabilities    |
| Dashboard OCR                               | Implement and validate if useful                          |
| Production signing                          | Establish migration and update strategy                   |
| Current source architecture                 | Inspect and document actual implementation                |
| Intermediate version history                | Recover v0.6.2 and v0.6.3 changelogs                      |
| Artifact consistency                        | Verify latest APK, source archive and installed version   |

## **31. Evidence and verification policy**

Every important technical finding should be classified into one of four categories.

| Classification | Meaning                                                                                |
| -------------- | -------------------------------------------------------------------------------------- |
| Verified       | Directly established from inspected source, original capture or controlled test        |
| Reported       | Recorded in an earlier development session or handover but not independently rechecked |
| Candidate      | Plausible protocol mapping or technical explanation requiring validation               |
| Proposed       | Future implementation, architecture or acceptance target                               |

Examples:

- The earlier uploaded five-ride JSON directly establishes five recorded rides and zero telemetry records in that export.
- The latest handover reports that v0.6.5.1 is installed and six regression tests passed.
- Historical v0.5 telemetry counts are reported findings requiring original CSV inspection.
- The proposed odometer byte mapping remains a candidate.
- The 95% coverage and 5% distance-error thresholds are proposed acceptance targets.
- Power saving causing the GPS outage is a hypothesis, not established causation.

Do not convert reported findings into verified facts simply because they have been repeated across conversations.

## **32. Current project snapshot**

# **Jupiter IQ**

v0.6.5.1 Reliability Alpha

Project stage

**MVP validation**

Historical rides

**7**

Recorded distance

**17.758 km**

Database schema

**v4**

GPS watchdog

Implemented

Latest road validation

Pending

Native telemetry

Blocked

Historical data migration

Passed

**Immediate next action**

Complete one ordinary ride with v0.6.5.1, Power saving disabled and unrestricted background operation enabled.

**Parallel development action**

Recover the v0.5 telemetry mechanism from the existing source and packet captures.

## **33. Final project direction**

Jupiter IQ has progressed beyond basic feasibility.

We have an operational Android application with GPS recording, ride history, persistent storage, BLE connectivity, dashboard calibration and integrated diagnostics.

The latest implementation addresses several significant reliability failures discovered during normal scooter usage.

However, unattended ride tracking is not yet sufficiently validated, and native scooter telemetry remains unresolved in the current MVP.

The project should now progress along two parallel tracks:

**Track A — Reliable product**

GPS reliability, automatic rides, accurate statistics, fuel management and user experience.

**Track B — Vehicle intelligence**

Recover native telemetry, validate packet decoding and investigate instrument-cluster navigation.

Neither track should unnecessarily block the other.

The ultimate objective is an intelligent, independent scooter companion that is more useful to the owner than TVS Connect, works automatically during normal usage and requires minimal maintenance or manual interaction.

**End of Master Project Context**

### **Completeness and limitations**

This consolidated context combines both of your latest handovers, our earlier development discussions, the previously uploaded ride export and the original product objectives.

The remaining information that cannot be reliably filled in without accessing the laptop and original research assets is:

- Exact current Java source structure.
- Exact SQLite v4 schema.
- Exact v0.5 transmitted status-packet bytes and their verified semantics.
- Independently validated BLE packet mappings.
- Complete intermediate version changelogs.
- Exact regression test implementations.
- Git repository status and commit history.
- Latest APK and source archive checksums.
- Final application signing configuration.

I have deliberately retained these as unresolved rather than inventing implementation details. I have also organised the project into two parallel development tracks and proposed acceptance criteria; these are development recommendations, not already completed work.

**This is the master context I would carry forward for Jupiter IQ, rather than either of the shorter handovers individually.**
