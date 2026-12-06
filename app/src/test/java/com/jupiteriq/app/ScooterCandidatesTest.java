package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public class ScooterCandidatesTest {
    private static final String CURRENT = "9A:3E:C9:64:E0:58";

    @Test public void scootersComeFirstThenBySignal() {
        ScooterCandidates c = new ScooterCandidates();
        c.add("11:11:11:11:11:11", "Galaxy Buds", -40, false, true);
        c.add("22:22:22:22:22:22", "TVS-JUPITER", -85, false, false);
        c.add("33:33:33:33:33:33", null, -70, true, false);
        c.add("44:44:44:44:44:44", "Mi Band", -55, false, false);
        List<ScooterCandidates.Device> sorted = c.sorted(CURRENT);
        assertEquals("33:33:33:33:33:33", sorted.get(0).address);
        assertEquals("22:22:22:22:22:22", sorted.get(1).address);
        assertEquals("11:11:11:11:11:11", sorted.get(2).address);
        assertEquals("44:44:44:44:44:44", sorted.get(3).address);
    }

    @Test public void unnamedNoiseIsLeftOutButTheCurrentScooterIsKept() {
        ScooterCandidates c = new ScooterCandidates();
        c.add("55:55:55:55:55:55", null, -50, false, false);
        c.add(CURRENT.toLowerCase(), null, -90, false, true);
        List<ScooterCandidates.Device> sorted = c.sorted(CURRENT);
        assertEquals(1, sorted.size());
        assertEquals(CURRENT, sorted.get(0).address);
        assertEquals(2, c.size());
    }

    @Test public void repeatedAdvertisementsMerge() {
        ScooterCandidates c = new ScooterCandidates();
        c.add("66:66:66:66:66:66", "Ntorq 125", -80, false, false);
        c.add("66:66:66:66:66:66", null, -60, true, true);
        ScooterCandidates.Device d = c.sorted(CURRENT).get(0);
        assertEquals(1, c.size());
        assertEquals("Ntorq 125", d.name);
        assertEquals(-60, d.rssi);
        assertTrue(d.advertisesScooterService && d.paired && d.likelyScooter());
    }

    @Test public void labelSaysWhatIsKnown() {
        ScooterCandidates c = new ScooterCandidates();
        ScooterCandidates.Device d = c.add(CURRENT, null, -58, true, true);
        assertEquals("Unnamed device  •  current scooter\n" + CURRENT + "  •  strong signal  •  paired  •  scooter service", ScooterCandidates.label(d, CURRENT));
        assertEquals("fair signal", ScooterCandidates.signal(-75));
        assertEquals("weak signal", ScooterCandidates.signal(-95));
    }
}
