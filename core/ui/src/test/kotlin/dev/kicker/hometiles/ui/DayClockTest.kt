package dev.kicker.hometiles.ui

import dev.kicker.hometiles.data.Appearance
import dev.kicker.hometiles.data.ClockDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * the dementia day clock (issue #28): weekday with the part of the day, the time, the full
 * date with the year.
 */
class DayClockTest {

    @Test
    fun `every hour has its part of the day`() {
        assertEquals(DayPart.NIGHT, ClockFormat.dayPart(4))
        assertEquals(DayPart.MORNING, ClockFormat.dayPart(5))
        assertEquals(DayPart.MORNING, ClockFormat.dayPart(11))
        assertEquals(DayPart.AFTERNOON, ClockFormat.dayPart(12))
        assertEquals(DayPart.AFTERNOON, ClockFormat.dayPart(16))
        assertEquals(DayPart.EVENING, ClockFormat.dayPart(17))
        assertEquals(DayPart.EVENING, ClockFormat.dayPart(20))
        assertEquals(DayPart.NIGHT, ClockFormat.dayPart(21))
        assertEquals(DayPart.NIGHT, ClockFormat.dayPart(0))
        assertEquals(DayPart.entries.toSet(), (0..23).map(ClockFormat::dayPart).toSet())
    }

    @Test
    fun `the tile shows the full date with the year`() {
        val first = ClockFormat.dateSkeleton(ClockDisplay.DAY_PART, onTile = true)!!
        assertTrue("year", 'y' in first)
        assertTrue("month in full", "MMMM" in first)
        assertFalse("the weekday stands in the line above", 'E' in first)
    }

    @Test
    fun `only the day clock carries the part of the day`() {
        assertEquals(
            listOf(ClockDisplay.DAY_PART),
            ClockDisplay.entries.filter(ClockFormat::showsDayPart),
        )
    }

    @Test
    fun `the old date switch says there is a date`() {
        assertTrue(Appearance().withClock(ClockDisplay.DAY_PART).clockShowsDate)
    }
}
