# Jupiter IQ v0.30.0 Tab icons

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 60  
Database schema: 8 (unchanged)

## What changed

The tab bar uses icons instead of words: Home (house), Rides (a scooter, as the rider asked), Stats (bar chart), Navigate (arrow) and More (three dots).

- **The selected tab is wider and shows its word beside its icon,** such as "Rides", so the bar stays clean and still says where you are. This is option C of the three sketched for the rider.
- **Switching tabs** slides the highlight from the tab you left to the one you picked, widening as it goes and changing colours as it passes.
- **Accessibility:** each tab carries its name as a content description, for TalkBack.
- **Text-only bars:** Home's Today / Week / Month and Stats' Week / Month / All time switches are the same control without icons, and haven't changed.

The icons are Google's Material Symbols Outlined ("home", "moped", "bar_chart", "navigation", "more_horiz"), Apache 2.0. They are vector drawables of 0.5–0.9 KB each, tinted in code, so they follow the light and dark themes. No library was added. See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## Verification

- 117/117 JVM tests. Lint: 0 errors.
- Installed by USB. Checked the bar on all five tabs in dark, and More and Rides in light.
- A screen recording of Home to Navigate showed the highlight sliding and widening frame by frame.
- Appearance left on System afterwards.
