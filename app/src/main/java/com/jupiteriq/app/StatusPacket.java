package com.jupiteriq.app;

import java.util.Calendar;

/**
 * The 20-byte {@code 5B 4A} phone-status packet, laid out exactly as TVS Connect's
 * BlePacketsProvider.sendJupiterMobileData() builds it for Jupiter variants (U279/U566/U745).
 * Phone-only fields are sent with the values TVS Connect uses when that data is absent;
 * this is byte-identical to the v0.5 packet that preceded native telemetry.
 */
public final class StatusPacket {
    public static final int DEFAULT_OVERSPEED_KMH = 120; // TVS Connect default when the overspeed alert is off
    public static final int MIN_OVERSPEED_KMH = 20, MAX_OVERSPEED_KMH = 120;
    public static final int LENGTH = 20;

    private StatusPacket() {}

    public static byte[] build(Calendar c, int overspeedLimitKmh) {
        int hour = c.get(Calendar.HOUR); if (hour == 0) hour = 12; // TVS Connect formats "hh": 1..12
        return new byte[]{
                0x5B, 0x4A,
                0,                                          // phone network strength / battery nibbles: not shared
                (byte) clampOverspeed(overspeedLimitKmh),   // overspeed alert limit (km/h)
                40,                                         // weather temperature + 40: 0 °C, TVS default without weather data
                0,
                (byte) hour, (byte) c.get(Calendar.MINUTE), (byte) c.get(Calendar.SECOND),
                (byte) c.get(Calendar.AM_PM),
                0,                                          // missed calls: not shared
                0,                                          // network type: not shared
                (byte) c.get(Calendar.DAY_OF_MONTH), (byte) (c.get(Calendar.MONTH) + 1), (byte) (c.get(Calendar.YEAR) % 100),
                0,
                0,                                          // voice assist: off
                0,                                          // find-my-vehicle: off
                0,                                          // Jupiter padding to 20 bytes
                (byte) 0xFF                                 // end byte
        };
    }

    public static int clampOverspeed(int kmh) { return Math.max(MIN_OVERSPEED_KMH, Math.min(MAX_OVERSPEED_KMH, kmh)); }
}
