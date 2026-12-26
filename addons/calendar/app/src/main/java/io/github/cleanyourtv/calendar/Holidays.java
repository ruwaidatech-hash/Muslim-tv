package io.github.cleanyourtv.calendar;

import java.util.Calendar;

/**
 * Public holidays worked out for any year, offline, for the country set in config.xml (holidays): CA-ON (Ontario),
 * CA (Canada's federal holidays), US (federal), AU (Australia's national days), BD, PK and IN (the national days with a fixed date; their Eid
 * holidays are the Islamic occasions MainActivity already marks); the European and East Asian countries are in
 * WorldHolidays. Anything else: none.
 */
public final class Holidays {
    private Holidays() {
    }

    /** The holiday's name for a date (month 1-12) in that country, or null. */
    public static String of(String country, int y, int m, int d) {
        String code = country == null ? "" : country.trim().toUpperCase(java.util.Locale.ROOT);
        switch (code) {
            case "CA-ON":
                return ontario(y, m, d);
            case "CA":
                return canada(y, m, d);
            case "US":
                return us(y, m, d);
            case "AU":
                return australia(y, m, d);
            case "BD":
                return bangladesh(m, d);
            case "PK":
                return pakistan(m, d);
            case "IN":
                return india(m, d);
            default:
                return WorldHolidays.of(code, y, m, d);
        }
    }

    /** Ontario's public holidays (Employment Standards Act), with the Civic Holiday most employers give. */
    public static String ontario(int y, int m, int d) {
        if (m == 1 && d == 1) return "New Year's Day";
        if (m == 2 && d == nthWeekday(y, 2, Calendar.MONDAY, 3)) return "Family Day";
        int[] gf = goodFriday(y);
        if (m == gf[0] && d == gf[1]) return "Good Friday";
        if (m == 5 && d == victoriaDay(y)) return "Victoria Day";
        if (m == 7 && d == 1) return "Canada Day";
        if (m == 8 && d == nthWeekday(y, 8, Calendar.MONDAY, 1)) return "Civic Holiday";
        if (m == 9 && d == nthWeekday(y, 9, Calendar.MONDAY, 1)) return "Labour Day";
        if (m == 10 && d == nthWeekday(y, 10, Calendar.MONDAY, 2)) return "Thanksgiving";
        if (m == 12 && d == 25) return "Christmas Day";
        if (m == 12 && d == 26) return "Boxing Day";
        return null;
    }

    /** Canada's federal statutory holidays. */
    static String canada(int y, int m, int d) {
        if (m == 1 && d == 1) return "New Year's Day";
        int[] gf = goodFriday(y);
        if (m == gf[0] && d == gf[1]) return "Good Friday";
        if (m == 5 && d == victoriaDay(y)) return "Victoria Day";
        if (m == 7 && d == 1) return "Canada Day";
        if (m == 9 && d == nthWeekday(y, 9, Calendar.MONDAY, 1)) return "Labour Day";
        if (m == 9 && d == 30) return "Truth and Reconciliation Day";
        if (m == 10 && d == nthWeekday(y, 10, Calendar.MONDAY, 2)) return "Thanksgiving";
        if (m == 11 && d == 11) return "Remembrance Day";
        if (m == 12 && d == 25) return "Christmas Day";
        if (m == 12 && d == 26) return "Boxing Day";
        return null;
    }

    /** United States federal holidays. */
    static String us(int y, int m, int d) {
        if (m == 1 && d == 1) return "New Year's Day";
        if (m == 1 && d == nthWeekday(y, 1, Calendar.MONDAY, 3)) return "Martin Luther King Jr. Day";
        if (m == 2 && d == nthWeekday(y, 2, Calendar.MONDAY, 3)) return "Presidents' Day";
        if (m == 5 && d == lastWeekday(y, 5, Calendar.MONDAY)) return "Memorial Day";
        if (m == 6 && d == 19) return "Juneteenth";
        if (m == 7 && d == 4) return "Independence Day";
        if (m == 9 && d == nthWeekday(y, 9, Calendar.MONDAY, 1)) return "Labor Day";
        if (m == 10 && d == nthWeekday(y, 10, Calendar.MONDAY, 2)) return "Columbus Day";
        if (m == 11 && d == 11) return "Veterans Day";
        if (m == 11 && d == nthWeekday(y, 11, Calendar.THURSDAY, 4)) return "Thanksgiving";
        if (m == 12 && d == 25) return "Christmas Day";
        return null;
    }

