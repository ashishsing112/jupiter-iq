package com.jupiteriq.app;

/** Turns the service's technical status strings into the few plain words the dashboard shows. */
final class DashboardText {
    /** A backup older than this earns a reminder on the dashboard. */
    static final long BACKUP_REMINDER_MS = 14L * 86_400_000L;

    private DashboardText() {}

    static String connection(String ble, String gps, boolean monitoring) {
        if (!monitoring) return "Rides are not being recorded";
        return scooter(ble) + "  •  " + gps(gps);
    }

    static String scooter(String ble) {
        String s = strip(ble, "BLE: ");
        if (s.startsWith("observing") || s.startsWith("status heartbeat active") || s.equals("connected") || s.startsWith("listening")
                || s.startsWith("local listener") || s.startsWith("subscribing") || s.startsWith("discovering")) return "Scooter connected";
        if (s.startsWith("Bluetooth is off")) return "Bluetooth is off";
        if (s.startsWith("paused")) return "Free for TVS Connect";
        if (s.startsWith("scanning") || s.startsWith("waiting") || s.startsWith("reconnecting") || s.startsWith("connecting")
                || s.startsWith("connection timeout") || s.startsWith("starting")) return "Looking for the scooter";
        if (s.startsWith("permission")) return "Bluetooth permission needed";
        return s.isEmpty() || s.equals("idle") || s.equals("stopped") ? "Scooter not monitored" : "Scooter: " + s;
    }

    static String gps(String gps) {
        String s = strip(gps, "GPS: ");
        if (s.startsWith("healthy")) return "GPS good";
        if (s.startsWith("off")) return "GPS sleeping until the scooter is on";
        if (s.startsWith("acquiring") || s.startsWith("no fix")) return "GPS finding position";
        if (s.startsWith("degraded") || s.startsWith("stale")) return "GPS weak";
        if (s.startsWith("unavailable")) return "GPS lost, recovering";
        if (s.startsWith("permission")) return "Location permission needed";
        if (s.startsWith("location services off")) return "Location is off";
        return s.isEmpty() || s.startsWith("monitoring off") ? "GPS off" : "GPS " + s;
    }

    static boolean backupDue(long lastBackupMs, long nowMs) { return lastBackupMs <= 0 || nowMs - lastBackupMs > BACKUP_REMINDER_MS; }

    private static String strip(String s, String prefix) {
        if (s == null) return "";
        return s.startsWith(prefix) ? s.substring(prefix.length()).trim() : s.trim();
    }
}
