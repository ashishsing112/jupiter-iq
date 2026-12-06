# Jupiter IQ v0.16.0 Turn arrows

Build date: 6 December 2026  
Package: `com.jupiteriq.app`  
Version code: 32  
Database schema: 8 (unchanged)

## Why

The 6 December capture ride confirmed the frames TVS Connect sends to the Jupiter's cluster. A check the same day showed Google Maps' navigation notification has everything those frames need. This release sends Google Maps' next turn to the scooter's display, as an opt-in. See [JUPITER-IQ-NAVIGATION-RESEARCH.md](JUPITER-IQ-NAVIGATION-RESEARCH.md).

## What changed

**Navigate → Turn arrows on the scooter** is a new switch, off by default. While Google Maps navigates, Jupiter IQ sends the scooter's display:
- the distance to the turn,
- an arrow,
- the time and distance left,
- the first 17 characters of the instruction.

**When it sends:**
- It needs notification access. The button opens Android's access page for Jupiter IQ.
- Only Google Maps' navigation notification is read (package `com.google.android.apps.maps`, category `navigation`). Every other notification is ignored, and nothing is read while the switch is off.
- Frames go out only while monitoring and the status heartbeat are on and the scooter is connected. They share the heartbeat's write chain, so there is one Bluetooth write at a time.
- Rhythm: the `5A 4E` + `5B 4F` pair once a second, 300 ms apart, between heartbeats.
- **Arrival:** `5B 63 "REACHED"`, then the clearing pair 8 s later.
- **Stopping early:** the clearing pair straight away.
- **Silence:** navigation counts as ended after 5 minutes with no update from Maps.
- **No distance:** Maps' title has none for "Head toward …" before the first GPS heading, or for "Rerouting…". Such an instruction is shown (as 0 m) only when no turn is showing yet. So the start of a route appears at once, and a reroute leaves the last turn on the cluster until Maps gives the next one.

**On the Navigate screen:**
- The card shows the switch's state and what is missing, if anything (access, heartbeat, monitoring). While a turn is being sent, it shows that turn.
- New advice under the destination box: use a specific place, because a general search like "petrol pump" opens a list in Maps instead of directions.

**Backups** carry the switch, and JSON exports record it (`cluster_navigation_5A4E_5B4F_5B63`).

## Arrows

| Maps instruction contains | Arrow sent | Checked on the cluster |
|---|---|---|
| "arriv", "destination", "will be on the" | 8 | yes (TVS Connect capture) |
| "left" | 0 | yes |
| "right" | 3 | yes |
| "U-turn" | 73 | no |
| anything else ("Continue", "Head", roundabouts) | 7 | no |

Slight, sharp and keep-left/right instructions get the plain left or right arrow. Only English instructions are recognised. In another language the arrow falls back to 7, while the text and distances still work.

## Code

- **New `ClusterNavigator`** (no Android types):
  - parses Maps' title, sub-text and progress;
  - builds the frames byte-for-byte as captured;
  - schedules pairs, arrival and clearing.
- **New `MapsNavigationListener`** (`NotificationListenerService`) feeds `ClusterNavigator.SHARED`.
- **`BleManager`:**
  - new preference `cluster_navigation_enabled`;
  - with it on, the heartbeat's write chain wakes every 300 ms while navigation frames are due, writes one frame per slot, and still sends the heartbeat once a second;
  - with it off, the chain is unchanged.
  - Navigation writes are recorded in the raw capture as `navigation-N` operations, and the first one is logged as `BLE_CLUSTER_NAVIGATION`.
- **Manifest** declares the listener, protected by `BIND_NOTIFICATION_LISTENER_SERVICE`.
- **Tests:** 8 new unit tests (`ClusterNavigatorTest`). They check the frames against the capture ride's bytes, Maps' notification text, clock formats, arrows, the send/arrive/clear sequence, staleness, instructions without a distance, and UTF-8 cutting.

## Verification

- 85/85 JVM tests pass. Android lint: 0 errors, warnings unchanged (42 SetTextI18n, 1 ViewConstructor).
- Installed by USB on 6 December 2026 over v0.15.0 (laptop backup `outputs/backups/jupiter-iq-20261206-155922.db`; reinstalled with the export field after another backup).
- **On the phone, 6 December, with Google Maps navigating:** the switch was turned on and notification access granted.
  - Maps started on "Head toward …" with no distance, which led to the no-distance handling above.
  - With the fix installed, the Navigate card showed "Sending: 120 m · Turn right onto …" from Maps' live notification.
  - After Maps was closed, the card went back to "On" with nothing to send.
  - Monitoring was off, so nothing was written to the scooter.
- **Not yet checked:**
  - the cluster showing the frames on a ride;
  - the arrows for 7 and 73.
