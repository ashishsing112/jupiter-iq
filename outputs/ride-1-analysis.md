# Jupiter IQ Ride 1 Analysis

Date: 27 November 2026 (IST)

## Outcome

The SQLite database passed `PRAGMA integrity_check`. The foreground service remained alive from 16:59:48 until it received a user STOP action at 17:27:54. Battery changed from 100% to 98% during that interval.

The ride was not recorded as one continuous journey, so v0.6.1 does not pass field validation yet.

## Recorded data

- 144 stored location points
- 177 total location callbacks at shutdown
- Two completed ride rows:
  - 56.1 m, 3 min 12 sec, maximum 9.8 km/h
  - 962.9 m, 6 min 13 sec, maximum 21.6 km/h
- 222 diagnostic events
- 16 successful BLE connections and service discoveries
- 0 BLE telemetry packets
- Longest observed location gap: approximately 7 min 27 sec
- Final ride row was closed because monitoring was manually stopped, not by the stationary timeout

## Findings

1. The foreground service and SQLite persistence worked and survived the trip until the explicit stop action.
2. The detector mixed GPS and low-quality network-provider fixes. Zero-speed network fixes could interrupt movement detection and poor fixes could disrupt distance continuity.
3. Screen-off location delivery included a long gap. The next build records GPS and network health separately and uses only GPS, or a tightly constrained network fallback, for movement and distance.
4. BLE repeatedly reached connection, service discovery, and passive notification subscription. v0.6.1 disconnected when the CCCD callback was not successful, whereas the working v0.5 implementation continued listening. This regression explains the repeated reconnect loop and zero packets.
5. Automatic end-of-ride behavior was not evaluated because the app received STOP at 17:27:54.

## v0.6.2 corrections

- GPS-only ride detection while GPS is available
- Network locations ignored unless GPS has been absent for 30 seconds and the network fix contains speed with accuracy of 30 m or better
- Poor fixes no longer replace the last accepted route point
- GPS and network fix counts logged separately
- Power-saving state included in health records
- CCCD callback failures no longer terminate the BLE link, matching v0.5's continue-listening behavior
- App reopening restores monitoring automatically when the persisted monitoring state is enabled
- Stop preference is updated before the service stop request to prevent duplicate stale STOP starts

No scooter control or setting-changing writes were added.
