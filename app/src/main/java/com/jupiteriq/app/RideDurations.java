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
    /** The totals at the last sample at riding speed, where a ride that stops on standstill ends. */
    private long markWall, markMovingMs, markStationaryMs, markGpsCoveredMs, markGpsWall;
    private float markSpeedMps;

    void reset() {
        movingMs = stationaryMs = lastSampleWall = gpsCoveredMs = lastGpsWall = 0; lastSpeedMps = 0;
        markWall = markMovingMs = markStationaryMs = markGpsCoveredMs = markGpsWall = 0; markSpeedMps = 0;
    }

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
        if (speedMps >= RideDetector.START_SPEED_MPS) {
            markWall = wall; markMovingMs = movingMs; markStationaryMs = stationaryMs; markGpsCoveredMs = gpsCoveredMs;
            markGpsWall = lastGpsWall; markSpeedMps = speedMps;
        }
    }

    /** A stop proven stationary between two parts of one trip: stationary, and no GPS gap, as no route is invented across it. */
    void addStop(long gapMs) { stationaryMs += gapMs; gpsCoveredMs += gapMs; lastSampleWall = lastGpsWall = markWall = 0; }

    /**
     * Takes back the samples after a ride's end that only confirmed the stop (the wait before a stationary stop, or
     * the scooter rolling and standing after its last riding speed): they prove the stop but are not part of the ride.
     * On 7 Dec 2026, counting slow rolling after the end made moving time 6 s longer than the ride.
     */
    void rewindTo(long endWall) {
        if (markWall == 0 || markWall > endWall) return;
        movingMs = markMovingMs; stationaryMs = markStationaryMs; gpsCoveredMs = markGpsCoveredMs;
        lastSampleWall = markWall; lastSpeedMps = markSpeedMps; lastGpsWall = markGpsWall;
    }

    /** Moving and stationary time never add up to more than the ride: any excess comes off stationary time first. */
    void capTo(long durationMs) {
        long excess = movingMs + stationaryMs - Math.max(0, durationMs);
        if (excess <= 0) return;
        long fromStationary = Math.min(excess, stationaryMs);
        stationaryMs -= fromStationary; movingMs = Math.max(0, movingMs - (excess - fromStationary));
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
