package com.jupiteriq.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.time.ZoneId;
import java.util.*;

/**
 * The dashboard in the Mix look. Between rides it is Home: the riding streak, the last seven days, the next odometer
 * milestone and the last ride. While a ride records it switches to Riding: the next turn, the speed arc and the ride's
 * numbers. Problems appear only when there is one, each with what to tap to fix it. Opening the app turns monitoring
 * on; its switch is in More.
 */
public class MainActivity extends ThemedActivity {
    private static final int PERMISSION_REQUEST = 10, ENABLE_BLUETOOTH_REQUEST = 12;
    private final ZoneId zone = ZoneId.systemDefault();
    private TextView chipText, speed, speedSource, turnDistance, turnText, turnEta, turnArrow;
    private TextView rideDistance, rideTime, rideRange, rideTop, rideAverage, rideOdometer, rideRpm, rideThrottle, rideInstant, engineLine;
    /** The scooter's own warnings, from its vehicle-state frame: an engine fault (MIL) code, or a service due. */
    private int engineFault, serviceDue;
    // The odometer milestone, on Home's lime card and on Riding's lime line, both kept live from the scooter.
    private TextView milestoneValue, milestoneLabel, ridingMilestoneValue, ridingMilestoneLabel;
    private View milestoneFill, ridingMilestone;
    private View chipDot, turnCard;
    private LinearLayout warnings, home, riding;
    private GaugeView gauge;
    private LinearLayout screenFrame;
    private Segmented nav;
    private String bleState = "", gpsState = "", warningKey = "";
    private RideRecord latestRide;
    // Home's trip card and week chart redraw in place when the rider picks a period or a day.
    private static final String[] PERIODS = {"Today", "Week", "Month"};
    private int period = 1, selectedDay = 6;
    private List<RideRecord> homeRides = new ArrayList<>();
    private Double homePerKm;
    private LinearLayout tripCard, weekCard;
    private boolean ridingShown, resumed;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            bleState = String.valueOf(intent.getStringExtra("ble_state")); gpsState = String.valueOf(intent.getStringExtra("gps_state"));
            engineFault = intent.getIntExtra("native_engine_fault", 0); serviceDue = intent.getIntExtra("native_service_due", 0);
            String rideState = intent.getStringExtra("ride_state");
            updateChip();
            showRiding("Recording ride".equals(rideState));
            if (ridingShown) updateRiding(intent);
            else {
                float odo = intent.getFloatExtra("native_odometer_km", -1);
                if (odo >= 0) bindMilestone(odo);
            }
            if ("Ride saved".equals(rideState)) {
                loadRides();
                // The moment a ride ends is the one to celebrate it, if the rider is looking.
                if (resumed && latestRide != null && !latestRide.recording())
                    startActivity(new Intent(MainActivity.this, RideSummaryActivity.class).putExtra(RideSummaryActivity.EXTRA_RIDE_ID, latestRide.id));
            }
            updateWarnings();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG); getWindow().setNavigationBarColor(Ui.BG);
        LinearLayout screen = Ui.column(this); screen.setBackgroundColor(Ui.BG);
        Ui.padForSystemBars(screen, Ui.dp(this, 20));

        LinearLayout header = Ui.row(this); header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.number(this, "Jupiter IQ", 20, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout chip = Ui.box(Ui.row(this), Ui.CARD, 999, 0); chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        chipDot = new View(this); chipDot.setBackground(Ui.rounded(this, Ui.MUTED, 4));
        chip.addView(chipDot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
        chipText = Ui.label(this, "", 12, Ui.MUTED); chipText.setPadding(Ui.dp(this, 8), 0, 0, 0); chip.addView(chipText);
        header.addView(chip);
        screen.addView(header);

        LinearLayout content = Ui.column(this);
        warnings = Ui.column(this); content.addView(warnings);
        home = Ui.column(this); content.addView(home);
        riding = buildRiding(); riding.setVisibility(View.GONE); content.addView(riding);
        ScrollView scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = Ui.navBar(this, 0); screenFrame = screen;
        screen.addView(nav, Ui.below(this, 12));
        setContentView(screen);
        // Only on a fresh launch: coming back from More must not undo the switch turned off there.
        if (state == null) turnOnMonitoring();
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") @SuppressWarnings("deprecation")
    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(RideMonitoringService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(stateReceiver, filter);
        Monitoring.resumeAfterMaintenance(this);
        if (isMonitoring() && Monitoring.hasPermissions(this)) startForegroundService(new Intent(this, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START));
        loadRides(); updateChip(); updateWarnings();
        showRiding(latestRide != null && latestRide.recording());
    }

    @Override protected void onResume() { super.onResume(); resumed = true; }

    /** Coming back to Home from another tab: a fresh bar whose highlight slides home from that tab. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int from = intent.getIntExtra(Ui.EXTRA_FROM_TAB, -1);
        if (from < 0) return;
        int at = screenFrame.indexOfChild(nav);
        screenFrame.removeView(nav);
        nav = Ui.navBar(this, 0);
        screenFrame.addView(nav, at, Ui.below(this, 12));
    }
    @Override protected void onPause() { resumed = false; super.onPause(); }
    @Override protected void onStop() { unregisterReceiver(stateReceiver); super.onStop(); }

    // ---- Home

    private void loadRides() {
        RideDatabase db = new RideDatabase(this);
        List<RideRecord> rides; double[] odometer; int[] economyRange; FuelLog.Summary fuel;
        try { rides = db.rideRecords(); odometer = db.latestOdometer(); economyRange = db.economyAndRange(0, Long.MAX_VALUE); fuel = FuelLog.summarise(db.fuelFills()); }
        finally { db.close(); }
        latestRide = rides.isEmpty() ? null : rides.get(0);
        homeRides = rides;
        homePerKm = RidingStats.costPerKm(fuel, economyRange == null ? null : economyRange[0]);
        long now = System.currentTimeMillis();
        home.removeAllViews();

        TextView sub = Ui.label(this, isMonitoring() ? "Switch on the scooter and go. Rides record by themselves." : "Monitoring is off, so rides aren't recorded.", 14, Ui.MUTED);
        sub.setPadding(0, Ui.dp(this, 14), 0, 0); home.addView(sub);

        // The trips themselves lead: distance, trips, time and what they cost.
        tripCard = Ui.box(Ui.column(this), Ui.CARD, 28, 18);
        home.addView(tripCard, Ui.below(this, 12));
        bindTrips();

        int streak = RidingStats.streakDays(rides, now, zone);
        if (streak > 0) home.addView(streakStrip(streak, RidingStats.lastSevenDaysKm(rides, now, zone)[6] > 0), Ui.below(this, 12));

        weekCard = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        home.addView(weekCard, Ui.below(this, 12));
        selectedDay = 6;
        bindWeek();

        Double odometerKm = odometer == null ? null : odometer[0];
        LinearLayout pair = Ui.row(this);
        if (odometerKm != null) pair.addView(milestoneCard(odometerKm), Ui.share(this, true));
        LinearLayout money = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        money.addView(Ui.number(this, economyRange == null ? "Fuel" : economyRange[1] + " km", 26, Ui.INK));
        String moneyLine = (economyRange == null ? "" : "range · " + economyRange[0] + " km/l")
                + (homePerKm == null ? "" : (economyRange == null ? "" : " · ") + String.format(Locale.ROOT, "₹%.1f a km", homePerKm));
        TextView moneyText = Ui.label(this, moneyLine.isEmpty() ? "Log a fill-up to see your running cost" : moneyLine, 14, Ui.MUTED);
        moneyText.setPadding(0, Ui.dp(this, 8), 0, 0); money.addView(moneyText);
        money.setOnClickListener(v -> startActivity(new Intent(this, FuelActivity.class)));
        pair.addView(money, Ui.share(this, odometerKm == null));
        home.addView(pair, Ui.below(this, 12));

        if (latestRide != null) home.addView(lastRideCard(latestRide, now), Ui.below(this, 12));
    }

    /** The trip card for the chosen period: kilometres big, then trips, riding time and fuel cost. */
    private void bindTrips() { bindTrips(-1); }

    /** {@code previous}: the period the rider just left, for the highlight to slide from. */
    private void bindTrips(int previous) {
        tripCard.removeAllViews();
        long now = System.currentTimeMillis();
        tripCard.addView(new Segmented(this, PERIODS, period, Ui.CARD_HI, 36, index -> { int was = period; period = index; bindTrips(was); }).slideFrom(previous));
        long from = period == 0 ? RideHistory.startOfDay(now, zone) : period == 1 ? RideHistory.startOfWeek(now, zone) : RideHistory.startOfMonth(now, zone);
        RideHistory.Totals t = RideHistory.totals(homeRides, from, Long.MAX_VALUE);
        TextView km = Ui.number(this, String.format(Locale.ROOT, t.km < 100 ? "%.1f km" : "%.0f km", t.km), 60, Ui.INK);
        km.setIncludeFontPadding(true); km.setPadding(0, Ui.dp(this, 14), 0, 0); tripCard.addView(km);
        tripCard.addView(Ui.label(this, period == 0 ? "ridden today" : period == 1 ? "ridden this week" : "ridden this month", 14, Ui.MUTED));
        // One row of figures inside the card, split by hairlines: boxes inside the box looked cluttered, a lime block
        // outshouted the kilometres, and a wrapped "1h 23m" stretched every tile.
        LinearLayout stats = Ui.row(this);
        stats.addView(stat(Integer.toString(t.rides), t.rides == 1 ? "trip" : "trips", Ui.INK, false), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(hairline(), new LinearLayout.LayoutParams(Ui.dp(this, 1), -1));
        stats.addView(stat(t.movingMs > 0 ? shortDuration(t.movingMs) : "–", "riding", Ui.INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(hairline(), new LinearLayout.LayoutParams(Ui.dp(this, 1), -1));
        stats.addView(stat(homePerKm == null ? "–" : String.format(Locale.ROOT, "₹%.0f", t.km * homePerKm), "fuel, approx.", Ui.LIME, true), new LinearLayout.LayoutParams(0, -2, 1));
        View rule = hairline();
        tripCard.addView(rule, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)) {{ topMargin = Ui.dp(MainActivity.this, 16); }});
        tripCard.addView(stats, Ui.below(this, 14));
    }

    /** A figure over its label, left-aligned so the first lines up with the kilometres; the others clear their hairline. */
    private View stat(String value, String label, int colour, boolean afterRule) {
        LinearLayout col = Ui.column(this);
        if (afterRule) col.setPadding(Ui.dp(this, 14), 0, 0, 0);
        TextView v = Ui.number(this, value, 24, colour); v.setSingleLine(true); col.addView(v);
        TextView l = Ui.label(this, label, 13, Ui.MUTED); l.setPadding(0, Ui.dp(this, 4), 0, 0); col.addView(l);
        return col;
    }

    private View hairline() { View v = new View(this); v.setBackgroundColor(Ui.CARD_HI); return v; }

    /** The last seven days; tap a day to see its distance and trips. */
    private void bindWeek() {
        weekCard.removeAllViews();
        long now = System.currentTimeMillis();
        double[] km = RidingStats.lastSevenDaysKm(homeRides, now, zone);
        int[] trips = RidingStats.lastSevenDaysTrips(homeRides, now, zone);
        long dayMs = RideHistory.startOfDay(now, zone) - (6 - selectedDay) * 86_400_000L + 43_200_000L;
        LinearLayout head = Ui.row(this); head.setGravity(Gravity.BOTTOM);
        String day = selectedDay == 6 ? "Today" : RideHistory.dayLabel(dayMs, now, zone);
        head.addView(Ui.label(this, day + " · " + trips[selectedDay] + (trips[selectedDay] == 1 ? " trip" : " trips"), 14, Ui.MUTED), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.number(this, String.format(Locale.ROOT, "%.1f km", km[selectedDay]), 26, Ui.INK));
        weekCard.addView(head);
        weekCard.addView(Ui.bars(this, km, RidingStats.lastSevenDayLabels(now, zone), selectedDay, Ui.TEAL, 64, i -> { selectedDay = i; bindWeek(); }), Ui.below(this, 12));
        TextView hint = Ui.label(this, "Last 7 days · tap a day", 12, Ui.MUTED); hint.setPadding(0, Ui.dp(this, 10), 0, 0); weekCard.addView(hint);
    }

    private View streakStrip(int streak, boolean rodeToday) {
        LinearLayout strip = Ui.box(Ui.row(this), Ui.CORAL, 20, 14); strip.setGravity(Gravity.CENTER_VERTICAL);
        TextView count = Ui.number(this, Integer.toString(streak), 30, Ui.ON_CORAL); count.setIncludeFontPadding(true); strip.addView(count);
        TextView words = Ui.label(this, "day riding streak · " + (rodeToday ? "ride tomorrow to make it " + (streak + 1) : "ride today to keep it going"), 14, Ui.ON_CORAL);
        words.setPadding(Ui.dp(this, 12), 0, 0, 0);
        strip.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        return strip;
    }

    private View milestoneCard(double odometerKm) {
        LinearLayout card = Ui.box(Ui.column(this), Ui.LIME, 24, 16);
        milestoneValue = Ui.number(this, "", 26, Ui.ON_LIME); card.addView(milestoneValue);
        milestoneLabel = Ui.label(this, "", 14, Ui.ON_LIME); milestoneLabel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 10)); card.addView(milestoneLabel);
        FrameLayout track = new FrameLayout(this); track.setBackground(Ui.rounded(this, Ui.alpha(Ui.ON_LIME, 0x2E), 4));
        milestoneFill = new View(this); milestoneFill.setBackground(Ui.rounded(this, Ui.ON_LIME, 4));
        track.addView(milestoneFill, new FrameLayout.LayoutParams(0, -1));
        card.addView(track, new LinearLayout.LayoutParams(-1, Ui.dp(this, 8)));
        track.post(() -> bindMilestone(odometerKm));
        return card;
    }

    /** Counts down to the next milestone; the scooter's odometer moves in 0.1 km steps, so this ticks every 100 m. */
    private void bindMilestone(double odometerKm) {
        double next = RidingStats.nextMilestoneKm(odometerKm);
        String to = RidingStats.remaining(next - odometerKm), until = String.format(Locale.ROOT, "until your odometer reads %,.0f km", next);
        if (milestoneValue != null) {
            milestoneValue.setText(to); milestoneLabel.setText(until);
            View track = (View) milestoneFill.getParent();
            milestoneFill.getLayoutParams().width = (int) (track.getWidth() * RidingStats.milestoneProgress(odometerKm)); milestoneFill.requestLayout();
        }
        if (ridingMilestone != null) { ridingMilestone.setVisibility(View.VISIBLE); ridingMilestoneValue.setText(to); ridingMilestoneLabel.setText(until); }
    }

    private View lastRideCard(RideRecord r, long now) {
        LinearLayout card = Ui.box(Ui.row(this), Ui.CARD, 24, 12); card.setGravity(Gravity.CENTER_VERTICAL);
        RouteView mini = new RouteView(this, false); mini.setInset(9);
        RideDatabase db = new RideDatabase(this);
        try { mini.setRoute(db.route(r.id)); } finally { db.close(); }
        mini.setBackground(Ui.rounded(this, Ui.CARD_HI, 16)); mini.setClipToOutline(true);
        card.addView(mini, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        LinearLayout words = Ui.column(this); words.setPadding(Ui.dp(this, 14), 0, 0, 0);
        words.addView(Ui.label(this, (r.recording() ? "Recording · " : "Last ride · ") + RideHistory.dayInSentence(r.startMs, now, zone) + " " + RideHistory.clock(r.startMs, zone), 13, Ui.MUTED));
        words.addView(Ui.number(this, RideHistory.distance(r.distanceKm()) + " in " + clockDuration(r.durationMs), 20, Ui.INK));
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(Ui.label(this, "›", 24, Ui.MUTED));
        card.setOnClickListener(v -> startActivity(new Intent(this, RideSummaryActivity.class).putExtra(RideSummaryActivity.EXTRA_RIDE_ID, r.id)));
        return card;
    }

    // ---- Riding

    private LinearLayout buildRiding() {
        LinearLayout r = Ui.column(this);
        LinearLayout turn = Ui.box(Ui.row(this), Ui.TEAL, 24, 14); turn.setGravity(Gravity.CENTER_VERTICAL);
        turnArrow = Ui.number(this, "↑", 26, Ui.TEAL); turnArrow.setGravity(Gravity.CENTER);
        turnArrow.setBackground(Ui.rounded(this, Ui.ON_TEAL, 16));
        turn.addView(turnArrow, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        LinearLayout turnWords = Ui.column(this); turnWords.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        turnDistance = Ui.number(this, "", 26, Ui.ON_TEAL); turnWords.addView(turnDistance);
        turnText = Ui.label(this, "", 14, Ui.ON_TEAL); turnText.setSingleLine(true); turnText.setEllipsize(android.text.TextUtils.TruncateAt.END); turnWords.addView(turnText);
        turn.addView(turnWords, new LinearLayout.LayoutParams(0, -2, 1));
        turnEta = Ui.label(this, "", 13, Ui.ON_TEAL); turnEta.setGravity(Gravity.END); turn.addView(turnEta);
        turnCard = turn; r.addView(turn, Ui.below(this, 14));

        FrameLayout dial = new FrameLayout(this);
        gauge = new GaugeView(this); dial.addView(gauge, new FrameLayout.LayoutParams(-1, -1));
        // Full width with the text centred inside, so the speed stays centred when it drops from two digits to one
        // (on 7 Dec a wrap-content block kept its old left edge and "1" sat left of the arc's centre).
        LinearLayout middle = Ui.column(this); middle.setGravity(Gravity.CENTER_HORIZONTAL);
        speed = Ui.number(this, "0", 104, Ui.INK); speed.setGravity(Gravity.CENTER); speed.setFontFeatureSettings("tnum");
        middle.addView(speed, new LinearLayout.LayoutParams(-1, -2));
        speedSource = Ui.label(this, "km/h", 14, Ui.MUTED); speedSource.setGravity(Gravity.CENTER);
        middle.addView(speedSource, new LinearLayout.LayoutParams(-1, -2));
        dial.addView(middle, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        r.addView(dial, new LinearLayout.LayoutParams(-1, Ui.dp(this, 296)));

        LinearLayout first = Ui.row(this), second = Ui.row(this);
        rideDistance = addTile(first, "Distance", true); rideTime = addTile(first, "Time", false); rideRange = addTile(first, "Range", false);
        rideTop = addTile(second, "Top km/h", true); rideAverage = addTile(second, "Avg km/h", false); rideOdometer = addTile(second, "Odometer km", false);
        // Coral like the dot on the arc, so the tile explains the dot.
        rideTop.setTextColor(Ui.CORAL);
        LinearLayout third = Ui.row(this);
        rideRpm = addTile(third, "RPM", true); rideThrottle = addTile(third, "Throttle %", false); rideInstant = addTile(third, "km/l now", false);
        r.addView(first, Ui.below(this, 4)); r.addView(second, Ui.below(this, 10)); r.addView(third, Ui.below(this, 10));
        engineLine = Ui.label(this, "", 13, Ui.MUTED); engineLine.setGravity(Gravity.CENTER); engineLine.setPadding(0, Ui.dp(this, 10), 0, 0);
        r.addView(engineLine, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout milestone = Ui.box(Ui.row(this), Ui.LIME, 20, 14); milestone.setGravity(Gravity.CENTER_VERTICAL);
        ridingMilestoneValue = Ui.number(this, "", 22, Ui.ON_LIME); milestone.addView(ridingMilestoneValue);
        ridingMilestoneLabel = Ui.label(this, "", 14, Ui.ON_LIME); ridingMilestoneLabel.setPadding(Ui.dp(this, 10), 0, 0, 0);
        milestone.addView(ridingMilestoneLabel, new LinearLayout.LayoutParams(0, -2, 1));
        milestone.setVisibility(View.GONE); ridingMilestone = milestone;
        r.addView(milestone, Ui.below(this, 10));
        return r;
    }

    private TextView addTile(LinearLayout row, String caption, boolean first) {
        LinearLayout tile = Ui.tile(this, caption, "–", Ui.CARD, Ui.INK, Ui.MUTED);
        row.addView(tile, Ui.share(this, first));
        return (TextView) tile.getChildAt(1);
    }

    private void showRiding(boolean on) {
        if (on == ridingShown) return;
        ridingShown = on;
        riding.setVisibility(on ? View.VISIBLE : View.GONE); home.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    private void updateRiding(Intent i) {
        int scooterSpeed = i.getIntExtra("native_speed_kmh", -1);
        float kmh = scooterSpeed >= 0 ? scooterSpeed : i.getFloatExtra("speed_kmh", 0), top = i.getFloatExtra("max_speed_kmh", 0);
        speed.setText(String.format(Locale.ROOT, "%.0f", kmh));
        speedSource.setText(scooterSpeed >= 0 ? "km/h · speedometer" : "km/h · GPS");
        gauge.setSpeed(kmh, top);
        float scooterKm = i.getFloatExtra("ride_native_km", -1);
        double km = scooterKm >= 0 ? scooterKm : i.getFloatExtra("distance_km", 0);
        rideDistance.setText(String.format(Locale.ROOT, scooterKm >= 0 ? "%.1f km" : "%.2f km", km));
        rideTime.setText(clockDuration(i.getLongExtra("duration_ms", 0)));
        int range = i.getIntExtra("native_range_km", -1);
        rideRange.setText(range >= 0 ? range + " km" : "–");
        rideTop.setText(String.format(Locale.ROOT, "%.1f", top));
        long moving = i.getLongExtra("moving_duration_ms", 0);
        rideAverage.setText(moving >= 60_000L ? String.format(Locale.ROOT, "%.1f", km / (moving / 3_600_000.0)) : "–");
        float odo = i.getFloatExtra("native_odometer_km", -1);
        rideOdometer.setText(odo >= 0 ? String.format(Locale.ROOT, "%.1f", odo) : "–");
        if (odo >= 0) bindMilestone(odo);
        int rpm = i.getIntExtra("native_rpm", -1), instant = i.getIntExtra("native_instant_kmpl", -1);
        float throttle = i.getFloatExtra("native_throttle", -1f), volts = i.getFloatExtra("native_battery_v", -1f);
        int engineC = i.getIntExtra("native_engine_c", Integer.MIN_VALUE), airC = i.getIntExtra("native_intake_c", Integer.MIN_VALUE);
        rideRpm.setText(rpm >= 0 ? String.format(Locale.ROOT, "%,d", rpm) : "–");
        rideThrottle.setText(throttle >= 0 ? String.format(Locale.ROOT, "%.0f", throttle) : "–");
        rideInstant.setText(instant >= 0 ? Integer.toString(instant) : "–");
        StringBuilder health = new StringBuilder();
        if (engineC != Integer.MIN_VALUE) health.append("Engine ").append(engineC).append(" °C");
        if (airC != Integer.MIN_VALUE) health.append(health.length() > 0 ? "  ·  " : "").append("Air ").append(airC).append(" °C");
        if (volts >= 0) health.append(health.length() > 0 ? "  ·  " : "").append(String.format(Locale.ROOT, "Battery %.1f V", volts));
        engineLine.setText(health);
        updateTurn();
    }

    private void updateTurn() {
        ClusterNavigator.Turn t = ClusterNavigator.SHARED.current();
        turnCard.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) return;
        turnArrow.setText(arrow(t.pictogram));
        turnDistance.setText(t.hasDistance ? (t.toTurnM >= 1000 ? String.format(Locale.ROOT, "%.1f km", t.toTurnM / 1000.0) : t.toTurnM + " m") : "Ahead");
        turnText.setText(t.instruction);
        turnEta.setText(t.minutesLeft + " min\n" + String.format(Locale.ROOT, "%.1f km", t.leftM / 1000.0));
    }

    private static String arrow(int pictogram) {
        if (pictogram == ClusterNavigator.LEFT || pictogram == ClusterNavigator.SHARP_LEFT) return "←";
        if (pictogram == ClusterNavigator.SLIGHT_LEFT) return "↖";
        if (pictogram == ClusterNavigator.SLIGHT_RIGHT) return "↗";
        if (pictogram == ClusterNavigator.ROUNDABOUT) return "↻";
        if (pictogram == ClusterNavigator.RIGHT) return "→";
        if (pictogram == ClusterNavigator.U_TURN) return "↶";
        if (pictogram == ClusterNavigator.ARRIVE) return "●";
        return "↑";
    }

    // ---- Chrome: status chip, warnings, tab bar

    private void updateChip() {
        String scooter = isMonitoring() ? DashboardText.scooter(bleState) : "Not recording";
        boolean live = scooter.equals("Scooter connected");
        chipText.setText(live ? (ridingShown ? "Scooter live" : "Scooter on") : scooter.equals("Looking for the scooter") ? "Scooter off" : scooter);
        chipDot.setBackground(Ui.rounded(this, live ? Ui.TEAL : isMonitoring() ? Ui.MUTED : Ui.AMBER, 4));
    }

    /** Shows only what is wrong now, each with the tap that fixes it. Rebuilt only when the set of problems changes. */
    private void updateWarnings() {
        PowerManager power = getSystemService(PowerManager.class);
        boolean btOff = bluetoothOff();
        boolean saver = power != null && power.isPowerSaveMode(), optimised = power != null && !power.isIgnoringBatteryOptimizations(getPackageName());
        boolean noHeartbeat = !prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false);
        boolean backupDue = DashboardText.backupDue(prefs().getLong(DataActivity.PREF_LAST_BACKUP_MS, 0), System.currentTimeMillis()) && latestRide != null;
        boolean monitoringOff = !Monitoring.isOn(this);
        long pausedUntil = Monitoring.pausedUntil(this);
        String key = monitoringOff + "" + btOff + saver + optimised + noHeartbeat + backupDue + pausedUntil + engineFault + "/" + serviceDue;
        if (key.equals(warningKey)) return;
        warningKey = key;
        warnings.removeAllViews();
        if (monitoringOff) warning("Monitoring is off", "Rides are not recorded. Tap to turn it on.", this::turnOnMonitoring);
        if (engineFault != 0) warning("Engine warning from the scooter", "It reports fault code " + engineFault + " (the MIL blink code). Have it checked at a service centre.", () -> {});
        if (serviceDue != 0) warning("Service due", "The scooter's service reminder is on (code " + serviceDue + ").", () -> {});
        if (pausedUntil > 0 && !monitoringOff) {
            // Not a problem, so teal rather than amber.
            LinearLayout w = Ui.box(Ui.column(this), Ui.CARD, 18, 14);
            w.addView(Ui.label(this, "Scooter free for TVS Connect", 15, Ui.TEAL));
            TextView t = Ui.label(this, "Until " + RideHistory.clock(pausedUntil, zone) + ". Rides still record by GPS. Tap to take the scooter back.", 13, Ui.MUTED);
            t.setPadding(0, Ui.dp(this, 2), 0, 0); w.addView(t);
            w.setOnClickListener(v -> { Monitoring.resume(this); warningKey = ""; updateWarnings(); });
            warnings.addView(w, Ui.below(this, 12));
        }
        if (btOff) warning("Bluetooth is off", "No scooter connection, data or turn arrows. Tap to turn it on.", this::requestBluetooth);
        if (saver) warning("Battery saver is on", "It may stop ride recording in the background. Tap to open battery settings.", this::openBatterySettings);
        else if (optimised) warning("Battery optimisation is on", "Android may pause recording in the background. Tap and set Jupiter IQ to Unrestricted.", this::openBatterySettings);
        if (noHeartbeat) warning("Status heartbeat is off", "The scooter sends no speed, odometer or fuel data. Tap to turn it on.",
                () -> startActivity(new Intent(this, BluetoothIntelligenceActivity.class)));
        if (backupDue) warning("No backup in two weeks", "Tap to back up your rides.", () -> startActivity(new Intent(this, DataActivity.class)));
    }

    private void warning(String title, String text, Runnable fix) {
        LinearLayout w = Ui.box(Ui.column(this), Ui.WARN_BG, 18, 14);
        w.addView(Ui.label(this, title, 15, Ui.AMBER));
        TextView t = Ui.label(this, text, 13, Ui.WARN_INK); t.setPadding(0, Ui.dp(this, 2), 0, 0); w.addView(t);
        w.setOnClickListener(v -> fix.run());
        warnings.addView(w, Ui.below(this, 12));
    }

    private void turnOnMonitoring() {
        if (!Monitoring.hasPermissions(this)) { requestNeededPermissions(); return; }
        Monitoring.start(this); updateWarnings(); updateChip();
    }

    private void requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST);
        else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION}, PERMISSION_REQUEST);
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != PERMISSION_REQUEST) return;
        if (Monitoring.hasPermissions(this)) turnOnMonitoring();
        else new AlertDialog.Builder(this).setTitle("Permissions required")
                .setMessage("Bluetooth observation, precise GPS, and foreground notifications are required for reliable ride monitoring. You can grant them in App info.")
                .setPositiveButton("Open App info", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ENABLE_BLUETOOTH_REQUEST) updateWarnings();
    }

    private boolean bluetoothOff() {
        android.bluetooth.BluetoothManager m = getSystemService(android.bluetooth.BluetoothManager.class);
        return m == null || m.getAdapter() == null || !m.getAdapter().isEnabled();
    }

    @SuppressWarnings("deprecation") private void requestBluetooth() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); return; }
        try { startActivityForResult(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE), ENABLE_BLUETOOTH_REQUEST); }
        catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
    }

    private void openBatterySettings() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private boolean isMonitoring() { return Monitoring.isOn(this); }
    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }

    /** "18m", "1h 23m": fits a third-width tile on one line. */
    static String shortDuration(long ms) {
        long min = Math.round(ms / 60_000.0);
        return min < 60 ? min + "m" : (min / 60) + "h " + (min % 60) + "m";
    }

    /** "7:48" under an hour, "1:02:05" above. */
    static String clockDuration(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
