package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class NativeTelemetryTest {
    // Frames captured live on 30 Nov and 1 Dec 2026, checked against dashboard photographs.
    private static final byte[] ODO_1235_0 = hex("5A100000303E46000000004230000000E60000FF");
    private static final byte[] ODO_1241_1 = hex("5A100000307B46000000004230000001240000FF");
    private static final byte[] MOVING = hex("5A10020030594612000000423000000101053AFF");
    private static final byte[] ECONOMY_37_RANGE_134 = hex("5A190000000200002500000086000000000000FF");

    @Test public void odometerMatchesDashboardPhotos() {
        assertEquals(1235.0, NativeTelemetry.odometerKm(ODO_1235_0), 0.001);
        assertEquals(1241.1, NativeTelemetry.odometerKm(ODO_1241_1), 0.001);
    }

    @Test public void speedIsByteTwo() {
        assertEquals(Integer.valueOf(0), NativeTelemetry.speedKmh(ODO_1235_0));
        assertEquals(Integer.valueOf(2), NativeTelemetry.speedKmh(MOVING));
    }

    @Test public void economyAndRangeMatchDashboard() {
        assertEquals(Integer.valueOf(37), NativeTelemetry.averageEconomyKmpl(ECONOMY_37_RANGE_134));
        assertEquals(Integer.valueOf(134), NativeTelemetry.rangeKm(ECONOMY_37_RANGE_134));
    }

    @Test public void wrongFramesAndShortPayloadsDecodeToNothing() {
        assertNull(NativeTelemetry.odometerKm(ECONOMY_37_RANGE_134));
        assertNull(NativeTelemetry.rangeKm(ODO_1235_0));
        assertNull(NativeTelemetry.odometerKm(hex("5A1000")));
        assertNull(NativeTelemetry.speedKmh(null));
    }

    @Test public void rideDistanceUsesOdometerDifference() {
        // Ride 10: 1235.0 -> 1238.3 on the dashboard, 3.28 km by GPS.
        assertEquals(3.3, NativeTelemetry.rideDistanceKm(1235.0, 1238.3), 0.0001);
        assertNull(NativeTelemetry.rideDistanceKm(1238.3, 1235.0));
        assertNull(NativeTelemetry.rideDistanceKm(1000.0, 1600.0));
        assertNull(NativeTelemetry.rideDistanceKm(null, 1235.0));
    }

    @Test public void distanceCountsOnlyWhenBluetoothCoveredTheRide() {
        // Ride 10: first reading 18:18:09, ride detected 18:19:32 -> complete.
        assertEquals("complete", NativeTelemetry.coverageStatus(1796020089000L, 1796020868000L, 1796020172000L, 1796020921000L, 0.0));
        // Ride 12: link lost at 09:48:44 but ride ran to 10:03:52 -> partial.
        assertEquals("partial", NativeTelemetry.coverageStatus(1796100480000L, 1796100519000L, 1796100518000L, 1796101432000L, 3.3));
        assertEquals("unavailable", NativeTelemetry.coverageStatus(null, null, 0L, 60_000L, 0.0));
    }

    @Test public void shortUncoveredGpsTailStillCountsAsComplete() {
        // Ride 14: link up 82 s after the ride started, but GPS had moved only 83 m -> complete.
        assertEquals("complete", NativeTelemetry.coverageStatus(1796117753495L, 1796121275653L, 1796117671000L, 1796121303365L, 0.083 + 0.034));
        assertEquals("partial", NativeTelemetry.coverageStatus(1796117753495L, 1796121275653L, 1796117671000L, 1796121303365L, 0.25));
    }

    @Test public void gpsKmMatchesKnownDistance() {
        // One degree of latitude is about 111.2 km.
        assertEquals(111.19, NativeTelemetry.gpsKm(28.0, 77.0, 29.0, 77.0), 0.01);
        assertEquals(0.0, NativeTelemetry.gpsKm(28.6, 77.2, 28.6, 77.2), 1e-9);
    }

    @Test public void registryLabelsScooterFieldsVerified() {
        DecoderRegistry.Result r = new DecoderRegistry().decode(ODO_1235_0);
        assertEquals("5A 10", r.frameType); assertEquals(NativeTelemetry.VERIFIED, r.confidence);
        assertEquals(1235.0, r.numeric.get("odometer_km"), 0.001);
        assertEquals(134.0, new DecoderRegistry().decode(ECONOMY_37_RANGE_134).numeric.get("range_km"), 0.001);
    }

    static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return out;
    }
}
