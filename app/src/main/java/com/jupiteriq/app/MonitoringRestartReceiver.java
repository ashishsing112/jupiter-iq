package com.jupiteriq.app;

import android.content.*;

/**
 * Turns monitoring back on after the phone restarts or the app is updated, if it was on before. Until 18 Dec 2026
 * monitoring waited for the app to be opened, and rides after a restart went unrecorded. The Stop switch in Settings
 * still keeps it off: it clears the "monitoring" setting, which a restart leaves as it was.
 */
public final class MonitoringRestartReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        if (Monitoring.resumeAfterMaintenance(c)) return;
        if (!Monitoring.isOn(c) || !Monitoring.hasPermissions(c)) return;
        try {
            c.startForegroundService(new Intent(c, RideMonitoringService.class).setAction(RideMonitoringService.ACTION_START)
                    .putExtra(RideMonitoringService.EXTRA_STARTED_BY, Intent.ACTION_BOOT_COMPLETED.equals(action) ? "boot" : "app_update"));
        } catch (RuntimeException refused) {
            RideDatabase db = new RideDatabase(c);
            try { db.addDiagnostic(null, "MONITORING_RESTART_REFUSED", "trigger=" + action + " error=" + refused.getClass().getSimpleName()); }
            finally { db.close(); }
        }
    }
}
