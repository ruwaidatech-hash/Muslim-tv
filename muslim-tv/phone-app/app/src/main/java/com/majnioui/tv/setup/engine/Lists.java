package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONObject;

/**
 * The TV lists (examples/&lt;folder&gt;/debloat.txt), read the way muslim-tv/setup_helper.py and tools/disable.sh read
 * them: which folder fits a TV, the apps a list switches off, the family's copy with the kept apps commented out,
 * and the package names to send.
 */
public final class Lists {
    private Lists() {
    }

    /** A list line that switches an app off: the package, then an optional "# note" (setup_helper.PACKAGE). */
    static final Pattern LINE = Pattern.compile("^([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)\\s*(?:#\\s?(.*))?$");
    /** A package name as disable.sh accepts it. */
    public static final Pattern PACKAGE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$");
    /** Muslim TV keeps Google's Ambient screensaver on, whatever the list says (setup_helper.ALWAYS_KEEP). */
    static final Set<String> ALWAYS_KEEP = new HashSet<>(List.of("com.google.android.apps.tv.dreamx"));
    /** Core Android and TV middleware no list may switch off (tools/disable.sh CORE_RE / CORE_OK). */
    static final Pattern CORE = Pattern.compile("^(android|android\\.ext\\.(services|shared)|com\\.(google\\.)?android\\.sdksandbox|com\\.android\\.location\\.fused|com\\.android\\.systemui|com\\.android\\.shell|com\\.android\\.phone|com\\.android\\.settings|com\\.android\\.tv\\.settings|com\\.(google\\.)?android\\.(permissioncontroller|packageinstaller|ext\\.services|ext\\.shared|modulemetadata)|com\\.google\\.android\\.overlay\\.modules.*|com\\.android\\.providers\\..*|com\\.cltv\\.mal|com\\.mediatek\\.(tis|tv\\.service|tv\\.agent))$");
    static final Pattern CORE_OK = Pattern.compile("^com\\.android\\.providers\\.(calendar|contacts|userdictionary|blockednumber)$");

    /** One tested TV list that matches. */
    public static final class Match {
        public final String folder, os, tv;
        public final int score;

        /** At least two words shared exactly (brand and model, say): a match to suggest without being asked. */
        public boolean strong() {
            return score >= 4;
        }

        Match(int score, String folder, String os, String tv) {
            this.score = score;
            this.folder = folder;
            this.os = os;
            this.tv = tv;
        }
    }

    /** One app a list switches off: its number (1-based, as shown), package and note. */
    public static final class App {
        public final int number;
        public final String pkg, note;
        final int line;

        App(int number, int line, String pkg, String note) {
            this.number = number;
            this.line = line;
            this.pkg = pkg;
            this.note = note;
        }
    }

