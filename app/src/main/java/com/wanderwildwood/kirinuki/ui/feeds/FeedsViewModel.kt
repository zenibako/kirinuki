package com.wanderwildwood.kirinuki.ui.feeds

import android.app.Application
import com.wanderwildwood.kirinuki.archmodel.MainPageShows
import com.wanderwildwood.kirinuki.podcast.ContinueItem
import com.wanderwildwood.kirinuki.podcast.EpisodeStore
import com.wanderwildwood.kirinuki.podcast.LocalFolderSync
import com.wanderwildwood.kirinuki.podcast.continueItems
import androidx.paging.PagingData
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.wanderwildwood.kirinuki.archmodel.Repository
import com.wanderwildwood.kirinuki.base.DIAwareViewModel
import com.wanderwildwood.kirinuki.background.runOnceRssSync
import com.wanderwildwood.kirinuki.model.FeedUnreadCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.wanderwildwood.kirinuki.db.room.FeedTitle
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kodein.di.DI
import org.kodein.di.instance

class FeedsViewModel(
    di: DI,
) : DIAwareViewModel(di) {
    private val repository: Repository by instance()
    private val localFolderSync: LocalFolderSync by instance()
    private val app: Application by instance()
    val items: Flow<PagingData<FeedUnreadCount>> =
        repository.getPagedNavDrawerItems().cachedIn(viewModelScope)

    /**
     * What the main page shows: the setting, or everything while podcasts are off (Settings), when
     * there are no episodes and Podcasts only would leave the page empty.
     */
    val mainPageShows: StateFlow<MainPageShows> =
        combine(repository.mainPageShows, repository.showPodcasts) { shows, on ->
            if (on) shows else MainPageShows.EVERYTHING
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            if (repository.showPodcasts.value) repository.mainPageShows.value else MainPageShows.EVERYTHING,
        )

    private val startedEpisodes = MutableStateFlow<List<ContinueItem>>(emptyList())

    /**
     * What was started and not finished, newest first, for the Continue section. Only
     * episodes: the app keeps no place in an article. Empty under "Articles only".
     */
    val continueList: StateFlow<List<ContinueItem>> =
        combine(startedEpisodes, repository.mainPageShows, repository.showPodcasts) { list, shows, on ->
            if (on && shows.showsPodcasts) list else emptyList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Under "Podcasts only", the feeds not one item has been fetched for yet. A feed is a podcast
     * once an episode with a sound file has arrived, so until its first fetch nothing says which
     * it is; listed apart, a podcast just imported or added is not lost from the main page.
     * Everywhere else they are in the list already, with the reading feeds.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val nothingFetched: StateFlow<List<FeedTitle>> =
        mainPageShows
            .flatMapLatest { shows ->
                if (shows == MainPageShows.PODCASTS) repository.getFeedsWithNothingFetched() else flowOf(emptyList())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Read again each time the page comes to the front: the place moves while an episode plays. */
    fun reloadContinue() {
        viewModelScope.launch {
            startedEpisodes.value =
                withContext(Dispatchers.IO) {
                    val started = EpisodeStore(app).started().take(MAX_STARTED)
                    continueItems(started, repository.getEpisodesToContinue(started.map { it.itemId }))
                }
        }
    }

    fun openEpisode(itemId: Long) {
        repository.setCurrentArticle(itemId)
        viewModelScope.launch { repository.markAsOpened(itemId) }
    }

    val syncing: Flow<Boolean> = repository.currentlySyncing

    val syncOutcome = repository.syncOutcome
    val syncRunning = repository.syncWorkerRunning
    val syncProgress = repository.syncProgress

    val expandedTags: StateFlow<Set<String>> = repository.expandedTags

    fun toggleTagExpansion(tag: String) = repository.toggleTagExpansion(tag)

    fun open(
        feedId: Long,
        tag: String,
    ) = repository.setCurrentFeedAndTag(feedId = feedId, tag = tag)

    fun refresh() {
        viewModelScope.launch {
            // Folders on the phone are read now: the sync job waits for a network they do not need.
            localFolderSync.syncAll()
            runOnceRssSync(di = di, forceNetwork = true, triggeredByUser = true)
        }
    }

    private companion object {
        const val MAX_STARTED = 50
    }
}
