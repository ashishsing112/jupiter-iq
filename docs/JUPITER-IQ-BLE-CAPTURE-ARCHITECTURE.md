# Jupiter IQ BLE Capture Architecture

## Data path

`Android BLE callback → immutable payload copy → background capture queue → SQLite raw packet → optional decoder → compatibility telemetry`

Raw preservation is independent of decoder success. An unknown, empty, short or malformed payload is still a valid capture record.

## Schema 5

- `ble_connection_sessions`: one row per connection attempt or historical import.
- `ble_gatt_inventory`: structured service, characteristic and descriptor discovery.
- `ble_connection_events`: connection states, discovery results, descriptor results and import events.
- `ble_raw_packets`: exact payload BLOB plus hex representation, wall time, monotonic time, direction, UUID context, sequence, operation ID and processing metadata.
- `ble_frame_statistics`: per-session counts by direction, frame prefix and length.
- `ble_decoded_values`: versioned evidence records for future decoders.
- `dashboard_observations`: ground-truth scaffold for odometer, speed, fuel and other user observations.

Existing ride, GPS, fuel, diagnostic and Trip A tables remain intact.

## Visibility limit

“Universal” means every payload exposed to this Android application through its callbacks. Android does not expose every controller/link-layer packet or traffic belonging to another app. The recorder must not be described as a radio sniffer.

## Ordering and performance

Callbacks clone payload bytes immediately and hand storage work to a dedicated background thread. Sequence numbers preserve callback order within each connection session. SQLite transactions atomically add the raw packet, session counters and frame statistics.

## Safety

Live subscription is limited to the verified telemetry characteristic. The recorder records the standard CCCD write as an outgoing operation. No proprietary characteristic write is implemented. Offline replay means decoding stored bytes only; it never invokes Bluetooth APIs.

## Current boundary

This release establishes Phase 1 capture infrastructure, basic Phase 3 browsing and Phase 5 import/decoder foundations. Byte-change heatmaps, automatic GPS-correlation scoring, configurable field mappings and research ZIP bundles remain later work after live notification reception is restored and measured.
