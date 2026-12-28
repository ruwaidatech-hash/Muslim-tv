package com.majnioui.tv.setup.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.Test;

public class ListsTest {
    static final String LIST = "# Sony list\n# Stock launcher: com.google.android.apps.tv.launcherx\n"
            + "com.example.ads # Ads\ncom.google.android.apps.tv.dreamx # Ambient\n# com.kept.already\ncom.example.games\n";

    @Test
    public void appsLeaveTheScreensaverOut() {
        List<Lists.App> a = Lists.apps(LIST);
        assertEquals(2, a.size());
        assertEquals("com.example.ads", a.get(0).pkg);
        assertEquals("Ads", a.get(0).note);
        assertEquals(2, a.get(1).number);
    }

    @Test
    public void keepCommentsOutTheChosenAndTheScreensaver() {
        String mine = Lists.keep("sony", LIST, Set.of(2));
        assertEquals(List.of("com.example.ads"), Lists.names(mine));
        assertTrue(mine.contains("# kept on by muslim-tv/setup.sh: com.example.games"));
        assertEquals("com.google.android.apps.tv.launcherx", Lists.stock(mine));
    }

    @Test
    public void coreIsRefused() {
        assertEquals(List.of("com.android.systemui"), Lists.core(List.of("com.a.b", "com.android.systemui", "com.android.providers.calendar")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void badLineIsRefused() {
        Lists.names("com.ok.name\nnot a package!\n");
    }

    @Test
    public void language() {
        assertEquals("bn", Lists.lang("bn-BD"));
        assertEquals("id", Lists.lang("in_ID"));
        assertEquals("en", Lists.lang("en-CA"));
        assertEquals("en", Lists.lang(""));
    }

    @Test
    public void readsTheHadithLanguageChosenOnTheTv() {
        org.junit.Assert.assertEquals("bn", Lists.chosenLang("Row: 0 hadith_lang=bn\r\n"));
        org.junit.Assert.assertNull(Lists.chosenLang("No result found."));
        org.junit.Assert.assertNull(Lists.chosenLang("Row: 0 hadith_lang=xx"));
        org.junit.Assert.assertNull(Lists.chosenLang("Row: 0 name=Fajr, time=06:23"));
        org.junit.Assert.assertNull(Lists.chosenLang(null));
    }
}
