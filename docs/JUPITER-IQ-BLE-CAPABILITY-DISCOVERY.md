
## 8A. Complete Bluetooth Telemetry Capability Discovery

### Objective

Establish a comprehensive understanding of every piece of information
the TVS Jupiter 125 SmartXonnect can provide through Bluetooth.

The investigation must not be limited to restoring speed, odometer,
fuel level or mileage readings.

The objective is to discover the complete vehicle telemetry capability
of the scooter and determine how it can be utilised to improve
Jupiter IQ.

Native telemetry restoration should be treated as a P0 development
priority, alongside GPS tracking reliability.

### 8A.1. Current Understanding

The following information represents historical discoveries and
candidate mappings. It is not a fully verified protocol specification.

| Telemetry | Frame | Current understanding |
|---|---|---|
| Odometer | 5A 10 | Strong decoding candidate |
| Trip A | 5A 10 | Possible; distinction from lifetime odometer unresolved |
| Live speed | 5A 10 | Candidate byte identified |
| Engine RPM | 5A 10 | Candidate bytes identified |
| Average fuel economy | 5A 19 | Strong decoding candidate |
| Distance to empty | 5A 19 | Strong decoding candidate |
| Fuel level | Unknown | Encoding unresolved |
| Instantaneous fuel economy | Unknown | Encoding unresolved |
| Engine temperature | Unknown | Availability unverified |
| Engine and injection data | 5A 18 | Candidate frame identified |
| Diagnostic information | 5A 11 | Candidate frame identified |
| Calibration information | 5A 37 | Static-analysis candidate |
| Acknowledgement | 5A 54 | Static-analysis candidate |
| Scooter identification | 5A 7D | Historical candidate |
| Device identification | 5B 42 | Historical candidate |
| Mobile status | 5B 4A | Outgoing packet used in historical active experiments |

All mappings must be validated against the original captures and
official application implementation before being treated as confirmed.

### 8A.2. Historical Candidate Byte Mappings

#### Speedometer and distance frame

Previously reported packet:

```hex
5A 10 00 00 2E DA 43 00 00 00
00 42 30 00 00 02 31 00 00 FF
```

Candidate distance decoding:

- Frame identifier: 5A 10
- Byte offsets: 4 and 5, zero-based
- Candidate data type: unsigned 16-bit integer
- Byte order: big-endian
- Scaling factor: 0.1
- Unit: kilometres

```text
0x2EDA = 11994
11994 / 10 = 1199.4 km
```

The decoded value matched the reported physical dashboard Trip A
reading of 1199.4 km.

The official application also reportedly displayed 1199.4 km as
its odometer reading.

It remains necessary to establish whether this field represents:

- Lifetime odometer.
- Trip A.
- A separate cumulative distance counter.
- A partial field within a larger distance representation.

If the candidate unsigned 16-bit interpretation is correct, its
maximum representable distance would be 6553.5 km.

Therefore, investigate whether additional bytes, rollover handling
or another frame are required to represent lifetime distances
beyond this value.

Other historical candidates:

| Field | Zero-based offset | Status |
|---|---|---|
| Speed | 2 | Unverified |
| RPM | 17–18 | Unverified |

#### Fuel economy and range frame

Previously reported packet:

```hex
5A 19 00 00 00 02 00 00 25 00
00 00 2A 00 00 00 00 00 00 FF
```

| Field | Zero-based offset | Candidate value |
|---|---|---|
| Average fuel economy | 8 | 37 km/l |
| Distance to empty | 12 | 42 km |

These values matched the reported dashboard readings during the
corresponding historical session.

The complete field widths, scaling factors and packet semantics
remain subject to verification.

### 8A.3. Additional Telemetry Capability Investigation

Investigate whether the scooter exposes any of the following
information through Bluetooth.

These are discovery targets, not claims of supported capabilities.

#### Vehicle movement and distance

