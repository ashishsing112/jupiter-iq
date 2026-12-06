package com.jupiteriq.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.*;
import android.os.BatteryManager;
import android.provider.CallLog;
import android.telephony.*;

/**
 * The phone's battery, signal, network type and missed calls for the status heartbeat, read the way TVS Connect reads
 * them. Each value falls back to 0, TVS Connect's "no data", when Android or a permission does not allow it:
 * network type needs READ_PHONE_STATE, missed calls READ_CALL_LOG. Nothing read here is stored or leaves the phone
 * except as these four small numbers to the scooter.
 */
final class PhoneStatusReader {
    private PhoneStatusReader() {}

    static StatusPacket.Phone read(Context c) {
        return new StatusPacket.Phone(signalBars(c), StatusPacket.batteryLevel(batteryPercent(c)), networkType(c), missedCalls(c));
    }

    private static boolean granted(Context c, String permission) { return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }

    private static int batteryPercent(Context c) {
        BatteryManager b = c.getSystemService(BatteryManager.class);
        return b == null ? 0 : b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }

    private static boolean simReady(TelephonyManager t) { return t != null && t.getSimState() == TelephonyManager.SIM_STATE_READY; }

    private static int signalBars(Context c) {
        TelephonyManager t = c.getSystemService(TelephonyManager.class);
        if (!simReady(t)) return 0;
        try { SignalStrength s = t.getSignalStrength(); return s == null ? 0 : s.getLevel(); }
        catch (RuntimeException e) { return 0; }
    }

    /** Mobile data only, as TVS Connect: on Wi-Fi or offline the cluster gets 0. */
    private static int networkType(Context c) {
        TelephonyManager t = c.getSystemService(TelephonyManager.class);
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (!simReady(t) || cm == null || !granted(c, Manifest.permission.READ_PHONE_STATE)) return 0;
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return 0;
        try { return StatusPacket.networkType(t.getDataNetworkType()); }
        catch (SecurityException e) { return 0; }
    }

    /** Unread missed calls, as TVS Connect counts them. */
    private static int missedCalls(Context c) {
        if (!granted(c, Manifest.permission.READ_CALL_LOG)) return 0;
        try (Cursor cursor = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, new String[]{CallLog.Calls._ID},
                CallLog.Calls.TYPE + "=? AND " + CallLog.Calls.IS_READ + "=?", new String[]{String.valueOf(CallLog.Calls.MISSED_TYPE), "0"}, null)) {
            return cursor == null ? 0 : cursor.getCount();
        } catch (RuntimeException e) { return 0; }
    }
}
