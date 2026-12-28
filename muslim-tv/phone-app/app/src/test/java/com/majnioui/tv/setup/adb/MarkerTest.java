package com.majnioui.tv.setup.adb;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.Test;

public class MarkerTest {
    static boolean ends(String s) {
        return AdbTv.endsWithMarker(s.getBytes(StandardCharsets.UTF_8), AdbTv.END.getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    public void markerIsSeenOnlyWithItsNewline() {
        assertTrue(ends("hello\n" + AdbTv.END + "\n"));
        assertTrue(ends(AdbTv.END + "\r\n"));
        assertTrue(ends("no newline" + AdbTv.END + "\n"));
        assertFalse(ends("hello\n" + AdbTv.END));      // the newline after it has not come yet
        assertFalse(ends("hello\n"));
        assertFalse(ends(""));
    }
}
