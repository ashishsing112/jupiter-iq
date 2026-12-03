package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class DashboardTextTest {
    @Test public void connectedStatesReadAsConnected() {
        for (String s : new String[]{"BLE: observing telemetry", "BLE: status heartbeat active", "BLE: connected", "BLE: listening (no CCCD found)",
                "BLE: local listener active; CCCD status=4", "BLE: subscribing to passive telemetry"})
            assertEquals(s, "Scooter connected", DashboardText.scooter(s));
    }

    @Test public void searchingStatesReadAsLooking() {
        for (String s : new String[]{"BLE: scanning for scooter", "BLE: waiting for scooter", "BLE: reconnecting in 8s", "BLE: connecting", "BLE: starting"})
            assertEquals(s, "Looking for the scooter", DashboardText.scooter(s));
        assertEquals("Bluetooth is off", DashboardText.scooter("BLE: Bluetooth is off; retrying"));
        assertEquals("Scooter: telemetry characteristic missing", DashboardText.scooter("BLE: telemetry characteristic missing"));
    }

    @Test public void gpsStatesInPlainWords() {
        assertEquals("GPS good", DashboardText.gps("GPS: healthy"));
        assertEquals("GPS sleeping until the scooter is on", DashboardText.gps("GPS: off • waiting for scooter"));
        assertEquals("GPS weak", DashboardText.gps("GPS: stale • network fallback"));
        assertEquals("GPS lost, recovering", DashboardText.gps("GPS: unavailable • recovering"));
        assertEquals("GPS off", DashboardText.gps("GPS: monitoring off"));
    }

    @Test public void monitoringOffSaysRidesAreNotRecorded() {
        assertEquals("Rides are not being recorded", DashboardText.connection("BLE: idle", "GPS: monitoring off", false));
        assertEquals("Scooter connected  •  GPS good", DashboardText.connection("BLE: observing telemetry", "GPS: healthy", true));
    }

    @Test public void backupReminderAfterTwoWeeksOrNever() {
        long now = 1796271571754L;
        assertTrue(DashboardText.backupDue(0, now));
        assertFalse(DashboardText.backupDue(now - 13 * 86_400_000L, now));
        assertTrue(DashboardText.backupDue(now - 15 * 86_400_000L, now));
    }
}
