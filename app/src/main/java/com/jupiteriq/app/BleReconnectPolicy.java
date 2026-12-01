package com.jupiteriq.app;

/**
 * Reconnect timing, kept free of Android APIs so it can be tested.
 * After a drop the app waits in Android's background auto-connect, as TVS Connect does,
 * because rediscovery scans stopped finding the scooter during the 1 Dec 2026 ride.
 */
public final class BleReconnectPolicy {
    /** Re-arm a background connection this often in case the Bluetooth stack has stalled it. */
    public static final long AUTO_CONNECT_REFRESH_MS = 600_000L;
    public static final long SCAN_WINDOW_MS = 15_000L;
    static final long MAX_AUTO_CONNECT_DELAY_MS = 30_000L;

    private BleReconnectPolicy() {}

    /** Delay before re-arming auto-connect after the n-th consecutive failure: 1, 2, 4 … 30 s. */
    public static long autoConnectDelayMs(int attempt) {
        return Math.min(MAX_AUTO_CONNECT_DELAY_MS, 1_000L << Math.min(5, Math.max(0, attempt)));
    }
}
