package com.jupiteriq.app;

import java.util.Locale;

public final class TelemetryDecoder {
    public static final class Frame{public final String type;public final Integer candidateSpeedKmh;Frame(String type,Integer speed){this.type=type;this.candidateSpeedKmh=speed;}}
    private TelemetryDecoder(){}
    public static Frame decode(byte[] data){
        if(data==null||data.length<2||(data[0]&255)!=0x5a)return new Frame("unknown",null);
        int kind=data[1]&255;String type=String.format(Locale.ROOT,"5A%02X",kind);
        // v0.5 ride observations support byte 2 of 5A10 as speed, but it remains
        // deliberately labelled as a candidate until it is validated against GPS.
        Integer speed=kind==0x10&&data.length>2?(data[2]&255):null;
        return new Frame(type,speed);
    }
    public static String hex(byte[] data){StringBuilder b=new StringBuilder();if(data!=null)for(byte x:data)b.append(String.format(Locale.ROOT,"%02X",x&255));return b.toString();}
}
