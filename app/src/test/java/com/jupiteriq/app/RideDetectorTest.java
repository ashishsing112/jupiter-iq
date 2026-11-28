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
        assertNull(RideEndPolicy.signalLossReason(200_000, false, 119_000));
        assertEquals("gps_and_ble_unavailable", RideEndPolicy.signalLossReason(200_000, false, 120_000));
        assertNull(RideEndPolicy.signalLossReason(200_000, true, 300_000));
        assertEquals("gps_unavailable_timeout", RideEndPolicy.signalLossReason(600_000, true, 0));
    }

    @Test public void cachedAndFutureLocationsAreRejected() {
        long now = 1_000_000L;
        assertTrue(LocationSamplePolicy.isFresh(now, now - 15_000L));
        assertFalse(LocationSamplePolicy.isFresh(now, now - 15_001L));
        assertTrue(LocationSamplePolicy.isFresh(now, now + 5_000L));
        assertFalse(LocationSamplePolicy.isFresh(now, now + 5_001L));
    }
}
