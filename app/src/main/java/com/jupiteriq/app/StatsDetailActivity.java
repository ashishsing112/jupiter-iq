package com.jupiteriq.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Detailed stats for the period chosen on Stats: where riding time goes with each band's time, fuel economy at every
 * speed (tap a bar for its figures) and the last ten rides' engine warm-up, each with its sentence.
 */
public class StatsDetailActivity extends ThemedActivity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int period = getIntent().getIntExtra(StatsActivity.EXTRA_PERIOD, 1);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "Detailed stats"));
        root.addView(Ui.label(this, Character.toUpperCase(StatsActivity.periodName(period).charAt(0)) + StatsActivity.periodName(period).substring(1), 14, Ui.MUTED));
        LinearLayout cards = Ui.column(this); root.addView(cards);
        TextView working = Ui.label(this, "Working it out…", 13, Ui.MUTED); working.setPadding(0, Ui.dp(this, 16), 0, 0);
        cards.addView(working);
        setContentView(Ui.screen(this, root, -1));

        long from = StatsActivity.periodStart(period, System.currentTimeMillis(), ZoneId.systemDefault());
        RideDatabase db = new RideDatabase(this);
        List<RideRecord> rides;
        try { rides = db.rideRecords(); } finally { db.close(); }
        List<RideRecord> inPeriod = new ArrayList<>();
        for (RideRecord r : rides) if (r.startMs >= from) inPeriod.add(r);
        new Thread(() -> {
            StatsActivity.Loaded l = StatsActivity.Loaded.read(this, from, inPeriod);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                cards.removeAllViews();
                LinearLayout time = SpeedDonutView.card(this, l.profile, "Where your riding time goes");
                if (time != null) cards.addView(time, Ui.below(this, 12));
                LinearLayout economy = EconomyBarsView.card(this, l.profile, "Fuel economy by speed");
                if (economy != null) cards.addView(economy, Ui.below(this, 12));
                LinearLayout engine = WarmUpChartView.card(this, l.warmUps);
                if (engine != null) cards.addView(engine, Ui.below(this, 12));
                if (cards.getChildCount() == 0) {
                    TextView none = Ui.label(this, "No scooter readings " + StatsActivity.periodName(period) + " to chart yet.", 14, Ui.MUTED);
                    none.setPadding(0, Ui.dp(this, 16), 0, 0); cards.addView(none);
                }
            });
        }, "JupiterStatsDetail").start();
    }
}
