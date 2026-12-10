package com.jupiteriq.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.*;

/** The tools a rider rarely needs, from More: picking the scooter, the Bluetooth research screen and the Trip A check. */
public class AdvancedActivity extends ThemedActivity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        root.addView(Ui.title(this, "Advanced"));
        root.addView(Ui.navRow(this, "Choose scooter", Ui.detail(this, "Which Jupiter to connect to"), true,
                () -> startActivity(new Intent(this, ScooterPickerActivity.class))), Ui.below(this, 16));
        root.addView(Ui.navRow(this, "Bluetooth intelligence", Ui.detail(this, "Connection, status heartbeat and the raw packet log"), true,
                () -> startActivity(new Intent(this, BluetoothIntelligenceActivity.class))), Ui.below(this, 10));
        root.addView(Ui.navRow(this, "Trip A distance check", Ui.detail(this, "Compare the dashboard's Trip A with recorded rides"), true,
                () -> startActivity(new Intent(this, OdometerActivity.class))), Ui.below(this, 10));
        setContentView(Ui.screen(this, root, -1));
    }
}
