package com.wanderwildwood.kirinuki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.kirinuki.R
import com.wanderwildwood.kirinuki.ui.compose.theme.LocalTypographySettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * How far into a story the reader is, for a story longer than one screen (9 Dec 2026).
 *
 * The reader turns on whole rows (ReaderColumn.kt), so its pages are not known until each is laid
 * out, and only the rows on screen ever are. So the page number is counted, a turn at a time, and
 * the pages still to come are worked out: the heights of the rows seen so far are kept, the rows not
 * yet seen are taken to be as tall as those, and what is left is shared out by how far a turn has
 * gone on average (a little less than a screen, since a page stops on a whole row). The total
 * settles as the story is read, moves only when the guess is two pages or more out, and the last
 * page always says so: "12 of 12" when there is nothing after it.
 *
 * Tried on the Kompakt the same day: worked out from pixels alone, the page number lagged a turn
 * behind (a turn is less than a screen) and the total jumped between 30 and 39 on one story.
 */

/** Where the reader is: on [page] of [pages], which is a guess until [exact]. */
internal data class ReaderProgress(val page: Int, val pages: Int, val exact: Boolean = false)

/** How far down the story the page opens, and how tall the whole story is, in pixels. */
internal data class ReaderSpan(val above: Double, val total: Double)

/**
 * [ReaderSpan] for [count] rows, of which [heights] are the ones seen so far (by index), laid [gap]
 * apart; the page opens [offset] pixels into row [first]. Null with nothing laid out yet.
 *
 * A row not yet seen is guessed from [weight], how much text it holds (null for a picture or
 * anything else whose height its text does not give): the text rows seen so far say how tall a
 * row is for its text, as a fixed part (padding, the last line) and a part for each character.
 * Without weights, or for a row with none, it is guessed as tall as the like rows seen. Guessed
 * from the average alone, one Pluralistic post's total swung between 34 and 56 pages as rows of
 * one line and rows of twenty came into view.
 */
internal fun readerSpan(
    heights: Map<Int, Int>,
    count: Int,
    gap: Int,
    first: Int,
    offset: Int,
    weight: (Int) -> Int? = { null },
): ReaderSpan? {
    if (count <= 0 || heights.isEmpty()) return null
    val fit = readerFit(heights, weight)
    val others = heights.filterKeys { weight(it) == null }.values
    val other = if (others.isEmpty()) heights.values.average() else others.average()
    var total = 0.0
    var above = 0.0
    for (i in 0 until count) {
        val h = heights[i]?.toDouble() ?: weight(i)?.let { w -> fit?.let { it.first + it.second * w } } ?: other
        val step = h + if (i < count - 1) gap else 0
        if (i < first) above += step
        total += step
    }
    return ReaderSpan(above + offset.coerceAtLeast(0), total)
}

/**
 * Height against text for the text rows seen: (fixed, per character), fitted by least squares, or
 * null with too few to say. Falls back to pixels per character alone when the rows seen are all
 * about as long as each other.
 */
internal fun readerFit(
    heights: Map<Int, Int>,
    weight: (Int) -> Int?,
): Pair<Double, Double>? {
    val points = heights.mapNotNull { (i, h) -> weight(i)?.takeIf { it > 0 }?.let { it.toDouble() to h.toDouble() } }
    if (points.isEmpty()) return null
    val n = points.size
    val mx = points.sumOf { it.first } / n
    val my = points.sumOf { it.second } / n
    val sxx = points.sumOf { (x, _) -> (x - mx) * (x - mx) }
    val sxy = points.sumOf { (x, y) -> (x - mx) * (y - my) }
    if (n >= 3 && sxx > 0) {
        val k = sxy / sxx
        val h0 = my - k * mx
        if (k > 0 && h0 >= 0) return h0 to k
    }
    return 0.0 to my / mx
}

/**
 * Counts the pages turned in one story. [update] is told where the page opens after every layout;
 * a move of more than a third of a screen and up to one and a half is a turn, one way or the other.
 * Anything further is a jump (a link into the page, Read aloud moving on), after which the page is
 * worked out from how far down it is.
 */
internal class ReaderPageCounter {
    private var page = 1
    private var lastAbove: Double? = null
    private var turned = 0.0
    private var turns = 0
    private var shownPages: Int? = null

    /**
     * How far a turn goes: most of a screen to begin with, moved toward the turns seen as they come,
     * the guess weighing as much as [PRIOR_TURNS] of them. One turn alone was too few: on the phone a
     * short first turn (the title page, a long paragraph held over) put page 2's total 15 to 20 pages
     * above the rest.
     */
    private fun advance(viewport: Int): Double = (viewport * 0.85 * PRIOR_TURNS + turned) / (PRIOR_TURNS + turns)

