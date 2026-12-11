package com.jupiteriq.app;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.text.DateFormat;
import java.util.*;

public final class RideDatabase extends SQLiteOpenHelper {
    private static final String NAME = "jupiter_iq.db";
    static final int SCHEMA_VERSION = 9;
    // Dashboard photograph observed at approximately 17:47 IST on 28 Nov 2026.
    private static final long KNOWN_CALIBRATION_END_MS = 1_795_868_279_000L;

    public RideDatabase(Context context) { super(context, NAME, null, SCHEMA_VERSION); }

    /** Opens another copy of the database, such as a backup being restored, upgrading it to the current schema. */
    RideDatabase(Context context, String absolutePath) { super(context, absolutePath, null, SCHEMA_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE rides(id INTEGER PRIMARY KEY AUTOINCREMENT,start_ms INTEGER NOT NULL,end_ms INTEGER,distance_m REAL NOT NULL DEFAULT 0,duration_ms INTEGER NOT NULL DEFAULT 0,max_speed_mps REAL NOT NULL DEFAULT 0,avg_speed_mps REAL NOT NULL DEFAULT 0,status TEXT NOT NULL,session_closed_ms INTEGER,estimated_end_ms INTEGER,last_valid_gps_ms INTEGER,moving_duration_ms INTEGER NOT NULL DEFAULT 0,stationary_duration_ms INTEGER NOT NULL DEFAULT 0,gps_unavailable_duration_ms INTEGER NOT NULL DEFAULT 0,termination_reason TEXT,termination_confidence TEXT,gps_coverage_percentage REAL,data_quality_status TEXT NOT NULL DEFAULT 'unknown',rejected_points INTEGER NOT NULL DEFAULT 0,rejected_distance_m REAL NOT NULL DEFAULT 0,"
                + NATIVE_COLUMNS + "," + WALK_COLUMN + ")");
        db.execSQL("CREATE TABLE location_points(id INTEGER PRIMARY KEY AUTOINCREMENT,ride_id INTEGER NOT NULL,timestamp_ms INTEGER NOT NULL,latitude REAL NOT NULL,longitude REAL NOT NULL,accuracy_m REAL,speed_mps REAL,altitude_m REAL,FOREIGN KEY(ride_id) REFERENCES rides(id))");
        db.execSQL("CREATE TABLE telemetry(id INTEGER PRIMARY KEY AUTOINCREMENT,ride_id INTEGER,timestamp_ms INTEGER NOT NULL,characteristic TEXT NOT NULL,hex TEXT NOT NULL,frame_type TEXT,candidate_speed_kmh INTEGER,gps_speed_kmh REAL)");
        db.execSQL("CREATE TABLE fuel_records(id INTEGER PRIMARY KEY AUTOINCREMENT,timestamp_ms INTEGER NOT NULL,litres REAL NOT NULL,cost REAL NOT NULL,odometer_km REAL,notes TEXT," + FUEL_COLUMNS + ")");
        db.execSQL("CREATE TABLE diagnostic_events(id INTEGER PRIMARY KEY AUTOINCREMENT,ride_id INTEGER,timestamp_ms INTEGER NOT NULL,event_type TEXT NOT NULL,detail TEXT)");
        db.execSQL("CREATE TABLE odometer_checks(id INTEGER PRIMARY KEY AUTOINCREMENT,start_ms INTEGER NOT NULL,start_km REAL NOT NULL,end_ms INTEGER,end_km REAL,distance_km REAL,source TEXT NOT NULL DEFAULT 'trip_a')");
        db.execSQL("CREATE INDEX telemetry_time ON telemetry(timestamp_ms)");
        db.execSQL("CREATE INDEX points_ride ON location_points(ride_id)");
        createBleCaptureTables(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE telemetry ADD COLUMN gps_speed_kmh REAL");
            db.execSQL("CREATE TABLE diagnostic_events(id INTEGER PRIMARY KEY AUTOINCREMENT,ride_id INTEGER,timestamp_ms INTEGER NOT NULL,event_type TEXT NOT NULL,detail TEXT)");
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE odometer_checks(id INTEGER PRIMARY KEY AUTOINCREMENT,start_ms INTEGER NOT NULL,start_km REAL NOT NULL,end_ms INTEGER,end_km REAL,distance_km REAL,source TEXT NOT NULL DEFAULT 'trip_a')");
        }
        if (oldVersion < 4) {
            String[] additions = {
                "session_closed_ms INTEGER", "estimated_end_ms INTEGER", "last_valid_gps_ms INTEGER",
                "moving_duration_ms INTEGER NOT NULL DEFAULT 0", "stationary_duration_ms INTEGER NOT NULL DEFAULT 0",
                "gps_unavailable_duration_ms INTEGER NOT NULL DEFAULT 0", "termination_reason TEXT",
                "termination_confidence TEXT", "gps_coverage_percentage REAL",
                "data_quality_status TEXT NOT NULL DEFAULT 'legacy'", "rejected_points INTEGER NOT NULL DEFAULT 0",
                "rejected_distance_m REAL NOT NULL DEFAULT 0"
            };
            for (String column : additions) db.execSQL("ALTER TABLE rides ADD COLUMN " + column);
            ContentValues calibration = new ContentValues();
            calibration.put("end_ms", KNOWN_CALIBRATION_END_MS);
            calibration.put("end_km", 1230.4);
            calibration.put("distance_km", 27.4);
            db.update("odometer_checks", calibration, "end_ms IS NULL AND ABS(start_km-1203.0)<0.01 AND source='trip_a'", null);
        }
        if (oldVersion < 5) createBleCaptureTables(db);
        if (oldVersion < 6) {
            for (String column : NATIVE_COLUMNS.split(",")) db.execSQL("ALTER TABLE rides ADD COLUMN " + column);
            backfillNativeDistances(db);
        }
        // Schema 7 judges coverage by uncovered GPS distance as well as time, so earlier rides are re-checked.
        if (oldVersion == 6) backfillNativeDistances(db);
        // Schema 8: whether a fill-up filled the tank (null for earlier ones: not recorded) and where its odometer came from.
        if (oldVersion < 8) for (String column : FUEL_COLUMNS.split(",")) db.execSQL("ALTER TABLE fuel_records ADD COLUMN " + column);
        // Schema 9: rides the rider marked as not a ride (named walk when added), kept but left out of totals, stats and streaks.
        if (oldVersion < 9) db.execSQL("ALTER TABLE rides ADD COLUMN " + WALK_COLUMN);
    }

    private static final String WALK_COLUMN = "walk INTEGER NOT NULL DEFAULT 0";

    private static final String FUEL_COLUMNS = "full_tank INTEGER,odometer_source TEXT";

    // Scooter odometer distance, stored beside GPS distance and never replacing it.
    private static final String NATIVE_COLUMNS = "native_start_odometer_km REAL,native_end_odometer_km REAL,native_distance_km REAL,native_distance_status TEXT";

    /** Derives each ride's scooter distance from 5A 10 frames already captured live. */
    private static void backfillNativeDistances(SQLiteDatabase db) {
        try (Cursor rides = db.rawQuery("SELECT id,start_ms,COALESCE(end_ms,start_ms) FROM rides", null)) {
            while (rides.moveToNext()) {
                long id = rides.getLong(0), start = rides.getLong(1), end = rides.getLong(2);
                long[] firstMs = new long[1], lastMs = new long[1];
                Double first = odometerAt(db, start - NativeTelemetry.PRE_RIDE_MS, end + NativeTelemetry.COVERAGE_MARGIN_MS, "ASC", firstMs);
                Double last = odometerAt(db, start - NativeTelemetry.PRE_RIDE_MS, end + NativeTelemetry.COVERAGE_MARGIN_MS, "DESC", lastMs);
                if (first == null) continue;
                writeNative(db, id, first, last, NativeTelemetry.coverageStatus(firstMs[0], lastMs[0], start, end, uncoveredGpsKm(db, id, start, end, firstMs[0], lastMs[0])));
            }
        }
    }

    /**
     * GPS distance of a ride's track before the first or after the last scooter reading; gaps count as straight lines.
     * Points after the ride's end only confirmed the stop, so their drift is left out.
     */
    private static double uncoveredGpsKm(SQLiteDatabase db, long rideId, long rideStartMs, long rideEndMs, long firstMs, long lastMs) {
        double km = 0; double[] prev = null; boolean prevOutside = false;
        try (Cursor c = db.rawQuery("SELECT timestamp_ms,latitude,longitude FROM location_points WHERE ride_id=? AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms",
                new String[]{Long.toString(rideId), Long.toString(rideStartMs), Long.toString(rideEndMs)})) {
            while (c.moveToNext()) {
                long t = c.getLong(0); double[] p = {c.getDouble(1), c.getDouble(2)};
                boolean outside = t < firstMs || t > lastMs;
                if (prev != null && (outside || prevOutside)) km += NativeTelemetry.gpsKm(prev[0], prev[1], p[0], p[1]);
                prev = p; prevOutside = outside;
            }
        }
        return km;
    }

    public synchronized double uncoveredGpsKm(long rideId, long rideStartMs, long rideEndMs, long firstMs, long lastMs) {
        return uncoveredGpsKm(getReadableDatabase(), rideId, rideStartMs, rideEndMs, firstMs, lastMs);
    }

    private static Double odometerAt(SQLiteDatabase db, long fromMs, long toMs, String order, long[] timeOut) {
        try (Cursor c = db.rawQuery("SELECT p.timestamp_ms,p.payload FROM ble_raw_packets p JOIN ble_connection_sessions s ON s.id=p.session_id "
                + "WHERE s.recording_mode!='offline_import' AND p.direction='RX' AND p.frame_key='5A 10' AND p.payload_length>=6 "
                + "AND p.timestamp_ms BETWEEN ? AND ? ORDER BY p.timestamp_ms " + order + " LIMIT 1", new String[]{Long.toString(fromMs), Long.toString(toMs)})) {
            if (!c.moveToFirst()) return null;
            timeOut[0] = c.getLong(0); return NativeTelemetry.odometerKm(c.getBlob(1));
        }
    }

    private static void writeNative(SQLiteDatabase db, long rideId, Double startKm, Double endKm, String status) {
        Double distance = "complete".equals(status) ? NativeTelemetry.rideDistanceKm(startKm, endKm) : null;
        ContentValues v = new ContentValues();
        if (startKm == null) v.putNull("native_start_odometer_km"); else v.put("native_start_odometer_km", startKm);
        if (endKm == null) v.putNull("native_end_odometer_km"); else v.put("native_end_odometer_km", endKm);
        if (distance == null) v.putNull("native_distance_km"); else v.put("native_distance_km", distance);
        v.put("native_distance_status", distance == null && "complete".equals(status) ? "implausible" : status);
        db.update("rides", v, "id=?", new String[]{Long.toString(rideId)});
    }

    /** Records the scooter odometer readings bracketing a ride; status is recording, complete or partial. */
    public synchronized void updateNativeDistance(long rideId, Double startKm, Double endKm, String status) {
        writeNative(getWritableDatabase(), rideId, startKm, endKm, status);
    }

    private static void createBleCaptureTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_connection_sessions(id TEXT PRIMARY KEY,start_ms INTEGER NOT NULL,start_elapsed_ns INTEGER NOT NULL,end_ms INTEGER,end_elapsed_ns INTEGER,address TEXT,recording_mode TEXT NOT NULL,end_reason TEXT,packet_count INTEGER NOT NULL DEFAULT 0,byte_count INTEGER NOT NULL DEFAULT 0,import_source TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_gatt_inventory(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id TEXT NOT NULL,item_kind TEXT NOT NULL,service_uuid TEXT,characteristic_uuid TEXT,descriptor_uuid TEXT,properties INTEGER,permissions INTEGER,FOREIGN KEY(session_id) REFERENCES ble_connection_sessions(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_connection_events(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id TEXT,timestamp_ms INTEGER NOT NULL,elapsed_ns INTEGER NOT NULL,event_type TEXT NOT NULL,detail TEXT,callback_status INTEGER,FOREIGN KEY(session_id) REFERENCES ble_connection_sessions(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_raw_packets(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id TEXT NOT NULL,sequence_no INTEGER NOT NULL,timestamp_ms INTEGER NOT NULL,elapsed_ns INTEGER NOT NULL,direction TEXT NOT NULL,event_type TEXT NOT NULL,service_uuid TEXT,characteristic_uuid TEXT,descriptor_uuid TEXT,payload BLOB NOT NULL,payload_hex TEXT NOT NULL,payload_length INTEGER NOT NULL,callback_status INTEGER,operation_id TEXT,frame_key TEXT NOT NULL,decoder_version TEXT NOT NULL,processing_status TEXT NOT NULL DEFAULT 'captured',FOREIGN KEY(session_id) REFERENCES ble_connection_sessions(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_frame_statistics(id INTEGER PRIMARY KEY AUTOINCREMENT,session_id TEXT NOT NULL,direction TEXT NOT NULL,frame_key TEXT NOT NULL,payload_length INTEGER NOT NULL,occurrences INTEGER NOT NULL DEFAULT 0,first_ms INTEGER NOT NULL,last_ms INTEGER NOT NULL,UNIQUE(session_id,direction,frame_key,payload_length))");
        db.execSQL("CREATE TABLE IF NOT EXISTS ble_decoded_values(id INTEGER PRIMARY KEY AUTOINCREMENT,raw_packet_id INTEGER,session_id TEXT NOT NULL,timestamp_ms INTEGER NOT NULL,decoder_name TEXT NOT NULL,decoder_version TEXT NOT NULL,field_name TEXT NOT NULL,numeric_value REAL,text_value TEXT,unit TEXT,confidence TEXT NOT NULL,evidence_status TEXT NOT NULL,FOREIGN KEY(raw_packet_id) REFERENCES ble_raw_packets(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS dashboard_observations(id INTEGER PRIMARY KEY AUTOINCREMENT,timestamp_ms INTEGER NOT NULL,ride_id INTEGER,session_id TEXT,observation_type TEXT NOT NULL,numeric_value REAL,text_value TEXT,unit TEXT,notes TEXT)");
        db.execSQL("CREATE INDEX IF NOT EXISTS ble_packets_session_time ON ble_raw_packets(session_id,timestamp_ms)");
        db.execSQL("CREATE INDEX IF NOT EXISTS ble_packets_frame ON ble_raw_packets(frame_key,payload_length)");
        db.execSQL("CREATE INDEX IF NOT EXISTS ble_events_session_time ON ble_connection_events(session_id,timestamp_ms)");
    }

    public synchronized long startRide(long timestamp) {
        ContentValues v = new ContentValues(); v.put("start_ms", timestamp); v.put("status", "recording");
        v.put("data_quality_status", "recording"); return getWritableDatabase().insertOrThrow("rides", null, v);
    }

    /** Puts a finished ride back into recording so a short stop does not split the trip. */
    public synchronized void reopenRide(long id) {
        ContentValues v = new ContentValues(); v.put("status", "recording"); v.put("data_quality_status", "recording");
        v.putNull("termination_reason"); v.putNull("termination_confidence");
        getWritableDatabase().update("rides", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void closeOrphanedRides(long now) {
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT r.id,r.start_ms,COALESCE((SELECT MAX(timestamp_ms) FROM location_points p WHERE p.ride_id=r.id),r.start_ms) FROM rides r WHERE r.status='recording'", null)) {
            while (c.moveToNext()) {
                long id = c.getLong(0), start = c.getLong(1), estimated = c.getLong(2);
                ContentValues v = new ContentValues(); v.put("end_ms", estimated); v.put("estimated_end_ms", estimated);
                v.put("session_closed_ms", now); v.put("duration_ms", Math.max(0, estimated - start));
                v.put("status", "interrupted"); v.put("termination_reason", "service_restarted");
                v.put("termination_confidence", "low"); v.put("data_quality_status", "interrupted");
                db.update("rides", v, "id=?", new String[]{Long.toString(id)});
            }
        }
    }

    public synchronized void addLocation(long rideId, long timestamp, double lat, double lon, float accuracy, float speed, double altitude) {
        ContentValues v = new ContentValues(); v.put("ride_id", rideId); v.put("timestamp_ms", timestamp);
        v.put("latitude", lat); v.put("longitude", lon); v.put("accuracy_m", accuracy); v.put("speed_mps", speed); v.put("altitude_m", altitude);
        getWritableDatabase().insert("location_points", null, v);
    }

    public synchronized void updateRide(long id, long start, long now, double distance, float maxSpeed,
                                        long movingMs, long stationaryMs, long gpsUnavailableMs,
                                        long lastValidGpsMs, int rejectedPoints, double rejectedDistanceM) {
        ContentValues v = rideValues(start, now, distance, maxSpeed, movingMs, stationaryMs, gpsUnavailableMs,
                lastValidGpsMs, rejectedPoints, rejectedDistanceM);
        getWritableDatabase().update("rides", v, "id=?", new String[]{Long.toString(id)});
    }

    public synchronized void finishRide(long id, long start, long estimatedEnd, long sessionClosed,
                                        double distance, float maxSpeed, long movingMs, long stationaryMs,
                                        long gpsUnavailableMs, long lastValidGpsMs, int rejectedPoints,
                                        double rejectedDistanceM, String reason, String confidence) {
        long duration = Math.max(0, estimatedEnd - start);
        ContentValues v = rideValues(start, estimatedEnd, distance, maxSpeed, movingMs, stationaryMs,
                gpsUnavailableMs, lastValidGpsMs, rejectedPoints, rejectedDistanceM);
        double coverage = duration <= 0 ? 0 : Math.max(0, Math.min(100, 100.0 * (duration - Math.min(duration, gpsUnavailableMs)) / duration));
        String quality = confidence.equals("low") || coverage < 60 ? "interrupted" : coverage < 90 ? "partial" : "good";
        v.put("end_ms", estimatedEnd); v.put("estimated_end_ms", estimatedEnd); v.put("session_closed_ms", sessionClosed);
        v.put("termination_reason", reason); v.put("termination_confidence", confidence); v.put("gps_coverage_percentage", coverage);
        v.put("data_quality_status", quality); v.put("status", quality.equals("interrupted") ? "interrupted" : "complete");
        getWritableDatabase().update("rides", v, "id=?", new String[]{Long.toString(id)});
    }

    private static ContentValues rideValues(long start, long end, double distance, float maxSpeed,
                                             long movingMs, long stationaryMs, long gpsUnavailableMs,
                                             long lastValidGpsMs, int rejectedPoints, double rejectedDistanceM) {
        ContentValues v = new ContentValues(); long duration = Math.max(0, end - start);
        v.put("distance_m", distance); v.put("duration_ms", duration); v.put("max_speed_mps", maxSpeed);
        v.put("avg_speed_mps", distance / Math.max(1, movingMs / 1000.0)); v.put("moving_duration_ms", movingMs);
        v.put("stationary_duration_ms", stationaryMs); v.put("gps_unavailable_duration_ms", gpsUnavailableMs);
        v.put("last_valid_gps_ms", lastValidGpsMs); v.put("rejected_points", rejectedPoints); v.put("rejected_distance_m", rejectedDistanceM);
        return v;
    }

    public synchronized void addTelemetry(Long rideId, long timestamp, String characteristic, String hex, TelemetryDecoder.Frame frame, float gpsSpeedKmh) {
        ContentValues v = new ContentValues(); if (rideId == null) v.putNull("ride_id"); else v.put("ride_id", rideId);
        v.put("timestamp_ms", timestamp); v.put("characteristic", characteristic); v.put("hex", hex); v.put("frame_type", frame.type);
        if (frame.candidateSpeedKmh != null) v.put("candidate_speed_kmh", frame.candidateSpeedKmh); v.put("gps_speed_kmh", gpsSpeedKmh);
        getWritableDatabase().insert("telemetry", null, v);
    }

    public synchronized void addDiagnostic(Long rideId, String type, String detail) {
        ContentValues v = new ContentValues(); if (rideId == null) v.putNull("ride_id"); else v.put("ride_id", rideId);
        v.put("timestamp_ms", System.currentTimeMillis()); v.put("event_type", type); v.put("detail", detail);
        getWritableDatabase().insert("diagnostic_events", null, v);
    }

    public synchronized void startBleSession(String id, long wallMs, long elapsedNanos, String address, String mode) {
        ContentValues v = new ContentValues(); v.put("id", id); v.put("start_ms", wallMs); v.put("start_elapsed_ns", elapsedNanos);
        v.put("address", address); v.put("recording_mode", mode); getWritableDatabase().insertWithOnConflict("ble_connection_sessions", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public synchronized void endBleSession(String id, long wallMs, long elapsedNanos, String reason) {
        if (id == null) return; ContentValues v = new ContentValues(); v.put("end_ms", wallMs); v.put("end_elapsed_ns", elapsedNanos); v.put("end_reason", reason);
        getWritableDatabase().update("ble_connection_sessions", v, "id=?", new String[]{id});
    }

    public synchronized void addBleEvent(String sessionId, long wallMs, long elapsedNanos, String type, String detail, Integer status) {
        ContentValues v = new ContentValues(); if (sessionId == null) v.putNull("session_id"); else v.put("session_id", sessionId);
        v.put("timestamp_ms", wallMs); v.put("elapsed_ns", elapsedNanos); v.put("event_type", type); v.put("detail", detail);
        if (status == null) v.putNull("callback_status"); else v.put("callback_status", status);
        getWritableDatabase().insert("ble_connection_events", null, v);
    }

    public synchronized void addGattItem(String sessionId, String kind, String serviceUuid, String characteristicUuid,
                                         String descriptorUuid, Integer properties, Integer permissions) {
        ContentValues v = new ContentValues(); v.put("session_id", sessionId); v.put("item_kind", kind); v.put("service_uuid", serviceUuid);
        v.put("characteristic_uuid", characteristicUuid); v.put("descriptor_uuid", descriptorUuid);
        if (properties != null) v.put("properties", properties); if (permissions != null) v.put("permissions", permissions);
        getWritableDatabase().insert("ble_gatt_inventory", null, v);
    }

    public synchronized long addRawBlePacket(RawBlePacket packet) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            ContentValues v = new ContentValues(); v.put("session_id", packet.sessionId); v.put("sequence_no", packet.sequence);
            v.put("timestamp_ms", packet.timestampMs); v.put("elapsed_ns", packet.elapsedNanos); v.put("direction", packet.direction);
            v.put("event_type", packet.eventType); v.put("service_uuid", packet.serviceUuid); v.put("characteristic_uuid", packet.characteristicUuid);
            v.put("descriptor_uuid", packet.descriptorUuid); v.put("payload", packet.payload()); v.put("payload_hex", packet.hex());
            v.put("payload_length", packet.length()); if (packet.callbackStatus != null) v.put("callback_status", packet.callbackStatus);
            v.put("operation_id", packet.operationId); v.put("frame_key", packet.frameKey()); v.put("decoder_version", RawBlePacket.DECODER_VERSION);
            long id = db.insertOrThrow("ble_raw_packets", null, v);
            db.execSQL("UPDATE ble_connection_sessions SET packet_count=packet_count+1,byte_count=byte_count+? WHERE id=?", new Object[]{packet.length(),packet.sessionId});
            ContentValues stat = new ContentValues(); stat.put("session_id", packet.sessionId); stat.put("direction", packet.direction);
            stat.put("frame_key", packet.frameKey()); stat.put("payload_length", packet.length()); stat.put("occurrences", 1);
            stat.put("first_ms", packet.timestampMs); stat.put("last_ms", packet.timestampMs);
            long inserted = db.insertWithOnConflict("ble_frame_statistics", null, stat, SQLiteDatabase.CONFLICT_IGNORE);
            if (inserted == -1) db.execSQL("UPDATE ble_frame_statistics SET occurrences=occurrences+1,last_ms=? WHERE session_id=? AND direction=? AND frame_key=? AND payload_length=?",
                    new Object[]{packet.timestampMs,packet.sessionId,packet.direction,packet.frameKey(),packet.length()});
            db.setTransactionSuccessful(); return id;
        } finally { db.endTransaction(); }
    }

    public synchronized long importBleSession(String id, long startMs, long endMs, String source) {
        ContentValues v = new ContentValues(); v.put("id", id); v.put("start_ms", startMs); v.put("start_elapsed_ns", 0L); v.put("end_ms", endMs);
        v.put("recording_mode", "offline_import"); v.put("end_reason", "historical_import"); v.put("import_source", source);
        return getWritableDatabase().insertOrThrow("ble_connection_sessions", null, v);
    }

    public synchronized List<String> bleSessionSummaries() {
        ArrayList<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT start_ms,COALESCE(end_ms,start_ms),recording_mode,packet_count,byte_count,COALESCE(end_reason,'open'),COALESCE(import_source,'live') FROM ble_connection_sessions ORDER BY start_ms DESC LIMIT 100", null)) {
            while (c.moveToNext()) out.add(String.format(Locale.ROOT, "%s\n%s • %,d packets • %,d bytes\n%s • %s", DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(c.getLong(0))), c.getString(2), c.getLong(3), c.getLong(4), c.getString(5), c.getString(6)));
        } return out;
    }

    public synchronized List<String> bleFrameSummaries() {
        ArrayList<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT direction,frame_key,payload_length,SUM(occurrences),COUNT(DISTINCT session_id),MIN(first_ms),MAX(last_ms) FROM ble_frame_statistics GROUP BY direction,frame_key,payload_length ORDER BY SUM(occurrences) DESC LIMIT 200", null)) {
            while (c.moveToNext()) out.add(String.format(Locale.ROOT, "%s  %s  •  %d bytes\n%,d occurrences across %d session(s)", c.getString(0),c.getString(1),c.getInt(2),c.getLong(3),c.getLong(4)));
        } return out;
    }

    /** Saves a fill-up, or updates fill-up {@code id} when it is not null. {@code odometerSource} is "scooter" or "entered". */
    public synchronized void saveFuel(Long id, double litres, double cost, Double odometer, boolean fullTank, String odometerSource, String notes) {
        ContentValues v = new ContentValues(); v.put("litres", litres); v.put("cost", cost);
        if (odometer == null) { v.putNull("odometer_km"); v.putNull("odometer_source"); } else { v.put("odometer_km", odometer); v.put("odometer_source", odometerSource); }
        v.put("full_tank", fullTank ? 1 : 0); v.put("notes", notes);
        if (id == null) { v.put("timestamp_ms", System.currentTimeMillis()); getWritableDatabase().insertOrThrow("fuel_records", null, v); }
        else getWritableDatabase().update("fuel_records", v, "id=?", new String[]{Long.toString(id)});
    }

    public synchronized void deleteFuel(long id) { getWritableDatabase().delete("fuel_records", "id=?", new String[]{Long.toString(id)}); }

    public synchronized List<FuelLog.Fill> fuelFills() {
        ArrayList<FuelLog.Fill> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,timestamp_ms,litres,cost,odometer_km,full_tank,odometer_source,notes FROM fuel_records ORDER BY timestamp_ms DESC", null)) {
            while (c.moveToNext()) out.add(new FuelLog.Fill(c.getLong(0), c.getLong(1), c.getDouble(2), c.getDouble(3), c.isNull(4) ? null : c.getDouble(4),
                    c.isNull(5) ? null : c.getInt(5) == 1, c.getString(6), c.getString(7)));
        }
        return out;
    }

    /** The scooter's most recent odometer reading as {km, time ms}, or null if it has never sent one. */
    public synchronized double[] latestOdometer() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT timestamp_ms,hex FROM telemetry WHERE frame_type='5A10' ORDER BY timestamp_ms DESC LIMIT 50", null)) {
            while (c.moveToNext()) {
                Double km = NativeTelemetry.odometerKm(HistoricalCaptureImporter.decodeHex(c.getString(1)));
                if (km != null) return new double[]{km, c.getLong(0)};
            }
        }
        return null;
    }

    public synchronized long startOdometerCheck(double startKm) {
        ContentValues v = new ContentValues(); v.put("start_ms", System.currentTimeMillis()); v.put("start_km", startKm); v.put("source", "trip_a");
        return getWritableDatabase().insertOrThrow("odometer_checks", null, v);
    }

    public synchronized boolean isOdometerCheckOpen(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM odometer_checks WHERE id=? AND end_ms IS NULL", new String[]{Long.toString(id)})) { return c.moveToFirst(); }
    }

    public synchronized boolean finishOdometerCheck(long id, double endKm) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT start_km FROM odometer_checks WHERE id=? AND end_ms IS NULL", new String[]{Long.toString(id)})) {
            if (!c.moveToFirst()) return false; double start = c.getDouble(0); if (endKm < start) return false;
            ContentValues v = new ContentValues(); v.put("end_ms", System.currentTimeMillis()); v.put("end_km", endKm); v.put("distance_km", endKm - start);
            return getWritableDatabase().update("odometer_checks", v, "id=?", new String[]{Long.toString(id)}) == 1;
        }
    }

