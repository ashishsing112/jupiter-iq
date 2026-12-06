# Jupiter IQ navigation research (Phase D)

Started 5 December 2026. Status (6 December 2026): **the message layout is confirmed by a capture ride, and v0.16.0 sends Google Maps' turns to the cluster as an opt-in.** It has not been seen on the cluster yet (see "Then").

## What the app does today

**Dashboard → Navigate** opens Google Maps turn-by-turn in two-wheeler mode (`google.navigation:q=…&mode=l`), with traffic and arrival time, while monitoring records the ride. The last five destinations are kept for one tap and carried in backups.

**Navigate → Turn arrows on the scooter** (v0.16.0, opt-in) sends Google Maps' next turn to the cluster in TVS Connect's frames. See [JUPITER-IQ-v0.16.0-CHANGELOG.md](JUPITER-IQ-v0.16.0-CHANGELOG.md).

## How TVS Connect drives the Jupiter's cluster

Read from the decompiled TVS Connect app (`~/jupiter-iq/apks/base.apk`, smali in `~/jupiter-iq/analysis/deep-v1/selected/`, decompiled again with JADX 1.5.2 using `--show-bad-code`), then checked against the capture ride below.

- TVS Connect navigates with the **Mappls (MapmyIndia) SDK** (`MapplsNavigationFragment`), not Google Maps.
- `BleNavigationDataSourceImp.sendNavigationDataToCluster(vehicleType, pictogramId, distanceToNextInstructionInMeters, etaInSeconds, totalDistanceLeftInMeters, timeInSeconds, nextToNext…, primaryInstruction, isNavigationStopped)`. When the connected cluster is a `JupiterClusterDataReceiver`, it maps the pictogram, then builds both frames with `BleNavigationSendData.byteArrayForIceBikeNavigation` and hands the pair to `BleEngine.sendNavigationData`.

### Frame 1: `5A 4E`, numbers and the turn arrow (20 bytes)

| Bytes | Content |
|---|---|
| 0–1 | `5A 4E` |
| 2–3 | Distance to the next turn, metres, big-endian. `FF FF` when 65,535 m or more. |
| 4–5 | Time left, **minutes** (seconds ÷ 60), big-endian. |
| 6–8 | Distance left to the destination, metres, 3 bytes big-endian. |
| 9 | Pictogram (turn-arrow) ID, from the table below. |
| 10 | `01` if the instruction text is 17 characters or fewer, `02` if longer. |
| 11 | Navigation flag. **`01` throughout the capture**, including the final clearing frame. In the code `01` is what is sent when TVS Connect has no vehicle type for the scooter; with a type it would be `00`/`FF` (`01`/`00` for type 29). The cluster evidently does not rely on it. |
| 12–14 | `00 00 00` |
| 15–18 | `00 00 00 00` |
| 19 | `FF` |

### Frame 2: `5B 4F`, the instruction text (20 bytes)

`5B 4F`, then the primary instruction (for example "Turn left onto …"), cut to 17 characters, UTF-8, zero-padded to 17 bytes, then `FF`.

### Frame 3: `5B 63`, arrival (20 bytes)

`5B 63`, then `REACHED`, zero-padded to 17 bytes, then `FF`. Sent once on arrival. It comes from Mappls' `NavigationStatus.DESTINATION_REACHED`.

### The pictogram number

For the Jupiter (U279/U745 branch of `getNewPictogramMappingBasedOnClusterVersion`), TVS Connect takes the Mappls manoeuvre ID through `BleNavigationSendData.getMMIv2PictogramIdsForCluster`:

| Mappls manoeuvre ID | Cluster pictogram | Seen in the capture |
|---|---|---|
| 11, 13 | **0** | yes: every "Turn left …" instruction |
| 12, 14 | **3** | yes: "Turn right …" |
| 9, 10 | **8** | yes: "You will arrive …" |
| 15, 26–28 | 2 | no |
| 16, 29–31 | 5 | no |
| 21, 32–33 | 7 | no |
| 44 | 73 | no |
| 42, 45, 48, 76, 77 | 74 | no |
| 43, 46, 47, 78, 79 | 75 | no |
| anything else | passed through unchanged | no |

All three numbers the capture showed match this table, so this is the table the cluster gets. What 2, 5, 7 and 73–75 look like on the cluster (likely slight turns, straight on, roundabouts or U-turns) is not confirmed: that needs a ride with those manoeuvres, or a photo of the cluster for each.

