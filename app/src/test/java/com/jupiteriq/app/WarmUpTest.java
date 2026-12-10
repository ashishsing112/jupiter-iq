package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public class WarmUpTest {
    /** Readings every 300 ms for {@code minutes}, rising linearly from {@code fromC} to {@code toC}. */
    private static WarmUp ride(long id, double minutes, int fromC, int toC) {
        int n = (int) (minutes * 200);
        long[] t = new long[n]; int[] c = new int[n];
        for (int i = 0; i < n; i++) { t[i] = 1_000_000L + i * 300L; c[i] = fromC + Math.round((toC - fromC) * i / (float) (n - 1)); }
        return WarmUp.of(id, 1_000_000L, 1_000_000L + (long) (minutes * 60_000), t, c);
    }

    @Test public void timesTheClimbToEightyFromTheFirstReading() {
        WarmUp w = ride(1, 10, 20, 100);
        assertTrue(w.coldStart());
        assertFalse(w.endedCold());
        assertEquals(20, w.startC); assertEquals(100, w.maxC);
        assertEquals(7.435, w.minutesToWarm, 1e-9);
        assertEquals("Started at 20 °C · 80 °C after 7.4 min · peak 100 °C", w.describe());
    }

    @Test public void readingsAreBucketedToTheHottestEveryTenSeconds() {
        WarmUp w = ride(1, 2, 20, 60);
        assertEquals(12, w.minutes.length);
        assertEquals(0f, w.minutes[0], 0); assertEquals(1 / 6f, w.minutes[1], 1e-6);
        assertTrue(w.tempC[1] > w.tempC[0]);
    }

    @Test public void aShortColdRideEndsCold() {
        WarmUp w = ride(2, 4, 31, 74);
        assertTrue(w.endedCold());
        assertNull(w.minutesToWarm);
        assertEquals("Started at 31 °C · ended at 74 °C, before reaching 80 °C", w.describe());
    }

    @Test public void aWarmStartIsNotCold() {
        WarmUp w = ride(3, 4, 88, 98);
        assertFalse(w.coldStart()); assertFalse(w.endedCold());
        assertEquals("Started warm at 88 °C · peak 98 °C", w.describe());
    }

    @Test public void patchyOrMissingReadingsGiveNothing() {
        long[] t = new long[100]; int[] c = new int[100];
        for (int i = 0; i < 100; i++) { t[i] = i * 9_000L; c[i] = 20; }
        assertNull("one reading every 9 s", WarmUp.of(1, 0, 900_000, t, c));
        for (int i = 0; i < 100; i++) { t[i] = i * 300L; c[i] = -40; }
        assertNull("unreadable bytes", WarmUp.of(1, 0, 30_000, t, c));
        for (int i = 0; i < 100; i++) { t[i] = i * 300L; c[i] = 20; }
        assertNull("readings stop 30 s into a 15 min ride", WarmUp.of(1, 0, 900_000, t, c));
    }

    @Test public void summarySaysHowLongWarmingTakesAndWhichRidesEndedCold() {
        assertEquals("From cold, the engine takes about 6 min to reach 80 °C (5 cold starts). 2 rides ended before it got there, each 5 min or shorter.",
                WarmUp.summary(Arrays.asList(ride(1, 8, 20, 100), ride(2, 8, 20, 100), ride(3, 4, 30, 75), ride(4, 4.5, 33, 76), ride(5, 4, 85, 95), ride(6, 12, 20, 100))));
        assertEquals((5.95 + 7.435) / 2, WarmUp.typicalMinutesToWarm(Arrays.asList(ride(1, 8, 20, 100), ride(2, 10, 20, 100))), 1e-9);
        assertNull(WarmUp.summary(Arrays.asList(ride(5, 4, 85, 95))));
    }
}
