package com.majnioui.tv.prayer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ChoicesTest {
    @Test
    public void methodFollowsTheCountry() {
        assertEquals(1, Choices.methodFor("BD"));   // Karachi, as Bangladesh's Islamic Foundation
        assertEquals(2, Choices.methodFor("CA"));
        assertEquals(4, Choices.methodFor("SA"));
        assertEquals(20, Choices.methodFor("ID"));
        assertEquals(3, Choices.methodFor("AU"));   // Muslim World League, as most Australian mosques
        assertEquals(15, Choices.methodFor("GB"));  // Moonsighting Committee
        assertEquals(12, Choices.methodFor("FR"));  // UOIF
        assertEquals(13, Choices.methodFor("DE"));  // Diyanet, as DITIB's mosques
        assertEquals(3, Choices.methodFor("IT"));
        assertEquals(3, Choices.methodFor("JP"));
        assertEquals(3, Choices.methodFor("KR"));
        assertEquals(3, Choices.methodFor("CN"));
        assertEquals(3, Choices.methodFor(""));     // unknown: Muslim World League
        assertEquals(3, Choices.methodFor(null));
    }

    @Test
    public void hanafiAsrWhereMostFollowIt() {
        assertEquals(1, Choices.schoolFor("BD"));
        assertEquals(1, Choices.schoolFor("PK"));
        assertEquals(0, Choices.schoolFor("ID"));
        assertEquals(0, Choices.schoolFor("CA"));
        assertEquals(0, Choices.schoolFor("AU"));
        assertEquals(1, Choices.schoolFor("BA"));
        assertEquals(1, Choices.schoolFor("CN"));
        assertEquals(0, Choices.schoolFor("JP"));
        assertEquals(0, Choices.schoolFor("FR"));
    }

    @Test
    public void everyMethodHasAName() {
        assertEquals(Choices.METHODS.length, Choices.METHOD_NAMES.length);
        assertEquals("Karachi (South Asia)", Choices.methodName(1));
    }

    private static String[] times(int[] m) {
        String[] t = new String[m.length];
        for (int i = 0; i < m.length; i++) t[i] = String.format("%02d:%02d", m[i] / 60, m[i] % 60);
        return t;
    }

    @Test
    public void iqamahOffLeavesTheCalculatedTimes() {
        int[] m = {300, 380, 720, 930, 1050, 1130};
        String[] t = times(m);
        assertNull(Masjid.applyChoices(t, m, 0, 0, -1));
        assertArrayEquals(new int[] {300, 380, 720, 930, 1050, 1130}, m);
    }

    @Test
    public void delayMovesThePrayersButNotSunrise() {
        int[] m = {300, 380, 720, 930, 1050, 1130};
        String[] t = times(m);
        String[] iq = Masjid.applyChoices(t, m, 5, 15, -1);
        assertArrayEquals(new int[] {305, 380, 725, 935, 1055, 1135}, m);
        assertEquals("05:05", t[0]);
        assertEquals("05:20", iq[0]);
        assertNull(iq[1]);
        assertEquals("17:40", iq[4]);   // Maghrib: at most 5 minutes after its azan
        assertEquals("19:10", iq[5]);
    }

    @Test
    public void jumuahReplacesDhuhrWithoutAnIqamah() {
        int[] m = {300, 380, 720, 930, 1050, 1130};
        String[] t = times(m);
        String[] iq = Masjid.applyChoices(t, m, 0, 10, 13 * 60 + 30);
        assertEquals(810, m[2]);
        assertEquals("13:30", t[2]);
        assertNull(iq[2]);
        assertEquals("05:10", iq[0]);
    }

    @Test
    public void highLatitudesGetTheAngleBasedRule() {
        assertEquals("&latitudeAdjustmentMethod=3", PrayerScheduler.highLatitude(51.5));   // London
        assertEquals("&latitudeAdjustmentMethod=3", PrayerScheduler.highLatitude(59.3));   // Stockholm
        assertEquals("", PrayerScheduler.highLatitude(43.7));                              // Toronto
        assertEquals("", PrayerScheduler.highLatitude(23.8));                              // Dhaka
        assertEquals("", PrayerScheduler.highLatitude(-33.9));                             // Sydney
    }

    @Test
    public void homePicturesFollowTheHadithLanguage() {
        org.junit.Assert.assertEquals("bn", Choices.pictureLang("bn", "en"));
        org.junit.Assert.assertEquals("tr", Choices.pictureLang("", "tr"));
        org.junit.Assert.assertEquals("id", Choices.pictureLang("", "in"));
        org.junit.Assert.assertEquals("en", Choices.pictureLang("", "de"));
        org.junit.Assert.assertEquals("en", Choices.pictureLang(null, "en"));
    }
}
