package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Switching the listed apps off, with every check tools/disable.sh makes first (its overrides, FORCE_HOME and the
 * like, are not offered): core Android packages refused, setupwraith kept when it owns the Wi-Fi network, the
 * Home guard, the HDMI/AV input drivers, and the apps that open the inputs and Settings. Disabled, never
 * uninstalled, one package per shell call.
 */
final class Disable {
    private Disable() {
    }

    static final String SETUP = "com.google.android.tungsten.setupwraith";
    static final String CLAIM_QUERY = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME";
    static final List<String> KNOWN_LAUNCHERS = List.of("com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx",
            "com.google.android.leanbacklauncher", "com.mitv.tvhome", "com.droidlogic.mboxlauncher");

    static String last(String text) {
        String[] ls = text.replace("\r", "").split("\n");
        for (int i = ls.length - 1; i >= 0; i--) if (!ls[i].isEmpty() || i == 0) return ls[i];
        return "";
    }

    /** The components that answer Home (disable.sh home_claims), or null when the TV names none. */
    static List<String> homeClaims(Tv tv) throws IOException {
        Set<String> out = new TreeSet<>();
        Matcher m = Pattern.compile("(?m)^ *([A-Za-z0-9_.]+/[A-Za-z0-9_.$]+)").matcher(tv.sh(CLAIM_QUERY).replace("\r", ""));
        while (m.find()) out.add(m.group(1));
        return out.isEmpty() ? null : new ArrayList<>(out);
    }

    /** The launchers among those components (disable.sh launchers_in). */
    static List<String> launchersIn(List<String> claims) {
        Set<String> out = new TreeSet<>();
        if (claims == null) return new ArrayList<>();
        for (String c : claims) {
            if (Pattern.compile("/[^ ]*FallbackHome$").matcher(c).find()) continue;
            String p = c.split("/", 2)[0];
            if (Pattern.compile("factorytest|factory_test|factorymode", Pattern.CASE_INSENSITIVE).matcher(p).find()) continue;
            if (p.equals(SETUP) || p.equals("com.android.tv.settings") || p.equals("com.android.settings")
                    || p.equals("com.android.provision")) continue;
            out.add(p);
        }
        return new ArrayList<>(out);
    }

