package com.jupiteriq.app;

/** Timestamp validation shared by live tracking and host-side regression tests. */
public final class LocationSamplePolicy {
    public static final long MAX_SAMPLE_AGE_MS = 15_000L;
    private LocationSamplePolicy() {}
    public static boolean isFresh(long nowMs, long sampleMs) {
        long age = nowMs - sampleMs;
        return age <= MAX_SAMPLE_AGE_MS && age >= -5_000L;
    }
}
