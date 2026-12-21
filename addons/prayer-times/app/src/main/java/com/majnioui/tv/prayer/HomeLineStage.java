package com.majnioui.tv.prayer;

/** Where the home line is in the day: plain arithmetic on minutes, so it is tested without a TV. */
final class HomeLineStage {
    /** The five prayers in order (PrayerScheduler.NAMES indexes), Sunrise left out. */
    static final int[] DAY = {0, 2, 3, 4, 5};

    private HomeLineStage() {
    }

    static final int WAITING = 0, TO_IQAMAH = 1, LIVE = 2;

    /**
     * Which prayer the home line is on at {@code nowMin}, and how far it is: {prayer (a NAMES index), stage,
     * from (minutes), until (minutes), 1 when it is tomorrow's Fajr else 0}. Each prayer runs: WAITING for its
     * azan (until = the azan), TO_IQAMAH (until = the iqamah), then LIVE for {@code live} minutes from the iqamah
     * (from the azan where there is no iqamah). When that ends the line moves to the next prayer; after Isha it
     * is tomorrow's Fajr. Minutes past midnight run on past 1440. An iqamah not after its azan counts as none.
     */
    static int[] stage(int[] adhan, int[] iq, int live, int nowMin) {
        int[][] order = new int[DAY.length + 1][];
        for (int j = 0; j < DAY.length; j++) order[j] = new int[] {DAY[j], 0};
        order[DAY.length] = new int[] {0, 1440};
        for (int[] o : order) {
            int k = o[0], shift = o[1];
            int a = adhan[k] + shift;
            int q = iq[k] > adhan[k] ? iq[k] + shift : -1;
            int liveFrom = q >= 0 ? q : a;
            int end = liveFrom + live;
            if (nowMin >= end) continue;
            int tomorrow = shift > 0 ? 1 : 0;
            if (nowMin < a) return new int[] {k, WAITING, a, a, tomorrow};
            if (q >= 0 && nowMin < q) return new int[] {k, TO_IQAMAH, q, q, tomorrow};
            return new int[] {k, LIVE, liveFrom, end, tomorrow};
        }
        return new int[] {0, WAITING, adhan[0] + 1440, adhan[0] + 1440, 1};
    }

}
