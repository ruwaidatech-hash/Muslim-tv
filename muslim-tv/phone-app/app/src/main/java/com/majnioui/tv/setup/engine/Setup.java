package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * muslim-tv/setup.sh and muslim-tv/go-back.sh, as the phone runs them: the same steps, checks and defaults as the
 * Windows setup (city and azan voices picked on the TV, ready-made apps).
 */
public final class Setup {
    public static final String MY_LIST = "my-tv-list.txt";
    public static final String RECORD = "recovery-record.json";

    /** What the family chose on the phone. */
    public static final class Choices {
        public String folder;                 // examples/<folder>
        public Set<Integer> keep = new TreeSet<>();
        public boolean googleTv = true;
        public String lang = "en";
        public int hijriOffset;               // -1 when the local date is a day behind Saudi Arabia's
        public boolean calendar = true;
        /** The city picked on the phone, sent to Prayer Times so the TV does not ask; null when none was picked. */
        public City city;
        public boolean update;                // Update: steps 5 to 7 only
    }

    /** What the phone found on the TV before asking anything. */
    public static final class About {
        public String model = "", brand = "", sdk = "", locale = "";
        /** The hadith language chosen on a TV that already has Muslim TV, or null. */
        public String hadithLang;
        public boolean hasLauncherX;
        public boolean hasMuslimTv;
        /** Android TV or Google TV: the TV build characteristic, or the leanback (TV interface) feature. */
        public boolean isTv;
        public List<Lists.Match> matches = new ArrayList<>();
    }

    private final Tv tv;
    private final Assets assets;
    private final Store store;
    private final Progress progress;
    private final Pictures pictures;

    public Setup(Tv tv, Assets assets, Store store, Progress progress) {
        this(tv, assets, store, progress, null);
    }

    /** pictures: draws the hadith pictures; without it they are read from the assets' hadith/<lang>/ folder. */
    public Setup(Tv tv, Assets assets, Store store, Progress progress, Pictures pictures) {
        this.tv = tv;
        this.assets = assets;
        this.store = store;
        this.progress = progress;
        this.pictures = pictures;
    }

    static String first(String text) {
        for (String l : text.replace("\r", "").split("\n")) {
            String t = l.trim();
            if (!t.isEmpty() && !t.equals("null")) return t;
        }
        return "";
    }

    public About look() throws IOException {
        About a = new About();
        a.model = first(tv.sh("getprop ro.product.model"));
        a.brand = first(tv.sh("getprop ro.product.brand"));
        a.sdk = first(tv.sh("getprop ro.build.version.sdk"));
        a.locale = first(tv.sh("settings get system system_locales; getprop persist.sys.locale"));
        a.hasLauncherX = Install.has(tv.sh("pm list packages -e " + Install.LAUNCHERX), "package:" + Install.LAUNCHERX);
        a.hasMuslimTv = Install.has(tv.sh("pm list packages " + Install.APP), "package:" + Install.APP);
        if (a.hasMuslimTv) a.hadithLang = Lists.chosenLang(tv.sh("content query --uri content://" + Install.PRAYER + ".homeline/hadith_lang 2>/dev/null"));
        String device = first(tv.sh("getprop ro.product.device"));
        a.isTv = first(tv.sh("getprop ro.build.characteristics")).contains("tv");
        if (!a.isTv) a.isTv = tv.sh("pm has-feature android.software.leanback; true").contains("true");
        a.matches = Lists.find(assets, a.brand + " " + a.model + " " + device, 10);
        return a;
    }

    /** The apps the chosen list switches off, for the "Apps to keep" screen. */
    public List<Lists.App> apps(String folder) throws IOException {
        return Lists.apps(assets.text("examples/" + folder + "/debloat.txt"));
    }

    private void step(int n, String title) {
        progress.step(n, 5, title);
        progress.line("== " + title);
    }

    /**
     * Takes the TV from its debugging settings to its Home screen, as a press of Home on the remote would.
     * Debugging stays on, so the phone keeps its connection; but a TV left on that screen (the pairing
     * dialog open) held up the install until Home was pressed by hand.
     */
    void leaveSettings() throws IOException {
        tv.sh("input keyevent KEYCODE_HOME");
        progress.line("The TV went to its Home screen. Leave the remote down until this is done.");
    }

