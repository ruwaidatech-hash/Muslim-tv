package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The record of each listed app's state before anything is switched off, and the plan that puts it back: a port of
 * tools/recovery.py (--save and --commands) for one TV. The phone keeps the record (and a copy goes on the TV), so
 * Go back switches on only what was on before.
 */
public final class Recovery {
    private Recovery() {
    }

    static final Pattern HOME_RE = Pattern.compile("[A-Za-z_][\\w.]*/[\\w.$]+");
    static final Pattern SCALE_RE = Pattern.compile("-?\\d+(\\.\\d+)?");
    static final String[] SETTINGS = {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"};
    static final String CUSTOM_LAUNCHER = "com.gathin.tvhome";
    static final String[] STOCK_LAUNCHERS = {"com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx",
            "com.google.android.leanbacklauncher", "com.mitv.tvhome", "com.droidlogic.mboxlauncher"};
    static final Set<String> NOT_LAUNCHERS = new HashSet<>(List.of("com.google.android.tungsten.setupwraith",
            "com.android.tv.settings", "com.android.settings", "com.android.provision"));
    static final String HOME_QUERY = "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME";

    static Set<String> packageNames(String answer) {
        Set<String> out = new HashSet<>();
        for (String l : answer.split("\r?\n")) if (l.startsWith("package:")) out.add(l.substring(8).trim());
        return out;
    }

    /** {installed, disabled} for user 0, as recovery.query_packages asks. */
    static List<Set<String>> query(Tv tv) throws IOException {
        String scope = " --user 0";
        Set<String> installed = packageNames(tv.sh("pm list packages --user 0"));
        if (installed.isEmpty()) {
            scope = "";
            installed = packageNames(tv.sh("pm list packages"));
        }
        if (installed.isEmpty()) {
            throw new IOException("The TV returned no packages, so nothing was recorded and nothing will be switched off.");
        }
        Set<String> disabled = packageNames(tv.sh("pm list packages -d" + scope));
        return List.of(installed, disabled);
    }

    static String queryHome(Tv tv) throws IOException {
        String answer = tv.sh(HOME_QUERY).trim();
        String[] ls = answer.split("\r?\n");
        String candidate = answer.isEmpty() ? "" : ls[ls.length - 1].trim();
        return HOME_RE.matcher(candidate).matches() ? candidate : null;
    }

    static boolean isChooser(String home) {
        return home != null && !Lists.PACKAGE.matcher(home.split("/", 2)[0]).matches();
    }

    static boolean notALauncher(String home) {
        if (home == null) return false;
        String pkg = home.split("/", 2)[0];
        return NOT_LAUNCHERS.contains(pkg) || Pattern.compile("/\\S*FallbackHome$").matcher(home).find()
                || Pattern.compile("factorytest|factory_test|factorymode", Pattern.CASE_INSENSITIVE).matcher(pkg).find();
    }

    static String state(String name, Set<String> installed, Set<String> disabled) {
        return !installed.contains(name) ? "absent" : disabled.contains(name) ? "disabled" : "enabled";
    }

    /**
     * Reads the TV and returns the record to keep, or brings an existing one up to date (recovery.save and
     * extend_record): entries already recorded are never overwritten, so a second run keeps the state from before
     * the first.
     */
    public static JSONObject save(Tv tv, List<String> names, JSONObject existing, Progress log) throws IOException {
        try {
            if (existing != null) {
                JSONObject states = existing.getJSONObject("packages");
                boolean needed = false;
                for (String n : names) if (states.optString(n, "absent").equals("absent")) needed = true;
                if (!needed) {
                    log.line("Keeping the backup record from " + existing.optString("created") + ".");
                    return existing;
                }
                List<Set<String>> q = query(tv);
                int added = 0;
                for (String n : names) {
                    if (!states.has(n)) {
                        states.put(n, state(n, q.get(0), q.get(1)));
                        added++;
                    } else if (states.getString(n).equals("absent") && state(n, q.get(0), q.get(1)).equals("enabled")) {
                        states.put(n, "enabled");
                        added++;
                    }
                }
                log.line("Keeping the backup record from " + existing.optString("created")
                        + (added > 0 ? " (" + added + " apps added to it)." : "."));
                return existing;
            }
            List<Set<String>> q = query(tv);
            String home = queryHome(tv);
            JSONObject scales = new JSONObject();
            for (String key : SETTINGS) scales.put(key, tv.sh("settings get global " + key).trim());
            if (isChooser(home)) home = null;
            String homePkg = home == null ? null : home.split("/", 2)[0];
            List<String> targets = new ArrayList<>(names);
            if (homePkg != null && !targets.contains(homePkg)) targets.add(homePkg);
            for (String s : STOCK_LAUNCHERS) if (q.get(0).contains(s) && !targets.contains(s)) targets.add(s);
            if (notALauncher(home)) home = null;
            JSONObject packages = new JSONObject();
            int already = 0;
            for (String n : targets) {
                String st = state(n, q.get(0), q.get(1));
                packages.put(n, st);
                if (st.equals("disabled")) already++;
            }
            JSONObject record = new JSONObject();
            record.put("version", 1);
            record.put("created", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(new Date()));
            record.put("home", home == null ? JSONObject.NULL : home);
            record.put("settings", scales);
            record.put("packages", packages);
            log.line("Backup: " + packages.length() + " apps recorded (" + already + " were already off and stay off on Go back).");
            return record;
        } catch (JSONException e) {
            throw new IOException("The backup record could not be read: " + e.getMessage());
        }
    }

    /**
     * This TV's own home screen, which Go back gives Home to: the one recorded before the setup, else the one the
     * list names. Many lists name none, and the closest list can name one this TV doesn't have; then it is the known
     * one that is on the TV, Google TV's first.
     */
    static String ownHome(Tv tv, String named, JSONObject record) throws IOException {
        Set<String> installed = query(tv).get(0);
        String before = record == null || record.isNull("home") ? "" : record.optString("home", "").split("/", 2)[0];
        if (!before.equals(CUSTOM_LAUNCHER) && installed.contains(before)) return before;
        if (installed.contains(named)) return named;
        if (installed.contains(Install.LAUNCHERX)) return Install.LAUNCHERX;
        for (String s : STOCK_LAUNCHERS) if (installed.contains(s)) return s;
        return named.isEmpty() ? Install.LAUNCHERX : named;
    }

    /** The commands that put the recorded states back (recovery.restore_commands), one per line. */
    public static List<String> restoreCommands(List<String> names, String stock, JSONObject record, Progress log) {
        List<String> commands = new ArrayList<>();
        String fallback = stock == null || stock.isEmpty() ? "com.google.android.tvlauncher" : stock;
        String resolveStock = "cmd package set-home-activity --user 0 $(cmd package resolve-activity --brief -a "
                + "android.intent.action.MAIN -c android.intent.category.HOME " + fallback + " | tail -n 1)";
        if (record == null) {
            log.line("No backup record for this TV: switching every listed app on and giving Home back to " + fallback + ".");
            for (String n : names) commands.add("pm enable " + n);
            if (stock != null && !stock.isEmpty()) commands.add("pm enable " + stock);
            commands.add(resolveStock);
            for (String key : SETTINGS) commands.add("settings put global " + key + " 1.0");
            commands.add("pm list packages -d");
            return commands;
        }
        JSONObject states = record.optJSONObject("packages");
        if (states == null) states = new JSONObject();
        int on = 0, left = 0;
        for (Iterator<String> it = states.keys(); it.hasNext(); ) {
            String n = it.next();
            if (states.optString(n).equals("enabled")) {
                commands.add("pm enable " + n);
                on++;
            } else {
                left++;
            }
        }
        String fallbackState = states.has(fallback) ? states.optString(fallback) : null;
        String home = record.isNull("home") ? null : record.optString("home", null);
        if (home != null && !home.split("/", 2)[0].equals(CUSTOM_LAUNCHER)) {
            commands.add("cmd package set-home-activity --user 0 " + home);
        } else if (home != null && !"enabled".equals(fallbackState)) {
            commands.add("cmd package set-home-activity --user 0 " + home);
        } else if (home == null && ("disabled".equals(fallbackState) || "absent".equals(fallbackState))) {
            log.line("Leaving Home alone: none was recorded, and " + fallback + " was " + fallbackState + " then.");
        } else {
            commands.add(resolveStock);
        }
        JSONObject scales = record.optJSONObject("settings");
        for (String key : SETTINGS) {
            String v = scales == null ? "" : scales.optString(key, "").trim();
            if (v.equals("null")) commands.add("settings delete global " + key);
            else if (SCALE_RE.matcher(v).matches()) commands.add("settings put global " + key + " " + v);
        }
        commands.add("pm list packages -d");
        log.line("Restoring the state recorded on " + record.optString("created") + ": switching " + on
                + " apps back on, leaving " + left + " as they were.");
        return commands;
    }
}
