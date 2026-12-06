package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;

/**
 * Observation by default: the only remote write is the standard notification/indication CCCD.
 * When the user opts in, it also sends TVS Connect's {@code 5B 4A} phone-status packet (see {@link StatusPacket}),
 * and, as a second opt-in, Google Maps' turns as the cluster's navigation frames (see {@link ClusterNavigator}).
 * Finds the scooter with an address-filtered scan, then reconnects after drops with background auto-connect.
 */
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

    static final UUID SERVICE = UUID.fromString("5456534D-5647-5341-5342-454E544F5251");
    private static final UUID RX = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
    private static final UUID TX = UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
    private static final UUID CCC = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    /** The scooter this app was built against; another one is chosen on the scooter screen in More. */
    static final String DEFAULT_ADDRESS = "9A:3E:C9:64:E0:58", PREF_SCOOTER_ADDRESS = "scooter_address";
    public static final String PREF_STATUS_HEARTBEAT = "status_heartbeat_enabled", PREF_OVERSPEED_KMH = "overspeed_limit_kmh";
    static final String PREF_CLUSTER_NAVIGATION = "cluster_navigation_enabled";
    /** Battery, signal, network type and missed calls in the heartbeat, instead of TVS Connect's empty values. */
    static final String PREF_PHONE_STATUS = "phone_status_enabled";
    private static final long PHONE_STATUS_REFRESH_MS = 15_000L;
    // The scooter streams only after the phone's first write and drops a silent link about 11 s after connecting
    // (6 Dec 2026 capture), so the first heartbeat goes out promptly, as TVS Connect's does; then one write per
    // second paced by the write callback.
    private static final long HEARTBEAT_BASELINE_MS = 300L, HEARTBEAT_INTERVAL_MS = 1_000L,
            HEARTBEAT_RETRY_MS = 2_000L, HEARTBEAT_CALLBACK_TIMEOUT_MS = 5_000L;
    // With cluster navigation on, the chain wakes this often so a navigation pair goes out between heartbeats.
    private static final long NAVIGATION_SLOT_MS = 300L;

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
    private Runnable statusTask;
    private long statusWrites, navigationWrites, lastHeartbeatElapsed, phoneStatusElapsed = Long.MIN_VALUE / 2;
    private StatusPacket.Phone phoneStatus = StatusPacket.Phone.EMPTY;
    // The scooter as last seen in a scan; Android needs a scanned device to auto-connect to a random address.
    private BluetoothDevice lastDevice;
    private Runnable autoConnectRefresh;

    public BleManager(Context context, Listener listener) {
        this.context = context.getApplicationContext(); this.listener = listener;
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
    }

    public void start() { running = true; reconnectAttempt = 0; scan(); }

    public void stop() {
        running = false; handler.removeCallbacksAndMessages(null); statusTask = null; stopScan(); connected = false;
        endSession("monitoring_stopped");
        BluetoothGatt old = gatt; gatt = null;
        if (old != null) { if (permitted()) old.disconnect(); old.close(); }
        listener.onState("BLE: stopped");
    }

    private boolean permitted() {
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private SharedPreferences prefs() { return context.getSharedPreferences("jupiter", Context.MODE_PRIVATE); }
    private String target() { return prefs().getString(PREF_SCOOTER_ADDRESS, DEFAULT_ADDRESS); }
    private boolean heartbeatEnabled() { return prefs().getBoolean(PREF_STATUS_HEARTBEAT, false); }
    private boolean navigationEnabled() { return prefs().getBoolean(PREF_CLUSTER_NAVIGATION, false); }
    /** Read every 15 s rather than every heartbeat: the missed-call count is a database query. */
    private StatusPacket.Phone phoneStatus(long nowElapsed) {
        if (!prefs().getBoolean(PREF_PHONE_STATUS, false)) return StatusPacket.Phone.EMPTY;
        if (nowElapsed - phoneStatusElapsed >= PHONE_STATUS_REFRESH_MS) {
            StatusPacket.Phone fresh = PhoneStatusReader.read(context);
            if (!fresh.toString().equals(phoneStatus.toString())) event("PHONE_STATUS", fresh.toString(), null);
            phoneStatus = fresh; phoneStatusElapsed = nowElapsed;
        }
        return phoneStatus;
    }
    /** Delay to the next write slot after a successful write. */
    private long nextSlotMs() { return navigationEnabled() && ClusterNavigator.SHARED.pending() ? NAVIGATION_SLOT_MS : HEARTBEAT_INTERVAL_MS; }
    private boolean screenOn() { PowerManager p = context.getSystemService(PowerManager.class); return p != null && p.isInteractive(); }

    private void scan() {
        if (!running || !permitted()) { listener.onState("BLE: permission unavailable"); return; }
        if (adapter == null || !adapter.isEnabled()) { listener.onState("BLE: Bluetooth is off; retrying"); scheduleReconnect(); return; }
        String address = target();
        if (!BluetoothAdapter.checkBluetoothAddress(address)) { listener.onState("BLE: invalid scooter address " + address); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { scheduleReconnect(); return; }
        // Filtered by address: Android keeps these running with the screen off, whereas unfiltered scans pause.
        List<ScanFilter> filters = Collections.singletonList(new ScanFilter.Builder().setDeviceAddress(address).build());
        ScanSettings settings = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
        scanning = true; listener.onState("BLE: scanning for scooter");
        listener.onDiagnostic("BLE_SCAN_START", "filter=address screen_on=" + screenOn());
        scanner.startScan(filters, settings, scanCallback);
        handler.postDelayed(() -> {
            if (!scanning) return;
            stopScan(); listener.onDiagnostic("BLE_SCAN_RESULT", "found=false screen_on=" + screenOn());
            if (lastDevice != null) connect(lastDevice, true); else scheduleReconnect();
        }, BleReconnectPolicy.SCAN_WINDOW_MS);
    }

    private void stopScan() { if (scanning) { scanning = false; if (scanner != null && permitted()) scanner.stopScan(scanCallback); } }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult result) {
            if (!running || !permitted()) return;
            BluetoothDevice device = result.getDevice();
            if (!target().equalsIgnoreCase(device.getAddress()) || !scanning) return;
            stopScan(); lastDevice = device;
            listener.onDiagnostic("BLE_SCAN_RESULT", "found=true rssi=" + result.getRssi() + " screen_on=" + screenOn());
            connect(device, false);
        }
        @Override public void onScanFailed(int error) { listener.onDiagnostic("BLE_SCAN_FAILED", "error=" + error); listener.onState("BLE: scan failed " + error); scheduleReconnect(); }
    };

    /** autoConnect=true waits in the Bluetooth controller until the scooter is in range, with no scanning. */
    private void connect(BluetoothDevice device, boolean autoConnect) {
        if (!running || !permitted()) return;
        if (adapter == null || !adapter.isEnabled()) { listener.onState("BLE: Bluetooth is off; retrying"); scheduleReconnect(); return; }
        listener.onState("BLE: connecting"); subscribed = false; connected = false;
        sessionId = UUID.randomUUID().toString(); packetSequence = 0; operationSequence = 0; statusWrites = 0; navigationWrites = 0;
        listener.onBleSessionStart(sessionId, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(), device.getAddress(),
                heartbeatEnabled() ? "status_heartbeat" : "standard_monitoring");
        String detail = "address=" + device.getAddress() + " bond_state=" + device.getBondState() + " auto_connect=" + autoConnect + " screen_on=" + screenOn();
        event("CONNECT_ATTEMPT", detail, null);
        listener.onDiagnostic("BLE_CONNECT_ATTEMPT", detail);
        BluetoothGatt pending = device.connectGatt(context, autoConnect, callback, BluetoothDevice.TRANSPORT_LE);
        gatt = pending;
        if (pending == null) { closeAndRetry("connect_gatt_unavailable"); return; }
        if (autoConnect) {
            listener.onState("BLE: waiting for scooter");
            autoConnectRefresh = () -> {
                if (!running || gatt != pending || connected) return;
                listener.onDiagnostic("BLE_AUTO_CONNECT_REFRESH", "waited_ms=" + BleReconnectPolicy.AUTO_CONNECT_REFRESH_MS + " screen_on=" + screenOn());
                gatt = null; if (permitted()) pending.disconnect(); pending.close(); endSession("auto_connect_refresh"); scan();
            };
            handler.postDelayed(autoConnectRefresh, BleReconnectPolicy.AUTO_CONNECT_REFRESH_MS);
        } else {
            connectionTimeout = () -> { if (running && gatt == pending) { listener.onState("BLE: connection timeout"); closeAndRetry("connection_timeout"); } };
            handler.postDelayed(connectionTimeout, 20_000L);
        }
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
        if (ccc == null) { reconnectAttempt = 0; listener.onState("BLE: listening (no CCCD found)"); scheduleHeartbeat(current); return; }
        byte[] value = canNotify ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
        String operationId = "cccd-" + (++operationSequence);
        int result = Build.VERSION.SDK_INT >= 33 ? current.writeDescriptor(ccc, value) : legacyWriteDescriptor(current, ccc, value);
        listener.onRawPacket(new RawBlePacket(sessionId, ++packetSequence, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(),
                "TX", "descriptor_write_request", SERVICE.toString(), rx.getUuid().toString(), ccc.getUuid().toString(), value, result, operationId));
        listener.onDiagnostic("BLE_CCCD_WRITE", "enqueue_status=" + result + " mode=" + (canNotify ? "notify" : "indicate") + " descriptor_permissions=0x" + Integer.toHexString(ccc.getPermissions()));
        if (result != BluetoothStatusCodes.SUCCESS) { reconnectAttempt = 0; listener.onState("BLE: local listener active; CCCD enqueue=" + result); }
        else listener.onState("BLE: subscribing to passive telemetry");
        // v0.5 received telemetry only after status writes, whatever the CCCD outcome.
        scheduleHeartbeat(current);
    }

    @SuppressWarnings("deprecation") private int legacyWriteDescriptor(BluetoothGatt current, BluetoothGattDescriptor descriptor, byte[] value) {
        descriptor.setValue(value); return current.writeDescriptor(descriptor) ? BluetoothStatusCodes.SUCCESS : BluetoothStatusCodes.ERROR_UNKNOWN;
    }

    private void scheduleHeartbeat(BluetoothGatt current) {
        if (current != gatt || statusTask != null || !heartbeatEnabled()) return;
        event("STATUS_HEARTBEAT_BASELINE", "passive_ms=" + HEARTBEAT_BASELINE_MS, null);
        postStatus(current, HEARTBEAT_BASELINE_MS, null);
    }

    private void postStatus(BluetoothGatt current, long delayMs, String timeoutEvent) {
        cancelHeartbeat();
        statusTask = () -> { statusTask = null; if (timeoutEvent != null) event(timeoutEvent, "writes=" + statusWrites, null); sendStatus(current); };
        handler.postDelayed(statusTask, delayMs);
    }

    private void cancelHeartbeat() { if (statusTask != null) { handler.removeCallbacks(statusTask); statusTask = null; } }

    private void sendStatus(BluetoothGatt current) {
        if (current != gatt || !running) return;
        if (!heartbeatEnabled()) { event("STATUS_HEARTBEAT_STOPPED", "disabled_in_settings writes=" + statusWrites, null); listener.onState("BLE: status heartbeat off"); return; }
        BluetoothGattService service = current.getService(SERVICE);
        BluetoothGattCharacteristic tx = service == null ? null : service.getCharacteristic(TX);
        if (tx == null || (tx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) == 0) {
            String detail = tx == null ? "tx_missing" : "tx_properties=0x" + Integer.toHexString(tx.getProperties());
            event("STATUS_HEARTBEAT_UNAVAILABLE", detail, null); listener.onDiagnostic("BLE_STATUS_HEARTBEAT", "unavailable " + detail); return;
        }
        // One write per slot: a navigation frame when one is due, otherwise the heartbeat once a second.
        long now = SystemClock.elapsedRealtime();
        byte[] navigation = navigationEnabled() ? ClusterNavigator.SHARED.next(now) : null;
        if (navigation == null && navigationEnabled() && now - lastHeartbeatElapsed < HEARTBEAT_INTERVAL_MS - NAVIGATION_SLOT_MS / 3) {
            postStatus(current, NAVIGATION_SLOT_MS, null); return;
        }
        int overspeed = StatusPacket.clampOverspeed(prefs().getInt(PREF_OVERSPEED_KMH, StatusPacket.DEFAULT_OVERSPEED_KMH));
        byte[] value = navigation != null ? navigation : StatusPacket.build(Calendar.getInstance(), overspeed, phoneStatus(now));
        int result = Build.VERSION.SDK_INT >= 33 ? current.writeCharacteristic(tx, value, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) : legacyWriteCharacteristic(current, tx, value);
        listener.onRawPacket(new RawBlePacket(sessionId, ++packetSequence, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos(),
                "TX", "characteristic_write_no_response", SERVICE.toString(), TX.toString(), null, value, result, (navigation != null ? "navigation-" : "status-") + (++operationSequence)));
        if (result != BluetoothStatusCodes.SUCCESS) { event(navigation != null ? "NAVIGATION_WRITE_ENQUEUE_FAILED" : "STATUS_WRITE_ENQUEUE_FAILED", "writes=" + statusWrites, result); postStatus(current, HEARTBEAT_RETRY_MS, null); return; }
        if (navigation != null) {
            if (++navigationWrites == 1) listener.onDiagnostic("BLE_CLUSTER_NAVIGATION", "first_write hex=" + RawBlePacket.hex(value));
        } else if (++statusWrites == 1) {
            listener.onDiagnostic("BLE_STATUS_HEARTBEAT", "first_write overspeed_kmh=" + overspeed + " hex=" + RawBlePacket.hex(value));
            listener.onState("BLE: status heartbeat active");
        }
        if (navigation == null) lastHeartbeatElapsed = now;
        // The write callback schedules the next packet; this only fires if that callback never arrives.
        postStatus(current, HEARTBEAT_CALLBACK_TIMEOUT_MS, "STATUS_WRITE_CALLBACK_TIMEOUT");
    }

    @SuppressWarnings("deprecation") private int legacyWriteCharacteristic(BluetoothGatt current, BluetoothGattCharacteristic characteristic, byte[] value) {
        characteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE); characteristic.setValue(value);
        return current.writeCharacteristic(characteristic) ? BluetoothStatusCodes.SUCCESS : BluetoothStatusCodes.ERROR_UNKNOWN;
    }

    private void closeAndRetry(String reason) {
        if (connectionTimeout != null) handler.removeCallbacks(connectionTimeout);
        if (autoConnectRefresh != null) handler.removeCallbacks(autoConnectRefresh);
        cancelHeartbeat(); subscribed = false;
        if (connected) { connected = false; listener.onConnectionChanged(false, reason); }
        BluetoothGatt old = gatt; gatt = null;
        if (old != null) { if (permitted()) old.disconnect(); old.close(); }
        endSession(reason);
        if (lastDevice == null) { scheduleReconnect(); return; }
        // Re-arm a background connection straight away instead of waiting for a scan to see the scooter.
        long delay = BleReconnectPolicy.autoConnectDelayMs(reconnectAttempt++);
        listener.onState("BLE: reconnecting in " + delay / 1000 + "s");
        handler.postDelayed(() -> { if (running && gatt == null) connect(lastDevice, true); }, delay);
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
                    if (autoConnectRefresh != null) handler.removeCallbacks(autoConnectRefresh);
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
                listener.onState(status == BluetoothGatt.GATT_SUCCESS ? "BLE: observing telemetry" : "BLE: local listener active; CCCD status=" + status);
            });
        }

        @Override public void onCharacteristicWrite(BluetoothGatt current, BluetoothGattCharacteristic characteristic, int status) {
            handler.post(() -> {
                if (current != gatt || !TX.equals(characteristic.getUuid()) || statusTask == null) return;
                if (status != BluetoothGatt.GATT_SUCCESS) { event("STATUS_WRITE_RESULT", "writes=" + statusWrites, status); postStatus(current, HEARTBEAT_RETRY_MS, null); }
                else postStatus(current, nextSlotMs(), null);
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