- Lifetime odometer.
- Trip A distance.
- Trip B distance.
- Current vehicle speed.
- Maximum speed.
- Average speed.
- Wheel speed.
- Cumulative distance counter.
- Ride duration.
- Moving duration.
- Stationary duration.

#### Engine information

- Engine RPM.
- Engine running status.
- Ignition status.
- Engine temperature.
- Engine runtime.
- Throttle position.
- Engine load.
- Fuel injection information.
- Idle status.
- Engine start and stop events.
- Automatic start-stop system status.

#### Fuel information

- Fuel gauge level.
- Fuel percentage.
- Remaining fuel volume.
- Low-fuel warning.
- Reserve fuel status.
- Distance to empty.
- Instantaneous fuel economy.
- Average fuel economy.
- Trip-specific fuel economy.
- Cumulative fuel consumption.
- Fuel consumption rate.
- Refuelling detection.

#### Electrical and battery information

- Vehicle battery voltage.
- Battery health indicators.
- Low-voltage warnings.
- Charging system status.
- Electrical system faults.

#### Vehicle state and safety information

- Side-stand status.
- Ignition state.
- Brake status.
- Indicator status.
- High-beam status.
- Overspeed status.
- Instrument cluster warning flags.
- Engine malfunction indicator.
- Vehicle stationary status.

#### Maintenance and diagnostics

- Diagnostic trouble codes.
- Active fault codes.
- Historical fault codes.
- Service reminder status.
- Distance until next service.
- Engine operating hours.
- Sensor malfunction indicators.
- Vehicle health information.

#### Vehicle identification and configuration

- Vehicle model identifier.
- Instrument cluster identifier.
- Firmware version.
- Hardware version.
- Protocol version.
- Vehicle serial number.
- Supported feature flags.
- Cluster configuration.
- Measurement unit configuration.

#### Instrument cluster and navigation

- Supported navigation pictograms.
- Distance to next manoeuvre.
- Navigation ETA.
- Navigation status.
- Supported text fields.
- Display capabilities.
- Cluster time and date.
- Incoming call indication.
- Notification indication.
- Phone connection status.

Distinguish vehicle-originated telemetry from phone-originated
information and commands.

The presence of a feature in the official TVS Connect application
does not establish that it is supported by this particular scooter.

### 8A.4. Priority Reverse-Engineering Targets

Inspect all Jupiter-specific protocol classes, including their
constructors, parent classes, inherited fields and parsing methods.

Primary classes:

```text
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter1
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter2
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter3
com.tvs.bike.core.protocol.jupiter.JupiterSpeedOMeter4
com.tvs.bike.core.protocol.jupiter.JupiterFrameIdentifier
com.tvs.bike.core.protocol.jupiter.JupiterCalibrationResponse
com.tvs.bike.core.bikes.JupiterBLEConnectionConfig
```

Data reception and processing:

```text
JupiterClusterDataReceiver
JupiterBleService
BleEngine
BluetoothPeripheral
BluetoothCentralManager
```

Outgoing communication:

```text
JupiterMobileToCluster
BlePacketsProvider
```

Priority methods:

```text
JupiterBleService.sendInitialDataPacket()
JupiterMobileToCluster.sendMobileData()
BlePacketsProvider.sendJupiterMobileData()
BleEngine.writeCharacteristicToCentral()
```

Search for additional Jupiter-specific classes and shared protocol
classes that are not yet listed in the master context.

Do not assume that the four speedometer classes contain all
available telemetry.

Inspect:

- Constructors.
- Superclass constructors.
- Inherited fields.
- Byte-array parsing methods.
- Bitwise operations.
- Integer conversions.
- Scaling calculations.
- Enumerations.
- Packet dispatch logic.
- Frame identifiers.
- Database entities.
- Ride aggregation logic.
- UI data bindings.
- Feature flags.
- Variant-specific conditions.
- Native library calls, if applicable.

Getter methods alone may not reveal the actual wire format.

### 8A.5. Existing Research Assets

