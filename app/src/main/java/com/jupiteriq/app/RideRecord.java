package com.jupiteriq.app;

/** One row of the rides table, as the history screens show it. */
public final class RideRecord {
    public final long id, startMs, endMs, durationMs, movingMs, stationaryMs;
    public final double gpsKm, maxSpeedKmh;
    public final Double scooterKm, odometerStartKm, odometerEndKm, coveragePct;
    public final String status, endReason, quality, scooterStatus;
    /** Marked as not a ride by the rider (a walk, say): listed in Rides, left out of totals, stats and streaks. */
    public final boolean walk;

    public RideRecord(long id, long startMs, long endMs, long durationMs, long movingMs, long stationaryMs, double gpsKm,
                      double maxSpeedKmh, Double scooterKm, String scooterStatus, Double odometerStartKm, Double odometerEndKm,
                      Double coveragePct, String status, String endReason, String quality) {
        this(id, startMs, endMs, durationMs, movingMs, stationaryMs, gpsKm, maxSpeedKmh, scooterKm, scooterStatus, odometerStartKm, odometerEndKm,
                coveragePct, status, endReason, quality, false);
    }

    public RideRecord(long id, long startMs, long endMs, long durationMs, long movingMs, long stationaryMs, double gpsKm,
                      double maxSpeedKmh, Double scooterKm, String scooterStatus, Double odometerStartKm, Double odometerEndKm,
                      Double coveragePct, String status, String endReason, String quality, boolean walk) {
        this.walk = walk;
        this.id = id; this.startMs = startMs; this.endMs = endMs; this.durationMs = durationMs; this.movingMs = movingMs;
        this.stationaryMs = stationaryMs; this.gpsKm = gpsKm; this.maxSpeedKmh = maxSpeedKmh; this.scooterKm = scooterKm;
        this.scooterStatus = scooterStatus; this.odometerStartKm = odometerStartKm; this.odometerEndKm = odometerEndKm;
        this.coveragePct = coveragePct; this.status = status; this.endReason = endReason; this.quality = quality;
    }

    /** The odometer counts every metre the wheels turned, so it wins whenever it covered the whole ride. */
    public boolean distanceFromScooter() { return scooterKm != null && "complete".equals(scooterStatus); }

    public double distanceKm() { return distanceFromScooter() ? scooterKm : gpsKm; }

    public boolean recording() { return "recording".equals(status); }

    public boolean legacy() { return "legacy".equals(quality); }

    /** Average while moving; null for legacy rides, which did not measure moving time. */
    public Double movingAverageKmh() { return movingMs > 0 ? distanceKm() / (movingMs / 3_600_000.0) : null; }
}
