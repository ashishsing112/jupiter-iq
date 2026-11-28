package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class BluetoothIntelligenceActivity extends Activity {
    private static final int IMPORT_CSV=71;
    private LinearLayout content; private Button heartbeatButton;
    @Override public void onCreate(Bundle state){super.onCreate(state);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,28,28,28);root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom);return i;});TextView title=text("BLUETOOTH INTELLIGENCE",24);root.addView(title);root.addView(text("Recorder and offline research tools. Nothing beyond the standard notification setup is sent unless the status heartbeat below is turned on.",14));heartbeatButton=button("",this::editHeartbeat);root.addView(heartbeatButton);updateHeartbeatButton();LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(LinearLayout.HORIZONTAL);Button sessions=button("Sessions",this::showSessions),frames=button("Frame families",this::showFrames);buttons.addView(sessions,new LinearLayout.LayoutParams(0,-2,1));buttons.addView(frames,new LinearLayout.LayoutParams(0,-2,1));root.addView(buttons);root.addView(button("Import v0.5 CSV",this::pickCsv));ScrollView scroll=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);showSessions();}
    private void showSessions(){RideDatabase db=new RideDatabase(this);List<String> rows=db.bleSessionSummaries();db.close();show("CONNECTION SESSIONS",rows,"No BLE sessions recorded yet. Enable monitoring near the scooter.");}
    private void showFrames(){RideDatabase db=new RideDatabase(this);List<String> rows=db.bleFrameSummaries();db.close();show("FRAME FAMILIES",rows,"No raw frames recorded or imported yet.");}
    private void show(String heading,List<String> rows,String empty){content.removeAllViews();content.addView(text(heading,18));if(rows.isEmpty())content.addView(text(empty,15));for(String row:rows){TextView v=text(row,15);v.setPadding(0,14,0,14);content.addView(v);}}
    private void pickCsv(){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_CSV);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=IMPORT_CSV||result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();new Thread(()->{try{HistoricalCaptureImporter.Result r=HistoricalCaptureImporter.importCsv(this,uri,HistoricalCaptureImporter.displayName(this,uri));runOnUiThread(()->{Toast.makeText(this,"Imported "+r.packets+" packets; rejected "+r.rejected,Toast.LENGTH_LONG).show();showSessions();});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Import failed: "+e.getMessage(),Toast.LENGTH_LONG).show());}},"JupiterCsvImport").start();}
    private SharedPreferences prefs(){return getSharedPreferences("jupiter",MODE_PRIVATE);}
    private void updateHeartbeatButton(){SharedPreferences p=prefs();heartbeatButton.setText(p.getBoolean(BleManager.PREF_STATUS_HEARTBEAT,false)?"Status heartbeat: ON ("+p.getInt(BleManager.PREF_OVERSPEED_KMH,StatusPacket.DEFAULT_OVERSPEED_KMH)+" km/h limit)":"Status heartbeat: OFF");}
    private void editHeartbeat(){boolean on=prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT,false);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(48,16,48,0);
        box.addView(text("Sends the same 5B 4A phone-status packet TVS Connect sends to the cluster, about once a second while connected. The earlier v0.5 trial received native telemetry only after this packet was sent.\n\nIt carries the current time and date and the overspeed alert limit. Phone battery, signal, missed calls, weather, voice assist and find-my-vehicle are sent as empty, the values TVS Connect uses when it has no such data.\n\nIf you set an overspeed alert in TVS Connect, enter the same limit here. Otherwise keep 120, the TVS Connect default.\n\nApplies from the next scooter connection. Turning it off stops sending within a few seconds.",14));
        EditText limit=new EditText(this);limit.setInputType(InputType.TYPE_CLASS_NUMBER);limit.setHint("Overspeed alert limit (km/h)");limit.setText(String.valueOf(prefs().getInt(BleManager.PREF_OVERSPEED_KMH,StatusPacket.DEFAULT_OVERSPEED_KMH)));box.addView(limit);
        new AlertDialog.Builder(this).setTitle("Phone-status heartbeat").setView(box)
            .setPositiveButton(on?"Save":"Turn on",(d,w)->{int kmh;try{kmh=Integer.parseInt(limit.getText().toString().trim());}catch(NumberFormatException e){kmh=-1;}if(kmh!=StatusPacket.clampOverspeed(kmh)){Toast.makeText(this,"Enter a limit between "+StatusPacket.MIN_OVERSPEED_KMH+" and "+StatusPacket.MAX_OVERSPEED_KMH+" km/h",Toast.LENGTH_LONG).show();return;}prefs().edit().putBoolean(BleManager.PREF_STATUS_HEARTBEAT,true).putInt(BleManager.PREF_OVERSPEED_KMH,kmh).apply();updateHeartbeatButton();})
            .setNegativeButton(on?"Turn off":"Cancel",(d,w)->{prefs().edit().putBoolean(BleManager.PREF_STATUS_HEARTBEAT,false).apply();updateHeartbeatButton();}).show();}
    private TextView text(String value,float size){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);return v;}
    private Button button(String value,Runnable action){Button b=new Button(this);b.setText(value);b.setOnClickListener(v->action.run());return b;}
}
