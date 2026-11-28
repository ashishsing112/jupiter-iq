package com.jupiteriq.app;

/** Pure ride-state logic. Timers use elapsed realtime so wall-clock changes cannot break them. */
public final class RideDetector {
    public enum State { IDLE, POSSIBLE_RIDE, RIDING, STATIONARY, GPS_DEGRADED, POSSIBLE_RIDE_END, RIDE_ENDED }
    public interface Listener { void onRideStart(long timestamp); void onRideStop(long timestamp, String reason); }

    static final float START_SPEED_MPS = 1.4f;
    static final float STATIONARY_SPEED_MPS = 0.8f;
    static final long STATIONARY_STOP_MS = 180_000L;

    private final Listener listener;
    private State state = State.IDLE;
    private boolean riding;
    private int movingSamples;
    private long lastMovementWallMs;
    private long lastMovementElapsedMs;

    public RideDetector(Listener listener) { this.listener = listener; }

    public void sample(long wallMs, long elapsedMs, float speedMps) {
        if (speedMps >= START_SPEED_MPS) {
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
