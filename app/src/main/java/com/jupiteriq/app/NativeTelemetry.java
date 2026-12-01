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

    /** {@code 5A 10} bytes 4–5, big-endian, in 0.1 km. */
    public static Double odometerKm(byte[] v) {
        return isFrame(v, 0x10, 6) ? (((v[4] & 255) << 8) | (v[5] & 255)) / 10.0 : null;
    }

    /** {@code 5A 10} byte 2, km/h as shown on the speedometer (reads slightly above GPS at speed). */
    public static Integer speedKmh(byte[] v) {
        return isFrame(v, 0x10, 3) ? v[2] & 255 : null;
    }

    /** {@code 5A 19} byte 8, average fuel economy in km/l. */
    public static Integer averageEconomyKmpl(byte[] v) {
        return isFrame(v, 0x19, 9) ? v[8] & 255 : null;
    }

    /** {@code 5A 19} byte 12, driving range in km. */
    public static Integer rangeKm(byte[] v) {
        return isFrame(v, 0x19, 13) ? v[12] & 255 : null;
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
