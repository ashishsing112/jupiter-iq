package com.jupiteriq.app;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

/** From More: appearance, then how Jupiter IQ records (monitoring, GPS, where speed comes from, maps) and Android's battery rules. Tap a row to change it. */
public class SettingsActivity extends ThemedActivity {
    private TextView appearance, monitoring, gpsMode, speedSource, maps;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "Settings"));
        appearance = Ui.detail(this, ""); monitoring = Ui.detail(this, ""); gpsMode = Ui.detail(this, ""); speedSource = Ui.detail(this, ""); maps = Ui.detail(this, "");
        root.addView(Ui.navRow(this, "Appearance", appearance, false, this::chooseAppearance), Ui.below(this, 16));
        root.addView(Ui.navRow(this, "Monitoring", monitoring, false, this::toggleMonitoring), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "GPS", gpsMode, false, () -> flip(RideMonitoringService.PREF_GPS_WITH_SCOOTER)), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Speed", speedSource, false, () -> flip(RideMonitoringService.PREF_SCOOTER_SPEED)), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Maps under routes", maps, false, () -> flip(MapTiles.PREF_MAPS)), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Battery and background", Ui.detail(this, "Let Jupiter IQ run unrestricted, so Android doesn't stop it mid-ride"), true,
                this::openBatterySettings), Ui.below(this, 10));
        setContentView(Ui.screen(this, root, -1));
    }

    @Override protected void onResume() { super.onResume(); updateLabels(); }

    private void updateLabels() {
        int theme = Ui.themeChoice(this);
        appearance.setText(theme == Ui.THEME_SYSTEM ? "System: follows the phone, " + (Ui.dark ? "dark" : "light") + " now" : Ui.THEME_NAMES[theme]);
        monitoring.setText(Monitoring.isOn(this) ? "On: rides record by themselves" : "Off until Jupiter IQ is next opened");
        gpsMode.setText(prefs().getBoolean(RideMonitoringService.PREF_GPS_WITH_SCOOTER, true) ? "Only while the scooter is on" : "Always on while monitoring");
        speedSource.setText(prefs().getBoolean(RideMonitoringService.PREF_SCOOTER_SPEED, true) ? "Scooter speedometer (GPS if not connected)" : "GPS (speedometer while GPS drops out)");
        maps.setText(MapTiles.enabled(this) ? "OpenStreetMap (online)" : "Off: routes only, nothing online");
    }

    /** Light, dark, or the phone's setting. The screen rebuilds at once; the others rebuild as they come back. */
    private void chooseAppearance() {
        new AlertDialog.Builder(this).setTitle("Appearance")
                .setSingleChoiceItems(Ui.THEME_NAMES, Ui.themeChoice(this), (d, which) -> {
                    prefs().edit().putInt(Ui.PREF_THEME, which).apply();
                    d.dismiss();
                    if (Ui.wantsDark(this) != Ui.dark) recreate(); else updateLabels();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void toggleMonitoring() {
        if (Monitoring.isOn(this)) Monitoring.stop(this);
        else if (Monitoring.hasPermissions(this)) Monitoring.start(this);
        else message("Permissions needed", "Monitoring needs Bluetooth, precise location and notifications. Open Jupiter IQ from its icon to grant them.");
        updateLabels();
    }

    private void flip(String key) { prefs().edit().putBoolean(key, !prefs().getBoolean(key, true)).apply(); updateLabels(); }

    private void openBatterySettings() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private SharedPreferences prefs() { return getSharedPreferences("jupiter", MODE_PRIVATE); }
    private void message(String title, String body) { new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK", null).show(); }
}
