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
- **Not yet installed:** USB debugging dropped before the install. The motion has not been seen on the phone.
