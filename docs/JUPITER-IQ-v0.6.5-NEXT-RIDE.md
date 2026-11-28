# v0.6.5 next-ride validation

## Before the ride

1. Connect the phone to the laptop and run `./install-jupiter-iq-v065.sh` from this folder.
2. Open Jupiter IQ and confirm the heading says `0.6.5 RELIABILITY ALPHA`.
3. Open **Battery and background settings** and allow unrestricted background use for Jupiter IQ. Turn Android Power saving off for this validation ride.
4. Keep phone Location and Bluetooth on. TVS Connect is not required.
5. Open **Trip A distance check**, enter the current dashboard Trip A reading, and save the start reading.
6. Return to the dashboard and select **Enable ride monitoring**. The phone screen may then be locked.

## Ride

- Use the scooter normally for approximately 15–25 minutes or 4–8 km.
- Normal traffic stops are useful; no diagnostic-only route is required.
- Do not manually stop monitoring during the ride.

## At the destination

1. Switch the engine off and leave the phone stationary.
2. Allow up to three minutes for automatic completion. A healthy BLE-disconnect/stationary ending should normally close sooner.
3. Open Ride History and confirm the ride appears without manually stopping monitoring.
4. Enter the final Trip A reading in **Trip A distance check**.
5. Take a dashboard photograph as backup.
6. Export all data as JSON.

## What will be checked

- Dashboard distance versus GPS distance.
- GPS coverage percentage and outage duration.
- Moving time versus total session time.
- Automatic termination reason and confidence.
- Screen-off/background GPS continuity.
- Service recovery events and rejected-location reasons.
- BLE characteristic properties and the exact CCCD result.

Do not clear app data or uninstall the app; the update and installer use an in-place upgrade to preserve history.
