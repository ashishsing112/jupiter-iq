package com.jupiteriq.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * How one ride's engine warmed up, from the scooter's engine temperature ({@code 5A 18} byte 8), timed from the first
 * reading, which comes when the scooter is switched on. On the rides to 10 Dec 2026 a cold engine (17–42 °C) took
 * 4–6 minutes to reach 80 °C, and the four short early-morning rides of 7–8 Dec ended before it did.
 */
final class WarmUp {
    static final int WARM_C = 80, COLD_START_C = 50;
    static final long BUCKET_MS = 10_000L;
    /** Readings start this long before ride detection, which lags the scooter being switched on. */
    static final long LEAD_MS = 120_000L;
    /** Too few readings for the time they span is a patchy link, not the engine. */
    static final double MIN_READINGS_PER_S = 0.5;
    /** Readings must span this share of the ride; the 1 Dec 09:48 ride's stopped early and read as never warming. */
    static final double MIN_COVERAGE = 0.8;
    /** Lines break where readings stop for longer than this. */
    static final float GAP_MINUTES = 0.5f;

    final long rideId, rideDurationMs;
    final float[] minutes, tempC;
    final int startC, maxC;
    final Double minutesToWarm;

    private WarmUp(long rideId, long rideDurationMs, float[] minutes, float[] tempC, int startC, int maxC, Double minutesToWarm) {
        this.rideId = rideId; this.rideDurationMs = rideDurationMs; this.minutes = minutes; this.tempC = tempC;
        this.startC = startC; this.maxC = maxC; this.minutesToWarm = minutesToWarm;
    }

    /** A ride's warm-up from its readings in time order, or null when they are too few to tell. Unreadable 0 bytes (−40 °C) are skipped. */
    static WarmUp of(long rideId, long rideStartMs, long rideEndMs, long[] timeMs, int[] engineC) {
        List<Integer> keep = new ArrayList<>();
        for (int i = 0; i < timeMs.length; i++) if (engineC[i] > -40) keep.add(i);
        if (keep.size() < 60) return null;
        long first = timeMs[keep.get(0)], last = timeMs[keep.get(keep.size() - 1)];
        if (keep.size() < MIN_READINGS_PER_S * (last - first) / 1000.0) return null;
        if (last - first < MIN_COVERAGE * (rideEndMs - Math.min(first, rideEndMs))) return null;
        int startC = engineC[keep.get(0)], maxC = Integer.MIN_VALUE;
        Double toWarm = null;
        List<float[]> buckets = new ArrayList<>();
        for (int i : keep) {
            int c = engineC[i];
            maxC = Math.max(maxC, c);
            if (toWarm == null && c >= WARM_C) toWarm = (timeMs[i] - first) / 60_000.0;
            float minute = (timeMs[i] - first) / BUCKET_MS * BUCKET_MS / 60_000f;
            float[] prev = buckets.isEmpty() ? null : buckets.get(buckets.size() - 1);
            if (prev != null && prev[0] == minute) prev[1] = Math.max(prev[1], c); else buckets.add(new float[]{minute, c});
        }
        float[] m = new float[buckets.size()], t = new float[buckets.size()];
        for (int i = 0; i < m.length; i++) { m[i] = buckets.get(i)[0]; t[i] = buckets.get(i)[1]; }
        return new WarmUp(rideId, rideEndMs - rideStartMs, m, t, startC, maxC, toWarm);
    }

    boolean coldStart() { return startC < COLD_START_C; }

    /** Started cold and never reached {@link #WARM_C}. */
    boolean endedCold() { return coldStart() && maxC < WARM_C; }

    /** "Started at 20 °C · 80 °C after 5.8 min · peak 100 °C" and the like. */
    String describe() {
        if (!coldStart()) return String.format(Locale.ROOT, "Started warm at %d °C · peak %d °C", startC, maxC);
        if (minutesToWarm == null) return String.format(Locale.ROOT, "Started at %d °C · ended at %d °C, before reaching %d °C", startC, maxC, WARM_C);
        return String.format(Locale.ROOT, "Started at %d °C · %d °C after %.1f min · peak %d °C", startC, WARM_C, minutesToWarm, maxC);
    }

    /** Median minutes from cold to {@link #WARM_C}, or null with no cold start that got there. */
    static Double typicalMinutesToWarm(List<WarmUp> rides) {
        List<Double> times = new ArrayList<>();
        for (WarmUp w : rides) if (w.coldStart() && w.minutesToWarm != null) times.add(w.minutesToWarm);
        if (times.isEmpty()) return null;
        Collections.sort(times);
        int n = times.size();
        return n % 2 == 1 ? times.get(n / 2) : (times.get(n / 2 - 1) + times.get(n / 2)) / 2;
    }

    /** What the rides say about warming up, in a sentence or two, or null with no cold start. */
    static String summary(List<WarmUp> rides) {
        int cold = 0, endedCold = 0; long longestCold = 0;
        for (WarmUp w : rides) {
            if (w.coldStart()) cold++;
            if (w.endedCold()) { endedCold++; longestCold = Math.max(longestCold, w.rideDurationMs); }
        }
        Double typical = typicalMinutesToWarm(rides);
        if (cold == 0 || typical == null) return null;
        String s = String.format(Locale.ROOT, "From cold, the engine takes about %d min to reach %d °C (%d cold %s).",
                Math.round(typical), WARM_C, cold, cold == 1 ? "start" : "starts");
        if (endedCold == 0) return s;
        long minutes = Math.max(1, (long) Math.ceil(longestCold / 60_000.0));
        return s + String.format(Locale.ROOT, " %d %s ended before it got there, %s.", endedCold, endedCold == 1 ? "ride" : "rides",
                endedCold == 1 ? "lasting " + minutes + " min" : "each " + minutes + " min or shorter");
    }
}
