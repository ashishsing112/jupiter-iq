package com.jupiteriq.app;

import java.util.ArrayList;
import java.util.List;

/**
 * A ride's recorded GPS points, projected to kilometres around their centre. Where points are missing the
 * route is split rather than joined with a straight line, so no road is drawn that was not recorded.
 */
public final class RouteGeometry {
    /** Fixes arrive every 2 s while riding; a longer silence is a gap in the recording. */
    static final long MAX_GAP_MS = 30_000L;
    static final double MAX_JUMP_KM = 0.5;
    private static final double KM_PER_DEG_LAT = 110.574, KM_PER_DEG_LON_AT_EQUATOR = 111.320;

    public final long[] timeMs;
    public final float[] speedKmh;
    /** East and north of the route's centre, in km. */
    public final double[] x, y;
    public final double minX, maxX, minY, maxY;
    /** The centre the km are measured from, so a map can be laid under the route. */
    public final double lat0, lon0, kmPerDegLon;

    public RouteGeometry(long[] timeMs, double[] lat, double[] lon, float[] speedKmh) {
        this.timeMs = timeMs; this.speedKmh = speedKmh;
        int n = timeMs.length; x = new double[n]; y = new double[n];
        double la = 0, lo = 0;
        for (int i = 0; i < n; i++) { la += lat[i] / n; lo += lon[i] / n; }
        lat0 = la; lon0 = lo;
        kmPerDegLon = KM_PER_DEG_LON_AT_EQUATOR * Math.cos(Math.toRadians(lat0));
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            x[i] = (lon[i] - lon0) * kmPerDegLon; y[i] = (lat[i] - lat0) * KM_PER_DEG_LAT;
            x0 = Math.min(x0, x[i]); x1 = Math.max(x1, x[i]); y0 = Math.min(y0, y[i]); y1 = Math.max(y1, y[i]);
        }
        minX = n > 0 ? x0 : 0; maxX = n > 0 ? x1 : 0; minY = n > 0 ? y0 : 0; maxY = n > 0 ? y1 : 0;
    }

    public int size() { return timeMs.length; }

    /** Km east of the centre for a longitude, and km north for a latitude, in the route's own projection. */
    public double xKm(double lon) { return (lon - lon0) * kmPerDegLon; }
    public double yKm(double lat) { return (lat - lat0) * KM_PER_DEG_LAT; }
    public double lon(double xKm) { return lon0 + xKm / kmPerDegLon; }
    public double lat(double yKm) { return lat0 + yKm / KM_PER_DEG_LAT; }

    /** Whether points i-1 and i belong to one continuous stretch of recording. */
    public boolean joined(int i) {
        return i > 0 && timeMs[i] - timeMs[i - 1] <= MAX_GAP_MS && Math.hypot(x[i] - x[i - 1], y[i] - y[i - 1]) <= MAX_JUMP_KM;
    }

    /** Index ranges [from, to] of continuous stretches; single isolated points are kept as their own stretch. */
    public List<int[]> segments() {
        List<int[]> out = new ArrayList<>();
        int from = 0;
        for (int i = 1; i <= size(); i++) {
            if (i == size() || !joined(i)) { if (size() > 0) out.add(new int[]{from, i - 1}); from = i; }
        }
        return out;
    }

    /** Speed band for colouring the route: 0 below 20 km/h, 1 below 35, 2 below 50, 3 from 50. */
    public static int speedBand(float kmh) {
        return kmh < 20 ? 0 : kmh < 35 ? 1 : kmh < 50 ? 2 : 3;
    }

    /** A round scale-bar length, in km, no longer than maxKm. */
    public static double scaleBarKm(double maxKm) {
        double[] steps = {0.05, 0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100};
        double best = steps[0];
        for (double s : steps) if (s <= maxKm) best = s;
        return best;
    }
}
