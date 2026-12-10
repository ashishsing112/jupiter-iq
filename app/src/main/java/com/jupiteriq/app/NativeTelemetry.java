package com.jupiteriq.app;

/**
 * Scooter field mappings established on 30 Nov – 1 Dec 2026 from live captures with the status heartbeat:
 * odometer matched four dashboard photographs (1235.0, 1238.3, 1240.0, 1241.1 km), average economy and
 * range matched the dashboard, and speed tracked GPS speed (r = 0.96 over 6,214 frames).
 * Whether the odometer is lifetime or Trip A is unresolved because Trip A has never been reset.
 */
public final class NativeTelemetry {
    public static final String VERIFIED = "verified", GPS_CORRELATED = "gps_correlated";
    /** Largest odometer change accepted for one ride; anything bigger is a decoding fault, not a ride. */
    static final double MAX_RIDE_KM = 500.0;
    /** Readings this close to a ride's start and end mean Bluetooth covered the whole ride. */
    public static final long COVERAGE_MARGIN_MS = 60_000L;
    /**
     * GPS distance outside the readings that still counts as full coverage: twice the odometer's 0.1 km step.
     * On 1 Dec 2026 the rider walked 117 m after switching the scooter off, before ride 13's GPS end, and the link
     * came up 83 m into ride 14, yet ride 14 started from ride 13's final reading.
     */
    public static final double MAX_UNCOVERED_KM = 0.2;
    /** Ride detection lags the real start, so a reading this soon before it is the trip's start odometer. */
    public static final long PRE_RIDE_MS = 120_000L;

    private NativeTelemetry() {}

    static boolean isFrame(byte[] v, int id, int minLength) {
        return v != null && v.length >= minLength && (v[0] & 255) == 0x5A && (v[1] & 255) == id;
    }

    /**
     * {@code 5A 10} bytes 3–5, big-endian, in 0.1 km. TVS Connect's {@code JupiterSpeedOMeter1} reads three bytes; two
     * (as before 10 Dec 2026) would have rolled over at 6,553.5 km.
     */
    public static Double odometerKm(byte[] v) {
        return isFrame(v, 0x10, 6) ? (((v[3] & 255) << 16) | ((v[4] & 255) << 8) | (v[5] & 255)) / 10.0 : null;
    }

    /** {@code 5A 10} byte 2, km/h as shown on the speedometer (reads slightly above GPS at speed). */
    public static Integer speedKmh(byte[] v) {
        return isFrame(v, 0x10, 3) ? v[2] & 255 : null;
    }

    /** {@code 5A 19} byte 8, average fuel economy in km/l. */
    public static Integer averageEconomyKmpl(byte[] v) {
        return isFrame(v, 0x19, 9) ? v[8] & 255 : null;
    }

    /** {@code 5A 19} bytes 11–12, distance to empty in km (two bytes, as TVS Connect reads it). */
    public static Integer rangeKm(byte[] v) {
        return isFrame(v, 0x19, 13) ? ((v[11] & 255) << 8) | (v[12] & 255) : null;
    }

    // Fields below come from TVS Connect's Jupiter frame parsers (JupiterSpeedOMeter1–4) and were checked against the
    // 9 Dec 2026 ride: RPM idles near 1,800 and levels off near 4,500 as the CVT holds it; engine temperature climbs
    // from 19 to 99 °C; the battery dips to 10.5 V when the engine starts and charges at 14.6 V.

    /** {@code 5A 10} bytes 17–18, engine RPM. */
    public static Integer rpm(byte[] v) {
        return isFrame(v, 0x10, 19) ? ((v[17] & 255) << 8) | (v[18] & 255) : null;
    }

    /** {@code 5A 10} byte 10, throttle opening in half-percent steps. */
    public static Float throttlePercent(byte[] v) {
        return isFrame(v, 0x10, 11) ? (v[10] & 255) / 2f : null;
    }

    /** {@code 5A 18} byte 8, engine temperature, sent as °C + 40 like the heartbeat's temperature. */
    public static Integer engineTempC(byte[] v) {
        return isFrame(v, 0x18, 9) ? (v[8] & 255) - 40 : null;
    }

    /** {@code 5A 18} byte 7, intake air temperature, °C + 40. */
    public static Integer intakeTempC(byte[] v) {
        return isFrame(v, 0x18, 8) ? (v[7] & 255) - 40 : null;
    }

    /** {@code 5A 18} byte 11, battery voltage in 0.1 V. */
    public static Float batteryVolts(byte[] v) {
        return isFrame(v, 0x18, 12) ? (v[11] & 255) / 10f : null;
    }

    /** {@code 5A 19} byte 9, fuel economy right now, km/l. */
    public static Integer instantEconomyKmpl(byte[] v) {
        return isFrame(v, 0x19, 10) ? v[9] & 255 : null;
    }

    /** {@code 5A 19} bytes 15–17, idle start-stop engine stops counted by the scooter. */
    public static Integer idleStopCount(byte[] v) {
        return isFrame(v, 0x19, 18) ? ((v[15] & 255) << 16) | ((v[16] & 255) << 8) | (v[17] & 255) : null;
    }

    /** {@code 5A 11} byte 4, service reminder; 0 when no service is due. */
    public static Integer serviceReminder(byte[] v) {
        return isFrame(v, 0x11, 5) ? v[4] & 255 : null;
    }

    /** {@code 5A 11} byte 8, engine fault (MIL) blink code; 0 when the engine reports no fault. */
    public static Integer engineFaultCode(byte[] v) {
        return isFrame(v, 0x11, 9) ? v[8] & 255 : null;
    }

    /** Distance between two odometer readings of one ride, or null if they cannot describe a ride. */
    public static Double rideDistanceKm(Double startKm, Double endKm) {
        if (startKm == null || endKm == null) return null;
        double d = endKm - startKm;
        return d < 0 || d > MAX_RIDE_KM ? null : Math.round(d * 10.0) / 10.0;
    }

    /**
     * "complete" only when readings bracket the ride, in time or because GPS moved too little outside them
     * to change the odometer; otherwise the scooter distance would undercount.
     */
    public static String coverageStatus(Long firstReadingMs, Long lastReadingMs, long rideStartMs, long rideEndMs, double uncoveredGpsKm) {
        if (firstReadingMs == null || lastReadingMs == null) return "unavailable";
        boolean start = firstReadingMs <= rideStartMs + COVERAGE_MARGIN_MS;
        boolean end = lastReadingMs >= rideEndMs - COVERAGE_MARGIN_MS;
        return (start && end) || uncoveredGpsKm <= MAX_UNCOVERED_KM ? "complete" : "partial";
    }

    /** Great-circle distance in km, so coverage can be checked without Android's Location class. */
    public static double gpsKm(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double h = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * 6371.0088 * Math.asin(Math.min(1, Math.sqrt(h)));
    }
}
