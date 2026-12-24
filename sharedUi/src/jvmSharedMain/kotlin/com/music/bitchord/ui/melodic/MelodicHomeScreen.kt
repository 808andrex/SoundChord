package com.music.bitchord.ui.melodic

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Velocity
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MelodicFeaturedPlaylistCard
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.deduplicatePreferExplicit
import com.music.bitchord.data.model.isOfficialMusicVideoItem
import com.music.bitchord.data.model.isOfficialQuickPickSong
import com.music.bitchord.data.model.isRealAlbumItem
import com.music.bitchord.ui.LocalPullToRefreshEnabled
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.artist_label
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.sharedui.resources.melodic_featured_mix_subtitle
import com.music.bitchord.sharedui.resources.melodic_forgotten_favorites
import com.music.bitchord.sharedui.resources.melodic_from_your_library
import com.music.bitchord.sharedui.resources.melodic_greeting_afternoon
import com.music.bitchord.sharedui.resources.melodic_greeting_evening
import com.music.bitchord.sharedui.resources.melodic_greeting_hello
import com.music.bitchord.sharedui.resources.melodic_greeting_morning
import com.music.bitchord.sharedui.resources.melodic_guest_name
import com.music.bitchord.sharedui.resources.melodic_latest_videos
import com.music.bitchord.sharedui.resources.melodic_moods_and_genres
import com.music.bitchord.sharedui.resources.melodic_more_options
import com.music.bitchord.sharedui.resources.melodic_new_releases
import com.music.bitchord.sharedui.resources.melodic_open_profile
import com.music.bitchord.sharedui.resources.melodic_play_all
import com.music.bitchord.sharedui.resources.melodic_recommended_albums
import com.music.bitchord.sharedui.resources.melodic_save_to_library
import com.music.bitchord.sharedui.resources.melodic_saved_in_library
import com.music.bitchord.sharedui.resources.melodic_trending_songs
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.sharedui.resources.shelf_essentials
import com.music.bitchord.sharedui.resources.shelf_from_the_community
import com.music.bitchord.sharedui.resources.shelf_listen_again
import com.music.bitchord.sharedui.resources.shelf_quick_picks
import com.music.bitchord.sharedui.resources.shelf_song_mixes
import com.music.bitchord.sharedui.resources.top_pick_and_similar
import com.music.bitchord.sharedui.resources.top_pick_and_similar_subtitle
import com.music.bitchord.sharedui.resources.top_pick_discovery_station
import com.music.bitchord.sharedui.resources.top_pick_discovery_subtitle
import com.music.bitchord.sharedui.resources.top_pick_favorites_mix
import com.music.bitchord.sharedui.resources.top_pick_favorites_subtitle
import com.music.bitchord.sharedui.resources.top_pick_named_station
import com.music.bitchord.sharedui.resources.top_pick_new_music_mix
import com.music.bitchord.sharedui.resources.top_pick_new_music_subtitle
import com.music.bitchord.sharedui.resources.top_pick_personal_subtitle
import com.music.bitchord.sharedui.resources.top_pick_your_station
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.SignInBanner
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.screens.isListenAgainShelf
import com.music.bitchord.ui.screens.rememberHomePersistentRowState
import com.music.bitchord.ui.screens.titleRes
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.stableStatusBarInsets
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import java.util.Locale
import kotlinx.coroutines.launch

private val MelodicBackground = Color(0xFF121214)
private val MelodicSurface = Color(0xFF1E1E22)
private val MelodicSurfaceElevated = Color(0xFF26262B)
private val MelodicBorder = Color.White.copy(alpha = 0.08f)
private val MelodicBorderSubtle = Color.White.copy(alpha = 0.14f)
private val MelodicTextPrimary = Color.White
private val MelodicTextSecondary = Color(0xFF9E9EA4)

private val MelodicHomeHeartOutline: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "melodic_home_heart_outline",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.addPathNodes(
                "M2 8.69444C2 13.0348 7.58942 17.858 10.4107 19.9677C11.3601 20.6776 12.6399 20.6776 13.5893 19.9677C16.4106 17.858 22 13.0348 22 8.69444C22 5.82563 19.8947 3.5 17 3.5C15.5 3.5 14 4 12 6C10 4 8.5 3.5 7 3.5C4.10526 3.5 2 5.82563 2 8.69444Z",
            ),
            fill = null,
            stroke = androidx.compose.ui.graphics.SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
    }.build()
}

private val MelodicHomeHeartFilled: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "melodic_home_heart_filled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.addPathNodes(
                "M2 8.69444C2 13.0348 7.58942 17.858 10.4107 19.9677C11.3601 20.6776 12.6399 20.6776 13.5893 19.9677C16.4106 17.858 22 13.0348 22 8.69444C22 5.82563 19.8947 3.5 17 3.5C15.5 3.5 14 4 12 6C10 4 8.5 3.5 7 3.5C4.10526 3.5 2 5.82563 2 8.69444Z",
            ),
            fill = androidx.compose.ui.graphics.SolidColor(Color.White),
            stroke = androidx.compose.ui.graphics.SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
    }.build()
}