Reuse the existing research assets before conducting additional
physical scooter experiments.

Priority files:

```text
jupiter-v05-source.tar.gz
jupiter-1795768355059.csv
jupiter-1795772101858.csv
jupiter-ble-v3.tar.gz
jupiter-protocol.tar.gz
jupiter-analysis.tar.gz
jupiter-runtime.tar.gz
tvs-official-diagnostics.tar.gz
jupiter-linux-*.tar.gz
```

Official APK assets:

```text
~/jupiter-iq/apks/base.apk
~/jupiter-iq/apks/split_config.arm64_v8a.apk
~/jupiter-iq/apks/split_config.xxhdpi.apk
```

Existing decompiled sources:

```text
~/jupiter-iq/analysis/ble-v3/sources/
~/jupiter-iq/analysis/ble-v3/logs/
~/jupiter-iq/analysis/ble-v3/class-map.tsv
~/jupiter-iq/analysis/ble-v3/ble-methods.txt
```

Existing Linux Bluetooth research:

```text
~/jupiter-iq/linux-ble/
```

Verify that these files and directories still exist.

Do not request another APK extraction or scooter visit if the
required information can be recovered from existing assets.

### 8A.6. Complete Protocol Specification

Create and maintain a machine-readable and human-readable
specification for every discovered packet.

Each packet specification should contain:

| Property | Description |
|---|---|
| Frame identifier | Packet header or identifier |
| Direction | Scooter to phone or phone to scooter |
| Packet length | Fixed or variable |
| Protocol variant | Supported scooter or cluster variant |
| Transmission trigger | Periodic, event-based or request-based |
| Transmission frequency | Observed interval or rate |
| Characteristic UUID | BLE characteristic used |
| Write type | Where applicable |
| Initialization dependency | Required communication state |
| Security dependency | Bonding or authentication requirements |
| Checksum | Algorithm and location, if applicable |
| Terminator | Packet termination format |
| Source evidence | APK class, capture or source file |
| Verification status | Current evidence classification |

For every field within each packet, document:

| Property | Description |
|---|---|
| Field name | Meaning of the value |
| Frame identifier | Parent packet |
| Byte offset | Zero-based starting position |
| Field length | Number of bytes or bits |
| Bit mask | For packed status fields |
| Bit shift | For packed status fields |
| Data type | Integer, float, boolean, enumeration or other |
| Signedness | Signed or unsigned |
| Byte order | Big-endian or little-endian |
| Scaling factor | Conversion from raw value |
| Offset correction | Additional conversion offset |
| Unit | km, km/h, RPM, volts, litres, etc. |
| Valid range | Expected physical or protocol range |
| Invalid values | Sentinel or unavailable values |
| Reset behaviour | Ignition, trip reset or other conditions |
| Rollover behaviour | Counter overflow handling |
| Update frequency | Expected refresh rate |
| Evidence | Original supporting source |
| Confidence | Verification classification |

Do not assign meanings to unknown bytes solely because their
values appear plausible.

Preserve unidentified bytes for future analysis.

### 8A.7. Evidence and Verification Classification

Every telemetry field must have an explicit verification status.

Use the following classifications:

1. UNKNOWN
   - No reliable interpretation established.

2. CANDIDATE
   - Interpretation inferred from packet behaviour or values.

3. STATIC_ANALYSIS_SUPPORTED
   - Interpretation supported by official APK parsing logic.

4. CAPTURE_SUPPORTED
   - Interpretation supported by original Bluetooth captures.

5. DASHBOARD_CORRELATED
   - Decoded value matches a corresponding physical dashboard
     or official application reading.

6. VERIFIED
   - Field interpretation is supported by sufficient independent
     evidence and repeatable validation.

7. VARIANT_DEPENDENT
   - Availability or interpretation depends on scooter model,
     cluster hardware or firmware.

8. UNSUPPORTED
   - Sufficient evidence establishes that the feature is not
     supported by the target hardware or protocol.

