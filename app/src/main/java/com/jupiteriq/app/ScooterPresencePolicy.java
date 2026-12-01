package com.jupiteriq.app;

/**
 * Decides whether GPS must run. Monitoring can stay on all day: while the scooter is off, GPS and the
 * wake lock stay off and the app waits for the scooter's Bluetooth link. Rides were being missed because
 * monitoring had to be switched on by hand (about 1.1 km overnight on 30 Nov – 1 Dec 2026).
 */
public final class ScooterPresencePolicy {
    /** GPS keeps running this long after the scooter disconnects, covering ride-end confirmation. */
    public static final long GPS_IDLE_OFF_MS = 180_000L;

    private ScooterPresencePolicy() {}

    /**
     * @param standby            user setting: GPS only while the scooter is on
     * @param bluetoothOn        without Bluetooth the scooter cannot be detected, so GPS must run
     * @param msSinceScooterSeen time since the scooter was last connected (or monitoring started)
     */
    public static boolean gpsNeeded(boolean standby, boolean bluetoothOn, boolean scooterConnected,
                                    boolean rideActive, long msSinceScooterSeen) {
        if (!standby || !bluetoothOn || scooterConnected || rideActive) return true;
        return msSinceScooterSeen < GPS_IDLE_OFF_MS;
    }
}
