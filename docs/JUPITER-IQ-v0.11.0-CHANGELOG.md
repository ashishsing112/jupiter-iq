# Jupiter IQ v0.11.0 Backup

Build date: 3 December 2026  
Package: `com.jupiteriq.app`  
Version code: 25  
Database schema: 7 (unchanged)

## Why

Ride data could only be backed up or restored with the laptop and adb, and the app was signed with a key that existed only in this laptop's `~/.android/`. Losing the laptop would have meant no build could ever update the app again without uninstalling it and deleting its data. This is the first step of the roadmap's release phase (Phase E).

## What changed

- **Back up data** (dashboard) saves the whole database as one `.db` file wherever you choose. It uses `VACUUM INTO`, so the copy is consistent even while a ride records.
- **Restore backup** (dashboard) replaces all data on the phone with a chosen backup:
  - Monitoring must be off, so the service is not writing during the restore.
  - The file is copied aside and checked first: it must contain the Jupiter IQ tables, pass `PRAGMA quick_check` and not come from a newer schema.
  - A confirmation shows what the backup and the phone each hold (rides, date range, fuel records).
  - Older backups are upgraded to the current schema with the app's own upgrade code, then every table is replaced in one transaction. If anything fails, nothing changes.
  - The data from before the restore is kept inside the app as `before-restore.db`, replaced at the next restore.
- **Permanent signing key.** The existing key was kept, so the update installs in place with no data migration. It is copied to `~/.config/jupiter-iq/signing.keystore`, and debug and release builds are both signed with it. The build stops if the key is missing instead of quietly signing with a new one. `scripts/install.sh` checks the APK's certificate before touching the phone.

## Decisions

- **The current key was kept instead of making a new one** (the user's choice). A new key would have needed one uninstall and a restore. The kept key uses the public Android debug passwords and a "CN=Android Debug" certificate, so it is not suitable for the Play Store. It is fine for sideloading, and switching later is possible now that restore exists.
- **Day-to-day installs stay debug builds.** A release build is signed with the same key and would install over them, but it is not debuggable, so the laptop tools that read the database with `run-as` would stop working.

## Code

- New `BackupManager`: snapshot, stage, inspect, restore, and the pure `problem`, `describe` and `fileName` helpers.
- `RideDatabase`: `SCHEMA_VERSION` is visible to the package, and a second constructor opens a database at a given path, used to upgrade a staged backup.
- 4 new unit tests in `BackupManagerTest`.

## Verification

- 55/55 JVM tests pass. Android lint: 0 errors, 16 warnings.
- A build with the key path pointing to a missing file fails with the restore-the-key message. Debug and release APKs both carry certificate SHA-256 `c30a8b1bc16bb54c2fbcf60366f3f1206abfd1b7259f2ab9e1e2fad11503834a`.
- Installed by USB on 3 December 2026 over v0.10.0 (laptop backup `outputs/backups/jupiter-iq-20261203-102051.db`).
- On the phone, **Back up data** saved `Download/jupiter-iq-backup-20261203-1021.db` (52.6 MB, "16 rides (27 Nov – 3 Dec 2026), 1 fuel record"). Pulled to the laptop, it passed `integrity_check`, and all 14 tables had the same row counts as a fresh adb copy, with `rides` and `fuel_records` identical row for row.
- **Restore backup** with that file showed the confirmation, completed, removed its staging files and kept `before-restore.db`. Afterwards all 14 tables matched the backup row for row, and ride history showed the same totals.
- Not tested on the phone: refusing a damaged or non-backup file, refusing while monitoring is on, and restoring an older-schema backup. The refusal rules are covered by unit tests.
