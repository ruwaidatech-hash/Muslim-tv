package com.majnioui.tv.setup;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VersionTest {
    @Test
    public void comparesVersionsAsNumbers() {
        assertTrue(MainActivity.isNewer("1.2", "1.1"));
        assertTrue(MainActivity.isNewer("1.10", "1.9"));
        assertTrue(MainActivity.isNewer("2.0", "1.9.9"));
        assertTrue(MainActivity.isNewer("1.1.1", "1.1"));
        assertFalse(MainActivity.isNewer("1.1", "1.1"));
        assertFalse(MainActivity.isNewer("1.1", "1.1.0"));
        assertFalse(MainActivity.isNewer("1.0", "1.1"));
        assertFalse(MainActivity.isNewer("", "1.1"));
        assertFalse(MainActivity.isNewer("setup-2026.12.22", "1.1"));
    }
}
