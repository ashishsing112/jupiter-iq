# Jupiter IQ v0.7.2 Import Names

Build date: 28 November 2026  
Package: `com.jupiteriq.app`  
Version code: 15  
Database schema: 5 (unchanged)

## What changed

- Imported v0.5 CSV sessions now record the picked file's name (for example `jupiter-1795768355059.csv`) as their source. Before, they recorded the file picker's internal document number. If no name is available, the old value is used.

## Phone state after installation (28 November 2026)

- Installed in place over v0.7.1. Backup: `outputs/backups/jupiter-iq-20261128-204012.db` (laptop only).
- The five v0.5 captures imported under v0.7.1 were relabelled from `651`–`655` to their file names. Each mapping was checked against the session's start time, which equals the timestamp in the file name. Backup before relabelling: `outputs/backups/jupiter-iq-before-relabel.db`.
- Imported captures: `jupiter-1795757309073 (1).csv` (0 packets), `jupiter-1795760765636.csv` (4), `jupiter-1795764740905.csv` (2), `jupiter-1795768355059.csv` (458), `jupiter-1795772101858.csv` (1,696). `jupiter-1795757309073.csv` was skipped because it is a prefix of the `(1)` file.
- The imports confirm the reported v0.5 results: no packets were received before the first `5B 4A` write in either active session, and the first reply arrived 50–66 ms after it.
- Status heartbeat on (120 km/h limit). Monitoring off.

## Verification

- 17/17 JVM tests pass. Android lint: 0 errors.
- The Bluetooth intelligence session list on the phone shows the file names.
