package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.time.ZoneId;
import java.util.*;

/**
 * The dashboard: whether rides are being recorded, the ride in progress, today's riding, and the way into history,
 * fuel and everything else. Problems appear only when there is one, each with what to tap to fix it.
 */
public class MainActivity extends Activity {
    private static final int PERMISSION_REQUEST = 10, ENABLE_BLUETOOTH_REQUEST = 12;
    private static final int WARNING = 0xFFFFB74D, PROBLEM = 0xFFEF5350;
    private final ZoneId zone = ZoneId.systemDefault();
    private TextView status, connection, speed, speedLabel, distance, duration, maxSpeed, scooterLine, lastRide;
    private LinearLayout warnings, totals;
    private Button monitorButton;
    private String bleState = "", gpsState = "", warningKey = "";
    private RideRecord latestRide;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            bleState = String.valueOf(intent.getStringExtra("ble_state")); gpsState = String.valueOf(intent.getStringExtra("gps_state"));
            status.setText(isMonitoring() ? intent.getStringExtra("ride_state") : "Monitoring is off");
            connection.setText(DashboardText.connection(bleState, gpsState, isMonitoring()));
            int scooterSpeed = intent.getIntExtra("native_speed_kmh", -1);
            if (scooterSpeed >= 0) { speed.setText(String.valueOf(scooterSpeed)); speedLabel.setText("km/h  •  scooter speedometer"); }
            else { speed.setText(String.format(Locale.ROOT, "%.0f", intent.getFloatExtra("speed_kmh", 0))); speedLabel.setText("km/h  •  GPS"); }
            float rideScooterKm = intent.getFloatExtra("ride_native_km", -1);
            distance.setText(rideScooterKm >= 0 ? String.format(Locale.ROOT, "%.1f km", rideScooterKm) : String.format(Locale.ROOT, "%.2f km", intent.getFloatExtra("distance_km", 0)));
            duration.setText(formatDuration(intent.getLongExtra("duration_ms", 0)));
            maxSpeed.setText(String.format(Locale.ROOT, "%.0f km/h", intent.getFloatExtra("max_speed_kmh", 0)));
            scooterLine.setText(scooterSummary(intent));
            if ("Ride saved".equals(intent.getStringExtra("ride_state"))) loadRides();
            updateMonitorButton(); updateWarnings();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        Ui.padForSystemBars(root, Ui.dp(this, 16));
        root.addView(Ui.text(this, "JUPITER IQ", 13, Ui.SECONDARY));
        status = Ui.text(this, "Monitoring is off", 26, 0); root.addView(status);
        connection = Ui.text(this, DashboardText.connection("", "", false), 14, Ui.SECONDARY); root.addView(connection);
        warnings = new LinearLayout(this); warnings.setOrientation(LinearLayout.VERTICAL); root.addView(warnings);

        LinearLayout ride = new LinearLayout(this); ride.setOrientation(LinearLayout.VERTICAL); Ui.card(ride);
        LinearLayout.LayoutParams rideParams = new LinearLayout.LayoutParams(-1, -2); rideParams.topMargin = Ui.dp(this, 14);
        LinearLayout speedRow = new LinearLayout(this); speedRow.setGravity(Gravity.BOTTOM);
        speed = Ui.text(this, "0", 64, 0); speedRow.addView(speed);
        speedLabel = Ui.text(this, "km/h", 14, Ui.SECONDARY); speedLabel.setPadding(Ui.dp(this, 10), 0, 0, Ui.dp(this, 14)); speedRow.addView(speedLabel);
        ride.addView(speedRow);
        LinearLayout metrics = new LinearLayout(this);
        distance = metric(metrics, "THIS RIDE", "0.00 km"); duration = metric(metrics, "TIME", "00:00:00"); maxSpeed = metric(metrics, "TOP SPEED", "0 km/h");
        ride.addView(metrics);
        scooterLine = Ui.text(this, "", 13, Ui.SECONDARY); scooterLine.setPadding(0, Ui.dp(this, 8), 0, 0); ride.addView(scooterLine);
        root.addView(ride, rideParams);

