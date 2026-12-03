package com.jupiteriq.app;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

/** Period totals and wording for the ride history screens. */
public final class RideHistory {
    private RideHistory() {}

    public static final class Totals {
        public int rides; public double km; public long movingMs;
    }

    public static Totals totals(List<RideRecord> rides, long fromMs, long toMs) {
        Totals t = new Totals();
        for (RideRecord r : rides) {
            if (r.startMs < fromMs || r.startMs >= toMs) continue;
            t.rides++; t.km += r.distanceKm(); t.movingMs += r.movingMs;
        }
        return t;
    }

    public static long startOfDay(long nowMs, ZoneId zone) {
        return day(nowMs, zone).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    /** Weeks start on Monday. */
    public static long startOfWeek(long nowMs, ZoneId zone) {
        return day(nowMs, zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public static long startOfMonth(long nowMs, ZoneId zone) {
        return day(nowMs, zone).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public static String dayLabel(long ms, long nowMs, ZoneId zone) {
        LocalDate d = day(ms, zone), today = day(nowMs, zone);
        if (d.equals(today)) return "Today";
        if (d.equals(today.minusDays(1))) return "Yesterday";
        return d.format(DateTimeFormatter.ofPattern(d.getYear() == today.getYear() ? "EEE, d MMM" : "EEE, d MMM yyyy", Locale.ENGLISH));
    }

    /** {@link #dayLabel} for the middle of a sentence: "today" and "yesterday" lower-case, dates as they are. */
    public static String dayInSentence(long ms, long nowMs, ZoneId zone) {
        String label = dayLabel(ms, nowMs, zone);
        return label.equals("Today") || label.equals("Yesterday") ? label.toLowerCase(Locale.ROOT) : label;
    }

    public static String clock(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
    }

    public static String duration(long ms) {
        long min = Math.round(ms / 60_000.0);
        return min < 60 ? min + " min" : String.format(Locale.ROOT, "%d h %02d min", min / 60, min % 60);
    }

    public static String distance(double km) {
        return String.format(Locale.ROOT, km < 10 ? "%.1f km" : "%.0f km", km);
    }

    /** How a ride ended, in the rider's words rather than the detector's. */
    public static String endReason(String reason) {
        if (reason == null) return "End not recorded";
        switch (reason) {
            case "ble_disconnected_stationary": return "Scooter switched off";
            case "stationary_timeout": return "Stopped for 3 minutes";
            case "monitoring_stopped": return "Monitoring turned off";
            case "gps_unavailable_timeout": return "GPS lost";
            case "gps_and_ble_unavailable": return "GPS and scooter lost";
            case "service_restarted": return "App was restarted";
            default: return reason.replace('_', ' ');
        }
    }

    private static LocalDate day(long ms, ZoneId zone) { return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(); }
}
