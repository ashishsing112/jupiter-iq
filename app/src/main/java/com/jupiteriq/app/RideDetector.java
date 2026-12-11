package com.jupiteriq.app;

/** Pure ride-state logic. Timers use elapsed realtime so wall-clock changes cannot break them. */
public final class RideDetector {
    public enum State { IDLE, POSSIBLE_RIDE, RIDING, STATIONARY, GPS_DEGRADED, POSSIBLE_RIDE_END, RIDE_ENDED }
    public interface Listener { void onRideStart(long timestamp); void onRideStop(long timestamp, String reason); }

    static final float START_SPEED_MPS = 1.4f;
    /**
     * With the scooter not connected only GPS says the phone is moving, and walking reads the same 5 km/h as pulling
     * away: on 11 Dec 2026 two walks became rides, one with GPS showing 13 km/h at 19–42 m accuracy. So without the
     * scooter a ride starts only at 15 km/h. Every recorded ride over 500 m passed that on two fixes in a row.
     */
    static final float GPS_ONLY_START_SPEED_MPS = 15f / 3.6f;
    static final float STATIONARY_SPEED_MPS = 0.8f;
    static final long STATIONARY_STOP_MS = 180_000L;

    private final Listener listener;
    private State state = State.IDLE;
    private boolean riding;
    private int movingSamples;
    private long lastMovementWallMs;
    private long lastMovementElapsedMs;

    public RideDetector(Listener listener) { this.listener = listener; }

    /** A speed while the scooter is connected, so walking pace is enough to start a ride. */
    public void sample(long wallMs, long elapsedMs, float speedMps) { sample(wallMs, elapsedMs, speedMps, true); }

    /**
     * A speed from the speedometer or GPS. Without the scooter connected a ride needs {@link #GPS_ONLY_START_SPEED_MPS}
     * to start; once riding, walking pace still counts as moving, so a ride doesn't end in slow traffic.
     */
    public void sample(long wallMs, long elapsedMs, float speedMps, boolean scooterConnected) {
        float moving = riding || scooterConnected ? START_SPEED_MPS : GPS_ONLY_START_SPEED_MPS;
        if (speedMps >= moving) {
            lastMovementWallMs = wallMs;
            lastMovementElapsedMs = elapsedMs;
            movingSamples++;
            if (!riding) {
                state = State.POSSIBLE_RIDE;
                if (movingSamples >= 2) {
                    riding = true;
                    state = State.RIDING;
                    listener.onRideStart(wallMs);
                }
            } else {
                state = State.RIDING;
            }
            return;
        }

        movingSamples = 0;
        if (!riding) { state = State.IDLE; return; }
        state = State.STATIONARY;
        evaluateStationary(wallMs, elapsedMs);
    }

    /** Called by the watchdog even when no new location callback arrives. */
    public void tick(long wallMs, long elapsedMs, boolean gpsStale) {
        if (!riding) return;
        if (gpsStale) { state = State.GPS_DEGRADED; return; }
        evaluateStationary(wallMs, elapsedMs);
    }

    public void markPossibleEnd() { if (riding) state = State.POSSIBLE_RIDE_END; }

    private void evaluateStationary(long wallMs, long elapsedMs) {
        if (lastMovementElapsedMs > 0 && elapsedMs - lastMovementElapsedMs >= STATIONARY_STOP_MS) {
            stop(wallMs, "stationary_timeout");
        }
    }

    public void stop(long timestamp, String reason) {
        if (riding) {
            riding = false;
            state = State.RIDE_ENDED;
            listener.onRideStop(timestamp, reason);
        }
        movingSamples = 0;
    }

    public void reset() { riding = false; movingSamples = 0; state = State.IDLE; }
    public boolean isRiding() { return riding; }
    public State getState() { return state; }
    public long getLastMovementWallMs() { return lastMovementWallMs; }
}
