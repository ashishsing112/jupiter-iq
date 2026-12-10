package com.jupiteriq.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Rides grouped by day under totals for today, this week, this month and all time, then where riding time goes, fuel
 * economy by speed and engine warm-up across every ride. Each ride is a card with its route.
 * A ride says how it ended only when something went wrong. Tap a ride to see it on Ride saved.
 */
public class HistoryActivity extends Activity {
    private RideDatabase db;
    private LinearLayout totals, profileCards;
    private final List<Object> rows = new ArrayList<>();
    private final LruCache<Long, RouteGeometry> routes = new LruCache<>(60);
    private final ZoneId zone = ZoneId.systemDefault();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        db = new RideDatabase(this);
        LinearLayout frame = Ui.column(this); frame.setBackgroundColor(Ui.BG);
        Ui.padForSystemBars(frame, Ui.dp(this, 20));
        ListView list = new ListView(this); list.setDivider(null); list.setVerticalScrollBarEnabled(false); list.setSelector(android.R.color.transparent);
        LinearLayout head = Ui.column(this);
        head.addView(Ui.title(this, "History"));
        totals = Ui.column(this); head.addView(totals, Ui.below(this, 12));
        profileCards = Ui.column(this); head.addView(profileCards);
        list.addHeaderView(head, null, false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof RideRecord) startActivity(new Intent(this, RideSummaryActivity.class).putExtra(RideSummaryActivity.EXTRA_RIDE_ID, ((RideRecord) item).id));
        });
        frame.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        frame.addView(Ui.navBar(this, 1), Ui.below(this, 12));
        setContentView(frame);
    }

    @Override protected void onResume() { super.onResume(); reload(); }

    @Override protected void onDestroy() { db.close(); super.onDestroy(); }

    private void reload() {
        List<RideRecord> rides = db.rideRecords();
        long now = System.currentTimeMillis();
        totals.removeAllViews();
        LinearLayout first = Ui.row(this), second = Ui.row(this);
        first.addView(period("Today", RideHistory.totals(rides, RideHistory.startOfDay(now, zone), Long.MAX_VALUE), Ui.TEAL), Ui.share(this, true));
        first.addView(period("This week", RideHistory.totals(rides, RideHistory.startOfWeek(now, zone), Long.MAX_VALUE), Ui.INK), Ui.share(this, false));
        second.addView(period("This month", RideHistory.totals(rides, RideHistory.startOfMonth(now, zone), Long.MAX_VALUE), Ui.INK), Ui.share(this, true));
        second.addView(period("All time", RideHistory.totals(rides, Long.MIN_VALUE, Long.MAX_VALUE), Ui.INK), Ui.share(this, false));
        totals.addView(first); totals.addView(second, Ui.below(this, 10));
        if (rides.isEmpty()) {
            TextView none = Ui.label(this, "No rides yet. Switch on the scooter and ride: rides record by themselves.", 14, Ui.MUTED);
            none.setPadding(0, Ui.dp(this, 16), 0, 0); totals.addView(none);
        }
        rows.clear();
        String day = null;
        for (RideRecord r : rides) {
            String d = RideHistory.dayLabel(r.startMs, now, zone);
            if (!d.equals(day)) { rows.add(d); day = d; }
            rows.add(r);
        }
        routes.evictAll();
        adapter.notifyDataSetChanged();
        loadProfile(rides);
    }

    /** All rides' scooter frames take a moment to read, so the charts fill in once they have been. */
    private void loadProfile(List<RideRecord> newestFirst) {
        new Thread(() -> {
            RideDatabase own = new RideDatabase(this);
            RidingProfile p;
            List<WarmUp> warmUps = new ArrayList<>();
            try {
                p = own.ridingProfile(Long.MIN_VALUE, Long.MAX_VALUE);
                for (RideRecord r : newestFirst) { WarmUp w = own.warmUp(r); if (w != null) warmUps.add(w); }
            } finally { own.close(); }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                profileCards.removeAllViews();
                LinearLayout time = SpeedDonutView.card(this, p, "Where your riding time goes");
                if (time != null) profileCards.addView(time, Ui.below(this, 12));
                LinearLayout economy = EconomyBarsView.card(this, p, "Fuel economy by speed");
                if (economy != null) profileCards.addView(economy, Ui.below(this, 12));
                LinearLayout engine = WarmUpChartView.card(this, warmUps);
                if (engine != null) profileCards.addView(engine, Ui.below(this, 12));
            });
        }, "JupiterProfile").start();
    }

    private View period(String caption, RideHistory.Totals t, int colour) {
        LinearLayout tile = Ui.tile(this, caption, RideHistory.distance(t.km), Ui.CARD, colour, Ui.MUTED);
        String sub = t.rides == 0 ? "no rides" : t.rides + (t.rides == 1 ? " ride" : " rides") + (t.movingMs > 0 ? " · " + RideHistory.duration(t.movingMs) : "");
        TextView s = Ui.label(this, sub, 12, Ui.MUTED); s.setPadding(0, Ui.dp(this, 2), 0, 0); tile.addView(s);
        return tile;
    }

    private RouteGeometry route(long rideId) {
        RouteGeometry r = routes.get(rideId);
        if (r == null) { r = db.route(rideId); routes.put(rideId, r); }
        return r;
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return rows.get(i) instanceof String ? 0 : 1; }
        @Override public boolean isEnabled(int i) { return rows.get(i) instanceof RideRecord; }

        @Override public View getView(int i, View convert, ViewGroup parent) {
            Object item = rows.get(i);
            if (item instanceof String) {
                TextView t = convert instanceof TextView ? (TextView) convert : Ui.label(HistoryActivity.this, "", 13, Ui.MUTED);
                t.setPadding(0, Ui.dp(HistoryActivity.this, 20), 0, Ui.dp(HistoryActivity.this, 6));
                t.setLetterSpacing(0.08f);
                t.setText(((String) item).toUpperCase(Locale.ROOT));
                return t;
            }
            RideRow row = convert instanceof RideRow ? (RideRow) convert : new RideRow();
            row.bind((RideRecord) item);
            return row;
        }
    };

    /** A ride's card: route thumbnail, times and pace, distance, and a note only when something went wrong. */
    private final class RideRow extends FrameLayout {
        final RouteView thumb = new RouteView(HistoryActivity.this, false);
        final TextView times = Ui.number(HistoryActivity.this, "", 17, Ui.INK), pace = Ui.label(HistoryActivity.this, "", 13, Ui.MUTED),
                note = Ui.label(HistoryActivity.this, "", 12, Ui.AMBER), km = Ui.number(HistoryActivity.this, "", 20, Ui.INK);

        RideRow() {
            super(HistoryActivity.this);
            setPadding(0, Ui.dp(getContext(), 5), 0, Ui.dp(getContext(), 5));
            LinearLayout card = Ui.box(Ui.row(getContext()), Ui.CARD, 22, 12); card.setGravity(Gravity.CENTER_VERTICAL);
            thumb.setInset(8); thumb.setBackground(Ui.rounded(getContext(), Ui.CARD_HI, 16)); thumb.setClipToOutline(true);
            card.addView(thumb, new LinearLayout.LayoutParams(Ui.dp(getContext(), 56), Ui.dp(getContext(), 56)));
            LinearLayout words = Ui.column(getContext()); words.setPadding(Ui.dp(getContext(), 14), 0, Ui.dp(getContext(), 8), 0);
            words.addView(times); pace.setPadding(0, Ui.dp(getContext(), 2), 0, 0); words.addView(pace); words.addView(note);
            card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(km);
            addView(card, new LayoutParams(-1, -2));
        }

        void bind(RideRecord r) {
            thumb.setRoute(route(r.id));
            times.setText(RideHistory.clock(r.startMs, zone) + (r.recording() ? "" : "–" + RideHistory.clock(r.endMs, zone)));
            String moving = r.legacy() ? RideHistory.duration(r.durationMs) : RideHistory.duration(r.movingMs) + " moving";
            pace.setText(String.format(Locale.ROOT, "%s · top %.0f km/h", moving, r.maxSpeedKmh));
            km.setText(RideHistory.distance(r.distanceKm()));
            String problem = problem(r);
            note.setVisibility(problem == null ? GONE : VISIBLE);
            note.setTextColor(r.recording() ? Ui.TEAL : r.legacy() ? Ui.MUTED : Ui.AMBER);
            if (problem != null) note.setText(problem);
        }
    }

    /** What the rider should know about a ride's data, or null when it was recorded cleanly. */
    static String problem(RideRecord r) {
        if (r.recording()) return "Recording now";
        if (r.legacy()) return "Early recording, before moving time was measured";
        if (r.coveragePct != null && r.coveragePct < 5 && r.distanceFromScooter()) return "No GPS: speedometer only";
        if ("partial".equals(r.scooterStatus)) return RideHistory.endReason(r.endReason) + " · scooter data partial";
        if ("interrupted".equals(r.quality)) return "Ended early: " + RideHistory.endReason(r.endReason);
        return null;
    }
}
