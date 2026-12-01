package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class SpeedSourceTest {
    private static final float GPS_WALK_MPS = 5.4f / 3.6f;

    @Test public void scooterSpeedDrivesRidesByDefault() {
        // Parked with the scooter on: speedometer 0 while GPS drifts at walking speed.
        assertEquals(0f, SpeedSource.rideSpeedMps(true, true, 0, 100L, GPS_WALK_MPS), 0f);
        assertEquals(36f / 3.6f, SpeedSource.rideSpeedMps(true, true, 36, 100L, 0f), 1e-6f);
    }

    @Test public void gpsChoiceIgnoresScooterSpeed() {
        assertEquals(GPS_WALK_MPS, SpeedSource.rideSpeedMps(false, true, 0, 100L, GPS_WALK_MPS), 0f);
        assertFalse(SpeedSource.useScooter(false, true, 36, 100L));
    }

    @Test public void fallsBackToGpsWithoutLiveScooterSpeed() {
        assertEquals(GPS_WALK_MPS, SpeedSource.rideSpeedMps(true, false, 0, 100L, GPS_WALK_MPS), 0f);
        assertEquals(GPS_WALK_MPS, SpeedSource.rideSpeedMps(true, true, null, 100L, GPS_WALK_MPS), 0f);
        assertFalse(SpeedSource.useScooter(true, true, 36, SpeedSource.SCOOTER_SPEED_MAX_AGE_MS + 1));
        assertTrue(SpeedSource.useScooter(true, true, 36, SpeedSource.SCOOTER_SPEED_MAX_AGE_MS));
    }
}
