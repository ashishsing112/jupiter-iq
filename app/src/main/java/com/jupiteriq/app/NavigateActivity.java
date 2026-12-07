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
public class NavigateActivity extends Activity {
    private static final String MAPS_PACKAGE = MapsNavigationListener.MAPS_PACKAGE;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText destination;
    private TextView monitoring, arrowsStatus;
    private Button arrows;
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

        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); Ui.card(card);
        LinearLayout.LayoutParams cardSpace = new LinearLayout.LayoutParams(-1, -2); cardSpace.topMargin = Ui.dp(this, 16);
        card.addView(Ui.text(this, "TURN ARROWS ON THE SCOOTER", 11, Ui.SECONDARY));
        arrowsStatus = Ui.text(this, "", 15, 0); arrowsStatus.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4)); card.addView(arrowsStatus);
        arrows = new Button(this); arrows.setOnClickListener(v -> editArrows()); arrows.setBackground(Ui.rounded(this, Ui.CARD_HI, 16)); card.addView(arrows);
        root.addView(card, cardSpace);

        TextView caption = Ui.text(this, "RECENT", 11, Ui.SECONDARY); caption.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 2)); root.addView(caption);
        recent = new LinearLayout(this); recent.setOrientation(LinearLayout.VERTICAL); root.addView(recent);

        root.addView(Ui.text(this, "\nDirections open in Google Maps in two-wheeler mode, with traffic and arrival time. "
                + "Use a specific place or address: a general search such as \"petrol pump\" opens a list in Maps instead of directions.", 13, Ui.SECONDARY));
        setContentView(Ui.screen(this, root, 2));
    }

    @Override protected void onResume() {
        super.onResume();
        monitoring.setText(prefs().getBoolean("monitoring", false) ? "Monitoring is on: this ride will be recorded."
                : "Monitoring is off: turn it on from the dashboard to record this ride.");
        showRecent();
        handler.post(refresh);
    }

    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(refresh); }

    private boolean arrowsOn() { return prefs().getBoolean(BleManager.PREF_CLUSTER_NAVIGATION, false); }

    private void showArrows() {
        boolean on = arrowsOn(), access = MapsNavigationListener.accessGranted(this), heartbeat = prefs().getBoolean(BleManager.PREF_STATUS_HEARTBEAT, false);
        ClusterNavigator.Turn turn = ClusterNavigator.SHARED.current();
        String status;
        if (!on) status = "Off. Google Maps' next turn can be shown on the scooter's display.";
        else if (!access) status = "Waiting for notification access, so Jupiter IQ can read Google Maps' next turn.";
        else if (!heartbeat) status = "Needs the status heartbeat (More → Bluetooth intelligence), which carries the frames to the scooter.";
        else if (turn != null) status = "Sending: " + turn + (prefs().getBoolean("monitoring", false) ? "" : "\nMonitoring is off, so nothing reaches the scooter.");
        else status = "On. Start navigation in Google Maps and the next turn goes to the scooter.";
        arrowsStatus.setText(status);
        arrows.setText(!on ? "Turn on" : !access ? "Allow notification access" : "Turn off");
    }

    private void editArrows() {
        if (arrowsOn() && !MapsNavigationListener.accessGranted(this)) { openAccessSettings(); return; }
        if (arrowsOn()) { prefs().edit().putBoolean(BleManager.PREF_CLUSTER_NAVIGATION, false).apply(); showArrows(); return; }
        new AlertDialog.Builder(this).setTitle("Turn arrows on the scooter")
                .setMessage("While Google Maps navigates, Jupiter IQ reads its turn notification and sends the distance, arrow and first 17 characters "
                        + "of the instruction to the scooter's display once a second, in the same frames TVS Connect uses.\n\n"
                        + "It needs notification access. Jupiter IQ reads only Google Maps' navigation notification and ignores every other notification.\n\n"
                        + "Left, right and arrival arrows match what TVS Connect showed on a test ride. Other turns (straight on, U-turns, roundabouts) use arrows "
                        + "that have not been checked on the scooter yet; the text still says what to do.\n\n"
                        + "Monitoring and the status heartbeat must be on, and TVS Connect should not be navigating at the same time.")
                .setPositiveButton("Turn on", (d, w) -> {
                    prefs().edit().putBoolean(BleManager.PREF_CLUSTER_NAVIGATION, true).apply();
                    if (!MapsNavigationListener.accessGranted(this)) openAccessSettings();
                    showArrows();
                })
                .setNegativeButton("Cancel", null).show();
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

    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }
}
