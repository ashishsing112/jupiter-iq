package com.jupiteriq.app;

/**
 * Chooses the speed that drives ride detection and ride statistics. By default it is the scooter's own
 * speedometer ({@code 5A 10} byte 2), which reads 0 whenever the wheels are still, so walking or GPS drift
 * cannot count as riding. GPS speed is used when the user chooses it or the scooter's speed is not live, except that
 * the speedometer always takes over while GPS has gone quiet.
 */
public final class SpeedSource {
    /** Frames arrive about ten times a second, so an older speed means the link has gone quiet. */
    static final long SCOOTER_SPEED_MAX_AGE_MS = 3_000L;
    /** How often the speedometer is fed to ride detection: once a second, like a GPS fix. */
    static final long SCOOTER_SAMPLE_MS = 1_000L;

    /** GPS reports every 2 s, so three missed fixes in a row mean it has gone quiet. */
    static final long GPS_QUIET_MS = 6_000L;

    private SpeedSource() {}

    /**
     * Whether the speedometer may drive ride detection. The rider's Speed choice decides while GPS is working; once
     * GPS goes quiet the speedometer takes over even if they chose GPS. Between 13 and 15 Dec 2026, power saving with
     * the screen off stopped GPS for minutes at a time while the scooter stayed connected, and as detection waited for
     * fixes, 7.5 km went unrecorded: a 3.6 km ride never started and another ended 3 km early.
     *
     * @param locationAgeMs time since the last usable fix, {@link Long#MAX_VALUE} if there has been none
     */
    public static boolean scooterDrives(boolean riderChoseScooter, long locationAgeMs) {
        return riderChoseScooter || locationAgeMs >= GPS_QUIET_MS;
    }

    public static boolean useScooter(boolean preferScooter, boolean connected, Integer scooterKmh, long scooterAgeMs) {
        return preferScooter && connected && scooterKmh != null && scooterAgeMs >= 0 && scooterAgeMs <= SCOOTER_SPEED_MAX_AGE_MS;
    }

    /** @param gpsRideSpeedMps GPS speed after the scooter-off walking guard */
    public static float rideSpeedMps(boolean preferScooter, boolean connected, Integer scooterKmh, long scooterAgeMs, float gpsRideSpeedMps) {
        return useScooter(preferScooter, connected, scooterKmh, scooterAgeMs) ? scooterKmh / 3.6f : gpsRideSpeedMps;
    }
}
