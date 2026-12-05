package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.Test;

/**
 * Replays the speedometer from 5 Dec 2026, one reading a second as the service feeds it, with no GPS at all.
 * That day the phone was in power saving and GPS was stale for most of both trips, so ride detection,
 * which waited for fixes, recorded only the first 15 minutes of the morning trip and nothing of the trip to the pump.
 */
public class ScooterSpeedReplayTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    /** The service ends a ride this long after the scooter's link drops while standing. */
    private static final long LINK_GAP_MS = 60_000L;

    @Test public void bothTripsAreRecordedFromTheSpeedometerAlone() throws IOException {
        List<long[]> trips = new ArrayList<>();
        String[] lastReason = {null};
        long[] lastEnd = {0};
        RideDetector[] detector = new RideDetector[1];
        detector[0] = new RideDetector(new RideDetector.Listener() {
            @Override public void onRideStart(long t) {
                if (RideEndPolicy.shouldResume(lastReason[0], lastEnd[0], t)) trips.get(trips.size() - 1)[1] = -1;
                else trips.add(new long[]{t, -1});
            }
            @Override public void onRideStop(long t, String reason) {
                long end = reason.equals("stationary_timeout") || reason.equals("ble_disconnected_stationary") ? detector[0].getLastMovementWallMs() : t;
                trips.get(trips.size() - 1)[1] = end; lastReason[0] = reason; lastEnd[0] = end;
            }
        });

        long previous = 0;
        for (long[] s : readings()) {
            long wall = s[0] * 1000;
            if (previous > 0 && wall - previous > LINK_GAP_MS) detector[0].stop(previous, "ble_disconnected_stationary");
            detector[0].sample(wall, wall, s[1] / 3.6f);
            previous = wall;
        }
        detector[0].stop(previous, "monitoring_stopped");

        assertEquals("two trips, each joined across its stop", 2, trips.size());
        // Morning: 11:05 to 11:30, across the 3½-minute stop at 11:19 that used to end the ride.
        assertEquals(LocalTime.of(11, 5), minute(trips.get(0)[0]));
        assertEquals(LocalTime.of(11, 30), minute(trips.get(0)[1]));
        // To the pump and back: 12:19 to 12:42, across the fill-up with the scooter switched off at 12:21–12:24.
        assertEquals(LocalTime.of(12, 19), minute(trips.get(1)[0]));
        assertEquals(LocalTime.of(12, 42), minute(trips.get(1)[1]));
    }

    private static LocalTime minute(long ms) { return Instant.ofEpochMilli(ms).atZone(IST).toLocalTime().withSecond(0).withNano(0); }

    private static List<long[]> readings() throws IOException {
        List<long[]> out = new ArrayList<>();
        InputStream in = ScooterSpeedReplayTest.class.getClassLoader().getResourceAsStream("scooter-speed-2026-12-05.csv");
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