9. CONFLICTING_EVIDENCE
   - Available sources disagree and further investigation
     is required.

These classifications describe different evidence types and
should not be treated as a strictly linear progression.

A field may have multiple supporting evidence classifications.

Only verified fields should be presented as confirmed vehicle
telemetry in the production application.

### 8A.8. Restore the Historical v0.5 Telemetry Capability

The historical v0.5 application reportedly received substantial
native scooter telemetry after transmitting mobile status packets.

Reported results:

| Metric | Session 1 | Session 2 |
|---|---:|---:|
| Incoming packets | 398 | 1660 |
| Outgoing packets | 59 | 35 |
| Passive packets | 0 | 0 |
| Duration | 59.8 seconds | 29.58 seconds |

The current passive-only MVP has not reproduced this capability.

The highest-value investigation is to determine exactly what
v0.5 did differently.

Recover and document:

- Complete BLE connection sequence.
- Service discovery sequence.
- Local notification registration.
- Remote CCCD configuration.
- MTU negotiation.
- Bonding state.
- Characteristic write type.
- Exact outgoing packet bytes.
- Packet construction logic.
- Initialization packet sequence.
- Transmission frequency.
- Transmission timing.
- Response timing.
- Packet acknowledgements.
- Conditions that enable incoming telemetry.
- Conditions that stop incoming telemetry.

Investigate whether the outgoing 5B 4A packet acts as:

- A mobile status update.
- A heartbeat.
- A telemetry request.
- An initialization message.
- A communication keep-alive.
- A configuration message.
- A combination of these functions.

Do not assume the packet is harmless merely because it produced
incoming telemetry.

Inspect all outgoing fields for potential configuration or
setting-changing effects.

Historical reports suggest that the v0.5 implementation may
contain placeholder configuration values, including an overspeed
threshold. This must be verified from the actual source.

Do not blindly replay such values.

### 8A.9. Native Odometer as the Preferred Distance Source

Once verified, native scooter distance telemetry should become
the preferred source for physical ride-distance measurement.

GPS should remain responsible for:

- Geographic location.
- Route mapping.
- Route history.
- Geographic speed correlation.
- Supplementary distance calculation.
- Navigation.
- Independent validation.

Native distance telemetry could address several existing problems:

- GPS distance loss during signal outages.
- Screen-off GPS interruptions.
- Inaccurate distance caused by location filtering.
- Missing route segments.
- Manual Trip A calibration dependency.
- Distance drift during stationary periods.

Preferred calculation:

```text
Ride distance =
Verified ending distance counter
-
Verified starting distance counter
```

This calculation requires reliable starting and ending readings
from the same valid counter.

The implementation must account for:

- Counter rollover.
- Trip counter resets.
- Counter precision.
- Delayed telemetry.
- Missing initial readings.
- Missing final readings.
- BLE reconnection.
- Ignition changes.
- Stale telemetry.
- Counter discontinuities.
- Vehicle identification changes.
- Distance accumulated outside the detected ride.
- Multiple physical rides during an observation gap.

Do not automatically attribute an entire odometer difference to
a single ride when the physical ride boundaries are uncertain.

If native distance is unavailable or invalid, retain GPS-based
distance as a fallback.

Store both sources independently.

Suggested conceptual fields:

```text
gps_distance_m
native_distance_m
native_distance_start
native_distance_end
native_distance_counter_type
native_distance_confidence
native_distance_coverage
preferred_distance_m
preferred_distance_source
distance_discrepancy_m
```

These are proposed fields, not confirmed existing database columns.

Historical GPS distance records must not be overwritten silently.

### 8A.10. Telemetry-Driven Ride Intelligence

Investigate how verified native telemetry can improve automatic
ride initiation, completion and classification.

Potential signals:

