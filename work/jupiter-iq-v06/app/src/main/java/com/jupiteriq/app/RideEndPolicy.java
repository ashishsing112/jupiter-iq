package com.jupiteriq.app;

/** Signal-loss policy kept separate from Android APIs so it can be regression-tested. */
public final class RideEndPolicy {
    public static final long GPS_STALE_MS = 30_000L;
    public static final long BOTH_SIGNALS_UNAVAILABLE_STOP_MS = 120_000L;
    public static final long GPS_ONLY_OUTAGE_STOP_MS = 600_000L;

    private RideEndPolicy() {}

    public static String signalLossReason(long gpsAgeMs, boolean bleConnected, long bothUnavailableMs) {
        if (gpsAgeMs >= GPS_ONLY_OUTAGE_STOP_MS) return "gps_unavailable_timeout";
        if (!bleConnected && gpsAgeMs >= GPS_STALE_MS && bothUnavailableMs >= BOTH_SIGNALS_UNAVAILABLE_STOP_MS) {
            return "gps_and_ble_unavailable";
        }
        return null;
    }
}
