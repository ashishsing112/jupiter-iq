package com.jupiteriq.app;

import java.time.*;
import java.util.*;

/** The numbers the Home and Ride saved screens celebrate: streak, the last seven days, the next odometer milestone. */
final class RidingStats {
    /** Odometer milestones come every this many km. */
    static final double MILESTONE_STEP_KM = 50;

    private RidingStats() {}

    /**
     * Days in a row with at least one ride, ending today, or yesterday if today has no ride yet (the streak is still
     * alive until today ends).
     */
    static int streakDays(List<RideRecord> rides, long nowMs, ZoneId zone) {
        Set<LocalDate> days = rideDays(rides, zone);
        LocalDate d = day(nowMs, zone);
        if (!days.contains(d)) d = d.minusDays(1);
        int streak = 0;
        while (days.contains(d)) { streak++; d = d.minusDays(1); }
        return streak;
    }

    /** The streak as of the day a ride was on, counting back from that day only. */
    static int streakOn(List<RideRecord> rides, long rideMs, ZoneId zone) {
        Set<LocalDate> days = rideDays(rides, zone);
        int streak = 0;
        for (LocalDate d = day(rideMs, zone); days.contains(d); d = d.minusDays(1)) streak++;
        return streak;
    }

    /** Day-of-month labels for the last {@code count} days of the streak, oldest first. */
    static List<String> streakLabels(int streak, long nowMs, ZoneId zone, boolean rodeToday, int count) {
        List<String> out = new ArrayList<>();
        LocalDate last = rodeToday ? day(nowMs, zone) : day(nowMs, zone).minusDays(1);
        int n = Math.min(streak, count);
        for (int i = n - 1; i >= 0; i--) out.add(Integer.toString(last.minusDays(i).getDayOfMonth()));
        return out;
    }

    /** Kilometres per day for the last seven days, today last. */
    static double[] lastSevenDaysKm(List<RideRecord> rides, long nowMs, ZoneId zone) {
        double[] km = new double[7];
        LocalDate today = day(nowMs, zone);
        for (RideRecord r : rides) {
            long ago = Duration.between(day(r.startMs, zone).atStartOfDay(), today.atStartOfDay()).toDays();
            if (ago >= 0 && ago < 7) km[6 - (int) ago] += r.distanceKm();
        }
        return km;
    }

    /** Rides started on each of the last seven days, today last. */
    static int[] lastSevenDaysTrips(List<RideRecord> rides, long nowMs, ZoneId zone) {
        int[] trips = new int[7];
        LocalDate today = day(nowMs, zone);
        for (RideRecord r : rides) {
            long ago = Duration.between(day(r.startMs, zone).atStartOfDay(), today.atStartOfDay()).toDays();
            if (ago >= 0 && ago < 7) trips[6 - (int) ago]++;
        }
        return trips;
    }

    /** One-letter weekday labels matching {@link #lastSevenDaysKm}. */
    static String[] lastSevenDayLabels(long nowMs, ZoneId zone) {
        String[] out = new String[7];
        LocalDate today = day(nowMs, zone);
        for (int i = 0; i < 7; i++) out[i] = today.minusDays(6 - i).getDayOfWeek().name().substring(0, 1);
        return out;
    }

    /** The next whole {@link #MILESTONE_STEP_KM} on the odometer, above the reading. */
    static double nextMilestoneKm(double odometerKm) { return (Math.floor(odometerKm / MILESTONE_STEP_KM) + 1) * MILESTONE_STEP_KM; }

    /** How far through the current step the odometer is, 0 to 1. */
    static double milestoneProgress(double odometerKm) {
        double next = nextMilestoneKm(odometerKm);
        return Math.max(0, Math.min(1, 1 - (next - odometerKm) / MILESTONE_STEP_KM));
    }

    /** The highest milestone a ride crossed between its first and last odometer readings, or null if it crossed none. */
    static Double milestonePassed(Double startKm, Double endKm) {
        if (startKm == null || endKm == null || endKm <= startKm) return null;
        double m = Math.floor(endKm / MILESTONE_STEP_KM) * MILESTONE_STEP_KM;
        return m > startKm ? m : null;
    }

    /** "400 m" under a kilometre, "12.5 km" above. */
    static String remaining(double km) {
        return km < 1 ? Math.round(km * 1000 / 100.0) * 100 + " m" : String.format(Locale.ROOT, "%.1f km", km);
    }

    /**
     * Rupees per km: measured from full-tank fill-ups when there are two, else the average fuel price over the
     * scooter's economy reading, else null.
     */
    static Double costPerKm(FuelLog.Summary fuel, Integer scooterEconomyKmpl) {
        if (fuel != null && fuel.costPerKm != null) return fuel.costPerKm;
        if (fuel != null && fuel.averagePricePerLitre != null && scooterEconomyKmpl != null && scooterEconomyKmpl > 0)
            return fuel.averagePricePerLitre / scooterEconomyKmpl;
        return null;
    }

    private static Set<LocalDate> rideDays(List<RideRecord> rides, ZoneId zone) {
        Set<LocalDate> days = new HashSet<>();
        for (RideRecord r : rides) days.add(day(r.startMs, zone));
        return days;
    }

    private static LocalDate day(long ms, ZoneId zone) { return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(); }
}
