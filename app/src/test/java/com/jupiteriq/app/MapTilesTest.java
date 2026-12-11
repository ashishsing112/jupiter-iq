package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class MapTilesTest {
    @Test public void tileCoordinatesRoundTrip() {
        // India Gate, New Delhi: a public landmark, not a recorded ride.
        double lat = 28.6129, lon = 77.2295;
        for (int z = 3; z <= 19; z++) {
            assertEquals(lon, MapTiles.lon(MapTiles.tileX(lon, z), z), 1e-9);
            assertEquals(lat, MapTiles.lat(MapTiles.tileY(lat, z), z), 1e-9);
        }
        assertEquals("the world is two tiles wide at zoom 1", 1.0, MapTiles.tileX(0, 1), 1e-12);
        assertEquals(1.0, MapTiles.tileY(0, 1), 1e-12);
        // Worked out separately with the asinh form of the Mercator formula: zoom 15 tile 23413/13664.
        assertEquals(23413, (int) Math.floor(MapTiles.tileX(lon, 15)));
        assertEquals(13664, (int) Math.floor(MapTiles.tileY(lat, 15)));
    }

    @Test public void zoomMatchesTheMapScale() {
        // 1 km across 1000 px on a 2.625x screen in Delhi: ~2.6 m per tile pixel, zoom 16.
        assertEquals(16, MapTiles.zoomFor(1000, 28.5, 2.625));
        assertEquals("zooming in twice as far is one level more", 17, MapTiles.zoomFor(2000, 28.5, 2.625));
        assertEquals(MapTiles.MIN_ZOOM, MapTiles.zoomFor(0.001, 28.5, 2.625));
        assertEquals(MapTiles.MAX_ZOOM, MapTiles.zoomFor(1e9, 28.5, 2.625));
    }
}
