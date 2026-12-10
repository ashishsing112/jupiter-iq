# Jupiter IQ v0.29.0 Light theme (and v0.29.1)

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 58  
Database schema: 8 (unchanged)

## What's new

- **More → Settings → Appearance: System, Light or Dark.**
  - System (the default) follows the phone's light or dark mode.
  - The screen rebuilds at once when the choice changes.
  - Screens left open behind it rebuild when you return to them.
- **The light Mix:**
  - a pale grey ground (#F3F4F7) with white cards and near-black text;
  - the accents darkened so they read on white: teal #00876F, coral #E0482B, lime #548300, amber #A85F00;
  - fills (the lime milestone card, the coral streak, the teal turn band, the lime fuel tile) carry white text;
  - warnings are dark amber on cream;
  - the stopped-time ring keeps a brighter amber, since the text amber is too dull for a slice.
- **Maps:**
  - in light mode the route maps show OpenStreetMap's normal light tiles; the darkening filter is dark mode only;
  - route speed colours, the end dot and the scale bar darken to show on a light map;
  - the note under the map says "black: end" instead of "white: end".
- **Dialogs, buttons and system bars** follow the theme: light dialogs, white card buttons with a dark ripple, and dark status and navigation bar icons.

## How it works

- `Ui` holds both palettes. Its colours are set by `Ui.applyTheme` instead of being constants.
- Every screen now extends `ThemedActivity`. Before a screen builds its views, it:
  - applies the palette;
  - sets the matching window theme (`JupiterIQ` or `JupiterIQ.Light`);
  - sets the bar icons;
  - and later, if the choice has changed by the time the screen comes back, calls `recreate()`.
- Colours that had been frozen in static fields now come from methods:
  - the ring's slices;
  - the route speed bands;
  - the speed chart's lines.
- A few literal colours on Home now come from the palette: the status chip, the warning card and the milestone track.
- **Launch screen:** the launch theme (`JupiterIQ.Launch`) uses `launch_bg`, which `values-night` makes dark, so the window that shows while the app starts matches the phone's mode.

## Verification

- 117/117 JVM tests. Lint: 0 errors.
- Installed by USB.
- In Light, checked on the phone:
  - the tabs: Home, Rides, Stats, Navigate, More;
  - Settings, Detailed stats, Ride saved and Ride details (map, figures, charts);
  - Bluetooth intelligence and Fuel;
  - the Stop and exit dialog.
- Switched back to System (the phone is in dark mode). Home, Stats, More and Settings came back dark, as before.
- Not yet seen: the Riding screen in light, which needs a ride, and the phone switching mode on its own while the app is open.

## v0.29.1: streak card and figure rows aligned

Version code 59. Two layout problems the rider pointed out:

- **Ride streak card.** It was one sentence that started with the big number and carried on in small text: "11 · day riding streak · ride tomorrow to make it" wrapped and left "12" alone on a second line. Now the number sits beside two short lines: **day riding streak** in bold, and "Ride tomorrow to make it 12" (or "Ride today to keep it going") smaller and slightly faded. Neither line wraps.
- **Stats totals.** The figures under "ridden this week" each took a third of the card with no dividers, so a short "14" left a wide gap before "1h 50m" and the spacing looked uneven. Home's trip card has hairlines between its figures, which make the thirds read as columns. Both cards now share `Ui.figureRow`, the divided row, and `Ui.hairline`.
- Home said "trips" while Stats and the Rides tab said "rides". Home's trip card and its "Today · 3 rides" line now say rides.

Verified on the phone in dark and light: Home's trip card and streak, and Stats' totals. 117/117 tests, lint 0 errors.
