package com.jupiteriq.app;

import java.util.*;

/**
 * Mileage and running cost from fill-ups. Measured mileage needs two full-tank fill-ups with odometer readings: the
 * distance between them over the litres put in after the first, up to and including the second. Partial fill-ups in
 * between count towards the litres, so they need no odometer. Anything worked out from fewer facts is marked rough.
 */
final class FuelLog {
    /** No tank of this scooter goes further than this, so a longer gap means the odometer readings don't line up. */
    static final double MAX_INTERVAL_KM = 1000;

    static final class Fill {
        final long id, timeMs; final double litres, cost; final Double odometerKm; final Boolean fullTank; final String odometerSource, notes;
        Fill(long id, long timeMs, double litres, double cost, Double odometerKm, Boolean fullTank, String odometerSource, String notes) {
            this.id = id; this.timeMs = timeMs; this.litres = litres; this.cost = cost; this.odometerKm = odometerKm; this.fullTank = fullTank;
            this.odometerSource = odometerSource; this.notes = notes;
        }
        double pricePerLitre() { return cost / litres; }
        boolean full() { return Boolean.TRUE.equals(fullTank); }
    }

    /** Full tank to full tank: the one measurement of mileage that doesn't depend on guessing the tank level. */
    static final class Interval {
        final Fill from, to; final double km, litres, cost;
        Interval(Fill from, Fill to, double km, double litres, double cost) { this.from = from; this.to = to; this.km = km; this.litres = litres; this.cost = cost; }
        double kmPerLitre() { return km / litres; }
        double costPerKm() { return cost / km; }
    }

    static final class Summary {
        final List<Interval> intervals;
        /** Over every measured interval together, or null before there is one. */
        final Double kmPerLitre, costPerKm;
        /** From partial fill-ups only: distance between the first and last odometer readings over the litres after the first. */
        final Double roughKmPerLitre;
        final Double averagePricePerLitre;
        /** Fill-ups whose odometer readings didn't line up with the full tank before them. */
        final List<Fill> mismatched;
        Summary(List<Interval> intervals, Double kmPerLitre, Double costPerKm, Double roughKmPerLitre, Double averagePricePerLitre, List<Fill> mismatched) {
            this.intervals = intervals; this.kmPerLitre = kmPerLitre; this.costPerKm = costPerKm; this.roughKmPerLitre = roughKmPerLitre;
            this.averagePricePerLitre = averagePricePerLitre; this.mismatched = mismatched;
        }
        Double bestKmPerLitre() { return kmPerLitre != null ? kmPerLitre : roughKmPerLitre; }
        /** The interval a fill-up closes, if any, for showing its mileage beside it. */
        Interval closedBy(Fill f) { for (Interval i : intervals) if (i.to == f) return i; return null; }
    }

    private FuelLog() {}

    static Summary summarise(List<Fill> fills) {
        List<Fill> byTime = new ArrayList<>(fills);
        byTime.sort(Comparator.comparingLong(f -> f.timeMs));
        List<Interval> intervals = new ArrayList<>();
        List<Fill> mismatched = new ArrayList<>();
        Fill lastFull = null; double litres = 0, cost = 0;
        for (Fill f : byTime) {
            if (lastFull != null) { litres += f.litres; cost += f.cost; }
            if (!f.full() || f.odometerKm == null) continue;
            if (lastFull != null) {
                double km = f.odometerKm - lastFull.odometerKm;
                if (km > 0 && km <= MAX_INTERVAL_KM) intervals.add(new Interval(lastFull, f, km, litres, cost));
                else mismatched.add(f);
            }
            lastFull = f; litres = 0; cost = 0;
        }

        Double kmPerLitre = null, costPerKm = null;
        if (!intervals.isEmpty()) {
            double km = 0, l = 0, c = 0;
            for (Interval i : intervals) { km += i.km; l += i.litres; c += i.cost; }
            kmPerLitre = km / l; costPerKm = c / km;
        }

        Double rough = null;
        Fill first = null, last = null; double roughLitres = 0;
        for (Fill f : byTime) {
            if (first != null) roughLitres += f.litres;
            if (f.odometerKm == null) continue;
            if (first == null) { first = f; roughLitres = 0; } else last = f;
        }
        if (last != null) {
            // Litres after the last reading went into distance not yet ridden, so they are left out.
            for (Fill f : byTime) if (f.timeMs > last.timeMs) roughLitres -= f.litres;
            double km = last.odometerKm - first.odometerKm;
            if (km > 0 && roughLitres > 0) rough = km / roughLitres;
        }

        double totalLitres = 0, totalCost = 0;
        for (Fill f : byTime) { totalLitres += f.litres; totalCost += f.cost; }
        Double price = totalLitres > 0 ? totalCost / totalLitres : null;
        return new Summary(intervals, kmPerLitre, costPerKm, rough, price, mismatched);
    }

    /** Distance since the latest fill-up with an odometer reading, or null when it can't be known. */
    static Double kmSinceLastReading(List<Fill> fills, Double currentOdometerKm) {
        if (currentOdometerKm == null) return null;
        Fill latest = null;
        for (Fill f : fills) if (f.odometerKm != null && (latest == null || f.timeMs > latest.timeMs)) latest = f;
        if (latest == null) return null;
        double km = currentOdometerKm - latest.odometerKm;
        return km >= 0 && km <= MAX_INTERVAL_KM ? km : null;
    }
}
