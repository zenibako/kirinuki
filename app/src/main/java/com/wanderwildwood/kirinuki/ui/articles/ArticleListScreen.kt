package com.wanderwildwood.kirinuki.ui.articles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.wanderwildwood.kirinuki.ui.compose.components.DottedRule
import com.wanderwildwood.kirinuki.ui.compose.components.BarTitle
import com.wanderwildwood.kirinuki.ui.PagedColumn
import com.wanderwildwood.kirinuki.ui.feedFailureWords
import com.wanderwildwood.kirinuki.ui.pulledWords
import com.wanderwildwood.kirinuki.ui.rememberPull
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.kirinuki.ui.compose.components.HouseTopBar
import com.wanderwildwood.kirinuki.R
import com.wanderwildwood.kirinuki.archmodel.FeedType
import com.wanderwildwood.kirinuki.db.room.ID_UNSET
import com.wanderwildwood.kirinuki.model.FeedListItem
import com.wanderwildwood.kirinuki.podcast.StartedEpisode
import com.wanderwildwood.kirinuki.podcast.clockText
import com.wanderwildwood.kirinuki.ui.compose.components.BarIcon
import com.wanderwildwood.kirinuki.ui.compose.theme.EInkSheet
import com.wanderwildwood.kirinuki.ui.compose.theme.Icons
import com.wanderwildwood.kirinuki.ui.compose.theme.SheetButton
import com.wanderwildwood.kirinuki.ui.compose.theme.SheetCancel

