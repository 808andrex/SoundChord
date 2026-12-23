package com.music.bitchord.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.bitchord.R
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.auth.SignedIn
import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.auth.YouTubeProfile
import com.music.bitchord.auth.profileId
import com.music.bitchord.auth.sessionId
import com.music.bitchord.auth.adjacentProfile
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.CuratedPlaylistClassifier
import com.music.bitchord.data.FeaturedLibraryPlaylistResolver
import com.music.bitchord.data.LibraryFeaturedSnapshot
import com.music.bitchord.data.LibraryRecentsStore
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.PlaylistCovers
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.TopPicks
import com.music.bitchord.data.AppleArtistPhotos
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.data.stats.ArtistFacts
import android.util.Log
import java.io.File
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import com.music.bitchord.data.model.SPOTIFY_MISSING_PREFIX
import com.music.bitchord.data.model.SPOTIFY_PENDING_PREFIX
import com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.bitchord.ui.app.UserArtistPoolResolver
import com.soundchord.features.daypart.data.DaypartRepository
import com.soundchord.features.daypart.data.UserGenre
import com.soundchord.features.editorial.data.AppleMusicEditorialItem
import com.soundchord.features.editorial.data.AppleMusicEditorialRepository
import com.soundchord.features.editorial.data.EditorialItemKind
import com.soundchord.features.editorial.data.AlbumRelatedDatabaseCache
import com.soundchord.features.editorial.data.AlbumRelatedRepository
import com.soundchord.features.home.data.HomeHybridDatabaseCache
import com.soundchord.features.stations.data.StationsForYouRepository
import com.soundchord.features.playlists.data.PlaylistsForYouRepository
import com.soundchord.features.playlistimport.data.AppleMusicPlaylist
import com.soundchord.features.playlistimport.data.AppleMusicPlaylistClient
import com.soundchord.features.playlistimport.data.AppleMusicPlaylistRepository
import com.music.bitchord.ui.screens.NativeHomeShelvesHolder
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.backup.BackupFrequency
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.data.spotify.SpotifyTrack
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.navigation.AppNavigator
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.innertube.PlaybackTracker
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.auth.CapturedSession
import com.music.bitchord.auth.WebSessionMode
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.AccountChannel
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeFeed
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MelodicFeaturedPlaylistCard
import com.music.bitchord.data.model.deduplicatePreferExplicit
import com.music.bitchord.data.model.isOfficialMusicVideoItem
import com.music.bitchord.data.model.isOfficialQuickPickSong
import com.music.bitchord.data.model.isRealAlbumItem
import com.music.bitchord.data.model.withoutRepeatsOf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.SongMenu
import com.music.bitchord.data.model.SubscriptionState
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import com.music.bitchord.data.sources.AddonSource
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceResolver
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.BoundedContextRequests
import com.music.bitchord.playback.DirectSourceGate
import com.music.bitchord.playback.contextEntryKey
import com.music.bitchord.playback.StreamChoice
import com.music.bitchord.ui.screens.AppleMusicLibraryUiState
import com.music.bitchord.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.bitchord.ui.screens.buildAppleMusicLibraryUiState
import com.soundchord.features.radio.data.PreferencesRadioFavoritesStore
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.matchesSearch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

const val APPLE_MUSIC_PAGE_PREFIX = "apple:playlist:"
private const val APPLE_MUSIC_TRACKS_PENDING = "apple-music:tracks-pending"
const val APPLE_MUSIC_ALBUM_PREFIX = "apple:album:"

/** What the Search tab searches: YouTube Music, or the Local Music folder on this device. */
enum class SearchSource { YOUTUBE, LIBRARY, RADIO, ADDONS }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val authStore = AuthStore(app)

    // Process-wide, so the playback service offers Like on the same tracks.
    private val _signedIn = SignedIn.state(app)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    private val _home = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val home: StateFlow<UiState<List<HomeShelf>>> = _home.asStateFlow()

    private val _expandedShowAllShelf = MutableStateFlow<HomeShelf?>(null)
    val expandedShowAllShelf: StateFlow<HomeShelf?> = _expandedShowAllShelf.asStateFlow()

    private val _expandedShowAllLoading = MutableStateFlow(false)
    val expandedShowAllLoading: StateFlow<Boolean> = _expandedShowAllLoading.asStateFlow()
    private var expandedShowAllJob: Job? = null

    private val _expandedArtistShelf = MutableStateFlow<HomeShelf?>(null)
    val expandedArtistShelf: StateFlow<HomeShelf?> = _expandedArtistShelf.asStateFlow()
    private val _expandedArtistShelfLoading = MutableStateFlow(false)
    val expandedArtistShelfLoading: StateFlow<Boolean> = _expandedArtistShelfLoading.asStateFlow()
    private var expandedArtistShelfJob: Job? = null

    private val _melodicQuickPicks = MutableStateFlow<List<ShelfItem>>(emptyList())
    val melodicQuickPicks: StateFlow<List<ShelfItem>> = _melodicQuickPicks.asStateFlow()
    private var melodicQuickPicksJob: Job? = null
    private var lastMelodicQuickPicksIdentity: String? = null

    private val _melodicTrendingSongs = MutableStateFlow<List<ShelfItem>>(emptyList())
    val melodicTrendingSongs: StateFlow<List<ShelfItem>> = _melodicTrendingSongs.asStateFlow()
    private val _melodicTrendingLoading = MutableStateFlow(false)
    val melodicTrendingLoading: StateFlow<Boolean> = _melodicTrendingLoading.asStateFlow()
    private var melodicTrendingJob: Job? = null
    private var melodicTrendingGeneration = 0

    private val _melodicRecommendedAlbums = MutableStateFlow<List<ShelfItem>>(emptyList())
    val melodicRecommendedAlbums: StateFlow<List<ShelfItem>> = _melodicRecommendedAlbums.asStateFlow()
    private var melodicRecommendedAlbumsJob: Job? = null

    private val _melodicLatestVideos = MutableStateFlow<List<ShelfItem>>(emptyList())
    val melodicLatestVideos: StateFlow<List<ShelfItem>> = _melodicLatestVideos.asStateFlow()
    private var melodicLatestVideosJob: Job? = null

    private val _melodicFeaturedPlaylists = MutableStateFlow<List<MelodicFeaturedPlaylistCard>>(emptyList())
    val melodicFeaturedPlaylists: StateFlow<List<MelodicFeaturedPlaylistCard>> = _melodicFeaturedPlaylists.asStateFlow()
    private var melodicFeaturedJob: Job? = null

    private val _melodicCommunityPlaylists = MutableStateFlow<List<MelodicFeaturedPlaylistCard>>(emptyList())
    val melodicCommunityPlaylists: StateFlow<List<MelodicFeaturedPlaylistCard>> = _melodicCommunityPlaylists.asStateFlow()
    private var melodicCommunityJob: Job? = null

    private val _artistAppleMusicPlaylists = MutableStateFlow<Map<String, List<ShelfItem>>>(emptyMap())
    val artistAppleMusicPlaylists: StateFlow<Map<String, List<ShelfItem>>> = _artistAppleMusicPlaylists.asStateFlow()
    private val artistAppleMusicPlaylistJobs = mutableMapOf<String, Job>()
    private val artistAppleMusicPlaylistLoads = mutableSetOf<String>()

    private val _artistAboutPhotos = MutableStateFlow<Map<String, String>>(emptyMap())
    val artistAboutPhotos: StateFlow<Map<String, String>> = _artistAboutPhotos.asStateFlow()
    private val artistAboutPhotoLoads = mutableSetOf<String>()

    private val _melodicSavedOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /**
     * Token for the next page of Home shelves; null once there's nothing
     * more. Declared here rather than by [loadMoreHome] because [init] calls
     * [loadHome] synchronously up to its first suspension point — a property
     * declared after [init] would still be null when that runs.
     */
    private var homeContinuation: String? = null

    /** Titles already on screen from fresh responses in the current Home load. */
    private val homeSeenTitles = mutableSetOf<String>()
    private var homeCachedBaseline: List<HomeShelf> = emptyList()
    private val homeFreshAccumulator = mutableListOf<HomeShelf>()
    private var homeLastPersistedSnapshot: List<HomeShelf>? = null
    private var homeContinuationFailures = 0
    private var homeEmptyContinuationHops = 0
    private var networkCountrySyncJob: Job? = null
    private var networkCountryCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var lastKnownVpnActive: Boolean? = null
    @Volatile
    private var lastKnownNetworkHandle: Long? = null

    private val _homeLoadingMore = MutableStateFlow(false)

    /**
     * Requests still filling out the first Play page. The core feed and each
     * supplement browse run in parallel and publish as they land, so the list
     * goes Success while several shelves are still on the wire — counted here
     * so the feed can say more is coming instead of just ending mid-load.
     */
    private val _homePendingShelves = MutableStateFlow(0)

    /** True whenever shelves are still due at the end of the feed, from either source. */
    val homeLoadingMore: StateFlow<Boolean> =
        combine(_homeLoadingMore, _homePendingShelves) { paging, pending -> paging || pending > 0 }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _homeRecentlyPlayedLoading = MutableStateFlow(false)
    val homeRecentlyPlayedLoading: StateFlow<Boolean> = _homeRecentlyPlayedLoading.asStateFlow()
    private val homeLoadGeneration = AtomicLong(0L)

    /**
     * Home's "Top Picks for You" row: null until built, empty if there was
     * nothing to build it from. Declared ahead of [init] for the same reason
     * as [homeContinuation] — [loadHome] reaches it synchronously.
     */
    private val _topPicks = MutableStateFlow<List<TopPick>?>(null)
    val topPicks: StateFlow<List<TopPick>?> = _topPicks.asStateFlow()
    private val _topPicksLoading = MutableStateFlow(false)
    val topPicksLoading: StateFlow<Boolean> = _topPicksLoading.asStateFlow()
    private var topPicksJob: Job? = null
    @Volatile
    private var remotePlaylistsLoaded: Boolean = false
    private var lastKnownLocalPlaylistIds: Set<String> = emptySet()

    private val _explore = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)
    val explore: StateFlow<UiState<List<MoodGenreSection>>> = _explore.asStateFlow()

    private val _selectedMoodGenre = MutableStateFlow<MoodGenre?>(null)
    val selectedMoodGenre: StateFlow<MoodGenre?> = _selectedMoodGenre.asStateFlow()
    private val _melodicSearchMoodGenres = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)
    val melodicSearchMoodGenres: StateFlow<UiState<List<MoodGenreSection>>> = _melodicSearchMoodGenres.asStateFlow()
    private var melodicSearchMoodGenresRequested = false
    private var melodicSearchMoodGenresJob: Job? = null
    private val melodicMoodArtworkCache = ConcurrentHashMap<Pair<String, String?>, List<String>>()
    private val melodicMoodShelvesCache = ConcurrentHashMap<Pair<String, String?>, List<HomeShelf>>()
    private val melodicMoodInFlightKeys = ConcurrentHashMap.newKeySet<Pair<String, String?>>()
    @Volatile private var melodicMoodArtworkPrefsHydrated = false

    private val _moodGenreShelves = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val moodGenreShelves: StateFlow<UiState<List<HomeShelf>>> = _moodGenreShelves.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val results: StateFlow<UiState<List<SearchResult>>?> = _results.asStateFlow()

    private val _appleMusicPlaylists = MutableStateFlow<List<BrowseItem>>(emptyList())
    val appleMusicPlaylists: StateFlow<List<BrowseItem>> = _appleMusicPlaylists.asStateFlow()
    private var appleMusicSearchJob: Job? = null

    /** The mixed YouTube Music result page is the fast, useful default. */
    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    private val _searchLoadingMore = MutableStateFlow(false)
    val searchLoadingMore: StateFlow<Boolean> = _searchLoadingMore.asStateFlow()

    /** Increments once per first-page request so the UI can reset its list. */
    private val _searchScrollReset = MutableStateFlow(0)
    val searchScrollReset: StateFlow<Int> = _searchScrollReset.asStateFlow()

    /** Persistent horizontal scroll states for ExploreScreen rows: sectionKey -> (firstVisibleItemIndex, firstVisibleItemScrollOffset) */
    val exploreRowScrollStates = mutableMapOf<String, Pair<Int, Int>>()

    fun getExploreRowScroll(key: String): Pair<Int, Int> = exploreRowScrollStates[key] ?: (0 to 0)

    fun saveExploreRowScroll(key: String, index: Int, offset: Int) {
        exploreRowScrollStates[key] = index to offset
    }

    /** True while a committed search is in flight — gates suggestion/media callbacks. */
    private var searchSubmitted = false

    /**
     * What the search page offers while a query is being typed, led by the
     * query itself.
     *
     * Non-empty *is* the signal that the field is mid-edit, so the screen
     * needs no second flag: these rows are shown in place of the results
     * whenever there are any, and cleared the moment a search is actually run
     * — see [submitSearch], [searchFor].
     *
     * Element 0 is always the raw text as typed. It's put there by the
     * keystroke itself rather than taken from the response, so the row the
     * thumb is already heading for is correct before the network answers, and
     * stays correct if it never does — YouTube's list never contains the
     * half-typed text, only completions of it.
     */
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /**
     * Live media results shown alongside typeahead suggestions. Populated by a
     * lightweight search that runs in parallel with text completions; the UI
     * renders these as playable track cards and browse items below the text
     * suggestion rows. Cleared when the user commits to a search or empties
     * the field.
     */
    private val _typeaheadResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val typeaheadResults: StateFlow<List<SearchResult>> = _typeaheadResults.asStateFlow()

    /** Where the Search tab looks — see [setSearchSource]. */
    private val _searchSource = MutableStateFlow(SearchSource.YOUTUBE)
    val searchSource: StateFlow<SearchSource> = _searchSource.asStateFlow()

    /**
     * The Addons source's answer for the submitted query: every enabled addon
     * searched at once and their rows interleaved. Null until something has
     * been submitted. These songs carry source track keys, so a tap plays the
     * addon's own stream with no YouTube lookup in between.
     */
    private val _addonResults = MutableStateFlow<UiState<List<Song>>?>(null)
    val addonResults: StateFlow<UiState<List<Song>>?> = _addonResults.asStateFlow()
    private var addonSearchJob: Job? = null

    /** The words typed into the Addons search before, newest first. */
    val addonSearchHistory: StateFlow<List<String>> = SearchHistory.addonRecent

    fun removeAddonSearch(query: String) = SearchHistory.removeAddonQuery(query)

    fun clearAddonSearchHistory() = SearchHistory.clearAddonQueries()

    /** Every track in the Local Music folder, read when the Library source is picked. */
    private val _librarySongs = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)

    /**
     * The Library source's answer for the current query: the Local Music
     * folder narrowed by the same match its own filter box uses, so the two
     * places never disagree about what is on the device. Null while the field
     * is empty — there is nothing asked yet.
     */
    val libraryResults: StateFlow<UiState<List<Song>>?> = combine(_librarySongs, _query) { state, query ->
        val term = query.trim()
        when {
            term.isEmpty() -> null
            state is UiState.Success -> UiState.Success(state.data.filter { it.matchesSearch(term) })
            else -> state
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // The search pipeline's own state. Declared here, above [init], because
    // that is where the collector is started from and a property declared
    // below it would still be null when it runs. See [startSearchPipeline].

    /**
     * Buffered so an emission is never lost to a collector that happens to be
     * mid-search, and [BufferOverflow.DROP_OLDEST] because when two arrive
     * together the later one is the one meant.
     */
    private val searchRequests = MutableSharedFlow<SearchRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * The same arrangement as [searchRequests], for the typeahead — where the
     * drop policy earns its keep rather than just being safe: this one really
     * does take a keystroke each, and a fast typist's backlog should collapse
     * to the prefix they ended on instead of being worked through a letter at
     * a time.
     */
    private val suggestRequests = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val newestRequestId = AtomicLong(0L)

    /**
     * Results of recent searches, so a query searched before is answered
     * without asking again. That covers the two ways a query is repeated most:
     * a filter tab, which re-runs the same text against a different tab and
     * then usually goes back, and a term tapped out of the recent searches.
     *
     * Its other half is [prefixMatch], which is what the typeahead makes worth
     * keeping: picking "coldplay yellow" off a list is normally preceded by
     * having searched "coldplay", and those results are close enough to leave
     * up for the moment the narrower one takes rather than blanking the page
     * to a spinner.
     */
    private data class SearchCacheEntry(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    private data class SearchSession(
        val key: String,
        val requestId: Long,
        val filter: SearchFilter,
        val continuation: String?,
    )

    private val searchCache = LruCache<String, SearchCacheEntry>(SEARCH_CACHE_ENTRIES)
    private var searchSession: SearchSession? = null
    private var melodicEnrichmentJob: Job? = null

    /** Synced lyrics for whatever is playing; null while unknown or absent. */
    private val _lyrics = MutableStateFlow<List<LyricLine>?>(null)
    val lyrics: StateFlow<List<LyricLine>?> = _lyrics.asStateFlow()

    /** Which of the four databases [lyrics] came from, for the panel's credit. */
    private val _lyricsSource = MutableStateFlow<LyricsSource?>(null)
    val lyricsSource: StateFlow<LyricsSource?> = _lyricsSource.asStateFlow()

    /**
     * Whether the lookup for the current track has finished. [lyrics] alone
     * can't tell "still looking" apart from "looked, found nothing" — both
     * are null — and the player needs that distinction to show "Lyrics not
     * available" only once it actually means that.
     */
    private val _lyricsChecked = MutableStateFlow(false)
    val lyricsChecked: StateFlow<Boolean> = _lyricsChecked.asStateFlow()

    /** Radio streams have no catalogue lyrics; clear the previous track immediately. */
    fun clearLyrics() {
        lyricsJob?.cancel()
        manualLyricsJobs.values.forEach(Job::cancel)
        manualLyricsJobs.clear()
        currentLyricsRequest = null
        lyricsFor = null
        _lyrics.value = null
        _lyricsSource.value = null
        _lyricsChecked.value = true
        _lyricsProviderStates.value = LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED }
    }

    private var lyricsJob: Job? = null
    private val manualLyricsJobs = mutableMapOf<LyricsSource, Job>()

    private val _lyricsProviderStates = MutableStateFlow(
        LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED },
    )
    val lyricsProviderStates: StateFlow<Map<LyricsSource, LyricsProviderState>> =
        _lyricsProviderStates.asStateFlow()

    /** Completed hits are retained for the playing track so choosing one is instant. */
    private val lyricsProviderResults = ConcurrentHashMap<LyricsSource, LyricsRepository.Result>()

    private data class LyricsRequest(
        val videoId: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val album: String?,
    )

    private var currentLyricsRequest: LyricsRequest? = null
    private var lyricsGeneration = 0L
    private var selectedLyricsSource: LyricsSource? = null

    /**
     * What the loaded lyrics are for. Both the track *and* the settings that
     * chose them, so switching a source on or off re-runs the lookup rather
     * than leaving the last answer sitting on a player that would now find a
     * different one.
     */
    private var lyricsFor: List<Any>? = null

    /**
     * Called as the playing track changes; cheap no-op when already loaded.
     *
     * [localUri] is the file this track plays from when it is on the device,
     * and it is tried before the network: a downloaded track had its lyrics
     * fetched once already and written into its own file (see `LyricsTag`), so
     * asking the same servers again is a round trip to arrive at a string that
     * is on disk — and one that fails outright with the connection off, which
     * is what made a downloaded song show nothing offline.
     */
    fun loadLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        localUri: String? = null,
    ) {
        val sources = if (AppSettings.syncedLyrics.value) {
            AppSettings.lyricsSources.value
        } else {
            emptySet()
        }
        val key = lyricsLookupKey(
            videoId, sources, AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
        )
        if (lyricsFor == key) return
        // The duration lands a beat after the track, and a database match needs
        // it. Turned away here rather than inside the job below: claiming the
        // lookup first and giving it up asynchronously means the very re-trigger
        // that carries the duration can arrive while the claim still stands, be
        // dropped as a duplicate, and leave the track marked as being looked up
        // by nobody — which is what left a paused track loading for ever, since
        // pausing is when the duration is most likely to arrive a frame late.
        if (localUri == null && durationMs <= 0L) return
        lyricsFor = key
        lyricsGeneration += 1
        val generation = lyricsGeneration
        currentLyricsRequest = LyricsRequest(videoId, title, artist, durationMs, album)
        selectedLyricsSource = null
        manualLyricsJobs.values.forEach(Job::cancel)
        manualLyricsJobs.clear()
        lyricsProviderResults.clear()
        _lyricsProviderStates.value =
            LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED }
        _lyrics.value = null
        _lyricsSource.value = null
        lyricsJob?.cancel()
        if (sources.isEmpty()) {
            // Switched off, or every source unticked. Nothing to look up, and
            // nothing to say about it — the player drops the lyric strip
            // rather than reporting a track with no lyrics.
            _lyricsChecked.value = true
            return
        }
        _lyricsChecked.value = false
        lyricsJob = viewModelScope.launch {
            // The file first, and without the duration gate below: a length is
            // only needed to *match* a track against a stranger's database, and
            // nothing is being matched here — these lyrics were written into
            // this exact file, for this exact recording.
            // Plain words from the file: shown at once, but they only stand in
            // until a source answers with timing. Most taggers store lyrics
            // untimed (an MP3's USLT nearly always is), and ending the lookup
            // on them would cost every such file the synced lyrics it got
            // before the file's own words were read at all.
            var embeddedPlain: List<LyricLine>? = null
            if (localUri != null) {
                EmbeddedLyrics.forUri(getApplication(), localUri)?.let { embedded ->
                    _lyrics.value = embedded
                    // No source to name: what the file records is the lyrics,
                    // not which of the eight services they came from months ago.
                    _lyricsSource.value = null
                    _lyricsChecked.value = true
                    if (EmbeddedLyrics.isSynced(embedded)) return@launch
                    embeddedPlain = embedded
                }
            }
            if (durationMs <= 0L) {
                // Duration arrives a beat after the track does; wait for it.
                lyricsFor = null
                return@launch
            }
            val found = LyricsRepository.lyrics(
                videoId, title, artist, durationMs, album, sources,
                AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
                onSourceStarted = { source -> providerStarted(generation, source) },
                onSourceResult = { source, result ->
                    providerFinished(generation, source, result)
                },
                onSourceCancelled = { source -> providerCancelled(generation, source) },
            )
            val picked = selectedLyricsSource?.let(lyricsProviderResults::get)
            // The file's own words beat a stranger's untimed copy; only timing,
            // or a provider the listener picked by hand, displaces them.
            val selected = picked
                ?: found?.takeIf { embeddedPlain == null || EmbeddedLyrics.isSynced(it.lines) }
            if (selected == null && embeddedPlain != null) {
                _lyrics.value = embeddedPlain
                _lyricsSource.value = null
            } else {
                _lyrics.value = selected?.lines
                _lyricsSource.value = selected?.source
            }
            _lyricsChecked.value = true
        }
    }

    /**
     * Selects a provider from the player drawer. Completed hits are applied
     * from memory; misses are inert; only an untouched provider goes online.
     */
    fun selectLyricsProvider(source: LyricsSource) {
        val request = currentLyricsRequest ?: return
        when (_lyricsProviderStates.value[source]) {
            LyricsProviderState.FOUND -> {
                selectedLyricsSource = source
                lyricsProviderResults[source]?.let(::showLyricsResult)
            }
            LyricsProviderState.FETCHING -> {
                // Apply it as soon as the already-running automatic attempt completes.
                selectedLyricsSource = source
            }
            LyricsProviderState.NOT_FETCHED, null -> {
                selectedLyricsSource = source
                fetchLyricsProvider(request, lyricsGeneration, source)
            }
            LyricsProviderState.NOT_FOUND -> Unit
        }
    }

    private fun fetchLyricsProvider(
        request: LyricsRequest,
        generation: Long,
        source: LyricsSource,
    ) {
        if (manualLyricsJobs[source]?.isActive == true) return
        manualLyricsJobs[source] = viewModelScope.launch {
            LyricsRepository.lyrics(
                videoId = request.videoId,
                title = request.title,
                artist = request.artist,
                durationMs = request.durationMs,
                album = request.album,
                sources = setOf(source),
                order = listOf(source),
                prioritizeSyllableSync = false,
                onSourceStarted = { provider -> providerStarted(generation, provider) },
                onSourceResult = { provider, result ->
                    providerFinished(generation, provider, result)
                },
                onSourceCancelled = { provider -> providerCancelled(generation, provider) },
            )
        }
    }

    private fun providerStarted(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FETCHING) }
    }

    private fun providerFinished(
        generation: Long,
        source: LyricsSource,
        result: LyricsRepository.Result?,
    ) {
        if (generation != lyricsGeneration) return
        if (result == null) {
            _lyricsProviderStates.update { it + (source to LyricsProviderState.NOT_FOUND) }
            return
        }
        lyricsProviderResults[source] = result
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FOUND) }
        if (selectedLyricsSource == source) showLyricsResult(result)
    }

    private fun providerCancelled(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { states ->
            if (states[source] == LyricsProviderState.FETCHING) {
                states + (source to LyricsProviderState.NOT_FETCHED)
            } else {
                states
            }
        }
        // A tap may have selected a provider while the priority race was still
        // using it. If that race then cancels the loser, honour the tap with a
        // dedicated request instead of leaving the row stuck at "Fetching".
        if (selectedLyricsSource == source) {
            currentLyricsRequest?.let { fetchLyricsProvider(it, generation, source) }
        }
    }

    /** Queries every offered provider that has not been fetched yet in parallel. */
    fun checkAllLyricsProviders() {
        val request = currentLyricsRequest ?: return
        val generation = lyricsGeneration
        val currentStates = _lyricsProviderStates.value
        LyricsSource.offered.forEach { source ->
            if ((currentStates[source] ?: LyricsProviderState.NOT_FETCHED) == LyricsProviderState.NOT_FETCHED) {
                fetchLyricsProvider(request, generation, source)
            }
        }
    }

    /** Applies lyrics imported from a local `.lrc`, `.ttml`, or `.txt` file to the playing track. */
    fun applyImportedLyrics(lines: List<LyricLine>) {
        if (lines.isEmpty()) return
        selectedLyricsSource = null
        _lyrics.value = lines
        _lyricsSource.value = null
        _lyricsChecked.value = true
    }

    private fun showLyricsResult(result: LyricsRepository.Result) {
        _lyrics.value = result.lines
        _lyricsSource.value = result.source
        _lyricsChecked.value = true
    }

    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()

    /**
     * The channels this login can act as. Empty until the picker asks for
     * them — it is one more request per sign-in and nothing else on the
     * settings page needs the answer.
     */
    private val _channels = MutableStateFlow<List<AccountChannel>>(emptyList())
    val channels: StateFlow<List<AccountChannel>> = _channels.asStateFlow()

    private val _channelsLoading = MutableStateFlow(false)
    val channelsLoading: StateFlow<Boolean> = _channelsLoading.asStateFlow()

    /**
     * The chosen channel's [AccountChannel.key], or null while the app is
     * acting as whichever channel YouTube Music serves by default.
     */
    private val _selectedChannelKey = MutableStateFlow(
        authStore.activeSession?.activeProfileId ?: authStore.channelPageId ?: authStore.channelDataSyncId,
    )
    val selectedChannelKey: StateFlow<String?> = _selectedChannelKey.asStateFlow()

    private val _selectedChannelName = MutableStateFlow(
        authStore.activeSession?.profiles?.firstOrNull { it.profileId == authStore.activeProfileId }?.name
            ?: authStore.channelName,
    )
    val selectedChannelName: StateFlow<String?> = _selectedChannelName.asStateFlow()

    /** Source of truth for Google sessions and their YouTube identities. */
    private val _googleAccounts = MutableStateFlow(authStore.sessions)
    val googleAccounts: StateFlow<List<GoogleAccountSession>> = _googleAccounts.asStateFlow()
    private val _activeAccountId = MutableStateFlow(authStore.activeSession?.accountId)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()
    private val _activeProfileId = MutableStateFlow(authStore.activeProfileId)
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    private val _history = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)
    val history: StateFlow<UiState<List<Song>>> = _history.asStateFlow()

    private val _library = MutableStateFlow<UiState<LibraryPage>>(UiState.Loading)
    val library: StateFlow<UiState<LibraryPage>> = _library.asStateFlow()

    private val radioFavoritesStore = PreferencesRadioFavoritesStore(app)

    private data class AppleMusicCategoryConfig(
        val spotifyConnected: Boolean,
        val showCacheFolder: Boolean,
        val hasRadioFavorites: Boolean,
        val webdavConfigured: Boolean,
        val smbConfigured: Boolean,
        val subsonicConnected: Boolean,
        val pinnedPlaylists: List<String>,
    )

    private data class AppleMusicLocalCollections(
        val downloadedReleases: List<SavedCollection>,
        val savedReplayPlaylistItems: List<ShelfItem>,
        val deviceItems: List<ShelfItem>,
    )

    private val appleMusicVisibilityFlow = combine(
        AppSettings.spotifySpdcToken.map { it.isNotBlank() }.distinctUntilChanged(),
        AppSettings.showCacheFolder,
        radioFavoritesStore.stations
            .map { it.isNotEmpty() }
            .onStart { emit(false) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO),
        combine(
            AppSettings.webdavUrl.map { it.isNotBlank() }.distinctUntilChanged(),
            AppSettings.smbHost,
            AppSettings.smbShare,
            com.music.bitchord.data.subsonic.Subsonic.server.map { it != null }.distinctUntilChanged(),
        ) { webdavConfigured, smbHost, smbShare, subsonicConnected ->
            Triple(webdavConfigured, smbHost.isNotBlank() && smbShare.isNotBlank(), subsonicConnected)
        }.distinctUntilChanged(),
        AppSettings.pinnedPlaylists,
    ) { spotifyConnected, showCacheFolder, hasRadioFavorites, (webdavConfigured, smbConfigured, subsonicConnected), pinnedPlaylists ->
        AppleMusicCategoryConfig(
            spotifyConnected = spotifyConnected,
            showCacheFolder = showCacheFolder,
            hasRadioFavorites = hasRadioFavorites,
            webdavConfigured = webdavConfigured,
            smbConfigured = smbConfigured,
            subsonicConnected = subsonicConnected,
            pinnedPlaylists = pinnedPlaylists,
        )
    }.distinctUntilChanged()

    private val appleMusicLocalCollectionsFlow = combine(
        _signedIn,
        Downloads.collections,
        Downloads.saved,
        LocalPlaylistStore.playlists,
        DriveBackup.settings,
    ) { signedIn, _, savedOnDisk, localPlaylists, driveSettings ->
        val application = getApplication<Application>()
        val downloadedReleases = Downloads.savedReleases(savedOnDisk)
        val downloadedPlaylistLabel = application.getString(R.string.downloaded_playlist)
        val downloadedDeviceItems = downloadedReleases.map { release ->
            ShelfItem(
                title = release.title,
                subtitle = release.subtitle.ifBlank { if (release.playlist) downloadedPlaylistLabel else "" },
                thumbnailUrl = release.thumbnailUrl,
                videoId = null,
                browseId = Downloads.pageIdFor(release.id),
            )
        }
        val replayInMainPlaylists = signedIn ||
            (driveSettings.account != null && !driveSettings.needsSignIn)
        val savedReplayPlaylistItems = if (replayInMainPlaylists) {
            localPlaylists.mapNotNull { playlist ->
                if (LocalPlaylistStore.replayYearOf(playlist) == null) return@mapNotNull null
                ShelfItem(
                    title = playlist.title,
                    subtitle = application.getString(R.string.replay_playlist_card_subtitle, playlist.songs.size),
                    thumbnailUrl = playlist.customCoverUri
                        ?: playlist.coverUrl
                        ?: playlist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                    videoId = null,
                    browseId = playlist.browseId,
                )
            }
        } else {
            emptyList()
        }
        val replayBrowseIds = savedReplayPlaylistItems.mapNotNullTo(HashSet()) { it.browseId }
        val localPlaylistItems = localPlaylists.map { playlist ->
            ShelfItem(
                title = playlist.title,
                subtitle = application.getString(R.string.local_playlist_subtitle, playlist.songs.size),
                thumbnailUrl = playlist.customCoverUri
                    ?: playlist.coverUrl
                    ?: playlist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                videoId = null,
                browseId = playlist.browseId,
            )
        }
        val allDeviceItems = downloadedDeviceItems + localPlaylistItems
        val filteredDeviceItems = (if (replayBrowseIds.isNotEmpty()) {
            allDeviceItems.filterNot { it.browseId in replayBrowseIds }
        } else {
            allDeviceItems
        }).distinctBy { it.browseId ?: it.title }

        AppleMusicLocalCollections(
            downloadedReleases = downloadedReleases,
            savedReplayPlaylistItems = savedReplayPlaylistItems,
            deviceItems = filteredDeviceItems,
        )
    }.distinctUntilChanged()

    /**
     * Reactive Apple Music Library screen state assembled off the main thread
     * ([Dispatchers.Default] / [Dispatchers.IO]) so composition never runs
     * disk I/O, DataStore decoding, collection merging, or chronological sorting.
     */
    val appleMusicLibraryUiState: StateFlow<AppleMusicLibraryUiState> = combine(
        _signedIn,
        _library,
        appleMusicLocalCollectionsFlow,
        appleMusicVisibilityFlow,
        combine(LibraryRecentsStore.timestamps, PlaylistCovers.covers) { timestamps, covers ->
            timestamps to covers
        },
    ) { signedIn, libraryState, localCollections, config, (recentTimestamps, playlistCovers) ->
        buildAppleMusicLibraryUiState(
            signedIn = signedIn,
            libraryState = libraryState,
            savedPlaylistItems = localCollections.savedReplayPlaylistItems,
            deviceItems = localCollections.deviceItems,
            downloadedReleases = localCollections.downloadedReleases,
            hasRadioFavorites = config.hasRadioFavorites,
            spotifyConnected = config.spotifyConnected,
            showCacheFolder = config.showCacheFolder,
            pinnedPlaylists = config.pinnedPlaylists,
            webdavConfigured = config.webdavConfigured,
            smbConfigured = config.smbConfigured,
            subsonicConnected = config.subsonicConnected,
            recentTimestamps = recentTimestamps,
            playlistCovers = playlistCovers,
            likedMusicTitle = text(R.string.library_liked_music),
            likedMusicSubtitle = text(R.string.library_liked_music_subtitle),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppleMusicLibraryUiState.initial(
                signedIn = _signedIn.value,
                likedMusicTitle = text(R.string.library_liked_music),
                likedMusicSubtitle = text(R.string.library_liked_music_subtitle),
            ),
        )

    /** In-memory cache is partitioned by account and profile; it is never shared. */
    private data class ListenerSnapshot(
        val account: Account?, val library: UiState<LibraryPage>,
        val history: UiState<List<Song>>, val playlists: List<UserPlaylist>,
        val owned: Map<String, Boolean>,
    )
    private val listenerCache = mutableMapOf<String, ListenerSnapshot>()

    /**
     * Album / artist / playlist pages, as a stack — opening an artist from an
     * album page and pressing back returns to the album, not to search.
     */
    private val _detailStack = MutableStateFlow<List<DetailPage>>(emptyList())
    val detailStack: StateFlow<List<DetailPage>> = _detailStack.asStateFlow()
    /** Liked tracks added while their page's first browse request is in flight. */
    private val pendingLikedAdds = mutableMapOf<String, MutableMap<String, Song>>()

    /**
     * The app's back stack: the routes pushed over the tabs, interleaved with
     * [detailStack]. Held here so it survives a configuration change along
     * with the release pages it is ordered against.
     */
    val navigator = AppNavigator(
        detailDepth = { _detailStack.value.size },
        popDetail = ::closeDetail,
        clearDetails = ::clearDetail,
    )

    /** UI-side continuation fetches that can be handed to the playback service. */
    private val fillInJobs = mutableMapOf<String, Job>()

    private val _releaseLibrary = MutableStateFlow<Map<String, LibraryState>>(emptyMap())

    /**
     * Library state of releases that are only a card on some page — the artist
     * page's top release — keyed by browse id. They have no page of their own on
     * the stack to carry it, so it is read off the release and kept here.
     */
    val releaseLibrary: StateFlow<Map<String, LibraryState>> = _releaseLibrary.asStateFlow()

    /** Reads whether the release [browseId] is saved, once; a no-op if already known. */
    fun loadReleaseLibrary(browseId: String) {
        if (browseId in _releaseLibrary.value) return
        viewModelScope.launch {
            val page = _detailStack.value.firstOrNull { it.browseId == browseId }
            resolveReleaseLibraryState(browseId, page)?.let { rememberReleaseLibraryState(browseId, it, page) }
        }
    }

    private fun releaseIdentityIds(
        browseId: String,
        page: DetailPage?,
        playlistId: String? = page?.library?.playlistId,
    ): Set<String> {
        val songs = (page?.songs as? UiState.Success<List<Song>>)?.data.orEmpty()
        return buildSet {
            add(browseId)
            add(normalizedPlaylistId(browseId))
            playlistId?.takeIf(String::isNotBlank)?.let {
                add(it)
                add(normalizedPlaylistId(it))
            }
            songs.mapNotNullTo(this) { it.albumId }
            songs.mapNotNullTo(this) { it.albumId?.let(::normalizedPlaylistId) }
        }.filterTo(linkedSetOf()) { it.isNotBlank() }
    }

    private suspend fun resolveReleaseLibraryState(browseId: String, page: DetailPage?): LibraryState? {
        val known = _releaseLibrary.value[browseId]
            ?: page?.library
            ?: releaseIdentityIds(browseId, page).firstNotNullOfOrNull(_releaseLibrary.value::get)
        if (known != null) return known
        var firstResolved: LibraryState? = null
        for (candidate in releaseIdentityIds(browseId, page)) {
            val state = YtMusicRepository.releaseLibraryState(candidate).getOrNull()
            if (state?.saved == true) return state
            if (firstResolved == null) firstResolved = state
        }
        return firstResolved
    }

    private fun rememberReleaseLibraryState(
        browseId: String,
        state: LibraryState,
        page: DetailPage? = _detailStack.value.firstOrNull { it.browseId == browseId },
    ) {
        _releaseLibrary.value += releaseIdentityIds(browseId, page, state.playlistId).associateWith { state }
    }

    /** Saves the release [browseId] to the library or takes it out, as [toggleLibrary] does for a page. */
    fun toggleReleaseLibrary(browseId: String) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            val current = _releaseLibrary.value[browseId]
                ?: YtMusicRepository.releaseLibraryState(browseId).getOrNull()
                ?: return@launch
            val target = !current.saved
            _releaseLibrary.value += (browseId to current.copy(saved = target))
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                libraryStale = true
                if (target) {
                    com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                        ids = listOf(browseId, current.playlistId),
                    )
                } else {
                    com.music.bitchord.data.LibraryRecentsStore.remove(
                        ids = listOf(browseId, current.playlistId),
                    )
                }
            } else {
                _releaseLibrary.value += (browseId to current)
            }
        }
    }


    /** Set once per launch if GitHub has a release newer than this build. */
    val updateAvailable: StateFlow<AppUpdateChecker.UpdateInfo?> = AppUpdateChecker.available

    // ---- Ratings, library and playlists -------------------------------------

    /**
     * Ratings this session has set, which win over whatever the library feed
     * last said.
     *
     * Kept apart from the library rather than folded into it because the two
     * answer different questions: Liked Music is what YouTube knew when the
     * page was fetched, and this is what the user has done since. Layering
     * them ([likeStatuses]) means a tap shows immediately without the library
     * having to be re-fetched, and a later refresh can't undo it.
     */
    /** Every rating known for this account: the library's, then this session's. */
    val likeStatuses: StateFlow<Map<String, LikeStatus>> =
        combine(_library, LikeState.overrides) { library, overrides ->
            val liked = (library as? UiState.Success)?.data?.likedSongs
                ?.associate { it.videoId to LikeStatus.LIKE }
                .orEmpty()
            liked + overrides
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun likeStatusOf(videoId: String): LikeStatus =
        likeStatuses.value[videoId] ?: LikeStatus.INDIFFERENT

    /**
     * Sets (or clears) the thumbs rating on [videoId].
     *
     * Written to the screen first and rolled back if YouTube refuses. A rating
     * is a one-tap, low-stakes action taken while a song is playing; waiting
     * on a round trip before the heart fills reads as the tap not having
     * registered, and people tap again.
     */
    fun setLike(videoId: String, status: LikeStatus) {
        if (!requireSignIn()) return
        val previous = likeStatusOf(videoId)
        if (previous == status) return
        LikeState.set(videoId, status)
        viewModelScope.launch {
            YtMusicRepository.rate(videoId, status).fold(
                onSuccess = {
                    // Liked Music is now out of date either way.
                    libraryStale = true
                    if (status != LikeStatus.LIKE) dropFromLikedLists(videoId)
                    // Clearing the heart means forgetting the song, not
                    // demoting it — see [forgetFromLibrary].
                    val unliked = previous == LikeStatus.LIKE &&
                        status == LikeStatus.INDIFFERENT
                    if (unliked) forgetFromLibrary(videoId)
                    if (status == LikeStatus.LIKE || unliked) {
                        syncListenBrainzFeedback(videoId, love = status == LikeStatus.LIKE)
                    }
                },
                onFailure = {
                    LikeState.set(videoId, previous)
                },
            )
        }
    }

    /**
     * Takes an un-liked track out of the library as well, and reports whether
     * it did.
     *
     * Liking and saving are two independent flags on YouTube's side, and
     * clearing only the first leaves the song saved — still feeding the
     * Library tab's Artists shelf, still in the library feeds, with nowhere
     * left in this app to reach it and finish the job. Clearing the heart
     * reads as "forget this song", so it clears both.
     *
     * The token is fetched here rather than taken from [songMenu] because the
     * heart in the player never opens a menu, so there is often nothing
     * cached to take. One extra request, on an action nobody performs in bulk.
     * A song that was never saved has no removal token and this is a no-op.
     */
    private fun syncListenBrainzFeedback(
        videoId: String,
        love: Boolean,
        fallbackSong: Song? = null,
    ) {
        if (!AppSettings.scrobblingAvailable ||
            !AppSettings.listenBrainzEnabled.value ||
            !AppSettings.listenBrainzSendLikes.value
        ) return
        val token = AppSettings.listenBrainzToken.value
        if (token.isBlank()) return
        val song = fallbackSong ?: findKnownSong(videoId) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            com.music.bitchord.data.scrobbling.ListenBrainzManager.submitFeedback(
                token = token,
                artist = song.artist,
                track = song.title,
                love = love,
                primaryArtistOnly = AppSettings.listenBrainzPrimaryArtistOnly.value,
            )
        }
    }

    private fun findKnownSong(videoId: String): Song? {
        _detailStack.value.asReversed().forEach { page ->
            val songs = (page.songs as? UiState.Success)?.data
            songs?.firstOrNull { it.videoId == videoId }?.let { return it }
        }
        (_library.value as? UiState.Success)?.data?.likedSongs?.firstOrNull { it.videoId == videoId }?.let { return it }
        return null
    }

    private suspend fun forgetFromLibrary(videoId: String): Boolean {
        val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return false
        val token = menu.removeFromLibraryToken?.takeIf { menu.inLibrary } ?: return false
        if (YtMusicRepository.setLibraryStatus(token).isFailure) return false
        // The menu may be the one on screen; don't leave it offering a
        // removal that has already happened.
        _songMenu.value = _songMenu.value?.copy(inLibrary = false)
        return true
    }

    /**
     * Takes an un-liked track out of the lists that exist *because* it was
     * liked — the Library tab's Liked Music section, and the Liked Music page
     * itself if it happens to be open.
     *
     * Marking the library stale isn't enough on its own: that only acts when
     * the tab is next opened, and un-liking is nearly always done from inside
     * one of these two lists, looking straight at the row. Leaving it there
     * reads as the tap not having worked — the menu says "Like" again while
     * the song sits in Liked Music.
     *
     * Only ever removes. A track liked from somewhere else doesn't get spliced
     * into a list that YouTube orders for itself; the next fetch places it.
     */
    private fun dropFromLikedLists(videoId: String) {
        pendingLikedAdds[YtMusicRepository.LIKED_MUSIC]?.remove(videoId)
        val library = (_library.value as? UiState.Success)?.data
        if (library != null && library.likedSongs.any { it.videoId == videoId }) {
            _library.value = UiState.Success(
                library.copy(likedSongs = library.likedSongs.filterNot { it.videoId == videoId }),
            )
        }
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            if (page.browseId != YtMusicRepository.LIKED_MUSIC || songs == null) {
                page
            } else {
                page.copy(songs = UiState.Success(songs.filterNot { it.videoId == videoId }))
            }
        }
    }

    /** The heart: liked becomes neutral, anything else becomes liked. */
    fun toggleLike(videoId: String) = setLike(
        videoId,
        if (likeStatusOf(videoId) == LikeStatus.LIKE) LikeStatus.INDIFFERENT else LikeStatus.LIKE,
    )

    /** Likes a song from the Liked Music add dialog and updates its open page immediately. */
    fun addSongToLikedMusic(song: Song, onResult: (Boolean) -> Unit = {}) {
        if (!requireSignIn()) return onResult(false)
        if (likeStatusOf(song.videoId) == LikeStatus.LIKE) return onResult(false)
        val previous = likeStatusOf(song.videoId)
        LikeState.set(song.videoId, LikeStatus.LIKE)
        appendToOpenPlaylist(YtMusicRepository.LIKED_MUSIC, song, null)
        _library.value = (_library.value as? UiState.Success)?.let { state ->
            UiState.Success(
                state.data.copy(
                    likedSongs = if (state.data.likedSongs.any { it.videoId == song.videoId }) {
                        state.data.likedSongs
                    } else {
                        listOf(song) + state.data.likedSongs
                    },
                ),
            )
        } ?: _library.value
        viewModelScope.launch {
            YtMusicRepository.rate(song.videoId, LikeStatus.LIKE).fold(
                onSuccess = {
                    libraryStale = true
                    syncListenBrainzFeedback(song.videoId, love = true, fallbackSong = song)
                    onResult(true)
                },
                onFailure = {
                    LikeState.set(song.videoId, previous)
                    dropFromLikedLists(song.videoId)
                    onResult(false)
                },
            )
        }
    }

    /** As [toggleLike], for the thumb-down. */
    fun toggleDislike(videoId: String): LikeStatus? {
        if (!requireSignIn()) return null
        val previous = likeStatusOf(videoId)
        setLike(
            videoId,
            if (previous == LikeStatus.DISLIKE) {
                LikeStatus.INDIFFERENT
            } else {
                LikeStatus.DISLIKE
            },
        )
        return previous
    }

    /**
     * Saves the album or playlist [browseId] to the library, or takes it out.
     *
     * Written to the screen first and rolled back if YouTube refuses, for the
     * same reason [setLike] is: it is one tap on a page the user is looking at,
     * and a control that waits on a round trip before it changes reads as a tap
     * that missed.
     *
     * A page with no [DetailPage.library] is one YouTube never offered to save
     * — a local page, an auto-playlist, a generated mix — and the UI has no
     * control on it to have been tapped, so this is a no-op rather than a guess.
     */
    private val _showAppleMusicDriveNotice = MutableStateFlow(false)
    val showAppleMusicDriveNotice: StateFlow<Boolean> = _showAppleMusicDriveNotice.asStateFlow()

    fun triggerAppleMusicDriveNotice() {
        _showAppleMusicDriveNotice.value = true
    }

    fun dismissAppleMusicDriveNotice() {
        _showAppleMusicDriveNotice.value = false
    }

    fun toggleAppleMusicLibrary(browseId: String, forceRemove: Boolean = false) {
        val page = _detailStack.value.firstOrNull { it.browseId == browseId } ?: return
        val currentSaved = page.library?.saved == true
        val target = if (forceRemove) false else !currentSaved
        val raw = browseId.removePrefix(APPLE_MUSIC_PAGE_PREFIX)
        val appleId = PlaylistMotionStore.getApplePlaylistId(browseId)
            ?: if (raw.contains(":")) raw.substringAfter(":") else raw
        val storefront = PlaylistMotionStore.getStorefront(browseId)
            ?: if (raw.contains(":")) raw.substringBefore(":") else "us"
        val motionUrl = PlaylistMotionStore.getMotionVideoUrl(browseId)
        val coverUrl = PlaylistMotionStore.getCoverUrl(browseId) ?: page.thumbnailUrl
        val description = PlaylistMotionStore.getDescription(browseId) ?: page.description

        if (target) {
            val cachedSongs = applePlaylistCache[browseId]?.songs.orEmpty()
            val currentSongs = (page.songs as? UiState.Success)?.data.orEmpty()
            val songs = if (cachedSongs.size > currentSongs.size) cachedSongs else currentSongs
            applePlaylistLatestSongs[appleId] = songs
            val videoIds = songs.map { it.videoId }

            val curator = PlaylistMotionStore.getAuthor(browseId)
                ?: PlaylistMotionStore.getAuthor(appleId)
                ?: applePlaylistCache[browseId]?.curator?.takeIf(String::isNotBlank)
                ?: page.subtitle.substringBeforeLast(" • ").takeIf(String::isNotBlank)
                ?: page.subtitle.takeIf { !it.contains("song", ignoreCase = true) && !it.contains("cancion", ignoreCase = true) && !it.contains("pista", ignoreCase = true) }
                ?: "Apple Music"

            PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = browseId,
                motionVideoUrl = motionUrl,
                coverUrl = coverUrl,
                applePlaylistId = appleId,
                storefront = storefront,
                description = description,
                author = curator,
            )
            PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = appleId,
                motionVideoUrl = motionUrl,
                coverUrl = coverUrl,
                applePlaylistId = appleId,
                storefront = storefront,
                description = description,
                author = curator,
            )

            setSavedOnPage(browseId, true)

            createPlaylistWithVideoIds(
                title = page.title,
                privacy = PlaylistPrivacy.PRIVATE,
                videoIds = videoIds,
                songs = songs,
                motionVideoUrl = motionUrl,
                coverUrl = coverUrl,
                applePlaylistId = appleId,
                storefront = storefront,
                description = description,
                author = curator,
            ) { createdBrowseId, _, _ ->
                // Paged Apple Music resolution can finish while createPlaylistWithVideoIds
                // is still creating the one library entity. Flush its newest full snapshot
                // into that same entity instead of leaving it at the first page.
                applePlaylistLatestSongs[appleId]?.let { latestSongs ->
                    syncSavedApplePlaylistTracks(appleId, latestSongs)
                }
                createdBrowseId?.let { cId ->
                    com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                        ids = listOf(browseId, appleId, cId),
                        title = page.title,
                    )
                    PlaylistMotionStore.setEntry(
                        playlistIdOrBrowseId = cId,
                        motionVideoUrl = motionUrl,
                        coverUrl = coverUrl,
                        applePlaylistId = appleId,
                        storefront = storefront,
                        description = description,
                        author = curator,
                    )
                }
                viewModelScope.launch(Dispatchers.Main) {
                    android.widget.Toast.makeText(getApplication(), R.string.playlist_added_to_library, android.widget.Toast.LENGTH_SHORT).show()
                }
                val driveSettings = DriveBackup.settings.value
                val isDriveActive = driveSettings.account != null &&
                    !driveSettings.needsSignIn &&
                    !driveSettings.needsDevice &&
                    driveSettings.frequency != BackupFrequency.OFF
                if (isDriveActive) {
                    DriveBackup.syncSilently(getApplication())
                } else {
                    _showAppleMusicDriveNotice.value = true
                }
            }
        } else {
            setSavedOnPage(browseId, false)
            val local = LocalPlaylistStore.playlists.value.firstOrNull { it.applePlaylistId == appleId }
            if (local != null) {
                LocalPlaylistStore.deletePlaylist(local.id)
            }
            val remote = _playlists.value.firstOrNull {
                PlaylistMotionStore.getApplePlaylistId(it.browseId) == appleId ||
                PlaylistMotionStore.getApplePlaylistId(it.playlistId) == appleId
            }
            com.music.bitchord.data.LibraryRecentsStore.remove(
                ids = listOfNotNull(browseId, appleId, local?.browseId, local?.id, remote?.browseId, remote?.playlistId),
                title = page.title,
            )
            if (remote != null) {
                deletePlaylist(remote)
            }
            val driveSettings = DriveBackup.settings.value
            val isDriveActive = driveSettings.account != null &&
                !driveSettings.needsSignIn &&
                !driveSettings.needsDevice &&
                driveSettings.frequency != BackupFrequency.OFF
            if (isDriveActive) {
                DriveBackup.syncSilently(getApplication())
            }
            viewModelScope.launch(Dispatchers.Main) {
                android.widget.Toast.makeText(getApplication(), R.string.playlist_removed_from_library, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Saves or removes a release / playlist from the user's library.
     */
    fun toggleLibrary(browseId: String) {
        if (LocalPlaylistStore.replayYearOfId(browseId) != null) {
            toggleReplayAnnualLibrary(browseId)
            return
        }
        if (browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX) ||
            PlaylistMotionStore.getApplePlaylistId(browseId) != null ||
            LocalPlaylistStore.getPlaylist(browseId)?.applePlaylistId != null
        ) {
            toggleAppleMusicLibrary(browseId)
            return
        }
        if (!requireSignIn()) return
        val page = _detailStack.value.firstOrNull { it.browseId == browseId }
        val current = page?.library ?: _releaseLibrary.value[browseId] ?: if (browseId.startsWith("VL") || browseId.startsWith("PL") || browseId.startsWith("RDAMPL")) {
            val norm = normalizedPlaylistId(browseId)
            val saved = _playlists.value.any { normalizedPlaylistId(it.playlistId) == norm }
            LibraryState(playlistId = norm, saved = saved)
        } else null
        if (current == null) {
            viewModelScope.launch {
                resolveReleaseLibraryState(browseId, page)?.let { state ->
                    rememberReleaseLibraryState(browseId, state, page)
                    toggleLibrary(browseId)
                }
            }
            return
        }

        val target = !current.saved
        val identityIds = releaseIdentityIds(browseId, page, current.playlistId)
        val previousLibrary = _library.value
        val previousTimestamp = com.music.bitchord.data.LibraryRecentsStore.timestampFor(
            com.music.bitchord.data.LibraryRecentsStore.timestamps.value,
            browseId,
            page?.title,
        )
        setSavedOnPage(browseId, target, current.playlistId)
        rememberReleaseLibraryState(browseId, current.copy(saved = target), page)
        if (target) {
            val nowMs = System.currentTimeMillis()
            com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                ids = identityIds.toList(),
                title = page?.title,
                atMs = nowMs,
            )
            val originalAuthor = page?.subtitle?.substringBeforeLast(" • ")?.takeIf(String::isNotBlank)
                ?: page?.subtitle?.takeIf { !it.contains("song", ignoreCase = true) && !it.contains("cancion", ignoreCase = true) && !it.contains("pista", ignoreCase = true) }
            if (!originalAuthor.isNullOrBlank()) {
                PlaylistMotionStore.setAuthor(browseId, originalAuthor)
                PlaylistMotionStore.setAuthor(normalizedPlaylistId(browseId), originalAuthor)
            }
            if (page != null) {
                val shelfItem = ShelfItem(
                    title = page.title,
                    subtitle = page.subtitle,
                    thumbnailUrl = page.thumbnailUrl,
                    videoId = null,
                    browseId = browseId,
                )
                val targetIds = identityIds.mapTo(HashSet(), ::normalizedPlaylistId)
                when (page.type) {
                    BrowseType.ALBUM -> editAlbumsShelf { items ->
                        listOf(shelfItem) + items.filterNot {
                            it.browseId?.let(::normalizedPlaylistId) in targetIds
                        }
                    }
                    BrowseType.PLAYLIST -> editPlaylistShelf { items ->
                        listOf(shelfItem) + items.filterNot {
                            it.browseId?.let(::normalizedPlaylistId) in targetIds
                        }
                    }
                    else -> Unit
                }
            }
        } else {
            com.music.bitchord.data.LibraryRecentsStore.remove(
                ids = identityIds.toList(),
                title = page?.title,
            )
            val targetIds = identityIds.mapTo(HashSet(), ::normalizedPlaylistId)
            when (page?.type) {
                BrowseType.ALBUM -> editAlbumsShelf { items ->
                    items.filterNot { it.browseId?.let(::normalizedPlaylistId) in targetIds }
                }
                BrowseType.PLAYLIST -> editPlaylistShelf { items ->
                    items.filterNot { it.browseId?.let(::normalizedPlaylistId) in targetIds }
                }
                else -> Unit
            }
        }
        viewModelScope.launch {
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                // The Library tab's Albums/Playlists shelf is now out of date.
                libraryStale = true
                if (target) {
                    loadPlaylists()
                } else {
                    val normId = normalizedPlaylistId(current.playlistId)
                    remotePlaylistsLoaded = true
                    _playlists.value = _playlists.value.filterNot {
                        normalizedPlaylistId(it.playlistId) == normId
                    }
                    purgeDeletedPlaylistsFromHomeCache(identityIds.toList())
                    reconcileCurrentTopPicksWithLibrary()
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        getApplication(),
                        if (target) R.string.playlist_added_to_library else R.string.playlist_removed_from_library,
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            } else {
                setSavedOnPage(browseId, current.saved, current.playlistId)
                rememberReleaseLibraryState(browseId, current, page)
                _library.value = previousLibrary
                if (previousTimestamp > 0L) {
                    com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                        ids = identityIds.toList(),
                        title = page?.title,
                        atMs = previousTimestamp,
                    )
                } else {
                    com.music.bitchord.data.LibraryRecentsStore.remove(
                        ids = identityIds.toList(),
                        title = page?.title,
                    )
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(getApplication(), R.string.failed, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /**
     * Removes a saved album (online or via its downloaded copy) from the user's library.
     *
     * Optimistically clears the saved flag on both [_detailStack] and [_releaseLibrary] across
     * every known alias so the header's right circular button flips immediately to `+`, removes
     * the entry from [LibraryRecentsStore] and the in-memory Albums shelf, and then persists
     * the removal on YouTube Music when signed in. Never accidentally re-adds an album that is
     * already unsaved remotely.
     */
    fun removeAlbumFromLibrary(
        browseId: String,
        remoteBrowseId: String? = null,
        title: String? = null,
        songs: List<Song> = emptyList(),
    ) {
        val effectiveRemoteId = remoteBrowseId
            ?.takeIf { it.isNotBlank() && !it.startsWith("local:") }
            ?: Downloads.recordIdOf(browseId)?.takeIf { it.isNotBlank() && !it.startsWith("local:") }
            ?: browseId.takeIf { it.isNotBlank() && !it.startsWith("local:") }
            ?: songs.firstNotNullOfOrNull { it.albumId?.takeIf { id -> id.isNotBlank() && !id.startsWith("local:") } }

        val page = _detailStack.value.firstOrNull { it.browseId == browseId }
            ?: effectiveRemoteId?.let { id -> _detailStack.value.firstOrNull { it.browseId == id } }
        // Capture pre-mutation known state BEFORE writing optimistic saved = false.
        val preKnownState = page?.library
            ?: _releaseLibrary.value[browseId]
            ?: effectiveRemoteId?.let(_releaseLibrary.value::get)
            ?: releaseIdentityIds(browseId, page).firstNotNullOfOrNull(_releaseLibrary.value::get)

        val identityIds = buildSet {
            addAll(releaseIdentityIds(browseId, page, preKnownState?.playlistId))
            effectiveRemoteId?.let { id ->
                add(id)
                add(normalizedPlaylistId(id))
                add(Downloads.pageIdFor(id))
            }
            songs.mapNotNullTo(this) { it.albumId }
            songs.mapNotNullTo(this) { song -> song.albumId?.let(::normalizedPlaylistId) }
        }.filterTo(linkedSetOf()) { it.isNotBlank() }

        val effectiveTitle = title?.takeIf(String::isNotBlank) ?: page?.title
        val previousLibrary = _library.value
        val previousTimestamp = com.music.bitchord.data.LibraryRecentsStore.timestampFor(
            com.music.bitchord.data.LibraryRecentsStore.timestamps.value,
            effectiveRemoteId ?: browseId,
            effectiveTitle,
        )

        // 1. Immediate synchronous optimistic update so DetailScreen's circular button flips to `+`
        //    on the same frame and the Library's Albums shelf drops the entry immediately.
        val optimisticPlaylistId = preKnownState?.playlistId ?: effectiveRemoteId ?: normalizedPlaylistId(browseId)
        setSavedOnPage(browseId, saved = false, playlistId = optimisticPlaylistId)
        if (effectiveRemoteId != null && effectiveRemoteId != browseId) {
            setSavedOnPage(effectiveRemoteId, saved = false, playlistId = optimisticPlaylistId)
        }
        _releaseLibrary.update { current ->
            current + identityIds.associateWith { id ->
                (current[id] ?: LibraryState(optimisticPlaylistId, saved = false)).copy(saved = false)
            }
        }
        com.music.bitchord.data.LibraryRecentsStore.remove(
            ids = identityIds.toList(),
            title = effectiveTitle,
        )
        val targetNormIds = identityIds.mapTo(HashSet(), ::normalizedPlaylistId)
        editAlbumsShelf { items ->
            items.filterNot { item ->
                val id = item.browseId ?: return@filterNot false
                id in identityIds ||
                    normalizedPlaylistId(id) in targetNormIds ||
                    Downloads.recordIdOf(id)?.let(::normalizedPlaylistId) in targetNormIds
            }
        }

        // 2. Persist removal on YouTube Music when signed in and a remote album identity exists.
        val remoteId = effectiveRemoteId ?: return
        if (!_signedIn.value) return
        viewModelScope.launch {
            val resolvedState = preKnownState ?: buildList {
                add(remoteId)
                addAll(identityIds.filterNot { it.startsWith("local:") })
            }.distinct().firstNotNullOfOrNull { candidate ->
                YtMusicRepository.releaseLibraryState(candidate).getOrNull()
            }
            if (resolvedState == null || !resolvedState.saved || resolvedState.playlistId.isBlank()) {
                libraryStale = true
                purgeDeletedPlaylistsFromHomeCache(identityIds.toList())
                reconcileCurrentTopPicksWithLibrary()
                return@launch
            }
            if (YtMusicRepository.setSaved(resolvedState.playlistId, false).isSuccess) {
                libraryStale = true
                purgeDeletedPlaylistsFromHomeCache(identityIds.toList())
                reconcileCurrentTopPicksWithLibrary()
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        getApplication(),
                        R.string.album_removed_from_library,
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            } else {
                setSavedOnPage(browseId, saved = true, playlistId = resolvedState.playlistId)
                if (effectiveRemoteId != browseId) {
                    setSavedOnPage(effectiveRemoteId, saved = true, playlistId = resolvedState.playlistId)
                }
                _releaseLibrary.update { current ->
                    current + identityIds.associateWith { id ->
                        (current[id] ?: resolvedState).copy(saved = true)
                    }
                }
                _library.value = previousLibrary
                if (previousTimestamp > 0L) {
                    com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                        ids = identityIds.toList(),
                        title = effectiveTitle,
                        atMs = previousTimestamp,
                    )
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(getApplication(), R.string.failed, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /**
     * Toggles saving/removing SoundChord's annual Replay playlist (e.g. `local:playlist:replay_year_2026`)
     * directly in [LocalPlaylistStore] (and syncs silently to Google Drive when connected) instead of
     * calling YouTube Music's remote `setSaved` endpoint.
     */
    private fun toggleReplayAnnualLibrary(browseId: String) {
        val replayYear = LocalPlaylistStore.replayYearOfId(browseId) ?: return
        val canonicalId = LocalPlaylistStore.replayYearId(replayYear)
        val page = _detailStack.value.firstOrNull { it.browseId == browseId }
        val currentlySaved = page?.library?.saved ?: (LocalPlaylistStore.getPlaylist(canonicalId) != null)
        val target = !currentlySaved
        setSavedOnPage(browseId, target)

        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val result = runCatching {
                if (target) {
                    val pageSongs = (page?.songs as? UiState.Success)?.data.orEmpty()
                    val songs = pageSongs.ifEmpty {
                        ListeningStats.year(replayYear).summary.songs
                            .take(50)
                            .map { it.song }
                    }
                    val coverUri = com.music.bitchord.data.PlaylistCovers
                        .saveDrawable(app, canonicalId, R.drawable.cover_replay_26)?.toString()
                        ?: com.music.bitchord.data.PlaylistCovers.getCoverUri(app, canonicalId)?.toString()
                    val title = page?.title?.takeIf { it.isNotBlank() }
                        ?: com.music.bitchord.ui.replay.year.ReplayYearPlaylistSaver.playlistTitle(replayYear)
                    val description = page?.description?.takeIf { it.isNotBlank() }
                        ?: app.getString(R.string.replay_year_playlist_description, replayYear.toString())
                    LocalPlaylistStore.savePlaylist(
                        title = title,
                        songs = songs,
                        coverUrl = coverUri,
                        staticCoverUri = coverUri,
                        author = "SoundChord",
                        description = description,
                        fixedId = canonicalId,
                    )
                } else {
                    LocalPlaylistStore.deletePlaylist(canonicalId)
                    LocalPlaylistStore.deletePlaylist("replay_$replayYear")
                }

                val isDriveActive = com.music.bitchord.ui.replay.year.ReplayYearPlaylistSaver.isDriveBackupActive()
                if (isDriveActive) {
                    DriveBackup.syncSilently(app)
                } else if (target) {
                    _showAppleMusicDriveNotice.value = true
                }
            }

            withContext(Dispatchers.Main) {
                if (result.isSuccess) {
                    android.widget.Toast.makeText(
                        app,
                        if (target) R.string.playlist_added_to_library else R.string.playlist_removed_from_library,
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    setSavedOnPage(browseId, currentlySaved)
                    android.widget.Toast.makeText(app, R.string.failed, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /**
     * Subscribes to the artist page [browseId]'s channel, or unsubscribes.
     *
     * The release equivalent is [toggleLibrary], and this behaves the same way:
     * optimistic, rolled back on refusal, and a no-op on a page whose header
     * never offered a subscribe button — a signed-out response among them.
     */
    fun toggleSubscription(browseId: String) {
        if (!requireSignIn()) return
        val current = _detailStack.value
            .firstOrNull { it.browseId == browseId }?.subscription ?: return
        val target = !current.subscribed
        setSubscribedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSubscribed(current.channelId, target).isSuccess) {
                // The Library tab's Subscriptions shelf is now out of date.
                libraryStale = true
            } else {
                setSubscribedOnPage(browseId, current.subscribed)
            }
        }
    }

    /** As [setSavedOnPage], for the artist header's subscribe button. */
    private fun setSubscribedOnPage(browseId: String, subscribed: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val subscription = page.subscription
            if (page.browseId != browseId || subscription == null) {
                page
            } else {
                page.copy(subscription = subscription.copy(subscribed = subscribed))
            }
        }
    }

    /**
     * Restates whether a page is saved. By id rather than by index: the user may
     * have pushed or popped pages while the write was in flight.
     */
    private fun setSavedOnPage(browseId: String, saved: Boolean, playlistId: String? = null) {
        val targetAppleId = PlaylistMotionStore.getApplePlaylistId(browseId)
            ?: LocalPlaylistStore.getPlaylist(browseId)?.applePlaylistId
            ?: browseId.takeIf { it.startsWith(APPLE_MUSIC_PAGE_PREFIX) }?.removePrefix(APPLE_MUSIC_PAGE_PREFIX)?.let {
                if (it.contains(":")) it.substringAfter(":") else it
            }
        val targetNorm = normalizedPlaylistId(browseId)
        val targetPlaylistNorm = playlistId?.let(::normalizedPlaylistId)
        val optimisticAliases = buildSet {
            add(browseId)
            add(targetNorm)
            targetAppleId?.let(::add)
            playlistId?.let(::add)
            targetPlaylistNorm?.let(::add)
        }
        _releaseLibrary.update { current ->
            current + optimisticAliases.associateWith { id ->
                (current[id] ?: LibraryState(playlistId ?: targetAppleId ?: targetNorm, saved)).copy(saved = saved)
            }
        }
        _detailStack.value = _detailStack.value.map { page ->
            val pageAppleId = PlaylistMotionStore.getApplePlaylistId(page.browseId)
                ?: LocalPlaylistStore.getPlaylist(page.browseId)?.applePlaylistId
                ?: page.browseId.takeIf { it.startsWith(APPLE_MUSIC_PAGE_PREFIX) }?.removePrefix(APPLE_MUSIC_PAGE_PREFIX)?.let {
                    if (it.contains(":")) it.substringAfter(":") else it
                }
            val matches = page.browseId == browseId ||
                (targetAppleId != null && pageAppleId == targetAppleId) ||
                (targetNorm.isNotBlank() && normalizedPlaylistId(page.browseId) == targetNorm) ||
                (targetPlaylistNorm != null && (
                    normalizedPlaylistId(page.browseId) == targetPlaylistNorm ||
                        page.library?.playlistId?.let(::normalizedPlaylistId) == targetPlaylistNorm ||
                        (page.songs as? UiState.Success<List<Song>>)?.data.orEmpty().any {
                            it.albumId?.let(::normalizedPlaylistId) == targetPlaylistNorm
                        }
                    ))
            if (!matches) {
                page
            } else {
                val pId = page.library?.playlistId ?: playlistId ?: targetAppleId ?: targetNorm
                page.copy(library = LibraryState(playlistId = pId, saved = saved))
            }
        }
    }

    /**
     * The open track menu's account state, or null while it is still being
     * fetched. Only one menu can be open at a time, so one slot is enough.
     */
    private val _songMenu = MutableStateFlow<SongMenu?>(null)
    val songMenu: StateFlow<SongMenu?> = _songMenu.asStateFlow()

    private var songMenuJob: Job? = null

    /** In-flight liked-library continuation sync — see [syncLikedMusic]. */
    private var likedSyncJob: Job? = null

    /**
     * Loads the account state behind an opening track menu — the library
     * tokens, and any rating the response happens to state.
     *
     * The rating is only ever taken when it *adds* something: a LIKE or a
     * DISLIKE the library couldn't have told us, such as a disliked track or
     * one liked past the tenth page of Liked Music. An INDIFFERENT is
     * discarded.
     *
     * That asymmetry is not fussiness. This lookup reads a watch queue, and a
     * watch queue routinely renders a liked track with no rating on it at all;
     * believing that silence downgraded songs sitting in Liked Music to
     * "not liked" a beat after their menu opened — the label changing under
     * the user, with no request sent and nothing removed.
     */
    fun loadSongMenu(videoId: String?) {
        songMenuJob?.cancel()
        _songMenu.value = null
        if (videoId == null || !_signedIn.value) return
        songMenuJob = viewModelScope.launch {
            val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return@launch
            _songMenu.value = menu
            LikeState.rememberStated(videoId, menu.likeStatus)
        }
    }

    /** The account's own playlists, for the picker and the library tab. */
    private val _playlists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()
    val melodicSavedPlaylistKeys: StateFlow<Set<String>> = combine(
        _playlists,
        _library,
        LocalPlaylistStore.playlists,
        _releaseLibrary,
        _melodicSavedOverrides,
    ) { remotePlaylists, libraryState, localPlaylists, releaseLib, overrides ->
        buildSet {
            remotePlaylists.forEach { p ->
                add(p.browseId)
                add(normalizedPlaylistId(p.playlistId))
                PlaylistMotionStore.getApplePlaylistId(p.browseId)?.let(::add)
                PlaylistMotionStore.getApplePlaylistId(p.playlistId)?.let(::add)
            }
            (libraryState as? UiState.Success)?.data?.shelves.orEmpty()
                .flatMap { it.items }
                .forEach { item ->
                    item.browseId?.let { bId ->
                        add(bId)
                        add(normalizedPlaylistId(bId))
                        PlaylistMotionStore.getApplePlaylistId(bId)?.let(::add)
                    }
                }
            localPlaylists.forEach { local ->
                add(local.id)
                add(local.browseId)
                local.applePlaylistId?.let(::add)
            }
            releaseLib.forEach { (bId, state) ->
                if (state.saved) {
                    add(bId)
                    add(normalizedPlaylistId(bId))
                    add(normalizedPlaylistId(state.playlistId))
                }
            }
            overrides.forEach { (key, saved) ->
                if (saved) add(key) else remove(key)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    /** Newly created playlists stay visible while YouTube's library feed catches up. */
    private val pendingCreatedPlaylists = linkedMapOf<String, UserPlaylist>()
    /** Suppresses stale feed rows until a later remote read confirms deletion. */
    private val pendingDeletedPlaylistIds = mutableSetOf<String>()
    /** Newest first; keeps the active session's newest playlist at the top during stale feed reads. */
    private val recentlyCreatedPlaylistIds = mutableListOf<String>()
    /** Keeps a successful add visible while YouTube's playlist count catches up. */
    private val optimisticPlaylistCounts = mutableMapOf<String, Int>()
    /** Keeps newly imported/created playlist songs available immediately while YouTube's backend replica indexes them. */
    private val pendingPlaylistSongs = mutableMapOf<String, List<Song>>()

    private fun normalizedPlaylistId(id: String): String =
        com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(id)

    /** Custom artwork is local-only and restored by playlist id after every API refresh. */
    private fun withPlaylistCoverModels(playlists: List<UserPlaylist>): List<UserPlaylist> {
        return playlists.map { playlist ->
            val normalizedId = normalizedPlaylistId(playlist.playlistId)
            val cover = PlaylistCovers.cachedCoverUri(normalizedId)?.toString()
                ?: PlaylistCovers.cachedCoverUri(playlist.browseId)?.toString()
                ?: com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(normalizedId)
                ?: com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(playlist.browseId)
            val normalized = if (playlist.playlistId == normalizedId) playlist
                else playlist.copy(playlistId = normalizedId)
            val count = optimisticPlaylistCounts[normalizedId]
            val withCount = if (count == null) normalized else normalized.copy(subtitle = playlistSubtitle(normalized, count))
            if (cover == null) withCount else withCount.copy(thumbnailUrl = cover)
        }
    }

    private fun withPlaylistCovers(page: LibraryPage): LibraryPage {
        val existingShelf = page.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
        val existingItems = existingShelf?.items.orEmpty().filterNot { item ->
            item.browseId?.let(::normalizedPlaylistId) in pendingDeletedPlaylistIds ||
                Downloads.isSyntheticSystemPlaylist(item.browseId.orEmpty(), item.title, item.subtitle)
        }
        val existingIds = existingItems.mapNotNull { it.browseId?.let(::normalizedPlaylistId) }.toSet()
        val knownPlaylists = (_playlists.value + pendingCreatedPlaylists.values)
            .filterNot { Downloads.isSyntheticSystemPlaylist(it.playlistId, it.title, it.subtitle) }
            .distinctBy { normalizedPlaylistId(it.playlistId) }
        val knownById = knownPlaylists.associateBy { normalizedPlaylistId(it.playlistId) }
        val missingItems = knownPlaylists
            .filterNot { normalizedPlaylistId(it.playlistId) in existingIds }
            .map { playlist -> ShelfItem(playlist.title, playlist.subtitle, playlist.thumbnailUrl, null, playlist.browseId) }
        val allItems = (existingItems + missingItems).map { item ->
            val id = item.browseId
            val current = id?.let { knownById[normalizedPlaylistId(it)] }
            val motionCover = id?.let { com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(it) }
            val updated = if (current == null) {
                if (motionCover != null && item.thumbnailUrl == null) item.copy(thumbnailUrl = motionCover)
                else item
            } else item.copy(
                title = current.title,
                subtitle = current.subtitle,
                thumbnailUrl = current.thumbnailUrl ?: motionCover ?: item.thumbnailUrl?.takeUnless { it.startsWith("file:") },
            )
            val count = id?.let { optimisticPlaylistCounts[normalizedPlaylistId(it)] }
            val norm = id?.let(::normalizedPlaylistId)
            val explicitAuthor = norm?.let { PlaylistMotionStore.getAuthor(it) }
                ?: id?.let { PlaylistMotionStore.getAuthor(it) }
                ?: norm?.let { LocalPlaylistStore.getPlaylist(it)?.author }
                ?: (if (norm?.let { PlaylistMotionStore.getApplePlaylistId(it) } != null || norm?.let { LocalPlaylistStore.getPlaylist(it)?.applePlaylistId } != null) "Apple Music" else null)
            val withCount = if (id == null || count == null) {
                if (explicitAuthor != null && !updated.subtitle.startsWith(explicitAuthor)) {
                    val countStr = updated.subtitle.substringAfterLast(" • ", updated.subtitle)
                    updated.copy(subtitle = "$explicitAuthor • $countStr")
                } else updated
            } else {
                val model = current ?: UserPlaylist(
                    playlistId = normalizedPlaylistId(id),
                    title = updated.title,
                    subtitle = updated.subtitle,
                    thumbnailUrl = updated.thumbnailUrl,
                )
                updated.copy(subtitle = playlistSubtitle(model, count))
            }
            val cover = id?.let { PlaylistCovers.cachedCoverUri(it) }
            if (cover == null) withCount else withCount.copy(thumbnailUrl = cover.toString())
        }
        fun ShelfItem.isLikedMusic() = browseId?.let(::normalizedPlaylistId) ==
            normalizedPlaylistId(YtMusicRepository.LIKED_MUSIC)
        fun ShelfItem.isNewEpisodes() = title.trim().lowercase(java.util.Locale.ROOT) in setOf(
            "new episodes", "nuevos episodios", "nuevas episodios", "episodios nuevos",
            "new podcasts", "nuevos capítulos", "nuevos capitulos",
        )
        val fixedItems = allItems.filter { it.isLikedMusic() || it.isNewEpisodes() }
            .sortedBy { if (it.isLikedMusic()) 0 else 1 }
        val fixedIds = fixedItems.mapNotNull { it.browseId?.let(::normalizedPlaylistId) }.toSet()
        val recentlyCreated = recentlyCreatedPlaylistIds.mapNotNull { id ->
            allItems.firstOrNull {
                it.browseId?.let(::normalizedPlaylistId) == id && id !in fixedIds
            }
        }
        val prioritizedIds = (fixedItems + recentlyCreated)
            .mapNotNull { it.browseId?.let(::normalizedPlaylistId) }.toSet()
        val orderedItems = fixedItems + recentlyCreated + allItems.filterNot {
            it.browseId?.let(::normalizedPlaylistId) in prioritizedIds
        }
        val shelves = page.shelves.map { shelf ->
            if (shelf.title != YtMusicRepository.PLAYLISTS_SHELF) shelf
            else shelf.copy(items = orderedItems)
        }.let { updated ->
            if (existingShelf == null && orderedItems.isNotEmpty()) {
                listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, orderedItems)) + updated
            } else updated
        }
        return page.copy(shelves = shelves)
    }

    private fun withPlaylistCovers(shelves: List<HomeShelf>): List<HomeShelf> {
        return shelves.map { shelf ->
            shelf.copy(items = shelf.items.map { item ->
                val id = item.browseId
                val cover = id?.let {
                    PlaylistCovers.cachedCoverUri(it)?.toString()
                        ?: com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(it)
                }
                if (cover == null) item else item.copy(thumbnailUrl = cover)
            })
        }
    }

    private val _playlistsLoading = MutableStateFlow(false)
    val playlistsLoading: StateFlow<Boolean> = _playlistsLoading.asStateFlow()

    /** Re-fetched rather than cached for the session: playlists are edited here. */
    fun loadPlaylists() {
        if (!_signedIn.value || _playlistsLoading.value) return
        val identity = listenerKey()
        _playlistsLoading.value = true
        viewModelScope.launch {
            YtMusicRepository.userPlaylists().onSuccess {
                if (identity == listenerKey()) {
                    val normalizedRemote = it.map { playlist ->
                        playlist.copy(playlistId = normalizedPlaylistId(playlist.playlistId))
                    }
                    normalizedRemote.forEach { playlist ->
                        val id = normalizedPlaylistId(playlist.playlistId)
                        val expected = optimisticPlaylistCounts[id]
                        val remoteCount = playlistSongCountFromSubtitle(playlist.subtitle)
                        if (expected != null && remoteCount != null && remoteCount == expected) {
                            optimisticPlaylistCounts.remove(id)
                        }
                    }
                    val remoteIds = normalizedRemote.mapTo(HashSet()) { normalizedPlaylistId(it.playlistId) }
                    normalizedRemote.forEach { playlist -> pendingCreatedPlaylists.remove(normalizedPlaylistId(playlist.playlistId)) }
                    val visibleRemote = normalizedRemote.filterNot { normalizedPlaylistId(it.playlistId) in pendingDeletedPlaylistIds }
                    val stillPending = pendingCreatedPlaylists.values.filterNot {
                        normalizedPlaylistId(it.playlistId) in remoteIds
                    }
                    remotePlaylistsLoaded = true
                    _playlists.value = withPlaylistCoverModels(visibleRemote + stillPending)
                    (_library.value as? UiState.Success)?.let { state ->
                        _library.value = UiState.Success(withPlaylistCovers(state.data))
                    }
                    reconcileCurrentTopPicksWithLibrary()
                }
            }
            if (identity == listenerKey()) _playlistsLoading.value = false
        }
    }

    /**
     * The library feed's Playlists shelf, rewritten by [edit].
     *
     * Every playlist edit has to do this by hand, because the library tab reads
     * `_library` and nothing else — [playlists] is the picker's list, not the
     * tab's — so a rename that only updated that list left the card on screen
     * still bearing the old name.
     *
     * Re-fetching instead is what this replaces, and it did not work: YouTube's
     * `FEmusic_liked_playlists` is eventually consistent, and a fetch fired the
     * moment an edit returns reliably answers with the state from *before* it.
     * So the edit was applied, the feed denied it, and the denial is what
     * reached the screen — the bug this exists to fix. The re-fetch still
     * happens, via [libraryStale], once the tab is next opened and the feed has
     * caught up.
     *
     * A shelf that isn't there yet is created by [edit] returning rows for it
     * (a first playlist has no shelf to add to), and one left empty is dropped —
     * see [LibraryScreen], which draws the create tile with or without a shelf.
     */
    private fun editPlaylistShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (_library.value as? UiState.Success)?.data ?: return
        val existing = page.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
        val items = edit(existing?.items.orEmpty())
        if (items == existing?.items) return
        val shelves = when {
            existing == null && items.isEmpty() -> return
            // No shelf yet: this is the account's first playlist, so the feed
            // has never had one to send. Leads the page, as the feed orders it.
            existing == null ->
                listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, items)) + page.shelves
            // Emptied by deleting the last playlist. Dropped rather than left as
            // a heading over nothing; the create tile is drawn either way.
            items.isEmpty() -> page.shelves.filterNot { it === existing }
            else -> page.shelves.map { if (it === existing) existing.copy(items = items) else it }
        }
        _library.value = UiState.Success(withPlaylistCovers(page.copy(shelves = shelves)))
    }

    private fun editAlbumsShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (_library.value as? UiState.Success)?.data ?: return
        val existing = page.shelves.firstOrNull { it.title == YtMusicRepository.ALBUMS_SHELF }
        val items = edit(existing?.items.orEmpty())
        if (items == existing?.items) return
        val shelves = when {
            existing == null && items.isEmpty() -> return
            existing == null -> page.shelves + HomeShelf(YtMusicRepository.ALBUMS_SHELF, items)
            items.isEmpty() -> page.shelves.filterNot { it === existing }
            else -> page.shelves.map { if (it === existing) existing.copy(items = items) else it }
        }
        _library.value = UiState.Success(withPlaylistCovers(page.copy(shelves = shelves)))
    }

    /**
     * Restates a playlist's name everywhere it is currently drawn: its card in
     * the library, the picker's list, and its own open page — header and top
     * bar both, which read [DetailPage.title].
     */
    private fun setPlaylistTitle(playlist: UserPlaylist, title: String) {
        _playlists.value = _playlists.value.map {
            if (it.playlistId == playlist.playlistId) it.copy(title = title) else it
        }
        editPlaylistShelf { items ->
            items.map { if (it.browseId == playlist.browseId) it.copy(title = title) else it }
        }
        _detailStack.value = _detailStack.value.map {
            if (it.browseId == playlist.browseId) it.copy(title = title) else it
        }
    }

    private fun playlistSongCountFromSubtitle(subtitle: String): Int? =
        Regex("\\d+").find(subtitle.substringAfterLast(" • "))?.value?.toIntOrNull()

    private fun playlistSubtitle(playlist: UserPlaylist, count: Int): String {
        val id = normalizedPlaylistId(playlist.playlistId)
        val motionAuthor = PlaylistMotionStore.getAuthor(id)
            ?: PlaylistMotionStore.getAuthor("VL$id")
            ?: (if (PlaylistMotionStore.getApplePlaylistId(id) != null || PlaylistMotionStore.getApplePlaylistId("VL$id") != null) "Apple Music" else null)
        val localAuthor = LocalPlaylistStore.getPlaylist(id)?.author
            ?: (if (LocalPlaylistStore.getPlaylist(id)?.applePlaylistId != null) "Apple Music" else null)

        val parsedOwner = playlist.subtitle.substringBeforeLast(" • ", "")
            .takeIf(String::isNotBlank)

        val isOwned = _playlistOwned.value[playlist.browseId] == true || _playlistOwned.value["VL$id"] == true || _playlistOwned.value[id] == true

        val owner = motionAuthor ?: localAuthor ?: parsedOwner ?: if (isOwned) {
            _selectedChannelName.value?.takeIf(String::isNotBlank)
        } else null

        val countLabel = getApplication<Application>().resources.getQuantityString(
            R.plurals.song_count_plural,
            count,
            count,
        )
        return owner?.let { "$it • $countLabel" } ?: countLabel
    }

    /** Updates the Library grid, Show all route's live source, picker, and open detail together. */
    private fun setPlaylistSongCount(playlist: UserPlaylist, count: Int) {
        val id = normalizedPlaylistId(playlist.playlistId)
        val current = _playlists.value.firstOrNull { normalizedPlaylistId(it.playlistId) == id } ?: playlist
        val subtitle = playlistSubtitle(current, count)
        optimisticPlaylistCounts[id] = count
        _playlists.value = _playlists.value.map {
            if (normalizedPlaylistId(it.playlistId) == id) it.copy(subtitle = subtitle) else it
        }
        pendingCreatedPlaylists[id]?.let { pendingCreatedPlaylists[id] = it.copy(subtitle = subtitle) }
        editPlaylistShelf { items ->
            items.map {
                if (it.browseId?.let(::normalizedPlaylistId) == id) it.copy(subtitle = subtitle) else it
            }
        }
        _detailStack.value = _detailStack.value.map {
            if (normalizedPlaylistId(it.browseId) == id) it.copy(subtitle = subtitle) else it
        }
        // Keep the current snapshot in sync so changing accounts and returning
        // doesn't restore the previous count over the live card.
        cacheCurrentListener()
    }

    /**
     * Adds [song] to every playlist in [playlists] — the picker's ticked rows —
     * and reports how each went, once, when they all have.
     *
     * Not optimistic, unlike a rating: the picker closes on the tap and there is
     * nothing left of it to update, and a playlist that shows a track it turned
     * out not to have taken is worse than one that shows it a moment late. The
     * playlist's own page is the exception — see [addOne].
     *
     * YouTube itself has no objection to a duplicate row, so whether the track
     * is already there is checked here, against the playlist's open page or a
     * fresh fetch of it, and a real duplicate is never sent.
     *
     * One at a time rather than all at once: each check reads the playlist it
     * is about, and a burst of parallel edits is exactly what YouTube answers
     * with a rate limit. The duplicate check is per playlist, so a track
     * already in one of them is skipped there and still added to the rest.
     */
    fun addToPlaylists(
        playlists: List<UserPlaylist>,
        song: Song,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (!requireSignIn() || playlists.isEmpty()) return
        viewModelScope.launch {
            val outcomes = playlists.map { addOne(it, song) }
            if (outcomes.any { it == AddOutcome.ADDED }) refreshLibraryAfterPlaylistMutation()
            onResult(
                outcomes.count { it == AddOutcome.ADDED },
                outcomes.count { it == AddOutcome.ALREADY_THERE },
                outcomes.count { it == AddOutcome.FAILED },
            )
        }
    }

    fun addSongsToPlaylists(
        playlists: List<UserPlaylist>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (songs.isEmpty()) return onResult(0, 0, 0)
        // Answered either way: the queue's picker waits on this to close.
        if (!requireSignIn() || playlists.isEmpty()) return onResult(0, 0, songs.size)
        viewModelScope.launch {
            var addedCount = 0
            var alreadyThereCount = 0
            var failedCount = 0
            val uniqueSongs = songs.distinctBy { it.videoId }
            playlists.forEach { playlist ->
                val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
                    ?.songs as? UiState.Success)?.data
                val known = openSongs ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
                val knownIds = known?.mapTo(HashSet()) { it.videoId }
                val missing = uniqueSongs.filterNot { it.videoId in knownIds.orEmpty() }
                alreadyThereCount += uniqueSongs.size - missing.size
                missing.chunked(50).forEach { chunk ->
                    YtMusicRepository.addToPlaylist(playlist.playlistId, chunk.map { it.videoId }).fold(
                        onSuccess = { returned ->
                            libraryStale = true
                            addedCount += chunk.size
                            chunk.forEach { song ->
                                appendToOpenPlaylist(playlist.browseId, song, returned[song.videoId])
                            }
                            if (known.isNullOrEmpty()) {
                                refreshPlaylistCoverIfStale(playlist.playlistId, playlist.title, chunk.firstOrNull())
                            }
                        },
                        onFailure = { failedCount += chunk.size },
                    )
                }
            }
            onResult(addedCount, alreadyThereCount, failedCount)
        }
    }

    private enum class AddOutcome { ADDED, ALREADY_THERE, FAILED }

    private suspend fun addOne(playlist: UserPlaylist, song: Song): AddOutcome {
        val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
            ?.songs as? UiState.Success)?.data
        val known = openSongs
            ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
        if (known?.any { it.videoId == song.videoId } == true) return AddOutcome.ALREADY_THERE
        return YtMusicRepository.addToPlaylist(playlist.playlistId, listOf(song.videoId)).fold(
            onSuccess = { added ->
                libraryStale = true
                val current = _playlists.value.firstOrNull {
                    normalizedPlaylistId(it.playlistId) == normalizedPlaylistId(playlist.playlistId)
                } ?: playlist
                val id = normalizedPlaylistId(current.playlistId)
                val before = openSongs?.size
                    ?: known?.size
                    ?: optimisticPlaylistCounts[id]
                    ?: playlistSongCountFromSubtitle(current.subtitle)
                    ?: 0
                setPlaylistSongCount(current, before + added.size.coerceAtLeast(1))
                // The playlist's page may be open behind the picker — it is
                // reachable from a row's own menu on it — so the track goes
                // into it for the same reason [addSuggestedSong] does.
                appendToOpenPlaylist(playlist.browseId, song, added[song.videoId])
                if (known.isNullOrEmpty()) {
                    refreshPlaylistCoverIfStale(playlist.playlistId, current.title, song)
                }
                AddOutcome.ADDED
            },
            onFailure = { AddOutcome.FAILED },
        )
    }

    /**
     * Creates a playlist, seeded with [song] when the flow started from a
     * track's menu — one request, so it can't half-succeed into an empty
     * playlist the user has to add to again.
     */
    fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        song: Song? = null,
        coverUri: android.net.Uri? = null,
        coverChoice: com.music.bitchord.data.PlaylistCoverChoice? = null,
        description: String? = null,
        onCreated: ((UserPlaylist) -> Unit)? = null,
    ) {
        if (!requireSignIn()) return
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            YtMusicRepository.createPlaylist(
                title = name,
                privacy = privacy,
                videoIds = listOfNotNull(song?.videoId),
            ).fold(
                onSuccess = { playlistId ->
                    // Nothing to look up for a playlist this account has just
                    // made: it is the owner by construction, so its card is
                    // editable the moment it appears rather than one request
                    // after someone holds it.
                    val normalizedId = normalizedPlaylistId(playlistId)
                    setPlaylistOwned("VL$normalizedId", true)
                    libraryStale = true
                    if (!description.isNullOrBlank()) {
                        com.music.bitchord.data.canvas.PlaylistMotionStore.updateDescription(normalizedId, description)
                    }
                    val effectiveChoice = coverChoice ?: coverUri?.let { com.music.bitchord.data.PlaylistCoverChoice.Picked(it) }
                    val coverUrl = effectiveChoice?.let { choice ->
                        com.music.bitchord.data.PlaylistCoverEngine.create(
                            context = getApplication<Application>(),
                            playlistId = normalizedId,
                            title = name,
                            choice = choice,
                            topSongId = song?.videoId,
                            artworkUrl = song?.thumbnailUrl,
                        )?.toString()
                    }
                    val accountName = _selectedChannelName.value?.takeIf(String::isNotBlank)
                    val emptySubtitle = accountName?.let {
                        "$it • ${getApplication<Application>().resources.getQuantityString(R.plurals.song_count_plural, 0, 0)}"
                    }.orEmpty()
                    val created = UserPlaylist(
                        playlistId = normalizedId,
                        title = name,
                        subtitle = if (song != null) getApplication<Application>().resources.getQuantityString(R.plurals.song_count_plural, 1, 1) else emptySubtitle,
                        thumbnailUrl = coverUrl ?: song?.thumbnailUrl,
                    )
                    optimisticPlaylistCounts[normalizedId] = if (song == null) 0 else 1
                    // Drawn from what was just sent rather than waited for: the
                    // library feed does not have this playlist yet, and the
                    // fetch that used to run here answered without it — see
                    // [editPlaylistShelf]. Leads the shelf because it is the
                    // newest, which is the order the feed itself comes in.
                    pendingCreatedPlaylists[normalizedId] = created
                    recentlyCreatedPlaylistIds.remove(normalizedId)
                    recentlyCreatedPlaylistIds.add(0, normalizedId)
                    com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                        ids = listOf(created.browseId, normalizedId),
                        title = created.title,
                    )
                    _playlists.value = listOf(created) +
                        _playlists.value.filterNot { normalizedPlaylistId(it.playlistId) == normalizedId }
                    editPlaylistShelf { items ->
                        listOf(
                            ShelfItem(
                                title = created.title,
                                subtitle = created.subtitle,
                                thumbnailUrl = created.thumbnailUrl,
                                videoId = null,
                                browseId = created.browseId,
                            ),
                        ) + items.filterNot { it.browseId?.let(::normalizedPlaylistId) == normalizedId }
                    }
                    cacheCurrentListener()
                    loadPlaylists()
                    refreshLibraryAfterPlaylistMutation()
                    com.music.bitchord.data.backup.DriveBackup.syncSilently(getApplication())
                    onCreated?.invoke(created)
                },
                onFailure = {},
            )
        }
    }

    fun createPlaylistWithVideoIds(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String>,
        songs: List<Song> = emptyList(),
        coverUri: android.net.Uri? = null,
        coverChoice: com.music.bitchord.data.PlaylistCoverChoice? = null,
        motionVideoUrl: String? = null,
        coverUrl: String? = null,
        applePlaylistId: String? = null,
        storefront: String? = null,
        description: String? = null,
        author: String? = null,
        /** [savedLocally] is true when the playlist went to this device, not YouTube Music. */
        onResult: ((browseId: String?, title: String, savedLocally: Boolean) -> Unit)? = null,
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            val authorLabel = author?.takeIf(String::isNotBlank)
                ?: (if (applePlaylistId != null) "Apple Music" else null)
            val countText = getApplication<Application>().resources.getQuantityString(
                R.plurals.song_count_plural,
                videoIds.size,
                videoIds.size,
            )
            val initialSubtitle = if (authorLabel != null) "$authorLabel • $countText" else countText
            val isExternal = applePlaylistId != null || author != null

            if (authStore.isSignedIn) {
                val initialBatch = videoIds.take(50)
                YtMusicRepository.createPlaylist(
                    title = name,
                    privacy = privacy,
                    videoIds = initialBatch,
                ).fold(
                    onSuccess = { playlistId ->
                        val normalizedId = normalizedPlaylistId(playlistId)
                        if (videoIds.size > 50) {
                            videoIds.drop(50).chunked(50).forEach { chunk ->
                                YtMusicRepository.addToPlaylist(normalizedId, chunk)
                            }
                        }
                        if (isExternal) {
                            setPlaylistOwned("VL$normalizedId", false)
                            setPlaylistOwned(normalizedId, false)
                        } else {
                            setPlaylistOwned("VL$normalizedId", true)
                        }
                        libraryStale = true
                        if (motionVideoUrl != null || coverUrl != null || applePlaylistId != null || description != null || authorLabel != null) {
                            com.music.bitchord.data.canvas.PlaylistMotionStore.setEntry(
                                playlistIdOrBrowseId = normalizedId,
                                motionVideoUrl = motionVideoUrl,
                                coverUrl = coverUrl,
                                applePlaylistId = applePlaylistId,
                                storefront = storefront,
                                description = description,
                                author = authorLabel,
                            )
                        }
                        val effectiveChoice = coverChoice ?: coverUri?.let { com.music.bitchord.data.PlaylistCoverChoice.Picked(it) }
                        val localCoverUrl = effectiveChoice?.let { choice ->
                            com.music.bitchord.data.PlaylistCoverEngine.create(
                                context = getApplication<Application>(),
                                playlistId = normalizedId,
                                title = name,
                                choice = choice,
                                topSongId = songs.firstOrNull()?.videoId,
                                artworkUrl = songs.firstOrNull()?.thumbnailUrl,
                            )?.toString()
                        }
                        val effectiveCover = localCoverUrl ?: coverUrl ?: songs.firstOrNull()?.thumbnailUrl
                        val created = UserPlaylist(
                            playlistId = normalizedId,
                            title = name,
                            subtitle = initialSubtitle,
                            thumbnailUrl = effectiveCover,
                        )
                        optimisticPlaylistCounts[normalizedId] = videoIds.size
                        pendingCreatedPlaylists[normalizedId] = created
                        recentlyCreatedPlaylistIds.remove(normalizedId)
                        recentlyCreatedPlaylistIds.add(0, normalizedId)
                        com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                            ids = listOfNotNull(created.browseId, normalizedId, applePlaylistId),
                            title = created.title,
                        )
                        _playlists.value = listOf(created) +
                            _playlists.value.filterNot { normalizedPlaylistId(it.playlistId) == normalizedId }
                        editPlaylistShelf { items ->
                            listOf(
                                ShelfItem(
                                    title = created.title,
                                    subtitle = created.subtitle,
                                    thumbnailUrl = created.thumbnailUrl,
                                    videoId = null,
                                    browseId = created.browseId,
                                ),
                            ) + items.filterNot { it.browseId?.let(::normalizedPlaylistId) == normalizedId }
                        }
                        cacheCurrentListener()
                        if (songs.isNotEmpty()) {
                            pendingPlaylistSongs[created.browseId] = songs
                            pendingPlaylistSongs[normalizedId] = songs
                            pendingPlaylistSongs["VL$normalizedId"] = songs
                        }
                        com.music.bitchord.data.backup.DriveBackup.syncSilently(getApplication())
                        kotlinx.coroutines.delay(800)
                        onResult?.invoke(created.browseId, created.title, false)
                    },
                    onFailure = {
                        val local = com.music.bitchord.data.spotify.LocalPlaylistStore.savePlaylist(
                            title = name,
                            songs = songs,
                            coverUri = coverUri,
                            motionVideoUrl = motionVideoUrl,
                            coverUrl = coverUrl,
                            applePlaylistId = applePlaylistId,
                            storefront = storefront,
                            description = description,
                            author = authorLabel,
                        )
                        com.music.bitchord.data.backup.DriveBackup.syncSilently(getApplication())
                        onResult?.invoke(local.browseId, local.title, true)
                    },
                )
            } else {
                val local = com.music.bitchord.data.spotify.LocalPlaylistStore.savePlaylist(
                    title = name,
                    songs = songs,
                    coverUri = coverUri,
                    motionVideoUrl = motionVideoUrl,
                    coverUrl = coverUrl,
                    applePlaylistId = applePlaylistId,
                    storefront = storefront,
                    description = description,
                    author = authorLabel,
                )
                com.music.bitchord.data.backup.DriveBackup.syncSilently(getApplication())
                onResult?.invoke(local.browseId, local.title, true)
            }
        }
    }

    /**
     * Drops [song] from the playlist page it is being read on, and takes the
     * row out from under the reader rather than waiting for a re-fetch.
     */
    fun removeFromPlaylist(browseId: String, song: Song) {
        val setVideoId = song.setVideoId ?: return
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.removeFromPlaylist(
                playlistId,
                listOf(setVideoId to song.videoId),
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        val songs = (page.songs as? UiState.Success)?.data
                        if (page.browseId != browseId || songs == null) {
                            page
                        } else {
                            page.copy(
                                songs = UiState.Success(
                                    songs.filterNot { it.setVideoId == setVideoId },
                                ),
                            )
                        }
                    }
                },
                onFailure = {},
            )
        }
    }

    /**
     * Adds one of [DetailPage.suggestedSongs] to the playlist it was suggested
     * for: out of that section, and into the track list above it.
     *
     * Both halves, because either alone is a worse answer than doing nothing.
     * Only removing it — which is what this used to do — reads as the track
     * having been discarded rather than added: it leaves the Suggested list and
     * turns up nowhere, and the playlist it was added to looks unchanged until
     * the page is closed and reopened. Only adding it would leave YouTube still
     * suggesting a track that is now in the playlist.
     *
     * The row goes in complete, per-entry id included, because
     * [YtMusicRepository.addToPlaylist] reports the one it was just filed
     * under — so "Remove from this playlist" works on it immediately rather
     * than after a re-fetch. A response that named no id still adds the row;
     * it just can't offer to take it back out yet.
     */
    fun addSuggestedSong(browseId: String, song: Song) {
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.addToPlaylist(playlistId, listOf(song.videoId)).fold(
                onSuccess = { added ->
                    libraryStale = true
                    val currentPage = _detailStack.value.firstOrNull { it.browseId == browseId }
                    val currentPlaylist = _playlists.value.firstOrNull {
                        normalizedPlaylistId(it.playlistId) == normalizedPlaylistId(browseId)
                    } ?: UserPlaylist(
                        playlistId = normalizedPlaylistId(browseId),
                        title = currentPage?.title.orEmpty(),
                        subtitle = currentPage?.subtitle.orEmpty(),
                        thumbnailUrl = currentPage?.thumbnailUrl,
                    )
                    val id = normalizedPlaylistId(currentPlaylist.playlistId)
                    val countBefore = (currentPage?.songs as? UiState.Success)?.data?.size
                        ?: optimisticPlaylistCounts[id]
                        ?: playlistSongCountFromSubtitle(currentPlaylist.subtitle)
                        ?: 0
                    setPlaylistSongCount(currentPlaylist, countBefore + added.size.coerceAtLeast(1))
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != browseId) {
                            page
                        } else {
                            page.copy(
                                suggestedSongs = page.suggestedSongs
                                    .filterNot { it.videoId == song.videoId },
                            )
                        }
                    }
                    appendToOpenPlaylist(browseId, song, added[song.videoId])
                    refreshLibraryAfterPlaylistMutation()
                },
                onFailure = {},
            )
        }
    }

    /**
     * Puts [song] at the end of the playlist page at [browseId], if that page
     * is open — where YouTube itself puts it, so the order survives the next
     * fetch.
     *
     * An empty playlist counts as open: it renders as an empty-state message, and the
     * first track added to one has to replace that message rather than be
     * dropped for want of a list to join. Only that message, though — any other
     * error is a page that failed to load, whose real contents are unknown, and
     * answering it with a one-track listing would be a playlist invented out of
     * a network failure. A page still loading is left alone too: the fetch in
     * flight is newer than this and will land with the addition already in it.
     */
    private fun appendToOpenPlaylist(browseId: String, song: Song, setVideoId: String?) {
        val added = song.copy(setVideoId = setVideoId)
        _detailStack.value = _detailStack.value.map { page ->
            if (page.browseId != browseId) return@map page
            val songs = when (val state = page.songs) {
                is UiState.Success -> state.data
                is UiState.Error -> if (state.message == text(R.string.no_tracks_here)) emptyList() else return@map page
                UiState.Loading -> {
                    if (browseId == YtMusicRepository.LIKED_MUSIC) {
                        pendingLikedAdds.getOrPut(browseId) { linkedMapOf() }[song.videoId] = added
                    }
                    return@map page
                }
            }
            // Already there — a track added twice is two real entries on
            // YouTube's side, but a duplicate row from a double tap is not
            // something the user asked for.
            if (songs.any { it.videoId == song.videoId }) return@map page
            page.copy(
                songs = UiState.Success(
                    songs + added.copy(
                        thumbnailUrl = added.thumbnailUrl ?: page.thumbnailUrl,
                    ),
                ),
            )
        }
    }

    /**
     * Renames a playlist, and says so everywhere it is named — see
     * [setPlaylistTitle]. Renaming is nearly always done from the playlist's
     * own page or its card, so there is always something on screen still
     * showing the old name.
     */
    fun renamePlaylist(playlist: UserPlaylist, title: String) {
        if (!requireSignIn()) return
        val name = title.trim()
        if (name.isBlank() || name == playlist.title) return
        viewModelScope.launch {
            YtMusicRepository.renamePlaylist(playlist.playlistId, name).fold(
                onSuccess = {
                    setPlaylistTitle(playlist, name)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /** Saves or removes this playlist's local cover and updates every visible copy immediately. */
    fun updatePlaylistCover(playlist: UserPlaylist, newCover: android.net.Uri?, remove: Boolean) {
        updatePlaylistCoverChoice(
            playlist = playlist,
            title = playlist.title,
            choice = newCover?.let { com.music.bitchord.data.PlaylistCoverChoice.Picked(it) },
            remove = remove,
            titleChanged = false,
        )
    }

    /**
     * Applies a cover choice (picked photo or generated editorial style), deletes
     * the local override when [remove] is true, or refreshes a generated cover
     * when [titleChanged] is true.
     */
    fun updatePlaylistCoverChoice(
        playlist: UserPlaylist,
        title: String,
        choice: com.music.bitchord.data.PlaylistCoverChoice?,
        remove: Boolean,
        titleChanged: Boolean = title != playlist.title,
        topSongId: String? = null,
        artworkUrl: String? = null,
    ) {
        if (!remove && choice == null && !titleChanged) return
        viewModelScope.launch {
            val id = normalizedPlaylistId(playlist.playlistId)
            val context = getApplication<Application>()
            val resolvedTopSong = topSongId ?: findLoadedTopSong(id)?.videoId
            val resolvedArt = artworkUrl ?: findLoadedTopSong(id)?.thumbnailUrl
            val coverUri = when {
                remove -> {
                    com.music.bitchord.data.PlaylistCovers.delete(context, id)
                    null
                }
                choice != null -> com.music.bitchord.data.PlaylistCoverEngine.create(
                    context = context,
                    playlistId = id,
                    title = title,
                    choice = choice,
                    topSongId = resolvedTopSong,
                    artworkUrl = resolvedArt,
                )
                titleChanged -> com.music.bitchord.data.PlaylistCoverEngine.refreshIfStale(
                    context = context,
                    playlistId = id,
                    title = title,
                    topSongId = resolvedTopSong,
                    artworkUrl = resolvedArt,
                )
                else -> null
            }
            if (!remove && coverUri == null) return@launch
            applyCoverUriToState(id, coverUri)
            if (remove) {
                loadPlaylists()
                refreshLibraryAfterPlaylistMutation()
            }
        }
    }

    private fun findLoadedTopSong(playlistId: String): Song? {
        val page = _detailStack.value.lastOrNull { normalizedPlaylistId(it.browseId) == playlistId }
        return (page?.songs as? UiState.Success)?.data?.firstOrNull()
    }

    private fun applyCoverUriToState(id: String, coverUri: android.net.Uri?) {
        _playlists.value = _playlists.value.map {
            if (normalizedPlaylistId(it.playlistId) == id) it.copy(thumbnailUrl = coverUri?.toString()) else it
        }
        pendingCreatedPlaylists[id]?.let {
            pendingCreatedPlaylists[id] = it.copy(thumbnailUrl = coverUri?.toString())
        }
        editPlaylistShelf { items ->
            items.map { item ->
                if (item.browseId?.let(::normalizedPlaylistId) == id) {
                    item.copy(thumbnailUrl = coverUri?.toString())
                } else item
            }
        }
        _detailStack.value = _detailStack.value.map {
            if (normalizedPlaylistId(it.browseId) == id) it.copy(thumbnailUrl = coverUri?.toString()) else it
        }
        _home.value = when (val state = _home.value) {
            is UiState.Success -> UiState.Success(state.data.map { shelf ->
                shelf.copy(items = shelf.items.map { item ->
                    if (item.browseId?.let(::normalizedPlaylistId) == id) {
                        item.copy(thumbnailUrl = coverUri?.toString())
                    } else item
                })
            })
            else -> state
        }
    }

    private fun refreshPlaylistCoverIfStale(browseId: String, title: String, topSong: Song?) {
        val id = normalizedPlaylistId(browseId)
        viewModelScope.launch {
            val updated = com.music.bitchord.data.PlaylistCoverEngine.refreshIfStale(
                context = getApplication<Application>(),
                playlistId = id,
                title = title,
                topSongId = topSong?.videoId,
                artworkUrl = topSong?.thumbnailUrl,
            )
            if (updated != null) {
                applyCoverUriToState(id, updated)
            }
        }
    }

    /**
     * The playlist's entries as they stand on YouTube, for the reorder page —
     * see [YtMusicRepository.playlistEntries] for why not the open page's list.
     */
    fun loadPlaylistEntries(playlist: UserPlaylist, onResult: (Result<List<Song>>) -> Unit) {
        val browseId = playlist.browseId
        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            viewModelScope.launch {
                when (val state = localPageState(browseId)) {
                    is UiState.Success -> onResult(Result.success(state.data))
                    is UiState.Error -> onResult(Result.failure(IllegalStateException(state.message)))
                    else -> onResult(Result.failure(IllegalStateException("offline playlist unavailable")))
                }
            }
            return
        }
        LocalPlaylistStore.getPlaylist(browseId)?.let { local ->
            onResult(Result.success(local.songs))
            return
        }
        if (!requireSignIn()) return onResult(Result.failure(IllegalStateException("signed out")))
        viewModelScope.launch {
            onResult(YtMusicRepository.playlistEntries(browseId))
        }
    }

    /**
     * Saves a new running order for [playlist], sent as the fewest moves that
     * get from [original] to [reordered], and puts the open page — if this
     * playlist's is — into that order straight away rather than after a
     * re-fetch the feed may answer with the old order.
     */
    fun reorderPlaylist(
        playlist: UserPlaylist,
        original: List<Song>,
        reordered: List<Song>,
        onResult: (Boolean) -> Unit = {},
    ) {
        val browseId = playlist.browseId
        fun applyReorderedLocally() {
            val currentSort = AppSettings.detailSongSorts.value[browseId]
            if (currentSort != null && currentSort != com.music.bitchord.data.settings.SongSort.DEFAULT) {
                AppSettings.setDetailSongSort(browseId, com.music.bitchord.data.settings.SongSort.DEFAULT)
            }
            _detailStack.value = _detailStack.value.map { page ->
                if (page.browseId != browseId) {
                    page
                } else {
                    page.copy(songs = UiState.Success(reordered.withArtwork(page.thumbnailUrl)))
                }
            }
        }
        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            val saved = OfflinePlaylists.reorder(browseId, reordered)
            if (saved) applyReorderedLocally()
            onResult(saved)
            return
        }
        if (LocalPlaylistStore.getPlaylist(browseId) != null) {
            val saved = LocalPlaylistStore.reorderSongs(browseId, reordered)
            if (saved) {
                applyReorderedLocally()
                DriveBackup.syncSilently(getApplication())
            }
            onResult(saved)
            return
        }
        if (!requireSignIn()) return onResult(false)
        viewModelScope.launch {
            YtMusicRepository.reorderPlaylist(
                playlist.playlistId,
                current = original.mapNotNull { it.setVideoId },
                target = reordered.mapNotNull { it.setVideoId },
            ).fold(
                onSuccess = {
                    libraryStale = true
                    applyReorderedLocally()
                    onResult(true)
                },
                onFailure = { onResult(false) },
            )
        }
    }

    fun deletePlaylist(playlist: UserPlaylist) {
        if (!requireSignIn()) return
        val normalizedId = normalizedPlaylistId(playlist.playlistId)
        val originalPlaylists = _playlists.value
        val originalLibrary = _library.value
        val originalHome = _home.value
        val originalDetails = _detailStack.value
        pendingCreatedPlaylists.remove(normalizedId)
        optimisticPlaylistCounts.remove(normalizedId)
        recentlyCreatedPlaylistIds.remove(normalizedId)
        com.music.bitchord.data.LibraryRecentsStore.remove(
            ids = listOf(playlist.browseId, normalizedId),
            title = playlist.title,
        )
        pendingDeletedPlaylistIds += normalizedId
        remotePlaylistsLoaded = true
        _playlists.value = originalPlaylists.filterNot { normalizedPlaylistId(it.playlistId) == normalizedId }
        editPlaylistShelf { items ->
            items.filterNot { it.browseId?.let(::normalizedPlaylistId) == normalizedId }
        }
        purgeDeletedPlaylistsFromHomeCache(listOf(normalizedId, playlist.browseId))
        reconcileCurrentTopPicksWithLibrary()
        _detailStack.value = originalDetails.filterNot {
            normalizedPlaylistId(it.browseId) == normalizedId
        }
        navigator.onDetailStackShrunk(_detailStack.value.size)
        com.music.bitchord.data.PlaylistCovers.delete(getApplication<Application>(), normalizedId)
        _playlistOwned.value = _playlistOwned.value.filterKeys { normalizedPlaylistId(it) != normalizedId }
        ownershipInFlight.removeAll { normalizedPlaylistId(it) == normalizedId }
        libraryStale = true
        cacheCurrentListener()
        refreshLibraryAfterPlaylistMutation()
        viewModelScope.launch {
            YtMusicRepository.deletePlaylist(normalizedId).fold(
                onSuccess = {
                    // The optimistic removal already updated every visible surface.
                    refreshLibraryAfterPlaylistMutation()
                },
                onFailure = {
                    // A rejected request means it still exists remotely; restore its rows,
                    // while leaving the removed local cover cleared as requested.
                    pendingDeletedPlaylistIds.remove(normalizedId)
                    _playlists.value = originalPlaylists
                    _library.value = originalLibrary
                    _home.value = originalHome
                    _detailStack.value = originalDetails
                    reconcileCurrentTopPicksWithLibrary()
                    navigator.onDetailStackShrunk(_detailStack.value.size)
                    libraryStale = true
                    cacheCurrentListener()
                    loadPlaylists()
                    refreshLibraryAfterPlaylistMutation()
                },
            )
        }
    }

    private fun refreshLibraryAfterPlaylistMutation() {
        libraryStale = false
        refresh(Feed.LIBRARY)
    }

    /**
     * Whether [browseId] is a playlist this account can be asked to edit.
     *
     * Only ever yes for a playlist [playlistOwned] has confirmed the account
     * made. "In this account's library" is not the same thing and cannot stand
     * in for it: `FEmusic_liked_playlists` lists a playlist saved from someone
     * else in exactly the shape it lists one this account created, so a lookup
     * in [playlists] alone called a stranger's playlist editable and the menus
     * offered Rename and Delete on it — neither of which YouTube would have
     * honoured.
     *
     * Strict rather than permissive-until-proven, so that every surface gives
     * the same answer for the same playlist. The permissive version was right on
     * a playlist's own page — where the page load supplies the answer — and
     * wrong on a card until that page had been opened once, which is a menu that
     * changes its mind about what a playlist is depending on where it is held.
     */
    fun isExternalPlaylist(
        browseId: String?,
        title: String? = null,
        subtitle: String? = null,
    ): Boolean {
        if (browseId == null) return false
        if (browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX) ||
            browseId.startsWith(SPOTIFY_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX)
        ) return true
        if (com.music.bitchord.data.CuratedPlaylistClassifier.isCuratedNonEditable(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
            )
        ) return true
        if (PlaylistMotionStore.getApplePlaylistId(browseId) != null) return true
        val norm = normalizedPlaylistId(browseId)
        if (PlaylistMotionStore.getApplePlaylistId(norm) != null || PlaylistMotionStore.getApplePlaylistId("VL$norm") != null) return true
        val local = LocalPlaylistStore.getPlaylist(browseId)
        if (local?.applePlaylistId != null || !local?.author.isNullOrBlank()) return true
        if (_playlistOwned.value[browseId] == false || _playlistOwned.value["VL$norm"] == false) return true
        return false
    }

    fun editablePlaylist(browseId: String?): UserPlaylist? {
        if (browseId == null || isExternalPlaylist(browseId) || _playlistOwned.value[browseId] != true) return null
        return _playlists.value.firstOrNull { it.browseId == browseId }
    }

    /**
     * Which playlists in this account's library the account actually made, by
     * browse id — see
     * [com.music.bitchord.data.innertube.InnertubeParser.parsePlaylistOwned].
     * An id absent from the map is one nothing has asked about yet, which is not
     * the same as a no.
     *
     * Observable, because the answer routinely arrives after whatever wanted it
     * is already on screen: a card's menu opens with nothing fetched, and the
     * rows that depend on this appear as [resolvePlaylistOwnership] answers.
     */
    private val _playlistOwned = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val playlistOwned: StateFlow<Map<String, Boolean>> = _playlistOwned.asStateFlow()

    /**
     * Finds out who made the playlist at [browseId], if it isn't already known.
     *
     * Only the playlist's own page states this, so a surface that has no page —
     * a card in the library, a search result — has to ask for one. Which is why
     * this is on demand rather than swept up front: the alternative is a request
     * per playlist every time the library loads, for a question most of them
     * will never be asked.
     *
     * Silent about anything that isn't a playlist in this account's library.
     * Nothing else can be renamed or deleted whatever the answer, so asking
     * would be a request spent to rule out what was never on offer.
     */
    fun resolvePlaylistOwnership(browseId: String?) {
        if (!_signedIn.value || browseId == null) return
        if (browseId in _playlistOwned.value || browseId in ownershipInFlight) return
        if (_playlists.value.none { it.browseId == browseId }) return
        ownershipInFlight += browseId
        viewModelScope.launch {
            YtMusicRepository.playlistOwned(browseId).onSuccess { owned ->
                if (owned != null) setPlaylistOwned(browseId, owned)
            }
            // Released either way. A failed lookup that stayed marked would
            // never be retried, leaving Rename off the user's own playlist for
            // the rest of the session over one dropped request.
            ownershipInFlight -= browseId
        }
    }

    /** Guards against a second lookup while the first is still out. */
    private val ownershipInFlight = mutableSetOf<String>()

    private fun setPlaylistOwned(browseId: String, owned: Boolean) {
        _playlistOwned.value = _playlistOwned.value + (browseId to owned)
    }


    /**
     * Guards every account write. All of them are signed-in-only, and the UI
     * hides them for guests — this is the backstop for a session that expired
     * between the menu opening and the tap.
     */
    private fun requireSignIn(): Boolean = _signedIn.value

    /**
     * Whether the library needs re-fetching. Set by every write above and
     * acted on when the tab is next opened, for the same reason [homeStale]
     * exists: rearranging a page under whoever is reading it is worse than
     * showing it a moment out of date.
     */
    private var libraryStale = false

    /** Call when the library tab becomes visible. */
    fun onLibraryShown() {
        loadPlaylists()
        if (!libraryStale) return
        libraryStale = false
        if (_library.value is UiState.Success) refresh(Feed.LIBRARY)
    }

    init {
        val appContext = getApplication<Application>()
        (com.music.bitchord.ui.player.PlayerPlatform.host as? com.music.bitchord.ui.player.AndroidPlayerHost)?.let { host ->
            host.onApplyImportedLyrics = ::applyImportedLyrics
            host.onCheckAllLyricsProviders = ::checkAllLyricsProviders
        }
        viewModelScope.launch(Dispatchers.IO) {
            hydrateMelodicCachesFromDisk(appContext)
        }
        TopPicks.tasteProvider = { localTaste() }
        TopPicks.libraryPlaylistHeroResolver = { now, excludedCatalogKeys ->
            resolveLibraryFeaturedHeroPick(now, excludedCatalogKeys)
        }
        TopPicks.editorialHeroResolver = { now, genres ->
            if (AppSettings.hideHomeEditorial.value) {
                emptyList()
            } else {
                AppleMusicEditorialRepository.resolveHeroTopPicks(now, genres)
            }
        }
        val initialEditorialActive = !AppSettings.hideHomeEditorial.value
        TopPicks.editorialEnabled = initialEditorialActive
        TopPicks.editorialEnabledFlow.value = initialEditorialActive
        viewModelScope.launch {
            AppSettings.hideHomeEditorial.collect { hide ->
                val active = !hide
                if (TopPicks.editorialEnabled != active) {
                    TopPicks.editorialEnabled = active
                    TopPicks.editorialEnabledFlow.value = active
                    loadTopPicks(listenerKey(), rebuild = true)
                }
            }
        }
        TopPicks.onEditorialHeroUpdated = {
            viewModelScope.launch {
                loadTopPicks(listenerKey(), rebuild = true)
            }
        }
        AppleMusicEditorialRepository.init(appContext)
        registerNetworkCountryObserver(appContext)
        viewModelScope.launch(Dispatchers.IO) {
            AppSettings.awaitLocalPlaylistsReady()
            val ids = LocalPlaylistStore.playlists.value
                .map { CuratedPlaylistClassifier.normalizePlaylistKey(it.id) }
                .filter { it.isNotEmpty() }
                .toSet()
            withContext(Dispatchers.Main.immediate) { lastKnownLocalPlaylistIds = ids }
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!AppSettings.hideHomeEditorial.value) {
                runCatching {
                    AppleMusicEditorialRepository.detectNetworkCountryFromIp(force = true)
                    AppleMusicEditorialRepository.getEditorialFeed()
                }
            }
        }
        com.music.bitchord.data.PlaylistCovers.init(appContext)
        AlbumRelatedDatabaseCache.init(appContext)
        viewModelScope.launch {
            AppSettings.awaitLocalPlaylistsReady()
            lastKnownLocalPlaylistIds = LocalPlaylistStore.playlists.value
                .map { CuratedPlaylistClassifier.normalizePlaylistKey(it.id) }
                .filter { it.isNotEmpty() }
                .toSet()
            LocalPlaylistStore.playlists.collect { currentLocal ->
                val currentIds = currentLocal
                    .map { CuratedPlaylistClassifier.normalizePlaylistKey(it.id) }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val removedIds = lastKnownLocalPlaylistIds - currentIds
                lastKnownLocalPlaylistIds = currentIds
                if (removedIds.isNotEmpty()) {
                    purgeDeletedPlaylistsFromHomeCache(removedIds)
                }
                reconcileCurrentTopPicksWithLibrary()
            }
        }
        viewModelScope.launch {
            merge<Any?>(
                _playlists,
                com.music.bitchord.data.PlaylistCovers.covers,
                PlaylistMotionStore.entryMap,
                _playlistOwned,
                _selectedChannelName,
                _account,
            ).collect {
                reconcileCurrentTopPicksWithLibrary()
            }
        }
        viewModelScope.launch {
            com.music.bitchord.data.PlaylistCovers.covers.collect { covers ->
                _playlists.value = withPlaylistCoverModels(_playlists.value)
                _home.value = (_home.value as? UiState.Success)?.let { state ->
                    UiState.Success(withPlaylistCovers(state.data))
                } ?: _home.value
                _library.value = (_library.value as? UiState.Success)?.let { state ->
                    UiState.Success(withPlaylistCovers(state.data))
                } ?: _library.value
                _detailStack.value = _detailStack.value.map { page ->
                    val cover = covers[normalizedPlaylistId(page.browseId)]
                    if (cover == null) page else page.copy(thumbnailUrl = cover.toString())
                }
            }
        }
        startSearchPipeline()
        startSuggestPipeline()
        startTypeaheadMediaPipeline()
        viewModelScope.launch { loadHome() }
        // Explore waits for its tab (see [onExploreShown]): its category list
        // and the dozen-odd artwork browses after it went out at launch with
        // Home's own requests, to the same host, for a page not yet opened.
        if (_signedIn.value) {
            if (AppSettings.ytmSyncOnLaunch.value) {
                loadLibrary()
                loadPlaylists()
            }
            loadAccount()
        }
        viewModelScope.launch {
            // drop(1): the current value is just the count so far, not a play.
            PlaybackTracker.registeredPlays.drop(1).collect { homeStale = true }
        }
        viewModelScope.launch {
            BoundedContextRequests.snapshot.collect { snapshot ->
                snapshot?.let(::applyBoundedContextSnapshot)
            }
        }
        viewModelScope.launch {
            AppSettings.filterNonMusicAudio.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == "local:all" }) {
                    reloadLocalDetail("local:all")
                }
            }
        }
        viewModelScope.launch {
            // Emptied from Settings while the folder sits open underneath.
            AudioCache.contentsChanged.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == CACHE_FOLDER_BROWSE_ID }) {
                    reloadLocalDetail(CACHE_FOLDER_BROWSE_ID)
                }
            }
        }
        viewModelScope.launch {
            AppSettings.webdavUrl.drop(1).collect {
                reloadRemoteDetail(com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID)
            }
        }
        viewModelScope.launch {
            combine(
                AppSettings.smbHost,
                AppSettings.smbShare,
                AppSettings.smbBasePath,
                AppSettings.smbUsername,
                AppSettings.smbPassword,
            ) { fields -> fields.toList() }
                .drop(1)
                .debounce(300)
                .collect { reloadRemoteDetail(com.music.bitchord.data.smb.SmbConfig.BROWSE_ID) }
        }
        viewModelScope.launch {
            // A leftover APK only means "Install Now" for the session that
            // downloaded it — see AppUpdateChecker.clearCache.
            AppUpdateChecker.clearCache(getApplication())
            if (AppSettings.autoUpdateCheck.value) AppUpdateChecker.check()
        }
    }

    /**
     * Whether a play has been registered since the home feed was last fetched.
     *
     * The feed leads with listening history, so it's out of date the moment a
     * track starts — but re-fetching there would rearrange the page under
     * whoever is reading it, and the tab is usually in the background anyway.
     * It's re-fetched when the tab is next opened instead.
     */
    private var homeStale = false

    /** Call when the home tab becomes visible. */
    fun onHomeShown() {
        if (!homeStale) return
        homeStale = false
    }

    private fun loadAccount() {
        val identity = listenerKey()
        viewModelScope.launch {
            val account = YtMusicRepository.account().getOrNull()
            if (identity != listenerKey()) return@launch
            _account.value = account
            // A channel picked in the in-app browser arrives as ids and nothing
            // else — the page's `ytcfg` never says what the channel is called.
            // The account menu, asked *as* that channel, answers with its name,
            // which is what the settings row needs to show.
            if (account != null && _selectedChannelKey.value != null) {
                _selectedChannelName.value = account.name
                val accountId = _activeAccountId.value
                val profileId = _activeProfileId.value
                val session = accountId?.let { id -> authStore.sessions.firstOrNull { it.accountId == id } }
                val updated = session?.let { saved -> saved.copy(
                    name = account.name, email = account.email,
                    profiles = saved.profiles.map { profile ->
                        if (profile.profileId == profileId) profile.copy(
                            name = account.name, handle = account.email, avatar = account.thumbnailUrl,
                        ) else profile
                    },
                ) }
                if (updated != null) {
                    authStore.upsertSession(updated, activate = false)
                    _googleAccounts.value = authStore.sessions
                }
            }
        }
    }

    /**
     * A feed that can be pulled down to refresh. Tracked per feed rather than
     * as one flag: a pull on Library while Home is still refreshing in the
     * background shouldn't leave the wrong tab showing a loader.
     */
    enum class Feed { HOME, EXPLORE, RADIO, LIBRARY }

    private val _refreshing = MutableStateFlow(emptySet<Feed>())
    val refreshing: StateFlow<Set<Feed>> = _refreshing.asStateFlow()

    fun setRadioRefreshing(refreshing: Boolean) {
        _refreshing.value = if (refreshing) _refreshing.value + Feed.RADIO else _refreshing.value - Feed.RADIO
    }

    /**
     * Re-fetches [feed] in place. Unlike the `load*` entry points this leaves
     * the current content on screen rather than dropping back to the loading
     * state — a refresh that swapped the page for a spinner would be a worse
     * experience than the stale content it replaces.
     */
    fun refresh(feed: Feed) {
        if (feed in _refreshing.value) return
        if (feed == Feed.LIBRARY && !_signedIn.value) return
        val identity = listenerKey()
        _refreshing.value = _refreshing.value + feed
        if (feed == Feed.LIBRARY) loadPlaylists()
        viewModelScope.launch {
            when (feed) {
                Feed.HOME -> {
                    refreshMelodicTrendingSongs()
                    launch(Dispatchers.IO) {
                        if (!AppSettings.hideHomeEditorial.value) {
                            runCatching { AppleMusicEditorialRepository.syncNetworkCountryAndTop100(forceProbe = true) }
                        }
                    }
                    refreshHome(identity)
                }
                Feed.EXPLORE -> coroutineScope {
                    launch(Dispatchers.IO) {
                        if (!AppSettings.hideHomeEditorial.value) {
                            runCatching { AppleMusicEditorialRepository.syncNetworkCountryAndTop100(forceProbe = true) }
                        }
                    }
                    fetchExplore()
                }
                Feed.RADIO -> Unit // Radio's feature ViewModels refresh their own repositories.
                Feed.LIBRARY -> fetchLibrary(identity)
            }
            _refreshing.value = _refreshing.value - feed
        }
    }

    fun loadExplore() {
        exploreRequested = true
        _explore.value = UiState.Loading
        viewModelScope.launch { fetchExplore() }
    }

    private var exploreRequested = false

    /** Call when the Explore tab becomes visible; loads it the first time. */
    fun onExploreShown() {
        if (!exploreRequested) loadExplore()
    }

    /**
     * Watches active network / VPN changes (e.g. connecting or disconnecting Proton VPN)
     * and triggers a debounced IP geolocation re-check so `Top 100 diario` updates its
     * second slot (`index 1`) automatically without polling on every tab visit.
     */
    private fun registerNetworkCountryObserver(appContext: Application) {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val initialNet = cm.activeNetwork
        lastKnownNetworkHandle = initialNet?.networkHandle
        lastKnownVpnActive = initialNet?.let { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }

        fun scheduleCountryRefresh() {
            if (AppSettings.hideHomeEditorial.value) return
            AppleMusicEditorialRepository.invalidateNetworkCountry()
            networkCountrySyncJob?.cancel()
            networkCountrySyncJob = viewModelScope.launch(Dispatchers.IO) {
                // Short settle delay so the VPN tunnel / routing table finishes switching
                delay(1_200L)
                runCatching { AppleMusicEditorialRepository.syncNetworkCountryAndTop100(forceProbe = true) }
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val handle = network.networkHandle
                val vpn = runCatching {
                    cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                }.getOrNull()
                if (handle != lastKnownNetworkHandle || vpn != lastKnownVpnActive) {
                    lastKnownNetworkHandle = handle
                    lastKnownVpnActive = vpn
                    scheduleCountryRefresh()
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val vpn = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                if (lastKnownVpnActive != null && vpn != lastKnownVpnActive) {
                    lastKnownVpnActive = vpn
                    lastKnownNetworkHandle = network.networkHandle
                    scheduleCountryRefresh()
                }
            }

            override fun onLost(network: Network) {
                if (network.networkHandle == lastKnownNetworkHandle) {
                    lastKnownNetworkHandle = null
                    lastKnownVpnActive = false
                    scheduleCountryRefresh()
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCountryCallback = callback
        }
    }

    private suspend fun fetchExplore() {
        val state = YtMusicRepository.moodAndGenres().fold(
            onSuccess = { sections ->
                if (sections.isEmpty()) {
                    UiState.Error(text(R.string.nothing_to_explore))
                } else {
                    UiState.Success(sections)
                }
            },
            onFailure = { UiState.Error(it.friendly()) },
        )
        _explore.value = state
        (state as? UiState.Success)?.data?.let(::loadMoodGenreArtwork)
    }

    /**
     * Category buttons do not carry thumbnails themselves. Resolve a small
     * number at a time from the shelves they open, so the grid gains real art
     * without saturating the browse client or delaying the category list.
     */
    private fun loadMoodGenreArtwork(sections: List<MoodGenreSection>) {
        viewModelScope.launch {
            val limiter = Semaphore(4)
            coroutineScope {
                sections.flatMap(MoodGenreSection::items)
                    .distinctBy { it.browseId to it.params }
                    .forEach { item ->
                    launch {
                        val artworks = limiter.withPermit {
                            YtMusicRepository.moodGenreArtwork(item.browseId, item.params).getOrNull()
                        } ?: return@launch
                        val current = (_explore.value as? UiState.Success)?.data ?: return@launch
                        _explore.value = UiState.Success(current.map { section ->
                            section.copy(items = section.items.map { currentItem ->
                                if (currentItem.browseId == item.browseId && currentItem.params == item.params) {
                                    currentItem.copy(
                                        thumbnailUrl = artworks.firstOrNull() ?: currentItem.thumbnailUrl,
                                        artworkUrls = artworks,
                                    )
                                } else {
                                    currentItem
                                }
                            })
                        })
                    }
                }
            }
        }
    }

    /** Melodic Dark search uses the full server grouping, including its personalized For you section. */
    fun loadMelodicSearchMoodGenres() {
        if (melodicSearchMoodGenresRequested && _melodicSearchMoodGenres.value is UiState.Success) return
        melodicSearchMoodGenresRequested = true
        melodicSearchMoodGenresJob?.cancel()
        melodicSearchMoodGenresJob = viewModelScope.launch(Dispatchers.IO) {
            hydrateMelodicMoodArtworkFromPrefs()
            val rawResult = YtMusicRepository.moodAndGenres(includeForYou = true)
            val rawSections = rawResult.getOrElse { failure ->
                melodicSearchMoodGenresRequested = false
                _melodicSearchMoodGenres.value = UiState.Error(failure.friendly())
                return@launch
            }
            if (rawSections.isEmpty()) {
                _melodicSearchMoodGenres.value = UiState.Error(text(R.string.nothing_to_explore))
                return@launch
            }

            val profile = withContext(Dispatchers.Default) { collectMelodicUserAffinityProfile() }
            var currentRawSections = applyCachedMoodArtwork(rawSections)
            val initialPersonalized = withContext(Dispatchers.Default) {
                personalizeMelodicMoodSections(currentRawSections, melodicMoodShelvesCache, profile)
            }
            _melodicSearchMoodGenres.value = UiState.Success(initialPersonalized)

            val allItems = currentRawSections.flatMap(MoodGenreSection::items)
                .distinctBy { it.browseId to it.params }
            val priorityKeys = LinkedHashSet<Pair<String, String?>>().apply {
                initialPersonalized.firstOrNull()?.items?.take(6)?.forEach { add(it.browseId to it.params) }
                initialPersonalized.getOrNull(1)?.items?.take(4)?.forEach { add(it.browseId to it.params) }
            }
            val (priorityItems, remainingItems) = allItems
                .filterNot { melodicMoodArtworkCache.containsKey(it.browseId to it.params) }
                .partition { (it.browseId to it.params) in priorityKeys }

            val limiter = Semaphore(permits = 8)

            suspend fun fetchBatch(batch: List<MoodGenre>) {
                if (batch.isEmpty()) return
                coroutineScope {
                    batch.map { item ->
                        async {
                            val key = item.browseId to item.params
                            if (melodicMoodArtworkCache.containsKey(key) || !melodicMoodInFlightKeys.add(key)) {
                                return@async
                            }
                            try {
                                val shelves = limiter.withPermit {
                                    YtMusicRepository.moodGenreShelves(item.browseId, item.params).getOrNull()
                                } ?: return@async
                                melodicMoodShelvesCache[key] = shelves
                                val artworks = shelves.asSequence()
                                    .flatMap { it.items.asSequence() }
                                    .mapNotNull(ShelfItem::thumbnailUrl)
                                    .distinct()
                                    .take(2)
                                    .toList()
                                melodicMoodArtworkCache[key] = artworks
                            } finally {
                                melodicMoodInFlightKeys.remove(key)
                            }
                        }
                    }.awaitAll()
                }
            }

            suspend fun publishPersonalized() {
                currentRawSections = applyCachedMoodArtwork(currentRawSections)
                val next = withContext(Dispatchers.Default) {
                    personalizeMelodicMoodSections(currentRawSections, melodicMoodShelvesCache, profile)
                }
                val currentData = (_melodicSearchMoodGenres.value as? UiState.Success)?.data
                if (currentData != next) {
                    _melodicSearchMoodGenres.value = UiState.Success(next)
                }
            }

            if (priorityItems.isNotEmpty()) {
                fetchBatch(priorityItems)
                persistMelodicMoodArtworkToPrefs()
                publishPersonalized()
            }
            if (remainingItems.isNotEmpty()) {
                remainingItems.chunked(16).forEach { chunk ->
                    fetchBatch(chunk)
                    persistMelodicMoodArtworkToPrefs()
                    publishPersonalized()
                }
            }
        }
    }

    fun prioritizeMelodicMoodGenres(visibleItems: List<MoodGenre>) {
        if (AppSettings.visualTheme.value != AppVisualTheme.MELODIC_DARK) return
        val missing = visibleItems
            .distinctBy { it.browseId to it.params }
            .filter { item ->
                val key = item.browseId to item.params
                !melodicMoodArtworkCache.containsKey(key) && !melodicMoodInFlightKeys.contains(key)
            }
        if (missing.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val limiter = Semaphore(permits = 8)
            coroutineScope {
                missing.map { item ->
                    async {
                        val key = item.browseId to item.params
                        if (melodicMoodArtworkCache.containsKey(key) || !melodicMoodInFlightKeys.add(key)) {
                            return@async
                        }
                        try {
                            val shelves = limiter.withPermit {
                                YtMusicRepository.moodGenreShelves(item.browseId, item.params).getOrNull()
                            } ?: return@async
                            melodicMoodShelvesCache[key] = shelves
                            val artworks = shelves.asSequence()
                                .flatMap { it.items.asSequence() }
                                .mapNotNull(ShelfItem::thumbnailUrl)
                                .distinct()
                                .take(2)
                                .toList()
                            melodicMoodArtworkCache[key] = artworks
                        } finally {
                            melodicMoodInFlightKeys.remove(key)
                        }
                    }
                }.awaitAll()
            }
            persistMelodicMoodArtworkToPrefs()
            val current = (_melodicSearchMoodGenres.value as? UiState.Success)?.data ?: return@launch
            val updated = applyCachedMoodArtwork(current)
            if (updated != current) {
                _melodicSearchMoodGenres.value = UiState.Success(updated)
            }
        }
    }

    private fun hydrateMelodicMoodArtworkFromPrefs() {
        if (melodicMoodArtworkPrefsHydrated) return
        melodicMoodArtworkPrefsHydrated = true
        runCatching {
            val prefs = getApplication<Application>().getSharedPreferences(
                "melodic_mood_artwork",
                android.content.Context.MODE_PRIVATE,
            )
            val raw = prefs.getString("urls_json", null) ?: return@runCatching
            val obj = org.json.JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val compound = keys.next()
                val arr = obj.optJSONArray(compound) ?: continue
                val urls = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                if (urls.isNotEmpty()) {
                    val sep = compound.indexOf('\u001F')
                    val browseId = if (sep >= 0) compound.substring(0, sep) else compound
                    val params = if (sep >= 0) compound.substring(sep + 1).ifEmpty { null } else null
                    melodicMoodArtworkCache.putIfAbsent(browseId to params, urls)
                }
            }
        }
    }

    private fun persistMelodicMoodArtworkToPrefs() {
        if (melodicMoodArtworkCache.isEmpty()) return
        runCatching {
            val obj = org.json.JSONObject()
            melodicMoodArtworkCache.forEach { (key, urls) ->
                if (urls.isNotEmpty()) {
                    val compound = "${key.first}\u001F${key.second.orEmpty()}"
                    val arr = org.json.JSONArray()
                    urls.forEach(arr::put)
                    obj.put(compound, arr)
                }
            }
            val prefs = getApplication<Application>().getSharedPreferences(
                "melodic_mood_artwork",
                android.content.Context.MODE_PRIVATE,
            )
            prefs.edit().putString("urls_json", obj.toString()).apply()
        }
    }

    private fun applyCachedMoodArtwork(sections: List<MoodGenreSection>): List<MoodGenreSection> {
        if (melodicMoodArtworkCache.isEmpty()) return sections
        return sections.map { section ->
            section.copy(items = section.items.map { item ->
                val cached = melodicMoodArtworkCache[item.browseId to item.params]
                if (!cached.isNullOrEmpty() && item.artworkUrls != cached) {
                    item.copy(
                        thumbnailUrl = cached.firstOrNull() ?: item.thumbnailUrl,
                        artworkUrls = cached,
                    )
                } else item
            })
        }
    }

    private data class MelodicAffinityProfile(
        val artistWeights: Map<String, Float>,
        val keywordWeights: Map<String, Float>,
    ) {
        fun isEmpty(): Boolean = artistWeights.isEmpty() && keywordWeights.isEmpty()
    }

    private suspend fun collectMelodicUserAffinityProfile(): MelodicAffinityProfile {
        val artists = HashMap<String, Float>()
        val keywords = HashMap<String, Float>()

        fun addArtist(rawName: String?, weight: Float) {
            val clean = rawName?.trim()?.takeIf {
                it.isNotBlank() && !it.equals("Unknown artist", ignoreCase = true)
            } ?: return
            clean.split(Regex("\\s*(?:,|&|\\bfeat\\.|\\bft\\.|\\bx\\b|/)\\s*", RegexOption.IGNORE_CASE))
                .map { normalizeAffinityText(it) }
                .filter { it.length >= 2 }
                .forEach { normalized ->
                    artists[normalized] = (artists[normalized] ?: 0f) + weight
                }
        }

        fun addKeywords(rawText: String?, weight: Float) {
            val text = rawText?.takeIf { it.isNotBlank() } ?: return
            affinityTokens(text).forEach { token ->
                keywords[token] = (keywords[token] ?: 0f) + weight
            }
        }

        fun addSongSignal(song: Song, weight: Float) {
            addArtist(song.artist, weight)
            song.artists.forEach { ref -> addArtist(ref.name, weight * 0.9f) }
            addKeywords(song.title, weight * 0.35f)
        }

        val historySongs = (_history.value as? UiState.Success)?.data.orEmpty()
        historySongs.forEachIndexed { index, song ->
            val decay = (3.0f - (index * 1.8f / historySongs.size.coerceAtLeast(1))).coerceAtLeast(1.0f)
            addSongSignal(song, decay)
        }

        val libraryData = (_library.value as? UiState.Success)?.data
        libraryData?.likedSongs.orEmpty().take(40).forEach { song -> addSongSignal(song, 2.2f) }
        libraryData?.librarySongs.orEmpty().take(40).forEach { song -> addSongSignal(song, 1.4f) }
        libraryData?.shelves.orEmpty()
            .filter { it.title == YtMusicRepository.ARTISTS_SHELF || it.title == YtMusicRepository.SUBSCRIPTIONS_SHELF }
            .flatMap { it.items }
            .take(30)
            .forEach { item -> addArtist(item.title, 2.5f) }

        val recentSearches = SearchHistory.recent.value
        recentSearches.take(20).forEachIndexed { index, entry ->
            val decay = (1.9f - index * 0.07f).coerceAtLeast(0.6f)
            when (entry.entityType) {
                EntityType.ARTIST -> addArtist(entry.title, decay * 1.3f)
                EntityType.TRACK, EntityType.ALBUM, EntityType.PLAYLIST -> {
                    addArtist(entry.subtitle.substringBefore("·").trim(), decay)
                    addKeywords(entry.title, decay * 0.6f)
                }
                else -> addKeywords(entry.title, decay)
            }
        }

        val homeShelves = (_home.value as? UiState.Success)?.data.orEmpty()
        homeShelves.forEach { shelf ->
            val normTitle = normalizeAffinityText(shelf.title)
            if (MELODIC_GENERIC_HOME_SHELVES.none { it in normTitle }) {
                addKeywords(shelf.title, 2.2f)
            }
            shelf.items.take(12).forEach { item ->
                addArtist(item.subtitle, 1.0f)
                addKeywords(item.title, 0.45f)
            }
        }

        val month = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH) }.getOrNull()
        val allTime = if (month == null || month.artists.size < 5) {
            runCatching { ListeningStats.summary(ReplayPeriod.ALL_TIME) }.getOrNull()
        } else null
        ((month?.artists.orEmpty()) + (allTime?.artists.orEmpty()))
            .distinctBy { it.title.lowercase(Locale.ROOT) }
            .take(25)
            .forEachIndexed { index, artist ->
                addArtist(artist.title, (2.8f - index * 0.08f).coerceAtLeast(1.0f))
            }
        ((month?.genres.orEmpty()) + (allTime?.genres.orEmpty()))
            .distinctBy { it.title.lowercase(Locale.ROOT) }
            .take(12)
            .forEachIndexed { index, genre ->
                addKeywords(genre.title, (3.4f - index * 0.15f).coerceAtLeast(1.4f))
            }
        ((month?.songs.orEmpty()) + (allTime?.songs.orEmpty()))
            .distinctBy { it.song.videoId }
            .take(15)
            .forEach { entry -> addSongSignal(entry.song, 1.6f) }

        return MelodicAffinityProfile(artists, keywords)
    }

    private fun personalizeMelodicMoodSections(
        rawSections: List<MoodGenreSection>,
        cachedShelves: Map<Pair<String, String?>, List<HomeShelf>>,
        profile: MelodicAffinityProfile,
    ): List<MoodGenreSection> {
        if (rawSections.isEmpty()) return rawSections
        val forYouIndex = rawSections.indexOfFirst { section ->
            val normTitle = normalizeAffinityText(section.title)
            normTitle == "for you" || normTitle == "para ti"
        }.let { explicitIndex ->
            if (explicitIndex >= 0) explicitIndex
            else if (rawSections.size > 1) {
                val firstKeys = rawSections.first().items.map { it.browseId to it.params }.toSet()
                val laterKeys = rawSections.drop(1).flatMap { it.items }.map { it.browseId to it.params }.toSet()
                if (firstKeys.isNotEmpty() && firstKeys.all { it in laterKeys }) 0 else -1
            } else -1
        }

        val candidatePool = rawSections
            .filterIndexed { index, _ -> index != forYouIndex }
            .flatMap { it.items }
            .distinctBy { it.browseId to it.params }
        if (candidatePool.isEmpty() || profile.isEmpty()) {
            return if (forYouIndex >= 0) {
                rawSections.mapIndexed { index, section ->
                    if (index == forYouIndex) section.copy(items = section.items.take(6)) else section
                }
            } else rawSections
        }

        val scored = candidatePool.mapIndexed { index, item ->
            val shelves = cachedShelves[item.browseId to item.params]
            Triple(item, scoreMoodGenreAffinity(item, shelves, profile), index)
        }
        val maxScore = scored.maxOfOrNull { it.second } ?: 0f
        if (maxScore <= 0f) {
            return if (forYouIndex >= 0) {
                rawSections.mapIndexed { index, section ->
                    if (index == forYouIndex) section.copy(items = section.items.take(6)) else section
                }
            } else rawSections
        }

        val topSix = scored
            .sortedWith(compareByDescending<Triple<MoodGenre, Float, Int>> { it.second }.thenBy { it.third })
            .take(6)
            .map { it.first }
        val topSixKeys = topSix.mapTo(HashSet()) { it.browseId to it.params }

        val updated = rawSections.mapIndexed { index, section ->
            if (index == forYouIndex) {
                section.copy(items = topSix)
            } else {
                val filtered = section.items.filterNot { (it.browseId to it.params) in topSixKeys }
                if (filtered.size >= 4) section.copy(items = filtered) else section
            }
        }
        return if (forYouIndex >= 0) {
            updated
        } else {
            listOf(MoodGenreSection(text(R.string.shelf_for_you), topSix)) + updated
        }
    }

    private fun scoreMoodGenreAffinity(
        item: MoodGenre,
        shelves: List<HomeShelf>?,
        profile: MelodicAffinityProfile,
    ): Float {
        var score = 0f
        affinityTokens(item.title).forEach { token ->
            val weight = profile.keywordWeights[token] ?: 0f
            if (weight > 0f) score += weight * 3.5f
        }
        if (shelves.isNullOrEmpty()) return score

        val matchedArtists = HashSet<String>()
        val matchedKeywords = HashSet<String>()
        shelves.forEach { shelf ->
            val shelfNorm = normalizeAffinityText(shelf.title)
            affinityTokens(shelfNorm).forEach { token ->
                if (matchedKeywords.add(token)) {
                    profile.keywordWeights[token]?.let { score += it * 0.8f }
                }
            }
            shelf.items.forEach { shelfItem ->
                val itemText = " ${normalizeAffinityText("${shelfItem.title} ${shelfItem.subtitle}")} "
                profile.artistWeights.forEach { (artist, weight) ->
                    if (artist !in matchedArtists && itemText.contains(" $artist ")) {
                        matchedArtists.add(artist)
                        score += weight * 2.5f
                    }
                }
                affinityTokens(shelfItem.title).forEach { token ->
                    if (matchedKeywords.add(token)) {
                        profile.keywordWeights[token]?.let { score += it * 0.45f }
                    }
                }
            }
        }
        return score
    }

    private fun normalizeAffinityText(value: String): String = Normalizer
        .normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("\\br\\s*&\\s*b\\b"), "rnb")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    private fun affinityTokens(value: String): List<String> =
        normalizeAffinityText(value)
            .split(' ')
            .filter { it.length >= 2 && it !in MELODIC_AFFINITY_STOP_WORDS }

    private val MELODIC_AFFINITY_STOP_WORDS = setOf(
        "the", "and", "for", "you", "with", "from", "mix", "music", "playlist", "playlists",
        "de", "del", "la", "el", "los", "las", "para", "con", "en", "por", "una", "uno", "lo",
    )

    private val MELODIC_GENERIC_HOME_SHELVES = setOf(
        "quick picks", "seleccion rapida", "listen again", "vuelve a escucharlo",
        "new releases", "novedades", "charts", "exitos", "trending", "tendencias",
        "recommended", "recomendado", "mixed for you", "mixes para ti",
    )

    fun openMoodGenre(item: MoodGenre) {
        _selectedMoodGenre.value = item
        _moodGenreShelves.value = UiState.Loading
        viewModelScope.launch {
            _moodGenreShelves.value = YtMusicRepository.moodGenreShelves(item.browseId, item.params).fold(
                onSuccess = { shelves ->
                    if (shelves.isEmpty()) UiState.Error(text(R.string.nothing_to_explore))
                    else UiState.Success(shelves)
                },
                onFailure = { UiState.Error(it.friendly()) },
            )
        }
    }

    fun closeMoodGenre(): Boolean {
        if (_selectedMoodGenre.value == null) return false
        _selectedMoodGenre.value = null
        return true
    }

    /** Tapping a tab should leave any pushed page behind. */
    fun clearDetail() {
        if (_detailStack.value.isNotEmpty()) _detailStack.value = emptyList()
        navigator.onDetailStackShrunk(0)
    }

    /** Stable per-account cache key available synchronously on cold start. */
    fun currentHomeCacheKey(): String = DaypartRepository.resolveAccountHash(listenerKey())

    fun loadHome() {
        val identity = listenerKey()
        if (lastMelodicQuickPicksIdentity != identity) {
            lastMelodicQuickPicksIdentity = identity
            _melodicQuickPicks.value = emptyList()
            _melodicRecommendedAlbums.value = emptyList()
            _melodicLatestVideos.value = emptyList()
            _melodicFeaturedPlaylists.value = emptyList()
            _melodicCommunityPlaylists.value = emptyList()
            _melodicSavedOverrides.value = emptyMap()
        }
        refreshMelodicTrendingSongs()
        val accountKey = DaypartRepository.resolveAccountHash(identity)
        val generation = homeLoadGeneration.incrementAndGet()
        homeContinuation = null
        homeContinuationFailures = 0
        homeEmptyContinuationHops = 0
        homeSeenTitles.clear()
        homeFreshAccumulator.clear()
        _homeLoadingMore.value = false
        _homeRecentlyPlayedLoading.value = false

        // Stale-While-Revalidate cold start: immediately hydrate cached native Home shelves
        // and the last valid 4×4 "Mixes de canciones" from SQLite (0ms, no blank screen).
        viewModelScope.launch {
            val (cachedNative, pinnedSnapshot) = withContext(Dispatchers.IO) {
                HomeHybridDatabaseCache.init(getApplication())
                HomeHybridDatabaseCache.getNativeShelves(accountKey) to
                    HomeHybridDatabaseCache.getPinnedSnapshot(accountKey)
            }
            if (!isCurrentHomeLoad(identity, generation)) return@launch
            NativeHomeShelvesHolder.lastValidSongMixes = pinnedSnapshot.songMixes
            NativeHomeShelvesHolder.lastValidDiscoveriesFavorites = pinnedSnapshot.discoveriesFavorites
            NativeHomeShelvesHolder.lastValidDailyDiscovery = pinnedSnapshot.dailyDiscovery
            NativeHomeShelvesHolder.lastValidForgottenFavorites = pinnedSnapshot.forgottenFavorites
            homeCachedBaseline = cachedNative
            homeLastPersistedSnapshot = cachedNative.filter { it.items.isNotEmpty() }.take(24)
            if (cachedNative.isNotEmpty()) _home.value = UiState.Success(withPlaylistCovers(cachedNative))
            _homePendingShelves.value = 1 + YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.size
            loadTopPicks(identity, rebuild = false)
            launch {
                try {
                    val firstPage = withTimeoutOrNull(12_000L) { YtMusicRepository.home() }
                    firstPage?.onSuccess { feed ->
                        if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                        homeContinuation = feed.continuation
                        publishHomeShelves(feed.shelves, accountKey = accountKey)
                        val isListenAgain: (HomeShelf) -> Boolean = { shelf ->
                            val t = shelf.title.trim().lowercase(Locale.ROOT)
                            t.contains("listen again") || t.contains("volver a escuchar") || t.contains("vuelve a escuchar")
                        }
                        val listenAgainIds = feed.shelves
                            .filter(isListenAgain)
                            .flatMap { it.items }
                            .mapNotNullTo(HashSet()) { it.videoId }
                        val qpSeeds = feed.shelves
                            .filter { shelf ->
                                val t = shelf.title.trim().lowercase(Locale.ROOT)
                                shelf.layout != ShelfLayout.VIDEO &&
                                    !isListenAgain(shelf) &&
                                    (t.contains("song mix") || t.contains("mixes de canciones") ||
                                        t.contains("quick") || t.contains("picks") ||
                                        t.contains("selección") || t.contains("seleccion") ||
                                        t.contains("start radio") || t.contains("empezar una radio") ||
                                        t.contains("para empezar"))
                            }
                            .flatMap { it.items }
                            .filter { it.isOfficialQuickPickSong() && it.videoId !in listenAgainIds }
                        refreshMelodicQuickPicks(seedItems = qpSeeds, excludeSongIds = listenAgainIds)
                        val newReleaseBrowseIds = feed.shelves
                            .filter { shelf ->
                                val t = shelf.title.trim().lowercase(Locale.ROOT)
                                t.contains("new release") || t.contains("novedades") || t.contains("lanzamientos") ||
                                    t.contains("albums & singles") || t.contains("álbumes y singles")
                            }
                            .flatMap { it.items }
                            .mapNotNullTo(HashSet()) { it.browseId }
                        refreshMelodicRecommendedAlbums(
                            homeShelves = feed.shelves,
                            excludeBrowseIds = newReleaseBrowseIds,
                        )
                        refreshMelodicLatestVideos(homeShelves = feed.shelves)
                        refreshMelodicFeaturedPlaylists(homeShelves = feed.shelves)
                        refreshMelodicCommunityPlaylists(homeShelves = feed.shelves)

                        // Proactively resolve up to 2 Home continuation pages so "Mixes de canciones"
                        // (4×4) and lower native shelves arrive reliably without manual reload or scrolling.
                        var nextToken = feed.continuation
                        var autoPages = 0
                        val contPageShelves = mutableListOf<HomeShelf>()
                        while (nextToken != null && autoPages < 2 && isCurrentHomeLoad(identity, generation)) {
                            val currentShelves = (_home.value as? UiState.Success)?.data.orEmpty() + contPageShelves
                            val currentSongMixes = HomeHybridDatabaseCache.extractValidSongMixesShelf(currentShelves)
                            val hasFullSongMixes = currentSongMixes != null &&
                                currentSongMixes.items.size >= HomeHybridDatabaseCache.SONG_MIXES_MAX_ITEMS
                            if (hasFullSongMixes && currentShelves.size >= 8) break

                            val pageResult = fetchHomeContinuationWithRetry(nextToken)
                            if (!isCurrentHomeLoad(identity, generation)) break
                            val contFeed = pageResult?.getOrNull() ?: break
                            val added = contFeed.shelves.withoutRepeatsOf(currentShelves)
                            val advancedToken = contFeed.continuation?.takeIf { it != nextToken }
                            if (added.isEmpty() && advancedToken == null) {
                                homeContinuation = null
                                break
                            }
                            contPageShelves.addAll(added)
                            homeContinuation = advancedToken
                            nextToken = advancedToken
                            autoPages++
                        }
                        if (contPageShelves.isNotEmpty() && isCurrentHomeLoad(identity, generation)) {
                            publishHomeShelves(contPageShelves, accountKey = accountKey)
                        }

                        // Enrich "Mixes de canciones" up to 20 unique tracks (5 full columns × 4 rows)
                        // whenever YouTube Music returned fewer than 20 clean tracks.
                        if (isCurrentHomeLoad(identity, generation)) {
                            val snapshot = (_home.value as? UiState.Success)?.data.orEmpty()
                            enrichSongMixesToTarget(
                                accountKey = accountKey,
                                shelves = snapshot,
                                identity = identity,
                                generation = generation,
                            )
                        }
                    }?.onFailure { failure ->
                        if (isCurrentHomeLoad(identity, generation) && _home.value !is UiState.Success) {
                            _home.value = UiState.Error(failure.friendly())
                        }
                    } ?: run {
                        if (isCurrentHomeLoad(identity, generation) && _home.value !is UiState.Success) {
                            _home.value = UiState.Error(text(R.string.something_went_wrong))
                        }
                    }
                } finally {
                    homeShelfRequestSettled(identity, generation, accountKey)
                }
            }
            val supplementGate = Semaphore(2)
            val completedSupplements = mutableListOf<List<HomeShelf>>()
            val supplementJobs = YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.map { browseId ->
                async {
                    val shelves = try {
                        supplementGate.withPermit {
                            withTimeoutOrNull(10_000L) { YtMusicRepository.homeSupplement(browseId) }
                        }?.getOrNull()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    if (shelves != null && isCurrentHomeLoad(identity, generation)) {
                        synchronized(completedSupplements) { completedSupplements.add(shelves) }
                    }
                }
            }
            supplementJobs.awaitAll()
            synchronized(completedSupplements) {
                if (isCurrentHomeLoad(identity, generation)) {
                    completedSupplements.forEach { shelves -> publishHomeShelves(shelves, accountKey = accountKey) }
                }
            }
            repeat(YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.size) {
                homeShelfRequestSettled(identity, generation, accountKey)
            }
        }
    }

    /**
     * Puts the Top Picks row on screen. A row lasts one hour of the clock —
     * 3:00 to 4:00, not sixty minutes from whenever it was first built — and
     * the first open in a new hour builds the next one. Until that's ready the
     * last row stays up, so Home never waits on it; within the hour an open
     * makes no requests for it at all. [rebuild] builds one regardless.
     */
    private fun loadTopPicks(identity: String?, rebuild: Boolean) {
        topPicksJob?.cancel()
        val file = File(getApplication<Application>().filesDir, TOP_PICKS_FILE)
        val slot = topPicksSlot()
        topPicksJob = viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()?.let(TopPicks::decode)
            }?.takeIf { it.listener == identity && it.picks.isNotEmpty() }
            stored?.let { AppleArtistPhotos.seed(it.photos) }
            val editorialActive = !AppSettings.hideHomeEditorial.value
            if (stored != null) {
                val baseStored = if (editorialActive) {
                    stored.picks
                } else {
                    stored.picks.filter { it.kind != TopPickKind.EDITORIAL_PLAYLIST && it.browseId?.startsWith("apple:") != true }
                }
                val reconciledStored = reconcileTopPicksWithLibrary(baseStored)
                _topPicks.value = reconciledStored
                topPicksSlotShown = stored.day
                if (reconciledStored != baseStored) {
                    persistTopPicksSnapshot(identity, stored.day, reconciledStored)
                }
            } else if (!rebuild) {
                _topPicks.value = null
            }
            val storedHasEditorial = stored?.picks?.any { it.kind == TopPickKind.EDITORIAL_PLAYLIST || it.browseId?.startsWith("apple:") == true } == true
            if (!rebuild && stored?.day == slot && (editorialActive == storedHasEditorial)) {
                _topPicksLoading.value = false
                return@launch
            }
            _topPicksLoading.value = _topPicks.value == null
            val picks = buildTopPicks()?.takeIf { it.isNotEmpty() }
            if (identity != listenerKey()) return@launch
            _topPicksLoading.value = false
            if (picks == null) {
                if (_topPicks.value == null) _topPicks.value = emptyList()
                return@launch
            }
            val filteredPicks = if (editorialActive) {
                picks
            } else {
                picks.filter { it.kind != TopPickKind.EDITORIAL_PLAYLIST && it.browseId?.startsWith("apple:") != true }
            }
            val effectivePicks = reconcileTopPicksWithLibrary(filteredPicks)
            _topPicks.value = effectivePicks
            topPicksSlotShown = slot
            withContext(Dispatchers.IO) {
                runCatching {
                    file.writeText(TopPicks.encode(TopPicks.Stored(identity, slot, effectivePicks, AppleArtistPhotos.snapshot())))
                }
            }
        }
    }

    private fun currentLibraryFeaturedSnapshot(
        remoteOverride: List<UserPlaylist>? = null,
        remoteLoadedOverride: Boolean? = null,
    ): LibraryFeaturedSnapshot {
        val covers = com.music.bitchord.data.PlaylistCovers.covers.value.mapValues { it.value.toString() }
        val displayName = _selectedChannelName.value?.takeIf { it.isNotBlank() }
            ?: _account.value?.name?.takeIf { it.isNotBlank() }
        return LibraryFeaturedSnapshot(
            remotePlaylists = remoteOverride ?: _playlists.value,
            localPlaylists = LocalPlaylistStore.playlists.value,
            motionEntries = PlaylistMotionStore.entryMap.value,
            customCovers = covers,
            ownedPlaylists = _playlistOwned.value,
            optimisticCounts = optimisticPlaylistCounts.toMap(),
            pendingDeletedIds = pendingDeletedPlaylistIds.toSet(),
            remotePlaylistsLoaded = remoteLoadedOverride ?: (!_signedIn.value || remotePlaylistsLoaded),
            listenerDisplayName = displayName,
        )
    }

    private fun formatFeaturedPlaylistTrackCount(count: Int): String =
        getApplication<Application>().resources.getQuantityString(R.plurals.track_count_plural, count, count)

    private fun resolveReplayCoverSync(year: Int): String? =
        com.music.bitchord.data.PlaylistCovers.getCoverUri(
            getApplication<Application>(),
            LocalPlaylistStore.replayYearId(year),
        )?.toString()

    private suspend fun resolveLibraryFeaturedHeroPick(
        now: LocalDateTime,
        excludedCatalogKeys: Set<String>,
    ): TopPick? {
        val app = getApplication<Application>()
        val localSnapshot = LocalPlaylistStore.playlists.value
        val replayCovers = mutableMapOf<Int, String>()
        for (local in localSnapshot) {
            val year = LocalPlaylistStore.replayYearOf(local) ?: continue
            val canonicalId = LocalPlaylistStore.replayYearId(year)
            val existing = com.music.bitchord.data.PlaylistCovers.getCoverUri(app, canonicalId)?.toString()
                ?: local.customCoverUri?.takeIf(FeaturedLibraryPlaylistResolver::isValidArtworkUrl)
                ?: local.coverUrl?.takeIf(FeaturedLibraryPlaylistResolver::isValidArtworkUrl)
            val resolved = existing
                ?: com.music.bitchord.data.PlaylistCovers.saveDrawable(app, canonicalId, R.drawable.cover_replay_26)?.toString()
            if (resolved != null) replayCovers[year] = resolved
        }

        val remoteList = if (_signedIn.value && !remotePlaylistsLoaded && _playlists.value.isEmpty()) {
            val fetched = runCatching { YtMusicRepository.userPlaylists().getOrNull() }.getOrNull().orEmpty()
            val normalized = fetched
                .map { it.copy(playlistId = normalizedPlaylistId(it.playlistId)) }
                .filterNot { normalizedPlaylistId(it.playlistId) in pendingDeletedPlaylistIds }
            withPlaylistCoverModels(normalized)
        } else {
            _playlists.value
        }

        val snapshot = currentLibraryFeaturedSnapshot(
            remoteOverride = remoteList,
            remoteLoadedOverride = true,
        )
        return FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = snapshot,
            now = now,
            excludedCatalogKeys = excludedCatalogKeys,
            replayCoverProvider = { year -> replayCovers[year] ?: resolveReplayCoverSync(year) },
            formatTrackCount = ::formatFeaturedPlaylistTrackCount,
        )
    }

    private fun reconcileTopPicksWithLibrary(
        picks: List<TopPick>,
        now: LocalDateTime = LocalDateTime.now(),
    ): List<TopPick> = FeaturedLibraryPlaylistResolver.reconcileTopPicks(
        currentPicks = picks,
        snapshot = currentLibraryFeaturedSnapshot(),
        now = now,
        replayCoverProvider = ::resolveReplayCoverSync,
        formatTrackCount = ::formatFeaturedPlaylistTrackCount,
    )

    private fun reconcileCurrentTopPicksWithLibrary() {
        val current = _topPicks.value ?: return
        val updated = reconcileTopPicksWithLibrary(current)
        if (updated == current) return
        _topPicks.value = updated
        persistTopPicksSnapshot(
            identity = listenerKey(),
            slot = topPicksSlotShown ?: topPicksSlot(),
            picks = updated,
        )
    }

    private fun persistTopPicksSnapshot(identity: String?, slot: String, picks: List<TopPick>) {
        val file = File(getApplication<Application>().filesDir, TOP_PICKS_FILE)
        val encoded = TopPicks.encode(TopPicks.Stored(identity, slot, picks, AppleArtistPhotos.snapshot()))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { file.writeText(encoded) }
        }
    }

    private fun purgeDeletedPlaylistsFromHomeCache(deletedIds: Collection<String>) {
        val normalizedTargets = deletedIds
            .map { CuratedPlaylistClassifier.normalizePlaylistKey(it).lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (normalizedTargets.isEmpty()) return

        fun ShelfItem.matchesDeleted(): Boolean {
            val bid = browseId ?: return false
            return CuratedPlaylistClassifier.normalizePlaylistKey(bid).lowercase(Locale.ROOT) in normalizedTargets
        }

        fun List<HomeShelf>.stripDeleted(): List<HomeShelf> = mapNotNull { shelf ->
            val filtered = shelf.items.filterNot { it.matchesDeleted() }
            if (filtered.isEmpty()) null else shelf.copy(items = filtered)
        }

        if (homeCachedBaseline.isNotEmpty()) {
            homeCachedBaseline = homeCachedBaseline.stripDeleted()
        }
        if (homeFreshAccumulator.isNotEmpty()) {
            val cleanedFresh = homeFreshAccumulator.stripDeleted()
            homeFreshAccumulator.clear()
            homeFreshAccumulator.addAll(cleanedFresh)
        }
        _home.value = (_home.value as? UiState.Success)?.let { state ->
            UiState.Success(state.data.stripDeleted())
        } ?: _home.value

        val accountKey = currentHomeCacheKey()
        viewModelScope.launch(Dispatchers.IO) {
            HomeHybridDatabaseCache.removePlaylists(accountKey, deletedIds)
        }
    }

    /** The hour the row on screen was built in, e.g. `2026-10-21T15`. */
    private var topPicksSlotShown: String? = null

    /**
     * Called when the app comes back to the foreground: if the clock has
     * crossed into a new hour since the row on screen was built, build the
     * next one. A no-op otherwise, and while one is building.
     */
    fun refreshTopPicksIfStale() {
        if (topPicksJob?.isActive == true) return
        if (topPicksSlotShown == null || topPicksSlotShown == topPicksSlot()) return
        loadTopPicks(listenerKey(), rebuild = false)
    }

    /** Rebuilds Home's artist-led picks immediately after onboarding saves taste seeds. */
    fun refreshTopPicksWithOnboardingSeeds() {
        loadTopPicks(listenerKey(), rebuild = true)
    }

    /** Which hour of the clock [now] falls in: the date and the hour, 00 to 23. */
    private fun topPicksSlot(now: LocalDateTime = LocalDateTime.now()): String =
        "${now.toLocalDate()}T%02d".format(now.hour)

    private suspend fun buildTopPicks(): List<TopPick>? {
        // Home's first page may already hold the account's mixes; give it a
        // moment to land so the builder reads them off it instead of asking.
        val shelves = withTimeoutOrNull(8_000L) { _home.first { it !is UiState.Loading } }
            .let { (it as? UiState.Success)?.data.orEmpty() }
        return try {
            TopPicks.build(shelves, localTaste())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BitChord", "topPicks failed: ${e.message}")
            null
        }
    }

    /** This app's own Replay chart for the month/all-time, Room listening history, library and liked tracks. */
    internal suspend fun localTaste(): TopPicks.LocalTaste {
        val month = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH) }.getOrNull()
        val allTime = if (month == null || month.artists.size < 5) {
            runCatching { ListeningStats.summary(ReplayPeriod.ALL_TIME) }.getOrNull()
        } else null

        val replayArtists = ((month?.artists.orEmpty()) + (allTime?.artists.orEmpty()))
            .distinctBy { it.title.lowercase(Locale.ROOT) }
            .take(25)
            .map { ArtistRef(name = it.title, browseId = it.browseId) }

        val onboarding = AppSettings.onboardingArtists.value.map { ArtistRef(name = it.name, browseId = it.browseId) }

        val replaySongs = ((month?.songs.orEmpty()) + (allTime?.songs.orEmpty()))
            .distinctBy { it.song.videoId }
            .take(15)
            .map { it.song }

        val replayGenres = ((month?.genres.orEmpty()) + (allTime?.genres.orEmpty()))
            .map { it.title }
            .distinct()
            .take(10)

        val libraryData = (_library.value as? UiState.Success)?.data

        return TopPicks.LocalTaste(
            artists = (replayArtists + onboarding).distinctBy { it.browseId ?: it.name },
            songs = replaySongs,
            genres = replayGenres,
            likedSongs = libraryData?.likedSongs.orEmpty(),
            librarySongs = libraryData?.librarySongs.orEmpty(),
        )
    }

    /**
     * One of the parallel first-page requests has finished. Ignored once a newer
     * load has taken over, which has already reset the count for its own fan-out.
     */
    private fun homeShelfRequestSettled(
        identity: String?,
        generation: Long,
        accountKey: String = DaypartRepository.resolveAccountHash(identity),
    ) {
        if (!isCurrentHomeLoad(identity, generation)) return
        val remaining = (_homePendingShelves.value - 1).coerceAtLeast(0)
        _homePendingShelves.value = remaining
        if (remaining == 0 && homeFreshAccumulator.isNotEmpty()) {
            val snapshot = (_home.value as? UiState.Success)?.data.orEmpty()
                .filter { it.items.isNotEmpty() }
                .take(24)
            if (snapshot.isNotEmpty() && snapshot != homeLastPersistedSnapshot) {
                homeLastPersistedSnapshot = snapshot
                viewModelScope.launch(Dispatchers.IO) {
                    HomeHybridDatabaseCache.putNativeShelves(accountKey, snapshot)
                }
            }
        }
    }

    private fun isCurrentHomeLoad(identity: String?, generation: Long) =
        identity == listenerKey() && generation == homeLoadGeneration.get()

    fun refreshMelodicQuickPicks(
        seedItems: List<ShelfItem> = emptyList(),
        excludeSongIds: Set<String> = emptySet(),
    ) {
        val identity = listenerKey()
        melodicQuickPicksJob?.cancel()
        melodicQuickPicksJob = viewModelScope.launch {
            val expanded = withTimeoutOrNull(14_000L) {
                YtMusicRepository.expandedOfficialQuickPicks(
                    seedItems = seedItems,
                    excludeSongIds = excludeSongIds,
                    targetCount = 28,
                )
            }?.getOrNull().orEmpty()
            if (identity != listenerKey() || expanded.isEmpty()) return@launch
            _melodicQuickPicks.value = expanded
            val currentShowAll = _expandedShowAllShelf.value
            if (currentShowAll != null) {
                val lower = currentShowAll.title.trim().lowercase(Locale.ROOT)
                val isQuickPicks = lower.contains("quick") || lower.contains("selección") ||
                    lower.contains("seleccion") || lower.contains("para empezar") ||
                    lower.contains("song mix")
                if (isQuickPicks) {
                    _expandedShowAllShelf.value = currentShowAll.copy(
                        items = expanded,
                        layout = ShelfLayout.LIST,
                    )
                }
            }
        }
    }

    private suspend fun resolveMelodicListenerArtists(homeShelves: List<HomeShelf>): Pair<List<String>, List<String>> {
        val ids = LinkedHashSet<String>()
        val names = LinkedHashSet<String>()

        fun addSong(song: Song) {
            song.artistId?.takeIf { it.startsWith("UC") }?.let(ids::add)
            song.artists.forEach { ref ->
                ref.browseId?.takeIf { it.startsWith("UC") }?.let(ids::add)
                ref.name.trim().takeIf { it.isNotBlank() }?.let(names::add)
            }
            song.artist.split(",", "&", " feat.", " ft.", ignoreCase = true)
                .firstOrNull()?.trim()?.takeIf { it.isNotBlank() && !it.equals("Unknown artist", ignoreCase = true) }
                ?.let(names::add)
        }

        (_history.value as? UiState.Success)?.data.orEmpty().forEach(::addSong)
        val libraryData = (_library.value as? UiState.Success)?.data
        libraryData?.likedSongs.orEmpty().forEach(::addSong)
        libraryData?.librarySongs.orEmpty().forEach(::addSong)
        libraryData?.shelves.orEmpty()
            .filter { shelf ->
                shelf.title == YtMusicRepository.ARTISTS_SHELF || shelf.title == YtMusicRepository.SUBSCRIPTIONS_SHELF
            }
            .flatMap { it.items }
            .forEach { item ->
                item.browseId?.takeIf { it.startsWith("UC") }?.let(ids::add)
                item.title.trim().takeIf { it.isNotBlank() }?.let(names::add)
            }

        if (ids.size < 4 && _signedIn.value) {
            withTimeoutOrNull(5_000L) { YtMusicRepository.recentHistory() }
                ?.getOrNull().orEmpty()
                .forEach(::addSong)
        }

        homeShelves.forEach { shelf ->
            shelf.items.forEach { item ->
                if (item.isOfficialQuickPickSong()) {
                    item.artistId?.takeIf { it.startsWith("UC") }?.let(ids::add)
                    val primaryName = InnertubeParser.artistFromSubtitle(item.subtitle)
                        .split(",", "&", " feat.", " ft.", ignoreCase = true)
                        .firstOrNull()?.trim()
                    if (!primaryName.isNullOrBlank()) names.add(primaryName)
                }
            }
        }

        return ids.toList() to names.toList()
    }

    fun refreshMelodicTrendingSongs(force: Boolean = false) {
        val identity = listenerKey()
        val todayStr = LocalDate.now().toString()
        if (!force) {
            val cached = readMelodicTrendingCache(getApplication<Application>())
            if (cached != null &&
                cached.first == todayStr &&
                cached.second == identity &&
                cached.third.size >= 25
            ) {
                _melodicTrendingSongs.value = cached.third
                _melodicTrendingLoading.value = false
                return
            }
        }
        val generation = ++melodicTrendingGeneration
        melodicTrendingJob?.cancel()
        _melodicTrendingLoading.value = true
        melodicTrendingJob = viewModelScope.launch {
            try {
                val excludedIds = (home.value as? UiState.Success)?.data.orEmpty()
                    .asSequence()
                    .filter { shelf ->
                        val lower = shelf.title.trim().lowercase(Locale.ROOT)
                        lower.contains("listen again") || lower.contains("vuelve a escucharlo") ||
                            lower.contains("quick picks") || lower.contains("selección rápida")
                    }
                    .flatMap { it.items.asSequence() }
                    .mapNotNull { it.videoId }
                    .toHashSet()
                val applePlaylists = listOf(
                    "us" to "pl.d25f5d1181894928af76c85c967f8f31", // Apple Music Top 100: Global
                    "us" to "pl.f4d106fed2bd41149aaacabb233eb5eb", // Apple Music Today's Hits
                    "us" to "pl.2b0e6e332fdf4b7a91164da3162127b5", // Apple Music New Music Daily
                )
                val appleTracks = coroutineScope {
                    applePlaylists.map { (storefront, playlistId) ->
                        async(Dispatchers.IO) {
                            withTimeoutOrNull(18_000L) {
                                runCatching {
                                    AppleMusicPlaylistClient.fetchPlaylist(
                                        storefront = storefront,
                                        playlistId = playlistId,
                                        maxTracks = 50,
                                    )
                                }.getOrNull()?.tracks.orEmpty()
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                        .distinctBy { "${it.title.trim().lowercase(Locale.ROOT)}:${it.artist.trim().lowercase(Locale.ROOT)}" }
                }
                val trackGate = Semaphore(8)
                val resolved = coroutineScope {
                    appleTracks.take(60).map { track ->
                        async(Dispatchers.IO) {
                            trackGate.withPermit {
                                val song = withTimeoutOrNull(12_000L) {
                                    runCatching { AppleMusicPlaylistRepository.resolveTrack(track) }.getOrNull()
                                } ?: return@withPermit null
                                song.toMelodicPreviewShelfItem(fallbackCoverUrl = track.coverUrl)
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                val expanded = resolved
                    .filter { item ->
                        val id = item.videoId
                        id != null && id !in excludedIds
                    }
                    .distinctBy { it.videoId }
                    .take(40)
                if (generation != melodicTrendingGeneration || identity != listenerKey() || expanded.isEmpty()) return@launch
                _melodicTrendingSongs.value = expanded
                if (expanded.size >= 25) {
                    saveMelodicTrendingCache(getApplication<Application>(), todayStr, identity, expanded)
                }
                val currentShowAll = _expandedShowAllShelf.value
                if (currentShowAll != null) {
                    val lower = currentShowAll.title.trim().lowercase(Locale.ROOT)
                    val isTrending = lower.contains("trending") || lower.contains("tendencia") ||
                        lower.contains("top tunes") || lower.contains("hits") || lower.contains("charts")
                    if (isTrending) {
                        _expandedShowAllShelf.value = currentShowAll.copy(items = expanded, layout = ShelfLayout.CARDS)
                    }
                }
            } finally {
                if (generation == melodicTrendingGeneration) _melodicTrendingLoading.value = false
            }
        }
    }

    fun refreshMelodicRecommendedAlbums(
        homeShelves: List<HomeShelf> = emptyList(),
        excludeBrowseIds: Set<String> = emptySet(),
    ) {
        val identity = listenerKey()
        melodicRecommendedAlbumsJob?.cancel()
        melodicRecommendedAlbumsJob = viewModelScope.launch {
            val (artistIds, _) = resolveMelodicListenerArtists(homeShelves)
            val albums = withTimeoutOrNull(15_000L) {
                YtMusicRepository.recommendedAlbumsForArtists(
                    artistBrowseIds = artistIds,
                    homeShelves = homeShelves,
                    excludeBrowseIds = excludeBrowseIds,
                    targetCount = 24,
                )
            }?.getOrNull().orEmpty()
            if (identity != listenerKey() || albums.isEmpty()) return@launch
            _melodicRecommendedAlbums.value = albums
            val currentShowAll = _expandedShowAllShelf.value
            if (currentShowAll != null) {
                val lower = currentShowAll.title.trim().lowercase(Locale.ROOT)
                val isAlbums = lower.contains("recommended album") ||
                    lower.contains("álbumes recomendados") ||
                    lower.contains("albumes recomendados")
                if (isAlbums) {
                    _expandedShowAllShelf.value = currentShowAll.copy(items = albums, layout = ShelfLayout.CARDS)
                }
            }
        }
    }

    fun refreshMelodicLatestVideos(homeShelves: List<HomeShelf> = emptyList()) {
        val identity = listenerKey()
        melodicLatestVideosJob?.cancel()
        melodicLatestVideosJob = viewModelScope.launch {
            val (artistIds, artistNames) = resolveMelodicListenerArtists(homeShelves)
            val videos = withTimeoutOrNull(15_000L) {
                YtMusicRepository.latestOfficialMusicVideos(
                    artistBrowseIds = artistIds,
                    artistNames = artistNames,
                    homeShelves = homeShelves,
                    targetCount = 16,
                )
            }?.getOrNull().orEmpty()
            if (identity != listenerKey()) return@launch
            _melodicLatestVideos.value = videos
            val currentShowAll = _expandedShowAllShelf.value
            if (currentShowAll != null && videos.isNotEmpty()) {
                val lower = currentShowAll.title.trim().lowercase(Locale.ROOT)
                val isVideos = lower.contains("latest video") || lower.contains("últimos videos") ||
                    lower.contains("ultimos videos") || lower.contains("music video")
                if (isVideos) {
                    _expandedShowAllShelf.value = currentShowAll.copy(items = videos, layout = ShelfLayout.VIDEO)
                }
            }
        }
    }

    private fun Song.toMelodicPreviewShelfItem(fallbackCoverUrl: String? = null): ShelfItem =
        ShelfItem(
            title = title,
            subtitle = artist,
            thumbnailUrl = thumbnailUrl ?: fallbackCoverUrl,
            videoId = videoId,
            browseId = albumId,
            isVideo = false,
            isExplicit = isExplicit == true,
            isOfficialAudio = isOfficialAudio,
            artistId = artistId,
            durationText = durationText,
        )

    private fun canonicalEditorialTitleKey(title: String): String {
        val nfd = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return when (nfd) {
            "today s hits", "todays hits", "exitos de hoy" -> "flagship_todays_hits"
            "new music daily", "lo nuevo de hoy" -> "flagship_new_music_daily"
            else -> nfd
        }
    }

    private fun melodicFlagshipTermsForGenre(genre: UserGenre, isSpanish: Boolean): List<String> = when (genre) {
        UserGenre.HIPHOP -> listOf("Rap Life", "Trap Kingz", "The Plug", "Hip-Hop Hits", "Bars", "No Cap", "808s")
        UserGenre.URBANO -> listOf("¡Dale Play!", "Dale Reggaetón", "Fuego", "La Fórmula", "Perreo", "Puro Reggaetón", "Urbano Latino", "Vibras")
        UserGenre.RNB -> listOf("R&B Now", "Mood.", "After Hours", "Brown Sugar", "Vibe Check", "Slow Jams")
        UserGenre.POP -> listOf("A-List Pop", "Future Hits", "Superbloom", "Pop Hits", "Pop Latino")
        UserGenre.LATIN_POP -> listOf("Pop Latino", "¡Dale Play!", "Baladas Pop", "Vibras", "Éxitos Latinos")
        UserGenre.REGIONAL_POPULAR -> listOf("La Oficial", "Corridos Tumbados", "Música Mexicana", "Puro Corrido", "Música Popular", "Éxitos de Cantina")
        UserGenre.CUMBIA -> listOf("Cumbia colombiana", "Fiesta Tropical", "Pura Cumbia", "¡Dale Play!")
        UserGenre.SALSA -> listOf("Salsa clásica", "Salsa sensual", "Salsa Dura", "¡Dale Play!")
        UserGenre.VALLENATO -> listOf("Vallenato clásico", "Vallenato de oro", "Parranda Vallenata")
        UserGenre.BOLERO_BALADA -> listOf("Boleros del recuerdo", "Baladas románticas", "Clásicos románticos")
        UserGenre.ROCK_EN_ESPANOL -> listOf("Rock en español", "Rock en tu idioma", "Rock latino", "Alternativo latino")
        UserGenre.INDIE_ROCK -> listOf("Alt CTRL", "Indie Anthems", "New in Alternative", "New in Rock", "Breaking Alternative")
        UserGenre.ELECTRONIC -> listOf("danceXL", "Club Room", "New in Dance", "House Nation", "Electronic Hits")
        UserGenre.LATIN -> listOf("¡Dale Play!", "Fuego", "Vibras", "Dale Reggaetón", "Fiesta Latina")
        UserGenre.DEFAULT -> if (isSpanish) {
            listOf("¡Dale Play!", "Dale Reggaetón", "Rap Life", "R&B Now", "A-List Pop", "Fuego")
        } else {
            listOf("Rap Life", "R&B Now", "A-List Pop", "¡Dale Play!", "Alt CTRL", "danceXL")
        }
    }

    private fun isValidMelodicFlagshipPlaylist(
        item: AppleMusicEditorialItem,
        allowDecadeClassics: Boolean,
    ): Boolean {
        if (item.kind != EditorialItemKind.PLAYLIST) return false
        if (!AppleMusicEditorialRepository.isValidArtworkUrl(item.thumbnailUrl)) return false
        if (AppleMusicEditorialRepository.isFitnessItem(item) || AppleMusicEditorialRepository.isHolidayItem(item)) {
            return false
        }
        if (!PlaylistsForYouRepository.isStrictlyValidAppleMusicPlaylist(
                title = item.title,
                subtitle = item.subtitle,
                idOrBrowseId = item.id,
                thumbnailUrl = item.thumbnailUrl,
                userRealArtists = emptyList(),
                curatorName = item.subtitle,
            )
        ) {
            return false
        }
        val combined = "${item.title} ${item.subtitle}".lowercase(Locale.ROOT)
        val excludedNoise = listOf(
            "top 100", "top 25", "city chart", "spatial audio", "audio espacial",
            "driving", "para manejar", "roadhouse", "sleep", "dormir",
            "study", "estudiar", "focus", "concentra", "replay", "dj mix",
            "mix vol", "radio", "setlist", "deep cuts", "commentary",
            "comentario", "track by track", "videoclip", "blues",
        )
        if (excludedNoise.any { combined.contains(it) }) return false
        if (!allowDecadeClassics) {
            val decadeRegex = Regex(
                """\b(19\d0s?|20[01]\d|(?:é|e)xitos de (?:19|20[01])\d|hits of (?:19|20[01])\d|'[789]0s)\b""",
                RegexOption.IGNORE_CASE,
            )
            if (decadeRegex.containsMatchIn(item.title)) return false
        }
        return true
    }

    private suspend fun resolveMelodicUserGenres(homeShelves: List<HomeShelf>): List<UserGenre> {
        val baseArtists = UserArtistPoolResolver.resolveUserRealArtists(
            historyState = _history.value,
            libraryState = _library.value,
            savedCollections = emptyMap(),
            topPicks = null,
            homeShelves = homeShelves,
        )
        val extraHistoryArtists = if (_signedIn.value && _history.value !is UiState.Success) {
            withTimeoutOrNull(4_000L) { YtMusicRepository.recentHistory() }
                ?.getOrNull()
                .orEmpty()
                .mapNotNull { it.artist.takeIf(String::isNotBlank) }
        } else {
            emptyList()
        }
        val orderedArtists = (extraHistoryArtists + baseArtists).distinct()
        val keywords = UserArtistPoolResolver.resolveUserGenreKeywords(
            historyState = _history.value,
            libraryState = _library.value,
            homeShelves = homeShelves,
        )
        val scores = mutableMapOf<UserGenre, Int>()
        orderedArtists.forEachIndexed { idx, rawArtist ->
            val weight = maxOf(1, 10 - idx / 3)
            val direct = UserGenre.fromArtist(rawArtist)
            if (direct != null && direct != UserGenre.DEFAULT) {
                scores[direct] = (scores[direct] ?: 0) + weight
            } else {
                rawArtist.split(Regex("\\s*(?:,|&|\\bft\\.?|\\bfeat\\.?|/)\\s*", RegexOption.IGNORE_CASE))
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { part ->
                        val g = UserGenre.fromArtist(part)
                        if (g != null && g != UserGenre.DEFAULT) {
                            scores[g] = (scores[g] ?: 0) + weight
                        }
                    }
            }
        }
        keywords.forEach { kw ->
            val g = UserGenre.detectGenreFromKeyword(kw)
            if (g != null && g != UserGenre.DEFAULT) {
                scores[g] = (scores[g] ?: 0) + 1
            }
        }
        return scores.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(3)
            .ifEmpty { listOf(UserGenre.DEFAULT) }
    }

    private suspend fun resolveApplePlaylistPreviewTracks(
        applePlaylist: AppleMusicPlaylist,
        targetCount: Int = 5,
        trackGate: Semaphore,
    ): List<ShelfItem> = coroutineScope {
        val candidateTracks = applePlaylist.tracks.take(15)
        if (candidateTracks.isEmpty()) return@coroutineScope emptyList()

        val initialBatch = candidateTracks.take(targetCount)
        val initialResolved = initialBatch.map { track ->
            async(Dispatchers.IO) {
                trackGate.withPermit {
                    val song = withTimeoutOrNull(10_000L) {
                        runCatching { AppleMusicPlaylistRepository.resolveTrack(track) }.getOrNull()
                    } ?: return@withPermit null
                    song.toMelodicPreviewShelfItem(fallbackCoverUrl = track.coverUrl)
                }
            }
        }.awaitAll().filterNotNull()

        val seenVideoIds = LinkedHashSet<String>()
        val result = ArrayList<ShelfItem>(targetCount)
        initialResolved.forEach { item ->
            val key = item.videoId ?: "${item.title}:${item.subtitle}"
            if (seenVideoIds.add(key)) result.add(item)
        }

        if (result.size < targetCount && candidateTracks.size > targetCount) {
            val extraResolved = candidateTracks.drop(targetCount).map { track ->
                async(Dispatchers.IO) {
                    trackGate.withPermit {
                        val song = withTimeoutOrNull(10_000L) {
                            runCatching { AppleMusicPlaylistRepository.resolveTrack(track) }.getOrNull()
                        } ?: return@withPermit null
                        song.toMelodicPreviewShelfItem(fallbackCoverUrl = track.coverUrl)
                    }
                }
            }.awaitAll().filterNotNull()

            for (item in extraResolved) {
                val key = item.videoId ?: "${item.title}:${item.subtitle}"
                if (seenVideoIds.add(key)) {
                    result.add(item)
                    if (result.size >= targetCount) break
                }
            }
        }
        result.take(targetCount)
    }

    private suspend fun resolveMelodicFeaturedCandidate(
        item: AppleMusicEditorialItem,
        playlistGate: Semaphore,
        trackGate: Semaphore,
    ): MelodicFeaturedPlaylistCard? {
        val art = item.thumbnailUrl ?: return null
        val browseId = "$APPLE_MUSIC_PAGE_PREFIX${item.storefront}:${item.id}"
        val cachedEntry = applePlaylistCache[browseId]
        if (cachedEntry != null && cachedEntry.songs.size >= 5) {
            return MelodicFeaturedPlaylistCard(
                browseId = browseId,
                title = cachedEntry.name.ifBlank { item.title },
                subtitle = cachedEntry.curator.ifBlank { item.subtitle }.ifBlank { "Apple Music" },
                artworkUrl = cachedEntry.coverUrl ?: art,
                tracks = cachedEntry.songs.take(5).map { it.toMelodicPreviewShelfItem() },
            )
        }

        val applePlaylist = playlistGate.withPermit {
            withTimeoutOrNull(12_000L) {
                runCatching {
                    AppleMusicPlaylistClient.fetchPlaylist(
                        storefront = item.storefront,
                        playlistId = item.id,
                        maxTracks = 15,
                    )
                }.getOrNull()
            }
        } ?: return null

        val curator = applePlaylist.curator.ifBlank { item.subtitle }.ifBlank { "Apple Music" }
        val coverUrl = applePlaylist.coverUrl ?: art
        PlaylistMotionStore.setEntry(
            playlistIdOrBrowseId = browseId,
            motionVideoUrl = applePlaylist.motionVideoUrl,
            coverUrl = coverUrl,
            applePlaylistId = item.id,
            storefront = item.storefront,
            description = applePlaylist.description,
            author = curator,
        )
        PlaylistMotionStore.setEntry(
            playlistIdOrBrowseId = item.id,
            motionVideoUrl = applePlaylist.motionVideoUrl,
            coverUrl = coverUrl,
            applePlaylistId = item.id,
            storefront = item.storefront,
            description = applePlaylist.description,
            author = curator,
        )

        val previewTracks = resolveApplePlaylistPreviewTracks(
            applePlaylist = applePlaylist,
            targetCount = 5,
            trackGate = trackGate,
        )
        return MelodicFeaturedPlaylistCard(
            browseId = browseId,
            title = applePlaylist.name.ifBlank { item.title },
            subtitle = curator,
            artworkUrl = coverUrl,
            tracks = previewTracks,
        )
    }

    fun loadArtistAboutPhoto(artistBrowseId: String, artistName: String, catalogueTitles: List<String>, fallbackUrl: String?) {
        if (artistBrowseId.isBlank() || artistName.isBlank() || catalogueTitles.isEmpty() ||
            !artistAboutPhotoLoads.add(artistBrowseId)
        ) return
        viewModelScope.launch(Dispatchers.IO) {
            val photo = AppleArtistPhotos.photoFor(artistName) { catalogueTitles }
            val selectedPhoto = photo?.let { url ->
                if ("mzstatic.com/image/thumb/" in url &&
                    ("Features" in url || "AMCArtistImages" in url)
                ) {
                    url.substringBeforeLast('/') + "/800x1000cc.jpg"
                } else {
                    null
                }
            } ?: ArtistFacts.formatArtistPortraitUrl(fallbackUrl, width = 1080, height = 1080)
                ?.replace(Regex("=w\\d+-h\\d+[^?&]*"), "=w1080-h1080-l90-rj")
            if (!selectedPhoto.isNullOrBlank()) {
                _artistAboutPhotos.update { it + (artistBrowseId to selectedPhoto) }
            }
        }
    }

    fun loadArtistAppleMusicPlaylists(artistBrowseId: String, artistName: String) {
        val name = artistName.trim()
        if (artistBrowseId.isBlank() || name.isBlank() || !artistAppleMusicPlaylistLoads.add(artistBrowseId)) return
        artistAppleMusicPlaylistJobs[artistBrowseId] = viewModelScope.launch {
            val storefront = AppleMusicEditorialRepository.defaultStorefront()
            val artistPage = withTimeoutOrNull(12_000L) {
                YtMusicRepository.artistLanding(artistBrowseId).getOrNull()
            }
            val catalogue = artistPage?.let { loaded ->
                (loaded.songs.map { it.title } + loaded.sections.flatMap { shelf -> shelf.items.map { it.title } })
                    .filter(String::isNotBlank).distinct()
            }.orEmpty()
            val profilePlaylists = if (catalogue.isNotEmpty()) {
                AppleArtistArtRepository.playlistsFor(artistBrowseId, name) { catalogue }
            } else emptyList()
            val terms = listOf(
                "$name Essentials",
                "$name Video Essentials",
                "$name Vídeos imprescindibles",
                "$name Deep Cuts",
                "Inspired by $name",
                "$name Love Songs",
                "Escritas por $name",
                name,
            )
            val results = if (profilePlaylists.isEmpty()) {
                coroutineScope {
                    terms.map { query ->
                        async(Dispatchers.IO) {
                            withTimeoutOrNull(9_000L) {
                                runCatching {
                                    AppleMusicEditorialRepository.searchPlaylists(
                                        query = query,
                                        limit = 20,
                                        storefront = storefront,
                                    )
                                }.getOrDefault(emptyList())
                            }.orEmpty()
                        }
                    }.awaitAll().flatten()
                }
            } else emptyList()
            val artistKey = canonicalEditorialTitleKey(name)
            val searchedItems = results.asSequence()
                .filter { item ->
                    item.kind == EditorialItemKind.PLAYLIST &&
                        AppleMusicEditorialRepository.isValidArtworkUrl(item.thumbnailUrl) &&
                        !AppleMusicEditorialRepository.isFitnessItem(item) &&
                        !AppleMusicEditorialRepository.isHolidayItem(item) &&
                        canonicalEditorialTitleKey(item.title).contains(artistKey)
                }
                .distinctBy { it.id }
                .map { item ->
                    ShelfItem(
                        title = item.title,
                        subtitle = "Playlist • Apple Music",
                        thumbnailUrl = item.thumbnailUrl,
                        videoId = null,
                        browseId = "apple:playlist:${item.storefront}:${item.id}",
                    )
                }
                .toList()
            val profileItems = profilePlaylists.map { item ->
                ShelfItem(
                    title = item.title,
                    subtitle = "Playlist • Apple Music${item.curator.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty()}",
                    thumbnailUrl = item.artworkUrl,
                    videoId = null,
                    browseId = "apple:playlist:${item.storefront}:${item.id}",
                )
            }
            val editorial = if (profileItems.isNotEmpty()) profileItems else searchedItems
            _artistAppleMusicPlaylists.update { it + (artistBrowseId to editorial) }
            artistAppleMusicPlaylistJobs.remove(artistBrowseId)
        }
    }

    fun refreshMelodicFeaturedPlaylists(homeShelves: List<HomeShelf> = emptyList()) {
        val identity = listenerKey()
        val todayStr = LocalDate.now().toString()
        val cachedFeatured = readMelodicFeaturedCache(getApplication<Application>())
        if (cachedFeatured != null &&
            cachedFeatured.first == todayStr &&
            cachedFeatured.second == identity &&
            cachedFeatured.third.size >= 5 &&
            cachedFeatured.third.all { it.tracks.size >= 5 }
        ) {
            _melodicFeaturedPlaylists.value = cachedFeatured.third
            return
        }
        melodicFeaturedJob?.cancel()
        melodicFeaturedJob = viewModelScope.launch {
            val topGenres = resolveMelodicUserGenres(homeShelves)
            val allowDecadeClassics = UserGenre.BOLERO_BALADA in topGenres || UserGenre.ROCK_EN_ESPANOL in topGenres
            val storefront = AppleMusicEditorialRepository.defaultStorefront()
            val isSpanish = Locale.getDefault().language == "es"

            val universalTerms = if (isSpanish) {
                listOf("Éxitos de hoy", "Lo nuevo de hoy", "Today's Hits", "New Music Daily", "A-List Pop")
            } else {
                listOf("Today's Hits", "New Music Daily", "A-List Pop", "Superbloom", "Future Hits")
            }

            val perGenreTerms = topGenres.map { melodicFlagshipTermsForGenre(it, isSpanish) }
            val interleavedTasteTerms = LinkedHashSet<String>()
            val maxPerGenre = perGenreTerms.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxPerGenre) {
                for (terms in perGenreTerms) {
                    terms.getOrNull(i)?.let(interleavedTasteTerms::add)
                    if (interleavedTasteTerms.size >= 10) break
                }
                if (interleavedTasteTerms.size >= 10) break
            }
            val tasteTerms = interleavedTasteTerms.toList()

            val searchGate = Semaphore(4)
            suspend fun searchTermBatch(terms: List<String>): List<AppleMusicEditorialItem> = coroutineScope {
                terms.map { term ->
                    async(Dispatchers.IO) {
                        val hits = searchGate.withPermit {
                            withTimeoutOrNull(8_000L) {
                                runCatching {
                                    AppleMusicEditorialRepository.searchPlaylists(
                                        query = term,
                                        limit = 4,
                                        storefront = storefront,
                                        excludeFitness = true,
                                    )
                                }.getOrDefault(emptyList())
                            }.orEmpty()
                        }
                        val normTerm = canonicalEditorialTitleKey(term)
                        hits.filter { isValidMelodicFlagshipPlaylist(it, allowDecadeClassics) }
                            .sortedByDescending { candidate ->
                                val candKey = canonicalEditorialTitleKey(candidate.title)
                                when {
                                    candKey == normTerm -> 3
                                    candKey.contains(normTerm) || normTerm.contains(candKey) -> 2
                                    else -> 1
                                }
                            }
                            .take(2)
                    }
                }.awaitAll().flatten()
            }

            val (universalRaw, tasteRaw) = coroutineScope {
                val uDef = async { searchTermBatch(universalTerms) }
                val tDef = async { searchTermBatch(tasteTerms) }
                uDef.await() to tDef.await()
            }

            val seenIds = HashSet<String>()
            val seenTitleKeys = HashSet<String>()
            fun collectDistinct(source: List<AppleMusicEditorialItem>): List<AppleMusicEditorialItem> =
                buildList {
                    source.forEach { item ->
                        val titleKey = canonicalEditorialTitleKey(item.title)
                        if (seenIds.add(item.id) && seenTitleKeys.add(titleKey)) {
                            add(item)
                        }
                    }
                }

            var universalPool = collectDistinct(universalRaw)
            var tastePool = collectDistinct(tasteRaw)

            if (universalPool.isEmpty() && tastePool.isEmpty()) {
                val feed = AppleMusicEditorialRepository.editorialFeedFlow.value.takeIf {
                    it.updatedPlaylists.isNotEmpty() || it.heroItems.isNotEmpty()
                } ?: withTimeoutOrNull(10_000L) {
                    AppleMusicEditorialRepository.getEditorialFeed()
                }
                if (feed != null) {
                    universalPool = collectDistinct(
                        (feed.updatedPlaylists + feed.heroItems)
                            .filter { isValidMelodicFlagshipPlaylist(it, allowDecadeClassics) },
                    )
                }
            }

            if ((universalPool.isEmpty() && tastePool.isEmpty()) || identity != listenerKey()) return@launch

            val epochDay = LocalDate.now().toEpochDay()
            fun rotateDaily(pool: List<AppleMusicEditorialItem>, salt: Long, countHint: Int): List<AppleMusicEditorialItem> {
                if (pool.isEmpty()) return emptyList()
                val sorted = pool.sortedBy { it.id }
                val yesterdayIds = if (sorted.size >= countHint * 2) {
                    sorted.shuffled(java.util.Random((epochDay - 1L) + salt))
                        .take(countHint)
                        .mapTo(HashSet()) { it.id }
                } else {
                    emptySet()
                }
                val todayShuffled = sorted.shuffled(java.util.Random(epochDay + salt))
                val fresh = todayShuffled.filterNot { it.id in yesterdayIds }
                val reused = todayShuffled.filter { it.id in yesterdayIds }
                return fresh + reused
            }

            val rotatedUniversal = rotateDaily(universalPool, salt = 0L, countHint = 2)
            val rotatedTaste = rotateDaily(tastePool, salt = 31L, countHint = 4)

            val universalDesired = if (rotatedTaste.size >= 4) 1 else 2
            val primaryFive = ArrayList<AppleMusicEditorialItem>(5)
            primaryFive.addAll(rotatedUniversal.take(universalDesired))
            primaryFive.addAll(rotatedTaste.take(5 - primaryFive.size))
            if (primaryFive.size < 5) {
                (rotatedUniversal.drop(universalDesired) + rotatedTaste).forEach { candidate ->
                    if (primaryFive.size < 5 && primaryFive.none { it.id == candidate.id }) {
                        primaryFive.add(candidate)
                    }
                }
            }
            if (primaryFive.isEmpty() || identity != listenerKey()) return@launch

            val backups = (rotatedTaste + rotatedUniversal)
                .filter { cand -> primaryFive.none { it.id == cand.id } }
                .distinctBy { it.id }
                .take(5)
            val orderedCandidates = primaryFive + backups

            val initialCards = primaryFive.mapNotNull { item ->
                val art = item.thumbnailUrl ?: return@mapNotNull null
                val browseId = "$APPLE_MUSIC_PAGE_PREFIX${item.storefront}:${item.id}"
                val cachedEntry = applePlaylistCache[browseId]
                val cachedTracks = cachedEntry?.songs
                    .orEmpty()
                    .take(5)
                    .map { it.toMelodicPreviewShelfItem() }
                MelodicFeaturedPlaylistCard(
                    browseId = browseId,
                    title = cachedEntry?.name?.ifBlank { item.title } ?: item.title,
                    subtitle = cachedEntry?.curator?.ifBlank { item.subtitle } ?: item.subtitle.ifBlank { "Apple Music" },
                    artworkUrl = cachedEntry?.coverUrl ?: art,
                    tracks = cachedTracks,
                )
            }
            if (initialCards.isEmpty() || identity != listenerKey()) return@launch
            _melodicFeaturedPlaylists.value = initialCards

            val playlistGate = Semaphore(4)
            val trackGate = Semaphore(8)
            val primaryResolved = coroutineScope {
                primaryFive.map { item ->
                    async(Dispatchers.IO) {
                        resolveMelodicFeaturedCandidate(item, playlistGate, trackGate)
                    }
                }.awaitAll().filterNotNull()
            }

            val fullCards = ArrayList<MelodicFeaturedPlaylistCard>(5)
            val partialCards = ArrayList<MelodicFeaturedPlaylistCard>(5)
            primaryResolved.forEach { card ->
                if (card.tracks.size >= 5) fullCards.add(card) else partialCards.add(card)
            }

            if (fullCards.size < 5 && orderedCandidates.size > 5) {
                val backupResolved = coroutineScope {
                    orderedCandidates.drop(5).map { item ->
                        async(Dispatchers.IO) {
                            resolveMelodicFeaturedCandidate(item, playlistGate, trackGate)
                        }
                    }.awaitAll().filterNotNull()
                }
                backupResolved.forEach { card ->
                    if (card.tracks.size >= 5) {
                        if (fullCards.size < 5) fullCards.add(card)
                    } else {
                        partialCards.add(card)
                    }
                }
            }

            val finalCards = if (fullCards.size >= 5) {
                fullCards.take(5)
            } else {
                (fullCards + partialCards.sortedByDescending { it.tracks.size }).take(5)
            }

            if (identity == listenerKey() && finalCards.isNotEmpty()) {
                _melodicFeaturedPlaylists.value = finalCards
                if (finalCards.size >= 5 && finalCards.all { it.tracks.size >= 5 }) {
                    saveMelodicFeaturedCache(getApplication<Application>(), todayStr, identity, finalCards)
                }
            }
        }
    }

    private fun hydrateMelodicCachesFromDisk(context: android.content.Context) {
        val identity = listenerKey()
        if (_melodicTrendingSongs.value.isEmpty()) {
            val cached = readMelodicTrendingCache(context)
            if (cached != null && cached.second == identity && cached.third.size >= 25) {
                _melodicTrendingSongs.value = cached.third
            }
        }
        if (_melodicFeaturedPlaylists.value.isEmpty()) {
            val cached = readMelodicFeaturedCache(context)
            if (cached != null &&
                cached.second == identity &&
                cached.third.size >= 5 &&
                cached.third.all { it.tracks.size >= 5 }
            ) {
                _melodicFeaturedPlaylists.value = cached.third
            }
        }
    }

    private fun readMelodicTrendingCache(context: android.content.Context): Triple<String, String?, List<ShelfItem>>? =
        runCatching {
            val file = File(context.filesDir, "melodic_trending_cache.json")
            if (!file.exists()) return@runCatching null
            val root = org.json.JSONObject(file.readText())
            val date = root.optString("date")
            val listener = root.optString("listener").ifEmpty { null }
            val arr = root.optJSONArray("items") ?: return@runCatching null
            val list = ArrayList<ShelfItem>(arr.length())
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.toShelfItemOrNull()?.let(list::add)
            }
            Triple(date, listener, list)
        }.getOrNull()

    private fun saveMelodicTrendingCache(
        context: android.content.Context,
        date: String,
        identity: String?,
        items: List<ShelfItem>,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val arr = org.json.JSONArray()
                items.forEach { arr.put(it.toJsonObject()) }
                val root = org.json.JSONObject().apply {
                    put("date", date)
                    put("listener", identity ?: "")
                    put("items", arr)
                }
                File(context.filesDir, "melodic_trending_cache.json").writeText(root.toString())
            }
        }
    }

    private fun readMelodicFeaturedCache(context: android.content.Context): Triple<String, String?, List<MelodicFeaturedPlaylistCard>>? =
        runCatching {
            val file = File(context.filesDir, "melodic_featured_cache.json")
            if (!file.exists()) return@runCatching null
            val root = org.json.JSONObject(file.readText())
            val date = root.optString("date")
            val listener = root.optString("listener").ifEmpty { null }
            val arr = root.optJSONArray("cards") ?: return@runCatching null
            val cards = ArrayList<MelodicFeaturedPlaylistCard>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tracksArr = obj.optJSONArray("tracks") ?: org.json.JSONArray()
                val tracks = ArrayList<ShelfItem>(tracksArr.length())
                for (j in 0 until tracksArr.length()) {
                    tracksArr.optJSONObject(j)?.toShelfItemOrNull()?.let(tracks::add)
                }
                cards += MelodicFeaturedPlaylistCard(
                    browseId = obj.optString("browseId"),
                    title = obj.optString("title"),
                    subtitle = obj.optString("subtitle"),
                    artworkUrl = obj.optString("artworkUrl"),
                    tracks = tracks,
                )
            }
            Triple(date, listener, cards)
        }.getOrNull()

    private fun saveMelodicFeaturedCache(
        context: android.content.Context,
        date: String,
        identity: String?,
        cards: List<MelodicFeaturedPlaylistCard>,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val arr = org.json.JSONArray()
                cards.forEach { card ->
                    val tracksArr = org.json.JSONArray()
                    card.tracks.forEach { tracksArr.put(it.toJsonObject()) }
                    arr.put(
                        org.json.JSONObject().apply {
                            put("browseId", card.browseId)
                            put("title", card.title)
                            put("subtitle", card.subtitle)
                            put("artworkUrl", card.artworkUrl)
                            put("tracks", tracksArr)
                        },
                    )
                }
                val root = org.json.JSONObject().apply {
                    put("date", date)
                    put("listener", identity ?: "")
                    put("cards", arr)
                }
                File(context.filesDir, "melodic_featured_cache.json").writeText(root.toString())
            }
        }
    }

    private fun ShelfItem.toJsonObject(): org.json.JSONObject =
        org.json.JSONObject().apply {
            put("title", title)
            put("subtitle", subtitle)
            put("thumbnailUrl", thumbnailUrl ?: org.json.JSONObject.NULL)
            put("videoId", videoId ?: org.json.JSONObject.NULL)
            put("browseId", browseId ?: org.json.JSONObject.NULL)
            put("isVideo", isVideo)
            put("isExplicit", isExplicit)
            put("artistId", artistId ?: org.json.JSONObject.NULL)
            put("isAlbum", isAlbum)
            put("durationText", durationText ?: org.json.JSONObject.NULL)
        }

    private fun org.json.JSONObject.toShelfItemOrNull(): ShelfItem? {
        val t = optString("title").takeIf { it.isNotBlank() } ?: return null
        return ShelfItem(
            title = t,
            subtitle = optString("subtitle"),
            thumbnailUrl = optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
            videoId = optString("videoId").takeIf { it.isNotBlank() && it != "null" },
            browseId = optString("browseId").takeIf { it.isNotBlank() && it != "null" },
            isVideo = optBoolean("isVideo", false),
            isExplicit = optBoolean("isExplicit", false),
            artistId = optString("artistId").takeIf { it.isNotBlank() && it != "null" },
            isAlbum = optBoolean("isAlbum", false),
            durationText = optString("durationText").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    fun refreshMelodicCommunityPlaylists(homeShelves: List<HomeShelf> = emptyList()) {
        val identity = listenerKey()
        melodicCommunityJob?.cancel()
        melodicCommunityJob = viewModelScope.launch {
            val rawPlaylists = withTimeoutOrNull(14_000L) {
                YtMusicRepository.communityPlaylists(homeShelves = homeShelves, targetCount = 10)
            }?.getOrNull().orEmpty()
            if (rawPlaylists.isEmpty() || identity != listenerKey()) return@launch

            val candidateCards = rawPlaylists.mapNotNull { item ->
                val browseId = item.browseId ?: return@mapNotNull null
                val art = item.thumbnailUrl ?: return@mapNotNull null
                MelodicFeaturedPlaylistCard(
                    browseId = browseId,
                    title = item.title,
                    subtitle = item.subtitle.ifBlank { "YouTube Music" },
                    artworkUrl = art,
                    tracks = emptyList(),
                )
            }
            if (candidateCards.isEmpty() || identity != listenerKey()) return@launch
            _melodicCommunityPlaylists.value = candidateCards.take(5)

            val gate = Semaphore(4)
            suspend fun resolveCommunityBatch(batch: List<MelodicFeaturedPlaylistCard>): List<MelodicFeaturedPlaylistCard> =
                coroutineScope {
                    batch.map { card ->
                        async(Dispatchers.IO) {
                            val songs = gate.withPermit {
                                withTimeoutOrNull(10_000L) {
                                    YtMusicRepository.browseSongs(card.browseId).getOrNull()?.songs
                                }.orEmpty()
                            }
                            val firstFive = songs
                                .filter { !it.isVideo && !it.thumbnailUrl.isNullOrBlank() }
                                .distinctBy { it.videoId }
                                .take(5)
                                .map { it.toMelodicPreviewShelfItem() }
                            card.copy(tracks = firstFive)
                        }
                    }.awaitAll()
                }

            val primaryResolved = resolveCommunityBatch(candidateCards.take(5))
            val fullCards = ArrayList<MelodicFeaturedPlaylistCard>(5)
            val partialCards = ArrayList<MelodicFeaturedPlaylistCard>(5)
            primaryResolved.forEach { card ->
                if (card.tracks.size >= 5) fullCards.add(card) else partialCards.add(card)
            }

            if (fullCards.size < 5 && candidateCards.size > 5) {
                val backupResolved = resolveCommunityBatch(candidateCards.drop(5))
                backupResolved.forEach { card ->
                    if (card.tracks.size >= 5) {
                        if (fullCards.size < 5) fullCards.add(card)
                    } else {
                        partialCards.add(card)
                    }
                }
            }

            val finalCards = if (fullCards.size >= 5) {
                fullCards.take(5)
            } else {
                (fullCards + partialCards.sortedByDescending { it.tracks.size }).take(5)
            }

            if (identity == listenerKey() && finalCards.isNotEmpty()) {
                _melodicCommunityPlaylists.value = finalCards
            }
        }
    }

    fun toggleFeaturedPlaylistLibrary(card: MelodicFeaturedPlaylistCard) {
        val browseId = card.browseId
        if (browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX)) {
            val raw = browseId.removePrefix(APPLE_MUSIC_PAGE_PREFIX)
            val storefront = PlaylistMotionStore.getStorefront(browseId)
                ?: if (raw.contains(":")) raw.substringBefore(":") else "us"
            val appleId = PlaylistMotionStore.getApplePlaylistId(browseId)
                ?: if (raw.contains(":")) raw.substringAfter(":") else raw
            val currentKeys = melodicSavedPlaylistKeys.value
            val currentlySaved = browseId in currentKeys || appleId in currentKeys
            val target = !currentlySaved

            _melodicSavedOverrides.value = _melodicSavedOverrides.value +
                (browseId to target) + (appleId to target)

            if (target) {
                val curator = PlaylistMotionStore.getAuthor(browseId)
                    ?: PlaylistMotionStore.getAuthor(appleId)
                    ?: card.subtitle.ifBlank { "Apple Music" }
                val motionUrl = PlaylistMotionStore.getMotionVideoUrl(browseId)
                val coverUrl = PlaylistMotionStore.getCoverUrl(browseId) ?: card.artworkUrl
                val description = PlaylistMotionStore.getDescription(browseId)

                PlaylistMotionStore.setEntry(
                    playlistIdOrBrowseId = browseId,
                    motionVideoUrl = motionUrl,
                    coverUrl = coverUrl,
                    applePlaylistId = appleId,
                    storefront = storefront,
                    description = description,
                    author = curator,
                )
                PlaylistMotionStore.setEntry(
                    playlistIdOrBrowseId = appleId,
                    motionVideoUrl = motionUrl,
                    coverUrl = coverUrl,
                    applePlaylistId = appleId,
                    storefront = storefront,
                    description = description,
                    author = curator,
                )

                val cachedSongs = applePlaylistCache[browseId]?.songs.orEmpty()
                val seedSongs = if (cachedSongs.isNotEmpty()) {
                    cachedSongs
                } else {
                    card.tracks.mapNotNull { t ->
                        val vid = t.videoId ?: return@mapNotNull null
                        Song(
                            videoId = vid,
                            title = t.title,
                            artist = t.subtitle,
                            thumbnailUrl = t.thumbnailUrl,
                            durationText = t.durationText,
                            artistId = t.artistId,
                            albumId = t.browseId,
                            isExplicit = t.isExplicit,
                            isOfficialAudio = t.isOfficialAudio,
                        )
                    }
                }
                if (seedSongs.isNotEmpty()) {
                    applePlaylistLatestSongs[appleId] = seedSongs
                }

                createPlaylistWithVideoIds(
                    title = card.title,
                    privacy = PlaylistPrivacy.PRIVATE,
                    videoIds = seedSongs.map { it.videoId },
                    songs = seedSongs,
                    motionVideoUrl = motionUrl,
                    coverUrl = coverUrl,
                    applePlaylistId = appleId,
                    storefront = storefront,
                    description = description,
                    author = curator,
                ) { createdBrowseId, _, _ ->
                    applePlaylistLatestSongs[appleId]?.let { latest ->
                        syncSavedApplePlaylistTracks(appleId, latest)
                    }
                    createdBrowseId?.let { cId ->
                        com.music.bitchord.data.LibraryRecentsStore.recordAdded(
                            ids = listOf(browseId, appleId, cId),
                            title = card.title,
                        )
                        PlaylistMotionStore.setEntry(
                            playlistIdOrBrowseId = cId,
                            motionVideoUrl = motionUrl,
                            coverUrl = coverUrl,
                            applePlaylistId = appleId,
                            storefront = storefront,
                            description = description,
                            author = curator,
                        )
                    }
                    viewModelScope.launch(Dispatchers.Main) {
                        android.widget.Toast.makeText(getApplication(), R.string.playlist_added_to_library, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }

                if (cachedSongs.isEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val applePlaylist = runCatching {
                            AppleMusicPlaylistClient.fetchPlaylist(storefront, appleId)
                        }.getOrNull() ?: return@launch
                        val (matchedSongs, _) = runCatching {
                            AppleMusicPlaylistRepository.resolveAndMatchTracksProgressive(
                                tracks = applePlaylist.tracks,
                                initialBatchSize = 20,
                                concurrency = 8,
                                onInitialBatchReady = { batch ->
                                    if (batch.isNotEmpty()) {
                                        syncSavedApplePlaylistTracks(appleId, batch)
                                    }
                                },
                                onProgressiveUpdate = { latest ->
                                    if (latest.isNotEmpty()) {
                                        syncSavedApplePlaylistTracks(appleId, latest)
                                    }
                                },
                            )
                        }.getOrDefault(emptyList<Song>() to emptyList())
                        if (matchedSongs.isNotEmpty()) {
                            syncSavedApplePlaylistTracks(appleId, matchedSongs, complete = true)
                        }
                    }
                }
            } else {
                val local = LocalPlaylistStore.playlists.value.firstOrNull { it.applePlaylistId == appleId }
                if (local != null) {
                    LocalPlaylistStore.deletePlaylist(local.id)
                }
                val remote = _playlists.value.firstOrNull {
                    PlaylistMotionStore.getApplePlaylistId(it.browseId) == appleId ||
                        PlaylistMotionStore.getApplePlaylistId(it.playlistId) == appleId
                }
                com.music.bitchord.data.LibraryRecentsStore.remove(
                    ids = listOfNotNull(browseId, appleId, local?.browseId, local?.id, remote?.browseId, remote?.playlistId),
                    title = card.title,
                )
                if (remote != null) {
                    deletePlaylist(remote)
                }
                viewModelScope.launch(Dispatchers.Main) {
                    android.widget.Toast.makeText(getApplication(), R.string.playlist_removed_from_library, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            return
        }

        if (!requireSignIn()) return
        val norm = normalizedPlaylistId(browseId)
        val currentKeys = melodicSavedPlaylistKeys.value
        val currentlySaved = browseId in currentKeys || norm in currentKeys
        val target = !currentlySaved
        val previousOverrides = _melodicSavedOverrides.value
        val previousRelease = _releaseLibrary.value[browseId]

        _melodicSavedOverrides.value = previousOverrides + (browseId to target) + (norm to target)
        _releaseLibrary.value += (browseId to LibraryState(playlistId = norm, saved = target))

        val shelfItem = ShelfItem(
            title = card.title,
            subtitle = card.subtitle,
            thumbnailUrl = card.artworkUrl,
            videoId = null,
            browseId = browseId,
        )
        if (target) {
            com.music.bitchord.data.LibraryRecentsStore.recordAdded(ids = listOf(browseId, norm), title = card.title)
            editPlaylistShelf { items ->
                listOf(shelfItem) + items.filterNot { it.browseId?.let(::normalizedPlaylistId) == norm }
            }
        } else {
            com.music.bitchord.data.LibraryRecentsStore.remove(ids = listOf(browseId, norm), title = card.title)
            editPlaylistShelf { items ->
                items.filterNot { it.browseId?.let(::normalizedPlaylistId) == norm }
            }
        }

        viewModelScope.launch {
            if (YtMusicRepository.setSaved(norm, target).isSuccess) {
                libraryStale = true
                val msgRes = if (target) R.string.playlist_added_to_library else R.string.playlist_removed_from_library
                android.widget.Toast.makeText(getApplication(), msgRes, android.widget.Toast.LENGTH_SHORT).show()
            } else {
                _melodicSavedOverrides.value = previousOverrides
                if (previousRelease != null) {
                    _releaseLibrary.value += (browseId to previousRelease)
                } else {
                    _releaseLibrary.value -= browseId
                }
            }
        }
    }

    fun expandArtistShelfForMore(shelf: HomeShelf, artistName: String) {
        expandedArtistShelfJob?.cancel()
        _expandedArtistShelf.value = shelf
        expandedArtistShelfJob = viewModelScope.launch(Dispatchers.IO) {
            _expandedArtistShelfLoading.value = true
            try {
                val timeoutMs = if (shelf.layout == ShelfLayout.VIDEO) 60_000L else 20_000L
                val expanded = withTimeoutOrNull(timeoutMs) {
                    YtMusicRepository.expandArtistShelf(shelf, artistName).getOrNull()
                }
                if (expanded != null && expanded.items.isNotEmpty()) _expandedArtistShelf.value = expanded
            } finally {
                _expandedArtistShelfLoading.value = false
            }
        }
    }

    fun expandHomeShelfForShowAll(shelf: HomeShelf) {
        expandedShowAllJob?.cancel()
        _expandedShowAllShelf.value = shelf

        val lower = shelf.title.trim().lowercase(Locale.ROOT)
        val isNewReleases = lower.contains("new release") || lower.contains("novedades") ||
            lower.contains("lanzamientos") || lower.contains("albums & singles") ||
            lower.contains("álbumes y singles")
        val isTrending = lower.contains("trending") || lower.contains("tendencia") ||
            lower.contains("top tunes") || lower.contains("hits") || lower.contains("charts")
        val isQuickPicks = lower.contains("quick") || lower.contains("selección") ||
            lower.contains("seleccion") || lower.contains("para empezar") ||
            lower.contains("song mix")
        val isRecommendedAlbums = lower.contains("recommended album") ||
            lower.contains("álbumes recomendados") || lower.contains("albumes recomendados")
        val isLatestVideos = lower.contains("latest video") || lower.contains("últimos videos") ||
            lower.contains("ultimos videos") || lower.contains("music video")

        if (isNewReleases) {
            val initialDeduped = shelf.items.filter { !it.isVideo }.deduplicatePreferExplicit()
            if (initialDeduped.isNotEmpty()) {
                _expandedShowAllShelf.value = shelf.copy(items = initialDeduped)
            }
            expandedShowAllJob = viewModelScope.launch {
                _expandedShowAllLoading.value = true
                try {
                    val expanded = withTimeoutOrNull(14_000L) {
                        YtMusicRepository.expandedNewReleases(
                            seedItems = shelf.items,
                            moreBrowseId = shelf.moreBrowseId,
                            moreParams = shelf.moreParams,
                            targetCount = 40,
                        )
                    }?.getOrNull().orEmpty()
                    if (expanded.isNotEmpty()) {
                        _expandedShowAllShelf.value = shelf.copy(items = expanded)
                    }
                } finally {
                    _expandedShowAllLoading.value = false
                }
            }
        } else if (isTrending) {
            val initialTrending = _melodicTrendingSongs.value.ifEmpty { shelf.items }
            _expandedShowAllShelf.value = shelf.copy(items = initialTrending, layout = ShelfLayout.CARDS)
            if (_melodicTrendingSongs.value.size < 35) {
                refreshMelodicTrendingSongs()
            }
        } else if (isQuickPicks) {
            val identity = listenerKey()
            val initialOfficial = _melodicQuickPicks.value.ifEmpty {
                shelf.items.filter { it.isOfficialQuickPickSong() }
            }
            if (initialOfficial.isNotEmpty()) {
                _expandedShowAllShelf.value = shelf.copy(items = initialOfficial, layout = ShelfLayout.LIST)
            }
            expandedShowAllJob = viewModelScope.launch {
                _expandedShowAllLoading.value = true
                try {
                    val expanded = withTimeoutOrNull(14_000L) {
                        YtMusicRepository.expandedOfficialQuickPicks(
                            seedItems = shelf.items,
                            targetCount = 40,
                        )
                    }?.getOrNull().orEmpty()
                    if (expanded.isNotEmpty() && identity == listenerKey()) {
                        _melodicQuickPicks.value = expanded
                        _expandedShowAllShelf.value = shelf.copy(items = expanded, layout = ShelfLayout.LIST)
                    }
                } finally {
                    _expandedShowAllLoading.value = false
                }
            }
        } else if (isRecommendedAlbums) {
            val identity = listenerKey()
            val initialAlbums = _melodicRecommendedAlbums.value.ifEmpty {
                shelf.items.filter { it.isRealAlbumItem() }.deduplicatePreferExplicit()
            }
            if (initialAlbums.isNotEmpty()) {
                _expandedShowAllShelf.value = shelf.copy(items = initialAlbums, layout = ShelfLayout.CARDS)
            }
            expandedShowAllJob = viewModelScope.launch {
                _expandedShowAllLoading.value = true
                try {
                    val currentHome = (_home.value as? UiState.Success)?.data.orEmpty()
                    val (artistIds, _) = resolveMelodicListenerArtists(currentHome)
                    val albums = withTimeoutOrNull(15_000L) {
                        YtMusicRepository.recommendedAlbumsForArtists(
                            artistBrowseIds = artistIds,
                            homeShelves = currentHome,
                            targetCount = 30,
                        )
                    }?.getOrNull().orEmpty()
                    if (albums.isNotEmpty() && identity == listenerKey()) {
                        _melodicRecommendedAlbums.value = albums
                        _expandedShowAllShelf.value = shelf.copy(items = albums, layout = ShelfLayout.CARDS)
                    }
                } finally {
                    _expandedShowAllLoading.value = false
                }
            }
        } else if (isLatestVideos) {
            val identity = listenerKey()
            val initialVideos = _melodicLatestVideos.value.ifEmpty {
                shelf.items.filter { it.isOfficialMusicVideoItem() }
            }
            if (initialVideos.isNotEmpty()) {
                _expandedShowAllShelf.value = shelf.copy(items = initialVideos, layout = ShelfLayout.VIDEO)
            }
            expandedShowAllJob = viewModelScope.launch {
                _expandedShowAllLoading.value = true
                try {
                    val currentHome = (_home.value as? UiState.Success)?.data.orEmpty()
                    val (artistIds, artistNames) = resolveMelodicListenerArtists(currentHome)
                    val videos = withTimeoutOrNull(15_000L) {
                        YtMusicRepository.latestOfficialMusicVideos(
                            artistBrowseIds = artistIds,
                            artistNames = artistNames,
                            homeShelves = currentHome,
                            targetCount = 24,
                        )
                    }?.getOrNull().orEmpty()
                    if (videos.isNotEmpty() && identity == listenerKey()) {
                        _melodicLatestVideos.value = videos
                        _expandedShowAllShelf.value = shelf.copy(items = videos, layout = ShelfLayout.VIDEO)
                    }
                } finally {
                    _expandedShowAllLoading.value = false
                }
            }
        }
    }

    private fun publishHomeShelves(
        shelves: List<HomeShelf>,
        prepend: Boolean = false,
        accountKey: String = currentHomeCacheKey(),
    ): List<HomeShelf> {
        val normalizedIncoming = shelves.map { shelf ->
            val lower = shelf.title.trim().lowercase(Locale.ROOT)
            val isNewReleaseShelf = lower.contains("new release") || lower.contains("novedades") ||
                lower.contains("lanzamientos") || lower.contains("albums & singles") ||
                lower.contains("álbumes y singles")
            if (isNewReleaseShelf && shelf.layout != ShelfLayout.VIDEO) {
                shelf.copy(items = shelf.items.filter { !it.isVideo }.deduplicatePreferExplicit())
            } else {
                shelf
            }
        }
        val added: List<HomeShelf>
        if (prepend) {
            val replacing = normalizedIncoming.map { it.title.lowercase(Locale.ROOT) }.toSet()
            homeSeenTitles.addAll(replacing)
            val kept = homeFreshAccumulator.filterNot { it.title.lowercase(Locale.ROOT) in replacing }
            homeFreshAccumulator.clear()
            homeFreshAccumulator.addAll(normalizedIncoming)
            homeFreshAccumulator.addAll(kept)
            added = normalizedIncoming
        } else {
            added = normalizedIncoming.withoutRepeatsOf(homeFreshAccumulator)
                .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
            if (added.isNotEmpty()) {
                homeFreshAccumulator.addAll(added)
            }
        }

        if (added.isEmpty() && _home.value is UiState.Success) {
            return emptyList()
        }

        // Merge fresh shelves ahead of any not-yet-refreshed cached baseline shelves so no
        // section disappears or flickers while parallel requests / continuations settle.
        val cachedTail = if (homeCachedBaseline.isNotEmpty()) {
            homeCachedBaseline
                .withoutRepeatsOf(homeFreshAccumulator)
                .filterNot { it.title.lowercase(Locale.ROOT) in homeSeenTitles }
        } else {
            emptyList()
        }
        val combined = homeFreshAccumulator + cachedTail
        if (combined.isNotEmpty()) {
            _home.value = UiState.Success(withPlaylistCovers(combined))
        }
        return added
    }

    /**
     * Fetches a Home continuation page with timeout and a single backoff retry on transient
     * network errors so continuation resolution never hangs or drops silently.
     */
    private suspend fun fetchHomeContinuationWithRetry(token: String): Result<HomeFeed>? {
        val first = withTimeoutOrNull(8_000L) { YtMusicRepository.moreHome(token) }
        if (first != null && first.isSuccess) return first
        delay(350L)
        return withTimeoutOrNull(8_000L) { YtMusicRepository.moreHome(token) } ?: first
    }

    /**
     * Ensures "Mixes de canciones" has up to 20 unique, clean songs (5 complete columns × 4 rows)
     * by topping up short YouTube Music responses (e.g. 10 tracks) using personalized radio mixes,
     * Quick Picks, and recent listening history from [ListeningStats] / [YtMusicRepository].
     * Always persists and publishes an exact multiple of 4 (never leaving partial/empty rows).
     */
    private suspend fun enrichSongMixesToTarget(
        accountKey: String,
        shelves: List<HomeShelf>,
        identity: String?,
        generation: Long? = null,
    ) {
        val target = HomeHybridDatabaseCache.SONG_MIXES_MAX_ITEMS
        val (sourceShelf, rawOriginalTracks) = HomeHybridDatabaseCache.extractRawSongMixesCandidate(shelves)
        if (rawOriginalTracks.size >= target) {
            // Already has 20+ clean tracks: persist the full 20-track normalized shelf
            val full = HomeHybridDatabaseCache.mergeSongMixesItems(
                base = sourceShelf ?: HomeShelf(title = text(R.string.shelf_song_mixes), items = emptyList(), layout = ShelfLayout.LIST),
                extraTracks = rawOriginalTracks,
            )
            if (full != null) {
                NativeHomeShelvesHolder.lastValidSongMixes = full
                withContext(Dispatchers.IO) { HomeHybridDatabaseCache.putSongMixes(accountKey, full) }
            }
            return
        }

        val collected = mutableListOf<ShelfItem>()
        val seenVideoIds = mutableSetOf<String>()
        val seenTrackKeys = mutableSetOf<String>()

        fun addCandidate(item: ShelfItem) {
            if (collected.size >= target) return
            if (!HomeHybridDatabaseCache.isCleanSongMixTrack(item)) return
            val vid = item.videoId ?: return
            val key = "${item.title.trim().lowercase(Locale.ROOT)}:${item.subtitle.trim().lowercase(Locale.ROOT)}"
            if (seenVideoIds.add(vid) && seenTrackKeys.add(key)) {
                collected.add(item)
            }
        }

        fun Song.toCleanShelfItem(): ShelfItem = ShelfItem(
            title = title,
            subtitle = artist,
            thumbnailUrl = thumbnailUrl,
            videoId = videoId,
            browseId = null,
            isVideo = isVideo,
            isExplicit = isExplicit == true,
            isOfficialAudio = isOfficialAudio,
            artistId = artistId,
        )

        rawOriginalTracks.forEach(::addCandidate)

        // Gather seed songs for personalized radio expansion (original mixes -> Replay stats -> Home tracks)
        val recentStatsSongs = withContext(Dispatchers.IO) {
            val monthSongs = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH).songs.map { it.song } }
                .getOrDefault(emptyList())
            val allTimeSongs = if (monthSongs.size < 10) {
                runCatching { ListeningStats.summary(ReplayPeriod.ALL_TIME).songs.map { it.song } }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }
            (monthSongs + allTimeSongs).distinctBy { it.videoId }
        }

        val homeFallbackSeeds = shelves
            .flatMap { it.items }
            .filter { HomeHybridDatabaseCache.isCleanSongMixTrack(it) }
            .mapNotNull { it.videoId }

        val seedIds = (
            rawOriginalTracks.mapNotNull { it.videoId } +
                recentStatsSongs.map { it.videoId } +
                homeFallbackSeeds
            ).distinct()

        // 1. Personalized YouTube Music radio mix from primary seed track
        if (collected.size < target) {
            val primarySeed = seedIds.firstOrNull()
            if (primarySeed != null) {
                val radioSongs = withTimeoutOrNull(6_000L) {
                    YtMusicRepository.radio(primarySeed, preferVideo = false)
                }?.getOrNull().orEmpty()
                radioSongs.forEach { addCandidate(it.toCleanShelfItem()) }
            }
        }

        // 2. YouTube Music Quick Picks discovery tracks
        if (collected.size < target) {
            val qpSongs = withTimeoutOrNull(6_000L) {
                YtMusicRepository.quickPicks(excludeSongIds = seenVideoIds.toSet())
            }?.getOrNull().orEmpty()
            qpSongs.forEach { addCandidate(it.toCleanShelfItem()) }
        }

        // 3. Second radio seed if still below 20 unique songs
        if (collected.size < target) {
            val secondarySeed = seedIds.drop(1).firstOrNull()
            if (secondarySeed != null) {
                val radioSongs = withTimeoutOrNull(5_000L) {
                    YtMusicRepository.radio(secondarySeed, preferVideo = false)
                }?.getOrNull().orEmpty()
                radioSongs.forEach { addCandidate(it.toCleanShelfItem()) }
            }
        }

        // 4. User's recent listening history (ListeningStats + YtMusicRepository.recentHistory)
        if (collected.size < target) {
            recentStatsSongs.forEach { addCandidate(it.toCleanShelfItem()) }
        }
        if (collected.size < target) {
            val ytRecent = withTimeoutOrNull(5_000L) { YtMusicRepository.recentHistory() }?.getOrNull().orEmpty()
            ytRecent.forEach { addCandidate(it.toCleanShelfItem()) }
        }

        // 5. Fallback to previously cached valid Song Mixes tracks if network was partially offline
        if (collected.size < target) {
            val prevCached = withContext(Dispatchers.IO) { HomeHybridDatabaseCache.getSongMixes(accountKey) }
            prevCached?.items?.forEach(::addCandidate)
        }

        if (identity != listenerKey()) return
        if (generation != null && generation != homeLoadGeneration.get()) return

        val baseShelf = sourceShelf ?: HomeShelf(
            title = text(R.string.shelf_song_mixes),
            items = emptyList(),
            layout = ShelfLayout.LIST,
        )
        val enriched = HomeHybridDatabaseCache.mergeSongMixesItems(baseShelf, collected) ?: return

        NativeHomeShelvesHolder.lastValidSongMixes = enriched
        withContext(Dispatchers.IO) {
            HomeHybridDatabaseCache.putSongMixes(accountKey, enriched)
        }

        // Replace/inject the enriched 20-track shelf in _home so HomeScreen & native cache stay in sync
        val currentState = (_home.value as? UiState.Success)?.data ?: return
        val updatedShelves = if (sourceShelf != null) {
            var replaced = false
            currentState.map { shelf ->
                if (!replaced && shelf.title.equals(sourceShelf.title, ignoreCase = true) && shelf.layout == sourceShelf.layout) {
                    replaced = true
                    enriched
                } else {
                    shelf
                }
            }.let { list -> if (replaced) list else list + enriched }
        } else {
            val existingIdx = currentState.indexOfFirst { it.title.equals(enriched.title, ignoreCase = true) }
            if (existingIdx >= 0) {
                currentState.toMutableList().apply { this[existingIdx] = enriched }
            } else {
                currentState + enriched
            }
        }
        _home.value = UiState.Success(withPlaylistCovers(updatedShelves))
        withContext(Dispatchers.IO) {
            HomeHybridDatabaseCache.putNativeShelves(accountKey, updatedShelves)
        }
    }

    /** Refreshes the core feed, supplements, and initial continuation in place without blanking. */
    private suspend fun refreshHome(identity: String?) = coroutineScope {
        val accountKey = DaypartRepository.resolveAccountHash(identity)
        if (topPicksJob?.isActive != true) loadTopPicks(identity, rebuild = false)

        val coreDeferred = async { withTimeoutOrNull(12_000L) { YtMusicRepository.home() } }
        val supplementDeferreds = YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.map { browseId ->
            async { withTimeoutOrNull(10_000L) { YtMusicRepository.homeSupplement(browseId) } }
        }

        val coreResult = coreDeferred.await()
        val supplementLists = supplementDeferreds.mapNotNull { it.await()?.getOrNull() }
        if (identity != listenerKey()) return@coroutineScope

        val coreFeed = coreResult?.getOrNull()
        val freshList = mutableListOf<HomeShelf>()
        val freshTitles = mutableSetOf<String>()
        fun absorb(incoming: List<HomeShelf>) {
            incoming.withoutRepeatsOf(freshList)
                .filter { freshTitles.add(it.title.lowercase(Locale.ROOT)) }
                .let { freshList.addAll(it) }
        }

        if (coreFeed != null) {
            absorb(coreFeed.shelves)
            var nextToken = coreFeed.continuation
            var autoPages = 0
            while (nextToken != null && autoPages < 2 && identity == listenerKey()) {
                val mixes = HomeHybridDatabaseCache.extractValidSongMixesShelf(freshList)
                val hasFullMixes = mixes != null && mixes.items.size >= HomeHybridDatabaseCache.SONG_MIXES_MAX_ITEMS
                if (hasFullMixes && freshList.size >= 8) break
                val contFeed = fetchHomeContinuationWithRetry(nextToken)?.getOrNull() ?: break
                absorb(contFeed.shelves)
                val advanced = contFeed.continuation?.takeIf { it != nextToken }
                nextToken = advanced
                autoPages++
            }
            homeContinuation = nextToken
            homeContinuationFailures = 0
            homeEmptyContinuationHops = 0
        }
        supplementLists.forEach(::absorb)

        if (freshList.isNotEmpty()) {
            val previous = (_home.value as? UiState.Success)?.data.orEmpty()
            homeCachedBaseline = previous
            homeSeenTitles.clear()
            homeSeenTitles.addAll(freshTitles)
            homeFreshAccumulator.clear()
            homeFreshAccumulator.addAll(freshList)
            val preservedTail = previous
                .withoutRepeatsOf(freshList)
                .filterNot { it.title.lowercase(Locale.ROOT) in freshTitles }
            val merged = freshList + preservedTail
            _home.value = UiState.Success(withPlaylistCovers(merged))
            withContext(Dispatchers.IO) {
                HomeHybridDatabaseCache.putNativeShelves(accountKey, merged)
            }
            enrichSongMixesToTarget(
                accountKey = accountKey,
                shelves = merged,
                identity = identity,
            )
        }
    }

    /**
     * Called as the Home list nears its end. A no-op while a page is already
     * in flight, once the feed is exhausted, or before the first page has
     * loaded — [homeContinuation] covers all three by construction.
     */
    fun loadMoreHome() {
        val token = homeContinuation ?: return
        if (_homeLoadingMore.value) return
        val identity = listenerKey()
        val accountKey = DaypartRepository.resolveAccountHash(identity)
        _homeLoadingMore.value = true
        viewModelScope.launch {
            try {
                val result = fetchHomeContinuationWithRetry(token)
                if (identity != listenerKey()) return@launch
                if (result != null && result.isSuccess) {
                    homeContinuationFailures = 0
                    val feed = result.getOrThrow()
                    val added = publishHomeShelves(feed.shelves, accountKey = accountKey)
                    val nextToken = feed.continuation?.takeIf { it != token }
                    if (added.isNotEmpty()) {
                        homeEmptyContinuationHops = 0
                        homeContinuation = nextToken
                        val snapshot = (_home.value as? UiState.Success)?.data.orEmpty()
                        if (snapshot.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                HomeHybridDatabaseCache.putNativeShelves(accountKey, snapshot)
                            }
                        }
                    } else if (nextToken != null && homeEmptyContinuationHops < 1) {
                        // Allow one empty-after-dedupe hop (e.g. a page duplicating a supplement)
                        // before treating the feed as exhausted.
                        homeEmptyContinuationHops++
                        homeContinuation = nextToken
                    } else {
                        homeContinuation = null
                    }
                } else {
                    homeContinuationFailures++
                    if (homeContinuationFailures >= 2) {
                        homeContinuation = null
                    }
                }
            } finally {
                if (identity == listenerKey()) _homeLoadingMore.value = false
            }
        }
    }

    fun loadLibrary() {
        if (!_signedIn.value) return
        val identity = listenerKey()
        _library.value = UiState.Loading
        viewModelScope.launch { fetchLibrary(identity) }
    }

    private suspend fun fetchLibrary(identity: String?) {
        val next = YtMusicRepository.library().fold(
            onSuccess = { page ->
                // Liked Music is published with just its first page on the tab;
                // the rest of the collection is synced into LikeState here, in
                // this ViewModel's scope, so it is cancelled with the screen and
                // a liked track past the first page still reads as liked.
                page.likedContinuation?.let { token -> syncLikedMusic(identity, token) }
                val remotePlaylistIds = page.shelves
                    .firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
                    ?.items.orEmpty()
                    .mapNotNullTo(HashSet()) { it.browseId?.let(::normalizedPlaylistId) }
                if (identity == listenerKey()) pendingDeletedPlaylistIds.retainAll(remotePlaylistIds)
                if (page.isEmpty) UiState.Error(text(R.string.library_empty))
                else UiState.Success(page.copy(likedContinuation = null))
            },
            onFailure = { UiState.Error(it.friendly()) },
        )
        if (identity == listenerKey()) {
            _library.value = when (next) {
                is UiState.Success -> UiState.Success(withPlaylistCovers(next.data))
                else -> next
            }
        }
    }

    /**
     * Follows Liked Music's continuation chain to exhaustion, seeding each
     * page's ids into [LikeState] so every liked track reads as liked.
     *
     * Scoped to [viewModelScope] — a re-fetch of the library cancels and
     * replaces it, and it dies with the screen. It only ever seeds ids, never
     * retaining the full songs for pages already behind the tab.
     *
     * [identity] is the listener this token belongs to, checked before every
     * page: [LikeState] is a single shared map, not scoped per account, so a
     * sync still in flight when the listener switches must stop rather than
     * go on seeding the old account's likes into the new one's session.
     */
    private fun syncLikedMusic(identity: String?, token: String) {
        likedSyncJob?.cancel()
        likedSyncJob = viewModelScope.launch {
            YtMusicRepository.syncLikedMusic(token) { next ->
                if (identity != listenerKey()) null else YtMusicRepository.moreSongs(next).getOrNull()
            }
        }
    }

    /**
     * The account's listening history.
     *
     * Loaded on each visit rather than cached: it is a page whose whole subject
     * is what happened most recently, and one that opened showing the state it
     * was in last time would be answering a different question. Guests get the
     * signed-out message straight away, since there is no account to have a
     * history on.
     */
    fun loadHistory() {
        if (!_signedIn.value) {
            _history.value = UiState.Error(text(R.string.history_sign_in_required))
            return
        }
        val identity = listenerKey()
        _history.value = UiState.Loading
        viewModelScope.launch {
            val next = YtMusicRepository.history().fold(
                onSuccess = { songs ->
                    if (songs.isEmpty()) UiState.Error(text(R.string.history_empty))
                    else UiState.Success(songs)
                },
                onFailure = { UiState.Error(it.friendly()) },
            )
            if (identity == listenerKey()) _history.value = next
        }
    }

    /** Removes a track from the account's listening history via its feedback token. Optimistically removes it from the in-memory list on success; leaves the list untouched on failure. */
    fun removeFromHistory(token: String, onSuccess: () -> Unit = {}, onFailure: (Throwable) -> Unit = {}) {
        viewModelScope.launch {
            YtMusicRepository.removeFromHistory(token).onSuccess {
                // Optimistically remove only the first entry whose feedbackToken matches, so the list updates immediately without a loading flash
                val current = _history.value
                if (current is UiState.Success) {
                    _history.value = current.copy(data = current.data.filterNot { it.feedbackToken == token })
                }
                // Invalidate the in-memory history cache so the next load fetches fresh data from YouTube
                YtMusicRepository.invalidateHistoryCache()
                onSuccess()
            }.onFailure {
                // Keep the existing history list untouched — do NOT replace it with an error
                Log.w("BitChord", "removeFromHistory failed: ${it.message}")
                onFailure(it)
            }
        }
    }

    /** Recent searches, kept on device as rich entity records. */
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = SearchHistory.recent

    /**
     * Records a full entity payload in the history — used when the user taps
     * a suggestion, result row, or typeahead card so the recents list shows
     * real artwork and metadata instead of raw text.
     */
    fun recordEntity(entity: SearchHistoryEntity) = SearchHistory.record(entity)

    /**
     * Records a track entity from a search hit.
     * Checks _typeaheadResults first (live media while typing), then _results
     * (committed search). Falls back to recording the raw query if no song data
     * is available.
     */
    fun recordSearch() {
        val q = _query.value.trim()
        if (q.isEmpty()) return
        // Prefer typeahead results — they are live and always available while typing.
        val fromTypeahead = _typeaheadResults.value.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (fromTypeahead is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        if (fromTypeahead is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        // Fall back to committed search results.
        val topResult = (_results.value as? UiState.Success)?.data?.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (topResult is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else if (topResult is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else {
            // Fallback: record as a raw-text entity for backwards compatibility
            recordEntity(SearchHistoryEntity(
                id = "q:$q",
                title = q,
                subtitle = "",
                artworkUrl = null,
                entityType = EntityType.TRACK,
            ))
        }
    }

    /**
     * Runs a term the user picked out of a list rather than typed — a recent
     * search, or one of [suggestions] — and floats it to the top of the
     * history. Picking is as deliberate as submitting, so it searches on the
     * spot.
     *
     * Recording happens downstream via [recordSearch] when the user actually
     * interacts with a result (taps a song, album, or artist card), which
     * ensures the saved entity carries real artwork and metadata instead of
     * a blank placeholder.
     */
    fun searchFor(term: String) {
        _query.value = term
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        runAppleMusicSearch(term, debounceMs = 0L)
        // Picking a suggestion or history item is deliberate, but it must NOT
        // pollute the user's YTMusic server-side search history — only an
        // explicit keyboard submission should do that.  Use the anonymous
        // endpoint so YouTube does not log this query against the account.
        runSearch(anonymous = true)
    }

    fun removeSearch(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    fun onQueryChange(newValue: String) {
        _query.value = newValue
        if (newValue.isBlank()) {
            searchSubmitted = false
            _suggestions.value = emptyList()
            _typeaheadResults.value = emptyList()
            _results.value = null
            addonSearchJob?.cancel()
            _addonResults.value = null
            appleMusicSearchJob?.cancel()
            _appleMusicPlaylists.value = emptyList()
            // The list is about to switch from search results to recent
            // searches (or the empty state) — without this it can keep
            // whatever scroll offset the results list was left at, landing
            // the new, much shorter list somewhere other than the top.
            _searchScrollReset.value += 1
            return
        }
        // Reset the submission gate so typeahead pipelines fire again.
        searchSubmitted = false
        // The Library source answers from the device on every keystroke (see
        // [libraryResults]); YouTube's completions have nothing to add to it.
        if (_searchSource.value != SearchSource.YOUTUBE) return
        // While typing, surface text completions — the pipeline already feeds
        // them through [suggestRequests] and publishes results via typeahead.
        suggestRequests.tryEmit(newValue)
        runAppleMusicSearch(newValue, debounceMs = 350L)
    }

    /**
     * Commits the current query text: clears suggestions/typeahead, runs the
     * full search, and records the term in history for future recall.
     */
    fun submitSearch() {
        val q = _query.value.trim()
        if (q.isEmpty() || _searchSource.value == SearchSource.LIBRARY || _searchSource.value == SearchSource.RADIO) return
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        if (_searchSource.value == SearchSource.ADDONS) {
            runAddonSearch(q)
            return
        }
        runAppleMusicSearch(q, debounceMs = 0L)
        runSearch(anonymous = false)
    }

    /** Search the current popup query without adding it to search history. */
    fun searchQuiet() {
        if (_query.value.isBlank() || _searchSource.value != SearchSource.YOUTUBE) return
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        runAppleMusicSearch(_query.value, debounceMs = 0L)
        runSearch(anonymous = true)
    }

    /**
     * Asks every enabled addon for [q] in parallel. A slow or failing addon
     * only costs its own rows; the list is the rest of them, round-robin so
     * no single catalogue buries the others.
     */
    private fun runAddonSearch(q: String) {
        SearchHistory.recordAddonQuery(q)
        addonSearchJob?.cancel()
        _searchScrollReset.value += 1
        // Every enabled addon, including ones the connection's quality setting
        // skips for playback: their rows are still worth seeing, and the
        // search page dims them and says why on a tap — see `isBlocked` there.
        val addons = SourceRegistry.active().filterIsInstance<AddonSource>()
        if (addons.isEmpty()) {
            _addonResults.value = UiState.Error(text(R.string.search_addons_none))
            return
        }
        _addonResults.value = UiState.Loading
        addonSearchJob = viewModelScope.launch {
            val perAddon = coroutineScope {
                addons.map { addon ->
                    async {
                        withTimeoutOrNull(ADDON_SEARCH_TIMEOUT_MS) {
                            runCatching { addon.search(q, limit = ADDON_SEARCH_LIMIT) }.getOrDefault(emptyList())
                        } ?: emptyList()
                    }
                }.map { it.await() }
            }
            val merged = buildList {
                val longest = perAddon.maxOfOrNull { it.size } ?: 0
                for (i in 0 until longest) perAddon.forEach { rows -> rows.getOrNull(i)?.let(::add) }
            }
            _addonResults.value = UiState.Success(merged)
        }
    }

    private fun runAppleMusicSearch(query: String, debounceMs: Long = 350L) {
        appleMusicSearchJob?.cancel()
        val clean = query.trim()
        if (clean.isEmpty() || _searchSource.value != SearchSource.YOUTUBE) {
            _appleMusicPlaylists.value = emptyList()
            return
        }
        appleMusicSearchJob = viewModelScope.launch(Dispatchers.IO) {
            if (debounceMs > 0) {
                delay(debounceMs)
            }
            val items = runCatching {
                AppleMusicEditorialRepository.searchPlaylists(clean, limit = 15)
            }.getOrDefault(emptyList())
            val browseItems = items.map { item ->
                BrowseItem(
                    browseId = "apple:playlist:${item.storefront}:${item.id}",
                    title = item.title,
                    subtitle = item.subtitle.ifBlank { "Apple Music" },
                    thumbnailUrl = item.thumbnailUrl,
                    type = BrowseType.PLAYLIST,
                )
            }
            _appleMusicPlaylists.value = browseItems
        }
    }

    /**
     * Points the Search tab at YouTube Music or at the Local Music folder.
     *
     * The query carries over: whatever is in the field is answered again by
     * the source just picked, so flipping is a way to compare the two rather
     * than a reset.
     */
    fun setSearchSource(source: SearchSource) {
        if (_searchSource.value == source) return
        _searchSource.value = source
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _searchScrollReset.value += 1
        if (source != SearchSource.YOUTUBE) {
            appleMusicSearchJob?.cancel()
            _appleMusicPlaylists.value = emptyList()
        }
        when (source) {
            SearchSource.LIBRARY -> loadLibrarySongs()
            SearchSource.RADIO -> Unit // SearchScreen hands this query to RadioScreen/RadioRepository.
            SearchSource.YOUTUBE -> submitSearch()
            SearchSource.ADDONS -> if (_query.value.isNotBlank()) submitSearch()
        }
    }

    /**
     * Reads the Local Music folder for the Library source. Re-read on every
     * switch to it, so files added since — or a permission granted since —
     * are in the next answer; the last list stays up meanwhile.
     */
    fun loadLibrarySongs() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            _librarySongs.value = if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                runCatching { LocalMediaRepository.getLocalMusic(context) }.fold(
                    onSuccess = { songs ->
                        if (songs.isEmpty()) UiState.Error(text(R.string.no_local_audio_found))
                        else UiState.Success(songs)
                    },
                    onFailure = { UiState.Error(text(R.string.no_local_audio_found)) },
                )
            }
        }
    }

    fun onFilterChange(value: SearchFilter) {
        if (_filter.value == value) return
        _filter.value = value
        searchSubmitted = true
        if (value == SearchFilter.APPLE_MUSIC) {
            runAppleMusicSearch(_query.value, debounceMs = 0L)
            _results.value = UiState.Success(emptyList())
            return
        }
        runSearch(anonymous = if (value.requiresAuth) false else !_signedIn.value)
    }

    /**
     * A search asked for, as a request the pipeline below decides what to do
     * with.
     *
     * [requestId] is what makes a late answer harmless: a response is only
     * written to the screen if its id is still the newest one asked for.
     */
    private data class SearchRequest(
        val query: String,
        val filter: SearchFilter,
        val requestId: Long,
        val anonymous: Boolean = true,
    )

    private fun cacheKey(query: String, filter: SearchFilter) = "${filter.name}:$query"

    /**
     * The results of the longest earlier query this one starts with — near
     * enough to leave up while the narrower search runs.
     */
    private fun prefixMatch(query: String, filter: SearchFilter): List<SearchResult>? {
        val prefix = "${filter.name}:"
        return searchCache.snapshot()
            .filterKeys { it.startsWith(prefix) && query.startsWith(it.removePrefix(prefix), true) }
            .maxByOrNull { it.key.length }
            ?.value
            ?.rows
    }

    private fun runSearch(anonymous: Boolean = true) {
        val query = _query.value
        if (query.isBlank()) {
            // Nothing in flight can still be waiting to overwrite this: the
            // id it would be checked against has already moved past it.
            newestRequestId.incrementAndGet()
            searchSession = null
            _searchLoadingMore.value = false
            _results.value = null
            return
        }
        val id = newestRequestId.incrementAndGet()
        _searchScrollReset.value += 1
        searchSession = null
        _searchLoadingMore.value = false
        searchRequests.tryEmit(SearchRequest(query, _filter.value, id, anonymous))
    }

    /**
     * The search pipeline, started once and left running for the lifetime of
     * the view model.
     *
     * The point of it being one long-lived collector is that a new search no
     * longer cancels the request before it out of a fresh coroutine.
     * Cancelling a call mid-flight tears down its socket, and on a pooled HTTP
     * client that is felt by whatever picks that connection up next — which is
     * how one search could end in "Software caused connection abort" for a
     * request that was never itself in any trouble.
     *
     * There is no debounce here any more, and nothing to absorb: a search is
     * only ever asked for by a deliberate act — the search button, a
     * suggestion or history row, a filter tab — so the request that arrives is
     * already the one the user meant, and making them wait out a timer for it
     * would be a delay with nothing behind it. Typing asks
     * [startSuggestPipeline] for completions instead and leaves the results
     * alone.
     */
    private fun startSearchPipeline() = viewModelScope.launch {
        searchRequests
            .collectLatest { request ->
                val key = cacheKey(request.query, request.filter)
                // Something to look at immediately: the exact answer if this
                // query has been run before, otherwise the closest earlier
                // one. Only fall back to a spinner with neither.
                val exact = searchCache.get(key)
                val cached = exact?.rows ?: prefixMatch(request.query, request.filter)
                val melodicDark = AppSettings.visualTheme.value == AppVisualTheme.MELODIC_DARK
                val visibleCached = if (melodicDark && exact == null && cached != null) {
                    YtMusicRepository.filterMelodicSearchResults(request.query, request.filter, cached)
                } else cached
                _results.value = visibleCached?.let { UiState.Success(it) } ?: UiState.Loading
                // An explicit submit still has to reach the server even when
                // an anonymous lookup cached the same query: that call is what
                // records it in the account's history.
                if (exact != null && request.anonymous) {
                    searchSession = SearchSession(key, request.requestId, request.filter, exact.continuation)
                    if (melodicDark) launchMelodicSearchEnrichment(request, key)
                    return@collectLatest
                }

                if (request.filter == SearchFilter.APPLE_MUSIC) {
                    _results.value = UiState.Success(emptyList())
                    return@collectLatest
                }

                if (request.filter.requiresAuth && !_signedIn.value) {
                    _results.value = UiState.Error(text(R.string.library_sign_in_description))
                    return@collectLatest
                }

                // Search is YouTube's alone. A module is a *substitution*
                // layer, not a catalogue to browse: it never has cover art,
                // radio, related tracks or an album page, so its rows arrived
                // in the results list looking like YouTube's and then behaved
                // nothing like them. Every track found here takes the ordinary
                // YouTube path and is handed to the module at playback time —
                // see [SourceResolver.substituteForYouTube] — which upgrades
                // the ones it holds without any of them having to be a
                // separate row to pick between.
                val isAnon = if (request.filter.requiresAuth) false else request.anonymous
                val result = if (
                    melodicDark && request.filter in setOf(SearchFilter.ALL, SearchFilter.SONGS, SearchFilter.ALBUMS, SearchFilter.ARTISTS, SearchFilter.VIDEOS)
                ) {
                    YtMusicRepository.searchMelodicPage(request.query, request.filter, isAnon)
                } else {
                    YtMusicRepository.searchPage(request.query, request.filter, isAnon)
                }
                // A search that has been superseded shouldn't land on screen,
                // whether it succeeded or failed.
                if (request.requestId != newestRequestId.get()) return@collectLatest
                val resolvedResult = if (melodicDark) {
                    result.map { page ->
                        if (page.rows.isEmpty()) {
                            page.copy(rows = YtMusicRepository.enrichMelodicSearchResults(request.query, request.filter, emptyList()))
                        } else page
                    }
                } else result
                if (request.requestId != newestRequestId.get()) return@collectLatest
                _results.value = resolvedResult.fold(
                    onSuccess = { page -> published(page, key, request.requestId) },
                    onFailure = { failure -> UiState.Error(failure.friendly()) },
                )
                if (melodicDark) launchMelodicSearchEnrichment(request, key)
            }
    }

    /** Adds artist-page catalogue rows only to the active Melodic Dark search. */
    private fun launchMelodicSearchEnrichment(request: SearchRequest, key: String) {
        if (AppSettings.visualTheme.value != AppVisualTheme.MELODIC_DARK) return
        melodicEnrichmentJob?.cancel()
        melodicEnrichmentJob = viewModelScope.launch {
            val current = (_results.value as? UiState.Success)?.data ?: return@launch
            val enriched = YtMusicRepository.enrichMelodicSearchResults(request.query, request.filter, current)
            if (request.requestId != newestRequestId.get() || AppSettings.visualTheme.value != AppVisualTheme.MELODIC_DARK) return@launch
            if (enriched != current) {
                _results.value = UiState.Success(enriched)
                val continuation = searchSession?.takeIf { it.requestId == request.requestId }?.continuation
                    ?: searchCache.get(key)?.continuation
                searchCache.put(key, SearchCacheEntry(enriched, continuation))
            }
        }
    }

    /**
     * Continues the visible search only when the list reaches its end. This is
     * deliberately separate from the first-page request: waiting for every
     * continuation was the reason a search sat on a spinner for seconds.
     */
    fun loadMoreSearchResults() {
        val session = searchSession ?: return
        val token = session.continuation ?: return
        if (_searchLoadingMore.value) return
        _searchLoadingMore.value = true
        viewModelScope.launch {
            val next = if (AppSettings.visualTheme.value == AppVisualTheme.MELODIC_DARK &&
                session.filter in setOf(SearchFilter.ALL, SearchFilter.SONGS, SearchFilter.ALBUMS, SearchFilter.ARTISTS, SearchFilter.VIDEOS)
            ) {
                YtMusicRepository.searchMelodicContinuation(
                    token,
                    session.key.removePrefix("${session.filter.name}:"),
                    session.filter,
                )
            } else {
                YtMusicRepository.searchContinuation(token, session.filter)
            }
            val stillCurrent = searchSession == session && session.requestId == newestRequestId.get()
            if (stillCurrent) {
                next.onSuccess { page ->
                    val current = (_results.value as? UiState.Success)?.data.orEmpty()
                    val merged = (current + page.rows).distinctBy(::searchResultKey)
                    searchCache.put(session.key, SearchCacheEntry(merged, page.continuation))
                    searchSession = session.copy(continuation = page.continuation)
                    _results.value = UiState.Success(merged)
                    if (AppSettings.visualTheme.value == AppVisualTheme.MELODIC_DARK) {
                        launchMelodicSearchEnrichment(
                            SearchRequest(session.key.removePrefix("${session.filter.name}:"), session.filter, anonymous = true, requestId = session.requestId),
                            session.key,
                        )
                    }
                }
                _searchLoadingMore.value = false
            }
        }
    }

    /**
     * The typeahead pipeline, alongside [startSearchPipeline] and for the same
     * structural reason — one long-lived collector rather than a coroutine per
     * keystroke, so a lookup the user has typed past doesn't take a pooled
     * socket down with it.
     *
     * This one *does* debounce, and that isn't the timer that was taken off the
     * search. It's two orders of magnitude shorter, and it's paid for by the
     * request behind it being a few hundred bytes rather than a full page of
     * results — a burst of keystrokes shouldn't each cost a round trip, but the
     * gap has to be short enough that the list is up before the next letter is
     * typed. Nothing is waiting on it either way: the row the user typed is
     * already on screen from the keystroke itself.
     *
     * A failure is left on the floor. There is no worthwhile way to report
     * "couldn't suggest anything" in a list of suggestions, and the typed text
     * is standing there as a working first row regardless.
     */
    @OptIn(FlowPreview::class)
    private fun startSuggestPipeline() = viewModelScope.launch {
        // Whether a list for [input] is still wanted. False once the field has
        // moved on: typed further, or searched — which empties [_suggestions],
        // and a late answer writing to it would reopen the suggestions over
        // the results the user is by then reading.
        fun stillWanted(input: String) = _query.value == input && !searchSubmitted

        suggestRequests
            .debounce(SUGGEST_DEBOUNCE_MS)
            .collectLatest { input ->
                if (!stillWanted(input)) return@collectLatest
                val fetched = YtMusicRepository.searchSuggestions(input).getOrNull()
                    ?: return@collectLatest
                // Asked again on the way back; the field is live throughout.
                if (!stillWanted(input)) return@collectLatest
                _suggestions.value = listOf(input) +
                    fetched.filterNot { it.equals(input, ignoreCase = true) }
            }
    }

    /**
     * Parallel pipeline that fetches live media results (tracks, artists,
     * albums) for the current query text. Runs alongside [startSuggestPipeline]
     * with its own debounce so a fast typist doesn't saturate the network.
     */
    @OptIn(FlowPreview::class)
    private fun startTypeaheadMediaPipeline() = viewModelScope.launch {
        suggestRequests
            .debounce(TYPEAHEAD_MEDIA_DEBOUNCE_MS)
            .collectLatest { input ->
                if (input.isBlank()) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Only show media results while the user is still typing — not
                // reading committed search results. The query-text check on its
                // own isn't enough: a late suggestion callback can repopulate
                // _suggestions after submission, and we must not re-open the
                // typeahead dropdown under an already-committed search.
                if (searchSubmitted) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                val result = YtMusicRepository.searchTypeahead(input).getOrNull()
                // If the field moved on, drop the result silently.
                if (_query.value != input) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Cap results so the dropdown doesn't grow unbounded.
                _typeaheadResults.value = result?.rows.orEmpty().take(TYPEAHEAD_MAX_RESULTS)
            }
    }

    /** Caches and publishes the initial result page without waiting for later pages. */
    private fun published(
        page: YtMusicRepository.SearchPage,
        key: String,
        requestId: Long,
    ): UiState<List<SearchResult>> {
        val rows = page.rows
        if (rows.isEmpty()) return UiState.Error(text(R.string.no_results))
        searchCache.put(key, SearchCacheEntry(rows, page.continuation))
        searchSession = SearchSession(key, requestId, _filter.value, page.continuation)
        prefetchTopResult(rows)
        return UiState.Success(rows)
    }

    private fun searchResultKey(row: SearchResult): String = when (row) {
        is SearchResult.TopTrack -> "v:${row.song.videoId}"
        is SearchResult.Track -> "v:${row.song.videoId}"
        is SearchResult.Browse -> "b:${row.item.browseId}"
    }

    /**
     * The enabled non-YouTube sources, asked at the same time and returned
     * split at YouTube's own place in the order.
     *
     * The split is what makes the Sources screen's ordering visible where it
     * matters most. A library server ranked above YouTube puts its own copies
     * at the top of the results — which is the whole point of ranking it there —
     * and one ranked below appears under them instead.
     *
     * Only the Songs filter fans out: albums, artists and playlists are
     * browse-shaped, and [MusicSource] deliberately answers for tracks only.
     *
     * Asked of the playback list rather than every enabled source, so a result
     * offered here is one this connection's ceiling would actually let play —
     * a row that can only be tapped into a YouTube stream is a lie about where
     * the track is coming from.
     */
    private suspend fun sourceResults(
        query: String,
        filter: SearchFilter,
    ): Pair<List<SearchResult>, List<SearchResult>> = coroutineScope {
        if (filter != SearchFilter.SONGS) return@coroutineScope emptyList<SearchResult>() to emptyList()
        val active = SourceRegistry.activeForPlayback()
        val youtubeRank = active.indexOfFirst { it.kind == SourceKind.YOUTUBE }
            .let { if (it < 0) active.size else it }

        val answers = active
            .filter { it.kind != SourceKind.YOUTUBE }
            .map { source ->
                source to async {
                    // Per-source, so one slow or unreachable server delays the
                    // results by at most this much rather than for as long as
                    // its socket takes to give up.
                    runCatching {
                        withTimeout(SOURCE_SEARCH_TIMEOUT_MS) { source.search(query, SOURCE_SEARCH_LIMIT) }
                    }.getOrDefault(emptyList())
                }
            }

        val above = mutableListOf<SearchResult>()
        val below = mutableListOf<SearchResult>()
        answers.forEach { (source, job) ->
            val rows = job.await().map { SearchResult.Track(it) }
            val rank = active.indexOfFirst { it.configId == source.configId }
            if (rank in 0 until youtubeRank) above += rows else below += rows
        }
        above to below
    }

    /**
     * Warms the stream URL for the top song result the instant results land,
     * not when it's tapped. [AudioCache] gives a head start to whatever's
     * already queued; a fresh search has nothing queued yet, and the top
     * result is overwhelmingly what gets tapped — see [play][MainActivity.play].
     * The exact search result is warmed because video tracks now play their
     * own audio by default; catalogue matching is only requested manually.
     */
    private fun prefetchTopResult(rows: List<SearchResult>) {
        val song = rows.firstNotNullOfOrNull {
            when (it) {
                is SearchResult.TopTrack -> it.song
                is SearchResult.Track -> it.song
                is SearchResult.Browse -> null
            }
        } ?: return
        // Direct Source Stream fetches nothing before it is played. Warming
        // here would also pin JioSaavn's quick answer ahead of the addon.
        if (DirectSourceGate.isActive()) return
        viewModelScope.launch {
            runCatching {
                val audio = song
                // A source-backed row resolves through its own source already
                // and never takes the YouTube path — warming either half of
                // this for one would be work nothing asks for.
                if (SourceRegistry.parseTrackKey(audio.videoId) != null) return@runCatching
                // JioSaavn first, on the same reasoning as the queue's
                // read-ahead: it is the copy that will actually be played if it
                // has the track, so warming YouTube's URL instead warms the one
                // that loses. Pinned through [StreamChoice] so playback opens
                // this very stream rather than racing for it again — see
                // [SourceResolver.prefetchSubstitute], which requires it.
                val warmed = SourceResolver.prefetchSubstitute(
                    TrackMatcher.Target(
                        title = audio.title,
                        artist = audio.artist,
                        durationSec = TrackMatcher.secondsOf(audio.durationText),
                        album = audio.albumName,
                        isExplicit = audio.isExplicit,
                        isVideo = audio.isVideo,
                    ),
                )
                if (warmed != null) {
                    StreamChoice.remember(audio.videoId, warmed, substituted = true)
                    return@runCatching
                }
                // Disabled, or hasn't got it: the tap path falls back to
                // YouTube, so that is what is worth having ready.
                StreamResolver.resolve(audio.videoId)
            }
        }
    }

    companion object {
        /** Today's Top Picks row, kept so the next launch paints it before any request. */
        private const val TOP_PICKS_FILE = "top_picks_v5.json"

        /** Per-addon budget for the Addons search tab; a slow addon is left out, not waited on. */
        private const val ADDON_SEARCH_TIMEOUT_MS = 12_000L
        private const val ADDON_SEARCH_LIMIT = 20

        /** How many Spotify tracks are looked up on YouTube Music at once. */
        private const val SPOTIFY_MATCH_PARALLELISM = 6

        /**
         * How long a keystroke waits before the typeahead is asked about it.
         *
         * Not the search's timer — searches aren't on a timer any more. This
         * one only stops a fast typist spending a round trip per letter, so it
         * wants to be as short as it can be while still collapsing a burst:
         * long enough that "cold" isn't four lookups, short enough that the
         * list is up by the time the thumb has left the key.
         */
        const val SUGGEST_DEBOUNCE_MS = 180L

        /**
         * Debounce for the parallel media-search pipeline. Slightly longer than
         * text suggestions so it doesn't fire on every single keystroke — a
         * full search is heavier than a suggestion request, and the UI only
         * needs a few results to fill the dropdown.
         */
        const val TYPEAHEAD_MEDIA_DEBOUNCE_MS = 350L

        /**
         * Maximum number of live media results shown in the typeahead dropdown.
         * Enough to give variety without making the list unscrollable.
         */
        const val TYPEAHEAD_MAX_RESULTS = 15

        const val SEARCH_CACHE_ENTRIES = 100

        /**
         * How long any one source gets to answer a search.
         *
         * Short on purpose: these run alongside the YouTube search, and their
         * only job is to be *there* when it lands. A home server reached over
         * a VPN that takes eight seconds has effectively not answered, and
         * holding the whole result list for it would make search feel worse
         * for the sake of results the user can still get by searching again.
         */
        const val SOURCE_SEARCH_TIMEOUT_MS = 4000L

        /** Enough to be worth scrolling, short enough not to bury YouTube's own rows. */
        const val SOURCE_SEARCH_LIMIT = 12

        /**
         * What a page with an empty listing says.
         *
         * Named because it is a state one can be got *out* of, not just a
         * message: an own playlist with nothing in it lands here, and adding the
         * first track to it has to be able to tell "this page is empty" apart
         * from "this page failed to load" — see [appendToOpenPlaylist].
         */

        /**
         * What a downloaded playlist's page says once the files under it are
         * gone.
         *
         * A record here outlives the folder it names — the user is expected to
         * manage Downloads with a file manager — so this is a state its page has
         * to be able to reach, not an error. Named because three places say it:
         * the page, its refresh, and the long-press menu that queues it without
         * opening it.
         */

        fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType = when {
            // Built for playlists, but an album downloaded whole opens through
            // the same prefix, and its page should read as the album it is.
            browseId.startsWith(Downloads.PLAYLIST_PREFIX) ->
                Downloads.recordIdOf(browseId)
                    ?.let { Downloads.collections.value[it] }
                    ?.takeIf { !it.playlist }
                    ?.let { BrowseType.ALBUM }
                    ?: BrowseType.PLAYLIST
            browseId.startsWith(LocalGroups.PREFIX) -> LocalGroups.typeOf(browseId) ?: fallback
            browseId.startsWith(OfflinePlaylists.PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith("local:playlist:") -> BrowseType.PLAYLIST
            browseId.startsWith(SPOTIFY_PAGE_PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX) -> BrowseType.ALBUM
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX) -> BrowseType.ARTIST
            browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith(APPLE_MUSIC_ALBUM_PREFIX) -> BrowseType.ALBUM
            browseId.startsWith("UC") -> BrowseType.ARTIST
            browseId.startsWith("MPREb") || browseId.startsWith("VLOLAK") || browseId.startsWith("OLAK") -> BrowseType.ALBUM
            browseId.startsWith("VL") || browseId.startsWith("PL") || browseId.startsWith("RD") -> BrowseType.PLAYLIST
            else -> fallback
        }
    }

    /**
     * A remote file library behind a `local:` page: how to list it and what
     * an empty listing says. One entry per library keeps the detail loader,
     * the refresher and the queue collector from each repeating the switch —
     * a third library adds one line here and nothing anywhere else.
     */
    private data class RemoteLibrary(
        val emptyRes: Int,
        val songs: suspend () -> List<Song>,
    )

    private fun remoteLibrary(browseId: String): RemoteLibrary? = when (browseId) {
        com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.webdav_empty,
                com.music.bitchord.data.webdav.WebDavRepository::getSongs,
            )
        com.music.bitchord.data.smb.SmbConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.smb_empty,
                com.music.bitchord.data.smb.SmbRepository::getSongs,
            )
        else -> null
    }

    private suspend fun remoteSongsState(remote: RemoteLibrary): UiState<List<Song>> =
        com.music.bitchord.data.remote.RemoteListing.state(runCatching { remote.songs() }, text(remote.emptyRes))

    /**
     * Re-reads an open remote-library page after its server settings change.
     * A no-op when the page isn't open — the next visit lists fresh anyway.
     */
    private fun reloadRemoteDetail(browseId: String) {
        if (_detailStack.value.any { page -> page.browseId == browseId }) {
            reloadLocalDetail(browseId)
        }
    }

    data class LibraryArtistAlbumGroup(
        val id: String,
        val title: String,
        val subtitle: String,
        val thumbnailUrl: String?,
        val albumId: String?,
        val songs: List<Song>,
        val isLooseSingles: Boolean = false,
    )

    private val libraryArtistAlbumsCache = mutableMapOf<String, List<LibraryArtistAlbumGroup>>()

    /**
     * Groups a library artist's saved songs into albums and loose singles for
     * Melodic Dark's artist-in-library grid, merging any saved albums by that
     * artist from [libraryState].
     */
    suspend fun loadLibraryArtistAlbumGroups(
        artist: ShelfItem,
        forceRefresh: Boolean = false,
    ): List<LibraryArtistAlbumGroup> {
        val rawId = artist.browseId ?: return emptyList()
        if (!forceRefresh) {
            libraryArtistAlbumsCache[rawId]?.let { return it }
        }
        val app = getApplication<Application>()
        val artistSongs: List<Song> = if (LocalGroups.isArtist(rawId)) {
            val folderId = LocalGroups.folderOf(rawId)
            val allSongs = withContext(Dispatchers.IO) {
                when (folderId) {
                    com.music.bitchord.data.smb.SmbConfig.BROWSE_ID ->
                        runCatching { com.music.bitchord.data.smb.SmbRepository.getSongs() }.getOrDefault(emptyList())
                    com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID ->
                        runCatching { com.music.bitchord.data.webdav.WebDavRepository.getSongs() }.getOrDefault(emptyList())
                    else -> LocalMediaRepository.getLocalMusic(app)
                }
            }
            LocalGroups.songsOf(rawId, allSongs)
        } else {
            val queryId = if (rawId.startsWith("UC")) "MPLA$rawId" else rawId
            val artistPage = YtMusicRepository.artistPage(queryId).getOrNull()
                ?: if (queryId != rawId) YtMusicRepository.artistPage(rawId).getOrNull() else null
            artistPage?.songs.orEmpty()
        }

        val albumBuckets = linkedMapOf<String, MutableList<Song>>()
        val looseSingles = mutableListOf<Song>()
        for (song in artistSongs) {
            val aId = song.albumId?.takeIf { it.isNotBlank() }
            val aName = song.albumName?.takeIf { it.isNotBlank() }
            if (aId == null && aName == null) {
                looseSingles += song
            } else {
                val key = aId ?: "name:${aName!!.trim().lowercase()}"
                albumBuckets.getOrPut(key) { mutableListOf() }.add(song)
            }
        }

        val groups = mutableListOf<LibraryArtistAlbumGroup>()
        val seenIds = hashSetOf<String>()
        val seenTitles = hashSetOf<String>()
        for ((key, bucketSongs) in albumBuckets) {
            val first = bucketSongs.first()
            val albumId = first.albumId?.takeIf { it.isNotBlank() }
            val albumTitle = first.albumName?.takeIf { it.isNotBlank() } ?: text(R.string.album)
            val groupId = albumId ?: "lib_album:$rawId:$key"
            val countText = app.resources.getQuantityString(
                R.plurals.song_count_plural,
                bucketSongs.size,
                bucketSongs.size,
            )
            groups += LibraryArtistAlbumGroup(
                id = groupId,
                title = albumTitle,
                subtitle = countText,
                thumbnailUrl = bucketSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                    ?: artist.thumbnailUrl,
                albumId = albumId,
                songs = bucketSongs,
            )
            albumId?.let { seenIds.add(normalizedPlaylistId(it)) }
            seenTitles.add(albumTitle.trim().lowercase())
        }

        if (!LocalGroups.isArtist(rawId)) {
            // Merge albums from the Library Albums shelf whose artist subtitle matches.
            val libraryAlbums = (_library.value as? UiState.Success)?.data?.shelves
                ?.firstOrNull { it.title == YtMusicRepository.ALBUMS_SHELF }
                ?.items.orEmpty()
            val artistNameLower = artist.title.trim().lowercase()
            for (album in libraryAlbums) {
                val matchesArtist = album.subtitle.trim().lowercase().contains(artistNameLower)
                if (!matchesArtist) continue
                val normId = album.browseId?.let(::normalizedPlaylistId)
                val normTitle = album.title.trim().lowercase()
                if ((normId != null && normId in seenIds) || normTitle in seenTitles) continue
                groups += LibraryArtistAlbumGroup(
                    id = album.browseId ?: "lib_shelf_album:$rawId:$normTitle",
                    title = album.title,
                    subtitle = album.subtitle,
                    thumbnailUrl = album.thumbnailUrl,
                    albumId = album.browseId,
                    songs = emptyList(),
                )
                if (normId != null) seenIds.add(normId)
                seenTitles.add(normTitle)
            }
        }

        if (looseSingles.isNotEmpty()) {
            val countText = app.resources.getQuantityString(
                R.plurals.song_count_plural,
                looseSingles.size,
                looseSingles.size,
            )
            groups += LibraryArtistAlbumGroup(
                id = "lib_singles:$rawId",
                title = text(R.string.melodic_library_artist_singles),
                subtitle = countText,
                thumbnailUrl = looseSingles.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                    ?: artist.thumbnailUrl,
                albumId = null,
                songs = looseSingles,
                isLooseSingles = true,
            )
        }

        libraryArtistAlbumsCache[rawId] = groups
        return groups
    }

    /** Opens a library artist's album filtered exclusively to the songs saved in the user's library. */
    fun openLibraryAlbumSubset(group: LibraryArtistAlbumGroup, artistName: String) {
        val browseId = group.albumId ?: group.id
        if (group.songs.isEmpty() && group.albumId != null) {
            openDetail(
                browseId = group.albumId,
                title = group.title,
                subtitle = group.subtitle.ifBlank { artistName },
                thumbnailUrl = group.thumbnailUrl,
                type = BrowseType.ALBUM,
            )
            return
        }
        val subtitle = if (group.isLooseSingles) {
            artistName
        } else {
            "$artistName • ${group.subtitle}"
        }
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = group.title,
            subtitle = subtitle,
            thumbnailUrl = group.thumbnailUrl,
            songs = UiState.Success(group.songs),
            type = BrowseType.ALBUM,
            library = LibraryState(playlistId = group.albumId.orEmpty(), saved = true),
        )
        val primaryArtist = AlbumRelatedRepository.extractPrimaryArtist(artistName)
        loadAlbumRelatedSections(
            browseId = browseId,
            title = group.title,
            artistName = primaryArtist,
            songs = group.songs,
            artistBrowseId = null,
        )
    }

    fun openLibrarySongs(
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
    ) {
        if (_signedIn.value) {
            openDetail(
                browseId = YtMusicRepository.LIBRARY_SONGS,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                type = BrowseType.PLAYLIST,
            )
        } else {
            openDetail(
                browseId = "local:all",
                title = title,
                subtitle = subtitle,
                thumbnailUrl = null,
            )
        }
    }

    fun openDetail(
        browseId: String,
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
    ) {
        // A fast double tap used to push two identical loading pages and launch
        // two identical browse requests. Besides wasting the connection, both
        // completions then raced to update every matching browse id in the
        // stack. The page is pushed synchronously, so this closes that window
        // without suppressing a deliberate revisit after the first page loads.
        if (_detailStack.value.lastOrNull()?.let {
                it.browseId == browseId && it.songs is UiState.Loading
            } == true
        ) return
        if (browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
            openSpotifyPage(browseId, title, subtitle, thumbnailUrl)
            return
        }
        if (browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX)
        ) {
            openSubsonicPage(browseId, title, subtitle, thumbnailUrl)
            return
        }
        if (browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX)) {
            openAppleMusicPage(browseId, title, subtitle, thumbnailUrl)
            return
        }
        if (browseId.startsWith(APPLE_MUSIC_ALBUM_PREFIX)) {
            openAppleMusicAlbumPage(browseId, title, subtitle, thumbnailUrl)
            return
        }
        val resolved = browseTypeOf(browseId, type)
        val customPlaylistCover = com.music.bitchord.data.PlaylistCovers
            .getCoverUri(getApplication<Application>(), browseId)?.toString()
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = customPlaylistCover ?: thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        if (resolved == BrowseType.ALBUM) {
            val primaryArtist = AlbumRelatedRepository.extractPrimaryArtist(subtitle)
            loadAlbumRelatedSections(
                browseId = browseId,
                title = title,
                artistName = primaryArtist,
                songs = emptyList(),
                artistBrowseId = null,
            )
        }
        viewModelScope.launch {
            var sections = emptyList<HomeShelf>()
            var artistSongsBrowseId: String? = null
            var artistSongsParams: String? = null
            // Callers that open an artist from a track — the player, the
            // long-press menu — only have that track's cover art and its full
            // credit ("A, B & C") to hand, so the page swaps in the artist's
            // own picture and name once they arrive.
            var artwork: String? = null
            var name: String? = null
            /**
             * The credit line, when the page had to supply its own.
             *
             * Only a link tapped outside the app arrives with neither — see
             * [com.music.bitchord.playback.MusicLink]. Every other caller was
             * looking at a card that already said this.
             */
            var credit: String? = null
            var creatorName: String? = null
            var creatorThumbnailUrl: String? = null
            var creatorBrowseId: String? = null
            /** Set when the track list carries on past its first response. */
            var more: String? = null
            /** Tracks YouTube offers to round the playlist out — see [DetailPage.suggestedSongs]. */
            var suggested: List<Song> = emptyList()
            /** Whether this release is already saved — see [DetailPage.library]. */
            var library: LibraryState? = null
            /** YouTube's own "About" blurb — see [DetailPage.description]. */
            var description: String? = null
            /** Artist header stats — see [DetailPage.subscriberCountText]. */
            var subscriberCountText: String? = null
            var monthlyListenerCount: String? = null
            /** Whether this artist is subscribed to — see [DetailPage.subscription]. */
            var subscription: SubscriptionState? = null
            val localPlaylist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
            val remote = remoteLibrary(browseId)
            // A release downloaded whole and opened by its YouTube id — the
            // Playlists shelf, a search hit — used to wait on the network for
            // tracks already on the device, and showed an error with no
            // connection at all. Its downloaded copy goes up first; the
            // online listing replaces it if and when that arrives.
            val onDevice = if (localPlaylist == null && remote == null && !browseId.startsWith("local:")) {
                downloadedCopyOf(browseId)
            } else {
                emptyList()
            }
            if (resolved != BrowseType.ARTIST && onDevice.isNotEmpty()) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId && it.songs is UiState.Loading) it.copy(songs = UiState.Success(onDevice)) else it
                }
            }
            if (localPlaylist != null) {
                name = localPlaylist.title
                val author = localPlaylist.author ?: (if (localPlaylist.applePlaylistId != null) "Apple Music" else null)
                creatorName = author
                val countStr = getApplication<Application>().resources.getQuantityString(
                    R.plurals.song_count_plural,
                    localPlaylist.songs.size,
                    localPlaylist.songs.size,
                )
                credit = if (author != null) "$author • $countStr" else countStr
                artwork = localPlaylist.customCoverUri
                    ?: localPlaylist.coverUrl
                    ?: com.music.bitchord.data.PlaylistCovers.getCoverUri(getApplication<Application>(), localPlaylist.id)?.toString()
                    ?: localPlaylist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                val isExternal = localPlaylist.applePlaylistId != null || !localPlaylist.author.isNullOrBlank()
                if (isExternal) {
                    val pId = localPlaylist.applePlaylistId ?: localPlaylist.id
                    library = LibraryState(playlistId = pId, saved = true)
                }
            }
            // Named by the store rather than by whatever opened it, which
            // may be a "Playing from" label from before a rename.
            OfflinePlaylists.get(browseId)?.let { name = it.title }
            val local = localPageState(browseId)
            // Reopened by id alone — the player's "Playing from" — a page off
            // the device arrives with only its title, and offline nothing from
            // YouTube or Apple ever lends it a cover. It takes the cover and
            // credit its own card had instead.
            if (local is UiState.Success) {
                val record = Downloads.recordIdOf(browseId)?.let { Downloads.collections.value[it] }
                val group = LocalGroups.groupOf(browseId, local.data)
                if (thumbnailUrl == null && artwork == null) artwork = record?.thumbnailUrl ?: group?.thumbnailUrl
                if (subtitle.isBlank() && credit == null) credit = (record?.subtitle ?: group?.subtitle)?.ifBlank { null }
            }
            val state = when {
                local != null -> local
                resolved == BrowseType.ARTIST -> {
                    YtMusicRepository.artistPage(browseId).fold(
                        onSuccess = { page ->
                            sections = page.sections
                            artistSongsBrowseId = page.moreSongsBrowseId
                            artistSongsParams = page.moreSongsParams
                            artwork = page.thumbnailUrl
                            name = page.name
                            description = page.description
                            subscriberCountText = page.subscriberCountText
                            monthlyListenerCount = page.monthlyListenerCount
                            subscription = page.subscription
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here))
                            } else {
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
                else -> {
                    YtMusicRepository.browseSongs(browseId).fold(
                        onSuccess = { page ->
                            // Free here — the page that returned these rows is
                            // the one thing that states who made the playlist,
                            // so its own menu never has to go and ask. Recorded
                            // even when the listing came back empty.
                            page.owned?.let { setPlaylistOwned(browseId, it) }
                            // Only for the caller that had nothing: a card's own
                            // title is what the user just tapped, and must not
                            // be swapped for the header's wording underneath them.
                            page.header?.let { header ->
                                creatorName = header.creatorName
                                creatorThumbnailUrl = header.creatorThumbnailUrl
                                creatorBrowseId = header.creatorBrowseId
                                if (title.isBlank()) name = header.title
                                // Album cards often only carry the artist, while
                                // the page header also carries the release year.
                                // Prefer that richer line so the year appears
                                // directly below the artist on the album page.
                                if (resolved == BrowseType.ALBUM && header.subtitle.isNotBlank()) {
                                    credit = header.subtitle
                                } else if (subtitle.isBlank()) {
                                    credit = header.subtitle
                                }
                                if (thumbnailUrl == null) artwork = header.thumbnailUrl
                            }
                            description = page.description
                            if (page.songs.isEmpty()) {
                                val fallback = pendingPlaylistSongs[browseId] ?: pendingPlaylistSongs[browseId.removePrefix("VL")]
                                val librarySongsFallback = if (browseId == YtMusicRepository.LIBRARY_SONGS) {
                                    (_library.value as? UiState.Success)?.data?.let { lib ->
                                        (lib.librarySongs + lib.likedSongs).distinctBy { it.videoId }
                                    }
                                } else null
                                if (!fallback.isNullOrEmpty()) {
                                    UiState.Success(fallback.withArtwork(thumbnailUrl ?: artwork))
                                } else if (!librarySongsFallback.isNullOrEmpty()) {
                                    UiState.Success(librarySongsFallback.withArtwork(thumbnailUrl ?: artwork))
                                } else {
                                    UiState.Error(text(R.string.no_tracks_here))
                                }
                            } else {
                                pendingPlaylistSongs.remove(browseId)
                                pendingPlaylistSongs.remove(browseId.removePrefix("VL"))
                                more = page.continuation
                                suggested = page.suggested.withArtwork(thumbnailUrl ?: artwork)
                                val appleId = PlaylistMotionStore.getApplePlaylistId(browseId)
                                    ?: PlaylistMotionStore.getApplePlaylistId(normalizedPlaylistId(browseId))
                                library = if (appleId != null) {
                                    val isSaved = LocalPlaylistStore.playlists.value.any { it.applePlaylistId == appleId } ||
                                        _playlists.value.any {
                                            normalizedPlaylistId(it.playlistId) == normalizedPlaylistId(browseId) ||
                                            PlaylistMotionStore.getApplePlaylistId(it.browseId) == appleId ||
                                            PlaylistMotionStore.getApplePlaylistId(it.playlistId) == appleId
                                        }
                                    LibraryState(playlistId = appleId, saved = isSaved)
                                } else {
                                    page.library ?: if (resolved == BrowseType.PLAYLIST && !browseId.startsWith("local:")) {
                                        val norm = normalizedPlaylistId(browseId)
                                        val isOwned = _playlistOwned.value[browseId] == true || _playlistOwned.value["VL$norm"] == true
                                        if (!isOwned) {
                                            val saved = _playlists.value.any { normalizedPlaylistId(it.playlistId) == norm }
                                            LibraryState(playlistId = norm, saved = saved)
                                        } else null
                                    } else null
                                }
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
            }
            val pendingLiked = if (browseId == YtMusicRepository.LIKED_MUSIC) {
                pendingLikedAdds[browseId]?.values?.toList().orEmpty()
            } else {
                emptyList()
            }
            val stateWithPendingLikes = when {
                pendingLiked.isEmpty() -> state
                state is UiState.Success -> {
                    pendingLikedAdds.remove(browseId)
                    val existingIds = state.data.mapTo(HashSet()) { it.videoId }
                    UiState.Success(
                        pendingLiked.filterNot { it.videoId in existingIds } + state.data,
                    )
                }
                state is UiState.Error && state.message == text(R.string.no_tracks_here) -> {
                    pendingLikedAdds.remove(browseId)
                    UiState.Success(pendingLiked)
                }
                else -> state
            }
            // Update by id — the user may have pushed another page meanwhile.
            // A page showing its downloaded copy takes only a real listing: a
            // failed or empty fetch leaves the downloaded tracks up.
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId &&
                    (it.songs is UiState.Loading || (onDevice.isNotEmpty() && state is UiState.Success))
                ) {
                    val norm = normalizedPlaylistId(browseId)
                    val isOwned = _playlistOwned.value[browseId] == true || _playlistOwned.value["VL$norm"] == true
                    val isEditable = !isExternalPlaylist(browseId, name ?: it.title, credit ?: it.subtitle) &&
                        (isOwned || (browseId == "VLLM" && _signedIn.value))
                    it.copy(
                        songs = stateWithPendingLikes,
                        sections = sections,
                        artistSongsBrowseId = artistSongsBrowseId,
                        artistSongsParams = artistSongsParams,
                        thumbnailUrl = com.music.bitchord.data.PlaylistCovers
                            .getCoverUri(getApplication<Application>(), browseId)?.toString()
                            ?: artwork ?: it.thumbnailUrl,
                        title = name ?: it.title,
                        subtitle = credit ?: it.subtitle,
                        creatorName = creatorName ?: it.creatorName,
                        creatorThumbnailUrl = creatorThumbnailUrl ?: it.creatorThumbnailUrl,
                        creatorBrowseId = creatorBrowseId ?: it.creatorBrowseId,
                        suggestedSongs = suggested,
                        continuation = more,
                        library = library,
                        description = description,
                        subscriberCountText = subscriberCountText,
                        monthlyListenerCount = monthlyListenerCount,
                        subscription = subscription,
                        isEditableUserPlaylist = isEditable,
                    )
                } else {
                    it
                }
            }
            if (stateWithPendingLikes is UiState.Success) {
                _playlists.value.firstOrNull {
                    normalizedPlaylistId(it.playlistId) == normalizedPlaylistId(browseId)
                }?.let { ownedPlaylist ->
                    setPlaylistSongCount(ownedPlaylist, stateWithPendingLikes.data.size)
                }
                if (resolved == BrowseType.PLAYLIST && stateWithPendingLikes.data.isNotEmpty()) {
                    loadPlaylistRecommendations(browseId, name ?: title, stateWithPendingLikes.data, curatorName = credit ?: subtitle)
                    refreshPlaylistCoverIfStale(browseId, name ?: title, stateWithPendingLikes.data.firstOrNull())
                }
            }
            // Only once the first page is on screen: [fillIn] appends to it,
            // and has nothing to append to before this.
            more?.let { fillIn(browseId, it, thumbnailUrl ?: artwork) }
        }
    }

    /**
     * A Spotify playlist opened as an ordinary playlist page.
     *
     * Spotify's rows go up as soon as they are read, each marked as still
     * waiting on its YouTube Music version (see [isMatchPending]); the matches
     * then arrive in order and swap the rows in place, so the page is usable
     * before the last song has been found.
     */
    private fun openSubsonicPage(browseId: String, title: String, subtitle: String, thumbnailUrl: String?) {
        val isAlbum = browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX)
        val isArtist = browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX)
        val itemId = when {
            isAlbum -> browseId.removePrefix(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX)
            isArtist -> browseId.removePrefix(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX)
            else -> browseId.removePrefix(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX)
        }
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = when {
                isAlbum -> BrowseType.ALBUM
                isArtist -> BrowseType.ARTIST
                else -> BrowseType.PLAYLIST
            },
        )
        viewModelScope.launch {
            runCatching {
                when {
                    isAlbum -> {
                        val (album, songs) = com.music.bitchord.data.subsonic.Subsonic.album(itemId)
                        Triple(
                            album.cover ?: thumbnailUrl,
                            album.artist.ifBlank { subtitle },
                            album.year?.takeIf { it > 0 }?.toString(),
                        ) to (songs to emptyList<HomeShelf>())
                    }
                    isArtist -> {
                        val (artist, albums) = com.music.bitchord.data.subsonic.Subsonic.artist(itemId)
                        val top = runCatching {
                            com.music.bitchord.data.subsonic.Subsonic.topSongs(artist.name)
                        }.getOrDefault(emptyList())
                        val songs = if (top.isNotEmpty()) {
                            top
                        } else {
                            albums.take(3).flatMap { alb ->
                                runCatching {
                                    com.music.bitchord.data.subsonic.Subsonic.album(alb.id).second
                                }.getOrDefault(emptyList())
                            }
                        }
                        val sections = if (albums.isNotEmpty()) {
                            listOf(
                                HomeShelf(
                                    title = text(R.string.albums),
                                    items = albums.map { alb ->
                                        ShelfItem(
                                            title = alb.name,
                                            subtitle = alb.artist.ifBlank { artist.name },
                                            thumbnailUrl = alb.cover,
                                            videoId = null,
                                            browseId = com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX + alb.id,
                                        )
                                    },
                                ),
                            )
                        } else {
                            emptyList()
                        }
                        Triple(
                            artist.cover ?: albums.firstOrNull()?.cover ?: thumbnailUrl,
                            subtitle,
                            null as String?,
                        ) to (songs to sections)
                    }
                    else -> {
                        val (playlist, songs) = com.music.bitchord.data.subsonic.Subsonic.playlist(itemId)
                        Triple(
                            playlist.cover ?: thumbnailUrl,
                            subtitle,
                            null as String?,
                        ) to (songs to emptyList<HomeShelf>())
                    }
                }
            }.onSuccess { (meta, payload) ->
                val (cover, resolvedSubtitle, year) = meta
                val (songs, sections) = payload
                _detailStack.value = _detailStack.value.map { page ->
                    if (page.browseId == browseId) {
                        val displaySubtitle = if (!year.isNullOrBlank() && resolvedSubtitle.isNotBlank()) {
                            "$resolvedSubtitle · $year"
                        } else {
                            resolvedSubtitle.ifBlank { year.orEmpty() }
                        }
                        page.copy(
                            subtitle = displaySubtitle,
                            thumbnailUrl = cover,
                            songs = UiState.Success(songs),
                            sections = sections,
                        )
                    } else page
                }
            }.onFailure { err ->
                _detailStack.value = _detailStack.value.map { page ->
                    if (page.browseId == browseId) {
                        page.copy(songs = UiState.Error(err.message ?: text(R.string.failed)))
                    } else page
                }
            }
        }
    }

    private fun openSpotifyPage(browseId: String, title: String, subtitle: String, thumbnailUrl: String?) {
        val playlistId = browseId.removePrefix(SPOTIFY_PAGE_PREFIX)
        val cachedDescription = SpotifyLibrary.cachedPlaylists.value
            .firstOrNull { it.id == playlistId }
            ?.description
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = BrowseType.PLAYLIST,
            description = cachedDescription,
        )
        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun setSongs(songs: UiState<List<Song>>) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(songs = songs) else it
                }
            }
            // The list only had a thumbnail; the full-size cover and description
            // replace it once this page has asked for it.
            launch {
                val (cover, desc) = runCatching { SpotifyLibrary.playlistMetadata(playlistId) }.getOrNull() ?: return@launch
                if (cover == null && desc == null) return@launch
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) {
                        it.copy(
                            thumbnailUrl = cover ?: it.thumbnailUrl,
                            description = desc ?: it.description,
                        )
                    } else it
                }
            }
            val tracks = runCatching {
                SpotifyLibrary.tracks(playlistId) { soFar ->
                    setSongs(UiState.Success(soFar.map { it.asPendingSong() }))
                }
            }.getOrElse {
                setSongs(UiState.Error(it.message ?: text(R.string.failed)))
                return@launch
            }
            if (tracks.isEmpty()) {
                setSongs(UiState.Error(text(R.string.spotify_empty_tracks)))
                return@launch
            }
            loadPlaylistRecommendations(browseId, title, tracks.map { it.asPendingSong() }, curatorName = subtitle)
            val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
            coroutineScope {
                tracks.forEachIndexed { index, track ->
                    launch {
                        gate.withPermit {
                            if (!open()) return@withPermit
                            val match = runCatching { SpotifyImporter.matchTrack(track) }.getOrNull()
                            val found = match?.copy(thumbnailUrl = match.thumbnailUrl ?: track.imageUrl)
                                ?: track.asPendingSong().let {
                                    it.copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                                }
                            _detailStack.value = _detailStack.value.map { page ->
                                val list = (page.songs as? UiState.Success<List<Song>>)?.data
                                if (page.browseId == browseId && list != null && index < list.size) {
                                    page.copy(songs = UiState.Success(list.toMutableList().also { it[index] = found }))
                                } else page
                            }
                        }
                    }
                }
            }
        }
    }

    private fun SpotifyTrack.asPendingSong() = Song(
        videoId = SPOTIFY_PENDING_PREFIX + id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60000, ms / 1000 % 60)
        },
        albumName = album,
    )

    private data class CachedApplePlaylist(
        val songs: List<Song>,
        val name: String,
        val curator: String,
        val coverUrl: String?,
        val description: String?,
        val motionVideoUrl: String?,
        val timestamp: Long = System.currentTimeMillis(),
    )

    private val applePlaylistCache = ConcurrentHashMap<String, CachedApplePlaylist>()
    /** Latest cumulative Apple Music playlist snapshot, kept while the library entity is created. */
    private val applePlaylistLatestSongs = ConcurrentHashMap<String, List<Song>>()
    private val applePlaylistSyncMutexes = ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()

    private fun isStrictAlbumTitleMatch(appleTitle: String, candidateTitle: String): Boolean {
        fun normalize(text: String): String {
            val nfd = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        val normApple = normalize(appleTitle)
        val normCand = normalize(candidateTitle)
        if (normApple.isEmpty() || normCand.isEmpty()) return false
        if (normApple == normCand) return true
        if (normApple.contains(normCand) && normCand.length >= 6) return true
        if (normCand.contains(normApple) && normApple.length >= 6) return true

        val appleWords = normApple.split(" ").filter { it.length > 2 }.toSet()
        val candWords = normCand.split(" ").filter { it.length > 2 }.toSet()
        if (appleWords.isEmpty() || candWords.isEmpty()) return false

        val common = appleWords.intersect(candWords)
        val ratio = common.size.toFloat() / appleWords.size
        return (ratio >= 0.6f && common.size >= 2) || (appleWords.size == 1 && common.isNotEmpty())
    }

    private fun openAppleMusicPage(
        browseId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
    ) {
        val resolved = BrowseType.PLAYLIST
        val raw = browseId.removePrefix(APPLE_MUSIC_PAGE_PREFIX)
        val storefront = if (raw.contains(":")) raw.substringBefore(":") else "us"
        val playlistId = if (raw.contains(":")) raw.substringAfter(":") else raw

        // Check 30-min in-memory cache for instant opening
        val now = System.currentTimeMillis()
        val cached = applePlaylistCache[browseId]
        if (cached != null && now - cached.timestamp < 30 * 60 * 1000L && cached.songs.isNotEmpty()) {
            PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = browseId,
                motionVideoUrl = cached.motionVideoUrl,
                coverUrl = cached.coverUrl,
                applePlaylistId = playlistId,
                storefront = storefront,
                description = cached.description,
            )
            val isSavedInLibrary = LocalPlaylistStore.playlists.value.any { it.applePlaylistId == playlistId } ||
                _playlists.value.any {
                    it.browseId == browseId ||
                    PlaylistMotionStore.getApplePlaylistId(it.browseId) == playlistId ||
                    PlaylistMotionStore.getApplePlaylistId(it.playlistId) == playlistId
                }
            _detailStack.value += DetailPage(
                browseId = browseId,
                title = cached.name,
                subtitle = cached.curator.ifBlank { subtitle },
                thumbnailUrl = cached.coverUrl ?: thumbnailUrl,
                description = cached.description,
                motionVideoUrl = cached.motionVideoUrl,
                songs = UiState.Success(cached.songs),
                type = resolved,
                library = LibraryState(playlistId = playlistId, saved = isSavedInLibrary),
            )
            loadPlaylistRecommendations(browseId, cached.name, cached.songs, curatorName = cached.curator)
            return
        }

        // Cache miss: Push placeholder loading page
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        viewModelScope.launch {
            fun setPage(transform: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) transform(it) else it
                }
            }

            val applePlaylist = runCatching {
                AppleMusicPlaylistClient.fetchPlaylist(storefront, playlistId)
            }.getOrNull()

            if (applePlaylist == null) {
                setPage { it.copy(songs = UiState.Error(text(R.string.failed))) }
                return@launch
            }

            PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = browseId,
                motionVideoUrl = applePlaylist.motionVideoUrl,
                coverUrl = applePlaylist.coverUrl,
                applePlaylistId = playlistId,
                storefront = storefront,
                description = applePlaylist.description,
                author = applePlaylist.curator.takeIf(String::isNotBlank),
            )
            PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = playlistId,
                motionVideoUrl = applePlaylist.motionVideoUrl,
                coverUrl = applePlaylist.coverUrl,
                applePlaylistId = playlistId,
                storefront = storefront,
                description = applePlaylist.description,
                author = applePlaylist.curator.takeIf(String::isNotBlank),
            )

            val isSavedInLibrary = LocalPlaylistStore.playlists.value.any { it.applePlaylistId == playlistId } ||
                _playlists.value.any {
                    it.browseId == browseId ||
                    PlaylistMotionStore.getApplePlaylistId(it.browseId) == playlistId ||
                    PlaylistMotionStore.getApplePlaylistId(it.playlistId) == playlistId
                }

            setPage { page ->
                page.copy(
                    title = applePlaylist.name,
                    subtitle = applePlaylist.curator.ifBlank {
                        getApplication<Application>().getString(R.string.apple_music_import_track_count, applePlaylist.tracks.size)
                    },
                    thumbnailUrl = applePlaylist.coverUrl ?: page.thumbnailUrl,
                    description = applePlaylist.description,
                    motionVideoUrl = applePlaylist.motionVideoUrl,
                    continuation = APPLE_MUSIC_TRACKS_PENDING,
                    library = LibraryState(playlistId = playlistId, saved = isSavedInLibrary),
                    isEditableUserPlaylist = false,
                )
            }

            // Progressive resolution: initial batch of 20 shows in ~1-1.5s
            val (matchedSongs, _) = runCatching {
                AppleMusicPlaylistRepository.resolveAndMatchTracksProgressive(
                    tracks = applePlaylist.tracks,
                    initialBatchSize = 20,
                    concurrency = 8,
                    onInitialBatchReady = { batchSongs ->
                        if (batchSongs.isNotEmpty()) {
                            setPage { it.copy(songs = UiState.Success(batchSongs)) }
                        }
                    },
                    onProgressiveUpdate = { currentSongs ->
                        if (currentSongs.isNotEmpty()) {
                            setPage { it.copy(songs = UiState.Success(currentSongs)) }
                            syncSavedApplePlaylistTracks(playlistId, currentSongs)
                        }
                    },
                )
            }.getOrElse { Pair(emptyList(), emptyList()) }

            if (matchedSongs.isEmpty()) {
                setPage { it.copy(songs = UiState.Error(text(R.string.no_tracks_here)), continuation = null) }
                Downloads.finishCollectionRequest(browseId)
            } else {
                setPage { it.copy(songs = UiState.Success(matchedSongs), continuation = null) }
                syncSavedApplePlaylistTracks(playlistId, matchedSongs, complete = true)
                loadPlaylistRecommendations(browseId, applePlaylist.name, matchedSongs, curatorName = applePlaylist.curator)
                // Save in memory cache for instant future loads
                applePlaylistCache[browseId] = CachedApplePlaylist(
                    songs = matchedSongs,
                    name = applePlaylist.name,
                    curator = applePlaylist.curator,
                    coverUrl = applePlaylist.coverUrl,
                    description = applePlaylist.description,
                    motionVideoUrl = applePlaylist.motionVideoUrl,
                    timestamp = System.currentTimeMillis(),
                )
            }
        }
    }

    private val playlistRecommendationsCache = ConcurrentHashMap<String, List<ShelfItem>>()
    private val inFlightRecommendations = ConcurrentHashMap<String, Job>()

    fun loadPlaylistRecommendations(
        browseId: String,
        title: String,
        songs: List<Song>,
        curatorName: String? = null,
    ) {
        if (browseId.isBlank() || songs.isEmpty()) return

        val cached = playlistRecommendationsCache[browseId]
        if (!cached.isNullOrEmpty()) {
            _detailStack.value = _detailStack.value.map { page ->
                if (page.browseId == browseId && page.relatedPlaylists.isEmpty()) {
                    page.copy(relatedPlaylists = cached)
                } else page
            }
            return
        }

        if (inFlightRecommendations[browseId]?.isActive == true) return

        inFlightRecommendations[browseId] = viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Extract top 3-4 distinct artists from playlist songs
                val artistCounts = LinkedHashMap<String, Int>()
                songs.forEach { song ->
                    if (song.artists.isNotEmpty()) {
                        song.artists.forEach { ref ->
                            val name = ref.name.trim()
                            if (name.isNotBlank()) {
                                artistCounts[name] = (artistCounts[name] ?: 0) + 1
                            }
                        }
                    } else {
                        val rawArtist = song.artist.trim()
                        if (rawArtist.isNotBlank()) {
                            val parts = rawArtist.split(Regex("[,&/]|\\bfeat\\.?\\b|\\bft\\.?\\b", RegexOption.IGNORE_CASE))
                            parts.forEach { p ->
                                val name = p.trim()
                                if (name.length > 1) {
                                    artistCounts[name] = (artistCounts[name] ?: 0) + 1
                                }
                            }
                        }
                    }
                }
                val topArtists = artistCounts.entries
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .filter { it.isNotBlank() && it.length > 1 }
                    .take(4) // 3-4 distinct artists for diverse representation

                // 2. Detect dominant genre & storefront
                val combinedCorpus = (topArtists.joinToString(" ") + " " + title + " " + (curatorName ?: "") + " " + songs.take(12).joinToString(" ") { it.title }).lowercase(Locale.ROOT)
                val detectedGenre = detectPlaylistGenre(combinedCorpus, curatorName, title)
                val targetStorefront = when (detectedGenre) {
                    PlaylistGenre.ROCK_INDIE_ALT, PlaylistGenre.HIP_HOP_RNB -> "us"
                    PlaylistGenre.VALLENATO -> "co"
                    PlaylistGenre.REGIONAL_MEXICANO -> "mx"
                    else -> AppleMusicEditorialRepository.defaultStorefront()
                }

                val normCurrent = normalizedPlaylistId(browseId)
                fun isCurrentPlaylist(bid: String?, itemTitle: String): Boolean {
                    bid ?: return false
                    if (bid == browseId) return true
                    if (normalizedPlaylistId(bid) == normCurrent) return true
                    if (itemTitle.trim().equals(title.trim(), ignoreCase = true)) return true
                    return false
                }

                // 3a. Source 1: Editorial multi-artist playlists by Genre/Vibe (Apple Music) ~5-6 cards
                val genreAppleDeferred = async {
                    val genreQueries = mutableListOf<String>()
                    val rawCurator = curatorName?.trim().orEmpty()
                    if (rawCurator.isNotBlank() && rawCurator.contains("Apple Music", ignoreCase = true)) {
                        val descriptor = rawCurator.replace(Regex("(?i)Apple Music\\s*"), "").trim()
                        if (descriptor.isNotBlank()) {
                            genreQueries.add(descriptor)
                        }
                        genreQueries.add(rawCurator)
                    }
                    genreQueries.addAll(deduceGenreQueries(detectedGenre, title))

                    val collected = mutableListOf<ShelfItem>()
                    val seenIds = mutableSetOf<String>()
                    val seenTitles = mutableSetOf<String>()
                    val artistFreq = mutableMapOf<String, Int>()

                    for (q in genreQueries.distinct().take(6)) {
                        var results = runCatching {
                            AppleMusicEditorialRepository.searchPlaylists(q, limit = 8, storefront = targetStorefront)
                        }.getOrNull().orEmpty()

                        if (results.size < 4 && targetStorefront != "us" && (detectedGenre == PlaylistGenre.ROCK_INDIE_ALT || detectedGenre == PlaylistGenre.HIP_HOP_RNB)) {
                            val usResults = runCatching {
                                AppleMusicEditorialRepository.searchPlaylists(q, limit = 8, storefront = "us")
                            }.getOrNull().orEmpty()
                            results = (results + usResults).distinctBy { it.id }
                        }

                        for (item in results) {
                            val art = item.thumbnailUrl
                            val itemTitle = item.title
                            val itemCurator = item.subtitle
                            val itemBid = "apple:playlist:${item.storefront}:${item.id}"
                            val normTitle = itemTitle.trim().lowercase(Locale.ROOT)

                            if (!AppleMusicEditorialRepository.isValidArtworkUrl(art)) continue
                            if (isCurrentPlaylist(itemBid, itemTitle)) continue
                            if (isNonMusicOrSpamPlaylist(itemTitle)) continue
                            if (isGenericChart(itemTitle, detectedGenre)) continue
                            if (!isCoherentWithGenre(itemTitle, itemCurator, detectedGenre)) continue

                            // Strict artist diversity: max 1 per artist in genre playlists
                            val detectedArtist = extractArtistFromTitle(itemTitle, topArtists)
                            if (detectedArtist != null) {
                                val currentCount = artistFreq[detectedArtist] ?: 0
                                if (currentCount >= 1) continue
                                artistFreq[detectedArtist] = currentCount + 1
                            }

                            if (!seenIds.add(itemBid) || !seenTitles.add(normTitle)) continue

                            collected.add(
                                ShelfItem(
                                    title = itemTitle,
                                    subtitle = itemCurator.ifBlank { "Apple Music" },
                                    thumbnailUrl = art,
                                    videoId = null,
                                    browseId = itemBid,
                                    isVideo = false,
                                )
                            )
                            if (collected.size >= 8) break
                        }
                        if (collected.size >= 8) break
                    }
                    collected.sortedByDescending { it.subtitle.lowercase(Locale.ROOT).contains("apple") }.take(6)
                }

                // 3b. Source 2: Distinct artist playlists (strictly 1 playlist per distinct artist from Apple Music) ~3-4 cards
                val artistAppleDeferred = async {
                    val distinctArtistItems = mutableListOf<ShelfItem>()
                    val seenArtistIds = mutableSetOf<String>()
                    val seenArtistTitles = mutableSetOf<String>()

                    for (artist in topArtists) {
                        if (distinctArtistItems.size >= 4) break
                        val queries = listOf("$artist Essentials", artist)
                        var pickedForArtist: ShelfItem? = null

                        for (q in queries) {
                            val hits = runCatching {
                                AppleMusicEditorialRepository.searchPlaylists(q, limit = 6, storefront = targetStorefront)
                            }.getOrNull().orEmpty()

                            for (item in hits) {
                                val art = item.thumbnailUrl
                                val itemTitle = item.title
                                val itemCurator = item.subtitle
                                val itemBid = "apple:playlist:${item.storefront}:${item.id}"
                                val normTitle = itemTitle.trim().lowercase(Locale.ROOT)

                                if (!AppleMusicEditorialRepository.isValidArtworkUrl(art)) continue
                                if (isCurrentPlaylist(itemBid, itemTitle)) continue
                                if (isNonMusicOrSpamPlaylist(itemTitle)) continue
                                if (isGenericChart(itemTitle, detectedGenre)) continue
                                if (!isCoherentWithGenre(itemTitle, itemCurator, detectedGenre)) continue
                                if (seenArtistIds.contains(itemBid) || seenArtistTitles.contains(normTitle)) continue

                                val lowerArtist = artist.lowercase(Locale.ROOT)
                                val matchesArtist = normTitle.contains(lowerArtist) ||
                                    itemCurator.lowercase(Locale.ROOT).contains(lowerArtist)

                                if (matchesArtist) {
                                    pickedForArtist = ShelfItem(
                                        title = itemTitle,
                                        subtitle = itemCurator.ifBlank { "Apple Music" },
                                        thumbnailUrl = art,
                                        videoId = null,
                                        browseId = itemBid,
                                        isVideo = false,
                                    )
                                    seenArtistIds.add(itemBid)
                                    seenArtistTitles.add(normTitle)
                                    break
                                }
                            }
                            if (pickedForArtist != null) break
                        }

                        if (pickedForArtist != null) {
                            distinctArtistItems.add(pickedForArtist)
                        }
                    }
                    distinctArtistItems
                }

                // 3c. Source 3: YouTube Music / Community playlists (combining artists, filtering junk/single words) ~2 cards (~20%)
                val ytDeferred = async {
                    val rawYtItems = mutableListOf<ShelfItem>()

                    val ytQueries = mutableListOf<String>()
                    if (topArtists.size >= 2) {
                        ytQueries.add("${topArtists[0]} ${topArtists[1]} playlist")
                        ytQueries.add("${topArtists[0]} ${topArtists[1]} mix")
                        if (topArtists.size >= 3) {
                            ytQueries.add("${topArtists[0]} ${topArtists[2]} mix")
                        }
                    } else if (topArtists.isNotEmpty()) {
                        ytQueries.add("${topArtists[0]} mix")
                        ytQueries.add("${topArtists[0]} playlist")
                    }

                    if (browseId.startsWith("VL") || browseId.startsWith("PL") || browseId.startsWith("RDAMPL")) {
                        val relatedFromBrowse = runCatching {
                            val res = Innertube.browse(if (browseId.startsWith("VL")) browseId else "VL$browseId")
                            val shelves = InnertubeParser.parseHomeContinuation(res)
                            shelves.flatMap { it.items }.filter { item ->
                                val bid = item.browseId
                                bid != null && (bid.startsWith("VL") || bid.startsWith("PL") || bid.startsWith("RDAMPL")) &&
                                    !item.thumbnailUrl.isNullOrBlank() &&
                                    !isCurrentPlaylist(bid, item.title)
                            }
                        }.getOrNull().orEmpty()
                        rawYtItems.addAll(relatedFromBrowse)
                    }

                    for (q in ytQueries.distinct()) {
                        if (rawYtItems.size >= 12) break
                        val searchHit = runCatching {
                            YtMusicRepository.search(q, SearchFilter.PLAYLISTS).getOrNull().orEmpty()
                        }.getOrNull().orEmpty()
                        val parsedPlaylists = searchHit.filterIsInstance<SearchResult.Browse>()
                            .map { it.item }
                            .filter {
                                it.type == BrowseType.PLAYLIST &&
                                    !it.thumbnailUrl.isNullOrBlank() &&
                                    !isCurrentPlaylist(it.browseId, it.title)
                            }
                            .map {
                                ShelfItem(
                                    title = it.title,
                                    subtitle = it.subtitle.ifBlank { "YouTube Music" },
                                    thumbnailUrl = it.thumbnailUrl,
                                    videoId = null,
                                    browseId = it.browseId,
                                    isVideo = false,
                                )
                            }
                        rawYtItems.addAll(parsedPlaylists)
                    }

                    val cleanYt = mutableListOf<ShelfItem>()
                    val seenYtIds = mutableSetOf<String>()
                    val seenYtTitles = mutableSetOf<String>()

                    for (item in rawYtItems) {
                        val bid = item.browseId ?: continue
                        val normTitle = item.title.trim().lowercase(Locale.ROOT)
                        val words = item.title.trim().split(Regex("\\s+"))
                        if (words.size <= 1) continue
                        if (isYtJunkPlaylist(item.title, item.subtitle)) continue
                        if (isNonMusicOrSpamPlaylist(item.title)) continue
                        if (isGenericChart(item.title, detectedGenre)) continue
                        if (!isCoherentWithGenre(item.title, item.subtitle, detectedGenre)) continue
                        if (!seenYtIds.add(bid) || !seenYtTitles.add(normTitle)) continue
                        cleanYt.add(item)
                        if (cleanYt.size >= 2) break
                    }
                    cleanYt
                }

                val genreAppleList = genreAppleDeferred.await()
                val artistAppleList = artistAppleDeferred.await()
                val ytList = ytDeferred.await()

                // 4. Balanced mixture assembly: 80% Apple Music (Genre + Artists) / 20% YouTube Music (10-12 total)
                val targetTotal = 12
                val ytCount = minOf(2, ytList.size)
                val selectedYt = ytList.take(ytCount)

                val finalGenreList = mutableListOf<ShelfItem>()
                val finalArtistList = mutableListOf<ShelfItem>()
                val artistGlobalCount = mutableMapOf<String, Int>()

                // First register distinct artist playlists (guarantees representation of 3-4 different artists)
                for (item in artistAppleList) {
                    val art = extractArtistFromTitle(item.title, topArtists)
                    if (art != null) {
                        artistGlobalCount[art] = (artistGlobalCount[art] ?: 0) + 1
                    }
                    finalArtistList.add(item)
                }

                // Add genre playlists, respecting the strict max 1 per artist limit
                for (item in genreAppleList) {
                    val art = extractArtistFromTitle(item.title, topArtists)
                    if (art != null) {
                        val count = artistGlobalCount[art] ?: 0
                        if (count >= 1) continue
                        artistGlobalCount[art] = count + 1
                    }
                    finalGenreList.add(item)
                }

                // Interleave smoothly: Genre AM, Artist AM, Genre AM, YT, Genre AM, Artist AM...
                val interleaved = mutableListOf<ShelfItem>()
                var gIdx = 0
                var aIdx = 0
                var yIdx = 0

                while (interleaved.size < targetTotal && (gIdx < finalGenreList.size || aIdx < finalArtistList.size || yIdx < selectedYt.size)) {
                    // Place YouTube Music at positions 3 and 7
                    if ((interleaved.size == 3 || interleaved.size == 7) && yIdx < selectedYt.size) {
                        interleaved.add(selectedYt[yIdx++])
                        continue
                    }

                    if (gIdx < finalGenreList.size && (aIdx >= finalArtistList.size || interleaved.size % 2 == 0)) {
                        interleaved.add(finalGenreList[gIdx++])
                    } else if (aIdx < finalArtistList.size) {
                        interleaved.add(finalArtistList[aIdx++])
                    } else if (gIdx < finalGenreList.size) {
                        interleaved.add(finalGenreList[gIdx++])
                    } else if (yIdx < selectedYt.size) {
                        interleaved.add(selectedYt[yIdx++])
                    } else {
                        break
                    }
                }

                // 5. Ensure no two consecutive playlists feature the same artist
                val finalPlaylists = ensureNoConsecutiveArtists(interleaved, topArtists).take(targetTotal)

                if (finalPlaylists.isNotEmpty()) {
                    playlistRecommendationsCache[browseId] = finalPlaylists
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId == browseId) {
                            page.copy(relatedPlaylists = finalPlaylists)
                        } else page
                    }
                }
            } catch (_: Exception) {
                // Non-fatal recommendation failure
            } finally {
                inFlightRecommendations.remove(browseId)
            }
        }
    }

    enum class PlaylistGenre {
        URBANO_LATINO,
        REGIONAL_MEXICANO,
        VALLENATO,
        SALSA_TROPICAL,
        ROCK_INDIE_ALT,
        HIP_HOP_RNB,
        EDM_DANCE,
        POP_LATINO,
        POP,
        CHILL,
        GENERAL
    }

    private fun isGenericChart(title: String, genre: PlaylistGenre): Boolean {
        if (genre == PlaylistGenre.GENERAL || genre == PlaylistGenre.POP) return false
        val lower = title.lowercase(Locale.ROOT)
        val genericHitsPattern = Regex(
            "\\b(today'?s\\s*hits|éxitos\\s*de\\s*hoy|top\\s*100|top\\s*50|viral\\s*50|hit\\s*list|éxitos\\s*202[0-9]|hits\\s*202[0-9]|global\\s*hits|los\\s*100\\s*más|chart|tendencias)\\b",
            RegexOption.IGNORE_CASE
        )
        return genericHitsPattern.containsMatchIn(lower)
    }

    private fun isCoherentWithGenre(itemTitle: String, itemCurator: String, genre: PlaylistGenre): Boolean {
        val text = "$itemTitle $itemCurator".lowercase(Locale.ROOT)
        return when (genre) {
            PlaylistGenre.URBANO_LATINO -> {
                !text.contains("música mexicana") &&
                !text.contains("mariachi") &&
                !text.contains("banda") &&
                !text.contains("norteño") &&
                !text.contains("corridos") &&
                !text.contains("vallenato") &&
                !text.contains("salsa") &&
                !text.contains("k-pop")
            }
            PlaylistGenre.VALLENATO -> {
                !text.contains("mariachi") &&
                !text.contains("banda") &&
                !text.contains("norteño") &&
                !text.contains("corridos") &&
                !text.contains("música mexicana") &&
                !text.contains("urbano latino") &&
                !text.contains("reggaetón") &&
                !text.contains("reggaeton") &&
                !text.contains("perreo") &&
                !text.contains("trap") &&
                !text.contains("heavy metal")
            }
            PlaylistGenre.SALSA_TROPICAL -> {
                !text.contains("música mexicana") &&
                !text.contains("mariachi") &&
                !text.contains("banda") &&
                !text.contains("norteño") &&
                !text.contains("corridos") &&
                !text.contains("urbano latino") &&
                !text.contains("perreo") &&
                !text.contains("trap kingz") &&
                !text.contains("heavy metal")
            }
            PlaylistGenre.REGIONAL_MEXICANO -> {
                !text.contains("vallenato") &&
                !text.contains("salsa") &&
                !text.contains("k-pop") &&
                !text.contains("urbano latino") &&
                !text.contains("perreo")
            }
            PlaylistGenre.ROCK_INDIE_ALT, PlaylistGenre.HIP_HOP_RNB -> {
                !text.contains("urbano latino") &&
                !text.contains("reggaetón") &&
                !text.contains("reggaeton") &&
                !text.contains("perreo") &&
                !text.contains("música mexicana") &&
                !text.contains("mariachi") &&
                !text.contains("banda") &&
                !text.contains("norteño") &&
                !text.contains("corridos") &&
                !text.contains("vallenato") &&
                !text.contains("salsa") &&
                !text.contains("bachata")
            }
            else -> true
        }
    }

    private fun isYtJunkPlaylist(title: String, subtitle: String): Boolean {
        val combined = "$title $subtitle"
        val junkPattern = Regex(
            "\\b(karaoke|sing\\s*king|instrumental|8d\\s*audio|sped\\s*up|slowed|lyrics?|letra|nightcore|bass\\s*boosted|tribute)\\b",
            RegexOption.IGNORE_CASE
        )
        return junkPattern.containsMatchIn(combined)
    }

    private fun isNonMusicOrSpamPlaylist(title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return lower.contains("track by track") ||
            lower.contains("video essentials") ||
            lower.contains("audio commentary") ||
            lower.contains("comentario de audio") ||
            lower.contains("videoclips") ||
            lower.contains("music videos")
    }

    private fun extractArtistFromTitle(title: String, topArtists: List<String>): String? {
        val lowerTitle = title.lowercase(Locale.ROOT)
        for (artist in topArtists) {
            val lowerArtist = artist.lowercase(Locale.ROOT)
            if (lowerArtist.length > 2 && lowerTitle.contains(lowerArtist)) {
                return lowerArtist
            }
        }
        val essentialsPattern = Regex(
            "^(.+?)(:?\\s+(essentials|imprescindibles|setlist|lo mejor de|lo más nuevo|joyas ocultas|deep cuts|next steps|influences|en vivo))",
            RegexOption.IGNORE_CASE
        )
        val match = essentialsPattern.find(title)
        if (match != null) {
            val candidate = match.groupValues[1].trim().lowercase(Locale.ROOT)
            if (candidate.length > 2) return candidate
        }
        return null
    }

    private fun ensureNoConsecutiveArtists(items: List<ShelfItem>, topArtists: List<String>): List<ShelfItem> {
        if (items.size <= 2) return items
        val result = mutableListOf<ShelfItem>()
        val remaining = items.toMutableList()

        while (remaining.isNotEmpty()) {
            val lastArtist = result.lastOrNull()?.let { extractArtistFromTitle(it.title, topArtists) }
            val nextIndex = if (lastArtist != null) {
                val nonMatching = remaining.indexOfFirst { item ->
                    val art = extractArtistFromTitle(item.title, topArtists)
                    art == null || art != lastArtist
                }
                if (nonMatching != -1) nonMatching else 0
            } else {
                0
            }
            result.add(remaining.removeAt(nextIndex))
        }
        return result
    }

    private fun detectPlaylistGenre(combinedCorpus: String, curator: String?, title: String): PlaylistGenre {
        val cur = (curator ?: "").lowercase(Locale.ROOT)
        val tit = title.lowercase(Locale.ROOT)

        // Check curator and title directly (highest precision)
        if (cur.contains("vallenato") || tit.contains("vallenato") || tit.contains("parranda")) return PlaylistGenre.VALLENATO
        if (cur.contains("urbano") || cur.contains("reggaet") || cur.contains("perreo") || tit.contains("reggaet") || tit.contains("perreo")) return PlaylistGenre.URBANO_LATINO
        if (cur.contains("mexican") || cur.contains("corrido") || cur.contains("banda") || cur.contains("norteñ") || tit.contains("corridos")) return PlaylistGenre.REGIONAL_MEXICANO
        if (cur.contains("salsa") || cur.contains("tropical") || cur.contains("bachata") || cur.contains("merengue") || tit.contains("salsa") || tit.contains("bachata")) return PlaylistGenre.SALSA_TROPICAL
        if (cur.contains("rock") || cur.contains("alternativ") || cur.contains("indie") || tit.contains("rock") || tit.contains("indie")) return PlaylistGenre.ROCK_INDIE_ALT
        if (cur.contains("hip-hop") || cur.contains("hip hop") || cur.contains("r&b") || cur.contains("rap") || tit.contains("hip-hop") || tit.contains("r&b")) return PlaylistGenre.HIP_HOP_RNB
        if (cur.contains("dance") || cur.contains("electronic") || cur.contains("club") || cur.contains("edm") || tit.contains("edm")) return PlaylistGenre.EDM_DANCE

        // Check corpus for Vallenato artists / keywords
        val isVallenato = listOf(
            "binomio de oro", "chiches vallenatos", "diomedes", "silvestre dangond", "jorge celedón",
            "celedon", "poncho zuleta", "los inquietos", "rafael orozco", "kaleth morales",
            "peter manjarrés", "jean carlos centeno", "vallenato", "parranda", "acordeón"
        ).any { combinedCorpus.contains(it) }
        if (isVallenato) return PlaylistGenre.VALLENATO

        // Check corpus for Latin Urban
        val isLatinUrban = listOf(
            "bad bunny", "anuel", "maluma", "karol g", "feid", "balvin", "rauw", "daddy yankee",
            "ozuna", "myke towers", "quevedo", "mora", "eladio", "bizarrap", "duki", "trueno",
            "nicky jam", "farruko", "don omar", "wisin", "yandel", "arcangel", "sech", "blessd",
            "ryan castro", "young miko", "cris mj", "floyymenor", "chencho", "alvaro diaz",
            "reggaeton", "trap", "perreo", "urbano", "dembow", "bellakeo", "reggaetón"
        ).any { combinedCorpus.contains(it) }
        if (isLatinUrban) return PlaylistGenre.URBANO_LATINO

        // Check corpus for Regional Mexican
        val isRegionalMex = listOf(
            "peso pluma", "natanael cano", "junior h", "fuerza regida", "grupo frontera",
            "carin leon", "carín león", "christian nodal", "banda ms", "grupo firme",
            "eslabon armado", "dos carnales", "corridos", "regional mexicano", "banda", "belico", "norteño"
        ).any { combinedCorpus.contains(it) }
        if (isRegionalMex) return PlaylistGenre.REGIONAL_MEXICANO

        // Check corpus for Salsa / Tropical
        val isSalsaTropical = listOf(
            "romeo santos", "aventura", "marc anthony", "prince royce", "juan luis guerra",
            "hector lavoe", "héctor lavoe", "celia cruz", "gilberto santa rosa", "salsa",
            "bachata", "merengue", "tropical"
        ).any { combinedCorpus.contains(it) }
        if (isSalsaTropical) return PlaylistGenre.SALSA_TROPICAL

        // Check corpus for Rock / Indie / Alternative
        val isRockAlt = listOf(
            "tame impala", "dominic fike", "gorillaz", "arctic monkeys", "queen", "beatles",
            "coldplay", "imagine dragons", "linkin park", "nirvana", "green day", "strokes",
            "radiohead", "oasis", "metallica", "ac/dc", "indie", "alternative", "rock"
        ).any { combinedCorpus.contains(it) }
        if (isRockAlt) return PlaylistGenre.ROCK_INDIE_ALT

        // Check corpus for Hip-Hop / R&B
        val isHipHop = listOf(
            "drake", "kendrick", "travis scott", "kanye", "eminem", "21 savage", "metro boomin",
            "future", "j. cole", "post malone", "lil baby", "gunna", "playboi carti",
            "tyler", "jmsn", "frank ocean", "sza", "the weeknd", "hip hop", "hip-hop", "rap", "r&b"
        ).any { combinedCorpus.contains(it) }
        if (isHipHop) return PlaylistGenre.HIP_HOP_RNB

        // Check corpus for EDM
        val isEDM = listOf(
            "guetta", "calvin harris", "tiësto", "tiesto", "martin garrix", "avicii",
            "skrillex", "marshmello", "alok", "fred again", "electronic", "dance", "edm", "house", "techno"
        ).any { combinedCorpus.contains(it) }
        if (isEDM) return PlaylistGenre.EDM_DANCE

        // Check corpus for Latin Pop
        val isLatinPop = listOf(
            "camilo", "yatra", "morat", "aitana", "shakira", "chayanne", "luis miguel",
            "ricky martin", "juanes", "reik", "sin bandera", "jesse & joy", "carlos vives",
            "manuel turizo", "pop latino", "balada"
        ).any { combinedCorpus.contains(it) }
        if (isLatinPop) return PlaylistGenre.POP_LATINO

        // Check corpus for Chill
        val isChill = listOf(
            "chill", "relax", "dormir", "sleep", "study", "estudio", "lofi", "acoustic", "acústico", "calm"
        ).any { combinedCorpus.contains(it) }
        if (isChill) return PlaylistGenre.CHILL

        return PlaylistGenre.GENERAL
    }

    private fun deduceGenreQueries(genre: PlaylistGenre, playlistTitle: String): List<String> {
        val queries = mutableListOf<String>()
        when (genre) {
            PlaylistGenre.VALLENATO -> {
                queries.addAll(listOf("Vallenato", "Parranda Vallenata", "Clásicos del Vallenato", "Música colombiana"))
            }
            PlaylistGenre.URBANO_LATINO -> {
                queries.addAll(listOf("Dale Reggaetón", "¡Dale Play!", "Trap Kingz", "Perreo Intenso", "La Fórmula", "Éxitos Urbano Latino", "Puro Perreo"))
            }
            PlaylistGenre.REGIONAL_MEXICANO -> {
                queries.addAll(listOf("La Clave", "Corridos Bravos", "Puras Cornetas", "Música mexicana", "Banda y Corridos"))
            }
            PlaylistGenre.SALSA_TROPICAL -> {
                queries.addAll(listOf("Salsa Fiesta", "Bachata Kings", "Vibra Tropical", "Tropical", "Puro Tropical"))
            }
            PlaylistGenre.ROCK_INDIE_ALT -> {
                queries.addAll(listOf("Indie Anthems", "Alternative Hits", "The New Rock", "Rock Classics", "Indie Rock"))
            }
            PlaylistGenre.HIP_HOP_RNB -> {
                queries.addAll(listOf("Rap Life", "The A-List: Hip-Hop", "R&B Now", "It's Lit", "Hip-Hop Hits"))
            }
            PlaylistGenre.EDM_DANCE -> {
                queries.addAll(listOf("danceXL", "Groove", "Club Workouts", "Electronic"))
            }
            PlaylistGenre.POP_LATINO -> {
                queries.addAll(listOf("Puro Pop", "Éxitos Pop Latino", "Amor y Desamor"))
            }
            PlaylistGenre.CHILL -> {
                queries.addAll(listOf("Bedtime Beats", "Chill House", "Acoustic Chill"))
            }
            PlaylistGenre.POP, PlaylistGenre.GENERAL -> {
                val cleanTitle = playlistTitle.trim()
                if (cleanTitle.isNotBlank() && cleanTitle.length > 3) {
                    queries.add(cleanTitle)
                }
                queries.addAll(listOf("Pure Pop", "Dale Play"))
            }
        }
        return queries
    }

    private val inFlightAlbumRelated = ConcurrentHashMap<String, Job>()

    fun loadAlbumRelatedSections(
        browseId: String,
        title: String,
        artistName: String,
        songs: List<Song>,
        artistBrowseId: String? = null,
    ) {
        if (browseId.isBlank()) return

        val primaryArtist = AlbumRelatedRepository.extractPrimaryArtist(artistName)
        val cacheKey = if (primaryArtist.isNotBlank()) "$browseId:${primaryArtist.lowercase(Locale.ROOT)}" else browseId

        // 1. In-memory cache check (must have videos if loaded)
        val memCached = AlbumRelatedRepository.getCached(cacheKey)
        if (memCached != null && memCached.isLoaded && memCached.musicVideos.isNotEmpty()) {
            _detailStack.update { stack ->
                stack.map { page ->
                    if (page.browseId == browseId) {
                        page.copy(albumRelated = memCached)
                    } else page
                }
            }
            return
        }

        // 2. Persistent SQLite DB cache check (instant across app restarts)
        val dbCached = AlbumRelatedDatabaseCache.get(cacheKey)
        if (dbCached != null && dbCached.isLoaded && dbCached.musicVideos.isNotEmpty()) {
            AlbumRelatedRepository.putInMemoryCache(cacheKey, dbCached)
            _detailStack.update { stack ->
                stack.map { page ->
                    if (page.browseId == browseId) {
                        page.copy(albumRelated = dbCached)
                    } else page
                }
            }
            return
        }

        if (inFlightAlbumRelated[cacheKey]?.isActive == true) return

        inFlightAlbumRelated[cacheKey] = viewModelScope.launch(Dispatchers.IO) {
            try {
                val completed = AlbumRelatedRepository.getAlbumRelatedSections(
                    browseId = browseId,
                    albumTitle = title,
                    artistName = primaryArtist,
                    artistBrowseId = artistBrowseId,
                    songs = songs,
                    onVideosLoaded = { videos ->
                        if (videos.isNotEmpty()) {
                            _detailStack.update { stack ->
                                stack.map { page ->
                                    if (page.browseId == browseId) {
                                        page.copy(albumRelated = page.albumRelated.copy(musicVideos = videos))
                                    } else page
                                }
                            }
                        }
                    },
                    onMoreByArtistLoaded = { more ->
                        if (more.isNotEmpty()) {
                            _detailStack.update { stack ->
                                stack.map { page ->
                                    if (page.browseId == browseId) {
                                        page.copy(albumRelated = page.albumRelated.copy(moreByArtist = more))
                                    } else page
                                }
                            }
                        }
                    },
                    onAppearsOnLoaded = { appears ->
                        if (appears.isNotEmpty()) {
                            _detailStack.update { stack ->
                                stack.map { page ->
                                    if (page.browseId == browseId) {
                                        page.copy(albumRelated = page.albumRelated.copy(appearsOn = appears))
                                    } else page
                                }
                            }
                        }
                    },
                    onYouMightLikeLoaded = { like ->
                        if (like.isNotEmpty()) {
                            _detailStack.update { stack ->
                                stack.map { page ->
                                    if (page.browseId == browseId) {
                                        page.copy(albumRelated = page.albumRelated.copy(youMightAlsoLike = like))
                                    } else page
                                }
                            }
                        }
                    },
                )
                _detailStack.update { stack ->
                    stack.map { page ->
                        if (page.browseId == browseId) {
                            page.copy(
                                albumRelated = completed,
                            )
                        } else page
                    }
                }
            } catch (_: Exception) {
                // Non-fatal recommendation failure
            } finally {
                inFlightAlbumRelated.remove(cacheKey)
            }
        }
    }

    fun syncSavedApplePlaylistTracks(applePlaylistId: String, songs: List<Song>, complete: Boolean = false) {
        if (songs.isNotEmpty()) applePlaylistLatestSongs[applePlaylistId] = songs
        val applePage = _detailStack.value.firstOrNull { page ->
            page.library?.playlistId == applePlaylistId ||
                PlaylistMotionStore.getApplePlaylistId(page.browseId) == applePlaylistId ||
                page.browseId == "$APPLE_MUSIC_PAGE_PREFIX$applePlaylistId" ||
                page.browseId.substringAfterLast(':') == applePlaylistId && page.browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX)
        }
        val appleBrowseId = applePage?.browseId
        if (appleBrowseId != null && appleBrowseId in Downloads.collectionDownloadsInProgress.value) {
            if (songs.isNotEmpty()) {
                val requested = Downloads.requested.value[appleBrowseId].orEmpty()
                val newDownloads = songs.filter { it.videoId !in Downloads.saved.value && it.videoId !in requested }
                Downloads.rememberCollection(
                    com.music.bitchord.download.DownloadTarget(
                        id = appleBrowseId,
                        title = applePage.title,
                        subtitle = applePage.subtitle,
                        thumbnailUrl = applePage.thumbnailUrl,
                        playlist = true,
                        hasMore = !complete,
                    ),
                    songs,
                )
                newDownloads.forEach { Downloads.enqueue(getApplication<Application>(), it, applePage.title) }
                Downloads.markRequested(
                    appleBrowseId,
                    newDownloads.map { it.videoId },
                    keepFetching = !complete,
                )
            }
            if (complete) Downloads.finishCollectionRequest(appleBrowseId)
        }
        if (songs.isEmpty()) return
        // 1. Sync LocalPlaylistStore
        val local = LocalPlaylistStore.playlists.value.firstOrNull { it.applePlaylistId == applePlaylistId }
        if (local != null && local.songs.map { it.videoId } != songs.map { it.videoId }) {
            LocalPlaylistStore.updatePlaylistFromAppleMusic(id = local.id, songs = songs)
            DriveBackup.syncSilently(getApplication())
        }
        // 2. Sync Remote YouTube Music Playlist
        val remote = _playlists.value.firstOrNull {
            PlaylistMotionStore.getApplePlaylistId(it.browseId) == applePlaylistId ||
            PlaylistMotionStore.getApplePlaylistId(it.playlistId) == applePlaylistId
        }
        if (remote != null) {
            val remoteId = normalizedPlaylistId(remote.playlistId)
            val syncMutex = applePlaylistSyncMutexes.getOrPut(applePlaylistId) { kotlinx.coroutines.sync.Mutex() }
            viewModelScope.launch {
                syncMutex.withLock {
                    val existingSongs = pendingPlaylistSongs[remote.browseId]
                        ?: pendingPlaylistSongs[remoteId]
                        ?: pendingPlaylistSongs["VL$remoteId"]
                        ?: emptyList()
                    val existingVideoIds = existingSongs.map { it.videoId }.toSet()
                    val newSongs = if (existingVideoIds.isNotEmpty()) {
                        songs.filter { it.videoId !in existingVideoIds }
                    } else {
                        val currentCount = optimisticPlaylistCounts[remoteId] ?: existingSongs.size
                        if (songs.size > currentCount) songs.drop(currentCount) else emptyList()
                    }
                    val newVideoIds = newSongs.map { it.videoId }.filter { it.isNotBlank() }
                    newVideoIds.chunked(50).forEach { chunk ->
                        YtMusicRepository.addToPlaylist(remoteId, chunk)
                    }
                    if (newVideoIds.isNotEmpty() || songs.size > (optimisticPlaylistCounts[remoteId] ?: 0)) {
                        setPlaylistSongCount(remote, songs.size)
                        DriveBackup.syncSilently(getApplication())
                    }
                    // Reserve IDs before another page callback calculates its delta.
                    pendingPlaylistSongs[remote.browseId] = songs
                    pendingPlaylistSongs[remoteId] = songs
                    pendingPlaylistSongs["VL$remoteId"] = songs
                }
            }
        }
        // 3. Update any open detail page with this applePlaylistId in the navigation stack
        _detailStack.value = _detailStack.value.map { page ->
            val pageAppleId = PlaylistMotionStore.getApplePlaylistId(page.browseId)
                ?: LocalPlaylistStore.getPlaylist(page.browseId)?.applePlaylistId
                ?: page.browseId.takeIf { it.startsWith(APPLE_MUSIC_PAGE_PREFIX) }?.removePrefix(APPLE_MUSIC_PAGE_PREFIX)?.let {
                    if (it.contains(":")) it.substringAfter(":") else it
                }
            if (pageAppleId == applePlaylistId) {
                val currentCount = (page.songs as? UiState.Success)?.data?.size ?: 0
                if (songs.size > currentCount) {
                    page.copy(songs = UiState.Success(songs))
                } else page
            } else {
                page
            }
        }
    }

    private suspend fun resolveAppleAlbumMatch(title: String, subtitle: String): BrowseItem? {
        val isVariousArtists = listOf(
            "various artists", "varios artistas", "various", "varios", "soundtrack", "bso", "ost",
        ).any { subtitle.trim().lowercase().startsWith(it) }

        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val query = if (isVariousArtists || subtitle.isBlank()) {
            cleanTitle
        } else {
            "$cleanTitle $subtitle".trim()
        }

        // 1. Search Albums on YouTube Music
        val albumResults = YtMusicRepository.search(query, SearchFilter.ALBUMS).getOrNull()
        val albumCandidates = albumResults?.filterIsInstance<SearchResult.Browse>()
            ?.map { it.item }
            ?.filter { it.type == BrowseType.ALBUM }
            .orEmpty()

        val bestAlbumMatch = albumCandidates.firstOrNull {
            isStrictAlbumTitleMatch(cleanTitle, it.title)
        }

        // 2. If no strict album match, fallback to search playlists (e.g. soundtracks/compilations)
        return bestAlbumMatch ?: run {
            val playlistResults = YtMusicRepository.search(cleanTitle, SearchFilter.PLAYLISTS).getOrNull()
            val playlistCandidates = playlistResults?.filterIsInstance<SearchResult.Browse>()
                ?.map { it.item }
                ?.filter { it.type == BrowseType.PLAYLIST }
                .orEmpty()
            playlistCandidates.firstOrNull {
                isStrictAlbumTitleMatch(cleanTitle, it.title)
            }
        }
    }

    private suspend fun collectAppleMusicPlaylistSongs(browseId: String): Result<List<Song>> {
        val raw = browseId.removePrefix(APPLE_MUSIC_PAGE_PREFIX)
        val storefront = if (raw.contains(":")) raw.substringBefore(":") else "us"
        val playlistId = if (raw.contains(":")) raw.substringAfter(":") else raw
        val now = System.currentTimeMillis()
        val cached = applePlaylistCache[browseId]
        if (cached != null && now - cached.timestamp < 30 * 60 * 1000L && cached.songs.isNotEmpty()) {
            return Result.success(cached.songs)
        }
        val applePlaylist = runCatching {
            AppleMusicPlaylistClient.fetchPlaylist(storefront, playlistId)
        }.getOrNull() ?: return Result.failure(IllegalStateException(text(R.string.failed)))

        val (matchedSongs, _) = runCatching {
            AppleMusicPlaylistRepository.resolveAndMatchTracksProgressive(
                tracks = applePlaylist.tracks,
                initialBatchSize = 20,
                concurrency = 8,
            )
        }.getOrElse { Pair(emptyList(), emptyList()) }

        if (matchedSongs.isEmpty()) {
            return Result.failure(IllegalStateException(text(R.string.no_tracks_here)))
        }
        PlaylistMotionStore.setEntry(
            playlistIdOrBrowseId = browseId,
            motionVideoUrl = applePlaylist.motionVideoUrl,
            coverUrl = applePlaylist.coverUrl,
            applePlaylistId = playlistId,
            storefront = storefront,
            description = applePlaylist.description,
            author = applePlaylist.curator.takeIf(String::isNotBlank),
        )
        applePlaylistCache[browseId] = CachedApplePlaylist(
            songs = matchedSongs,
            name = applePlaylist.name,
            curator = applePlaylist.curator,
            coverUrl = applePlaylist.coverUrl,
            description = applePlaylist.description,
            motionVideoUrl = applePlaylist.motionVideoUrl,
            timestamp = System.currentTimeMillis(),
        )
        return Result.success(matchedSongs)
    }

    private fun openAppleMusicAlbumPage(
        browseId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
    ) {
        val resolved = BrowseType.ALBUM
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        viewModelScope.launch {
            val bestMatch = resolveAppleAlbumMatch(title, subtitle)

            if (bestMatch != null) {
                // Drop placeholder and open the matched YouTube Music album/playlist
                _detailStack.value = _detailStack.value.filterNot { it.browseId == browseId }
                openDetail(
                    browseId = bestMatch.browseId,
                    title = bestMatch.title,
                    subtitle = bestMatch.subtitle.ifBlank { subtitle },
                    thumbnailUrl = bestMatch.thumbnailUrl ?: thumbnailUrl,
                )
            } else {
                // Remove placeholder and notify user clearly without opening wrong content
                _detailStack.value = _detailStack.value.filterNot { it.browseId == browseId }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        getApplication(),
                        getApplication<Application>().getString(R.string.album_not_found_in_ytm),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    /**
     * Pushes one album, playlist or artist out of a device folder as a page of
     * its own, with the rows the folder already had in hand — so it opens on
     * its tracks rather than on a skeleton while the folder is read again.
     * [reloadLocalDetail] keeps it current from there, like any `local:` page.
     */
    fun openLocalGroup(group: LocalGroup) {
        if (_detailStack.value.lastOrNull()?.browseId == group.browseId) return
        _detailStack.value += DetailPage(
            browseId = group.browseId,
            title = group.title,
            subtitle = group.subtitle,
            thumbnailUrl = group.thumbnailUrl,
            songs = if (group.songs.isEmpty()) UiState.Error(text(R.string.no_tracks_here)) else UiState.Success(group.songs),
            type = group.type,
        )
    }

    /** Renames an open page in place — a device playlist, whose title is the store's. */
    fun retitleDetail(browseId: String, title: String) {
        if (title.isBlank()) return
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(title = title) else it }
    }

    fun reloadLocalDetail(browseId: String) {
        viewModelScope.launch {
            val state = localPageState(browseId) ?: return@launch
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) {
                    it.copy(songs = state)
                } else it
            }
        }
    }

    fun refreshLocalFolders() {
        if (_detailStack.value.any { it.browseId == "local:downloads" || LocalGroups.folderOf(it.browseId) == "local:downloads" }) {
            reloadLocalDetail("local:downloads")
        }
        if (_detailStack.value.any { it.browseId == "local:all" || LocalGroups.folderOf(it.browseId) == "local:all" }) {
            reloadLocalDetail("local:all")
        }
    }

    fun reloadDetail(browseId: String) {
        if (browseId.startsWith(SPOTIFY_PAGE_PREFIX) ||
            browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX) ||
            browseId.startsWith(APPLE_MUSIC_ALBUM_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX) ||
            browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX)
        ) return
        val localPlaylist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
        if (localPlaylist != null || browseId.startsWith("local:") || remoteLibrary(browseId) != null) {
            reloadLocalDetail(browseId)
            return
        }
        viewModelScope.launch {
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) it.copy(songs = UiState.Loading) else it
            }
            YtMusicRepository.browseSongs(browseId).fold(
                onSuccess = { page ->
                    page.owned?.let { setPlaylistOwned(browseId, it) }
                    val targetSongs = if (page.songs.isEmpty()) {
                        val fallback = pendingPlaylistSongs[browseId] ?: pendingPlaylistSongs[browseId.removePrefix("VL")]
                        if (!fallback.isNullOrEmpty()) {
                            UiState.Success(fallback)
                        } else {
                            UiState.Error(text(R.string.no_tracks_here))
                        }
                    } else {
                        pendingPlaylistSongs.remove(browseId)
                        pendingPlaylistSongs.remove(browseId.removePrefix("VL"))
                        UiState.Success(page.songs)
                    }
                    _detailStack.value = _detailStack.value.map {
                        if (it.browseId == browseId) {
                            it.copy(
                                songs = targetSongs,
                                continuation = page.continuation,
                                suggestedSongs = page.suggested,
                                library = page.library ?: if (it.type == BrowseType.PLAYLIST && !browseId.startsWith("local:")) {
                                    val norm = normalizedPlaylistId(browseId)
                                    val saved = _playlists.value.any { normalizedPlaylistId(it.playlistId) == norm }
                                    LibraryState(playlistId = norm, saved = saved)
                                } else null,
                                description = page.description ?: it.description,
                            )
                        } else it
                    }
                },
                onFailure = { err ->
                    _detailStack.value = _detailStack.value.map {
                        if (it.browseId == browseId) {
                            val fallback = pendingPlaylistSongs[browseId] ?: pendingPlaylistSongs[browseId.removePrefix("VL")]
                            if (!fallback.isNullOrEmpty()) {
                                it.copy(songs = UiState.Success(fallback))
                            } else {
                                it.copy(songs = UiState.Error(err.friendly()))
                            }
                        } else it
                    }
                },
            )
        }
    }

    /**
     * The listing behind a page whose tracks come from this device or a file
     * server rather than YouTube — a device folder, a release downloaded whole,
     * a playlist in the app's own store, a remote library, or one album or
     * artist grouped out of a folder — or null for every other page.
     *
     * The one place each of those is read, so opening a page, refreshing it
     * and queueing it from a menu can't disagree about what is on it.
     */
    private suspend fun localPageState(browseId: String): UiState<List<Song>>? {
        val context = getApplication<Application>()
        fun nonEmpty(songs: List<Song>, empty: () -> String): UiState<List<Song>> =
            if (songs.isEmpty()) UiState.Error(empty()) else UiState.Success(songs)

        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            // A playlist deleted while its page was still reachable — from
            // "Playing from", say — is an empty page, not a YouTube lookup.
            val playlist = OfflinePlaylists.get(browseId) ?: return UiState.Error(text(R.string.no_tracks_here))
            return nonEmpty(LocalMediaRepository.present(context, playlist.songs)) {
                text(if (playlist.isLiked) R.string.offline_liked_empty else R.string.offline_playlist_empty)
            }
        }
        com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.let { playlist ->
            return nonEmpty(playlist.songs) { text(R.string.spotify_import_empty_playlist) }
        }
        remoteLibrary(browseId)?.let { return remoteSongsState(it) }
        LocalGroups.folderOf(browseId)?.let { folderId ->
            // Read off a fresh listing of the folder it came from: a grouping
            // has nothing of its own to read, and whatever the folder says
            // when it can't be listed is what this page says too.
            return when (val folder = localPageState(folderId)) {
                is UiState.Success -> nonEmpty(LocalGroups.songsOf(browseId, folder.data)) { text(R.string.no_tracks_here) }
                null -> UiState.Error(text(R.string.no_tracks_here))
                else -> folder
            }
        }
        return when {
            Downloads.recordIdOf(browseId) != null ->
                nonEmpty(downloadedPlaylist(browseId)) { text(R.string.downloaded_playlist_empty) }
            browseId == "local:downloads" ->
                nonEmpty(Downloads.getDownloadedSongs(context)) { "No downloaded tracks" }
            browseId == CACHE_FOLDER_BROWSE_ID -> cachedSongsState()
            browseId == "local:all" -> if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                nonEmpty(LocalMediaRepository.getLocalMusic(context)) { text(R.string.no_local_audio_found) }
            }
            else -> null
        }
    }

    /**
     * The tracks of the downloaded playlist [browseId] names that are still on
     * disk, in the order the playlist had.
     *
     * The download record already names those files, so opening this page must
     * not scan every unrelated download first. [Downloads.getCollectionSongs]
     * verifies only this collection and still collapses aliases that point to
     * the same saved file.
     *
     * Empty is the honest answer for a record whose files have all been deleted
     * from under it, and callers turn that into an empty-state message rather than
     * into a blank page.
     */
    private suspend fun downloadedPlaylist(browseId: String): List<Song> {
        val id = Downloads.recordIdOf(browseId) ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The downloaded copy of the release YouTube calls [browseId], if there
     * is one. A playlist is filed under whichever id it was downloaded from,
     * which may or may not carry the `VL` its page id does.
     */
    private suspend fun downloadedCopyOf(browseId: String): List<Song> {
        val bare = browseId.removePrefix("VL")
        val id = Downloads.collections.value.keys.firstOrNull { it.removePrefix("VL") == bare } ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The Cached songs folder: the YouTube and JioSaavn tracks the song cache
     * is holding, most recently played first. See [AudioCache.cachedSongs].
     */
    private suspend fun cachedSongsState(): UiState<List<Song>> {
        val songs = AudioCache.cachedSongs().map { it.song }
        return if (songs.isEmpty()) UiState.Error(text(R.string.cached_songs_empty)) else UiState.Success(songs)
    }

    /**
     * Follows a detail page's continuations in the background, appending each
     * page to what is already being read.
     *
     * A playlist of a few hundred tracks is several round trips, and taking
     * them before showing anything meant a spinner for all of them. Growing
     * the list underneath the reader is also what makes it safe to keep
     * following continuations however deep the playlist runs — nobody is
     * waiting on the last one — so a playlist past YouTube's ~1000-track,
     * ten-page shelf still loads to the end instead of stopping there.
     *
     * Stops the moment the page leaves the stack: there is no one to append
     * for. A page that adds nothing new (below) is the other exit, for a feed
     * that loops back on itself instead of running dry.
     */
    private fun fillIn(browseId: String, token: String, artworkFallback: String?) {
        fillInJobs[browseId]?.cancel()
        fillInJobs[browseId] = viewModelScope.launch {
            // Publish and draw the first response before spending the shared
            // connection on page two. On a long playlist the continuation can
            // otherwise start in the same main-loop turn as the state update,
            // making a ready first screen feel as if it were still loading.
            delay(150)
            var next: String? = token
            while (next != null) {
                val fetched = YtMusicRepository.moreSongs(next).getOrNull() ?: run {
                    Downloads.finishCollectionRequest(browseId)
                    return@launch
                }
                // Repository calls may finish after cancellation. Do not let
                // an in-flight UI page append after the playback service has
                // taken the continuation over.
                currentCoroutineContext().ensureActive()
                // The same page can be on the stack twice (opened again from
                // inside itself). One walk per browseId grows every copy; a
                // second walk replaces the first, so each copy merges by key
                // and only takes a token from a page that taught it something.
                val stack = _detailStack.value
                if (stack.none { it.browseId == browseId }) {
                    Downloads.finishCollectionRequest(browseId)
                    return@launch
                }
                var progressed = false
                val newlyAddedSongs = mutableListOf<Song>()
                val updated = stack.map { current ->
                    if (current.browseId != browseId) return@map current
                    val existing = (current.songs as? UiState.Success)?.data ?: return@map current
                    val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
                    val added = fetched.songs
                        .filter { known.add(it.contextEntryKey()) }
                        .withArtwork(artworkFallback)
                    newlyAddedSongs += added
                    val knownVideoIds = (existing + added).mapTo(HashSet()) { it.videoId }
                    // Suggestions can arrive on a later page than the real
                    // tracks, once the playlist's own continuation runs dry —
                    // see parsePlaylistShelf — so they're tracked separately
                    // rather than folded into [known].
                    val knownSuggested = current.suggestedSongs.mapTo(HashSet()) { it.videoId }
                    val addedSuggested = fetched.suggested
                        .filter { it.videoId !in knownVideoIds && knownSuggested.add(it.videoId) }
                        .withArtwork(artworkFallback)
                    if (added.isEmpty() && addedSuggested.isEmpty()) return@map current
                    progressed = true
                    current.copy(
                        songs = UiState.Success(existing + added),
                        suggestedSongs = current.suggestedSongs + addedSuggested,
                        continuation = fetched.continuation,
                    )
                }
                if (browseId in Downloads.collectionDownloadsInProgress.value) {
                    val completedPage = updated.firstOrNull { it.browseId == browseId }
                    val allSongs = (completedPage?.songs as? UiState.Success)?.data.orEmpty()
                    if (completedPage != null && allSongs.isNotEmpty()) {
                        val target = com.music.bitchord.download.DownloadTarget(
                            id = browseId,
                            title = completedPage.title,
                            subtitle = completedPage.subtitle,
                            thumbnailUrl = completedPage.thumbnailUrl,
                            playlist = completedPage.type == BrowseType.PLAYLIST,
                            hasMore = fetched.continuation != null,
                        )
                        Downloads.rememberCollection(target, allSongs)
                        val newDownloads = newlyAddedSongs.distinctBy { it.videoId }
                            .filter { it.videoId !in Downloads.saved.value }
                        newDownloads.forEach { Downloads.enqueue(getApplication<Application>(), it, completedPage.title) }
                        Downloads.markRequested(
                            browseId,
                            newlyAddedSongs.map { it.videoId },
                            keepFetching = fetched.continuation != null,
                        )
                    }
                }
                if (fetched.continuation == null) {
                    Downloads.finishCollectionRequest(browseId)
                }
                // A page with nothing new for any copy means the feed has looped
                // back rather than run dry with a token still attached.
                if (!progressed) {
                    Downloads.finishCollectionRequest(browseId)
                    return@launch
                }
                _detailStack.value = updated
                next = fetched.continuation
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (fillInJobs[browseId] === job) fillInJobs.remove(browseId)
            }
        }
    }

    /**
     * Applies the service-owned canonical context to its matching open page.
     *
     * The service only materialises a small queue window, while its registry
     * keeps the complete canonical list. Mirroring that registry here avoids a
     * page that appears to stop growing as soon as playback starts.
     */
    private fun applyBoundedContextSnapshot(snapshot: BoundedContextRequests.Snapshot) {
        val browseId = snapshot.request.source.id ?: return
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return
        val page = stack[index]
        if (page.type != BrowseType.ALBUM && page.type != BrowseType.PLAYLIST) return
        // Exactly one loader walks the continuation. While the service owns
        // it the page's own fill-in stops; when the service gives up (or never
        // took it — a party, a Cast race) the page resumes from the newest token.
        if (snapshot.serviceOwned) {
            if (snapshot.continuationToken != null) fillInJobs.remove(browseId)?.cancel()
        } else if (snapshot.released && snapshot.continuationToken != null &&
            fillInJobs[browseId]?.isActive != true
        ) {
            fillIn(browseId, snapshot.continuationToken, page.thumbnailUrl)
        }
        val existing = (page.songs as? UiState.Success)?.data ?: return
        val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
        val added = snapshot.songs
            .filter { known.add(it.contextEntryKey()) }
            .withArtwork(page.thumbnailUrl)
        // Never move the page's token backwards: a page whose own fill-in is
        // ahead of the service would otherwise hand a later tap a token for
        // songs it already has, which the registry rejects as a duplicate page.
        val continuation = if (snapshot.songs.size >= existing.size) snapshot.continuationToken else page.continuation
        if (added.isEmpty() && page.continuation == continuation) return
        _detailStack.value = stack.toMutableList().also {
            it[index] = page.copy(
                songs = UiState.Success(existing + added),
                continuation = continuation,
            )
        }
    }

    /**
     * Returns the newest page snapshot for a bounded playback handoff. The
     * page's own fill-in keeps running until the service reports that it has
     * taken the continuation over (see [applyBoundedContextSnapshot]); the
     * tap may yet go down another path, and cancelling here left the page
     * permanently cut short whenever it did.
     */
    fun takePlaybackContext(browseId: String): DetailPage? {
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return null
        val mirrored = BoundedContextRequests.snapshot.value
            ?.takeIf { it.request.source.id == browseId }
        if (mirrored != null) {
            applyBoundedContextSnapshot(mirrored)
            return _detailStack.value.getOrNull(index)
        }
        return stack[index]
    }

    /**
     * An album's track listing doesn't repeat the cover on every row — the
     * page carries it once — so rows arrive with no artwork and stay blank
     * through to the queue and the notification. Fall back to the page's.
     */
    private fun List<Song>.withArtwork(fallback: String?): List<Song> {
        if (fallback == null) return this
        return map { if (it.thumbnailUrl == null) it.copy(thumbnailUrl = fallback) else it }
    }

    /**
     * Home and Explore cards don't say what they point at, and an artist
     * fetched as an album only yields the five songs on its landing page.
     * YouTube's browse ids are prefixed by kind, so use that.
     *
     * Public because the long-press menus ask the same question of a card
     * before offering to queue what is behind it — an artist is not a running
     * order, so it gets no queue actions.
     */
    fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType =
        Companion.browseTypeOf(browseId, fallback)

    /**
     * Every track behind an album or playlist, handed to [onResult] once it is
     * all in.
     *
     * What a long-press on a card is acting on. A card has nothing but a browse
     * id — its page was never opened, so there is no track list anywhere to
     * read — and "add this album to the queue" means the whole album, so this
     * follows continuations to the end rather than taking the first page.
     *
     * Runs in [viewModelScope], not the caller's: the sheet the tap came from
     * closes immediately, and a three-hundred-track playlist must not be
     * abandoned halfway because of it.
     */
    fun collectSongs(
        browseId: String,
        artworkFallback: String? = null,
        title: String = "",
        subtitle: String = "",
        onResult: (Result<List<Song>>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = when (val local = localPageState(browseId)) {
                is UiState.Success -> Result.success(local.data)
                is UiState.Error -> Result.failure(IllegalStateException(local.message))
                UiState.Loading -> Result.failure(IllegalStateException(text(R.string.no_tracks_here)))
                null -> when {
                    browseId.startsWith(APPLE_MUSIC_PAGE_PREFIX) -> collectAppleMusicPlaylistSongs(browseId)
                    browseId.startsWith(APPLE_MUSIC_ALBUM_PREFIX) -> {
                        val match = resolveAppleAlbumMatch(title, subtitle)
                        if (match != null) {
                            YtMusicRepository.allSongs(match.browseId)
                        } else {
                            Result.failure(IllegalStateException(text(R.string.album_not_found_in_ytm)))
                        }
                    }
                    else -> YtMusicRepository.allSongs(browseId)
                }
            }
            onResult(result.map { it.withArtwork(artworkFallback) })
        }
    }

    /** Pops one page; returns false when there was nothing to pop. */
    fun closeDetail(): Boolean {
        val stack = _detailStack.value
        if (stack.isEmpty()) return false
        _detailStack.value = stack.dropLast(1)
        navigator.onDetailStackShrunk(_detailStack.value.size)
        return true
    }

    /**
     * Loads the channel list, unless it is already in hand.
     *
     * @param force refetch even if it is — after a switch, since the list
     *   itself reports which channel is active.
     */
    fun loadChannels(force: Boolean = false) {
        if (!_signedIn.value) return
        if (_channelsLoading.value) return
        if (!force && _channels.value.isNotEmpty()) return
        viewModelScope.launch {
            _channelsLoading.value = true
            YtMusicRepository.accountChannels()
                .onSuccess {
                    _channels.value = it
                    persistDetectedProfiles(it)
                }
            _channelsLoading.value = false
        }
    }

    /**
     * Acts as [channel] from here on.
     *
     * Everything already on screen belongs to the channel being left — its
     * library, its hearts, its playlists — so the switch clears them and
     * refetches rather than letting the new identity's pages arrive one at a
     * time on top of the old one's.
     */
    fun selectChannel(channel: AccountChannel) {
        val accountId = _activeAccountId.value ?: return
        val profile = YouTubeProfile(
            profileId = profileId(channel.pageId, channel.dataSyncId, channel.name),
            name = channel.name, handle = channel.subtitle, avatar = channel.thumbnailUrl,
            pageId = channel.pageId, dataSyncId = channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        )
        selectProfile(accountId, profile.profileId, profile)
    }

    /**
     * A session lifted out of the in-app browser — a fresh sign-in, or the same
     * login now pointed at a different channel.
     *
     * One path for both because they differ in exactly one thing: whether the
     * cookie is new. What follows — adopt the identity the captured page
     * reported, remember it, and refetch everything that belongs to a listener
     * — is the same work either way.
     */
    fun onWebSession(
        session: CapturedSession,
        mode: WebSessionMode,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!session.loggedIn) {
            onComplete(false)
            return
        }
        val oldAccountId = _activeAccountId.value
        val oldProfileId = _activeProfileId.value
        viewModelScope.launch {
            // Validate the exact cookie/profile pair before writing any of it.
            // The old implementation persisted first and unconditionally set
            // signedIn=true; a half-finished channel chooser therefore became
            // a durable broken "Personal" account.
            Innertube.cookie = session.cookie
            Innertube.adoptSessionScope(
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                visitorData = session.visitorData,
                clientVersion = session.clientVersion,
                loggedIn = true,
            )
            Innertube.selectChannel(session.pageId, session.dataSyncId, session.authUser)

            val account = withTimeoutOrNull(20_000L) {
                var result = YtMusicRepository.account()
                if (result.isFailure) {
                    delay(750L)
                    result = YtMusicRepository.account()
                }
                result.getOrNull()
            }
            if (account == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }

            // A channel switch is another identity under the same Google
            // login, never a new Google account. For a fresh sign-in, matching
            // a non-empty email upgrades the existing entry instead of adding
            // a duplicate after cookies rotate.
            val accountId = when (mode) {
                WebSessionMode.SWITCH_CHANNEL -> oldAccountId
                WebSessionMode.SIGN_IN -> authStore.sessions.firstOrNull {
                    account.email.isNotBlank() && it.email.equals(account.email, ignoreCase = true)
                }?.accountId ?: sessionId(session.cookie, null)
            }
            if (accountId == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }
            val previous = authStore.sessions.firstOrNull { it.accountId == accountId }
            val selectedProfileId = profileId(session.pageId, session.dataSyncId, account.name)
            val profile = YouTubeProfile(
                profileId = selectedProfileId,
                name = account.name,
                handle = account.email,
                avatar = account.thumbnailUrl,
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                isBrandAccount = session.pageId != null,
            )
            val hasRealIdentity = profile.pageId != null || profile.dataSyncId != null
            val profiles = previous?.profiles.orEmpty().filterNot { known ->
                known.profileId == profile.profileId ||
                    (hasRealIdentity && known.profileId.startsWith("profile:"))
            } + profile
            val stored = GoogleAccountSession(
                accountId = accountId,
                cookie = session.cookie,
                name = account.name,
                email = account.email,
                profiles = profiles,
                activeProfileId = profile.profileId,
            )

            val wasSignedIn = _signedIn.value
            if (wasSignedIn) cacheCurrentListener()
            authStore.upsertSession(stored)
            authStore.cookie = session.cookie // legacy compatibility only
            _googleAccounts.value = authStore.sessions
            _activeAccountId.value = accountId
            _activeProfileId.value = profile.profileId
            _selectedChannelKey.value = profile.profileId
            _selectedChannelName.value = account.name
            _account.value = account
            _channels.value = emptyList()
            _signedIn.value = true

            // Every resolver verdict and personalised page belongs to the
            // identity that was active before validation succeeded.
            StreamResolver.onSessionChanged()
            if (wasSignedIn) clearListenerState()
            reloadForAccount()
            loadChannels(force = true)
            onComplete(true)
        }
    }

    /** Put request signing back exactly as it was after a rejected candidate. */
    private fun restoreActiveSession(accountId: String?, selectedProfileId: String?) {
        val account = authStore.sessions.firstOrNull { it.accountId == accountId }
        val profile = account?.profiles?.firstOrNull { it.profileId == selectedProfileId }
        Innertube.cookie = account?.cookie
        Innertube.selectChannel(profile?.pageId, profile?.dataSyncId, profile?.authUser)
    }

    /** Selects an identity without ever allowing a response to replace it. */
    fun selectProfile(accountId: String, selectedProfileId: String, supplied: YouTubeProfile? = null) {
        val source = _googleAccounts.value.firstOrNull { it.accountId == accountId } ?: return
        val profile = supplied ?: source.profiles.firstOrNull { it.profileId == selectedProfileId } ?: return
        if (accountId == _activeAccountId.value && profile.profileId == _activeProfileId.value) return
        cacheCurrentListener()
        val index = source.profiles.indexOfFirst { it.profileId == profile.profileId }
        val updatedProfiles = if (index >= 0) {
            source.profiles.toMutableList().apply { set(index, profile) }
        } else {
            source.profiles + profile
        }
        val updated = source.copy(
            profiles = updatedProfiles,
            activeProfileId = profile.profileId,
        )
        authStore.upsertSession(updated)
        authStore.select(accountId, profile.profileId)
        _googleAccounts.value = authStore.sessions
        _activeAccountId.value = accountId
        _activeProfileId.value = profile.profileId
        authStore.cookie = updated.cookie
        Innertube.cookie = updated.cookie
        Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
        _selectedChannelKey.value = profile.profileId
        _selectedChannelName.value = profile.name
        StreamResolver.onSessionChanged()
        clearListenerState(restoreCached = true)
        reloadForAccount()
    }

    /** Returns false at an edge, allowing the avatar to play its elastic cue. */
    fun stepProfile(forward: Boolean): Boolean {
        val target = adjacentProfile(_googleAccounts.value, _activeAccountId.value, _activeProfileId.value, forward)
            ?: return false
        selectProfile(target.first, target.second)
        return true
    }

    fun removeAccount(accountId: String) {
        val fallback = authStore.removeAccount(accountId)
        _googleAccounts.value = authStore.sessions
        if (fallback == null) { signOut(); return }
        selectProfile(fallback.accountId, fallback.activeProfileId ?: fallback.profiles.firstOrNull()?.profileId ?: return)
    }

    private fun persistDetectedProfiles(channels: List<AccountChannel>) {
        val accountId = _activeAccountId.value ?: return
        val current = authStore.sessions.firstOrNull { it.accountId == accountId } ?: return
        val detected = channels.map { channel -> YouTubeProfile(
            profileId(channel.pageId, channel.dataSyncId, channel.name), channel.name, channel.subtitle,
            channel.thumbnailUrl, channel.pageId, channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        ) }
        // A profile captured before its channel existed carries a provisional,
        // name-hash id (see profileId()) rather than the pageId/dataSyncId Google
        // reports here once the channel is live. Once Google actually reports a
        // channel, that placeholder is stale — it would have been listed here
        // too if it still lacked real ids — and it's dropped rather than kept
        // alongside the identity it was standing in for. An empty response
        // (channel not created yet, or a transient miss) must never drop it.
        val stalePlaceholder = if (detected.isEmpty()) emptySet() else current.profiles
            .filter { it.profileId.startsWith("profile:") }
            .map { it.profileId }
            .toSet()
        // Keep the captured active identity if Google's endpoint temporarily
        // omits it; an empty/partial response must never erase a selection.
        val profiles = (current.profiles.filter { known ->
            known.profileId !in stalePlaceholder && detected.none { it.profileId == known.profileId }
        } + detected)
        val selected = when {
            current.activeProfileId != null && current.activeProfileId !in stalePlaceholder -> current.activeProfileId
            current.activeProfileId in stalePlaceholder -> detected.singleOrNull()?.profileId
            else -> null
        } ?: profiles.firstOrNull()?.profileId
        authStore.upsertSession(current.copy(profiles = profiles, activeProfileId = selected), activate = false)
        _googleAccounts.value = authStore.sessions
    }

    /**
     * Drops everything on screen that belongs to the identity being left.
     *
     * The hearts, the playlists and the library are all answers to "who is
     * asking", so keeping them across a switch shows the new channel the old
     * one's music until each page happens to be refetched.
     */
    private fun cacheCurrentListener() {
        val key = listenerKey() ?: return
        listenerCache[key] = ListenerSnapshot(
            _account.value, _library.value, _history.value, _playlists.value, _playlistOwned.value,
        )
    }

    private fun listenerKey(): String? = _activeAccountId.value?.let { accountId ->
        _activeProfileId.value?.let { profileId -> "$accountId:$profileId" }
    }

    private fun clearListenerState(restoreCached: Boolean = false) {
        _account.value = null
        likedSyncJob?.cancel()
        LikeState.clear()
        pendingLikedAdds.clear()
        _playlistsLoading.value = false
        remotePlaylistsLoaded = false
        _playlists.value = emptyList()
        pendingCreatedPlaylists.clear()
        pendingDeletedPlaylistIds.clear()
        recentlyCreatedPlaylistIds.clear()
        optimisticPlaylistCounts.clear()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        _library.value = UiState.Loading
        _history.value = UiState.Loading
        NativeHomeShelvesHolder.clear()
        if (restoreCached) listenerCache[listenerKey()]?.let { cached ->
            _account.value = cached.account
            _library.value = cached.library
            _history.value = cached.history
            remotePlaylistsLoaded = true
            _playlists.value = cached.playlists
            _playlistOwned.value = cached.owned
        }
    }

    /**
     * Everything that is "the signed-in listener's", refetched.
     *
     * The scope comes first, and inside one coroutine rather than beside them:
     * which channel the session acts as decides what "the library" and "the
     * history" even refer to, so loading them first and scoping second shows
     * the listener the wrong account's music and then silently disagrees with
     * itself.
     */
    private fun reloadForAccount() {
        viewModelScope.launch {
            Innertube.ensureSessionScope()
            loadHome()
            loadLibrary()
            loadAccount()
            loadPlaylists()
        }
    }

    fun signOut() {
        // In a multi-account install, sign out removes only the current Google
        // session and restores another one. A legacy single-account install
        // retains the familiar full sign-out behaviour.
        val current = _activeAccountId.value
        if (current != null && authStore.sessions.size > 1) {
            removeAccount(current)
            return
        }
        authStore.signOut()
        Innertube.cookie = null
        // The mirror image: verdicts reached with a session in hand say nothing
        // about what an anonymous walk will be told, and the clients stood down
        // for refusing the session deserve a fresh hearing without it.
        StreamResolver.onSessionChanged()
        _signedIn.value = false
        _account.value = null
        Innertube.selectChannel(null, null)
        _channels.value = emptyList()
        _selectedChannelKey.value = null
        _selectedChannelName.value = null
        _googleAccounts.value = emptyList()
        _activeAccountId.value = null
        _activeProfileId.value = null
        _library.value = UiState.Loading
        // Ratings and playlists belong to the account that just left; keeping
        // them would show the next signed-in user someone else's hearts.
        likedSyncJob?.cancel()
        LikeState.clear()
        pendingLikedAdds.clear()
        remotePlaylistsLoaded = false
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        NativeHomeShelvesHolder.clear()
        viewModelScope.launch { loadHome() }
    }

    private fun Throwable.friendly(): String = when {
        message?.contains("resolve host", true) == true ||
            message?.contains("Unable to resolve", true) == true -> text(R.string.no_internet_connection)
        message?.contains("401") == true || message?.contains("403") == true ->
            text(R.string.youtube_request_rejected)
        else -> message ?: text(R.string.something_went_wrong)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    override fun onCleared() {
        super.onCleared()
        networkCountrySyncJob?.cancel()
        networkCountryCallback?.let { cb ->
            runCatching {
                getApplication<Application>()
                    .getSystemService(ConnectivityManager::class.java)
                    ?.unregisterNetworkCallback(cb)
            }
        }
        networkCountryCallback = null
    }
}

/**
 * What one lyrics lookup for the playing track was made under. The order and
 * the syllable preference pick a different answer from the same providers, so
 * a change in either is a new lookup, as switching a source on or off is.
 */
internal fun lyricsLookupKey(
    videoId: String,
    sources: Set<LyricsSource>,
    order: List<LyricsSource>,
    prioritizeSyllableSync: Boolean,
): List<Any> = listOf(videoId, sources, order, prioritizeSyllableSync)
