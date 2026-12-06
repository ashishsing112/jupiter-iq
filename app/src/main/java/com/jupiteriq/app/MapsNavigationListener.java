package com.jupiteriq.app;

import android.app.Notification;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.*;
import java.util.Calendar;

/**
 * Reads Google Maps' turn-by-turn notification, and nothing else, for {@link ClusterNavigator}.
 * Runs only once the rider grants notification access; it ignores every other app's notifications
 * and does nothing while turn arrows are off.
 */
public final class MapsNavigationListener extends NotificationListenerService {
    static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    static boolean accessGranted(Context c) {
        String enabled = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(new ComponentName(c, MapsNavigationListener.class).flattenToString());
    }

    @Override public void onListenerConnected() {
        try { for (StatusBarNotification n : getActiveNotifications()) onNotificationPosted(n); }
        catch (RuntimeException e) { /* the system can refuse this while the listener is rebinding */ }
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (!isMapsNavigation(sbn)) return;
        if (!getSharedPreferences("jupiter", MODE_PRIVATE).getBoolean(BleManager.PREF_CLUSTER_NAVIGATION, false)) return;
        Bundle e = sbn.getNotification().extras;
        ClusterNavigator.Turn turn = ClusterNavigator.parse(text(e, Notification.EXTRA_TITLE), text(e, Notification.EXTRA_SUB_TEXT),
                e.getInt(Notification.EXTRA_PROGRESS), e.getInt(Notification.EXTRA_PROGRESS_MAX), Calendar.getInstance());
        if (turn != null) ClusterNavigator.SHARED.offer(turn, SystemClock.elapsedRealtime());
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        if (isMapsNavigation(sbn)) ClusterNavigator.SHARED.end(SystemClock.elapsedRealtime());
    }

    private static boolean isMapsNavigation(StatusBarNotification sbn) {
        return MAPS_PACKAGE.equals(sbn.getPackageName()) && Notification.CATEGORY_NAVIGATION.equals(sbn.getNotification().category);
    }

    private static String text(Bundle extras, String key) { CharSequence c = extras.getCharSequence(key); return c == null ? null : c.toString(); }
}
