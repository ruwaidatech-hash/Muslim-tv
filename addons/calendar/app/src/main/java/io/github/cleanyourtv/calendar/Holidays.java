package io.github.cleanyourtv.calendar;

import java.util.Calendar;

/** Ontario's public holidays (Employment Standards Act), worked out for any year. */
public final class Holidays {
    private Holidays() {
    }

    /** The holiday's name for a date (month 1-12), or null. */
    public static String ontario(int y, int m, int d) {
        if (m == 1 && d == 1) return "New Year's Day";
        if (m == 2 && d == nthMonday(y, 2, 3)) return "Family Day";
        int[] gf = goodFriday(y);
        if (m == gf[0] && d == gf[1]) return "Good Friday";
        if (m == 5 && d == victoriaDay(y)) return "Victoria Day";
        if (m == 7 && d == 1) return "Canada Day";
        if (m == 8 && d == nthMonday(y, 8, 1)) return "Civic Holiday";
        if (m == 9 && d == nthMonday(y, 9, 1)) return "Labour Day";
        if (m == 10 && d == nthMonday(y, 10, 2)) return "Thanksgiving";
        if (m == 12 && d == 25) return "Christmas Day";
        if (m == 12 && d == 26) return "Boxing Day";
        return null;
    }

    static int nthMonday(int y, int m, int n) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, 1);
        int first = (Calendar.MONDAY - c.get(Calendar.DAY_OF_WEEK) + 7) % 7 + 1;
        return first + 7 * (n - 1);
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
