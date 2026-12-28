package com.majnioui.tv.prayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * The azan voices to choose from on the TV, for a slot: "fajr", "all" (Dhuhr to Isha together), or one prayer
 * ("dhuhr", "asr", "maghrib", "isha") that then plays its own voice instead of the shared one. Each voice is played
 * from azan_voices_url (config.xml) to try it, and the one chosen is saved in the app's own folder as azan_fajr.mp3,
 * azan.mp3 or azan_<prayer>.mp3, which AzanService plays before the sound built into the app. Choosing the first
 * line again deletes that file.
 */
final class Voices {
    private static final String TAG = "Voices";
    private static final String PREFS = "voices";

    /**
     * {file name without .mp3, label}, A to Z in each group. Fajr voices have the Fajr words ("as-salatu khayrun
     * min an-nawm"), so they play at Fajr only; a Shia azan plays at all five.
     */
    static final String[][] FAJR = {
            {"fajr", "Fajr adhan (default)"}, {"fajr-abdul-wali-al-arkani", "Sheikh Abdul Wali Al-Arkani"},
            {"fajr-mishary-alafasy", "Sheikh Mishary Rashid Alafasy"}};
    static final String[][] REGULAR = {
            {"sunni-abdul-basit", "Abdul Basit"}, {"sunni-abdul-ghaffar", "Abdul Ghaffar"},
            {"sunni-abdul-hakam", "Abdul Hakam"}, {"sunni-al-hussaini", "Al-Hussaini"},
            {"sunni-alaqsa", "Al-Aqsa adhan"}, {"sunni-bakir-bash", "Bakir Bash"}, {"sunni-egypt", "Egypt adhan"},
            {"sunni-hafez", "Hafez"}, {"sunni-hafiz-murad", "Hafiz Murad"}, {"sunni-halab", "Halab (Aleppo) adhan"},
            {"sunni-madinah", "Madinah adhan"}, {"sunni-makkah", "Makkah adhan"}, {"sunni-minshawi", "Minshawi"},
            {"sunni-naghshbandi", "Naghshbandi"}, {"regular", "Regular azan (default)"}, {"sunni-saber", "Saber"},
            {"sunni-sharif-doman", "Sharif Doman"}, {"sunni-yusuf-islam", "Yusuf Islam"}};
    static final String[][] SHIA = {
            {"shia-aghati", "Aghati (Shia)"}, {"shia-ghalwash", "Ghalwash (Shia)"},
            {"shia-kazem-zadeh", "Kazem Zadeh (Shia)"}, {"shia-moazzen-zadeh", "Moazzen Zadeh (Shia)"},
            {"shia-mohammad-zadeh", "Mohammad Zadeh (Shia)"}, {"shia-rezaeian", "Rezaeian (Shia)"},
            {"shia-rowhani-nejad", "Rowhani Nejad (Shia)"}, {"shia-salimi", "Salimi (Shia)"},
            {"shia-sharif", "Sharif (Shia)"}, {"shia-sobhdel", "Sobhdel (Shia)"},
            {"shia-tasvieh-chi", "Tasvieh-Chi (Shia)"}, {"shia-tookhi", "Tookhi (Shia)"}};
    /** A heading line in the list: its "file" starts with this, and it can't be chosen. */
    static final String HEADING = "#";
    /** How far Left and Right move the voice playing, in milliseconds. */
    static final int SKIP_MS = 15000;

    interface Done {
        void done(boolean ok);
    }

    private static MediaPlayer preview;
    /** The voice being tried, and whether it has started (false while it loads). */
    private static String previewing;
    private static boolean previewStarted;

    private Voices() {
    }

    /** The slots, in the order of the menu. */
    static final String[] SLOTS = {"fajr", "all", "dhuhr", "asr", "maghrib", "isha"};

    /** The voices for a slot, under headings: Fajr's own for Fajr, the regular azan for the others; Shia ones last. */
    static String[][] list(String slot, String fajrHeading, String regularHeading, String shiaHeading) {
        boolean fajr = "fajr".equals(slot);
        String[][] a = fajr ? FAJR : REGULAR;
        String[][] all = new String[a.length + SHIA.length + 2][];
        all[0] = new String[] {HEADING, fajr ? fajrHeading : regularHeading};
        System.arraycopy(a, 0, all, 1, a.length);
        all[a.length + 1] = new String[] {HEADING, shiaHeading};
        System.arraycopy(SHIA, 0, all, a.length + 2, SHIA.length);
        return all;
    }

