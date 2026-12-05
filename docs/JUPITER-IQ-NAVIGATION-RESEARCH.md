# Jupiter IQ navigation research (Phase D)

Started 5 December 2026. Status: **message layout known from TVS Connect's code; nothing is sent to the cluster yet.** The next step is one capture ride (below).

## What the app does today

**Dashboard → Navigate** opens Google Maps turn-by-turn in two-wheeler mode (`google.navigation:q=…&mode=l`), with traffic and arrival time, while monitoring records the ride. The last five destinations are kept for one tap and carried in backups. Nothing navigation-related is sent to the scooter.

## How TVS Connect drives the Jupiter's cluster

Read from the decompiled TVS Connect app (`~/jupiter-iq/apks/base.apk`, smali in `~/jupiter-iq/analysis/deep-v1/selected/`, decompiled again with JADX 1.5.2 using `--show-bad-code`):

- `BleNavigationDataSourceImp.sendNavigationDataToCluster(vehicleType, pictogramId, distanceToNextInstructionInMeters, etaInSeconds, totalDistanceLeftInMeters, timeInSeconds, nextToNext…, primaryInstruction, isNavigationStopped)`. When the connected cluster is a `JupiterClusterDataReceiver`, it maps the pictogram, then builds both frames with `BleNavigationSendData.byteArrayForIceBikeNavigation` and hands the pair to `BleEngine.sendNavigationData`.

### Frame 1: `5A 4E`, numbers and the turn arrow (20 bytes)

| Bytes | Content |
|---|---|
| 0–1 | `5A 4E` |
| 2–3 | Distance to the next turn, metres, big-endian. `FF FF` when 65,535 m or more. |
| 4–5 | Time left, **minutes** (seconds ÷ 60), big-endian. |
| 6–8 | Distance left to the destination, metres, 3 bytes big-endian. |
| 9 | Pictogram (turn-arrow) ID, after the mapping below. |
| 10 | `01` if the instruction text is 17 characters or fewer, `02` if longer. |
| 11 | Navigation flag. For the Jupiter's vehicle types: `00` while navigating, `FF` when stopped (vehicle type 29, a Raider, uses `01`/`00`). |
| 12–14 | `00 00 00` |
| 15–18 | `00 00 00 00` |
| 19 | `FF` |

### Frame 2: `5B 4F`, the instruction text (20 bytes)

`5B 4F`, then the primary instruction (for example "Turn left onto MG Road"), cut to 17 characters, UTF-8, zero-padded to 17 bytes, then `FF`.

`5B` is the same start byte as the `5B 4A` phone-status heartbeat the app already sends, so both go phone → scooter on the same characteristic as far as the code shows. That is to be confirmed by the capture.

### The pictogram number

This is the part the code alone does not settle:

- TVS Connect first turns the map provider's manoeuvre into a pictogram ID. It has a Google table (`googleMapping`, 83 entries), Mappls/MapmyIndia tables and HERE classes. Which provider the Jupiter flow uses was not traced.
- Then, for a Jupiter cluster, `getNewPictogramMappingBasedOnClusterVersion(vehicleType, id)` applies. It has one table for U566 and another for U279/U745, and also depends on `isPictogramMappingV1`. A U566 with cluster software above version 7 uses the U577 "premium Mappls" table instead.
- Your Jupiter 125's variant code (U279, U566 or U745) and its cluster software version have not been read from the scooter yet.

So the arrow numbers for your cluster are unknown. Sending a wrong number would at worst show the wrong arrow, but the project rule stands: **no cluster write until the bytes TVS Connect actually sends have been seen.**

### Still unknown

- The arrow table for this cluster, and which numbers it can show.
- How often TVS Connect sends the pair (on every distance change, or on a timer) and with what gap between the two frames.
- Write type (with or without response), and whether the cluster acknowledges.
- Whether the cluster needs the `5B 4A` heartbeat running first. That's likely, since telemetry does.
- What clears the display at the end: the `FF` flag, or another frame.

## Capture ride (needs the rider)

One short ride with TVS Connect navigating answers all of the above.

1. **Phone:** Settings → Developer options → **Enable Bluetooth HCI snoop log** (choose "Enabled" or "Full" if asked). Turn Bluetooth off and on again so logging starts.
2. **Jupiter IQ:** turn monitoring **off**, so TVS Connect has the scooter to itself.
3. **TVS Connect:** connect to the scooter, start navigation to somewhere 2–3 km away with several turns, and ride it to the end. Note a few turns and what the cluster showed for each, or take a photo or two of the cluster when stopped.
4. Turn the snoop log off afterwards (it records all Bluetooth traffic).
5. Plug the phone into the laptop. `python3 tools/btsnoop_nav.py --pull --nav` takes a bug report (which holds the log, saved under `outputs/bugreports/`) and lists every navigation frame decoded. Without `--nav` it lists all traffic to and from the scooter.

From that list: each arrow number next to the turn it showed gives the table for this cluster. The timing, handle and write type come out of the same log.

## Then

If the capture confirms the layout, the plan is: Jupiter IQ reads the next turn from Google Maps' navigation notification (distance, instruction, a manoeuvre icon), maps it to this cluster's arrows, and sends the two frames while the heartbeat runs. This would be opt-in, like the heartbeat. Reading Google Maps' notification needs notification access. It is the only route without a paid routing API. Whether Maps' notification carries enough to pick the arrow will be checked before it is built.
