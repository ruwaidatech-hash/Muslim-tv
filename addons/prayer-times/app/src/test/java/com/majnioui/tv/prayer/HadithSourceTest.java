package com.majnioui.tv.prayer;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HadithSourceTest {
    @Test
    public void bangla() {
        assertEquals("সহীহ বুখারী ৪৫০", HadithSource.in("bn", "Sahih al-Bukhari 450"));
        assertEquals("জামে আত-তিরমিযী ২৯৬৯", HadithSource.in("bn", "Jami' at-Tirmidhi 2969"));
    }

    @Test
    public void urduAndArabic() {
        assertEquals("صحیح مسلم ۸۵", HadithSource.in("ur", "Sahih Muslim 85"));
        assertEquals("صحيح مسلم ٨٥", HadithSource.in("ar", "Sahih Muslim 85"));
    }

    @Test
    public void latinScripts() {
        assertEquals("Sahih al-Bukhari 1", HadithSource.in("en", "Sahih al-Bukhari 1"));
        assertEquals("Buhârî 1", HadithSource.in("tr", "Sahih al-Bukhari 1"));
        assertEquals("Shahih Muslim 2999", HadithSource.in("in", "Sahih Muslim 2999"));
    }

    @Test
    public void unknownBookKeepsItsName() {
        assertEquals("Riyad as-Salihin ১২", HadithSource.in("bn", "Riyad as-Salihin 12"));
    }
}
