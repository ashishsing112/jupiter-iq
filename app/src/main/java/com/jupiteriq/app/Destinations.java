package com.jupiteriq.app;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.*;

/** Where Google Maps is asked to go, and the few recent destinations kept for one tap. No Android types, so it is unit-tested. */
final class Destinations {
    static final String PREF_RECENT = "recent_destinations";
    static final int MAX_RECENT = 5;

    private Destinations() {}

    /** Google Maps turn-by-turn in two-wheeler mode ({@code mode=l}), which Maps offers in India. */
    static String navigationUri(String destination) {
        return "google.navigation:q=" + encodeQuery(destination) + "&mode=l";
    }

    /** For a phone without Google Maps: any maps app can open a search. */
    static String searchUri(String destination) {
        return "geo:0,0?q=" + encodeQuery(destination);
    }

    // The Charset overload needs API 33; the app supports 31.
    private static String encodeQuery(String destination) {
        try { return URLEncoder.encode(destination.trim(), "UTF-8").replace("+", "%20"); }
        catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }

    /** Newest first, without repeats (ignoring case and spacing), at most {@link #MAX_RECENT}. */
    static List<String> remember(List<String> recent, String destination) {
        String d = destination.trim().replaceAll("\\s+", " ");
        List<String> out = new ArrayList<>();
        if (d.isEmpty()) { out.addAll(recent); return out; }
        out.add(d);
        for (String r : recent) if (!r.equalsIgnoreCase(d) && out.size() < MAX_RECENT) out.add(r);
        return out;
    }

    /** Stored as one line per destination; a destination cannot contain a line break once {@link #remember} has tidied it. */
    static List<String> decode(String stored) {
        List<String> out = new ArrayList<>();
        if (stored == null) return out;
        for (String line : stored.split("\n")) if (!line.trim().isEmpty()) out.add(line.trim());
        return out;
    }

    static String encode(List<String> recent) { return String.join("\n", recent); }
}
