# Jupiter IQ v0.22.0 OpenStreetMap under the routes

Build date: 10 December 2026  
Package: `com.jupiteriq.app`  
Version code: 46  
Database schema: 8 (unchanged)

## Why

Routes were drawn on a blank background. The rider wanted them on a real map that is accurate in India, and chose OpenStreetMap over Mappls and Google Maps: it needs no account, key or billing card, and is accurate at street level in Delhi. It shows the borders as they are on the ground rather than Survey of India's, which matters only when zoomed out to the whole country and only for a published app.

## What changed

- **Ride saved and ride details draw the route over OpenStreetMap's standard tiles**, darkened to match the app: inverted, hue turned back round so water stays blue and parks green, then dimmed. The route keeps its speed colours. The ride-details map still pans and pinch-zooms, and the tiles follow the zoom.
- **No new library.** `MapTiles` fetches tiles itself, so the app still has no third-party runtime code.
- **OpenStreetMap's tile policy is followed:**
  - only the tiles in view are requested, at most 64 per frame, never an area ahead of time;
  - each request names the app (`User-Agent: JupiterIQ/<version> …`);
  - tiles are cached on the phone for 30 days, and an old cached tile is used when offline;
  - every map shows "© OpenStreetMap contributors".
- **Privacy:** this adds the app's first `INTERNET` permission, used only for tiles. The tile server sees which map area is in view, never the rides or routes. Thumbnails on Home and History never request tiles. **More → Riding → "Maps under routes"** turns it off, and then nothing goes online. The About text in More says so.
- `RouteGeometry` keeps its centre (`lat0`, `lon0`) and converts between its km grid and latitude/longitude, so tiles can be placed by their corners.

## Tests

`MapTilesTest`:
- tile coordinates round-trip at every zoom;
- Saket at zoom 15 is tile 23411/13673, worked out separately;
- the zoom chosen matches the map's scale.

103/103 JVM tests pass. Lint: 0 errors, 37 warnings.

## Verification

- Installed by USB on 10 December 2026 (backup `outputs/backups/jupiter-iq-20261210-103245.db`).
- Checked from screenshots: on Ride saved for the rides of 9 December at 18:26 and 09:57, the routes lie on the mapped roads (NH148A, Chhattarpur), with the tiles darkened and the credit showing.
- Tapping the 09:57 bar on Ride saved opened that ride (v0.21.0).
- **Not checked:** the ride-details map while zooming, and maps offline with the cache.