    fun update(
        span: ReaderSpan?,
        viewport: Int,
        atTop: Boolean,
        atEnd: Boolean,
    ): ReaderProgress? {
        if (span == null || viewport <= 0) return null
        // At the top and nothing after it: one page, nothing to show.
        if (atTop && atEnd) {
            reset()
            return null
        }
        val above = span.above
        val last = lastAbove
        val delta = if (last == null) null else above - last
        when {
            atTop -> page = 1
            delta == null -> page = (above / advance(viewport)).roundToInt() + 1
            delta > viewport * 0.3 && delta <= viewport * 1.5 -> {
                page++
                turned += delta
                turns++
            }
            delta < -viewport * 0.3 && delta >= -viewport * 1.5 -> page = maxOf(1, page - 1)
            abs(delta) > viewport * 1.5 -> page = (above / advance(viewport)).roundToInt() + 1
            // A small move is the same page laid out again (a picture arriving, a line settled).
            else -> Unit
        }
        if (!atTop && page < 2) page = 2
        lastAbove = above
        if (atEnd) {
            shownPages = page
            return ReaderProgress(page, page, exact = true)
        }
        val left = (span.total - above - viewport).coerceAtLeast(0.0)
        val guess = page + ceil(left / advance(viewport)).toInt()
        val shown = shownPages
        val pages = maxOf(page + 1, if (shown != null && abs(guess - shown) < 2) shown else guess)
        shownPages = pages
        return ReaderProgress(page, pages)
    }

    private companion object {
        const val PRIOR_TURNS = 4
    }

    fun reset() {
        page = 1
        lastAbove = null
        turned = 0.0
        turns = 0
        shownPages = null
    }
}

/** How many of [marks] are filled on [page] of [pages]: the marks up to the one this page falls in. */
internal fun readerMarksFilled(page: Int, pages: Int, marks: Int): Int {
    if (pages <= 0 || marks <= 0) return 0
    if (page >= pages) return marks
    return ((page.toLong() * marks + pages - 1) / pages).toInt().coerceIn(1, marks)
}

/** One mark to a page while they fit at [MARK_MIN] each, after that the pages shared out over the marks. */
internal fun readerMarks(pages: Int, width: Dp): Int = minOf(pages, (width.value / MARK_MIN.value).toInt().coerceAtLeast(1))

private const val READER_TAIL = "paged-column-tail" // ReaderColumn's blank room after the last row

/**
 * The reader's place, kept up to date from [state]'s layout. Heights seen are dropped when the
 * text changes ([pageKey]), its size or face changes, or the screen changes width: the rows are
 * then other heights.
 */
@Composable
internal fun rememberReaderProgress(
    state: LazyListState,
    pageKey: Any?,
    weight: (Int) -> Int? = { null },
): ReaderProgress? {
    val weightNow by rememberUpdatedState(weight)
    val density = LocalDensity.current
    val textKey = listOf(LocalTypographySettings.current, density.density, density.fontScale, pageKey)
    val heights = remember(state, textKey) { HashMap<Int, Int>() }
    val counter = remember(state, textKey) { ReaderPageCounter() }
    var progress by remember(state, textKey) { mutableStateOf<ReaderProgress?>(null) }
    LaunchedEffect(state, heights, counter) {
        var width = 0
        var rowCount = -1
        snapshotFlow { state.layoutInfo }.collect { info ->
            val rows = info.visibleItemsInfo.filter { it.key != READER_TAIL }
            // ReaderColumn marks its blank tail with one pixel of padding after it (TAIL_MARK_PX).
            val count = info.totalItemsCount - if (info.afterContentPadding == 1) 1 else 0
            if (info.viewportSize.width != width || count != rowCount) {
                heights.clear()
                counter.reset()
                width = info.viewportSize.width
                rowCount = count
            }
            rows.forEach { heights[it.index] = it.size }
            val last = rows.lastOrNull()
            val first = state.firstVisibleItemIndex
            val offset = state.firstVisibleItemScrollOffset
            progress =
                counter.update(
                    span = readerSpan(heights, count, info.mainAxisItemSpacing, first, offset, weightNow),
                    viewport = info.viewportSize.height,
                    atTop = first == 0 && offset <= 0,
                    atEnd = last != null && last.index == count - 1 && last.offset + last.size <= info.viewportSize.height,
                )
        }
    }
    return progress
}

/**
 * The line under a story longer than a screen: a row of small marks, filled up to the page being
 * read and outlined after it, and "3 of 12" beside them. Marks rather than a bar shaded in, as the
 * Read aloud steps are, because the panel tells two greys apart badly and a mark either is or is
 * not filled. Nothing to press: the page is turned the way it always is.
 */
@Composable
internal fun ReaderProgressLine(
    progress: ReaderProgress?,
    modifier: Modifier = Modifier,
) {
    // The line keeps its height when there is nothing to show (a story one screen long, or one
    // still loading), so the text above it is laid out once, not again when the count arrives:
    // on E Ink a second layout is a second flash.
    val words =
        progress?.let {
            stringResource(if (it.exact) R.string.reader_page_of_last else R.string.reader_page_of, it.page, it.pages)
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 2.dp, bottom = 6.dp)
                .clearAndSetSemantics { if (words != null) contentDescription = words },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f).height(8.dp)) {
            if (progress != null) {
                val marks = readerMarks(progress.pages, maxWidth)
                val filled = readerMarksFilled(progress.page, progress.pages, marks)
                Row(modifier = Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (n in 0 until marks) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .border(1.dp, Color.Black)
                                    .then(if (n < filled) Modifier.background(Color.Black) else Modifier),
                        )
                    }
                }
            }
        }
        TextMMD(
            text =
                progress
                    ?.let { stringResource(if (it.exact) R.string.reader_page_short else R.string.reader_page_short_about, it.page, it.pages) }
                    .orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}

/** The narrowest a page's mark gets before pages share marks. */
private val MARK_MIN = 10.dp
