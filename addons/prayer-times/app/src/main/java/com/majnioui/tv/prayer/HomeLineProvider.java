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
 * docs/modules.md): the prayer it is on with its azan time, today's weather under it, then the countdown to its
 * azan, then to its iqamah, then "Pray Dhuhr now" for iqamah_live_minutes, before it moves on to the next prayer
 * ({@link HomeLineStage#stage}); and the day's five prayers as a line (day_line). The owner turns it on by naming this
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
        // The setup apps ask which hadith language was chosen here, so an update keeps it.
        if ("/hadith_lang".equals(uri.getPath())) {
            MatrixCursor lang = new MatrixCursor(new String[] {"hadith_lang"});
            String chosen = getContext() == null ? "" : Choices.hadithLang(getContext());
            if (!chosen.isEmpty()) lang.addRow(new Object[] {chosen});
            return lang;
        }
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
        // Today's adhan times (the azan plays at these) and iqamah times, as minutes after midnight. Iqamah is -1
        // where there is none (no masjid timetable and the Iqamah setting off).
        int n = PrayerScheduler.NAMES.length;
        int[] adhan = new int[n], iq = new int[n];
        for (int i = 0; i < n; i++) {
            adhan[i] = p.getInt("min_" + PrayerScheduler.NAMES[i], -1);
            if (adhan[i] < 0) return out;
            iq[i] = p.getInt("iqamah_" + PrayerScheduler.NAMES[i], -1);
        }
        int live = Math.max(1, ctx.getResources().getInteger(R.integer.iqamah_live_minutes));
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        Calendar day = (Calendar) now.clone();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);

        int[] st = HomeLineStage.stage(adhan, iq, live, nowMin);
        int k = st[0];
        String pname = ctx.getString(PrayerScheduler.NAME_RES[k]);
        String weather = HomeWeather.get(ctx);
        int lit = st[4] == 0 ? k : -1;   // tomorrow's Fajr is not on today's line
        String dayLine = dayLine(ctx, day, adhan, lit);
        if (st[1] == HomeLineStage.LIVE) {
            // From the iqamah (or the azan, without one), for iqamah_live_minutes:
            // "DHUHR · IQAMAH 12:45 PM / the weather / ● Pray Dhuhr now" (pulsing).
            String top = iq[k] >= 0 && st[2] == iq[k]
                    ? ctx.getString(R.string.home_line_iqamah, pname, clock(ctx, st[2]))
                    : pname + " " + clock(ctx, adhan[k]);
            out.addRow(new Object[] {top, pname, at(day, st[2]), at(day, st[3]), ctx.getColor(R.color.accent), "prayer",
                    30, weather, ctx.getString(R.string.home_line_time_for, pname), dayLine});
        } else {
            // Waiting for the azan: "DHUHR 12:20 PM / weather / Dhuhr in 5h 15m". From the azan until the iqamah:
            // "DHUHR 12:20 PM / weather / Iqamah 12:45 PM · in 25m". The home screen adds "in 25m" after the word.
            String word = st[1] == HomeLineStage.TO_IQAMAH ? ctx.getString(R.string.home_line_iqamah_at, clock(ctx, st[2])) : pname;
            long startMs = at(day, st[2]);
            out.addRow(new Object[] {pname + " " + clock(ctx, adhan[k]), word, startMs, startMs + 60_000L,
                    ctx.getColor(R.color.accent), "prayer", 30, weather, "", dayLine});
        }
        // Redraw at the next change: an azan, an iqamah, the end of a "Pray now", or newer weather. The home screen
        // reads this only while it is on screen, so nothing repeats behind another app.
        int change = Integer.MAX_VALUE;
        for (int i : HomeLineStage.DAY) {
            for (int t : new int[] {adhan[i], iq[i], (iq[i] > adhan[i] ? iq[i] : adhan[i]) + live}) {
                if (t > nowMin) change = Math.min(change, t);
            }
        }
        if (change == Integer.MAX_VALUE) change = 1440;   // midnight: tomorrow's times
        scheduleTick(ctx, Math.min(at(day, change), HomeWeather.next(System.currentTimeMillis())) + 2_000L);
        return out;
    }

    /**
     * day_line for the home screen: one prayer a line, "Asr TAB 3:39 PM TAB epoch ms TAB now", with "now" on the
     * current prayer ({@code current}, a NAMES index; -1 for none, e.g. after Isha's time has ended).
     */
    static String dayLine(Context ctx, Calendar day, int[] adhan, int current) {
        StringBuilder b = new StringBuilder();
        for (int k : HomeLineStage.DAY) {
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
