# Jupiter IQ v0.14.0 Scooter picker

Build date: 3 December 2026  
Package: `com.jupiteriq.app`  
Version code: 29  
Database schema: 8 (unchanged)

## Why

Monitoring only ever looked for one scooter, `9A:3E:C9:64:E0:58`, written into the code. Any other Jupiter was ignored, and the app could not be moved to a different scooter without a rebuild.

## What changed

- **More → Choose scooter** opens a new screen:
  - It shows the address monitoring looks for, marked "the original scooter" when it is the built-in one.
  - **Scan for scooters** runs a 15-second open Bluetooth scan. Likely scooters come first: devices that advertise the TVS service, or whose name contains TVS, Jupiter, Ntorq or SmartXonnect. Other named devices follow, greyed, each sorted by signal. Unnamed devices that do not look like scooters are left out as noise, apart from the current scooter.
  - Each row shows the name, address, signal (strong / fair / weak), and whether it is paired or advertises the TVS service.
  - Tapping a row asks for confirmation, then saves it as the scooter. The dialog warns if the device does not look like a TVS scooter, says to accept pairing on the first connection, and says the readings have only been checked on the original scooter.
  - **Switch back to …** returns to the previous address.
- **The scan needs monitoring off,** because monitoring holds the connection to the current scooter and the scan could not see it. The screen asks for Nearby devices permission if it has not been granted.
- **One shared history:** rides, fuel and the Trip A check stay as they are, shared by every scooter.

## Code

- New `ScooterCandidates` (merging scan results, sorting, labels; no Android types) and `ScooterPickerActivity`.
- `BleManager.SERVICE`, `DEFAULT_ADDRESS` and the new `PREF_SCOOTER_ADDRESS` are package-visible; `BackupManager` uses the constant. The previous address is kept in `previous_scooter_address`, which backups do not carry.
- 4 new unit tests (`ScooterCandidatesTest`).

## Verification

- 73/73 JVM tests pass. Android lint: 0 errors; the new warnings are the usual hard-coded UI text (`SetTextI18n`).
- Installed by USB on 3 December 2026 over v0.13.0 (laptop backup `outputs/backups/jupiter-iq-20261203-125549.db`). On the phone:
  - More → Choose scooter opened and showed "Monitoring looks for 9A:3E:C9:64:E0:58 (the original scooter)."
  - With the phone's Bluetooth off, Scan answered "Bluetooth is off. Turn it on and scan again."
  - With Bluetooth on, three scans each listed 5–8 nearby named devices (fitness bands, earbuds, printers), merged and sorted by signal, and ended with the tap-to-choose message.
  - **Not yet checked:** the scooter in the list. It was switched on but out of range of the phone, which was tethered to the laptop: no advertisement from it arrived in any scan. The phone's Bluetooth log shows it advertises as `TVSNT0GES5291` (once `TVSHD0GES5291`), which the picker ranks as a likely scooter by its "TVS" name. It is not paired with the phone; the app connects to it without pairing.
