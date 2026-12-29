package com.majnioui.tv.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The home line's weather reads as the Weather add-on's page does, for the same numbers. */
public class HomeWeatherTest {
    @Test
    public void oneLine() {
        assertEquals("0°, feels like -5°  \u00B7  Wind 16 km/h NW  \u00B7  Clear", HomeWeather.line(0.2, -4.6, 16.4, 315, 0, false, false));
        assertEquals("21°  \u00B7  Wind 0 km/h  \u00B7  Sunny", HomeWeather.line(21.1, 20.8, 0.3, 90, 0, true, false));
    }

    @Test
    public void fahrenheitIsWorkedOutAsOnTheWeatherPage() {
        // Forecast.degrees(-2.8, true) and Forecast.mph(16) in the Weather add-on.
        assertEquals("27°, feels like 19°  \u00B7  Wind 10 mph N  \u00B7  Light snow", HomeWeather.line(-2.8, -7.0, 16.4, 0, 71, true, true));
    }

    @Test
    public void rainNearFreezingIsSnow() {
        assertEquals(71, HomeWeather.snowIfCold(61, 1.1, 86));
        assertEquals(73, HomeWeather.snowIfCold(63, 0.5, 80));
        assertEquals(75, HomeWeather.snowIfCold(82, -1, 90));
        assertEquals(61, HomeWeather.snowIfCold(61, 6, 90));
        assertEquals(66, HomeWeather.snowIfCold(66, 0, 95));
    }

    @Test
    public void asksOncePerQuarterHour() {
        long q = HomeWeather.STEP_MS, now = 1000 * q + 5;
        long next = HomeWeather.next(now);
        assertEquals(1001 * q, next);
        assertFalse(HomeWeather.due(now + 1000, next));
        assertTrue(HomeWeather.due(next, next));
        assertTrue("never asked", HomeWeather.due(now, 0));
        assertTrue("the clock was set back a day", HomeWeather.due(now - 96 * q, next));
    }
}
