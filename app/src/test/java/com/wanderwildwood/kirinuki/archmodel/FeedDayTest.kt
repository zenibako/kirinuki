package com.wanderwildwood.kirinuki.archmodel

import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedDayTest {
    private val newYork = ZoneId.of("America/New_York")
    private val tokyo = ZoneId.of("Asia/Tokyo")

    @Test
    fun dayOnlyDateStaysOnItsDayWest() {
        // matklad's feed: a day, no time, stored as midnight UTC.
        val date = ZonedDateTime.parse("2026-05-12T00:00Z")
        assertTrue(date.isDayOnly())
        assertEquals(LocalDate.of(2026, 5, 12), date.feedDay(newYork))
    }

    @Test
    fun dayOnlyDateStaysOnItsDayEast() {
        val date = ZonedDateTime.parse("2026-05-12T00:00-07:00")
        assertEquals(LocalDate.of(2026, 5, 12), date.feedDay(tokyo))
    }

    @Test
    fun timedDateMovesToThePhonesDay() {
        // 20:00 UTC on the 12th is the 13th in Tokyo and still the 12th in New York.
        val date = ZonedDateTime.parse("2026-05-12T20:00Z")
        assertFalse(date.isDayOnly())
        assertEquals(LocalDate.of(2026, 5, 13), date.feedDay(tokyo))
        assertEquals(LocalDate.of(2026, 5, 12), date.feedDay(newYork))
    }

    @Test
    fun aSecondPastMidnightIsATime() {
        val date = ZonedDateTime.parse("2026-05-12T00:00:01Z")
        assertFalse(date.isDayOnly())
        assertEquals(LocalDate.of(2026, 5, 11), date.feedDay(newYork))
    }
}
