package com.jupiteriq.app;

import android.app.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowInsets;
import android.widget.*;
import java.util.List;

public class FuelActivity extends Activity {
    private EditText litres,cost,odometer,notes;private ListView list;private RideDatabase db;
    @Override public void onCreate(Bundle state){super.onCreate(state);db=new RideDatabase(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,28,28,28);root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(28+x.left,28+x.top,28+x.right,28+x.bottom);return i;});TextView title=new TextView(this);title.setText("FUEL RECORDS");title.setTextSize(25);root.addView(title);litres=number("Litres",false);cost=number("Total cost (₹)",false);odometer=number("Odometer km (optional)",true);notes=new EditText(this);notes.setHint("Notes (optional)");root.addView(litres);root.addView(cost);root.addView(odometer);root.addView(notes);Button save=new Button(this);save.setText("Save refill");save.setOnClickListener(v->save());root.addView(save);list=new ListView(this);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);refresh();}
    private EditText number(String hint,boolean optional){EditText e=new EditText(this);e.setHint(hint);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);return e;}
    private void save(){try{double l=Double.parseDouble(litres.getText().toString()),c=Double.parseDouble(cost.getText().toString());if(l<=0||c<0)throw new NumberFormatException();Double odo=odometer.getText().toString().trim().isEmpty()?null:Double.parseDouble(odometer.getText().toString());db.addFuel(l,c,odo,notes.getText().toString().trim());litres.setText("");cost.setText("");odometer.setText("");notes.setText("");refresh();Toast.makeText(this,"Fuel record saved",Toast.LENGTH_SHORT).show();}catch(NumberFormatException e){Toast.makeText(this,"Enter valid litres and cost",Toast.LENGTH_LONG).show();}}
    private void refresh(){List<String> rows=db.fuelSummaries();if(rows.isEmpty())rows.add("No fuel records yet.");list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,rows));}
    @Override protected void onDestroy(){db.close();super.onDestroy();}
}
