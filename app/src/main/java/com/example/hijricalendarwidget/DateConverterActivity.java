package com.example.hijricalendarwidget;

import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Bidirectional date converter: Gregorian to Hijri and Hijri to Gregorian.
 *
 * <p>The saved Hijri adjustment from the widget settings is applied in the same
 * direction as the date widgets, so the converter and the home-screen widgets
 * always agree.</p>
 */
public class DateConverterActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "HijriWidgetPrefs";
    private static final int HIJRI_YEAR_FIRST = 1343;
    private static final int HIJRI_YEAR_LAST = 1500;

    private static final String[] DAYS_AR = {
            "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };
    private static final String[] DAYS_EN = {
            "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    };
    private static final String[] GREGORIAN_MONTHS_AR = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };
    private static final String[] GREGORIAN_MONTHS_EN = {
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
    };

    private final Calendar selectedGregorian = Calendar.getInstance();
    private Spinner daySpinner;
    private Spinner monthSpinner;
    private Spinner yearSpinner;
    private TextView selectedGregorianView;
    private TextView hijriResultView;
    private TextView gregorianResultView;
    private boolean english;
    private int digitStyle;
    private int hijriCorrection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_date_converter);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        english = "en".equals(prefs.getString("app_language", "ar"));
        digitStyle = prefs.getInt("digit_style", 0);
        hijriCorrection = HijriDateUtils.getHijriCorrection(this);

        selectedGregorianView = findViewById(R.id.tv_converter_selected_gregorian);
        hijriResultView = findViewById(R.id.tv_converter_result_hijri);
        gregorianResultView = findViewById(R.id.tv_converter_result_gregorian);
        daySpinner = findViewById(R.id.spn_converter_hijri_day);
        monthSpinner = findViewById(R.id.spn_converter_hijri_month);
        yearSpinner = findViewById(R.id.spn_converter_hijri_year);

        applyLabels();
        setupSpinners();
        setupListeners();
        updateGregorianResult();
        updateHijriResult();
    }

    private void applyLabels() {
        int direction = english ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL;
        findViewById(android.R.id.content).setLayoutDirection(direction);

        ((TextView) findViewById(R.id.tv_converter_title))
                .setText(english ? "Date Converter" : "تحويل التاريخ");
        ((TextView) findViewById(R.id.tv_converter_subtitle)).setText(english
                ? "Umm al-Qura calendar — works offline"
                : "تقويم أم القرى — يعمل بدون إنترنت");
        ((TextView) findViewById(R.id.tv_converter_greg_title))
                .setText(english ? "Gregorian to Hijri" : "من ميلادي إلى هجري");
        ((TextView) findViewById(R.id.tv_converter_hijri_title))
                .setText(english ? "Hijri to Gregorian" : "من هجري إلى ميلادي");
        ((Button) findViewById(R.id.btn_converter_pick_gregorian))
                .setText(english ? "Choose Gregorian date" : "اختر التاريخ الميلادي");
        ((Button) findViewById(R.id.btn_converter_back))
                .setText(english ? "Back" : "رجوع");

        daySpinner.setContentDescription(english ? "Hijri day" : "اليوم الهجري");
        monthSpinner.setContentDescription(english ? "Hijri month" : "الشهر الهجري");
        yearSpinner.setContentDescription(english ? "Hijri year" : "السنة الهجرية");

        TextView noteView = findViewById(R.id.tv_converter_note);
        if (hijriCorrection != 0) {
            String sign = hijriCorrection > 0 ? "+" : "";
            String note = english
                    ? "Note: the saved Hijri adjustment (" + sign + hijriCorrection + " day) is applied."
                    : "ملاحظة: يُطبَّق تعديل الهجري المحفوظ في الإعدادات (" + sign
                            + hijriCorrection + " يوم).";
            noteView.setText(localize(note));
        } else {
            noteView.setText(english
                    ? "Calculated using the Umm al-Qura calendar."
                    : "الحساب وفق تقويم أم القرى.");
        }
    }

    private void setupSpinners() {
        List<String> days = new ArrayList<>();
        for (int day = 1; day <= 30; day++) {
            days.add(localize(String.valueOf(day)));
        }
        List<String> months = new ArrayList<>(Arrays.asList(
                english ? HijriDateUtils.HIJRI_MONTH_NAMES_EN : HijriDateUtils.HIJRI_MONTH_NAMES_AR));
        List<String> years = new ArrayList<>();
        for (int year = HIJRI_YEAR_FIRST; year <= HIJRI_YEAR_LAST; year++) {
            years.add(localize(String.valueOf(year)));
        }

        setSpinnerAdapter(daySpinner, days);
        setSpinnerAdapter(monthSpinner, months);
        setSpinnerAdapter(yearSpinner, years);

        int[] todayHijri = HijriDateUtils.getCurrentHijriDate(this, 0);
        daySpinner.setSelection(clamp(todayHijri[2] - 1, 0, days.size() - 1));
        monthSpinner.setSelection(clamp(todayHijri[1] - 1, 0, months.size() - 1));
        yearSpinner.setSelection(
                clamp(todayHijri[0] - HIJRI_YEAR_FIRST, 0, years.size() - 1));
    }

    private void setSpinnerAdapter(Spinner spinner, List<String> values) {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, R.layout.custom_spinner_item, values);
        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void setupListeners() {
        AdapterView.OnItemSelectedListener hijriListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateHijriResult();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        daySpinner.setOnItemSelectedListener(hijriListener);
        monthSpinner.setOnItemSelectedListener(hijriListener);
        yearSpinner.setOnItemSelectedListener(hijriListener);

        findViewById(R.id.btn_converter_pick_gregorian).setOnClickListener(v -> showDatePicker());
        findViewById(R.id.btn_converter_back).setOnClickListener(v -> finish());
    }

    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    selectedGregorian.set(Calendar.YEAR, year);
                    selectedGregorian.set(Calendar.MONTH, month);
                    selectedGregorian.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    updateGregorianResult();
                },
                selectedGregorian.get(Calendar.YEAR),
                selectedGregorian.get(Calendar.MONTH),
                selectedGregorian.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private void updateGregorianResult() {
        int year = selectedGregorian.get(Calendar.YEAR);
        int month = selectedGregorian.get(Calendar.MONTH) + 1;
        int day = selectedGregorian.get(Calendar.DAY_OF_MONTH);

        selectedGregorianView.setText(formatGregorian(year, month, day));
        int[] hijri = HijriDateUtils.getHijriDateWithAdjustment(
                year, month, day, hijriCorrection);
        String prefix = english ? "Result: " : "النتيجة: ";
        hijriResultView.setText(prefix
                + formatHijri(hijri[0], hijri[1], hijri[2], year, month, day));
    }

    private void updateHijriResult() {
        int year = HIJRI_YEAR_FIRST + yearSpinner.getSelectedItemPosition();
        int month = monthSpinner.getSelectedItemPosition() + 1;
        int day = daySpinner.getSelectedItemPosition() + 1;

        int[] gregorian = HijriDateUtils.hijriToGregorian(
                year, month, day, hijriCorrection);
        if (gregorian == null) {
            gregorianResultView.setText(english ? "Invalid Hijri date" : "تاريخ هجري غير صالح");
            return;
        }
        String prefix = english ? "Result: " : "النتيجة: ";
        gregorianResultView.setText(prefix
                + formatGregorian(gregorian[0], gregorian[1], gregorian[2]));
    }

    private String formatGregorian(int year, int month, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, month - 1, day);
        String dayName = dayName(cal.get(Calendar.DAY_OF_WEEK));
        String monthName =
                (english ? GREGORIAN_MONTHS_EN : GREGORIAN_MONTHS_AR)[month - 1];
        String result = english
                ? String.format(Locale.US, "%s, %s %d, %d AD", dayName, monthName, day, year)
                : String.format(Locale.US, "%s %d %s %d م", dayName, day, monthName, year);
        return localize(result);
    }

    private String formatHijri(int year, int month, int day, int gregorianYear,
            int gregorianMonth, int gregorianDay) {
        Calendar cal = Calendar.getInstance();
        cal.set(gregorianYear, gregorianMonth - 1, gregorianDay);
        String dayName = dayName(cal.get(Calendar.DAY_OF_WEEK));
        String monthName =
                (english ? HijriDateUtils.HIJRI_MONTH_NAMES_EN : HijriDateUtils.HIJRI_MONTH_NAMES_AR)
                        [month - 1];
        String result = english
                ? String.format(Locale.US, "%s, %d %s %d AH", dayName, day, monthName, year)
                : String.format(Locale.US, "%s %d %s %d هـ", dayName, day, monthName, year);
        return localize(result);
    }

    private String dayName(int calendarDayOfWeek) {
        String[] names = english ? DAYS_EN : DAYS_AR;
        return names[Math.max(0, Math.min(names.length - 1, calendarDayOfWeek - 1))];
    }

    private String localize(String text) {
        return HijriDateUtils.localizeDigits(text, digitStyle);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
