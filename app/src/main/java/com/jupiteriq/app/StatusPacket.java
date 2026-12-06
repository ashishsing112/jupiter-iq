package com.jupiteriq.app;

import java.util.Calendar;

/**
 * The 20-byte {@code 5B 4A} phone-status packet, laid out exactly as TVS Connect's
 * BlePacketsProvider.sendJupiterMobileData() builds it for Jupiter variants (U279/U566/U745).
 * Without {@link Phone} data, phone-only fields are sent with the values TVS Connect uses when that data is absent;
 * this is byte-identical to the v0.5 packet that preceded native telemetry. With it, signal, battery, network type and
 * missed calls are encoded as TVS Connect does (BluetoothUtil.getIceBatteryLevel, getNetworkType, getMissedCalls).
 */
public final class StatusPacket {
    public static final int DEFAULT_OVERSPEED_KMH = 120; // TVS Connect default when the overspeed alert is off
    public static final int MIN_OVERSPEED_KMH = 20, MAX_OVERSPEED_KMH = 120;
    public static final int LENGTH = 20;

    private StatusPacket() {}

    /** The phone's own state, already in the cluster's units. */
    public static final class Phone {
        public static final Phone EMPTY = new Phone(0, 0, 0, 0);
        final int signalBars, batteryLevel, networkType, missedCalls;
        /** Signal 0–4, battery 0–5 (see {@link #batteryLevel}), network type 0/3/4/5 (see {@link #networkType}), missed calls 0–99. */
        public Phone(int signalBars, int batteryLevel, int networkType, int missedCalls) {
            this.signalBars = clamp(signalBars, 0, 4); this.batteryLevel = clamp(batteryLevel, 0, 5);
            this.networkType = networkType; this.missedCalls = clamp(missedCalls, 0, 99);
        }
        @Override public String toString() { return "signal=" + signalBars + " battery=" + batteryLevel + " network=" + networkType + " missed=" + missedCalls; }
    }

    /** Battery percentage to the cluster's six steps, as TVS Connect's getIceBatteryLevel. */
    public static int batteryLevel(int percent) {
        if (percent < 10) return 0;
        if (percent < 20) return 1;
        if (percent < 40) return 2;
        if (percent < 60) return 3;
        if (percent < 80) return 4;
        return percent <= 100 ? 5 : 0;
    }

    /** Android's TelephonyManager data network type to the cluster's code: 3 for 2G/3G, 4 for LTE, 5 for 5G, else 0. */
    public static int networkType(int telephonyType) {
        switch (telephonyType) {
            case 13: return 4;                                  // LTE
            case 20: return 5;                                  // NR (5G)
            case 2: case 3: case 8: case 10: case 15: case 16: return 3; // EDGE, UMTS, HSDPA, HSPA, HSPA+, GSM
            default: return 0;
        }
    }

    public static byte[] build(Calendar c, int overspeedLimitKmh) { return build(c, overspeedLimitKmh, Phone.EMPTY); }

    public static byte[] build(Calendar c, int overspeedLimitKmh, Phone phone) {
        int hour = c.get(Calendar.HOUR); if (hour == 0) hour = 12; // TVS Connect formats "hh": 1..12
        return new byte[]{
                0x5B, 0x4A,
                (byte) (phone.signalBars << 4 | phone.batteryLevel), // signal bars, then battery level, one hex digit each
                (byte) clampOverspeed(overspeedLimitKmh),   // overspeed alert limit (km/h)
                40,                                         // weather temperature + 40: 0 °C, TVS default without weather data
                0,
                (byte) hour, (byte) c.get(Calendar.MINUTE), (byte) c.get(Calendar.SECOND),
                (byte) c.get(Calendar.AM_PM),
                (byte) phone.missedCalls,                   // unread missed calls
                (byte) phone.networkType,                   // network type
                (byte) c.get(Calendar.DAY_OF_MONTH), (byte) (c.get(Calendar.MONTH) + 1), (byte) (c.get(Calendar.YEAR) % 100),
                0,
                0,                                          // voice assist: off
                0,                                          // find-my-vehicle: off
                0,                                          // Jupiter padding to 20 bytes
                (byte) 0xFF                                 // end byte
        };
    }

    public static int clampOverspeed(int kmh) { return clamp(kmh, MIN_OVERSPEED_KMH, MAX_OVERSPEED_KMH); }

    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
}
