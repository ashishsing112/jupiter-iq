package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class ScooterOffGuardTest {
    private static final float WALK_MPS = 5.4f / 3.6f, RIDE_MPS = 20.2f / 3.6f;

    @Test public void linkLostAtStandstillMeansScooterMayBeOff() {
        // 14:57:49 drop, last frame 6 s earlier reading 0 km/h.
        ScooterOffGuard g = new ScooterOffGuard();
        assertTrue(g.onDisconnect(0, 1796117263545L, 1796117269546L));
        assertFalse(new ScooterOffGuard().onDisconnect(32, 1796117263545L, 1796117269546L));
        assertFalse(new ScooterOffGuard().onDisconnect(0, 1796117263545L, 1796117263545L + 60_000L));
        assertFalse(new ScooterOffGuard().onDisconnect(null, 0L, 1796117269546L));
    }

    @Test public void walkingReadsAsStandstillWhileScooterIsOff() {
        ScooterOffGuard g = new ScooterOffGuard();
        g.onDisconnect(0, 0L, 6_000L);
        assertEquals(0f, g.rideSpeed(WALK_MPS), 0f);
        assertEquals(0f, g.rideSpeed(8.0f / 3.6f), 0f);
        assertTrue(g.isOff());
    }

    @Test public void vehicleSpeedTwiceInARowMeansScooterIsRunning() {
        // 09:48:44 drop at a stop with the scooter running; GPS read 20.2 km/h at 09:49:00.
        ScooterOffGuard g = new ScooterOffGuard();
        g.onDisconnect(0, 0L, 5_000L);
        assertEquals(0f, g.rideSpeed(RIDE_MPS), 0f);
        assertEquals(RIDE_MPS, g.rideSpeed(RIDE_MPS), 0f);
        assertFalse(g.isOff());
        assertEquals(WALK_MPS, g.rideSpeed(WALK_MPS), 0f);
    }

    @Test public void oneGpsSpikeDoesNotEndTheGuard() {
        ScooterOffGuard g = new ScooterOffGuard();
        g.onDisconnect(0, 0L, 5_000L);
        g.rideSpeed(RIDE_MPS);
        g.rideSpeed(WALK_MPS);
        g.rideSpeed(RIDE_MPS);
        assertTrue(g.isOff());
    }

    @Test public void reconnectClearsGuard() {
        ScooterOffGuard g = new ScooterOffGuard();
        g.onDisconnect(0, 0L, 5_000L);
        g.clear();
        assertEquals(WALK_MPS, g.rideSpeed(WALK_MPS), 0f);
    }
}
