package com.majnioui.tv.prayer;

/**
 * A hadith's reference ("Sahih al-Bukhari 450") in the language its meaning is shown in: the collection's name
 * and, for Bangla, Urdu and Arabic, the number in that script's digits. The same names as the hadith pictures.
 */
final class HadithSource {
    private HadithSource() {
    }

    private static final String[] KEYS = {"Sahih al-Bukhari", "Sahih Muslim", "Jami' at-Tirmidhi", "Sunan Abi Dawud",
            "Sunan Ibn Majah"};

    private static String[] books(String lang) {
        switch (lang) {
            case "in": case "id": return new String[] {"Shahih Bukhari", "Shahih Muslim", "Jami' at-Tirmidzi",
                    "Sunan Abu Dawud", "Sunan Ibnu Majah"};
            case "tr": return new String[] {"Buhârî", "Müslim", "Tirmizî", "Ebû Dâvûd", "İbn Mâce"};
            case "bn": return new String[] {"সহীহ বুখারী", "সহীহ মুসলিম", "জামে আত-তিরমিযী", "সুনান আবু দাউদ",
                    "সুনান ইবনু মাজাহ"};
            case "ur": return new String[] {"صحیح بخاری", "صحیح مسلم", "جامع ترمذی", "سنن ابوداؤد", "سنن ابن ماجہ"};
            case "ar": return new String[] {"صحيح البخاري", "صحيح مسلم", "جامع الترمذي", "سنن أبي داود",
                    "سنن ابن ماجه"};
            default: return KEYS;
        }
    }

    private static String digits(String lang) {
        switch (lang) {
            case "bn": return "০১২৩৪৫৬৭৮৯";
            case "ur": return "۰۱۲۳۴۵۶۷۸۹";
            case "ar": return "٠١٢٣٤٥٦٧٨٩";
            default: return null;
        }
    }

    static String in(String lang, String source) {
        int sp = source.lastIndexOf(' ');
        if (sp < 0) return source;
        String book = source.substring(0, sp).replace('`', '\''), num = source.substring(sp + 1);
        String d = digits(lang);
        if (d != null) {
            StringBuilder b = new StringBuilder();
            for (char ch : num.toCharArray()) b.append(ch >= '0' && ch <= '9' ? d.charAt(ch - '0') : ch);
            num = b.toString();
        }
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(book)) return books(lang)[i] + " " + num;
        return book + " " + num;
    }

    /** Scripts with marks above and below the line, which need room between lines. */
    static boolean tall(String lang) {
        return lang.equals("bn") || lang.equals("ur") || lang.equals("ar");
    }
}
