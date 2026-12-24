package com.music.bitchord.ui.app

import com.music.bitchord.TAB_EXPLORE
import com.music.bitchord.TAB_HOME
import com.music.bitchord.TAB_LIBRARY
import com.music.bitchord.TAB_RADIO
import com.music.bitchord.TAB_SEARCH

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import com.soundchord.features.editorial.data.AlbumRelatedRepository
import com.soundchord.features.daypart.data.DaypartRepository
import com.soundchord.features.home.data.HomeHybridDatabaseCache
import com.soundchord.features.stations.data.StationsForYouRepository
import com.soundchord.features.playlists.data.PlaylistsForYouRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.bitchord.data.TopPicks
import com.music.bitchord.ui.screens.NativeHomeShelvesHolder
import com.music.bitchord.data.model.ArtistRef
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.auth.WebSessionMode
import com.music.bitchord.data.backup.RemoteDevice
import com.music.bitchord.ui.screens.DriveBackupScreen
import com.music.bitchord.ui.screens.DriveDevicesScreen
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.DownloadState
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.playback.QueueCoordinator
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.playback.QueueSource
import com.music.bitchord.playback.cast.CastController
import com.music.bitchord.playback.contextEntryKey
import com.music.bitchord.ui.screens.LocalFolderState
import com.music.bitchord.ui.screens.LocalFolderTab
import com.music.bitchord.ui.screens.LocalFolder
import com.music.bitchord.ui.components.LocalPlayingBarsMotion
import com.music.bitchord.ui.APPLE_MUSIC_PAGE_PREFIX
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.SearchSource
import com.music.bitchord.ui.components.BrowseTarget
import com.music.bitchord.ui.components.DownloadManagerPage
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.ReorderPlaylistPage
import com.music.bitchord.ui.components.StationMenuTarget
import com.music.bitchord.ui.navigation.AppDestination
import com.music.bitchord.ui.navigation.AppNavigator
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.screens.RADIO_FAVORITES_BROWSE_ID
import com.music.bitchord.ui.navigation.RouteEntry
import com.music.bitchord.ui.player.AddSongsRequest
import com.music.bitchord.ui.replay.ReplayHeroCard
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.ui.replay.ReplayState
import com.music.bitchord.ui.replay.ReplayStoryPage
import com.music.bitchord.ui.replay.ReplayScreen
import com.music.bitchord.ui.replay.year.ReplayYear
import com.music.bitchord.ui.replay.year.ReplayYearDetailScreen
import com.music.bitchord.ui.screens.ReplayYearBadge
import com.music.bitchord.ui.screens.AboutScreen
import com.music.bitchord.ui.screens.AccountAndScrobblingScreen
import com.music.bitchord.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.bitchord.ui.melodic.MelodicProfileScreen
import com.music.bitchord.ui.screens.DetailScreen
import com.music.bitchord.ui.screens.DevSpaceScreen
import com.music.bitchord.ui.screens.HomeContentSettingsScreen
import com.music.bitchord.ui.screens.LicensesScreen
import com.music.bitchord.ui.screens.SettingsChoiceKind
import com.music.bitchord.ui.screens.DiscordDialog
import com.music.bitchord.ui.screens.DiscordScreen
import com.music.bitchord.ui.screens.EqualizerPresetPage
import com.music.bitchord.ui.screens.EqualizerScreen
import com.soundchord.features.explore.ExploreScreen
import com.music.bitchord.ui.screens.HistoryScreen
import com.music.bitchord.ui.screens.HomeScreen
import com.music.bitchord.ui.screens.AppleMusicLibraryCategory
import com.music.bitchord.ui.screens.AppleMusicLibraryScreen
import com.music.bitchord.ui.screens.LibraryGridPage
import com.music.bitchord.ui.screens.LibraryLink
import com.music.bitchord.ui.screens.LibraryReplayEntry
import com.music.bitchord.ui.screens.LibraryScreen
import com.music.bitchord.ui.screens.isAppleMusicExcludedPlaylistCard
import com.music.bitchord.ui.screens.ListenTogetherScreen
import com.music.bitchord.ui.screens.MoodGenrePlaylistsScreen
import com.music.bitchord.ui.screens.MoodGridPage
import com.soundchord.features.radio.ui.RadioHistoryScreen
import com.soundchord.features.radio.ui.RadioFavoritesScreen
import com.soundchord.features.radio.data.RadioHistoryStore
import com.soundchord.features.radio.playback.toSong
import com.music.bitchord.ui.screens.RecognitionHistoryScreen
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.melodic.MelodicSearchScreen
import com.music.bitchord.ui.screens.SegmentedControl
import com.music.bitchord.ui.screens.SettingsCategory
import com.music.bitchord.ui.screens.SettingsChoicePage
import com.music.bitchord.ui.screens.SettingsScreen
import com.music.bitchord.ui.screens.SourcesScreen
import com.music.bitchord.ui.screens.SpotifyLibraryScreen
import com.music.bitchord.ui.screens.WearOsScreen
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.melodic.MelodicAlbumScreen
import com.music.bitchord.ui.melodic.MelodicArtistScreen
import com.music.bitchord.ui.melodic.MelodicArtistShelfScreen
import com.music.bitchord.ui.melodic.MelodicDownloadStatus
import com.soundchord.features.radio.data.RadioFavoritesStore
import com.soundchord.features.radio.data.RadioStation
import com.soundchord.features.radio.ui.RadioScreen
import com.soundchord.features.recognition.RecognitionScreen
import com.soundchord.features.recognition.data.RecognitionHistoryEntry
import com.soundchord.features.recognition.data.RecognitionHistoryStore
import com.soundchord.features.recognition.model.RecognitionResult
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt



private fun String?.isDeviceFolder(): Boolean =
    this != null && startsWith("local:") &&
        !startsWith(Downloads.PLAYLIST_PREFIX) && !startsWith(com.music.bitchord.data.LocalGroups.PREFIX) &&
        !startsWith(OfflinePlaylists.PREFIX)

private val IOS_NAV_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val IOS_NAV_PUSH_MS = 340
private const val IOS_NAV_POP_MS = 320
private const val IOS_NAV_PARALLAX_FRACTION = 0.25f
private const val IOS_NAV_SCRIM_ALPHA = 0.24f
private const val REDUCE_MOTION_FADE_MS = 150

private class NavTransitionMeta {
    var lastWasPop: Boolean = false
    var lastWasTabSwap: Boolean = false
    var currentZ: Float = 0f

    fun keepZ(): Float = currentZ

    fun pushZ(): Float {
        currentZ += 1f
        return currentZ
    }

    fun popZ(): Float {
        currentZ -= 1f
        return currentZ
    }
}

@Immutable
data class AppNavigationScreenStates(
    val selectedTab: Int,
    val selectedMoodGenre: MoodGenre?,
    val visibleEntry: RouteEntry?,
    val detail: DetailPage?,
    val detailStack: List<DetailPage>,
    val signedIn: Boolean,
    val account: Account?,
    val selectedChannelName: String?,
    val player: PlayerState,
    val listPadding: PaddingValues,
    val artworkMotion: Boolean,
    val windowWidth: Dp,
    val radioSubpageBack: (() -> Unit)?,
    val recognitionOpen: Boolean,
    val showDiwali: Boolean,
    val diwaliFestive: Boolean,
    val searchSource: SearchSource,
    val searchFocusRequested: Boolean,
    val searchScrollReset: Int,
    val query: String,
    val filter: SearchFilter,
    val results: UiState<List<SearchResult>>?,
    val searchLoadingMore: Boolean,
    val searchHistory: List<SearchHistoryEntity>,
    val searchSuggestions: List<String>,
    val libraryResults: UiState<List<Song>>?,
    val addonResults: UiState<List<Song>>?,
    val addonCeiling: AudioQuality,
    val releaseLibrary: Map<String, LibraryState>,
    val songSort: SongSort,
    val savedCollections: Map<String, SavedCollection>,
    val downloadedReleases: List<SavedCollection>,
    val offlinePlaylistGroups: List<LocalGroup>,
    val localPlaylistItems: List<ShelfItem>,
    val webdavUrl: String,
    val activeJamInviteCode: String?,
    val activeJamInviteServer: String?,
    val homeState: UiState<List<HomeShelf>>,
    val visibleHomeState: UiState<List<HomeShelf>>,
    val homeLoadingMore: Boolean,
    val homeRecentlyPlayedLoading: Boolean,
    val hideRecents: Boolean,
    val topPicks: List<TopPick>?,
    val topPicksLoading: Boolean,
    val hideTopPicks: Boolean,
    val hideHomeMoods: Boolean,
    val exploreState: UiState<List<MoodGenreSection>>,
    val moodGenreShelves: UiState<List<HomeShelf>>,
    val libraryState: UiState<LibraryPage>,
    val historyState: UiState<List<Song>>,
    val radioHistory: List<RadioStation>,
    val radioFavorites: List<RadioStation>,
    val recognitionHistory: List<RecognitionHistoryEntry>,
    val replay: ReplayState,
    val replayCards: List<ReplayHeroCard>,
    val replayLandingPage: ReplayStoryPage,
    val replayYear: ReplayYear? = null,
    val detailActiveShelf: HomeShelf?,
    val detailSearching: Boolean,
    val isLocalDetail: Boolean,
    val refreshing: Set<MainViewModel.Feed>,
    val showRecognitionHistoryClearConfirmation: Boolean,
    val showRadioHistoryClearConfirmation: Boolean,
    val reorderTarget: UserPlaylist?,
    val reorderEntries: UiState<List<Song>>,
    val reorderSaving: Boolean,
    val reduceDynamicBlur: Boolean,
    val radioLabel: String,
    val historyLabel: String,
    val replayLabel: String,
    val searchLabel: String,
)

@Composable
internal fun rememberAppNavigationScreenStates(
    selectedTab: Int,
    selectedMoodGenre: MoodGenre?,
    visibleEntry: RouteEntry?,
    detail: DetailPage?,
    detailStack: List<DetailPage>,
    signedIn: Boolean,
    account: Account?,
    selectedChannelName: String?,
    player: PlayerState,
    listPadding: PaddingValues,
    artworkMotion: Boolean,
    windowWidth: Dp,
    radioSubpageBack: (() -> Unit)?,
    recognitionOpen: Boolean,
    showDiwali: Boolean,
    diwaliFestive: Boolean,
    searchSource: SearchSource,
    searchFocusRequested: Boolean,
    searchScrollReset: Int,
    query: String,
    filter: SearchFilter,
    results: UiState<List<SearchResult>>?,
    searchLoadingMore: Boolean,
    searchHistory: List<SearchHistoryEntity>,
    searchSuggestions: List<String>,
    libraryResults: UiState<List<Song>>?,
    addonResults: UiState<List<Song>>?,
    addonCeiling: AudioQuality,
    releaseLibrary: Map<String, LibraryState>,
    songSort: SongSort,
    savedCollections: Map<String, SavedCollection>,
    downloadedReleases: List<SavedCollection>,
    offlinePlaylistGroups: List<LocalGroup>,
    localPlaylistItems: List<ShelfItem>,
    webdavUrl: String,
    activeJamInviteCode: String?,
    activeJamInviteServer: String?,
    homeState: UiState<List<HomeShelf>>,
    visibleHomeState: UiState<List<HomeShelf>>,
    homeLoadingMore: Boolean,
    homeRecentlyPlayedLoading: Boolean,
    hideRecents: Boolean,
    topPicks: List<TopPick>?,
    topPicksLoading: Boolean,
    hideTopPicks: Boolean,
    hideHomeMoods: Boolean,
    exploreState: UiState<List<MoodGenreSection>>,
    moodGenreShelves: UiState<List<HomeShelf>>,
    libraryState: UiState<LibraryPage>,
    historyState: UiState<List<Song>>,
    radioHistory: List<RadioStation>,
    radioFavorites: List<RadioStation>,
    recognitionHistory: List<RecognitionHistoryEntry>,
    replay: ReplayState,
    replayCards: List<ReplayHeroCard>,
    replayLandingPage: ReplayStoryPage,
    replayYear: ReplayYear? = null,
    detailActiveShelf: HomeShelf?,
    detailSearching: Boolean,
    isLocalDetail: Boolean,
    refreshing: Set<MainViewModel.Feed>,
    showRecognitionHistoryClearConfirmation: Boolean,
    showRadioHistoryClearConfirmation: Boolean,
    reorderTarget: UserPlaylist?,
    reorderEntries: UiState<List<Song>>,
    reorderSaving: Boolean,
    reduceDynamicBlur: Boolean,
    radioLabel: String,
    historyLabel: String,
    replayLabel: String,
    searchLabel: String,
): AppNavigationScreenStates = AppNavigationScreenStates(
    selectedTab = selectedTab,
    selectedMoodGenre = selectedMoodGenre,
    visibleEntry = visibleEntry,
    detail = detail,
    detailStack = detailStack,
    signedIn = signedIn,
    account = account,
    selectedChannelName = selectedChannelName,
    player = player,
    listPadding = listPadding,
    artworkMotion = artworkMotion,
    windowWidth = windowWidth,
    radioSubpageBack = radioSubpageBack,
    recognitionOpen = recognitionOpen,
    showDiwali = showDiwali,
    diwaliFestive = diwaliFestive,
    searchSource = searchSource,
    searchFocusRequested = searchFocusRequested,
    searchScrollReset = searchScrollReset,
    query = query,
    filter = filter,
    results = results,
    searchLoadingMore = searchLoadingMore,
    searchHistory = searchHistory,
    searchSuggestions = searchSuggestions,
    libraryResults = libraryResults,
    addonResults = addonResults,
    addonCeiling = addonCeiling,
    releaseLibrary = releaseLibrary,
    songSort = songSort,
    savedCollections = savedCollections,
    downloadedReleases = downloadedReleases,
    offlinePlaylistGroups = offlinePlaylistGroups,
    localPlaylistItems = localPlaylistItems,
    webdavUrl = webdavUrl,
    activeJamInviteCode = activeJamInviteCode,
    activeJamInviteServer = activeJamInviteServer,
    homeState = homeState,
    visibleHomeState = visibleHomeState,
    homeLoadingMore = homeLoadingMore,
    homeRecentlyPlayedLoading = homeRecentlyPlayedLoading,
    hideRecents = hideRecents,
    topPicks = topPicks,
    topPicksLoading = topPicksLoading,
    hideTopPicks = hideTopPicks,
    hideHomeMoods = hideHomeMoods,
    exploreState = exploreState,
    moodGenreShelves = moodGenreShelves,
    libraryState = libraryState,
    historyState = historyState,
    radioHistory = radioHistory,
    radioFavorites = radioFavorites,
    recognitionHistory = recognitionHistory,
    replay = replay,
    replayCards = replayCards,
    replayLandingPage = replayLandingPage,
    replayYear = replayYear,
    detailActiveShelf = detailActiveShelf,
    detailSearching = detailSearching,
    isLocalDetail = isLocalDetail,
    refreshing = refreshing,
    showRecognitionHistoryClearConfirmation = showRecognitionHistoryClearConfirmation,
    showRadioHistoryClearConfirmation = showRadioHistoryClearConfirmation,
    reorderTarget = reorderTarget,
    reorderEntries = reorderEntries,
    reorderSaving = reorderSaving,
    reduceDynamicBlur = reduceDynamicBlur,
    radioLabel = radioLabel,
    historyLabel = historyLabel,
    replayLabel = replayLabel,
    searchLabel = searchLabel,
)

@Immutable
data class AppNavigationScreenActions(
    val onSelectTab: (Int) -> Unit,
    val onRadioSubpageBackChanged: ((() -> Unit)?) -> Unit,
    val onSearchSourceChange: (SearchSource) -> Unit,
    val onSearchFocusHandled: () -> Unit,
    val onSongSwipe: (Song) -> Unit,
    val onOpenSongMenu: (Song) -> Unit,
    val onOpenBrowseMenu: (BrowseTarget) -> Unit,
    val onLibraryItemClick: (ShelfItem) -> Unit,
    val onBrowseLongPress: (ShelfItem) -> Unit,
    val onShelfLongPress: (ShelfItem) -> Unit,
    val onPlayRadio: (Song, QueueSource) -> Unit,
    val onPlayFrom: (List<Song>, Int, QueueSource, Boolean, String?) -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onToggleShuffle: () -> Unit,
    val onPlayRecognizedSong: (RecognitionResult) -> Unit,
    val onPlayRecognitionHistoryEntry: (RecognitionHistoryEntry) -> Unit,
    val onStartRadio: (Song) -> Unit,
    val onOpenTopPick: (TopPick, String) -> Unit,
    val onPlayMood: (TopPickMood, String) -> Unit,
    val onStartDownload: (List<Song>, DownloadTarget?) -> Unit,
    val onDownloadFromCache: ((List<Song>) -> Unit)?,
    val onRemoveFromCache: ((List<Song>) -> Unit)?,
    val onUploadToWebDav: (List<Song>) -> Unit,
    val onShowQueueNotice: (String) -> Unit,
    val onSetReplayPeriod: (ReplayPeriod) -> Unit,
    val onOpenReplayStory: (ReplayStoryPage) -> Unit,
    val onShareReplay: () -> Unit,
    val onOpenReplayLandingPage: (ReplayStoryPage) -> Unit,
    val onOpenReplayYear: () -> Unit = {},
    val onStationActions: (StationMenuTarget) -> Unit,
    val onBlockedAddonSong: (Song) -> Unit,
    val onCreatingPlaylist: () -> Unit,
    val onCreatingOfflinePlaylist: () -> Unit,
    val onShowSpotifyImport: () -> Unit,
    val onOpenWebSession: (WebSessionMode) -> Unit,
    val onShowDiwali: () -> Unit,
    val onShowUpdateDialog: () -> Unit,
    val onShowAboutWhatsNew: () -> Unit,
    val onShowLyricsSources: () -> Unit,
    val onShowTranslationLanguage: () -> Unit,
    val onShowAppLanguage: () -> Unit,
    val onShowListenBrainzLogin: () -> Unit,
    val onShowLastfmLogin: () -> Unit,
    val onShowDiscordLogin: () -> Unit,
    val onShowSpotifyLogin: () -> Unit,
    val onShowSpotifyCanvasAuth: () -> Unit,
    val onShowWebDavEditor: () -> Unit,
    val onShowSmbEditor: () -> Unit,
    val onConfirmJioSaavn: () -> Unit,
    val onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    val onConfirmFixedVolume: () -> Unit,
    val onConfirmDriveDisconnect: () -> Unit,
    val onConfirmDriveRemove: (RemoteDevice) -> Unit,
    val onConfirmDriveRestore: (RemoteDevice) -> Unit,
    val onConfirmDriveRename: (String) -> Unit,
    val onEditingPartyServer: () -> Unit,
    val onEditingSignatureApi: () -> Unit,
    val onDiscordDialog: (DiscordDialog) -> Unit,
    val onEditSource: (SourceConfig) -> Unit,
    val onChooseSourceQuality: (SourceConfig) -> Unit,
    val onExplainOutdatedAddon: (SourceConfig) -> Unit,
    val onShowAccountSelector: () -> Unit,
    val onOpenRecognition: () -> Unit = {},
    val onClearRecognitionHistoryConfirmation: (Boolean) -> Unit,
    val onClearRadioHistoryConfirmation: (Boolean) -> Unit,
    val onDetailSearchingChange: (Boolean) -> Unit,
    val onReorderTargetChange: (UserPlaylist?) -> Unit,
    val onReorderSavingChange: (Boolean) -> Unit,
    val onEditPlaylistTargetChange: (UserPlaylist?) -> Unit,
    val onStartReorderPlaylist: (UserPlaylist) -> Unit,
    val onFolderSortOf: (String) -> LocalMusicSort,
    val onFolderViewTypeOf: (String) -> LibraryViewType,
    val onLibraryLinks: @Composable () -> List<LibraryLink>,
    val onLibraryDeviceItems: @Composable (List<SavedCollection>) -> List<ShelfItem>,
    val onTopBarHeight: @Composable () -> Dp,
    val onRefusedByHost: () -> Boolean,
    val onOpenByName: (String?, String, String?, BrowseType, String?) -> Unit,
)

