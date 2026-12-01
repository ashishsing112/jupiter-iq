package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class ScooterPresencePolicyTest {
    private static final long LONG_AGO = 10 * 60_000L;

    @Test public void gpsOffWhileScooterIsOffInStandby() {
        assertFalse(ScooterPresencePolicy.gpsNeeded(true, true, false, false, LONG_AGO));
    }

    @Test public void scooterOrRideTurnsGpsOn() {
        assertTrue(ScooterPresencePolicy.gpsNeeded(true, true, true, false, LONG_AGO));
        assertTrue(ScooterPresencePolicy.gpsNeeded(true, true, false, true, LONG_AGO));
    }

    @Test public void gpsStaysOnBrieflyAfterScooterLeaves() {
        assertTrue(ScooterPresencePolicy.gpsNeeded(true, true, false, false, ScooterPresencePolicy.GPS_IDLE_OFF_MS - 1));
        assertFalse(ScooterPresencePolicy.gpsNeeded(true, true, false, false, ScooterPresencePolicy.GPS_IDLE_OFF_MS));
    }

    @Test public void bluetoothOffOrStandbyDisabledKeepsGpsOn() {
        assertTrue(ScooterPresencePolicy.gpsNeeded(true, false, false, false, LONG_AGO));
        assertTrue(ScooterPresencePolicy.gpsNeeded(false, true, false, false, LONG_AGO));
    }
}
