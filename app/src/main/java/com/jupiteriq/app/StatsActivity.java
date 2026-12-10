package com.jupiteriq.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Stats tab: for this week, this month or all time, the distance and rides, then three headline cards (time
 * stopped, the best speed for fuel, engine warm-up), each with a small chart. "Detailed stats" opens the full charts
 * for the same period. Every figure and sentence is worked out from the rides each time the screen opens.
 */
public class StatsActivity extends ThemedActivity {
    static final String[] PERIODS = {"Week", "Month", "All time"};
    static final String EXTRA_PERIOD = "period";
    private static final String PREF_PERIOD = "stats_period";
    private final ZoneId zone = ZoneId.systemDefault();
    private LinearLayout periodRow, totals, headlines;
    private int period;
    /** Each load is numbered, so a slow one finishing after the rider has changed period is dropped. */
    private int generation;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        period = getSharedPreferences("jupiter", MODE_PRIVATE).getInt(PREF_PERIOD, 1);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "Stats"));
        periodRow = Ui.column(this); root.addView(periodRow, Ui.below(this, 12));
        totals = Ui.column(this); root.addView(totals, Ui.below(this, 12));
        headlines = Ui.column(this); root.addView(headlines);
        Button detailed = new Button(this); detailed.setText("Detailed stats  ›");
        detailed.setOnClickListener(v -> startActivity(new Intent(this, StatsDetailActivity.class).putExtra(EXTRA_PERIOD, period)));
        root.addView(detailed, Ui.below(this, 12));
        setContentView(Ui.screen(this, root, 2));
        bindPeriod(-1);
    }

    @Override protected void onResume() { super.onResume(); load(); }

    private void bindPeriod(int previous) {
        periodRow.removeAllViews();
        periodRow.addView(new Segmented(this, PERIODS, period, Ui.CARD, 40, index -> {
            int was = period; period = index;
            getSharedPreferences("jupiter", MODE_PRIVATE).edit().putInt(PREF_PERIOD, index).apply();
            bindPeriod(was); load();
        }).slideFrom(previous));
    }

    /** The first moment of the period, for the database and the ride list. */
    static long periodStart(int period, long now, ZoneId zone) {
        return period == 0 ? RideHistory.startOfWeek(now, zone) : period == 1 ? RideHistory.startOfMonth(now, zone) : Long.MIN_VALUE;
    }

    static String periodName(int period) { return period == 0 ? "this week" : period == 1 ? "this month" : "all time"; }

    private void load() {
        int ticket = ++generation, chosen = period;
        long from = periodStart(chosen, System.currentTimeMillis(), zone);
        RideDatabase db = new RideDatabase(this);
        List<RideRecord> rides;
        try { rides = db.rideRecords(); } finally { db.close(); }
        List<RideRecord> inPeriod = new ArrayList<>();
        for (RideRecord r : rides) if (r.startMs >= from) inPeriod.add(r);
        bindTotals(inPeriod);
        headlines.removeAllViews();
        if (inPeriod.isEmpty()) return;
        TextView working = Ui.label(this, "Working it out…", 13, Ui.MUTED); working.setPadding(0, Ui.dp(this, 16), 0, 0);
        headlines.addView(working);
        // Reading every scooter frame of the period takes a moment, so the cards fill in when it is done.
        new Thread(() -> {
            Loaded l = Loaded.read(this, from, inPeriod);
            runOnUiThread(() -> { if (ticket == generation && !isDestroyed()) bindHeadlines(l); });
        }, "JupiterStats").start();
    }

    private void bindTotals(List<RideRecord> rides) {
        totals.removeAllViews();
        RideHistory.Totals t = RideHistory.totals(rides, Long.MIN_VALUE, Long.MAX_VALUE);
        double top = 0; for (RideRecord r : rides) top = Math.max(top, r.maxSpeedKmh);
        LinearLayout card = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        card.addView(Ui.number(this, RideHistory.distance(t.km), 44, Ui.INK));
        card.addView(Ui.label(this, "ridden " + periodName(period), 14, Ui.MUTED));
        View rule = new View(this); rule.setBackgroundColor(Ui.BAR);
        LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)); ruleParams.topMargin = Ui.dp(this, 14);
        card.addView(rule, ruleParams);
        LinearLayout row = Ui.row(this); row.setPadding(0, Ui.dp(this, 12), 0, 0);
        row.addView(figure(Integer.toString(t.rides), t.rides == 1 ? "ride" : "rides", Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(figure(t.rides == 0 ? "–" : MainActivity.shortDuration(t.movingMs), "riding", Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(figure(t.rides == 0 ? "–" : String.format(Locale.ROOT, "%.0f", top), "top km/h", Ui.CORAL), new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);
        totals.addView(card);
        if (t.rides == 0) {
            TextView none = Ui.label(this, "No rides " + periodName(period) + " yet.", 14, Ui.MUTED); none.setPadding(0, Ui.dp(this, 14), 0, 0);
            totals.addView(none);
        }
    }

    private View figure(String value, String caption, int colour) {
        LinearLayout f = Ui.column(this);
        f.addView(Ui.number(this, value, 22, colour));
        f.addView(Ui.label(this, caption, 12, Ui.MUTED));
        return f;
    }

    private void bindHeadlines(Loaded l) {
        headlines.removeAllViews();
        RidingProfile p = l.profile;
        if (p.totalMs() >= 60_000L) {
            headlines.addView(headline(String.format(Locale.ROOT, "%.0f%%", 100 * p.share(RidingProfile.STOPPED)), Ui.CORAL, "of riding time stopped",
                    MainActivity.shortDuration(p.timeMs(RidingProfile.STOPPED)) + " of " + MainActivity.shortDuration(p.totalMs()),
                    SpeedDonutView.mini(this, p), 72, 72), Ui.below(this, 12));
        }
        int best = p.bestBand();
        if (best >= 0) {
            Long more = p.percentMoreThanSlowest();
            headlines.addView(headline(String.format(Locale.ROOT, "%.0f km/l", p.economy(best)), Ui.LIME, "best economy, at " + RidingProfile.economyBandRange(best),
                    more == null ? "the scooter's own reading" : more + "% more than at " + RidingProfile.economyBandRange(p.slowestBand()),
                    EconomyBarsView.mini(this, p), 96, 64), Ui.below(this, 12));
        }
        Double warm = WarmUp.typicalMinutesToWarm(l.warmUps);
        if (warm != null) {
            int cold = 0, endedCold = 0;
            for (WarmUp w : l.warmUps) { if (w.coldStart()) cold++; if (w.endedCold()) endedCold++; }
            String detail = endedCold == 0 ? "every cold start warmed up" : endedCold + " of " + cold + " cold starts ended before 80 °C";
            headlines.addView(headline(String.format(Locale.ROOT, "%d min", Math.round(warm)), Ui.TEAL, "to warm up from cold", detail,
                    WarmUpChartView.overlay(this, l.warmUps, true), 96, 64), Ui.below(this, 12));
        }
        if (headlines.getChildCount() == 0) {
            TextView none = Ui.label(this, "No scooter readings " + periodName(period) + " to chart yet.", 14, Ui.MUTED);
            none.setPadding(0, Ui.dp(this, 14), 0, 0); headlines.addView(none);
        }
    }

    /** A headline card: a big figure in its colour, what it is, one line of detail, and a small chart on the right. */
    private View headline(String big, int colour, String what, String detail, View chart, int chartWidthDp, int chartHeightDp) {
        LinearLayout card = Ui.box(Ui.row(this), Ui.CARD, 24, 16); card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = Ui.column(this);
        words.addView(Ui.number(this, big, 30, colour));
        words.addView(Ui.label(this, what, 14, Ui.INK));
        TextView d = Ui.label(this, detail, 12, Ui.MUTED); d.setPadding(0, Ui.dp(this, 2), 0, 0); words.addView(d);
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, chartWidthDp), Ui.dp(this, chartHeightDp)); lp.leftMargin = Ui.dp(this, 12);
        card.addView(chart, lp);
        return card;
    }

    /** What the charts need for a period, read off the main thread. */
    static final class Loaded {
        final RidingProfile profile;
        final List<WarmUp> warmUps;

        private Loaded(RidingProfile profile, List<WarmUp> warmUps) { this.profile = profile; this.warmUps = warmUps; }

        /** {@code newestFirst} are the period's rides, as the database lists them. */
        static Loaded read(Context c, long fromMs, List<RideRecord> newestFirst) {
            RideDatabase db = new RideDatabase(c);
            try {
                RidingProfile p = db.ridingProfile(fromMs, Long.MAX_VALUE);
                List<WarmUp> warmUps = new ArrayList<>();
                for (RideRecord r : newestFirst) { WarmUp w = db.warmUp(r); if (w != null) warmUps.add(w); }
                return new Loaded(p, warmUps);
            } finally { db.close(); }
        }
    }
}
