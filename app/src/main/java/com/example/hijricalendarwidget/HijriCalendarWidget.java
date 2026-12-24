package com.example.hijricalendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class HijriCalendarWidget extends AppWidgetProvider {

    @Override
    public void onEnabled(Context context) {
        super.onEnabled(context);
        HijriDateUtils.schedulePeriodicSync(context);   // also calls scheduleMidnightAlarm internally
        WeatherUtils.scheduleWeatherSync(context);
        HijriDateUtils.syncTimeWithNetwork(context, true); // Initial sync
    }

    @Override
    public void onDisabled(Context context) {
        super.onDisabled(context);
        android.app.AlarmManager alarmManager = (android.app.AlarmManager) context
                .getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            // Cancel the 12-hour periodic sync alarm
            Intent intent = new Intent(context, SyncReceiver.class);
            intent.setAction("com.example.hijricalendarwidget.ACTION_PERIODIC_SYNC");
            PendingIntent pendingIntent = PendingIntent.getBroadcast(context, 1001, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            alarmManager.cancel(pendingIntent);

            // Cancel the midnight update alarm
            Intent midnightIntent = new Intent(context, SyncReceiver.class);
            midnightIntent.setAction("com.example.hijricalendarwidget.ACTION_MIDNIGHT_UPDATE");
            PendingIntent midnightPending = PendingIntent.getBroadcast(context, 2001, midnightIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            alarmManager.cancel(midnightPending);
        }
        WeatherUtils.cancelWeatherSync(context);
    }

    private static final String PREFS_NAME = "HijriWidgetPrefs";

    @Override
    public void onReceive(Context context, Intent intent) {
        // Guard: must call super first so ACTION_APPWIDGET_UPDATE reaches onUpdate()
        if (intent.getAction() == null) return;

        // Let the system handle APPWIDGET_UPDATE → onUpdate() before our custom logic
        super.onReceive(context, intent);

        try {
            String action = intent.getAction();

            // React to midnight / time-change events — refresh all widget instances immediately
            if (android.content.Intent.ACTION_DATE_CHANGED.equals(action)
                    || android.content.Intent.ACTION_TIME_CHANGED.equals(action)
                    || android.content.Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                    || android.content.Intent.ACTION_BOOT_COMPLETED.equals(action)) {
                HijriDateUtils.refreshAllWidgetsNow(context);
                // Also reschedule midnight alarm in case timezone flipped
                HijriDateUtils.scheduleMidnightAlarm(context);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        WeatherUtils.scheduleWeatherSync(context);
        for (int appWidgetId : appWidgetIds) {
            try {
                // Use the v2 layout to avoid cache issues
                updateAppWidget(context, appWidgetManager, appWidgetId, R.layout.widget_hijri_calendar_v2);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
            int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions);
        try {
            updateAppWidget(context, appWidgetManager, appWidgetId,
                    R.layout.widget_hijri_calendar_v2);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    protected void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId, int layoutId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        // Defense-in-depth: validate date before rendering. If date rolled over while device
        // was off, refresh all widgets first so Hijri/Gregorian dates and prayer times are correct.
        String cachedDate = prefs.getString(CacheManager.KEY_CACHE_DATE, null);
        if (cachedDate == null || !cachedDate.equals(CacheManager.todayCacheKey())) {
            PrayerUtils.refreshPrayerTimesIfNewDay(context);
            HijriDateUtils.refreshAllWidgetsNow(context);
            CacheManager.touchWidgetUpdate(context);
        }

        String langStr = prefs.getString("language", "auto");
        int clockColor = prefs.getInt("clock_color", 0xFFFFFFFF);
        int hijriColor = prefs.getInt("hijri_color", 0xFFFFFFFF);
        int gregColor = prefs.getInt("greg_color", 0xFFFFFFFF);
        int dayColor = prefs.getInt("day_color", clockColor);

        int clockSizeIdx = prefs.getInt("clock_size_index", 1);
        int hijriSizeIdx = prefs.getInt("hijri_size_index", 1);
        int gregSizeIdx = prefs.getInt("greg_size_index", 1);
        int bgIdx = prefs.getInt("bg_color_index", 0);
        int monthFormatIdx = prefs.getInt("month_format_index", 0);

        boolean showH = prefs.getBoolean("show_h_symbol", true);
        boolean showM = prefs.getBoolean("show_m_symbol", true);
        boolean arabicAmPm = prefs.getBoolean("arabic_ampm", false);
        boolean use24h = prefs.getBoolean("use_24h", false);
        boolean padDates = prefs.getBoolean("pad_dates", false);
        boolean showClockVis = prefs.getBoolean("show_clock", true);
        boolean showHijriVis = prefs.getBoolean("show_hijri", true);
        boolean showGregVis = prefs.getBoolean("show_greg", true);
        boolean showDayArabic = prefs.getBoolean("show_day_arabic_v2", true);
        boolean showDayEnglish = prefs.getBoolean("show_day_english_v2", true);
        boolean dayTextLeft = prefs.getBoolean("day_position_left", false);
        int dayOrientation = prefs.getInt("day_orientation", 0); // 0 = Vertical, 1 = Horizontal
        boolean largeTimeLabels = prefs.getBoolean("large_time_labels", false);
        boolean showTemperature = prefs.getBoolean("show_temperature", false);
        String currentTemp = prefs.getString("current_temperature", "");

        // Language determination
        String language = langStr.equals("auto") ? Locale.getDefault().getLanguage() : langStr;
        if (langStr.equals("ar"))
            language = "ar";
        if (langStr.equals("en"))
            language = "en";

        float[] clockSizesList = { 35, 50, 65, 80, 100 };
        float[] hijriSizesList = { 16, 22, 28, 36, 46 };
        float[] gregSizesList = { 16, 22, 28, 36, 46 }; // Unified sizes

        float baseClockSize = clockSizesList[clockSizeIdx % clockSizesList.length];
        float baseHijriSize = hijriSizesList[hijriSizeIdx % hijriSizesList.length];
        float baseGregSize = gregSizesList[gregSizeIdx % gregSizesList.length];

        // Keep the chosen sizes at normal widget sizes, but scale them down when the
        // widget is resized smaller so its text is not clipped by the launcher.
        // The content height is estimated from the configured font sizes, and all
        // spacing is scaled below with the same factor.
        int widthDp = 0;
        int heightDp = 0;
        try {
            Bundle options = appWidgetManager.getAppWidgetOptions(appWidgetId);
            if (options != null) {
                int minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                int maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
                int minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
                int maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
                // MIN/MAX describe the widget's bounds across orientations. Use the
                // bounds for the current orientation (portrait: narrowest width but
                // tallest height; landscape: widest width but shortest height).
                boolean landscape = context.getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE;
                if (landscape) {
                    widthDp = maxWidth > 0 ? maxWidth : minWidth;
                    heightDp = minHeight > 0 ? minHeight : maxHeight;
                } else {
                    widthDp = minWidth > 0 ? minWidth : maxWidth;
                    heightDp = maxHeight > 0 ? maxHeight : minHeight;
                }
            }
        } catch (Exception ignored) {
        }

        boolean rotateDaySupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
        boolean isHorizontal = (dayOrientation == 1) || !rotateDaySupported;
        boolean showCityName = prefs.getBoolean("show_city_name", true);
        float fontScale = context.getResources().getConfiguration().fontScale;
        // Arabic fallback fonts (Noto Naskh) have taller line metrics than the
        // Latin sans-serif font, so date rows need a larger height estimate.
        boolean tallMetrics = language.equals("ar") || language.equals("ur") || arabicAmPm;
        float dateHeightFactor = tallMetrics ? 1.70f : 1.37f;

        float baseClockRowH = showClockVis ? baseClockSize * fontScale * 1.175f + 4f : 0f;
        if (showDayArabic || showDayEnglish) {
            float baseDaySize = largeTimeLabels ? baseClockSize * 0.35f : 14f;
            int dayLines = (!isHorizontal && showDayArabic && showDayEnglish) ? 2 : 1;
            baseClockRowH = Math.max(baseClockRowH,
                    baseDaySize * fontScale * 1.05f * dayLines);
        }
        if (!isHorizontal) {
            baseClockRowH = Math.max(baseClockRowH, 80f);
        }
        float baseCityRowH = 0f;
        if (showCityName || showTemperature) {
            baseCityRowH = Math.max(13f * dateHeightFactor,
                    Math.max(13f, baseClockSize * 0.35f) * 1.17f) * fontScale + 1f;
        }
        float baseDateH = 0f;
        // When the city row is shown the date labels are drawn at 90% size. The
        // city may still be missing at this point, in which case the full-size
        // estimate below plus the city row remains a safe upper bound.
        float dateShrinkModel = showCityName ? 0.9f : 1.0f;
        if (showHijriVis) {
            baseDateH += baseHijriSize * fontScale * dateShrinkModel * dateHeightFactor + 1f;
        }
        if (showGregVis) {
            baseDateH += baseGregSize * fontScale * dateShrinkModel * dateHeightFactor + 1f;
        }
        float baseContentHeight = 10f + baseClockRowH + baseCityRowH + baseDateH;

        float maxDateSize = Math.max(baseHijriSize, baseGregSize);
        float baseContentWidth = Math.max(
                200f * Math.max(1f, maxDateSize / 22f) * fontScale,
                (baseClockSize * 2.1f + 80f) * fontScale);

        float fitScale = (widthDp > 0 && heightDp > 0) ? 2f : 1f;
        if (widthDp > 0) {
            fitScale = Math.min(fitScale, widthDp / baseContentWidth);
        }
        if (heightDp > 0) {
            fitScale = Math.min(fitScale, heightDp / baseContentHeight);
        }
        fitScale = Math.max(0.2f, Math.min(2f, fitScale));

        float clockSize = baseClockSize * fitScale;
        float hijriSize = baseHijriSize * fitScale;
        float gregSize = baseGregSize * fitScale;

        if (language.equals("ja") || language.equals("zh")) {
            hijriSize *= 0.85f; // Reduce size to fit long Hijri month names
        }

        RemoteViews views = new RemoteViews(context.getPackageName(), layoutId);

        // Scale padding, the clock row spacing and the fixed-size rotated day
        // containers so the layout fits compact widget sizes without clipping.
        int horizontalPad = dpToPx(context, 4f * fitScale);
        views.setViewPadding(R.id.widget_root, horizontalPad, dpToPx(context, 8f * fitScale),
                horizontalPad, dpToPx(context, 2f * fitScale));
        views.setViewPadding(R.id.clock_row, 0, 0, 0, dpToPx(context, 4f * fitScale));
        views.setViewPadding(R.id.city_temp_row, 0, 0, 0, dpToPx(context, 1f * fitScale));
        views.setViewPadding(R.id.hijri_date_text, 0, 0, 0, dpToPx(context, 1f * fitScale));
        views.setViewPadding(R.id.gregorian_date_text, 0, 0, 0, dpToPx(context, 1f * fitScale));
        views.setTextViewTextSize(R.id.city_temp_sep, android.util.TypedValue.COMPLEX_UNIT_SP,
                Math.max(8f, 12f * fitScale));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setViewLayoutWidth(R.id.ll_day_left_rotated, 28f * fitScale,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            views.setViewLayoutHeight(R.id.ll_day_left_rotated, 80f * fitScale,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            views.setViewLayoutWidth(R.id.ll_day_right_rotated, 28f * fitScale,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            views.setViewLayoutHeight(R.id.ll_day_right_rotated, 80f * fitScale,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            for (int id : new int[] {
                    R.id.day_arabic_rotated_left, R.id.day_english_rotated_left,
                    R.id.day_arabic_rotated, R.id.day_english_rotated }) {
                views.setViewLayoutWidth(id, 80f * fitScale,
                        android.util.TypedValue.COMPLEX_UNIT_DIP);
                views.setViewLayoutHeight(id, 28f * fitScale,
                        android.util.TypedValue.COMPLEX_UNIT_DIP);
            }
        }

        // Dates logic
        // Dates logic
        Locale displayLocale = new Locale(language);
        long time = HijriDateUtils.getAdjustedTime(context);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);

        // Visibility Logic
        // Horizontal Mode: Show center if enabled (any of them)
        // Hide all vertical day text views initially
        views.setViewVisibility(R.id.day_arabic_text, View.GONE);
        views.setViewVisibility(R.id.day_english_text, View.GONE);
        views.setViewVisibility(R.id.day_arabic_text_left, View.GONE);
        views.setViewVisibility(R.id.day_english_text_left, View.GONE);

        // Determine which to use based on alignment
        int arIdNorm = dayTextLeft ? R.id.day_arabic_text_left : R.id.day_arabic_text;
        int enIdNorm = dayTextLeft ? R.id.day_english_text_left : R.id.day_english_text;
        int arIdRot = dayTextLeft ? R.id.day_arabic_rotated_left : R.id.day_arabic_rotated;
        int enIdRot = dayTextLeft ? R.id.day_english_rotated_left : R.id.day_english_rotated;

        // Parent containers
        views.setViewVisibility(R.id.ll_day_left_normal, View.GONE);
        views.setViewVisibility(R.id.ll_day_left_rotated, View.GONE);
        views.setViewVisibility(R.id.ll_day_right_normal, View.GONE);
        views.setViewVisibility(R.id.ll_day_right_rotated, View.GONE);

        int llLeftNorm = R.id.ll_day_left_normal;
        int llLeftRot = R.id.ll_day_left_rotated;
        int llRightNorm = R.id.ll_day_right_normal;
        int llRightRot = R.id.ll_day_right_rotated;

        // Clock Visibility
        int clockVisibility = showClockVis ? View.VISIBLE : View.GONE;
        views.setViewVisibility(R.id.clock_text, clockVisibility);
        views.setViewVisibility(R.id.ampm_text, clockVisibility);

        // Date Visibility
        views.setViewVisibility(R.id.hijri_date_text, showHijriVis ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.gregorian_date_text, showGregVis ? View.VISIBLE : View.GONE);

        // Temperature Visibility and Styling
        if (showTemperature) {
            views.setViewVisibility(R.id.temperature_text, View.VISIBLE);
            String tempText = currentTemp.isEmpty() ? "--" : currentTemp;
            int digitStyle = prefs.getInt("digit_style", 0);
            views.setTextViewText(R.id.temperature_text, HijriDateUtils.localizeDigits(tempText, digitStyle));
            views.setTextColor(R.id.temperature_text, clockColor);
            float tempSize = clockSize * 0.35f;
            views.setTextViewTextSize(R.id.temperature_text, android.util.TypedValue.COMPLEX_UNIT_SP, tempSize);
        } else {
            views.setViewVisibility(R.id.temperature_text, View.GONE);
        }

        // Colors and Sizes
        views.setTextColor(R.id.clock_text, clockColor);
        views.setTextColor(R.id.ampm_text, clockColor);
        views.setTextColor(R.id.hijri_date_text, hijriColor);
        views.setTextColor(R.id.gregorian_date_text, gregColor);
        views.setTextColor(R.id.day_arabic_text, dayColor);
        views.setTextColor(R.id.day_english_text, dayColor);
        views.setTextColor(R.id.day_arabic_text_left, dayColor);
        views.setTextColor(R.id.day_english_text_left, dayColor);
        views.setTextColor(R.id.day_arabic_rotated, dayColor);
        views.setTextColor(R.id.day_english_rotated, dayColor);
        views.setTextColor(R.id.day_arabic_rotated_left, dayColor);
        views.setTextColor(R.id.day_english_rotated_left, dayColor);

        float ampmSize = largeTimeLabels ? (clockSize * 0.35f) : (float) (gregSize * 0.8f);

        views.setTextViewTextSize(R.id.clock_text, android.util.TypedValue.COMPLEX_UNIT_SP, clockSize);
        views.setTextViewTextSize(R.id.ampm_text, android.util.TypedValue.COMPLEX_UNIT_SP, ampmSize);
        views.setTextViewTextSize(R.id.hijri_date_text, android.util.TypedValue.COMPLEX_UNIT_SP, hijriSize);
        views.setTextViewTextSize(R.id.gregorian_date_text, android.util.TypedValue.COMPLEX_UNIT_SP, gregSize);

        // Day Labels Logic
        SimpleDateFormat dayFormatEn = new SimpleDateFormat("EEE", Locale.ENGLISH);
        String[] arDays = {"", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        String arDayStr = arDays[cal.get(Calendar.DAY_OF_WEEK)];

        float dayLabelSize = largeTimeLabels ? (baseClockSize * 0.35f) : 14f;
        if (showDayArabic && arDayStr != null) {
            int arLen = arDayStr.length();
            if (arLen >= 8)
                dayLabelSize *= 0.82f;
            else if (arLen >= 6)
                dayLabelSize *= 0.90f;
        }
        dayLabelSize *= fitScale;

        int[] dayIds = {
            R.id.day_arabic_text, R.id.day_english_text,
            R.id.day_arabic_text_left, R.id.day_english_text_left,
            R.id.day_arabic_rotated, R.id.day_english_rotated,
            R.id.day_arabic_rotated_left, R.id.day_english_rotated_left
        };
        for (int id : dayIds) {
            views.setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_SP, dayLabelSize);
        }

        if (isHorizontal) { // Normal stacked mode (Horizontal unrotated)
            int llNorm = dayTextLeft ? llLeftNorm : llRightNorm;
            boolean showEnNorm = showDayEnglish && !showDayArabic;
            views.setViewVisibility(llNorm, (showDayArabic || showEnNorm) ? View.VISIBLE : View.GONE);
            views.setViewVisibility(arIdNorm, showDayArabic ? View.VISIBLE : View.GONE);
            views.setViewVisibility(enIdNorm, showEnNorm ? View.VISIBLE : View.GONE);
            if (showDayArabic)
                views.setTextViewText(arIdNorm, arDayStr);
            if (showEnNorm)
                views.setTextViewText(enIdNorm, dayFormatEn.format(cal.getTime()));
        } else {
            boolean showEnRot = showDayEnglish && !showDayArabic;
            int llRot = dayTextLeft ? llLeftRot : llRightRot;
            views.setViewVisibility(llRot, (showDayArabic || showEnRot) ? View.VISIBLE : View.GONE);
            views.setViewVisibility(arIdRot, showDayArabic ? View.VISIBLE : View.GONE);
            views.setViewVisibility(enIdRot, showEnRot ? View.VISIBLE : View.GONE);
            if (showDayArabic)
                views.setTextViewText(arIdRot, arDayStr);
            if (showEnRot)
                views.setTextViewText(enIdRot, dayFormatEn.format(cal.getTime()));
        }

        // Clock Pattern
        if (use24h) {
            views.setCharSequence(R.id.clock_text, "setFormat12Hour", "kk:mm");
            views.setCharSequence(R.id.clock_text, "setFormat24Hour", "kk:mm");
        } else {
            views.setCharSequence(R.id.clock_text, "setFormat12Hour", "h:mm");
            views.setCharSequence(R.id.clock_text, "setFormat24Hour", "h:mm");

            // AM/PM Pattern
            String amPmFormat = "a";
            if (arabicAmPm) {
                amPmFormat = "aaaa";
            }
            views.setCharSequence(R.id.ampm_text, "setFormat12Hour", amPmFormat);
        }

        // Background
        int bgColor = 0x00000000;
        if (bgIdx == 1)
            bgColor = 0xFF000000;
        else if (bgIdx == 2)
            bgColor = 0xFFFFFFFF;
        else if (bgIdx == 3)
            bgColor = 0x88000000;
        else if (bgIdx == 4)
            bgColor = 0x44000000;
        views.setInt(R.id.widget_root, "setBackgroundColor", bgColor);

        // Gregorian
        int digitStyle = prefs.getInt("digit_style", 0);
        String gregPattern = "d MMMM yyyy";
        if (monthFormatIdx == 1 || monthFormatIdx == 3) {
            gregPattern = padDates ? "dd / MM / yyyy" : "d / M / yyyy";
        }
        if (language.equals("ja")) {
            gregPattern = "d日MMMM yyyy"; // e.g., 6日3月 2026
        }
        SimpleDateFormat df = new SimpleDateFormat(gregPattern, displayLocale);
        String gregStr = df.format(cal.getTime());
        String gSymbol, hSymbol;
        switch (language) {
            case "es":
                gSymbol = " d.C.";
                hSymbol = " H";
                break;
            case "fr":
                gSymbol = " ap. J.-C.";
                hSymbol = " H";
                break;
            case "ja":
                gSymbol = " G";
                hSymbol = " H";
                break;
            case "zh":
                gSymbol = " 公元";
                hSymbol = " 回历";
                break;
            case "en":
                gSymbol = " G";
                hSymbol = " H";
                break;
            default:
                gSymbol = " م";
                hSymbol = " هـ";
                break;
        }

        if (language.equals("ar") || arabicAmPm) {
            gregStr = "\u200F" + gregStr;
            if (showM)
                gregStr += gSymbol;
        } else {
            if (showM)
                gregStr += gSymbol;
        }
        views.setTextViewText(R.id.gregorian_date_text, HijriDateUtils.localizeDigits(gregStr, digitStyle));

        // Hijri
        int[] hijriArr = HijriDateUtils.getCurrentHijriDate(context, 0);
        String hijriStr = HijriDateUtils.formatHijriDate(hijriArr, language, monthFormatIdx, padDates);
        if (language.equals("ar") || arabicAmPm) {
            hijriStr = "\u200F" + hijriStr;
            if (showH)
                hijriStr += hSymbol;
        } else {
            if (showH)
                hijriStr += hSymbol;
        }
        views.setTextViewText(R.id.hijri_date_text, HijriDateUtils.localizeDigits(hijriStr, digitStyle));

        // City name beneath clock
        boolean showCity = showCityName;
        String city = CacheManager.getCacheCity(context);
        android.util.Log.d("CityDebug", "Widget render: showCity=" + showCity + " city=" + city);

        // Emergency fallback: if the city is missing, recalculate prayer times so the widget has
        // something to render. The placeholder city is NOT persisted: writing "Riyadh" here would
        // overwrite a real city until the next successful location fix.
        if (showCity && (city == null || city.isEmpty())) {
            android.util.Log.d("CityDebug", "City missing — synchronous calculation");
            try {
                double calcLat = CacheManager.getCacheLat(context);
                double calcLon = CacheManager.getCacheLon(context);
                if (calcLat == 0 && calcLon == 0) {
                    calcLat = PrayerUtils.DEFAULT_LAT;
                    calcLon = PrayerUtils.DEFAULT_LON;
                }
                String newJson = PrayerUtils.buildTimingsJson(
                        PrayerUtils.calculateToday(context, calcLat, calcLon)).toString();
                // Keep the city unknown rather than inventing one: a placeholder would be
                // persisted and would hide the real city until the next location fix.
                CacheManager.savePrayerCache(context, city, calcLat, calcLon, newJson);
                CacheManager.touchWidgetUpdate(context);
                city = CacheManager.getCacheCity(context);
                android.util.Log.d("CityDebug", "Sync calculation complete — city=" + city);
            } catch (Exception e) {
                android.util.Log.d("CityDebug", "Sync calculation failed: " + e.getMessage());
                e.printStackTrace();
            }
        }

        boolean cityVisible = showCity && city != null && !city.isEmpty();
        views.setViewVisibility(R.id.city_text, cityVisible ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.city_temp_sep,
                (cityVisible && showTemperature) ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.city_temp_row,
                (cityVisible || showTemperature) ? View.VISIBLE : View.GONE);

        if (cityVisible) {
            views.setTextViewText(R.id.city_text, "📍 " + city);
            views.setTextViewTextSize(R.id.city_text, android.util.TypedValue.COMPLEX_UNIT_SP,
                    13f * fitScale);

            float dateShrink = 0.90f;
            views.setTextViewTextSize(R.id.hijri_date_text, android.util.TypedValue.COMPLEX_UNIT_SP,
                    hijriSize * dateShrink);
            views.setTextViewTextSize(R.id.gregorian_date_text, android.util.TypedValue.COMPLEX_UNIT_SP,
                    gregSize * dateShrink);
        }

        // Click action: Double Click to Sub-Settings / Hub
        Intent intent = new Intent(context, WidgetActionReceiver.class);
        intent.setAction(WidgetActionReceiver.ACTION_DOUBLE_CLICK_CHECK);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, appWidgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);

        Intent refreshIntent = new Intent(context, WidgetActionReceiver.class);
        refreshIntent.setAction(WidgetActionReceiver.ACTION_REFRESH_LOCATION);
        refreshIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent refreshPendingIntent = PendingIntent.getBroadcast(context, appWidgetId + 1,
                refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.city_temp_row, refreshPendingIntent);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    private static int dpToPx(Context context, float dp) {
        return (int) (dp * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
