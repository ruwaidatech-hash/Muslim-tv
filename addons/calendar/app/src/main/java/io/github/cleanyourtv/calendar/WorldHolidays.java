package io.github.cleanyourtv.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Public holidays for Europe's larger Muslim communities (GB England and Wales, FR, DE, IT, ES, NL, BE, SE, AT)
 * and for JP, KR and CN, worked out offline for any year. National days only: regional ones (a German state's,
 * a Spanish region's) are left out. Lunar festivals come from LunarDates, so they show for 2024 to 2050.
 * Korea's substitute days are not shown; Japan's are, as they follow one fixed rule.
 */
final class WorldHolidays {
    private WorldHolidays() {
    }

    static String of(String country, int y, int m, int d) {
        LocalDate day;
        try {
            day = LocalDate.of(y, m, d);
        } catch (java.time.DateTimeException e) {
            return null;
        }
        switch (country) {
            case "GB": return britain(day);
            case "FR": return france(day);
            case "DE": return germany(day);
            case "IT": return italy(day);
            case "ES": return spain(day);
            case "NL": return netherlands(day);
            case "BE": return belgium(day);
            case "SE": return sweden(day);
            case "AT": return austria(day);
            case "JP": return japan(day);
            case "KR": return korea(day);
            case "CN": return china(day);
            default: return null;
        }
    }

    // ---- shared helpers ----

    static LocalDate easter(int y) {
        int[] gf = Holidays.goodFriday(y);
        return LocalDate.of(y, gf[0], gf[1]).plusDays(2);
    }

    /** Days after Easter Sunday: -2 Good Friday, 1 Easter Monday, 39 Ascension, 50 Whit Monday, 60 Corpus Christi. */
    private static boolean easterPlus(LocalDate day, int n) {
        return day.equals(easter(day.getYear()).plusDays(n));
    }

    private static boolean is(LocalDate day, int m, int d) {
        return day.getMonthValue() == m && day.getDayOfMonth() == d;
    }

    private static LocalDate nth(int y, int m, DayOfWeek w, int n) {
        return LocalDate.of(y, m, 1).with(TemporalAdjusters.dayOfWeekInMonth(n, w));
    }

    private static LocalDate last(int y, int m, DayOfWeek w) {
        return LocalDate.of(y, m, 1).with(TemporalAdjusters.lastInMonth(w));
    }

    private static boolean weekend(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    private static boolean lunar(LocalDate day, int which, int offset) {
        int[] md = LunarDates.of(day.getYear(), which);
        if (md == null) return false;
        return day.equals(LocalDate.of(day.getYear(), md[0], md[1]).plusDays(offset));
    }

    // ---- Europe ----

    /** England and Wales bank holidays, with the Monday or Tuesday given when one falls on a weekend. */
    static String britain(LocalDate day) {
        int y = day.getYear();
        LocalDate ny = LocalDate.of(y, 1, 1);
        while (weekend(ny)) ny = ny.plusDays(1);
        if (day.equals(ny)) return "New Year's Day";
        if (easterPlus(day, -2)) return "Good Friday";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (day.equals(nth(y, 5, DayOfWeek.MONDAY, 1))) return "Early May Bank Holiday";
        if (day.equals(last(y, 5, DayOfWeek.MONDAY))) return "Spring Bank Holiday";
        if (day.equals(last(y, 8, DayOfWeek.MONDAY))) return "Summer Bank Holiday";
        // Christmas and Boxing Day each take the next free weekday when they fall on a weekend.
        LocalDate xmas = LocalDate.of(y, 12, 25), boxing = LocalDate.of(y, 12, 26);
        if (xmas.getDayOfWeek() == DayOfWeek.SUNDAY) {
            xmas = LocalDate.of(y, 12, 27);   // Boxing Day keeps Monday the 26th
        } else {
            while (weekend(xmas)) xmas = xmas.plusDays(1);
            while (weekend(boxing) || boxing.equals(xmas)) boxing = boxing.plusDays(1);
        }
        if (day.equals(xmas)) return "Christmas Day";
        if (day.equals(boxing)) return "Boxing Day";
        return null;
    }

    static String france(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 5, 1)) return "Labour Day";
        if (is(day, 5, 8)) return "Victory in Europe Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (easterPlus(day, 50)) return "Whit Monday";
        if (is(day, 7, 14)) return "Bastille Day";
        if (is(day, 8, 15)) return "Assumption Day";
        if (is(day, 11, 1)) return "All Saints' Day";
        if (is(day, 11, 11)) return "Armistice Day";
        if (is(day, 12, 25)) return "Christmas Day";
        return null;
    }

    static String germany(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (easterPlus(day, -2)) return "Good Friday";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 5, 1)) return "Labour Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (easterPlus(day, 50)) return "Whit Monday";
        if (is(day, 10, 3)) return "German Unity Day";
        if (is(day, 12, 25)) return "Christmas Day";
        if (is(day, 12, 26)) return "Second Day of Christmas";
        return null;
    }

    static String italy(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (is(day, 1, 6)) return "Epiphany";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 4, 25)) return "Liberation Day";
        if (is(day, 5, 1)) return "Labour Day";
        if (is(day, 6, 2)) return "Republic Day";
        if (is(day, 8, 15)) return "Ferragosto";
        if (is(day, 11, 1)) return "All Saints' Day";
        if (is(day, 12, 8)) return "Immaculate Conception";
        if (is(day, 12, 25)) return "Christmas Day";
        if (is(day, 12, 26)) return "St Stephen's Day";
        return null;
    }

    /** Spain's national holidays; each region adds its own. */
    static String spain(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (is(day, 1, 6)) return "Epiphany";
        if (easterPlus(day, -2)) return "Good Friday";
        if (is(day, 5, 1)) return "Labour Day";
        if (is(day, 8, 15)) return "Assumption Day";
        if (is(day, 10, 12)) return "National Day";
        if (is(day, 11, 1)) return "All Saints' Day";
        if (is(day, 12, 6)) return "Constitution Day";
        if (is(day, 12, 8)) return "Immaculate Conception";
        if (is(day, 12, 25)) return "Christmas Day";
        return null;
    }

    static String netherlands(LocalDate day) {
        int y = day.getYear();
        if (is(day, 1, 1)) return "New Year's Day";
        if (easterPlus(day, -2)) return "Good Friday";
        if (easterPlus(day, 1)) return "Easter Monday";
        LocalDate kings = LocalDate.of(y, 4, 27);
        if (kings.getDayOfWeek() == DayOfWeek.SUNDAY) kings = kings.minusDays(1);
        if (day.equals(kings)) return "King's Day";
        if (is(day, 5, 5)) return "Liberation Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (easterPlus(day, 50)) return "Whit Monday";
        if (is(day, 12, 25)) return "Christmas Day";
        if (is(day, 12, 26)) return "Second Day of Christmas";
        return null;
    }

    static String belgium(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 5, 1)) return "Labour Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (easterPlus(day, 50)) return "Whit Monday";
        if (is(day, 7, 21)) return "National Day";
        if (is(day, 8, 15)) return "Assumption Day";
        if (is(day, 11, 1)) return "All Saints' Day";
        if (is(day, 11, 11)) return "Armistice Day";
        if (is(day, 12, 25)) return "Christmas Day";
        return null;
    }

    static String sweden(LocalDate day) {
        int y = day.getYear();
        if (is(day, 1, 1)) return "New Year's Day";
        if (is(day, 1, 6)) return "Epiphany";
        if (easterPlus(day, -2)) return "Good Friday";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 5, 1)) return "May Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (is(day, 6, 6)) return "National Day";
        LocalDate midsummer = LocalDate.of(y, 6, 20).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
        if (day.equals(midsummer.minusDays(1))) return "Midsummer Eve";
        if (day.equals(midsummer)) return "Midsummer Day";
        if (day.equals(LocalDate.of(y, 10, 31).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)))) {
            return "All Saints' Day";
        }
        if (is(day, 12, 24)) return "Christmas Eve";
        if (is(day, 12, 25)) return "Christmas Day";
        if (is(day, 12, 26)) return "Boxing Day";
        return null;
    }

    static String austria(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (is(day, 1, 6)) return "Epiphany";
        if (easterPlus(day, 1)) return "Easter Monday";
        if (is(day, 5, 1)) return "Labour Day";
        if (easterPlus(day, 39)) return "Ascension Day";
        if (easterPlus(day, 50)) return "Whit Monday";
        if (easterPlus(day, 60)) return "Corpus Christi";
        if (is(day, 8, 15)) return "Assumption Day";
        if (is(day, 10, 26)) return "National Day";
        if (is(day, 11, 1)) return "All Saints' Day";
        if (is(day, 12, 8)) return "Immaculate Conception";
        if (is(day, 12, 25)) return "Christmas Day";
        if (is(day, 12, 26)) return "St Stephen's Day";
        return null;
    }

    // ---- East Asia ----

    /** Japan's holidays, with the substitute day after one on a Sunday and the citizens' day between two. */
    static String japan(LocalDate day) {
        String base = japanBase(day);
        if (base != null) return base;
        // A holiday on a Sunday gives the next day that is not a holiday.
        for (LocalDate p = day.minusDays(1); japanBase(p) != null; p = p.minusDays(1)) {
            if (p.getDayOfWeek() == DayOfWeek.SUNDAY) return "Substitute Holiday";
        }
        if (day.getDayOfWeek() != DayOfWeek.SUNDAY && japanBase(day.minusDays(1)) != null
                && japanBase(day.plusDays(1)) != null) {
            return "Citizens' Holiday";
        }
        return null;
    }

    static String japanBase(LocalDate day) {
        int y = day.getYear();
        if (is(day, 1, 1)) return "New Year's Day";
        if (day.equals(nth(y, 1, DayOfWeek.MONDAY, 2))) return "Coming of Age Day";
        if (is(day, 2, 11)) return "National Foundation Day";
        if (is(day, 2, 23)) return "Emperor's Birthday";
        if (is(day, 3, equinox(y, 20.8431))) return "Vernal Equinox Day";
        if (is(day, 4, 29)) return "Showa Day";
        if (is(day, 5, 3)) return "Constitution Memorial Day";
        if (is(day, 5, 4)) return "Greenery Day";
        if (is(day, 5, 5)) return "Children's Day";
        if (day.equals(nth(y, 7, DayOfWeek.MONDAY, 3))) return "Marine Day";
        if (is(day, 8, 11)) return "Mountain Day";
        if (day.equals(nth(y, 9, DayOfWeek.MONDAY, 3))) return "Respect for the Aged Day";
        if (is(day, 9, equinox(y, 23.2488))) return "Autumnal Equinox Day";
        if (day.equals(nth(y, 10, DayOfWeek.MONDAY, 2))) return "Sports Day";
        if (is(day, 11, 3)) return "Culture Day";
        if (is(day, 11, 23)) return "Labour Thanksgiving Day";
        return null;
    }

    /** The day of the equinox in Japan, by the formula the National Astronomical Observatory's dates follow (1980-2099). */
    static int equinox(int y, double base) {
        return (int) Math.floor(base + 0.242194 * (y - 1980) - Math.floor((y - 1980) / 4.0));
    }

    /** South Korea's public holidays (substitute days left out). */
    static String korea(LocalDate day) {
        if (is(day, 1, 1)) return "New Year's Day";
        if (lunar(day, LunarDates.KR_SEOLLAL, -1) || lunar(day, LunarDates.KR_SEOLLAL, 1)) return "Seollal holiday";
        if (lunar(day, LunarDates.KR_SEOLLAL, 0)) return "Seollal (Lunar New Year)";
        if (is(day, 3, 1)) return "Independence Movement Day";
        if (is(day, 5, 5)) return "Children's Day";
        if (lunar(day, LunarDates.KR_BUDDHA, 0)) return "Buddha's Birthday";
        if (is(day, 6, 6)) return "Memorial Day";
        if (is(day, 8, 15)) return "Liberation Day";
        if (lunar(day, LunarDates.KR_CHUSEOK, -1) || lunar(day, LunarDates.KR_CHUSEOK, 1)) return "Chuseok holiday";
        if (lunar(day, LunarDates.KR_CHUSEOK, 0)) return "Chuseok";
        if (is(day, 10, 3)) return "National Foundation Day";
        if (is(day, 10, 9)) return "Hangul Day";
        if (is(day, 12, 25)) return "Christmas Day";
        return null;
    }

    /** China's festival days themselves; the official week-long breaks and make-up working days change each year. */
    static String china(LocalDate day) {
        int y = day.getYear();
        if (is(day, 1, 1)) return "New Year's Day";
        if (lunar(day, LunarDates.CN_NEW_YEAR, -1)) return "Spring Festival Eve";
        if (lunar(day, LunarDates.CN_NEW_YEAR, 0)) return "Spring Festival";
        if (is(day, 4, qingming(y))) return "Qingming Festival";
        if (is(day, 5, 1)) return "Labour Day";
        if (lunar(day, LunarDates.CN_DRAGON_BOAT, 0)) return "Dragon Boat Festival";
        if (lunar(day, LunarDates.CN_MID_AUTUMN, 0)) return "Mid-Autumn Festival";
        if (day.getMonthValue() == 10 && day.getDayOfMonth() <= 3) return "National Day";
        return null;
    }

    /** Qingming, the solar term near 5 April, by the usual formula for 2001-2099. */
    static int qingming(int y) {
        int yy = y % 100;
        return (int) Math.floor(yy * 0.2422 + 4.81) - yy / 4;
    }
}
