package com.majnioui.tv.setup.engine;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CityTest {
    @Test
    public void extrasForPrayerTimes() {
        City c = new City(23.71041, 90.40744, "bd", "Dhaka, Bangladesh");
        assertEquals(" --es city_lat 23.7104 --es city_lon 90.4074 --es city_cc BD --es city_name 'Dhaka, Bangladesh'",
                c.extras());
    }

    @Test
    public void quotesCantBreakTheShell() {
        City c = new City(1, 2, "", "Côte d'Ivoire; rm x");
        assertEquals(" --es city_lat 1.0000 --es city_lon 2.0000 --es city_name 'Côte d\u2019Ivoire; rm x'", c.extras());
    }

    @Test
    public void islamicDateByCountry() {
        assertEquals(-1, new City(0, 0, "BD", "x").hijriOffset());
        assertEquals(-1, new City(0, 0, "PK", "x").hijriOffset());
        assertEquals(-1, new City(0, 0, "IN", "x").hijriOffset());
        assertEquals(0, new City(0, 0, "CA", "x").hijriOffset());
        assertEquals(0, new City(0, 0, "", "x").hijriOffset());
    }
}
