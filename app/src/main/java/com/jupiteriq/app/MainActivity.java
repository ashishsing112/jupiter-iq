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
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PERMISSION_REQUEST = 10, EXPORT_REQUEST = 11, ENABLE_BLUETOOTH_REQUEST = 12, BACKUP_REQUEST = 13, RESTORE_REQUEST = 14;
    private TextView serviceState, gpsState, bleState, speed, speedLabel, distance, duration, maxSpeed, scooterLine, reliabilityWarning;
    private Button monitorButton, gpsModeButton, speedSourceButton;
    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            serviceState.setText(intent.getStringExtra("ride_state"));
            gpsState.setText(intent.getStringExtra("gps_state"));
            bleState.setText(intent.getStringExtra("ble_state"));
            int scooterSpeed = intent.getIntExtra("native_speed_kmh", -1);
            if (scooterSpeed >= 0) { speed.setText(scooterSpeed + " km/h"); speedLabel.setText("CURRENT SPEED  •  SCOOTER"); }
            else { speed.setText(String.format(Locale.ROOT, "%.1f km/h", intent.getFloatExtra("speed_kmh", 0))); speedLabel.setText("CURRENT SPEED  •  GPS"); }
            float rideScooterKm = intent.getFloatExtra("ride_native_km", -1);
            distance.setText(rideScooterKm >= 0 ? String.format(Locale.ROOT, "%.1f km", rideScooterKm) : String.format(Locale.ROOT, "%.2f km", intent.getFloatExtra("distance_km", 0)));
            scooterLine.setText(scooterSummary(intent));
            duration.setText(formatDuration(intent.getLongExtra("duration_ms", 0)));
            maxSpeed.setText(String.format(Locale.ROOT, "%.1f km/h", intent.getFloatExtra("max_speed_kmh", 0)));
            updateMonitorButton(); updateReliabilityWarning();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28,28,28,28);
        root.setOnApplyWindowInsetsListener((v, insets) -> { android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars()); v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom); return insets; });
        root.addView(text("JUPITER IQ  /  0.11.1 BACKUP ALPHA",23));
        serviceState=text("Monitoring is off",18); root.addView(serviceState);
        gpsState=text("GPS: monitoring off",15); root.addView(gpsState);
        bleState=text("BLE: idle",15); root.addView(bleState);
        reliabilityWarning=text("",13); reliabilityWarning.setPadding(0,10,0,0); reliabilityWarning.setOnClickListener(v->{if(bluetoothOff())requestBluetooth();}); root.addView(reliabilityWarning);
        speedLabel=addLabel(root,"CURRENT SPEED"); speed=metric(root,"0.0 km/h");
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        distance=metricColumn(row,"DISTANCE","0.00 km"); duration=metricColumn(row,"DURATION","00:00:00"); maxSpeed=metricColumn(row,"MAX SPEED","0.0 km/h");
        root.addView(row,new LinearLayout.LayoutParams(-1,-2));
        scooterLine=text("SCOOTER: no data yet",14); scooterLine.setPadding(0,0,0,12); root.addView(scooterLine);
        monitorButton=button("Enable ride monitoring",this::toggleMonitoring); root.addView(monitorButton);
        LinearLayout actions=new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL);
        addWeighted(actions,button("Ride history",()->startActivity(new Intent(this,HistoryActivity.class))));
        addWeighted(actions,button("Fuel records",()->startActivity(new Intent(this,FuelActivity.class)))); root.addView(actions);
        root.addView(button("Trip A distance check",()->startActivity(new Intent(this,OdometerActivity.class))));
        root.addView(button("Bluetooth intelligence",()->startActivity(new Intent(this,BluetoothIntelligenceActivity.class))));
        gpsModeButton=button("",this::toggleGpsMode); root.addView(gpsModeButton); updateGpsModeButton();
        speedSourceButton=button("",this::toggleSpeedSource); root.addView(speedSourceButton); updateSpeedSourceButton();
        root.addView(button("Battery and background settings",this::openBatterySettings));
        LinearLayout backups=new LinearLayout(this); backups.setOrientation(LinearLayout.HORIZONTAL);
        addWeighted(backups,button("Back up data",this::beginBackup));
        addWeighted(backups,button("Restore backup",this::beginRestore)); root.addView(backups);
        root.addView(button("Export all data (JSON)",this::beginExport));
        TextView note=text("Leave monitoring on: rides start by themselves when the scooter switches on, and GPS sleeps while it is off. With Bluetooth and the status heartbeat on, speed, odometer, range and economy come from the scooter; GPS records the route. Every app-visible Bluetooth payload is preserved before decoding.",13); note.setPadding(0,18,0,0); root.addView(note);
        // Scrolls so the controls added since v0.9.0 no longer squeeze the ride metrics out of view.
        ScrollView scroll=new ScrollView(this); scroll.addView(root); setContentView(scroll);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") @SuppressWarnings("deprecation") @Override protected void onStart(){super.onStart();IntentFilter filter=new IntentFilter(RideMonitoringService.ACTION_STATE);if(Build.VERSION.SDK_INT>=33)registerReceiver(stateReceiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(stateReceiver,filter);if(isMonitoring()&&hasPermissions())startForegroundService(new Intent(this,RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));updateMonitorButton();updateReliabilityWarning();}
    @Override protected void onStop(){unregisterReceiver(stateReceiver);super.onStop();}

    private void toggleMonitoring(){
        if(isMonitoring()){
            getSharedPreferences("jupiter",MODE_PRIVATE).edit().putBoolean("monitoring",false).apply();startService(new Intent(this,RideMonitoringService.class).setAction(RideMonitoringService.ACTION_STOP));updateMonitorButton(); return;
        }
        if(!hasPermissions()){requestNeededPermissions();return;}
        startForegroundService(new Intent(this,RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));
        getSharedPreferences("jupiter",MODE_PRIVATE).edit().putBoolean("monitoring",true).apply(); updateMonitorButton();
    }
    private boolean hasPermissions(){return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED&&(Build.VERSION.SDK_INT<33||checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
    private void requestNeededPermissions(){if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.POST_NOTIFICATIONS},PERMISSION_REQUEST);else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.ACCESS_FINE_LOCATION},PERMISSION_REQUEST);}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==PERMISSION_REQUEST&&hasPermissions())toggleMonitoring();else if(request==PERMISSION_REQUEST)new AlertDialog.Builder(this).setTitle("Permissions required").setMessage("Bluetooth observation, precise GPS, and foreground notifications are required for reliable ride monitoring. You can grant them in App info.").setPositiveButton("Open App info",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).setNegativeButton("Cancel",null).show();}
    private void beginExport(){startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"jupiter-iq-export-"+System.currentTimeMillis()+".json"),EXPORT_REQUEST);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==ENABLE_BLUETOOTH_REQUEST){updateReliabilityWarning();return;}if((request==BACKUP_REQUEST||request==RESTORE_REQUEST)&&result==RESULT_OK&&data!=null&&data.getData()!=null){if(request==BACKUP_REQUEST)finishBackup(data.getData());else checkRestore(data.getData());return;}if(request!=EXPORT_REQUEST||result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();new Thread(()->{try{ExportManager.writeJson(this,uri);runOnUiThread(()->Toast.makeText(this,"Export complete",Toast.LENGTH_SHORT).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Export failed: "+e.getMessage(),Toast.LENGTH_LONG).show());}},"JupiterExport").start();}
    // A backup is the whole database as one file; restoring replaces everything on the phone after a confirmation.
    private void beginBackup(){startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.sqlite3").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,BackupManager.fileName(System.currentTimeMillis(),java.time.ZoneId.systemDefault())),BACKUP_REQUEST);}
    private void finishBackup(Uri uri){Toast.makeText(this,"Backing up…",Toast.LENGTH_SHORT).show();new Thread(()->{try{BackupManager.backUp(this,uri);String saved=BackupManager.describe(BackupManager.current(this),java.time.ZoneId.systemDefault());runOnUiThread(()->message("Backup saved","Saved "+saved+".\n\nKeep a copy off the phone too, for example in cloud storage or on a computer, so a lost phone does not take your rides with it."));}catch(Exception e){runOnUiThread(()->message("Backup failed",String.valueOf(e.getMessage())));}},"JupiterBackup").start();}
    private void beginRestore(){if(isMonitoring()){message("Turn off monitoring first","Restoring replaces the ride database, so monitoring must be off while it happens. Turn it off, restore, then turn it back on.");return;}startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),RESTORE_REQUEST);}
    private void checkRestore(Uri uri){Toast.makeText(this,"Checking backup…",Toast.LENGTH_SHORT).show();new Thread(()->{java.io.File staged=null;try{staged=BackupManager.stage(this,uri);BackupManager.Summary backup=BackupManager.inspect(staged),now=BackupManager.current(this);java.time.ZoneId zone=java.time.ZoneId.systemDefault();java.io.File file=staged;
        runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Replace data on this phone?").setMessage("Backup: "+BackupManager.describe(backup,zone)+"\n\nOn this phone now: "+BackupManager.describe(now,zone)+"\n\nEverything on the phone is replaced by the backup. A copy of the current data is kept in the app until the next restore."+(backup.settings?"\n\nThe backup's settings (status heartbeat, GPS mode, speed source) replace this phone's too. Monitoring stays off until you turn it on.":"\n\nThis backup was made before settings were included, so this phone's settings are kept.")).setPositiveButton("Replace",(d,w)->restore(file)).setNegativeButton("Cancel",(d,w)->BackupManager.discard(file)).setOnCancelListener(d->BackupManager.discard(file)).show());}
        catch(Exception e){BackupManager.discard(staged);runOnUiThread(()->message("Cannot restore this file",String.valueOf(e.getMessage())));}},"JupiterRestoreCheck").start();}
    private void restore(java.io.File staged){if(isMonitoring()){BackupManager.discard(staged);message("Turn off monitoring first","Monitoring was turned on, so nothing was restored.");return;}Toast.makeText(this,"Restoring…",Toast.LENGTH_SHORT).show();new Thread(()->{try{boolean settings=BackupManager.restore(this,staged);String now=BackupManager.describe(BackupManager.current(this),java.time.ZoneId.systemDefault());boolean heartbeat=getSharedPreferences("jupiter",MODE_PRIVATE).getBoolean(BleManager.PREF_STATUS_HEARTBEAT,false);
            runOnUiThread(()->{updateGpsModeButton();updateSpeedSourceButton();message("Restore complete","This phone now has "+now+"."+(settings?" Settings were restored too: status heartbeat "+(heartbeat?"on":"off")+".":"")+"\n\nTurn on monitoring when you are ready.");});}catch(Exception e){runOnUiThread(()->message("Restore failed",String.valueOf(e.getMessage())));}},"JupiterRestore").start();}
    private void message(String title,String body){new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK",null).show();}
    private boolean isMonitoring(){return getSharedPreferences("jupiter",MODE_PRIVATE).getBoolean("monitoring",false);}
    private void openBatterySettings(){try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}}
    private void updateReliabilityWarning(){PowerManager p=getSystemService(PowerManager.class);boolean powerSave=p!=null&&p.isPowerSaveMode();boolean exempt=p!=null&&p.isIgnoringBatteryOptimizations(getPackageName());String background=powerSave||!exempt?"Background warning: Power saving or battery optimisation may interrupt GPS. Open the settings below and allow unrestricted background use for Jupiter IQ.":"Background status: battery optimisation exemption detected.";
        if(bluetoothOff()){reliabilityWarning.setText("BLUETOOTH IS OFF: no scooter connection, telemetry or status heartbeat. Tap here to turn it on.\n"+background);reliabilityWarning.setTextColor(0xFFE53935);}else{reliabilityWarning.setText(background);reliabilityWarning.setTextColor(serviceState.getCurrentTextColor());}}
    private boolean bluetoothOff(){android.bluetooth.BluetoothManager m=getSystemService(android.bluetooth.BluetoothManager.class);return m==null||m.getAdapter()==null||!m.getAdapter().isEnabled();}
    @SuppressWarnings("deprecation") private void requestBluetooth(){if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}try{startActivityForResult(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE),ENABLE_BLUETOOTH_REQUEST);}catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}}
    private void updateMonitorButton(){if(monitorButton!=null)monitorButton.setText(isMonitoring()?"Turn off monitoring":"Turn on monitoring");}
    private boolean gpsOnlyWithScooter(){return getSharedPreferences("jupiter",MODE_PRIVATE).getBoolean(RideMonitoringService.PREF_GPS_WITH_SCOOTER,true);}
    private void toggleGpsMode(){getSharedPreferences("jupiter",MODE_PRIVATE).edit().putBoolean(RideMonitoringService.PREF_GPS_WITH_SCOOTER,!gpsOnlyWithScooter()).apply();updateGpsModeButton();}
    private void updateGpsModeButton(){if(gpsModeButton!=null)gpsModeButton.setText(gpsOnlyWithScooter()?"GPS: only while scooter is on":"GPS: always on while monitoring");}
    private boolean scooterSpeed(){return getSharedPreferences("jupiter",MODE_PRIVATE).getBoolean(RideMonitoringService.PREF_SCOOTER_SPEED,true);}
    private void toggleSpeedSource(){getSharedPreferences("jupiter",MODE_PRIVATE).edit().putBoolean(RideMonitoringService.PREF_SCOOTER_SPEED,!scooterSpeed()).apply();updateSpeedSourceButton();}
    private void updateSpeedSourceButton(){if(speedSourceButton!=null)speedSourceButton.setText(scooterSpeed()?"Speed: scooter speedometer (GPS if not connected)":"Speed: GPS");}
    private TextView text(String value,float size){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);return v;}
    private TextView addLabel(LinearLayout root,String value){TextView v=text(value,12);v.setPadding(0,28,0,0);root.addView(v);return v;}
    private static String scooterSummary(Intent i){float odo=i.getFloatExtra("native_odometer_km",-1);if(odo<0)return "SCOOTER: no data yet (needs Bluetooth and the status heartbeat)";
        int range=i.getIntExtra("native_range_km",-1),economy=i.getIntExtra("native_economy_kmpl",-1);long seen=i.getLongExtra("native_odometer_wall_ms",0);
        String age=System.currentTimeMillis()-seen<=10_000L?"live":"last seen "+java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(seen));
        return String.format(Locale.ROOT,"SCOOTER  •  Odo %.1f km%s%s  •  %s",odo,range>=0?"  •  Range "+range+" km":"",economy>=0?"  •  "+economy+" km/l":"",age);}
    private TextView metric(LinearLayout root,String value){TextView v=text(value,36);root.addView(v);return v;}
    private TextView metricColumn(LinearLayout row,String label,String value){LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);TextView l=text(label,11),v=text(value,20);col.addView(l);col.addView(v);row.addView(col,new LinearLayout.LayoutParams(0,-2,1));return v;}
    private Button button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());return b;}
    private void addWeighted(LinearLayout row,View view){row.addView(view,new LinearLayout.LayoutParams(0,-2,1));}
    private static String formatDuration(long ms){long s=ms/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,(s/60)%60,s%60);}
}
