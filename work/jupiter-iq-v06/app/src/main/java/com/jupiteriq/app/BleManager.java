package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;

/** Passive observation only. The sole remote write is the standard notification/indication CCCD. */
@SuppressLint("MissingPermission")
public final class BleManager {
    public interface Listener {
        void onState(String state);
        void onConnectionChanged(boolean connected, String reason);
        void onDiagnostic(String type, String detail);
        void onPacket(String characteristic, byte[] data);
        void onBleSessionStart(String sessionId, long wallMs, long elapsedNanos, String address, String mode);
        void onBleSessionEnd(String sessionId, long wallMs, long elapsedNanos, String reason);
        void onBleEvent(String sessionId, long wallMs, long elapsedNanos, String type, String detail, Integer status);
        void onGattItem(String sessionId, String kind, String serviceUuid, String characteristicUuid,
                        String descriptorUuid, Integer properties, Integer permissions);
        void onRawPacket(RawBlePacket packet);
    }

    private static final UUID SERVICE = UUID.fromString("5456534D-5647-5341-5342-454E544F5251");
    private static final UUID RX = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
    private static final UUID CCC = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final String DEFAULT_ADDRESS = "9A:3E:C9:64:E0:58";

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private boolean running, scanning, subscribed, connected;
    private int reconnectAttempt;
    private Runnable connectionTimeout;
    private String sessionId;
    private long packetSequence;
    private long operationSequence;

    public BleManager(Context context, Listener listener) {
        this.context = context.getApplicationContext(); this.listener = listener;
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
    }

    public void start() { running = true; reconnectAttempt = 0; scan(); }

    public void stop() {
        running = false; handler.removeCallbacksAndMessages(null); stopScan(); connected = false;
        endSession("monitoring_stopped");
        BluetoothGatt old = gatt; gatt = null;
        if (old != null) { if (permitted()) old.disconnect(); old.close(); }
        listener.onState("BLE: stopped");
    }

    private boolean permitted() {
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private String target() { return context.getSharedPreferences("jupiter", Context.MODE_PRIVATE).getString("scooter_address", DEFAULT_ADDRESS); }

    private void scan() {
        if (!running || !permitted()) { listener.onState("BLE: permission unavailable"); return; }
        if (adapter == null || !adapter.isEnabled()) { listener.onState("BLE: Bluetooth is off; retrying"); scheduleReconnect(); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { scheduleReconnect(); return; }
        scanning = true; listener.onState("BLE: scanning for scooter"); scanner.startScan(scanCallback);
        handler.postDelayed(() -> { if (scanning) { stopScan(); scheduleReconnect(); } }, 15_000L);
    }

    private void stopScan() { if (scanning) { scanning = false; if (scanner != null && permitted()) scanner.stopScan(scanCallback); } }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult result) {
            if (!running || !permitted()) return;
            BluetoothDevice device = result.getDevice();
            if (!target().equalsIgnoreCase(device.getAddress())) return;
            stopScan(); connect(device);
        }
        @Override public void onScanFailed(int error) { listener.onDiagnostic("BLE_SCAN_FAILED", "error=" + error); listener.onState("BLE: scan failed " + error); scheduleReconnect(); }
    };

