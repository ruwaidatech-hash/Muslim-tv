package com.majnioui.tv.prayer;

/**
 * Prayer times worked out on the TV, for days when Aladhan can't be reached. It is the PrayTimes.org method
 * Aladhan itself uses: the sun's position for the day, then the angle below the horizon each method gives for
 * Fajr and Isha, the shadow length for Asr, and sunset for Maghrib. Same method numbers as Aladhan, the same
 * angle-based rule for high latitudes, and the Moonsighting Committee's seasonal twilight. Plain Java, so the
 * unit tests check it against saved Aladhan answers.
 */
public final class PrayerCalc {
    private PrayerCalc() {
    }

    /** {fajr angle, isha angle (or minutes after Maghrib when ishaMinutes), maghrib angle (0 = sunset)}. */
    private static double[] params(int method) {
        switch (method) {
            case 1: return new double[] {18, 18, 0};
            case 2: return new double[] {15, 15, 0};
            case 4: return new double[] {18.5, -90, 0};
            case 5: return new double[] {19.5, 17.5, 0};
            case 7: return new double[] {17.7, 14, 4.5};
            case 8: return new double[] {19.5, -90, 0};
            case 9: return new double[] {18, 17.5, 0};
            case 10: return new double[] {18, -90, 0};
            case 11: return new double[] {20, 18, 0};
            case 12: return new double[] {12, 12, 0};
            case 13: return new double[] {18, 17, 0};
            case 14: return new double[] {16, 15, 0};
            case 15: return new double[] {18, 18, 0};
            case 16: return new double[] {18.2, 18.2, 0};
            case 17: return new double[] {20, 18, 0};
            case 18: return new double[] {18, 18, 0};
            case 19: return new double[] {18, 17, 0};
            case 20: return new double[] {20, 18, 0};
            case 21: return new double[] {19, 17, 0};
            case 22: return new double[] {18, -77, 0};
            case 23: return new double[] {18, 18, 0};
            default: return new double[] {18, 17, 0};   // 3, Muslim World League
        }
    }

    private static int[] tune(int method) {
        switch (method) {
            case 13: return new int[] {-7, 5, 4, 7};
            case 16: return new int[] {0, 3, 0, 3};
            case 21: return new int[] {0, 5, 0, 5};
            case 22: return new int[] {0, 5, 0, 3};
            case 23: return new int[] {0, 0, 0, 5};
            default: return new int[] {0, 0, 0, 0};
        }
    }

    /**
     * Fajr, Sunrise, Dhuhr, Asr, Maghrib and Isha as minutes after local midnight.
     *
     * @param zoneHours the local clock's offset from UTC that day, in hours
     * @param school    0 standard Asr, 1 Hanafi
     * @param ramadan   true in Ramadan (Umm al-Qura's Isha is two hours after Maghrib then)
     * @throws IllegalStateException on a day the sun does not rise or set (far north or south)
     */
    public static int[] times(double lat, double lon, double zoneHours, int year, int month, int day,
                              int method, int school, boolean ramadan) {
        double[] p = params(method);
        double jDate = julian(year, month, day) - lon / (15 * 24.0);

        // First from rough times of day, then again from the first answer, so the sun is placed at each time.
        double[] at = {5, 6, 12, 13, 18, 18, 18};
        double[] t = at;
        for (int pass = 0; pass < 2; pass++) {
            t = new double[] {
                    angleTime(jDate, lat, p[0], at[0] / 24, true),
                    angleTime(jDate, lat, 0.833, at[1] / 24, true),
                    midDay(jDate, at[2] / 24),
                    asrTime(jDate, lat, school == 1 ? 2 : 1, at[3] / 24),
                    angleTime(jDate, lat, 0.833, at[4] / 24, false),
                    p[2] > 0 ? angleTime(jDate, lat, p[2], at[5] / 24, false) : Double.NaN,
                    p[1] > 0 ? angleTime(jDate, lat, p[1], at[6] / 24, false) : Double.NaN};
            // Where the sun never reaches an angle (summer nights far north) keep the rough time for the next pass.
            for (int i = 0; i < at.length; i++) if (!Double.isNaN(t[i])) at[i] = t[i];
        }
        double fajr = t[0], sunrise = t[1], dhuhr = t[2], asr = t[3], sunset = t[4];
        // Polar day or night: no sunrise or sunset to count from. Say so rather than show 00:00 and skip the azan.
        if (Double.isNaN(sunrise) || Double.isNaN(sunset) || Double.isNaN(asr)) {
            throw new IllegalStateException("The sun does not rise or set here today");
        }
        double maghrib = p[2] > 0 ? t[5] : sunset;
        double isha = t[6];

        double shift = zoneHours - lon / 15;
        fajr += shift;
        sunrise += shift;
        dhuhr += shift;
        asr += shift;
        sunset += shift;
        maghrib += shift;
        isha += shift;

        // Angle-based rule: Fajr and Isha no further from sunrise and sunset than angle/60 of the night.
        double night = fix(sunrise - sunset, 24);
        fajr = highLat(fajr, sunrise, p[0], night, true);
        if (p[1] > 0) isha = highLat(isha, sunset, p[1], night, false);

        // Moonsighting Committee: its seasonal twilight at every latitude, as Aladhan does (checked to 56 N).
        if (method == 15) {
            int doy = dayOfYear(year, month, day);
            fajr = sunrise - morningTwilight(lat, doy, year) / 60.0;
            isha = sunset + eveningTwilight(lat, doy, year) / 60.0;
        }
        // The fixed minutes Aladhan adds for some methods: {sunrise, dhuhr, asr, maghrib}.
        int[] tune = tune(method);
        sunrise += tune[0] / 60.0;
        dhuhr += tune[1] / 60.0;
        asr += tune[2] / 60.0;
        maghrib += tune[3] / 60.0;
        if (p[1] < 0) isha = maghrib + (ramadan && method == 4 ? 120 : -p[1]) / 60.0;

        double[] all = {fajr, sunrise, dhuhr, asr, maghrib, isha};
        int[] out = new int[all.length];
        for (int i = 0; i < all.length; i++) {
            out[i] = (int) Math.floor(fix(all[i] + 0.5 / 60, 24) * 60) % (24 * 60);
        }
        return out;
    }

