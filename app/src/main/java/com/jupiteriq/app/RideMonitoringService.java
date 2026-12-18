package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import java.util.Locale;

public final class RideMonitoringService extends Service implements LocationListener, RideDetector.Listener, BleManager.Listener {
    public static final String ACTION_START = "com.jupiteriq.app.START", ACTION_STOP = "com.jupiteriq.app.STOP", ACTION_STATE = "com.jupiteriq.app.STATE",
            ACTION_PAUSE_CHANGED = "com.jupiteriq.app.PAUSE_CHANGED";
    /** Set by {@link MonitoringRestartReceiver}: "boot" or "app_update". */
    public static final String EXTRA_STARTED_BY = "started_by";
    /** When true (default), GPS and the wake lock run only while the scooter is connected or a ride is active. */
    public static final String PREF_GPS_WITH_SCOOTER = "gps_only_with_scooter";
    /** When true (default), rides are detected and measured with the scooter's speedometer while it is connected. */
    public static final String PREF_SCOOTER_SPEED = "ride_speed_from_scooter";
    private static final String CHANNEL = "ride-monitoring";
    private static final String GPS_WAITS_FOR_APP = "GPS: off until Jupiter IQ is opened";
    private static final int NOTIFICATION_ID = 60;
    private static final long WATCHDOG_MS = 10_000L, RECOVERY_COOLDOWN_MS = 30_000L, BLE_STATIONARY_STOP_MS = 60_000L;
    private static final long MAX_DISTANCE_GAP_MS = 120_000L, ROW_REFRESH_MS = 10_000L;
    // No minimum distance: while stopped, GPS must keep reporting so a standstill reads as
    // fresh zero-speed fixes rather than a GPS outage (ride 8 lost 4m43s to a 2 m minimum).
    private static final long GPS_INTERVAL_MS = 2_000L;
    private static final float GPS_MIN_DISTANCE_M = 0f;

