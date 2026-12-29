package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The install steps of muslim-tv/setup.sh with ready-made apps (PREBUILT): launcher/build-and-install.sh with its
 * Home guard and rollback, the screensaver check, muslim-tv/install-addons.sh, and tools/theme.sh with
 * tools/theme_restart.py. Each refuses to go on, with a plain reason, where the scripts stop.
 */
final class Install {
    private Install() {
    }

    static final String APP = "com.gathin.tvhome";
    static final String MAIN = APP + "/.MainActivity";
    static final String LAUNCHERX = "com.google.android.apps.tv.launcherx";
    static final String PRAYER = "com.majnioui.tv.prayer";
    static final String TMP = "/data/local/tmp";
    static final List<String> KNOWN_STOCK = Disable.KNOWN_LAUNCHERS;

    static boolean has(String text, String line) {
        for (String l : text.replace("\r", "").split("\n")) if (l.equals(line)) return true;
        return false;
    }

    /** pm install, and on a key mismatch the uninstall and fresh install the scripts do with REPLACE_OTHER_KEY=1. */
    static void installApk(Tv tv, byte[] apk, String pkg, String remote, Progress log) throws IOException {
        tv.write(remote, apk);
        String out = tv.sh("pm install -r " + remote);
        if (out.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")) {
            log.line(pkg + " on the TV was signed with another key: removing it, then installing this one.");
            out = tv.sh("pm uninstall " + pkg + "; pm install " + remote);
        }
        tv.sh("rm -f " + remote);
        if (out.contains("INSTALL_FAILED_OLDER_SDK")) {
            throw new IOException("This TV's Android is too old for " + pkg + " (it needs Android 8 or newer).");
        }
        if (!out.contains("Success")) throw new IOException("The TV did not install " + pkg + ": " + out.trim());
    }

