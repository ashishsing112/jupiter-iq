package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.List;

/** Chooses which scooter monitoring looks for: a short open scan, scooters listed first, one tap to switch. */
@SuppressLint("MissingPermission")
public class ScooterPickerActivity extends ThemedActivity {
    static final String PREF_PREVIOUS_ADDRESS = "previous_scooter_address";
    private static final long SCAN_MS = 15_000L, REDRAW_MS = 500L;
    private static final int PERMISSION_REQUEST = 21;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ScooterCandidates found = new ScooterCandidates();
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private boolean scanning, redrawPending;
    private TextView current, status;
    private Button scanButton, switchBack;
    private LinearLayout list;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
        // The shared frame keeps the page clear of the status bar; padding inside the scroll let it slide under it.
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.title(this, "Scooter"));
        current = Ui.text(this, "", 15, 0); current.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8)); root.addView(current);
        root.addView(Ui.text(this, "Switch the scooter on, keep it close, and scan. Scooters are listed first. "
                + "Your rides, fuel and history stay as they are: the app keeps one history, shared by every scooter you use it with.", 13, Ui.SECONDARY));
        scanButton = new Button(this); scanButton.setOnClickListener(v -> { if (scanning) stopScan("Scan stopped."); else scan(); }); root.addView(scanButton);
        status = Ui.text(this, "", 13, Ui.SECONDARY); root.addView(status);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); root.addView(list);
        switchBack = new Button(this); switchBack.setOnClickListener(v -> switchBack()); root.addView(switchBack);
        setContentView(Ui.screen(this, root, -1));
        updateLabels();
    }

    @Override protected void onPause() { super.onPause(); if (scanning) stopScan("Scan stopped."); }

    private void updateLabels() {
        current.setText("Monitoring looks for " + address() + (address().equals(BleManager.DEFAULT_ADDRESS) ? " (the original scooter)." : "."));
        scanButton.setText(scanning ? "Stop scanning" : "Scan for scooters");
        String previous = prefs().getString(PREF_PREVIOUS_ADDRESS, null);
        boolean canGoBack = previous != null && !previous.equalsIgnoreCase(address());
        switchBack.setVisibility(canGoBack ? View.VISIBLE : View.GONE);
        if (canGoBack) switchBack.setText("Switch back to " + previous);
    }

    private void scan() {
        if (prefs().getBoolean("monitoring", false)) {
            message("Turn off monitoring first", "Monitoring holds the connection to the current scooter, so the scan cannot see it. Turn monitoring off in More under Riding, choose here, then open Jupiter IQ again to turn it back on.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}, PERMISSION_REQUEST);
            return;
        }
        if (adapter == null || !adapter.isEnabled()) { status.setText("Bluetooth is off. Turn it on and scan again."); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { status.setText("Bluetooth is not ready yet. Try again in a moment."); return; }
        scanning = true;
        scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback);
        status.setText("Scanning…");
        handler.postDelayed(() -> { if (scanning) stopScan(null); }, SCAN_MS);
        updateLabels(); redraw();
    }

    private void stopScan(String note) {
        scanning = false; handler.removeCallbacksAndMessages(null); redrawPending = false;
        if (scanner != null && checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) scanner.stopScan(callback);
        redraw();
        if (note != null) status.setText(note);
        else if (found.sorted(address()).isEmpty()) status.setText("Nothing found. Is the scooter switched on and close by? It cannot be seen while another phone is connected to it.");
        else status.setText("Tap your scooter to use it. Not listed? Make sure it is switched on and scan again.");
        updateLabels();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != PERMISSION_REQUEST) return;
        for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) { status.setText("Nearby devices permission is needed to scan."); return; }
        scan();
    }

    private final ScanCallback callback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult result) {
            BluetoothDevice device = result.getDevice();
            ScanRecord record = result.getScanRecord();
            String name = record != null && record.getDeviceName() != null ? record.getDeviceName() : device.getName();
            List<ParcelUuid> services = record == null ? null : record.getServiceUuids();
            boolean scooterService = services != null && services.contains(new ParcelUuid(BleManager.SERVICE));
            found.add(device.getAddress(), name, result.getRssi(), scooterService, device.getBondState() == BluetoothDevice.BOND_BONDED);
            if (!redrawPending) { redrawPending = true; handler.postDelayed(() -> { redrawPending = false; redraw(); }, REDRAW_MS); }
        }
        @Override public void onScanFailed(int error) { scanning = false; status.setText("The scan failed (error " + error + "). Try again."); updateLabels(); }
    };

    private void redraw() {
        list.removeAllViews();
        for (ScooterCandidates.Device d : found.sorted(address())) {
            TextView row = Ui.text(this, ScooterCandidates.label(d, address()), 15, d.likelyScooter() ? 0 : Ui.SECONDARY);
            int pad = Ui.dp(this, 10); row.setPadding(0, pad, 0, pad);
            row.setOnClickListener(v -> choose(d));
            list.addView(row);
        }
        if (scanning) status.setText("Scanning…  " + found.size() + " Bluetooth device" + (found.size() == 1 ? "" : "s") + " nearby");
    }

    private void choose(ScooterCandidates.Device d) {
        if (d.address.equalsIgnoreCase(address())) { message("Already in use", "Monitoring already looks for this scooter."); return; }
        String name = d.name == null ? d.address : d.name + " (" + d.address + ")";
        new AlertDialog.Builder(this).setTitle("Use this scooter?")
                .setMessage("Monitoring will look for " + name + " from now on."
                        + (d.likelyScooter() ? "" : "\n\nThis does not look like a TVS scooter, so it may never send scooter data.")
                        + "\n\nIf it asks to pair when it first connects, accept. Its speed, odometer and range readings have only been checked on the original scooter, so compare them with its dashboard on the first ride.")
                .setPositiveButton("Use it", (x, w) -> use(d.address)).setNegativeButton("Cancel", null).show();
    }

    private void switchBack() {
        String previous = prefs().getString(PREF_PREVIOUS_ADDRESS, null);
        if (previous != null) use(previous);
    }

    private void use(String address) {
        if (scanning) stopScan(null);
        prefs().edit().putString(PREF_PREVIOUS_ADDRESS, address()).putString(BleManager.PREF_SCOOTER_ADDRESS, address).apply();
        updateLabels(); redraw();
        status.setText("Saved. Turn on monitoring with the scooter switched on.");
    }

    private String address() { return prefs().getString(BleManager.PREF_SCOOTER_ADDRESS, BleManager.DEFAULT_ADDRESS).toUpperCase(java.util.Locale.ROOT); }
    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }
    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
}