    /**
     * Australia's national public holidays, with the King's Birthday most states keep on the second Monday of June.
     * A holiday that falls on a weekend moves to the Monday, as the states do for New Year's Day and Australia Day.
     */
    static String australia(int y, int m, int d) {
        if (m == 1 && d == mondayIfWeekend(y, 1, 1)) return "New Year's Day";
        if (m == 1 && d == mondayIfWeekend(y, 1, 26)) return "Australia Day";
        int[] gf = goodFriday(y);
        if (m == gf[0] && d == gf[1]) return "Good Friday";
        int[] em = plusDays(y, gf, 3);
        if (m == em[0] && d == em[1]) return "Easter Monday";
        if (m == 4 && d == 25) return "Anzac Day";
        if (m == 6 && d == nthWeekday(y, 6, Calendar.MONDAY, 2)) return "King's Birthday";
        if (m == 12 && d == 25) return "Christmas Day";
        if (m == 12 && d == 26) return "Boxing Day";
        return null;
    }

    /** The day of month m (1-12) a holiday on day d is kept: the Monday after when d is a Saturday or Sunday. */
    static int mondayIfWeekend(int y, int m, int d) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        if (dow == Calendar.SATURDAY) return d + 2;
        if (dow == Calendar.SUNDAY) return d + 1;
        return d;
    }

    static int[] plusDays(int y, int[] md, int days) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, md[0] - 1, md[1]);
        c.add(Calendar.DAY_OF_MONTH, days);
        return new int[] {c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)};
    }

    static String bangladesh(int m, int d) {
        if (m == 2 && d == 21) return "Shaheed Dibosh";
        if (m == 3 && d == 26) return "Independence Day";
        if (m == 4 && d == 14) return "Pohela Boishakh";
        if (m == 5 && d == 1) return "May Day";
        if (m == 12 && d == 16) return "Victory Day";
        if (m == 12 && d == 25) return "Christmas Day";
        return null;
    }

    static String pakistan(int m, int d) {
        if (m == 2 && d == 5) return "Kashmir Solidarity Day";
        if (m == 3 && d == 23) return "Pakistan Day";
        if (m == 5 && d == 1) return "Labour Day";
        if (m == 5 && d == 28) return "Youm-e-Takbeer";
        if (m == 8 && d == 14) return "Independence Day";
        if (m == 11 && d == 9) return "Iqbal Day";
        if (m == 12 && d == 25) return "Quaid-e-Azam Day";
        return null;
    }

    static String india(int m, int d) {
        if (m == 1 && d == 26) return "Republic Day";
        if (m == 8 && d == 15) return "Independence Day";
        if (m == 10 && d == 2) return "Gandhi Jayanti";
        return null;
    }

    /** The day of the month of the nth given weekday (Calendar.MONDAY ...) in month m (1-12). */
    static int nthWeekday(int y, int m, int weekday, int n) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, 1);
        int first = (weekday - c.get(Calendar.DAY_OF_WEEK) + 7) % 7 + 1;
        return first + 7 * (n - 1);
    }

    static int lastWeekday(int y, int m, int weekday) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, 1);
        c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
        while (c.get(Calendar.DAY_OF_WEEK) != weekday) c.add(Calendar.DAY_OF_MONTH, -1);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    /** The Monday before 25 May. */
    static int victoriaDay(int y) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, Calendar.MAY, 24);
        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) c.add(Calendar.DAY_OF_MONTH, -1);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    /** Easter Sunday minus two days, as {month, day}. Anonymous Gregorian algorithm. */
    static int[] goodFriday(int y) {
        int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451, month = (h + l - 7 * m + 114) / 31, day = (h + l - 7 * m + 114) % 31 + 1;
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(y, month - 1, day);
        cal.add(Calendar.DAY_OF_MONTH, -2);
        return new int[] {cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)};
    }
}