    private static final String RIDE_RECORD_COLUMNS = "id,start_ms,COALESCE(end_ms,start_ms+duration_ms),duration_ms,moving_duration_ms,stationary_duration_ms,distance_m,max_speed_mps,native_distance_km,native_distance_status,native_start_odometer_km,native_end_odometer_km,gps_coverage_percentage,status,termination_reason,data_quality_status,walk";

    private static Double nullableDouble(Cursor c, int i) { return c.isNull(i) ? null : c.getDouble(i); }

    private static RideRecord rideRecord(Cursor c) {
        return new RideRecord(c.getLong(0), c.getLong(1), c.getLong(2), c.getLong(3), c.getLong(4), c.getLong(5), c.getDouble(6) / 1000.0,
                c.getDouble(7) * 3.6, nullableDouble(c, 8), c.getString(9), nullableDouble(c, 10), nullableDouble(c, 11), nullableDouble(c, 12),
                c.getString(13), c.getString(14), c.getString(15), c.getInt(16) == 1);
    }

    /** Rides newest first, leaving out the ones marked as not a ride: what totals, stats, streaks and Home count. */
    public synchronized List<RideRecord> rideRecords() { return rideRecords("WHERE walk=0 "); }

    /** Every ride newest first, including those marked as not a ride, for the Rides list. */
    public synchronized List<RideRecord> rideRecordsWithWalks() { return rideRecords(""); }

