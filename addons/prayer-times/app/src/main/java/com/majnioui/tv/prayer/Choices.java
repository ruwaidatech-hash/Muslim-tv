package com.majnioui.tv.prayer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/**
 * What the owner chose on the TV (Menu or Left on the Prayer Times page): the method, whose rules the times
 * follow. The method starts at "picked for your city", and the build's config.xml can set another.
 *
 * Picked for your city follows the city's country: the method its scholars or its main Islamic authority use.
 * Anything else falls back to the Muslim World League. The Asr school is not asked: it follows the method (see
 * school()). The azan delay, the iqamah and a Jumu'ah time are not asked either: only a build's config.xml sets them.
 */
public final class Choices {
    private static final String PREFS = "choices";
    public static final int AUTO = -1;

    /** Aladhan's method numbers with the name shown on the TV (https://aladhan.com/calculation-methods). */
    public static final int[] METHODS = {1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23};
    public static final String[] METHOD_NAMES = {
            "Karachi (South Asia)", "ISNA (North America)", "Muslim World League", "Umm al-Qura (Makkah)",
            "Egyptian General Authority", "Tehran", "Gulf region", "Kuwait", "Qatar", "Singapore (MUIS)",
            "France (UOIF)", "Turkey (Diyanet)", "Russia", "Moonsighting Committee", "Dubai", "Malaysia (JAKIM)",
            "Tunisia", "Algeria", "Indonesia (Kemenag)", "Morocco", "Portugal", "Jordan"};

