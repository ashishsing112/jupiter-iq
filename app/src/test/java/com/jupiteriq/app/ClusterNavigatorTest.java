package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class ClusterNavigatorTest {
    private static final Calendar AT_1552 = new GregorianCalendar(2026, 11, 6, 15, 52, 25);

    @Test public void framesMatchTheCaptureRide() {
        // 6 Dec 2026: 292 m to a left turn, 4 min and 877 m left, instruction longer than 17 characters.
        assertEquals("5A4E01240004000 36D0002010000000000000 0FF".replace(" ", ""),
                RawBlePacket.hex(ClusterNavigator.numbersFrame(292, 4, 877, ClusterNavigator.LEFT, "Turn left onto MG Road")));
        // The arrival arrow 29 m out with 33 m left, and the clearing frame.
        assertEquals("5A4E001D000000002108020100000000000000FF", RawBlePacket.hex(ClusterNavigator.numbersFrame(29, 0, 33, 8, "You will arrive at your destination")));
        assertEquals("5A4E0000000000000000010100000000000000FF", RawBlePacket.hex(ClusterNavigator.numbersFrame(0, 0, 0, 0, "")));
        assertEquals("5B4F5475726E206C656674206F6E746F204D47FF", RawBlePacket.hex(ClusterNavigator.textFrame("Turn left onto MG Road")));
        assertEquals("5B635245414348454400000000000000000000FF", RawBlePacket.hex(ClusterNavigator.reachedFrame()));
        assertEquals("5B4F0000000000000000000000000000000000FF", RawBlePacket.hex(ClusterNavigator.textFrame("")));
    }

    @Test public void readsGoogleMapsNotification() {
        ClusterNavigator.Turn t = ClusterNavigator.parse("130 m · Turn right onto MG Road", "Arrive 4:09 pm", 1, 3786, AT_1552);
        assertEquals(130, t.toTurnM);
        assertEquals("Turn right onto MG Road", t.instruction);
        assertEquals(17, t.minutesLeft);
        assertEquals(3785, t.leftM);
        assertEquals(ClusterNavigator.RIGHT, t.pictogram);
        assertEquals(1200, ClusterNavigator.parse("1.2 km · Turn left", null, 0, 0, AT_1552).toTurnM);
        assertEquals(1500, ClusterNavigator.parse("1,5 km · Turn left", null, 0, 0, AT_1552).toTurnM);
        assertEquals(1200, ClusterNavigator.parse("1,200 m · Turn left", null, 0, 0, AT_1552).toTurnM);
        ClusterNavigator.Turn head = ClusterNavigator.parse("Head toward Ring Road", "Arrive 4:26 pm", 0, 3786, AT_1552);
        assertFalse(head.hasDistance);
        assertEquals(0, head.toTurnM);
        assertEquals(3786, head.leftM);
        assertEquals(ClusterNavigator.STRAIGHT, head.pictogram);
        assertNull(ClusterNavigator.parse(null, null, 0, 0, AT_1552));
        assertNull(ClusterNavigator.parse("  ", null, 0, 0, AT_1552));
    }

    @Test public void minutesLeftHandlesClockFormats() {
        assertEquals(17, ClusterNavigator.minutesUntil("Arrive 16:09", AT_1552));
        assertEquals(17, ClusterNavigator.minutesUntil("Arrive 4:09 p.m.", AT_1552));
        assertEquals(0, ClusterNavigator.minutesUntil("Arrive 3:52 pm", AT_1552));
        assertEquals(10, ClusterNavigator.minutesUntil("Arrive 12:05 am", new GregorianCalendar(2026, 11, 6, 23, 55)));
        assertEquals(0, ClusterNavigator.minutesUntil("Arriving soon", AT_1552));
    }

    @Test public void arrowsComeFromTheInstruction() {
        assertEquals(ClusterNavigator.LEFT, ClusterNavigator.pictogram("Turn left onto Ring Road"));
        assertEquals(ClusterNavigator.LEFT, ClusterNavigator.pictogram("Keep left"));
        // TVS Connect's arrows on the 10 Dec 2026 ride.
        assertEquals(1, ClusterNavigator.pictogram("Sharp left onto MG Road"));
        assertEquals(2, ClusterNavigator.pictogram("Slight left onto Ring Road"));
        assertEquals(67, ClusterNavigator.pictogram("At the roundabout, take the 2nd exit onto MG Road"));
        assertEquals(5, ClusterNavigator.pictogram("Slight right"));
        assertEquals("sharp right has no number seen yet", ClusterNavigator.RIGHT, ClusterNavigator.pictogram("Sharp right"));
        assertEquals(ClusterNavigator.RIGHT, ClusterNavigator.pictogram("Turn right"));
        assertEquals(ClusterNavigator.ARRIVE, ClusterNavigator.pictogram("Destination will be on the right"));
        assertEquals(ClusterNavigator.ARRIVE, ClusterNavigator.pictogram("Arrive at IndianOil"));
        assertEquals(ClusterNavigator.U_TURN, ClusterNavigator.pictogram("Make a U-turn"));
        assertEquals(ClusterNavigator.STRAIGHT, ClusterNavigator.pictogram("Continue onto NH 48"));
    }

    @Test public void sendsAPairEverySecondThenClearsAfterArrival() {
        ClusterNavigator n = new ClusterNavigator();
        assertNull(n.next(0));
        assertFalse(n.pending());
        n.update(new ClusterNavigator.Turn(130, "Turn right onto MG Road", 17, 3785), 1_000);
        assertEquals("5A 4E", key(n.next(1_000)));
        assertEquals("5B 4F", key(n.next(1_300)));
        assertNull(n.next(1_600));
        assertEquals("5A 4E", key(n.next(2_000)));
        assertEquals("5B 4F", key(n.next(2_300)));
        n.update(new ClusterNavigator.Turn(20, "Destination will be on the left", 0, 40), 2_500);
        byte[] arrive = n.next(3_000);
        assertEquals(ClusterNavigator.ARRIVE, arrive[9]);
        n.next(3_300);
        n.end(4_000);
        assertEquals("5B 63", key(n.next(4_000)));
        assertNull(n.next(5_000));
        assertTrue(n.pending());
        assertEquals("5B 4F", key(n.next(12_000)));
        assertEquals("5A4E0000000000000000010100000000000000FF", RawBlePacket.hex(n.next(12_300)));
        assertNull(n.next(20_000));
        assertFalse(n.pending());
    }

    @Test public void stoppingEarlyClearsAtOnceAndStaleNavigationEnds() {
        ClusterNavigator n = new ClusterNavigator();
        n.update(new ClusterNavigator.Turn(500, "Turn left", 9, 2_000), 0);
        n.next(0); n.next(300);
        n.end(1_000);
        assertEquals("5B 4F", key(n.next(1_000)));
        assertEquals("5A 4E", key(n.next(1_300)));
        assertNull(n.next(2_000));

        n.update(new ClusterNavigator.Turn(500, "Turn left", 9, 2_000), 10_000);
        n.next(10_000); n.next(10_300);
        long stale = 10_000 + ClusterNavigator.STALE_MS + 1;
        assertEquals("5B 4F", key(n.next(stale)));
        assertFalse(n.active());
    }

    @Test public void instructionsWithoutDistanceDoNotReplaceATurn() {
        ClusterNavigator n = new ClusterNavigator();
        n.offer(ClusterNavigator.parse("Head toward Ring Road", null, 0, 3786, AT_1552), 0);
        assertEquals("Head toward Ring Road", n.current().toString());
        n.offer(ClusterNavigator.parse("130 m · Turn right onto MG Road", null, 50, 3786, AT_1552), 1_000);
        n.offer(ClusterNavigator.parse("Rerouting…", null, 60, 3786, AT_1552), 2_000);
        assertEquals("130 m · Turn right onto MG Road", n.current().toString());
    }

    @Test public void textIsCutOnACharacterBoundary() {
        byte[] f = ClusterNavigator.textFrame("Turn left onto ₹ Road");
        assertEquals((byte) 0xFF, f[19]);
        assertEquals("Turn left onto ", new String(f, 2, 15, java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(0, f[17]);
    }

    private static String key(byte[] frame) { return String.format("%02X %02X", frame[0], frame[1]); }
}
