package com.jupiteriq.app;

/** Signal-loss policy kept separate from Android APIs so it can be regression-tested. */
public final class RideEndPolicy {
    public static final long GPS_STALE_MS = 30_000L;
    public static final long BOTH_SIGNALS_UNAVAILABLE_STOP_MS = 120_000L;
    public static final long GPS_ONLY_OUTAGE_STOP_MS = 600_000L;
    /** A ride that stopped and moves again within this window is one trip with a stop, not two rides. */
    public static final long RESUME_WINDOW_MS = 300_000L;

    private RideEndPolicy() {}

    /** @param scooterSpeedLive the speedometer is streaming, so the scooter itself shows whether the ride goes on */
    public static String signalLossReason(long gpsAgeMs, boolean bleConnected, long bothUnavailableMs, boolean scooterSpeedLive) {
        if (scooterSpeedLive) return null;
        if (gpsAgeMs >= GPS_ONLY_OUTAGE_STOP_MS) return "gps_unavailable_timeout";
        if (!bleConnected && gpsAgeMs >= GPS_STALE_MS && bothUnavailableMs >= BOTH_SIGNALS_UNAVAILABLE_STOP_MS) {
            return "gps_and_ble_unavailable";
        }
        return null;
    }

    /**
     * Whether a ride whose scooter link dropped is standing still. Fresh GPS decides when there is one; without it, the
     * scooter reading 0 km/h as the link dropped does. On 7 Dec 2026 the phone lost GPS half a minute after the scooter
     * was switched off, so the ride waited for signal loss and was saved as interrupted instead of switched off.
     */
    public static boolean standingAfterLinkLoss(long locationAgeMs, float rideSpeedMps, boolean scooterMayBeOff) {
        if (locationAgeMs <= GPS_STALE_MS) return rideSpeedMps <= RideDetector.STATIONARY_SPEED_MPS;
        return scooterMayBeOff;
    }

    /**
     * Where a ride lost to signal ends: at its last evidence, a GPS fix or a speedometer frame, whichever came later.
     * On 6 Dec 2026 a ride ridden on the speedometer with no fix at all was saved ending at its own start.
     */
    public static long signalLossEnd(long rideStartMs, long lastFixMs, long lastScooterFrameMs) {
        return Math.max(rideStartMs, Math.max(lastFixMs, lastScooterFrameMs));
    }

    /**
     * Whether new movement continues the previous ride. Only stops proven by stationary samples
     * qualify: a manual stop is the user's decision, and joining across signal loss would bridge an unknown gap.
     */
    public static boolean shouldResume(String previousEndReason, long previousEstimatedEndMs, long newStartMs) {
        if (!"stationary_timeout".equals(previousEndReason) && !"ble_disconnected_stationary".equals(previousEndReason)) return false;
        long gap = newStartMs - previousEstimatedEndMs;
        return gap >= 0 && gap <= RESUME_WINDOW_MS;
    }
}