    private Choices() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int config(Context c, int res) {
        String v = c.getString(res).trim();
        if (v.isEmpty() || v.equalsIgnoreCase("auto")) return AUTO;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return AUTO;
        }
    }

    /** The stored choice, AUTO for Automatic. */
    public static int methodChoice(Context c) {
        return prefs(c).getInt("method", config(c, R.string.method));
    }

    /** The method to send to Aladhan. */
    public static int method(Context c) {
        int m = methodChoice(c);
        return m != AUTO ? m : methodFor(country(c));
    }

    /** 0 standard Asr (Shafi'i, Maliki, Hanbali), 1 Hanafi: the build's config.xml, else it follows the method. */
    public static int school(Context c) {
        int s = config(c, R.string.school);
        return s != AUTO ? s : schoolFor(methodChoice(c), country(c));
    }

    /**
     * The Asr school that goes with a method choice: Karachi's is the Hanafi Asr; the city's own method (or "picked
     * for your city") brings the school most of its country follows; any other method the standard Asr.
     */
    static int schoolFor(int methodChoice, String cc) {
        if (methodChoice == 1) return 1;
        if (methodChoice == AUTO || methodChoice == methodFor(cc)) return schoolFor(cc);
        return 0;
    }

    private static String country(Context c) {
        Place p = Place.get(c);
        return p == null ? "" : p.country;
    }

    public static void setMethod(Context c, int method) {
        prefs(c).edit().putInt("method", method).apply();
    }

    /** Minutes after the calculated time that the azan plays (0 none), as many local masjids call it a little later. */
    public static int azanDelay(Context c) {
        return c.getResources().getInteger(R.integer.azan_delay_minutes);
    }

    /** Minutes from the azan to the iqamah (0 off); Maghrib's iqamah comes at most 5 minutes after its azan. */
    public static int iqamahAfter(Context c) {
        return c.getResources().getInteger(R.integer.iqamah_after_minutes);
    }

    /** Friday's azan for Jumu'ah as minutes after midnight, or -1 to keep the calculated Dhuhr. */
    public static int jumuah(Context c) {
        return c.getResources().getInteger(R.integer.jumuah_minutes);
    }

    /** The hadith languages on the Prayer Times page, with their names in their own script. "" is the TV's language. */
    public static final String[] HADITH_LANGS = {"", "en", "bn", "ur", "ar", "id", "tr", "fr"};
    public static final String[] HADITH_LANG_NAMES = {"", "English", "বাংলা (Bangla)", "Urdu (اردو)", "Arabic (العربية)",
            "Bahasa Indonesia", "Türkçe", "Français"};

    /**
     * The hadith language for the Prayer Times page: chosen in the settings menu, or sent by the setup with the one
     * picked for the hadith pictures (en, bn, ur, id, tr, fr, ar); "" follows the TV's own language.
     */
    public static String hadithLang(Context c) {
        return prefs(c).getString("hadith_lang", "");
    }

    public static void setHadithLang(Context c, String lang) {
        prefs(c).edit().putString("hadith_lang", lang).apply();
    }

    /** The language of the hadith pictures: the chosen one, for "" the TV's; English when there are none in it. */
    static String pictureLang(String chosen, String tvLang) {
        String lang = chosen == null || chosen.isEmpty() ? tvLang : chosen;
        if ("in".equals(lang)) lang = "id";
        for (String l : HADITH_LANGS) if (!l.isEmpty() && l.equals(lang)) return l;
        return "en";
    }

    /** The language the home-screen hadith pictures are in, or "" when not known (drawn before this was kept). */
    public static String homePicturesLang(Context c) {
        return prefs(c).getString("home_pictures_lang", "");
    }

    public static void setHomePicturesLang(Context c, String lang) {
        prefs(c).edit().putString("home_pictures_lang", lang).commit();
    }

    /** Azan loudness relative to the TV's volume, 0 to 100, set with the slider on the voices screen. */
    public static int azanVolume(Context c) {
        int v = prefs(c).getInt("azan_volume", c.getResources().getInteger(R.integer.azan_volume));
        return Math.max(0, Math.min(100, v));
    }

    public static void setAzanVolume(Context c, int percent) {
        prefs(c).edit().putInt("azan_volume", Math.max(0, Math.min(100, percent))).apply();
    }

    public static String methodName(int method) {
        for (int i = 0; i < METHODS.length; i++) if (METHODS[i] == method) return METHOD_NAMES[i];
        return String.format(Locale.ROOT, "Method %d", method);
    }

    /** The method most used in a country (ISO code); the Muslim World League where none is known. */
    static int methodFor(String cc) {
        switch (cc == null ? "" : cc) {
            case "BD": case "PK": case "IN": case "AF": case "NP": case "LK":
                return 1;
            case "US": case "CA":
                return 2;
            case "SA": case "YE":
                return 4;
            case "EG": case "SD": case "LY": case "SY": case "LB": case "IQ": case "PS":
                return 5;
            case "IR":
                return 7;
            case "OM": case "BH":
                return 8;
            case "KW":
                return 9;
            case "QA":
                return 10;
            case "SG":
                return 11;
            case "FR":
                return 12;
            case "TR": case "DE": case "AT":   // Germany's and Austria's mosques mostly print Diyanet's timetable
                return 13;
            case "RU":
                return 14;
            case "GB": case "IE":
                return 15;
            case "AE":
                return 16;
            case "MY": case "BN":
                return 17;
            case "TN":
                return 18;
            case "DZ":
                return 19;
            case "ID":
                return 20;
            case "MA":
                return 21;
            case "PT":
                return 22;
            case "JO":
                return 23;
            default:
                return 3;
        }
    }

    /** Hanafi Asr (1) where most Muslims follow the Hanafi school, standard Asr (0) elsewhere. */
    static int schoolFor(String cc) {
        switch (cc == null ? "" : cc) {
            case "BD": case "PK": case "IN": case "AF": case "TR": case "UZ": case "TJ": case "KZ": case "KG":
            case "TM": case "AZ":
            case "BA": case "AL": case "XK": case "MK":   // the Balkans' Islamic communities
            case "CN":                                     // the Hui and the Uyghurs
                return 1;
            default:
                return 0;
        }
    }
}
