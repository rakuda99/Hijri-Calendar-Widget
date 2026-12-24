package com.example.hijricalendarwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Receives the app's own prayer-time alarms and shows the matching notification. */
public class PrayerNotificationReceiver extends BroadcastReceiver {

    private static final long STALE_NOTIFICATION_MS = 60L * 60L * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !PrayerNotificationScheduler.ACTION_PRAYER_NOTIFICATION.equals(intent.getAction())) {
            return;
        }
        if (!PrayerNotificationScheduler.isEnabled(context)) {
            return;
        }
        String key = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_KEY);
        long triggerAt = intent.getLongExtra(PrayerNotificationScheduler.EXTRA_TRIGGER_MS, 0L);
        if (key != null) {
            // Do not show a reminder hours late after a long Doze delay, but still
            // reschedule the next occurrence below.
            if (triggerAt <= 0 || System.currentTimeMillis() - triggerAt <= STALE_NOTIFICATION_MS) {
                PrayerNotificationScheduler.showPrayerNotification(context, key, triggerAt);
            }
        }
        // Each fired reminder also re-arms the next occurrence, so a missed midnight
        // refresh cannot stop notifications permanently.
        PrayerNotificationScheduler.rescheduleIfEnabled(context);
    }
}