    private RideDatabase db;
    private BleCaptureRecorder capture;
    private RideDetector detector;
    private BleManager ble;
    private LocationManager locations;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Long rideId;
    private long rideStart, serviceStartElapsed, lastGpsElapsed, lastAuthoritativeElapsed, lastValidLocationWall;
    private long lastNetworkElapsed, lastPoorFixLog, lastRecoveryElapsed, lastMovingElapsed, bothUnavailableSince;
    private final RideDurations durations = new RideDurations();
    private long lastRowWall;
    private double distanceM, rejectedDistanceM, heldWalkM;
    private float maxSpeed, currentSpeed, rideSpeed;
    private int gpsFixes, networkFixes, blePackets, rejectedPoints;
    private Location previous;
    private String bleState = "BLE: starting", gpsState = "GPS: acquiring";
    private boolean shuttingDown, bleConnected, bleSeenDuringRide, bleStopScheduled, rideSpeedFromScooter, scooterCoveringForGps;
    // The last ride ended by a stop; its totals stay in the fields above until the next ride starts.
    private Long lastEndedRideId;
    private String lastEndReason;
    private long lastEstimatedEnd;
    // Latest scooter readings, and the odometer readings bracketing the current ride.
    private Double nativeOdometerKm, rideNativeStartKm, rideNativeEndKm;
    private Integer nativeSpeedKmh, nativeRangeKm, nativeEconomyKmpl;
    // Engine readings for the riding screen, from TVS Connect's Jupiter frame layouts; null until a frame carries them.
    private Integer nativeRpm, engineTempC, intakeTempC, instantKmpl, engineFault, serviceReminder;
    private Float throttlePct, batteryVolts;
    private long engineWall;
    private long nativeOdometerWall, nativeSpeedWall, rideNativeStartWall, rideNativeEndWall, lastNativePublishElapsed, lastScooterSampleElapsed;
    // Standby: GPS off until the scooter's Bluetooth link appears.
    private boolean gpsActive;
    /**
     * Whether Android lets this service use location. Started at boot, before the app has been opened, it may not:
     * monitoring then runs on the scooter's Bluetooth alone and the speedometer and odometer record rides, without a
     * route, until the app is next opened.
     */
    private boolean locationAllowed;
    private long gpsOnElapsed, lastScooterElapsed;
    /** The scooter is left to TVS Connect: Bluetooth stays off and GPS records any ride. */
    private boolean scooterPaused;
    private final Runnable pauseEnds = () -> applyPause("pause_ended");
    // Walking after the scooter is switched off reads as standstill; its distance is held in heldWalkM.
    private final ScooterOffGuard scooterOff = new ScooterOffGuard();
    private final BroadcastReceiver bluetoothReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int state = intent.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, -1);
            if (state == android.bluetooth.BluetoothAdapter.STATE_OFF) clearScooterOff("bluetooth_off");
            if (state == android.bluetooth.BluetoothAdapter.STATE_ON || state == android.bluetooth.BluetoothAdapter.STATE_OFF)
                updateGpsMode(state == android.bluetooth.BluetoothAdapter.STATE_ON ? "bluetooth_on" : "bluetooth_off");
        }
    };

    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (db == null || shuttingDown) return;
            runGpsWatchdog();
            handler.postDelayed(this, WATCHDOG_MS);
        }
    };

    private final Runnable heartbeat = new Runnable() {
        @Override public void run() {
            if (db == null || shuttingDown) return;
            long now = SystemClock.elapsedRealtime();
            PowerManager p = getSystemService(PowerManager.class);
            long gpsAge = lastGpsElapsed == 0 ? now - serviceStartElapsed : now - lastGpsElapsed;
            long locationAge = lastAuthoritativeElapsed == 0 ? now - serviceStartElapsed : now - lastAuthoritativeElapsed;
            boolean exempt = p != null && p.isIgnoringBatteryOptimizations(getPackageName());
            db.addDiagnostic(rideId, "HEALTH", String.format(Locale.ROOT,
                    "battery=%d gps_active=%s gps_fixes=%d network_fixes=%d gps_age_ms=%d location_age_ms=%d gps_state=%s power_save=%s battery_exempt=%s screen_on=%s ble_packets=%d ble_connected=%s ride_state=%s rejected_points=%d rejected_distance_m=%.1f",
                    batteryPercent(), gpsActive, gpsFixes, networkFixes, gpsAge, locationAge, gpsState,
                    p != null && p.isPowerSaveMode(), exempt, p != null && p.isInteractive(), blePackets, bleConnected, detector.getState(), rejectedPoints, rejectedDistanceM));
            handler.postDelayed(this, 60_000L);
        }
    };

    private final Runnable bleStationaryStop = () -> {
        bleStopScheduled = false;
        if (rideId == null || shuttingDown || bleConnected || !bleSeenDuringRide) return;
        long nowElapsed = SystemClock.elapsedRealtime();
        long locationAge = lastAuthoritativeElapsed == 0 ? Long.MAX_VALUE : nowElapsed - lastAuthoritativeElapsed;
        long stationaryFor = nowElapsed - lastMovingElapsed;
        if (!RideEndPolicy.standingAfterLinkLoss(locationAge, rideSpeed, scooterOff.isOff())) return;
        if (stationaryFor >= BLE_STATIONARY_STOP_MS) {
            db.addDiagnostic(rideId, "RIDE_END_CANDIDATE", "ble_disconnected stationary_ms=" + stationaryFor + " location_age_ms=" + locationAge + " scooter_off=" + scooterOff.isOff());
            detector.stop(System.currentTimeMillis(), "ble_disconnected_stationary");
        } else {
            scheduleBleStationaryStop(Math.max(1_000L, BLE_STATIONARY_STOP_MS - stationaryFor));
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        serviceStartElapsed = SystemClock.elapsedRealtime();
        db = new RideDatabase(this);
        capture = new BleCaptureRecorder(db);
        db.closeOrphanedRides(System.currentTimeMillis());
        detector = new RideDetector(this);
        ble = new BleManager(this, this);
        locations = getSystemService(LocationManager.class);
        createChannel();
        String foreground = goForeground();
        if (foreground == null) {
            db.addDiagnostic(null, "SERVICE_START_REFUSED", "foreground service not allowed");
            shuttingDown = true; stopSelf(); return;
        }
        db.addDiagnostic(null, "SERVICE_CREATE", "foreground=" + foreground + " app=" + Ui.version(this) + " heartbeat=" + getSharedPreferences("jupiter", MODE_PRIVATE).getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false) + " device=" + Build.MANUFACTURER + " " + Build.MODEL + " sdk=" + Build.VERSION.SDK_INT + " battery=" + batteryPercent());
        IntentFilter bluetooth = new IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(bluetoothReceiver, bluetooth, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(bluetoothReceiver, bluetooth);
        startSensors();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? "restart-null" : String.valueOf(intent.getAction());
        db.addDiagnostic(rideId, "SERVICE_COMMAND", "action=" + action + " flags=" + flags + " start_id=" + startId);
        if (intent != null && ACTION_STOP.equals(intent.getAction())) { shutdown(); return START_NOT_STICKY; }
        if (shuttingDown) return START_NOT_STICKY;
        if (intent != null && intent.hasExtra(EXTRA_STARTED_BY)) db.addDiagnostic(null, "MONITORING_RESTARTED", "after=" + intent.getStringExtra(EXTRA_STARTED_BY) + " location=" + locationAllowed);
        // Opening the app sends START, and with the app on screen Android allows location again.
        if (!locationAllowed && "location".equals(goForeground())) {
            db.addDiagnostic(rideId, "LOCATION_ALLOWED", "reason=app_opened");
            if (gpsActive) { stopLocationUpdates(); registerLocationUpdates("location_allowed"); }
        }
        if (intent != null && ACTION_PAUSE_CHANGED.equals(intent.getAction())) applyPause("requested");
        return START_STICKY;
    }

    /**
     * Starts or upgrades the foreground service: with location if Android allows it, otherwise on Bluetooth alone.
     * @return "location", "bluetooth", or null if neither was allowed
     */
    private String goForeground() {
        Notification n = notification("Preparing monitoring");
        if (Build.VERSION.SDK_INT < 34) { startForeground(NOTIFICATION_ID, n); locationAllowed = true; return "location"; }
        try {
            startForeground(NOTIFICATION_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION | android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            locationAllowed = true; return "location";
        } catch (RuntimeException locationRefused) {
            locationAllowed = false;
            try { startForeground(NOTIFICATION_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); return "bluetooth"; }
            catch (RuntimeException bluetoothRefused) { return null; }
        }
    }

    private void startSensors() {
        getSharedPreferences("jupiter", MODE_PRIVATE).edit().putBoolean("monitoring", true).apply();
        // GPS runs for a grace period at start, then standby turns it off until the scooter connects.
        lastScooterElapsed = SystemClock.elapsedRealtime();
        setGpsActive(true, "monitoring_start");
        if (Monitoring.pausedUntil(this) > 0) applyPause("monitoring_start"); else ble.start();
        handler.post(watchdog);
        handler.postDelayed(heartbeat, 60_000L);
        db.addDiagnostic(null, "MONITORING_START", "fine_location=" + hasLocationPermission() + " gps_enabled=" + isGpsEnabled() + " battery=" + batteryPercent());
        publish(stateLabel());
    }

    private boolean scooterSpeedPreferred() { return getSharedPreferences("jupiter", MODE_PRIVATE).getBoolean(PREF_SCOOTER_SPEED, true); }
    /** The rider's Speed choice, overridden by the speedometer while GPS is quiet: see {@link SpeedSource#scooterDrives}. */
    private boolean scooterDrives() {
        long age = lastAuthoritativeElapsed == 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() - lastAuthoritativeElapsed;
        return SpeedSource.scooterDrives(scooterSpeedPreferred(), age);
    }
    private long scooterSpeedAge() { return nativeSpeedKmh == null ? Long.MAX_VALUE : System.currentTimeMillis() - nativeSpeedWall; }

    private boolean standbyEnabled() { return getSharedPreferences("jupiter", MODE_PRIVATE).getBoolean(PREF_GPS_WITH_SCOOTER, true); }

    private void updateGpsMode(String reason) {
        if (shuttingDown) return;
        long sinceScooter = SystemClock.elapsedRealtime() - lastScooterElapsed;
        // While the scooter is left to TVS Connect, GPS is the only way to see a ride, so it never sleeps.
        setGpsActive(ScooterPresencePolicy.gpsNeeded(standbyEnabled() && !scooterPaused, !bluetoothOff(), bleConnected, rideId != null, sinceScooter), reason);
    }

    /** Lets go of the scooter, or takes it back, to match the pause the rider set. */
    private void applyPause(String reason) {
        if (shuttingDown) return;
        long until = Monitoring.pausedUntil(this);
        handler.removeCallbacks(pauseEnds);
        if (until > 0 && !scooterPaused) {
            scooterPaused = true;
            ble.stop(); bleConnected = false;
            // A link given up on purpose is not the scooter switching off.
            clearScooterOff("paused"); cancelBleStop();
            bleState = "BLE: paused for TVS Connect";
            db.addDiagnostic(rideId, "SCOOTER_PAUSED", "reason=" + reason + " until_ms=" + until);
        } else if (until == 0 && scooterPaused) {
            scooterPaused = false;
            getSharedPreferences("jupiter", MODE_PRIVATE).edit().remove(Monitoring.PREF_PAUSE_UNTIL).apply();
            db.addDiagnostic(rideId, "SCOOTER_RESUMED", "reason=" + reason);
            lastScooterElapsed = SystemClock.elapsedRealtime();
            ble.start();
        }
        if (until > 0) handler.postDelayed(pauseEnds, Math.max(1_000L, until - System.currentTimeMillis()));
        updateGpsMode(scooterPaused ? "scooter_paused" : "scooter_resumed");
        publish(stateLabel());
    }

    private void setGpsActive(boolean active, String reason) {
        if (active == gpsActive) return;
        gpsActive = active;
        if (active) { acquireWakeLock(); gpsOnElapsed = SystemClock.elapsedRealtime(); registerLocationUpdates(reason); }
        else { stopLocationUpdates(); releaseWakeLock(); currentSpeed = rideSpeed = 0; previous = null; }
        db.addDiagnostic(rideId, active ? "GPS_ON" : "GPS_STANDBY", "reason=" + reason + " ble_connected=" + bleConnected + " bluetooth_on=" + !bluetoothOff());
        setGpsState(!active ? "GPS: off • waiting for scooter" : locationAllowed ? "GPS: acquiring" : GPS_WAITS_FOR_APP);
        publish(stateLabel());
    }

    private String stateLabel() { return rideId != null ? "Recording ride" : gpsActive ? "Waiting for movement" : "Waiting for scooter"; }

    private boolean hasLocationPermission() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    private boolean isGpsEnabled() { try { return locations != null && locations.isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (Exception e) { return false; } }

    private void registerLocationUpdates(String reason) {
        if (!hasLocationPermission() || locations == null) { setGpsState("GPS: permission required"); return; }
        if (!locationAllowed) { setGpsState(GPS_WAITS_FOR_APP); return; }
        try { locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, GPS_INTERVAL_MS, GPS_MIN_DISTANCE_M, this); } catch (IllegalArgumentException | SecurityException e) { db.addDiagnostic(rideId, "GPS_REGISTER_FAILED", "provider=gps reason=" + reason + " error=" + e.getClass().getSimpleName()); }
        try { locations.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5_000L, 5f, this); } catch (IllegalArgumentException | SecurityException e) { db.addDiagnostic(rideId, "GPS_REGISTER_FAILED", "provider=network reason=" + reason + " error=" + e.getClass().getSimpleName()); }
    }

    private void recoverLocationUpdates(String reason) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastRecoveryElapsed < RECOVERY_COOLDOWN_MS) return;
        lastRecoveryElapsed = now;
        try { if (locations != null) locations.removeUpdates(this); } catch (SecurityException ignored) {}
        registerLocationUpdates("watchdog_" + reason);
        db.addDiagnostic(rideId, "GPS_RECOVERY", "reason=" + reason + " attempt_elapsed_ms=" + now);
    }

    private void runGpsWatchdog() {
        updateGpsMode("watchdog");
        if (!gpsActive) { setGpsState("GPS: off • waiting for scooter"); return; }
        long elapsed = SystemClock.elapsedRealtime(), wall = System.currentTimeMillis();
        // Ages count from when GPS was last switched on, so standby time is not mistaken for an outage.
        long gpsAge = elapsed - Math.max(lastGpsElapsed, gpsOnElapsed);
        long locationAge = elapsed - Math.max(lastAuthoritativeElapsed, gpsOnElapsed);
        if (!hasLocationPermission()) setGpsState("GPS: permission required");
        else if (!locationAllowed) setGpsState(GPS_WAITS_FOR_APP);
        else if (!isGpsEnabled()) setGpsState("GPS: location services off");
        else if (lastGpsElapsed < gpsOnElapsed) setGpsState(gpsAge > 30_000L ? "GPS: no fix" : "GPS: acquiring");
        else if (gpsAge <= 10_000L) setGpsState("GPS: healthy");
        else if (gpsAge <= 30_000L) setGpsState("GPS: degraded");
        else if (gpsAge <= 120_000L) setGpsState("GPS: stale • recovering");
        else setGpsState("GPS: unavailable • recovering");

        if (locationAllowed && hasLocationPermission() && isGpsEnabled() && gpsAge >= 30_000L) recoverLocationUpdates("stale_" + gpsAge);
        if (rideId == null) return;

        boolean locationStale = locationAge >= RideEndPolicy.GPS_STALE_MS;
        boolean scooterLive = SpeedSource.useScooter(scooterDrives(), bleConnected, nativeSpeedKmh, scooterSpeedAge());
        detector.tick(wall, elapsed, locationStale && !scooterLive);
        if (locationStale && !bleConnected) {
            detector.markPossibleEnd();
            if (bothUnavailableSince == 0) {
                bothUnavailableSince = elapsed;
                db.addDiagnostic(rideId, "SIGNALS_UNAVAILABLE", "location_age_ms=" + locationAge + " ble_connected=false");
            }
        } else {
            bothUnavailableSince = 0;
        }
        long bothUnavailable = bothUnavailableSince == 0 ? 0 : elapsed - bothUnavailableSince;
        String reason = RideEndPolicy.signalLossReason(locationAge, bleConnected, bothUnavailable, scooterLive);
        if (reason != null && detector.isRiding()) {
            db.addDiagnostic(rideId, "RIDE_END_CANDIDATE", "reason=" + reason + " location_age_ms=" + locationAge + " both_unavailable_ms=" + bothUnavailable);
            detector.stop(wall, reason);
        }
    }

    @Override public void onLocationChanged(Location location) {
        if (!gpsActive) return; // a fix delivered just after standby must not start a ride
        long elapsed = SystemClock.elapsedRealtime();
        boolean fromGps = LocationManager.GPS_PROVIDER.equals(location.getProvider());
        if (!fromGps) { lastNetworkElapsed = elapsed; networkFixes++; }

        if (!location.hasAccuracy() || location.getAccuracy() > 50f) {
            rejectLocation("poor_accuracy provider=" + location.getProvider() + " accuracy_m=" + (location.hasAccuracy() ? location.getAccuracy() : -1), 0);
            return;
        }

        boolean networkFallback = !fromGps && (lastGpsElapsed == 0 || elapsed - lastGpsElapsed > 30_000L)
                && location.hasSpeed() && location.getAccuracy() <= 30f;
        if (!fromGps && !networkFallback) return;

        if (fromGps) {
            if (lastGpsElapsed > 0 && elapsed - lastGpsElapsed > 10_000L) db.addDiagnostic(rideId, "GPS_GAP", "gap_ms=" + (elapsed - lastGpsElapsed));
            lastGpsElapsed = elapsed; gpsFixes++;
        }

        long now = location.getTime() > 0 ? location.getTime() : System.currentTimeMillis();
        long sampleAge = System.currentTimeMillis() - now;
        if (!LocationSamplePolicy.isFresh(System.currentTimeMillis(), now)) {
            rejectLocation("stale_timestamp provider=" + location.getProvider() + " age_ms=" + sampleAge, 0);
            return;
        }
        float speed = location.hasSpeed() ? Math.max(0, location.getSpeed()) : 0;
        lastAuthoritativeElapsed = elapsed;
        lastValidLocationWall = now;
        currentSpeed = speed;
        boolean wasOff = scooterOff.isOff();
        float gpsRideSpeed = scooterOff.rideSpeed(speed);
        if (wasOff && !scooterOff.isOff()) scooterOffCleared("vehicle_speed");
        rideSpeedFromScooter = SpeedSource.useScooter(scooterDrives(), bleConnected, nativeSpeedKmh, scooterSpeedAge());
        rideSpeed = SpeedSource.rideSpeedMps(scooterDrives(), bleConnected, nativeSpeedKmh, scooterSpeedAge(), gpsRideSpeed);
        if (fromGps) setGpsState("GPS: healthy"); else setGpsState("GPS: stale • network fallback");

        if (rideSpeed > RideDetector.STATIONARY_SPEED_MPS) {
            lastMovingElapsed = elapsed;
            cancelBleStop();
            if (rideId != null && bleSeenDuringRide && !bleConnected) scheduleBleStationaryStop(BLE_STATIONARY_STOP_MS);
        }
        // While the speedometer is live it drives detection from handleNative, fix or no fix.
        if (!rideSpeedFromScooter) detector.sample(now, elapsed, rideSpeed, bleConnected);
        if (networkFallback) db.addDiagnostic(rideId, "LOCATION_FALLBACK", "network speed used accuracy_m=" + location.getAccuracy());

        if (rideId != null) recordRideLocation(location, now, rideSpeed);
        publish(stateLabel());
    }

    private void recordRideLocation(Location location, long now, float speed) {
        durations.sample(now, speed, LocationManager.GPS_PROVIDER.equals(location.getProvider()));
        if (previous != null) {
            long dt = now - previous.getTime();
            float step = previous.distanceTo(location);
            if (dt <= 0) {
                rejectLocation("out_of_order dt_ms=" + dt, step);
            } else if (dt > MAX_DISTANCE_GAP_MS) {
                rejectLocation("distance_gap dt_ms=" + dt + " step_m=" + step, step);
            } else {
                double maxPlausible = Math.max(100.0, dt / 1000.0 * 55.0 + location.getAccuracy() + previous.getAccuracy());
                // The speedometer reads 0 only while the wheels are still, so any GPS step then is drift.
                boolean scooterStopped = rideSpeedFromScooter && speed == 0f;
                boolean stationaryDrift = scooterStopped || speed <= RideDetector.STATIONARY_SPEED_MPS && previous.hasSpeed()
                        && previous.getSpeed() <= RideDetector.STATIONARY_SPEED_MPS
                        && step <= Math.max(location.getAccuracy(), previous.getAccuracy()) * 1.2;
                if (step > maxPlausible) rejectLocation("implausible_jump dt_ms=" + dt + " step_m=" + step, step);
                else if (scooterOff.isOff()) heldWalkM += step;
                else if (stationaryDrift) rejectedDistanceM += step;
                else distanceM += step;
            }
        }
        maxSpeed = Math.max(maxSpeed, speed);
        db.addLocation(rideId, now, location.getLatitude(), location.getLongitude(), location.getAccuracy(), speed, location.hasAltitude() ? location.getAltitude() : 0);
        updateRideRow(now);
        previous = new Location(location);
    }

    private void updateRideRow(long now) {
        lastRowWall = now;
        db.updateRide(rideId, rideStart, now, distanceM, maxSpeed, durations.movingMs, durations.stationaryMs,
                durations.gpsGapMs(rideStart, now), lastValidLocationWall, rejectedPoints, rejectedDistanceM);
    }

    private void rejectLocation(String detail, double rejectedM) {
        rejectedPoints++; rejectedDistanceM += Math.max(0, rejectedM);
        long elapsed = SystemClock.elapsedRealtime();
        if (elapsed - lastPoorFixLog >= 60_000L) { lastPoorFixLog = elapsed; db.addDiagnostic(rideId, "LOCATION_REJECTED", detail); }
    }

    @Override public void onRideStart(long timestamp) {
        if (lastEndedRideId != null && RideEndPolicy.shouldResume(lastEndReason, lastEstimatedEnd, timestamp)) { resumeRide(timestamp); return; }
        lastEndedRideId = null;
        rideStart = timestamp; distanceM = 0; rejectedDistanceM = 0; heldWalkM = 0; maxSpeed = 0; previous = null;
        durations.reset(); lastRowWall = 0; rejectedPoints = 0;
        bothUnavailableSince = 0; bleSeenDuringRide = bleConnected; lastMovingElapsed = SystemClock.elapsedRealtime();
        boolean recentOdometer = nativeOdometerKm != null && nativeOdometerWall >= timestamp - NativeTelemetry.PRE_RIDE_MS;
        rideNativeStartKm = rideNativeEndKm = recentOdometer ? nativeOdometerKm : null;
        rideNativeStartWall = rideNativeEndWall = recentOdometer ? nativeOdometerWall : 0;
        rideId = db.startRide(timestamp);
        if (recentOdometer) db.updateNativeDistance(rideId, rideNativeStartKm, rideNativeEndKm, "recording");
        db.addDiagnostic(rideId, "RIDE_START", "reason=two_movement_samples battery=" + batteryPercent() + " gps_fixes=" + gpsFixes + " ble_packets=" + blePackets + " ble_connected=" + bleConnected + " odometer_km=" + rideNativeStartKm + " speed_source=" + (rideSpeedFromScooter ? "scooter" : "gps"));
        publish("Recording ride");
    }

    private void resumeRide(long timestamp) {
        long gap = timestamp - lastEstimatedEnd;
        rideId = lastEndedRideId; lastEndedRideId = null;
        // The stop was observed as stationary; no route is invented across it.
        durations.addStop(gap); previous = null;
        bothUnavailableSince = 0; bleSeenDuringRide = bleConnected; lastMovingElapsed = SystemClock.elapsedRealtime();
        db.reopenRide(rideId);
        db.addDiagnostic(rideId, "RIDE_RESUME", "gap_ms=" + gap + " previous_reason=" + lastEndReason + " distance_m=" + Math.round(distanceM));
        publish("Recording ride");
    }

    @Override public void onRideStop(long sessionClosed, String reason) {
        if (rideId == null) return;
        cancelBleStop();
        long estimatedEnd;
        String confidence;
        boolean stationaryStop = reason.equals("stationary_timeout") || reason.equals("ble_disconnected_stationary");
        if (stationaryStop) {
            estimatedEnd = Math.max(rideStart, detector.getLastMovementWallMs());
            confidence = reason.equals("stationary_timeout") ? "high" : "medium";
        } else if (reason.equals("gps_and_ble_unavailable") || reason.equals("gps_unavailable_timeout") || reason.equals("service_destroyed")) {
            estimatedEnd = RideEndPolicy.signalLossEnd(rideStart, lastValidLocationWall, nativeSpeedWall);
            confidence = "low";
        } else {
            estimatedEnd = sessionClosed;
            confidence = reason.equals("monitoring_stopped") ? "manual" : "low";
        }
        // Walking after the scooter was switched off is not part of the ride, however the ride was stopped.
        if (scooterOff.isOff()) estimatedEnd = Math.max(rideStart, Math.min(estimatedEnd, detector.getLastMovementWallMs()));
        if (stationaryStop || scooterOff.isOff()) durations.rewindTo(estimatedEnd);
        durations.extendTo(estimatedEnd);
        durations.capTo(estimatedEnd - rideStart);
        long gpsGapMs = durations.gpsGapMs(rideStart, estimatedEnd);
        db.addDiagnostic(rideId, "RIDE_STOP", "reason=" + reason + " confidence=" + confidence + " estimated_end_ms=" + estimatedEnd + " session_closed_ms=" + sessionClosed + " distance_m=" + Math.round(distanceM) + " moving_ms=" + durations.movingMs + " stationary_ms=" + durations.stationaryMs + " gps_unavailable_ms=" + gpsGapMs
                + " scooter_off=" + scooterOff.isOff() + " walk_excluded_m=" + Math.round(heldWalkM));
        db.finishRide(rideId, rideStart, estimatedEnd, sessionClosed, distanceM, maxSpeed, durations.movingMs,
                durations.stationaryMs, gpsGapMs, lastValidLocationWall, rejectedPoints,
                rejectedDistanceM, reason, confidence);
        if (rideNativeStartKm != null) {
            double uncoveredKm = db.uncoveredGpsKm(rideId, rideStart, estimatedEnd, rideNativeStartWall, rideNativeEndWall);
            String nativeStatus = NativeTelemetry.coverageStatus(rideNativeStartWall, rideNativeEndWall, rideStart, estimatedEnd, uncoveredKm);
            db.updateNativeDistance(rideId, rideNativeStartKm, rideNativeEndKm, nativeStatus);
            db.addDiagnostic(rideId, "RIDE_NATIVE_DISTANCE", "status=" + nativeStatus + " start_km=" + rideNativeStartKm + " end_km=" + rideNativeEndKm
                    + " first_ms=" + rideNativeStartWall + " last_ms=" + rideNativeEndWall + " uncovered_gps_km=" + String.format(java.util.Locale.US, "%.3f", uncoveredKm));
        }
        lastEndedRideId = rideId; lastEndReason = reason; lastEstimatedEnd = estimatedEnd;
        rideId = null; previous = null; bleSeenDuringRide = false; bothUnavailableSince = 0; currentSpeed = rideSpeed = 0; heldWalkM = 0;
        publish(reason.equals("monitoring_stopped") ? "Monitoring stopped" : "Ride saved");
        updateGpsMode("ride_saved");
    }

    @Override public void onState(String state) { bleState = state; db.addDiagnostic(rideId, "BLE_STATE", state); publish(stateLabel()); }
    @Override public void onDiagnostic(String type, String detail) { db.addDiagnostic(rideId, type, detail); }

    @Override public void onConnectionChanged(boolean connected, String reason) {
        bleConnected = connected;
        PowerManager power = getSystemService(PowerManager.class);
        db.addDiagnostic(rideId, "BLE_LINK", "connected=" + connected + " reason=" + reason + " screen_on=" + (power != null && power.isInteractive()));
        lastScooterElapsed = SystemClock.elapsedRealtime();
        if (connected) clearScooterOff("reconnected");
        else if (scooterOff.onDisconnect(nativeSpeedKmh, nativeSpeedWall, System.currentTimeMillis()))
            db.addDiagnostic(rideId, "SCOOTER_OFF", "last_speed_kmh=0 last_frame_age_ms=" + (System.currentTimeMillis() - nativeSpeedWall));
        updateGpsMode(connected ? "scooter_connected" : "scooter_disconnected");
        if (connected) { cancelBleStop(); if (rideId != null) bleSeenDuringRide = true; }
        else if (rideId != null && bleSeenDuringRide && !shuttingDown) scheduleBleStationaryStop(BLE_STATIONARY_STOP_MS);
    }

    @Override public void onPacket(String characteristic, byte[] data) {
        blePackets++; TelemetryDecoder.Frame frame = TelemetryDecoder.decode(data);
        db.addTelemetry(rideId, System.currentTimeMillis(), characteristic, TelemetryDecoder.hex(data), frame, currentSpeed * 3.6f);
        if (blePackets % 100 == 0) db.addDiagnostic(rideId, "BLE_PACKET_MILESTONE", "count=" + blePackets + " frame=" + frame.type);
        handleNative(data);
    }

    private void handleNative(byte[] data) {
        long now = System.currentTimeMillis();
        Integer speed = NativeTelemetry.speedKmh(data), range = NativeTelemetry.rangeKm(data);
        if (speed != null) {
            nativeSpeedKmh = speed; nativeSpeedWall = now;
            // Frames arrive far more often than GPS fixes, so the ride's top speed is taken from every one.
            if (rideId != null && SpeedSource.useScooter(scooterDrives(), bleConnected, speed, 0)) maxSpeed = Math.max(maxSpeed, speed / 3.6f);
            long elapsed = SystemClock.elapsedRealtime();
            if (elapsed - lastScooterSampleElapsed >= SpeedSource.SCOOTER_SAMPLE_MS) { lastScooterSampleElapsed = elapsed; sampleScooterSpeed(now, elapsed, speed); }
        }
        if (range != null) { nativeRangeKm = range; nativeEconomyKmpl = NativeTelemetry.averageEconomyKmpl(data); instantKmpl = NativeTelemetry.instantEconomyKmpl(data); }
        Integer rpm = NativeTelemetry.rpm(data);
        if (rpm != null) { nativeRpm = rpm; throttlePct = NativeTelemetry.throttlePercent(data); engineWall = now; }
        Integer engineC = NativeTelemetry.engineTempC(data);
        if (engineC != null) { engineTempC = engineC; intakeTempC = NativeTelemetry.intakeTempC(data); batteryVolts = NativeTelemetry.batteryVolts(data); }
        Integer fault = NativeTelemetry.engineFaultCode(data);
        if (fault != null) {
            if (!fault.equals(engineFault) && fault != 0) db.addDiagnostic(rideId, "ENGINE_FAULT_CODE", "mil_code=" + fault);
            engineFault = fault; serviceReminder = NativeTelemetry.serviceReminder(data);
        }
        Double odometer = NativeTelemetry.odometerKm(data);
        if (odometer != null) {
            boolean changed = !odometer.equals(nativeOdometerKm);
            nativeOdometerKm = odometer; nativeOdometerWall = now;
            if (rideId != null) {
                if (rideNativeStartKm == null) { rideNativeStartKm = odometer; rideNativeStartWall = now; changed = true; }
                rideNativeEndKm = odometer; rideNativeEndWall = now;
                // Writes only on each 0.1 km step, so a crash still leaves the readings so far.
                if (changed) db.updateNativeDistance(rideId, rideNativeStartKm, rideNativeEndKm, "recording");
            }
        }
        long elapsed = SystemClock.elapsedRealtime();
        if (elapsed - lastNativePublishElapsed >= 1_000L) { lastNativePublishElapsed = elapsed; publish(stateLabel()); }
    }

    /**
     * Rides start and stop on the speedometer even when GPS has no fix: on 5 Dec 2026 a phone in power saving
     * lost GPS for most of two trips, and as detection waited for fixes, neither became a ride. Riders who chose GPS
     * speed get the same cover while GPS is quiet.
     */
    private void sampleScooterSpeed(long now, long elapsed, int speedKmh) {
        boolean drives = SpeedSource.useScooter(scooterDrives(), bleConnected, speedKmh, 0);
        boolean covering = drives && !scooterSpeedPreferred();
        if (covering != scooterCoveringForGps) {
            scooterCoveringForGps = covering;
            db.addDiagnostic(rideId, "SPEED_SOURCE", covering ? "speedometer covering for quiet GPS" : "back to GPS");
        }
        if (!drives) return;
        rideSpeedFromScooter = true; rideSpeed = speedKmh / 3.6f;
        if (rideSpeed > RideDetector.STATIONARY_SPEED_MPS) { lastMovingElapsed = elapsed; cancelBleStop(); }
        detector.sample(now, elapsed, rideSpeed);
        if (rideId == null) return;
        durations.sample(now, rideSpeed, false);
        // Without GPS fixes nothing else keeps the saved ride's end and times current.
        if (now - lastRowWall >= ROW_REFRESH_MS) updateRideRow(now);
    }

    @Override public void onBleSessionStart(String sessionId, long wallMs, long elapsedNanos, String address, String mode) {
        capture.sessionStart(sessionId, wallMs, elapsedNanos, address, mode);
    }

    @Override public void onBleSessionEnd(String sessionId, long wallMs, long elapsedNanos, String reason) {
        capture.sessionEnd(sessionId, wallMs, elapsedNanos, reason);
    }

    @Override public void onBleEvent(String sessionId, long wallMs, long elapsedNanos, String type, String detail, Integer status) {
        capture.event(sessionId, wallMs, elapsedNanos, type, detail, status);
    }

    @Override public void onGattItem(String sessionId, String kind, String serviceUuid, String characteristicUuid,
                                     String descriptorUuid, Integer properties, Integer permissions) {
        capture.gatt(sessionId, kind, serviceUuid, characteristicUuid, descriptorUuid, properties, permissions);
    }

    /**
     * Every raw Bluetooth packet, stored as bytes and text. It made up about three quarters of the database by
     * 10 Dec 2026 while duplicating the decoded frames in {@code telemetry}, so it is off unless research needs it.
     */
    static final String PREF_RAW_CAPTURE = "raw_capture_enabled";

    @Override public void onRawPacket(RawBlePacket packet) {
        // This handoff always happens before the compatibility decoder callback.
        if (getSharedPreferences("jupiter", MODE_PRIVATE).getBoolean(PREF_RAW_CAPTURE, false)) capture.packet(packet);
    }

    private void clearScooterOff(String reason) {
        if (!scooterOff.isOff()) return;
        scooterOff.clear();
        scooterOffCleared(reason);
    }

    /** The scooter was not off after all, so the slow movement held back was riding. */
    private void scooterOffCleared(String reason) {
        db.addDiagnostic(rideId, "SCOOTER_OFF_CLEARED", "reason=" + reason + " held_m=" + Math.round(heldWalkM) + " ride_active=" + (rideId != null));
        if (rideId != null) distanceM += heldWalkM;
        heldWalkM = 0;
    }

    private void scheduleBleStationaryStop(long delayMs) { if (bleStopScheduled) return; bleStopScheduled = true; handler.postDelayed(bleStationaryStop, delayMs); }
    private void cancelBleStop() { handler.removeCallbacks(bleStationaryStop); bleStopScheduled = false; }

    private void setGpsState(String state) { if (!state.equals(gpsState)) { gpsState = state; db.addDiagnostic(rideId, "GPS_STATE", state); publish(stateLabel()); } }

    private void publish(String rideState) {
        long duration = rideId == null ? 0 : Math.max(0, System.currentTimeMillis() - rideStart);
        Intent i = new Intent(ACTION_STATE).setPackage(getPackageName())
                .putExtra("ride_state", rideState).putExtra("ride_phase", detector.getState().name())
                .putExtra("ble_state", bleState).putExtra("gps_state", gpsState)
                .putExtra("speed_kmh", currentSpeed * 3.6f).putExtra("distance_km", (float) (distanceM / 1000))
                .putExtra("duration_ms", duration).putExtra("moving_duration_ms", durations.movingMs)
                .putExtra("max_speed_kmh", maxSpeed * 3.6f);
        long now = System.currentTimeMillis();
        boolean scooterSpeed = SpeedSource.useScooter(scooterSpeedPreferred(), bleConnected, nativeSpeedKmh, scooterSpeedAge());
        i.putExtra("native_speed_kmh", scooterSpeed ? nativeSpeedKmh : -1)
                .putExtra("native_odometer_km", nativeOdometerKm == null ? -1f : nativeOdometerKm.floatValue())
                .putExtra("native_odometer_wall_ms", nativeOdometerWall)
                .putExtra("native_range_km", nativeRangeKm == null ? -1 : nativeRangeKm)
                .putExtra("native_economy_kmpl", nativeEconomyKmpl == null ? -1 : nativeEconomyKmpl);
        // Engine readings go out only while fresh, so a screen never shows a stale RPM after the link drops.
        boolean engineLive = System.currentTimeMillis() - engineWall <= 5_000L && bleConnected;
        i.putExtra("native_rpm", engineLive && nativeRpm != null ? nativeRpm : -1)
                .putExtra("native_throttle", engineLive && throttlePct != null ? throttlePct : -1f)
                .putExtra("native_engine_c", engineLive && engineTempC != null ? engineTempC : Integer.MIN_VALUE)
                .putExtra("native_intake_c", engineLive && intakeTempC != null ? intakeTempC : Integer.MIN_VALUE)
                .putExtra("native_battery_v", engineLive && batteryVolts != null ? batteryVolts : -1f)
                .putExtra("native_instant_kmpl", engineLive && instantKmpl != null ? instantKmpl : -1)
                .putExtra("native_engine_fault", engineFault == null ? 0 : engineFault)
                .putExtra("native_service_due", serviceReminder == null ? 0 : serviceReminder);
        Double rideNative = rideId == null ? null : NativeTelemetry.rideDistanceKm(rideNativeStartKm, rideNativeEndKm);
        i.putExtra("ride_native_km", rideNative == null ? -1f : rideNative.floatValue());
        sendBroadcast(i);
        String text = rideState + (rideId == null ? "" : String.format(Locale.ROOT, " • %.2f km • %s", distanceM / 1000, gpsState));
        if (bluetoothOff()) text = "Bluetooth is off: no scooter data • " + text;
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(text));
    }

    private boolean bluetoothOff() {
        android.bluetooth.BluetoothManager m = getSystemService(android.bluetooth.BluetoothManager.class);
        return m == null || m.getAdapter() == null || !m.getAdapter().isEnabled();
    }

    /**
     * No Stop action: on 7 Dec 2026 monitoring was stopped by mistake mid-trip and the turn arrows stopped with it.
     * Monitoring is turned off in More.
     */
    private Notification notification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent content = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("Jupiter IQ monitoring").setContentText(text).setContentIntent(content)
                .setOngoing(true).build();
    }

    private void createChannel() {
        NotificationChannel c = new NotificationChannel(CHANNEL, "Ride monitoring", NotificationManager.IMPORTANCE_LOW);
        c.setDescription("Keeps GPS ride recording active"); getSystemService(NotificationManager.class).createNotificationChannel(c);
    }

    @SuppressLint("WakelockTimeout") private void acquireWakeLock() {
        PowerManager p = getSystemService(PowerManager.class);
        if (p == null) return;
        if (wakeLock == null) { wakeLock = p.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JupiterIQ:RideMonitoring"); wakeLock.setReferenceCounted(false); }
        if (!wakeLock.isHeld()) wakeLock.acquire();
    }

    private void releaseWakeLock() { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
    private int batteryPercent() { BatteryManager b = getSystemService(BatteryManager.class); return b == null ? -1 : b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); }

    private void shutdown() {
        shuttingDown = true; db.addDiagnostic(rideId, "MONITORING_STOP", "requested battery=" + batteryPercent());
        detector.stop(System.currentTimeMillis(), "monitoring_stopped"); ble.stop(); stopLocationUpdates();
        getSharedPreferences("jupiter", MODE_PRIVATE).edit().putBoolean("monitoring", false).apply();
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
    }

    private void stopLocationUpdates() { try { if (locations != null) locations.removeUpdates(this); } catch (SecurityException ignored) {} }

    @Override public void onProviderDisabled(String provider) { db.addDiagnostic(rideId, "LOCATION_PROVIDER", provider + " disabled"); }
    @Override public void onProviderEnabled(String provider) { db.addDiagnostic(rideId, "LOCATION_PROVIDER", provider + " enabled"); }

    @Override public void onDestroy() {
        shuttingDown = true; handler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(bluetoothReceiver); } catch (IllegalArgumentException ignored) {}
        db.addDiagnostic(rideId, "SERVICE_DESTROY", "battery=" + batteryPercent() + " gps_fixes=" + gpsFixes + " network_fixes=" + networkFixes + " ble_packets=" + blePackets);
        detector.stop(System.currentTimeMillis(), "service_destroyed"); ble.stop(); stopLocationUpdates(); releaseWakeLock();
        if (capture != null) capture.flushAndStop(); db.close(); super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