    /** launcher/build-and-install.sh with SKIP_BUILD; googleTv is STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1. */
    static void launcher(Tv tv, byte[] apk, boolean googleTv, Progress log) throws IOException {
        String sdk = tv.sh("getprop ro.build.version.sdk").replaceAll("[^0-9]", "");
        if (!sdk.isEmpty() && Integer.parseInt(sdk) < 26) {
            throw new IOException("This TV runs Android SDK " + sdk + ", and Muslim TV's home screen needs 26 (Android 8) or newer. Nothing was installed.");
        }
        String stock;
        if (googleTv) {
            stock = "none";
        } else {
            String homePkg = Disable.last(tv.sh(Recovery.HOME_QUERY)).split("/", 2)[0];
            if (KNOWN_STOCK.contains(homePkg)) {
                stock = homePkg;
            } else if (homePkg.equals(APP)) {
                stock = "none";   // an update, or choosing the apps again: its own home screen is already off
            } else {
                Set<String> claimants = claimants(tv);
                List<String> found = new ArrayList<>();
                for (String k : KNOWN_STOCK) if (claimants.contains(k)) found.add(k);
                if (homePkg.equals("android") && found.size() == 1) {
                    stock = found.get(0);
                } else {
                    throw new IOException("Could not tell which app is this TV's own home screen (Home is " + homePkg
                            + "), so Muslim TV did not touch it. Please ask for help on Muslim TV's GitHub page, and name your TV.");
                }
            }
        }
        if (stock.equals(LAUNCHERX)) {
            String probe = tv.sh("pm list packages --user 0 com.smartdevice.global.service && pm list users && echo launcherx-guard-probed");
            if (!has(probe, "launcherx-guard-probed")) throw new IOException("The TV did not answer the Google TV Home check. Nothing was installed.");
            int users = probe.split("UserInfo\\{", -1).length - 1;
            if (has(probe, "package:com.smartdevice.global.service") && users > 1) {
                throw new IOException("This Google TV has more than one user and a remote-key service that needs Google's Home: set it up the Google TV way instead.");
            }
        }
        installApk(tv, apk, APP, TMP + "/tvhome.apk", log);
        String start = tv.sh(googleTv ? "am start -W -n " + MAIN
                : "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n " + MAIN);
        if (!start.contains("Status: ok") || Pattern.compile("(?mi)^Error").matcher(start).find()) {
            throw new IOException("The new home screen did not start on the TV, so the TV's own Home was left as it was: " + start.trim());
        }
        tv.sh("pm grant " + APP + " android.permission.ACCESS_FINE_LOCATION 2>/dev/null; echo location-granted");
        tv.sh("cmd package compile -m speed -f " + APP);
        boolean own = !stock.equals("none");
        if (own) tv.sh("pm disable-user --user 0 " + stock);
        boolean setOk = tv.sh("cmd package set-home-activity --user 0 " + MAIN).contains("Success");
        String homeNow = Disable.last(tv.sh(Recovery.HOME_QUERY)).trim();
        if (homeNow.startsWith("android/") && setOk && claimants(tv).contains(APP)) homeNow = APP + "/chooser";
        if (homeNow.startsWith(APP + "/")) {
            log.line("Home is now Muslim TV.");
        } else if (!homeNow.isEmpty() && googleTv) {
            log.line("Google TV's Home answers the Home button; Muslim TV's helper takes it over.");
        } else {
            if (own) {
                tv.sh("pm enable " + stock);
                tv.sh("cmd package set-home-activity --user 0 $(" + Recovery.HOME_QUERY + " " + stock + " | tail -n 1)");
            }
            throw new IOException("Home did not move to Muslim TV (it answers " + (homeNow.isEmpty() ? "nothing" : homeNow)
                    + ")" + (own ? ", so the TV's own home screen was switched back on." : "."));
        }
        if (googleTv) {
            String svc = APP + "/.HomeKeyService";
            tv.sh("cmd appops set " + APP + " AUTO_START allow 2>/dev/null; cmd appops set " + APP + " APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; s=$(settings get secure enabled_accessibility_services); case \"$s\" in *HomeKeyService*) settings put secure enabled_accessibility_services ''; settings put secure accessibility_enabled 0; sleep 1; settings put secure enabled_accessibility_services \"$s\" ;; null|'') settings put secure enabled_accessibility_services " + svc + " ;; *) settings put secure enabled_accessibility_services \"$s:" + svc + "\" ;; esac; settings put secure accessibility_enabled 1; echo HomeKeyService enabled");
        }
        String secure = "android.permission.WRITE_SECURE_SETTINGS";
        String read = "s=$(dumpsys package " + APP + ") && case \"$s\" in *\"DUMP TIMEOUT\"*) ;; *\"" + secure + ": granted=true\"*)";
        String mark, step;
        if (googleTv) {
            step = "pm grant " + APP + " " + secure + " && " + read + " echo restore-granted ;; esac";
            mark = "restore-granted";
        } else {
            step = "pm revoke " + APP + " " + secure + "; " + read + " ;; *\"" + secure + "\"*) echo secure-settings-revoked ;; esac";
            mark = "secure-settings-revoked";
        }
        if (!has(tv.sh(step), mark)) {
            throw new IOException(googleTv ? "The TV did not give the home screen the permission it needs to keep the Home button working."
                    : "The TV did not confirm the home screen's extra permission was taken back.");
        }
    }

    static Set<String> claimants(Tv tv) throws IOException {
        Set<String> out = new TreeSet<>();
        Matcher m = Pattern.compile("([A-Za-z0-9_.]*)/").matcher(tv.sh(Disable.CLAIM_QUERY).replace("\r", ""));
        while (m.find()) if (!m.group(1).isEmpty()) out.add(m.group(1));
        return out;
    }

    /** The screensaver part of setup.sh step 5: Ambient back on, else the launcher's clock. */
    static void screensaver(Tv tv, Progress log) throws IOException {
        if (tv.sh("pm list packages -d com.google.android.apps.tv.dreamx").contains("dreamx")) {
            tv.sh("pm enable --user 0 com.google.android.apps.tv.dreamx");
            log.line("Ambient screensaver switched back on.");
        }
        String saver = tv.sh("settings get secure screensaver_components").replace("\r", "").split("\n")[0].trim();
        String off = tv.sh("pm list packages -d");
        if (saver.isEmpty() || saver.equals("null") || has(off, "package:" + saver.split("/", 2)[0])) {
            tv.sh("settings put secure screensaver_components " + APP + "/.ClockDream; settings put secure screensaver_enabled 1");
            log.line("Screensaver: the clock over the wallpapers.");
        }
    }

