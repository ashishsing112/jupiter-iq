package com.jupiteriq.app;

/** Speeds over time, in km/h, for the ride speed chart. */
public final class SpeedSeries {
    public final long[] timeMs;
    public final float[] kmh;

    public SpeedSeries(long[] timeMs, float[] kmh) { this.timeMs = timeMs; this.kmh = kmh; }

    public int size() { return timeMs.length; }

    public float max() { float m = 0; for (float v : kmh) m = Math.max(m, v); return m; }
}
