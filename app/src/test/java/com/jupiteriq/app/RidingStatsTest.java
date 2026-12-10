package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.time.*;
import java.util.*;
import org.junit.Test;

public class RidingStatsTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private static long at(int month, int day, int hour) { return LocalDateTime.of(2026, month, day, hour, 0).atZone(IST).toInstant().toEpochMilli(); }

    private static RideRecord ride(long startMs, double km) {
        return new RideRecord(startMs, startMs, startMs + 600_000L, 600_000L, 500_000L, 100_000L, km, 30, km, "complete",
                null, null, 100.0, "complete", "ble_disconnected_stationary", "good");
    }

    /** The rides of 27 Nov to 7 Dec 2026 as the phone recorded them, one ride per day with that day's total. */
    private static List<RideRecord> lateNovemberToDecember7() {
        return Arrays.asList(ride(at(11, 27, 17), 1.0), ride(at(11, 28, 13), 16.7), ride(at(11, 30, 9), 8.6), ride(at(12, 1, 9), 56.0),
                ride(at(12, 2, 9), 3.7), ride(at(12, 3, 9), 6.9), ride(at(12, 4, 18), 3.2), ride(at(12, 5, 11), 4.3),
                ride(at(12, 6, 18), 7.7), ride(at(12, 7, 6), 4.1));
    }

    @Test public void streakCountsBackFromToday() {
        List<RideRecord> rides = lateNovemberToDecember7();
        assertEquals("30 Nov to 7 Dec, every day", 8, RidingStats.streakDays(rides, at(12, 7, 20), IST));
        assertEquals("still alive on 8 Dec until a ride", 8, RidingStats.streakDays(rides, at(12, 8, 9), IST));
        assertEquals("broken on 9 Dec", 0, RidingStats.streakDays(rides, at(12, 9, 9), IST));
        assertEquals(Arrays.asList("30", "1", "2", "3", "4", "5", "6", "7"), RidingStats.streakLabels(8, at(12, 7, 20), IST, true, 8));
        assertEquals(Arrays.asList("6", "7"), RidingStats.streakLabels(8, at(12, 8, 9), IST, false, 2));
        assertEquals("the 4 Dec ride was day 5", 5, RidingStats.streakOn(rides, at(12, 4, 18), IST));
    }

    @Test public void lastSevenDaysEndToday() {
        double[] km = RidingStats.lastSevenDaysKm(lateNovemberToDecember7(), at(12, 7, 20), IST);
        assertArrayEquals(new double[]{56.0, 3.7, 6.9, 3.2, 4.3, 7.7, 4.1}, km, 1e-9);
        assertArrayEquals(new String[]{"T", "W", "T", "F", "S", "S", "M"}, RidingStats.lastSevenDayLabels(at(12, 7, 20), IST));
        assertArrayEquals(new int[]{1, 1, 1, 1, 1, 1, 1}, RidingStats.lastSevenDaysTrips(lateNovemberToDecember7(), at(12, 7, 20), IST));
    }

    @Test public void nextOdometerMilestone() {
        assertEquals(1350, RidingStats.nextMilestoneKm(1349.6), 1e-9);
        assertEquals(1400, RidingStats.nextMilestoneKm(1350.0), 1e-9);
        assertEquals(0.992, RidingStats.milestoneProgress(1349.6), 1e-9);
        assertEquals("400 m", RidingStats.remaining(1350 - 1349.6));
        assertEquals("12.5 km", RidingStats.remaining(12.5));
        assertEquals("the next ride from 1,349.6 to 1,351.2 passes 1,350", 1350.0, RidingStats.milestonePassed(1349.6, 1351.2), 1e-9);
        assertEquals("landing exactly on it counts", 1350.0, RidingStats.milestonePassed(1349.6, 1350.0), 1e-9);
        assertNull("7 Dec, 10:21 ride: 1,348.1 to 1,349.6", RidingStats.milestonePassed(1348.1, 1349.6));
        assertNull("starting on a milestone is not passing it", RidingStats.milestonePassed(1350.0, 1351.0));
        assertNull(RidingStats.milestonePassed(null, 1351.0));
    }

    @Test public void costPerKmPrefersMeasuredFillUps() {
        FuelLog.Fill a = new FuelLog.Fill(1, 1, 3.32, 339.04, 1230.4, true, "photo", null);
        FuelLog.Fill b = new FuelLog.Fill(2, 2, 3.12, 318.61, 1329.4, true, "scooter", null);
        Double measured = RidingStats.costPerKm(FuelLog.summarise(Arrays.asList(a, b)), 38);
        assertEquals("₹318.61 over 99 km", 3.218, measured, 0.001);
        Double fromPrice = RidingStats.costPerKm(FuelLog.summarise(Collections.singletonList(b)), 38);
        assertEquals("₹102.1 a litre at 38 km/l", 2.687, fromPrice, 0.001);
        assertNull(RidingStats.costPerKm(FuelLog.summarise(Collections.emptyList()), 38));
    }
}
