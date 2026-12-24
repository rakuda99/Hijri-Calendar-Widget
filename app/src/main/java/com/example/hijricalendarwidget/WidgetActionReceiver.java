package com.example.hijricalendarwidget;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;

/**
 * Handles widget interactions and in-app broadcasts that are only meant for this app.
 *
 * <p>AppWidgetProvider receivers must stay exported so the system can deliver widget updates.
 * Keeping these actions here, in a non-exported receiver reached through the PendingIntents
 * created by the providers, prevents other apps from triggering location refreshes, changing
 * the displayed month, or launching settings.</p>
 */
public class WidgetActionReceiver extends BroadcastReceiver {

    public static final String ACTION_DOUBLE_CLICK_CHECK =
            "com.example.hijricalendarwidget.ACTION_DOUBLE_CLICK_CHECK";
    public static final String ACTION_REFRESH_LOCATION =
            "com.example.hijricalendarwidget.ACTION_REFRESH_LOCATION";
    public static final String ACTION_PRAYER_CLICK =
            "com.example.hijricalendarwidget.ACTION_PRAYER_CLICK";
    public static final String ACTION_MONTH_CLICK =
            "com.example.hijricalendarwidget.ACTION_CLICK";
    public static final String ACTION_NEXT_MONTH =
            "com.example.hijricalendarwidget.ACTION_NEXT_MONTH";
    public static final String ACTION_PREV_MONTH =
            "com.example.hijricalendarwidget.ACTION_PREV_MONTH";
    public static final String ACTION_REFRESH =
            "com.example.hijricalendarwidget.ACTION_REFRESH";
    public static final String ACTION_UPDATE_PRAYER_COUNTDOWN =
            "com.example.hijricalendarwidget.ACTION_UPDATE_PRAYER_COUNTDOWN";

    private static final long DOUBLE_CLICK_THRESHOLD = 500L;
    private static final Map<String, Long> lastClickTimes = new HashMap<>();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();

        if (ACTION_DOUBLE_CLICK_CHECK.equals(action)
                || ACTION_PRAYER_CLICK.equals(action)
                || ACTION_MONTH_CLICK.equals(action)) {
            handleDoubleClick(context, action);
        } else if (ACTION_REFRESH_LOCATION.equals(action)) {
            Log.i("WidgetAction", "City/temperature row tapped by user");
            HijriDateUtils.invalidateLocationAndPrayerCache(context);
            LocationService.refreshLocationFromUserTap(context);
        } else if (ACTION_NEXT_MONTH.equals(action)
                || ACTION_PREV_MONTH.equals(action)
                || ACTION_REFRESH.equals(action)) {
            handleMonthAction(context, intent, action);
        } else if (ACTION_UPDATE_PRAYER_COUNTDOWN.equals(action)) {
            AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
            int[] ids = appWidgetManager.getAppWidgetIds(
                    new ComponentName(context, PrayerWidgetProvider.class));
            if (ids != null) {
                for (int id : ids) {
                    PrayerWidgetProvider.updateAppWidget(context, appWidgetManager, id);
                }
            }
        }
    }

    private static void handleDoubleClick(Context context, String action) {
        long currentClickTime = System.currentTimeMillis();
        Long previousClickTime = lastClickTimes.get(action);
        if (previousClickTime != null
                && currentClickTime - previousClickTime < DOUBLE_CLICK_THRESHOLD) {
            lastClickTimes.remove(action);
            Intent launchIntent = new Intent(context, SettingsActivity.class);
            launchIntent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            context.startActivity(launchIntent);
        } else {
            lastClickTimes.put(action, currentClickTime);
        }
    }

    private static void handleMonthAction(Context context, Intent intent, String action) {
        int appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            return;
        }
        if (!ACTION_REFRESH.equals(action)) {
            SharedPreferences prefs = context.getSharedPreferences(
                    "MonthWidgetPrefs", Context.MODE_PRIVATE);
            int current = prefs.getInt("month_offset_" + appWidgetId, 0);
            int newOffset = current + (ACTION_NEXT_MONTH.equals(action) ? 1 : -1);
            prefs.edit().putInt("month_offset_" + appWidgetId, newOffset).apply();
        }
        HijriMonthWidget.updateAppWidget(
                context, AppWidgetManager.getInstance(context), appWidgetId);
    }
}
