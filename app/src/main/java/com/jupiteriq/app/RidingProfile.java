package com.jupiteriq.app;

import java.util.Locale;

/**
 * How the rider rides, from the scooter's own frames in time order: how long the speedometer spent at each speed, and
 * the scooter's instant fuel economy at each speed. On the rides to 10 Dec 2026, 23% of riding time was stopped, and
 * economy peaked at 57 km/l at 40–49 km/h against 46 km/l at 10–19 km/h.
 */
final class RidingProfile {
    /** A longer wait between speed frames is the link dropping, not riding at the last speed. */
    static final long MAX_STEP_MS = 2_000L;
    /** A speed band needs this many economy readings to be shown. */
    static final int MIN_READINGS = 5;

    static final int STOPPED = 0, CRAWLING = 1, CRUISING = 2, OPEN_ROAD = 3;
    static final String[] TIME_BANDS = {"Stopped", "Under 20 km/h", "20–39 km/h", "40+ km/h"};
    /** Economy bands of 10 km/h from 10–19 (index 1) to 60+ (index 6); index 0, under 10 km/h, is never filled. */
    static final int ECONOMY_BANDS = 7;

    private final long[] bandMs = new long[TIME_BANDS.length];
    private final long[] economySum = new long[ECONOMY_BANDS];
    private final int[] economyCount = new int[ECONOMY_BANDS];
    private long lastSpeedMs = Long.MIN_VALUE;
    private int lastSpeed = -1;

    static int timeBand(int kmh) { return kmh <= 0 ? STOPPED : kmh < 20 ? CRAWLING : kmh < 40 ? CRUISING : OPEN_ROAD; }

    static int economyBand(int kmh) { return Math.min(kmh / 10, ECONOMY_BANDS - 1); }

    static String economyBandLabel(int band) { return band == ECONOMY_BANDS - 1 ? band * 10 + "+" : Integer.toString(band * 10); }

    static String economyBandRange(int band) { return band == ECONOMY_BANDS - 1 ? band * 10 + "+ km/h" : band * 10 + "–" + (band * 10 + 9) + " km/h"; }

    /** Adds one {@code 5A 10} or {@code 5A 19} frame; others are ignored. Frames must arrive oldest first. */
    void add(long timeMs, byte[] frame) {
        Integer speed = NativeTelemetry.speedKmh(frame);
        if (speed != null) {
            long step = timeMs - lastSpeedMs;
            if (lastSpeed >= 0 && step > 0 && step <= MAX_STEP_MS) bandMs[timeBand(lastSpeed)] += step;
            lastSpeed = speed; lastSpeedMs = timeMs;
            return;
        }
        Integer kmpl = NativeTelemetry.instantEconomyKmpl(frame);
        // 0 km/l is the scooter not reporting (idling, closing the throttle); below 10 km/h economy swings wildly.
        if (kmpl == null || kmpl <= 0 || lastSpeed < 10 || timeMs - lastSpeedMs > MAX_STEP_MS) return;
        int band = economyBand(lastSpeed);
        economySum[band] += kmpl; economyCount[band]++;
    }

    long timeMs(int band) { return bandMs[band]; }

    long totalMs() { long t = 0; for (long b : bandMs) t += b; return t; }

    /** Share of riding time in a band, 0–1. */
    double share(int band) { long total = totalMs(); return total == 0 ? 0 : bandMs[band] / (double) total; }

    /** Average instant economy in a 10 km/h band, or null with too few readings. */
    Double economy(int band) { return economyCount[band] < MIN_READINGS ? null : economySum[band] / (double) economyCount[band]; }

    int readings(int band) { return economyCount[band]; }

    /** The band with the best economy, or -1 when no band has enough readings. */
    int bestBand() {
        int best = -1;
        for (int b = 1; b < ECONOMY_BANDS; b++) if (economy(b) != null && (best < 0 || economy(b) > economy(best))) best = b;
        return best;
    }

    /** The slowest band with enough readings, or -1. */
    int slowestBand() { for (int b = 1; b < ECONOMY_BANDS; b++) if (economy(b) != null) return b; return -1; }

    /** How much better the best band is than the slowest, in percent, or null without two bands to compare. */
    Long percentMoreThanSlowest() {
        int best = bestBand(), slow = slowestBand();
        if (best < 0 || slow == best) return null;
        long more = Math.round(100 * (economy(best) / economy(slow) - 1));
        return more > 0 ? more : null;
    }

    /** "Best at 40–49 km/h: 57 km/l, 24% more than at 10–19 km/h.", or null without two bands to compare. */
    String economyTakeaway() {
        int best = bestBand(), slow = slowestBand();
        if (best < 0) return null;
        String head = String.format(Locale.ROOT, "Best at %s: %.0f km/l", economyBandRange(best), economy(best));
        Long more = percentMoreThanSlowest();
        return more == null ? head + "." : String.format(Locale.ROOT, "%s, %d%% more than at %s.", head, more, economyBandRange(slow));
    }
}
