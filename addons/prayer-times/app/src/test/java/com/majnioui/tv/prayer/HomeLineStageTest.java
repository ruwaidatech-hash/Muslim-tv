package com.majnioui.tv.prayer;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

/** The home line's stages: wait for the azan, then the iqamah, then 10 minutes of "Pray now", then the next prayer. */
public class HomeLineStageTest {
    // Fajr 6:05, Sunrise 7:48, Dhuhr 12:20, Asr 2:45, Maghrib 4:43, Isha 6:15 (minutes after midnight).
    private static final int[] ADHAN = {365, 468, 740, 885, 1003, 1095};
    // Iqamah: Fajr 6:35, Dhuhr 12:45, Asr 3:00, Maghrib 4:48, Isha 6:45.
    private static final int[] IQAMAH = {395, -1, 765, 900, 1008, 1125};
    private static final int LIVE = 10;

    private static int[] at(int nowMin) {
        return HomeLineStage.stage(ADHAN, IQAMAH, LIVE, nowMin);
    }

    @Test
    public void afterFajrsTenMinutesItCountsDownToDhuhr() {
        // 6:45 is the end of Fajr's "Pray now" (6:35 + 10): Dhuhr's azan is next, Sunrise is skipped.
        assertArrayEquals(new int[] {0, HomeLineStage.LIVE, 395, 405, 0}, at(404));
        assertArrayEquals(new int[] {2, HomeLineStage.WAITING, 740, 740, 0}, at(405));
        assertArrayEquals(new int[] {2, HomeLineStage.WAITING, 740, 740, 0}, at(600));
    }

    @Test
    public void dhuhrGoesFromItsAzanToItsIqamahToPrayNowToAsr() {
        assertArrayEquals(new int[] {2, HomeLineStage.TO_IQAMAH, 765, 765, 0}, at(740));
        assertArrayEquals(new int[] {2, HomeLineStage.LIVE, 765, 775, 0}, at(765));
        assertArrayEquals(new int[] {3, HomeLineStage.WAITING, 885, 885, 0}, at(775));
    }

    @Test
    public void afterIshaItIsTomorrowsFajr() {
        assertArrayEquals(new int[] {5, HomeLineStage.LIVE, 1125, 1135, 0}, at(1130));
        assertArrayEquals(new int[] {0, HomeLineStage.WAITING, 1805, 1805, 1}, at(1135));
        assertArrayEquals(new int[] {0, HomeLineStage.WAITING, 365, 365, 0}, at(10));
    }

    @Test
    public void withoutAnIqamahPrayNowStartsAtTheAzan() {
        int[] none = {-1, -1, -1, -1, -1, -1};
        assertArrayEquals(new int[] {3, HomeLineStage.LIVE, 885, 895, 0},
                HomeLineStage.stage(ADHAN, none, LIVE, 885));
        assertArrayEquals(new int[] {4, HomeLineStage.WAITING, 1003, 1003, 0},
                HomeLineStage.stage(ADHAN, none, LIVE, 895));
        // An iqamah that is not after its azan counts as none.
        int[] bad = {365, -1, 700, -1, -1, -1};
        assertArrayEquals(new int[] {2, HomeLineStage.LIVE, 740, 750, 0},
                HomeLineStage.stage(ADHAN, bad, LIVE, 745));
    }
}
