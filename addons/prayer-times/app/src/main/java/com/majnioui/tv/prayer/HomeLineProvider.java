package com.majnioui.tv.prayer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * One line for the Clean Your TV home screen, under the clock (the launcher's game_day contract,
 * docs/modules.md): the current prayer, today's weather under it, then "Maghrib in 1h 20m" counting down to the
 * next prayer, and under it the day's five prayers as a line (day_line). The owner turns it on by naming this
 * package in the launcher's game_day key. Read-only, exported without a permission: it holds only prayer
 * names and times, nothing private.
 */
public class HomeLineProvider extends ContentProvider {
    public static final String AUTHORITY = "com.majnioui.tv.prayer.homeline";
    public static final Uri TURNS = Uri.parse("content://" + AUTHORITY + "/turns");
    private static final String[] COLUMNS = {"top_line", "word", "start_ms", "end_ms", "colour", "calendar", "turn_seconds", "sub_line", "live_line", "day_line"};

    /** Tell the home screen the line changed (new times, or a prayer just began). */
    public static void changed(Context ctx) {
        try {
            ctx.getContentResolver().notifyChange(TURNS, null);
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        MatrixCursor out = new MatrixCursor(COLUMNS);
        Context ctx = getContext();
        if (ctx == null || !ctx.getResources().getBoolean(R.bool.home_line)) return out;
        SharedPreferences p = ctx.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        if (!today.equals(p.getString("cached_date", ""))) {
            // Yesterday's times: fetch today's (the scheduler calls changed() when they arrive).
            if (ctx.getResources().getBoolean(R.bool.reminders)) PrayerScheduler.fetchTimingsAndSchedule(ctx);
            return out;
        }
        // Today's times as minutes after midnight: Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha. begin_: when each prayer's
        // time begins (calculated); min_: the adhan the azan plays at (a masjid's, often later), shown on the line.
        int n = PrayerScheduler.NAMES.length;
        int[] m = new int[n], adhan = new int[n];
        for (int i = 0; i < n; i++) {
            adhan[i] = p.getInt("min_" + PrayerScheduler.NAMES[i], -1);
            m[i] = p.getInt("begin_" + PrayerScheduler.NAMES[i], adhan[i]);
            if (m[i] < 0 || adhan[i] < 0) return out;
        }
        int fajr = m[0], sunrise = m[1], dhuhr = m[2], asr = m[3], maghrib = m[4], isha = m[5];
        // The masjid's iqamah (-1 where there is none, e.g. a city without a masjid timetable).
        int[] iq = new int[n];
        for (int i = 0; i < n; i++) iq[i] = p.getInt("iqamah_" + PrayerScheduler.NAMES[i], -1);
        int liveMin = Math.max(1, ctx.getResources().getInteger(R.integer.iqamah_live_minutes));
        // Each prayer's window, as in Sahih Muslim 612: Fajr from true dawn until sunrise, Dhuhr from zawal until
        // Asr, Asr until sunset, Maghrib until the twilight is gone (Isha), and Isha until the middle of the night
        // (halfway from sunset to the next Fajr). Yesterday's Isha and tomorrow's Fajr use today's times.
        // {name index, start, end} in minutes after today's midnight; the next prayer is the following row.
        int midnight = maghrib + (fajr + 1440 - maghrib) / 2;
        int[][] w = {
            {5, isha - 1440, midnight - 1440},
            {0, fajr, sunrise},
            {2, dhuhr, asr},
            {3, asr, maghrib},
            {4, maghrib, isha},
            {5, isha, midnight},
            {0, fajr + 1440, sunrise + 1440},
        };
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        Calendar day = (Calendar) now.clone();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);

        // From the iqamah, for iqamah_live_minutes: "MAGHRIB · IQAMAH 4:50 PM / the weather / ● Pray Maghrib now" (pulsing).
        for (int i = 0; i < n; i++) {
            if (iq[i] < 0 || i == 1) continue;
            if (iq[i] <= nowMin && nowMin < iq[i] + liveMin) {
                String pname = ctx.getString(PrayerScheduler.NAME_RES[i]);
                long s0 = at(day, iq[i]);
                out.addRow(new Object[] {ctx.getString(R.string.home_line_iqamah, pname, clock(ctx, iq[i])), pname, s0,
                        at(day, iq[i] + liveMin), ctx.getColor(R.color.accent), "prayer", 30, HomeWeather.get(ctx),
                        ctx.getString(R.string.home_line_time_for, pname), dayLine(ctx, day, adhan, i)});
                scheduleTick(ctx, at(day, iq[i] + liveMin) + 2_000L);
                return out;
            }
        }

        int cur = -1, next = -1;
        for (int i = 0; i < w.length; i++) {
            if (w[i][1] <= nowMin && nowMin < w[i][2]) cur = i;
        }
        if (cur >= 0 && cur + 1 < w.length) {
            next = cur + 1;
        } else {
            for (int i = 0; i < w.length; i++) {
                if (w[i][1] > nowMin) {
                    next = i;
                    break;
                }
            }
        }
        if (next < 0) return out;

        // Top line: the current prayer, or "Next prayer" between windows,
        // with its adhan time: "ASR 4:35 PM".
        String top = cur >= 0
                ? ctx.getString(PrayerScheduler.NAME_RES[w[cur][0]]) + " " + clock(ctx, adhan[w[cur][0]])
                : ctx.getString(R.string.home_line_next);
        // Second line: today's weather ("-2°, feels like -7° · Wind 15 km/h NW · Cloudy").
        String weather = HomeWeather.get(ctx);

        // The countdown runs to the next prayer's adhan; the home screen shows that day and time under the top line.
        int k = w[next][0];
        int target = adhan[k] + (w[next][1] >= 1440 ? 1440 : 0) - (w[next][1] < 0 ? 1440 : 0);
        if (target <= nowMin) target = w[next][1];   // its adhan already passed: count to when its time begins
        long startMs = at(day, target);
        // Bottom line: "Maghrib 5:00 PM · in 25m" (the home screen adds "in 25m" after the word).
        String name = ctx.getString(R.string.home_line_next_at, ctx.getString(PrayerScheduler.NAME_RES[k]),
                clock(ctx, target));
        out.addRow(new Object[] {top, name, startMs, startMs + 60_000L,
                ctx.getColor(R.color.accent), "prayer", 30, weather, "",
                dayLine(ctx, day, adhan, cur >= 1 && cur <= 5 ? w[cur][0] : -1)});

        // Redraw at the next change: a window opening or closing, or the adhan.
        int change = Integer.MAX_VALUE;
        for (int[] x : w) {
            if (x[1] > nowMin) change = Math.min(change, x[1]);
            if (x[2] > nowMin) change = Math.min(change, x[2]);
        }
        if (target > nowMin) change = Math.min(change, target);
        for (int i = 0; i < n; i++) if (iq[i] > nowMin) change = Math.min(change, iq[i]);
        if (change != Integer.MAX_VALUE) scheduleTick(ctx, at(day, change) + 2_000L);
        return out;
    }