@Composable
private fun melodicTextStyle(
    fontSize: TextUnit,
    fontWeight: FontWeight,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = 0.sp,
): TextStyle = TextStyle(
    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
    fontSize = fontSize,
    fontWeight = fontWeight,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

private val MelodicMoodStripePalette = listOf(
    Color(0xFFE53935),
    Color(0xFFFBC02D),
    Color(0xFF43A047),
    Color(0xFF00ACC1),
    Color(0xFFAB47BC),
    Color(0xFFFB8C00),
    Color(0xFF3949AB),
    Color(0xFFEC407A),
)

private fun isFeaturedPlaylistSaved(browseId: String, savedKeys: Set<String>): Boolean {
    if (browseId in savedKeys) return true
    val noVl = browseId.removePrefix("VL")
    if (noVl in savedKeys) return true
    if (browseId.startsWith("apple:playlist:")) {
        val raw = browseId.removePrefix("apple:playlist:")
        val appleId = raw.substringAfter(":", raw)
        if (appleId in savedKeys) return true
    }
    return false
}

private fun MelodicFeaturedPlaylistCard.toActionShelfItem(): ShelfItem = ShelfItem(
    title = title,
    subtitle = subtitle,
    thumbnailUrl = artworkUrl,
    videoId = null,
    browseId = browseId,
)

@Immutable
private data class MelodicMoodTile(
    val key: String,
    val title: String,
    val stripeColor: Color,
    val genre: MoodGenre? = null,
    val mood: TopPickMood? = null,
)

private fun isValidMelodicArtwork(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val supportedScheme = url.startsWith("http://") ||
        url.startsWith("https://") ||
        url.startsWith("content://") ||
        url.startsWith("file://")
    if (!supportedScheme) return false
    return !url.contains("{w}") && !url.contains("{h}")
}

private val MELODIC_DURATION_REGEX = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b""")

private fun resolveVideoDurationBadge(
    item: ShelfItem,
    durationByVideoId: Map<String, String>,
): String? {
    val fromItem = item.durationText?.takeIf { it.isNotBlank() }
    if (fromItem != null) return fromItem
    val fromSong = item.videoId?.let { durationByVideoId[it] }?.takeIf { it.isNotBlank() }
    if (fromSong != null) return fromSong
    return MELODIC_DURATION_REGEX.find(item.subtitle)?.value
}

private fun Song.toMelodicShelfItem(): ShelfItem = ShelfItem(
    title = title,
    subtitle = artist,
    thumbnailUrl = thumbnailUrl,
    videoId = videoId,
    browseId = albumId,
    isVideo = isVideo,
    isExplicit = isExplicit == true,
    isOfficialAudio = isOfficialAudio,
    artistId = artistId,
    isOfficialMusicVideo = isOfficialMusicVideo,
    durationText = durationText,
)

private val MELODIC_LIBRARY_EXCLUDED_BROWSE_IDS = setOf("lm", "se", "local:podcasts")
private val MELODIC_LIBRARY_EXCLUDED_TITLES = setOf(
    "liked music",
    "música que me gusta",
    "musica que me gusta",
    "tus me gusta",
    "canciones que me gustan",
    "canciones que te gustan",
    "new episodes",
    "nuevos episodios",
    "nuevas episodios",
    "episodios nuevos",
    "episodes for later",
    "episodios para más tarde",
    "episodios para mas tarde",
    "new podcasts",
    "nuevos capítulos",
    "nuevos capitulos",
    "podcasts",
    "podcast",
)

private fun ShelfItem.isExcludedFromMelodicLibrary(): Boolean {
    val cleanId = browseId?.trim()?.removePrefix("VL")?.removePrefix("vl")?.lowercase(Locale.ROOT)
    if (cleanId != null) {
        if (cleanId in MELODIC_LIBRARY_EXCLUDED_BROWSE_IDS) return true
        if (cleanId.startsWith("mpsp") || cleanId.startsWith("mppod")) return true
    }
    val lowerTitle = title.trim().lowercase(Locale.ROOT)
    if (lowerTitle in MELODIC_LIBRARY_EXCLUDED_TITLES) return true
    val lowerSubtitle = subtitle.trim().lowercase(Locale.ROOT)
    return lowerSubtitle.contains("podcast") ||
        lowerSubtitle.contains("episodio") ||
        lowerSubtitle.contains("episode")
}

private fun ShelfItem.matchesSong(song: Song?): Boolean {
    song ?: return false
    if (!videoId.isNullOrBlank() && videoId == song.videoId) return true
    return title.equals(song.title, ignoreCase = true) && subtitle.equals(song.artist, ignoreCase = true)
}

@Composable
private fun resolveTopPickText(pick: TopPick, listenerName: String?): Pair<String, String> {
    val artist = pick.artistName.orEmpty()
    return when (pick.kind) {
        TopPickKind.LATEST_RELEASE -> pick.title to pick.subtitle.ifBlank { artist }
        TopPickKind.PERSONAL_STATION -> {
            val title = listenerName?.substringBefore(' ')?.takeIf { it.isNotBlank() }
                ?.let { stringResource(Res.string.top_pick_named_station, it) }
                ?: stringResource(Res.string.top_pick_your_station)
            title to stringResource(Res.string.top_pick_personal_subtitle)
        }
        TopPickKind.MOOD -> {
            val mood = pick.mood ?: TopPickMood.FEEL_GOOD
            stringResource(mood.titleRes()) to stringResource(Res.string.melodic_featured_mix_subtitle)
        }
        TopPickKind.ARTIST_AND_SIMILAR -> {
            val title = if (artist.isNotBlank()) stringResource(Res.string.top_pick_and_similar, artist) else pick.title
            title to stringResource(Res.string.top_pick_and_similar_subtitle)
        }
        TopPickKind.FEATURED_ARTIST -> pick.title to pick.subtitle.ifBlank { stringResource(Res.string.artist_label) }
        TopPickKind.FAVORITES_MIX -> stringResource(Res.string.top_pick_favorites_mix) to
            pick.subtitle.ifBlank { stringResource(Res.string.top_pick_favorites_subtitle) }
        TopPickKind.NEW_RELEASE_MIX -> stringResource(Res.string.top_pick_new_music_mix) to
            pick.subtitle.ifBlank { stringResource(Res.string.top_pick_new_music_subtitle) }
        TopPickKind.DISCOVERY_STATION -> stringResource(Res.string.top_pick_discovery_station) to
            stringResource(Res.string.top_pick_discovery_subtitle)
        TopPickKind.EDITORIAL_PLAYLIST -> pick.title to
            pick.subtitle.ifBlank { stringResource(Res.string.melodic_featured_mix_subtitle) }
    }
}

/**
 * Standalone dark editorial Home screen for [com.music.bitchord.ui.theme.AppVisualTheme.MELODIC_DARK]
 * (Ticket #129), inspired by `docs/figma-ref/home/Home page.png` on `#121214`.
 *
 * Completely decoupled from `HomeScreen.kt` (Liquid Glass) and `ui/editorial/` (Editorial Minimal).
 */
@Composable
fun MelodicHomeScreen(
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem, String) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    signedIn: Boolean = true,
    onSignIn: (() -> Unit)? = null,
    onItemLongPress: ((ShelfItem) -> Unit)? = null,
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    topPicks: List<TopPick>? = null,
    listenerName: String? = null,
    accountAvatarUrl: String? = null,
    onOpenProfile: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    onShelfMore: ((HomeShelf) -> Unit)? = null,
    onTopPickClick: ((TopPick, String) -> Unit)? = null,
    onTopPickLongPress: ((TopPick) -> Unit)? = null,
    onMoodClick: ((TopPickMood, String) -> Unit)? = null,
    onMoodsShowAll: () -> Unit = {},
    moodGenres: List<MoodGenre> = emptyList(),
    onMoodGenreClick: ((MoodGenre) -> Unit)? = null,
    onOpenExploreMoodsGenres: (() -> Unit)? = null,
    recentHistorySongs: List<Song> = emptyList(),
    trendingItems: List<ShelfItem> = emptyList(),
    trendingLoading: Boolean = false,
    quickPicksItems: List<ShelfItem> = emptyList(),
    recommendedAlbumItems: List<ShelfItem> = emptyList(),
    latestVideoItems: List<ShelfItem> = emptyList(),
    featuredPlaylists: List<MelodicFeaturedPlaylistCard> = emptyList(),
    communityPlaylists: List<MelodicFeaturedPlaylistCard> = emptyList(),
    savedPlaylistKeys: Set<String> = emptySet(),
    onOpenFeaturedPlaylist: ((MelodicFeaturedPlaylistCard) -> Unit)? = null,
    onToggleSaveFeaturedPlaylist: ((MelodicFeaturedPlaylistCard) -> Unit)? = null,
    libraryItems: List<ShelfItem> = emptyList(),
    favoriteSongs: List<Song> = emptyList(),
    onLibraryItemClick: ((ShelfItem) -> Unit)? = null,
    onOpenLibrary: (() -> Unit)? = null,
    onPlayAll: ((List<ShelfItem>, String) -> Unit)? = null,
    editorialShelves: List<HomeShelf> = emptyList(),
    daypartShelves: List<HomeShelf> = emptyList(),
    personalizedEssentialsShelf: HomeShelf? = null,
    stationsForYou: List<TopPick>? = null,
    onStationClick: ((TopPick, String) -> Unit)? = onTopPickClick,
    playlistsForYou: List<TopPick>? = null,
    onPlaylistClick: ((TopPick, String) -> Unit)? = onTopPickClick,
    editorialEnabled: Boolean = true,
    downloadStatuses: Map<String, MelodicDownloadStatus> = emptyMap(),
) {
    val visibleShelves = remember(state) {
        (state as? UiState.Success)?.data.orEmpty()
    }

    val listenAgainSource = remember(visibleShelves) {
        visibleShelves.firstOrNull { it.isListenAgainShelf() }
            ?: visibleShelves.firstOrNull { shelf ->
                val t = shelf.title.trim().lowercase(Locale.ROOT)
                t == "recents" || t == "recientes" || t == "recently played"
            }
            ?: visibleShelves.firstOrNull { it.layout == ShelfLayout.LIST && it.items.isNotEmpty() }
    }

    val listenAgainTracks = remember(listenAgainSource, recentHistorySongs) {
        val fromShelf = listenAgainSource?.items
            .orEmpty()
            .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
        val fromHistory = recentHistorySongs
            .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
            .map { it.toMelodicShelfItem() }
        (fromShelf.ifEmpty { fromHistory })
            .distinctBy { it.videoId ?: it.browseId ?: "${it.title}:${it.subtitle}" }
            .take(5)
    }

    val newReleasesShelf = remember(visibleShelves, daypartShelves, editorialShelves) {
        val matched = visibleShelves.firstOrNull { s ->
            val t = s.title.trim().lowercase(Locale.ROOT)
            t.contains("new release") || t.contains("novedades") || t.contains("lanzamientos") ||
                t.contains("albums & singles") || t.contains("álbumes y singles") || t.contains("latest")
        } ?: daypartShelves.firstOrNull() ?: editorialShelves.firstOrNull()
        matched?.let { raw ->
            val clean = raw.items
                .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
                .deduplicatePreferExplicit()
            if (clean.isNotEmpty()) raw.copy(items = clean) else null
        }
    }

    val videosShelf = remember(visibleShelves) {
        visibleShelves.firstOrNull { s ->
            val t = s.title.trim().lowercase(Locale.ROOT)
            if (t.contains("shorts") || t == "clips") return@firstOrNull false
            s.layout == ShelfLayout.VIDEO ||
                t.contains("music video") || t.contains("vídeo") || t.contains("video")
        }?.let { raw ->
            val clean = raw.items.filter { it.isOfficialMusicVideoItem() && isValidMelodicArtwork(it.thumbnailUrl) }
            if (clean.isNotEmpty()) raw.copy(items = clean) else null
        }
    }

    val trendingOfficialPool = remember(trendingItems) {
        trendingItems
            .filter { !it.videoId.isNullOrBlank() && isValidMelodicArtwork(it.thumbnailUrl) }
            .distinctBy { it.videoId }
    }

    val quickPicksSource = remember(visibleShelves, listenAgainSource, newReleasesShelf) {
        val strictMatch = visibleShelves.firstOrNull { s ->
            if (s == listenAgainSource || s == newReleasesShelf || s.layout == ShelfLayout.VIDEO) {
                return@firstOrNull false
            }
            val t = s.title.trim().lowercase(Locale.ROOT)
            (s.layout == ShelfLayout.LIST || t.contains("song mix") || t.contains("mixes de canciones") ||
                t.contains("quick") || t.contains("picks") || t.contains("selección") ||
                t.contains("seleccion") || t.contains("start radio") || t.contains("empezar una radio") ||
                t.contains("para empezar")) &&
                s.items.count { it.isOfficialQuickPickSong() && isValidMelodicArtwork(it.thumbnailUrl) } >= 4
        }
        strictMatch ?: visibleShelves.firstOrNull { s ->
            if (s == listenAgainSource || s == newReleasesShelf || s.layout == ShelfLayout.VIDEO) {
                return@firstOrNull false
            }
            val t = s.title.trim().lowercase(Locale.ROOT)
            (s.layout == ShelfLayout.LIST || t.contains("song mix") || t.contains("mixes de canciones") ||
                t.contains("quick") || t.contains("picks") || t.contains("selección") ||
                t.contains("seleccion") || t.contains("start radio") || t.contains("empezar una radio") ||
                t.contains("para empezar")) &&
                s.items.count { it.isOfficialQuickPickSong(allowUnclassifiedFallback = true) && isValidMelodicArtwork(it.thumbnailUrl) } >= 4
        }
    }

    val quickPicksOfficialPool = remember(quickPicksItems, quickPicksSource, listenAgainTracks) {
        val listenAgainIds = listenAgainTracks.mapNotNullTo(HashSet()) { it.videoId }
        val listenAgainKeys = listenAgainTracks.map { it.videoId ?: "${it.title}:${it.subtitle}" }.toSet()
        if (quickPicksItems.isNotEmpty()) {
            quickPicksItems
                .filter { isValidMelodicArtwork(it.thumbnailUrl) }
                .filter { item ->
                    item.videoId !in listenAgainIds &&
                        (item.videoId ?: "${item.title}:${item.subtitle}") !in listenAgainKeys
                }
                .distinctBy { it.videoId ?: "${it.title}:${it.subtitle}" }
        } else {
            val base = quickPicksSource?.items
                .orEmpty()
                .filter { isValidMelodicArtwork(it.thumbnailUrl) }
                .filter { item ->
                    item.videoId !in listenAgainIds &&
                        (item.videoId ?: "${item.title}:${item.subtitle}") !in listenAgainKeys
                }
                .distinctBy { it.videoId ?: "${it.title}:${it.subtitle}" }
            val strict = base.filter { it.isOfficialQuickPickSong() }
            strict.ifEmpty { base.filter { it.isOfficialQuickPickSong(allowUnclassifiedFallback = true) } }
        }
    }

    val quickPicksTracks = remember(quickPicksOfficialPool) {
        quickPicksOfficialPool.take(28)
    }

    val trendingDisjointPool = remember(trendingOfficialPool, quickPicksTracks, listenAgainTracks) {
        val excludedIds = buildSet<String> {
            quickPicksTracks.mapNotNullTo(this) { it.videoId }
            listenAgainTracks.mapNotNullTo(this) { it.videoId }
        }
        trendingOfficialPool.filterNot { item -> item.videoId?.let(excludedIds::contains) == true }
    }

    val essentialsShelf = remember(
        visibleShelves,
        personalizedEssentialsShelf,
        editorialShelves,
        daypartShelves,
        newReleasesShelf,
        listenAgainSource,
    ) {
        val candidate = personalizedEssentialsShelf
            ?: visibleShelves.firstOrNull { s ->
                if (s == newReleasesShelf || s == listenAgainSource || s.layout == ShelfLayout.VIDEO) {
                    return@firstOrNull false
                }
                val t = s.title.trim().lowercase(Locale.ROOT)
                (t.contains("essentials") || t.contains("imprescindibles")) &&
                    s.items.any { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
            }
            ?: editorialShelves.firstOrNull { it != newReleasesShelf && it.items.any { item -> isValidMelodicArtwork(item.thumbnailUrl) } }
            ?: daypartShelves.drop(1).firstOrNull { it != newReleasesShelf && it.items.any { item -> isValidMelodicArtwork(item.thumbnailUrl) } }

        candidate?.let { raw ->
            val clean = raw.items.filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
            if (clean.isNotEmpty()) raw.copy(items = clean) else null
        }
    }

    val realRecommendedAlbums = remember(
        recommendedAlbumItems,
        visibleShelves,
        newReleasesShelf,
    ) {
        if (recommendedAlbumItems.isNotEmpty()) {
            recommendedAlbumItems
                .filter { it.isRealAlbumItem() && isValidMelodicArtwork(it.thumbnailUrl) }
                .deduplicatePreferExplicit()
                .distinctBy { it.browseId ?: "${it.title}:${it.subtitle}" }
        } else {
            val newReleaseIds = newReleasesShelf?.items?.mapNotNullTo(HashSet()) { it.browseId }.orEmpty()
            visibleShelves
                .filter { it != newReleasesShelf && it.layout != ShelfLayout.VIDEO }
                .flatMap { it.items }
                .filter { it.isRealAlbumItem() && isValidMelodicArtwork(it.thumbnailUrl) }
                .filterNot { it.browseId in newReleaseIds }
                .deduplicatePreferExplicit()
                .distinctBy { it.browseId ?: "${it.title}:${it.subtitle}" }
        }
    }

    val libraryFeedShelf = remember(visibleShelves) {
        visibleShelves.firstOrNull { shelf ->
            if (shelf.layout == ShelfLayout.VIDEO) return@firstOrNull false
            val title = shelf.title.trim().lowercase(Locale.ROOT)
            (title.contains("from your library") || title.contains("de tu biblioteca") ||
                title.contains("desde tu biblioteca") || title.contains("library") || title.contains("biblioteca")) &&
                shelf.items.any { !it.isVideo && !it.isExcludedFromMelodicLibrary() && isValidMelodicArtwork(it.thumbnailUrl) }
        }
    }
    val realLibraryItems = remember(libraryItems) {
        libraryItems
            .filter { !it.isVideo && !it.isExcludedFromMelodicLibrary() && isValidMelodicArtwork(it.thumbnailUrl) }
            .distinctBy { it.browseId ?: it.videoId ?: "${it.title}:${it.subtitle}" }
            .take(16)
    }
    val libraryItemKeys = remember(realLibraryItems) {
        realLibraryItems.mapTo(HashSet()) { it.browseId ?: it.videoId ?: "${it.title}:${it.subtitle}" }
    }
    val fromYourLibraryItems = remember(realLibraryItems, libraryFeedShelf) {
        val fallbackFeed = libraryFeedShelf?.items
            .orEmpty()
            .filter { !it.isVideo && !it.isExcludedFromMelodicLibrary() && isValidMelodicArtwork(it.thumbnailUrl) }
        (realLibraryItems.ifEmpty { fallbackFeed })
            .distinctBy { it.browseId ?: it.videoId ?: "${it.title}:${it.subtitle}" }
            .take(16)
    }
    val forgottenFavoritesShelf = remember(visibleShelves) {
        visibleShelves.firstOrNull { s ->
            if (s.layout == ShelfLayout.VIDEO) return@firstOrNull false
            val t = s.title.trim().lowercase(Locale.ROOT)
            (t.contains("forgotten") || t.contains("olvidados") || t.contains("quen thuộc")) &&
                s.items.any { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
        }
    }
    val forgottenFavorites = remember(
        forgottenFavoritesShelf,
        recentHistorySongs,
        listenAgainTracks,
        favoriteSongs,
    ) {
        val recentKeys = listenAgainTracks.map { it.videoId ?: it.browseId ?: "${it.title}:${it.subtitle}" }.toSet()
        val fromShelf = forgottenFavoritesShelf?.items
            .orEmpty()
            .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
        val olderHistory = recentHistorySongs.asReversed()
            .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
            .map { it.toMelodicShelfItem() }
            .filter { (it.videoId ?: it.browseId ?: "${it.title}:${it.subtitle}") !in recentKeys }
        val favoritesFallback = favoriteSongs
            .filter { !it.isVideo && isValidMelodicArtwork(it.thumbnailUrl) }
            .map { it.toMelodicShelfItem() }
            .filter { (it.videoId ?: it.browseId ?: "${it.title}:${it.subtitle}") !in recentKeys }
        buildList {
            addAll(fromShelf)
            addAll(olderHistory)
            if (size < 6) addAll(favoritesFallback)
        }.distinctBy { it.videoId ?: it.browseId ?: "${it.title}:${it.subtitle}" }
            .take(12)
    }
    val resolvedLatestVideos = remember(latestVideoItems, visibleShelves, videosShelf) {
        if (latestVideoItems.isNotEmpty()) {
            latestVideoItems
                .filter { it.isOfficialMusicVideoItem() && isValidMelodicArtwork(it.thumbnailUrl) }
                .distinctBy { it.videoId ?: it.title }
                .take(16)
        } else {
            val fromOtherShelves = visibleShelves
                .filter { shelf ->
                    val t = shelf.title.trim().lowercase(Locale.ROOT)
                    !t.contains("shorts") && t != "clips"
                }
                .flatMap { shelf ->
                    if (shelf.layout == ShelfLayout.VIDEO) shelf.items else shelf.items.filter { it.isOfficialMusicVideoItem() }
                }
            (videosShelf?.items.orEmpty() + fromOtherShelves)
                .filter { it.isOfficialMusicVideoItem() && isValidMelodicArtwork(it.thumbnailUrl) }
                .distinctBy { it.videoId ?: it.title }
                .take(16)
        }
    }
    val videoDurationById = remember(recentHistorySongs, favoriteSongs, currentSong) {
        buildMap {
            recentHistorySongs.forEach { song ->
                val dur = song.durationText?.takeIf { it.isNotBlank() } ?: return@forEach
                put(song.videoId, dur)
            }
            favoriteSongs.forEach { song ->
                val dur = song.durationText?.takeIf { it.isNotBlank() } ?: return@forEach
                putIfAbsent(song.videoId, dur)
            }
            currentSong?.let { song ->
                val dur = song.durationText?.takeIf { it.isNotBlank() }
                if (dur != null) put(song.videoId, dur)
            }
        }
    }

    val resolvedFeaturedPlaylists = remember(featuredPlaylists, editorialEnabled) {
        if (!editorialEnabled) emptyList()
        else featuredPlaylists
            .filter { isValidMelodicArtwork(it.artworkUrl) }
            .distinctBy { it.browseId }
            .take(5)
    }

    val resolvedCommunityPlaylists = remember(communityPlaylists, editorialEnabled) {
        if (!editorialEnabled) emptyList()
        else communityPlaylists
            .filter { isValidMelodicArtwork(it.artworkUrl) }
            .distinctBy { it.browseId }
    }

    val moodTiles = remember(moodGenres) {
        moodGenres.take(8).mapIndexed { index, genre ->
            val accent = genre.stripeColor?.let { Color(it) }
                ?: MelodicMoodStripePalette[index % MelodicMoodStripePalette.size]
            MelodicMoodTile(
                key = "genre:${genre.browseId}:${genre.params.orEmpty()}:${genre.title}",
                title = genre.title,
                stripeColor = accent,
                genre = genre,
            )
        }
    }

    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, loadingMore) {
        if (nearEnd && !loadingMore) onLoadMore?.invoke()
    }

    MelodicHomePullRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        listState = listState,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF1C1C20),
                        (180.dp / 900.dp) to MelodicBackground,
                        1.0f to MelodicBackground,
                    ),
                ),
            ),
    ) { contentModifier ->
        LazyColumn(
            state = listState,
            modifier = contentModifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        ) {
            item(key = "melodic-top-header") {
                MelodicTopHeader(
                    listenerName = listenerName,
                    avatarUrl = accountAvatarUrl,
                    onProfileClick = onOpenProfile,
                )
            }

            if (!signedIn && onSignIn != null) {
                item(key = "melodic-sign-in") {
                    SignInBanner(
                        onSignIn = onSignIn,
                        modifier = Modifier.padding(bottom = 12.dp),
                        motion = false,
                    )
                }
            }

            when (state) {
                is UiState.Loading -> {
                    item(key = "melodic-loading-skeleton") {
                        MelodicLoadingSkeleton()
                    }
                }
                is UiState.Error -> {
                    item(key = "melodic-error") {
                        MessageState(
                            message = state.message,
                            actionLabel = stringResource(Res.string.retry),
                            onAction = onRetry,
                        )
                    }
                }
                is UiState.Success -> {
                    if (listenAgainTracks.isNotEmpty()) {
                        item(key = "melodic-listen-again", contentType = "melodic_track_list") {
                            val sectionTitle = listenAgainSource?.title?.takeIf { it.isNotBlank() }
                                ?: stringResource(Res.string.shelf_listen_again)
                            MelodicTrackListSection(
                                title = sectionTitle,
                                tracks = listenAgainTracks,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                onMoreClick = onOpenHistory ?: listenAgainSource?.let { shelf ->
                                    onShelfMore?.let { cb -> { cb(shelf) } }
                                },
                                onTrackClick = { item -> onItemClick(item, sectionTitle) },
                                onTrackLongPress = onItemLongPress,
                                downloadStatuses = downloadStatuses,
                            )
                        }
                    }

                    if (newReleasesShelf != null && newReleasesShelf.items.isNotEmpty()) {
                        item(key = "melodic-new-releases", contentType = "melodic_square_carousel") {
                            val sectionTitle = stringResource(Res.string.melodic_new_releases)
                            MelodicSquareCarouselSection(
                                sectionKey = "melodic_new_releases",
                                title = sectionTitle,
                                items = newReleasesShelf.items.take(10),
                                onMoreClick = onShelfMore?.let { cb ->
                                    { cb(newReleasesShelf.copy(title = sectionTitle)) }
                                },
                                onItemClick = { item -> onItemClick(item, newReleasesShelf.title) },
                                onItemLongPress = onItemLongPress,
                            )
                        }
                    }

                    item(key = "melodic-trending", contentType = "melodic_trending_list") {
                        val sectionTitle = stringResource(Res.string.melodic_trending_songs)
                        MelodicTrendingSongsSection(
                            title = sectionTitle,
                            items = trendingDisjointPool.take(40),
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            loading = trendingLoading,
                            onMoreClick = onShelfMore?.let { cb ->
                                {
                                    cb(
                                        HomeShelf(
                                            title = sectionTitle,
                                            items = trendingDisjointPool,
                                            layout = ShelfLayout.CARDS,
                                        ),
                                    )
                                }
                            },
                            onItemClick = { item -> onItemClick(item, sectionTitle) },
                            onItemLongPress = onItemLongPress,
                        )
                    }

                    if (resolvedFeaturedPlaylists.isNotEmpty()) {
                        item(key = "melodic-featured-cards", contentType = "melodic_featured_carousel") {
                            val rowState = rememberHomePersistentRowState("melodic_featured_cards")
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(26.dp))
                                LazyRow(
                                    state = rowState,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(resolvedFeaturedPlaylists, key = { "featured:${it.browseId}" }) { card ->
                                        val isSaved = isFeaturedPlaylistSaved(card.browseId, savedPlaylistKeys)
                                        val cardItem = card.toActionShelfItem()
                                        MelodicAmbientFeaturedCard(
                                            card = card,
                                            downloadStatuses = downloadStatuses,
                                            isSaved = isSaved,
                                            currentSong = currentSong,
                                            isPlaying = isPlaying,
                                            onCardClick = {
                                                if (onOpenFeaturedPlaylist != null) {
                                                    onOpenFeaturedPlaylist(card)
                                                } else {
                                                    onItemClick(cardItem, card.title)
                                                }
                                            },
                                            onPlayClick = {
                                                val firstTrack = card.tracks.firstOrNull()
                                                if (firstTrack != null) {
                                                    onItemClick(firstTrack, card.title)
                                                } else if (onOpenFeaturedPlaylist != null) {
                                                    onOpenFeaturedPlaylist(card)
                                                } else {
                                                    onItemClick(cardItem, card.title)
                                                }
                                            },
                                            onSaveClick = onToggleSaveFeaturedPlaylist?.let { cb -> { cb(card) } },
                                            onCardMoreClick = {
                                                if (onItemLongPress != null) onItemLongPress.invoke(cardItem)
                                                else onOpenFeaturedPlaylist?.invoke(card)
                                            },
                                            onTrackClick = { track -> onItemClick(track, card.title) },
                                            onTrackLongPress = onItemLongPress,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (quickPicksTracks.isNotEmpty()) {
                        item(key = "melodic-song-mixes", contentType = "melodic_song_mixes_grid") {
                            val sectionTitle = stringResource(Res.string.shelf_song_mixes)
                            val playAllLabel = stringResource(Res.string.melodic_play_all)
                            MelodicSongMixesSection(
                                title = sectionTitle,
                                actionLabel = playAllLabel,
                                tracks = quickPicksTracks,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                onPlayAllClick = {
                                    if (onPlayAll != null) {
                                        onPlayAll(quickPicksTracks, sectionTitle)
                                    } else {
                                        onItemClick(quickPicksTracks.first(), sectionTitle)
                                    }
                                },
                                onTrackClick = { item -> onItemClick(item, quickPicksSource?.title ?: sectionTitle) },
                                onTrackLongPress = onItemLongPress,
                                downloadStatuses = downloadStatuses,
                            )
                        }
                    }

                    if (essentialsShelf != null && essentialsShelf.items.isNotEmpty()) {
                        item(key = "melodic-essentials", contentType = "melodic_square_carousel") {
                            val sectionTitle = stringResource(Res.string.shelf_essentials)
                            MelodicSquareCarouselSection(
                                sectionKey = "melodic_essentials",
                                title = sectionTitle,
                                items = essentialsShelf.items,
                                onMoreClick = onShelfMore?.let { cb ->
                                    { cb(essentialsShelf.copy(title = sectionTitle)) }
                                },
                                onItemClick = { item -> onItemClick(item, essentialsShelf.title.ifBlank { sectionTitle }) },
                                onItemLongPress = onItemLongPress,
                            )
                        }
                    }

                    if (realRecommendedAlbums.isNotEmpty()) {
                        item(key = "melodic-recommended-albums", contentType = "melodic_square_carousel") {
                            val sectionTitle = stringResource(Res.string.melodic_recommended_albums)
                            MelodicSquareCarouselSection(
                                sectionKey = "melodic_recommended_albums",
                                title = sectionTitle,
                                items = realRecommendedAlbums.take(12),
                                onMoreClick = onShelfMore?.let { cb ->
                                    {
                                        cb(
                                            HomeShelf(
                                                title = sectionTitle,
                                                items = realRecommendedAlbums,
                                                layout = ShelfLayout.CARDS,
                                            ),
                                        )
                                    }
                                },
                                onItemClick = { item -> onItemClick(item, sectionTitle) },
                                onItemLongPress = onItemLongPress,
                            )
                        }
                    }

                    if (fromYourLibraryItems.isNotEmpty()) {
                        item(key = "melodic-from-library", contentType = "melodic_library_grid") {
                            val sectionTitle = stringResource(Res.string.melodic_from_your_library)
                            MelodicLibraryGridSection(
                                sectionKey = "melodic_from_library",
                                title = sectionTitle,
                                items = fromYourLibraryItems,
                                onMoreClick = onOpenLibrary ?: libraryFeedShelf?.let { shelf ->
                                    onShelfMore?.let { cb -> { cb(shelf) } }
                                },
                                onItemClick = { item ->
                                    val key = item.browseId ?: item.videoId ?: "${item.title}:${item.subtitle}"
                                    if (key in libraryItemKeys && onLibraryItemClick != null) {
                                        onLibraryItemClick(item)
                                    } else {
                                        onItemClick(item, libraryFeedShelf?.title?.ifBlank { sectionTitle } ?: sectionTitle)
                                    }
                                },
                                onItemLongPress = onItemLongPress,
                            )
                        }
                    }

                    if (forgottenFavorites.isNotEmpty()) {
                        item(key = "melodic-forgotten-favorites", contentType = "melodic_forgotten_favorites") {
                            val sectionTitle = stringResource(Res.string.melodic_forgotten_favorites)
                            MelodicSquareCarouselSection(
                                sectionKey = "melodic_forgotten_favorites",
                                title = sectionTitle,
                                items = forgottenFavorites,
                                onMoreClick = forgottenFavoritesShelf?.let { shelf ->
                                    onShelfMore?.let { cb -> { cb(shelf) } }
                                } ?: onOpenHistory,
                                onItemClick = { item ->
                                    onItemClick(item, forgottenFavoritesShelf?.title?.ifBlank { sectionTitle } ?: sectionTitle)
                                },
                                onItemLongPress = onItemLongPress,
                                cardSize = 148.dp,
                                cornerSize = 12.dp,
                            )
                        }
                    }

                    if (resolvedCommunityPlaylists.isNotEmpty()) {
                        item(key = "melodic-community-playlists", contentType = "melodic_community_carousel") {
                            val sectionTitle = stringResource(Res.string.shelf_from_the_community)
                            val rowState = rememberHomePersistentRowState("melodic_community_playlists")
                            Column(modifier = Modifier.fillMaxWidth()) {
                                MelodicSectionHeader(title = sectionTitle)
                                LazyRow(
                                    state = rowState,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(resolvedCommunityPlaylists, key = { "community:${it.browseId}" }) { card ->
                                        val isSaved = isFeaturedPlaylistSaved(card.browseId, savedPlaylistKeys)
                                        val cardItem = card.toActionShelfItem()
                                        MelodicAmbientFeaturedCard(
                                            card = card,
                                            downloadStatuses = downloadStatuses,
                                            isSaved = isSaved,
                                            currentSong = currentSong,
                                            isPlaying = isPlaying,
                                            onCardClick = {
                                                if (onOpenFeaturedPlaylist != null) {
                                                    onOpenFeaturedPlaylist(card)
                                                } else {
                                                    onItemClick(cardItem, sectionTitle)
                                                }
                                            },
                                            onPlayClick = {
                                                val firstTrack = card.tracks.firstOrNull()
                                                if (firstTrack != null) {
                                                    onItemClick(firstTrack, card.title)
                                                } else if (onOpenFeaturedPlaylist != null) {
                                                    onOpenFeaturedPlaylist(card)
                                                } else {
                                                    onItemClick(cardItem, sectionTitle)
                                                }
                                            },
                                            onSaveClick = onToggleSaveFeaturedPlaylist?.let { cb -> { cb(card) } },
                                            onCardMoreClick = {
                                                if (onItemLongPress != null) onItemLongPress.invoke(cardItem)
                                                else onOpenFeaturedPlaylist?.invoke(card)
                                            },
                                            onTrackClick = { track -> onItemClick(track, card.title) },
                                            onTrackLongPress = onItemLongPress,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (resolvedLatestVideos.isNotEmpty()) {
                        item(key = "melodic-latest-videos", contentType = "melodic_latest_videos") {
                            val sectionTitle = stringResource(Res.string.melodic_latest_videos)
                            MelodicLatestVideosSection(
                                sectionKey = "melodic_latest_videos",
                                title = sectionTitle,
                                items = resolvedLatestVideos,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                durationByVideoId = videoDurationById,
                                onMoreClick = onShelfMore?.let { cb ->
                                    {
                                        cb(
                                            (videosShelf ?: HomeShelf(
                                                title = sectionTitle,
                                                items = resolvedLatestVideos,
                                                layout = ShelfLayout.VIDEO,
                                            )).copy(
                                                title = sectionTitle,
                                                items = resolvedLatestVideos,
                                                layout = ShelfLayout.VIDEO,
                                            ),
                                        )
                                    }
                                },
                                onItemClick = { item ->
                                    onItemClick(item, videosShelf?.title?.ifBlank { sectionTitle } ?: sectionTitle)
                                },
                                onItemLongPress = onItemLongPress,
                            )
                        }
                    }

                    if (moodTiles.isNotEmpty()) {
                        item(key = "melodic-moods-genres", contentType = "melodic_moods_grid") {
                            MelodicMoodsGenresSection(
                                title = stringResource(Res.string.melodic_moods_and_genres),
                                tiles = moodTiles,
                                onMoreClick = onOpenExploreMoodsGenres ?: onMoodsShowAll,
                                onTileClick = { tile ->
                                    when {
                                        tile.genre != null -> onMoodGenreClick?.invoke(tile.genre)
                                        tile.mood != null -> onMoodClick?.invoke(tile.mood, tile.title)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicHomePullRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val pullToRefreshEnabled = LocalPullToRefreshEnabled.current
    val scope = rememberCoroutineScope()
    val pullDistancePx = remember { mutableFloatStateOf(0f) }
    val settlingOffset = remember { Animatable(0f) }
    val refreshWasRunning = remember { mutableStateOf(false) }
    val triggerPx = with(density) { 72.dp.toPx() }
    val maximumPullPx = triggerPx * 1.35f
    val holdOffsetPx = with(density) { 68.dp.toPx() }
    val dragResistance = 0.52f

    LaunchedEffect(refreshing) {
        if (refreshing) {
            refreshWasRunning.value = true
        } else if (refreshWasRunning.value) {
            refreshWasRunning.value = false
            pullDistancePx.floatValue = 0f
            settlingOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
            )
        }
    }

    val connection = remember(listState, refreshing, pullToRefreshEnabled, onRefresh, triggerPx, maximumPullPx, holdOffsetPx) {
        object : NestedScrollConnection {
            private fun atTop() = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0

            private fun pullBy(deltaY: Float) {
                pullDistancePx.floatValue =
                    (pullDistancePx.floatValue + deltaY * dragResistance).coerceIn(0f, maximumPullPx)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!pullToRefreshEnabled) return Offset.Zero
                if (refreshing) return Offset(0f, available.y)
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f && atTop()) {
                    pullBy(available.y)
                    return Offset(0f, available.y)
                }
                if (available.y < 0f && pullDistancePx.floatValue > 0f) {
                    val consumedY = -minOf(-available.y, pullDistancePx.floatValue / dragResistance)
                    pullBy(consumedY)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (pullToRefreshEnabled && !refreshing && source == NestedScrollSource.UserInput && available.y > 0f && atTop()) {
                    pullBy(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!pullToRefreshEnabled) return Velocity.Zero
                val releasedPull = pullDistancePx.floatValue
                if (releasedPull <= 0f) return Velocity.Zero
                scope.launch {
                    settlingOffset.snapTo(releasedPull)
                    pullDistancePx.floatValue = 0f
                    if (releasedPull >= triggerPx && !refreshing) {
                        settlingOffset.animateTo(
                            targetValue = holdOffsetPx,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                        )
                    } else {
                        settlingOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                        )
                    }
                }
                if (releasedPull >= triggerPx && !refreshing) onRefresh()
                return Velocity(0f, available.y)
            }
        }
    }

    Box(
        modifier.fillMaxSize().nestedScroll(connection),
    ) {
        content(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = maxOf(pullDistancePx.floatValue, settlingOffset.value)
            },
        )
        MelodicHomePullIndicator(
            pullDistancePx = { pullDistancePx.floatValue },
            settlingOffsetPx = { settlingOffset.value },
            triggerPx = triggerPx,
            density = density,
        )
    }
}

@Composable
private fun BoxScope.MelodicHomePullIndicator(
    pullDistancePx: () -> Float,
    settlingOffsetPx: () -> Float,
    triggerPx: Float,
    density: androidx.compose.ui.unit.Density,
) {
    val visibleOffsetPx = maxOf(pullDistancePx(), settlingOffsetPx())
    if (visibleOffsetPx < with(density) { 12.dp.toPx() }) return
    val progress = (visibleOffsetPx / triggerPx).coerceIn(0f, 1f)
    val yOffset = with(density) { visibleOffsetPx.toDp() / 2f - 5.dp }
    Box(
        Modifier.align(Alignment.TopCenter)
            .offset(y = yOffset)
            .graphicsLayer { alpha = progress },
        contentAlignment = Alignment.Center,
    ) {
        ThreeDotsLoadingIndicator()
    }
}

@Composable
fun MelodicTopHeader(
    listenerName: String?,
    avatarUrl: String?,
    onProfileClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(stableStatusBarInsets())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(width = 1.dp, color = Color.White.copy(alpha = 0.20f), shape = CircleShape)
                .then(
                    if (onProfileClick != null) {
                        Modifier.clickable(
                            onClickLabel = stringResource(Res.string.melodic_open_profile),
                            onClick = onProfileClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isValidMelodicArtwork(avatarUrl)) {
                AsyncImage(
                    model = avatarUrl.artworkAt(ROW_ART_PX),
                    contentDescription = stringResource(Res.string.melodic_open_profile),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(Res.string.melodic_open_profile),
                    tint = Color(0xFF121214),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        val greetingRes = remember {
            when (java.time.LocalTime.now().hour) {
                in 5..11 -> Res.string.melodic_greeting_morning
                in 12..18 -> Res.string.melodic_greeting_afternoon
                else -> Res.string.melodic_greeting_evening
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(greetingRes),
                style = melodicTextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp,
                ),
                color = MelodicTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listenerName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.melodic_guest_name),
                style = melodicTextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 18.sp,
                ),
                color = MelodicTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Image(
            painter = painterResource(Res.drawable.ic_logo),
            contentDescription = null,
            modifier = Modifier.size(width = 30.dp, height = 21.dp).graphicsLayer { alpha = 0.85f },
        )
    }
}

@Composable
private fun MelodicSectionHeader(
    title: String,
    onMoreClick: (() -> Unit)? = null,
    actionLabel: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = melodicTextStyle(
                fontSize = MelodicScale.sectionTitleSize,
                fontWeight = FontWeight.Bold,
                lineHeight = 26.sp,
            ),
            color = MelodicTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        if (onMoreClick != null) {
            MelodicSectionMorePill(
                label = actionLabel ?: stringResource(Res.string.more),
                onClick = onMoreClick,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicTrackListSection(
    title: String,
    tracks: List<ShelfItem>,
    currentSong: Song?,
    isPlaying: Boolean,
    onMoreClick: (() -> Unit)?,
    onTrackClick: (ShelfItem) -> Unit,
    onTrackLongPress: ((ShelfItem) -> Unit)?,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            tracks.forEach { item ->
                val isCurrent = item.matchesSong(currentSong)
                val swipeSong = item.videoId?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = item.subtitle.orEmpty(),
                        thumbnailUrl = item.thumbnailUrl,
                        isExplicit = item.isExplicit,
                    )
                }
                if (swipeSong != null) {
                    com.music.bitchord.ui.components.SwipeToQueueBox(
                        onSwipeToQueue = {},
                        song = swipeSong,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MelodicCompactTrackRow(
                            item = item,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            onClick = { onTrackClick(item) },
                            onLongPress = onTrackLongPress?.let { cb -> { cb(item) } },
                            downloadStatuses = downloadStatuses,
                            modifier = Modifier.fillMaxWidth().background(MelodicBackground),
                        )
                    }
                } else {
                    MelodicCompactTrackRow(
                        item = item,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && isPlaying,
                        onClick = { onTrackClick(item) },
                        onLongPress = onTrackLongPress?.let { cb -> { cb(item) } },
                        downloadStatuses = downloadStatuses,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSongMixesSection(
    title: String,
    actionLabel: String,
    tracks: List<ShelfItem>,
    currentSong: Song?,
    isPlaying: Boolean,
    onPlayAllClick: () -> Unit,
    onTrackClick: (ShelfItem) -> Unit,
    onTrackLongPress: ((ShelfItem) -> Unit)?,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(
            title = title,
            onMoreClick = onPlayAllClick,
            actionLabel = actionLabel,
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnWidth = (maxWidth * 0.88f).coerceAtLeast(240.dp)
            LazyHorizontalGrid(
                rows = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = tracks,
                    key = { it.videoId ?: "${it.title}:${it.subtitle}" },
                ) { item ->
                    val isCurrent = item.matchesSong(currentSong)
                    MelodicSongMixRow(
                        item = item,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && isPlaying,
                        onClick = { onTrackClick(item) },
                        onLongPress = onTrackLongPress?.let { cb -> { cb(item) } },
                        modifier = Modifier.width(columnWidth),
                        downloadStatuses = downloadStatuses,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSongMixRow(
    item: ShelfItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    Row(
        modifier = modifier
            .height(MelodicScale.trackRowHeight)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(MelodicScale.trackArtworkSize)
                .clip(MelodicScale.trackArtworkShape)
                .background(MelodicSurface),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(ROW_ART_PX),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchPlayingBars()
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = melodicTextStyle(
                    fontSize = MelodicScale.songTitleSize,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = MelodicScale.songTitleLineHeight,
                ),
                color = MelodicTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val downloadStatus = item.videoId?.let { downloadStatuses[it] } ?: MelodicDownloadStatus.NONE
            if (item.subtitle.isNotBlank() || item.isExplicit || downloadStatus != MelodicDownloadStatus.NONE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MelodicTrackStatusBadge(downloadStatus)
                    if (item.isExplicit) MelodicExplicitBadge()
                    Text(
                    text = item.subtitle,
                    style = melodicTextStyle(
                        fontSize = MelodicScale.songSubtitleSize,
                        fontWeight = FontWeight.Normal,
                        lineHeight = MelodicScale.songSubtitleLineHeight,
                    ),
                    color = MelodicScale.songSubtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (onLongPress != null) {
            IconButton(
                onClick = onLongPress,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.melodic_more_options),
                    tint = MelodicTextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicCompactTrackRow(
    item: ShelfItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    artSize: Dp = MelodicScale.trackArtworkSize,
    modifier: Modifier = Modifier,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            )
            .padding(vertical = MelodicScale.trackRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(artSize)
                .clip(MelodicScale.trackArtworkShape)
                .background(MelodicSurface),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(if (artSize > 56.dp) CARD_ART_PX else ROW_ART_PX),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchPlayingBars()
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = melodicTextStyle(
                    fontSize = MelodicScale.songTitleSize,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = MelodicScale.songTitleLineHeight,
                ),
                color = MelodicTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val downloadStatus = item.videoId?.let { downloadStatuses[it] } ?: MelodicDownloadStatus.NONE
            if (item.subtitle.isNotBlank() || item.isExplicit || downloadStatus != MelodicDownloadStatus.NONE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MelodicTrackStatusBadge(downloadStatus)
                    if (item.isExplicit) MelodicExplicitBadge()
                    Text(
                    text = item.subtitle,
                    style = melodicTextStyle(
                        fontSize = MelodicScale.songSubtitleSize,
                        fontWeight = FontWeight.Normal,
                        lineHeight = MelodicScale.songSubtitleLineHeight,
                    ),
                    color = MelodicScale.songSubtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (onLongPress != null) {
            IconButton(
                onClick = onLongPress,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.melodic_more_options),
                    tint = MelodicTextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicSquareCarouselSection(
    sectionKey: String,
    title: String,
    items: List<ShelfItem>,
    onMoreClick: (() -> Unit)?,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
    cardSize: Dp = 172.dp,
    cornerSize: Dp = 14.dp,
) {
    val rowState = rememberHomePersistentRowState(sectionKey)
    val cardShape = RoundedCornerShape(cornerSize)
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = items,
                key = { item -> "${sectionKey}:${item.browseId ?: item.videoId ?: item.title}:${item.subtitle}" },
            ) { item ->
                Column(
                    modifier = Modifier
                        .width(cardSize)
                        .clip(cardShape)
                        .combinedClickable(
                            onClick = { onItemClick(item) },
                            onLongClick = onItemLongPress?.let { cb -> { cb(item) } },
                        ),
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(cardSize)
                            .clip(cardShape)
                            .background(MelodicSurface),
                    )
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = item.title,
                        style = melodicTextStyle(
                            fontSize = MelodicScale.cardTitleSize,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp,
                        ),
                        color = MelodicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    if (item.subtitle.isNotBlank() || item.isExplicit) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            if (item.isExplicit) MelodicExplicitBadge()
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = melodicTextStyle(
                                        fontSize = MelodicScale.cardSubtitleSize,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 18.sp,
                                    ),
                                    color = MelodicTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicLibraryGridSection(
    sectionKey: String,
    title: String,
    items: List<ShelfItem>,
    onMoreClick: (() -> Unit)?,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
) {
    val rowState = rememberHomePersistentRowState(sectionKey)
    val columns = remember(items) { items.chunked(2) }
    val cardShape = RoundedCornerShape(12.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = columns,
                key = { col ->
                    val first = col.first()
                    "${sectionKey}:${first.browseId ?: first.videoId ?: first.title}:${first.subtitle}"
                },
            ) { pair ->
                Column(
                    modifier = Modifier.width(118.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    pair.forEach { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .combinedClickable(
                                    onClick = { onItemClick(item) },
                                    onLongClick = onItemLongPress?.let { cb -> { cb(item) } },
                                ),
                        ) {
                            AsyncImage(
                                model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(118.dp)
                                    .clip(cardShape)
                                    .background(MelodicSurface),
                            )
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = item.title,
                                style = melodicTextStyle(
                                    fontSize = MelodicScale.cardTitleSize,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 18.sp,
                                ),
                                color = MelodicTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = melodicTextStyle(
                                        fontSize = MelodicScale.cardSubtitleSize,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 16.sp,
                                    ),
                                    color = MelodicTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicLatestVideosSection(
    sectionKey: String,
    title: String,
    items: List<ShelfItem>,
    currentSong: Song?,
    isPlaying: Boolean,
    durationByVideoId: Map<String, String>,
    onMoreClick: (() -> Unit)?,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
) {
    val rowState = rememberHomePersistentRowState(sectionKey)
    val context = LocalPlatformContext.current
    val cardShape = RoundedCornerShape(14.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = items,
                key = { item -> "${sectionKey}:${item.videoId ?: item.browseId ?: item.title}:${item.subtitle}" },
            ) { item ->
                val isCurrent = item.matchesSong(currentSong)
                val durationLabel = remember(item, durationByVideoId) {
                    resolveVideoDurationBadge(item, durationByVideoId)
                }
                val videoImageRequest = remember(item.thumbnailUrl, context) {
                    item.thumbnailUrl?.let { url ->
                        ImageRequest.Builder(context)
                            .data(url)
                            .memoryCacheKey(url)
                            .diskCacheKey(url)
                            .build()
                    }
                }
                Column(
                    modifier = Modifier
                        .width(244.dp)
                        .clip(cardShape)
                        .combinedClickable(
                            onClick = { onItemClick(item) },
                            onLongClick = onItemLongPress?.let { cb -> { cb(item) } },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .width(244.dp)
                            .height(138.dp)
                            .clip(cardShape)
                            .background(MelodicSurface),
                    ) {
                        AsyncImage(
                            model = videoImageRequest ?: item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .border(width = 0.8.dp, color = Color.White.copy(alpha = 0.22f), shape = CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MelodicNowPlayingIcons.Play,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (isCurrent && isPlaying) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                SearchPlayingBars()
                            }
                        }
                        if (!durationLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = durationLabel,
                                    style = melodicTextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 14.sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = item.title,
                        style = melodicTextStyle(
                            fontSize = MelodicScale.cardTitleSize,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp,
                        ),
                        color = MelodicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    if (item.subtitle.isNotBlank() || item.isExplicit) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            if (item.isExplicit) MelodicExplicitBadge()
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = melodicTextStyle(
                                        fontSize = MelodicScale.cardSubtitleSize,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 18.sp,
                                    ),
                                    color = MelodicTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicTrendingSongsSection(
    title: String,
    items: List<ShelfItem>,
    currentSong: Song?,
    isPlaying: Boolean,
    loading: Boolean,
    onMoreClick: (() -> Unit)?,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        if (items.isEmpty() && loading) {
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().height(392.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(8) {
                    Column(modifier = Modifier.width(132.dp)) {
                        Box(
                            modifier = Modifier
                                .size(132.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.09f)),
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = 0.09f)),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = 0.07f)),
                        )
                    }
                }
            }
        } else {
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().height(392.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items.take(12), key = { it.videoId ?: it.browseId ?: it.title }) { item ->
                    val current = item.matchesSong(currentSong)
                    Column(
                        modifier = Modifier
                            .width(132.dp)
                            .combinedClickable(
                                onClick = { onItemClick(item) },
                                onLongClick = onItemLongPress?.let { cb -> { cb(item) } },
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(132.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (item.isExplicit) MelodicExplicitBadge()
                            Text(
                                text = item.subtitle.ifBlank { "Canción" },
                                color = Color(0xFF9E9EA4),
                                fontSize = MelodicScale.songSubtitleSize,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicAmbientFeaturedCard(
    card: MelodicFeaturedPlaylistCard,
    downloadStatuses: Map<String, MelodicDownloadStatus>,
    isSaved: Boolean,
    currentSong: Song?,
    isPlaying: Boolean,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSaveClick: (() -> Unit)?,
    onCardMoreClick: () -> Unit,
    onTrackClick: (ShelfItem) -> Unit,
    onTrackLongPress: ((ShelfItem) -> Unit)?,
) {
    val palette = rememberArtworkPalette(
        imageUrl = card.artworkUrl,
        dark = true,
        artPx = CARD_ART_PX,
    )
    val topColor = lerp(Color(0xFF1B1D22), palette.accent, 0.28f)
    val midColor = lerp(Color(0xFF16171B), palette.wash, 0.45f)
    val bottomColor = Color(0xFF17181C)
    val cardShape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .width(328.dp)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(topColor, midColor, bottomColor),
                ),
            )
            .border(width = 0.8.dp, color = Color.White.copy(alpha = 0.09f), shape = cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onCardClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = card.artworkUrl.artworkAt(CARD_ART_PX),
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MelodicSurfaceElevated),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = card.title,
                    style = melodicTextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 23.sp,
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.subtitle.isNotBlank()) {
                    Text(
                        text = card.subtitle,
                        style = melodicTextStyle(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 18.sp,
                        ),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val previewTracks = card.tracks.take(5)
            if (previewTracks.isEmpty()) {
                repeat(5) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MelodicScale.trackRowHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(MelodicScale.trackArtworkSize)
                                .clip(MelodicScale.trackArtworkShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.09f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.06f)),
                            )
                        }
                    }
                }
            } else {
                previewTracks.forEach { track ->
                    val isCurrent = track.matchesSong(currentSong)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = MelodicScale.trackRowVerticalPadding)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { onTrackClick(track) },
                                onLongClick = onTrackLongPress?.let { cb -> { cb(track) } },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(MelodicScale.trackArtworkSize)
                                .clip(MelodicScale.trackArtworkShape)
                                .background(MelodicSurfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = track.thumbnailUrl.artworkAt(ROW_ART_PX),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isCurrent && isPlaying) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SearchPlayingBars()
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp, end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = track.title,
                                style = melodicTextStyle(
                                    fontSize = MelodicScale.songTitleSize,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                    lineHeight = 20.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val downloadStatus = track.videoId?.let { downloadStatuses[it] } ?: MelodicDownloadStatus.NONE
                            if (track.subtitle.isNotBlank() || track.isExplicit || downloadStatus != MelodicDownloadStatus.NONE) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    MelodicTrackStatusBadge(downloadStatus)
                                    if (track.isExplicit) MelodicExplicitBadge()
                                    if (track.subtitle.isNotBlank()) {
                                        Text(
                                            text = track.subtitle,
                                            style = melodicTextStyle(
                                                fontSize = MelodicScale.songSubtitleSize,
                                                fontWeight = FontWeight.Normal,
                                                lineHeight = MelodicScale.songSubtitleLineHeight,
                                            ),
                                            color = MelodicScale.songSubtitleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (onTrackLongPress != null) {
                            IconButton(
                                onClick = { onTrackLongPress(track) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(Res.string.melodic_more_options),
                                    tint = Color.White.copy(alpha = 0.70f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                if (previewTracks.size < 5) {
                    repeat(5 - previewTracks.size) {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(width = 1.dp, color = Color.White.copy(alpha = 0.22f), shape = CircleShape)
                        .clickable(onClick = onPlayClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MelodicNowPlayingIcons.Play,
                        contentDescription = stringResource(Res.string.play),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }

                if (onSaveClick != null) {
                    val accentColor = MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSaved) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSaved) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.18f),
                                shape = CircleShape,
                            )
                            .clickable(onClick = onSaveClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isSaved) MelodicHomeHeartFilled else MelodicHomeHeartOutline,
                            contentDescription = stringResource(
                                if (isSaved) Res.string.melodic_saved_in_library else Res.string.melodic_save_to_library,
                            ),
                            tint = if (isSaved) accentColor else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = onCardMoreClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.melodic_more_options),
                    tint = Color.White.copy(alpha = 0.74f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicMoodsGenresSection(
    title: String,
    tiles: List<MelodicMoodTile>,
    onMoreClick: (() -> Unit)?,
    onTileClick: (MelodicMoodTile) -> Unit,
) {
    val rows = remember(tiles) { tiles.chunked(2) }
    val tileShape = RoundedCornerShape(10.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        MelodicSectionHeader(title = title, onMoreClick = onMoreClick)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { tile ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(tileShape)
                                .background(MelodicSurface)
                                .clickable { onTileClick(tile) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(tile.stripeColor),
                            )
                            Text(
                                text = tile.title,
                                style = melodicTextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 20.sp,
                                ),
                                color = MelodicTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MelodicSurface),
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(5) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MelodicSurface),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MelodicSurface),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MelodicSurfaceElevated),
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MelodicSurface),
                )
            }
        }
    }
}
