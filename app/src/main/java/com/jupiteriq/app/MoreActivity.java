package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.time.ZoneId;
import java.util.List;

/** Everything off the dashboard: your data, riding settings, and the scooter research tools. */
public class MoreActivity extends Activity {
    static final String PREF_LAST_BACKUP_MS = "last_backup_ms";
    private static final int EXPORT_REQUEST = 11, BACKUP_REQUEST = 13, RESTORE_REQUEST = 14;
    private final ZoneId zone = ZoneId.systemDefault();
    private TextView lastBackup;
    private Button monitoring, pause, gpsMode, speedSource, maps;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.title(this, "More"));

        root.addView(caption("YOUR DATA"));
        lastBackup = Ui.text(this, "", 13, Ui.SECONDARY); root.addView(lastBackup);
        root.addView(button("Back up data", this::beginBackup));
        root.addView(button("Restore backup", this::beginRestore));
        root.addView(button("Export all data (JSON)", this::beginExport));
        root.addView(button("Free up space", this::freeUpSpace));

        root.addView(caption("RIDING"));
        root.addView(button("Fuel log and running cost", () -> startActivity(new Intent(this, FuelActivity.class))));
        monitoring = button("", this::toggleMonitoring); root.addView(monitoring);
        pause = button("", this::editPause); root.addView(pause);
        gpsMode = button("", this::toggleGpsMode); root.addView(gpsMode);
        speedSource = button("", this::toggleSpeedSource); root.addView(speedSource);
        maps = button("", () -> flip(MapTiles.PREF_MAPS)); root.addView(maps);
        root.addView(button("Battery and background settings", this::openBatterySettings));

        root.addView(caption("SCOOTER AND DIAGNOSTICS"));
        root.addView(button("Choose scooter", () -> startActivity(new Intent(this, ScooterPickerActivity.class))));
        root.addView(button("Bluetooth intelligence and status heartbeat", () -> startActivity(new Intent(this, BluetoothIntelligenceActivity.class))));
        root.addView(button("Trip A distance check", () -> startActivity(new Intent(this, OdometerActivity.class))));

        Button exit = button("Stop monitoring and exit", this::stopAndExit);
        exit.setTextColor(Ui.AMBER);
        root.addView(caption("EXIT")); root.addView(exit);

        root.addView(caption("ABOUT"));
        root.addView(Ui.text(this, "Monitoring turns on whenever Jupiter IQ opens: rides start by themselves when the scooter switches on, and GPS sleeps while it is off. "
                + "With Bluetooth and the status heartbeat on, speed, odometer, range and economy come from the scooter; GPS records the route. "
                + "Every app-visible Bluetooth payload is preserved before decoding. Nothing leaves the phone unless you export or back it up; with maps on, "
                + "OpenStreetMap is asked for the map tiles of the area a ride map shows, never for your rides.", 13, Ui.SECONDARY));
        root.addView(Ui.text(this, "Jupiter IQ " + Ui.version(this) + "  •  database schema " + RideDatabase.SCHEMA_VERSION, 13, Ui.SECONDARY));
        setContentView(Ui.screen(this, root, 3));
    }

    @Override protected void onResume() { super.onResume(); updateLabels(); }

    private void updateLabels() {
        long last = prefs().getLong(PREF_LAST_BACKUP_MS, 0);
        lastBackup.setText(last <= 0 ? "No backup made on this phone yet." : "Last backup: " + RideHistory.dayInSentence(last, System.currentTimeMillis(), zone) + " at " + RideHistory.clock(last, zone)
                + ". Keep a copy off the phone too.");
        monitoring.setText(Monitoring.isOn(this) ? "Monitoring: on (rides record by themselves)" : "Monitoring: off until Jupiter IQ is next opened");
        long until = Monitoring.pausedUntil(this);
        pause.setText(until > 0 ? "TVS Connect has the scooter until " + RideHistory.clock(until, zone) + " · Resume" : "Let TVS Connect use the scooter");
        gpsMode.setText(prefs().getBoolean(RideMonitoringService.PREF_GPS_WITH_SCOOTER, true) ? "GPS: only while scooter is on" : "GPS: always on while monitoring");
        maps.setText(MapTiles.enabled(this) ? "Maps under routes: OpenStreetMap (online)" : "Maps under routes: off (routes only, nothing online)");
        speedSource.setText(prefs().getBoolean(RideMonitoringService.PREF_SCOOTER_SPEED, true) ? "Speed: scooter speedometer (GPS if not connected)" : "Speed: GPS");
    }

    private void toggleMonitoring() {
        if (Monitoring.isOn(this)) Monitoring.stop(this);
        else if (Monitoring.hasPermissions(this)) Monitoring.start(this);
        else message("Permissions needed", "Monitoring needs Bluetooth, precise location and notifications. Open Jupiter IQ from its icon to grant them.");
        updateLabels();
    }

    /**
     * The scooter talks to one app at a time. Rather than force-stopping Jupiter IQ, the rider lends the scooter to
     * TVS Connect for a while: rides keep recording on GPS, and the scooter is taken back when the time is up.
     */
    private void editPause() {
        long until = Monitoring.pausedUntil(this);
        if (until > 0) {
            new AlertDialog.Builder(this).setTitle("TVS Connect has the scooter")
                    .setMessage("Until " + RideHistory.clock(until, zone) + ". Rides are still recorded, by GPS. Take the scooter back now?")
                    .setPositiveButton("Take it back", (d, w) -> { Monitoring.resume(this); updateLabels(); })
                    .setNegativeButton("Keep it free", null).show();
            return;
        }
        String[] choices = {"For 30 minutes", "For 1 hour", "For 2 hours"};
        long[] minutes = {30, 60, 120};
        new AlertDialog.Builder(this).setTitle("Let TVS Connect use the scooter")
                .setItems(choices, (d, which) -> {
                    Monitoring.pause(this, minutes[which]);
                    updateLabels();
                    message("Scooter is free for TVS Connect", "Open TVS Connect now; it can connect within a few seconds. Jupiter IQ keeps recording rides by GPS "
                            + "and takes the scooter back at " + RideHistory.clock(Monitoring.pausedUntil(this), zone) + ". No need to force-stop Jupiter IQ.");
                })
                .setNegativeButton("Cancel", null).show();
    }

    /**
     * One tap to shut Jupiter IQ down cleanly: monitoring stops, the notification goes, and every screen closes. The
     * clean alternative to Force stop, which kills monitoring mid-ride. Opening the app again turns monitoring back on.
     */
    private void stopAndExit() {
        RideDatabase db = new RideDatabase(this);
        boolean riding;
        try { List<RideRecord> rides = db.rideRecords(); riding = !rides.isEmpty() && rides.get(0).recording(); } finally { db.close(); }
        new AlertDialog.Builder(this).setTitle("Stop monitoring and exit?")
                .setMessage((riding ? "A ride is recording now; it will be saved as it is, ending here. " : "")
                        + "Rides won't be recorded until you open Jupiter IQ again, which turns monitoring back on.")
                .setPositiveButton("Stop and exit", (d, w) -> { Monitoring.stop(this); finishAffinity(); })
                .setNegativeButton("Cancel", null).show();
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

    private void toggleGpsMode() { flip(RideMonitoringService.PREF_GPS_WITH_SCOOTER); }
    private void toggleSpeedSource() { flip(RideMonitoringService.PREF_SCOOTER_SPEED); }
    private void flip(String key) { prefs().edit().putBoolean(key, !prefs().getBoolean(key, true)).apply(); updateLabels(); }

    private void openBatterySettings() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    // A backup is the whole database as one file; restoring replaces everything on the phone after a confirmation.
    private void beginBackup() {
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.sqlite3").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, BackupManager.fileName(System.currentTimeMillis(), zone)), BACKUP_REQUEST);
    }

    private void beginRestore() {
        if (prefs().getBoolean("monitoring", false)) {
            message("Turn off monitoring first", "Restoring replaces the ride database, so monitoring must be off while it happens. Turn it off above under Riding, then restore. Opening Jupiter IQ again turns it back on.");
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
    private TextView caption(String s) { TextView t = Ui.text(this, s, 11, Ui.SECONDARY); t.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4)); return t; }
    private Button button(String label, Runnable action) { Button b = new Button(this); b.setText(label); b.setOnClickListener(v -> action.run()); return b; }
}
