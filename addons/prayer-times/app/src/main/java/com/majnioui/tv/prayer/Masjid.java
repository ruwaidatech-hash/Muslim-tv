package com.majnioui.tv.prayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * The adhan and iqamah times: a masjid's own timetable where config.xml names one, otherwise the azan delay,
 * iqamah and Jumu'ah times the owner set on the TV (Choices).
 *
 * A masjid's own timetable, so the azan on the TV plays when the masjid calls it. Set masjid_timetable_url
 * in config.xml to a site that serves the same JSON as some masjid sites do (the format below):
 * files.prayer.schedule is a list of {month, from, to, Fajr, Dhuhr, Asr, Isha} iqamah times in local clock
 * time, with adhanBeforeIqamah (minutes), maghribIqamahAfterSunset (minutes) and jummah [{label, time}].
 *
 * The adhan is iqamah minus adhanBeforeIqamah; Maghrib's adhan is sunset (Aladhan's Maghrib). On Fridays
 * Dhuhr becomes Jumu'ah at the khutbah time. The schedule covers the whole year and is kept on the TV,
 * re-read at most once a day; with no copy at all the calculated times are used unchanged.
 */
public final class Masjid {
    private static final String TAG = "PrayerMasjid";
    private static final String PREFS = "masjid_prefs";
    private static final long DAY_MS = 24 * 60 * 60_000L;

    private Masjid() {
    }

    public static boolean enabled(Context ctx) {
        return !ctx.getString(R.string.masjid_timetable_url).trim().isEmpty();
    }

    /** Re-reads the timetable if the kept copy is older than a day. Call off the main thread. */
    public static void refresh(Context ctx) {
        if (!enabled(ctx)) return;
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - p.getLong("time", 0) < DAY_MS && p.contains("prayer")) return;
        try {
            JSONObject root = new JSONObject(Place.fetch(ctx.getString(R.string.masjid_timetable_url).trim()));
            JSONObject prayer = root.has("files") ? root.getJSONObject("files").getJSONObject("prayer")
                    : root.getJSONObject("prayer");
            if (prayer.getJSONArray("schedule").length() == 0) throw new IllegalStateException("empty schedule");
            p.edit().putString("prayer", prayer.toString()).putLong("time", System.currentTimeMillis()).apply();
            Log.i(TAG, "Masjid timetable updated");
        } catch (Exception e) {
            Log.w(TAG, "masjid timetable: " + e);
        }
    }

    /**
     * Moves today's prayer times (NAMES order: Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) to the masjid's adhan
     * times. Returns the iqamah times in the same order (null for Sunrise), or null when there is no timetable.
     */
    public static String[] apply(Context ctx, String[] times, int[] minutes) {
        String[] iqamah = applyTimetable(ctx, times, minutes);
        if (iqamah == null) iqamah = applyChoices(ctx, times, minutes);
        saveIqamah(ctx, iqamah);
        return iqamah;
    }

    /** Whether today's times came from the masjid's timetable (the status line names the masjid then). */
    public static boolean timetableInUse(Context ctx) {
        return enabled(ctx) && ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains("prayer");
    }

    /**
     * Without a masjid timetable: what the owner set on the TV (Choices). The azan moves later by the azan delay,
     * Friday's Dhuhr becomes Jumu'ah at its set time, and each iqamah is the azan plus the set minutes (Maghrib's
     * at most 5). Returns the iqamah times, or null when the iqamah is off.
     */
    static String[] applyChoices(Context ctx, String[] times, int[] minutes) {
        int delay = Choices.azanDelay(ctx), after = Choices.iqamahAfter(ctx), jumuah = Choices.jumuah(ctx);
        boolean friday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY;
        return applyChoices(times, minutes, delay, after, friday ? jumuah : -1);
    }

    static String[] applyChoices(String[] times, int[] minutes, int delay, int after, int jumuah) {
        int[] prayers = {0, 2, 3, 4, 5};
        if (delay > 0) {
            for (int i : prayers) {
                minutes[i] += delay;
                times[i] = fmt(minutes[i]);
            }
        }
        if (jumuah >= 0) {
            minutes[2] = jumuah;
            times[2] = fmt(jumuah);
        }
        if (after <= 0) return null;
        String[] iqamah = new String[times.length];
        for (int i : prayers) iqamah[i] = fmt(minutes[i] + (i == 4 ? Math.min(after, 5) : after));
        // Jumu'ah: the khutbah comes before the prayer, so there is no "pray now" at a fixed iqamah.
        if (jumuah >= 0) iqamah[2] = null;
        return iqamah;
    }

    /** Today's iqamah as minutes after midnight (iqamah_Fajr ...; -1 for none), for the home line's "pray now". */
    private static void saveIqamah(Context ctx, String[] iqamah) {
        SharedPreferences.Editor e = ctx.getSharedPreferences(PrayerScheduler.PREFS_NAME, Context.MODE_PRIVATE).edit();
        for (int i = 0; i < PrayerScheduler.NAMES.length; i++) {
            int m = -1;
            if (iqamah != null && i < iqamah.length && iqamah[i] != null) {
                try {
                    m = toMinutes(iqamah[i]);
                } catch (RuntimeException ignored) {
                }
            }
            e.putInt("iqamah_" + PrayerScheduler.NAMES[i], m);
        }
        e.apply();
    }

    private static String[] applyTimetable(Context ctx, String[] times, int[] minutes) {
        if (!enabled(ctx)) return null;
        try {
            String kept = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("prayer", null);
            if (kept == null) return null;
            JSONObject prayer = new JSONObject(kept);
            Calendar now = Calendar.getInstance();
            int month = now.get(Calendar.MONTH) + 1, day = now.get(Calendar.DAY_OF_MONTH);
            JSONObject row = null;
            JSONArray schedule = prayer.getJSONArray("schedule");
            for (int i = 0; i < schedule.length(); i++) {
                JSONObject r = schedule.getJSONObject(i);
                if (r.optInt("month") == month && day >= r.optInt("from") && day <= r.optInt("to")) {
                    row = r;
                    break;
                }
            }
            if (row == null) return null;
            int before = prayer.optInt("adhanBeforeIqamah", 0);
            int maghribAfter = prayer.optInt("maghribIqamahAfterSunset", 5);
            String[] iqamah = new String[times.length];
            String[] keys = {"Fajr", null, "Dhuhr", "Asr", null, "Isha"};
            for (int i = 0; i < keys.length; i++) {
                if (keys[i] == null || !row.has(keys[i])) continue;
                int iq = toMinutes(row.getString(keys[i]));
                iqamah[i] = row.getString(keys[i]);
                minutes[i] = iq - before;
                times[i] = fmt(minutes[i]);
            }
            // Maghrib: adhan at sunset, iqamah a few minutes later.
            iqamah[4] = fmt(minutes[4] + maghribAfter);
            // Friday: Dhuhr is Jumu'ah, the adhan at the khutbah.
            if (now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) {
                JSONArray j = prayer.optJSONArray("jummah");
                if (j != null && j.length() > 0) {
                    minutes[2] = toMinutes(j.getJSONObject(0).getString("time"));
                    times[2] = fmt(minutes[2]);
                    iqamah[2] = j.getJSONObject(j.length() - 1).getString("time");
                }
            }
            return iqamah;
        } catch (Exception e) {
            Log.w(TAG, "apply: " + e);
            return null;
        }
    }

    private static int toMinutes(String hhmm) {
        String[] p = hhmm.trim().split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1].substring(0, 2));
    }

    private static String fmt(int m) {
        m = ((m % 1440) + 1440) % 1440;
        return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60);
    }
}
