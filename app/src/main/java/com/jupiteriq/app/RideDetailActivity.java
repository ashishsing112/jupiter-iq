package com.jupiteriq.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One ride: its route, the numbers that describe it, and its speed over time. */
public class RideDetailActivity extends Activity {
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
        // The shared frame keeps the page clear of the status bar; padding inside the scroll let it slide under it.
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);

        String when = RideHistory.dayLabel(r.startMs, System.currentTimeMillis(), zone) + "  •  " + RideHistory.clock(r.startMs, zone)
                + (r.recording() ? "  •  recording now" : " – " + RideHistory.clock(r.endMs, zone));
        root.addView(Ui.text(this, when, 15, Ui.SECONDARY));
        // The odometer counts in 0.1 km steps, so it gets one decimal; GPS short rides get two.
        String headline = r.distanceFromScooter() || r.distanceKm() >= 10 ? "%.1f km" : "%.2f km";
        root.addView(Ui.number(this, String.format(Locale.ROOT, headline, r.distanceKm()), 44, Ui.INK));
        root.addView(Ui.text(this, r.distanceFromScooter() ? "Measured by the scooter's odometer" : "Measured by GPS", 13, Ui.SECONDARY));

        RouteView map = new RouteView(this, true); map.setMap(MapTiles.enabled(this)); map.setRoute(route);
        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(-1, Ui.dp(this, 340)); mapParams.topMargin = Ui.dp(this, 12);
        root.addView(map, mapParams);
        TextView key = Ui.text(this, Ui.legend(RouteView.BAND_COLOURS, new String[]{"<20", "20–35", "35–50", "50+ km/h"}), 12, Ui.SECONDARY);
        key.setPadding(0, Ui.dp(this, 6), 0, 0); root.addView(key);
        String mapNote = "Green: start, white: end. Pinch to zoom." + (route.segments().size() > 1 ? " Gaps in GPS recording are left blank." : "");
        root.addView(Ui.text(this, mapNote, 12, Ui.SECONDARY));

        List<android.view.View> stats = new ArrayList<>();
        stats.add(Ui.stat(this, "MOVING", r.legacy() ? "not measured" : RideHistory.duration(r.movingMs)));
        stats.add(Ui.stat(this, "STOPPED", r.legacy() ? "not measured" : RideHistory.duration(r.stationaryMs)));
        stats.add(Ui.stat(this, "TOP SPEED", String.format(Locale.ROOT, "%.0f km/h", r.maxSpeedKmh)));
        Double avg = r.movingAverageKmh();
        stats.add(Ui.stat(this, "AVERAGE WHILE MOVING", avg == null ? "not measured" : String.format(Locale.ROOT, "%.0f km/h", avg)));
        stats.add(Ui.stat(this, "GPS DISTANCE", String.format(Locale.ROOT, "%.2f km", r.gpsKm)));
        stats.add(Ui.stat(this, "SCOOTER DISTANCE", r.scooterKm == null ? "no scooter data" : String.format(Locale.ROOT, "%.1f km%s", r.scooterKm, "partial".equals(r.scooterStatus) ? " (partial)" : "")));
        if (r.odometerStartKm != null && r.odometerEndKm != null)
            stats.add(Ui.stat(this, "ODOMETER", String.format(Locale.ROOT, "%.1f → %.1f km", r.odometerStartKm, r.odometerEndKm)));
        if (economyRange != null)
            stats.add(Ui.stat(this, "ECONOMY  •  RANGE", String.format(Locale.ROOT, "%d km/l  •  %d km", economyRange[0], economyRange[1])));
        stats.add(Ui.stat(this, "GPS COVERAGE", r.coveragePct == null ? "not measured" : String.format(Locale.ROOT, "%.0f%%", r.coveragePct)));
        stats.add(Ui.stat(this, "ENDED", r.recording() ? "Still recording" : RideHistory.endReason(r.endReason)));
        LinearLayout grid = new LinearLayout(this); grid.setOrientation(LinearLayout.VERTICAL); grid.setPadding(0, Ui.dp(this, 12), 0, 0);
        Ui.statGrid(grid, stats.toArray(new android.view.View[0]));
        root.addView(grid);
        LinearLayout time = SpeedDonutView.card(this, profile, "Where this ride's time went");
        if (time != null) root.addView(time, Ui.below(this, 14));

        TextView speedTitle = Ui.text(this, "SPEED", 11, Ui.SECONDARY); speedTitle.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6)); root.addView(speedTitle);
        SpeedChartView chart = new SpeedChartView(this);
        chart.setData(r.startMs, r.endMs, scooter, new SpeedSeries(route.timeMs, route.speedKmh));
        root.addView(chart, new LinearLayout.LayoutParams(-1, Ui.dp(this, 180)));
        TextView chartKey = Ui.text(this, Ui.legend(new int[]{SpeedChartView.SCOOTER, SpeedChartView.GPS},
                new String[]{scooter.size() > 0 ? "speedometer" : "speedometer (no data)", "GPS"}), 12, Ui.SECONDARY);
        chartKey.setPadding(0, Ui.dp(this, 6), 0, 0); root.addView(chartKey);

        TextView engineTitle = Ui.text(this, "ENGINE", 11, Ui.SECONDARY); engineTitle.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6)); root.addView(engineTitle);
        EngineChartView engineChart = new EngineChartView(this);
        engineChart.setData(r.startMs, r.endMs, engine[0], engine[1]);
        root.addView(engineChart, new LinearLayout.LayoutParams(-1, Ui.dp(this, 180)));
        TextView engineKey = Ui.text(this, Ui.legend(new int[]{Ui.TEAL, Ui.CORAL}, new String[]{
                engine[0].size() > 0 ? String.format(Locale.ROOT, "RPM (peak %,.0f)", engine[0].max()) : "RPM", "throttle %"}), 12, Ui.SECONDARY);
        engineKey.setPadding(0, Ui.dp(this, 6), 0, 0); root.addView(engineKey);

        if (warmUp != null) {
            TextView warmTitle = Ui.text(this, "ENGINE TEMPERATURE", 11, Ui.SECONDARY); warmTitle.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6)); root.addView(warmTitle);
            WarmUpChartView warmChart = new WarmUpChartView(this, true);
            warmChart.setData(java.util.Collections.singletonList(warmUp), new int[]{Ui.TEAL}, new float[]{2}, warmUp.minutes[warmUp.minutes.length - 1]);
            root.addView(warmChart, new LinearLayout.LayoutParams(-1, Ui.dp(this, 160)));
            TextView warmWords = Ui.text(this, warmUp.describe(), 13, Ui.SECONDARY); warmWords.setPadding(0, Ui.dp(this, 6), 0, 0); root.addView(warmWords);
        }

        String note = r.legacy() ? "Recorded before moving time and GPS coverage were measured."
                : "partial".equals(r.scooterStatus) ? "The scooter's readings cover only part of this ride, so its distance is from GPS."
                : "partial".equals(r.quality) ? "Parts of this ride's GPS recording were missing." : null;
        if (note != null) { TextView t = Ui.text(this, note, 13, Ui.SECONDARY); t.setPadding(0, Ui.dp(this, 14), 0, 0); root.addView(t); }
        setContentView(Ui.screen(this, root, -1));
    }
}
