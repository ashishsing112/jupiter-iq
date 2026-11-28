package com.jupiteriq.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowInsets;
import android.widget.*;
import java.util.*;

public class OdometerActivity extends Activity {
    private static final String PREFS="odometer_check", ACTIVE_ID="active_id", START_KM="start_km";
    private EditText reading; private TextView status; private ListView history; private Button action;
    private RideDatabase db; private SharedPreferences prefs;

    @Override public void onCreate(Bundle state){super.onCreate(state);db=new RideDatabase(this);prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,28,28,28);root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom);return i;});
        TextView title=new TextView(this);title.setText("TRIP A DISTANCE CHECK");title.setTextSize(25);root.addView(title);
        TextView help=new TextView(this);help.setText("Before riding, enter the scooter's Trip A reading. After riding, enter it again. Jupiter IQ will calculate the dashboard distance. Do not reset Trip A between readings.");help.setTextSize(15);help.setPadding(0,14,0,14);root.addView(help);
        status=new TextView(this);status.setTextSize(18);root.addView(status);
        reading=new EditText(this);reading.setHint("Trip A reading (km), for example 123.7");reading.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);root.addView(reading);
        action=new Button(this);action.setOnClickListener(v->saveReading());root.addView(action);
        TextView label=new TextView(this);label.setText("COMPLETED CHECKS");label.setPadding(0,22,0,8);root.addView(label);
        history=new ListView(this);root.addView(history,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);refresh();}

    private void saveReading(){String raw=reading.getText().toString().trim();if(raw.isEmpty()){reading.setError("Enter the Trip A reading");return;}double km;try{km=Double.parseDouble(raw);}catch(NumberFormatException e){reading.setError("Enter a valid number");return;}if(km<0||km>9999.9){reading.setError("Reading is outside the expected range");return;}
        long active=prefs.getLong(ACTIVE_ID,-1);if(active<0){long id=db.startOdometerCheck(km);prefs.edit().putLong(ACTIVE_ID,id).putFloat(START_KM,(float)km).apply();Toast.makeText(this,"Start reading saved",Toast.LENGTH_SHORT).show();}
        else {double start=prefs.getFloat(START_KM,0);if(km<start){reading.setError("End reading must be at least "+String.format(Locale.ROOT,"%.1f",start)+" km");return;}if(!db.finishOdometerCheck(active,km)){Toast.makeText(this,"Could not finish this check",Toast.LENGTH_LONG).show();return;}prefs.edit().clear().apply();Toast.makeText(this,String.format(Locale.ROOT,"Dashboard distance: %.1f km",km-start),Toast.LENGTH_LONG).show();}
        reading.setText("");refresh();}

    private void refresh(){long active=prefs.getLong(ACTIVE_ID,-1);if(active>=0&&!db.isOdometerCheckOpen(active)){prefs.edit().clear().apply();active=-1;}if(active<0){status.setText("No check in progress");action.setText("Save start reading");}else{float start=prefs.getFloat(START_KM,0);status.setText(String.format(Locale.ROOT,"Started at Trip A %.1f km\nEnter the reading after the ride.",start));action.setText("Save end reading and calculate");}
        List<String> rows=db.odometerSummaries();if(rows.isEmpty())rows.add("No completed Trip A checks yet.");history.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,rows));}
    @Override protected void onDestroy(){db.close();super.onDestroy();}
}