    /** The whole setup, or the update. Throws with a plain reason where a script would stop. */
    public void run(Choices c) throws IOException {
        long t0 = System.currentTimeMillis();
        String sdk = first(tv.sh("getprop ro.build.version.sdk"));
        if (sdk.matches("\\d+") && Integer.parseInt(sdk) < 26) {
            throw new IOException("This TV runs Android SDK " + sdk + "; Muslim TV needs Android 8 (SDK 26) or newer. Nothing was changed.");
        }
        leaveSettings();
        String stockLine = "";
        if (!c.update) {
            step(1, "Backing up the TV, then switching off the apps you don't use");
            String listText = Lists.keep(c.folder, assets.text("examples/" + c.folder + "/debloat.txt"), c.keep);
            List<String> names = Lists.names(listText);
            if (!Lists.core(names).isEmpty()) {
                throw new IOException("The list switches off core Android packages (" + String.join(", ", Lists.core(names)) + "). Nothing was changed.");
            }
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
            store.write("backup/setup-" + stamp + "/packages.txt", tv.sh("pm list packages"));
            store.write("backup/setup-" + stamp + "/disabled-before.txt", tv.sh("pm list packages -d"));
            store.write("backup/setup-" + stamp + "/getprop.txt", tv.sh("getprop"));
            for (String ns : new String[] {"global", "secure", "system"}) {
                store.write("backup/setup-" + stamp + "/settings-" + ns + ".txt", tv.sh("settings list " + ns));
            }
            store.write("backup/setup-" + stamp + "/" + MY_LIST, listText);
            JSONObject existing = null;
            String old = store.read(RECORD);
            if (old != null) {
                try {
                    existing = new JSONObject(old);
                } catch (JSONException e) {
                    throw new IOException("The backup record on this phone cannot be read, so nothing was changed.");
                }
            }
            JSONObject record = Recovery.save(tv, names, existing, progress);
            store.write(RECORD, pretty(record));
            store.write(MY_LIST, listText);
            progress.line("Backup saved on this phone.");
            List<String> still = Disable.run(tv, names, progress);
            if (!still.isEmpty()) {
                throw new IOException(still.size() + " apps would not switch off (" + String.join(", ", still.subList(0, Math.min(3, still.size())))
                        + "). Nothing else was installed; the TV works as before for those.");
            }
        } else {
            String mine = store.read(MY_LIST);
            if (mine != null) stockLine = Lists.stock(mine);
        }

        step(2, "Installing the clean home screen");
        Install.launcher(tv, assets.read("prebuilt/launcher.apk"), c.googleTv, progress);
        Install.screensaver(tv, progress);

        step(3, "Prayer Times, " + (c.calendar ? "Calendar, " : "") + "Weather");
        Map<String, byte[]> apks = new LinkedHashMap<>();
        for (String a : new String[] {"prayer-times", "calendar", "weather"}) {
            if (a.equals("calendar") && !c.calendar) continue;
            apks.put(a, assets.read("prebuilt/" + a + ".apk"));
        }
        Install.addons(tv, apks, c.calendar, c.lang, c.city, progress);

        step(4, "Hadith pictures and your TV's buttons");
        theme(c);

        step(5, "Done");
        progress.line("All installed in " + (System.currentTimeMillis() - t0) / 1000 + " seconds.");
    }

    void theme(Choices c) throws IOException {
        JSONObject cfg = new JSONObject();
        String base = "examples/" + c.folder + "/config.json";
        try {
            if (c.folder != null && assets.exists(base)) cfg = new JSONObject(assets.text(base));
            cfg.put("hijri_date", true);
            cfg.put("hijri_offset", c.hijriOffset);
            cfg.put("volume_pauses_filter", true);
            if (c.googleTv) {
                cfg.put("stock_home_redirect", Install.LAUNCHERX);
                cfg.put("key_filter", cfg.has("app_keys") && cfg.optJSONArray("app_keys") != null && cfg.getJSONArray("app_keys").length() > 0);
                cfg.put("restore_key_services", true);
            }
            cfg.put("wallpaper", true);
            cfg.put("wallpaper_rotation_minutes", 5);
            cfg.put("wallpaper_order", "sequential");
            cfg.put("wallpaper_captions", true);
            cfg.put("wallpaper_dim", 30);
            cfg.put("ambient_glow", false);
            cfg.put("dock_glass", true);
            cfg.put("dock_opacity", 60);
            cfg.put("dock_title", false);
            cfg.put("icon_only_buttons", true);
            cfg.put("day_card", true);
        } catch (JSONException e) {
            throw new IOException("The TV's settings file in the phone app cannot be read: " + e.getMessage());
        }
        Map<String, byte[]> made = new LinkedHashMap<>();
        if (pictures != null) {
            progress.line("Drawing the hadith pictures...");
            made = pictures.make(c.lang);
        } else {
            String dir = "hadith/" + c.lang;
            if (assets.list(dir).length == 0) dir = "hadith/en";
            for (String f : assets.list(dir)) if (f.toLowerCase(Locale.ROOT).endsWith(".jpg")) made.put(f, assets.read(dir + "/" + f));
        }
        List<String> files = new ArrayList<>(made.keySet());
        Collections.sort(files);
        Collections.shuffle(files, new Random());
        Map<String, byte[]> pics = new LinkedHashMap<>();
        int i = 1;
        for (String f : files) pics.put(String.format(Locale.ROOT, "%03d-hadith-%s", i++, f), made.get(f));
        Install.theme(tv, pretty(cfg).getBytes(StandardCharsets.UTF_8), pics, "\n", progress);
    }

