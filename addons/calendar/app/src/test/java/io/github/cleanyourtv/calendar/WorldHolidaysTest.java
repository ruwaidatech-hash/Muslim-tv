package io.github.cleanyourtv.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class WorldHolidaysTest {
    private static String h(String cc, int y, int m, int d) {
        return Holidays.of(cc, y, m, d);
    }

    @Test public void britain() {
        assertEquals("Early May Bank Holiday", h("GB", 2026, 5, 4));
        assertEquals("Spring Bank Holiday", h("GB", 2026, 5, 25));
        assertEquals("Summer Bank Holiday", h("GB", 2026, 8, 31));
        assertEquals("Boxing Day", h("GB", 2026, 12, 28));        // the 26th is a Saturday
        assertEquals("Boxing Day", h("GB", 2022, 12, 26));        // Christmas on a Sunday
        assertEquals("Christmas Day", h("GB", 2022, 12, 27));
        assertEquals("Christmas Day", h("GB", 2021, 12, 27));     // Christmas on a Saturday
        assertEquals("Boxing Day", h("GB", 2021, 12, 28));
        assertNull(h("GB", 2022, 12, 25));
    }

    @Test public void westernEurope() {
        assertEquals("Ascension Day", h("FR", 2026, 5, 14));
        assertEquals("Whit Monday", h("FR", 2026, 5, 25));
        assertEquals("Bastille Day", h("FR", 2026, 7, 14));
        assertEquals("German Unity Day", h("DE", 2026, 10, 3));
        assertEquals("Good Friday", h("DE", 2026, 4, 3));
        assertEquals("Republic Day", h("IT", 2026, 6, 2));
        assertEquals("National Day", h("ES", 2026, 10, 12));
        assertEquals("King's Day", h("NL", 2025, 4, 26));          // the 27th was a Sunday
        assertEquals("King's Day", h("NL", 2026, 4, 27));
        assertEquals("National Day", h("BE", 2026, 7, 21));
        assertEquals("Midsummer Eve", h("SE", 2026, 6, 19));
        assertEquals("Midsummer Day", h("SE", 2026, 6, 20));
        assertEquals("All Saints' Day", h("SE", 2026, 10, 31));
        assertEquals("Corpus Christi", h("AT", 2026, 6, 4));
        assertNull(h("FR", 2026, 7, 15));
    }

    @Test public void japan() {
        assertEquals("Coming of Age Day", h("JP", 2026, 1, 12));
        assertEquals("Vernal Equinox Day", h("JP", 2026, 3, 20));
        assertEquals("Substitute Holiday", h("JP", 2026, 5, 6));   // Constitution Day on a Sunday
        assertEquals("Substitute Holiday", h("JP", 2025, 2, 24));  // the Emperor's Birthday on a Sunday
        assertEquals("Marine Day", h("JP", 2026, 7, 20));
        assertEquals("Respect for the Aged Day", h("JP", 2026, 9, 21));
        assertEquals("Citizens' Holiday", h("JP", 2026, 9, 22));
        assertEquals("Autumnal Equinox Day", h("JP", 2026, 9, 23));
        assertEquals("Sports Day", h("JP", 2026, 10, 12));
        assertNull(h("JP", 2026, 5, 7));
    }

    @Test public void korea() {
        assertEquals("Seollal holiday", h("KR", 2026, 2, 16));
        assertEquals("Seollal (Lunar New Year)", h("KR", 2026, 2, 17));
        assertEquals("Seollal holiday", h("KR", 2026, 2, 18));
        assertEquals("Buddha's Birthday", h("KR", 2026, 5, 24));
        assertEquals("Chuseok", h("KR", 2026, 9, 25));
        assertEquals("Chuseok holiday", h("KR", 2026, 9, 26));
        assertEquals("Hangul Day", h("KR", 2026, 10, 9));
        assertEquals("Seollal (Lunar New Year)", h("KR", 2027, 2, 7));
    }

    @Test public void china() {
        assertEquals("Spring Festival Eve", h("CN", 2026, 2, 16));
        assertEquals("Spring Festival", h("CN", 2026, 2, 17));
        assertEquals("Spring Festival", h("CN", 2025, 1, 29));
        assertEquals("Qingming Festival", h("CN", 2026, 4, 5));
        assertEquals("Qingming Festival", h("CN", 2025, 4, 4));
        assertEquals("Dragon Boat Festival", h("CN", 2026, 6, 19));
        assertEquals("Mid-Autumn Festival", h("CN", 2026, 9, 25));
        assertEquals("National Day", h("CN", 2026, 10, 1));
        assertNull(h("CN", 2070, 2, 11));   // past the lunar table: no festival shown, no crash
    }

    @Test public void unknownCountryAndBadDate() {
        assertNull(h("ZZ", 2026, 1, 1));
        assertNull(h("JP", 2026, 2, 30));
    }
}
