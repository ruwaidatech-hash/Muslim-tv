package com.majnioui.tv.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PlaceFromSetupTest {
    @Test
    public void takesAGoodCity() {
        Place p = Place.fromSetup("23.7104", "90.4074", "bd", "Dhaka, Bangladesh");
        assertEquals(23.7104, p.lat, 1e-6);
        assertEquals(90.4074, p.lon, 1e-6);
        assertEquals("BD", p.country);
        assertEquals("Dhaka, Bangladesh", p.name);
    }

    @Test
    public void refusesBadValues() {
        assertNull(Place.fromSetup(null, "1", "GB", "x"));
        assertNull(Place.fromSetup("91", "0", "GB", "x"));
        assertNull(Place.fromSetup("0", "181", "GB", "x"));
        assertNull(Place.fromSetup("abc", "0", "GB", "x"));
        assertNull(Place.fromSetup("NaN", "0", "GB", "x"));
        assertNull(Place.fromSetup("1", "1", "GB", " "));
    }

    @Test
    public void dropsABadCountryCode() {
        assertEquals("", Place.fromSetup("1", "1", "GBR", "x").country);
    }
}
