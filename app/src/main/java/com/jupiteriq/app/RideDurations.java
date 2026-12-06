package com.jupiteriq.app;

/**
 * A ride's moving and stationary time, from GPS fixes and speedometer readings alike: each sample closes the interval
 * since the one before, whichever source it came from. On 6 Dec 2026 a ride with no GPS fix for its whole 28 minutes
 * was saved as 0 minutes long, because only fixes counted. GPS coverage is still measured from fixes alone.
 */
final class RideDurations {
    /** A longer gap between samples is time with no signal, neither moving nor stationary. */
    static final long GOOD_SAMPLE_INTERVAL_MS = 15_000L;

    long movingMs, stationaryMs, lastSampleWall;
    private long gpsCoveredMs, lastGpsWall;
    private float lastSpeedMps;

    void reset() { movingMs = stationaryMs = lastSampleWall = gpsCoveredMs = lastGpsWall = 0; lastSpeedMps = 0; }

    /** A sample older than the last one (a GPS fix's own timestamp can trail the speedometer) is not counted twice. */
    void sample(long wall, float speedMps, boolean gps) {
        if (gps) {
            if (lastGpsWall > 0 && wall > lastGpsWall && wall - lastGpsWall <= GOOD_SAMPLE_INTERVAL_MS) gpsCoveredMs += wall - lastGpsWall;
            lastGpsWall = Math.max(lastGpsWall, wall);
        }
        if (lastSampleWall > 0) {
            if (wall <= lastSampleWall) return;
            add(wall - lastSampleWall);
        }
        lastSampleWall = wall; lastSpeedMps = speedMps;
    }

    /** A stop proven stationary between two parts of one trip: stationary, and no GPS gap, as no route is invented across it. */
    void addStop(long gapMs) { stationaryMs += gapMs; gpsCoveredMs += gapMs; lastSampleWall = lastGpsWall = 0; }

    /**
     * Takes back the samples after a ride's end that only confirmed the stop (the wait before a stationary stop, or
     * standing after the scooter was switched off): they prove the stop but are not part of the ride.
     */
    void dropAfter(long endWall, long sessionClosedWall) {
        stationaryMs = Math.max(0, stationaryMs - Math.max(0, Math.min(sessionClosedWall, lastSampleWall) - endWall));
        gpsCoveredMs = Math.max(0, gpsCoveredMs - Math.max(0, Math.min(sessionClosedWall, lastGpsWall) - endWall));
    }

    /** Closes the ride at its end, which may be after the last sample. */
    void extendTo(long wall) {
        if (lastSampleWall > 0 && wall > lastSampleWall) add(wall - lastSampleWall);
        if (lastGpsWall > 0 && wall > lastGpsWall && wall - lastGpsWall <= GOOD_SAMPLE_INTERVAL_MS) gpsCoveredMs += wall - lastGpsWall;
    }

    /** Time between start and end not covered by GPS fixes; the ride row keeps it as gps_unavailable_duration_ms. */
    long gpsGapMs(long startWall, long endWall) { return Math.max(0, endWall - startWall - gpsCoveredMs); }

    private void add(long dt) {
        if (dt > GOOD_SAMPLE_INTERVAL_MS) return;
        if (lastSpeedMps > RideDetector.STATIONARY_SPEED_MPS) movingMs += dt; else stationaryMs += dt;
    }
}