    /** muslim-tv/install-addons.sh with PREBUILT. apks: folder name to APK bytes (prayer-times, calendar, weather). */
    static void addons(Tv tv, Map<String, byte[]> apks, boolean calendar, String hadithLang, City city, Progress log)
            throws IOException {
        Map<String, String> pkgs = new LinkedHashMap<>();
        pkgs.put("prayer-times", PRAYER);
        if (calendar) pkgs.put("calendar", "io.github.cleanyourtv.calendar");
        pkgs.put("weather", "io.github.sumyabazar1.weather");
        for (Map.Entry<String, String> e : pkgs.entrySet()) {
            byte[] apk = apks.get(e.getKey());
            if (apk == null) throw new IOException("The phone app is missing its copy of " + e.getKey() + ".");
            installApk(tv, apk, e.getValue(), TMP + "/addon.apk", log);
            if (!tv.sh("pm list packages " + e.getValue()).contains(e.getValue())) {
                throw new IOException("The install of " + e.getValue() + " did not take.");
            }
            log.line("Installed " + e.getKey() + ".");
        }
        tv.sh("appops set " + PRAYER + " SYSTEM_ALERT_WINDOW allow");
        tv.sh("appops set " + PRAYER + " SCHEDULE_EXACT_ALARM allow");
        tv.sh("pm grant " + PRAYER + " android.permission.POST_NOTIFICATIONS");
        tv.sh("cmd deviceidle whitelist +" + PRAYER);
        // Prayer Times' own page takes the hadith language picked for the pictures.
        boolean langOk = hadithLang != null && hadithLang.matches("en|bn|ur|id|tr|fr|ar");
        // Weather takes the same city, so it isn't asked for again on the TV. Prayer Times opens after it, on top.
        if (city != null && pkgs.containsKey("weather")) tv.sh("am start -S -n " + pkgs.get("weather") + "/.WeatherActivity" + city.extras());
        // -S: a Prayer Times page still open from before would only come to the front and miss the new extras.
        tv.sh("am start -S -n " + PRAYER + "/.MainActivity" + (langOk ? " --es hadith_lang " + hadithLang : "")
                + (city == null ? "" : city.extras()));
    }

    // ---- the theme (tools/theme.sh) ----
    static final String DIR = "/sdcard/Android/data/" + APP + "/files";
    static final String URI = "content://" + APP + ".theme";
    static final String NOT_WRITTEN = "cyt-theme-not-written";

    static String stage(String name) {
        return TMP + "/cyt-theme-" + name.replace('/', '-');
    }

    /** theme.sh put(): the provider write, else a copy, then a size check; prints NOT_WRITTEN when neither took. */
    static String put(String name) {
        String st = stage(name), dst = DIR + "/" + name;
        String parent = dst.substring(0, dst.lastIndexOf('/'));
        return "rm -f " + dst + " 2>/dev/null; w=; { o=$(content write --uri " + URI + "/" + name + " < " + st + " 2>&1) && case \"$o\" in *'Unsupported operation'*|*'Error while accessing provider'*) false ;; esac && w=1; } || { mkdir -p " + parent + " 2>/dev/null; cp " + st + " " + dst + " 2>/dev/null && w=1; }; s=$(wc -c 2>/dev/null < " + st + "); rm -f " + st + "; [ -n \"$w\" ] && { { [ -e " + dst + " ] && [ \"$(wc -c < " + dst + ")\" = \"$s\" ]; } || [ \"$(content read --uri " + URI + "/" + name + " 2>/dev/null | wc -c)\" = \"$s\" ]; } || echo " + NOT_WRITTEN + " " + name;
    }

    static String del(String name) {
        return "rm -f " + DIR + "/" + name + " 2>/dev/null; content delete --uri " + URI + "/" + name + " 2>/dev/null";
    }

    static void putFile(Tv tv, String name, byte[] data) throws IOException {
        tv.write(stage(name), data);
        if (has(tv.sh(put(name)), NOT_WRITTEN + " " + name)) {
            throw new IOException("The TV took neither way of saving " + name + " for the home screen. The theme stopped there; run Update again.");
        }
    }

