package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class DecoderRegistryTest {
    @Test public void candidateOdometerIsExplicitlyProvisional(){DecoderRegistry.Result r=new DecoderRegistry().decode(new byte[]{0x5A,0x10,0,0,0x2E,(byte)0xDA});assertEquals("5A 10",r.frameType);assertEquals("provisional",r.confidence);assertEquals(1199.4,r.numeric.get("candidate_odometer_km"),0.001);}
    @Test public void unknownAndMalformedNeverThrow(){DecoderRegistry registry=new DecoderRegistry();assertEquals("unmatched",registry.decode(new byte[]{1,2,3}).status);assertEquals("malformed",registry.decode(new byte[0]).status);assertEquals("malformed",registry.decode(new byte[]{0x5A,0x10}).status);}
}
