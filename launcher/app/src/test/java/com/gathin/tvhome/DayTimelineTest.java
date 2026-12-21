package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DayTimelineTest {
    private static final String DAY = "Fajr\t5:15 AM\t1000\t\n"
            + "Dhuhr\t11:59 AM\t2000\t\n"
            + "Asr\t3:39 PM\t3000\tnow\n"
            + "Maghrib\t5:17 PM\t4000\t\n"
            + "Isha\t6:37 PM\t5000\t";

    @Test
    public void readsTheFivePrayersAndTheCurrentOne() {
        List<DayTimeline.Stop> s = DayTimeline.parse(DAY);
        assertEquals(5, s.size());
        assertEquals("Asr", s.get(2).name);
        assertEquals("3:39 PM", s.get(2).time);
        assertEquals(3000L, s.get(2).atMs);
        assertTrue(s.get(2).now);
        assertFalse(s.get(0).now);
    }

    @Test
    public void skipsBadLinesAndNeedsTwoStops() {
        assertEquals(2, DayTimeline.parse("A\t1\tx\nB\t2\t10\nC\t3\t20\n\t4\t30").size());
        assertEquals(Collections.emptyList(), DayTimeline.parse("Only\t1\t10"));
        assertEquals(Collections.emptyList(), DayTimeline.parse(null));
        assertEquals(Collections.emptyList(), DayTimeline.parse(""));
    }

    @Test
    public void fillsInProportionToTheTime() {
        List<DayTimeline.Stop> s = DayTimeline.parse(DAY);
        assertEquals(0f, DayTimeline.progress(s, 500), 1e-6);
        assertEquals(0f, DayTimeline.progress(s, 1000), 1e-6);
        assertEquals(0.5f, DayTimeline.progress(s, 3000), 1e-6);
        assertEquals(0.625f, DayTimeline.progress(s, 3500), 1e-6);
        assertEquals(1f, DayTimeline.progress(s, 9000), 1e-6);
    }
}
