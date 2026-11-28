package com.jupiteriq.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/** Imports the five-column v0.5 CSV without executing any recorded operation. */
public final class HistoricalCaptureImporter {
    public static final class Row {
        public final long timestampMs; public final String event, uuid, hex, detail;
        Row(long timestampMs,String event,String uuid,String hex,String detail){this.timestampMs=timestampMs;this.event=event;this.uuid=uuid;this.hex=hex;this.detail=detail;}
    }
    public static final class Result {
        public final String sessionId; public final int rows, packets, rejected;
        Result(String id,int rows,int packets,int rejected){sessionId=id;this.rows=rows;this.packets=packets;this.rejected=rejected;}
    }
    private HistoricalCaptureImporter() {}

    /** The picked file's name, e.g. "jupiter-1795768355059.csv"; falls back to the URI's last segment. */
    public static String displayName(Context context, Uri uri) {
        try (Cursor c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getString(0);
        } catch (RuntimeException ignored) {}
        return String.valueOf(uri.getLastPathSegment());
    }

    public static Result importCsv(Context context, Uri uri, String sourceName) throws IOException {
        ArrayList<Row> rows = new ArrayList<>(); int rejected=0;
        try (InputStream raw=context.getContentResolver().openInputStream(uri)) {
            if(raw==null) throw new IOException("Cannot open capture");
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8))) {
                String line; boolean first=true;
                while((line=reader.readLine())!=null){if(first){first=false;if(line.toLowerCase(Locale.ROOT).contains("timestamp")&&line.toLowerCase(Locale.ROOT).contains("event"))continue;}try{rows.add(parseLine(line));}catch(IllegalArgumentException e){rejected++;}}
            }
        }
        if(rows.isEmpty()) throw new IOException("No valid v0.5 rows found");
        String id="import-"+UUID.randomUUID(); long start=rows.get(0).timestampMs,end=start; for(Row row:rows){start=Math.min(start,row.timestampMs);end=Math.max(end,row.timestampMs);}
        RideDatabase db=new RideDatabase(context); int packets=0; long sequence=0;
        try {
            db.importBleSession(id,start,end,sourceName);
            for(Row row:rows){
                if(isPayloadEvent(row.event)&&!row.hex.isEmpty()){
                    try { byte[] payload=decodeHex(row.hex); String direction=row.event.startsWith("TX")||row.event.startsWith("CCCD")?"TX":"RX";
                        db.addRawBlePacket(new RawBlePacket(id,++sequence,row.timestampMs,sequence,direction,"historical_"+row.event.toLowerCase(Locale.ROOT),
                                null,row.uuid.isEmpty()?null:row.uuid,null,payload,null,"import-row-"+sequence)); packets++;
                    } catch(IllegalArgumentException e){rejected++;db.addBleEvent(id,row.timestampMs,0,"IMPORT_REJECTED",row.event+" "+e.getMessage(),null);}
                } else if(row.event.equals("SERVICE")) db.addGattItem(id,"service",row.uuid,null,null,null,null);
                else if(row.event.equals("CHAR")) db.addGattItem(id,"characteristic",null,row.uuid,null,parseTrailingInt(row.detail,"properties="),null);
                else if(row.event.equals("DESC")) db.addGattItem(id,"descriptor",null,between(row.detail,"parent="," "),row.uuid,null,parseTrailingInt(row.detail,"permissions="));
                else db.addBleEvent(id,row.timestampMs,0,"HISTORICAL_"+row.event,row.detail,null);
            }
            db.addBleEvent(id,end,0,"IMPORT_COMPLETE","rows="+rows.size()+" packets="+packets+" rejected="+rejected,null);
        } finally { db.close(); }
        return new Result(id,rows.size(),packets,rejected);
    }

    static Row parseLine(String line) {
        List<String> values=parseCsv(line); if(values.size()!=5)throw new IllegalArgumentException("Expected 5 CSV columns");
        long time; try{time=Instant.parse(values.get(0)).toEpochMilli();}catch(Exception e){try{time=Long.parseLong(values.get(0));}catch(Exception ignored){throw new IllegalArgumentException("Invalid timestamp");}}
        return new Row(time,values.get(1).trim().toUpperCase(Locale.ROOT),values.get(2).trim(),values.get(3).replace(" ","").trim(),values.get(4));
    }
    static List<String> parseCsv(String line){ArrayList<String> out=new ArrayList<>();StringBuilder value=new StringBuilder();boolean quoted=false;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"'){if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){value.append('"');i++;}else quoted=!quoted;}else if(c==','&&!quoted){out.add(value.toString());value.setLength(0);}else value.append(c);}if(quoted)throw new IllegalArgumentException("Unclosed quote");out.add(value.toString());return out;}
    static byte[] decodeHex(String hex){if((hex.length()&1)!=0)throw new IllegalArgumentException("Odd hex length");byte[] out=new byte[hex.length()/2];for(int i=0;i<out.length;i++){int high=Character.digit(hex.charAt(i*2),16),low=Character.digit(hex.charAt(i*2+1),16);if(high<0||low<0)throw new IllegalArgumentException("Invalid hex");out[i]=(byte)((high<<4)|low);}return out;}
    private static boolean isPayloadEvent(String e){return e.equals("RX")||e.startsWith("TX")||e.equals("CCCD_START");}
    private static Integer parseTrailingInt(String value,String key){int i=value.indexOf(key);if(i<0)return null;i+=key.length();int j=i;while(j<value.length()&&Character.isDigit(value.charAt(j)))j++;try{return Integer.parseInt(value.substring(i,j));}catch(Exception e){return null;}}
    private static String between(String value,String start,String end){int i=value.indexOf(start);if(i<0)return null;i+=start.length();int j=value.indexOf(end,i);return j<0?value.substring(i):value.substring(i,j);}
}
