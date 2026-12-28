package com.majnioui.tv.setup;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Map;

import org.junit.Test;

/** Draws every hadith picture in each language and keeps a few in the app's files, to look at them. */
public class ArtTest {
    @Test
    public void everyLanguageDraws() throws Exception {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        HadithArt art = new HadithArt(c);
        File out = new File(c.getExternalFilesDir(null), "art");
        out.mkdirs();
        for (String lang : new String[] {"en", "bn", "ur", "ar", "id", "tr", "fr"}) {
            long t0 = System.currentTimeMillis();
            Map<String, byte[]> pics = art.all(lang, null);
            assertTrue(lang + ": " + pics.size(), pics.size() >= 60);
            int n = 0;
            for (Map.Entry<String, byte[]> e : pics.entrySet()) {
                assertTrue(e.getValue().length > 15_000);
                if (n++ % 20 == 0 || n == 30) {
                    try (FileOutputStream f = new FileOutputStream(new File(out, lang + "-" + e.getKey()))) {
                        f.write(e.getValue());
                    }
                }
            }
            System.out.println(lang + ": " + pics.size() + " pictures in " + (System.currentTimeMillis() - t0) + " ms");
            android.util.Log.i("ArtTest", lang + ": " + pics.size() + " pictures in " + (System.currentTimeMillis() - t0) + " ms");
        }
    }
}
