package com.jupiteriq.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One ride in detail: its route, figures on two cards, where its time went, and speed, engine and temperature charts, each on a card. */
public class RideDetailActivity extends ThemedActivity {
    static final String EXTRA_RIDE_ID = "ride_id";
    private static final long SPEED_BUCKET_MS = 5_000L;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        RideDatabase db = new RideDatabase(this);
        RideRecord r = db.rideRecord(getIntent().getLongExtra(EXTRA_RIDE_ID, -1));
        if (r == null) { db.close(); finish(); return; }
        RouteGeometry route = db.route(r.id);
        SpeedSeries scooter = db.scooterSpeeds(r.startMs, r.endMs, SPEED_BUCKET_MS);
        SpeedSeries[] engine = db.engineSeries(r.startMs, r.endMs, SPEED_BUCKET_MS);
        int[] economyRange = db.economyAndRange(r.startMs, r.endMs);
        RidingProfile profile = db.ridingProfile(r.startMs, r.endMs);
        WarmUp warmUp = db.warmUp(r);
        db.close();

        ZoneId zone = ZoneId.systemDefault();
        LinearLayout root = Ui.column(this);
        String when = RideHistory.dayLabel(r.startMs, System.currentTimeMillis(), zone) + " · " + RideHistory.clock(r.startMs, zone)
                + (r.recording() ? " · recording now" : "–" + RideHistory.clock(r.endMs, zone));
        root.addView(Ui.label(this, when, 15, Ui.MUTED));
        // The odometer counts in 0.1 km steps, so it gets one decimal; GPS short rides get two.
        String headline = r.distanceFromScooter() || r.distanceKm() >= 10 ? "%.1f km" : "%.2f km";
        root.addView(Ui.number(this, String.format(Locale.ROOT, headline, r.distanceKm()), 44, Ui.INK));
        root.addView(Ui.label(this, r.distanceFromScooter() ? "Measured by the scooter's odometer" : "Measured by GPS", 13, Ui.MUTED));

        RouteView map = new RouteView(this, true); map.setMap(MapTiles.enabled(this)); map.setRoute(route);
        map.setBackground(Ui.rounded(this, Ui.CARD, 24)); map.setClipToOutline(true);
        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(-1, Ui.dp(this, 340)); mapParams.topMargin = Ui.dp(this, 14);
        root.addView(map, mapParams);
        root.addView(note(Ui.legend(RouteView.bandColours(), new String[]{"<20", "20–35", "35–50", "50+ km/h"})));
        root.addView(note("Green: start, " + (Ui.dark ? "white" : "black") + ": end. Pinch to zoom." + (route.segments().size() > 1 ? " Gaps in GPS recording are left blank." : "")));

        Double avg = r.movingAverageKmh();
        root.addView(statCard("Time and speed",
                Ui.stat(this, "Moving", r.legacy() ? "not measured" : RideHistory.duration(r.movingMs)),
                Ui.stat(this, "Stopped", r.legacy() ? "not measured" : RideHistory.duration(r.stationaryMs)),
                Ui.stat(this, "Top speed", String.format(Locale.ROOT, "%.0f km/h", r.maxSpeedKmh)),
                Ui.stat(this, "Average while moving", avg == null ? "not measured" : String.format(Locale.ROOT, "%.0f km/h", avg))), Ui.below(this, 14));
        List<android.view.View> data = new ArrayList<>();
        data.add(Ui.stat(this, "GPS distance", String.format(Locale.ROOT, "%.2f km", r.gpsKm)));
        data.add(Ui.stat(this, "Scooter distance", r.scooterKm == null ? "no scooter data" : String.format(Locale.ROOT, "%.1f km%s", r.scooterKm, "partial".equals(r.scooterStatus) ? " (partial)" : "")));
        if (r.odometerStartKm != null && r.odometerEndKm != null)
            data.add(Ui.stat(this, "Odometer", String.format(Locale.ROOT, "%.1f → %.1f km", r.odometerStartKm, r.odometerEndKm)));
        if (economyRange != null)
            data.add(Ui.stat(this, "Economy · range", String.format(Locale.ROOT, "%d km/l · %d km", economyRange[0], economyRange[1])));
        data.add(Ui.stat(this, "GPS coverage", r.coveragePct == null ? "not measured" : String.format(Locale.ROOT, "%.0f%%", r.coveragePct)));
        data.add(Ui.stat(this, "Ended", r.recording() ? "Still recording" : RideHistory.endReason(r.endReason)));
        root.addView(statCard("Distance and recording", data.toArray(new android.view.View[0])), Ui.below(this, 12));

        LinearLayout time = SpeedDonutView.card(this, profile, "Where this ride's time went");
        if (time != null) root.addView(time, Ui.below(this, 12));

        SpeedChartView chart = new SpeedChartView(this);
        chart.setData(r.startMs, r.endMs, scooter, new SpeedSeries(route.timeMs, route.speedKmh));
        root.addView(chartCard("Speed", chart, 180, Ui.legend(new int[]{SpeedChartView.scooterColour(), SpeedChartView.gpsColour()},
                new String[]{scooter.size() > 0 ? "speedometer" : "speedometer (no data)", "GPS"})), Ui.below(this, 12));

        EngineChartView engineChart = new EngineChartView(this);
        engineChart.setData(r.startMs, r.endMs, engine[0], engine[1]);
        root.addView(chartCard("Engine", engineChart, 180, Ui.legend(new int[]{Ui.TEAL, Ui.CORAL}, new String[]{
                engine[0].size() > 0 ? String.format(Locale.ROOT, "RPM (peak %,.0f)", engine[0].max()) : "RPM", "throttle %"})), Ui.below(this, 12));

        if (warmUp != null) {
            WarmUpChartView warmChart = new WarmUpChartView(this);
            warmChart.setData(java.util.Collections.singletonList(warmUp), new int[]{Ui.TEAL}, new float[]{2}, warmUp.minutes[warmUp.minutes.length - 1]);
            root.addView(chartCard("Engine temperature", warmChart, 160, warmUp.describe()), Ui.below(this, 12));
        }

        String note = r.legacy() ? "Recorded before moving time and GPS coverage were measured."
                : "partial".equals(r.scooterStatus) ? "The scooter's readings cover only part of this ride, so its distance is from GPS."
                : "partial".equals(r.quality) ? "Parts of this ride's GPS recording were missing." : null;
        if (note != null) { TextView t = Ui.label(this, note, 13, Ui.AMBER); t.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), 0, 0); root.addView(t); }
        setContentView(Ui.screen(this, root, -1));
    }

    private TextView note(CharSequence s) { TextView t = Ui.label(this, s, 12, Ui.MUTED); t.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, 0); return t; }

    /** A card of figures, two to a row, under a heading. */
    private LinearLayout statCard(String title, android.view.View... stats) {
        LinearLayout card = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        card.addView(Ui.label(this, title, 13, Ui.MUTED));
        LinearLayout grid = Ui.column(this); grid.setPadding(0, Ui.dp(this, 4), 0, 0);
        Ui.statGrid(grid, stats);
        card.addView(grid);
        return card;
    }

    /** A chart on a card, its heading above and its key or summary below. */
    private LinearLayout chartCard(String title, android.view.View chart, int heightDp, CharSequence under) {
        LinearLayout card = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        card.addView(Ui.label(this, title, 13, Ui.MUTED));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, heightDp)); lp.topMargin = Ui.dp(this, 8);
        card.addView(chart, lp);
        TextView t = Ui.label(this, under, 13, Ui.MUTED); t.setPadding(0, Ui.dp(this, 8), 0, 0); card.addView(t);
        return card;
    }
}
