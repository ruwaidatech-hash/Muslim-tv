package com.majnioui.tv.prayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;

/**
 * Plays the azan once, in the foreground, while the screen is on. It asks for transient audio focus, so
 * the app that was playing (Netflix, YouTube, live TV) pauses or ducks and resumes when the azan ends.
 *
 * The sound is looked up in this order, first "azan_<prayer>" (azan_fajr, azan_dhuhr...) and then "azan":
 *   1. a file pushed to the TV: /sdcard/Android/data/com.majnioui.tv.prayer/files/azan.mp3 (no rebuild needed)
 *   2. a file built into the APK: app/src/main/res/raw/azan.mp3
 *   3. the TV's notification sound, so a missing file still gives a signal
 */
public class AzanService extends Service {
    private static final String TAG = "AzanService";
    public static final String ACTION_PLAY = "com.majnioui.tv.prayer.AZAN_PLAY";
    public static final String ACTION_STOP = "com.majnioui.tv.prayer.AZAN_STOP";
    /** Sent when playback ends, so the alert card can close. */
    public static final String ACTION_FINISHED = "com.majnioui.tv.prayer.AZAN_FINISHED";
    private static final String CHANNEL_ID = "azan_playing";
    private static final int NOTIFICATION_ID = 2001;

    private static volatile boolean playing;
    /**
     * When the azan playing now must have ended (elapsedRealtime): its length plus a minute. Past it, the
     * azan counts as over whatever the player says, so a player that never reports its end cannot silence every
     * later prayer (it did on a Sony VU31: one stuck azan, then Fajr, Dhuhr and Asr all skipped as "still playing").
     */
    private static volatile long playingUntil;
    /** The longest any azan may hold the TV, when the file's length is unknown or absurd. */
    private static final long MAX_MS = 15 * 60_000L;
    /** The prayer whose azan started last, and when (elapsedRealtime): each prayer's azan plays once. */
    private static volatile String lastName;
    private static volatile long lastAt;
    /** On a play intent: the test button, which may repeat a prayer that just played. */
    static final String EXTRA_MANUAL = "manual";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable overrun = () -> {
        Log.w(TAG, "Azan ran past its length: stopped");
        finishPlayback();
    };
    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focusRequest;
    /** Switching the TV off ends the azan, mandatory or not. */
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (playing) finishPlayback();
        }
    };
    private boolean screenOffRegistered;

    /** Mandatory azan: nothing but the remote stops it while it plays, and no other app can take the sound. */
    public static boolean mandatory(Context ctx) {
        return ctx.getResources().getBoolean(R.bool.azan) && ctx.getResources().getBoolean(R.bool.azan_mandatory);
    }

    public static boolean isPlaying() {
        return playing && SystemClock.elapsedRealtime() < playingUntil;
    }

    public static void play(Context ctx, String prayerName) {
        play(ctx, prayerName, false);
    }

    /** {@code manual}: the test button; otherwise a prayer's azan that already started is not started again. */
    public static void play(Context ctx, String prayerName, boolean manual) {
        Intent i = new Intent(ctx, AzanService.class).setAction(ACTION_PLAY)
                .putExtra(PrayerScheduler.EXTRA_PRAYER_NAME, prayerName).putExtra(EXTRA_MANUAL, manual);
        try {
            ctx.startForegroundService(i);
        } catch (Exception e) {
            Log.w(TAG, "start: " + e);
        }
    }

    /** The service whose azan is playing now, for Left and Right on the azan card. */
    private static volatile AzanService live;

    /** Moves the azan playing by ms (back when negative); false when none plays. */
    static boolean seek(int ms) {
        AzanService s = live;
        MediaPlayer mp = s == null ? null : s.player;
        if (mp == null) return false;
        try {
            mp.seekTo(Math.max(0, Math.min(mp.getDuration() - 1000, mp.getCurrentPosition() + ms)));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void stop(Context ctx) {
        if (!isPlaying()) return;
        try {
            ctx.startService(new Intent(ctx, AzanService.class).setAction(ACTION_STOP));
        } catch (Exception e) {
            Log.w(TAG, "stop: " + e);
        }
    }

    /** The screen is on: the TV is being used (not standby). */
    public static boolean screenOn(Context ctx) {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(action)) {
            finishPlayback();
            return START_NOT_STICKY;
        }
        String name = intent != null ? intent.getStringExtra(PrayerScheduler.EXTRA_PRAYER_NAME) : null;
        goForeground(name);
        if (isPlaying() && player != null) return START_NOT_STICKY;
        boolean manual = intent != null && intent.getBooleanExtra(EXTRA_MANUAL, false);
        if (!manual && name != null && name.equals(lastName) && SystemClock.elapsedRealtime() - lastAt < MAX_MS) {
            // The alarm and the azan box both ask for the same prayer; one may come after the azan ended.
            // It played once: leave a player still going alone, and otherwise close the box.
            Log.i(TAG, "Azan for " + name + " already played, not again");
            if (player == null) finishPlayback();
            return START_NOT_STICKY;
        }
        if (playing) {
            // Marked as playing, but past its end or without a player in this service: let it go and play this one.
            Log.w(TAG, "A stuck azan was let go before " + name);
            releasePlayer();
        }
        if (getResources().getBoolean(R.bool.azan_only_when_screen_on) && !screenOn(this)) {
            Log.i(TAG, "Screen is off, azan skipped");
            finishPlayback();
            return START_NOT_STICKY;
        }
        start(name);
        return START_NOT_STICKY;
    }

    private void goForeground(String name) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, getString(R.string.azan_channel),
                NotificationManager.IMPORTANCE_LOW);
        ch.setSound(null, null);
        nm.createNotificationChannel(ch);
        PendingIntent stopPi = PendingIntent.getService(this, 0,
                new Intent(this, AzanService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        int idx = PrayerScheduler.getPrayerIndex(name);
        String label = idx >= 0 ? getString(PrayerScheduler.NAME_RES[idx]) : getString(R.string.app_name);
        Notification.Builder nb = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.icon)
                .setContentTitle(getString(R.string.azan_playing, label))
                .setOngoing(true);
        if (!mandatory(this)) {
            nb.setContentIntent(stopPi)
                    .addAction(new Notification.Action.Builder(null, getString(R.string.azan_stop), stopPi).build());
        }
        Notification n = nb.build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }
    }

    private void start(String name) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        audio = getSystemService(AudioManager.class);
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(change -> {
                    // Another app took the sound for good: stop politely, unless the azan is mandatory.
                    if (change == AudioManager.AUDIOFOCUS_LOSS && !mandatory(this)) finishPlayback();
                })
                .build();
        audio.requestAudioFocus(focusRequest);
        try {
            registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
            screenOffRegistered = true;
        } catch (Exception e) {
            Log.w(TAG, "screen-off receiver: " + e);
        }

        player = new MediaPlayer();
        player.setAudioAttributes(attrs);
        try {
            setSource(player, name);
            float vol = Choices.azanVolume(this) / 100f;
            player.setVolume(vol, vol);
            player.setOnCompletionListener(mp -> finishPlayback());
            player.setOnErrorListener((mp, what, extra) -> {
                Log.w(TAG, "MediaPlayer error " + what + "/" + extra);
                finishPlayback();
                return true;
            });
            player.prepare();
            player.start();
            live = this;
            lastName = name;
            lastAt = SystemClock.elapsedRealtime();
            int length = player.getDuration();
            // A length under a minute is not an azan's: some players misread a file's length, so allow the most.
            long limit = length >= 60_000 ? Math.min(MAX_MS, length + 60_000L) : MAX_MS;
            playingUntil = SystemClock.elapsedRealtime() + limit;
            playing = true;
            main.postDelayed(overrun, limit);
            Log.i(TAG, "Azan started for " + name);
        } catch (Exception e) {
            Log.w(TAG, "play: " + e);
            finishPlayback();
        }
    }

    private void setSource(MediaPlayer mp, String prayer) throws Exception {
        // A file for this prayer (azan_fajr, azan_dhuhr, azan_asr, azan_maghrib, azan_isha) wins over "azan".
        String own = prayer != null ? "azan_" + prayer.toLowerCase(java.util.Locale.ROOT) : "azan";
        String[] names = {own, "azan"};
        File dir = getExternalFilesDir(null);
        for (String n : names) {
            if (dir != null) {
                for (String ext : new String[] {".mp3", ".m4a", ".ogg"}) {
                    File f = new File(dir, n + ext);
                    if (f.canRead() && f.length() > 0) {
                        mp.setDataSource(f.getAbsolutePath());
                        return;
                    }
                }
            }
            int res = getResources().getIdentifier(n, "raw", getPackageName());
            if (res != 0) {
                mp.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/" + res));
                return;
            }
        }
        Log.w(TAG, "No azan file found, using the notification sound");
        mp.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
    }

    private void finishPlayback() {
        if (live == this) live = null;
        releasePlayer();
        sendBroadcast(new Intent(ACTION_FINISHED).setPackage(getPackageName()));
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /** Stops and frees the player, the sound and the screen-off watch, and marks the azan as over. */
    private void releasePlayer() {
        playing = false;
        playingUntil = 0;
        main.removeCallbacks(overrun);
        if (screenOffRegistered) {
            try {
                unregisterReceiver(screenOff);
            } catch (Exception ignored) {
            }
            screenOffRegistered = false;
        }
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
        if (audio != null && focusRequest != null) audio.abandonAudioFocusRequest(focusRequest);
    }

    @Override
    public void onDestroy() {
        main.removeCallbacks(overrun);
        if (player != null) finishPlayback();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
