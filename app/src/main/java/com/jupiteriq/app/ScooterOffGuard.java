package com.jupiteriq.app;

/**
 * After the scooter is switched off, walking away must not extend or restart a ride. On 1 Dec 2026 the rider
 * walked at about 5 km/h after both rides, which is above the ride-start threshold.
 *
 * A link lost while the scooter reported 0 km/h may mean it was switched off, but not always: the 09:48 and
 * 13:27 drops that day also read 0 km/h with the scooter running. So walking speeds only read as standstill
 * until the scooter reconnects or GPS shows vehicle speed.
 */
public final class ScooterOffGuard {
    /** The supervision timeout puts the last frame about 6 s before Android reports the drop. */
    static final long LAST_FRAME_MAX_AGE_MS = 10_000L;
    /** Faster than walking or jogging; two samples in a row prove the scooter is moving. */
    public static final float VEHICLE_SPEED_MPS = 15f / 3.6f;
    static final int VEHICLE_SAMPLES = 2;

    private boolean off;
    private int vehicleSamples;

    /** Called when the link drops; returns true if the scooter may have been switched off. */
    public boolean onDisconnect(Integer lastScooterSpeedKmh, long lastFrameWallMs, long nowWallMs) {
        off = lastScooterSpeedKmh != null && lastScooterSpeedKmh == 0 && nowWallMs - lastFrameWallMs <= LAST_FRAME_MAX_AGE_MS;
        vehicleSamples = 0;
        return off;
    }

    /** The scooter reconnected, or Bluetooth went off so its state is unknown. */
    public void clear() { off = false; vehicleSamples = 0; }

    public boolean isOff() { return off; }

    /** Speed the ride logic should see: while the scooter may be off, anything below vehicle speed is standstill. */
    public float rideSpeed(float gpsSpeedMps) {
        if (!off) return gpsSpeedMps;
        if (gpsSpeedMps < VEHICLE_SPEED_MPS) { vehicleSamples = 0; return 0f; }
        if (++vehicleSamples < VEHICLE_SAMPLES) return 0f;
        clear();
        return gpsSpeedMps;
    }
}
