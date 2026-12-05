package com.jupiteriq.app;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.List;

/** Turn-by-turn directions in Google Maps, while monitoring records the ride. The scooter's own display is not used yet. */
public class NavigateActivity extends Activity {
    private static final String MAPS_PACKAGE = "com.google.android.apps.maps";
    private EditText destination;
    private TextView monitoring;
    private LinearLayout recent;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        Ui.padForSystemBars(root, Ui.dp(this, 16));
        scroll.addView(root);
        root.addView(Ui.text(this, "NAVIGATE", 25, 0));
        monitoring = Ui.text(this, "", 13, Ui.SECONDARY); monitoring.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6)); root.addView(monitoring);

        destination = new EditText(this); destination.setHint("Where to? Place, address or area");
        destination.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); destination.setImeOptions(EditorInfo.IME_ACTION_GO);
        destination.setOnEditorActionListener((v, action, event) -> { go(destination.getText().toString()); return true; });
        root.addView(destination);
        Button start = new Button(this); start.setText("Start in Google Maps"); start.setOnClickListener(v -> go(destination.getText().toString())); root.addView(start);

        TextView caption = Ui.text(this, "RECENT", 11, Ui.SECONDARY); caption.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 2)); root.addView(caption);
        recent = new LinearLayout(this); recent.setOrientation(LinearLayout.VERTICAL); root.addView(recent);

        root.addView(Ui.text(this, "\nDirections open in Google Maps in two-wheeler mode, with traffic and arrival time. "
                + "Turn arrows on the scooter's own display are being researched and are not sent yet.", 13, Ui.SECONDARY));
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        monitoring.setText(prefs().getBoolean("monitoring", false) ? "Monitoring is on: this ride will be recorded."
                : "Monitoring is off: turn it on from the dashboard to record this ride.");
        showRecent();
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