    private List<RideRecord> rideRecords(String where) {
        ArrayList<RideRecord> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT " + RIDE_RECORD_COLUMNS + " FROM rides " + where + "ORDER BY start_ms DESC", null)) {
            while (c.moveToNext()) out.add(rideRecord(c));
        }
        return out;
    }

    /** Marks a ride as not a ride, or back as a ride. Nothing else about it changes. */
    public synchronized void setWalk(long rideId, boolean walk) {
        ContentValues v = new ContentValues(); v.put("walk", walk ? 1 : 0);
        getWritableDatabase().update("rides", v, "id=?", new String[]{Long.toString(rideId)});
    }

    public synchronized RideRecord rideRecord(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT " + RIDE_RECORD_COLUMNS + " FROM rides WHERE id=?", new String[]{Long.toString(id)})) {
            return c.moveToFirst() ? rideRecord(c) : null;
        }
    }

    /** The ride's accepted GPS points in order; rejected fixes were never stored. */
    public synchronized RouteGeometry route(long rideId) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT timestamp_ms,latitude,longitude,COALESCE(speed_mps,0) FROM location_points WHERE ride_id=? ORDER BY timestamp_ms", new String[]{Long.toString(rideId)})) {
            int n = c.getCount(); long[] t = new long[n]; double[] lat = new double[n], lon = new double[n]; float[] kmh = new float[n];
            for (int i = 0; c.moveToNext(); i++) { t[i] = c.getLong(0); lat[i] = c.getDouble(1); lon[i] = c.getDouble(2); kmh[i] = c.getFloat(3) * 3.6f; }
            return new RouteGeometry(t, lat, lon, kmh);
        }
    }

    /** Speedometer readings ({@code 5A 10} byte 2) between two times, as the highest reading in each bucket. */
    public synchronized SpeedSeries scooterSpeeds(long fromMs, long toMs, long bucketMs) {
        String sql = "SELECT (timestamp_ms/?)*?,MAX(candidate_speed_kmh) FROM telemetry WHERE frame_type='5A10' AND candidate_speed_kmh IS NOT NULL AND timestamp_ms BETWEEN ? AND ? GROUP BY 1 ORDER BY 1";
        try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{Long.toString(bucketMs), Long.toString(bucketMs), Long.toString(fromMs), Long.toString(toMs)})) {
            int n = c.getCount(); long[] t = new long[n]; float[] v = new float[n];
            for (int i = 0; c.moveToNext(); i++) { t[i] = c.getLong(0); v[i] = c.getFloat(1); }
            return new SpeedSeries(t, v);
        }
    }

    /**
     * Engine RPM (peak) and throttle (mean, %) in {@code bucketMs} steps from the stored speedometer frames, so rides
     * recorded before these fields were decoded get the chart too. Index 0 is RPM, 1 throttle.
     */
    public synchronized SpeedSeries[] engineSeries(long fromMs, long toMs, long bucketMs) {
        java.util.TreeMap<Long, float[]> buckets = new java.util.TreeMap<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT timestamp_ms,hex FROM telemetry WHERE frame_type='5A10' AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms",
                new String[]{Long.toString(fromMs), Long.toString(toMs)})) {
            while (c.moveToNext()) {
                byte[] frame = HistoricalCaptureImporter.decodeHex(c.getString(1));
                Integer rpm = NativeTelemetry.rpm(frame); Float throttle = NativeTelemetry.throttlePercent(frame);
                if (rpm == null || throttle == null) continue;
                float[] b = buckets.computeIfAbsent(c.getLong(0) / bucketMs * bucketMs, k -> new float[3]);
                b[0] = Math.max(b[0], rpm); b[1] += throttle; b[2]++;
            }
        }
        int n = buckets.size(), i = 0; long[] t = new long[n]; float[] rpm = new float[n], throttle = new float[n];
        for (java.util.Map.Entry<Long, float[]> e : buckets.entrySet()) { t[i] = e.getKey(); rpm[i] = e.getValue()[0]; throttle[i] = e.getValue()[1] / e.getValue()[2]; i++; }
        return new SpeedSeries[]{new SpeedSeries(t, rpm), new SpeedSeries(t, throttle)};
    }

    /** Time at each speed and economy at each speed from the scooter's frames recorded during rides in the window. */
    public synchronized RidingProfile ridingProfile(long fromMs, long toMs) {
        RidingProfile profile = new RidingProfile();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT timestamp_ms,hex FROM telemetry WHERE frame_type IN ('5A10','5A19') AND ride_id IS NOT NULL AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms",
                new String[]{Long.toString(fromMs), Long.toString(toMs)})) {
            while (c.moveToNext()) profile.add(c.getLong(0), HistoricalCaptureImporter.decodeHex(c.getString(1)));
        }
        return profile;
    }

    /** How the ride's engine warmed up, from its engine temperature readings, or null without enough of them. */
    public synchronized WarmUp warmUp(RideRecord r) {
        long end = r.recording() ? System.currentTimeMillis() : r.endMs;
        try (Cursor c = getReadableDatabase().rawQuery("SELECT timestamp_ms,hex FROM telemetry WHERE frame_type='5A18' AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms",
                new String[]{Long.toString(r.startMs - WarmUp.LEAD_MS), Long.toString(end)})) {
            long[] t = new long[c.getCount()]; int[] engine = new int[c.getCount()]; int n = 0;
            while (c.moveToNext()) {
                Integer celsius = NativeTelemetry.engineTempC(HistoricalCaptureImporter.decodeHex(c.getString(1)));
                if (celsius == null) continue;
                t[n] = c.getLong(0); engine[n] = celsius; n++;
            }
            return WarmUp.of(r.id, r.startMs, end, java.util.Arrays.copyOf(t, n), java.util.Arrays.copyOf(engine, n));
        }
    }

    /** Fuel economy (km/l) and range (km) from the last {@code 5A 19} frame in the window, or null. */
    public synchronized int[] economyAndRange(long fromMs, long toMs) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT hex FROM telemetry WHERE frame_type='5A19' AND timestamp_ms BETWEEN ? AND ? ORDER BY timestamp_ms DESC LIMIT 1", new String[]{Long.toString(fromMs), Long.toString(toMs)})) {
            if (!c.moveToFirst()) return null;
            byte[] frame = HistoricalCaptureImporter.decodeHex(c.getString(0));
            Integer economy = NativeTelemetry.averageEconomyKmpl(frame), range = NativeTelemetry.rangeKm(frame);
            return economy == null || range == null ? null : new int[]{economy, range};
        }
    }

    /** Rows in the raw Bluetooth research log. */
    public synchronized long rawPacketCount() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ble_raw_packets", null)) { return c.moveToFirst() ? c.getLong(0) : 0; }
    }

    /**
     * Empties the raw Bluetooth research log and compacts the file. Rides, routes, charts and statistics read the
     * decoded frames in {@code telemetry}, so nothing they show is lost. Monitoring must be off so nothing else writes.
     */
    public synchronized void clearRawPackets() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("ble_raw_packets", null, null);
        db.delete("ble_frame_statistics", null, null);
        db.execSQL("VACUUM");
    }

    public synchronized List<String> odometerSummaries() {
        ArrayList<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT o.start_ms,o.start_km,o.end_km,o.distance_km,COALESCE((SELECT SUM(r.distance_m)/1000.0 FROM rides r WHERE r.start_ms>=o.start_ms AND r.start_ms<=o.end_ms),0) FROM odometer_checks o WHERE o.end_ms IS NOT NULL ORDER BY o.id DESC", null)) {
            while (c.moveToNext()) {
                String when = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(c.getLong(0)));
                double dashboard = c.getDouble(3), gps = c.getDouble(4), coverage = dashboard <= 0 ? 0 : 100.0 * gps / dashboard;
                out.add(String.format(Locale.ROOT, "%s\nTrip A %.1f → %.1f km  •  dashboard %.1f km\nRecorded GPS %.2f km  •  coverage %.0f%%", when, c.getDouble(1), c.getDouble(2), dashboard, gps, coverage));
            }
        }
        return out;
    }
}