    static boolean heading(String[] line) {
        return line[0] != null && line[0].startsWith(HEADING);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The chosen voice's file name, or null for the one built into the app. */
    static String chosen(Context c, String slot) {
        String v = prefs(c).getString(slot, null);
        File f = target(c, slot);
        return v != null && f != null && f.isFile() ? v : null;
    }

    static String label(String file) {
        if ("fajr-2".equals(file)) return FAJR[0][1];  // the second Fajr voice became the default, as "fajr"
        for (String[][] l : new String[][][] {FAJR, REGULAR, SHIA}) {
            for (String[] v : l) if (v[0].equals(file)) return v[1];
        }
        return file;
    }

    /** azan_fajr.mp3, azan.mp3 (Dhuhr to Isha) or azan_<prayer>.mp3 in the app's own folder: AzanService looks there first. */
    private static File target(Context c, String slot) {
        File dir = c.getExternalFilesDir(null);
        return dir == null ? null : new File(dir, "all".equals(slot) ? "azan.mp3" : "azan_" + slot + ".mp3");
    }

    private static String url(Context c, String file) {
        String base = c.getString(R.string.azan_voices_url).trim();
        return (base.endsWith("/") ? base : base + "/") + file + ".mp3";
    }

    /** Plays a voice from the internet to try it; another call or stopPreview() stops it. */
    static void preview(Context c, String file) {
        stopPreview();
        MediaPlayer mp = new MediaPlayer();
        preview = mp;
        previewing = file;
        previewStarted = false;
        try {
            float vol = Choices.azanVolume(c) / 100f;
            mp.setVolume(vol, vol);
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            mp.setDataSource(url(c, file));
            mp.setOnPreparedListener(p -> {
                if (preview != p) return;
                p.start();
                previewStarted = true;
            });
            mp.setOnCompletionListener(p -> {
                if (preview == p) stopPreview();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                Log.w(TAG, "preview " + file + ": " + what + "/" + extra);
                if (preview == p) stopPreview();
                return true;
            });
            mp.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "preview: " + e);
        }
    }

    /** The voice being tried, or null. */
    static String previewing() {
        return previewing;
    }

    /** {played ms, length ms} of the voice being tried, or null while it loads or when none plays. */
    static int[] previewProgress() {
        MediaPlayer mp = preview;
        if (mp == null || !previewStarted) return null;
        try {
            return new int[] {mp.getCurrentPosition(), mp.getDuration()};
        } catch (Exception e) {
            return null;
        }
    }

    /** Moves the voice being tried by ms (back when negative); false when none is playing. */
    static boolean seekPreview(int ms) {
        MediaPlayer mp = preview;
        if (mp == null || !previewStarted) return false;
        try {
            int to = Math.max(0, Math.min(mp.getDuration() - 1000, mp.getCurrentPosition() + ms));
            mp.seekTo(to);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The slider moved: the voice being tried follows at once. */
    static void setPreviewVolume(int percent) {
        MediaPlayer mp = preview;
        if (mp == null) return;
        try {
            mp.setVolume(percent / 100f, percent / 100f);
        } catch (Exception ignored) {
            // Released meanwhile.
        }
    }

    static void stopPreview() {
        MediaPlayer mp = preview;
        preview = null;
        previewing = null;
        previewStarted = false;
        if (mp != null) {
            try {
                mp.release();
            } catch (Exception ignored) {
                // Already released.
            }
        }
    }

    /** Built in: the sound that came with the app again. */
    static void useBuiltIn(Context c, String slot) {
        File f = target(c, slot);
        if (f != null && f.exists() && !f.delete()) Log.w(TAG, "could not delete " + f);
        prefs(c).edit().remove(slot).apply();
    }

    /** Downloads the voice and saves it as the azan for the slot; done() on the main thread. */
    static void choose(Context c, String file, String slot, Done done) {
        Context app = c.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            File out = target(app, slot);
            if (out != null) {
                File tmp = new File(out.getParentFile(), out.getName() + ".part");
                HttpURLConnection con = null;
                try {
                    con = (HttpURLConnection) new URL(url(app, file)).openConnection();
                    con.setConnectTimeout(15_000);
                    con.setReadTimeout(30_000);
                    if (con.getResponseCode() == 200) {
                        try (InputStream in = con.getInputStream(); OutputStream o = new FileOutputStream(tmp)) {
                            byte[] buf = new byte[16384];
                            for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
                        }
                        ok = tmp.length() > 10_000 && (!out.exists() || out.delete()) && tmp.renameTo(out);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "download " + file + ": " + e);
                } finally {
                    if (con != null) con.disconnect();
                    if (tmp.exists() && !tmp.delete()) Log.w(TAG, "could not delete " + tmp);
                }
            }
            if (ok) prefs(app).edit().putString(slot, file).apply();
            final boolean result = ok;
            main.post(() -> done.done(result));
        }, "voice-download").start();
    }
}
