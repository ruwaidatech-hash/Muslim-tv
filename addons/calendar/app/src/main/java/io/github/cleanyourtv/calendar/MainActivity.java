package io.github.cleanyourtv.calendar;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.icu.util.IslamicCalendar;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * A full month: each day with its Hijri day, the Islamic occasions in green with Ramadan shaded, the public holidays
 * of the country in config.xml in blue, today framed, and on the right the month's own occasions. Left and Right
 * change the month; Back closes. Offline. The Hijri date is Umm al-Qura from Android's ICU, with the month names in
 * Egypt's Dar al-Ifta spelling, moved by hijri_offset days (config.xml) if the local moon sighting differs.
 */
public class MainActivity extends Activity {
    /** Egypt's Dar al-Ifta spelling. */
    private static final String[] HIJRI_MONTHS = {"Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Akhir",
            "Jumada al-Ula", "Jumada al-Akhira", "Rajab", "Sha'ban", "Ramadan", "Shawwal",
            "Dhu al-Qa'dah", "Dhu al-Hijjah"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private int accent, islamicColor, holidayColor, hijriOffset;
    private String country;
    private String renderedFor = "";
    /** The month on screen: its first day. */
    private final Calendar shown = Calendar.getInstance();
    private TextView title, subtitle, holidayLegend;
    private LinearLayout grid, list;

    private final Runnable midnight = new Runnable() {
        @Override
        public void run() {
            if (!todayKey().equals(renderedFor)) render();
            main.postDelayed(this, 60_000L);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        accent = getColor(R.color.accent);
        islamicColor = getColor(R.color.islamic_day);
        holidayColor = getColor(R.color.holiday);
        hijriOffset = getResources().getInteger(R.integer.hijri_offset);
        country = getSharedPreferences("calendar", MODE_PRIVATE).getString("holidays", null);
        if (country == null) {
            country = getString(R.string.holidays).trim();
            if (country.isEmpty() && getResources().getBoolean(R.bool.ontario_holidays)) country = "CA-ON";
        }

        FrameLayout root = new FrameLayout(this);
        GradientDrawable sky = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xF20E1528, 0xF2182640});
        root.setBackground(sky);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(56), dp(32), dp(56), dp(24));
        root.addView(page, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        title = text(32, Typeface.BOLD, 0xFFFFFFFF);
        page.addView(title);
        subtitle = text(16, Typeface.NORMAL, accent);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        page.addView(subtitle);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        body.addView(grid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(18), dp(20), dp(18));
        list.setBackground(round(0x14FFFFFF, 0x28FFFFFF, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(220), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(24);
        lp.topMargin = dp(26);
        body.addView(list, lp);

        LinearLayout legend = new LinearLayout(this);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.setPadding(0, dp(12), 0, 0);
        legendItem(legend, islamicColor, getString(R.string.islamic_days));
        holidayLegend = legendItem(legend, holidayColor, "");
        legendItem(legend, 0xFF2D6B5A, getString(R.string.ev_ramadan_month));
        View gap = new View(this);
        legend.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView keys = text(12, Typeface.NORMAL, 0x99FFFFFF);
        keys.setText(getString(R.string.keys_hint));
        legend.addView(keys);
        page.addView(legend);

        setContentView(root);
        toThisMonth();
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!todayKey().equals(renderedFor)) render();
        main.postDelayed(midnight, 60_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(midnight);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN || keyCode == KeyEvent.KEYCODE_CHANNEL_UP) {
            boolean back = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN;
            shown.add(Calendar.MONTH, back ? -1 : 1);
            render();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_MENU) {
            pickHolidays();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            toThisMonth();
            render();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** Up or Menu: whose public holidays show in blue, saved on the TV. */
    private void pickHolidays() {
        String[] codes = HOLIDAY_CODES;
        String[] labels = getResources().getStringArray(R.array.holiday_names);
        int checked = 0;
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(country)) checked = i;
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.holidays_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    country = codes[which];
                    getSharedPreferences("calendar", MODE_PRIVATE).edit().putString("holidays", country).apply();
                    d.dismiss();
                    render();
                })
                .show();
    }

    /** In the order of R.array.holiday_names. */
    private static final String[] HOLIDAY_CODES = {"", "CA-ON", "CA", "US", "GB", "FR", "DE", "IT", "ES", "NL",
            "BE", "SE", "AT", "AU", "JP", "KR", "CN", "BD", "PK", "IN"};

    private void toThisMonth() {
        shown.setTimeInMillis(System.currentTimeMillis());
        shown.set(Calendar.DAY_OF_MONTH, 1);
    }

