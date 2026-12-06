package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class StatusPacketTest {
    @Test public void matchesTheV05PacketThatPrecededTelemetry(){assertEquals("5B4A007828000102030100001B0B1A00000000FF",RawBlePacket.hex(StatusPacket.build(at(2026,10,27,13,2,3),120)));}
    @Test public void usesTwelveHourClockLikeTvsConnect(){byte[] midnight=StatusPacket.build(at(2026,0,1,0,5,0),120),noon=StatusPacket.build(at(2026,0,1,12,0,0),120);assertEquals(12,midnight[6]);assertEquals(0,midnight[9]);assertEquals(12,noon[6]);assertEquals(1,noon[9]);}
    @Test public void carriesOverspeedLimitWithinRange(){assertEquals(80,StatusPacket.build(at(2026,0,1,9,0,0),80)[3]);assertEquals(120,StatusPacket.build(at(2026,0,1,9,0,0),250)[3]);assertEquals(20,StatusPacket.build(at(2026,0,1,9,0,0),0)[3]);}
    @Test public void isTwentyBytesWithEndMarker(){byte[] p=StatusPacket.build(at(2026,11,31,23,59,59),120);assertEquals(StatusPacket.LENGTH,p.length);assertEquals((byte)0xFF,p[19]);assertEquals("5B 4A",new RawBlePacket("s",1,2,3,"TX","w",null,null,null,p,null,null).frameKey());}
    @Test public void carriesPhoneStatusLikeTvsConnect(){byte[] p=StatusPacket.build(at(2026,11,6,12,19,39),120,new StatusPacket.Phone(1,StatusPacket.batteryLevel(45),StatusPacket.networkType(20),2));assertEquals("5B4A137828000C13270102050 60C1A00000000FF".replace(" ",""),RawBlePacket.hex(p));}
    @Test public void batteryAndNetworkUseTvsSteps(){int[][] b={{0,0},{9,0},{10,1},{19,1},{20,2},{39,2},{40,3},{59,3},{60,4},{79,4},{80,5},{100,5}};for(int[] x:b)assertEquals("battery "+x[0],x[1],StatusPacket.batteryLevel(x[0]));assertEquals(4,StatusPacket.networkType(13));assertEquals(5,StatusPacket.networkType(20));assertEquals(3,StatusPacket.networkType(3));assertEquals(0,StatusPacket.networkType(0));}
    @Test public void phoneStatusIsClamped(){byte[] p=StatusPacket.build(at(2026,0,1,9,0,0),120,new StatusPacket.Phone(9,9,4,250));assertEquals(0x45,p[2]);assertEquals(99,p[10]);}
    private static Calendar at(int y,int m,int d,int h,int min,int s){return new GregorianCalendar(y,m,d,h,min,s);}
}
