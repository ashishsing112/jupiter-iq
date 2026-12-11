package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class RideDetectorTest {
    private static final class Events implements RideDetector.Listener {
        int starts, stops; String reason;
        @Override public void onRideStart(long timestamp) { starts++; }
        @Override public void onRideStop(long timestamp, String value) { stops++; reason = value; }
    }

    @Test public void twoMovementSamplesStartRide() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(1_000, 1_000, 2f); detector.sample(3_000, 3_000, 2f);
        assertTrue(detector.isRiding()); assertEquals(1, events.starts); assertEquals(RideDetector.State.RIDING, detector.getState());
    }

    @Test public void walkingWithoutTheScooterIsNotARide() {
        // Ride 39, 11 Dec 2026: a walk whose GPS read up to 13.4 km/h on four fixes in a row.
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        float[] kmh = {11.1f, 9.6f, 6.7f, 6.7f, 8.8f, 2.1f, 1.8f, 13.4f, 13.1f, 13.0f, 13.0f, 2.5f, 4.5f, 5.7f, 13.1f, 11.4f, 11.1f};
        for (int i = 0; i < kmh.length; i++) detector.sample(i * 1_000L, i * 1_000L, kmh[i] / 3.6f, false);
        assertFalse(detector.isRiding()); assertEquals(0, events.starts); assertEquals(RideDetector.State.IDLE, detector.getState());
    }

    @Test public void withoutTheScooterTwoFixesAtFifteenStartARide() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(0, 0, 16f / 3.6f, false);
        assertFalse(detector.isRiding());
        detector.sample(1_000, 1_000, 14f / 3.6f, false);
        detector.sample(2_000, 2_000, 16f / 3.6f, false);
        assertFalse("a dip below 15 starts the count again", detector.isRiding());
        detector.sample(3_000, 3_000, 18f / 3.6f, false);
        assertTrue(detector.isRiding()); assertEquals(1, events.starts);
    }

    @Test public void onceRidingWithoutTheScooterSlowTrafficStillCountsAsMoving() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(0, 0, 20f / 3.6f, false); detector.sample(1_000, 1_000, 20f / 3.6f, false);
        detector.sample(2_000, 2_000, 6f / 3.6f, false);
        assertEquals(RideDetector.State.RIDING, detector.getState());
        assertEquals(2_000, detector.getLastMovementWallMs());
    }

    @Test public void withTheScooterConnectedWalkingPaceStillStartsARide() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(0, 0, 6f / 3.6f, true); detector.sample(1_000, 1_000, 6f / 3.6f, true);
        assertTrue(detector.isRiding());
    }

    @Test public void trafficStopDoesNotPrematurelyEndRide() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(1_000, 1_000, 2f); detector.sample(3_000, 3_000, 2f);
        detector.sample(62_000, 62_000, 0f); detector.tick(122_000, 122_000, false);
        assertTrue(detector.isRiding()); assertEquals(0, events.stops);
    }

    @Test public void stationaryTimeoutEndsRide() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(1_000, 1_000, 2f); detector.sample(3_000, 3_000, 2f);
        detector.tick(184_000, 184_000, false);
        assertFalse(detector.isRiding()); assertEquals("stationary_timeout", events.reason);
    }

    @Test public void staleGpsDoesNotPretendSpeedIsZero() {
        Events events = new Events(); RideDetector detector = new RideDetector(events);
        detector.sample(1_000, 1_000, 2f); detector.sample(3_000, 3_000, 2f);
        detector.tick(400_000, 400_000, true);
        assertTrue(detector.isRiding()); assertEquals(RideDetector.State.GPS_DEGRADED, detector.getState());
    }

    @Test public void signalLossPolicyRequiresGracePeriod() {
        assertNull(RideEndPolicy.signalLossReason(200_000, false, 119_000, false));
        assertEquals("gps_and_ble_unavailable", RideEndPolicy.signalLossReason(200_000, false, 120_000, false));
        assertNull(RideEndPolicy.signalLossReason(200_000, true, 300_000, false));
        assertEquals("gps_unavailable_timeout", RideEndPolicy.signalLossReason(600_000, true, 0, false));
        // A live speedometer shows whether the ride goes on, however long GPS has been gone.
        assertNull(RideEndPolicy.signalLossReason(900_000, true, 0, true));
    }

    @Test public void shortStopResumesTheSameRide() {
        // Rides 8 and 9 on 30 Nov 2026: last movement 10:00:19, moving again 10:04:29.
        assertTrue(RideEndPolicy.shouldResume("stationary_timeout", 1796013019000L, 1796013269000L));
        assertTrue(RideEndPolicy.shouldResume("ble_disconnected_stationary", 0L, RideEndPolicy.RESUME_WINDOW_MS));
        assertFalse(RideEndPolicy.shouldResume("stationary_timeout", 0L, RideEndPolicy.RESUME_WINDOW_MS + 1));
        assertFalse(RideEndPolicy.shouldResume("stationary_timeout", 10_000L, 5_000L));
    }

    @Test public void manualStopsAndSignalLossNeverResume() {
        assertFalse(RideEndPolicy.shouldResume("monitoring_stopped", 0L, 60_000L));
        assertFalse(RideEndPolicy.shouldResume("gps_unavailable_timeout", 0L, 60_000L));
        assertFalse(RideEndPolicy.shouldResume("gps_and_ble_unavailable", 0L, 60_000L));
        assertFalse(RideEndPolicy.shouldResume(null, 0L, 60_000L));
    }

    @Test public void cachedAndFutureLocationsAreRejected() {
        long now = 1_000_000L;
        assertTrue(LocationSamplePolicy.isFresh(now, now - 15_000L));
        assertFalse(LocationSamplePolicy.isFresh(now, now - 15_001L));
        assertTrue(LocationSamplePolicy.isFresh(now, now + 5_000L));
        assertFalse(LocationSamplePolicy.isFresh(now, now + 5_001L));
    }
}
