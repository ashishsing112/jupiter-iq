# Jupiter IQ v0.7.1 Next Ordinary Ride

One normal 15–30 minute ride is enough.

Before leaving:

1. Connect the phone by USB, unlock it and run `scripts/install.sh --build` from the repository root. The script backs up the database to `outputs/backups/` first.
2. Confirm the heading says **0.7.1 TELEMETRY ALPHA**.
3. Open **Bluetooth intelligence → Status heartbeat**. Check the overspeed limit (keep 120 unless you set an alert in TVS Connect), then tap **Turn on**.
4. Enable ride monitoring. Keep TVS Connect closed.
5. Optional: photograph the odometer and Trip A.

During the ride: ride normally.

After arriving:

1. Switch off the scooter and wait about two minutes.
2. Open **Bluetooth intelligence → Frame families**. Success looks like `RX 5A 10` and `RX 5A 18` rows alongside `TX 5B 4A`.
3. Optional: photograph the odometer and Trip A again.
4. Reconnect USB so the database can be collected.

If no `RX 5A` frames appear, the session events (`STATUS_HEARTBEAT_*`, `STATUS_WRITE_*`) show whether the writes were sent and acknowledged. Turn the heartbeat off if the cluster shows anything unexpected.
