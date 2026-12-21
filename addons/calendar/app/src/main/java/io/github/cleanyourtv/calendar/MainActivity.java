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
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Today, on one glass card over the home screen: the weekday, the date, the Hijri date and the next three
 * Islamic occasions (and Ontario holidays, if switched on). Offline. The Hijri date is Umm al-Qura from Android's ICU, with the
 * month names in Egypt's Dar al-Ifta spelling, moved by hijri_offset
 * days (config.xml) if the local moon sighting differs.
 */
public class MainActivity extends Activity {
    /** Egypt's Dar al-Ifta spelling. */
    private static final String[] HIJRI_MONTHS = {"Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Akhir",
            "Jumada al-Ula", "Jumada al-Akhira", "Rajab", "Sha'ban", "Ramadan", "Shawwal",
            "Dhu al-Qa'dah", "Dhu al-Hijjah"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private int accent, islamicColor, holidayColor, hijriOffset;
    private boolean ontario;
    private String renderedFor = "";
    private TextView weekday, day, monthYear, hijri;
    private LinearLayout upcoming;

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
        ontario = getResources().getBoolean(R.bool.ontario_holidays);

        // The window is translucent: the home screen shows through, dimmed, around the card.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x66000000);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(48), dp(44), dp(48), dp(40));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(32));
        bg.setColor(0xF21C1F26);
        bg.setStroke(dp(1), 0x40FFFFFF);
        card.setBackground(bg);
        root.addView(card, new FrameLayout.LayoutParams(dp(420), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        weekday = text(18, Typeface.NORMAL, 0xB3FFFFFF);
        weekday.setLetterSpacing(0.2f);
        card.addView(weekday);
        day = text(96, Typeface.BOLD, 0xFFFFFFFF);
        day.setPadding(0, dp(12), 0, dp(8));
        card.addView(day);
        monthYear = text(26, Typeface.NORMAL, 0xF2FFFFFF);
        card.addView(monthYear);
        hijri = text(22, Typeface.NORMAL, accent);
        hijri.setPadding(0, dp(14), 0, dp(36));
        card.addView(hijri);

        upcoming = new LinearLayout(this);
        upcoming.setOrientation(LinearLayout.VERTICAL);
        card.addView(upcoming);

        setContentView(root);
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

    /** The occasions: Ramadan, Eid al-Fitr, Day of Arafah, Eid al-Adha, Islamic New Year, Day of Ashura. */
    private String occasion(Calendar g) {
        int[] h = hijriOf(g);
        int m = h[1], d = h[2];
        if (m == 8 && d == 1) return getString(R.string.ev_ramadan);
        if (m == 9 && d == 1) return getString(R.string.ev_fitr);
        if (m == 11 && d == 9) return getString(R.string.ev_arafah);
        if (m == 11 && d == 10) return getString(R.string.ev_adha);
        if (m == 0 && d == 1) return getString(R.string.ev_new_year);
        if (m == 0 && d == 10) return getString(R.string.ev_ashura);
        return null;
    }

    private void render() {
        Calendar now = Calendar.getInstance();
        renderedFor = todayKey();
        Locale l = Locale.getDefault();
        weekday.setText(new SimpleDateFormat("EEEE", l).format(now.getTime()).toUpperCase(l));
        day.setText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)));
        monthYear.setText(new SimpleDateFormat("MMMM yyyy", l).format(now.getTime()));
        int[] h = hijriOf(now);
        hijri.setText(h[2] + " " + HIJRI_MONTHS[h[1]] + " " + h[0]);

        upcoming.removeAllViews();
        TextView head = text(14, Typeface.BOLD, 0x99FFFFFF);
        head.setLetterSpacing(0.2f);
        head.setText(getString(R.string.coming_up));
        head.setPadding(0, 0, 0, dp(8));
        upcoming.addView(head);
        Calendar c = (Calendar) now.clone();
        int found = 0;
        for (int i = 0; i < 400 && found < 3; i++) {
            String isl = occasion(c);
            String hol = ontario ? Holidays.ontario(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                    c.get(Calendar.DAY_OF_MONTH)) : null;
            String name = isl != null ? isl : hol;
            if (name != null) {
                LinearLayout line = new LinearLayout(this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setPadding(0, dp(6), 0, dp(6));
                line.addView(dot(isl != null ? islamicColor : holidayColor));
                TextView what = text(19, Typeface.NORMAL, 0xF2FFFFFF);
                what.setText(name);
                what.setMaxLines(1);
                what.setEllipsize(TextUtils.TruncateAt.END);
                line.addView(what, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView when = text(17, Typeface.NORMAL, 0xA6FFFFFF);
                when.setPadding(dp(16), 0, 0, 0);
                when.setText(i == 0 ? getString(R.string.today) : i == 1 ? getString(R.string.tomorrow)
                        : new SimpleDateFormat("d MMM", l).format(c.getTime()));
                line.addView(when);
                upcoming.addView(line);
                found++;
            }
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private View dot(int color) {
        View d = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        d.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
        lp.rightMargin = dp(14);
        d.setLayoutParams(lp);
        return d;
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
