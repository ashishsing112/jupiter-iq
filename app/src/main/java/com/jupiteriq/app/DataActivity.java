package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.time.ZoneId;
import java.util.List;

/** Your data, from More: back up, restore, export everything as JSON, and free up space. */
public class DataActivity extends ThemedActivity {
    static final String PREF_LAST_BACKUP_MS = "last_backup_ms";
    private static final int EXPORT_REQUEST = 11, BACKUP_REQUEST = 13, RESTORE_REQUEST = 14;
    private final ZoneId zone = ZoneId.systemDefault();
    private TextView lastBackup;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "Your data"));
        root.addView(Ui.label(this, "Rides, routes and scooter readings stay on this phone unless you back them up or export them.", 14, Ui.MUTED));
        lastBackup = Ui.detail(this, "");
        root.addView(Ui.navRow(this, "Back up", lastBackup, false, this::beginBackup), Ui.below(this, 16));
        root.addView(Ui.navRow(this, "Restore a backup", Ui.detail(this, "Replaces everything on this phone, after showing what is in the backup"), false, this::beginRestore), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Export all data", Ui.detail(this, "One JSON file, to read on a computer"), false, this::beginExport), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Free up space", Ui.detail(this, "Delete the raw Bluetooth research log and leftovers rides don't use"), false, this::freeUpSpace), Ui.below(this, 10));
        setContentView(Ui.screen(this, root, -1));
    }

    @Override protected void onResume() { super.onResume(); updateLabels(); }

    private void updateLabels() {
        long last = prefs().getLong(PREF_LAST_BACKUP_MS, 0);
        lastBackup.setText(last <= 0 ? "No backup made on this phone yet" : "Last: " + RideHistory.dayInSentence(last, System.currentTimeMillis(), zone) + " at " + RideHistory.clock(last, zone)
                + ". Keep a copy off the phone too.");
    }

    /**
     * Shows what the app stores and offers to delete the two things rides don't need: the raw Bluetooth research log
     * and a restore's leftover safety copy. On 10 Dec 2026 they were about 88 MB and 51 MB of about 170 MB; the rides
     * themselves were about 2 MB. Refuses during a ride; pauses monitoring while the database is compacted.
     */
    private void freeUpSpace() {
        RideDatabase db = new RideDatabase(this);
        long packets; boolean riding;
        try { packets = db.rawPacketCount(); List<RideRecord> rides = db.rideRecords(); riding = !rides.isEmpty() && rides.get(0).recording(); } finally { db.close(); }
        File dbFile = getDatabasePath("jupiter_iq.db"), safety = BackupManager.safetyCopy(this);
        double dbMb = dbFile.length() / 1048576.0, safetyMb = safety.exists() ? safety.length() / 1048576.0 : 0;
        if (riding) { message("A ride is recording", "Free up space after the ride, so nothing is written while the database is compacted."); return; }
        if (packets == 0 && safetyMb == 0) { message("Nothing to free", String.format(Locale.ROOT, "The app stores %.0f MB, all of it rides and scooter readings in use.", dbMb)); return; }
        String body = String.format(Locale.ROOT, "Jupiter IQ stores %.0f MB.%n%n", dbMb + safetyMb)
                + (packets > 0 ? String.format(Locale.ROOT, "• Raw Bluetooth research log: %,d packets. Rides, routes, charts and stats use the decoded scooter frames, which stay.%n", packets) : "")
                + (safetyMb > 0 ? String.format(Locale.ROOT, "• Leftover copy from a restore: %.0f MB. Nothing uses it.%n", safetyMb) : "")
                + "\nDeleting them can't be undone. Monitoring pauses for a moment while the database is compacted.";
        new AlertDialog.Builder(this).setTitle("Free up space").setMessage(body)
                .setPositiveButton("Delete them", (d, w) -> {
                    if (Monitoring.isOn(this)) Monitoring.pauseForMaintenance(this);
                    Context app = getApplicationContext();
                    Toast.makeText(this, "Freeing up space…", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            Thread.sleep(1_500); // let the service close its database first
                            RideDatabase w2 = new RideDatabase(this);
                            try { w2.clearRawPackets(); } finally { w2.close(); }
                            if (safety.exists() && !safety.delete()) throw new IOException("could not delete " + safety.getName());
                            double after = getDatabasePath("jupiter_iq.db").length() / 1048576.0;
                            runOnUiThread(() -> {
                                Monitoring.resumeAfterMaintenance(app);
                                if (isFinishing() || isDestroyed()) return;
                                message("Space freed", String.format(Locale.ROOT, "Jupiter IQ now stores %.0f MB (was %.0f MB).", after, dbMb + safetyMb));
                                updateLabels();
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> {
                                Monitoring.resumeAfterMaintenance(app);
                                if (!isFinishing() && !isDestroyed()) message("Couldn't free up space", String.valueOf(e.getMessage()));
                            });
                        }
                    }, "JupiterFreeSpace").start();
                })
                .setNeutralButton("Back up first", (d, w) -> beginBackup())
                .setNegativeButton("Cancel", null).show();
    }

    // A backup is the whole database as one file; restoring replaces everything on the phone after a confirmation.
    private void beginBackup() {
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.sqlite3").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, BackupManager.fileName(System.currentTimeMillis(), zone)), BACKUP_REQUEST);
    }

    private void beginRestore() {
        if (prefs().getBoolean("monitoring", false)) {
            message("Turn off monitoring first", "Restoring replaces the ride database, so monitoring must be off while it happens. Turn it off in More → Settings, then restore. Opening Jupiter IQ again turns it back on.");
            return;
        }
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), RESTORE_REQUEST);
    }

    private void beginExport() {
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, "jupiter-iq-export-" + System.currentTimeMillis() + ".json"), EXPORT_REQUEST);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == BACKUP_REQUEST) finishBackup(uri);
        else if (request == RESTORE_REQUEST) checkRestore(uri);
        else if (request == EXPORT_REQUEST) finishExport(uri);
    }

    private void finishBackup(Uri uri) {
        Toast.makeText(this, "Backing up…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                BackupManager.backUp(this, uri);
                prefs().edit().putLong(PREF_LAST_BACKUP_MS, System.currentTimeMillis()).apply();
                String saved = BackupManager.describe(BackupManager.current(this), zone);
                runOnUiThread(() -> { updateLabels(); message("Backup saved", "Saved " + saved + ".\n\nKeep a copy off the phone too, for example in cloud storage or on a computer, so a lost phone does not take your rides with it."); });
            } catch (Exception e) { runOnUiThread(() -> message("Backup failed", String.valueOf(e.getMessage()))); }
        }, "JupiterBackup").start();
    }

    private void checkRestore(Uri uri) {
        Toast.makeText(this, "Checking backup…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            File staged = null;
            try {
                staged = BackupManager.stage(this, uri);
                BackupManager.Summary backup = BackupManager.inspect(staged), now = BackupManager.current(this);
                File file = staged;
                runOnUiThread(() -> new AlertDialog.Builder(this).setTitle("Replace data on this phone?")
                        .setMessage("Backup: " + BackupManager.describe(backup, zone) + "\n\nOn this phone now: " + BackupManager.describe(now, zone)
                                + "\n\nEverything on the phone is replaced by the backup. A copy of the current data is kept in the app until the next restore."
                                + (backup.settings ? "\n\nThe backup's settings (status heartbeat, GPS mode, speed source) replace this phone's too. Monitoring stays off until you turn it on."
                                        : "\n\nThis backup was made before settings were included, so this phone's settings are kept."))
                        .setPositiveButton("Replace", (d, w) -> restore(file)).setNegativeButton("Cancel", (d, w) -> BackupManager.discard(file))
                        .setOnCancelListener(d -> BackupManager.discard(file)).show());
            } catch (Exception e) {
                BackupManager.discard(staged);
                runOnUiThread(() -> message("Cannot restore this file", String.valueOf(e.getMessage())));
            }
        }, "JupiterRestoreCheck").start();
    }

    private void restore(File staged) {
        if (prefs().getBoolean("monitoring", false)) { BackupManager.discard(staged); message("Turn off monitoring first", "Monitoring was turned on, so nothing was restored."); return; }
        Toast.makeText(this, "Restoring…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                boolean settings = BackupManager.restore(this, staged);
                String now = BackupManager.describe(BackupManager.current(this), zone);
                boolean heartbeat = prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false);
                runOnUiThread(() -> { updateLabels(); message("Restore complete", "This phone now has " + now + "."
                        + (settings ? " Settings were restored too: status heartbeat " + (heartbeat ? "on" : "off") + "." : "") + "\n\nTurn on monitoring when you are ready."); });
            } catch (Exception e) { runOnUiThread(() -> message("Restore failed", String.valueOf(e.getMessage()))); }
        }, "JupiterRestore").start();
    }

    private void finishExport(Uri uri) {
        new Thread(() -> {
            try { ExportManager.writeJson(this, uri); runOnUiThread(() -> Toast.makeText(this, "Export complete", Toast.LENGTH_SHORT).show()); }
            catch (Exception e) { runOnUiThread(() -> Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
        }, "JupiterExport").start();
    }

    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }
    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
}
