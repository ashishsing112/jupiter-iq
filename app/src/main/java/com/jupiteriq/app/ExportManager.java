package com.jupiteriq.app;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Build;
import java.io.*;

public final class ExportManager {
    private ExportManager(){}
    public static void writeJson(Context context,Uri uri)throws IOException{
        RideDatabase helper=new RideDatabase(context);SQLiteDatabase db=helper.getReadableDatabase();
        try(OutputStream out=context.getContentResolver().openOutputStream(uri);Writer w=new BufferedWriter(new OutputStreamWriter(require(out)))){
            w.write("{\"format\":\"jupiter-iq-export\",\"version\":\""+Ui.version(context)+"\",\"database_schema\":"+RideDatabase.SCHEMA_VERSION+",\"device\":{\"manufacturer\":");writeString(w,Build.MANUFACTURER);w.write(",\"model\":");writeString(w,Build.MODEL);w.write(",\"android_sdk\":"+Build.VERSION.SDK_INT+"},\"verification\":{\"gps\":\"live source with watchdog\",\"trip_a\":\"manual dashboard reference\",\"native_odometer\":\"5A 10 bytes 4-5 divided by 10, verified against four dashboard readings; lifetime vs Trip A unresolved\",\"ride_stop\":\"multi-signal state machine with interrupted-state reporting\",\"raw_capture\":\"application-visible callbacks before decoding\",\"android_ble_visibility\":\"does not include controller traffic hidden from the app\",\"offline_import_transmits\":false,\"status_heartbeat_5B4A\":"+context.getSharedPreferences("jupiter",Context.MODE_PRIVATE).getBoolean(BleManager.PREF_STATUS_HEARTBEAT,false)+",\"cluster_navigation_5A4E_5B4F_5B63\":"+context.getSharedPreferences("jupiter",Context.MODE_PRIVATE).getBoolean(BleManager.PREF_CLUSTER_NAVIGATION,false)+",\"phone_status_in_5B4A\":"+context.getSharedPreferences("jupiter",Context.MODE_PRIVATE).getBoolean(BleManager.PREF_PHONE_STATUS,false)+",\"other_proprietary_scooter_writes\":false},");
            summary(w,db);w.write(',');
            table(w,db,"rides",new String[]{"id","start_ms","end_ms","distance_m","duration_ms","max_speed_mps","avg_speed_mps","status","session_closed_ms","estimated_end_ms","last_valid_gps_ms","moving_duration_ms","stationary_duration_ms","gps_unavailable_duration_ms","termination_reason","termination_confidence","gps_coverage_percentage","data_quality_status","rejected_points","rejected_distance_m","native_start_odometer_km","native_end_odometer_km","native_distance_km","native_distance_status","walk"});w.write(',');
            table(w,db,"location_points",new String[]{"id","ride_id","timestamp_ms","latitude","longitude","accuracy_m","speed_mps","altitude_m"});w.write(',');
            table(w,db,"telemetry",new String[]{"id","ride_id","timestamp_ms","characteristic","hex","frame_type","candidate_speed_kmh","gps_speed_kmh"});w.write(',');
            table(w,db,"fuel_records",new String[]{"id","timestamp_ms","litres","cost","odometer_km","notes","full_tank","odometer_source"});w.write(',');
            table(w,db,"odometer_checks",new String[]{"id","start_ms","start_km","end_ms","end_km","distance_km","source"});w.write(',');
            table(w,db,"diagnostic_events",new String[]{"id","ride_id","timestamp_ms","event_type","detail"});w.write(',');
            table(w,db,"ble_connection_sessions",new String[]{"id","start_ms","start_elapsed_ns","end_ms","end_elapsed_ns","address","recording_mode","end_reason","packet_count","byte_count","import_source"});w.write(',');
            table(w,db,"ble_gatt_inventory",new String[]{"id","session_id","item_kind","service_uuid","characteristic_uuid","descriptor_uuid","properties","permissions"});w.write(',');
            table(w,db,"ble_connection_events",new String[]{"id","session_id","timestamp_ms","elapsed_ns","event_type","detail","callback_status"});w.write(',');
            table(w,db,"ble_raw_packets",new String[]{"id","session_id","sequence_no","timestamp_ms","elapsed_ns","direction","event_type","service_uuid","characteristic_uuid","descriptor_uuid","payload_hex","payload_length","callback_status","operation_id","frame_key","decoder_version","processing_status"});w.write(',');
            table(w,db,"ble_frame_statistics",new String[]{"id","session_id","direction","frame_key","payload_length","occurrences","first_ms","last_ms"});w.write(',');
            table(w,db,"ble_decoded_values",new String[]{"id","raw_packet_id","session_id","timestamp_ms","decoder_name","decoder_version","field_name","numeric_value","text_value","unit","confidence","evidence_status"});w.write(',');
            table(w,db,"dashboard_observations",new String[]{"id","timestamp_ms","ride_id","session_id","observation_type","numeric_value","text_value","unit","notes"});w.write('}');
        }finally{helper.close();}
    }
    private static void summary(Writer w,SQLiteDatabase db)throws IOException{w.write("\"diagnostic_summary\":{");String[] tables={"rides","location_points","telemetry","fuel_records","odometer_checks","diagnostic_events","ble_connection_sessions","ble_gatt_inventory","ble_connection_events","ble_raw_packets","ble_frame_statistics","ble_decoded_values","dashboard_observations"};for(int i=0;i<tables.length;i++){if(i>0)w.write(',');writeString(w,tables[i]+"_count");w.write(':');try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM "+tables[i],null)){c.moveToFirst();w.write(Long.toString(c.getLong(0)));}}w.write(",\"telemetry_by_frame\":{");boolean first=true;try(Cursor c=db.rawQuery("SELECT frame_type,COUNT(*) FROM telemetry GROUP BY frame_type ORDER BY frame_type",null)){while(c.moveToNext()){if(!first)w.write(',');first=false;writeString(w,c.isNull(0)?"null":c.getString(0));w.write(':');w.write(Long.toString(c.getLong(1)));}}w.write("}}");}
    private static OutputStream require(OutputStream out)throws IOException{if(out==null)throw new IOException("Cannot open destination");return out;}
    private static void table(Writer w,SQLiteDatabase db,String table,String[] columns)throws IOException{
        w.write('"');w.write(table);w.write("\":[");boolean firstRow=true;
        try(Cursor c=db.query(table,columns,null,null,null,null,"id ASC")){while(c.moveToNext()){if(!firstRow)w.write(',');firstRow=false;w.write('{');for(int i=0;i<columns.length;i++){if(i>0)w.write(',');writeString(w,columns[i]);w.write(':');if(c.isNull(i))w.write("null");else{int type=c.getType(i);if(type==Cursor.FIELD_TYPE_INTEGER||type==Cursor.FIELD_TYPE_FLOAT)w.write(c.getString(i));else writeString(w,c.getString(i));}}w.write('}');}}
        w.write(']');
    }
    private static void writeString(Writer w,String value)throws IOException{w.write('"');for(int i=0;i<value.length();i++){char c=value.charAt(i);switch(c){case '"':w.write("\\\"");break;case '\\':w.write("\\\\");break;case '\n':w.write("\\n");break;case '\r':w.write("\\r");break;case '\t':w.write("\\t");break;default:if(c<32)w.write(String.format("\\u%04x",(int)c));else w.write(c);}}w.write('"');}
}