| Signal | Potential application |
|---|---|
| Ignition on | Establish vehicle availability |
| Engine running | Detect active engine operation |
| Native speed | Detect physical movement |
| Odometer increment | Confirm vehicle movement |
| RPM | Distinguish engine operation from walking |
| Ignition off | Support ride completion |
| BLE disconnection | Supplement ride completion evidence |
| Fuel level change | Support refuelling detection |
| Engine runtime | Calculate usage and idling statistics |

These signals are conditional on actual hardware support and
successful protocol verification.

A BLE connection alone must not be interpreted as an active ride.

A BLE disconnection alone must not be interpreted as ignition off.

A stationary scooter with its engine running may represent idling
or a temporary traffic stop rather than ride completion.

GPS-based tracking must continue independently when BLE is
unavailable.

### 8A.11. Telemetry-Driven Fuel Intelligence

If the required fields are available and verified, use native
telemetry to improve:

- Real-world fuel economy.
- Fuel consumed per ride.
- Fuel consumed while idling.
- Cost per kilometre.
- Estimated remaining fuel.
- Estimated remaining range.
- Refuelling detection.
- Monthly fuel expenditure.
- Riding efficiency trends.

Do not derive exact remaining litres from dashboard fuel bars
without a verified conversion model.

Do not present dashboard-estimated range as a direct measurement
of remaining fuel volume.

Distinguish:

- Native measured values.
- Native scooter-estimated values.
- Jupiter IQ calculated values.
- Manually entered values.
- Photo-extracted values.
- Unavailable values.

### 8A.12. Telemetry Data Architecture

Maintain separate layers for:

1. Raw Bluetooth packet acquisition.
2. Packet identification.
3. Packet decoding.
4. Field validation.
5. Normalised telemetry.
6. Telemetry persistence.
7. Ride correlation.
8. Analytics.
9. User interface.

Suggested conceptual pipeline:

```text
BLE packet
    |
    v
Raw packet capture
    |
    v
Frame identification
    |
    v
Protocol-specific decoder
    |
    v
Field validation
    |
    v
Normalised vehicle telemetry
    |
    +--> Live dashboard
    |
    +--> Ride intelligence
    |
    +--> Distance calculation
    |
    +--> Fuel analytics
    |
    +--> Vehicle diagnostics
    |
    +--> Local persistence
```

Each normalised telemetry value should retain:

- Timestamp.
- Raw source frame.
- Decoded value.
- Measurement unit.
- Data source.
- Verification status.
- Freshness.
- Validity.
- Scooter or cluster identifier.
- Associated ride, where applicable.

Use configurable raw-packet retention to avoid excessive database
growth during normal daily usage.

Preserve sufficient raw evidence to investigate unknown fields
and decoder failures.

### 8A.13. Offline Testing and Decoder Validation

Before requesting additional scooter testing, create offline
regression tests using existing captures.

Required tests:

- Known packet identification.
- Valid packet decoding.
- Incorrect packet length.
- Unknown frame identifiers.
- Truncated packets.
- Invalid field values.
- Signed and unsigned conversions.
- Big-endian and little-endian conversions.
- Counter rollover.
- Counter reset.
- Duplicate packets.
- Stale telemetry.
- Out-of-order telemetry.
- Unsupported protocol variants.
- Missing telemetry fields.
- GPS and native distance disagreement.
- BLE disconnection and reconnection.

Use historical packet captures as regression fixtures.

A successful offline decoder test does not prove that the current
application can receive live telemetry from the scooter.

Live reception and decoding must be validated independently.

### 8A.14. Safety and Communication Boundaries

Jupiter IQ is intended to observe and analyse vehicle information,
not modify critical vehicle systems.

Do not implement undocumented operations that:

- Modify the scooter odometer.
- Reset vehicle distance counters without explicit user action.
- Modify firmware.
- Change engine behaviour.
- Change safety-related vehicle settings.
- Disable warning indicators.
- Alter diagnostic trouble codes.
- Modify calibration parameters.
- Interfere with normal instrument cluster operation.

Distinguish standard BLE subscription configuration from
proprietary vehicle commands.