/**
 * The cuttings in one feed. Title, where it came from, when -- and nothing else:
 * a snippet only where the title alone would not tell you whether to open it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleListScreen(
    onOpenArticle: () -> Unit,
    onBack: () -> Unit,
    viewModel: ArticleListViewModel,
    modifier: Modifier = Modifier,
) {
    val items = viewModel.items.collectAsLazyPagingItems()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle(initialValue = false)
    val screenTitle by viewModel.screenTitle.collectAsStateWithLifecycle(initialValue = null)
    val (openFeedId, _) = viewModel.currentFeedAndTag.collectAsStateWithLifecycle().value
    val listState = rememberLazyListState()
    val pull = rememberPull(viewModel::refresh, viewModel.syncOutcome, viewModel.syncRunning, viewModel.syncProgress)
    val isPodcastList by viewModel.isPodcastList.collectAsStateWithLifecycle(initialValue = false)
    val unplayedOnly by viewModel.unplayedOnly.collectAsStateWithLifecycle()
    val feedFailure by viewModel.feedFailure.collectAsStateWithLifecycle(initialValue = null)
    val neverFetched by viewModel.neverFetched.collectAsStateWithLifecycle(initialValue = false)

    // Which rows are on the phone: asked again when the list changes and when the screen comes back,
    // since a download finishes or is removed while another screen is up.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val onPhone by produceState(emptySet<Long>(), items.itemCount, resumes) { value = viewModel.onPhoneIds() }
    // Where a started episode was left, so a show's list says which ones are under way.
    val places by produceState(emptyMap<Long, StartedEpisode>(), items.itemCount, resumes) { value = viewModel.startedPlaces() }

    var menuOpen by remember { mutableStateOf(false) }

    if (menuOpen) {
        EInkSheet(onDismiss = { menuOpen = false }, title = stringResource(R.string.menu_list)) {
            SheetButton(
                label = stringResource(if (isPodcastList) R.string.mark_all_as_played else R.string.mark_all_as_read),
                onClick = {
                    menuOpen = false
                    viewModel.markAllAsRead()
                },
            )
            // Only where there are episodes: a reading list has nothing to play.
            if (isPodcastList) {
                SheetButton(
                    label = stringResource(if (unplayedOnly) R.string.show_played_episodes else R.string.show_only_unplayed),
                    onClick = {
                        menuOpen = false
                        viewModel.toggleUnplayedOnly()
                    },
                )
            }
            SheetCancel(label = stringResource(R.string.cancel), onClick = { menuOpen = false })
        }
    }

    // One feed open: the bar above the list already says whose these are, and the name
    // under every title is that same word again, once per row. A tag and the two lists
    // that are not a feed keep it, because there it is the thing that tells them apart.
    val showFeedName = openFeedId <= ID_UNSET

    val title =
        when {
            syncing -> stringResource(R.string.syncing)
            screenTitle?.title != null -> screenTitle?.title.orEmpty()
            screenTitle?.type == FeedType.SAVED_ARTICLES -> stringResource(R.string.saved_articles)
            screenTitle?.type == FeedType.PODCASTS -> stringResource(R.string.podcasts)
            screenTitle?.type == FeedType.READING -> stringResource(R.string.reading)
            else -> stringResource(R.string.all_feeds)
        }

    Scaffold(
        modifier = modifier,
        topBar = {
            HouseTopBar(
                title = {
                    BarTitle(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    BarIcon(
                        icon = Icons.Back,
                        contentDescription = stringResource(R.string.go_back),
                        onClick = onBack,
                    )
                },
                actions = {
                    BarIcon(
                        icon = Icons.Refresh,
                        contentDescription = stringResource(R.string.sync),
                        onClick = { pull.pull() },
                    )
                    // Mark all and the podcast filter are in the ⋮ sheet, as the Kompakt's own
                    // apps keep their menus, and the bar keeps its width for the feed's name.
                    BarIcon(
                        icon = Icons.More,
                        contentDescription = stringResource(R.string.more_actions),
                        onClick = { menuOpen = true },
                    )
                },
            )
        },
    ) { padding ->
        // A refresh can leave the list empty for a moment between the old rows and the new
        // (Feeder #1288). Then the page stays blank and the list keeps its place, rather than
        // saying there is nothing here and laying itself out again from the top: two full
        // repaints on E Ink for a list that never changed. Only a load that has finished
        // and found nothing says so.
        if (items.itemCount == 0 && items.loadState.refresh !is LoadState.NotLoading) {
            return@Scaffold
        }
        // The line above the list: how the sync just asked for went, and when there is none,
        // why this feed's last fetch failed -- which is also why a feed can stand empty.
        val statusLine =
            pulledWords(pull.pulled, pull.pulledAt)
                ?: feedFailure?.let { feedFailureWords(it) }
                ?: if (neverFetched) stringResource(R.string.feed_not_fetched_yet) else null
        if (items.itemCount == 0) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
            ) {
                TextMMD(
                    text = stringResource(if (isPodcastList && unplayedOnly) R.string.nothing_unplayed else R.string.nothing_here),
                )
                statusLine?.let { line ->
                    TextMMD(
                        text = line,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
                    statusLine?.let { line ->
                        TextMMD(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                        DottedRule(start = 16.dp)
                    }
        Box(Modifier.weight(1f)) {
            PagedColumn(
                state = listState,
                // What was kept lives on this phone; there is nothing to fetch for it.
                onPullAtTop = if (screenTitle?.type == FeedType.SAVED_ARTICLES) null else pull::pull,
                // A list of tall rows: the article the foot cuts through shows there, and the next
                // page opens on it whole, rather than a blank band at the foot (5 Nov 2026).
                showCutRow = true,
            ) {
                items(
                    count = items.itemCount,
                    key = { index -> items.peek(index)?.id ?: index },
                ) { index ->
                    val item = items[index] ?: return@items
                    ArticleRow(
                        item = item,
                        showFeedName = showFeedName,
                        onPhone = item.id in onPhone,
                        place = places[item.id],
                        onClick = {
                            viewModel.open(item.id)
                            viewModel.markAsOpened(item.id)
                            onOpenArticle()
                        },
                    )
                    DottedRule(start = 16.dp)
                }
            }
        }
        }
    }
}

@Composable
private fun ArticleRow(
    item: FeedListItem,
    showFeedName: Boolean,
    onPhone: Boolean,
    place: StartedEpisode?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        TextMMD(
            text = item.title,
            fontWeight = if (item.unread) FontWeight.Black else FontWeight.Normal,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        // One line, joined with " · ": where from, when, how long, and for an episode how far in
        // and whether it is on the phone (plain words, so it works with the radio off). The feed's
        // name gives way first when the line is too long; the rest is short and kept whole,
        // wrapping onto a second line rather than being cut to a stub.
        val length = readingTime(item.wordCount)
        val placeText =
            place?.let {
                if (it.durationMs > 0L) {
                    stringResource(R.string.episode_position_of, clockText(it.positionMs), clockText(it.durationMs))
                } else {
                    clockText(it.positionMs)
                }
            }
        val phoneText = if (onPhone) stringResource(R.string.on_phone_mark) else null
        val tail = listOfNotNull(item.pubDate.ifBlank { null }, length, placeText, phoneText).joinToString(SEPARATOR)
        // 18 sp, a step under the title, as the stock lists set times and captions.
        val meta = MaterialTheme.typography.bodyMedium
        Row {
            if (showFeedName) {
                TextMMD(
                    text = item.feedTitle,
                    style = meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tail.isNotEmpty()) TextMMD(text = SEPARATOR, style = meta, maxLines = 1)
            }
            if (tail.isNotEmpty()) TextMMD(text = tail, style = meta, maxLines = 2)
        }
    }
}

/** Words a minute, read on paper at an ordinary pace. */
private const val WORDS_PER_MINUTE = 230

/**
 * How many minutes [words] take to read, or null when there is too little to say: under a
 * hundred words is a feed's teaser more often than an article, and "1 min" for a paragraph
 * that leads to a whole page would mislead. Rounded up, so a short read never shows as nothing.
 */
internal fun readingMinutes(words: Int): Int? =
    if (words < 100) null else (words + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE

private const val SEPARATOR = " · "

/** [readingMinutes] in one-letter units: "6m", "1h", "1h 20m"; null when there is too little to say. */
@Composable
private fun readingTime(words: Int): String? {
    val minutes = readingMinutes(words) ?: return null
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> stringResource(R.string.reading_minutes, minutes.toString())
        rest == 0 -> stringResource(R.string.reading_hours, hours.toString())
        else -> stringResource(R.string.reading_hours_minutes, hours.toString(), rest.toString())
    }
}