    /**
     * Applies the list. Returns the packages still enabled afterwards that the list switches off (empty when all
     * went), and throws before touching the TV when the list holds a core package.
     */
    static List<String> run(Tv tv, List<String> listNames, Progress log) throws IOException {
        List<String> core = Lists.core(listNames);
        if (!core.isEmpty()) {
            throw new IOException("The list switches off core Android or TV packages (" + String.join(", ", core)
                    + "), and without them the TV may not start again. Nothing was changed.");
        }
        List<String> pkgs = new ArrayList<>(new LinkedHashSet<>(listNames));

        // setupwraith owns the saved Wi-Fi network on some Google TVs: switched off, the TV drops off Wi-Fi.
        if (pkgs.contains(SETUP)) {
            String wifi;
            try {
                wifi = tv.sh("dumpsys wifi");
            } catch (IOException e) {
                wifi = "";
            }
            List<String> owners = new ArrayList<>();
            Matcher m = Pattern.compile("cname=[^ ]*").matcher(wifi);
            while (m.find()) owners.add(m.group());
            if (owners.isEmpty()) {
                log.line("Keeping " + SETUP + " on: could not check which app owns the saved Wi-Fi network.");
                pkgs.remove(SETUP);
            } else if (owners.stream().anyMatch(o -> o.contains("setupwraith"))) {
                log.line("Keeping " + SETUP + " on: the saved Wi-Fi network belongs to it, and switching it off would take the TV off Wi-Fi.");
                pkgs.remove(SETUP);
            }
        }
        String adbSecure = tv.sh("getprop ro.adb.secure").replaceAll("\\s", "");

        // The Home guard: never switch off the app that owns Home unless another launcher stays on.
        String homePkg = last(tv.sh(Recovery.HOME_QUERY)).split("/", 2)[0];
        if (!Lists.PACKAGE.matcher(homePkg).matches()) {
            homePkg = "";
            for (String line : tv.sh("dumpsys activity").replace("\r", "").split("\n")) {
                Matcher h = Pattern.compile(".*mHomeProcess:.*[: ]([A-Za-z0-9_.]+)/[A-Za-z0-9_.]+.*").matcher(line);
                if (h.matches()) {
                    homePkg = h.group(1);
                    break;
                }
            }
            if (!Lists.PACKAGE.matcher(homePkg).matches()) homePkg = "";
        }
        if (!homePkg.isEmpty()) {
            if (pkgs.contains(homePkg)) {
                List<String> claims = homeClaims(tv);
                List<String> others = new ArrayList<>(launchersIn(claims));
                others.remove(homePkg);
                others.removeAll(pkgs);
                boolean setupHome = claims != null && claims.stream().anyMatch(c -> c.startsWith(SETUP + "/")) && !pkgs.contains(SETUP);
                if (others.isEmpty()) {
                    log.line("Keeping " + homePkg + " on for now: it owns Home, and no other home app is installed yet.");
                    pkgs.remove(homePkg);
                } else if (setupHome) {
                    log.line("Keeping " + homePkg + " on: it owns Home and " + SETUP + " would answer Home ahead of the others.");
                    pkgs.remove(homePkg);
                }
            }
        } else {
            List<String> claims = homeClaims(tv);
            if (claims != null) {
                List<String> launchers = launchersIn(claims);
                List<String> listed = new ArrayList<>(launchers);
                listed.retainAll(pkgs);
                List<String> others = new ArrayList<>(launchers);
                others.removeAll(pkgs);
                if (!listed.isEmpty() && others.isEmpty()) {
                    for (String p : listed) {
                        log.line("Keeping " + p + " on: Home has no default, and no other app could answer Home.");
                        pkgs.remove(p);
                    }
                }
            } else {
                for (String p : KNOWN_LAUNCHERS) {
                    if (pkgs.remove(p)) log.line("Keeping " + p + " on: could not ask the TV which apps answer Home.");
                }
            }
        }

        // The software layer under the HDMI/AV/tuner inputs stays on (#321).
        if (!pkgs.isEmpty()) {
            String names = String.join(" ", pkgs) + " ";
            String hw = tv.sh("s=$(getprop ro.build.version.sdk); for p in " + names + "; do d=$(dumpsys package $p 2>/dev/null); case $d in *'requested permissions:'*) printf '%s\\n' \"$d\" | sed -n -E '/requested permissions:/,/(install|runtime) permissions:|User [0-9]+:/p' | grep -q TV_INPUT_HARDWARE && echo $p;; *'grantedPermissions:'*) printf '%s\\n' \"$d\" | sed -n -E '/grantedPermissions:/,/(install|runtime) permissions:|User [0-9]+:/p' | grep -q TV_INPUT_HARDWARE && echo $p;; *'Service Resolver Table:'*) printf '%s\\n' \"$d\" | grep -q 'android.media.tv.TvInputService' && echo $p;; *'Unable to find'*) :;; *'hung system process'*) echo \"HUNG $p\";; *\"Package [$p]\"*) [ \"${s:-0}\" -ge 23 ] 2>/dev/null || echo \"NOCHK $p\";; *) echo \"NOCHK $p\";; esac; done; true")
                    .replace("\r", "");
            for (String line : hw.split("\n")) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("HUNG ")) {
                    String p = line.substring(5).trim();
                    if (pkgs.remove(p)) log.line("Keeping " + p + " on: the TV's dumpsys is switched off after a hang, so its input check could not run. Restart the TV and run Update later.");
                } else if (line.startsWith("NOCHK ")) {
                    String p = line.substring(6).trim();
                    if (pkgs.remove(p)) log.line("Keeping " + p + " on: this TV's answer could not be read for the input-driver check.");
                } else if (Lists.PACKAGE.matcher(line).matches() && pkgs.remove(line)) {
                    log.line("Keeping " + line + " on: it drives the TV's HDMI/AV inputs.");
                }
            }
        }

        // The apps that open the TV's inputs and Settings stay on.
        if (!pkgs.isEmpty()) {
            String q = "cmd package query-activities --brief";
            String handlers = tv.sh(q + " -a android.intent.action.VIEW -t vnd.android.cursor.item/channel 2>/dev/null; echo ==; "
                    + q + " -a android.settings.SETTINGS 2>/dev/null; true").replace("\r", "");
            int split = handlers.indexOf("\n==\n");
            String inputs = split >= 0 ? handlers.substring(0, split) : handlers.startsWith("==\n") ? "" : handlers;
            String settings = split >= 0 ? handlers.substring(split + 4) : handlers.startsWith("==\n") ? handlers.substring(3) : "";
            Pattern name = Pattern.compile("(?m)^[\\t ]*([A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+)/.*");
            for (String part : new String[] {inputs, settings}) {
                Matcher m = name.matcher(part);
                while (m.find()) {
                    String p = m.group(1);
                    if (pkgs.remove(p)) {
                        log.line("Keeping " + p + " on: the TV opens its " + (part == inputs ? "inputs and channels" : "Settings") + " with it.");
                    }
                }
            }
        }

        int n = 0;
        for (String p : pkgs) {
            tv.sh("pm disable-user --user 0 " + p);
            n++;
        }
        log.line("Switched off " + n + " apps (disabled, not deleted).");
        List<String> stillOn = new ArrayList<>();
        if (!pkgs.isEmpty()) {
            Set<String> enabled = Recovery.packageNames(tv.sh("pm list packages -e --user 0"));
            for (String p : pkgs) if (enabled.contains(p) && !stillOn.contains(p)) stillOn.add(p);
            if (!stillOn.isEmpty()) log.line("Still on, although the list switches them off: " + String.join(", ", stillOn));
        }
        if (adbSecure.isEmpty() || adbSecure.equals("0")) {
            log.line("Note: this TV accepts debugging connections without asking. Wireless debugging is switched off at the end.");
        }
        return stillOn;
    }

    static List<String> split(String s) {
        return new ArrayList<>(Arrays.asList(s.trim().split("\\s+")));
    }
}
