package com.jupiteriq.app;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class FuelLogTest {
    private static final long DAY = 86_400_000L;

    private static FuelLog.Fill fill(long day, double litres, double cost, Double odo, Boolean full) {
        return new FuelLog.Fill(day, day * DAY, litres, cost, odo, full, odo == null ? null : "scooter", null);
    }

    @Test public void fullToFullMeasuresMileageIncludingPartialFillsBetween() {
        // Full at 1300, a ₹100 top-up with no reading, full again at 1500: 200 km on 1 + 3 litres.
        List<FuelLog.Fill> fills = Arrays.asList(fill(1, 4, 408, 1300.0, true), fill(3, 1, 100, null, false), fill(6, 3, 306, 1500.0, true));
        FuelLog.Summary s = FuelLog.summarise(fills);
        assertEquals(1, s.intervals.size());
        assertEquals(50.0, s.kmPerLitre, 1e-9);
        assertEquals(406.0 / 200, s.costPerKm, 1e-9);
        assertSame(fills.get(2), s.intervals.get(0).to);
        assertNotNull(s.closedBy(fills.get(2)));
        assertNull(s.closedBy(fills.get(0)));
    }

    @Test public void combinesSeveralIntervalsByTotalsNotByAveragingRatios() {
        FuelLog.Summary s = FuelLog.summarise(Arrays.asList(
                fill(1, 4, 400, 1000.0, true), fill(5, 2, 200, 1100.0, true), fill(9, 4, 400, 1160.0, true)));
        assertEquals(2, s.intervals.size());
        assertEquals(160.0 / 6, s.kmPerLitre, 1e-9); // not the mean of 50 and 15
    }

    @Test public void needsTwoFullTanksWithReadingsBeforeMeasuring() {
        // The one real fill-up so far: 28 Nov, 3.32 L for ₹339.04, no odometer, tank level not recorded.
        FuelLog.Summary s = FuelLog.summarise(Collections.singletonList(fill(0, 3.32, 339.04, null, null)));
        assertTrue(s.intervals.isEmpty());
        assertNull(s.kmPerLitre); assertNull(s.roughKmPerLitre); assertNull(s.bestKmPerLitre());
        assertEquals(102.12, s.averagePricePerLitre, 0.005);
        // A full tank without a reading can't start an interval either.
        assertNull(FuelLog.summarise(Arrays.asList(fill(1, 4, 400, null, true), fill(5, 3, 300, 1500.0, true))).kmPerLitre);
    }

    @Test public void partialFillsGiveOnlyARoughFigure() {
        FuelLog.Summary s = FuelLog.summarise(Arrays.asList(
                fill(1, 2, 200, 1300.0, false), fill(4, 2, 200, 1390.0, false), fill(8, 2, 200, 1500.0, false), fill(9, 2, 200, null, false)));
        assertNull(s.kmPerLitre);
        assertEquals(200.0 / 4, s.roughKmPerLitre, 1e-9); // litres after the last reading are not yet ridden
        assertEquals(s.roughKmPerLitre, s.bestKmPerLitre());
    }

    @Test public void readingsThatDontLineUpAreFlaggedNotUsed() {
        // A lifetime ODO typed beside the scooter's own reading, and one going backwards.
        FuelLog.Summary s = FuelLog.summarise(Arrays.asList(
                fill(1, 4, 400, 1300.0, true), fill(5, 4, 400, 8450.0, true), fill(9, 4, 400, 8400.0, true)));
        assertTrue(s.intervals.isEmpty());
        assertEquals(2, s.mismatched.size());
    }

    @Test public void distanceSinceTheLastReading() {
        List<FuelLog.Fill> fills = Arrays.asList(fill(1, 4, 400, 1300.0, true), fill(3, 1, 100, null, false));
        assertEquals(9.2, FuelLog.kmSinceLastReading(fills, 1309.2), 1e-9);
        assertNull(FuelLog.kmSinceLastReading(fills, null));
        assertNull(FuelLog.kmSinceLastReading(fills, 1200.0));
        assertNull(FuelLog.kmSinceLastReading(Collections.singletonList(fill(1, 4, 400, null, true)), 1309.2));
    }
}