Only introduce proprietary initialization or communication
messages after their semantics and potential side effects have
been adequately established.

Navigation and other supported cluster communication should
be investigated separately from telemetry acquisition.

### 8A.15. Required Research Deliverables

Produce and maintain the following artifacts:

```text
JUPITER-IQ-BLE-PROTOCOL-SPEC.md
JUPITER-IQ-TELEMETRY-CAPABILITIES.md
JUPITER-IQ-BLE-INITIALIZATION.md
JUPITER-IQ-TELEMETRY-EVIDENCE.md
jupiter-ble-packet-schema.json
jupiter-telemetry-field-mapping.json
```

These are proposed deliverables and do not currently represent
confirmed existing files.

The protocol specification should document:

- All discovered frame identifiers.
- Complete known packet structures.
- All known and candidate fields.
- Unknown fields.
- Incoming and outgoing communication.
- Initialization requirements.
- Supported hardware variants.
- Transmission frequency.
- Verification status.
- Original supporting evidence.
- Known limitations.

The capability document should distinguish:

- What the target scooter actually provides.
- What the official APK can parse.
- What has been observed in Bluetooth captures.
- What Jupiter IQ can currently decode.
- What Jupiter IQ can currently receive live.
- What remains unverified.
- What is unsupported.
- What is dependent on other scooter variants.

### 8A.16. Development Priority

P0 — Recover existing native telemetry capability.

- Inspect v0.5 source and original captures.
- Recover the initialization sequence.
- Establish outgoing packet semantics.
- Restore appropriate telemetry reception.
- Verify native distance decoding.

P0 — Complete offline protocol discovery.

- Inspect all Jupiter-specific protocol classes.
- Recover inherited parsing logic.
- Identify all supported fields.
- Produce the initial protocol specification.
- Build offline decoder regression tests.

P1 — Integrate verified native telemetry into the MVP.

- Native speed.
- Native distance.
- Fuel economy.
- Distance to empty.
- Fuel level, if supported.
- Engine and ignition state, if supported.

P1 — Improve hybrid ride intelligence.

- Native distance as preferred source when valid.
- GPS route tracking and fallback.
- Improved ride boundaries.
- Improved movement classification.
- Telemetry quality indicators.

P2 — Advanced vehicle intelligence.

- Fuel consumption analytics.
- Engine usage analytics.
- Battery health.
- Maintenance information.
- Vehicle diagnostics.
- Riding behaviour analytics.

P3 — Supported cluster integration.

- Navigation pictograms.
- Turn distance.
- ETA.
- Other verified display capabilities.

GPS reliability development must continue in parallel.

Do not delay the usable GPS-based MVP indefinitely while
reverse-engineering the complete proprietary protocol.

### 8A.17. Physical Testing Policy

Complete as much investigation as possible using:

- Existing APK files.
- Existing decompiled classes.
- Existing v0.5 source.
- Existing Bluetooth captures.
- Existing diagnostic exports.
- Existing dashboard photographs.
- Offline packet replay.
- Automated decoder tests.

Only request additional physical testing when a specific
technical question cannot be resolved from existing evidence.

Where possible, consolidate multiple verification objectives
into one normal daily ride.

Avoid repeated diagnostic-only scooter visits.

### 8A.18. Final Objective

Jupiter IQ should eventually understand and utilise the maximum
verified telemetry capability of the TVS Jupiter 125 SmartXonnect.

The application should not remain limited to GPS-derived ride
statistics if the scooter itself provides more accurate and
useful information.

The intended final architecture is a hybrid vehicle intelligence
platform combining:

- Native scooter telemetry.
- GPS location and route information.
- Automatic ride intelligence.
- Fuel management.
- Historical analytics.
- Vehicle health information.
- Navigation.
- Local-first data ownership.

Every feature must be grounded in verified hardware capabilities,
reliable protocol understanding and appropriate communication
behaviour.

Unknown telemetry capabilities must remain explicitly unknown
until sufficient evidence is available.
