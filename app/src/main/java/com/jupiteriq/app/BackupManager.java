package com.jupiteriq.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import java.io.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Full copies of the ride database to and from a file the user picks, so data survives a lost phone or a reinstall
 * without the laptop. A backup is an ordinary SQLite file that the laptop tools can also read.
 */
final class BackupManager {
    /** Tables a file must have to be taken as a Jupiter IQ backup. */
    static final Set<String> REQUIRED_TABLES = new HashSet<>(Arrays.asList("rides", "location_points", "fuel_records", "diagnostic_events"));
    private static final String SAFETY_COPY = "before-restore.db", SETTINGS_TABLE = "backup_settings";

    /** The copy a restore keeps of the data it replaced; nothing reads it back, so Free up space may remove it. */
    static File safetyCopy(Context context) { return new File(context.getFilesDir(), SAFETY_COPY); }
    /**
     * Settings a backup carries, by preferences file, so a new phone gets the status heartbeat and the rest without
     * setting them again. Monitoring itself is left out: it is turned on by hand once permissions are granted.
     */
    static final Map<String, List<String>> SETTINGS = new LinkedHashMap<>();
    static {
        SETTINGS.put("jupiter", Arrays.asList(BleManager.PREF_STATUS_HEARTBEAT, BleManager.PREF_OVERSPEED_KMH,
                RideMonitoringService.PREF_GPS_WITH_SCOOTER, RideMonitoringService.PREF_SCOOTER_SPEED, BleManager.PREF_SCOOTER_ADDRESS, Destinations.PREF_RECENT,
                BleManager.PREF_CLUSTER_NAVIGATION, BleManager.PREF_PHONE_STATUS));
        SETTINGS.put(OdometerActivity.PREFS, Arrays.asList(OdometerActivity.ACTIVE_ID, OdometerActivity.START_KM));
    }

    private BackupManager() {}

    /** What a backup file holds, shown before anything is replaced. */
    static final class Summary {
        final int schema; final long rides, fuelRecords, firstRideMs, lastRideMs; final boolean settings;
        Summary(int schema, long rides, long fuelRecords, long firstRideMs, long lastRideMs, boolean settings) {
            this.schema = schema; this.rides = rides; this.fuelRecords = fuelRecords; this.firstRideMs = firstRideMs; this.lastRideMs = lastRideMs;
            this.settings = settings;
        }
    }

    /** Writes a consistent snapshot of the live database to {@code uri}. Safe while a ride records. */
    static void backUp(Context context, Uri uri) throws IOException {
        File snapshot = new File(context.getCacheDir(), "backup-snapshot.db");
        try {
            snapshot(context, snapshot);
            addSettings(context, snapshot);
            try (InputStream in = new FileInputStream(snapshot); OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("Cannot open the chosen file");
                copy(in, out);
            }
        } finally {
            if (!snapshot.delete() && snapshot.exists()) snapshot.deleteOnExit();
        }
    }

    /** Copies the picked file aside so it can be checked and upgraded without touching the live data. */
    static File stage(Context context, Uri uri) throws IOException {
        File staged = new File(context.getCacheDir(), "restore-candidate.db");
        try (InputStream in = context.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(staged)) {
            if (in == null) throw new IOException("Cannot open the chosen file");
            copy(in, out);
        }
        return staged;
    }