@Composable
internal fun rememberAppNavigationScreenActions(
    onSelectTab: (Int) -> Unit,
    onRadioSubpageBackChanged: ((() -> Unit)?) -> Unit,
    onSearchSourceChange: (SearchSource) -> Unit,
    onSearchFocusHandled: () -> Unit,
    onSongSwipe: (Song) -> Unit,
    onOpenSongMenu: (Song) -> Unit,
    onOpenBrowseMenu: (BrowseTarget) -> Unit,
    onLibraryItemClick: (ShelfItem) -> Unit,
    onBrowseLongPress: (ShelfItem) -> Unit,
    onShelfLongPress: (ShelfItem) -> Unit,
    onPlayRadio: (Song, QueueSource) -> Unit,
    onPlayFrom: (List<Song>, Int, QueueSource, Boolean, String?) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPlayRecognizedSong: (RecognitionResult) -> Unit,
    onPlayRecognitionHistoryEntry: (RecognitionHistoryEntry) -> Unit,
    onStartRadio: (Song) -> Unit,
    onOpenTopPick: (TopPick, String) -> Unit,
    onPlayMood: (TopPickMood, String) -> Unit,
    onStartDownload: (List<Song>, DownloadTarget?) -> Unit,
    onDownloadFromCache: ((List<Song>) -> Unit)?,
    onRemoveFromCache: ((List<Song>) -> Unit)?,
    onUploadToWebDav: (List<Song>) -> Unit,
    onShowQueueNotice: (String) -> Unit,
    onSetReplayPeriod: (ReplayPeriod) -> Unit,
    onOpenReplayStory: (ReplayStoryPage) -> Unit,
    onShareReplay: () -> Unit,
    onOpenReplayLandingPage: (ReplayStoryPage) -> Unit,
    onOpenReplayYear: () -> Unit = {},
    onStationActions: (StationMenuTarget) -> Unit,
    onBlockedAddonSong: (Song) -> Unit,
    onCreatingPlaylist: () -> Unit,
    onCreatingOfflinePlaylist: () -> Unit,
    onShowSpotifyImport: () -> Unit,
    onOpenWebSession: (WebSessionMode) -> Unit,
    onShowDiwali: () -> Unit,
    onShowUpdateDialog: () -> Unit,
    onShowAboutWhatsNew: () -> Unit,
    onShowLyricsSources: () -> Unit,
    onShowTranslationLanguage: () -> Unit,
    onShowAppLanguage: () -> Unit,
    onShowListenBrainzLogin: () -> Unit,
    onShowLastfmLogin: () -> Unit,
    onShowDiscordLogin: () -> Unit,
    onShowSpotifyLogin: () -> Unit,
    onShowSpotifyCanvasAuth: () -> Unit,
    onShowWebDavEditor: () -> Unit,
    onShowSmbEditor: () -> Unit,
    onConfirmJioSaavn: () -> Unit,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    onConfirmDriveDisconnect: () -> Unit,
    onConfirmDriveRemove: (RemoteDevice) -> Unit,
    onConfirmDriveRestore: (RemoteDevice) -> Unit,
    onConfirmDriveRename: (String) -> Unit,
    onEditingPartyServer: () -> Unit,
    onEditingSignatureApi: () -> Unit,
    onDiscordDialog: (DiscordDialog) -> Unit,
    onEditSource: (SourceConfig) -> Unit,
    onChooseSourceQuality: (SourceConfig) -> Unit,
    onExplainOutdatedAddon: (SourceConfig) -> Unit,
    onShowAccountSelector: () -> Unit,
    onOpenRecognition: () -> Unit = {},
    onClearRecognitionHistoryConfirmation: (Boolean) -> Unit,
    onClearRadioHistoryConfirmation: (Boolean) -> Unit,
    onDetailSearchingChange: (Boolean) -> Unit,
    onReorderTargetChange: (UserPlaylist?) -> Unit,
    onReorderSavingChange: (Boolean) -> Unit,
    onEditPlaylistTargetChange: (UserPlaylist?) -> Unit,
    onStartReorderPlaylist: (UserPlaylist) -> Unit,
    onFolderSortOf: (String) -> LocalMusicSort,
    onFolderViewTypeOf: (String) -> LibraryViewType,
    onLibraryLinks: @Composable () -> List<LibraryLink>,
    onLibraryDeviceItems: @Composable (List<SavedCollection>) -> List<ShelfItem>,
    onTopBarHeight: @Composable () -> Dp,
    onRefusedByHost: () -> Boolean,
    onOpenByName: (String?, String, String?, BrowseType, String?) -> Unit,
): AppNavigationScreenActions = AppNavigationScreenActions(
    onSelectTab = onSelectTab,
    onRadioSubpageBackChanged = onRadioSubpageBackChanged,
    onSearchSourceChange = onSearchSourceChange,
    onSearchFocusHandled = onSearchFocusHandled,
    onSongSwipe = onSongSwipe,
    onOpenSongMenu = onOpenSongMenu,
    onOpenBrowseMenu = onOpenBrowseMenu,
    onLibraryItemClick = onLibraryItemClick,
    onBrowseLongPress = onBrowseLongPress,
    onShelfLongPress = onShelfLongPress,
    onPlayRadio = onPlayRadio,
    onPlayFrom = onPlayFrom,
    onTogglePlayPause = onTogglePlayPause,
    onToggleShuffle = onToggleShuffle,
    onPlayRecognizedSong = onPlayRecognizedSong,
    onPlayRecognitionHistoryEntry = onPlayRecognitionHistoryEntry,
    onStartRadio = onStartRadio,
    onOpenTopPick = onOpenTopPick,
    onPlayMood = onPlayMood,
    onStartDownload = onStartDownload,
    onDownloadFromCache = onDownloadFromCache,
    onRemoveFromCache = onRemoveFromCache,
    onUploadToWebDav = onUploadToWebDav,
    onShowQueueNotice = onShowQueueNotice,
    onSetReplayPeriod = onSetReplayPeriod,
    onOpenReplayStory = onOpenReplayStory,
    onShareReplay = onShareReplay,
    onOpenReplayLandingPage = onOpenReplayLandingPage,
    onOpenReplayYear = onOpenReplayYear,
    onStationActions = onStationActions,
    onBlockedAddonSong = onBlockedAddonSong,
    onCreatingPlaylist = onCreatingPlaylist,
    onCreatingOfflinePlaylist = onCreatingOfflinePlaylist,
    onShowSpotifyImport = onShowSpotifyImport,
    onOpenWebSession = onOpenWebSession,
    onShowDiwali = onShowDiwali,
    onShowUpdateDialog = onShowUpdateDialog,
    onShowAboutWhatsNew = onShowAboutWhatsNew,
    onShowLyricsSources = onShowLyricsSources,
    onShowTranslationLanguage = onShowTranslationLanguage,
    onShowAppLanguage = onShowAppLanguage,
    onShowListenBrainzLogin = onShowListenBrainzLogin,
    onShowLastfmLogin = onShowLastfmLogin,
    onShowDiscordLogin = onShowDiscordLogin,
    onShowSpotifyLogin = onShowSpotifyLogin,
    onShowSpotifyCanvasAuth = onShowSpotifyCanvasAuth,
    onShowWebDavEditor = onShowWebDavEditor,
    onShowSmbEditor = onShowSmbEditor,
    onConfirmJioSaavn = onConfirmJioSaavn,
    onConfirmBitPerfect = onConfirmBitPerfect,
    onConfirmFixedVolume = onConfirmFixedVolume,
    onConfirmDriveDisconnect = onConfirmDriveDisconnect,
    onConfirmDriveRemove = onConfirmDriveRemove,
    onConfirmDriveRestore = onConfirmDriveRestore,
    onConfirmDriveRename = onConfirmDriveRename,
    onEditingPartyServer = onEditingPartyServer,
    onEditingSignatureApi = onEditingSignatureApi,
    onDiscordDialog = onDiscordDialog,
    onEditSource = onEditSource,
    onChooseSourceQuality = onChooseSourceQuality,
    onExplainOutdatedAddon = onExplainOutdatedAddon,
    onShowAccountSelector = onShowAccountSelector,
    onOpenRecognition = onOpenRecognition,
    onClearRecognitionHistoryConfirmation = onClearRecognitionHistoryConfirmation,
    onClearRadioHistoryConfirmation = onClearRadioHistoryConfirmation,
    onDetailSearchingChange = onDetailSearchingChange,
    onReorderTargetChange = onReorderTargetChange,
    onReorderSavingChange = onReorderSavingChange,
    onEditPlaylistTargetChange = onEditPlaylistTargetChange,
    onStartReorderPlaylist = onStartReorderPlaylist,
    onFolderSortOf = onFolderSortOf,
    onFolderViewTypeOf = onFolderViewTypeOf,
    onLibraryLinks = onLibraryLinks,
    onLibraryDeviceItems = onLibraryDeviceItems,
    onTopBarHeight = onTopBarHeight,
    onRefusedByHost = onRefusedByHost,
    onOpenByName = onOpenByName,
)

