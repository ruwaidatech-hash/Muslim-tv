package com.majnioui.tv.setup.engine;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;

/** Which home screen "Remove Muslim TV" gives the TV back to. */
public class OwnHomeTest {
    static final String GOOGLE = "com.google.android.apps.tv.launcherx", PLAIN = "com.google.android.tvlauncher", OURS = "com.gathin.tvhome";

    /** The answer for a TV with these packages, a list naming this home ("" for none) and the home recorded before. */
    static String own(String named, String before, String... installed) throws Exception {
        Tv tv = new Tv() {
            @Override
            public String sh(String command) {
                return command.contains(" -d") ? "" : "package:" + String.join("\npackage:", installed) + "\n";
            }

            @Override
            public void write(String remotePath, byte[] data) {
                throw new AssertionError("nothing is written");
            }
        };
        return Recovery.ownHome(tv, named, before == null ? null : new JSONObject().put("home", before.isEmpty() ? JSONObject.NULL : before));
    }

    @Test
    public void theListNamesIt() throws Exception {
        assertEquals(PLAIN, own(PLAIN, null, OURS, PLAIN));
        assertEquals("com.tcl.cyberui", own("com.tcl.cyberui", null, OURS, PLAIN, "com.tcl.cyberui"));
    }

    @Test
    public void theListNamesNone() throws Exception {
        assertEquals(PLAIN, own("", null, OURS, PLAIN));
        assertEquals(GOOGLE, own("", null, OURS, PLAIN, GOOGLE));
        assertEquals(GOOGLE, own("", null, OURS, "com.example.other"));
    }

    @Test
    public void theListNamesOneThatIsNotOnThisTv() throws Exception {
        assertEquals(PLAIN, own(GOOGLE, null, OURS, PLAIN));
        assertEquals(GOOGLE, own(PLAIN, null, OURS, GOOGLE));
    }

    @Test
    public void theOneRecordedBeforeWins() throws Exception {
        assertEquals("com.maker.home", own(GOOGLE, "com.maker.home/.Main", OURS, GOOGLE, "com.maker.home"));
        assertEquals(PLAIN, own("", "com.maker.home/.Main", OURS, PLAIN));   // gone since
        assertEquals(PLAIN, own(PLAIN, OURS + "/.MainActivity", OURS, PLAIN));
        assertEquals(PLAIN, own(PLAIN, "", OURS, PLAIN));
    }
}
