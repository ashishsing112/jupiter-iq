package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class BleReconnectPolicyTest {
    @Test public void autoConnectBacksOffToThirtySeconds() {
        assertEquals(1_000L, BleReconnectPolicy.autoConnectDelayMs(0));
        assertEquals(2_000L, BleReconnectPolicy.autoConnectDelayMs(1));
        assertEquals(16_000L, BleReconnectPolicy.autoConnectDelayMs(4));
        assertEquals(30_000L, BleReconnectPolicy.autoConnectDelayMs(5));
        assertEquals(30_000L, BleReconnectPolicy.autoConnectDelayMs(50));
        assertEquals(1_000L, BleReconnectPolicy.autoConnectDelayMs(-1));
    }
}
