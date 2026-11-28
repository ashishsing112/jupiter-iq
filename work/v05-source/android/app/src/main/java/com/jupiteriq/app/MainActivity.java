package com.jupiteriq.app;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

public class MainActivity extends Activity {
 static final UUID SERVICE=UUID.fromString("5456534D-5647-5341-5342-454E544F5251"), RX=UUID.fromString("00005354-0000-1000-8000-00805f9b34fb"), CCC=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
 final Handler handler=new Handler(Looper.getMainLooper());
 final LinkedHashMap<String,BluetoothDevice> devices=new LinkedHashMap<>();
 BluetoothAdapter adapter; BluetoothLeScanner scanner; BluetoothGatt gatt;
 boolean scanning; TextView status,logView; LinearLayout deviceList; ScrollView logScroll;
 Spinner modePicker; int mode,attempt,planIndex; boolean auto,ended; BluetoothDevice target; Runnable trial; long firstRx,lastRx; int[] plan={3}; String phase="idle"; Runnable watchdog;
 File session; Runnable heartbeat; boolean sending; int txCount; long lastUi; int packets,known; final ArrayDeque<String> lines=new ArrayDeque<>();
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);
 root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(24+x.left,24+x.top,24+x.right,24+x.bottom);return i;});
 TextView title=new TextView(this);title.setText("JUPITER IQ  /  0.5");title.setTextSize(26);root.addView(title);
 status=new TextView(this);root.addView(status);status.setText("Disconnected");
 modePicker=new Spinner(this); ArrayAdapter<String> modes=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Status packet trial (stationary only)","Passive comparison only"});modePicker.setAdapter(modes);root.addView(modePicker);
 button(root,"Scan for scooter",()->scan());button(root,"Stop validation / Disconnect",()->disconnect());button(root,"Mark cluster reading",()->mark());button(root,"Offline packet self-test",()->selfTest());button(root,"Export session",()->export());
 ScrollView ds=new ScrollView(this);deviceList=new LinearLayout(this);deviceList.setOrientation(1);ds.addView(deviceList);root.addView(ds,new LinearLayout.LayoutParams(-1,0,1));
 logScroll=new ScrollView(this);logView=new TextView(this);logView.setTypeface(android.graphics.Typeface.MONOSPACE);logView.setTextSize(12);logScroll.addView(logView);root.addView(logScroll,new LinearLayout.LayoutParams(-1,0,2));setContentView(root);
 BluetoothManager manager=getSystemService(BluetoothManager.class);adapter=manager==null?null:manager.getAdapter();session=new File(getFilesDir(),"jupiter-"+System.currentTimeMillis()+".csv");
 try(FileOutputStream f=new FileOutputStream(session)){f.write("timestamp,event,uuid,hex,detail\n".getBytes(StandardCharsets.UTF_8));}catch(IOException e){status.setText(e.toString());}
 record("SYSTEM","","","Ready; select your own scooter only");}
 void button(LinearLayout parent,String text,Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());parent.addView(b);}
 boolean permitted(){return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
 void scan(){if(!permitted()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},1);return;} if(adapter==null||!adapter.isEnabled()){status.setText("Enable Bluetooth first");return;} if(gatt!=null||auto){status.setText("Disconnect first");return;} stopScan();devices.clear();deviceList.removeAllViews();scanner=adapter.getBluetoothLeScanner();if(scanner==null)return;scanning=true;scanner.startScan(scanCallback);status.setText("Scanning for 15 seconds");handler.postDelayed(stopTask,15000);}
 final Runnable stopTask=()->stopScan();
 void stopScan(){handler.removeCallbacks(stopTask);if(scanning){scanning=false;if(scanner!=null&&permitted())scanner.stopScan(scanCallback);if(gatt==null)status.setText("Scan finished; select scooter");}}
 final ScanCallback scanCallback=new ScanCallback(){@Override public void onScanResult(int type,ScanResult r){handler.post(()->{if(!scanning||!permitted())return;BluetoothDevice d=r.getDevice();String address=d.getAddress();if(!address.equalsIgnoreCase("9A:3E:C9:64:E0:58")||devices.containsKey(address))return;devices.put(address,d);String name=r.getScanRecord()==null?null:r.getScanRecord().getDeviceName();if(name==null)name=d.getName();boolean match=r.getScanRecord()!=null&&r.getScanRecord().getServiceUuids()!=null&&r.getScanRecord().getServiceUuids().contains(new ParcelUuid(SERVICE));button(deviceList,(match?"JUPITER SERVICE | ":"")+(name==null?"Unnamed":name)+" | "+address+" | "+r.getRssi(),()->new AlertDialog.Builder(MainActivity.this).setMessage("Connect to your own scooter at "+address+"? Active mode sends phone status including default overspeed threshold 120. Keep ignition on, engine off, scooter stationary. Restore your usual app/settings after testing.").setPositiveButton("Connect",(a,b)->connect(d)).setNegativeButton("Cancel",null).show());});} @Override public void onScanFailed(int code){handler.post(()->{stopScan();record("ERROR","","","Scan failed "+code);});}};
 void clearTimeout(){if(watchdog!=null){handler.removeCallbacks(watchdog);watchdog=null;}}
 void stage(BluetoothGatt g,String next,long ms){clearTimeout();phase=next;status.setText(next);watchdog=()->{if(g==gatt&&phase.equals(next)){if(next.equals("MTU before listener")){record("ERROR","","","MTU callback timeout; trying local listener");subscribe(g);}else fail("Timeout: "+next);}};handler.postDelayed(watchdog,ms);}
 void fail(String why){record("ERROR","","",why);finishTrial(why);}
 void connect(BluetoothDevice d){if(!permitted())return;disconnect();target=d;auto=modePicker.getSelectedItemPosition()==0;planIndex=0;mode=auto?3:0;beginTrial();}
 void beginTrial(){if(target==null||!permitted())return;stopScan();modePicker.setEnabled(false);packets=known=txCount=0;firstRx=lastRx=0;ended=false;attempt++;record("ATTEMPT","","","attempt="+attempt+" mode="+"ABCD".charAt(mode)+" bond="+target.getBondState());gatt=target.connectGatt(this,false,callback,BluetoothDevice.TRANSPORT_LE);if(gatt==null){finishTrial("Connection could not start");return;}stage(gatt,"Connecting",20000);}
 void closeLink(){sending=false;if(heartbeat!=null){handler.removeCallbacks(heartbeat);heartbeat=null;}clearTimeout();if(trial!=null){handler.removeCallbacks(trial);trial=null;}phase="idle";BluetoothGatt old=gatt;gatt=null;if(old!=null){if(permitted())old.disconnect();old.close();}}
 void finishTrial(String reason){if(ended)return;ended=true;long span=firstRx==0?0:lastRx-firstRx;record("END","","","attempt="+attempt+" mode="+"ABCD".charAt(mode)+" packets="+packets+" candidates="+known+" tx="+txCount+" span_ms="+span+" reason="+reason);closeLink();if(auto&&++planIndex<plan.length){mode=plan[planIndex];status.setText("Next strategy in 3 seconds");trial=()->beginTrial();handler.postDelayed(trial,3000);}else{auto=false;modePicker.setEnabled(true);status.setText("Validation complete; export session");}}
 void disconnect(){auto=false;if(!ended&&gatt!=null)finishTrial("manual stop");closeLink();stopScan();modePicker.setEnabled(true);status.setText("Disconnected");}
 void mark(){EditText input=new EditText(this);input.setHint("Odo, fuel bars, speed, ignition, etc.");new AlertDialog.Builder(this).setTitle("Record stationary cluster reading").setView(input).setPositiveButton("Save",(d,w)->record("REFERENCE","","",input.getText().toString())).setNegativeButton("Cancel",null).show();}
 String frameLabel(byte[] data){if(data.length<2||(data[0]&255)!=0x5a)return "unknown";switch(data[1]&255){case 0x10:case 0x11:case 0x19:case 0x18:case 0x37:case 0x54:return String.format(Locale.ROOT,"candidate 5A %02X",data[1]&255);default:return "unknown";}}
 void selfTest(){byte[] sample=new byte[]{0x5a,0x10,0x64,1,(byte)0x86,(byte)0x9f,0x46,0x64,0x23,0x64,(byte)0x96,1,2,0x64,0,0,0x2e,(byte)0xe0};Calendar fixed=new GregorianCalendar(2026,10,27,13,2,3);boolean statusOk=hex(statusPacket(fixed)).equals("5B4A007828000102030100001B0B1A00000000FF");boolean ok=statusOk&&hex(sample).equals("5A106401869F466423649601026400002EE0")&&frameLabel(sample).equals("candidate 5A 10")&&frameLabel(new byte[]{0x5a}).equals("unknown");record("SELF_TEST","",hex(sample),ok?"PASS; status encoding and replay only, not live":"FAIL");Toast.makeText(this,ok?"Offline self-test passed":"Self-test failed",Toast.LENGTH_SHORT).show();}
 void waitBond(BluetoothGatt g){if(g!=gatt||!phase.equals("Waiting for bonding"))return;int bond=g.getDevice().getBondState();if(bond==BluetoothDevice.BOND_BONDING){handler.postDelayed(()->waitBond(g),500);return;}record("BOND","","","state="+bond);stage(g,"Discovering services",15000);if(!g.discoverServices())fail("Discovery did not start");}
 void subscribe(BluetoothGatt g){BluetoothGattService service=g.getService(SERVICE);BluetoothGattCharacteristic c=service==null?null:service.getCharacteristic(RX);if(c==null){fail("Jupiter service/RX not found");return;}boolean local=g.setCharacteristicNotification(c,true);record("LOCAL_NOTIFY",c.getUuid().toString(),"","result="+local);if(!local){fail("Local notification setup failed");return;}clearTimeout();phase="Listening";status.setText("Listening | mode "+"ABCD".charAt(mode));if(mode==0){boolean started=g.requestMtu(515);record("MTU_START","","","requested=515 started="+started);}if(mode>=2){BluetoothGattDescriptor d=c.getDescriptor(CCC);if(d!=null){int result=g.writeDescriptor(d,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);record("CCCD_START",d.getUuid().toString(),"0100","result="+result+"; listener retained regardless");}}if(auto){trial=()->finishTrial("70 second trial complete");handler.postDelayed(trial,70000);if(c.getDescriptor(CCC)==null){scheduleStatus(g);} }}

 static final UUID TX=UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
 // Reconstructed from BlePacketsProvider.sendJupiterMobileData, null settings.
 // Network, battery, missed calls and voice status use zero placeholders.
 static byte[] statusPacket(Calendar c){
  int hour=c.get(Calendar.HOUR); if(hour==0)hour=12;
  return new byte[]{0x5b,0x4a,0,120,40,0,(byte)hour,(byte)c.get(Calendar.MINUTE),(byte)c.get(Calendar.SECOND),(byte)c.get(Calendar.AM_PM),0,0,(byte)c.get(Calendar.DAY_OF_MONTH),(byte)(c.get(Calendar.MONTH)+1),(byte)(c.get(Calendar.YEAR)%100),0,0,0,0,(byte)0xff};
 }
 void scheduleStatus(BluetoothGatt g){
  if(!auto||g!=gatt||heartbeat!=null)return;
  record("BASELINE","","","10 seconds passive before status writes");
  heartbeat=()->{if(g!=gatt||!auto)return;record("ACTIVE_START","","","baseline RX="+packets);sending=true;sendStatus(g);};
  handler.postDelayed(heartbeat,10000);
 }
 void sendStatus(BluetoothGatt g){
  if(g!=gatt||!sending||!auto)return;
  BluetoothGattService svc=g.getService(SERVICE);BluetoothGattCharacteristic tx=svc==null?null:svc.getCharacteristic(TX);
  if(tx==null||(tx.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)==0){finishTrial("Expected TX unavailable");return;}
  byte[] value=statusPacket(Calendar.getInstance());
  int result=g.writeCharacteristic(tx,value,BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
  record("TX_STATUS",TX.toString(),hex(value),"enqueue="+result+" RX="+packets);
  if(result!=BluetoothStatusCodes.SUCCESS){finishTrial("TX enqueue rejected "+result);return;}
  txCount++;
  // Wait for the Android write callback before sending the next packet.
  heartbeat=()->finishTrial("TX callback timeout");handler.postDelayed(heartbeat,5000);
 }
 String hex(byte[] value){StringBuilder b=new StringBuilder();for(byte x:value)b.append(String.format(Locale.ROOT,"%02X",x&255));return b.toString();}
 final BluetoothGattCallback callback=new BluetoothGattCallback(){
 @Override public void onConnectionStateChange(BluetoothGatt g,int s,int state){handler.post(()->{if(g!=gatt)return;record("GATT","","","status="+s+" state="+state);if(s==0&&state==BluetoothProfile.STATE_CONNECTED&&phase.equals("Connecting")){stage(g,"Waiting for bonding",30000);waitBond(g);}else if(s!=0||state==BluetoothProfile.STATE_DISCONNECTED)finishTrial("GATT status="+s+" state="+state);});}
 @Override public void onServicesDiscovered(BluetoothGatt g,int s){handler.post(()->{if(g!=gatt||!phase.equals("Discovering services"))return;if(s!=0){fail("Discovery status "+s);return;}for(BluetoothGattService service:g.getServices()){record("SERVICE",service.getUuid().toString(),"","");for(BluetoothGattCharacteristic c:service.getCharacteristics()){record("CHAR",c.getUuid().toString(),"","properties="+c.getProperties());for(BluetoothGattDescriptor d:c.getDescriptors())record("DESC",d.getUuid().toString(),"","parent="+c.getUuid()+" permissions="+d.getPermissions());}}if(mode==3){stage(g,"MTU before listener",10000);boolean started=g.requestMtu(515);record("MTU_START","","","requested=515 started="+started);if(!started)subscribe(g);}else subscribe(g);});}
 @Override public void onMtuChanged(BluetoothGatt g,int mtu,int s){handler.post(()->{if(g!=gatt)return;record("MTU","","","actual="+mtu+" status="+s);if(phase.equals("MTU before listener"))subscribe(g);});}
 @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int s){handler.post(()->{if(g==gatt){record("CCCD_RESULT",d.getUuid().toString(),"","status="+s+"; continuing to listen");if(auto&&mode==3&&CCC.equals(d.getUuid()))scheduleStatus(g);}});}
 @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int result){handler.post(()->{if(g!=gatt||!sending||!TX.equals(c.getUuid()))return;record("TX_RESULT",TX.toString(),"","status="+result);if(heartbeat!=null)handler.removeCallbacks(heartbeat);if(result!=0){finishTrial("TX callback error "+result);return;}heartbeat=()->sendStatus(g);handler.postDelayed(heartbeat,1000);});}
 @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v){receive(g,c,v);}
 @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){if(Build.VERSION.SDK_INT<33)receive(g,c,c.getValue());}
 };
 void receive(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v){if(v==null)return;byte[] data=v.clone();handler.post(()->{if(g!=gatt||!RX.equals(c.getUuid()))return;packets++;long now=SystemClock.elapsedRealtime();if(firstRx==0)firstRx=now;lastRx=now;String label=frameLabel(data);if(!label.equals("unknown"))known++;StringBuilder hex=new StringBuilder();for(byte x:data)hex.append(String.format(Locale.ROOT,"%02X",x&255));record("RX",c.getUuid().toString(),hex.toString(),label);status.setText(phase+" | packets: "+packets+" | candidate frames: "+known);});}
 String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
 void record(String event,String uuid,String hex,String detail){String time=Instant.now().toString();String row=csv(time)+","+csv(event)+","+csv(uuid)+","+csv(hex)+","+csv(detail)+"\n";try(FileOutputStream f=new FileOutputStream(session,true)){f.write(row.getBytes(StandardCharsets.UTF_8));}catch(IOException e){status.setText("Log write failed: "+e.getMessage());}lines.addLast(time+" "+event+" "+uuid+" "+hex+" "+detail);while(lines.size()>200)lines.removeFirst();if(!event.equals("RX")||SystemClock.elapsedRealtime()-lastUi>=500){lastUi=SystemClock.elapsedRealtime();logView.setText(String.join("\n",lines));logScroll.post(()->logScroll.fullScroll(View.FOCUS_DOWN));}}
 void export(){if(auto||gatt!=null){Toast.makeText(this,"Stop validation before exporting",Toast.LENGTH_SHORT).show();return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,session.getName());startActivityForResult(i,2);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==2&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(InputStream in=new FileInputStream(session);OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException("No output stream");in.transferTo(out);Toast.makeText(this,"Session exported",Toast.LENGTH_SHORT).show();}catch(IOException e){Toast.makeText(this,e.toString(),Toast.LENGTH_LONG).show();}}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] results){super.onRequestPermissionsResult(r,p,results);if(r==1&&permitted())scan();}
 @Override protected void onDestroy(){disconnect();super.onDestroy();}
}