    /** The five prayers in order, Sunrise left out. */
    private static final int[] DAY = {0, 2, 3, 4, 5};

    /**
     * day_line for the home screen: one prayer a line, "Asr TAB 3:39 PM TAB epoch ms TAB now", with "now" on the
     * current prayer ({@code current}, a NAMES index; -1 for none, e.g. after Isha's time has ended).
     */
    static String dayLine(Context ctx, Calendar day, int[] adhan, int current) {
        StringBuilder b = new StringBuilder();
        for (int k : DAY) {
            if (b.length() > 0) b.append('\n');
            b.append(ctx.getString(PrayerScheduler.NAME_RES[k])).append('\t').append(clock(ctx, adhan[k])).append('\t')
                    .append(at(day, adhan[k])).append('\t').append(k == current ? "now" : "");
        }
        return b.toString();
    }

    private static long at(Calendar day, int minutes) {
        Calendar c = (Calendar) day.clone();
        c.add(Calendar.MINUTE, minutes);
        return c.getTimeInMillis();
    }

    /** "4:35 PM", or "16:35" when the TV is set to 24-hour time. */
    private static String clock(Context ctx, int minutes) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, ((minutes % 1440) + 1440) % 1440 / 60);
        c.set(Calendar.MINUTE, ((minutes % 60) + 60) % 60);
        String pattern = android.text.format.DateFormat.is24HourFormat(ctx) ? "H:mm" : "h:mm a";
        return new SimpleDateFormat(pattern, Locale.ENGLISH).format(c.getTime());
    }

    private static void scheduleTick(Context ctx, long whenMs) {
        android.app.AlarmManager am = ctx.getSystemService(android.app.AlarmManager.class);
        if (am == null) return;
        android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(ctx, 7,
                new android.content.Intent(ctx, HomeLineTick.class),
                android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        // A one-minute window needs no exact-alarm permission and is close enough for a line on the home screen.
        am.setWindow(android.app.AlarmManager.RTC, whenMs, 60_000L, pi);
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