    static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_.-]+$");

    /** Pushes config.json, the wallpapers and captions.txt, then restarts Home (tools/theme.sh). */
    static void theme(Tv tv, byte[] config, Map<String, byte[]> wallpapers, String captions, Progress log) throws IOException {
        if (config.length > 65536) throw new IOException("The theme is larger than the home screen reads (64 KB).");
        for (String n : wallpapers.keySet()) {
            if (!NAME.matcher(n).matches() || n.contains("..")) throw new IOException("Unsupported picture name: " + n);
        }
        tv.sh("mkdir -p " + DIR);
        putFile(tv, "config.json", config);
        tv.sh(del("wallpaper.jpg"));
        tv.sh("rm -f " + DIR + "/wallpapers/*.[jJ][pP][gG] " + DIR + "/wallpapers/*.[jJ][pP][eE][gG] " + DIR + "/wallpapers/*.[pP][nN][gG] " + DIR + "/wallpapers/*.[wW][eE][bB][pP] 2>/dev/null; content delete --uri " + URI + "/wallpapers 2>/dev/null");
        int i = 0;
        for (Map.Entry<String, byte[]> e : wallpapers.entrySet()) {
            putFile(tv, "wallpapers/" + e.getKey(), e.getValue());
            if (++i % 10 == 0) log.line("Pictures sent: " + i + " of " + wallpapers.size());
        }
        if (captions != null && !captions.isEmpty()) {
            putFile(tv, "wallpapers/captions.txt", captions.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } else {
            tv.sh(del("wallpapers/captions.txt"));
        }
        tv.write(stage("theme_revision"), UUID.randomUUID().toString().replace("-", "").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        if (has(tv.sh(put("theme_revision")), NOT_WRITTEN + " theme_revision")) throw new IOException("The TV did not take the theme's revision mark.");
        restartHome(tv);
        log.line("Theme on the TV: " + wallpapers.size() + " pictures.");
    }

    // ---- tools/theme_restart.py ----
    static String shOk(Tv tv, String command) throws IOException {
        String out = tv.sh(command + "; rc=$?; printf '\\n__CYT_THEME_RC__%s\\n' \"$rc\"");
        Matcher m = Pattern.compile("\n__CYT_THEME_RC__(\\d+)\\s*$").matcher(out.replace("\r", ""));
        if (!m.find() || !m.group(1).equals("0")) throw new IOException("A TV command failed while Home restarted.");
        String text = out.replace("\r", "").substring(0, m.start()).trim();
        if (Pattern.compile("(?mi)^\\s*(Error:|Permission Denial:|Security exception:)").matcher(text).find()) {
            throw new IOException("The TV refused a command while Home restarted.");
        }
        return text;
    }

    static Map<String, String> components(String value) throws IOException {
        Map<String, String> found = new LinkedHashMap<>();
        if (value.isEmpty() || value.equals("null")) return found;
        for (String item : value.split(":")) {
            if (!item.matches("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")) throw new IOException("Could not read the accessibility service list.");
            String[] pn = item.split("/", 2);
            String full = pn[0] + "/" + (pn[1].startsWith(".") ? pn[0] + pn[1] : pn[1]);
            found.putIfAbsent(full, item);
        }
        return found;
    }

    static Set<String> bound(String output, int user) throws IOException {
        Set<String> found = new TreeSet<>();
        String[] blocks = output.replace("\r", "").split("(?m)^\\s*\\* ServiceRecord\\{");
        for (int b = 1; b < blocks.length; b++) {
            String block = blocks[b];
            Matcher h = Pattern.compile("^[^\\n]*?\\bu(\\d+) ([A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+)\\}").matcher(block);
            if (!h.find() || Integer.parseInt(h.group(1)) != user) continue;
            if (!Pattern.compile("(?m)^\\s*app=ProcessRecord\\{").matcher(block).find()) continue;
            String[] binds = block.split("(?m)^\\s*\\* IntentBindRecord\\{");
            for (int i = 1; i < binds.length; i++) {
                String binding = binds[i].split("All Connections:", 2)[0];
                Matcher in = Pattern.compile("(?m)^\\s*intent=\\{([^}\\n]*)\\}").matcher(binding);
                if (!in.find()) continue;
                Matcher cmp = Pattern.compile("\\bcmp=([A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+)").matcher(in.group(1));
                Matcher act = Pattern.compile("\\bact=(\\S+)").matcher(in.group(1));
                if (cmp.find() && components(cmp.group(1)).keySet().equals(components(h.group(2)).keySet())
                        && (!act.find() || act.group(1).equals("android.accessibilityservice.AccessibilityService"))
                        && Pattern.compile("(?m)^\\s*binder=(?!null(?:\\s|$))\\S+").matcher(binding).find()
                        && binding.contains("requested=true received=true hasBound=true")
                        && Pattern.compile("Client AppBindRecord\\{[^\\n]*ProcessRecord\\{[^}\\n]*:system/1000\\}").matcher(binding).find()) {
                    found.addAll(components(h.group(2)).keySet());
                    break;
                }
            }
        }
        return found;
    }

    static String settingsCommand(int user, Map<String, String> services, int flag) {
        String value = "'" + String.join(":", services.values()).replace("'", "'\\''") + "'";
        return "settings --user " + user + " put secure enabled_accessibility_services " + value
                + " && settings --user " + user + " put secure accessibility_enabled " + flag;
    }

    static void pause(int s) {
        try {
            Thread.sleep(s * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void restartHome(Tv tv) throws IOException {
        String u = shOk(tv, "am get-current-user");
        if (!u.matches("\\d+")) throw new IOException("Could not tell the TV's current user.");
        int user = Integer.parseInt(u);
        Map<String, String> saved = components(shOk(tv, "settings --user " + user + " get secure enabled_accessibility_services"));
        String enabled = shOk(tv, "settings --user " + user + " get secure accessibility_enabled");
        if (!Arrays.asList("0", "1", "null").contains(enabled)) throw new IOException("Could not read the accessibility switch.");
        Set<String> helpers = new TreeSet<>();
        for (String c : saved.keySet()) if (c.startsWith(APP + "/")) helpers.add(c);
        String home = shOk(tv, "cmd package resolve-activity --brief --user " + user + " -a android.intent.action.MAIN -c android.intent.category.HOME");
        try {
            shOk(tv, "am force-stop --user " + user + " " + APP);
            String start = Disable.last(home).startsWith(APP + "/")
                    ? "-a android.intent.action.MAIN -c android.intent.category.HOME" : "-n " + MAIN;
            shOk(tv, "am start --user " + user + " " + start);
            if (helpers.isEmpty()) return;
            if (!enabled.equals("1")) {
                shOk(tv, settingsCommand(user, saved, 0));
                return;
            }
            pause(1);
            for (int attempt = 0; attempt < 3; attempt++) {
                saved.putAll(components(shOk(tv, "settings --user " + user + " get secure enabled_accessibility_services")));
                shOk(tv, settingsCommand(user, saved, 1));
                pause(1);
                String restore = settingsCommand(user, saved, 1), off = settingsCommand(user, new LinkedHashMap<>(), 0);
                shOk(tv, "cyt_restore() { " + restore + "; }; trap cyt_restore EXIT; trap 'cyt_restore; exit 1' HUP INT TERM; "
                        + off + " && sleep 2; cyt_rc=$?; cyt_restore; cyt_restore_rc=$?; trap - EXIT HUP INT TERM; "
                        + "[ \"$cyt_rc\" -eq 0 ] && [ \"$cyt_restore_rc\" -eq 0 ]");
                int stable = 0;
                for (int i = 0; i < 7; i++) {
                    pause(1);
                    Map<String, String> current = components(shOk(tv, "settings --user " + user + " get secure enabled_accessibility_services"));
                    saved.putAll(current);
                    String flag = shOk(tv, "settings --user " + user + " get secure accessibility_enabled");
                    Set<String> b = bound(shOk(tv, "dumpsys activity services " + APP), user);
                    stable = current.keySet().containsAll(saved.keySet()) && flag.equals("1") && b.containsAll(helpers) ? stable + 1 : 0;
                    if (stable == 3) return;
                }
            }
            shOk(tv, settingsCommand(user, saved, 1));
            throw new IOException("Home restarted, but the remote-button helper did not stay on: check Settings > Accessibility on the TV.");
        } catch (IOException e) {
            if (!helpers.isEmpty()) {
                try {
                    shOk(tv, settingsCommand(user, saved, enabled.equals("1") ? 1 : 0));
                } catch (IOException ignored) {
                    // the first error is the one to report
                }
            }
            throw e;
        }
    }
}
