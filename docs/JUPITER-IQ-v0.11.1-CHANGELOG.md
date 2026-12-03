# Jupiter IQ v0.11.1 Backup settings

Build date: 3 December 2026  
Package: `com.jupiteriq.app`  
Version code: 26  
Database schema: 7 (unchanged)

## Why

A v0.11.0 backup restored every ride on a new phone but none of the app's settings. The status heartbeat is off by default, and without it the scooter sends no speed, odometer, range or economy, so a restored phone would quietly record GPS-only rides until someone remembered to turn it back on.

## What changed

- **Backups carry the settings** in an extra `backup_settings` table (file, key, type, value) inside the backup file:
  - status heartbeat and overspeed limit;
  - GPS mode and speed source;
  - scooter Bluetooth address (if ever changed from the built-in one);
  - a Trip A check in progress.
- **Restoring applies them.** A setting missing from the backup was at its default there, so it is reset to the default here. Settings are read before any data changes, so a bad settings row stops the restore with nothing changed.
- **Monitoring is never carried.** It stays off after a restore and is turned on by hand, once the new phone's permissions are granted.
- **Backups made with v0.11.0** have no settings. Restoring one replaces the data and leaves the phone's settings as they are; the confirmation says which case applies.
- The live database is not changed: the settings table exists only in backup files.

## Verification

- 57/57 JVM tests pass (2 new: settings encode and decode, and monitoring left out). Android lint: 0 errors, 16 warnings.
- On the phone (3 December 2026, installed over v0.11.0):
  - **Back up data** wrote `jupiter-iq-backup-20261203-1031.db` with `backup_settings` holding heartbeat on, limit 120 and speed source scooter.
  - With the heartbeat then turned off and GPS mode switched to "always on", restoring that backup turned the heartbeat back on and returned GPS mode to its default. Monitoring stayed off.
  - Restoring the older 10:21 backup (no settings) kept the phone's settings, and all 14 tables matched that backup row for row.