    static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) if (w.length() >= 2) out.add(w);
        return out;
    }

    /** The folders whose name or tv.json share words with what the TV says it is (setup_helper.find). */
    public static List<Match> find(Assets assets, String query, int limit) throws IOException {
        Set<String> q = new LinkedHashSet<>(words(query));
        List<Match> out = new ArrayList<>();
        String[] folders = assets.list("examples");
        Arrays.sort(folders);
        for (String d : folders) {
            if (!assets.exists("examples/" + d + "/debloat.txt")) continue;
            JSONObject meta = new JSONObject();
            try {
                meta = new JSONObject(assets.text("examples/" + d + "/tv.json"));
            } catch (Exception ignored) {
                // no tv.json, or not JSON: the folder name alone
            }
            String text = (d + " " + meta.optString("tv", "") + " " + meta.optString("brand", "") + " "
                    + meta.optString("os", "")).toLowerCase(Locale.ROOT);
            Set<String> have = new HashSet<>(words(text));
            int score = 0;
            for (String w : q) {
                if (have.contains(w)) score += 2;
                else if (w.length() >= 4 && text.contains(w)) score += 1;
            }
            if (score > 0) out.add(new Match(score, d, meta.optString("os", ""), meta.optString("tv", d)));
        }
        out.sort((a, b) -> a.score != b.score ? b.score - a.score : a.folder.compareTo(b.folder));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    static String[] lines(String text) {
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        return text.split("\r?\n", -1);
    }

    /** The apps the list switches off and Muslim TV lets go (setup_helper.active_lines). */
    public static List<App> apps(String listText) {
        return active(listText, false);
    }

    private static List<App> active(String listText, boolean alwaysKeep) {
        List<App> rows = new ArrayList<>();
        String[] ls = lines(listText);
        for (int i = 0; i < ls.length; i++) {
            Matcher m = LINE.matcher(ls[i].trim());
            if (m.matches() && (alwaysKeep || !ALWAYS_KEEP.contains(m.group(1)))) {
                rows.add(new App(rows.size() + 1, i, m.group(1), m.group(2) == null ? "" : m.group(2).trim()));
            }
        }
        return rows;
    }

    /**
     * The family's copy of the list with the chosen apps (by number) commented out, and the screensaver kept
     * (setup_helper.keep). This copy is what was switched off, so Go back reads it.
     */
    public static String keep(String folder, String listText, Set<Integer> numbers) {
        List<App> rows = apps(listText);
        for (int n : numbers) {
            if (n < 1 || n > rows.size()) throw new IllegalArgumentException(n + " is not a number from 1 to " + rows.size());
        }
        String[] ls = lines(listText);
        if (ls.length > 0 && ls[ls.length - 1].isEmpty()) ls = Arrays.copyOf(ls, ls.length - 1);
        for (App a : rows) {
            if (numbers.contains(a.number)) ls[a.line] = "# kept on by muslim-tv/setup.sh: " + ls[a.line];
        }
        for (App a : active(listText, true)) {
            if (ALWAYS_KEEP.contains(a.pkg)) ls[a.line] = "# kept on by Muslim TV (the screensaver): " + ls[a.line];
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# Your copy of examples/").append(folder).append("/debloat.txt, made by muslim-tv/setup.sh.\n");
        sb.append("# Keep this file: muslim-tv/go-back.sh needs it (LIST=muslim-tv/my-tv-list.txt) to switch these apps back on.\n");
        sb.append("#\n");
        for (String l : ls) sb.append(l).append('\n');
        return sb.toString();
    }

    /** The package on the list's "# Stock launcher:" line, or "" (setup_helper.stock). */
    public static String stock(String listText) {
        Pattern p = Pattern.compile("#\\s*Stock launcher:\\s*([A-Za-z][A-Za-z0-9_.]+[A-Za-z0-9_])");
        for (String l : lines(listText)) {
            Matcher m = p.matcher(l);
            if (m.lookingAt()) return m.group(1);
        }
        return "";
    }

    /**
     * The package names a list switches off, in order, as disable.sh reads them: comments and blank lines dropped,
     * a trailing note cut. Anything that is not a package name, or a list with none, is refused before the TV is
     * touched.
     */
    public static List<String> names(String listText) {
        List<String> out = new ArrayList<>();
        for (String l : lines(listText)) {
            String s = l.replaceAll("#.*$", "").trim();
            if (s.isEmpty()) continue;
            String name = s.split("\\s+")[0];
            if (!PACKAGE.matcher(name).matches()) throw new IllegalArgumentException("not a package name: " + name);
            out.add(name);
        }
        if (out.isEmpty()) throw new IllegalArgumentException("no package names in this list");
        return out;
    }

    /** The names no list may switch off, in list order (disable.sh, recovery.core_packages). */
    public static List<String> core(List<String> names) {
        List<String> out = new ArrayList<>();
        for (String n : names) if (CORE.matcher(n).matches() && !CORE_OK.matcher(n).matches()) out.add(n);
        return out;
    }

    /** The language in Prayer Times' answer ("Row: 0 hadith_lang=bn"), or null: none chosen, or an older version. */
    public static String chosenLang(String answer) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\bhadith_lang=(en|bn|ur|ar|id|tr|fr)\\b").matcher(answer == null ? "" : answer);
        return m.find() ? m.group(1) : null;
    }

    /** The hadith language for a TV locale (setup_helper.lang): bn-BD gives bn; anything unknown gives en. */
    public static String lang(String locale) {
        String first = (locale == null || locale.trim().isEmpty() ? "en" : locale.trim().toLowerCase(Locale.ROOT))
                .split("[-_,]")[0];
        switch (first) {
            case "bn": case "ur": case "tr": case "fr": case "ar": return first;
            case "in": case "id": return "id";
            default: return "en";
        }
    }
}
