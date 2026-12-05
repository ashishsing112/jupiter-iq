package com.jupiteriq.app;

/**
 * Chooses the speed that drives ride detection and ride statistics. By default it is the scooter's own
 * speedometer ({@code 5A 10} byte 2), which reads 0 whenever the wheels are still, so walking or GPS drift
 * cannot count as riding. GPS speed is used when the user chooses it or the scooter's speed is not live.
 */
public final class SpeedSource {
    /** Frames arrive about ten times a second, so an older speed means the link has gone quiet. */
    static final long SCOOTER_SPEED_MAX_AGE_MS = 3_000L;
    /** How often the speedometer is fed to ride detection: once a second, like a GPS fix. */
    static final long SCOOTER_SAMPLE_MS = 1_000L;

    private SpeedSource() {}

    public static boolean useScooter(boolean preferScooter, boolean connected, Integer scooterKmh, long scooterAgeMs) {
        return preferScooter && connected && scooterKmh != null && scooterAgeMs >= 0 && scooterAgeMs <= SCOOTER_SPEED_MAX_AGE_MS;
    }

    /** @param gpsRideSpeedMps GPS speed after the scooter-off walking guard */
    public static float rideSpeedMps(boolean preferScooter, boolean connected, Integer scooterKmh, long scooterAgeMs, float gpsRideSpeedMps) {
        return useScooter(preferScooter, connected, scooterKmh, scooterAgeMs) ? scooterKmh / 3.6f : gpsRideSpeedMps;
    }
}
