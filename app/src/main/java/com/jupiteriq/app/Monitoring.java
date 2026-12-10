package com.jupiteriq.app;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Turning ride monitoring on and off. Opening the app turns it on; the switch in More turns it off until the app is
 * next opened, for restoring a backup or choosing another scooter.
 */
final class Monitoring {
    private Monitoring() {}

    static boolean isOn(Context c) { return prefs(c).getBoolean("monitoring", false); }

    /**
     * Until this wall-clock time Jupiter IQ leaves the scooter free for TVS Connect, which can't connect while another
     * app holds the scooter's one Bluetooth link. Monitoring keeps going on GPS. Before this, riders force-stopped the
     * app to use TVS Connect, and rides went unrecorded (13.4 km on 8 Dec 2026).
     */
    static final String PREF_PAUSE_UNTIL = "scooter_pause_until_ms";

    static long pausedUntil(Context c) {
        long until = prefs(c).getLong(PREF_PAUSE_UNTIL, 0);
        return until > System.currentTimeMillis() ? until : 0;
    }

    static void pause(Context c, long minutes) {
        prefs(c).edit().putLong(PREF_PAUSE_UNTIL, System.currentTimeMillis() + minutes * 60_000L).apply();
        if (isOn(c)) c.startService(new Intent(c, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_PAUSE_CHANGED));
    }

    static void resume(Context c) {
        prefs(c).edit().remove(PREF_PAUSE_UNTIL).apply();
        if (isOn(c)) c.startService(new Intent(c, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_PAUSE_CHANGED));
    }

    static boolean hasPermissions(Context c) {
        return granted(c, Manifest.permission.BLUETOOTH_SCAN) && granted(c, Manifest.permission.BLUETOOTH_CONNECT)
                && granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
                && (Build.VERSION.SDK_INT < 33 || granted(c, Manifest.permission.POST_NOTIFICATIONS));
    }

    static void start(Context c) {
        c.startForegroundService(new Intent(c, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));
        prefs(c).edit().putBoolean("monitoring", true).apply();
    }

    static void stop(Context c) {
        prefs(c).edit().putBoolean("monitoring", false).apply();
        c.startService(new Intent(c, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_STOP));
    }

    private static boolean granted(Context c, String permission) { return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("jupiter", Context.MODE_PRIVATE); }
}
