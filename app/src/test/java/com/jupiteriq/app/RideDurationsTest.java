package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.Test;

public class RideDurationsTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    /** Sample times start here: 0 means "no sample yet", as a real wall clock never reads it. */
    private static final long T = 1_796_565_000_000L;

    @Test public void speedometerAndGpsSamplesShareOneTimeline() {
        RideDurations d = new RideDurations();
        d.sample(T, 5f, true);
        d.sample(T + 1_000, 5f, false);
        d.sample(T + 900, 5f, true);   // a fix stamped before the last speedometer reading
        d.sample(T + 2_000, 0f, false);
        d.sample(T + 3_000, 0f, false);
        assertEquals(2_000, d.movingMs);
        assertEquals(1_000, d.stationaryMs);
        assertEquals("only the 0.9 s between fixes is GPS-covered", 2_100, d.gpsGapMs(T, T + 3_000));
    }

    @Test public void longGapsAreNeitherMovingNorStationary() {
        RideDurations d = new RideDurations();
        d.sample(T, 5f, true);
        d.sample(T + 60_000, 5f, true);
        d.extendTo(T + 65_000);
        assertEquals(5_000, d.movingMs);
        assertEquals(0, d.stationaryMs);
        assertEquals(60_000, d.gpsGapMs(T, T + 65_000));
    }

    @Test public void confirmationAfterTheEndIsTakenBack() {
        RideDurations d = new RideDurations();
        for (long t = 0; t <= 10_000; t += 1_000) d.sample(T + t, t < 4_000 ? 5f : 0f, true);
        d.rewindTo(T + 4_000);
        d.extendTo(T + 4_000);
        assertEquals(4_000, d.movingMs);
        assertEquals(0, d.stationaryMs);
        assertEquals(0, d.gpsGapMs(T, T + 4_000));
    }

    /** 7 Dec 2026, ride 24: after the last riding speed the scooter rolled at walking pace before it was switched off. */
    @Test public void slowRollingAfterTheLastRidingSpeedIsNotCounted() {
        RideDurations d = new RideDurations();
        for (long t = 0; t <= 3_000; t += 1_000) d.sample(T + t, 5f, false);
        for (long t = 4_000; t <= 6_000; t += 1_000) d.sample(T + t, 1.0f, false);
        for (long t = 7_000; t <= 10_000; t += 1_000) d.sample(T + t, 0f, false);
        assertEquals("before the fix: rolling counted as moving", 7_000, d.movingMs);
        d.rewindTo(T + 3_000);
        d.extendTo(T + 3_000);
        d.capTo(3_000);
        assertEquals(3_000, d.movingMs);
        assertEquals(0, d.stationaryMs);
    }

    @Test public void movingAndStationaryNeverExceedTheRide() {
        RideDurations d = new RideDurations();
        d.movingMs = 200_000; d.stationaryMs = 15_000;
        d.capTo(209_000);
        assertEquals(9_000, d.stationaryMs);
        assertEquals(200_000, d.movingMs);
        d.capTo(150_000);
        assertEquals(0, d.stationaryMs);
        assertEquals(150_000, d.movingMs);
    }

    @Test public void linkLossStandstillFromGpsOrTheSwitchedOffScooter() {
        assertTrue("fresh GPS standing", RideEndPolicy.standingAfterLinkLoss(5_000, 0f, false));
        assertFalse("fresh GPS moving", RideEndPolicy.standingAfterLinkLoss(5_000, 6f, true));
        assertTrue("7 Dec ride 24: GPS stale, scooter read 0 km/h as it went off", RideEndPolicy.standingAfterLinkLoss(34_000, 0f, true));
        assertFalse("GPS stale and the link dropped while moving: signal-loss rules decide", RideEndPolicy.standingAfterLinkLoss(34_000, 0f, false));
    }

    @Test public void stopBetweenTwoPartsIsStationaryNotAGpsGap() {
        RideDurations d = new RideDurations();
        d.sample(T, 5f, true); d.sample(T + 1_000, 5f, true);
        d.addStop(120_000);
        d.sample(T + 121_000, 5f, true); d.sample(T + 122_000, 5f, true);
        assertEquals(2_000, d.movingMs);
        assertEquals(120_000, d.stationaryMs);
        assertEquals(0, d.gpsGapMs(T, T + 122_000));
    }

    @Test public void signalLossEndsAtTheLastEvidence() {
        assertEquals(500, RideEndPolicy.signalLossEnd(100, 500, 300));
        assertEquals(900, RideEndPolicy.signalLossEnd(100, 0, 900));
        assertEquals(100, RideEndPolicy.signalLossEnd(100, 0, 50));
    }

    /**
     * 6 Dec 2026, 19:32–20:00: the phone's GPS gave no fix for the whole trip, while the speedometer streamed. The ride
     * was saved starting and ending at 19:32:18, 0 minutes long, with no moving time. Replayed here as the service feeds
     * it: one reading a second, no fixes, the trip's stop at 19:49–19:53 joined, and the link lost when the scooter was
     * switched off.
     */
    @Test public void evening6DecRideWithoutGpsKeepsItsTimes() throws IOException {
        List<long[]> readings = readings();
        RideDurations durations = new RideDurations();
        long[] ride = {0, 0}, stop = {0};
        boolean[] active = {false};
        String[] lastReason = {null};
        long[] lastEnd = {0};
        RideDetector[] detector = new RideDetector[1];
        detector[0] = new RideDetector(new RideDetector.Listener() {
            @Override public void onRideStart(long t) {
                if (RideEndPolicy.shouldResume(lastReason[0], lastEnd[0], t)) { stop[0] = t - lastEnd[0]; durations.addStop(stop[0]); }
                else { ride[0] = t; durations.reset(); }
                active[0] = true;
            }
            @Override public void onRideStop(long t, String reason) {
                long end = reason.equals("stationary_timeout") ? detector[0].getLastMovementWallMs()
                        : Math.min(RideEndPolicy.signalLossEnd(ride[0], 0, readings.get(readings.size() - 1)[0] * 1000),
                                   detector[0].getLastMovementWallMs()); // scooter off: no walking afterwards
                durations.rewindTo(end);
                durations.extendTo(end);
                durations.capTo(end - ride[0]);
                ride[1] = end; lastReason[0] = reason; lastEnd[0] = end; active[0] = false;
            }
        });
        for (long[] s : readings) {
            long wall = s[0] * 1000; float speed = s[1] / 3.6f;
            detector[0].sample(wall, wall, speed);
            if (active[0]) durations.sample(wall, speed, false);
        }
        long last = readings.get(readings.size() - 1)[0] * 1000;
        detector[0].stop(last + 10_000, "gps_unavailable_timeout");

        assertEquals(LocalTime.of(19, 32), minute(ride[0]));
        // The last reading of 5 km/h or more, the detector's movement threshold; the 4 km/h shuffle at 19:59:17 is not riding.
        assertEquals(LocalTime.of(19, 58), minute(ride[1]));
        long duration = ride[1] - ride[0];
        assertTrue("moving " + durations.movingMs, durations.movingMs > 5 * 60_000);
        assertEquals(duration, durations.movingMs + durations.stationaryMs, 2_000);
        assertTrue("the 19:49–19:53 stop was joined", stop[0] > 3 * 60_000);
        assertEquals("no GPS fix at all; the joined stop is stationary, not a gap", duration - stop[0], durations.gpsGapMs(ride[0], ride[1]));
    }

    private static LocalTime minute(long ms) { return Instant.ofEpochMilli(ms).atZone(IST).toLocalTime().withSecond(0).withNano(0); }

    private static List<long[]> readings() throws IOException {
        List<long[]> out = new ArrayList<>();
        InputStream in = RideDurationsTest.class.getClassLoader().getResourceAsStream("scooter-speed-2026-12-06-evening.csv");
        assertNotNull(in);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] p = line.split(",");
                out.add(new long[]{Long.parseLong(p[0]), Long.parseLong(p[1])});
            }
        }
        return out;
    }
}
