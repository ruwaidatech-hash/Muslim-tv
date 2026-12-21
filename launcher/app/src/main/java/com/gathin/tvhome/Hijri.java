package com.gathin.tvhome;

import android.icu.util.IslamicCalendar;
import android.icu.util.ULocale;

import java.util.Locale;

/**
 * The Hijri date for hijri_date: Umm al-Qura from Android's own ICU (API 24+), offline, with the month names of
 * the TV's language ("11 Rajab 1448", "১১ রজব ১৪৪৮", "١١ رجب ١٤٤٨").
 */
final class Hijri {
    private Hijri() {
    }

    /** Today, moved by {@code offsetDays} for the local moon sighting. */
    static String today(Locale locale, int offsetDays) {
        IslamicCalendar cal = new IslamicCalendar(ULocale.forLocale(locale));
        cal.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        cal.setTimeInMillis(System.currentTimeMillis());
        if (offsetDays != 0) cal.add(IslamicCalendar.DAY_OF_MONTH, offsetDays);
        // Day, month and year, without the era ICU's own long form adds ("Rajab 11, 1448 AH").
        android.icu.text.SimpleDateFormat d = new android.icu.text.SimpleDateFormat("d MMMM y",
                ULocale.forLocale(locale));
        d.setCalendar(cal);
        return d.format(cal.getTime());
    }
}