    /** muslim-tv/go-back.sh: the apps back on, the TV's own Home back, then Muslim TV's apps removed. */
    public void goBack(String folder) throws IOException {
        leaveSettings();
        step(1, "Switching the TV's own apps back on");
        String listText = store.read(MY_LIST);
        if (listText == null) {
            if (folder == null) throw new IOException("This phone has no record of what it switched off, and no TV list was chosen.");
            listText = assets.text("examples/" + folder + "/debloat.txt");
        }
        String stock = Lists.stock(listText);
        if (stock.isEmpty()) stock = Install.LAUNCHERX;
        List<String> names = Lists.names(listText);
        JSONObject record = null;
        String saved = store.read(RECORD);
        if (saved != null) {
            try {
                record = new JSONObject(saved);
            } catch (JSONException e) {
                throw new IOException("The backup record on this phone cannot be read, so nothing was changed.");
            }
        }
        List<String> plan = Recovery.restoreCommands(names, stock, record, progress);
        List<String> wantOn = new ArrayList<>();
        String wantHome = null;
        for (String cmd : plan) {
            if (cmd.startsWith("pm enable ")) wantOn.add(cmd.substring(10).trim());
            if (cmd.startsWith("cmd package set-home-activity --user 0 ") && !cmd.contains("$")) wantHome = cmd.substring(39).trim();
            tv.sh(cmd);
        }
        Set<String> off = Recovery.packageNames(tv.sh("pm list packages -d --user 0"));
        List<String> stillOff = new ArrayList<>();
        for (String p : wantOn) if (off.contains(p)) stillOff.add(p);
        if (!stillOff.isEmpty()) {
            throw new IOException("These stayed off although Go back switched them on: " + String.join(", ", stillOff) + ". Nothing was removed.");
        }
        step(2, "Giving Home back to the TV");
        String home = Disable.last(tv.sh(Recovery.HOME_QUERY)).trim();
        if ((wantHome != null && !short_(home).equals(short_(wantHome))) || !home.startsWith(stock + "/")) {
            throw new IOException("Home is not the TV's own home screen yet (it reads " + home + "), so nothing was removed. "
                    + "Press Home on the remote, choose the TV's own home and Always, then tap Go back again.");
        }
        step(3, "Removing Muslim TV's apps");
        for (String p : Arrays.asList(Install.PRAYER, "io.github.cleanyourtv.calendar", "io.github.sumyabazar1.weather", Install.APP)) {
            if (Install.has(tv.sh("pm list packages " + p), "package:" + p)) {
                tv.sh("pm uninstall " + p);
                progress.line("Removed " + p + ".");
            }
        }
        tv.sh("input keyevent KEYCODE_HOME");
        step(5, "Done");
    }

    static String pretty(JSONObject o) throws IOException {
        try {
            return o.toString(2);
        } catch (JSONException e) {
            throw new IOException(e.getMessage());
        }
    }

    static String short_(String comp) {
        String[] pa = comp.split("/", 2);
        if (pa.length < 2) return comp;
        String a = pa[1].startsWith(pa[0] + ".") ? pa[1].substring(pa[0].length()) : pa[1];
        return pa[0] + "/" + a;
    }

    /**
     * setup.sh step 8, for the phone: the debugging that was switched on for this goes off again (usb: USB debugging,
     * else Wireless debugging), which also ends this connection.
     */
    public void closeDebugging(boolean usb) {
        try {
            tv.sh("settings put global " + (usb ? "adb_enabled" : "adb_wifi_enabled") + " 0");
        } catch (IOException ignored) {
            // the connection drops as the setting takes effect
        }
    }
}
