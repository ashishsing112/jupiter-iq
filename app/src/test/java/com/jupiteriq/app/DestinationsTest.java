package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class DestinationsTest {
    @Test public void mapsOpensTwoWheelerDirections() {
        assertEquals("google.navigation:q=Connaught%20Place%2C%20New%20Delhi&mode=l", Destinations.navigationUri("  Connaught Place, New Delhi "));
        assertEquals("geo:0,0?q=Cyber%20Hub", Destinations.searchUri("Cyber Hub"));
    }

    @Test public void recentKeepsNewestFirstWithoutRepeats() {
        List<String> r = new ArrayList<>();
        for (String d : new String[]{"Office", "Home", "Gym", "office", "Market", "Station", "Airport"}) r = Destinations.remember(r, d);
        assertEquals(Arrays.asList("Airport", "Station", "Market", "office", "Gym"), r);
        assertEquals(r, Destinations.remember(r, "   "));
        assertEquals("Mall Road", Destinations.remember(r, " Mall \n Road ").get(0));
    }

    @Test public void storedListSurvivesARoundTrip() {
        List<String> r = Arrays.asList("Home", "Office, Sector 62");
        assertEquals(r, Destinations.decode(Destinations.encode(r)));
        assertTrue(Destinations.decode(null).isEmpty());
        assertTrue(Destinations.decode("").isEmpty());
    }
}