        monitorButton = new Button(this); monitorButton.setOnClickListener(v -> toggleMonitoring());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, -2); buttonParams.topMargin = Ui.dp(this, 10);
        root.addView(monitorButton, buttonParams);

        totals = new LinearLayout(this); totals.setOrientation(LinearLayout.VERTICAL); Ui.card(totals);
        totals.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));
        LinearLayout.LayoutParams totalsParams = new LinearLayout.LayoutParams(-1, -2); totalsParams.topMargin = Ui.dp(this, 14);
        root.addView(totals, totalsParams);

        LinearLayout actions = new LinearLayout(this);
        actions.addView(button("History", () -> startActivity(new Intent(this, HistoryActivity.class))), new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(button("Fuel", () -> startActivity(new Intent(this, FuelActivity.class))), new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(button("Navigate", () -> startActivity(new Intent(this, NavigateActivity.class))), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, -2); actionParams.topMargin = Ui.dp(this, 10);
        root.addView(actions, actionParams);
        root.addView(button("More: backup, settings, diagnostics", () -> startActivity(new Intent(this, MoreActivity.class))));

        ScrollView scroll = new ScrollView(this); scroll.addView(root); setContentView(scroll);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") @SuppressWarnings("deprecation")
    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(RideMonitoringService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(stateReceiver, filter);
        if (isMonitoring() && hasPermissions()) startForegroundService(new Intent(this, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));
        if (!isMonitoring()) { status.setText("Monitoring is off"); connection.setText(DashboardText.connection("", "", false)); }
        else if (bleState.isEmpty()) status.setText("Starting monitoring…");
        loadRides(); updateMonitorButton(); updateWarnings();
    }

    @Override protected void onStop() { unregisterReceiver(stateReceiver); super.onStop(); }

    private void loadRides() {
        RideDatabase db = new RideDatabase(this);
        List<RideRecord> rides; double[] odometer; int[] economyRange;
        try { rides = db.rideRecords(); odometer = db.latestOdometer(); economyRange = db.economyAndRange(0, Long.MAX_VALUE); } finally { db.close(); }
        long now = System.currentTimeMillis();
        // Until the service reports live values, show the scooter as it was last seen.
        if (bleState.isEmpty() && odometer != null)
            scooterLine.setText(String.format(Locale.ROOT, "Odometer %.1f km%s  •  last seen %s, %s", odometer[0],
                    economyRange == null ? "" : "  •  range\u00A0" + economyRange[1] + "\u00A0km  •  " + economyRange[0] + "\u00A0km/l",
                    RideHistory.dayInSentence((long) odometer[1], now, zone), RideHistory.clock((long) odometer[1], zone)));
        totals.removeAllViews();
        Ui.statGrid(totals, period("TODAY", RideHistory.totals(rides, RideHistory.startOfDay(now, zone), Long.MAX_VALUE)),
                period("THIS WEEK", RideHistory.totals(rides, RideHistory.startOfWeek(now, zone), Long.MAX_VALUE)));
        latestRide = rides.isEmpty() ? null : rides.get(0);
        lastRide = Ui.text(this, "", 13, Ui.SECONDARY); lastRide.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        if (latestRide == null) lastRide.setText("No rides yet. Turn on monitoring and ride: rides record by themselves.");
        else {
            RideRecord r = latestRide;
            lastRide.setText("Last ride: " + RideHistory.dayInSentence(r.startMs, now, zone) + ", " + RideHistory.clock(r.startMs, zone)
                    + (r.recording() ? ", recording now" : "–" + RideHistory.clock(r.endMs, zone) + "  •  " + RideHistory.distance(r.distanceKm()) + "  ›"));
            lastRide.setOnClickListener(v -> startActivity(new Intent(this, RideDetailActivity.class).putExtra(RideDetailActivity.EXTRA_RIDE_ID, r.id)));
        }
        totals.addView(lastRide);
    }

    private View period(String caption, RideHistory.Totals t) {
        LinearLayout box = Ui.stat(this, caption, RideHistory.distance(t.km));
        box.addView(Ui.text(this, t.rides == 0 ? "no rides" : t.rides + (t.rides == 1 ? " ride" : " rides"), 12, Ui.SECONDARY));
        return box;
    }

    /** Shows only what is wrong now, each with the tap that fixes it. Rebuilt only when the set of problems changes. */
    private void updateWarnings() {
        PowerManager power = getSystemService(PowerManager.class);
        boolean btOff = bluetoothOff(), restricted = power != null && (!power.isIgnoringBatteryOptimizations(getPackageName()) || power.isPowerSaveMode());
        boolean noHeartbeat = !prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false);
        boolean backupDue = DashboardText.backupDue(prefs().getLong(MoreActivity.PREF_LAST_BACKUP_MS, 0), System.currentTimeMillis()) && latestRide != null;
        String key = btOff + "" + restricted + noHeartbeat + backupDue;
        if (key.equals(warningKey)) return;
        warningKey = key;
        warnings.removeAllViews();
        if (btOff) warning(PROBLEM, "Bluetooth is off: no scooter connection or data. Tap to turn it on.", this::requestBluetooth);
        if (restricted) warning(PROBLEM, "Battery saving may stop ride recording in the background. Tap to allow unrestricted use for Jupiter IQ.", this::openBatterySettings);
        if (noHeartbeat) warning(WARNING, "The status heartbeat is off, so the scooter sends no speed, odometer or fuel data. Tap to turn it on.",
                () -> startActivity(new Intent(this, BluetoothIntelligenceActivity.class)));
        if (backupDue) warning(WARNING, "No backup in the last two weeks. Tap to back up your rides.", () -> startActivity(new Intent(this, MoreActivity.class)));
    }

    private void warning(int colour, String text, Runnable fix) {
        TextView t = Ui.text(this, text, 13, colour); t.setPadding(0, Ui.dp(this, 8), 0, 0); t.setOnClickListener(v -> fix.run()); warnings.addView(t);
    }

    private void toggleMonitoring() {
        if (isMonitoring()) {
            prefs().edit().putBoolean("monitoring", false).apply();
            startService(new Intent(this, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_STOP));
            status.setText("Monitoring is off"); connection.setText(DashboardText.connection("", "", false));
            updateMonitorButton(); return;
        }
        if (!hasPermissions()) { requestNeededPermissions(); return; }
        startForegroundService(new Intent(this, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));
        prefs().edit().putBoolean("monitoring", true).apply(); updateMonitorButton();
    }

    private void updateMonitorButton() { monitorButton.setText(isMonitoring() ? "Turn off monitoring" : "Turn on monitoring"); }

    private boolean hasPermissions() {
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                && (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
    }

    private void requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST);
        else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION}, PERMISSION_REQUEST);
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != PERMISSION_REQUEST) return;
        if (hasPermissions()) toggleMonitoring();
        else new AlertDialog.Builder(this).setTitle("Permissions required")
                .setMessage("Bluetooth observation, precise GPS, and foreground notifications are required for reliable ride monitoring. You can grant them in App info.")
                .setPositiveButton("Open App info", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ENABLE_BLUETOOTH_REQUEST) updateWarnings();
    }

    private boolean bluetoothOff() {
        android.bluetooth.BluetoothManager m = getSystemService(android.bluetooth.BluetoothManager.class);
        return m == null || m.getAdapter() == null || !m.getAdapter().isEnabled();
    }

    @SuppressWarnings("deprecation") private void requestBluetooth() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); return; }
        try { startActivityForResult(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE), ENABLE_BLUETOOTH_REQUEST); }
        catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
    }

    private void openBatterySettings() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private boolean isMonitoring() { return prefs().getBoolean("monitoring", false); }
    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }

    private static String scooterSummary(Intent i) {
        float odo = i.getFloatExtra("native_odometer_km", -1);
        if (odo < 0) return "Scooter data appears here once it connects.";
        int range = i.getIntExtra("native_range_km", -1), economy = i.getIntExtra("native_economy_kmpl", -1);
        long seen = i.getLongExtra("native_odometer_wall_ms", 0);
        String age = System.currentTimeMillis() - seen <= 10_000L ? "live" : "last seen " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new Date(seen));
        return String.format(Locale.ROOT, "Odometer %.1f km%s%s  •  %s", odo, range >= 0 ? "  •  range " + range + " km" : "", economy >= 0 ? "  •  " + economy + " km/l" : "", age);
    }

    private TextView metric(LinearLayout row, String label, String value) {
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, label, 11, Ui.SECONDARY));
        TextView v = Ui.text(this, value, 20, 0); col.addView(v);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }

    private Button button(String label, Runnable action) { Button b = new Button(this); b.setText(label); b.setOnClickListener(v -> action.run()); return b; }

    private static String formatDuration(long ms) { long s = ms / 1000; return String.format(Locale.ROOT, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60); }
}
