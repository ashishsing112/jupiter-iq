package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class RidingProfileTest {
    private static byte[] speed(int kmh) { byte[] f = new byte[19]; f[0] = 0x5A; f[1] = 0x10; f[2] = (byte) kmh; return f; }

    private static byte[] economy(int kmpl) { byte[] f = new byte[18]; f[0] = 0x5A; f[1] = 0x19; f[9] = (byte) kmpl; return f; }

    @Test public void timeCountsTowardsTheSpeedHeldUntilTheNextFrame() {
        RidingProfile p = new RidingProfile();
        p.add(0, speed(0)); p.add(1_000, speed(15)); p.add(2_000, speed(45)); p.add(3_500, speed(30));
        assertEquals(1_000, p.timeMs(RidingProfile.STOPPED));
        assertEquals(1_000, p.timeMs(RidingProfile.CRAWLING));
        assertEquals(1_500, p.timeMs(RidingProfile.OPEN_ROAD));
        assertEquals(0, p.timeMs(RidingProfile.CRUISING));
        assertEquals(3_500, p.totalMs());
        assertEquals(1_000 / 3_500.0, p.share(RidingProfile.STOPPED), 1e-9);
    }

    @Test public void aGapInFramesIsNotRiding() {
        RidingProfile p = new RidingProfile();
        p.add(0, speed(0)); p.add(60_000, speed(0)); p.add(61_000, speed(25));
        assertEquals(1_000, p.totalMs());
        assertEquals(1_000, p.timeMs(RidingProfile.STOPPED));
    }

    @Test public void bandsSplitAtTwentyAndForty() {
        assertEquals(RidingProfile.STOPPED, RidingProfile.timeBand(0));
        assertEquals(RidingProfile.CRAWLING, RidingProfile.timeBand(19));
        assertEquals(RidingProfile.CRUISING, RidingProfile.timeBand(20));
        assertEquals(RidingProfile.CRUISING, RidingProfile.timeBand(39));
        assertEquals(RidingProfile.OPEN_ROAD, RidingProfile.timeBand(40));
        assertEquals(6, RidingProfile.economyBand(85));
        assertEquals("60+", RidingProfile.economyBandLabel(6));
        assertEquals("40–49 km/h", RidingProfile.economyBandRange(4));
    }

    @Test public void economyGoesToTheSpeedAtTheTimeAndNeedsEnoughReadings() {
        RidingProfile p = new RidingProfile();
        long t = 0;
        for (int i = 0; i < 5; i++) { p.add(t, speed(15)); p.add(t + 100, economy(46)); t += 200; }
        for (int i = 0; i < 5; i++) { p.add(t, speed(45)); p.add(t + 100, economy(i < 4 ? 57 : 62)); t += 200; }
        for (int i = 0; i < 4; i++) { p.add(t, speed(65)); p.add(t + 100, economy(43)); t += 200; }
        assertEquals(46.0, p.economy(1), 1e-9);
        assertEquals(58.0, p.economy(4), 1e-9);
        assertNull("four readings are too few", p.economy(6));
        assertEquals(4, p.bestBand());
        assertEquals("Best at 40–49 km/h: 58 km/l, 26% more than at 10–19 km/h.", p.economyTakeaway());
    }

    @Test public void zeroEconomyAndCrawlingBelowTenAreLeftOut() {
        RidingProfile p = new RidingProfile();
        for (int i = 0; i < 10; i++) { p.add(i * 200L, speed(i % 2 == 0 ? 5 : 25)); p.add(i * 200L + 100, economy(i % 2 == 0 ? 80 : 0)); }
        assertEquals(0, p.readings(0));
        assertEquals(0, p.readings(2));
        assertEquals(-1, p.bestBand());
        assertNull(p.economyTakeaway());
    }

    @Test public void staleSpeedDoesNotLabelEconomy() {
        RidingProfile p = new RidingProfile();
        p.add(0, speed(30));
        for (int i = 0; i < 6; i++) p.add(5_000 + i * 100L, economy(50));
        assertEquals(0, p.readings(3));
    }
}