    static Summary inspect(File file) throws IOException {
        SQLiteDatabase db;
        try { db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY); }
        catch (RuntimeException e) { throw new IOException("This is not a Jupiter IQ backup (not a database file)."); }
        try {
            Set<String> tables = new HashSet<>();
            try (Cursor c = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null)) { while (c.moveToNext()) tables.add(c.getString(0)); }
            String check;
            try (Cursor c = db.rawQuery("PRAGMA quick_check", null)) { check = c.moveToFirst() ? c.getString(0) : "no result"; }
            String problem = problem(db.getVersion(), tables, check);
            if (problem != null) throw new IOException(problem);
            return summarise(db);
        } finally { db.close(); }
    }

    /** The same summary for the data on the phone now. */
    static Summary current(Context context) {
        RideDatabase helper = new RideDatabase(context);
        try { return summarise(helper.getReadableDatabase()); } finally { helper.close(); }
    }

    private static Summary summarise(SQLiteDatabase db) {
        long rides, fuel, first, last;
        try (Cursor c = db.rawQuery("SELECT COUNT(*), MIN(start_ms), MAX(start_ms) FROM rides", null)) { c.moveToFirst(); rides = c.getLong(0); first = c.getLong(1); last = c.getLong(2); }
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM fuel_records", null)) { c.moveToFirst(); fuel = c.getLong(0); }
        return new Summary(db.getVersion(), rides, fuel, first, last, hasTable(db, "main", SETTINGS_TABLE));
    }

    /** "12 rides (27 Nov – 3 Dec 2026), 1 fuel record" */
    static String describe(Summary s, ZoneId zone) {
        String rides = s.rides == 1 ? "1 ride" : s.rides + " rides";
        if (s.rides > 0) {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH), y = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
            String from = Instant.ofEpochMilli(s.firstRideMs).atZone(zone).format(f), to = Instant.ofEpochMilli(s.lastRideMs).atZone(zone).format(y);
            rides += " (" + (s.rides == 1 ? to : from + " – " + to) + ")";
        }
        return rides + ", " + (s.fuelRecords == 1 ? "1 fuel record" : s.fuelRecords + " fuel records");
    }

    /** jupiter-iq-backup-20261203-1015.db */
    static String fileName(long nowMs, ZoneId zone) {
        return "jupiter-iq-backup-" + Instant.ofEpochMilli(nowMs).atZone(zone).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)) + ".db";
    }

    /** Why a file cannot be restored, or null if it can. */
    static String problem(int schema, Set<String> tables, String quickCheck) {
        if (!tables.containsAll(REQUIRED_TABLES)) return "This is not a Jupiter IQ backup (its tables are missing).";
        if (schema > RideDatabase.SCHEMA_VERSION) return "This backup was made by a newer version of Jupiter IQ. Update the app first.";
        if (schema < 1) return "This backup has no schema version, so it cannot be restored safely.";
        if (!"ok".equals(quickCheck)) return "This backup file is damaged (" + quickCheck + ").";
        return null;
    }

    /**
     * Replaces every table's rows with the staged backup's, in one transaction, after keeping a safety copy of the
     * current data. Monitoring must be off so the service is not writing. Older backups are upgraded first. The
     * backup's settings replace this phone's when it has them; returns whether it did.
     */
    @android.annotation.SuppressLint("ApplySharedPref") // Runs off the UI thread, and callers read the settings straight back.
    static boolean restore(Context context, File staged) throws IOException {
        // Opening the staged copy through the helper runs the same schema upgrades the app itself would.
        RideDatabase upgrade = new RideDatabase(context, staged.getAbsolutePath());
        try { upgrade.getWritableDatabase(); } finally { upgrade.close(); }
        snapshot(context, new File(context.getFilesDir(), SAFETY_COPY));
        RideDatabase helper = new RideDatabase(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        Map<String, Map<String, Object>> settings;
        try {
            db.execSQL("ATTACH DATABASE ? AS backup", new Object[]{staged.getAbsolutePath()});
            try {
                // Read before changing anything, so a bad settings row stops the restore rather than half-finishing it.
                settings = readSettings(db);
                db.beginTransaction();
                try {
                    for (String table : tables(db)) {
                        String columns = String.join(",", columns(db, table));
                        db.execSQL("DELETE FROM main." + table);
                        db.execSQL("INSERT INTO main." + table + "(" + columns + ") SELECT " + columns + " FROM backup." + table);
                    }
                    db.execSQL("DELETE FROM main.sqlite_sequence");
                    db.execSQL("INSERT INTO main.sqlite_sequence(name,seq) SELECT name,seq FROM backup.sqlite_sequence");
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            } finally { db.execSQL("DETACH DATABASE backup"); }
        } catch (RuntimeException e) {
            throw new IOException("Restore failed and nothing was changed: " + e.getMessage());
        } finally {
            helper.close();
            discard(staged);
        }
        if (settings == null) return false;
        for (Map.Entry<String, List<String>> file : SETTINGS.entrySet()) {
            SharedPreferences.Editor editor = context.getSharedPreferences(file.getKey(), Context.MODE_PRIVATE).edit();
            Map<String, Object> saved = settings.getOrDefault(file.getKey(), Collections.emptyMap());
            // A setting missing from the backup was at its default there, so it goes back to the default here.
            for (String key : file.getValue()) { if (saved.containsKey(key)) put(editor, key, saved.get(key)); else editor.remove(key); }
            editor.commit();
        }
        return true;
    }

    /** One setting as a backup row {file, key, type, value}, or null when there is nothing to carry. */
    static String[] encode(String file, String key, Object value) {
        String type = value instanceof Boolean ? "boolean" : value instanceof Integer ? "int" : value instanceof Long ? "long"
                : value instanceof Float ? "float" : value instanceof String ? "string" : null;
        return type == null ? null : new String[]{file, key, type, String.valueOf(value)};
    }

    static Object decode(String type, String value) {
        switch (type) {
            case "boolean": return Boolean.parseBoolean(value);
            case "int": return Integer.parseInt(value);
            case "long": return Long.parseLong(value);
            case "float": return Float.parseFloat(value);
            case "string": return value;
            default: throw new IllegalArgumentException("unknown setting type " + type);
        }
    }

    private static void put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else if (value instanceof Float) editor.putFloat(key, (Float) value);
        else editor.putString(key, (String) value);
    }

    private static void addSettings(Context context, File snapshot) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(snapshot.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        try {
            db.execSQL("CREATE TABLE " + SETTINGS_TABLE + "(file TEXT NOT NULL,key TEXT NOT NULL,type TEXT NOT NULL,value TEXT NOT NULL)");
            for (Map.Entry<String, List<String>> file : SETTINGS.entrySet()) {
                Map<String, ?> all = context.getSharedPreferences(file.getKey(), Context.MODE_PRIVATE).getAll();
                for (String key : file.getValue()) {
                    String[] row = encode(file.getKey(), key, all.get(key));
                    if (row != null) db.execSQL("INSERT INTO " + SETTINGS_TABLE + " VALUES(?,?,?,?)", row);
                }
            }
        } finally { db.close(); }
    }

    /** The attached backup's carried settings by file, or null for a backup made before settings were included. */
    private static Map<String, Map<String, Object>> readSettings(SQLiteDatabase db) {
        if (!hasTable(db, "backup", SETTINGS_TABLE)) return null;
        Map<String, Map<String, Object>> settings = new HashMap<>();
        try (Cursor c = db.rawQuery("SELECT file,key,type,value FROM backup." + SETTINGS_TABLE, null)) {
            while (c.moveToNext()) {
                List<String> carried = SETTINGS.get(c.getString(0));
                if (carried == null || !carried.contains(c.getString(1))) continue;
                settings.computeIfAbsent(c.getString(0), k -> new HashMap<>()).put(c.getString(1), decode(c.getString(2), c.getString(3)));
            }
        }
        return settings;
    }

    private static boolean hasTable(SQLiteDatabase db, String schema, String table) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + schema + ".sqlite_master WHERE type='table' AND name=?", new String[]{table})) { return c.moveToFirst(); }
    }

    /** Deletes a staged copy and any journal files SQLite left beside it. */
    static void discard(File staged) {
        if (staged == null) return;
        for (String suffix : new String[]{"", "-journal", "-wal", "-shm"}) {
            File f = new File(staged.getPath() + suffix);
            if (!f.delete() && f.exists()) f.deleteOnExit();
        }
    }

    private static void snapshot(Context context, File target) {
        if (target.exists() && !target.delete()) throw new IllegalStateException("Cannot replace " + target.getName());
        RideDatabase helper = new RideDatabase(context);
        try { helper.getWritableDatabase().execSQL("VACUUM INTO ?", new Object[]{target.getAbsolutePath()}); }
        finally { helper.close(); }
    }

    private static List<String> tables(SQLiteDatabase db) {
        List<String> names = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT name FROM main.sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name<>'android_metadata'"
                + " AND name IN (SELECT name FROM backup.sqlite_master WHERE type='table') ORDER BY name", null)) {
            while (c.moveToNext()) names.add(c.getString(0));
        }
        return names;
    }

    private static List<String> columns(SQLiteDatabase db, String table) {
        List<String> names = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT name FROM pragma_table_info(?, 'main')", new String[]{table})) { while (c.moveToNext()) names.add(c.getString(0)); }
        return names;
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[1 << 16];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
    }
}
