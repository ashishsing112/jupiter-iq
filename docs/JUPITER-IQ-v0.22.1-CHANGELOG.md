# Jupiter IQ v0.22.1 Sliding tabs

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 47  
Database schema: 8 (unchanged)

## Why

Opening screens played Android's full-width slide, which the rider found jarring. Every tab switch slid in from the right, even when moving to a tab on the left. The rider asked for cuts between screens, and for the motion to live in the tab bar instead: the highlight sliding toward the tab picked, in that direction.

## What changed

- **Screens change with a cut.** The theme sets `android:windowAnimationStyle` to none, and tab switches also call `overridePendingTransition(0, 0)`.
- **New `Segmented` tab row:** one pill behind the selected tab. When the selection moves, the pill slides from the old tab to the new one, left or right as the rider moved, in 260 ms, and the two labels trade colours as it passes.
- **Main tab bar:** each tab screen is opened with the tab it came from (`Ui.EXTRA_FROM_TAB`), so the new screen starts its pill there and slides it across. Together they read as one motion. Coming back to Home (an existing screen) rebuilds its bar and slides the same way.
- **Home's Today / Week / Month** uses the same sliding pill.

## Verification

- 103/103 JVM tests pass. Lint: 0 errors, 37 warnings.
- Installed by USB on 10 December 2026 (backups `outputs/backups/jupiter-iq-20261210-104618.db` and `-104947.db`).
- Checked on the phone:
  - A temporary log showed every slide's start and end. Home → More went right (0 → 708), More → History left (708 → 236), History → Navigate right (236 → 472), Navigate → Home left (472 → 0).
  - A screen recording of More → History, split into frames, shows one cut frame between the screens, then the pill gliding left from x 808 to 336 over about 30 frames with easing.
- **Not checked:** the Today / Week / Month slide.
