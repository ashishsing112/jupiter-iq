package com.jupiteriq.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowInsetsController;

/**
 * Every screen's base. Before a screen builds its views it picks the light or dark palette (the rider's choice in
 * Settings, or the phone's setting), the matching window theme for dialogs and buttons, and dark or light status-bar
 * icons. A screen left in the background when the choice changes rebuilds itself when it comes back.
 */
abstract class ThemedActivity extends Activity {
    private boolean builtDark;

    @Override protected void onCreate(Bundle state) {
        Ui.applyTheme(this);
        builtDark = Ui.dark;
        setTheme(builtDark ? R.style.JupiterIQ : R.style.JupiterIQ_Light);
        super.onCreate(state);
        getWindow().getDecorView().setBackgroundColor(Ui.BG);
        WindowInsetsController bars = getWindow().getInsetsController();
        int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (bars != null) bars.setSystemBarsAppearance(builtDark ? 0 : lightBars, lightBars);
    }

    @Override protected void onResume() {
        super.onResume();
        if (Ui.wantsDark(this) != builtDark) recreate();
    }
}
