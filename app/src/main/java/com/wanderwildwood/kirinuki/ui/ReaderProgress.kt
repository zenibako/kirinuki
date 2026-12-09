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

/*
 * How far into a story the reader is, for a story longer than one screen (9 Dec 2026).
 *
 * The reader turns on whole rows (ReaderColumn.kt), so its pages are not known until each is laid
 * out, and only the rows on screen ever are. The count here is worked out from the rows it has
 * seen: each one's height is kept as it goes by, the rows not yet seen are taken to be as tall as
 * the ones that were, and a screen's worth of that is a page. It settles as the story is read, and
 * the last page always says so: "12 of 12" when there is nothing after it.
 */

/** Where the reader is: on [page] of about [pages]. */
internal data class ReaderProgress(val page: Int, val pages: Int)

/**
 * Where the reader is in [count] rows, of which [heights] are the ones seen so far (by index),
 * laid [gap] apart down a screen [viewport] pixels tall; the page opens [offset] pixels into row
 * [first]. [atEnd]: nothing comes after this page. Null for a story that fits on one screen, or
 * one not yet laid out.
 */
internal fun readerProgress(
    heights: Map<Int, Int>,
    count: Int,
    gap: Int,
    viewport: Int,
    first: Int,
    offset: Int,
    atEnd: Boolean,
): ReaderProgress? {
    if (count <= 0 || viewport <= 0 || heights.isEmpty()) return null
    val typical = heights.values.sum().toDouble() / heights.size
    fun height(i: Int): Double = heights[i]?.toDouble() ?: typical
    var total = 0.0
    var above = 0.0
    for (i in 0 until count) {
        val step = height(i) + if (i < count - 1) gap else 0
        if (i < first) above += step
        total += step
    }
    above += offset.coerceAtLeast(0)
    // At the top and nothing after it: one page, nothing to show.
    if (first == 0 && offset <= 0 && atEnd) return null
    val page = (above / viewport).toInt() + 1
    // A page ends on a whole row, so it carries a little less than a screen: round up.
    val guess = kotlin.math.ceil(total / viewport).toInt().coerceAtLeast(1)
    return if (atEnd) {
        ReaderProgress(page, page)
    } else {
        ReaderProgress(page, maxOf(guess, page + 1))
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
): ReaderProgress? {
    val density = LocalDensity.current
    val textKey = listOf(LocalTypographySettings.current, density.density, density.fontScale, pageKey)
    val heights = remember(state, textKey) { HashMap<Int, Int>() }
    var progress by remember(state, textKey) { mutableStateOf<ReaderProgress?>(null) }
    LaunchedEffect(state, heights) {
        var width = 0
        var rowCount = -1
        snapshotFlow { state.layoutInfo }.collect { info ->
            val rows = info.visibleItemsInfo.filter { it.key != READER_TAIL }
            // ReaderColumn marks its blank tail with one pixel of padding after it (TAIL_MARK_PX).
            val count = info.totalItemsCount - if (info.afterContentPadding == 1) 1 else 0
            if (info.viewportSize.width != width || count != rowCount) {
                heights.clear()
                width = info.viewportSize.width
                rowCount = count
            }
            rows.forEach { heights[it.index] = it.size }
            val last = rows.lastOrNull()
            val atEnd = last != null && last.index == count - 1 && last.offset + last.size <= info.viewportSize.height
            progress =
                readerProgress(
                    heights = heights,
                    count = count,
                    gap = info.mainAxisItemSpacing,
                    viewport = info.viewportSize.height,
                    first = state.firstVisibleItemIndex,
                    offset = state.firstVisibleItemScrollOffset,
                    atEnd = atEnd,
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
            stringResource(if (it.page == it.pages) R.string.reader_page_of_last else R.string.reader_page_of, it.page, it.pages)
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
            text = progress?.let { stringResource(R.string.reader_page_short, it.page, it.pages) }.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}

/** The narrowest a page's mark gets before pages share marks. */
private val MARK_MIN = 10.dp
