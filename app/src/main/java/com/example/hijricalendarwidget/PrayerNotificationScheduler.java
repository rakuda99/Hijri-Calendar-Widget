package com.example.hijricalendarwidget;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.batoulapps.adhan2.Madhab;
import java.util.Calendar;
import java.util.Date;

/** Schedules local notifications for the five daily prayers. */
public final class PrayerNotificationScheduler {

    public static final String PREF_ENABLED = "prayer_notifications_enabled";
    public static final String ACTION_PRAYER_NOTIFICATION =
            "com.example.hijricalendarwidget.ACTION_PRAYER_NOTIFICATION";
    public static final String EXTRA_PRAYER_KEY = "prayer_key";
    public static final String EXTRA_TRIGGER_MS = "trigger_ms";

    private static final String PREFS_NAME = "HijriWidgetPrefs";
    private static final String CHANNEL_ID = "prayer_times";
    private static final int REQUEST_CODE_BASE = 4200;
    private static final int NOTIFICATION_ID_BASE = 7200;
    private static final String[] PRAYER_KEYS = {
            "Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"
    };
    private static final String[] PRAYER_NAMES_AR = {
            "الفجر", "الظهر", "العصر", "المغرب", "العشاء"
    };
    private static final String[] PRAYER_NAMES_EN = {
            "Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"
    };

    private PrayerNotificationScheduler() {
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(PREF_ENABLED, false);
    }

    /** Schedules the next occurrence of each prayer when the feature is enabled. */
    public static void rescheduleIfEnabled(Context context) {
        if (isEnabled(context)) {
            schedule(context);
        }
    }

    public static void schedule(Context context) {
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        try {
            SharedPreferences prefs = prefs(context);
            double lat = CacheManager.getCacheLat(context);
            double lon = CacheManager.getCacheLon(context);
            if (lat == 0 && lon == 0) {
                lat = PrayerUtils.DEFAULT_LAT;
                lon = PrayerUtils.DEFAULT_LON;
            }
            PrayerService.CalcMethod method = PrayerService.INSTANCE.fromLegacyIndex(
                    prefs.getInt("prayer_calc_method", 0));
            Madhab madhab = prefs.getInt("prayer_asr_juristic", 0) == 1
                    ? Madhab.HANAFI : Madhab.SHAFI;

            Calendar now = Calendar.getInstance();
            PrayerService.PrayerTimesResult today = PrayerService.INSTANCE.calculate(
                    lat, lon, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                    now.get(Calendar.DAY_OF_MONTH), method, madhab);
            Calendar tomorrow = (Calendar) now.clone();
            tomorrow.add(Calendar.DAY_OF_YEAR, 1);
            PrayerService.PrayerTimesResult nextDay = PrayerService.INSTANCE.calculate(
                    lat, lon, tomorrow.get(Calendar.YEAR), tomorrow.get(Calendar.MONTH) + 1,
                    tomorrow.get(Calendar.DAY_OF_MONTH), method, madhab);

            long nowMs = System.currentTimeMillis();
            long[] todayMs = {
                    today.getFajrMs(), today.getDhuhrMs(), today.getAsrMs(),
                    today.getMaghribMs(), today.getIshaMs()
            };
            long[] tomorrowMs = {
                    nextDay.getFajrMs(), nextDay.getDhuhrMs(), nextDay.getAsrMs(),
                    nextDay.getMaghribMs(), nextDay.getIshaMs()
            };
            for (int i = 0; i < PRAYER_KEYS.length; i++) {
                long triggerAt = todayMs[i] > nowMs ? todayMs[i] : tomorrowMs[i];
                scheduleOne(context, alarmManager, i, triggerAt);
            }
        } catch (Exception e) {
            Log.e("PrayerNotify", "Unable to schedule prayer notifications", e);
        }
    }

    private static void scheduleOne(Context context, AlarmManager alarmManager,
            int index, long triggerAt) {
        Intent intent = new Intent(context, PrayerNotificationReceiver.class);
        intent.setAction(ACTION_PRAYER_NOTIFICATION);
        intent.putExtra(EXTRA_PRAYER_KEY, PRAYER_KEYS[index]);
        intent.putExtra(EXTRA_TRIGGER_MS, triggerAt);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, REQUEST_CODE_BASE + index, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
                } else {
                    alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            }
        } catch (SecurityException e) {
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }
    }

    /** Cancels all scheduled prayer notifications and removes any shown notifications. */
    public static void cancel(Context context) {
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            for (int i = 0; i < PRAYER_KEYS.length; i++) {
                Intent intent = new Intent(context, PrayerNotificationReceiver.class);
                intent.setAction(ACTION_PRAYER_NOTIFICATION);
                PendingIntent pendingIntent = PendingIntent.getBroadcast(
                        context, REQUEST_CODE_BASE + i, intent,
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pendingIntent != null) {
                    alarmManager.cancel(pendingIntent);
                    pendingIntent.cancel();
                }
            }
        }
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        for (int i = 0; i < PRAYER_KEYS.length; i++) {
            manager.cancel(NOTIFICATION_ID_BASE + i);
        }
    }

    public static void showPrayerNotification(Context context, String key, long triggerAt) {
        int index = indexOf(key);
        if (index < 0) {
            return;
        }
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context,
                        android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        boolean english = "en".equals(prefs(context).getString("app_language", "ar"));
        ensureChannel(context, english);
        String prayerName = english ? PRAYER_NAMES_EN[index] : PRAYER_NAMES_AR[index];
        String title = english ? prayerName + " prayer" : "صلاة " + prayerName;

        String text = english
                ? "It is time for " + prayerName
                : "حان وقت صلاة " + prayerName;
        if (triggerAt > 0) {
            java.text.DateFormat timeFormat = android.text.format.DateFormat.getTimeFormat(context);
            String time = timeFormat.format(new Date(triggerAt));
            int digitStyle = prefs(context).getInt("digit_style", 0);
            time = HijriDateUtils.localizeDigits(time, digitStyle);
            text += " — " + time;
        }

        Intent openIntent = new Intent(context, SettingsActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_prayer_notification)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setCategory(NotificationCompat.CATEGORY_REMINDER)
                        .setContentIntent(contentIntent)
                        .setAutoCancel(true);
        try {
            manager.notify(NOTIFICATION_ID_BASE + index, builder.build());
        } catch (SecurityException e) {
            Log.w("PrayerNotify", "Notification permission is not available", e);
        }
    }

    private static void ensureChannel(Context context, boolean english) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager notificationManager =
                context.getSystemService(NotificationManager.class);
        if (notificationManager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                english ? "Prayer time notifications" : "تنبيهات مواقيت الصلاة",
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(english
                ? "Reminders at the five daily prayer times"
                : "تنبيهات عند دخول أوقات الصلوات الخمس");
        notificationManager.createNotificationChannel(channel);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static int indexOf(String key) {
        for (int i = 0; i < PRAYER_KEYS.length; i++) {
            if (PRAYER_KEYS[i].equals(key)) {
                return i;
            }
        }
        return -1;
    }
}
