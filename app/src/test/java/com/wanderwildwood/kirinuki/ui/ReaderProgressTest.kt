package com.wanderwildwood.kirinuki.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderProgressTest {
    @Test
    fun spanAddsTheRowsAboveAndGuessesTheUnseen() {
        // Ten rows seen of forty, each 100 tall with an 8 gap: 40 * 108 - 8 = 4312 px; row 20 starts 2160 down.
        val heights = (0 until 10).associateWith { 100 }
        assertEquals(ReaderSpan(2160.0 + 30, 4312.0), readerSpan(heights, count = 40, gap = 8, first = 20, offset = 30))
        assertNull(readerSpan(emptyMap(), count = 40, gap = 8, first = 0, offset = 0))
    }

    @Test
    fun unseenRowsAreGuessedFromTheirText() {
        // Seen: rows of 50, 200 and 400 characters at 40 + 0.5 px a character.
        val weights = listOf(50, 200, 400, 1000, 20, null)
        val heights = mapOf(0 to 65, 1 to 140, 2 to 240, 5 to 300)
        val fit = readerFit(heights) { weights[it] }!!
        assertEquals(40.0, fit.first, 0.01)
        assertEquals(0.5, fit.second, 0.001)
        // Row 3 guessed 540, row 4 guessed 50; the picture row is as tall as the pictures seen.
        val span = readerSpan(heights, count = 6, gap = 0, first = 0, offset = 0) { weights[it] }!!
        assertEquals(65.0 + 140 + 240 + 540 + 50 + 300, span.total, 0.01)
    }

    @Test
    fun aStoryThatFitsHasNoCount() {
        val c = ReaderPageCounter()
        assertNull(c.update(ReaderSpan(0.0, 800.0), viewport = 1000, atTop = true, atEnd = true))
    }

    @Test
    fun eachTurnIsOnePageEvenWhenItIsLessThanAScreen() {
        // The Kompakt case: a turn went 800 of a 1000 px screen, and pixels alone said page 1 again.
        val c = ReaderPageCounter()
        assertEquals(1, c.update(ReaderSpan(0.0, 8000.0), 1000, atTop = true, atEnd = false)!!.page)
        assertEquals(2, c.update(ReaderSpan(800.0, 8000.0), 1000, atTop = false, atEnd = false)!!.page)
        assertEquals(3, c.update(ReaderSpan(1600.0, 8000.0), 1000, atTop = false, atEnd = false)!!.page)
        assertEquals(2, c.update(ReaderSpan(800.0, 8000.0), 1000, atTop = false, atEnd = false)!!.page)
    }

    @Test
    fun theTotalCountsPagesByHowFarATurnGoes() {
        val c = ReaderPageCounter()
        // Before a turn, 850 a turn: 7000 px after the first page is nine more.
        assertEquals(ReaderProgress(1, 10), c.update(ReaderSpan(0.0, 8000.0), 1000, atTop = true, atEnd = false))
        // One turn of 800 moves the guess only a fifth of the way, to 840: 6200 left is eight more.
        assertEquals(ReaderProgress(2, 10), c.update(ReaderSpan(800.0, 8000.0), 1000, atTop = false, atEnd = false))
    }

    @Test
    fun aGuessOneOffKeepsTheTotalShown() {
        val c = ReaderPageCounter()
        c.update(ReaderSpan(0.0, 8000.0), 1000, atTop = true, atEnd = false)
        val shown = c.update(ReaderSpan(800.0, 8000.0), 1000, atTop = false, atEnd = false)!!.pages
        // Rows taller than guessed come into view: the story grows a little, the count stays.
        assertEquals(shown, c.update(ReaderSpan(1600.0, 8200.0), 1000, atTop = false, atEnd = false)!!.pages)
        // A lot taller: the count moves.
        assertTrue(c.update(ReaderSpan(2400.0, 12000.0), 1000, atTop = false, atEnd = false)!!.pages > shown + 1)
    }

    @Test
    fun oneShortTurnDoesNotThrowTheTotalOut() {
        val c = ReaderPageCounter()
        val first = c.update(ReaderSpan(0.0, 30000.0), 1000, atTop = true, atEnd = false)!!.pages
        // The first turn went only 400: alone it would make the rest 72 pages, not 34.
        val second = c.update(ReaderSpan(400.0, 30000.0), 1000, atTop = false, atEnd = false)!!.pages
        assertTrue(second - first < 10)
    }

    @Test
    fun theLastPageIsTheTotal() {
        val c = ReaderPageCounter()
        c.update(ReaderSpan(0.0, 2600.0), 1000, atTop = true, atEnd = false)
        c.update(ReaderSpan(900.0, 2600.0), 1000, atTop = false, atEnd = false)
        assertEquals(ReaderProgress(3, 3, exact = true), c.update(ReaderSpan(1700.0, 2600.0), 1000, atTop = false, atEnd = true))
    }

    @Test
    fun aJumpWorksThePageOutFromWhereItLands() {
        val c = ReaderPageCounter()
        c.update(ReaderSpan(0.0, 20000.0), 1000, atTop = true, atEnd = false)
        // 9000 px down at 850 a turn: page 12.
        assertEquals(12, c.update(ReaderSpan(9000.0, 20000.0), 1000, atTop = false, atEnd = false)!!.page)
    }

    @Test
    fun aSmallMoveIsTheSamePage() {
        val c = ReaderPageCounter()
        c.update(ReaderSpan(0.0, 8000.0), 1000, atTop = true, atEnd = false)
        c.update(ReaderSpan(800.0, 8000.0), 1000, atTop = false, atEnd = false)
        assertEquals(2, c.update(ReaderSpan(840.0, 8000.0), 1000, atTop = false, atEnd = false)!!.page)
    }

    @Test
    fun beforeAnyTurnAnOpenedPlaceIsWorkedOut() {
        // Opened partway (the app brought back): 2700 down at 850 a turn is page 4.
        assertEquals(4, ReaderPageCounter().update(ReaderSpan(2700.0, 9000.0), 1000, atTop = false, atEnd = false)!!.page)
    }

    @Test
    fun marksFillUpToThePage() {
        assertEquals(1, readerMarksFilled(1, 5, 5))
        assertEquals(3, readerMarksFilled(3, 5, 5))
        assertEquals(5, readerMarksFilled(5, 5, 5))
        assertEquals(1, readerMarksFilled(1, 40, 20))
        assertEquals(11, readerMarksFilled(21, 40, 20))
        assertEquals(20, readerMarksFilled(40, 40, 20))
    }

    @Test
    fun oneMarkAPageWhileTheyFit() {
        assertEquals(6, readerMarks(6, 300.dp))
        assertEquals(30, readerMarks(80, 300.dp))
    }
}