## Capture ride, 6 December 2026

One ride with TVS Connect navigating and the HCI snoop log on. About 1 km and 6 minutes, ending at the destination: three left turns, one right turn and the arrival. Samsung keeps the log in `/data/log/bt/` and starts a new one when Bluetooth restarts, so the ride was in `btsnoop_hci.log.last` inside the bug report. `tools/btsnoop_nav.py` now reads both files. The decoded list stays in `outputs/` (not committed: the instruction text carries road names).

What it settled:

- **Characteristic and write type:** all phone → scooter frames go to handle `0x0022` as **write without response**. Telemetry still arrives as notifications on `0x001E`.
- **Rate:** TVS Connect sends the pair **once a second**, whether or not anything changed: `5A 4E`, then `5B 4F` about 0.6 s later.
- **Heartbeat:** the `5B 4A` phone-status heartbeat keeps running every 2 s alongside, interleaved on the same handle.
- **Text:** "Turn left onto …" uses 2 text lines, so the instruction is longer than 17 characters and only the first 17 are sent.
- **Change of instruction:** the text and the arrow switch together, in the same second. The distance jumps to the next turn (for example 101 m → 444 m).
- **Arrival and clearing:**
  1. The arrow switches to 8 when about 33 m are left.
  2. `5B 63 REACHED` is sent once.
  3. About 8 s later, an empty `5B 4F` and an all-zero `5A 4E` (1 text line, flag `01`) clear the display.
  4. Then nothing more except the heartbeat.
- **Acknowledgement:** none. The cluster sends no reply to navigation frames.
- **Timestamps:** Samsung's snoop log is 5 h 30 m ahead (IST counted twice). The heartbeat's own clock bytes give the true time: the ride ran 12:13–12:19.
- Notifications `5A 18`, `5A 19` (every 10 s) and `5A 11` also arrive during the ride. They are telemetry families already listed in `JUPITER-IQ-BLE-PROTOCOL-SPEC.md`, not navigation replies. `5A 19` read 38 km/l average economy and 0 km range, as after the 5 Dec fill-up.

## Still unknown

- The cluster pictures for pictograms 2, 5, 7 and 73–75.
- Whether the cluster shows anything without the heartbeat running. Jupiter IQ would send navigation only while its opt-in heartbeat runs, so this does not block anything.

## Then

Built in v0.16.0: Jupiter IQ reads the next turn from Google Maps' navigation notification, maps its words to these arrows, and sends `5A 4E` + `5B 4F` once a second while the heartbeat runs, then `5B 63` and the clearing pair on arrival. Next: a ride with it on, noting what the cluster shows, especially for "Continue" (7), U-turns (73) and roundabouts.

- Reading Google Maps' notification needs notification access. It is the only route without a paid routing API.

### Google Maps' navigation notification (checked 6 December 2026)

Two-wheeler navigation started over adb on the S25 Ultra (Google Maps, English). `dumpsys notification --noredact` showed one ongoing notification, `category=navigation`, channel `1_foreground_1`, `ProgressStyle`, with these extras:

| Extra | Example | Gives |
|---|---|---|
| `android.title` | `130 m · Turn right onto <road>` | Distance to the turn and the full instruction. The words "left", "right" and so on pick the arrow. |
| `android.subText` | `Arrive 4:09 pm` | Arrival time, so minutes left. |
| `android.progressMax`, `android.progress` | `3786`, `1` | The route length in metres and metres done, so distance left is the difference. |
| `android.ongoingActivityNoti.secondaryInfo` | `<road>` | The road name on its own (Samsung extra). |
| `android.largeIcon` | 101×101 bitmap | The manoeuvre arrow as a picture. Not needed if the text is parsed. |

So every field of `5A 4E` and `5B 4F` can be filled from the notification: distance to turn, minutes left, distance left, arrow (from the instruction words) and text. Instructions other than "Turn left/right" and arrival (slight turns, U-turns, roundabouts, "Continue", "Head …") still need to be seen on a real ride to pin their wording. Words that aren't recognised can fall back to no arrow, with the text still shown.

Side finding: an ambiguous destination such as "petrol pump" makes `google.navigation:` open a list of results instead of navigating. Picking a result then offered only "Add stop", with no Directions button. A specific address navigated straight away.
