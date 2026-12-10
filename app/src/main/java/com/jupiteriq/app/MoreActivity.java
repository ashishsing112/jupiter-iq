package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import java.time.ZoneId;
import java.util.List;

/**
 * The More tab: the fuel log, lending the scooter to TVS Connect, then Your data, Settings and Advanced, each a
 * screen of its own, and a clean way to exit.
 */
public class MoreActivity extends ThemedActivity {
    private final ZoneId zone = ZoneId.systemDefault();
    private TextView pause, data, monitoringLine;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "More"));
        root.addView(Ui.navRow(this, "Fuel log and running cost", Ui.detail(this, "Fills, km per litre and cost per km"), true,
                () -> startActivity(new Intent(this, FuelActivity.class))), Ui.below(this, 12));
        pause = Ui.detail(this, "");
        root.addView(Ui.navRow(this, "Let TVS Connect use the scooter", pause, false, this::editPause), Ui.below(this, 10));
        data = Ui.detail(this, "");
        root.addView(Ui.navRow(this, "Your data", data, true, () -> startActivity(new Intent(this, DataActivity.class))), Ui.below(this, 10));
        monitoringLine = Ui.detail(this, "");
        root.addView(Ui.navRow(this, "Settings", monitoringLine, true, () -> startActivity(new Intent(this, SettingsActivity.class))), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Advanced", Ui.detail(this, "Choose scooter, Bluetooth intelligence, Trip A check"), true,
                () -> startActivity(new Intent(this, AdvancedActivity.class))), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Stop monitoring and exit", Ui.AMBER, Ui.detail(this, "Instead of Force stop, which loses a ride in progress"), false,
                this::stopAndExit), Ui.below(this, 10));

        TextView about = Ui.label(this, "Monitoring turns on whenever Jupiter IQ opens: rides start by themselves when the scooter switches on, and GPS sleeps while it is off. "
                + "Nothing leaves the phone unless you export or back it up; with maps on, OpenStreetMap is asked for the map tiles of the area a ride map shows, never for your rides.", 13, Ui.MUTED);
        about.setPadding(Ui.dp(this, 4), Ui.dp(this, 22), Ui.dp(this, 4), 0); root.addView(about);
        TextView version = Ui.label(this, "Jupiter IQ " + Ui.version(this) + "  •  database schema " + RideDatabase.SCHEMA_VERSION, 13, Ui.MUTED);
        version.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, 0); root.addView(version);
        setContentView(Ui.screen(this, root, 4));
    }

    @Override protected void onResume() { super.onResume(); updateLabels(); }

    private void updateLabels() {
        long until = Monitoring.pausedUntil(this);
        pause.setText(until > 0 ? "TVS Connect has it until " + RideHistory.clock(until, zone) + ". Tap to take it back." : "Free it for 30 min to 2 h; rides keep recording by GPS");
        long last = getSharedPreferences("jupiter", MODE_PRIVATE).getLong(DataActivity.PREF_LAST_BACKUP_MS, 0);
        data.setText(last <= 0 ? "Back up, restore, export. No backup yet" : "Back up, restore, export. Last backup " + RideHistory.dayInSentence(last, System.currentTimeMillis(), zone));
        monitoringLine.setText(Monitoring.isOn(this) ? "Monitoring on · GPS, speed, maps" : "Monitoring off · GPS, speed, maps");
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

    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
}
