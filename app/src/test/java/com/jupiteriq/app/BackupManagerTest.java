package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.time.ZoneId;
import java.util.*;
import org.junit.Test;

public class BackupManagerTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Set<String> TABLES = new HashSet<>(Arrays.asList("rides", "location_points", "fuel_records", "diagnostic_events", "telemetry"));

    @Test public void acceptsCurrentAndOlderSchemas() {
        assertNull(BackupManager.problem(RideDatabase.SCHEMA_VERSION, TABLES, "ok"));
        assertNull(BackupManager.problem(4, TABLES, "ok"));
    }

    @Test public void refusesFilesItCannotRestoreSafely() {
        assertTrue(BackupManager.problem(RideDatabase.SCHEMA_VERSION + 1, TABLES, "ok").contains("newer version"));
        assertTrue(BackupManager.problem(0, TABLES, "ok").contains("no schema version"));
        assertTrue(BackupManager.problem(7, new HashSet<>(Arrays.asList("rides", "notes")), "ok").contains("not a Jupiter IQ backup"));
        assertTrue(BackupManager.problem(7, TABLES, "*** in database main *** Page 12: btreeInitPage() returns error code 11").contains("damaged"));
    }

    @Test public void describesWhatABackupHolds() {
        long first = 1795800000000L, last = 1796271571754L; // 27 Nov and 3 Dec 2026
        assertEquals("17 rides (27 Nov – 3 Dec 2026), 1 fuel record", BackupManager.describe(new BackupManager.Summary(7, 17, 1, first, last, true), IST));
        assertEquals("1 ride (3 Dec 2026), 0 fuel records", BackupManager.describe(new BackupManager.Summary(7, 1, 0, last, last, true), IST));
        assertEquals("0 rides, 2 fuel records", BackupManager.describe(new BackupManager.Summary(7, 0, 2, 0, 0, false), IST));
    }

    @Test public void namesFilesByLocalTime() {
        assertEquals("jupiter-iq-backup-20261203-0949.db", BackupManager.fileName(1796271571754L, IST));
    }

    @Test public void settingsSurviveTheTripThroughABackup() {
        Object[] values = {true, 120, 1795868279000L, 1203.0f, "9A:3E:C9:64:E0:58"};
        for (Object v : values) {
            String[] row = BackupManager.encode("jupiter", "k", v);
            assertEquals(v, BackupManager.decode(row[2], row[3]));
        }
        assertNull(BackupManager.encode("jupiter", "k", null));
        assertNull(BackupManager.encode("jupiter", "k", new HashSet<String>()));
    }

    @Test public void carriesTheHeartbeatButNotMonitoring() {
        List<String> main = BackupManager.SETTINGS.get("jupiter");
        assertTrue(main.contains(BleManager.PREF_STATUS_HEARTBEAT));
        assertFalse(main.contains("monitoring"));
    }
}