    // ---- the sun ----

    private static double julian(int year, int month, int day) {
        if (month <= 2) {
            year -= 1;
            month += 12;
        }
        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4);
        return Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;
    }

    /** {declination in degrees, equation of time in hours}. */
    private static double[] sun(double jd) {
        double d = jd - 2451545.0;
        double g = fix(357.529 + 0.98560028 * d, 360);
        double q = fix(280.459 + 0.98564736 * d, 360);
        double l = fix(q + 1.915 * sin(g) + 0.020 * sin(2 * g), 360);
        double e = 23.439 - 0.00000036 * d;
        double ra = Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l))) / 15;
        double eqt = q / 15 - fix(ra, 24);
        double decl = Math.toDegrees(Math.asin(sin(e) * sin(l)));
        return new double[] {decl, eqt};
    }

    private static double midDay(double jDate, double portion) {
        return fix(12 - sun(jDate + portion)[1], 24);
    }

    private static double angleTime(double jDate, double lat, double angle, double portion, boolean beforeNoon) {
        double decl = sun(jDate + portion)[0];
        double noon = midDay(jDate, portion);
        double t = Math.toDegrees(Math.acos((-sin(angle) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat)))) / 15;
        return noon + (beforeNoon ? -t : t);
    }

    private static double asrTime(double jDate, double lat, int factor, double portion) {
        // Aladhan takes the shadow from the sun a day and a half on: matching it, every Asr in a year of 221 places
        // agrees within a minute or two (without it, up to 3 minutes off around the equinoxes). Far north in
        // midwinter that shadow can ask for a sun higher than today's noon sun; then use today's sun.
        double asr = asrAt(jDate, lat, factor, portion, sun(jDate + portion + 1.5)[0]);
        return Double.isNaN(asr) ? asrAt(jDate, lat, factor, portion, sun(jDate + portion)[0]) : asr;
    }

    private static double asrAt(double jDate, double lat, int factor, double portion, double decl) {
        double angle = -Math.toDegrees(Math.atan(1 / (factor + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
        return angleTime(jDate, lat, angle, portion, false);
    }

    private static double highLat(double time, double base, double angle, double night, boolean beforeBase) {
        double portion = angle / 60 * night;
        double diff = beforeBase ? fix(base - time, 24) : fix(time - base, 24);
        if (Double.isNaN(time) || diff > portion) return base + (beforeBase ? -portion : portion);
        return time;
    }

    // ---- Moonsighting Committee (Khalid Shaukat's seasonal twilight), in minutes ----

    private static double morningTwilight(double lat, int doy, int year) {
        double a = 75 + 28.65 / 55 * Math.abs(lat);
        double b = 75 + 19.44 / 55 * Math.abs(lat);
        double c = 75 + 32.74 / 55 * Math.abs(lat);
        double d = 75 + 48.10 / 55 * Math.abs(lat);
        return season(a, b, c, d, sinceSolstice(doy, year, lat));
    }

    private static double eveningTwilight(double lat, int doy, int year) {
        double a = 75 + 25.60 / 55 * Math.abs(lat);
        double b = 75 + 2.050 / 55 * Math.abs(lat);
        double c = 75 - 9.210 / 55 * Math.abs(lat);
        double d = 75 + 6.140 / 55 * Math.abs(lat);
        return season(a, b, c, d, sinceSolstice(doy, year, lat));
    }

    private static double season(double a, double b, double c, double d, int dyy) {
        double adj;
        if (dyy < 91) adj = a + (b - a) / 91 * dyy;
        else if (dyy < 137) adj = b + (c - b) / 46 * (dyy - 91);
        else if (dyy < 183) adj = c + (d - c) / 46 * (dyy - 137);
        else if (dyy < 229) adj = d + (c - d) / 46 * (dyy - 183);
        else if (dyy < 275) adj = c + (b - c) / 46 * (dyy - 229);
        else adj = b + (a - b) / 91 * (dyy - 275);
        return Math.round(adj * 60) / 60.0;
    }

    private static int sinceSolstice(int doy, int year, double lat) {
        boolean leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
        int days = leap ? 366 : 365;
        int d;
        if (lat >= 0) {
            d = doy + 10;
            if (d >= days) d -= days;
        } else {
            d = doy - (leap ? 173 : 172);
            if (d < 0) d += days;
        }
        return d;
    }

    static int dayOfYear(int year, int month, int day) {
        int[] start = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};
        boolean leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
        return start[month - 1] + day + (leap && month > 2 ? 1 : 0);
    }

    // ---- helpers ----

    private static double sin(double deg) {
        return Math.sin(Math.toRadians(deg));
    }

    private static double cos(double deg) {
        return Math.cos(Math.toRadians(deg));
    }

    private static double fix(double a, double b) {
        a = a - b * Math.floor(a / b);
        return a < 0 ? a + b : a;
    }

    /** "HH:mm" for minutes after midnight, as Aladhan writes its times. */
    public static String clock(int minutes) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
