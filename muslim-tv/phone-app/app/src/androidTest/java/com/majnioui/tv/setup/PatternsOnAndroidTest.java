package com.majnioui.tv.setup;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Android reads regular expressions more strictly than the PC's Java (a lone "}" is an error here, not there), so
 * the pretend-TV round on the PC can't catch them. Every pattern in the app's code, listed one per line in
 * /data/local/tmp/patterns.txt by the release check, must compile on the phone.
 */
public class PatternsOnAndroidTest {
    @Test
    public void everyPatternCompiles() throws Exception {
        List<String> bad = new ArrayList<>();
        int n = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream("/data/local/tmp/patterns.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty()) continue;
                n++;
                try {
                    Pattern.compile(line);
                } catch (Exception e) {
                    bad.add(line + "  -> " + e.getMessage().split("\n")[0]);
                }
            }
        }
        assertTrue("no patterns read", n > 20);
        assertTrue(bad.size() + " of " + n + " patterns fail on Android:\n" + String.join("\n", bad), bad.isEmpty());
    }
}