@OptIn(ExperimentalMaterial3Api::class)
@Immutable
data class AppNavigationListStates(
    val homeListState: LazyListState,
    val exploreListState: LazyListState,
    val libraryListState: LazyListState,
    val searchListState: LazyListState,
    val historyListState: LazyListState,
    val replayListState: LazyListState,
    val moodGenreListState: LazyListState,
    val libraryShowAllGridState: LazyGridState,
    val moodsGridState: LazyGridState,
    val homePull: PullToRefreshState,
    val explorePull: PullToRefreshState,
    val libraryPull: PullToRefreshState,
    val radioPull: PullToRefreshState,
    val radioListState: LazyListState? = null,
)

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun AppNavigationHost(
    targetState: AppDestination,
    navigator: AppNavigator,
    viewModel: MainViewModel,
    hazeState: HazeState,
    glassActive: Boolean,
    glassSamplesBackdrop: Boolean,
    appBackdrop: LayerBackdrop,
    navBarScroll: NestedScrollConnection,
    detailListStates: MutableMap<String, LazyListState>,
    localFolderStates: MutableMap<String, LocalFolderState>,
    pageStates: SaveableStateHolder,
    pageKeysSeen: MutableSet<String>,
    radioHistoryStore: RadioHistoryStore,
    radioFavoritesStore: RadioFavoritesStore,
    radioFavoriteScope: CoroutineScope,
    states: AppNavigationScreenStates,
    lists: AppNavigationListStates,
    actions: AppNavigationScreenActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val visualConfig = LocalSoundChordVisualConfig.current
    val activeDownloads by Downloads.active.collectAsStateWithLifecycle()
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()
    val shuffleEnabled by QueueShuffle.enabled.collectAsStateWithLifecycle()
    val melodicDownloadStatuses = remember(activeDownloads, savedDownloads) {
        buildMap {
            savedDownloads.keys.forEach { put(it, MelodicDownloadStatus.DOWNLOADED) }
            activeDownloads.forEach { (id, download) ->
                if (id !in savedDownloads) put(
                    id,
                    when (download) {
                        is DownloadState.Queued -> MelodicDownloadStatus.QUEUED
                        is DownloadState.Running -> MelodicDownloadStatus.DOWNLOADING
                        is DownloadState.Failed -> MelodicDownloadStatus.NONE
                    },
                )
            }
        }
    }
    val melodicSearchMoodGenres by viewModel.melodicSearchMoodGenres.collectAsStateWithLifecycle()
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            com.soundchord.features.editorial.data.AppleMusicEditorialRepository.init(context)
            HomeHybridDatabaseCache.init(context)
            DaypartRepository.init(context)
            StationsForYouRepository.init(context)
            PlaylistsForYouRepository.init(context)
        }
    }
    val homeCacheKey = viewModel.currentHomeCacheKey()
    val scope = rememberCoroutineScope()
    val radioSort = AppSettings.librarySort.collectAsStateWithLifecycle().value
    val radioListState = lists.radioListState ?: rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val hideHomeEditorial = AppSettings.hideHomeEditorial.collectAsStateWithLifecycle().value
    var homeEditorialShelves by remember { mutableStateOf<List<HomeShelf>>(emptyList()) }
    var daypartShelves by remember {
        mutableStateOf<List<HomeShelf>>(
            emptyList()
        )
    }
    var personalizedEssentialsShelf by remember { mutableStateOf<HomeShelf?>(null) }
    var stationsForYou by remember {
        mutableStateOf<List<TopPick>>(
            emptyList()
        )
    }
    var playlistsForYou by remember {
        mutableStateOf<List<TopPick>>(
            emptyList()
        )
    }
    LaunchedEffect(hideHomeEditorial, states.account?.name) {
        if (hideHomeEditorial) return@LaunchedEffect
        val cachedDaypart = withContext(Dispatchers.IO) {
            DaypartRepository.init(context)
            DaypartRepository.getCachedShelves(
                daypart = com.soundchord.features.daypart.model.Daypart.current(),
                accountHash = DaypartRepository.resolveAccountHash(states.account?.name),
            ).orEmpty()
        }
        if (cachedDaypart.isNotEmpty()) daypartShelves = cachedDaypart
    }
    LaunchedEffect(homeCacheKey) {
        val snapshot = withContext(Dispatchers.IO) {
            HomeHybridDatabaseCache.init(context)
            HomeHybridDatabaseCache.getPinnedSnapshot(homeCacheKey)
        }
        if (NativeHomeShelvesHolder.lastValidSongMixes == null && snapshot.songMixes != null) {
            NativeHomeShelvesHolder.lastValidSongMixes = snapshot.songMixes
        }
        if (NativeHomeShelvesHolder.lastValidDiscoveriesFavorites == null && snapshot.discoveriesFavorites != null) {
            NativeHomeShelvesHolder.lastValidDiscoveriesFavorites = snapshot.discoveriesFavorites
        }
        if (NativeHomeShelvesHolder.lastValidDailyDiscovery == null && snapshot.dailyDiscovery != null) {
            NativeHomeShelvesHolder.lastValidDailyDiscovery = snapshot.dailyDiscovery
        }
        if (NativeHomeShelvesHolder.lastValidForgottenFavorites == null && snapshot.forgottenFavorites != null) {
            NativeHomeShelvesHolder.lastValidForgottenFavorites = snapshot.forgottenFavorites
        }
    }
    LaunchedEffect(hideHomeEditorial) {
        if (hideHomeEditorial) {
            homeEditorialShelves = emptyList()
            daypartShelves = emptyList()
            personalizedEssentialsShelf = null
            stationsForYou = emptyList()
            playlistsForYou = emptyList()
            TopPicks.editorialHeroResolver = { _, _ -> emptyList() }
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            com.soundchord.features.editorial.data.AppleMusicEditorialRepository.init(context)
            HomeHybridDatabaseCache.init(context)
            DaypartRepository.init(context)
            StationsForYouRepository.init(context)
            PlaylistsForYouRepository.init(context)
        }
        TopPicks.editorialHeroResolver = { now, genres ->
            if (AppSettings.hideHomeEditorial.value) {
                emptyList()
            } else {
                com.soundchord.features.editorial.data.AppleMusicEditorialRepository.resolveHeroTopPicks(now, genres)
            }
        }
        homeEditorialShelves = com.soundchord.features.editorial.data.AppleMusicEditorialRepository.getHomeDiscoveryShelves()
        val cachedStations = withContext(Dispatchers.IO) {
            StationsForYouRepository.getCachedStations(identity = states.account?.name)
        }
        if (!cachedStations.isNullOrEmpty()) {
            stationsForYou = cachedStations
        }
        val cachedPlaylists = withContext(Dispatchers.IO) {
            PlaylistsForYouRepository.getCachedPlaylists(identity = states.account?.name)
        }
        if (!cachedPlaylists.isNullOrEmpty()) {
            playlistsForYou = cachedPlaylists
        }
    }
    var lastMixesSnapshot by remember(homeCacheKey) { mutableStateOf<HomeShelf?>(null) }
    var lastPinnedSnapshot by remember(homeCacheKey) { mutableStateOf<List<Pair<String, HomeShelf>>?>(null) }
    var resolvedUserTaste by remember { mutableStateOf<Pair<List<String>, List<String>>?>(null) }

    // Home data gets published in several small batches. Normalize it off the UI
    // thread and only write a snapshot when its derived rows actually changed.
    LaunchedEffect(states.visibleHomeState, homeCacheKey) {
        val homeShelves = (states.visibleHomeState as? UiState.Success)?.data.orEmpty()
        val mixes = withContext(Dispatchers.Default) {
            HomeHybridDatabaseCache.extractValidSongMixesShelf(homeShelves)
        }
        if (mixes != null && mixes != lastMixesSnapshot) {
            lastMixesSnapshot = mixes
            val cached = withContext(Dispatchers.IO) { HomeHybridDatabaseCache.getSongMixes(homeCacheKey) }
            val persisted = if (mixes == cached) {
                cached
            } else {
                withContext(Dispatchers.IO) {
                    HomeHybridDatabaseCache.putSongMixes(homeCacheKey, mixes)
                    HomeHybridDatabaseCache.getSongMixes(homeCacheKey) ?: mixes
                }
            }
            NativeHomeShelvesHolder.lastValidSongMixes = persisted
        }
    }

    LaunchedEffect(homeCacheKey) {
        val cached = withContext(Dispatchers.IO) { HomeHybridDatabaseCache.getPinnedSnapshot(homeCacheKey) }
        if (NativeHomeShelvesHolder.lastValidDiscoveriesFavorites == null) {
            NativeHomeShelvesHolder.lastValidDiscoveriesFavorites = cached.discoveriesFavorites
        }
        if (NativeHomeShelvesHolder.lastValidDailyDiscovery == null) {
            NativeHomeShelvesHolder.lastValidDailyDiscovery = cached.dailyDiscovery
        }
        if (NativeHomeShelvesHolder.lastValidForgottenFavorites == null) {
            NativeHomeShelvesHolder.lastValidForgottenFavorites = cached.forgottenFavorites
        }
        val pinned = withContext(Dispatchers.Default) {
            listOfNotNull(
                NativeHomeShelvesHolder.lastValidDiscoveriesFavorites?.let { HomeHybridDatabaseCache.SLOT_DISCOVERIES_FAVORITES to it },
                NativeHomeShelvesHolder.lastValidDailyDiscovery?.let { HomeHybridDatabaseCache.SLOT_DAILY_DISCOVERY to it },
                NativeHomeShelvesHolder.lastValidForgottenFavorites?.let { HomeHybridDatabaseCache.SLOT_FORGOTTEN_FAVORITES to it },
            )
        }
        if (pinned.isNotEmpty() && pinned != lastPinnedSnapshot) {
            val changed = pinned.filter { (slot, shelf) ->
                when (slot) {
                    HomeHybridDatabaseCache.SLOT_DISCOVERIES_FAVORITES -> shelf != cached.discoveriesFavorites
                    HomeHybridDatabaseCache.SLOT_DAILY_DISCOVERY -> shelf != cached.dailyDiscovery
                    HomeHybridDatabaseCache.SLOT_FORGOTTEN_FAVORITES -> shelf != cached.forgottenFavorites
                    else -> true
                }
            }
            if (changed.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    changed.forEach { (slot, shelf) -> HomeHybridDatabaseCache.putPinnedShelf(homeCacheKey, slot, shelf) }
                }
            }
            lastPinnedSnapshot = pinned
        }
    }

    LaunchedEffect(hideHomeEditorial) {
        if (hideHomeEditorial) {
            daypartShelves = emptyList()
            personalizedEssentialsShelf = null
            stationsForYou = emptyList()
            playlistsForYou = emptyList()
            TopPicks.editorialHeroResolver = { _, _ -> emptyList() }
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            com.soundchord.features.editorial.data.AppleMusicEditorialRepository.init(context)
            HomeHybridDatabaseCache.init(context)
            DaypartRepository.init(context)
            StationsForYouRepository.init(context)
            PlaylistsForYouRepository.init(context)
        }
        TopPicks.editorialHeroResolver = { now, genres ->
            if (AppSettings.hideHomeEditorial.value) emptyList()
            else com.soundchord.features.editorial.data.AppleMusicEditorialRepository.resolveHeroTopPicks(now, genres)
        }
        homeEditorialShelves = com.soundchord.features.editorial.data.AppleMusicEditorialRepository.getHomeDiscoveryShelves()
    }

    LaunchedEffect(states.account, hideHomeEditorial) {
        if (hideHomeEditorial) return@LaunchedEffect
        val cachedStations = withContext(Dispatchers.IO) {
            StationsForYouRepository.getCachedStations(identity = states.account?.name)
        }
        if (!cachedStations.isNullOrEmpty()) stationsForYou = cachedStations
        val cachedPlaylists = withContext(Dispatchers.IO) {
            PlaylistsForYouRepository.getCachedPlaylists(identity = states.account?.name)
        }
        if (!cachedPlaylists.isNullOrEmpty()) playlistsForYou = cachedPlaylists
    }

    LaunchedEffect(
        states.historyState,
        states.libraryState,
        states.savedCollections,
        states.topPicks,
        states.visibleHomeState,
        hideHomeEditorial,
    ) {
        if (hideHomeEditorial) return@LaunchedEffect
        val homeShelves = (states.visibleHomeState as? UiState.Success)?.data.orEmpty()
        resolvedUserTaste = withContext(Dispatchers.Default) {
            val resolvedArtists = UserArtistPoolResolver.resolveUserRealArtists(
                historyState = states.historyState,
                libraryState = states.libraryState,
                savedCollections = states.savedCollections,
                topPicks = states.topPicks,
                homeShelves = homeShelves,
            )
            resolvedArtists to UserArtistPoolResolver.resolveUserGenreKeywords(
                historyState = states.historyState,
                libraryState = states.libraryState,
                homeShelves = homeShelves,
            )
        }
    }

    LaunchedEffect(
        states.account,
        resolvedUserTaste,
        states.visibleHomeState,
        states.topPicks,
        homeEditorialShelves,
        hideHomeEditorial,
    ) {
        if (hideHomeEditorial) return@LaunchedEffect
        val (artists, genres) = resolvedUserTaste ?: return@LaunchedEffect
        val homeShelves = (states.visibleHomeState as? UiState.Success)?.data.orEmpty()
        val personalizedDaypart = DaypartRepository.getDaypartShelves(
            homeShelves = homeShelves,
            editorialShelves = homeEditorialShelves,
            daypart = com.soundchord.features.daypart.model.Daypart.current(),
            userArtists = artists,
            userGenreKeywords = genres,
            identity = states.account?.name,
        )
        if (personalizedDaypart.isNotEmpty()) daypartShelves = personalizedDaypart
        DaypartRepository.getPersonalizedEssentialsShelf(
            homeShelves = homeShelves,
            editorialShelves = homeEditorialShelves,
            userArtists = artists,
            userGenreKeywords = genres,
            identity = states.account?.name,
        )?.let { personalizedEssentialsShelf = it }
        val cachedPlaylists = PlaylistsForYouRepository.getPlaylistsForYou(
            homeShelves = homeShelves,
            editorialShelves = homeEditorialShelves,
            identity = states.account?.name,
            topPicks = states.topPicks,
            localArtists = AppSettings.onboardingArtists.value.map { ArtistRef(name = it.name, browseId = it.browseId) },
            userArtists = artists,
        )
        if (cachedPlaylists.isNotEmpty()) playlistsForYou = cachedPlaylists
    }

    LaunchedEffect(states.account, states.visibleHomeState) {
        if (hideHomeEditorial) return@LaunchedEffect
        val homeShelves = (states.visibleHomeState as? UiState.Success)?.data.orEmpty()
        val resolvedStations = StationsForYouRepository.getStationsForYou(
            homeShelves = homeShelves,
            identity = states.account?.name,
            listenerName = states.account?.name,
            localArtists = AppSettings.onboardingArtists.value.map { ArtistRef(name = it.name, browseId = it.browseId) },
        )
        if (resolvedStations.isNotEmpty()) stationsForYou = resolvedStations
    }

    val navTransition = updateTransition(targetState = targetState, label = "nav_content")
    val isNavTransitionRunning by remember(navTransition) {
        derivedStateOf { navTransition.currentState != navTransition.targetState }
    }
    val navMeta = remember { NavTransitionMeta() }
    val useAppBackdrop = visualConfig.isLiquidGlass &&
        visualConfig.glassChromeEnabled &&
        glassActive &&
        glassSamplesBackdrop

    Box(
        modifier = modifier
            .then(
                if (visualConfig.blurEnabled) {
                    Modifier.hazeSource(hazeState)
                } else {
                    Modifier
                },
            )
            .then(
                if (useAppBackdrop) {
                    Modifier.layerBackdrop(appBackdrop)
                } else {
                    Modifier
                },
            )
            .then(
                if (visualConfig.isLiquidGlass) {
                    Modifier.nestedScroll(navBarScroll)
                } else {
                    Modifier
                },
            ),
    ) {
    navTransition.AnimatedContent(
        contentKey = { destination ->
            if (destination is AppDestination.Tab) "tabs" else destination.key
        },
        transitionSpec = {
            val initial = initialState
            val target = targetState
            val tabSwap = initial is AppDestination.Tab && target is AppDestination.Tab
            navMeta.lastWasTabSwap = tabSwap

            if (tabSwap) {
                navMeta.lastWasPop = false
                if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS && !visualConfig.reduceMotion) {
                    (fadeIn(tween(160, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(140, easing = FastOutSlowInEasing))).apply {
                        targetContentZIndex = navMeta.keepZ()
                    }
                } else {
                    (EnterTransition.None togetherWith ExitTransition.None).apply {
                        targetContentZIndex = navMeta.keepZ()
                    }
                }
            } else if (visualConfig.reduceMotion) {
                navMeta.lastWasPop = false
                (fadeIn(tween(REDUCE_MOTION_FADE_MS)) togetherWith
                    fadeOut(tween(REDUCE_MOTION_FADE_MS))).apply {
                    targetContentZIndex = navMeta.pushZ()
                }
            } else {
                val isPop = when {
                    initial is AppDestination.Tab -> false
                    target is AppDestination.Tab -> true
                    initial is AppDestination.Release && target is AppDestination.Release ->
                        states.detailStack.none { it.browseId == initial.browseId }
                    initial is AppDestination.Route && target is AppDestination.Route ->
                        target.entry.id < initial.entry.id
                    initial is AppDestination.Release && target is AppDestination.Route ->
                        states.detailStack.none { it.browseId == initial.browseId }
                    initial is AppDestination.Route && target is AppDestination.Release ->
                        navigator.entries.none { it.id == initial.entry.id }
                    else -> false
                }
                navMeta.lastWasPop = isPop

                if (isPop) {
                    (slideInHorizontally(
                        animationSpec = tween(IOS_NAV_POP_MS, easing = IOS_NAV_EASING),
                        initialOffsetX = { fullWidth -> -(fullWidth * IOS_NAV_PARALLAX_FRACTION).roundToInt() },
                    ) togetherWith slideOutHorizontally(
                        animationSpec = tween(IOS_NAV_POP_MS, easing = IOS_NAV_EASING),
                        targetOffsetX = { fullWidth -> fullWidth },
                    )).apply {
                        targetContentZIndex = navMeta.popZ()
                    }
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(IOS_NAV_PUSH_MS, easing = IOS_NAV_EASING),
                        initialOffsetX = { fullWidth -> fullWidth },
                    ) togetherWith slideOutHorizontally(
                        animationSpec = tween(IOS_NAV_PUSH_MS, easing = IOS_NAV_EASING),
                        targetOffsetX = { fullWidth -> -(fullWidth * IOS_NAV_PARALLAX_FRACTION).roundToInt() },
                    )).apply {
                        targetContentZIndex = navMeta.pushZ()
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { destination ->
        val key = destination.key
        val pageRoute = (destination as? AppDestination.Route)?.entry?.route
        val live = (destination as? AppDestination.Release)?.let { release ->
            states.detailStack.lastOrNull()?.takeIf { it.browseId == release.browseId }
        }
        val held = remember(key) { mutableStateOf(live) }
        if (live != null) held.value = live
        val page = held.value
        val pageDetailListState = remember(key) {
            detailListStates.getOrPut(key) { LazyListState() }
        }

        val onHomeItemClick: (ShelfItem, String) -> Unit = remember(actions, viewModel) {
            { item: ShelfItem, shelfTitle: String ->
                val song = shelfSong(item)
                val browseId = item.browseId
                when {
                    song != null -> actions.onPlayRadio(
                        song,
                        QueueSource(shelfTitle, PlaybackSourceType.HOME),
                    )
                    browseId != null -> viewModel.openDetail(
                        browseId = browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            }
        }
        val onHomeTopPickLongPress: (TopPick) -> Unit = remember(actions) {
            { pick: TopPick ->
                pick.browseId?.let { browseId ->
                    actions.onShelfLongPress(
                        ShelfItem(
                            title = pick.title,
                            subtitle = pick.artistName.orEmpty(),
                            thumbnailUrl = pick.images.firstOrNull(),
                            videoId = null,
                            browseId = browseId,
                        ),
                    )
                }
            }
        }
        val onExploreShelfItemClick: (HomeShelf, ShelfItem) -> Unit = remember(actions, viewModel) {
            { shelf: HomeShelf, item: ShelfItem ->
                val song = shelfSong(item)
                val browseId = item.browseId
                when {
                    song != null -> actions.onPlayRadio(
                        song,
                        QueueSource(shelf.title, PlaybackSourceType.EXPLORE, shelf.moreBrowseId),
                    )
                    browseId != null -> viewModel.openDetail(
                        browseId = browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            }
        }
        val onRadioPlayMix: (String, String, String?) -> Unit = remember(viewModel) {
            { browseId: String, title: String, thumbnailUrl: String? ->
                viewModel.openDetail(browseId, title, "YouTube Music mix", thumbnailUrl, BrowseType.PLAYLIST)
            }
        }
        val onRadioPlayStation: (Song) -> Unit = remember(actions, states.radioLabel) {
            { song: Song ->
                actions.onPlayRadio(
                    song,
                    QueueSource(states.radioLabel, PlaybackSourceType.QUEUE, id = song.playbackSourceId),
                )
            }
        }
        val onRadioStationLongPress: (RadioStation, Boolean, Rect, () -> Unit) -> Unit = remember(actions) {
            { station: RadioStation, isFavorite: Boolean, anchor: Rect, toggleFavorite: () -> Unit ->
                actions.onStationActions(StationMenuTarget(station, isFavorite, anchor, toggleFavorite))
            }
        }
        val onLibraryShelfClick: (ShelfItem) -> Unit = remember(navigator, actions) {
            { item: ShelfItem ->
                when (item.browseId) {
                    RADIO_FAVORITES_BROWSE_ID -> navigator.push(AppRoute.RadioFavorites)
                    com.music.bitchord.ui.screens.SUBSONIC_BROWSE_ID -> {
                        val target = if (com.music.bitchord.data.subsonic.Subsonic.server.value != null) {
                            SettingsCategory.MELODIC_SERVER_LIBRARY
                        } else {
                            SettingsCategory.MELODIC_SERVER
                        }
                        navigator.push(AppRoute.SettingsSection(target))
                    }
                    else -> actions.onLibraryItemClick(item)
                }
            }
        }
        val exploreShelves = remember(states.homeState) {
            (states.homeState as? UiState.Success)?.data.orEmpty()
        }

        val pageContent: @Composable () -> Unit = {
            val melodicArtistShelfRoute = (pageRoute as? AppRoute.ArtistShelf)
                ?.takeIf { visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK }
            val melodicArtistShelf = melodicArtistShelfRoute?.shelf
                ?: states.detailActiveShelf?.takeIf {
                    visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK && page?.type == BrowseType.ARTIST
                }
            if (melodicArtistShelf != null) {
                val expandedArtistShelf by viewModel.expandedArtistShelf.collectAsStateWithLifecycle()
                val artistShelfLoading by viewModel.expandedArtistShelfLoading.collectAsStateWithLifecycle()
                val artistBrowseId = melodicArtistShelfRoute?.browseId ?: page?.browseId.orEmpty()
                val shelf = expandedArtistShelf?.takeIf {
                    it.title == melodicArtistShelf.title &&
                        it.moreBrowseId == melodicArtistShelf.moreBrowseId &&
                        it.moreParams == melodicArtistShelf.moreParams &&
                        it.subtitle == melodicArtistShelf.subtitle
                } ?: melodicArtistShelf
                val artistSortKey = remember(shelf.title) {
                    if (shelf.title == YtMusicRepository.ARTIST_POPULAR_SHELF) {
                        "sort_order_artist_popular"
                    } else {
                        "sort_order_artist_${shelf.title.trim().lowercase()}"
                    }
                }
                val initialArtistSort = remember(artistSortKey) {
                    AppSettings.getMelodicSectionSort(artistSortKey, "0").toIntOrNull() ?: 0
                }
                MelodicArtistShelfScreen(
                    shelf = shelf,
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                    isLoading = artistShelfLoading,
                    initialSortOrder = initialArtistSort,
                    onSortOrderChange = { order ->
                        AppSettings.setMelodicSectionSort(artistSortKey, order.toString())
                    },
                    onPlayItems = { items, index ->
                        val songs = items.mapNotNull(::shelfSong)
                        val selected = items.getOrNull(index)?.let(::shelfSong)
                        val startIndex = songs.indexOf(selected)
                        if (startIndex >= 0) actions.onPlayFrom(
                            songs,
                            startIndex,
                            QueueSource(shelf.title, PlaybackSourceType.BROWSE, artistBrowseId),
                            false,
                            null,
                        )
                    },
                    onItemLongPress = { item -> shelfSong(item)?.let { song -> actions.onOpenSongMenu(song) } },
                    onItemClick = { item ->
                        item.browseId?.let { id ->
                            val targetType = if (id.startsWith("apple:playlist:") || id.startsWith("VL") || id.startsWith("PL") || id.startsWith("RD")) BrowseType.PLAYLIST else BrowseType.ALBUM
                            viewModel.openDetail(id, item.title, item.subtitle, item.thumbnailUrl, targetType)
                        } ?: shelfSong(item)?.let { song -> actions.onPlayRadio(song, QueueSource(shelf.title, PlaybackSourceType.BROWSE, artistBrowseId)) }
                    },
                )
            } else if (pageRoute == AppRoute.RecognitionHistory) {
                RecognitionHistoryScreen(
                    entries = states.recognitionHistory,
                    onPlay = actions.onPlayRecognitionHistoryEntry,
                    onRemove = RecognitionHistoryStore::remove,
                    onClear = RecognitionHistoryStore::clear,
                    showClearConfirmation = states.showRecognitionHistoryClearConfirmation,
                    onDismissClearConfirmation = {
                        actions.onClearRecognitionHistoryConfirmation(false)
                    },
                    dialogSurfaceModifier = historyDialogSurface(hazeState, states.reduceDynamicBlur),
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.RadioHistory) {
                RadioHistoryScreen(
                    stations = states.radioHistory,
                    favoriteUuids = states.radioFavorites.mapTo(hashSetOf()) { it.uuid },
                    onPlay = { station ->
                        radioHistoryStore.record(context, station)
                        actions.onPlayRadio(
                            station.toSong(context),
                            QueueSource(states.radioLabel, PlaybackSourceType.QUEUE, id = "radio:${station.uuid}"),
                        )
                    },
                    onFavorite = { station ->
                        radioFavoriteScope.launch {
                            if (states.radioFavorites.any { it.uuid == station.uuid }) radioFavoritesStore.remove(station.uuid)
                            else radioFavoritesStore.add(station)
                        }
                    },
                    showClearDialog = states.showRadioHistoryClearConfirmation,
                    onDismissClearDialog = { actions.onClearRadioHistoryConfirmation(false) },
                    onConfirmClear = {
                        radioHistoryStore.clear()
                        actions.onClearRadioHistoryConfirmation(false)
                    },
                    dialogSurfaceModifier = historyDialogSurface(hazeState, states.reduceDynamicBlur),
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.RadioFavorites) {
                RadioFavoritesScreen(
                    stations = states.radioFavorites,
                    onPlay = { station ->
                        radioHistoryStore.record(context, station)
                        actions.onPlayRadio(
                            station.toSong(context),
                            QueueSource(states.radioLabel, PlaybackSourceType.QUEUE, id = "radio:${station.uuid}"),
                        )
                    },
                    onRemoveFavorite = { station -> radioFavoriteScope.launch { radioFavoritesStore.remove(station.uuid) } },
                    contentPadding = states.listPadding,
                    searching = states.detailSearching,
                    sort = when (radioSort) {
                        LibrarySort.TITLE_ASC -> com.soundchord.features.radio.ui.RadioFavoritesSort.NAME_ASC
                        LibrarySort.TITLE_DESC -> com.soundchord.features.radio.ui.RadioFavoritesSort.NAME_DESC
                        LibrarySort.DEFAULT -> com.soundchord.features.radio.ui.RadioFavoritesSort.DEFAULT
                    },
                )
            } else if (pageRoute == AppRoute.History) {
                HistoryScreen(
                    state = states.historyState,
                    listState = lists.historyListState,
                    currentSong = states.player.song,
                    isPlaying = states.player.isPlaying,
                    onSongClick = { songs, index ->
                        actions.onPlayFrom(songs, index, QueueSource(states.historyLabel, PlaybackSourceType.HISTORY), false, null)
                    },
                    onSongLongPress = { song ->
                        actions.onOpenSongMenu(song)
                    },
                    onSongSwipe = actions.onSongSwipe,
                    onRetry = viewModel::loadHistory,
                    contentPadding = states.listPadding,
                    title = states.historyLabel,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute is AppRoute.LibraryShowAll) {
                val appleMusicLibraryLayout by AppSettings.appleMusicLibraryLayout.collectAsStateWithLifecycle()
                val liveLibrary = (states.libraryState as? UiState.Success)?.data
                val expandedShowAllShelf by viewModel.expandedShowAllShelf.collectAsStateWithLifecycle()
                val expandedShowAllLoading by viewModel.expandedShowAllLoading.collectAsStateWithLifecycle()
                val isMelodicDownloadsShelf = pageRoute.shelf.title == com.music.bitchord.ui.melodic.MELODIC_DOWNLOADS_SHELF
                val isMelodicLocalFilesShelf = pageRoute.shelf.title == com.music.bitchord.ui.melodic.MELODIC_LOCAL_FILES_SHELF
                val isMelodicSmbShelf = pageRoute.shelf.title == com.music.bitchord.ui.melodic.MELODIC_SMB_SHELF
                val isMelodicWebDavShelf = pageRoute.shelf.title == com.music.bitchord.ui.melodic.MELODIC_WEBDAV_SHELF
                val isMelodicRemoteFilesShelf = isMelodicSmbShelf || isMelodicWebDavShelf
                val isMelodicPlaylistsShelf = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
                    pageRoute.shelf.title == YtMusicRepository.PLAYLISTS_SHELF
                val spotifyToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
                val cachedSpotifyPlaylists by com.music.bitchord.data.spotify.SpotifyLibrary.cachedPlaylists.collectAsStateWithLifecycle()
                LaunchedEffect(isMelodicPlaylistsShelf, spotifyToken) {
                    if (isMelodicPlaylistsShelf && spotifyToken.isNotBlank()) {
                        runCatching { com.music.bitchord.data.spotify.SpotifyLibrary.refreshPlaylists() }
                    }
                }
                val melodicSpotifyPlaylists = if (isMelodicPlaylistsShelf && spotifyToken.isNotBlank()) {
                    cachedSpotifyPlaylists
                } else {
                    emptyList()
                }
                val savedReplayForPlaylists = rememberSavedReplayPlaylistItems(
                    signedIn = states.signedIn && isMelodicPlaylistsShelf,
                )
                val isBuiltinLibraryShelf = pageRoute.shelf.title == YtMusicRepository.PLAYLISTS_SHELF ||
                    pageRoute.shelf.title == YtMusicRepository.ARTISTS_SHELF ||
                    pageRoute.shelf.title == YtMusicRepository.ALBUMS_SHELF ||
                    pageRoute.shelf.title == YtMusicRepository.PODCASTS_SHELF ||
                    isMelodicDownloadsShelf ||
                    isMelodicLocalFilesShelf ||
                    isMelodicRemoteFilesShelf
                val melodicDownloadedSongs = emptyList<Song>()
                val melodicLocalSongs by produceState(initialValue = emptyList<Song>(), isMelodicLocalFilesShelf) {
                    value = if (isMelodicLocalFilesShelf) {
                        withContext(Dispatchers.IO) {
                            runCatching { com.music.bitchord.data.LocalMediaRepository.getLocalMusic(context) }.getOrDefault(emptyList())
                        }
                    } else {
                        emptyList()
                    }
                }
                var remoteFilesLoading by remember(pageRoute.shelf.title) { mutableStateOf(false) }
                val melodicRemoteSongs by produceState(initialValue = emptyList<Song>(), isMelodicSmbShelf, isMelodicWebDavShelf) {
                    if (isMelodicSmbShelf) {
                        remoteFilesLoading = true
                        value = withContext(Dispatchers.IO) {
                            runCatching { com.music.bitchord.data.smb.SmbRepository.getSongs() }.getOrDefault(emptyList())
                        }
                        remoteFilesLoading = false
                    } else if (isMelodicWebDavShelf) {
                        remoteFilesLoading = true
                        value = withContext(Dispatchers.IO) {
                            runCatching { com.music.bitchord.data.webdav.WebDavRepository.getSongs() }.getOrDefault(emptyList())
                        }
                        remoteFilesLoading = false
                    } else {
                        value = emptyList()
                    }
                }
                val remoteFolderId = when {
                    isMelodicSmbShelf -> com.music.bitchord.data.smb.SmbConfig.BROWSE_ID
                    isMelodicWebDavShelf -> com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID
                    else -> "local:all"
                }
                val melodicItemCategories = remember(
                    isMelodicDownloadsShelf,
                    isMelodicLocalFilesShelf,
                    isMelodicRemoteFilesShelf,
                    isMelodicPlaylistsShelf,
                    states.downloadedReleases,
                    melodicDownloadedSongs,
                    melodicLocalSongs,
                    melodicRemoteSongs,
                    remoteFolderId,
                    melodicSpotifyPlaylists,
                    savedReplayForPlaylists,
                    liveLibrary,
                ) {
                    val map = HashMap<String, com.music.bitchord.ui.melodic.MelodicCollectionFilter>()
                    if (isMelodicDownloadsShelf) {
                        states.downloadedReleases.forEach { release ->
                            val id = Downloads.pageIdFor(release.id)
                            map[id] = if (release.playlist) {
                                com.music.bitchord.ui.melodic.MelodicCollectionFilter.PLAYLISTS
                            } else {
                                com.music.bitchord.ui.melodic.MelodicCollectionFilter.ALBUMS
                            }
                        }
                        melodicDownloadedSongs.forEach { song ->
                            map[song.videoId] = com.music.bitchord.ui.melodic.MelodicCollectionFilter.SONGS
                        }
                    } else if (isMelodicLocalFilesShelf || isMelodicRemoteFilesShelf) {
                        val folderSongs = if (isMelodicRemoteFilesShelf) melodicRemoteSongs else melodicLocalSongs
                        folderSongs.forEach { song ->
                            map[song.videoId] = com.music.bitchord.ui.melodic.MelodicCollectionFilter.SONGS
                            if (song.artist.isNotBlank()) {
                                map[com.music.bitchord.data.LocalGroups.artistPageId(remoteFolderId, song.artist)] =
                                    com.music.bitchord.ui.melodic.MelodicCollectionFilter.ARTISTS
                            }
                            val albumName = song.albumName.orEmpty()
                            if (albumName.isNotBlank()) {
                                map[com.music.bitchord.data.LocalGroups.albumPageId(remoteFolderId, albumName)] =
                                    com.music.bitchord.ui.melodic.MelodicCollectionFilter.ALBUMS
                            }
                        }
                    } else if (isMelodicPlaylistsShelf) {
                        val soundChordIds = savedReplayForPlaylists.mapNotNullTo(HashSet()) { it.browseId }
                        val spotifyItems = melodicSpotifyPlaylists.map { playlist ->
                            ShelfItem(
                                title = playlist.name,
                                subtitle = playlist.owner ?: context.getString(R.string.spotify),
                                thumbnailUrl = playlist.imageUrl,
                                videoId = null,
                                browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
                            )
                        }
                        val basePlaylists = (
                            (liveLibrary?.shelves?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items
                                ?: pageRoute.shelf.items) +
                                savedReplayForPlaylists +
                                spotifyItems
                            )
                            .distinctBy { it.browseId ?: it.title }
                            .filterNot { it.isAppleMusicExcludedPlaylistCard() }
                        val accountFirstWord = states.account?.name?.trim()?.split(' ')?.firstOrNull()?.takeIf { it.length >= 2 }
                        basePlaylists.forEach { item ->
                            val id = item.browseId.orEmpty()
                            val key = item.browseId ?: item.videoId ?: "${item.title}_${item.subtitle}"
                            val isApple = id.startsWith("apple:playlist:") ||
                                com.music.bitchord.data.canvas.PlaylistMotionStore.getApplePlaylistId(id) != null ||
                                com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(id)?.applePlaylistId != null
                            val isSpotify = id.startsWith(SPOTIFY_PAGE_PREFIX)
                            val isSoundChord = id in soundChordIds ||
                                id.startsWith(com.music.bitchord.data.OfflinePlaylists.PREFIX)
                            val isByYou = (accountFirstWord != null && item.subtitle.contains(accountFirstWord, ignoreCase = true)) ||
                                item.subtitle.equals("You", ignoreCase = true) ||
                                item.subtitle.equals("Tú", ignoreCase = true) ||
                                item.subtitle.contains("YouTube Music account", ignoreCase = true)
                            map[key] = when {
                                isSpotify -> com.music.bitchord.ui.melodic.MelodicCollectionFilter.FROM_SPOTIFY
                                isSoundChord -> com.music.bitchord.ui.melodic.MelodicCollectionFilter.FROM_SOUNDCHORD
                                isApple -> com.music.bitchord.ui.melodic.MelodicCollectionFilter.FROM_APPLE_MUSIC
                                isByYou -> com.music.bitchord.ui.melodic.MelodicCollectionFilter.BY_YOU
                                else -> com.music.bitchord.ui.melodic.MelodicCollectionFilter.FROM_YOUTUBE_MUSIC
                            }
                        }
                    }
                    map
                }
                val shelf = when (pageRoute.shelf.title) {
                    YtMusicRepository.PLAYLISTS_SHELF -> {
                        val savedReplayItems = rememberSavedReplayPlaylistItems(states.signedIn)
                        val baseShelf = if (liveLibrary == null) {
                            pageRoute.shelf
                        } else {
                            liveLibrary.shelves.firstOrNull {
                                it.title == YtMusicRepository.PLAYLISTS_SHELF
                            } ?: HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, emptyList())
                        }
                        val spotifyItems = if (isMelodicPlaylistsShelf) {
                            melodicSpotifyPlaylists.map { playlist ->
                                ShelfItem(
                                    title = playlist.name,
                                    subtitle = playlist.owner ?: context.getString(R.string.spotify),
                                    thumbnailUrl = playlist.imageUrl,
                                    videoId = null,
                                    browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
                                )
                            }
                        } else {
                            emptyList()
                        }
                        val mergedItems = (
                            if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                                baseShelf.items + savedReplayItems + spotifyItems
                            } else {
                                savedReplayItems + baseShelf.items + spotifyItems
                            }
                            )
                            .distinctBy { it.browseId ?: it.title }
                            .let { items ->
                                if (appleMusicLibraryLayout || visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                                    items.filterNot { it.isAppleMusicExcludedPlaylistCard() }
                                } else {
                                    items
                                }
                            }
                        baseShelf.copy(items = mergedItems)
                    }
                    com.music.bitchord.ui.melodic.MELODIC_DOWNLOADS_SHELF -> {
                        val releaseItems = states.downloadedReleases.map { release ->
                            ShelfItem(
                                title = release.title,
                                subtitle = release.subtitle,
                                thumbnailUrl = release.thumbnailUrl,
                                videoId = null,
                                browseId = Downloads.pageIdFor(release.id),
                            )
                        }
                        HomeShelf(
                            title = com.music.bitchord.ui.melodic.MELODIC_DOWNLOADS_SHELF,
                            items = releaseItems.distinctBy { it.browseId ?: it.title },
                        )
                    }
                    com.music.bitchord.ui.melodic.MELODIC_LOCAL_FILES_SHELF,
                    com.music.bitchord.ui.melodic.MELODIC_SMB_SHELF,
                    com.music.bitchord.ui.melodic.MELODIC_WEBDAV_SHELF -> {
                        val folderSongs = if (isMelodicRemoteFilesShelf) melodicRemoteSongs else melodicLocalSongs
                        val songItems = folderSongs.map { song ->
                            ShelfItem(
                                title = song.title,
                                subtitle = song.artist,
                                thumbnailUrl = song.thumbnailUrl,
                                videoId = song.videoId,
                                browseId = null,
                            )
                        }
                        val albumItems = folderSongs
                            .mapNotNull { song ->
                                val albumName = song.albumName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                albumName to song
                            }
                            .distinctBy { (albumName, _) -> albumName.lowercase() }
                            .map { (albumName, song) ->
                                ShelfItem(
                                    title = albumName,
                                    subtitle = song.artist,
                                    thumbnailUrl = song.thumbnailUrl,
                                    videoId = null,
                                    browseId = com.music.bitchord.data.LocalGroups.albumPageId(remoteFolderId, albumName),
                                )
                            }
                        val artistItems = folderSongs
                            .filter { it.artist.isNotBlank() }
                            .distinctBy { it.artist.lowercase() }
                            .map { song ->
                                ShelfItem(
                                    title = song.artist,
                                    subtitle = "",
                                    thumbnailUrl = song.thumbnailUrl,
                                    videoId = null,
                                    browseId = com.music.bitchord.data.LocalGroups.artistPageId(remoteFolderId, song.artist),
                                )
                            }
                        HomeShelf(
                            title = pageRoute.shelf.title,
                            items = (songItems + albumItems + artistItems).distinctBy { it.browseId ?: it.videoId ?: it.title },
                        )
                    }
                    YtMusicRepository.ARTISTS_SHELF -> {
                        if (liveLibrary == null) {
                            pageRoute.shelf
                        } else {
                            val artists = liveLibrary.shelves
                                .firstOrNull { it.title == YtMusicRepository.ARTISTS_SHELF }
                                ?.items.orEmpty()
                            val subs = liveLibrary.shelves
                                .firstOrNull { it.title == YtMusicRepository.SUBSCRIPTIONS_SHELF }
                                ?.items.orEmpty()
                            HomeShelf(
                                title = YtMusicRepository.ARTISTS_SHELF,
                                items = (artists + subs).distinctBy { it.browseId ?: it.title.lowercase() },
                            )
                        }
                    }
                    YtMusicRepository.ALBUMS_SHELF -> {
                        if (liveLibrary == null) {
                            pageRoute.shelf
                        } else {
                            val albums = liveLibrary.shelves
                                .firstOrNull { it.title == YtMusicRepository.ALBUMS_SHELF }
                                ?.items.orEmpty()
                            val combined = if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                                albums
                            } else {
                                val downloadedAlbums = states.downloadedReleases
                                    .filter { !it.playlist }
                                    .map { release ->
                                        ShelfItem(
                                            title = release.title,
                                            subtitle = release.subtitle,
                                            thumbnailUrl = release.thumbnailUrl,
                                            videoId = null,
                                            browseId = Downloads.pageIdFor(release.id),
                                        )
                                    }
                                albums + downloadedAlbums
                            }
                            HomeShelf(
                                title = YtMusicRepository.ALBUMS_SHELF,
                                items = combined.distinctBy {
                                    it.browseId?.removePrefix("VL")?.lowercase()
                                        ?: "${it.title.trim().lowercase()}|${it.subtitle.trim().lowercase()}"
                                },
                            )
                        }
                    }
                    YtMusicRepository.PODCASTS_SHELF -> {
                        if (liveLibrary == null) {
                            pageRoute.shelf
                        } else {
                            liveLibrary.shelves.firstOrNull {
                                it.title == YtMusicRepository.PODCASTS_SHELF
                            } ?: HomeShelf(YtMusicRepository.PODCASTS_SHELF, emptyList())
                        }
                    }
                    else -> expandedShowAllShelf?.takeIf { it.title == pageRoute.shelf.title } ?: pageRoute.shelf
                }
                shelf.let {
                    if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK && isBuiltinLibraryShelf) {
                        val downloadedIds = remember(states.downloadedReleases) {
                            states.downloadedReleases.mapTo(hashSetOf()) { release -> Downloads.pageIdFor(release.id) }
                        }
                        val remoteArtworkSongs = remember(isMelodicRemoteFilesShelf, melodicRemoteSongs, remoteFolderId) {
                            if (!isMelodicRemoteFilesShelf) {
                                emptyMap()
                            } else {
                                buildMap {
                                    melodicRemoteSongs.forEach { song ->
                                        put(song.videoId, song)
                                        val albumName = song.albumName?.takeIf { it.isNotBlank() }
                                        if (albumName != null) {
                                            putIfAbsent(
                                                com.music.bitchord.data.LocalGroups.albumPageId(remoteFolderId, albumName),
                                                song,
                                            )
                                        }
                                        if (song.artist.isNotBlank()) {
                                            putIfAbsent(
                                                com.music.bitchord.data.LocalGroups.artistPageId(remoteFolderId, song.artist),
                                                song,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        com.music.bitchord.ui.melodic.MelodicLibraryGridPage(
                            shelf = it,
                            gridState = lists.libraryShowAllGridState,
                            downloadedReleaseIds = downloadedIds,
                            remoteArtworkSongs = remoteArtworkSongs,
                            isLoading = (states.signedIn && states.libraryState is UiState.Loading) || remoteFilesLoading,
                            onBack = { navigator.pop() },
                            onItemClick = { item ->
                                val vid = item.videoId
                                val browseId = item.browseId
                                if (it.title == YtMusicRepository.ARTISTS_SHELF ||
                                    ((isMelodicLocalFilesShelf || isMelodicRemoteFilesShelf) && browseId != null && com.music.bitchord.data.LocalGroups.isArtist(browseId))
                                ) {
                                    navigator.push(AppRoute.LibraryArtistAlbums(item))
                                } else if (browseId != null && browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
                                    viewModel.openDetail(
                                        browseId = browseId,
                                        title = item.title,
                                        subtitle = item.subtitle.ifBlank { context.getString(R.string.spotify) },
                                        thumbnailUrl = item.thumbnailUrl,
                                        type = BrowseType.PLAYLIST,
                                    )
                                } else if ((isMelodicDownloadsShelf || isMelodicLocalFilesShelf || isMelodicRemoteFilesShelf) && vid != null && browseId == null) {
                                    val sourceLabel = when {
                                        isMelodicSmbShelf -> context.getString(R.string.smb)
                                        isMelodicWebDavShelf -> context.getString(R.string.webdav)
                                        isMelodicLocalFilesShelf -> context.getString(R.string.local_music)
                                        else -> context.getString(R.string.downloads)
                                    }
                                    val sourceId = when {
                                        isMelodicSmbShelf -> com.music.bitchord.data.smb.SmbConfig.BROWSE_ID
                                        isMelodicWebDavShelf -> com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID
                                        isMelodicLocalFilesShelf -> "local:all"
                                        else -> "local:downloads"
                                    }
                                    val fullSong = if (isMelodicRemoteFilesShelf) {
                                        melodicRemoteSongs.firstOrNull { s -> s.videoId == vid }
                                    } else {
                                        null
                                    }
                                    actions.onPlayRadio(
                                        fullSong ?: Song(
                                            videoId = vid,
                                            title = item.title,
                                            artist = item.subtitle,
                                            thumbnailUrl = item.thumbnailUrl,
                                        ),
                                        QueueSource(sourceLabel, PlaybackSourceType.BROWSE, sourceId),
                                    )
                                } else {
                                    actions.onLibraryItemClick(item)
                                }
                            },
                            onItemLongPress = { item ->
                                val vid = item.videoId
                                if ((isMelodicDownloadsShelf || isMelodicLocalFilesShelf || isMelodicRemoteFilesShelf) && vid != null && item.browseId == null) {
                                    val fullSong = if (isMelodicRemoteFilesShelf) {
                                        melodicRemoteSongs.firstOrNull { s -> s.videoId == vid }
                                    } else {
                                        null
                                    }
                                    actions.onOpenSongMenu(
                                        fullSong ?: Song(
                                            videoId = vid,
                                            title = item.title,
                                            artist = item.subtitle,
                                            thumbnailUrl = item.thumbnailUrl,
                                        ),
                                    )
                                } else {
                                    actions.onBrowseLongPress(item)
                                }
                            },
                            onNewPlaylist = if (shelf.title == YtMusicRepository.PLAYLISTS_SHELF) {
                                { actions.onCreatingPlaylist() }
                            } else {
                                null
                            },
                            itemCategories = melodicItemCategories,
                            refreshing = MainViewModel.Feed.LIBRARY in states.refreshing,
                            onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                            pullState = lists.libraryPull,
                            contentPadding = states.listPadding,
                        )
                    } else {
                        LibraryGridPage(
                            shelf = it,
                            gridState = lists.libraryShowAllGridState,
                            onItemClick = { item ->
                                if (!isBuiltinLibraryShelf && item.videoId != null && item.browseId == null) {
                                    onHomeItemClick(item, it.title)
                                } else {
                                    actions.onLibraryItemClick(item)
                                }
                            },
                            onItemLongPress = { item ->
                                if (!isBuiltinLibraryShelf && item.videoId != null && item.browseId == null) {
                                    actions.onShelfLongPress(item)
                                } else {
                                    actions.onBrowseLongPress(item)
                                }
                            },
                            onNewPlaylist = if (shelf.title == YtMusicRepository.PLAYLISTS_SHELF && !appleMusicLibraryLayout) {
                                { actions.onCreatingPlaylist() }
                            } else {
                                null
                            },
                            refreshing = if (isBuiltinLibraryShelf) {
                                MainViewModel.Feed.LIBRARY in states.refreshing
                            } else {
                                expandedShowAllLoading
                            },
                            onRefresh = if (isBuiltinLibraryShelf) {
                                { viewModel.refresh(MainViewModel.Feed.LIBRARY) }
                            } else {
                                { viewModel.expandHomeShelfForShowAll(pageRoute.shelf) }
                            },
                            pullState = lists.libraryPull,
                            contentPadding = states.listPadding,
                            melodicMediaShelfLayout = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK,
                            onBack = { navigator.pop() },
                        )
                    }
                }
            } else if (pageRoute is AppRoute.LibraryArtistAlbums) {
                var groups by remember(pageRoute.artist.browseId) {
                    mutableStateOf<List<com.music.bitchord.ui.MainViewModel.LibraryArtistAlbumGroup>>(emptyList())
                }
                var isLoading by remember(pageRoute.artist.browseId) { mutableStateOf(true) }
                var refreshing by remember(pageRoute.artist.browseId) { mutableStateOf(false) }
                val refreshScope = rememberCoroutineScope()
                LaunchedEffect(pageRoute.artist.browseId) {
                    isLoading = true
                    groups = viewModel.loadLibraryArtistAlbumGroups(pageRoute.artist)
                    isLoading = false
                }
                val artistAlbumsShelf = remember(pageRoute.artist.title, groups) {
                    HomeShelf(
                        title = pageRoute.artist.title,
                        items = groups.map { group ->
                            ShelfItem(
                                title = group.title,
                                subtitle = group.subtitle,
                                thumbnailUrl = group.thumbnailUrl,
                                videoId = null,
                                browseId = group.id,
                            )
                        },
                    )
                }
                val downloadedIds = remember(states.downloadedReleases) {
                    states.downloadedReleases.mapTo(hashSetOf()) { release -> Downloads.pageIdFor(release.id) }
                }
                val artistArtworkSongs = remember(groups) {
                    buildMap {
                        groups.forEach { group ->
                            group.songs.firstOrNull()?.let { firstSong ->
                                put(group.id, firstSong)
                            }
                        }
                    }
                }
                com.music.bitchord.ui.melodic.MelodicLibraryGridPage(
                    shelf = artistAlbumsShelf,
                    gridState = lists.libraryShowAllGridState,
                    downloadedReleaseIds = downloadedIds,
                    remoteArtworkSongs = artistArtworkSongs,
                    isLoading = isLoading,
                    onBack = { navigator.pop() },
                    onItemClick = { item ->
                        val group = groups.firstOrNull { it.id == item.browseId }
                        if (group != null) {
                            viewModel.openLibraryAlbumSubset(group, pageRoute.artist.title)
                        } else {
                            actions.onLibraryItemClick(item)
                        }
                    },
                    onItemLongPress = { item ->
                        if (item.browseId?.startsWith("lib_") == false) {
                            actions.onBrowseLongPress(item)
                        }
                    },
                    refreshing = refreshing,
                    onRefresh = {
                        refreshScope.launch {
                            refreshing = true
                            groups = viewModel.loadLibraryArtistAlbumGroups(pageRoute.artist, forceRefresh = true)
                            refreshing = false
                        }
                    },
                    pullState = lists.libraryPull,
                    contentPadding = states.listPadding,
                    sortSectionKeyOverride = "sort_order_library_artist_albums",
                )
            } else if (pageRoute == AppRoute.Moods) {
                MoodGridPage(
                    gridState = lists.moodsGridState,
                    onClick = actions.onPlayMood,
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.ExploreMoodsGenres) {
                com.soundchord.features.explore.MoodGenresScreen(
                    moodState = states.exploreState,
                    onBack = { navigator.pop() },
                    onCategoryClick = { mood ->
                        if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                            navigator.push(AppRoute.MoodGenreDetail(mood))
                        } else {
                            navigator.pop()
                            viewModel.openMoodGenre(mood)
                        }
                    },
                    onRetry = viewModel::loadExplore,
                    onAccountClick = actions.onShowAccountSelector,
                    accountPhotoUrl = null,
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute is AppRoute.MoodGenreDetail) {
                val mood = pageRoute.mood
                LaunchedEffect(mood) { viewModel.openMoodGenre(mood) }
                MoodGenrePlaylistsScreen(
                    title = mood.title,
                    state = states.moodGenreShelves,
                    listState = lists.moodGenreListState,
                    stripeColor = mood.stripeColor,
                    onBack = { navigator.pop() },
                    onItemClick = { item ->
                        item.videoId?.let { videoId ->
                            actions.onPlayRadio(
                                Song(
                                    videoId = videoId,
                                    title = item.title,
                                    artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                                    thumbnailUrl = item.thumbnailUrl,
                                    isVideo = item.isVideo,
                                    isExplicit = item.isExplicit,
                                ),
                                QueueSource(mood.title, PlaybackSourceType.EXPLORE, mood.browseId),
                            )
                        } ?: item.browseId?.let { browseId ->
                            viewModel.openDetail(
                                browseId = browseId,
                                title = item.title,
                                subtitle = item.subtitle,
                                thumbnailUrl = item.thumbnailUrl,
                            )
                        }
                    },
                    onRetry = { viewModel.openMoodGenre(mood) },
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.ExploreCharts) {
                val editorialFeed by produceState<com.soundchord.features.editorial.data.AppleMusicEditorialFeed?>(initialValue = null) {
                    value = withContext(Dispatchers.IO) {
                        com.soundchord.features.editorial.data.AppleMusicEditorialRepository.getCachedFeedOrSeed()
                    }
                }
                val loadedFeed = editorialFeed
                if (loadedFeed != null) com.soundchord.features.explore.ExploreChartsScreen(
                    feed = loadedFeed,
                    onBack = { navigator.pop() },
                    onAccountClick = actions.onShowAccountSelector,
                    accountPhotoUrl = states.account?.thumbnailUrl,
                    onEditorialItemClick = { item ->
                        val storefront = item.storefront.ifBlank { "us" }
                        val browseId = if (item.id.startsWith("MPREb") || item.id.startsWith("VL") || item.id.startsWith("PL") || item.id.startsWith("UC") || item.id.startsWith("apple:")) {
                            item.id
                        } else {
                            when (item.kind) {
                                com.soundchord.features.editorial.data.EditorialItemKind.PLAYLIST -> "apple:playlist:$storefront:${item.id}"
                                com.soundchord.features.editorial.data.EditorialItemKind.ALBUM -> "apple:album:$storefront:${item.id}"
                            }
                        }
                        onExploreShelfItemClick(
                            HomeShelf(title = "Charts", items = emptyList()),
                            ShelfItem(
                                title = item.title,
                                subtitle = item.subtitle,
                                thumbnailUrl = item.thumbnailUrl ?: item.wideImageUrl,
                                videoId = if (item.badge?.contains("VÍDEO", ignoreCase = true) == true || item.badge?.contains("VIDEO", ignoreCase = true) == true) item.id else null,
                                browseId = browseId,
                                isVideo = item.badge?.contains("VÍDEO", ignoreCase = true) == true || item.badge?.contains("VIDEO", ignoreCase = true) == true,
                            ),
                        )
                    },
                    onPlaySong = { song ->
                        actions.onPlayRadio(
                            song,
                            QueueSource("Charts", PlaybackSourceType.EXPLORE),
                        )
                    },
                    onSongMenu = actions.onOpenSongMenu,
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.Replay) {
                if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                    com.music.bitchord.ui.melodic.MelodicReplayScreen(
                        state = states.replay,
                        holder = states.account?.name.orEmpty(),
                        currentSong = states.player.song,
                        isPlaying = states.player.isPlaying,
                        onBack = { navigator.pop() },
                        onPeriodChange = actions.onSetReplayPeriod,
                        onOpenStory = actions.onOpenReplayStory,
                        onPlaySongs = { songs, index, queueTitle ->
                            actions.onPlayFrom(
                                songs,
                                index,
                                QueueSource(queueTitle, PlaybackSourceType.REPLAY),
                                false,
                                null,
                            )
                        },
                        onSongMenu = actions.onOpenSongMenu,
                        onOpenArtist = { id, name ->
                            actions.onOpenByName(id, name, null, BrowseType.ARTIST, null)
                        },
                        onOpenAlbum = { id, title, artist, art ->
                            actions.onOpenByName(id, title, artist, BrowseType.ALBUM, art)
                        },
                        onShare = {
                            actions.onShareReplay()
                        },
                        contentPadding = states.listPadding,
                        listState = lists.replayListState,
                    )
                } else {
                    ReplayScreen(
                        state = states.replay,
                        holder = states.account?.name.orEmpty(),
                        onPeriodChange = actions.onSetReplayPeriod,
                        onOpenStory = actions.onOpenReplayStory,
                        onPlaySong = { song ->
                            actions.onPlayRadio(song, QueueSource(states.replayLabel, PlaybackSourceType.REPLAY))
                        },
                        onOpenArtist = { id, name ->
                            actions.onOpenByName(id, name, null, BrowseType.ARTIST, null)
                        },
                        onOpenAlbum = { id, title, artist, art ->
                            actions.onOpenByName(id, title, artist, BrowseType.ALBUM, art)
                        },
                        onShare = {
                            actions.onShareReplay()
                        },
                        contentPadding = states.listPadding,
                        listState = lists.replayListState,
                        landingPage = states.replayLandingPage,
                    )
                }
            } else if (pageRoute == AppRoute.ReplayYearDetail) {
                val replay26Config by com.music.bitchord.data.settings.RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
                ReplayYearDetailScreen(
                    replayYear = states.replayYear,
                    targetYear = states.replayYear?.year ?: replay26Config.year,
                    currentSong = states.player.song,
                    isPlaying = states.player.isPlaying,
                    artworkMotion = states.artworkMotion && !isNavTransitionRunning,
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                    onOpenStories = {
                        if (states.replayYear != null) {
                            actions.onOpenReplayYear()
                        } else {
                            navigator.push(AppRoute.Replay)
                        }
                    },
                    onPlaySongs = { songs, index, queueTitle ->
                        actions.onPlayFrom(
                            songs,
                            index,
                            QueueSource(queueTitle, PlaybackSourceType.REPLAY),
                            false,
                            null,
                        )
                    },
                    onSongMenu = actions.onOpenSongMenu,
                    onOpenArtist = { id, name ->
                        actions.onOpenByName(id, name, null, BrowseType.ARTIST, null)
                    },
                    onOpenAlbum = { id, title, artist, art ->
                        actions.onOpenByName(id, title, artist, BrowseType.ALBUM, art)
                    },
                    onOpenPlaylist = { browseId, title, subtitle, thumbnailUrl ->
                        viewModel.openDetail(
                            browseId = browseId,
                            title = title,
                            subtitle = subtitle,
                            thumbnailUrl = thumbnailUrl,
                            type = BrowseType.PLAYLIST,
                        )
                    },
                    onPlaylistLongPress = actions.onBrowseLongPress,
                    onDriveNoticeNeeded = viewModel::triggerAppleMusicDriveNotice,
                )
            } else if (pageRoute == AppRoute.Spotify) {
                SpotifyLibraryScreen(
                    onOpenPlaylist = { playlist ->
                        viewModel.openDetail(
                            browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
                            title = playlist.name,
                            subtitle = playlist.owner ?: context.getString(R.string.spotify),
                            thumbnailUrl = playlist.imageUrl,
                            type = BrowseType.PLAYLIST,
                        )
                    },
                    onOpenLogin = actions.onShowSpotifyLogin,
                    onOpenTokenSetup = actions.onShowSpotifyCanvasAuth,
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.Discord) {
                DiscordScreen(
                    song = states.player.song,
                    positionMs = states.player.position.positionMs,
                    durationMs = states.player.durationMs,
                    onOpenLogin = actions.onShowDiscordLogin,
                    onOpenDialog = actions.onDiscordDialog,
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.AccountScrobbling) {
                AccountAndScrobblingScreen(
                    signedIn = states.signedIn,
                    account = states.account,
                    channelName = states.selectedChannelName,
                    onSignIn = {
                        navigator.clear()
                        actions.onOpenWebSession(WebSessionMode.SIGN_IN)
                    },
                    onSwitchChannel = {
                        viewModel.loadChannels()
                        actions.onShowAccountSelector()
                    },
                    onSignOut = { viewModel.signOut() },
                    onOpenListenBrainzLogin = actions.onShowListenBrainzLogin,
                    onOpenLastfmLogin = actions.onShowLastfmLogin,
                    onOpenDiscord = { navigator.push(AppRoute.Discord) },
                    onOpenSpotify = { navigator.push(AppRoute.Spotify) },
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.Sources) {
                SourcesScreen(
                    contentPadding = states.listPadding,
                    onEditSource = actions.onEditSource,
                    onChooseSourceQuality = actions.onChooseSourceQuality,
                    onExplainOutdatedAddon = actions.onExplainOutdatedAddon,
                    onEditWebDav = actions.onShowWebDavEditor,
                    onEditSmb = actions.onShowSmbEditor,
                    onConfirmJioSaavn = actions.onConfirmJioSaavn,
                )
            } else if (pageRoute == AppRoute.Downloads) {
                DownloadManagerPage(
                    onCleared = { navigator.pop() },
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.WearOs) {
                WearOsScreen(contentPadding = states.listPadding)
            } else if (pageRoute == AppRoute.DriveBackup) {
                DriveBackupScreen(
                    contentPadding = states.listPadding,
                    onOpenDevices = { navigator.push(AppRoute.DriveDevices) },
                    onConfirmDisconnect = actions.onConfirmDriveDisconnect,
                    onConfirmRemove = actions.onConfirmDriveRemove,
                    onRename = actions.onConfirmDriveRename,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.DriveDevices) {
                DriveDevicesScreen(
                    contentPadding = states.listPadding,
                    onConfirmRestore = actions.onConfirmDriveRestore,
                    onDone = { navigator.pop() },
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.ListenTogether) {
                ListenTogetherScreen(
                    signedIn = states.signedIn,
                    inviteCode = states.activeJamInviteCode,
                    inviteServer = states.activeJamInviteServer,
                    onInviteHandled = {
                        // Managed by host
                    },
                    onSignIn = {
                        navigator.clear()
                        actions.onOpenWebSession(WebSessionMode.SIGN_IN)
                    },
                    contentPadding = states.listPadding,
                    onEditServer = actions.onEditingPartyServer,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.Equalizer) {
                com.music.bitchord.ui.melodic.MelodicEqualizerScreen(
                    onBack = { navigator.pop() },
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.EqualizerPresets) {
                EqualizerPresetPage(
                    onChosen = { navigator.pop() },
                    contentPadding = states.listPadding,
                )
            } else if (pageRoute == AppRoute.About) {
                AboutScreen(
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                    onShowWhatsNew = actions.onShowAboutWhatsNew,
                    onShowUpdateDialog = actions.onShowUpdateDialog,
                    onOpenDevSpace = { navigator.push(AppRoute.DevSpace) },
                    onOpenLicenses = { navigator.push(AppRoute.Licenses) },
                )
            } else if (pageRoute == AppRoute.DevSpace) {
                DevSpaceScreen(
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.Licenses) {
                LicensesScreen(
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.HomeContentSettings) {
                HomeContentSettingsScreen(
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                )
            } else if (pageRoute == AppRoute.MelodicProfile) {
                val libraryPage = (states.libraryState as? UiState.Success)?.data
                val shelves = libraryPage?.shelves.orEmpty()
                val rawPlaylistsShelf = shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
                    ?: HomeShelf(
                        title = YtMusicRepository.PLAYLISTS_SHELF,
                        items = emptyList(),
                        layout = ShelfLayout.CARDS,
                    )
                val filteredPlaylists = rawPlaylistsShelf.items.filterNot { item ->
                    val id = item.browseId?.trim()?.removePrefix("VL").orEmpty()
                    val titleLower = item.title.trim().lowercase()
                    id.equals(YtMusicRepository.LIKED_MUSIC.removePrefix("VL"), ignoreCase = true) ||
                        id.equals("SE", ignoreCase = true) ||
                        titleLower == "nuevos episodios" ||
                        titleLower == "new episodes" ||
                        titleLower == "música que me gusta" ||
                        titleLower == "liked music"
                }
                val playlistsShelf = rawPlaylistsShelf.copy(items = filteredPlaylists)
                val albumsShelf = shelves.firstOrNull { it.title == YtMusicRepository.ALBUMS_SHELF }
                    ?: HomeShelf(
                        title = YtMusicRepository.ALBUMS_SHELF,
                        items = emptyList(),
                        layout = ShelfLayout.CARDS,
                    )
                val artistsShelf = shelves.firstOrNull { it.title == YtMusicRepository.ARTISTS_SHELF }
                    ?: HomeShelf(
                        title = YtMusicRepository.ARTISTS_SHELF,
                        items = emptyList(),
                        layout = ShelfLayout.CARDS,
                    )
                val likedCount = libraryPage?.likedSongs?.size ?: 0
                val likedTitle = stringResource(R.string.auto_liked)
                MelodicProfileScreen(
                    account = states.account,
                    playlists = filteredPlaylists,
                    likedSongsCount = likedCount,
                    albumsCount = albumsShelf.items.size,
                    artistsCount = artistsShelf.items.size,
                    contentPadding = states.listPadding,
                    onBack = { navigator.pop() },
                    onOpenPlaylists = { navigator.push(AppRoute.LibraryShowAll(playlistsShelf)) },
                    onOpenPlaylistDetail = { item ->
                        viewModel.openDetail(
                            browseId = item.browseId.orEmpty(),
                            title = item.title,
                            subtitle = item.subtitle,
                            thumbnailUrl = item.thumbnailUrl,
                            type = BrowseType.PLAYLIST,
                        )
                    },
                    onOpenLikedSongs = {
                        viewModel.openDetail(
                            browseId = YtMusicRepository.LIKED_MUSIC,
                            title = likedTitle,
                            subtitle = "",
                            thumbnailUrl = null,
                            type = BrowseType.PLAYLIST,
                        )
                    },
                    onOpenAlbums = { navigator.push(AppRoute.LibraryShowAll(albumsShelf)) },
                    onOpenArtists = { navigator.push(AppRoute.LibraryShowAll(artistsShelf)) },
                )
            } else if (pageRoute is AppRoute.SettingsChoice) {
                SettingsChoicePage(
                    choice = pageRoute.choice,
                    onChosen = { navigator.pop() },
                    onConfirmBitPerfect = actions.onConfirmBitPerfect,
                    contentPadding = states.listPadding,
                    onSpotifyCanvasAuth = actions.onShowSpotifyCanvasAuth,
                )
            } else if (pageRoute == AppRoute.Settings || pageRoute is AppRoute.SettingsSection) {
                val googleAccounts by viewModel.googleAccounts.collectAsStateWithLifecycle()
                val activeAccountId by viewModel.activeAccountId.collectAsStateWithLifecycle()
                val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
                SettingsScreen(
                    section = (pageRoute as? AppRoute.SettingsSection)?.category,
                    onOpenSection = { navigator.push(AppRoute.SettingsSection(it)) },
                    onOpenAbout = { navigator.push(AppRoute.About) },
                    onOpenHomeContent = { navigator.push(AppRoute.HomeContentSettings) },
                    onOpenDeviceConnection = { navigator.push(AppRoute.ListenTogether) },
                    onOpenMelodicProfile = { navigator.push(AppRoute.MelodicProfile) },
                    onOpenChoice = { navigator.push(AppRoute.SettingsChoice(it)) },
                    onBack = { navigator.pop() },
                    windowWidth = states.windowWidth,
                    signedIn = states.signedIn,
                    account = states.account,
                    onSignIn = {
                        navigator.clear()
                        actions.onOpenWebSession(WebSessionMode.SIGN_IN)
                    },
                    onSignOut = { viewModel.signOut() },
                    onAccountScrobbling = { navigator.push(AppRoute.AccountScrobbling) },
                    onEqualizer = { navigator.push(AppRoute.Equalizer) },
                    onOpenReplay = {
                        actions.onOpenReplayLandingPage(ReplayStoryPage.INTRO)
                        navigator.push(AppRoute.Replay)
                    },
                    onDriveBackup = { navigator.push(AppRoute.DriveBackup) },
                    onLyricsSources = actions.onShowLyricsSources,
                    onTranslationLanguage = actions.onShowTranslationLanguage,
                    onSources = { navigator.push(AppRoute.Sources) },
                    onListenTogether = { navigator.push(AppRoute.ListenTogether) },
                    onAppLanguage = actions.onShowAppLanguage,
                    onEditSignatureApi = actions.onEditingSignatureApi,
                    onSpotifyCanvasAuth = actions.onShowSpotifyCanvasAuth,
                    onConfirmBitPerfect = actions.onConfirmBitPerfect,
                    onConfirmFixedVolume = actions.onConfirmFixedVolume,
                    onEditSource = actions.onEditSource,
                    onChooseSourceQuality = actions.onChooseSourceQuality,
                    onExplainOutdatedAddon = actions.onExplainOutdatedAddon,
                    onEditWebDav = actions.onShowWebDavEditor,
                    onEditSmb = actions.onShowSmbEditor,
                    onConfirmJioSaavn = actions.onConfirmJioSaavn,
                    contentPadding = states.listPadding,
                    channelName = states.selectedChannelName,
                    onSwitchChannel = {
                        viewModel.loadChannels()
                        actions.onShowAccountSelector()
                    },
                    onOpenSpotify = { navigator.push(AppRoute.Spotify) },
                    onOpenDiscord = { navigator.push(AppRoute.Discord) },
                    onOpenListenBrainzLogin = actions.onShowListenBrainzLogin,
                    onOpenLastfmLogin = actions.onShowLastfmLogin,
                    googleAccounts = googleAccounts,
                    activeAccountId = activeAccountId,
                    activeProfileId = activeProfileId,
                    isLibrarySyncing = MainViewModel.Feed.LIBRARY in states.refreshing,
                    onSyncLibrary = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                    onLoadChannels = { viewModel.loadChannels() },
                    onSelectProfile = { accId, profId -> viewModel.selectProfile(accId, profId) },
                    onRemoveAccount = { accId -> viewModel.removeAccount(accId) },
                    onSignInWithSpotify = actions.onShowSpotifyLogin,
                    onPlayServerSongs = { songs, index, queueTitle ->
                        actions.onPlayFrom(
                            songs,
                            index,
                            QueueSource(queueTitle, PlaybackSourceType.BROWSE),
                            false,
                            null,
                        )
                    },
                    onOpenServerAlbum = { album ->
                        viewModel.openDetail(
                            browseId = com.music.bitchord.data.subsonic.Subsonic.ALBUM_PAGE_PREFIX + album.id,
                            title = album.name,
                            subtitle = album.artist,
                            thumbnailUrl = album.cover,
                            type = BrowseType.ALBUM,
                        )
                    },
                    onOpenServerPlaylist = { playlist ->
                        viewModel.openDetail(
                            browseId = com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX + playlist.id,
                            title = playlist.name,
                            subtitle = "",
                            thumbnailUrl = playlist.cover,
                            type = BrowseType.PLAYLIST,
                        )
                    },
                    onOpenServerArtist = if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
                        { artist ->
                            viewModel.openDetail(
                                browseId = com.music.bitchord.data.subsonic.Subsonic.ARTIST_PAGE_PREFIX + artist.id,
                                title = artist.name,
                                subtitle = "",
                                thumbnailUrl = artist.cover,
                                type = BrowseType.ARTIST,
                            )
                        }
                    } else null,
                )
            } else if (page != null) {
                val folder = if (page.browseId.isDeviceFolder()) {
                    val isDownloads = page.browseId == "local:downloads"
                    val isCache = page.browseId == CACHE_FOLDER_BROWSE_ID
                    val isDevice = page.browseId == "local:all"
                    val folderSongs = (page.songs as? UiState.Success)?.data.orEmpty()
                    val downloadCollections = remember(folderSongs, states.savedCollections, isDownloads) {
                        if (isDownloads) Downloads.collectionsAmong(folderSongs) else emptyList()
                    }
                    val downloadedPlaylists = downloadCollections.filter { it.playlist }
                    val downloadedAlbums = downloadCollections.filterNot { it.playlist }
                    val visibleDownloadTabs = if (isDownloads) buildList {
                        if (downloadedPlaylists.isNotEmpty()) add(LocalFolderTab.PLAYLISTS)
                        if (downloadedAlbums.isNotEmpty()) add(LocalFolderTab.ALBUMS)
                        if (folderSongs.isNotEmpty()) {
                            add(LocalFolderTab.SONGS)
                            add(LocalFolderTab.ARTISTS)
                        }
                    } else {
                        emptyList()
                    }
                    val folderState = localFolderStates.getOrPut(page.browseId) { LocalFolderState() }
                    LaunchedEffect(page.browseId, visibleDownloadTabs) {
                        if (isDownloads) {
                            folderState.tab = visibleDownloadTabs.firstOrNull() ?: LocalFolderTab.SONGS
                        }
                    }
                    LocalFolder(
                        state = folderState,
                        sort = actions.onFolderSortOf(page.browseId),
                        viewType = actions.onFolderViewTypeOf(page.browseId),
                        collections = downloadCollections,
                        selectable = isDownloads || isCache,
                        onOpenGroup = viewModel::openLocalGroup,
                        onGroupLongPress = { group ->
                            actions.onOpenBrowseMenu(
                                BrowseTarget(
                                    browseId = group.browseId,
                                    title = group.title,
                                    subtitle = group.subtitle,
                                    thumbnailUrl = group.thumbnailUrl,
                                    type = group.type,
                                    songs = group.songs,
                                    downloadId = group.downloadId,
                                ),
                            )
                        },
                        onDelete = if (isDownloads) {
                            { selected: List<Song> ->
                                scope.launch {
                                    selected.forEach { song -> Downloads.delete(context, song.videoId) }
                                }
                            }
                        } else {
                            null
                        },
                        onUpload = if (isDownloads &&
                            com.music.bitchord.data.webdav.WebDavConfig.isConfigured(states.webdavUrl)
                        ) {
                            { selected: List<Song> -> actions.onUploadToWebDav(selected) }
                        } else {
                            null
                        },
                        onDownload = if (isCache) actions.onDownloadFromCache else null,
                        onRemoveFromCache = if (isCache) actions.onRemoveFromCache else null,
                        tabs = when {
                            isDownloads -> visibleDownloadTabs
                            isDevice -> LocalFolderTab.DEVICE
                            else -> LocalFolderTab.BASIC
                        },
                        playlists = when {
                            isDevice -> states.offlinePlaylistGroups
                            isDownloads -> LocalGroups.downloadedPlaylistsOf(downloadCollections)
                            else -> emptyList()
                        },
                        onCreatePlaylist = if (isDevice) ({ actions.onCreatingOfflinePlaylist() }) else null,
                    )
                } else {
                    null
                }

                val withAlbum: (Song) -> Song = { song ->
                    if (page.type == BrowseType.ALBUM) {
                        song.copy(
                            albumName = song.albumName ?: page.title,
                            albumId = song.albumId ?: page.browseId,
                        )
                    } else {
                        song
                    }
                }

                fun playDetailSongs(songs: List<Song>, index: Int) {
                    if (ListenTogether.state.value.controlsLocked) {
                        actions.onRefusedByHost()
                        return
                    }
                    val source = QueueSource(
                        page.title,
                        PlaybackSourceType.BROWSE,
                        page.browseId,
                        page.type,
                    )
                    val selected = songs.getOrNull(index)
                    val pageKeys =
                        (page.songs as? UiState.Success)?.data.orEmpty().map { it.contextEntryKey() }
                    val pageSongKeys = pageKeys.toHashSet()
                    val useBounded =
                        (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST) &&
                            selected?.contextEntryKey()?.let(pageSongKeys::contains) == true &&
                            inPageOrder(songs.map { it.contextEntryKey() }, pageKeys) &&
                            !CastController.state.value.casting
                    val latestPage = if (useBounded) {
                        viewModel.takePlaybackContext(page.browseId)
                    } else {
                        null
                    }
                    val latestSongs = latestPage
                        ?.let { (it.songs as? UiState.Success)?.data.orEmpty() }
                        ?.map(withAlbum)
                        ?.takeIf { it.isNotEmpty() }
                    val queue = latestSongs ?: songs.map(withAlbum)
                    if (queue.isEmpty()) return
                    val queueIndex = selected?.let { tapped ->
                        queue.indexOfFirst { it.contextEntryKey() == tapped.contextEntryKey() }
                    }?.takeIf { it >= 0 } ?: index
                    if (page.type == BrowseType.PLAYLIST) {
                        AppSettings.recordPlaylistPlayed(page.browseId)
                    }
                    actions.onPlayFrom(
                        queue,
                        queueIndex.coerceIn(queue.indices),
                        source,
                        useBounded,
                        latestPage?.continuation ?: page.continuation,
                    )
                }

                val isExternal = viewModel.isExternalPlaylist(page.browseId, page.title, page.subtitle)
                val isCurated = com.music.bitchord.data.CuratedPlaylistClassifier.isCuratedNonEditable(
                    browseId = page.browseId,
                    title = page.title,
                    subtitle = page.subtitle,
                )
                val reordering = states.reorderTarget?.takeIf { !isCurated && it.browseId == page.browseId }
                val editablePlaylist = if (states.signedIn && page.type == BrowseType.PLAYLIST && !isExternal) {
                    viewModel.editablePlaylist(page.browseId)
                } else {
                    null
                }
                val isEditableUserPlaylist = editablePlaylist != null || (page.browseId == "VLLM" && states.signedIn)
                val artistApplePlaylists by viewModel.artistAppleMusicPlaylists.collectAsStateWithLifecycle()
                if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK && page.type == BrowseType.ARTIST) {
                    val artistAboutPhotos by viewModel.artistAboutPhotos.collectAsStateWithLifecycle()
                    MelodicArtistScreen(
                        page = page,
                        downloadStatuses = melodicDownloadStatuses,
                        shuffleEnabled = shuffleEnabled,
                        contentPadding = states.listPadding,
                        onBack = { viewModel.closeDetail() },
                        onToggleSubscription = if (states.signedIn) ({ viewModel.toggleSubscription(page.browseId) }) else null,
                        onPlay = { songs -> if (songs.isNotEmpty()) { QueueShuffle.disableForNextQueue(); playDetailSongs(songs, 0) } },
                        onShuffle = { songs ->
                            if (songs.isNotEmpty()) {
                                if (QueueShuffle.enabled.value) actions.onToggleShuffle()
                                else {
                                    QueueShuffle.enableForNextQueue()
                                    playDetailSongs(songs, songs.indices.random())
                                }
                            }
                        },
                        onSongClick = { s, i ->
                            QueueShuffle.disableForNextQueue()
                            playDetailSongs(s, i)
                        },
                        onSongLongPress = { actions.onOpenSongMenu(withAlbum(it)) },
                        libraryItems = remember(states.libraryState, states.downloadedReleases) {
                            val library = (states.libraryState as? UiState.Success)?.data
                            val savedItems = library?.shelves.orEmpty().flatMap { it.items } +
                                (library?.likedSongs.orEmpty() + library?.librarySongs.orEmpty()).distinctBy { it.videoId }.map { song ->
                                    ShelfItem(song.title, song.artist, song.thumbnailUrl, song.videoId, null)
                                }
                            val downloaded = states.downloadedReleases.map { release ->
                                ShelfItem(release.title, release.subtitle, release.thumbnailUrl, null, Downloads.pageIdFor(release.id))
                            }
                            savedItems + downloaded
                        },
                        onSectionItemClick = { item ->
                            item.browseId?.let { id ->
                                val targetType = if (id.startsWith("apple:playlist:") || id.startsWith("VL") || id.startsWith("PL") || id.startsWith("RD")) BrowseType.PLAYLIST else BrowseType.ALBUM
                                viewModel.openDetail(id, item.title, item.subtitle, item.thumbnailUrl, targetType)
                            } ?: shelfSong(item)?.let { song -> actions.onPlayRadio(song, QueueSource(page.title, PlaybackSourceType.BROWSE, page.browseId)) }
                        },
                        appleMusicPlaylists = artistApplePlaylists[page.browseId].orEmpty(),
                        onLoadAppleMusicPlaylists = { viewModel.loadArtistAppleMusicPlaylists(page.browseId, page.title) },
                        aboutPhotoUrl = artistAboutPhotos[page.browseId] ?: page.thumbnailUrl,
                        onLoadAboutPhoto = { titles ->
                            viewModel.loadArtistAboutPhoto(page.browseId, page.title, titles, page.thumbnailUrl)
                        },
                        onSectionMore = { shelf ->
                            if (shelf.subtitle != "apple_music_artist_playlists") {
                                viewModel.expandArtistShelfForMore(shelf, page.title)
                            }
                            navigator.push(AppRoute.ArtistShelf(page.browseId, shelf))
                        },
                    )
                } else if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK && page.type == BrowseType.ALBUM && !states.isLocalDetail) {
                    MelodicAlbumScreen(
                        page = page,
                        currentSong = states.player.song,
                        isPlaying = states.player.isPlaying,
                        listState = pageDetailListState,
                        contentPadding = states.listPadding,
                        releaseLibrary = states.releaseLibrary,
                        onBack = { viewModel.closeDetail() },
                        onPlay = { songs ->
                            if (songs.isNotEmpty()) {
                                QueueShuffle.disableForNextQueue()
                                playDetailSongs(songs, 0)
                            }
                        },
                        onPlayPause = actions.onTogglePlayPause,
                        onShuffle = { songs ->
                            if (songs.isNotEmpty()) {
                                if (QueueShuffle.enabled.value) actions.onToggleShuffle()
                                else {
                                    QueueShuffle.enableForNextQueue()
                                    playDetailSongs(songs, songs.indices.random())
                                }
                            }
                        },
                        onSongClick = { s, i ->
                            QueueShuffle.disableForNextQueue()
                            playDetailSongs(s, i)
                        },
                        onSongLongPress = { actions.onOpenSongMenu(withAlbum(it)) },
                        onArtistClick = { id, name ->
                            viewModel.openDetail(id, name, "Artist", null, BrowseType.ARTIST)
                        },
                        onLoadReleaseLibrary = viewModel::loadReleaseLibrary,
                        onToggleReleaseLibrary = if (states.signedIn) {
                            viewModel::toggleReleaseLibrary
                        } else {
                            null
                        },
                        onDownloadRelease = { songs ->
                            val target = DownloadTarget(
                                id = page.browseId,
                                title = page.title,
                                subtitle = page.subtitle,
                                thumbnailUrl = page.thumbnailUrl,
                                playlist = page.type == BrowseType.PLAYLIST,
                                hasMore = page.continuation != null,
                            )
                            actions.onStartDownload(songs, target)
                        },
                        onDownloadDeleted = { viewModel.refreshLocalFolders() },
                        onLoadAlbumRelated = { p ->
                            val songs = (p.songs as? UiState.Success)?.data.orEmpty()
                            val rawArtist = songs.firstOrNull { it.artist.isNotBlank() }?.artist ?: p.subtitle
                            val primaryArtist = AlbumRelatedRepository.extractPrimaryArtist(rawArtist)
                            val artistId = songs.firstOrNull { !it.artistId.isNullOrBlank() }?.artistId
                            viewModel.loadAlbumRelatedSections(
                                browseId = p.browseId,
                                title = p.title,
                                artistName = primaryArtist,
                                songs = songs,
                                artistBrowseId = artistId,
                            )
                        },
                        onSectionItemClick = { item ->
                            val video = shelfSong(item)?.takeIf { item.browseId == null }
                            if (video != null) {
                                actions.onPlayRadio(video, QueueSource(page.title, PlaybackSourceType.BROWSE, page.browseId))
                            } else {
                                item.browseId?.let { id ->
                                    val targetType = when {
                                        id.startsWith("UC", ignoreCase = true) -> BrowseType.ARTIST
                                        id.startsWith(APPLE_MUSIC_PAGE_PREFIX) ||
                                            id.startsWith("VL") || id.startsWith("PL") || id.startsWith("RD") -> BrowseType.PLAYLIST
                                        else -> BrowseType.ALBUM
                                    }
                                    viewModel.openDetail(
                                        browseId = id,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        thumbnailUrl = item.thumbnailUrl,
                                        type = targetType,
                                    )
                                }
                            }
                        },
                        onMoreByArtistSeeAll = { artistId, shelf ->
                            viewModel.expandArtistShelfForMore(shelf, page.title)
                            navigator.push(AppRoute.ArtistShelf(artistId, shelf))
                        },
                        onMoreOptions = { songs ->
                            actions.onOpenBrowseMenu(
                                BrowseTarget(
                                    browseId = page.browseId,
                                    title = page.title,
                                    subtitle = page.subtitle,
                                    thumbnailUrl = page.thumbnailUrl,
                                    type = page.type,
                                    songs = songs.map { withAlbum(it) },
                                    fromCard = false,
                                    downloadId = Downloads.recordIdOf(page.browseId) ?: page.browseId,
                                ),
                            )
                        },
                        onRetry = { viewModel.reloadDetail(page.browseId) },
                    )
                } else DetailScreen(
                    page = page,
                    currentSong = states.player.song,
                    isPlaying = states.player.isPlaying,
                    listState = pageDetailListState,
                    activeShelf = states.detailActiveShelf,
                    onActiveShelfChange = { shelf ->
                        if (shelf != null) navigator.push(AppRoute.ArtistShelf(page.browseId, shelf))
                        else navigator.pop()
                    },
                    onSongClick = { s, i ->
                        if (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST) {
                            QueueShuffle.disableForNextQueue()
                        }
                        playDetailSongs(s, i)
                    },
                    onPlay = { songs ->
                        if (songs.isNotEmpty()) {
                            QueueShuffle.disableForNextQueue()
                            playDetailSongs(songs, 0)
                        }
                    },
                    onSongLongPress = { actions.onOpenSongMenu(withAlbum(it)) },
                    onSongSwipe = { actions.onSongSwipe(withAlbum(it)) },
                    onShuffle = { songs ->
                        if (songs.isNotEmpty()) {
                            if (QueueShuffle.enabled.value) actions.onToggleShuffle()
                            else {
                                QueueShuffle.enableForNextQueue()
                                playDetailSongs(songs, songs.indices.random())
                            }
                        }
                    },
                    onSectionItemClick = { item ->
                        val video = shelfSong(item)?.takeIf { item.browseId == null }
                        if (video != null) {
                            actions.onPlayRadio(video, QueueSource(page.title, PlaybackSourceType.BROWSE, page.browseId))
                        } else {
                            item.browseId?.let { id ->
                                val targetType = if (id.startsWith(APPLE_MUSIC_PAGE_PREFIX) ||
                                    id.startsWith("VL") || id.startsWith("PL") || id.startsWith("RD")
                                ) {
                                    BrowseType.PLAYLIST
                                } else {
                                    BrowseType.ALBUM
                                }
                                viewModel.openDetail(
                                    browseId = id,
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    thumbnailUrl = item.thumbnailUrl,
                                    type = targetType,
                                )
                            }
                        }
                    },
                    onSectionItemLongPress = actions.onShelfLongPress,
                    searching = states.detailSearching && page.browseId == states.detail?.browseId,
                    onSearchingChange = actions.onDetailSearchingChange,
                    onArtistClick = { id, name ->
                        viewModel.openDetail(id, name, "Artist", null, BrowseType.ARTIST)
                    },
                    onAddSuggested = { song -> viewModel.addSuggestedSong(page.browseId, song) },
                    onAddSongs = when {
                        page.browseId == "VLLM" && states.signedIn -> ({ AddSongsRequest.showForLikedMusic() })
                        editablePlaylist != null -> ({ AddSongsRequest.showForPlaylist(editablePlaylist) })
                        else -> null
                    },
                    editablePlaylist = editablePlaylist,
                    onEditPlaylist = actions.onEditPlaylistTargetChange,
                    onReorderPlaylist = actions.onStartReorderPlaylist,
                    isEditableUserPlaylist = isEditableUserPlaylist,
                    onToggleLibrary = { viewModel.toggleLibrary(page.browseId) },
                    onToggleSubscription = if (states.signedIn) {
                        { viewModel.toggleSubscription(page.browseId) }
                    } else {
                        null
                    },
                    releaseLibrary = states.releaseLibrary,
                    onLoadReleaseLibrary = viewModel::loadReleaseLibrary,
                    onToggleReleaseLibrary = if (states.signedIn) {
                        viewModel::toggleReleaseLibrary
                    } else {
                        null
                    },
                    onDownloadRelease = { songs, target -> actions.onStartDownload(songs, target) },
                    onBack = { viewModel.closeDetail() },
                    onDownloadDeleted = { viewModel.refreshLocalFolders() },
                    isNavigationTransitioning = isNavTransitionRunning,
                    songSort = states.songSort,
                    folder = folder,
                    contentPadding = states.listPadding,
                    reorder = if (reordering != null) {
                        { palette ->
                            val latestReorderTarget by rememberUpdatedState(states.reorderTarget)
                            if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                                com.music.bitchord.ui.melodic.MelodicReorderPlaylistPage(
                                    playlist = reordering,
                                    entries = states.reorderEntries,
                                    saving = states.reorderSaving,
                                    contentPadding = PaddingValues(
                                        bottom = states.listPadding.calculateBottomPadding(),
                                    ),
                                    onClose = { actions.onReorderTargetChange(null) },
                                    onSave = { reordered, removed ->
                                        val original = (states.reorderEntries as? UiState.Success)?.data.orEmpty()
                                        val remainingOriginal = original.filter { orig ->
                                            removed.none { rem ->
                                                (rem.setVideoId != null && rem.setVideoId == orig.setVideoId) ||
                                                    rem.videoId == orig.videoId
                                            }
                                        }
                                        removed.forEach { song ->
                                            viewModel.removeFromPlaylist(reordering.browseId, song)
                                        }
                                        val orderChanged = remainingOriginal.map { it.setVideoId ?: it.videoId } !=
                                            reordered.map { it.setVideoId ?: it.videoId }
                                        if (orderChanged) {
                                            actions.onReorderSavingChange(true)
                                            viewModel.reorderPlaylist(reordering, remainingOriginal, reordered) { saved ->
                                                actions.onReorderSavingChange(false)
                                                actions.onShowQueueNotice(
                                                    context.getString(
                                                        if (saved) R.string.playlist_reordered else R.string.reorder_failed,
                                                    ),
                                                )
                                                if (saved && latestReorderTarget == reordering) actions.onReorderTargetChange(null)
                                            }
                                        } else {
                                            actions.onShowQueueNotice(context.getString(R.string.playlist_reordered))
                                            if (latestReorderTarget == reordering) actions.onReorderTargetChange(null)
                                        }
                                    },
                                )
                            } else {
                                ReorderPlaylistPage(
                                    playlist = reordering,
                                    entries = states.reorderEntries,
                                    saving = states.reorderSaving,
                                    palette = palette,
                                    contentPadding = PaddingValues(
                                        bottom = states.listPadding.calculateBottomPadding(),
                                    ),
                                    onClose = { actions.onReorderTargetChange(null) },
                                    onSave = { reordered ->
                                        val original = (states.reorderEntries as? UiState.Success)?.data.orEmpty()
                                        actions.onReorderSavingChange(true)
                                        viewModel.reorderPlaylist(reordering, original, reordered) { saved ->
                                            actions.onReorderSavingChange(false)
                                            actions.onShowQueueNotice(
                                                context.getString(
                                                    if (saved) R.string.playlist_reordered else R.string.reorder_failed,
                                                ),
                                            )
                                            if (saved && latestReorderTarget == reordering) actions.onReorderTargetChange(null)
                                        }
                                    },
                                )
                            }
                        }
                    } else {
                        null
                    },
                    onRetry = { viewModel.reloadDetail(page.browseId) },
                    onLoadRelatedPlaylists = { p ->
                        viewModel.loadPlaylistRecommendations(
                            browseId = p.browseId,
                            title = p.title,
                            songs = (p.songs as? UiState.Success)?.data.orEmpty(),
                            curatorName = p.subtitle,
                        )
                    },
                    onLoadAlbumRelated = { p ->
                        val songs = (p.songs as? UiState.Success)?.data.orEmpty()
                        val rawArtist = songs.firstOrNull { it.artist.isNotBlank() }?.artist ?: p.subtitle
                        val primaryArtist = AlbumRelatedRepository.extractPrimaryArtist(rawArtist)
                        val artistId = songs.firstOrNull { !it.artistId.isNullOrBlank() }?.artistId
                        viewModel.loadAlbumRelatedSections(
                            browseId = p.browseId,
                            title = p.title,
                            artistName = primaryArtist,
                            songs = songs,
                            artistBrowseId = artistId,
                        )
                    },
                    artistAppleMusicPlaylists = artistApplePlaylists[page.browseId].orEmpty(),
                    playlistOwnerName = states.account?.name,
                    playlistOwnerAvatarUrl = states.account?.thumbnailUrl,
                    onLoadArtistAppleMusicPlaylists = {
                        viewModel.loadArtistAppleMusicPlaylists(page.browseId, page.title)
                    },
                )
            } else if (states.recognitionOpen) {
                RecognitionScreen(
                    onPlayResult = actions.onPlayRecognizedSong,
                )
            } else when (
                states.selectedTab.let { tab ->
                    if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
                        (tab == TAB_EXPLORE || tab == TAB_RADIO)
                    ) TAB_HOME else tab
                }
            ) {
                TAB_HOME -> {
                    val isReplay26Active by com.music.bitchord.data.settings.RemoteFeatureFlags.isReplay26Active.collectAsStateWithLifecycle()
                    val replay26Config by com.music.bitchord.data.settings.RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
                    val replayYearNumber = states.replayYear?.year ?: replay26Config.year
                    val replayYearDescription = if (isReplay26Active) {
                        stringResource(R.string.replay_year_open, replayYearNumber.toString())
                    } else {
                        null
                    }
                    val replayYearBadge = remember(
                        isReplay26Active,
                        states.replayYear,
                        replayYearNumber,
                        replayYearDescription,
                    ) {
                        if (!isReplay26Active) {
                            null
                        } else {
                            ReplayYearBadge(
                                year = replayYearNumber,
                                artworkUrl = states.replayYear?.data?.summary?.songs?.firstOrNull()?.song?.thumbnailUrl,
                                contentDescription = replayYearDescription.orEmpty(),
                                onOpen = {
                                    if (states.replayYear != null) {
                                        actions.onOpenReplayYear()
                                    } else {
                                        navigator.push(AppRoute.Replay)
                                    }
                                },
                                onOpenDetail = {
                                    navigator.push(AppRoute.ReplayYearDetail)
                                },
                            )
                        }
                    }
                    val isMelodicDark = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK
                    LaunchedEffect(isMelodicDark) {
                        if (isMelodicDark) viewModel.onExploreShown()
                    }
                    val melodicQuickPicks by viewModel.melodicQuickPicks.collectAsStateWithLifecycle()
                    val melodicTrendingSongs by viewModel.melodicTrendingSongs.collectAsStateWithLifecycle()
                    val melodicTrendingLoading by viewModel.melodicTrendingLoading.collectAsStateWithLifecycle()
                    val melodicRecommendedAlbums by viewModel.melodicRecommendedAlbums.collectAsStateWithLifecycle()
                    val melodicLatestVideos by viewModel.melodicLatestVideos.collectAsStateWithLifecycle()
                    val melodicFeaturedPlaylists by viewModel.melodicFeaturedPlaylists.collectAsStateWithLifecycle()
                    val melodicCommunityPlaylists by viewModel.melodicCommunityPlaylists.collectAsStateWithLifecycle()
                    val melodicSavedPlaylistKeys by viewModel.melodicSavedPlaylistKeys.collectAsStateWithLifecycle()
                    val melodicMoodGenres = remember(states.exploreState) {
                        (states.exploreState as? UiState.Success)?.data?.flatMap { it.items }.orEmpty()
                    }
                    val melodicHistorySongs = remember(states.historyState) {
                        (states.historyState as? UiState.Success)?.data.orEmpty()
                    }
                    val melodicLibraryItems = if (isMelodicDark) {
                        val deviceItems = actions.onLibraryDeviceItems(states.downloadedReleases)
                        val replayItems = rememberSavedReplayPlaylistItems(states.signedIn)
                        remember(states.libraryState, deviceItems, replayItems) {
                            val remoteShelves = (states.libraryState as? UiState.Success)?.data?.shelves.orEmpty()
                                .filterNot { it.title == YtMusicRepository.PODCASTS_SHELF }
                            (remoteShelves.flatMap { it.items } + replayItems + deviceItems)
                                .distinctBy { it.browseId ?: it.videoId ?: "${it.title}:${it.subtitle}" }
                        }
                    } else {
                        emptyList()
                    }
                    val melodicFavoriteSongs = remember(isMelodicDark, states.libraryState) {
                        if (!isMelodicDark) {
                            emptyList()
                        } else {
                            val page = (states.libraryState as? UiState.Success)?.data
                            (page?.likedSongs.orEmpty() + page?.librarySongs.orEmpty())
                                .distinctBy { it.videoId }
                        }
                    }
                    val offlineMode by AppSettings.offlineMode.collectAsStateWithLifecycle()
                    val meteredConnection by AppSettings.meteredConnection.collectAsStateWithLifecycle()
                    if (offlineMode || meteredConnection == null) {
                        val offlineBackupLabel = stringResource(R.string.offline_backup_title)
                        val playOfflineBackup: (List<Song>) -> Unit = { songs ->
                            if (songs.isNotEmpty()) {
                                QueueShuffle.enableForNextQueue()
                                actions.onPlayFrom(
                                    songs,
                                    songs.indices.random(),
                                    QueueSource(offlineBackupLabel, PlaybackSourceType.HOME),
                                    false,
                                    null,
                                )
                            }
                        }
                        val openSavedCollection: (com.music.bitchord.download.SavedCollection) -> Unit = { collection ->
                            viewModel.openDetail(
                                browseId = collection.id,
                                title = collection.title,
                                subtitle = collection.subtitle,
                                thumbnailUrl = collection.thumbnailUrl,
                                type = if (collection.playlist) BrowseType.PLAYLIST else BrowseType.ALBUM,
                            )
                        }
                        val openOfflinePlaylist: (com.music.bitchord.data.OfflinePlaylist) -> Unit = { playlist ->
                            viewModel.openDetail(
                                browseId = playlist.browseId,
                                title = playlist.title,
                                subtitle = "",
                                thumbnailUrl = playlist.songs.firstOrNull()?.thumbnailUrl,
                                type = BrowseType.PLAYLIST,
                            )
                        }
                        val openLocalMusicShelf: () -> Unit = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_LOCAL_FILES_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        }
                        val openSmbShelf: () -> Unit = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_SMB_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        }
                        val openWebDavShelf: () -> Unit = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_WEBDAV_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        }
                        if (isMelodicDark) {
                            com.music.bitchord.ui.melodic.OfflineHomeView(
                                listenerName = states.account?.name,
                                accountAvatarUrl = states.account?.thumbnailUrl,
                                onProfileClick = { navigator.push(AppRoute.Settings) },
                                bottomContentPadding = states.listPadding.calculateBottomPadding(),
                                onPlayBackup = playOfflineBackup,
                                onOpenSavedCollection = openSavedCollection,
                                onOpenOfflinePlaylist = openOfflinePlaylist,
                                onOpenLocalMusic = openLocalMusicShelf,
                                onOpenSmb = openSmbShelf,
                                onOpenWebDav = openWebDavShelf,
                            )
                        } else {
                            com.music.bitchord.ui.screens.LiquidGlassOfflineHomeView(
                                bottomContentPadding = states.listPadding.calculateBottomPadding(),
                                onPlayBackup = playOfflineBackup,
                                onOpenSavedCollection = openSavedCollection,
                                onOpenOfflinePlaylist = openOfflinePlaylist,
                                onOpenLocalMusic = openLocalMusicShelf,
                                onOpenSmb = openSmbShelf,
                                onOpenWebDav = openWebDavShelf,
                            )
                        }
                    } else {
                    HomeScreen(
                        melodicDownloadStatuses = melodicDownloadStatuses,
                        state = states.visibleHomeState,
                        listState = lists.homeListState,
                        currentSong = states.player.song,
                        isPlaying = states.player.isPlaying,
                        title = stringResource(R.string.listen_now),
                        festiveLogo = states.diwaliFestive,
                        onFestiveLogoClick = actions.onShowDiwali,
                        signedIn = states.signedIn,
                        onSignIn = { actions.onOpenWebSession(WebSessionMode.SIGN_IN) },
                        onItemClick = onHomeItemClick,
                        onItemLongPress = actions.onShelfLongPress,
                        onRetry = viewModel::loadHome,
                        refreshing = MainViewModel.Feed.HOME in states.refreshing,
                        onRefresh = { viewModel.refresh(MainViewModel.Feed.HOME) },
                        pullState = lists.homePull,
                        contentPadding = states.listPadding,
                        onLoadMore = viewModel::loadMoreHome,
                        loadingMore = states.homeLoadingMore,
                        recentlyPlayedLoading = states.homeRecentlyPlayedLoading && !states.hideRecents,
                        topPicks = states.topPicks,
                        topPicksLoading = states.topPicksLoading,
                        listenerName = states.account?.name,
                        onTopPickClick = actions.onOpenTopPick.takeUnless { states.hideTopPicks },
                        onMoodClick = actions.onPlayMood.takeUnless { states.hideHomeMoods },
                        onMoodsShowAll = { navigator.push(AppRoute.Moods) },
                        artworkMotion = states.artworkMotion && !states.showDiwali,
                        onTopPickLongPress = onHomeTopPickLongPress,
                        editorialShelves = if (hideHomeEditorial) emptyList() else homeEditorialShelves,
                        daypartShelves = if (hideHomeEditorial) emptyList() else daypartShelves,
                        personalizedEssentialsShelf = if (hideHomeEditorial) null else personalizedEssentialsShelf,
                        stationsForYou = if (hideHomeEditorial) null else stationsForYou,
                        onStationClick = actions.onOpenTopPick.takeUnless { hideHomeEditorial },
                        playlistsForYou = if (hideHomeEditorial) null else playlistsForYou,
                        onPlaylistClick = actions.onOpenTopPick.takeUnless { hideHomeEditorial },
                        editorialEnabled = !hideHomeEditorial,
                        replayYear = replayYearBadge,
                        accountAvatarUrl = states.account?.thumbnailUrl,
                        onOpenProfile = if (isMelodicDark) ({ navigator.push(AppRoute.Settings) }) else actions.onShowAccountSelector,
                        onOpenSettings = { navigator.push(AppRoute.Settings) },
                        onOpenSearch = { actions.onSelectTab(TAB_SEARCH) },
                        onOpenHistory = {
                            navigator.push(AppRoute.History)
                            viewModel.loadHistory()
                        },
                        onShelfMore = { shelf ->
                            viewModel.expandHomeShelfForShowAll(shelf)
                            navigator.push(AppRoute.LibraryShowAll(shelf))
                        },
                        moodGenres = melodicMoodGenres,
                        onMoodGenreClick = if (isMelodicDark) { mood ->
                            navigator.push(AppRoute.MoodGenreDetail(mood))
                        } else null,
                        onOpenExploreMoodsGenres = { navigator.push(AppRoute.ExploreMoodsGenres) },
                        recentHistorySongs = melodicHistorySongs,
                        trendingItems = if (isMelodicDark) melodicTrendingSongs else emptyList(),
                        trendingLoading = isMelodicDark && melodicTrendingLoading,
                        quickPicksItems = if (isMelodicDark) melodicQuickPicks else emptyList(),
                        recommendedAlbumItems = if (isMelodicDark) melodicRecommendedAlbums else emptyList(),
                        latestVideoItems = if (isMelodicDark) melodicLatestVideos else emptyList(),
                        featuredPlaylists = if (isMelodicDark && !hideHomeEditorial) melodicFeaturedPlaylists else emptyList(),
                        communityPlaylists = if (isMelodicDark && !hideHomeEditorial) melodicCommunityPlaylists else emptyList(),
                        savedPlaylistKeys = if (isMelodicDark) melodicSavedPlaylistKeys else emptySet(),
                        onOpenFeaturedPlaylist = { card ->
                            viewModel.openDetail(
                                browseId = card.browseId,
                                title = card.title,
                                subtitle = card.subtitle,
                                thumbnailUrl = card.artworkUrl,
                                type = BrowseType.PLAYLIST,
                            )
                        },
                        onToggleSaveFeaturedPlaylist = viewModel::toggleFeaturedPlaylistLibrary,
                        libraryItems = melodicLibraryItems,
                        favoriteSongs = melodicFavoriteSongs,
                        onLibraryItemClick = onLibraryShelfClick,
                        onOpenLibrary = { actions.onSelectTab(TAB_LIBRARY) },
                        onPlayAll = { items, shelfTitle ->
                            val songs = items.mapNotNull(::shelfSong)
                            if (songs.isNotEmpty()) {
                                actions.onPlayFrom(
                                    songs,
                                    0,
                                    QueueSource(shelfTitle, PlaybackSourceType.HOME),
                                    false,
                                    null,
                                )
                            }
                        },
                    )
                    }
                }
                TAB_EXPLORE -> {
                    val category = states.selectedMoodGenre
                    if (category != null) {
                        MoodGenrePlaylistsScreen(
                            title = category.title,
                            state = states.moodGenreShelves,
                            listState = lists.moodGenreListState,
                            onItemClick = { item ->
                                item.videoId?.let { videoId ->
                                    actions.onPlayRadio(
                                        Song(
                                            videoId = videoId,
                                            title = item.title,
                                            artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                                            thumbnailUrl = item.thumbnailUrl,
                                            isVideo = item.isVideo,
                                        ),
                                        QueueSource(
                                            category.title,
                                            PlaybackSourceType.EXPLORE,
                                            category.browseId,
                                        ),
                                    )
                                } ?: item.browseId?.let { browseId ->
                                    viewModel.openDetail(
                                        browseId = browseId,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        thumbnailUrl = item.thumbnailUrl,
                                    )
                                }
                            },
                            onRetry = { viewModel.openMoodGenre(category) },
                            contentPadding = states.listPadding,
                        )
                    } else {
                        val isReplay26Active by com.music.bitchord.data.settings.RemoteFeatureFlags.isReplay26Active.collectAsStateWithLifecycle()
                        val replay26Config by com.music.bitchord.data.settings.RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
                        val replay26ActivatedAtMs by com.music.bitchord.data.settings.RemoteFeatureFlags.replay26ActivatedAtMs.collectAsStateWithLifecycle()
                        val replayYearNumber = states.replayYear?.year ?: replay26Config.year
                        ExploreScreen(
                            moodState = states.exploreState,
                            shelves = exploreShelves,
                            listState = lists.exploreListState,
                            onCategoryClick = viewModel::openMoodGenre,
                            onShelfItemClick = onExploreShelfItemClick,
                            onShelfMore = { shelf -> navigator.push(AppRoute.LibraryShowAll(shelf)) },
                            onRetry = viewModel::loadExplore,
                            refreshing = MainViewModel.Feed.EXPLORE in states.refreshing,
                            onRefresh = { viewModel.refresh(MainViewModel.Feed.EXPLORE) },
                            pullState = lists.explorePull,
                            contentPadding = states.listPadding,
                            editorialEnabled = !hideHomeEditorial,
                            replay26Active = isReplay26Active,
                            replayYear = replayYearNumber,
                            replayActivatedAtMs = replay26ActivatedAtMs,
                            onOpenReplayYearDetail = { navigator.push(AppRoute.ReplayYearDetail) },
                            onOpenMoodsGenres = { navigator.push(AppRoute.ExploreMoodsGenres) },
                            onOpenCharts = { navigator.push(AppRoute.ExploreCharts) },
                            onPlaySong = { song ->
                                actions.onPlayRadio(
                                    song,
                                    QueueSource(
                                        if (java.util.Locale.getDefault().language == "es") "Canciones nuevas destacadas" else "Top New Songs",
                                        PlaybackSourceType.EXPLORE,
                                    ),
                                )
                            },
                            onSongMenu = actions.onOpenSongMenu,
                            onShelfItemLongPress = actions.onShelfLongPress,
                            getRowScrollPosition = viewModel::getExploreRowScroll,
                            onSaveRowScrollPosition = viewModel::saveExploreRowScroll,
                        )
                    }
                }
                TAB_RADIO -> RadioScreen(
                    listState = radioListState,
                    currentSong = states.player.song,
                    contentPadding = states.listPadding,
                    pullToRefreshState = lists.radioPull,
                    onRadioRefreshStateChanged = { refreshing -> viewModel.setRadioRefreshing(refreshing) },
                    onPlayMix = onRadioPlayMix,
                    onSubpageBackHandlerChanged = actions.onRadioSubpageBackChanged,
                    onPlayStation = onRadioPlayStation,
                    onStartStation = actions.onStartRadio,
                    onStationLongPress = onRadioStationLongPress,
                    onSongLongPress = actions.onOpenSongMenu,
                    onMixLongPress = actions.onBrowseLongPress,
                )
                TAB_SEARCH -> if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                    val melodicSearchBrowseListState = rememberSaveable(
                        saver = androidx.compose.foundation.lazy.LazyListState.Saver,
                    ) {
                        androidx.compose.foundation.lazy.LazyListState()
                    }
                    LaunchedEffect(visualConfig.visualTheme) {
                        viewModel.setSearchSource(SearchSource.YOUTUBE)
                        viewModel.loadMelodicSearchMoodGenres()
                    }
                    val selectedMood = states.selectedMoodGenre
                    if (selectedMood != null) {
                        MoodGenrePlaylistsScreen(
                            title = selectedMood.title,
                            state = states.moodGenreShelves,
                            listState = lists.moodGenreListState,
                            stripeColor = selectedMood.stripeColor,
                            onBack = { viewModel.closeMoodGenre() },
                            onItemClick = { item ->
                                item.videoId?.let { videoId ->
                                    actions.onPlayRadio(
                                        Song(
                                            videoId = videoId,
                                            title = item.title,
                                            artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                                            thumbnailUrl = item.thumbnailUrl,
                                            isVideo = item.isVideo,
                                        ),
                                        QueueSource(selectedMood.title, PlaybackSourceType.EXPLORE, selectedMood.browseId),
                                    )
                                } ?: item.browseId?.let { browseId ->
                                    viewModel.openDetail(
                                        browseId = browseId,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        thumbnailUrl = item.thumbnailUrl,
                                    )
                                }
                            },
                            onRetry = { viewModel.openMoodGenre(selectedMood) },
                            contentPadding = states.listPadding,
                        )
                    } else {
                        MelodicSearchScreen(
                            downloadStatuses = melodicDownloadStatuses,
                            query = states.query,
                            onQueryChange = viewModel::onQueryChange,
                            scrollResetTrigger = states.searchScrollReset,
                            filter = states.filter,
                            onFilterChange = viewModel::onFilterChange,
                            results = states.results,
                            loadingMore = states.searchLoadingMore,
                            onLoadMore = viewModel::loadMoreSearchResults,
                            history = states.searchHistory,
                            suggestions = states.searchSuggestions,
                            typeaheadResults = viewModel.typeaheadResults.collectAsStateWithLifecycle().value,
                            onSubmit = viewModel::submitSearch,
                            onSuggestionClick = viewModel::searchFor,
                            onSongClick = { song ->
                                viewModel.recordEntity(SearchHistoryEntity(
                                    id = song.videoId,
                                    title = song.title,
                                    subtitle = song.artist,
                                    artworkUrl = song.thumbnailUrl,
                                    entityType = EntityType.TRACK,
                                ))
                                actions.onPlayRadio(song, QueueSource(states.searchLabel, PlaybackSourceType.SEARCH))
                            },
                            onSongLongPress = actions.onOpenSongMenu,
                            onSongSwipe = actions.onSongSwipe,
                            onBrowseClick = { item ->
                                viewModel.recordEntity(SearchHistoryEntity(
                                    id = item.browseId,
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    artworkUrl = item.thumbnailUrl,
                                    entityType = when (item.type) {
                                        BrowseType.ALBUM -> EntityType.ALBUM
                                        BrowseType.ARTIST -> EntityType.ARTIST
                                        BrowseType.PLAYLIST -> EntityType.PLAYLIST
                                        BrowseType.OTHER -> EntityType.OTHER
                                    },
                                ))
                                viewModel.openDetail(
                                    browseId = item.browseId,
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    thumbnailUrl = item.thumbnailUrl,
                                    type = item.type,
                                )
                            },
                            onHeroBrowsePlay = { item ->
                                scope.launch {
                                    YtMusicRepository.browseSongs(item.browseId).onSuccess { page ->
                                        if (page.songs.isNotEmpty()) {
                                            actions.onPlayFrom(
                                                page.songs,
                                                0,
                                                QueueSource(item.title, PlaybackSourceType.BROWSE, item.browseId, item.type),
                                                false,
                                                page.continuation,
                                            )
                                        }
                                    }
                                }
                            },
                            onBrowseLongPress = { item ->
                                if (item.type != BrowseType.ARTIST) {
                                    val recordId = (Downloads.recordIdOf(item.browseId) ?: item.browseId)
                                        .takeIf { it in states.savedCollections }
                                    actions.onOpenBrowseMenu(
                                        BrowseTarget(
                                            browseId = item.browseId,
                                            title = item.title,
                                            subtitle = item.subtitle,
                                            thumbnailUrl = item.thumbnailUrl,
                                            type = item.type,
                                            downloadId = recordId,
                                        ),
                                    )
                                }
                            },
                            onHistoryClick = { entity ->
                                when (entity.entityType) {
                                    EntityType.TRACK -> actions.onPlayRadio(
                                        Song(
                                            videoId = entity.id,
                                            title = entity.title,
                                            artist = entity.subtitle,
                                            thumbnailUrl = entity.artworkUrl,
                                        ),
                                        QueueSource(entity.title, PlaybackSourceType.SEARCH),
                                    )
                                    EntityType.ALBUM, EntityType.ARTIST, EntityType.PLAYLIST, EntityType.OTHER ->
                                        viewModel.openDetail(
                                            browseId = entity.id,
                                            title = entity.title,
                                            subtitle = entity.subtitle,
                                            thumbnailUrl = entity.artworkUrl,
                                        )
                                }
                            },
                            onHistoryRemove = viewModel::removeSearch,
                            moodState = melodicSearchMoodGenres,
                            onOpenMoodGenre = viewModel::openMoodGenre,
                            onRetryMoodGenres = viewModel::loadMelodicSearchMoodGenres,
                            onPrioritizeMoodGenres = viewModel::prioritizeMelodicMoodGenres,
                            avatarUrl = states.account?.thumbnailUrl,
                            onOpenProfile = { navigator.push(AppRoute.Settings) },
                            title = stringResource(R.string.search),
                            placeholder = stringResource(R.string.melodic_search_hint),
                            backLabel = stringResource(R.string.back),
                            filterLabels = mapOf(
                                SearchFilter.ALL to stringResource(R.string.melodic_filter_all),
                                SearchFilter.SONGS to stringResource(R.string.melodic_filter_songs),
                                SearchFilter.ALBUMS to stringResource(R.string.melodic_filter_albums),
                                SearchFilter.ARTISTS to stringResource(R.string.melodic_filter_artists),
                                SearchFilter.PLAYLISTS to stringResource(R.string.melodic_filter_playlists),
                                SearchFilter.VIDEOS to stringResource(R.string.melodic_filter_videos),
                                SearchFilter.LIBRARY to stringResource(R.string.melodic_filter_library),
                            ),
                            contentPadding = states.listPadding,
                            browseListState = melodicSearchBrowseListState,
                        )
                    }
                } else SearchScreen(
                    query = states.query,
                    onQueryChange = viewModel::onQueryChange,
                    filter = states.filter,
                    currentSong = states.player.song,
                    isPlaying = states.player.isPlaying,
                    onFilterChange = viewModel::onFilterChange,
                    results = states.results,
                    appleMusicPlaylists = viewModel.appleMusicPlaylists.collectAsStateWithLifecycle().value,
                    loadingMore = states.searchLoadingMore,
                    onLoadMore = viewModel::loadMoreSearchResults,
                    listState = lists.searchListState,
                    scrollResetTrigger = states.searchScrollReset,
                    focusRequested = states.searchFocusRequested,
                    onFocusHandled = actions.onSearchFocusHandled,
                    onSongClick = { songs, index ->
                        songs.getOrNull(index)?.let { song ->
                            viewModel.recordEntity(SearchHistoryEntity(
                                id = song.videoId,
                                title = song.title,
                                subtitle = song.artist.ifEmpty { "" },
                                artworkUrl = song.thumbnailUrl,
                                entityType = EntityType.TRACK,
                            ))
                            actions.onPlayRadio(song, QueueSource(states.searchLabel, PlaybackSourceType.SEARCH))
                        }
                    },
                    onSongLongPress = actions.onOpenSongMenu,
                    onSongSwipe = actions.onSongSwipe,
                    onTopResultPlay = { song ->
                        viewModel.recordEntity(SearchHistoryEntity(
                            id = song.videoId,
                            title = song.title,
                            subtitle = song.artist.ifEmpty { "" },
                            artworkUrl = song.thumbnailUrl,
                            entityType = EntityType.TRACK,
                        ))
                        actions.onPlayRadio(song, QueueSource(states.searchLabel, PlaybackSourceType.SEARCH))
                    },
                    onTopResultPlaylist = { song ->
                        viewModel.recordEntity(SearchHistoryEntity(
                            id = song.videoId,
                            title = song.title,
                            subtitle = song.artist.ifEmpty { "" },
                            artworkUrl = song.thumbnailUrl,
                            entityType = EntityType.TRACK,
                        ))
                        viewModel.loadPlaylists()
                        actions.onOpenSongMenu(song)
                    },
                    onBrowseClick = { item ->
                        viewModel.recordEntity(SearchHistoryEntity(
                            id = item.browseId ?: "",
                            title = item.title,
                            subtitle = item.subtitle.ifBlank { "" },
                            artworkUrl = item.thumbnailUrl,
                            entityType = when (item.type) {
                                BrowseType.ALBUM -> EntityType.ALBUM
                                BrowseType.ARTIST -> EntityType.ARTIST
                                BrowseType.PLAYLIST -> EntityType.PLAYLIST
                                BrowseType.OTHER -> EntityType.OTHER
                            },
                        ))
                        viewModel.openDetail(
                            browseId = item.browseId,
                            title = item.title,
                            subtitle = item.subtitle,
                            thumbnailUrl = item.thumbnailUrl,
                            type = item.type,
                        )
                    },
                    onBrowseLongPress = { item ->
                        if (item.type != BrowseType.ARTIST) {
                            val recordId = item.browseId?.let { Downloads.recordIdOf(it) ?: it }?.takeIf { it in states.savedCollections }
                            actions.onOpenBrowseMenu(
                                BrowseTarget(
                                    browseId = item.browseId,
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    thumbnailUrl = item.thumbnailUrl,
                                    type = item.type,
                                    downloadId = recordId,
                                ),
                            )
                        }
                    },
                    history = states.searchHistory,
                    suggestions = states.searchSuggestions,
                    typeaheadResults = viewModel.typeaheadResults.collectAsStateWithLifecycle().value,
                    onSubmit = viewModel::submitSearch,
                    onSuggestionClick = viewModel::searchFor,
                    onHistoryClick = { entity ->
                        when (entity.entityType) {
                            EntityType.TRACK -> {
                                actions.onPlayRadio(
                                    Song(
                                        videoId = entity.id,
                                        title = entity.title,
                                        artist = entity.subtitle,
                                        thumbnailUrl = entity.artworkUrl,
                                    ),
                                    QueueSource(entity.title, PlaybackSourceType.SEARCH),
                                )
                            }
                            EntityType.ALBUM, EntityType.ARTIST, EntityType.PLAYLIST, EntityType.OTHER -> {
                                viewModel.openDetail(
                                    browseId = entity.id,
                                    title = entity.title,
                                    subtitle = entity.subtitle,
                                    thumbnailUrl = entity.artworkUrl,
                                )
                            }
                        }
                    },
                    onHistoryRemove = viewModel::removeSearch,
                    onHistoryClear = viewModel::clearSearchHistory,
                    onTypeaheadLongPress = actions.onOpenSongMenu,
                    contentPadding = states.listPadding,
                    topPadding = actions.onTopBarHeight() + 4.dp,
                    showField = false,
                    sourceSwitcher = if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) null else ({
                        SegmentedControl(
                            options = listOf(
                                stringResource(R.string.search_source_youtube),
                                stringResource(R.string.library),
                                stringResource(com.soundchord.features.R.string.radio_name),
                                stringResource(R.string.search_source_addons),
                            ),
                            selectedIndex = states.searchSource.ordinal,
                            onSelect = { index -> actions.onSearchSourceChange(SearchSource.entries[index]) },
                        )
                    }),
                    searchingLibrary = states.searchSource == SearchSource.LIBRARY,
                    searchingRadio = states.searchSource == SearchSource.RADIO,
                    radioContent = if (states.searchSource == SearchSource.RADIO) {
                        {
                            RadioScreen(
                                searchQuery = states.query,
                                currentSong = states.player.song,
                                contentPadding = states.listPadding,
                                listState = lists.searchListState,
                                onPlayStation = { song ->
                                    actions.onPlayRadio(song, QueueSource(states.radioLabel, PlaybackSourceType.QUEUE, id = song.playbackSourceId))
                                },
                                onStationLongPress = { station, isFavorite, anchor, toggleFavorite ->
                                    actions.onStationActions(StationMenuTarget(station, isFavorite, anchor, toggleFavorite))
                                },
                                onSongLongPress = actions.onOpenSongMenu,
                            )
                        }
                    } else null,
                    libraryResults = states.libraryResults,
                    searchingAddons = states.searchSource == SearchSource.ADDONS,
                    addonResults = states.addonResults,
                    isBlocked = { song ->
                        val configId = SourceRegistry.parseTrackKey(song.videoId)?.first
                        !SourceRegistry.permitsForPlayback(configId, states.addonCeiling)
                    },
                    onBlockedSongClick = actions.onBlockedAddonSong,
                    addonHistory = viewModel.addonSearchHistory.collectAsStateWithLifecycle().value,
                    onAddonHistoryClick = { term ->
                        viewModel.onQueryChange(term)
                        viewModel.submitSearch()
                    },
                    onAddonHistoryRemove = viewModel::removeAddonSearch,
                    onAddonHistoryClear = viewModel::clearAddonSearchHistory,
                    onLibrarySongClick = { songs, index ->
                        actions.onPlayFrom(
                            songs,
                            index,
                            if (states.searchSource == SearchSource.ADDONS) {
                                QueueSource(
                                    context.getString(R.string.search_source_addons),
                                    PlaybackSourceType.BROWSE,
                                    "addons:search",
                                )
                            } else {
                                QueueSource(
                                    context.getString(R.string.local_music),
                                    PlaybackSourceType.BROWSE,
                                    "local:all",
                                )
                            },
                            false,
                            null,
                        )
                    },
                )
                else -> if (visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK) {
                    val melodicLibraryState by viewModel.appleMusicLibraryUiState.collectAsStateWithLifecycle()
                    val isReplay26Active by com.music.bitchord.data.settings.RemoteFeatureFlags.isReplay26Active.collectAsStateWithLifecycle()
                    val replay26Config by com.music.bitchord.data.settings.RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
                    com.music.bitchord.ui.melodic.MelodicLibraryScreen(
                        uiState = melodicLibraryState,
                        libraryState = states.libraryState,
                        downloadedReleases = states.downloadedReleases,
                        listState = lists.libraryListState,
                        avatarUrl = states.account?.thumbnailUrl,
                        onOpenSearch = { actions.onSelectTab(TAB_SEARCH) },
                        onNewPlaylist = actions.onCreatingPlaylist,
                        onOpenProfile = { navigator.push(AppRoute.Settings) },
                        onShelfItemClick = { item ->
                            val browseId = item.browseId
                            val isFollowedArtist = item in melodicLibraryState.artistsShelf.items ||
                                browseId?.startsWith("MPLA") == true
                            if (isFollowedArtist) {
                                navigator.push(AppRoute.LibraryArtistAlbums(item))
                            } else if (browseId != null && browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
                                viewModel.openDetail(
                                    browseId = browseId,
                                    title = item.title,
                                    subtitle = item.subtitle.ifBlank { context.getString(R.string.spotify) },
                                    thumbnailUrl = item.thumbnailUrl,
                                    type = BrowseType.PLAYLIST,
                                )
                            } else {
                                onLibraryShelfClick(item)
                            }
                        },
                        onShelfItemLongPress = actions.onBrowseLongPress,
                        onShowAll = { shelf -> navigator.push(AppRoute.LibraryShowAll(shelf)) },
                        onOpenDownloads = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_DOWNLOADS_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        },
                        onOpenLocalFiles = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_LOCAL_FILES_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        },
                        onOpenMusicServer = {
                            val target = if (com.music.bitchord.data.subsonic.Subsonic.server.value != null) {
                                SettingsCategory.MELODIC_SERVER_LIBRARY
                            } else {
                                SettingsCategory.MELODIC_SERVER
                            }
                            navigator.push(AppRoute.SettingsSection(target))
                        },
                        onOpenSmb = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_SMB_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        },
                        onOpenWebDav = {
                            navigator.push(
                                AppRoute.LibraryShowAll(
                                    HomeShelf(
                                        title = com.music.bitchord.ui.melodic.MELODIC_WEBDAV_SHELF,
                                        items = emptyList(),
                                    ),
                                ),
                            )
                        },
                        replayCards = states.replayCards,
                        replayHolder = states.account?.name.orEmpty(),
                        replayMemberSince = states.replay.memberSince,
                        isReplay26Active = isReplay26Active,
                        replay26Year = replay26Config.year,
                        onOpenReplayCard = { page ->
                            actions.onOpenReplayLandingPage(page)
                            navigator.push(AppRoute.Replay)
                        },
                        onOpenReplay26 = {
                            navigator.push(AppRoute.ReplayYearDetail)
                        },
                        onSignIn = { actions.onOpenWebSession(WebSessionMode.SIGN_IN) },
                        onRetry = viewModel::loadLibrary,
                        refreshing = MainViewModel.Feed.LIBRARY in states.refreshing,
                        onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                        pullState = lists.libraryPull,
                        contentPadding = states.listPadding,
                    )
                } else {
                    val appleMusicLibraryLayout by AppSettings.appleMusicLibraryLayout.collectAsStateWithLifecycle()
                    if (appleMusicLibraryLayout) {
                        val appleLibraryState by viewModel.appleMusicLibraryUiState.collectAsStateWithLifecycle()
                        AppleMusicLibraryScreen(
                            uiState = appleLibraryState,
                            listState = lists.libraryListState,
                            onCategoryClick = { category ->
                                when (category) {
                                    AppleMusicLibraryCategory.PLAYLISTS ->
                                        navigator.push(AppRoute.LibraryShowAll(appleLibraryState.playlistsShelf))
                                    AppleMusicLibraryCategory.ARTISTS ->
                                        navigator.push(AppRoute.LibraryShowAll(appleLibraryState.artistsShelf))
                                    AppleMusicLibraryCategory.ALBUMS ->
                                        navigator.push(AppRoute.LibraryShowAll(appleLibraryState.albumsShelf))
                                    AppleMusicLibraryCategory.SONGS -> {
                                        if (states.signedIn) {
                                            viewModel.openLibrarySongs(
                                                title = context.getString(R.string.library_category_songs),
                                                subtitle = context.getString(R.string.library),
                                                thumbnailUrl = appleLibraryState.songsCoverUrl,
                                            )
                                        } else {
                                            onLibraryShelfClick(
                                                ShelfItem(
                                                    title = context.getString(R.string.local_music),
                                                    subtitle = context.getString(R.string.audio_files_on_device),
                                                    thumbnailUrl = null,
                                                    videoId = null,
                                                    browseId = "local:all",
                                                ),
                                            )
                                        }
                                    }
                                    AppleMusicLibraryCategory.FAVORITES ->
                                        onLibraryShelfClick(appleLibraryState.likedMusicCard)
                                    AppleMusicLibraryCategory.DOWNLOADS ->
                                        onLibraryShelfClick(
                                            ShelfItem(
                                                title = context.getString(R.string.downloads),
                                                subtitle = context.getString(R.string.downloaded_songs),
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = "local:downloads",
                                            ),
                                        )
                                    AppleMusicLibraryCategory.STATS -> {
                                        actions.onOpenReplayLandingPage(ReplayStoryPage.INTRO)
                                        navigator.push(AppRoute.Replay)
                                    }
                                    AppleMusicLibraryCategory.PODCASTS ->
                                        navigator.push(AppRoute.LibraryShowAll(appleLibraryState.podcastsShelf))
                                    AppleMusicLibraryCategory.LOCAL_MUSIC ->
                                        onLibraryShelfClick(
                                            ShelfItem(
                                                title = context.getString(R.string.local_music),
                                                subtitle = context.getString(R.string.audio_files_on_device),
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = "local:all",
                                            ),
                                        )
                                    AppleMusicLibraryCategory.SPOTIFY ->
                                        navigator.push(AppRoute.Spotify)
                                    AppleMusicLibraryCategory.CACHED ->
                                        onLibraryShelfClick(
                                            ShelfItem(
                                                title = context.getString(R.string.cached_songs),
                                                subtitle = context.getString(R.string.cached_songs_subtitle),
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = CACHE_FOLDER_BROWSE_ID,
                                            ),
                                        )
                                    AppleMusicLibraryCategory.FAVORITE_STATIONS ->
                                        navigator.push(AppRoute.RadioFavorites)
                                    AppleMusicLibraryCategory.SUBSONIC -> {
                                        val target = if (com.music.bitchord.data.subsonic.Subsonic.server.value != null) {
                                            SettingsCategory.MELODIC_SERVER_LIBRARY
                                        } else {
                                            SettingsCategory.MELODIC_SERVER
                                        }
                                        navigator.push(AppRoute.SettingsSection(target))
                                    }
                                    AppleMusicLibraryCategory.WEBDAV ->
                                        onLibraryShelfClick(
                                            ShelfItem(
                                                title = context.getString(R.string.webdav),
                                                subtitle = context.getString(R.string.webdav_subtitle),
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID,
                                            ),
                                        )
                                    AppleMusicLibraryCategory.SMB ->
                                        onLibraryShelfClick(
                                            ShelfItem(
                                                title = context.getString(R.string.smb),
                                                subtitle = context.getString(R.string.smb_subtitle),
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = com.music.bitchord.data.smb.SmbConfig.BROWSE_ID,
                                            ),
                                        )
                                }
                            },
                            onShelfItemClick = { item ->
                                val browseId = item.browseId
                                if (browseId != null && browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
                                    viewModel.openDetail(
                                        browseId = browseId,
                                        title = item.title,
                                        subtitle = item.subtitle.ifBlank { context.getString(R.string.spotify) },
                                        thumbnailUrl = item.thumbnailUrl,
                                        type = BrowseType.PLAYLIST,
                                    )
                                } else {
                                    onLibraryShelfClick(item)
                                }
                            },
                            onShelfItemLongPress = actions.onBrowseLongPress,
                            onSignIn = { actions.onOpenWebSession(WebSessionMode.SIGN_IN) },
                            onRetry = viewModel::loadLibrary,
                            refreshing = MainViewModel.Feed.LIBRARY in states.refreshing,
                            onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                            pullState = lists.libraryPull,
                            contentPadding = states.listPadding,
                        )
                    } else {
                        val savedReplayPlaylistItems = rememberSavedReplayPlaylistItems(states.signedIn)
                        val replayBrowseIds = remember(savedReplayPlaylistItems) {
                            savedReplayPlaylistItems.mapNotNullTo(hashSetOf()) { it.browseId }
                        }
                        val allDeviceItems = actions.onLibraryDeviceItems(states.downloadedReleases)
                        val filteredDeviceItems = remember(allDeviceItems, replayBrowseIds) {
                            val base = if (replayBrowseIds.isNotEmpty()) {
                                allDeviceItems.filterNot { it.browseId in replayBrowseIds }
                            } else {
                                allDeviceItems
                            }
                            base.distinctBy { it.browseId ?: it.title }
                        }
                        LibraryScreen(
                            signedIn = states.signedIn,
                            state = states.libraryState,
                            listState = lists.libraryListState,
                            onShelfItemClick = { item ->
                                val browseId = item.browseId
                                if (browseId != null && browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
                                    viewModel.openDetail(
                                        browseId = browseId,
                                        title = item.title,
                                        subtitle = item.subtitle.ifBlank { context.getString(R.string.spotify) },
                                        thumbnailUrl = item.thumbnailUrl,
                                        type = BrowseType.PLAYLIST,
                                    )
                                } else {
                                    onLibraryShelfClick(item)
                                }
                            },
                            onShelfItemLongPress = actions.onBrowseLongPress,
                            onNewPlaylist = actions.onCreatingPlaylist,
                            onImportSpotifyPlaylist = actions.onShowSpotifyImport,
                            onImportAppleMusicPlaylist = { AppleMusicImportController.showDialog = true },
                            onShowAll = { shelf -> navigator.push(AppRoute.LibraryShowAll(shelf)) },
                            replay = {
                                LibraryReplayEntry(
                                    cards = states.replayCards,
                                    loading = states.replay.loading,
                                    holder = states.account?.name.orEmpty(),
                                    memberSince = states.replay.memberSince,
                                    onOpenReplay = { page ->
                                        actions.onOpenReplayLandingPage(page)
                                        navigator.push(AppRoute.Replay)
                                    },
                                )
                            },
                            onSignIn = { actions.onOpenWebSession(WebSessionMode.SIGN_IN) },
                            onRetry = viewModel::loadLibrary,
                            refreshing = MainViewModel.Feed.LIBRARY in states.refreshing,
                            onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                            pullState = lists.libraryPull,
                            contentPadding = states.listPadding,
                            links = actions.onLibraryLinks(),
                            deviceItems = filteredDeviceItems,
                            savedPlaylistItems = savedReplayPlaylistItems,
                        )
                    }
                }
            }
        }

        val barsMotion = states.artworkMotion && transition.targetState == EnterExitState.Visible
        val scrimAlphaState = transition.animateFloat(
            transitionSpec = {
                val dur = if (navMeta.lastWasPop) IOS_NAV_POP_MS else IOS_NAV_PUSH_MS
                tween(durationMillis = dur, easing = IOS_NAV_EASING)
            },
            label = "nav_dim_scrim",
        ) { state ->
            if (visualConfig.reduceMotion || navMeta.lastWasTabSwap) {
                0f
            } else when (state) {
                EnterExitState.PreEnter -> if (navMeta.lastWasPop) IOS_NAV_SCRIM_ALPHA else 0f
                EnterExitState.Visible -> 0f
                EnterExitState.PostExit -> if (!navMeta.lastWasPop) IOS_NAV_SCRIM_ALPHA else 0f
            }
        }
        CompositionLocalProvider(
            LocalPlayingBarsMotion provides barsMotion,
            com.music.bitchord.ui.components.LocalCoverVisibilityScope provides null,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .drawWithContent {
                        drawContent()
                        val dimAlpha = scrimAlphaState.value
                        if (dimAlpha > 0.001f) {
                            drawRect(Color.Black.copy(alpha = dimAlpha))
                        }
                    },
            ) {
                if (destination is AppDestination.Tab) {
                    if (destination == targetState || (targetState !is AppDestination.Tab && destination.index == states.selectedTab)) {
                        pageContent()
                    }
                } else {
                    pageKeysSeen += key
                    pageStates.SaveableStateProvider(key, pageContent)
                }
            }
        }
    }
    }
}

/**
 * [shown] keeps [page]'s own order: every entry is the page's, in the page's
 * sequence, though a search may have left some out. A sort breaks that, and
 * then the page snapshot can't stand in for the list on screen (#1141).
 */
internal fun inPageOrder(shown: List<String>, page: List<String>): Boolean {
    val rest = page.iterator()
    return shown.all { key -> rest.asSequence().any { it == key } }
}

/**
 * Live list of saved annual Replay playlists (e.g. `Replay ’26`) formatted for the
 * main "Playlists" shelf and its "Show all" grid whenever YouTube Music or Google
 * Drive is active. Returns an empty list in pure offline/device-only mode.
 */
@Composable
private fun rememberSavedReplayPlaylistItems(signedIn: Boolean): List<ShelfItem> {
    val localPlaylists by com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val driveSettings by com.music.bitchord.data.backup.DriveBackup.settings.collectAsStateWithLifecycle()
    val replayInMainPlaylists = signedIn ||
        (driveSettings.account != null && !driveSettings.needsSignIn)
    if (!replayInMainPlaylists) return emptyList()
    val replayPlaylists = remember(localPlaylists) {
        localPlaylists.filter {
            com.music.bitchord.data.spotify.LocalPlaylistStore.replayYearOf(it) != null
        }
    }
    return replayPlaylists.map { playlist ->
        ShelfItem(
            title = playlist.title,
            subtitle = stringResource(R.string.replay_playlist_card_subtitle, playlist.songs.size),
            thumbnailUrl = playlist.customCoverUri
                ?: playlist.coverUrl
                ?: playlist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
            videoId = null,
            browseId = playlist.browseId,
        )
    }
}
