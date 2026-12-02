package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public class RouteGeometryTest {
    private static RouteGeometry route(long[] t, double[] lat, double[] lon) {
        return new RouteGeometry(t, lat, lon, new float[t.length]);
    }

    @Test public void projectsToKilometresAroundTheCentre() {
        // 0.01° apart at Delhi's latitude: 1.106 km north-south, 0.977 km east-west.
        RouteGeometry r = route(new long[]{0, 2000}, new double[]{28.65, 28.66}, new double[]{77.19, 77.20});
        assertEquals(1.106, r.maxY - r.minY, 0.001);
        assertEquals(0.977, r.maxX - r.minX, 0.001);
        assertEquals(0, (r.minX + r.maxX) / 2, 1e-9);
    }

    @Test public void recordingGapsSplitTheRouteInsteadOfJoiningIt() {
        long[] t = {0, 2_000, 4_000, 64_000, 66_000, 68_000};
        double[] lat = {28.650, 28.6501, 28.6502, 28.6503, 28.6504, 28.6600};
        double[] lon = new double[6];
        java.util.Arrays.fill(lon, 77.19);
        List<int[]> s = route(t, lat, lon).segments();
        assertEquals(3, s.size());
        assertArrayEquals(new int[]{0, 2}, s.get(0)); // then 60 s without fixes
        assertArrayEquals(new int[]{3, 4}, s.get(1)); // then a 1 km jump in 2 s
        assertArrayEquals(new int[]{5, 5}, s.get(2));
    }

    @Test public void emptyRouteHasNoSegments() {
        assertTrue(route(new long[0], new double[0], new double[0]).segments().isEmpty());
    }

    @Test public void speedBandsAndScaleBar() {
        assertEquals(0, RouteGeometry.speedBand(19.9f));
        assertEquals(1, RouteGeometry.speedBand(20f));
        assertEquals(3, RouteGeometry.speedBand(73f));
        assertEquals(0.5, RouteGeometry.scaleBarKm(0.7), 0);
        assertEquals(2, RouteGeometry.scaleBarKm(4.9), 0);
        assertEquals(0.05, RouteGeometry.scaleBarKm(0.01), 0);
    }
}