    private static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Calendar.getInstance().getTime());
    }

    /** Hijri [year, month 0-11, day] for a Gregorian day, with the configured offset. */
    private int[] hijriOf(Calendar g) {
        Calendar c = (Calendar) g.clone();
        c.add(Calendar.DAY_OF_MONTH, hijriOffset);
        IslamicCalendar ic = new IslamicCalendar();
        ic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        ic.setTimeInMillis(c.getTimeInMillis());
        return new int[] {ic.get(IslamicCalendar.YEAR), ic.get(IslamicCalendar.MONTH),
                ic.get(IslamicCalendar.DAY_OF_MONTH)};
    }

    /**
     * The Islamic occasions: Ramadan, the 27th night of Ramadan, Eid al-Fitr, Day of Arafah, Eid al-Adha, Islamic
     * New Year, Day of Ashura.
     */
    private String occasion(int[] h) {
        int m = h[1], d = h[2];
        if (m == 8 && d == 1) return getString(R.string.ev_ramadan);
        if (m == 8 && d == 26) return getString(R.string.ev_qadr);
        if (m == 9 && d == 1) return getString(R.string.ev_fitr);
        if (m == 11 && d == 9) return getString(R.string.ev_arafah);
        if (m == 11 && d == 10) return getString(R.string.ev_adha);
        if (m == 0 && d == 1) return getString(R.string.ev_new_year);
        if (m == 0 && d == 10) return getString(R.string.ev_ashura);
        return null;
    }

    private void render() {
        renderedFor = todayKey();
        String[] names = getResources().getStringArray(R.array.holiday_names);
        String which = names[0];
        for (int i = 0; i < HOLIDAY_CODES.length; i++) if (HOLIDAY_CODES[i].equals(country)) which = names[i];
        holidayLegend.setText(country.isEmpty() ? getString(R.string.no_holidays) : which);
        Locale l = Locale.getDefault();
        Calendar today = Calendar.getInstance();
        title.setText(new SimpleDateFormat("LLLL yyyy", l).format(shown.getTime()));

        Calendar last = (Calendar) shown.clone();
        last.set(Calendar.DAY_OF_MONTH, shown.getActualMaximum(Calendar.DAY_OF_MONTH));
        int[] h0 = hijriOf(shown), h1 = hijriOf(last);
        subtitle.setText(h0[1] == h1[1] ? HIJRI_MONTHS[h0[1]] + " " + h0[0]
                : HIJRI_MONTHS[h0[1]] + (h0[0] == h1[0] ? "" : " " + h0[0]) + " \u2013 " + HIJRI_MONTHS[h1[1]] + " " + h1[0]);

        grid.removeAllViews();
        LinearLayout head = new LinearLayout(this);
        Calendar wd = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            wd.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY + i);
            TextView t = text(12, Typeface.BOLD, i == 5 ? accent : 0x99FFFFFF);
            t.setLetterSpacing(0.15f);
            t.setText(new SimpleDateFormat("EEE", l).format(wd.getTime()).toUpperCase(l));
            t.setPadding(dp(8), 0, 0, dp(8));
            head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        grid.addView(head);

        list.removeAllViews();
        TextView listHead = text(12, Typeface.BOLD, 0x99FFFFFF);
        listHead.setLetterSpacing(0.2f);
        listHead.setText(getString(R.string.this_month));
        listHead.setPadding(0, 0, 0, dp(10));
        list.addView(listHead);
        int listed = 0;

        int lead = shown.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int days = shown.getActualMaximum(Calendar.DAY_OF_MONTH);
        int rows = (lead + days + 6) / 7;
        Calendar c = (Calendar) shown.clone();
        int day = 1 - lead;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int col = 0; col < 7; col++, day++) {
                FrameLayout cell = new FrameLayout(this);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                cp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(cell, cp);
                if (day < 1 || day > days) continue;
                c.set(Calendar.DAY_OF_MONTH, day);
                int[] h = hijriOf(c);
                String isl = occasion(h);
                String hol = Holidays.of(country, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, day);
                boolean isToday = c.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                        && c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR);
                cell.setBackground(round(h[1] == 8 ? 0x4D2D6B5A : 0x12FFFFFF, isToday ? 0xFFFFFFFF : 0, 10));
                cell.setPadding(dp(8), dp(5), dp(8), dp(5));
                TextView num = text(18, Typeface.BOLD, 0xFFFFFFFF);
                num.setText(Integer.toString(day));
                cell.addView(num, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START));
                TextView hd = text(11, Typeface.NORMAL, accent);
                hd.setText(Integer.toString(h[2]));
                cell.addView(hd, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END));
                String name = isl != null ? isl : hol;
                if (name != null) {
                    int color = isl != null ? islamicColor : holidayColor;
                    TextView ev = text(10, Typeface.BOLD, color);
                    ev.setText(name);
                    ev.setMaxLines(1);
                    ev.setEllipsize(TextUtils.TruncateAt.END);
                    cell.addView(ev, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START));
                    listed += listItem(c, name, color, l, isl != null && hol != null ? hol : null);
                }
            }
            grid.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        if (listed == 0) {
            TextView none = text(14, Typeface.NORMAL, 0xB3FFFFFF);
            none.setText(getString(R.string.nothing_this_month));
            list.addView(none);
        }
    }

    /** One line in "This month": the date in its colour, the name under it; a holiday on the same day after it. */
    private int listItem(Calendar c, String name, int color, Locale l, String alsoHoliday) {
        TextView when = text(13, Typeface.BOLD, color);
        when.setText(new SimpleDateFormat("EEE d MMM", l).format(c.getTime()));
        when.setPadding(0, dp(8), 0, dp(2));
        list.addView(when);
        TextView what = text(16, Typeface.NORMAL, 0xF2FFFFFF);
        what.setText(alsoHoliday == null ? name : name + " \u00b7 " + alsoHoliday);
        list.addView(what);
        return 1;
    }

    private TextView legendItem(LinearLayout legend, int color, String label) {
        View d = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        d.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
        lp.rightMargin = dp(8);
        legend.addView(d, lp);
        TextView t = text(13, Typeface.NORMAL, 0xCCFFFFFF);
        t.setText(label);
        t.setPadding(0, 0, dp(28), 0);
        legend.addView(t);
        return t;
    }

    private GradientDrawable round(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(radiusDp));
        g.setColor(fill);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    private TextView text(float sp, int style, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif", style));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
