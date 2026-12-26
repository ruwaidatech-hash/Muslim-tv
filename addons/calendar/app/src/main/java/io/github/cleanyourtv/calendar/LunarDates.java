package io.github.cleanyourtv.calendar;

/**
 * Lunar festival dates for 2024 to 2050, worked out once with the Chinese and Korean lunisolar calendars
 * (Windows' ChineseLunisolarCalendar and KoreanLunisolarCalendar) and stored here, so the Calendar needs no
 * network and no extra library. Each row is one year: Chinese 1/1 (Spring Festival), 5/5 (Dragon Boat),
 * 8/15 (Mid-Autumn), then Korean 1/1 (Seollal), 4/8 (Buddha's Birthday), 8/15 (Chuseok), as month * 100 + day.
 * Outside these years the lunar holidays are simply not shown.
 */
final class LunarDates {
    private LunarDates() {
    }

    static final int FIRST_YEAR = 2024;
    static final int CN_NEW_YEAR = 0, CN_DRAGON_BOAT = 1, CN_MID_AUTUMN = 2, KR_SEOLLAL = 3, KR_BUDDHA = 4, KR_CHUSEOK = 5;

    private static final short[][] TABLE = {
            {210, 610, 917, 210, 515, 917}, // 2024
            {129, 531, 1006, 129, 505, 1006}, // 2025
            {217, 619, 925, 217, 524, 925}, // 2026
            {206, 609, 915, 207, 513, 915}, // 2027
            {126, 528, 1003, 127, 502, 1003}, // 2028
            {213, 616, 922, 213, 520, 922}, // 2029
            {203, 605, 912, 203, 509, 912}, // 2030
            {123, 624, 1001, 123, 528, 1001}, // 2031
            {211, 612, 919, 211, 516, 919}, // 2032
            {131, 601, 908, 131, 506, 908}, // 2033
            {219, 620, 927, 219, 525, 927}, // 2034
            {208, 610, 916, 208, 515, 916}, // 2035
            {128, 530, 1004, 128, 503, 1004}, // 2036
            {215, 618, 924, 215, 522, 924}, // 2037
            {204, 607, 913, 204, 511, 913}, // 2038
            {124, 527, 1002, 124, 430, 1002}, // 2039
            {212, 614, 920, 212, 518, 921}, // 2040
            {201, 603, 910, 201, 507, 910}, // 2041
            {122, 622, 928, 122, 526, 928}, // 2042
            {210, 611, 917, 210, 516, 917}, // 2043
            {130, 531, 1005, 130, 505, 1005}, // 2044
            {217, 619, 925, 217, 524, 925}, // 2045
            {206, 608, 915, 206, 513, 915}, // 2046
            {126, 529, 1004, 126, 502, 1004}, // 2047
            {214, 615, 922, 214, 520, 922}, // 2048
            {202, 604, 911, 202, 509, 911}, // 2049
            {123, 623, 930, 123, 528, 930}, // 2050
    };

    /** {month, day} of that festival in year y, or null outside the table. */
    static int[] of(int y, int which) {
        int i = y - FIRST_YEAR;
        if (i < 0 || i >= TABLE.length) return null;
        int v = TABLE[i][which];
        return new int[] {v / 100, v % 100};
    }
}
