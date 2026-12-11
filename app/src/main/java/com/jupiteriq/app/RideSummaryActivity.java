package com.jupiteriq.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.time.ZoneId;
import java.util.*;

/**
 * A ride, celebrated: its route, its distance in big type, how it compares with the rest of the day and where it
 * leaves the riding streak. Opens by itself when a ride is saved with the app in view, and from the last ride on Home.
 * The full numbers and the speed chart stay on {@link RideDetailActivity}.
 */
public class RideSummaryActivity extends ThemedActivity {
    static final String EXTRA_RIDE_ID = "ride_id";
    /** Set when the screen is rebuilt after the rider changed the mark, so it can offer to undo it. */
    private static final String EXTRA_JUST_MARKED = "just_marked";
    private static final int MARKED = 1, UNMARKED = 2;
    private static final long UNDO_SHOW_MS = 8_000L;
    /** A ride that ended this recently is announced as just saved. */
    private static final long JUST_SAVED_MS = 15 * 60_000L;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        RideDatabase db = new RideDatabase(this);
        RideRecord r; List<RideRecord> rides; RouteGeometry route; int[] economyRange; FuelLog.Summary fuel;
        try {
            r = db.rideRecord(getIntent().getLongExtra(EXTRA_RIDE_ID, -1));
            rides = db.rideRecords();
            route = r == null ? null : db.route(r.id);
            economyRange = r == null ? null : db.economyAndRange(0, r.endMs);
            fuel = FuelLog.summarise(db.fuelFills());
        } finally { db.close(); }
        if (r == null) { finish(); return; }

        ZoneId zone = ZoneId.systemDefault();
        long now = System.currentTimeMillis();
        getWindow().setStatusBarColor(Ui.BG); getWindow().setNavigationBarColor(Ui.BG);
        LinearLayout screen = Ui.column(this); screen.setBackgroundColor(Ui.BG);
        Ui.padForSystemBars(screen, Ui.dp(this, 20));
        LinearLayout content = Ui.column(this);

        int day = RidingStats.streakOn(rides, r.startMs, zone);
        boolean justSaved = !r.recording() && now - r.endMs < JUST_SAVED_MS;
        LinearLayout head = Ui.row(this); head.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.label(this, r.walk ? "Not a ride" : (justSaved ? "Ride saved" : r.recording() ? "Recording" : "Ride") + (day > 0 ? " · day " + day : ""), 13, r.walk ? Ui.INK : Ui.ON_CORAL);
        badge.setTypeface(Ui.NUMBERS); Ui.box(badge, r.walk ? Ui.CARD_HI : Ui.CORAL, 999, 0); badge.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        head.addView(badge);
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        head.addView(Ui.label(this, RideHistory.dayLabel(r.startMs, now, zone) + " " + RideHistory.clock(r.startMs, zone), 14, Ui.MUTED));
        content.addView(head);

        RouteView map = new RouteView(this, false); map.setInset(24); map.setMap(MapTiles.enabled(this)); map.setRoute(route);
        map.setBackground(Ui.rounded(this, Ui.CARD, 28)); map.setClipToOutline(true);
        content.addView(map, new LinearLayout.LayoutParams(-1, Ui.dp(this, 260)) {{ topMargin = Ui.dp(RideSummaryActivity.this, 16); }});

