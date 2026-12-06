package com.jupiteriq.app;

import java.util.*;

/** What a scan found, sorted so scooters come first. Kept free of Android types so it can be unit-tested. */
final class ScooterCandidates {
    /** Name fragments TVS uses for its connected scooters. */
    private static final String[] SCOOTER_NAMES = {"tvs", "jupiter", "ntorq", "smartxonnect"};

    static final class Device {
        final String address;
        String name;
        int rssi;
        boolean advertisesScooterService, paired;

        Device(String address) { this.address = address.toUpperCase(Locale.ROOT); }

        boolean likelyScooter() {
            if (advertisesScooterService) return true;
            String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
            for (String s : SCOOTER_NAMES) if (n.contains(s)) return true;
            return false;
        }
    }

    private final Map<String, Device> devices = new LinkedHashMap<>();

    /** Merges one advertisement: the strongest recent signal wins, and a name or service seen once is kept. */
    Device add(String address, String name, int rssi, boolean advertisesScooterService, boolean paired) {
        Device d = devices.computeIfAbsent(address.toUpperCase(Locale.ROOT), Device::new);
        if (name != null && !name.trim().isEmpty()) d.name = name.trim();
        d.rssi = rssi;
        d.advertisesScooterService |= advertisesScooterService;
        d.paired |= paired;
        return d;
    }

    int size() { return devices.size(); }

    /** Likely scooters first, then other named devices, each by signal strength. Unnamed non-scooters are left out as noise. */
    List<Device> sorted(String currentAddress) {
        List<Device> out = new ArrayList<>();
        for (Device d : devices.values()) if (d.likelyScooter() || d.name != null || d.address.equalsIgnoreCase(currentAddress)) out.add(d);
        out.sort(Comparator.comparing((Device d) -> !(d.likelyScooter() || d.address.equalsIgnoreCase(currentAddress)))
                .thenComparing(d -> -d.rssi));
        return out;
    }

    static String label(Device d, String currentAddress) {
        StringBuilder b = new StringBuilder(d.name == null ? "Unnamed device" : d.name);
        if (d.address.equalsIgnoreCase(currentAddress)) b.append("  •  current scooter");
        b.append("\n").append(d.address).append("  •  ").append(signal(d.rssi));
        if (d.paired) b.append("  •  paired");
        if (d.advertisesScooterService) b.append("  •  scooter service");
        return b.toString();
    }

    static String signal(int rssi) {
        return rssi >= -60 ? "strong signal" : rssi >= -80 ? "fair signal" : "weak signal";
    }
}
