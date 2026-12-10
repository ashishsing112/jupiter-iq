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

    // Frames from the 9 Dec 2026 ride (18:26).
    private static final byte[] AT_30_KMH = hex("5A101E00360B450F00004E4120960006B313B7FF");
    private static final byte[] IDLE = hex("5A10000035FE450A0000004120000006A607A8FF");
    private static final byte[] ENGINE_WARM = hex("5A180013000000538300008A00000000000000FF");
    private static final byte[] ENGINE_COLD = hex("5A180007C00000413B00008B00000000000000FF");
    private static final byte[] FIVE_IDLE_STOPS = hex("5A190000000200002600220067000000000500FF");
    private static final byte[] INSTANT_57 = hex("5A190000000200002639000067000000000000FF");
    private static final byte[] VEHICLE_STATE = hex("5A1100000000000700A3000000000100000000FF");

    @Test public void engineReadingsFromTvsConnectsParsers() {
        assertEquals(5047, (int) NativeTelemetry.rpm(AT_30_KMH));
        assertEquals(1960, (int) NativeTelemetry.rpm(IDLE));
        assertEquals(39f, NativeTelemetry.throttlePercent(AT_30_KMH), 0.01f);
        assertEquals(0f, NativeTelemetry.throttlePercent(IDLE), 0.01f);
        assertEquals(1383.5, NativeTelemetry.odometerKm(AT_30_KMH), 1e-9);
        assertEquals(91, (int) NativeTelemetry.engineTempC(ENGINE_WARM));
        assertEquals(19, (int) NativeTelemetry.engineTempC(ENGINE_COLD));
        assertEquals(43, (int) NativeTelemetry.intakeTempC(ENGINE_WARM));
        assertEquals(13.8f, NativeTelemetry.batteryVolts(ENGINE_WARM), 0.01f);
        assertEquals(103, (int) NativeTelemetry.rangeKm(FIVE_IDLE_STOPS));
        assertEquals(5, (int) NativeTelemetry.idleStopCount(FIVE_IDLE_STOPS));
        assertEquals(57, (int) NativeTelemetry.instantEconomyKmpl(INSTANT_57));
        assertEquals(0, (int) NativeTelemetry.serviceReminder(VEHICLE_STATE));
        assertEquals(0, (int) NativeTelemetry.engineFaultCode(VEHICLE_STATE));
        assertNull("a speedometer frame has no engine temperature", NativeTelemetry.engineTempC(AT_30_KMH));
    }

    @Test public void odometerAndRangeUseAllTheirBytes() {
        // Three odometer bytes: 6,553.6 km and beyond no longer roll over to zero.
        assertEquals(6553.6, NativeTelemetry.odometerKm(hex("5A1000010000460000000041300000000000FF")), 1e-9);
        assertEquals(300, (int) NativeTelemetry.rangeKm(hex("5A1900000002000026000001" + "2C" + "000000000000FF")));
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
