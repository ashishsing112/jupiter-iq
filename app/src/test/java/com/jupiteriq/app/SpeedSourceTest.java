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

    @Test public void speedometerCoversForQuietGpsEvenWhenGpsWasChosen() {
        // GPS reports every 2 s: one late fix is not an outage.
        assertFalse(SpeedSource.scooterDrives(false, 0L));
        assertFalse(SpeedSource.scooterDrives(false, SpeedSource.GPS_QUIET_MS - 1));
        assertTrue(SpeedSource.scooterDrives(false, SpeedSource.GPS_QUIET_MS));
        // 15 Dec 2026: the last fix was 53 s old and the scooter was doing up to 70 km/h, but no ride started.
        assertTrue(SpeedSource.useScooter(SpeedSource.scooterDrives(false, 53_276L), true, 70, 100L));
        // No fix since monitoring started.
        assertTrue(SpeedSource.scooterDrives(false, Long.MAX_VALUE));
        // Choosing the speedometer never depends on GPS.
        assertTrue(SpeedSource.scooterDrives(true, 0L));
        // The speedometer still has to be connected and live to take over.
        assertFalse(SpeedSource.useScooter(SpeedSource.scooterDrives(false, 60_000L), false, 70, 100L));
    }
}