        String headline = r.distanceFromScooter() || r.distanceKm() >= 10 ? "%.1f km" : "%.2f km";
        TextView big = Ui.number(this, String.format(Locale.ROOT, headline, r.distanceKm()), 72, Ui.INK); big.setLetterSpacing(-0.02f);
        big.setPadding(0, Ui.dp(this, 18), 0, 0); content.addView(big);
        List<RideRecord> sameDay = sameDay(rides, r, zone);
        boolean longest = sameDay.size() > 1;
        for (RideRecord o : sameDay) if (o.distanceKm() > r.distanceKm()) longest = false;
        TextView sub = Ui.label(this, "in " + spoken(r.durationMs) + (longest ? " · your longest ride " + RideHistory.dayInSentence(r.startMs, now, zone) : ""), 16, Ui.MUTED);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0); content.addView(sub);

        Double perKm = RidingStats.costPerKm(fuel, economyRange == null ? null : economyRange[0]);
        Double average = r.movingAverageKmh();
        LinearLayout tiles = Ui.row(this);
        tiles.addView(Ui.tile(this, "Top km/h", String.format(Locale.ROOT, "%.1f", r.maxSpeedKmh), Ui.CARD, Ui.CORAL, Ui.MUTED), Ui.share(this, true));
        tiles.addView(Ui.tile(this, "Avg km/h", average == null ? "–" : String.format(Locale.ROOT, "%.1f", average), Ui.CARD, Ui.INK, Ui.MUTED), Ui.share(this, false));
        tiles.addView(Ui.tile(this, "Fuel", perKm == null || r.walk ? "–" : String.format(Locale.ROOT, "≈ ₹%.0f", r.distanceKm() * perKm), Ui.LIME, Ui.ON_LIME, Ui.ON_LIME), Ui.share(this, false));
        content.addView(tiles, Ui.below(this, 16));

        Double passed = RidingStats.milestonePassed(r.odometerStartKm, r.odometerEndKm);
        if (passed != null) {
            LinearLayout milestone = Ui.box(Ui.column(this), Ui.LIME, 24, 16);
            milestone.addView(Ui.number(this, String.format(Locale.ROOT, "You passed %,.0f km!", passed), 24, Ui.ON_LIME));
            TextView t = Ui.label(this, String.format(Locale.ROOT, "Your odometer rolled past %,.0f km on this ride. Next up: %,.0f km.", passed, passed + RidingStats.MILESTONE_STEP_KM), 14, Ui.ON_LIME);
            t.setPadding(0, Ui.dp(this, 4), 0, 0); milestone.addView(t);
            content.addView(milestone, Ui.below(this, 12));
        }
        if (sameDay.size() > 1) content.addView(dayCard(sameDay, r, now, zone), Ui.below(this, 12));

        TextView details = Ui.label(this, "Ride details  ›", 14, Ui.TEAL);
        details.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4));
        details.setOnClickListener(v -> startActivity(new Intent(this, RideDetailActivity.class).putExtra(RideDetailActivity.EXTRA_RIDE_ID, r.id)));
        content.addView(details);
        if (!r.recording()) content.addView(walkToggle(r));

        ScrollView scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout buttons = Ui.row(this);
        TextView share = pill("Share ride", Ui.TEAL, Ui.ON_TEAL);
        share.setOnClickListener(v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, shareText(r, day)), "Share ride")));
        TextView done = pill("Done", Ui.CARD, Ui.INK); done.setOnClickListener(v -> finish());
        buttons.addView(share, Ui.share(this, true)); buttons.addView(done, Ui.share(this, false));
        int justMarked = getIntent().getIntExtra(EXTRA_JUST_MARKED, 0);
        if (justMarked != 0) {
            getIntent().removeExtra(EXTRA_JUST_MARKED);
            screen.addView(undoBar(r.id, justMarked == MARKED), Ui.below(this, 12));
        }
        screen.addView(buttons, new LinearLayout.LayoutParams(-1, Ui.dp(this, 54)) {{ topMargin = Ui.dp(RideSummaryActivity.this, 12); }});
        setContentView(screen);

        // The headline counts up once, like a trip meter rolling over.
        android.animation.ValueAnimator roll = android.animation.ValueAnimator.ofFloat(0f, (float) r.distanceKm()).setDuration(700);
        roll.setInterpolator(new android.view.animation.DecelerateInterpolator());
        roll.addUpdateListener(a -> big.setText(String.format(Locale.ROOT, headline, (float) a.getAnimatedValue())));
        roll.start();
    }

    /**
     * Without the scooter a walk can still look like a ride to GPS (two did on 11 Dec 2026), so the rider can mark any
     * ride as not a ride: it stays in the Rides list, greyed, and leaves totals, stats and streaks. A tap by mistake is
     * undone from the bar that appears straight after, or later with "Count it as a ride". Stored as
     * {@code rides.walk}, the name it had in v0.31.0.
     */
    private View walkToggle(RideRecord r) {
        LinearLayout box = Ui.column(this); box.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        if (r.walk) {
            box.addView(Ui.label(this, "Marked as not a ride, so it's left out of totals, stats and streaks.", 14, Ui.MUTED));
            TextView back = Ui.label(this, "Count it as a ride", 14, Ui.TEAL); back.setPadding(0, Ui.dp(this, 6), 0, 0);
            back.setOnClickListener(v -> setNotARide(r.id, false));
            box.addView(back);
        } else {
            TextView mark = Ui.label(this, "Mark as not a ride", 14, Ui.TEAL);
            mark.setOnClickListener(v -> setNotARide(r.id, true));
            box.addView(mark);
        }
        return box;
    }

    /** Changes the mark, then rebuilds the screen with an Undo bar for the change just made. */
    private void setNotARide(long rideId, boolean notARide) {
        RideDatabase db = new RideDatabase(this);
        try { db.setWalk(rideId, notARide); } finally { db.close(); }
        getIntent().putExtra(EXTRA_JUST_MARKED, notARide ? MARKED : UNMARKED);
        recreate();
    }

    /** "Marked as not a ride · Undo" just above the buttons, gone after a few seconds. Undo puts the mark back as it was. */
    private View undoBar(long rideId, boolean nowNotARide) {
        LinearLayout bar = Ui.box(Ui.row(this), Ui.CARD_HI, 18, 0); bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        bar.addView(Ui.label(this, nowNotARide ? "Marked as not a ride" : "Counted as a ride again", 14, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        TextView undo = Ui.label(this, "Undo", 15, Ui.TEAL); undo.setTypeface(Ui.NUMBERS);
        undo.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        undo.setOnClickListener(v -> setNotARide(rideId, !nowNotARide));
        bar.addView(undo);
        bar.postDelayed(() -> bar.animate().alpha(0f).setDuration(300).withEndAction(() -> bar.setVisibility(View.GONE)), UNDO_SHOW_MS);
        return bar;
    }

    private View dayCard(List<RideRecord> sameDay, RideRecord r, long now, ZoneId zone) {
        LinearLayout card = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        LinearLayout head = Ui.row(this); head.setGravity(Gravity.BOTTOM);
        double km = 0; for (RideRecord o : sameDay) km += o.distanceKm();
        head.addView(Ui.label(this, RideHistory.dayLabel(r.startMs, now, zone).equals("Today") ? "Today so far" : RideHistory.dayLabel(r.startMs, now, zone), 13, Ui.MUTED), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.number(this, RideHistory.distance(km) + " · " + sameDay.size() + " rides", 20, Ui.INK));
        card.addView(head);
        // Oldest first, so the day reads left to right; the last eight rides at most.
        List<RideRecord> shown = new ArrayList<>(sameDay.subList(0, Math.min(8, sameDay.size())));
        Collections.reverse(shown);
        double[] values = new double[shown.size()]; String[] labels = new String[shown.size()]; int highlight = -1;
        for (int i = 0; i < shown.size(); i++) {
            values[i] = shown.get(i).distanceKm(); labels[i] = RideHistory.clock(shown.get(i).startMs, zone);
            if (shown.get(i).id == r.id) highlight = i;
        }
        // Tap another ride of the day to see it here instead.
        card.addView(Ui.bars(this, values, labels, highlight, Ui.TEAL, 38, i -> {
            if (shown.get(i).id == r.id) return;
            startActivity(new Intent(this, RideSummaryActivity.class).putExtra(EXTRA_RIDE_ID, shown.get(i).id));
            finish();
            overridePendingTransition(0, 0);
        }), Ui.below(this, 10));
        TextView hint = Ui.label(this, "Tap a ride to open it", 12, Ui.MUTED); hint.setPadding(0, Ui.dp(this, 8), 0, 0); card.addView(hint);
        return card;
    }

    private TextView pill(String text, int background, int foreground) {
        TextView t = Ui.label(this, text, 16, foreground); t.setTypeface(Ui.NUMBERS); t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.rounded(this, background, 999));
        return t;
    }

    /** Rides on the same day as {@code r}, newest first as the database lists them. */
    private static List<RideRecord> sameDay(List<RideRecord> rides, RideRecord r, ZoneId zone) {
        List<RideRecord> out = new ArrayList<>();
        long from = RideHistory.startOfDay(r.startMs, zone), to = from + 86_400_000L;
        for (RideRecord o : rides) if (o.startMs >= from && o.startMs < to) out.add(o);
        return out;
    }

    /** "7 min 48 s", "1 h 05 min". */
    static String spoken(long ms) {
        long s = ms / 1000;
        if (s >= 3600) return String.format(Locale.ROOT, "%d h %02d min", s / 3600, (s / 60) % 60);
        return s >= 60 ? String.format(Locale.ROOT, "%d min %d s", s / 60, s % 60) : s + " s";
    }

    /** Distance, time and streak only: nothing about where the ride went. */
    static String shareText(RideRecord r, int streakDay) {
        return String.format(Locale.ROOT, "Rode %s in %s · top %.0f km/h", RideHistory.distance(r.distanceKm()), spoken(r.durationMs), r.maxSpeedKmh)
                + (streakDay > 1 ? " · day " + streakDay + " of my riding streak" : "") + " · Jupiter IQ";
    }
}
