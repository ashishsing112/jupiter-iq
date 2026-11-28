package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class RawBlePacketTest {
    @Test public void payloadIsImmutableAndFrameKeyUsesFirstTwoBytes(){byte[] value={(byte)0x5A,0x10,1};RawBlePacket p=new RawBlePacket("s",1,2,3,"RX","changed",null,"c",null,value,null,null);value[0]=0;byte[] copy=p.payload();copy[1]=0;assertEquals("5A 10",p.frameKey());assertEquals("5A1001",p.hex());}
    @Test public void emptyAndOneByteFramesArePreserved(){assertEquals("empty",packet(new byte[0]).frameKey());assertEquals("5A",packet(new byte[]{0x5A}).frameKey());}
    private RawBlePacket packet(byte[] v){return new RawBlePacket("s",1,2,3,"RX","changed",null,null,null,v,null,null);}
}
