package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.List;

/** Turn-by-turn directions in Google Maps, while monitoring records the ride, with optional turn arrows on the scooter's cluster. */
public class NavigateActivity extends ThemedActivity {
    private static final String MAPS_PACKAGE = MapsNavigationListener.MAPS_PACKAGE;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText destination;
    private TextView monitoring, arrowsStatus;
    private Switch arrowsSwitch;
    /** What tapping the status line fixes, or null when nothing needs fixing. */
    private Runnable arrowsFix;
    private LinearLayout recent;
    private final Runnable refresh = new Runnable() { @Override public void run() { showArrows(); handler.postDelayed(this, 1_000L); } };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.title(this, "Navigate"));
        monitoring = Ui.text(this, "", 13, Ui.SECONDARY); monitoring.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6)); root.addView(monitoring);

        destination = new EditText(this); destination.setHint("Where to? Place, address or area");
        destination.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); destination.setImeOptions(EditorInfo.IME_ACTION_GO);
        destination.setOnEditorActionListener((v, action, event) -> { go(destination.getText().toString()); return true; });
        root.addView(destination);
        Button start = new Button(this); start.setText("Start in Google Maps"); start.setBackground(Ui.rounded(this, Ui.TEAL, 18)); start.setTextColor(Ui.ON_TEAL); start.setTypeface(Ui.NUMBERS); start.setOnClickListener(v -> go(destination.getText().toString())); root.addView(start);

        LinearLayout card = Ui.box(Ui.column(this), Ui.CARD, 24, 16);
        LinearLayout top = Ui.row(this); top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        top.addView(Ui.number(this, "Turn arrows on the scooter", 17, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        arrowsSwitch = new Switch(this); arrowsSwitch.setOnCheckedChangeListener((b, checked) -> setArrows(checked));
        top.addView(arrowsSwitch);
        card.addView(top);
        TextView what = Ui.label(this, "The next turn from Google Maps shows on your Jupiter's display.", 14, Ui.MUTED);
        what.setPadding(0, Ui.dp(this, 4), 0, 0); card.addView(what);
        arrowsStatus = Ui.label(this, "", 14, Ui.TEAL); arrowsStatus.setPadding(0, Ui.dp(this, 12), 0, 0);
        arrowsStatus.setOnClickListener(v -> { if (arrowsFix != null) arrowsFix.run(); });
        card.addView(arrowsStatus);
        TextView how = Ui.label(this, "How it works  ›", 13, Ui.MUTED); how.setPadding(0, Ui.dp(this, 12), 0, 0);
        how.setOnClickListener(v -> explainArrows()); card.addView(how);
        root.addView(card, Ui.below(this, 16));

        TextView caption = Ui.text(this, "RECENT", 11, Ui.SECONDARY); caption.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 2)); root.addView(caption);
        recent = new LinearLayout(this); recent.setOrientation(LinearLayout.VERTICAL); root.addView(recent);

        root.addView(Ui.text(this, "\nDirections open in Google Maps in two-wheeler mode, with traffic and arrival time. "
                + "Use a specific place or address: a general search such as \"petrol pump\" opens a list in Maps instead of directions.", 13, Ui.SECONDARY));
        setContentView(Ui.screen(this, root, 3));
    }

    @Override protected void onResume() {
        super.onResume();
        monitoring.setText(prefs().getBoolean("monitoring", false) ? "Monitoring is on: this ride will be recorded."
                : "Monitoring is off: turn it on in More to record this ride.");
        showRecent();
        handler.post(refresh);
    }

    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(refresh); }

    private boolean arrowsOn() { return prefs().getBoolean(BleManager.PREF_CLUSTER_NAVIGATION, false); }

    private void showArrows() {
        boolean on = arrowsOn(), access = MapsNavigationListener.accessGranted(this), heartbeat = prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false);
        if (arrowsSwitch.isChecked() != on) { arrowsSwitch.setOnCheckedChangeListener(null); arrowsSwitch.setChecked(on); arrowsSwitch.setOnCheckedChangeListener((b, c) -> setArrows(c)); }
        ClusterNavigator.Turn turn = ClusterNavigator.SHARED.current();
        String status; arrowsFix = null; boolean problem = true;
        if (!on) { status = ""; problem = false; }
        else if (!access) { status = "Needs notification access to read Google Maps. Tap to allow."; arrowsFix = this::openAccessSettings; }
        else if (!heartbeat) { status = "Needs the status heartbeat, which carries the arrows. Tap to turn it on."; arrowsFix = () -> startActivity(new Intent(this, BluetoothIntelligenceActivity.class)); }
        else if (bluetoothOff()) { status = "Bluetooth is off, so the arrows can't reach the scooter. Tap to turn it on."; arrowsFix = () -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
        else if (!prefs().getBoolean("monitoring", false)) { status = "Monitoring is off, so nothing reaches the scooter. Tap to turn it on."; arrowsFix = () -> { Monitoring.start(this); showArrows(); }; }
        else if (turn != null) { status = "● Showing now: " + turn; problem = false; }
        else { status = "● Ready. Start navigating in Google Maps."; problem = false; }
        arrowsStatus.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
        arrowsStatus.setText(status);
        arrowsStatus.setTextColor(problem ? Ui.AMBER : Ui.TEAL);
    }

    private void setArrows(boolean on) {
        prefs().edit().putBoolean(BleManager.PREF_CLUSTER_NAVIGATION, on).apply();
        // Android lets an app read notifications only after the rider allows it on a settings screen, so say why first.
        if (on && !MapsNavigationListener.accessGranted(this))
            new AlertDialog.Builder(this).setTitle("Allow notification access")
                    .setMessage("Jupiter IQ reads the next turn from Google Maps' navigation notification. On the next screen, allow notification access for Jupiter IQ. "
                            + "It reads only Google Maps' navigation notification and ignores every other one.")
                    .setPositiveButton("Continue", (d, w) -> openAccessSettings()).setNegativeButton("Not now", null).show();
        showArrows();
    }

    private void explainArrows() {
        new AlertDialog.Builder(this).setTitle("Turn arrows on the scooter")
                .setMessage("While Google Maps navigates, Jupiter IQ sends the next turn to your Jupiter's display once a second: the arrow, the distance, "
                        + "and the start of the instruction.\n\nIt works however you start navigation, from here or in Google Maps itself. "
                        + "The scooter needs to be on and connected.\n\nLeft, right and arrival arrows have been checked on the scooter. Straight on, "
                        + "U-turns and roundabouts use arrows not yet seen on the display; the text still says what to do.\n\n"
                        + "Turn this off if you would rather not have arrows on the scooter, or if TVS Connect is navigating instead.")
                .setPositiveButton("OK", null).show();
    }

    private void openAccessSettings() {
        Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, MapsNavigationListener.class).flattenToString());
        try { startActivity(detail); }
        catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
    }

    private void showRecent() {
        recent.removeAllViews();
        List<String> list = Destinations.decode(prefs().getString(Destinations.PREF_RECENT, null));
        if (list.isEmpty()) recent.addView(Ui.text(this, "Destinations you navigate to appear here.", 14, Ui.SECONDARY));
        for (String d : list) {
            TextView row = Ui.text(this, d + "  ›", 16, 0);
            int pad = Ui.dp(this, 12); row.setPadding(0, pad, 0, pad);
            row.setOnClickListener(v -> go(d));
            recent.addView(row);
        }
    }

    private void go(String where) {
        if (where.trim().isEmpty()) { destination.setError("Enter where you are going"); return; }
        prefs().edit().putString(Destinations.PREF_RECENT, Destinations.encode(Destinations.remember(
                Destinations.decode(prefs().getString(Destinations.PREF_RECENT, null)), where))).apply();
        Intent maps = new Intent(Intent.ACTION_VIEW, Uri.parse(Destinations.navigationUri(where))).setPackage(MAPS_PACKAGE);
        try { startActivity(maps); }
        catch (ActivityNotFoundException e) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Destinations.searchUri(where)))); }
            catch (ActivityNotFoundException none) { Toast.makeText(this, "No maps app is installed", Toast.LENGTH_LONG).show(); }
        }
        showRecent();
    }

    private boolean bluetoothOff() {
        android.bluetooth.BluetoothManager m = getSystemService(android.bluetooth.BluetoothManager.class);
        return m == null || m.getAdapter() == null || !m.getAdapter().isEnabled();
    }

    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }
}