    private void connect(BluetoothDevice device) {
        if (!running || !permitted()) return;
        listener.onState("BLE: connecting"); subscribed = false; connected = false;
        sessionId = UUID.randomUUID().toString(); packetSequence = 0; operationSequence = 0;
        listener.onBleSessionStart(sessionId, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(), device.getAddress(), "standard_monitoring");
        event("CONNECT_ATTEMPT", "address=" + device.getAddress() + " bond_state=" + device.getBondState(), null);
        listener.onDiagnostic("BLE_CONNECT_ATTEMPT", "address=" + device.getAddress() + " bond_state=" + device.getBondState());
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE);
        connectionTimeout = () -> { if (running && gatt != null) { listener.onState("BLE: connection timeout"); closeAndRetry("connection_timeout"); } };
        handler.postDelayed(connectionTimeout, 20_000L);
    }

    private void discoverAfterBond(BluetoothGatt current) {
        if (current != gatt || !running) return;
        int bond = current.getDevice().getBondState();
        if (bond == BluetoothDevice.BOND_BONDING) { handler.postDelayed(() -> discoverAfterBond(current), 500L); return; }
        listener.onState("BLE: discovering services");
        if (!current.discoverServices()) closeAndRetry("service_discovery_start_failed");
    }

    private void logGattInventory(BluetoothGatt current) {
        StringBuilder out = new StringBuilder("bond_state=").append(current.getDevice().getBondState());
        for (BluetoothGattService service : current.getServices()) {
            out.append(" service=").append(service.getUuid());
            listener.onGattItem(sessionId, "service", service.getUuid().toString(), null, null, null, null);
            for (BluetoothGattCharacteristic ch : service.getCharacteristics()) {
                out.append(" char=").append(ch.getUuid()).append(" props=0x").append(Integer.toHexString(ch.getProperties()));
                listener.onGattItem(sessionId, "characteristic", service.getUuid().toString(), ch.getUuid().toString(), null, ch.getProperties(), null);
                for (BluetoothGattDescriptor d : ch.getDescriptors()) {
                    out.append(" desc=").append(d.getUuid()).append(" perms=0x").append(Integer.toHexString(d.getPermissions()));
                    listener.onGattItem(sessionId, "descriptor", service.getUuid().toString(), ch.getUuid().toString(), d.getUuid().toString(), null, d.getPermissions());
                }
            }
        }
        listener.onDiagnostic("BLE_GATT_INVENTORY", out.toString());
    }

    private void subscribe(BluetoothGatt current) {
        if (current != gatt || subscribed) return;
        BluetoothGattService service = current.getService(SERVICE);
        BluetoothGattCharacteristic rx = service == null ? null : service.getCharacteristic(RX);
        if (rx == null) { listener.onState("BLE: telemetry characteristic missing"); closeAndRetry("telemetry_characteristic_missing"); return; }
        int properties = rx.getProperties();
        boolean canNotify = (properties & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0;
        boolean canIndicate = (properties & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0;
        listener.onDiagnostic("BLE_SUBSCRIPTION", "char=" + rx.getUuid() + " properties=0x" + Integer.toHexString(properties) + " notify=" + canNotify + " indicate=" + canIndicate + " bond_state=" + current.getDevice().getBondState());
        if (!canNotify && !canIndicate) { listener.onState("BLE: characteristic cannot notify"); closeAndRetry("notification_property_missing"); return; }
        subscribed = true;
        if (!current.setCharacteristicNotification(rx, true)) { listener.onState("BLE: local notification setup failed"); closeAndRetry("local_notification_failed"); return; }
        BluetoothGattDescriptor ccc = rx.getDescriptor(CCC);
        if (ccc == null) { reconnectAttempt = 0; listener.onState("BLE: listening (no CCCD found)"); return; }
        byte[] value = canNotify ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
        String operationId = "cccd-" + (++operationSequence);
        int result = Build.VERSION.SDK_INT >= 33 ? current.writeDescriptor(ccc, value) : legacyWriteDescriptor(current, ccc, value);
        listener.onRawPacket(new RawBlePacket(sessionId, ++packetSequence, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(),
                "TX", "descriptor_write_request", SERVICE.toString(), rx.getUuid().toString(), ccc.getUuid().toString(), value, result, operationId));
        listener.onDiagnostic("BLE_CCCD_WRITE", "enqueue_status=" + result + " mode=" + (canNotify ? "notify" : "indicate") + " descriptor_permissions=0x" + Integer.toHexString(ccc.getPermissions()));
        if (result != BluetoothStatusCodes.SUCCESS) { reconnectAttempt = 0; listener.onState("BLE: local listener active; CCCD enqueue=" + result); }
        else listener.onState("BLE: subscribing to passive telemetry");
    }

    @SuppressWarnings("deprecation") private int legacyWriteDescriptor(BluetoothGatt current, BluetoothGattDescriptor descriptor, byte[] value) {
        descriptor.setValue(value); return current.writeDescriptor(descriptor) ? BluetoothStatusCodes.SUCCESS : BluetoothStatusCodes.ERROR_UNKNOWN;
    }

    private void closeAndRetry(String reason) {
        if (connectionTimeout != null) handler.removeCallbacks(connectionTimeout);
        subscribed = false;
        if (connected) { connected = false; listener.onConnectionChanged(false, reason); }
        BluetoothGatt old = gatt; gatt = null;
        if (old != null) { if (permitted()) old.disconnect(); old.close(); }
        endSession(reason);
        scheduleReconnect();
    }

    private void event(String type, String detail, Integer status) {
        listener.onBleEvent(sessionId, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(), type, detail, status);
    }

    private void endSession(String reason) {
        String id = sessionId; sessionId = null;
        if (id != null) listener.onBleSessionEnd(id, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(), reason);
    }

    private void scheduleReconnect() {
        if (!running) return;
        stopScan(); long delay = Math.min(60_000L, 5_000L * (1L << Math.min(3, reconnectAttempt++)));
        listener.onState("BLE: reconnecting in " + delay / 1000 + "s"); handler.postDelayed(this::scan, delay);
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt current, int status, int state) {
            handler.post(() -> {
                if (current != gatt) return;
                event("CONNECTION_STATE", "state=" + state, status);
                if (status == BluetoothGatt.GATT_SUCCESS && state == BluetoothProfile.STATE_CONNECTED) {
                    if (connectionTimeout != null) handler.removeCallbacks(connectionTimeout);
                    connected = true; listener.onConnectionChanged(true, "gatt_connected"); listener.onState("BLE: connected"); discoverAfterBond(current);
                } else if (state == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) closeAndRetry("gatt_disconnected_status_" + status);
            });
        }

        @Override public void onServicesDiscovered(BluetoothGatt current, int status) {
            handler.post(() -> {
                if (current != gatt) return;
                event("SERVICES_DISCOVERED", "count=" + current.getServices().size(), status);
                listener.onDiagnostic("BLE_SERVICES_DISCOVERED", "status=" + status + " service_count=" + current.getServices().size());
                if (status != BluetoothGatt.GATT_SUCCESS) { closeAndRetry("service_discovery_status_" + status); return; }
                logGattInventory(current);
                // No MTU request: keep the GATT queue empty before the CCCD operation.
                subscribe(current);
            });
        }

        @Override public void onDescriptorWrite(BluetoothGatt current, BluetoothGattDescriptor descriptor, int status) {
            handler.post(() -> {
                if (current != gatt) return;
                event("DESCRIPTOR_WRITE_RESULT", "descriptor=" + descriptor.getUuid(), status);
                reconnectAttempt = 0;
                listener.onDiagnostic("BLE_CCCD_RESULT", "descriptor=" + descriptor.getUuid() + " status=" + status + " bond_state=" + current.getDevice().getBondState());
                listener.onState(status == BluetoothGatt.GATT_SUCCESS ? "BLE: observing telemetry (no control writes)" : "BLE: local listener active; CCCD status=" + status);
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt current, BluetoothGattCharacteristic characteristic, byte[] value) { deliver(current, characteristic, value); }
        @SuppressWarnings("deprecation") @Override public void onCharacteristicChanged(BluetoothGatt current, BluetoothGattCharacteristic characteristic) { if (Build.VERSION.SDK_INT < 33) deliver(current, characteristic, characteristic.getValue()); }
    };

    private void deliver(BluetoothGatt current, BluetoothGattCharacteristic characteristic, byte[] value) {
        if (current != gatt || value == null) return;
        byte[] captured = value.clone();
        BluetoothGattService parent = characteristic.getService();
        listener.onRawPacket(new RawBlePacket(sessionId, ++packetSequence, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(),
                "RX", "characteristic_changed", parent == null ? null : parent.getUuid().toString(),
                characteristic.getUuid().toString(), null, captured, null, null));
        // Compatibility decoder path remains limited to the verified telemetry characteristic.
        if (RX.equals(characteristic.getUuid())) listener.onPacket(characteristic.getUuid().toString(), captured);
    }
}
