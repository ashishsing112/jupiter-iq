# Jupiter IQ BLE Protocol Evidence Register

## Verified transport facts

- Vehicle service: `5456534D-5647-5341-5342-454E544F5251`
- Observed notification candidate: `00005354-0000-1000-8000-00805f9b34fb`
- Legacy outgoing characteristic: `00005352-0000-1000-8000-00805f9b34fb`
- Standard CCCD: `00002902-0000-1000-8000-00805f9b34fb`

These UUIDs came from prior source inspection and v0.5 experiments. The v0.7 recorder inventories the actual live GATT database again for every session.

## Frame evidence

| Frame | Current status | Evidence |
|---|---|---|
| `5A 10` | Candidate family | Present in earlier captures. Bytes 4–5 big-endian divided by 10 produced 1199.4 km, matching one photographed dashboard reading. Lifetime odometer versus Trip A is not yet verified. |
| `5A 11`, `5A 18`, `5A 19`, `5A 37`, `5A 54` | Candidate families | Seen or named during earlier experiments; fields are not independently verified. |
| `5B 4A` | Outgoing phone-status packet; layout established from TVS Connect source | `BlePacketsProvider.sendJupiterMobileData()`: `5B 4A`, signal/battery, overspeed limit (default 120), temperature+40, 0, hh, mm, ss, AM/PM, missed calls, network type, day, month, yy, 0, voice assist, find-my-vehicle, 0 pad, `FF`. The v0.5 packet equals TVS Connect's no-data default. Sent only when the user enables the v0.7.1 status heartbeat. |

## Decoder policy

- `5A 10` odometer output is stored and displayed only as provisional evidence until repeat start/end comparisons agree with the physical dashboard.
- Unknown frames are never discarded.
- A decoder version must be recorded alongside derived values.
- Decoder failure cannot alter or delete raw bytes.
- Historical outgoing records may be decoded offline but are never replayed. The v0.7.1 heartbeat builds fresh packets from the TVS Connect layout instead.

## Verification needed

1. Receive live notifications in v0.7.
2. Record dashboard odometer immediately before and after an ordinary ride.
3. Compare each `5A 10` candidate series with the dashboard delta and GPS route.
4. Determine whether the value is lifetime odometer, Trip A or another counter.
5. Promote the mapping only after repeatable agreement across multiple sessions.
