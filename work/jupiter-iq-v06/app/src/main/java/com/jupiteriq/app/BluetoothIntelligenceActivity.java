package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class BluetoothIntelligenceActivity extends Activity {
    private static final int IMPORT_CSV=71;
    private LinearLayout content;
    @Override public void onCreate(Bundle state){super.onCreate(state);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,28,28,28);root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom);return i;});TextView title=text("BLUETOOTH INTELLIGENCE",24);root.addView(title);root.addView(text("Passive recorder and offline research tools. No proprietary commands are transmitted.",14));LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(LinearLayout.HORIZONTAL);Button sessions=button("Sessions",this::showSessions),frames=button("Frame families",this::showFrames);buttons.addView(sessions,new LinearLayout.LayoutParams(0,-2,1));buttons.addView(frames,new LinearLayout.LayoutParams(0,-2,1));root.addView(buttons);root.addView(button("Import v0.5 CSV",this::pickCsv));ScrollView scroll=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);showSessions();}
    private void showSessions(){RideDatabase db=new RideDatabase(this);List<String> rows=db.bleSessionSummaries();db.close();show("CONNECTION SESSIONS",rows,"No BLE sessions recorded yet. Enable monitoring near the scooter.");}
    private void showFrames(){RideDatabase db=new RideDatabase(this);List<String> rows=db.bleFrameSummaries();db.close();show("FRAME FAMILIES",rows,"No raw frames recorded or imported yet.");}
    private void show(String heading,List<String> rows,String empty){content.removeAllViews();content.addView(text(heading,18));if(rows.isEmpty())content.addView(text(empty,15));for(String row:rows){TextView v=text(row,15);v.setPadding(0,14,0,14);content.addView(v);}}
    private void pickCsv(){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_CSV);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=IMPORT_CSV||result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();new Thread(()->{try{HistoricalCaptureImporter.Result r=HistoricalCaptureImporter.importCsv(this,uri,String.valueOf(uri.getLastPathSegment()));runOnUiThread(()->{Toast.makeText(this,"Imported "+r.packets+" packets; rejected "+r.rejected,Toast.LENGTH_LONG).show();showSessions();});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Import failed: "+e.getMessage(),Toast.LENGTH_LONG).show());}},"JupiterCsvImport").start();}
    private TextView text(String value,float size){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);return v;}
    private Button button(String value,Runnable action){Button b=new Button(this);b.setText(value);b.setOnClickListener(v->action.run());return b;}
}
