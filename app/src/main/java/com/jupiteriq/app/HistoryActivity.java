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

/** Rides grouped by day under totals for today, this week, this month and all time. Tap a ride for its route. */
public class HistoryActivity extends Activity {
    private RideDatabase db;
    private ListView list;
    private LinearLayout totals;
    private final List<Object> rows = new ArrayList<>();
    private final LruCache<Long, RouteGeometry> routes = new LruCache<>(60);
    private final ZoneId zone = ZoneId.systemDefault();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        db = new RideDatabase(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        Ui.padForSystemBars(root, Ui.dp(this, 16));
        root.addView(Ui.text(this, "RIDE HISTORY", 25, 0));
        list = new ListView(this); list.setDividerHeight(0);
        totals = new LinearLayout(this); totals.setOrientation(LinearLayout.VERTICAL); totals.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        list.addHeaderView(totals, null, false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof RideRecord) startActivity(new Intent(this, RideDetailActivity.class).putExtra(RideDetailActivity.EXTRA_RIDE_ID, ((RideRecord) item).id));
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); reload(); }

    @Override protected void onDestroy() { db.close(); super.onDestroy(); }

    private void reload() {
        List<RideRecord> rides = db.rideRecords();
        long now = System.currentTimeMillis();
        totals.removeAllViews();
        Ui.statGrid(totals,
                period("TODAY", RideHistory.totals(rides, RideHistory.startOfDay(now, zone), Long.MAX_VALUE)),
                period("THIS WEEK", RideHistory.totals(rides, RideHistory.startOfWeek(now, zone), Long.MAX_VALUE)),
                period("THIS MONTH", RideHistory.totals(rides, RideHistory.startOfMonth(now, zone), Long.MAX_VALUE)),
                period("ALL TIME", RideHistory.totals(rides, Long.MIN_VALUE, Long.MAX_VALUE)));
        if (rides.isEmpty()) totals.addView(Ui.text(this, "No rides yet. Leave monitoring on: rides start by themselves when you ride off.", 14, Ui.SECONDARY));
        rows.clear();
        String day = null;
        for (RideRecord r : rides) {
            String d = RideHistory.dayLabel(r.startMs, now, zone);
            if (!d.equals(day)) { rows.add(d); day = d; }
            rows.add(r);
        }
        routes.evictAll();
        adapter.notifyDataSetChanged();
    }

    private View period(String caption, RideHistory.Totals t) {
        String sub = t.rides == 0 ? "no rides" : t.rides + (t.rides == 1 ? " ride" : " rides") + (t.movingMs > 0 ? "  •  " + RideHistory.duration(t.movingMs) : "");
        LinearLayout box = Ui.stat(this, caption, RideHistory.distance(t.km));
        box.addView(Ui.text(this, sub, 12, Ui.SECONDARY));
        return box;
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
                TextView t = convert instanceof TextView ? (TextView) convert : Ui.text(HistoryActivity.this, "", 13, Ui.SECONDARY);
                t.setPadding(0, Ui.dp(HistoryActivity.this, 16), 0, Ui.dp(HistoryActivity.this, 4));
                t.setText(((String) item).toUpperCase(Locale.ROOT));
                return t;
            }
            RideRow row = convert instanceof RideRow ? (RideRow) convert : new RideRow();
            row.bind((RideRecord) item);
            return row;
        }
    };

    /** A route thumbnail beside the ride's times, distance and how it ended. */
    private final class RideRow extends LinearLayout {
        final RouteView thumb = new RouteView(HistoryActivity.this, false);
        final TextView times = Ui.text(HistoryActivity.this, "", 17, 0), numbers = Ui.text(HistoryActivity.this, "", 14, 0),
                detail = Ui.text(HistoryActivity.this, "", 12, Ui.SECONDARY);

        RideRow() {
            super(HistoryActivity.this);
            setOrientation(HORIZONTAL); setGravity(Gravity.CENTER_VERTICAL);
            int pad = Ui.dp(getContext(), 6); setPadding(0, pad, 0, pad);
            int size = Ui.dp(getContext(), 76);
            addView(thumb, new LayoutParams(size, size));
            LinearLayout text = new LinearLayout(getContext()); text.setOrientation(VERTICAL); text.setPadding(Ui.dp(getContext(), 14), 0, 0, 0);
            text.addView(times); text.addView(numbers); text.addView(detail);
            addView(text, new LayoutParams(0, -2, 1));
        }

        void bind(RideRecord r) {
            thumb.setRoute(route(r.id));
            times.setText(RideHistory.clock(r.startMs, zone) + (r.recording() ? "  •  recording now" : " – " + RideHistory.clock(r.endMs, zone)));
            String moving = r.legacy() ? RideHistory.duration(r.durationMs) : RideHistory.duration(r.movingMs) + " moving";
            numbers.setText(String.format(Locale.ROOT, "%s  •  %s  •  max %.0f km/h", RideHistory.distance(r.distanceKm()), moving, r.maxSpeedKmh));
            String source = r.distanceFromScooter() ? "odometer" : "GPS";
            detail.setText(r.recording() ? "Distance so far by " + source
                    : r.legacy() ? "Early recording, before moving time was measured"
                    : RideHistory.endReason(r.endReason) + "  •  " + source + ("partial".equals(r.scooterStatus) ? "  •  scooter data partial" : ""));
        }
    }
}
