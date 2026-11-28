package com.jupiteriq.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowInsets;
import android.widget.*;
import java.util.List;

public class HistoryActivity extends Activity {
    @Override public void onCreate(Bundle state){super.onCreate(state);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,28,28,28);root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom);return i;});TextView title=new TextView(this);title.setText("RIDE HISTORY");title.setTextSize(25);root.addView(title);ListView list=new ListView(this);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));RideDatabase db=new RideDatabase(this);List<String> rows=db.rideSummaries();db.close();if(rows.isEmpty())rows.add("No completed rides yet.\nEnable monitoring and begin riding; recording starts after two movement samples.");list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,rows));setContentView(root);}
}
