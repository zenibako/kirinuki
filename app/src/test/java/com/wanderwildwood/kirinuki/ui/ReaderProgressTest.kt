package com.wanderwildwood.kirinuki.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderProgressTest {
    private fun seen(vararg pairs: Pair<Int, Int>) = mapOf(*pairs)

    @Test
    fun aStoryThatFitsHasNoCount() {
        assertNull(readerProgress(seen(0 to 100, 1 to 200), count = 2, gap = 8, viewport = 1000, first = 0, offset = 0, atEnd = true))
    }

    @Test
    fun nothingLaidOutHasNoCount() {
        assertNull(readerProgress(emptyMap(), count = 10, gap = 8, viewport = 1000, first = 0, offset = 0, atEnd = false))
    }

    @Test
    fun theFirstPageGuessesFromTheRowsSeen() {
        // Ten rows seen of forty, each 100 tall with an 8 gap: 40 * 108 - 8 = 4312 px, five screens.
        val heights = (0 until 10).associateWith { 100 }
        assertEquals(ReaderProgress(1, 5), readerProgress(heights, count = 40, gap = 8, viewport = 1000, first = 0, offset = 0, atEnd = false))
    }

    @Test
    fun laterPagesCountFromWhatIsAbove() {
        val heights = (0 until 40).associateWith { 100 }
        // Row 20 starts 2160 px down: the third page.
        assertEquals(ReaderProgress(3, 5), readerProgress(heights, count = 40, gap = 8, viewport = 1000, first = 20, offset = 0, atEnd = false))
    }

    @Test
    fun aPageInsideATallRowCountsItsOffset() {
        val heights = seen(0 to 50, 1 to 5000)
        assertEquals(3, readerProgress(heights, count = 2, gap = 8, viewport = 1000, first = 1, offset = 2000, atEnd = false)!!.page)
    }

    @Test
    fun theLastPageIsTheTotal() {
        val heights = (0 until 40).associateWith { 100 }
        assertEquals(ReaderProgress(4, 4), readerProgress(heights, count = 40, gap = 8, viewport = 1000, first = 35, offset = 0, atEnd = true))
    }

    @Test
    fun aGuessTooSmallStillLeavesAPageAfterThisOne() {
        // Short rows seen first; the rest turn out taller, so the guess runs out before the story.
        val heights = (0 until 40).associateWith { 25 }
        val p = readerProgress(heights, count = 40, gap = 0, viewport = 1000, first = 40 - 1, offset = 0, atEnd = false)!!
        assertEquals(p.page + 1, p.pages)
    }

    @Test
    fun marksFillUpToThePage() {
        assertEquals(1, readerMarksFilled(1, 5, 5))
        assertEquals(3, readerMarksFilled(3, 5, 5))
        assertEquals(5, readerMarksFilled(5, 5, 5))
        // Forty pages on twenty marks: page 1 fills one, page 21 eleven, the last all of them.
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
