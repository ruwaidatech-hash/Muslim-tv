package com.majnioui.tv.prayer;

import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.Test;

/**
 * The times worked out on the TV against Aladhan's own answers (fetched in 2026 with the same method, Asr school
 * and high-latitude rule the app sends): every time within a minute. Covers each region's method, both Asr
 * schools, Ramadan in Makkah, summer nights far north and the southern hemisphere.
 */
public class PrayerCalcTest {
    private static final String[] NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    // city, lat, lon, method, school, time zone, date, Hijri month, Aladhan's Fajr..Isha
    private static final String[][] ALADHAN = {
            {"Mecca", "21.4225", "39.8262", "4", "0", "Asia/Riyadh", "2026-03-05", "9", "05:22,06:38,12:32,15:53,18:26,20:26"},
            {"Istanbul", "41.0082", "28.9784", "13", "1", "Europe/Istanbul", "2026-09-20", "4", "05:17,06:42,13:03,17:21,19:12,20:32"},
            {"Berlin", "52.52", "13.405", "13", "1", "Europe/Berlin", "2026-07-05", "1", "02:39,04:44,13:16,18:52,21:38,23:35"},
            {"London", "51.5074", "-0.1278", "15", "0", "Europe/London", "2026-03-20", "10", "04:30,06:03,12:08,15:24,18:14,19:31"},
            {"London", "51.5074", "-0.1278", "15", "0", "Europe/London", "2026-06-20", "1", "02:44,04:43,13:02,17:25,21:21,22:41"},
            {"Paris", "48.8566", "2.3522", "12", "0", "Europe/Paris", "2026-09-05", "3", "06:01,07:13,13:49,17:30,20:25,21:36"},
            {"Oslo", "59.9139", "10.7522", "3", "0", "Europe/Oslo", "2026-06-20", "1", "02:21,03:54,13:19,18:00,22:44,00:11"},
            {"Toronto", "43.6532", "-79.3832", "2", "0", "America/Toronto", "2026-12-20", "7", "06:20,07:47,12:15,14:26,16:43,18:10"},
            {"Dhaka", "23.8103", "90.4125", "1", "1", "Asia/Dhaka", "2026-04-05", "10", "04:30,05:47,12:01,16:29,18:16,19:32"},
            {"Jakarta", "-6.2088", "106.8456", "20", "0", "Asia/Jakarta", "2026-01-05", "7", "04:19,05:44,11:58,15:24,18:12,19:28"},
            {"Dubai", "25.2048", "55.2708", "16", "0", "Asia/Dubai", "2026-11-20", "6", "05:19,06:39,12:07,15:09,17:33,18:50"},
            {"Tehran", "35.6892", "51.389", "7", "0", "Asia/Tehran", "2026-08-05", "2", "03:40,05:15,12:10,15:58,19:25,20:18"},
            {"Casablanca", "33.5731", "-7.5898", "21", "0", "Africa/Casablanca", "2026-10-05", "4", "05:00,06:27,12:24,15:40,18:15,19:27"},
            {"Moscow", "55.7558", "37.6173", "14", "0", "Europe/Moscow", "2026-06-20", "1", "02:01,03:44,12:31,17:03,21:18,22:54"},
            {"Lisbon", "38.7223", "-9.1393", "22", "0", "Europe/Lisbon", "2026-02-20", "9", "05:53,07:21,12:55,15:52,18:23,19:40"},
            {"Sydney", "-33.8688", "151.2093", "3", "0", "Australia/Sydney", "2026-07-20", "2", "05:28,06:56,12:02,14:47,17:07,18:30"},
            {"Glasgow", "55.8642", "-4.2518", "15", "0", "Europe/London", "2026-04-30", "11", "03:50,05:36,13:14,17:19,20:54,22:01"},
            {"Anchorage", "61.2181", "-149.9003", "2", "0", "America/Anchorage", "2026-07-04", "1", "03:18,04:32,14:04,18:47,23:36,00:50"},
            {"Ushuaia", "-54.8019", "-68.303", "3", "0", "America/Argentina/Ushuaia", "2026-01-15", "7", "03:10,05:23,13:43,18:06,22:02,00:07"},
    };

    @Test
    public void matchesAladhanWithinAMinute() {
        for (String[] r : ALADHAN) {
            LocalDate d = LocalDate.parse(r[6]);
            double zone = d.atTime(12, 0).atZone(ZoneId.of(r[5])).getOffset().getTotalSeconds() / 3600.0;
            int[] got = PrayerCalc.times(Double.parseDouble(r[1]), Double.parseDouble(r[2]), zone, d.getYear(),
                    d.getMonthValue(), d.getDayOfMonth(), Integer.parseInt(r[3]), Integer.parseInt(r[4]),
                    "9".equals(r[7]));
            String[] want = r[8].split(",");
            for (int i = 0; i < want.length; i++) {
                int w = Integer.parseInt(want[i].substring(0, 2)) * 60 + Integer.parseInt(want[i].substring(3));
                int diff = Math.abs(got[i] - w);
                diff = Math.min(diff, 1440 - diff);
                assertTrue(r[0] + " " + r[6] + " " + NAMES[i] + ": got " + PrayerCalc.clock(got[i])
                        + ", Aladhan " + want[i], diff <= 1);
            }
        }
    }

    /** Tromso at midsummer and midwinter: no sunset or no sunrise, so no made-up 00:00 times. */
    @Test
    public void polarDayAndNightAreRefused() {
        for (int month : new int[] {6, 12}) {
            try {
                PrayerCalc.times(69.65, 18.96, month == 6 ? 2 : 1, 2026, month, 21, 3, 0, false);
                org.junit.Assert.fail("expected no times for Tromso in month " + month);
            } catch (IllegalStateException expected) {
                // the page then says it can't reach Aladhan
            }
        }
    }

    @Test
    public void clockIsTwoDigits() {
        assertTrue(PrayerCalc.clock(5 * 60 + 7).equals("05:07"));
    }
}
