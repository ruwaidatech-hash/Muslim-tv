package io.github.cleanyourtv.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class HolidaysTest {
    @Test public void year2026() {
        assertEquals("Family Day", Holidays.ontario(2026, 2, 16));
        assertEquals("Good Friday", Holidays.ontario(2026, 4, 3));
        assertEquals("Victoria Day", Holidays.ontario(2026, 5, 18));
        assertEquals("Civic Holiday", Holidays.ontario(2026, 8, 3));
        assertEquals("Labour Day", Holidays.ontario(2026, 9, 7));
        assertEquals("Thanksgiving", Holidays.ontario(2026, 10, 12));
        assertEquals("Boxing Day", Holidays.ontario(2026, 12, 26));
    }

    @Test public void year2027() {
        assertEquals("Family Day", Holidays.ontario(2027, 2, 15));
        assertEquals("Good Friday", Holidays.ontario(2027, 3, 26));
        assertEquals("Victoria Day", Holidays.ontario(2027, 5, 24));
        assertEquals("Thanksgiving", Holidays.ontario(2027, 10, 11));
    }

    @Test public void australia() {
        assertEquals("New Year's Day", Holidays.of("AU", 2027, 1, 1));
        assertEquals("Australia Day", Holidays.of("AU", 2026, 1, 26));
        assertEquals("Australia Day", Holidays.of("AU", 2025, 1, 27));   // the 26th was a Sunday
        assertEquals("Good Friday", Holidays.of("AU", 2026, 4, 3));
        assertEquals("Easter Monday", Holidays.of("AU", 2026, 4, 6));
        assertEquals("Easter Monday", Holidays.of("AU", 2027, 3, 29));
        assertEquals("Anzac Day", Holidays.of("AU", 2026, 4, 25));
        assertEquals("King's Birthday", Holidays.of("AU", 2026, 6, 8));
        assertEquals("Boxing Day", Holidays.of("AU", 2026, 12, 26));
        assertNull(Holidays.of("AU", 2025, 1, 26));
        assertNull(Holidays.of("AU", 2026, 7, 1));
    }

    @Test public void bangladesh() {
        assertEquals("Victory Day", Holidays.of("BD", 2026, 12, 16));
        assertEquals("Independence Day", Holidays.of("BD", 2026, 3, 26));
        assertNull(Holidays.of("BD", 2026, 7, 1));
    }

    @Test public void ordinaryDay() {
        assertNull(Holidays.ontario(2026, 12, 20));
    }
}
