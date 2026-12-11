package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class RideHistoryTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long NOW = 1796204943144L; // Wed 2 Dec 2026, 15:19 IST

    private static RideRecord ride(long id, long startMs, double gpsKm, Double scooterKm, String scooterStatus, long movingMs) {
        return new RideRecord(id, startMs, startMs + 600_000L, 600_000L, movingMs, 0L, gpsKm, 50, scooterKm, scooterStatus,
                null, null, 100.0, "complete", "ble_disconnected_stationary", "good");
    }

    @Test public void completeOdometerDistanceWinsOverGps() {
        assertEquals(4.2, ride(15, 0, 4.18, 4.2, "complete", 1).distanceKm(), 0);
        assertTrue(ride(15, 0, 4.18, 4.2, "complete", 1).distanceFromScooter());
        // Ride 12: Bluetooth dropped after 55 s, so the odometer saw only part of the ride.
        assertEquals(2.5, ride(12, 0, 2.5, 0.3, "partial", 1).distanceKm(), 0);
        assertEquals(2.5, ride(1, 0, 2.5, null, null, 1).distanceKm(), 0);
    }

    @Test public void movingAverageNeedsMovingTime() {
        assertEquals(18.0, ride(15, 0, 4.2, 4.2, "complete", 840_000L).movingAverageKmh(), 1e-9);
        assertNull(ride(1, 0, 1, null, null, 0).movingAverageKmh());
    }

    @Test public void periodsStartAtLocalMidnightMondayAndFirstOfMonth() {
        assertEquals(1796149800000L, RideHistory.startOfDay(NOW, IST));   // 2 Dec 00:00 IST
        assertEquals(1795977000000L, RideHistory.startOfWeek(NOW, IST));  // Mon 30 Nov 00:00 IST
        assertEquals(1796063400000L, RideHistory.startOfMonth(NOW, IST)); // 1 Dec 00:00 IST
    }

    @Test public void totalsCountRidesStartingInThePeriod() {
        List<RideRecord> rides = Arrays.asList(
                ride(16, 1796185542000L, 3.68, 3.7, "complete", 679_000L),   // 2 Dec 09:55
                ride(15, 1796129177000L, 4.18, 4.2, "complete", 825_000L),   // 1 Dec 18:16
                ride(9, 1795950000000L, 2.0, null, null, 300_000L));          // 29 Nov
        RideHistory.Totals today = RideHistory.totals(rides, RideHistory.startOfDay(NOW, IST), Long.MAX_VALUE);
        assertEquals(1, today.rides); assertEquals(3.7, today.km, 1e-9); assertEquals(679_000L, today.movingMs);
        RideHistory.Totals month = RideHistory.totals(rides, RideHistory.startOfMonth(NOW, IST), Long.MAX_VALUE);
        assertEquals(2, month.rides); assertEquals(7.9, month.km, 1e-9);
        assertEquals(3, RideHistory.totals(rides, Long.MIN_VALUE, Long.MAX_VALUE).rides);
    }

    @Test public void dayLabelsAreRelativeNearToday() {
        assertEquals("Today", RideHistory.dayLabel(1796185542000L, NOW, IST));
        assertEquals("Yesterday", RideHistory.dayLabel(1796129177000L, NOW, IST));
        assertEquals("Sat, 28 Nov", RideHistory.dayLabel(1795853255682L, NOW, IST));
        assertEquals("09:55", RideHistory.clock(1796185542000L, IST));
    }

    @Test public void wordingIsPlain() {
        assertEquals("14 min", RideHistory.duration(825_000L)); // 13.75 min
        assertEquals("1 h 31 min", RideHistory.duration(5_451_000L));
        assertEquals("4.2 km", RideHistory.distance(4.2));
        assertEquals("26 km", RideHistory.distance(25.6));
        assertEquals("Scooter switched off", RideHistory.endReason("ble_disconnected_stationary"));
        assertEquals("End not recorded", RideHistory.endReason(null));
        assertEquals("something new", RideHistory.endReason("something_new"));
    }

    @Test public void dayInSentenceLowersOnlyTodayAndYesterday() {
        assertEquals("today", RideHistory.dayInSentence(NOW, NOW, IST));
        assertEquals("yesterday", RideHistory.dayInSentence(NOW - 86_400_000L, NOW, IST));
        assertEquals("Mon, 30 Nov", RideHistory.dayInSentence(NOW - 2 * 86_400_000L, NOW, IST));
    }

    @Test public void aRideMarkedAsNotARideSaysSoInTheRidesList() {
        RideRecord walk = new RideRecord(39, 0, 104_000L, 104_000L, 30_000L, 30_000L, 0.24, 13.4, null, null, null, null, 54.8,
                "interrupted", "gps_and_ble_unavailable", "interrupted", true);
        assertTrue(walk.walk);
        assertEquals("Not a ride: not counted in totals", HistoryActivity.problem(walk));
    }
}
