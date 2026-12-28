package com.majnioui.tv.prayer;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The hadith pictures on the Muslim TV home screen, redrawn here when the hadith language changes, so one choice
 * changes the hadith everywhere. The pictures go through the home screen's ThemeProvider, which takes them only
 * from an app signed with its own key (com.gathin.tvhome.permission.WRITE_WALLPAPERS). Names and order follow
 * the phone app's Setup.theme: 001-hadith-07.jpg and so on, shuffled.
 */
final class HomePictures {
    static final String PERMISSION = "com.gathin.tvhome.permission.WRITE_WALLPAPERS";
    static final Uri WALLPAPERS = Uri.parse("content://com.gathin.tvhome.theme/wallpapers");

    interface Tick {
        void done(int made, int total);
    }

    private HomePictures() {}

    /** The language the pictures are drawn in: the chosen one, or for "" the TV's when there are pictures in it. */
    static String drawnIn(String chosen) {
        return Choices.pictureLang(chosen, Locale.getDefault().getLanguage());
    }

    /** True when the Muslim TV home screen is installed and lets this app change its pictures. */
    static boolean canChange(Context c) {
        return c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
                && c.getPackageManager().resolveContentProvider(WALLPAPERS.getAuthority(), 0) != null;
    }

    /** The pictures need redrawing: their language is known and differs from the chosen one. */
    static boolean behind(Context c) {
        String shown = Choices.homePicturesLang(c);
        return !shown.isEmpty() && !shown.equals(drawnIn(Choices.hadithLang(c))) && canChange(c);
    }

    /**
     * Draws every picture into this app's cache first, then swaps the home screen's set in one go, so a failure
     * while drawing leaves the old pictures in place. Runs off the main thread.
     */
    static void redraw(Context c, String lang, Tick tick) throws IOException {
        File dir = new File(c.getCacheDir(), "home-pictures");
        clear(dir);
        if (!dir.mkdirs() && !dir.isDirectory()) throw new IOException("No room for the pictures.");
        try {
            HadithArt art = new HadithArt(c);
            int[] made = {0};
            int total = art.count(lang);
            Map<String, byte[]> drawn = art.all(lang, () -> tick.done(++made[0], total));
            List<String> names = new ArrayList<>(drawn.keySet());
            Collections.sort(names);
            Collections.shuffle(names, new Random());
            List<File> files = new ArrayList<>();
            int i = 1;
            for (String n : names) {
                File f = new File(dir, String.format(Locale.ROOT, "%03d-hadith-%s", i++, n));
                try (OutputStream o = new FileOutputStream(f)) {
                    o.write(drawn.get(n));
                }
                files.add(f);
            }
            drawn.clear();
            if (files.isEmpty()) throw new IOException("No hadith in " + lang + ".");
            ContentResolver r = c.getContentResolver();
            // Prove the folder takes and gives up a picture before the old ones go.
            Uri trial = WALLPAPERS.buildUpon().appendPath("000-hadith-trial.jpg").build();
            send(r, files.get(0), trial);
            if (r.delete(trial, null, null) != 1) throw new IOException("The home screen's pictures cannot be replaced.");
            r.delete(WALLPAPERS, null, null);
            for (File f : files) send(r, f, WALLPAPERS.buildUpon().appendPath(f.getName()).build());
            Choices.setHomePicturesLang(c, lang);
        } catch (SecurityException e) {
            throw new IOException("The home screen refused the pictures.", e);
        } finally {
            clear(dir);
        }
    }

    private static void send(ContentResolver r, File f, Uri to) throws IOException {
        try (InputStream in = new FileInputStream(f); OutputStream out = r.openOutputStream(to, "wt")) {
            if (out == null) throw new IOException("The home screen did not take " + f.getName());
            byte[] b = new byte[65536];
            for (int k; (k = in.read(b)) > 0; ) out.write(b, 0, k);
        }
    }

    private static void clear(File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }
}
