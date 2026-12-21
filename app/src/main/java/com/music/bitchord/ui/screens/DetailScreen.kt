package com.music.bitchord.ui.screens

import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.components.InfoAlert
import com.music.bitchord.ui.components.LiquidGlassDialog
import com.music.bitchord.ui.components.LiquidGlassDialogButton
import com.music.bitchord.ui.components.LiquidGlassDialogDivider
import com.music.bitchord.data.CoverPalette
import com.music.bitchord.data.PlaylistCoverEngine
import com.music.bitchord.data.PlaylistCoverStore
import com.music.bitchord.data.fluidAnimationSpeed
import com.music.bitchord.data.toFluidColors
import com.music.bitchord.ui.components.OrganicFluidBackground
import com.music.bitchord.ui.components.Replay26AnimatedArtwork
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import com.music.bitchord.ui.components.replayYearFromPlaylistId
import com.music.bitchord.data.canvas.PlaylistMotionStore
import dev.chrisbanes.haze.HazeState
import com.music.bitchord.ui.components.rememberCoverTap
import com.music.bitchord.ui.components.secondaryExitFade
import com.music.bitchord.ui.components.trackArtSize
import com.music.bitchord.ui.components.enterReveal
import android.os.Build
import com.music.bitchord.R

import com.soundchord.features.editorial.data.AlbumRelatedRepository
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import com.music.bitchord.ui.components.GLASS_JELLY_PRESS_WIDE
import com.music.bitchord.ui.components.glassJelly
import com.music.bitchord.ui.components.liquidGlassRim
import com.music.bitchord.ui.components.continuous
import com.music.bitchord.ui.components.FadingText
import com.music.bitchord.ui.components.longPressMenuClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.ui.components.SwipeToQueueBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.transformations
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.matchesSearch
import com.music.bitchord.data.sortedForLibrary
import com.music.bitchord.data.useTrackTags
import com.music.bitchord.ui.components.CoverPlaceholder
import com.music.bitchord.data.canvas.AppleArtistArt
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.appleCatalogue
import com.music.bitchord.data.canvas.ArtistSignature
import com.music.bitchord.data.canvas.ArtistSignatureRepository
import com.music.bitchord.data.canvas.SignatureInkTransformation
import com.music.bitchord.data.canvas.keyColors
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.SubscriptionState
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.playingRowMatcher
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.ui.melodic.MelodicShareLinkSheet
import com.music.bitchord.ui.melodic.MelodicDownloadActionButton
import com.music.bitchord.ui.melodic.MelodicTrackDownloadBadge
import com.music.bitchord.ui.melodic.MelodicDownloadStatus
import com.music.bitchord.ui.melodic.melodicDownloadStatus
import com.music.bitchord.download.DownloadState
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.DownloadedBadge
import com.music.bitchord.ui.components.ExplicitSongTitle
import com.music.bitchord.ui.melodic.MelodicExplicitBadge
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.NUMBERED_ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.RowMoreButton
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.libraryGrid
import com.music.bitchord.ui.components.OpticalLensPreset
import com.music.bitchord.ui.components.lightweightLiquidGlass
import com.music.bitchord.ui.components.liquidGlassControlSurface
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.detailSkeleton
import com.music.bitchord.ui.components.topBarContentPadding
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.player.CanvasContentMode
import com.music.bitchord.ui.melodic.MelodicScale
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.ArtworkPalette
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.utils.PullDownOverscrollEffect
import com.music.bitchord.ui.utils.rememberIosOverscrollEffect
import kotlin.math.roundToInt
import java.util.Locale

private const val MAX_ARTIST_SONGS = 20
private const val SONGS_PER_COLUMN = 4
private const val ARTIST_ROW_MAX_ITEMS = 5

/** The artist photo, very slightly taller than it is wide. */
private const val ARTIST_PHOTO_RATIO = 0.95f

/** The framed sleeve on a release page, as a fraction of the page width. */
private const val SLEEVE_FRACTION = 0.76f

/** ...and of its height, so a landscape window still shows the title under it. */
private const val SLEEVE_MAX_HEIGHT = 0.5f

private val SLEEVE_SHAPE = RoundedCornerShape(12.dp)
private val SLEEVE_SHADOW = 18.dp
private val MELODIC_PLAYLIST_BLACK = Color(0xFF0D0D0D)

/**
 * The tallest a full-bleed sleeve may be, as a fraction of the page's height.
 * A square the page's width that would stand taller than this — a landscape
 * window, a wide tablet — keeps the framed sleeve, so the title is never
 * pushed off the bottom of the screen.
 */
private const val FULL_BLEED_MAX_HEIGHT = 0.62f

/** How much of a full-bleed sleeve's foot dissolves into the page — the player's banner's share. */
private const val FULL_BLEED_FADE_FRACTION = 0.42f

/** How far the title rides up into that dissolve, where the sleeve has all but gone. */
private val FULL_BLEED_TITLE_OVERLAP = 44.dp

/** Zenith-tuned atmospheric hero height multiplier and title overlap for Liquid Glass. */
private const val ALBUM_HERO_HEIGHT_SCALE = 1.08f
private val LIQUID_HERO_OVERLAP = 56.dp
private val HERO_MAX_PULL = 140.dp

/**
 * Zenith's pull-down elastic zoom for a hero inside `LazyColumn`:
 * counters the overscroll's downward `translationY` with `-p` so the top edge stays
 * strictly pinned at `0.dp` while scaling from `TransformOrigin(0.5f, 0f)` so the
 * bottom edge stays welded seamlessly to the list content below.
 */
private fun Modifier.zoomOnPull(pull: () -> Float): Modifier = graphicsLayer {
    val p = pull()
    if (p > 0f && size.height > 0f) {
        val scale = 1f + p / size.height
        transformOrigin = TransformOrigin(0.5f, 0f)
        scaleX = scale
        scaleY = scale
        translationY = -p
    }
}

/**
 * Zenith's pull-down elastic zoom for background layers outside the list (Artist photo):
 * scales downward from the top edge (`TransformOrigin(0.5f, 0f)`) to meet the pulled list.
 */
private fun Modifier.zoomBackgroundOnPull(pull: () -> Float): Modifier = graphicsLayer {
    val p = pull()
    if (p > 0f && size.height > 0f) {
        val scale = 1f + p / size.height
        transformOrigin = TransformOrigin(0.5f, 0f)
        scaleX = scale
        scaleY = scale
    }
}

/** Shuffle and Add to Library either side of the release page's Play pill. */
private val RELEASE_SIDE_BUTTON = 50.dp
private val RELEASE_ACTION_GAP = 14.dp

/** Past this the Play pill stops growing, so a tablet doesn't get a bar. */
private val RELEASE_ACTIONS_MAX_WIDTH = 420.dp
private val PILL_SHAPE = RoundedCornerShape(12.dp)

/**
 * Where the search field sits once it is open — directly under the header,
 * which is item zero. The one place that has to know, so that opening the
 * search can carry the page up to it.
 */
private const val SEARCH_ITEM_INDEX = 1

/** The inset the header text and the action pills share. */
private val HEADER_GUTTER = PAGE_GUTTER + 8.dp

/** Extra breathing room for the editorial copy on album and artist pages. */
private val ABOUT_GUTTER = PAGE_GUTTER + 6.dp

/** The artist bio and everything below it: the page edge every page shares. */
private val ARTIST_CONTENT_GUTTER = PAGE_GUTTER

/**
 * How far past the foot of the artist photo the name is allowed to hang.
 *
 * Sat flush to the bottom of the picture it lands wherever the picture happens
 * to be busy, and on a photo with anything going on down there the name reads
 * as part of it rather than as a caption to it. Dropped clear, it sits on the
 * blurred colour instead, which has nothing in it to compete.
 */
private val HEADER_DROP = 44.dp

/** How far the artist name/logo and everything under it sit above the usual [HEADER_DROP]. */
private val ARTIST_HEADER_LIFT = 64.dp

/** The artist action row: a large Play flanked by two smaller glass circles. */
private val ARTIST_PLAY_BUTTON = 70.dp

/** A larger share of a smaller circle than the release headers' 0.44. */
private const val ARTIST_PLAY_ICON_SCALE = 0.56f
private val ARTIST_SIDE_BUTTON = 52.dp
private val ARTIST_ACTION_GAP = 24.dp

/** The title logo's widest share of the page, and tallest share of the photo. */
private const val ARTIST_LOGO_WIDTH = 0.82f

/** The signature closing the About section. */
private val ABOUT_LOGO_HEIGHT = 56.dp

/** A signature is drawn at this share of a title logo's size. */
private const val SIGNATURE_SCALE = 0.7f
private const val ARTIST_LOGO_MAX_HEIGHT = 0.30f

private const val LOGO_RETRIES = 2
private const val LOGO_RETRY_DELAY_MS = 800L

/** Vector signatures decode at this width so small files stay crisp laid out large. */
private const val SVG_DECODE_WIDTH = 1600

private val CREDIT_SEPARATOR = Regex(""",\s|\s&\s|\s(?:x|and|feat\.?|ft\.?|with)\s""", RegexOption.IGNORE_CASE)

/** Whether this reads as several artists credited together rather than one name. */
private fun String.looksLikeCredit() = CREDIT_SEPARATOR.containsMatchIn(this)

/**
 * Album / artist / playlist page. Rendered inside the main content area
 * rather than as a sheet, so the tab bar and mini player stay visible.
 *
 * The page paints itself in the artwork's own colours — one solid tint behind
 * everything, secondary text in a lighter shade of the same hue, and an accent
 * taken off the sleeve for whatever is playing. See [rememberArtworkPalette]
 * for how those are derived and kept legible.
 *
 * A release is one layer: the list, sleeve and all, on a flat colour. An
 * artist page adds [PageBackground] under it — the photograph, dissolving into
 * the tint — since that picture runs edge to edge up under the bar. Nothing in
 * either is re-blurred while the page scrolls.
 */
@Composable
fun DetailScreen(
    page: DetailPage,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    /** The Play button: the songs from the top, in order. */
    onPlay: (List<Song>) -> Unit = { songs -> onSongClick(songs, 0) },
    onSectionItemClick: (ShelfItem) -> Unit,
    onArtistClick: (String, String) -> Unit,
    onAddSuggested: (Song) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    activeShelf: HomeShelf? = null,
    onActiveShelfChange: (HomeShelf?) -> Unit = {},
    /**
     * Holding one of the album cards on an artist page — the same menu the
     * shelves on every other tab open, so a release can be queued from
     * wherever it is seen rather than only from its own page.
     */
    onSectionItemLongPress: ((ShelfItem) -> Unit)? = null,
    /**
     * Whether the filter box is open under the header. Owned by the caller
     * because the control that opens it sits in the top bar, beside the sort
     * and overflow buttons, not on this page.
     */
    searching: Boolean = false,
    onSearchingChange: (Boolean) -> Unit = {},
    /**
     * Saves this release to the account's library, or takes it out —
     * [DetailPage.library] says which way round. Null hides the control
     * entirely, which is the answer for a guest and for the pages YouTube never
     * offers to save; there is nothing to show a signed-out user here that
     * wouldn't just be refused.
     */
    onToggleLibrary: (() -> Unit)? = null,
    /** Routes release downloads through the app's permission-aware batch flow. */
    onDownloadRelease: ((List<Song>, DownloadTarget?) -> Unit)? = null,
    /** Opens the shared Liquid Glass picker for an editable playlist. */
    onAddSongs: (() -> Unit)? = null,
    /** True strictly for playlists created by the user; false for external playlists saved in library. */
    isEditableUserPlaylist: Boolean = false,
    editablePlaylist: UserPlaylist? = null,
    onEditPlaylist: ((UserPlaylist) -> Unit)? = null,
    onReorderPlaylist: ((UserPlaylist) -> Unit)? = null,
    /**
     * Subscribes to this artist's channel, or unsubscribes —
     * [DetailPage.subscription] says which way round. The artist page's answer
     * to [onToggleLibrary], and null in the same circumstances: a guest, or a
     * page whose header never offered the button.
     */
    onToggleSubscription: (() -> Unit)? = null,
    /** Library state of releases shown as cards on this page, by browse id. */
    releaseLibrary: Map<String, LibraryState> = emptyMap(),
    onLoadReleaseLibrary: ((String) -> Unit)? = null,
    /** Null where saving isn't offered — a guest. */
    onToggleReleaseLibrary: ((String) -> Unit)? = null,
    /**
     * How the track list is ordered — the release's own running order by
     * default, or alphabetical. Owned by the caller rather than this page
     * because the control for it lives in the top bar, alongside the account
     * photo, not in this header.
     */
    songSort: SongSort = SongSort.DEFAULT,
    /**
     * Set when this page is a device folder — Downloads, Local Music and the
     * like. The header is the same as any playlist's; under it, instead of one
     * running order, come the folder's Songs / Artists / Albums tabs. See
     * [LocalFolder].
     */
    folder: LocalFolder? = null,
    /**
     * Set while this playlist's songs are being rearranged: drawn in place of
     * the track list, over the same page colour, and handed the page's
     * [ArtworkPalette] so it reads as this page rather than a sheet over it.
     */
    reorder: (@Composable (ArtworkPalette) -> Unit)? = null,
    /** Triggers a fresh reload of this detail page if initial loading failed or was empty. */
    onRetry: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onDownloadDeleted: () -> Unit = {},
    isNavigationTransitioning: Boolean = false,
    /** Loads related playlists recommendations for a playlist page. */
    onLoadRelatedPlaylists: ((DetailPage) -> Unit)? = null,
    /** Loads related editorial sections for an album page (videos, more by artist, appears on, you might like). */
    onLoadAlbumRelated: ((DetailPage) -> Unit)? = null,
    /** Apple Music editorial playlists linked from this artist's profile. */
    artistAppleMusicPlaylists: List<ShelfItem> = emptyList(),
    onLoadArtistAppleMusicPlaylists: (() -> Unit)? = null,
    playlistOwnerName: String? = null,
    playlistOwnerAvatarUrl: String? = null,
) {
    val context = LocalContext.current
    val shuffleEnabled by QueueShuffle.enabled.collectAsStateWithLifecycle()
    val melodicDownloadActive by Downloads.active.collectAsStateWithLifecycle()
    val melodicDownloadedSongs by Downloads.saved.collectAsStateWithLifecycle()
    val rawSongs = (page.songs as? UiState.Success)?.data.orEmpty()
    val localPlaylists by com.music.bitchord.data.spotify.LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val motionStoreMap by com.music.bitchord.data.canvas.PlaylistMotionStore.entryMap.collectAsStateWithLifecycle()
    val isCuratedPlaylist = remember(
        page.browseId,
        page.title,
        page.subtitle,
        page.type,
        localPlaylists,
        motionStoreMap,
    ) {
        page.type == BrowseType.PLAYLIST &&
            com.music.bitchord.data.CuratedPlaylistClassifier.isCuratedNonEditable(
                browseId = page.browseId,
                title = page.title,
                subtitle = page.subtitle,
                localPlaylists = localPlaylists,
                motionEntries = motionStoreMap,
            )
    }
    // A folder keeps its own sort — the one its top bar menu sets — rather
    // than the per-page one a release takes. Curated Replay / Apple Music
    // playlists always preserve their canonical editorial order.
    val folderSort = folder?.sort
    val effectiveSongSort = if (isCuratedPlaylist) SongSort.DEFAULT else songSort
    val songs = remember(rawSongs, effectiveSongSort, folderSort) {
        if (folderSort != null) rawSongs.sortedForLibrary(folderSort) else rawSongs.sortedForDetail(effectiveSongSort)
    }
    // What a numbered row shows regardless of [songSort] — an album's track
    // numbers are the sleeve's own and must not relabel themselves to match
    // wherever a sort put the row. An album grouped off a device's files
    // numbers from its tags where they say, since a release with a track
    // missing must not renumber the rest.
    val originalTrackNumbers = remember(rawSongs) {
        val byTag = rawSongs.useTrackTags()
        rawSongs.withIndex().associate { (i, s) -> s.videoId to ((if (byTag) s.trackNumber else null) ?: (i + 1)) }
    }
    val isArtist = page.type == BrowseType.ARTIST
    LaunchedEffect(page.browseId, isArtist) {
        if (isArtist) onLoadArtistAppleMusicPlaylists?.invoke()
    }
    // Whether the top release card's album is already saved isn't on the shelf
    // item; it is read off the album once, as soon as the card is known.
    val topReleaseId = if (isArtist) page.sections.topRelease()?.browseId else null
    LaunchedEffect(topReleaseId) { topReleaseId?.let { onLoadReleaseLibrary?.invoke(it) } }
    LaunchedEffect(page.browseId, page.type) {
        if (!isArtist && (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST)) {
            onLoadReleaseLibrary?.invoke(page.browseId)
        }
    }
    // Apple Music's hero photo and title logo for this artist, found by name and
    // confirmed by a shared title in both catalogues — so it waits for the
    // page's songs. Null until (and unless) it arrives; the YouTube header
    // stands in meanwhile.
    var appleArt by remember(page.browseId) {
        mutableStateOf(if (isArtist) AppleArtistArtRepository.cached(page.browseId) else null)
    }
    val songsLoading = page.songs is UiState.Loading
    LaunchedEffect(page.browseId, page.title, songsLoading) {
        if (isArtist && !songsLoading) {
            appleArt = AppleArtistArtRepository.artFor(page.browseId, page.title) { page.appleCatalogue() } ?: appleArt
        }
    }
    // Secondary provider: handwritten signature from the user's own
    // artist-signature API. Drawn only when Apple has no title logo.
    val signatureEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureBaseUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val signatureUpdates by ArtistSignatureRepository.updates.collectAsStateWithLifecycle()
    var signature by remember(page.browseId) { mutableStateOf<ArtistSignature?>(null) }
    // Opened from a track, the title is the whole credit ("A, B & C") until the
    // page loads and swaps in the one artist's name. Searching a credit finds
    // nobody, so a title that reads as several artists waits for that swap; any
    // other name starts the moment the page opens.
    val nameSettled = !page.title.looksLikeCredit() || page.songs !is UiState.Loading
    LaunchedEffect(page.browseId, page.title, nameSettled, signatureEnabled, signatureBaseUrl, signatureUpdates) {
        if (!isArtist || !nameSettled) return@LaunchedEffect
        val base = ArtistSignatureRepository.effectiveBaseUrl(signatureEnabled, signatureBaseUrl)
        if (base == null) {
            signature = null
            return@LaunchedEffect
        }
        // Bounded retries with backoff: a sleeping self-hosted API needs
        // ~30-60s to wake (Render free tier), and a single miss here would
        // otherwise stand until the page is reopened. Genuine misses aren't
        // cached, so retrying is cheap. Covers roughly a full wake cycle.
        val backoff = listOf(0L, 5_000L, 15_000L, 30_000L)
        for (wait in backoff) {
            if (wait > 0) delay(wait)
            signature = ArtistSignatureRepository.cached(page.title, base)
                ?: ArtistSignatureRepository.signatureFor(page.title, base)
                ?: signature
            if (signature != null) return@LaunchedEffect
        }
    }
    var autoRetryAttempted by remember(page.browseId) { mutableStateOf(false) }
    LaunchedEffect(page.browseId, page.songs) {
        if (!autoRetryAttempted && page.type == BrowseType.PLAYLIST && (page.songs is UiState.Error || (page.songs is UiState.Success && (page.songs as UiState.Success).data.isEmpty()))) {
            delay(1000)
            autoRetryAttempted = true
            onRetry?.invoke()
        }
    }
    LaunchedEffect(page.browseId, (page.songs as? UiState.Success)?.data?.size) {
        val loadedSongs = (page.songs as? UiState.Success)?.data
        if (page.type == BrowseType.PLAYLIST && page.relatedPlaylists.isEmpty()) {
            if (!loadedSongs.isNullOrEmpty()) {
                onLoadRelatedPlaylists?.invoke(page)
            }
        }
        if (page.type == BrowseType.ALBUM && !page.albumRelated.isLoaded) {
            onLoadAlbumRelated?.invoke(page)
        }
    }
    val playlistCover = remember(page.browseId) {
        if (page.type == BrowseType.PLAYLIST) {
            com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(page.browseId)
                ?: com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId)?.coverUrl
        } else null
    }
    val effectiveThumbnailUrl = playlistCover ?: page.thumbnailUrl
    val palette = rememberArtworkPalette(
        imageUrl = appleArt?.heroUrl ?: effectiveThumbnailUrl,
        keyColors = appleArt?.keyColors(),
    )
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val isMelodicDetail = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK &&
        (isArtist || page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST)
    val isMelodicPlaylist = visualConfig.visualTheme == AppVisualTheme.MELODIC_DARK && page.type == BrowseType.PLAYLIST
    var resolvedPlaylistCreatorAvatar by remember(page.browseId, page.creatorThumbnailUrl) {
        mutableStateOf(page.creatorThumbnailUrl)
    }
    LaunchedEffect(isMelodicPlaylist, page.browseId, page.creatorBrowseId, page.creatorThumbnailUrl) {
        resolvedPlaylistCreatorAvatar = page.creatorThumbnailUrl
        val channelId = page.creatorBrowseId?.takeIf { it.startsWith("UC") }
        if (isMelodicPlaylist && resolvedPlaylistCreatorAvatar.isNullOrBlank() && channelId != null) {
            resolvedPlaylistCreatorAvatar = YtMusicRepository.artistThumbnail(channelId).getOrNull()
        }
    }

    // Narrowing the running order in place — the release equivalent of the
    // filter box on the Local Music tab, and the one thing a long track list
    // needs that scrolling can't give it. [searching] says whether it is open;
    // the text itself is the page's, and goes when the box does: a filter left
    // on an album that was closed and reopened would be a page that appears to
    // have lost most of its tracks.
    var query by rememberSaveable(page.browseId) { mutableStateOf("") }
    var melodicPlaylistSearchRevealed by rememberSaveable(page.browseId) { mutableStateOf(false) }
    var melodicPlaylistSearchFocused by remember(page.browseId) { mutableStateOf(false) }
    var melodicPlaylistSearchModeActive by rememberSaveable(page.browseId) { mutableStateOf(false) }
    val playlistPullDistancePx = remember(page.browseId) { floatArrayOf(0f) }
    val playlistSearchRevealThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    // Whether the field still owes the keyboard an appearance. Held here rather
    // than in the field, which is a row in a lazy list: scrolled out of sight it
    // is disposed, and a field that asks for focus every time it is composed
    // would throw the keyboard back up each time it scrolled into view.
    var focusSearch by remember(page.browseId) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val closeSearch = { onSearchingChange(false) }
    val closeMelodicPlaylistSearch = {
        query = ""
        focusSearch = false
        melodicPlaylistSearchFocused = false
        melodicPlaylistSearchModeActive = false
        melodicPlaylistSearchRevealed = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onSearchingChange(false)
    }
    val isMelodicPlaylistSearchActive = isMelodicPlaylist &&
        (searching || query.isNotBlank() || melodicPlaylistSearchModeActive)
    val showMelodicPlaylistSearch = isMelodicPlaylist &&
        (melodicPlaylistSearchRevealed || searching || query.isNotBlank() || melodicPlaylistSearchFocused || melodicPlaylistSearchModeActive)
    val playlistSearchNestedScroll = remember(listState, isMelodicPlaylist, playlistSearchRevealThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f) {
                    playlistPullDistancePx[0] = 0f
                    if (query.isBlank() && !melodicPlaylistSearchFocused && !melodicPlaylistSearchModeActive) {
                        melodicPlaylistSearchRevealed = false
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (
                    isMelodicPlaylist &&
                    source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    playlistPullDistancePx[0] += available.y
                    if (playlistPullDistancePx[0] >= playlistSearchRevealThresholdPx) {
                        melodicPlaylistSearchRevealed = true
                    }
                } else if (available.y <= 0f) {
                    playlistPullDistancePx[0] = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                playlistPullDistancePx[0] = 0f
                return Velocity.Zero
            }
        }
    }
    // Back closes the search first — this handler is registered after the one
    // that pops the page, so it is the one that answers while it's enabled.
    BackHandler(enabled = searching || (isMelodicPlaylist && melodicPlaylistSearchModeActive)) {
        if (isMelodicPlaylist) closeMelodicPlaylistSearch() else closeSearch()
    }
    BackHandler(
        enabled = isMelodicPlaylist && melodicPlaylistSearchRevealed && !searching && !melodicPlaylistSearchFocused,
    ) { closeMelodicPlaylistSearch() }

    // Each surviving row still knows where it sat in the full running order, so
    // an album's track numbers stay the album's rather than becoming positions
    // in the filtered list.
    val matches = remember(songs, query) { songs.matching(query) }
    // What a tap plays: the filtered set of tracks currently standing in the
    // list. When no filter is active, matches contains the full running order
    // and plays the complete release/playlist from the tapped position.
    val queue = remember(matches) { matches.map { it.value } }
    val suggested = remember(page.suggestedSongs, query) {
        page.suggestedSongs.matching(query).map { it.value }
    }

    // A device folder's tab and Downloads selection. The selection answers
    // Back before the search does: it is registered after it, so it is asked
    // first while it is on.
    val folderState = folder?.state
    val folderGroups = if (folder != null && folderState != null) {
        rememberLocalFolderGroups(page.browseId, folder, folderState.tab, rawSongs, query)
    } else {
        emptyList()
    }
    BackHandler(enabled = folderState?.selecting == true) { folderState?.clear() }

    // What marks a row as already downloaded, tinted from the sleeve like the
    // rest of the page. Null on any page that is itself a reading of this
    // device — the Downloads folder, one downloaded playlist — where every row
    // qualifies and the badge would be decoration rather than information.
    val showDownloadedBadges =
        page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST || !page.browseId.startsWith("local:")
    val downloadedTint = palette.onBackgroundVariant.copy(alpha = 0.82f).takeIf { showDownloadedBadges }

    // Animated cover art on the header, the same feature the player has.
    // Albums only: a playlist's artwork is a collage and an artist page's is a
    // photograph, and neither is something a label publishes a canvas for.
    val canvasEnabled by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val prioritizeSpotifyCanvas by AppSettings.prioritizeSpotifyCanvas.collectAsStateWithLifecycle()
    // The credit line the header shows is the artist as far as the catalogue
    // services are concerned. A browse card's subtitle sometimes omits it, in
    // which case the tracks themselves know who it is.
    val credit = page.headerLines(songs.size).first.ifBlank { songs.firstOrNull()?.artist.orEmpty() }
    var canvas by remember(page.browseId) { mutableStateOf<CanvasArtwork?>(null) }
    DisposableEffect(page.browseId) {
        onDispose {
            canvas = null
        }
    }
    val entryFromStore = motionStoreMap[page.browseId]
    LaunchedEffect(page.browseId, page.title, credit, canvasEnabled, prioritizeSpotifyCanvas, page.motionVideoUrl, entryFromStore) {
        // An artist's clip is set below, by the lookup that finds it.
        if (isArtist) return@LaunchedEffect
        if (!canvasEnabled || (page.type != BrowseType.ALBUM && page.type != BrowseType.PLAYLIST)) {
            canvas = null
            return@LaunchedEffect
        }
        if (page.type == BrowseType.PLAYLIST) {
            val entry = entryFromStore ?: com.music.bitchord.data.canvas.PlaylistMotionStore.getEntry(page.browseId)
            val motionUrl = page.motionVideoUrl
                ?: entry?.motionVideoUrl
                ?: com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId)?.motionVideoUrl
            val effectiveUrl = motionUrl ?: if (entry?.applePlaylistId != null) {
                com.music.bitchord.data.canvas.PlaylistMotionStore.refreshMotionUrl(page.browseId)
            } else null
            canvas = effectiveUrl?.let {
                CanvasArtwork(
                    url = it,
                    title = page.title,
                    source = com.music.bitchord.data.canvas.CanvasSource.APPLE,
                )
            }
            return@LaunchedEffect
        }
        // As on the player: the credit fills in once the tracks load, so this
        // can run twice. Keep a clip that is already playing if the second
        // pass comes back empty.
        canvas = CanvasRepository.canvasForAlbum(page.title, credit) ?: canvas
    }
    // An artist's clip comes with the same Apple lookup as its photograph.
    val artistVideo = appleArt?.videoUrl
    LaunchedEffect(artistVideo, canvasEnabled) {
        if (isArtist) canvas = artistVideo?.takeIf { canvasEnabled }?.let { CanvasArtwork(url = it) }
    }

    // Opening the search carries the page up to it, so the field lands just
    // clear of the frosted bar with the tracks under it rather than at the foot
    // of a screen still filled with artwork. Done as an effect rather than in
    // the tap, so the row it scrolls to is already in the list by the time it
    // runs.
    val searchStop = with(LocalDensity.current) { topBarContentPadding().roundToPx() }
    LaunchedEffect(searching) {
        if (searching) {
            focusSearch = true
            if (isMelodicPlaylist) {
                melodicPlaylistSearchModeActive = true
                melodicPlaylistSearchRevealed = true
            } else {
                listState.animateScrollToItem(SEARCH_ITEM_INDEX, -searchStop)
            }
        } else {
            query = ""
            if (isMelodicPlaylist && !melodicPlaylistSearchFocused && !melodicPlaylistSearchModeActive) {
                melodicPlaylistSearchRevealed = false
            }
        }
    }

    val latestOnSongClick by rememberUpdatedState(onSongClick)
    val latestOnSongLongPress by rememberUpdatedState(onSongLongPress)
    val latestOnSongSwipe by rememberUpdatedState(onSongSwipe)
    val latestOnSectionItemClick by rememberUpdatedState(onSectionItemClick)
    val latestOnSectionItemLongPress by rememberUpdatedState(onSectionItemLongPress)
    val latestOnAddSuggested by rememberUpdatedState(onAddSuggested)
    val latestQueue by rememberUpdatedState(queue)

    val shelfEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    AnimatedContent(
        targetState = activeShelf,
        transitionSpec = {
            if (visualConfig.reduceMotion) {
                (fadeIn(tween(150)) togetherWith fadeOut(tween(150))).apply {
                    targetContentZIndex = 1f
                }
            } else if (targetState != null) {
                (slideInHorizontally(tween(340, easing = shelfEasing)) { it } togetherWith
                    slideOutHorizontally(tween(340, easing = shelfEasing)) { -(it * 0.25f).roundToInt() }).apply {
                    targetContentZIndex = 1f
                }
            } else {
                (slideInHorizontally(tween(320, easing = shelfEasing)) { -(it * 0.25f).roundToInt() } togetherWith
                    slideOutHorizontally(tween(320, easing = shelfEasing)) { it }).apply {
                    targetContentZIndex = 0f
                }
            }
        },
        label = "artist_shelf_transition",
        modifier = modifier.fillMaxSize(),
    ) { targetShelf ->
        if (targetShelf == null) {
            // An artist's photograph dissolves into [ArtworkPalette.wash]. Under LIQUID_GLASS,
            // Album & Playlist heroes also use [ArtworkPalette.wash] so the atmospheric full-bleed
            // artwork melts continuously into the dominant cover colour with zero hard edge.
            val hasHeaderArtwork = effectiveThumbnailUrl != null
            val isLiquidGlassReleaseHero = isLiquidGlass &&
                !isArtist &&
                folder == null &&
                (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST || hasHeaderArtwork)
            val pageColor = when {
                isMelodicPlaylist -> MELODIC_PLAYLIST_BLACK
                isArtist || isLiquidGlassReleaseHero -> palette.wash
                else -> palette.background
            }
            BoxWithConstraints(Modifier.fillMaxSize().background(pageColor)) {
                val artHeight = (maxWidth / ARTIST_PHOTO_RATIO).coerceAtMost(maxHeight * 0.6f)
                val sleeveSize = (maxWidth * SLEEVE_FRACTION).coerceAtMost(maxHeight * SLEEVE_MAX_HEIGHT)
                val fullBleedSleeve = fullBleedArtwork && maxWidth <= maxHeight * FULL_BLEED_MAX_HEIGHT
                val gridColumns = libraryGrid(maxWidth - PAGE_GUTTER * 2).columns
                val usesTopAnchoredOverscroll = isArtist || isMelodicPlaylist ||
                    (fullBleedSleeve && isLiquidGlassReleaseHero) ||
                    (fullBleedSleeve && folder == null && hasHeaderArtwork)
                val listOverscroll = if (usesTopAnchoredOverscroll) {
                    rememberIosOverscrollEffect(HERO_MAX_PULL)
                } else {
                    rememberOverscrollEffect()
                }
                val pullProvider: () -> Float = remember(listOverscroll) {
                    { (listOverscroll as? PullDownOverscrollEffect)?.pullDownPx ?: 0f }
                }

                if (isArtist) {
                    PageBackground(
                        page = page,
                        palette = palette,
                        canvas = canvas,
                        artHeight = artHeight,
                        listState = listState,
                        heroUrl = appleArt?.heroUrl,
                        pull = pullProvider,
                        isNavigationTransitioning = isNavigationTransitioning,
                        modifier = Modifier.matchParentSize(),
                    )
                }

                if (isMelodicPlaylist && songsLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ThreeDotsLoadingIndicator()
                    }
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MelodicTopAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
                        MelodicTopAction(Icons.Rounded.MoreVert, stringResource(R.string.more)) {
                            latestOnSectionItemLongPress?.invoke(
                                ShelfItem(page.title, page.subtitle, effectiveThumbnailUrl, null, page.browseId),
                            )
                        }
                    }
                } else if (reorder != null && !isCuratedPlaylist) {
                    reorder(palette)
                } else LazyColumn(
                    state = listState,
                    overscrollEffect = if (isMelodicDetail) null else listOverscroll,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isMelodicPlaylist) Modifier.nestedScroll(playlistSearchNestedScroll) else Modifier),
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                ) {
            item(key = "header", contentType = "header") {
                if (isMelodicPlaylist) {
                    if (isMelodicPlaylistSearchActive) {
                        MelodicPlaylistSearchToolbar(
                            palette = palette,
                            query = query,
                            onQueryChange = {
                                query = it
                                if (it.isNotBlank()) melodicPlaylistSearchModeActive = true
                            },
                            onBack = closeMelodicPlaylistSearch,
                            onMore = { latestOnSectionItemLongPress?.invoke(ShelfItem(page.title, page.subtitle, effectiveThumbnailUrl, null, page.browseId)) },
                            onFocusChanged = { focused ->
                                melodicPlaylistSearchFocused = focused
                                if (focused) melodicPlaylistSearchModeActive = true
                            },
                            autoFocusSearch = focusSearch,
                            onAutoFocusConsumed = { focusSearch = false },
                        )
                    } else MelodicPlaylistHeader(
                        page = page,
                        songs = songs,
                        coverUrl = effectiveThumbnailUrl,
                        palette = palette,
                        ownerName = if (isEditableUserPlaylist || page.isEditableUserPlaylist || page.browseId.startsWith("local:")) {
                            playlistOwnerName?.takeIf(String::isNotBlank)
                                ?: stringResource(R.string.default_youtube_profile)
                        } else if (page.browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX)) {
                            com.music.bitchord.data.subsonic.Subsonic.server.value?.let { s ->
                                val host = s.url.removePrefix("https://").removePrefix("http://")
                                "Subsonic · $host"
                            } ?: stringResource(R.string.melodic_server_title)
                        } else {
                            page.creatorName?.takeIf(String::isNotBlank)
                                ?: page.subtitle.substringBefore(" • ").takeIf(String::isNotBlank)
                                ?: stringResource(R.string.default_youtube_profile)
                        },
                        ownerAvatarUrl = if (page.browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX)) {
                            null
                        } else if (isEditableUserPlaylist || page.isEditableUserPlaylist || page.browseId.startsWith("local:")) {
                            playlistOwnerAvatarUrl
                        } else {
                            resolvedPlaylistCreatorAvatar
                        },
                        isUserCreated = isEditableUserPlaylist || page.isEditableUserPlaylist || page.browseId.startsWith("local:"),
                        onBack = onBack,
                        onMore = { latestOnSectionItemLongPress?.invoke(ShelfItem(page.title, page.subtitle, effectiveThumbnailUrl, null, page.browseId)) },
                        onToggleLibrary = onToggleLibrary,
                        onEditPlaylist = editablePlaylist?.takeIf { onEditPlaylist != null }?.let { playlist ->
                            { onEditPlaylist?.invoke(playlist) }
                        },
                        onReorderPlaylist = editablePlaylist?.takeIf { onReorderPlaylist != null }?.let { playlist ->
                            { onReorderPlaylist?.invoke(playlist) }
                        },
                        onDownload = { onDownloadRelease?.invoke(songs, DownloadTarget(page.browseId, page.title, page.subtitle, effectiveThumbnailUrl, true, page.continuation != null)) },
                        searchVisible = showMelodicPlaylistSearch,
                        searchQuery = query,
                        onSearchQueryChange = { query = it },
                        onSearchFocusChanged = { focused ->
                            melodicPlaylistSearchFocused = focused
                            if (focused) {
                                melodicPlaylistSearchModeActive = true
                                focusSearch = true
                                melodicPlaylistSearchRevealed = true
                            }
                        },
                        autoFocusSearch = focusSearch,
                        onAutoFocusConsumed = { focusSearch = false },
                        onCloseSearch = closeMelodicPlaylistSearch,
                        onShuffle = { onShuffle(songs) },
                        shuffleEnabled = shuffleEnabled,
                        songSort = effectiveSongSort,
                        onSongSortChange = { AppSettings.setDetailSongSort(page.browseId, it) },
                        onPlay = { onPlay(songs) },
                        isInLibrary = page.library?.saved == true || page.isEditableUserPlaylist,
                    )
                } else if (isArtist) {
                    ArtistHeader(page = page, palette = palette, artHeight = artHeight, appleArt = appleArt, signature = signature)
                } else {
                    ReleaseHeader(
                        page = page,
                        palette = palette,
                        sleeveSize = sleeveSize,
                        fullBleed = fullBleedSleeve,
                        canvas = canvas,
                        songs = songs,
                        onPlay = { onPlay(songs) },
                        onShuffle = { onShuffle(songs) },
                        onArtistClick = onArtistClick.takeIf { folder == null },
                        onToggleLibrary = onToggleLibrary,
                        releaseLibrary = releaseLibrary,
                        onDownloadRelease = onDownloadRelease?.let { startDownload ->
                            { releaseSongs ->
                                startDownload(
                                    releaseSongs,
                                    DownloadTarget(
                                        id = page.browseId,
                                        title = page.title,
                                        subtitle = page.subtitle,
                                        thumbnailUrl = page.thumbnailUrl,
                                        playlist = page.type == BrowseType.PLAYLIST,
                                        hasMore = page.continuation != null,
                                    ),
                                )
                            }
                        },
                        onBack = onBack,
                        onDownloadDeleted = onDownloadDeleted,
                        isDeviceFolder = folder != null,
                        isNavigationTransitioning = isNavigationTransitioning,
                        onAddSongs = onAddSongs.takeUnless { isCuratedPlaylist },
                        isEditableUserPlaylist = isEditableUserPlaylist && !isCuratedPlaylist,
                        onDownloadAll = folder?.onDownload?.let { download -> { download(songs) } },
                        listState = listState,
                        heroHeight = artHeight * ALBUM_HERO_HEIGHT_SCALE,
                        pageColor = pageColor,
                        pull = pullProvider,
                    )
                }
            }

            if (searching && !isMelodicPlaylist) {
                item(key = "search", contentType = "search") {
                    Box(Modifier.secondaryExitFade(100)) {
                        DetailSearchField(
                            query = query,
                            onQueryChange = { query = it },
                            onClose = closeSearch,
                            autoFocus = focusSearch,
                            onFocused = { focusSearch = false },
                            palette = palette,
                            type = page.type,
                        )
                    }
                }
            }

            val description = page.description

            if (isMelodicPlaylist && (page.songs as? UiState.Success) != null) {
                if (matches.isEmpty() && songs.isNotEmpty()) {
                    item(key = "melodic-playlist-no-matches", contentType = "message") {
                        MessageState(stringResource(R.string.nothing_matches, query))
                    }
                }
                itemsIndexed(
                    items = matches,
                    key = { _, entry -> "melodic-playlist-${page.browseId}-${entry.index}-${entry.value.videoId}" },
                    contentType = { _, _ -> "melodic_playlist_track" },
                ) { position, entry ->
                    val song = entry.value
                    SwipeToQueueBox(
                        onSwipeToQueue = { latestOnSongSwipe(song) },
                        song = song,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(Modifier.fillMaxWidth().background(MELODIC_PLAYLIST_BLACK)) {
                            MelodicPlaylistTrackRow(
                                song = song,
                                onClick = { latestOnSongClick(latestQueue, position) },
                                onLongClick = { latestOnSongLongPress(song) },
                                downloadState = melodicDownloadActive,
                                downloadedSongs = melodicDownloadedSongs,
                            )
                        }
                    }
                }
            }

            if (songs.isNotEmpty() && isArtist) {
                item(key = "actions", contentType = "actions") {
                    Box(Modifier.secondaryExitFade(100)) {
                        ActionRow(
                            onPlay = { onPlay(songs) },
                            onShuffle = { onShuffle(songs) },
                            subscription = page.subscription?.takeIf { onToggleSubscription != null },
                            onToggleSubscription = onToggleSubscription,
                            bottomSpace = 22.dp,
                        )
                    }
                }
            }

            val topRelease = if (isArtist) page.sections.topRelease() else null
            if (topRelease != null) {
                item(key = "top-release", contentType = "top-release") {
                    Box(Modifier.secondaryExitFade(100)) {
                        TopReleaseCard(
                            item = topRelease,
                            palette = palette,
                            onClick = { latestOnSectionItemClick(topRelease) },
                            onLongPress = latestOnSectionItemLongPress?.let { { it(topRelease) } },
                            saved = topRelease.browseId?.let { releaseLibrary[it]?.saved },
                            onToggleSaved = onToggleReleaseLibrary?.let { toggle ->
                                topRelease.browseId?.let { id -> { toggle(id) } }
                            },
                        )
                    }
                }
            }

            val hasStats = isArtist &&
                (page.subscriberCountText != null || page.monthlyListenerCount != null)
            val aboutSignature = if (isArtist && appleArt?.logoUrl != null) signature else null
            val showAbout = (!description.isNullOrBlank() &&
                (page.type == BrowseType.ALBUM || isArtist)) || hasStats || aboutSignature != null
            fun LazyListScope.aboutItem() {
                if (!showAbout) return
                item(key = "about", contentType = "about") {
                    Box(Modifier.secondaryExitFade(100).padding(top = if (isArtist) 28.dp else 0.dp)) {
                    AboutSection(
                        title = stringResource(
                            if (isArtist) R.string.about_artist else R.string.about_album,
                        ),
                        text = description?.takeIf { it.isNotBlank() },
                        palette = palette,
                        horizontalPadding = if (isArtist) ARTIST_CONTENT_GUTTER else ABOUT_GUTTER,
                        stats = if (hasStats) {
                            {
                                ArtistStatsRow(
                                    subscriberCountText = page.subscriberCountText,
                                    monthlyListenerCount = page.monthlyListenerCount,
                                    palette = palette,
                                )
                            }
                        } else {
                            null
                        },
                        footer = aboutSignature?.let { sig ->
                            {
                                AboutSignature(
                                    signature = sig,
                                    name = page.title,
                                    palette = palette,
                                    horizontalPadding = ARTIST_CONTENT_GUTTER,
                                )
                            }
                        },
                    )
                    }
                }
            }
            if (!isArtist) aboutItem()

            when (val state = page.songs) {
                is UiState.Loading -> detailSkeleton(isArtist)
                is UiState.Error -> item(key = "songs-error", contentType = "message") { MessageState(state.message) }
                is UiState.Success -> if (folder != null && folderState != null) {
                    localFolderItems(
                        folder = folder,
                        state = folderState,
                        songs = queue,
                        groups = folderGroups,
                        query = query,
                        columns = gridColumns,
                        palette = palette,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onSongClick = onSongClick,
                        onSongLongPress = onSongLongPress,
                        onSongSwipe = onSongSwipe,
                    )
                } else if (isArtist) {
                    item(key = "artist-songs", contentType = "carousel") {
                        Box(Modifier.secondaryExitFade(100)) {
                            val top = remember(state.data) { state.data.take(MAX_ARTIST_SONGS) }
                            val topChunks = remember(top) { top.chunked(SONGS_PER_COLUMN) }
                            val isCurrentRow = playingRowMatcher(top, currentSong)
                            Column {
                                SectionHeading(
                                    title = stringResource(R.string.top_songs),
                                    palette = palette,
                                    horizontalPadding = ARTIST_CONTENT_GUTTER,
                                )
                                BoxWithConstraints {
                                    val columnWidth = trackColumnWidth(maxWidth)
                                    val topSongsState = rememberLazyListState()
                                    LazyRow(
                                        state = topSongsState,
                                        contentPadding = PaddingValues(horizontal = ARTIST_CONTENT_GUTTER),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        flingBehavior = rememberSnapFlingBehavior(lazyListState = topSongsState),
                                    ) {
                                        itemsIndexed(
                                            items = topChunks,
                                            key = { colIdx, col -> "artist-col-$colIdx-${col.firstOrNull()?.videoId.orEmpty()}" },
                                            contentType = { _, _ -> "artist-song-col" },
                                        ) { _, column ->
                                            Column(Modifier.width(columnWidth)) {
                                                column.forEachIndexed { index, song ->
                                                    CompactSongRow(
                                                        song = song,
                                                        palette = palette,
                                                        onClick = { latestOnSongClick(top, top.indexOf(song)) },
                                                        onLongPress = { latestOnSongLongPress(song) },
                                                        downloadedTint = downloadedTint,
                                                        isCurrent = isCurrentRow(song),
                                                        isPlaying = isCurrentRow(song) && isPlaying,
                                                    )
                                                    if (index < column.lastIndex) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(
                                                                start = if (song.isVideo) 97.dp else 60.dp,
                                                            ),
                                                            thickness = 0.5.dp,
                                                            color = palette.divider,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (!isMelodicPlaylist) {
                    val numbered = page.type == BrowseType.ALBUM
                    val isCurrentRow = playingRowMatcher(matches.map { it.value }, currentSong)
                    if (matches.isEmpty() && state.data.isNotEmpty()) {
                        item(key = "no-matches", contentType = "message") {
                            MessageState(stringResource(R.string.nothing_matches, query))
                        }
                    }
                    itemsIndexed(
                        items = matches,
                        key = { _, entry -> "${entry.index}_${entry.value.videoId}" },
                        contentType = { _, _ -> "track" },
                    ) { position, entry ->
                        val song = entry.value
                        val isCurrent = isCurrentRow(song)
                        val rowSong = remember(song, numbered, page.thumbnailUrl) {
                            if (numbered) song else song.copy(thumbnailUrl = song.thumbnailUrl ?: page.thumbnailUrl)
                        }
                        val onRowClick = remember(position) { { latestOnSongClick(latestQueue, position) } }
                        val onRowLongPress = remember(song) { { latestOnSongLongPress(song) } }
                        val onRowSwipe = remember(song) { { latestOnSongSwipe(song) } }
                        // Under LIQUID_GLASS, rows render immediately with the page fade-in;
                        // under non-glass transitions, enterReveal staggers once with the cover flight.
                        Column(
                            if (isLiquidGlass) Modifier else Modifier.enterReveal(300 + position.coerceAtMost(8) * 28),
                        ) {
                            SongRow(
                                song = rowSong,
                                onClick = onRowClick,
                                onLongPress = onRowLongPress,
                                onSwipeToQueue = onRowSwipe,
                                rowBackground = Color.Transparent,
                                trackNumber = originalTrackNumbers[song.videoId].takeIf { numbered },
                                subtitleColor = palette.onBackgroundVariant,
                                downloadedTint = downloadedTint,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                activeTint = palette.accent,
                                searchPlayingStyle = true,
                            )
                            if (position < matches.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(
                                        start = if (numbered) NUMBERED_ROW_DIVIDER_INSET else ROW_DIVIDER_INSET,
                                    ),
                                    thickness = 0.5.dp,
                                    color = palette.divider,
                                )
                            }
                        }
                    }
                }
            }

            if (suggested.isNotEmpty()) {
                item(key = "suggested-heading", contentType = "section_header") {
                    SectionHeading(stringResource(R.string.suggested), palette)
                }
                val isSuggestedCurrent = playingRowMatcher(suggested, currentSong)
                itemsIndexed(
                    items = suggested,
                    key = { idx, song -> "suggested-${idx}_${song.videoId}" },
                    contentType = { _, _ -> "suggested_track" },
                ) { index, song ->
                    val onSuggestedClick = remember(suggested, index) { { latestOnSongClick(suggested, index) } }
                    val onSuggestedLongPress = remember(song) { { latestOnSongLongPress(song) } }
                    val onSuggestedAdd = remember(song) { { latestOnAddSuggested(song) } }
                    Column(
                        if (isLiquidGlass) Modifier else Modifier.enterReveal(300 + index.coerceAtMost(8) * 28),
                    ) {
                        SuggestedSongRow(
                            song = song,
                            palette = palette,
                            onClick = onSuggestedClick,
                            onLongPress = onSuggestedLongPress,
                            onAdd = onSuggestedAdd,
                            downloadedTint = downloadedTint,
                            isCurrent = isSuggestedCurrent(song),
                            isPlaying = isSuggestedCurrent(song) && isPlaying,
                        )
                        if (index < suggested.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                                thickness = 0.5.dp,
                                color = palette.divider,
                            )
                        }
                    }
                }
            }

            // Albums / Singles & EPs carousels (artist pages).
            itemsIndexed(
                items = page.sections,
                key = { idx, shelf -> "section-${idx}-${shelf.title}" },
                contentType = { _, _ -> "carousel" },
            ) { _, shelf ->
                val canShowAll = shelf.items.size > ARTIST_ROW_MAX_ITEMS
                val displayItems = remember(shelf.items) {
                    if (canShowAll) shelf.items.take(ARTIST_ROW_MAX_ITEMS) else shelf.items
                }
                Column(Modifier.secondaryExitFade(100).padding(top = 22.dp)) {
                    SectionHeading(
                        title = shelf.title,
                        palette = palette,
                        onShowAll = if (canShowAll) { { onActiveShelfChange(shelf) } } else null,
                        horizontalPadding = ARTIST_CONTENT_GUTTER,
                    )
                    val carouselState = rememberLazyListState()
                    LazyRow(
                        state = carouselState,
                        contentPadding = PaddingValues(horizontal = ARTIST_CONTENT_GUTTER),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                    ) {
                        itemsIndexed(
                            items = displayItems,
                            key = { idx, item -> "shelf-${idx}-${item.browseId ?: item.videoId ?: item.title}" },
                            contentType = { _, item -> if (item.isVideo) "video_card" else "section_card" },
                        ) { _, item ->
                            val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                            val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                            }
                            SectionCard(
                                item = item,
                                palette = palette,
                                onClick = onItemClick,
                                onLongPress = onItemLongPress,
                                modifier = Modifier.width(if (item.isVideo) VIDEO_CARD_WIDTH else SHELF_CARD_WIDTH),
                            )
                        }
                    }
                }
            }
            if (isArtist && artistAppleMusicPlaylists.isNotEmpty()) {
                item(key = "artist-apple-music-playlists", contentType = "carousel") {
                    Column(Modifier.secondaryExitFade(100).padding(top = 28.dp)) {
                        SectionHeading(
                            title = stringResource(R.string.apple_music_playlists),
                            palette = palette,
                            horizontalPadding = ARTIST_CONTENT_GUTTER,
                        )
                        val carouselState = rememberLazyListState()
                        LazyRow(
                            state = carouselState,
                            contentPadding = PaddingValues(horizontal = ARTIST_CONTENT_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                        ) {
                            itemsIndexed(
                                items = artistAppleMusicPlaylists,
                                key = { idx, item -> "artist-apple-$idx-${item.browseId ?: item.title}" },
                                contentType = { _, _ -> "apple_editorial_playlist" },
                            ) { _, item ->
                                val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                    latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                }
                                SectionCard(
                                    item = item,
                                    palette = palette,
                                    onClick = onItemClick,
                                    onLongPress = onItemLongPress,
                                    modifier = Modifier.width(SHELF_CARD_WIDTH),
                                )
                            }
                        }
                    }
                }
            }
            if (isArtist) aboutItem()

            // Recommended related playlists ("You might also like" / "También te puede gustar")
            if (!isMelodicPlaylistSearchActive && page.type == BrowseType.PLAYLIST && page.relatedPlaylists.isNotEmpty()) {
                item(key = "related-playlists", contentType = "carousel") {
                    Column(
                        modifier = Modifier
                            .secondaryExitFade(100)
                            .padding(top = 28.dp, bottom = 44.dp),
                    ) {
                        SectionHeading(
                            title = if (isMelodicPlaylist) {
                                songs.firstOrNull()?.artist?.substringBefore(',')?.trim()?.takeIf { it.isNotBlank() }
                                    ?.let { stringResource(R.string.more_by_artist, it) }
                                    ?: stringResource(R.string.you_might_also_like)
                            } else stringResource(R.string.you_might_also_like),
                            palette = palette,
                            horizontalPadding = PAGE_GUTTER,
                        )
                        val carouselState = rememberLazyListState()
                        LazyRow(
                            state = carouselState,
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                        ) {
                            itemsIndexed(
                                items = page.relatedPlaylists,
                                key = { idx, item -> "related-pl-$idx-${item.browseId ?: item.title}" },
                                contentType = { _, _ -> "related_playlist_card" },
                            ) { _, item ->
                                val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                    latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                }
                                RelatedPlaylistCard(
                                    item = item,
                                    palette = palette,
                                    onClick = onItemClick,
                                    onLongPress = onItemLongPress,
                                )
                            }
                        }
                    }
                }
            }

            if (isMelodicPlaylist && !isMelodicPlaylistSearchActive) {
                val similarArtists = page.albumRelated.similarArtists
                if (similarArtists.isNotEmpty()) {
                    item(key = "melodic-similar-artists", contentType = "carousel") {
                        Column(Modifier.padding(top = 26.dp, bottom = 36.dp)) {
                            SectionHeading(
                                title = stringResource(R.string.similar_artists),
                                palette = palette,
                                horizontalPadding = PAGE_GUTTER,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                itemsIndexed(similarArtists, key = { i, item -> "melodic-artist-$i-${item.browseId ?: item.title}" }) { _, item ->
                                    Column(
                                        modifier = Modifier.width(96.dp).clickable {
                                            item.browseId?.let { onArtistClick(it, item.title) }
                                        },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(76.dp).clip(CircleShape).background(Color(0xFF222226)),
                                        )
                                        Text(
                                            text = item.title,
                                            modifier = Modifier.padding(top = 8.dp).padding(horizontal = 2.dp),
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Related sections for Albums (Apple Music style)
            if (page.type == BrowseType.ALBUM) {
                val related = page.albumRelated

                // 1. Music Videos (16:9 widescreen)
                if (related.musicVideos.isNotEmpty()) {
                    item(key = "album-music-videos", contentType = "carousel") {
                        Column(
                            modifier = Modifier
                                .secondaryExitFade(100)
                                .padding(top = 28.dp),
                        ) {
                            SectionHeading(
                                title = stringResource(R.string.music_videos),
                                palette = palette,
                                horizontalPadding = PAGE_GUTTER,
                            )
                            val carouselState = rememberLazyListState()
                            LazyRow(
                                state = carouselState,
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                            ) {
                                itemsIndexed(
                                    items = related.musicVideos,
                                    key = { idx, item -> "album-video-$idx-${item.videoId ?: item.title}" },
                                    contentType = { _, _ -> "video_card" },
                                ) { _, item ->
                                    val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                    val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                        latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                    }
                                    SectionCard(
                                        item = item,
                                        palette = palette,
                                        onClick = onItemClick,
                                        onLongPress = onItemLongPress,
                                        modifier = Modifier.width(VIDEO_CARD_WIDTH),
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. More by <Artist>
                if (related.moreByArtist.isNotEmpty()) {
                    item(key = "album-more-by-artist", contentType = "carousel") {
                        Column(
                            modifier = Modifier
                                .secondaryExitFade(100)
                                .padding(top = 28.dp),
                        ) {
                            val headingArtist = remember(credit, songs, page.subtitle) {
                                val raw = songs.firstOrNull { it.artist.isNotBlank() }?.artist
                                    ?: credit.ifBlank { page.subtitle }
                                AlbumRelatedRepository.extractPrimaryArtist(raw)
                            }
                            val headingTitle = if (headingArtist.isNotBlank()) {
                                stringResource(R.string.more_by_artist, headingArtist)
                            } else {
                                stringResource(R.string.more_by_artist_generic)
                            }
                            SectionHeading(
                                title = headingTitle,
                                palette = palette,
                                horizontalPadding = PAGE_GUTTER,
                            )
                            val carouselState = rememberLazyListState()
                            LazyRow(
                                state = carouselState,
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                            ) {
                                itemsIndexed(
                                    items = related.moreByArtist,
                                    key = { idx, item -> "album-more-$idx-${item.browseId ?: item.title}" },
                                    contentType = { _, _ -> "section_card" },
                                ) { _, item ->
                                    val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                    val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                        latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                    }
                                    SectionCard(
                                        item = item,
                                        palette = palette,
                                        onClick = onItemClick,
                                        onLongPress = onItemLongPress,
                                        modifier = Modifier.width(SHELF_CARD_WIDTH),
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Appears On
                if (related.appearsOn.isNotEmpty()) {
                    item(key = "album-appears-on", contentType = "carousel") {
                        Column(
                            modifier = Modifier
                                .secondaryExitFade(100)
                                .padding(top = 28.dp),
                        ) {
                            SectionHeading(
                                title = stringResource(R.string.appears_on),
                                palette = palette,
                                horizontalPadding = PAGE_GUTTER,
                            )
                            val carouselState = rememberLazyListState()
                            LazyRow(
                                state = carouselState,
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                            ) {
                                itemsIndexed(
                                    items = related.appearsOn,
                                    key = { idx, item -> "album-appears-$idx-${item.browseId ?: item.title}" },
                                    contentType = { _, _ -> "related_playlist_card" },
                                ) { _, item ->
                                    val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                    val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                        latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                    }
                                    RelatedPlaylistCard(
                                        item = item,
                                        palette = palette,
                                        onClick = onItemClick,
                                        onLongPress = onItemLongPress,
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. You Might Also Like
                if (related.youMightAlsoLike.isNotEmpty()) {
                    item(key = "album-you-might-also-like", contentType = "carousel") {
                        Column(
                            modifier = Modifier
                                .secondaryExitFade(100)
                                .padding(top = 28.dp),
                        ) {
                            SectionHeading(
                                title = stringResource(R.string.album_you_might_also_like),
                                palette = palette,
                                horizontalPadding = PAGE_GUTTER,
                            )
                            val carouselState = rememberLazyListState()
                            LazyRow(
                                state = carouselState,
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = carouselState),
                            ) {
                                itemsIndexed(
                                    items = related.youMightAlsoLike,
                                    key = { idx, item -> "album-like-$idx-${item.browseId ?: item.title}" },
                                    contentType = { _, _ -> "section_card" },
                                ) { _, item ->
                                    val onItemClick = remember(item) { { latestOnSectionItemClick(item) } }
                                    val onItemLongPress = remember(item, latestOnSectionItemLongPress) {
                                        latestOnSectionItemLongPress?.let { cb -> { cb(item) } }
                                    }
                                    SectionCard(
                                        item = item,
                                        palette = palette,
                                        onClick = onItemClick,
                                        onLongPress = onItemLongPress,
                                        modifier = Modifier.width(SHELF_CARD_WIDTH),
                                    )
                                }
                            }
                        }
                    }
                }

                if (related.musicVideos.isNotEmpty() || related.moreByArtist.isNotEmpty() ||
                    related.appearsOn.isNotEmpty() || related.youMightAlsoLike.isNotEmpty()
                ) {
                    item(key = "album-related-bottom-spacer", contentType = "spacer") {
                        Spacer(Modifier.height(44.dp))
                    }
                }
            }
        }

                if (folder != null && folderState != null && folderState.selecting) {
                    LocalFolderSelectionBar(
                        folder = folder,
                        state = folderState,
                        songs = songs,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topBarContentPadding(), start = PAGE_GUTTER, end = PAGE_GUTTER),
                    )
                }

    }
} else {
    Box(Modifier.fillMaxSize().secondaryExitFade(100)) {
        ArtistShelfGridPage(
            shelf = targetShelf,
            palette = palette,
            onItemClick = onSectionItemClick,
            onItemLongPress = onSectionItemLongPress,
            contentPadding = contentPadding,
        )
    }
}
}
}

/**
 * An album or playlist, laid out as Apple Music does: the sleeve framed in the
 * middle of the page, the title, credit and meta under it, then Shuffle, a
 * labelled Play pill and Add to Library across one row.
 *
 * One flat page colour behind all of it — the sleeve is a picture *on* the
 * page, not the page's top edge, so there is nothing to blend into and no
 * layer drawn behind the list. Search, sort and the overflow menu are the top
 * bar's, not this header's.
 */
@Composable
private fun ReleaseHeader(
    page: DetailPage,
    palette: ArtworkPalette,
    sleeveSize: Dp,
    /**
     * Runs the sleeve the page's width off the top of the screen, dissolving
     * into the page colour like the player's banner, in place of the framed
     * one. Everything under it is unchanged.
     */
    fullBleed: Boolean,
    canvas: CanvasArtwork?,
    songs: List<Song>,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onArtistClick: ((String, String) -> Unit)?,
    onToggleLibrary: (() -> Unit)?,
    releaseLibrary: Map<String, LibraryState> = emptyMap(),
    onDownloadRelease: ((List<Song>) -> Unit)? = null,
    onBack: () -> Unit = {},
    onDownloadDeleted: () -> Unit = {},
    isDeviceFolder: Boolean = false,
    isNavigationTransitioning: Boolean = false,
    onAddSongs: (() -> Unit)?,
    isEditableUserPlaylist: Boolean = false,
    /** The Cached songs folder's: saves every track on it to Downloads. Null hides it. */
    onDownloadAll: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    heroHeight: Dp = sleeveSize * 1.2f,
    pageColor: Color = palette.background,
    /** Downward overscroll distance in px; pins the hero top at 0.dp and zooms smoothly. */
    pull: () -> Float = { 0f },
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val platformContext = LocalPlatformContext.current
    val (credit, meta) = page.headerLines(songs.size, songs.playtime())
    val artist = songs.firstOrNull()
    val isReleaseCollection = page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST
    val isLibrarySongsPage = page.browseId == YtMusicRepository.LIBRARY_SONGS
    val showCircularReleaseActions = isReleaseCollection && !isLibrarySongsPage
    val isEditablePlaylist = isEditableUserPlaylist || page.isEditableUserPlaylist
    val releaseLibraryIds = remember(page.browseId, page.library?.playlistId, songs) {
        buildSet {
            add(page.browseId)
            add(com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(page.browseId))
            page.library?.playlistId?.let { id ->
                add(id)
                add(com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(id))
            }
            songs.mapNotNullTo(this) { it.albumId }
            songs.mapNotNullTo(this) { song ->
                song.albumId?.let { id -> com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(id) }
            }
        }.filterTo(linkedSetOf()) { it.isNotBlank() }
    }
    val isAppleLibraryPage = page.browseId.startsWith("apple:playlist:") ||
        com.music.bitchord.data.canvas.PlaylistMotionStore.getApplePlaylistId(page.browseId) != null ||
        com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId)?.applePlaylistId != null
    // Normal catalog releases merge aliases because an early lookup can be stale.
    // Apple playlist pages carry the canonical library state, including its
    // immediate optimistic removal, so stale track-album aliases cannot revive it.
    val isInLibrary = isEditablePlaylist ||
        page.library?.saved == true ||
        (!(isAppleLibraryPage && page.library != null) && releaseLibraryIds.any { releaseLibrary[it]?.saved == true })
    val downloadActive by Downloads.active.collectAsStateWithLifecycle()
    val downloadRequested by Downloads.requested.collectAsStateWithLifecycle()
    val activeCollectionDownloads by Downloads.collectionDownloadsInProgress.collectAsStateWithLifecycle()
    val downloadedSongs by Downloads.saved.collectAsStateWithLifecycle()
    val downloadedCollections by Downloads.collections.collectAsStateWithLifecycle()
    val collectionRecordId = Downloads.recordIdOf(page.browseId) ?: page.browseId
    val requestedIds = downloadRequested[page.browseId]
        ?: downloadRequested[collectionRecordId]
        ?: emptySet()
    val collectionDownloadStates = requestedIds.mapNotNull(downloadActive::get)
    val isDownloading = page.browseId in activeCollectionDownloads || collectionRecordId in activeCollectionDownloads || collectionDownloadStates.any {
        it is DownloadState.Queued || it is DownloadState.Running
    }
    val downloadProgress = if (requestedIds.isEmpty()) 0f else {
        requestedIds.sumOf { id ->
            when (val state = downloadActive[id]) {
                is DownloadState.Running -> state.fraction.toDouble()
                else -> 0.0
            }
        }.toFloat() / requestedIds.size
    }
    val downloadedCollection = downloadedCollections[page.browseId]
        ?: downloadedCollections[collectionRecordId]
    val isDownloaded = page.continuation == null && (
        downloadedCollection?.videoIds
            ?.takeIf { it.isNotEmpty() }
            ?.all { it in downloadedSongs }
            ?: (songs.isNotEmpty() && songs.all { it.videoId in downloadedSongs })
        )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLocalStorePlaylist = com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId) != null ||
        page.browseId.startsWith("local:playlist:sp_local_") ||
        page.browseId.startsWith("local:playlist:replay_")
    val isDownloadedLocalPage = (Downloads.recordIdOf(page.browseId) != null && !isLocalStorePlaylist) ||
        LocalGroups.folderOf(page.browseId) == "local:downloads"
    val isLocalMusicReleasePage = LocalGroups.folderOf(page.browseId) == "local:all" ||
        OfflinePlaylists.isOfflinePlaylist(page.browseId)
    val isDeviceReleasePage = isDownloadedLocalPage || isLocalMusicReleasePage
    val canRemoveFromLibrary = isInLibrary && !isDeviceReleasePage && !isEditablePlaylist && onToggleLibrary != null
    var showDownloadRemovalDialog by remember(page.browseId) { mutableStateOf(false) }
    var deletingDownload by remember(page.browseId) { mutableStateOf(false) }
    val deleteReleaseDownload: (Boolean) -> Unit = { removeFromLibrary ->
        if (!deletingDownload) {
            deletingDownload = true
            scope.launch {
                val collectionAliases = buildSet {
                    add(page.browseId)
                    add(collectionRecordId)
                    add(com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(page.browseId))
                    page.library?.playlistId?.let { id ->
                        add(id)
                        add(com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(id))
                    }
                }
                val normalizedCollectionAliases = collectionAliases.mapTo(HashSet()) {
                    com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(it)
                }
                val collectionIds = collectionAliases + downloadedCollections.keys
                    .filter { id ->
                        val normalized = com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(id)
                        normalized in normalizedCollectionAliases
                    }
                Downloads.deleteCollectionsAndTracks(
                    context = context,
                    collectionIds = collectionIds,
                    videoIds = songs.map { it.videoId },
                    localUris = songs.mapNotNull { it.localUri },
                )
                if (removeFromLibrary) onToggleLibrary?.invoke()
                onDownloadDeleted()
                showDownloadRemovalDialog = false
                deletingDownload = false
                if (isDeviceReleasePage) onBack()
            }
        }
    }
    if (showDownloadRemovalDialog) {
        LiquidGlassDialog(
            onDismissRequest = { if (!deletingDownload) showDownloadRemovalDialog = false },
            width = 300.dp,
            dismissOnClickOutside = !deletingDownload,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.delete_download),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.W600),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(
                        when {
                            !canRemoveFromLibrary && page.type == BrowseType.ALBUM -> R.string.delete_album_download_only_message
                            !canRemoveFromLibrary -> R.string.delete_playlist_download_only_message
                            page.type == BrowseType.ALBUM -> R.string.delete_album_download_message
                            else -> R.string.delete_playlist_download_message
                        },
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            LiquidGlassDialogDivider()
            LiquidGlassDialogButton(
                label = stringResource(R.string.delete_download_only),
                destructive = true,
                enabled = !deletingDownload,
                onClick = { deleteReleaseDownload(false) },
            )
            if (canRemoveFromLibrary) {
                LiquidGlassDialogDivider()
                LiquidGlassDialogButton(
                    label = stringResource(R.string.remove_from_library),
                    destructive = true,
                    enabled = !deletingDownload,
                    onClick = { deleteReleaseDownload(true) },
                )
            }
            LiquidGlassDialogDivider()
            LiquidGlassDialogButton(
                label = stringResource(R.string.cancel),
                enabled = !deletingDownload,
                onClick = { showDownloadRemovalDialog = false },
            )
        }
    }
    val playlistCover = remember(page.browseId) {
        if (page.type == BrowseType.PLAYLIST) {
            com.music.bitchord.data.canvas.PlaylistMotionStore.getCoverUrl(page.browseId)
                ?: com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId)?.coverUrl
        } else null
    }
    val effectiveCover = playlistCover ?: page.thumbnailUrl
    var artFailed by remember(effectiveCover) { mutableStateOf(false) }
    // Under LIQUID_GLASS, every non-folder detail page with artwork (Library albums/playlists,
    // Downloads, Local Music releases, and Library Artists such as MPLAUC...) uses Zenith's
    // full-bleed atmospheric hero with continuous fade into palette.wash, scroll parallax,
    // and top-anchored zoomOnPull overscroll.
    val isLiquidGlassHero = isLiquidGlass && !isDeviceFolder && effectiveCover != null && !artFailed
    val bleed = fullBleed && effectiveCover != null && !artFailed
    val replayAnnualYear = remember(page.browseId, page.type) {
        if (page.type == BrowseType.PLAYLIST) replayYearFromPlaylistId(page.browseId) else null
    }
    val isReplayAnimatedHeader = (fullBleed || isLiquidGlass) && replayAnnualYear != null
    val isPlaylistWithMotion = (fullBleed || isLiquidGlass) && page.type == BrowseType.PLAYLIST && canvas != null
    val generatedCoverMeta = remember(effectiveCover) {
        if (page.type == BrowseType.PLAYLIST) PlaylistCoverStore.parse(effectiveCover) else null
    }
    val topSongArtForPalette = songs.firstOrNull()?.thumbnailUrl
    val generatedFluidColors by produceState(
        initialValue = generatedCoverMeta?.let {
            CoverPalette.fromSeed(page.browseId).toFluidColors(it.style)
        },
        isLiquidGlass,
        generatedCoverMeta,
        topSongArtForPalette,
        page.browseId,
    ) {
        val meta = generatedCoverMeta
        if (!isLiquidGlass || meta == null) {
            value = null
            return@produceState
        }
        val artwork = PlaylistCoverEngine.loadArtwork(context, topSongArtForPalette)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            PlaylistCoverEngine.paletteFor(artwork, page.browseId).toFluidColors(meta.style)
        }
    }
    val cardCoverUrl = remember(effectiveCover) { effectiveCover?.artworkAt(CARD_ART_PX) }
    val headerCoverUrl = remember(effectiveCover) { effectiveCover?.artworkAt(HEADER_ART_PX) }
    val cardCoverRequest = remember(cardCoverUrl, platformContext) {
        cardCoverUrl?.let { url ->
            ImageRequest.Builder(platformContext)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .build()
        }
    }
    val headerCoverRequest = remember(headerCoverUrl, platformContext) {
        headerCoverUrl?.let { url ->
            ImageRequest.Builder(platformContext)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .build()
        }
    }
    val heroParallaxModifier = if (isLiquidGlass && !visualConfig.reduceMotion) {
        Modifier.graphicsLayer {
            val scrollPx = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                size.height
            }
            val h = size.height.coerceAtLeast(1f)
            val progress = (scrollPx / h).coerceIn(0f, 1f)
            translationY = scrollPx * 0.42f
            val s = 1f + progress * 0.08f
            scaleX = s
            scaleY = s
            alpha = (1f - progress * 0.85f).coerceIn(0.15f, 1f)
        }
    } else {
        Modifier
    }

    var showDescriptionDialog by remember { mutableStateOf(false) }
    val effectiveDescription: String? = remember(page.browseId, page.description) {
        val nativeDescription = page.description?.takeIf { it.isNotBlank() }
        if (page.type == BrowseType.PLAYLIST) {
            PlaylistMotionStore.getDescription(page.browseId)?.takeIf { it.isNotBlank() }
                ?: nativeDescription
        } else {
            nativeDescription
        }
    }

    if (showDescriptionDialog && !effectiveDescription.isNullOrBlank()) {
        InfoAlert(
            hazeState = remember { HazeState() },
            title = page.title,
            description = effectiveDescription,
            actionLabel = stringResource(R.string.accept),
            onDismiss = { showDescriptionDialog = false },
            inOwnWindow = true,
        )
    }

    val headerBody: @Composable (Modifier) -> Unit = { bodyModifier ->
        Column(
            modifier = bodyModifier
                .fillMaxWidth()
                .then(if (isLiquidGlass) Modifier else Modifier.secondaryExitFade(100)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .then(if (isLiquidGlass) Modifier else Modifier.enterReveal(150))
                    .padding(horizontal = HEADER_GUTTER),
            )
            if (credit.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = credit,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 19.sp,
                    ),
                    color = palette.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(if (isLiquidGlass) Modifier else Modifier.enterReveal(200))
                        .padding(horizontal = HEADER_GUTTER)
                        .let { m ->
                            val id = artist?.artistId
                            if (id == null || onArtistClick == null) {
                                m
                            } else {
                                m.clip(RoundedCornerShape(6.dp))
                                    .clickable { onArtistClick(id, artist.artist) }
                            }
                        },
                )
            }
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(if (isLiquidGlass) Modifier else Modifier.enterReveal(240))
                        .padding(horizontal = HEADER_GUTTER),
                )
            }

            if (songs.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .then(if (isLiquidGlass) Modifier else Modifier.enterReveal(290))
                        .widthIn(max = RELEASE_ACTIONS_MAX_WIDTH)
                        .fillMaxWidth()
                        .padding(horizontal = HEADER_GUTTER),
                    horizontalArrangement = Arrangement.spacedBy(RELEASE_ACTION_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showCircularReleaseActions) {
                        CircleIconButton(
                            icon = BitChordIcons.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            onClick = onShuffle,
                            haptic = Haptic.Resume,
                            size = RELEASE_SIDE_BUTTON,
                        )
                    } else {
                        ActionPill(
                            icon = BitChordIcons.Shuffle,
                            label = stringResource(R.string.shuffle),
                            onClick = onShuffle,
                            filled = false,
                            isLiquidGlass = isLiquidGlass,
                            modifier = Modifier.weight(1f),
                            size = RELEASE_SIDE_BUTTON,
                        )
                    }
                    ActionPill(
                        icon = BitChordIcons.Play,
                        label = stringResource(R.string.play),
                        onClick = onPlay,
                        filled = true,
                        isLiquidGlass = isLiquidGlass,
                        size = RELEASE_SIDE_BUTTON,
                        modifier = Modifier.weight(1f),
                    )
                    if (showCircularReleaseActions) {
                        when {
                            isDeviceReleasePage -> CircleIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.downloaded),
                                onClick = { showDownloadRemovalDialog = true },
                                size = RELEASE_SIDE_BUTTON,
                            )
                            // A library removal is optimistic in MainViewModel.
                            // Let that state win over a stale downloaded snapshot
                            // so the action returns to '+' in the same frame.
                            !isInLibrary -> CircleIconButton(
                                icon = BitChordIcons.Plus,
                                contentDescription = stringResource(R.string.add_to_library),
                                onClick = { onToggleLibrary?.invoke() },
                                haptic = Haptic.ToggleOn,
                                size = RELEASE_SIDE_BUTTON,
                            )
                            isDownloading -> ReleaseDownloadButton(
                                downloading = true,
                                downloaded = false,
                                progress = downloadProgress,
                                onClick = { Downloads.cancelCollectionRequest(page.browseId) },
                            )
                            isDownloaded -> CircleIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.downloaded),
                                onClick = { showDownloadRemovalDialog = true },
                                size = RELEASE_SIDE_BUTTON,
                            )
                            isInLibrary -> ReleaseDownloadButton(
                                downloading = false,
                                downloaded = false,
                                progress = 0f,
                                onClick = { onDownloadRelease?.invoke(songs) },
                            )
                            else -> Unit
                        }
                    }
                }
            }
            val showEmptyAddSongs = ((isEditableUserPlaylist || page.isEditableUserPlaylist) || (onAddSongs != null && page.library == null)) && onAddSongs != null
            if (showEmptyAddSongs && songs.isEmpty()) {
                Spacer(Modifier.height(18.dp))
                ActionPill(
                    icon = BitChordIcons.Plus,
                    label = stringResource(R.string.add_songs_to_playlist),
                    onClick = { onAddSongs.invoke() },
                    filled = true,
                    isLiquidGlass = isLiquidGlass,
                    size = RELEASE_SIDE_BUTTON,
                    modifier = Modifier
                        .enterReveal(290)
                        .widthIn(max = RELEASE_ACTIONS_MAX_WIDTH)
                        .fillMaxWidth()
                        .padding(horizontal = HEADER_GUTTER),
                )
            }
            if (page.type == BrowseType.PLAYLIST && !effectiveDescription.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                val moreLabel = stringResource(R.string.playlist_description_more)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = HEADER_GUTTER + 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDescriptionDialog = true }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Text(
                        text = buildAnnotatedString {
                            append(effectiveDescription)
                            append(" ")
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onBackground,
                                )
                            ) {
                                append(moreLabel)
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        ),
                        color = palette.onBackgroundVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (isPlaylistWithMotion || isReplayAnimatedHeader) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLiquidGlass) Modifier else Modifier.coverSharedElement(page.browseId, RoundedCornerShape(0.dp))),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .zoomOnPull(pull)
                    .clipToBounds(),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(heroParallaxModifier)
                        .background(palette.elevated),
                ) {
                    if (isReplayAnimatedHeader && replayAnnualYear != null) {
                        Replay26AnimatedArtwork(
                            year = replayAnnualYear,
                            speedMultiplier = 2.0f,
                            paused = isNavigationTransitioning,
                            contentTopPadding = topBarContentPadding() + 10.dp,
                            contentBottomPadding = 224.dp,
                            titleFontSize = 30.sp,
                            yearFontSize = 128.sp,
                            tickerFontSize = 22.sp,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val staticCoverAlpha by animateFloatAsState(
                            targetValue = if (canvas != null) 0f else 1f,
                            animationSpec = tween(durationMillis = 400),
                            label = "motion_cover_alpha",
                        )
                        if (cardCoverRequest != null) {
                            AsyncImage(
                                model = cardCoverRequest,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = staticCoverAlpha },
                            )
                        }
                        AsyncImage(
                            model = headerCoverRequest ?: headerCoverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onState = { artFailed = it is AsyncImagePainter.State.Error },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = staticCoverAlpha },
                        )
                        canvas?.let { clip ->
                            CanvasArtworkPlayer(
                                canvas = clip,
                                isPlaying = !isNavigationTransitioning,
                                contentMode = CanvasContentMode.CROP,
                                bottomFade = FULL_BLEED_FADE_FRACTION,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                // Continuous atmospheric vertical fade into pageColor so no hard horizontal edge shows.
                val fadeClear = pageColor.copy(alpha = 0f)
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to fadeClear,
                                0.40f to fadeClear,
                                0.55f to pageColor.copy(alpha = 0.22f),
                                0.70f to pageColor.copy(alpha = 0.58f),
                                0.84f to pageColor.copy(alpha = 0.88f),
                                0.94f to pageColor.copy(alpha = 0.97f),
                                1.00f to pageColor,
                            ),
                        ),
                )
                if (isLiquidGlass) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.22f),
                                    1f to Color.Transparent,
                                ),
                            ),
                    )
                }
            }
            headerBody(
                Modifier.padding(
                    top = topBarContentPadding() + if (isReplayAnimatedHeader) 286.dp else 204.dp,
                    bottom = 18.dp,
                ),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Clear of the floating bar, which only a full-bleed sleeve runs under.
                .padding(top = if (bleed) 0.dp else topBarContentPadding(), bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (bleed && isLiquidGlassHero) {
                // Zenith atmospheric AlbumHero: pinned at top=0.dp on overscroll pull via zoomOnPull,
                // draw-layer parallax on scroll down, rendered immediately on frame 0 with continuous
                // 7-stop atmospheric vertical dissolve into palette.wash (zero hard seam or double jump).
                Box(
                    Modifier
                        .zoomOnPull(pull)
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val overlap = LIQUID_HERO_OVERLAP.roundToPx().coerceAtMost(placeable.height)
                            layout(placeable.width, placeable.height - overlap) { placeable.place(0, 0) }
                        }
                        .height(heroHeight)
                        .drawWithContent {
                            clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                                this@drawWithContent.drawContent()
                            }
                            val seam = 2.dp.toPx()
                            drawRect(
                                color = pageColor,
                                topLeft = Offset(0f, size.height - seam),
                                size = androidx.compose.ui.geometry.Size(size.width, seam * 2f),
                            )
                        },
                ) {
                    val staticCoverAlpha by animateFloatAsState(
                        targetValue = if (canvas != null) 0f else 1f,
                        animationSpec = tween(durationMillis = 400),
                        label = "liquid_hero_cover_alpha",
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .then(heroParallaxModifier)
                            .background(palette.elevated),
                    ) {
                        val fluidColors = generatedFluidColors
                        if (isLiquidGlass && generatedCoverMeta != null && fluidColors != null) {
                            // Text-free animated fluid header for generated playlist covers in Liquid Glass.
                            CompositionLocalProvider(
                                LocalArtworkMotion provides (!isNavigationTransitioning && !visualConfig.reduceMotion),
                            ) {
                                OrganicFluidBackground(
                                    modifier = Modifier.matchParentSize(),
                                    colors = fluidColors,
                                    animationSpeed = generatedCoverMeta.style.fluidAnimationSpeed(),
                                )
                            }
                        } else {
                            if (cardCoverRequest != null) {
                                AsyncImage(
                                    model = cardCoverRequest,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .matchParentSize()
                                        .graphicsLayer { if (canvas != null) alpha = staticCoverAlpha },
                                )
                            }
                            AsyncImage(
                                model = headerCoverRequest ?: headerCoverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                onState = { artFailed = it is AsyncImagePainter.State.Error },
                                modifier = Modifier
                                    .matchParentSize()
                                    .graphicsLayer { if (canvas != null) alpha = staticCoverAlpha },
                            )
                            canvas?.let { clip ->
                                CanvasArtworkPlayer(
                                    canvas = clip,
                                    isPlaying = !isNavigationTransitioning,
                                    bottomFade = FULL_BLEED_FADE_FRACTION,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        }
                    }

                    // Zenith 7-stop continuous atmospheric vertical dissolve into dominant artwork wash.
                    val page0 = pageColor.copy(alpha = 0f)
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to page0,
                                    0.40f to page0,
                                    0.55f to pageColor.copy(alpha = 0.18f),
                                    0.70f to pageColor.copy(alpha = 0.52f),
                                    0.84f to pageColor.copy(alpha = 0.84f),
                                    0.94f to pageColor.copy(alpha = 0.96f),
                                    1.00f to pageColor,
                                ),
                            ),
                    )

                    // Subtle top scrim so floating Liquid Glass controls remain crisp on bright art.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(heroHeight * 0.28f)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.22f),
                                    1f to Color.Transparent,
                                ),
                            ),
                    )
                }
            } else if (bleed) {
                Box(
                    Modifier
                        .zoomOnPull(pull)
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val height = (placeable.height - FULL_BLEED_TITLE_OVERLAP.roundToPx()).coerceAtLeast(0)
                            layout(placeable.width, height) { placeable.place(0, 0) }
                        }
                        .aspectRatio(1f)
                        .coverSharedElement(page.browseId, RoundedCornerShape(0.dp)),
                ) {
                    val staticCoverAlpha by animateFloatAsState(
                        targetValue = if (canvas != null) 0f else 1f,
                        animationSpec = tween(durationMillis = 400),
                        label = "bleed_cover_alpha",
                    )
                    AsyncImage(
                        model = headerCoverRequest ?: headerCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onState = { artFailed = it is AsyncImagePainter.State.Error },
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                if (canvas != null) alpha = staticCoverAlpha
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                            val t = i / FADE_CURVE_STOPS.toFloat()
                                            t to Color.Black.copy(alpha = 1f - smootherStep(t))
                                        },
                                        startY = size.height * (1f - FULL_BLEED_FADE_FRACTION),
                                        endY = size.height,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .background(palette.elevated),
                    )
                    canvas?.let { clip ->
                        CanvasArtworkPlayer(
                            canvas = clip,
                            isPlaying = !isNavigationTransitioning,
                            bottomFade = FULL_BLEED_FADE_FRACTION,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            } else Box(
                Modifier
                    .size(sleeveSize)
                    .shadow(SLEEVE_SHADOW, SLEEVE_SHAPE)
                    .coverSharedElement(page.browseId, SLEEVE_SHAPE)
                    .background(palette.elevated)
                    .thumbnailBorder(SLEEVE_SHAPE),
            ) {
                if (effectiveCover == null || artFailed) {
                    CoverPlaceholder(
                        icon = page.placeholderIcon(),
                        base = palette.elevated,
                        tint = palette.onBackgroundVariant,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                if (cardCoverRequest != null) {
                    AsyncImage(
                        model = cardCoverRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                AsyncImage(
                    model = headerCoverRequest ?: headerCoverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = { artFailed = it is AsyncImagePainter.State.Error },
                    modifier = Modifier.matchParentSize(),
                )
                canvas?.let { clip ->
                    CanvasArtworkPlayer(
                        canvas = clip,
                        isPlaying = !isNavigationTransitioning,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }

            headerBody(Modifier)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MelodicPlaylistHeader(
    page: DetailPage,
    songs: List<Song>,
    coverUrl: String?,
    palette: ArtworkPalette,
    ownerName: String,
    ownerAvatarUrl: String?,
    isUserCreated: Boolean,
    onBack: () -> Unit,
    onMore: () -> Unit,
    onToggleLibrary: (() -> Unit)?,
    onEditPlaylist: (() -> Unit)?,
    onReorderPlaylist: (() -> Unit)?,
    onDownload: () -> Unit,
    searchVisible: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    autoFocusSearch: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onCloseSearch: () -> Unit,
    onShuffle: () -> Unit,
    shuffleEnabled: Boolean,
    songSort: SongSort,
    onSongSortChange: (SongSort) -> Unit,
    onPlay: () -> Unit,
    isInLibrary: Boolean,
) {
    var showSortSheet by remember(page.browseId) { mutableStateOf(false) }
    var showShareSheet by remember(page.browseId) { mutableStateOf(false) }
    val context = LocalContext.current
    val downloadActive by Downloads.active.collectAsStateWithLifecycle()
    val downloadRequested by Downloads.requested.collectAsStateWithLifecycle()
    val activeCollectionDownloads by Downloads.collectionDownloadsInProgress.collectAsStateWithLifecycle()
    val downloadedSongs by Downloads.saved.collectAsStateWithLifecycle()
    val downloadedCollections by Downloads.collections.collectAsStateWithLifecycle()
    val collectionRecordId = Downloads.recordIdOf(page.browseId) ?: page.browseId
    val requestedIds = downloadRequested[page.browseId] ?: downloadRequested[collectionRecordId].orEmpty()
    val downloadProgress = if (requestedIds.isEmpty()) null else requestedIds.sumOf { id ->
        when (val state = downloadActive[id]) {
            is DownloadState.Running -> state.fraction.toDouble()
            else -> if (id in downloadedSongs) 1.0 else 0.0
        }
    }.toFloat() / requestedIds.size
    val isDownloading = page.browseId in activeCollectionDownloads || collectionRecordId in activeCollectionDownloads ||
        requestedIds.mapNotNull(downloadActive::get).any { it is DownloadState.Queued || it is DownloadState.Running }
    val downloadedCollection = downloadedCollections[page.browseId] ?: downloadedCollections[collectionRecordId]
    val isDownloaded = page.continuation == null && (
        downloadedCollection?.videoIds?.takeIf { it.isNotEmpty() }?.all { it in downloadedSongs }
            ?: (songs.isNotEmpty() && songs.all { it.videoId in downloadedSongs })
        )
    val creatorPlatformIcon = when {
        isUserCreated -> null
        page.browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PLAYLIST_PAGE_PREFIX) -> null
        page.browseId.contains("apple", ignoreCase = true) ||
            ownerName.contains("Apple Music", ignoreCase = true) ||
            page.subtitle.contains("Apple Music", ignoreCase = true) ->
            R.drawable.ic_platform_apple_music
        page.browseId.contains("spotify", ignoreCase = true) ||
            ownerName.equals("Spotify", ignoreCase = true) ||
            page.subtitle.contains("Spotify", ignoreCase = true) ->
            R.drawable.ic_platform_spotify
        page.browseId.startsWith("VL") || page.browseId.startsWith("PL") || page.browseId.startsWith("RD") ||
            page.creatorBrowseId?.startsWith("UC") == true || !page.browseId.startsWith("local:") ->
            R.drawable.ic_platform_youtube_music
        else -> null
    }
    var creatorAvatarFailed by remember(page.browseId, ownerAvatarUrl) { mutableStateOf(false) }
    val metadata = page.headerLines(songs.size, songs.playtime()).second
    val dominant = lerp(palette.background, palette.accent, 0.54f).copy(alpha = 0.94f)
    val searchRevealHeight by animateDpAsState(
        targetValue = if (searchVisible) 46.dp else 0.dp,
        animationSpec = tween(220),
        label = "melodic_playlist_search_reveal",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to dominant,
                    0.58f to lerp(dominant, MELODIC_PLAYLIST_BLACK, 0.70f),
                    1f to MELODIC_PLAYLIST_BLACK,
                ),
            )
            .padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MelodicTopAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                MelodicTopAction(Icons.Rounded.MoreVert, stringResource(R.string.more), onMore)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(searchRevealHeight).clipToBounds(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (searchRevealHeight > 0.dp) {
                MelodicPlaylistSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onFocusChanged = onSearchFocusChanged,
                    autoFocus = autoFocusSearch,
                    onAutoFocusConsumed = onAutoFocusConsumed,
                    onClose = onCloseSearch,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 20.dp, end = 20.dp).height(38.dp),
                )
            }
        }
        Box(
            Modifier
                .padding(top = 14.dp)
                .size(MelodicScale.detailArtworkSize)
                .shadow(18.dp, MelodicScale.detailArtworkShape)
                .clip(MelodicScale.detailArtworkShape)
                .background(Color(0xFF202024)),
        ) {
            if (coverUrl != null) AsyncImage(
                model = coverUrl,
                contentDescription = page.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = page.title,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
            color = Color.White,
            fontSize = MelodicScale.detailTitleSize,
            lineHeight = MelodicScale.detailTitleLineHeight,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val motionEntries by PlaylistMotionStore.entryMap.collectAsStateWithLifecycle()
        val resolvedDescription = remember(page.browseId, page.description, motionEntries) {
            val norm = page.browseId.trim().removePrefix("VL")
            (motionEntries[norm]?.description
                ?: motionEntries[page.browseId]?.description
                ?: page.description)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
        if (resolvedDescription != null) {
            var descExpanded by remember(page.browseId) { mutableStateOf(false) }
            Text(
                text = resolvedDescription,
                color = Color(0xFFB3B3B3),
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp)
                    .clickable { descExpanded = !descExpanded },
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(Color(0xFF29292E)),
                contentAlignment = Alignment.Center,
            ) {
                if (!ownerAvatarUrl.isNullOrBlank() && !creatorAvatarFailed) {
                    AsyncImage(
                        model = ownerAvatarUrl,
                        contentDescription = ownerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onState = { creatorAvatarFailed = it is AsyncImagePainter.State.Error },
                    )
                } else if (creatorPlatformIcon != null) {
                    Image(
                        painter = painterResource(creatorPlatformIcon),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFFB0B0B7), modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = ownerName,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 9.dp).weight(1f),
            )
        }
        if (metadata.isNotBlank()) {
            Text(
                text = metadata,
                color = MelodicScale.songSubtitleColor,
                fontSize = MelodicScale.songSubtitleSize,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            val isSubsonicPage = page.browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PREFIX)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isUserCreated && !page.browseId.startsWith("local:") && !isSubsonicPage) {
                    Box(
                        modifier = Modifier.size(MelodicScale.actionTouchTarget).clickable { onToggleLibrary?.invoke() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isInLibrary) {
                                com.music.bitchord.ui.melodic.MelodicMenuIcons.HeartFilled
                            } else {
                                com.music.bitchord.ui.melodic.MelodicMenuIcons.HeartOutline
                            },
                            contentDescription = stringResource(
                                if (isInLibrary) R.string.remove_from_library else R.string.add_to_library,
                            ),
                            tint = if (isInLibrary) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(MelodicScale.actionIconSize),
                        )
                    }
                }
                MelodicDownloadActionButton(
                    downloading = isDownloading,
                    downloaded = isDownloaded,
                    progress = downloadProgress,
                    onClick = { if (!isDownloaded) onDownload() },
                    modifier = Modifier.size(MelodicScale.actionTouchTarget),
                )
                if (!page.browseId.startsWith("local:") && !isSubsonicPage) MelodicPlaylistVectorAction(com.music.bitchord.ui.melodic.MelodicMenuIcons.Share, stringResource(R.string.share)) { showShareSheet = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(MelodicScale.actionTouchTarget).clickable(onClick = onShuffle), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_melodic_shuffle), stringResource(R.string.shuffle), tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White, modifier = Modifier.size(MelodicScale.actionIconSize))
                }
                Box(Modifier.size(MelodicScale.detailPlayButtonSize).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_melodic_play_outline), stringResource(R.string.play), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(MelodicScale.actionIconSize))
                }
            }
        }
        if (isUserCreated) {
            LazyRow(Modifier.fillMaxWidth().padding(top = 10.dp), contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onEditPlaylist?.let { item { MelodicActionPill(SfIcons.Pencil, stringResource(R.string.edit_playlist), it) } }
                onReorderPlaylist?.let { item { MelodicActionPill(SfIcons.Reorder, stringResource(R.string.reorder_songs), it) } }
                item { MelodicActionPill(null, stringResource(R.string.playlist_classify), onClick = { showSortSheet = true }, classify = true) }
            }
        }
    }
    if (showSortSheet) {
        com.music.bitchord.ui.melodic.MelodicSortBottomSheet(
            title = stringResource(R.string.sort_by),
            options = listOf(
                com.music.bitchord.ui.melodic.MelodicSortOption(SongSort.DATE_ADDED_DESC, stringResource(R.string.sort_date_added_toggle)),
                com.music.bitchord.ui.melodic.MelodicSortOption(SongSort.DEFAULT, stringResource(R.string.sort_default)),
                com.music.bitchord.ui.melodic.MelodicSortOption(SongSort.TITLE_ASC, stringResource(R.string.sort_title_ascending)),
                com.music.bitchord.ui.melodic.MelodicSortOption(SongSort.TITLE_DESC, stringResource(R.string.sort_title_descending)),
            ),
            selected = songSort,
            onSelect = onSongSortChange,
            onDismiss = { showSortSheet = false },
        )
    }
    if (showShareSheet) MelodicShareLinkSheet(title = page.title, url = "https://music.youtube.com/playlist?list=${page.browseId.removePrefix("VL")}", onShareApp = { sharePlaylist(context, page) }, onCopyLink = { showShareSheet = false }, onDismiss = { showShareSheet = false })
}

@Composable
private fun MelodicPlaylistSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    autoFocus: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onClose: () -> Unit,
    closeWhenEmpty: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
            onAutoFocusConsumed()
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = BitChordIcons.Search,
            contentDescription = stringResource(R.string.search),
            tint = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, color = Color.White),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).focusRequester(focusRequester).onFocusChanged { onFocusChanged(it.isFocused) },
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_in_playlist),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).clickable {
                if (query.isEmpty()) {
                    if (closeWhenEmpty) onClose()
                } else onQueryChange("")
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(if (query.isEmpty()) R.string.close_search else R.string.clear_search),
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun MelodicPlaylistSearchToolbar(
    palette: ArtworkPalette,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onMore: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    autoFocusSearch: Boolean,
    onAutoFocusConsumed: () -> Unit,
) {
    val dominant = lerp(palette.background, palette.accent, 0.54f).copy(alpha = 0.94f)
    Column(
        Modifier.fillMaxWidth().background(
            Brush.verticalGradient(
                0f to dominant,
                0.45f to lerp(dominant, MELODIC_PLAYLIST_BLACK, 0.72f),
                1f to MELODIC_PLAYLIST_BLACK,
            ),
        ).padding(bottom = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MelodicTopAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack)
            MelodicPlaylistSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onFocusChanged = onFocusChanged,
                autoFocus = autoFocusSearch,
                onAutoFocusConsumed = onAutoFocusConsumed,
                onClose = {},
                closeWhenEmpty = false,
                modifier = Modifier.weight(1f).height(38.dp),
            )
            MelodicTopAction(Icons.Rounded.MoreVert, stringResource(R.string.more), onMore)
        }
    }
}

@Composable
private fun MelodicPlaylistVectorAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(MelodicScale.actionTouchTarget).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(MelodicScale.actionIconSize))
    }
}

@Composable
private fun MelodicPlaylistVectorAction(painter: androidx.compose.ui.graphics.painter.Painter, description: String, onClick: () -> Unit) {
    Box(Modifier.size(MelodicScale.actionTouchTarget).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painter, description, tint = Color.White, modifier = Modifier.size(MelodicScale.actionIconSize))
    }
}

@Composable
private fun MelodicActionPill(icon: ImageVector?, label: String, onClick: () -> Unit, classify: Boolean = false) {
    Row(Modifier.height(36.dp).clip(CircleShape).background(Color(0xFF202024)).clickable(onClick = onClick).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (classify) Icon(painterResource(R.drawable.ic_melodic_classify), null, tint = Color.White, modifier = Modifier.size(18.dp)) else icon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MelodicTopAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape)
            .background(Color(0xFF1F1F23).copy(alpha = 0.86f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MelodicPlaylistTrackRow(
    song: Song,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    downloadState: Map<String, DownloadState>,
    downloadedSongs: Map<String, String>,
) {
    Row(
        Modifier.fillMaxWidth().height(MelodicScale.trackRowHeight).clickable(onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(MelodicScale.trackArtworkSize).clip(MelodicScale.trackArtworkShape).background(Color(0xFF222226)),
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(song.title, color = Color.White, fontSize = MelodicScale.songTitleSize, lineHeight = MelodicScale.songTitleLineHeight, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val downloadStatus = melodicDownloadStatus(song.videoId, downloadState, downloadedSongs)
            if (song.artist.isNotBlank() || song.isExplicit == true || downloadStatus != MelodicDownloadStatus.NONE) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MelodicTrackDownloadBadge(song.videoId, downloadState, downloadedSongs)
                if (song.isExplicit == true) MelodicExplicitBadge()
                if (song.artist.isNotBlank()) {
                    Text(
                        text = song.artist,
                        color = MelodicScale.songSubtitleColor,
                        fontSize = MelodicScale.songSubtitleSize,
                        lineHeight = MelodicScale.songSubtitleLineHeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(onClick = onLongClick, modifier = Modifier.size(MelodicScale.actionTouchTarget)) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.more), tint = Color(0xFFB0B0B7), modifier = Modifier.size(20.dp))
        }
    }
    HorizontalDivider(Modifier.padding(start = 78.dp, end = 18.dp), color = Color.White.copy(alpha = 0.07f), thickness = 0.5.dp)
}

private fun sharePlaylist(context: android.content.Context, page: DetailPage) {
    val shareUrl = "https://music.youtube.com/playlist?list=${page.browseId.removePrefix("VL")}"
    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, shareUrl)
    }
    context.startActivity(android.content.Intent.createChooser(sendIntent, page.title).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * The filter box, shown under the header while the top bar's search button is on.
 *
 * Live rather than submit-on-enter, and for the same reason the Local Music
 * one is (see `LocalSearchField`): the list it narrows is already in memory, so
 * there is nothing for a submit action to wait for.
 *
 * Glass rather than a filled field — it is one of the header's controls that
 * happens to be typed into, and it sits close enough to the circles that a
 * Material text field beside them would read as a different app's furniture.
 */
@Composable
private fun DetailSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    palette: ArtworkPalette,
    type: BrowseType,
) {
    // Opened by a tap on a button, which is as clear a statement of intent as
    // the keyboard is going to get — so it comes up with the field rather than
    // making the tap land twice. Once only: see [autoFocus]'s owner.
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focus.requestFocus()
            onFocused()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_GUTTER)
            .padding(bottom = 10.dp)
            .height(46.dp)
            .liquidGlassControlSurface(
                shape = PILL_SHAPE,
                preset = OpticalLensPreset.PLAYER_CONTROL,
                useLightOnDarkVeil = true,
                editorialFallbackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                editorialBorderColor = Color.White.copy(alpha = 0.10f),
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = BitChordIcons.Search,
            contentDescription = null,
            tint = palette.onBackgroundVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_this_list),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.onBackground),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                // Clearing and closing are the same gesture: an empty filter
                // showing an unfiltered list is a row of furniture with nothing
                // left to do.
                .clickable { if (query.isEmpty()) onClose() else onQueryChange("") },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(
                    if (query.isEmpty()) R.string.close_search else R.string.clear_search,
                ),
                tint = palette.onBackgroundVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

internal fun List<Song>.sortedForDetail(sort: SongSort): List<Song> = when (sort) {
    SongSort.DEFAULT -> this
    // Untagged rows go after the tagged ones, in the order they already had,
    // rather than interleaving at the head; a page with no tags at all is
    // left exactly as it came.
    SongSort.TRACK_NUMBER -> if (none { it.trackNumber != null }) {
        this
    } else {
        withIndex()
            .sortedWith(
                compareBy<IndexedValue<Song>> { (_, song) -> song.trackNumber ?: Int.MAX_VALUE }
                    .thenBy { (position, _) -> position },
            )
            .map { it.value }
    }
    SongSort.TITLE_ASC -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    SongSort.TITLE_DESC -> sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
    // A catalogue row carries no added date, so its place in the running
    // order stands in for one: a playlist is appended to as songs are added,
    // and reversed that puts the most recent addition on top. Rows that do
    // carry a MediaStore timestamp — device tracks, downloads — are dated
    // properly, with the position order left to break the ties.
    SongSort.DATE_ADDED_ASC -> withIndex()
        .sortedWith(
            compareBy<IndexedValue<Song>> { (_, song) ->
                song.localDateAddedSeconds ?: Long.MAX_VALUE
            }.thenBy { (position, _) -> position },
        )
        .map { it.value }
    SongSort.DATE_ADDED_DESC -> withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<Song>> { (_, song) ->
                song.localDateAddedSeconds ?: Long.MIN_VALUE
            }.thenByDescending { (position, _) -> position },
        )
        .map { it.value }
}

/**
 * The rows a typed query leaves standing, each still carrying its place in the
 * full list — see the track numbers on an album, which are the release's own
 * and not positions in whatever the filter left.
 */
internal fun List<Song>.matching(query: String): List<IndexedValue<Song>> {
    val all = withIndex().toList()
    if (query.isBlank()) return all
    return all.filter { (_, song) -> song.matchesSearch(query) }
}

/**
 * An artist: their name across the foot of the photo [PageBackground] is
 * drawing behind this.
 *
 * The photograph itself is not here — it is pinned behind the list while this
 * scrolls over it. What this item holds in its place is a spacer of exactly
 * the picture's height, which is what keeps the two in step: the list
 * reserves the room, the background fills it.
 */
@Composable
private fun ArtistHeader(
    page: DetailPage,
    palette: ArtworkPalette,
    artHeight: Dp,
    appleArt: AppleArtistArt?,
    signature: ArtistSignature?,
) {
    Box(Modifier.fillMaxWidth()) {
        Spacer(Modifier.fillMaxWidth().height(artHeight + HEADER_DROP - ARTIST_HEADER_LIFT))
        val logoUrl = appleArt?.logoUrl
        // Secondary provider: drawn only when Apple has no title logo.
        val signatureUrl = signature?.imageUrl.takeIf { logoUrl == null }
        val imageUrl = logoUrl ?: signatureUrl
        // Signature vectors are dark ink on transparency — over a dark artist
        // photo they vanish, so they are tinted white like the web UI's
        // inverted plate. Scanned photos (jpeg/png) keep their own pixels:
        // tinting an opaque light scan would flatten it into a white blob.
        val tint = if (logoUrl == null && signature?.format == "svg") {
            ColorFilter.tint(Color.White)
        } else {
            null
        }
        // Whether the logo has actually been drawn. Until it has — a first fetch
        // of an Apple logo is a few hundred KB the CDN may still be resizing — the
        // name stands in for it, so the header is never left with nothing in it.
        var logoShown by remember(imageUrl) { mutableStateOf(false) }
        if (imageUrl != null) {
            val context = LocalPlatformContext.current
            var attempt by remember(imageUrl) { mutableIntStateOf(0) }
            var failed by remember(imageUrl) { mutableStateOf(false) }
            val isSignatureSvg = logoUrl == null && signature?.format == "svg"
            // Scanned paper (jpeg/png) goes through the ink transformation
            // (white paper to transparency, strokes to white); vectors are
            // tinted at draw time instead.
            val isSignatureScan = logoUrl == null && signature != null && !isSignatureSvg
            val aspect = (if (logoUrl != null) appleArt?.logoAspect else signature?.aspect)
                ?.coerceIn(0.4f, 6f) ?: 1f
            // Remembered, and at the size the URL already names: nothing about the
            // load waits on layout to decide how big to decode, and a recomposition
            // can't hand Coil a new request that cancels the one in flight.
            // Vectors decode small (Charlie Puth's is 213px) and would upscale
            // ~3x into a blur, so SVGs render large; rasters keep ORIGINAL
            // since decoding past their pixels only spends memory.
            val request = remember(imageUrl, attempt) {
                ImageRequest.Builder(context).data(imageUrl).apply {
                    if (isSignatureSvg) {
                        size(SVG_DECODE_WIDTH, (SVG_DECODE_WIDTH / aspect).roundToInt())
                    } else {
                        size(coil3.size.Size.ORIGINAL)
                    }
                    if (isSignatureScan) transformations(SignatureInkTransformation)
                }.build()
            }
            // A dropped fetch gets two more tries before the name is left in place.
            LaunchedEffect(failed) {
                if (failed && attempt < LOGO_RETRIES) {
                    delay(LOGO_RETRY_DELAY_MS)
                    failed = false
                    attempt++
                }
            }
            // Apple's own title logo stands in for the name, laid over its photo.
            // Capped in height as well as width: a logo set on two or three
            // lines is nearly square, and by width alone it would swallow the
            // photograph it is meant to sit on. A signature is a panoramic ink
            // strip and reads best smaller than a title logo.
            val isSignature = logoUrl == null && signature != null
            val sizeFactor = if (isSignature) SIGNATURE_SCALE else 1f
            val maxLogoHeight = artHeight * ARTIST_LOGO_MAX_HEIGHT * sizeFactor
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).secondaryExitFade(100),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            AsyncImage(
                model = request,
                contentDescription = page.title,
                contentScale = ContentScale.Fit,
                colorFilter = tint,
                onState = { state ->
                    when (state) {
                        is AsyncImagePainter.State.Success -> logoShown = true
                        is AsyncImagePainter.State.Error -> {
                            val cause = (state as? AsyncImagePainter.State.Error)
                                ?.result?.throwable?.let { "${it.javaClass.simpleName}: ${it.message}" }
                            Log.d("ArtistHeader", "image load failed: $imageUrl attempt $attempt cause=$cause")
                            failed = true
                        }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .padding(top = 14.dp, bottom = if (isSignature) 6.dp else 20.dp)
                    // Sized from the incoming width in layout rather than through a
                    // BoxWithConstraints, which would subcompose the image.
                    .layout { measurable, constraints ->
                        val widest = constraints.maxWidth * ARTIST_LOGO_WIDTH * sizeFactor
                        val height = minOf(widest / aspect, maxLogoHeight.toPx()).roundToInt()
                        val width = (height * aspect).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { placeable.place(0, 0) }
                    },
            )
            if (isSignature && logoShown) {
                SignedByCaption(
                    name = page.title,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = HEADER_GUTTER).padding(bottom = 20.dp),
                )
            }
            }
        }
        if (!logoShown) Text(
            text = page.title,
            style = MaterialTheme.typography.displayLarge,
            color = palette.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .secondaryExitFade(100)
                // Bottom is half the top inset — the stats pills (or, absent
                // those, the action row) sit closer under the name than the
                // name sits under the artwork.
                .padding(start = HEADER_GUTTER, end = HEADER_GUTTER, top = 14.dp, bottom = 7.dp),
        )
    }
}

/**
 * Everything on an artist page that is colour rather than words: the photo,
 * with its foot dissolved into the solid [ArtworkPalette.wash] the page is
 * painted in. A release page has no such layer — its sleeve is framed.
 *
 * A layer of its own so the list can be scrolled over it rather than carry it.
 * It follows the scroll instead of being scrolled: the list owns the gesture
 * and reserves the room, and the picture is offset to follow whatever the list
 * did with item zero. Read in a placement block, so a scroll moves it without
 * recomposing anything.
 *
 * The join used to be hidden by a live blur laid across it, re-run on every
 * frame of every scroll. A blurred copy of the sleeve does the same job here
 * drawn once: nothing about it changes as the page moves, so it is rasterised
 * on the first frame and only composited after that.
 */
@Composable
private fun PageBackground(
    page: DetailPage,
    palette: ArtworkPalette,
    canvas: CanvasArtwork?,
    artHeight: Dp,
    listState: LazyListState,
    heroUrl: String? = null,
    pull: () -> Float = { 0f },
    isNavigationTransitioning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    // Not under a canvas: a still blurred over the foot of a moving clip would
    // freeze the bottom of the video into the wrong picture.
    val softenFoot = canvas == null && !reduceDynamicBlur &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val art = heroUrl ?: page.thumbnailUrl.artworkAt(HEADER_ART_PX)

    Box(modifier.clipToBounds()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(artHeight)
                .offset { IntOffset(0, listState.headerTop(artHeight.toPx()).roundToInt()) }
                .zoomBackgroundOnPull(pull)
                .coverSharedElement(page.browseId, RoundedCornerShape(0.dp)),
        ) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Transparent),
            )

            // Above the still art but below the scrim, so the scrim that
            // settles the header into the page still sits over it. Always
            // running: unlike the player's sleeve there is no transport here
            // to follow, and the page is only up while it's being read.
            canvas?.let { clip ->
                CanvasArtworkPlayer(
                    canvas = clip,
                    isPlaying = !isNavigationTransitioning,
                    modifier = Modifier.matchParentSize(),
                )
            }

            // The same sleeve, blurred and faded in over the lower half, so the
            // picture loses its detail before it loses its colour — a merge
            // rather than a fade to a flat tint. The same request as the sharp
            // copy, so it is a memory-cache hit and lands on the same frame.
            if (softenFoot) {
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        // Offscreen so the mask cuts the blurred result rather
                        // than each draw beneath it.
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(SOFT_FOOT_MASK, blendMode = BlendMode.DstIn)
                        }
                        // Rectangle keeps the edges clamped to the picture's own
                        // colour rather than fading to transparent at the foot.
                        .blur(SOFT_FOOT_BLUR, BlurredEdgeTreatment.Rectangle),
                )
            }

            // Ends on the page colour at full strength, so there is no edge
            // left where the artwork stops. Eased rather than run straight: a
            // gradient that changes slope at a stop shows a line at that stop,
            // however close the colours either side of it are.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            0.65f to palette.wash.copy(alpha = 0.30f),
                            0.82f to palette.wash.copy(alpha = 0.72f),
                            0.94f to palette.wash.copy(alpha = 0.95f),
                            1.00f to palette.wash,
                        ),
                    ),
            )
        }
    }
}

/**
 * Where the top of the artwork currently is.
 *
 * The list is the one being scrolled; the background only has to agree with it.
 * While the header is item zero and on screen, how far it has been scrolled off
 * the top is exactly the offset the picture behind it needs. Once it isn't,
 * there is nothing to agree with, and the picture parks two artwork-heights up
 * — far enough that no part of it comes back down.
 */
private fun LazyListState.headerTop(artHeightPx: Float): Float =
    if (firstVisibleItemIndex == 0) -firstVisibleItemScrollOffset.toFloat() else -artHeightPx * 2f

/** Where the blurred copy starts to show and where it has fully taken over. */
private val SOFT_FOOT_MASK = Brush.verticalGradient(
    0.55f to Color.Transparent,
    0.85f to Color.Black,
)

/**
 * Wide enough that no shapes survive where the blurred copy is at full
 * strength — a blur that leaves them reads as a blurred photograph, and a
 * blurred photograph next to a flat colour is still two surfaces.
 */
private val SOFT_FOOT_BLUR = 48.dp

/**
 * Shuffle • Play • Star — the artist page's action row, as Apple Music lays
 * it out: a large Play circle with a small glass circle either side.
 *
 * The star is the page's existing subscribe toggle. Where the page offers none
 * (a guest) it stays, greyed out and untappable, so Play keeps the middle.
 */
@Composable
private fun ActionRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    bottomSpace: Dp = 22.dp,
    /** The artist header's subscribe state, or null where it isn't offered. */
    subscription: SubscriptionState? = null,
    onToggleSubscription: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_GUTTER)
            .padding(bottom = bottomSpace),
        horizontalArrangement = Arrangement.spacedBy(ARTIST_ACTION_GAP, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = BitChordIcons.Shuffle,
            contentDescription = stringResource(R.string.shuffle),
            onClick = onShuffle,
            haptic = Haptic.Resume,
            size = ARTIST_SIDE_BUTTON,
        )

        PlayCircle(
            onClick = onPlay,
            size = ARTIST_PLAY_BUTTON,
            iconScale = ARTIST_PLAY_ICON_SCALE,
            containerColor = Color.White,
            iconColor = Color.Black,
        )

        if (subscription != null) {
            CircleIconButton(
                icon = if (subscription.subscribed) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = stringResource(
                    if (subscription.subscribed) R.string.unsubscribe else R.string.subscribe,
                ),
                onClick = { onToggleSubscription?.invoke() },
                haptic = if (subscription.subscribed) Haptic.ToggleOff else Haptic.ToggleOn,
                size = ARTIST_SIDE_BUTTON,
            )
        } else {
            CircleIconButton(
                icon = Icons.Rounded.StarBorder,
                contentDescription = stringResource(R.string.subscribe),
                onClick = {},
                size = ARTIST_SIDE_BUTTON,
                enabled = false,
            )
        }
    }
}

/**
 * A labelled pill in the release page's action row. [filled] is Play: white
 * with black content, so the primary action survives every palette, filling
 * whatever width the row leaves it. Otherwise it wears the light veil and glass
 * rim of the circles beside it — Shuffle, on a page with no Add to sit opposite.
 */
@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    filled: Boolean,
    isLiquidGlass: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
) {
    // Resume rather than a flat tap: both start a queue, and the rising pair
    // says so.
    val haptics = rememberHaptics()
    val content = if (filled) Color.Black else MaterialTheme.colorScheme.onSurface
    var fontScale by remember(label) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    Row(
        modifier = modifier
            .glassJelly(GLASS_JELLY_PRESS_WIDE)
            .height(size)
            .clip(CircleShape)
            .then(
                if (filled) {
                    Modifier.background(Color.White)
                } else if (isLiquidGlass) {
                    Modifier.liquidGlassControlSurface(
                        shape = CircleShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        useLightOnDarkVeil = true,
                        castShadow = false,
                        editorialFallbackColor = Color.White.copy(alpha = LIGHT_FILL_ALPHA),
                        editorialBorderColor = Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA),
                    )
                } else {
                    Modifier
                        .background(Color.White.copy(alpha = LIGHT_FILL_ALPHA))
                        .border(0.5.dp, Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA), CircleShape)
                },
            )
            .clickable {
                haptics.play(Haptic.Resume)
                onClick()
            }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.let { it.copy(fontSize = it.fontSize * fontScale) },
            color = content,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { if (it.hasVisualOverflow && fontScale > 0.6f) fontScale -= 0.07f },
        )
    }
}

/**
 * The artist page's Play: a solid high-contrast white circle with a crisp
 * black play triangle, independent of the hero photo's dominant colour.
 */
@Composable
private fun PlayCircle(
    onClick: () -> Unit,
    size: Dp,
    iconScale: Float,
    containerColor: Color = Color.White,
    iconColor: Color = Color.Black,
) {
    val haptics = rememberHaptics()
    val description = stringResource(R.string.play)
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val isLight = !visualConfig.darkTheme
    Box(
        modifier = Modifier
            .glassJelly()
            .shadow(
                elevation = if (isLight) 6.dp else 4.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.28f),
                spotColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.28f),
            )
            .size(size)
            .clip(CircleShape)
            .then(if (isLiquidGlass) Modifier.liquidGlassRim(CircleShape) else Modifier)
            .clickable {
                haptics.play(Haptic.Resume)
                onClick()
            }
            .drawWithContent {
                drawCircle(containerColor)
                val box = this.size.minDimension * iconScale
                val unit = box / 24f
                val origin = Offset((this.size.width - box) / 2f, (this.size.height - box) / 2f)
                val triangle = androidx.compose.ui.graphics.Path().apply {
                    moveTo(origin.x + 6.8f * unit, origin.y + 4.8f * unit)
                    lineTo(origin.x + 19.2f * unit, origin.y + 12f * unit)
                    lineTo(origin.x + 6.8f * unit, origin.y + 19.2f * unit)
                    close()
                }
                drawPath(triangle, iconColor)
                // The same round-joined pen the icon is drawn with.
                drawPath(
                    triangle,
                    iconColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2f * unit,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
                if (isLiquidGlass) {
                    val strokePx = 1.15.dp.toPx()
                    drawCircle(
                        brush = if (isLight) {
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.78f),
                                0.55f to Color.Black.copy(alpha = 0.08f),
                                1.0f to Color.Black.copy(alpha = 0.14f),
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.78f),
                                0.45f to Color.White.copy(alpha = 0.16f),
                                1.0f to Color.White.copy(alpha = 0.30f),
                            )
                        },
                        radius = (this.size.minDimension - strokePx) * 0.5f,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx),
                    )
                }
            }
            .semantics { contentDescription = description },
    )
}

/**
 * Small circular icon-only button — Shuffle and its partner either side of
 * Play, on both the release and the artist page. A light veil with a hairline
 * edge, Apple's look for these, rather than the dark glass.
 */
@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    haptic: Haptic = Haptic.Tap,
    size: Dp = 50.dp,
    /**
     * False greys the button out and stops it taking taps, for an action the
     * page offers but this user can't take — a guest's Add or Subscribe.
     * Dimmed rather than dropped, so the row keeps its shape.
     */
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val haptics = rememberHaptics()
    Box(
        modifier = Modifier
            .then(if (enabled) Modifier.glassJelly() else Modifier)
            .size(size)
            .alpha(if (enabled) 1f else DISABLED_ACTION_ALPHA)
            .liquidGlassControlSurface(
                shape = CircleShape,
                preset = OpticalLensPreset.PLAYER_CONTROL,
                useLightOnDarkVeil = true,
                castShadow = false,
                editorialFallbackColor = Color.White.copy(alpha = LIGHT_FILL_ALPHA),
                editorialBorderColor = Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA),
            )
            .clickable(enabled = enabled) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.44f),
        )
    }
}

@Composable
private fun ReleaseDownloadButton(
    downloading: Boolean,
    downloaded: Boolean,
    progress: Float,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    val iconTint = MaterialTheme.colorScheme.onSurface
    val description = stringResource(
        when {
            downloading -> R.string.cancel
            downloaded -> R.string.downloaded
            else -> R.string.download_all
        },
    )
    Box(
        modifier = Modifier
            .size(RELEASE_SIDE_BUTTON)
            .then(if (downloading || !downloaded) Modifier.glassJelly() else Modifier)
            .liquidGlassControlSurface(
                shape = CircleShape,
                preset = OpticalLensPreset.PLAYER_CONTROL,
                useLightOnDarkVeil = true,
                castShadow = false,
                editorialFallbackColor = Color.White.copy(alpha = LIGHT_FILL_ALPHA),
                editorialBorderColor = Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA),
            )
            .clickable(enabled = !downloaded) {
                haptics.play(if (downloading) Haptic.Tap else Haptic.Resume)
                onClick()
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when {
            downloading -> CircularProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = iconTint,
            )
            downloaded -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            else -> Canvas(Modifier.size(24.dp)) {
                val scale = size.minDimension / 24f
                val stroke = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val arrow = Path().apply {
                    moveTo(12f * scale, 5f * scale)
                    lineTo(12f * scale, 19f * scale)
                }
                val leftWing = Path().apply {
                    moveTo(18f * scale, 13f * scale)
                    lineTo(12f * scale, 19f * scale)
                }
                val rightWing = Path().apply {
                    moveTo(6f * scale, 13f * scale)
                    lineTo(12f * scale, 19f * scale)
                }
                drawPath(path = arrow, color = iconTint, style = stroke)
                drawPath(path = leftWing, color = iconTint, style = stroke)
                drawPath(path = rightWing, color = iconTint, style = stroke)
            }
        }
    }
}

/** "1.2M subscribers" and "3.4M monthly listeners", off the artist header. */
@Composable
private fun ArtistStatsRow(
    subscriberCountText: String?,
    monthlyListenerCount: String?,
    palette: ArtworkPalette,
) {
    // Stacked and left-aligned with the text under it, since this now sits in
    // the About section rather than across the header.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ARTIST_CONTENT_GUTTER, end = ARTIST_CONTENT_GUTTER, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        // YouTube's own count text already reads "1.2M subscribers" in full,
        // so only the number is kept and the label re-said in the app's own
        // words — the one way to fit both stats on one line on a narrow
        // screen without either wrapping into two.
        subscriberCountText?.let {
            StatChip(
                icon = Icons.Rounded.Person,
                text = stringResource(R.string.subscribers, it.substringBefore(' ')),
                palette = palette,
            )
        }
        monthlyListenerCount?.let {
            StatChip(
                icon = Icons.Rounded.GraphicEq,
                text = stringResource(R.string.monthly_listeners, it.substringBefore(' ')),
                palette = palette,
            )
        }
    }
}

@Composable
private fun StatChip(icon: ImageVector, text: String, palette: ArtworkPalette) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .lightweightLiquidGlass(
                shape = CircleShape,
                fallbackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.onBackgroundVariant,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = palette.onBackgroundVariant,
        )
    }
}

/**
 * YouTube's own editorial note for a release or an artist, collapsed to a
 * few lines with a tap to read the rest — the same "About" block Apple
 * Music and YouTube Music itself show under the header.
 *
 * Whether there's anything to expand is only knowable once the text has
 * been laid out at the collapsed line count, so the "More" toggle is held
 * back until that measurement says the clipped text actually lost
 * something — otherwise a two-line bio would show a toggle with nothing
 * behind it to reveal.
 */
/** "Signed by **Name**" — the artist's name in bold, whatever order the language puts it in. */
@Composable
private fun SignedByCaption(
    name: String,
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
) {
    val signed = stringResource(R.string.signed_by, name)
    val nameAt = signed.indexOf(name)
    Text(
        text = buildAnnotatedString {
            append(signed)
            if (nameAt >= 0) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), nameAt, nameAt + name.length)
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.onBackground.copy(alpha = 0.8f),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * The handwritten signature with its signed-by line, closing the About section of an artist whose
 * header already carries Apple's title logo.
 */
@Composable
private fun AboutSignature(
    signature: ArtistSignature,
    name: String,
    palette: ArtworkPalette,
    horizontalPadding: Dp,
) {
    val context = LocalPlatformContext.current
    val isSvg = signature.format == "svg"
    val aspect = signature.aspect.coerceIn(0.4f, 6f)
    val request = remember(signature.imageUrl) {
        ImageRequest.Builder(context).data(signature.imageUrl).apply {
            if (isSvg) {
                size(SVG_DECODE_WIDTH, (SVG_DECODE_WIDTH / aspect).roundToInt())
            } else {
                size(coil3.size.Size.ORIGINAL)
                transformations(SignatureInkTransformation)
            }
        }.build()
    }
    var loaded by remember(signature.imageUrl) { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
        horizontalAlignment = Alignment.Start,
    ) {
        AsyncImage(
            model = request,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            colorFilter = if (isSvg) ColorFilter.tint(Color.White) else null,
            onState = { if (it is AsyncImagePainter.State.Success) loaded = true },
            modifier = Modifier
                .padding(top = 20.dp, bottom = 6.dp)
                .height(ABOUT_LOGO_HEIGHT)
                .aspectRatio(aspect),
        )
        if (loaded) SignedByCaption(name = name, palette = palette, textAlign = TextAlign.Start)
    }
}

@Composable
private fun AboutSection(
    title: String,
    text: String?,
    palette: ArtworkPalette,
    horizontalPadding: Dp = ABOUT_GUTTER,
    /** Drawn under the text. */
    stats: (@Composable () -> Unit)? = null,
    /** Drawn last, under the stats. */
    footer: (@Composable () -> Unit)? = null,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackground,
            modifier = Modifier.padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 2.dp,
                bottom = 6.dp,
            ),
        )
        if (text != null) Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = palette.onBackgroundVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result -> if (!expanded) clipped = result.hasVisualOverflow },
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = horizontalPadding)
                .let { m -> if (clipped || expanded) m.clickable { expanded = !expanded } else m },
        )
        if (clipped || expanded) {
            Text(
                text = stringResource(if (expanded) R.string.less else R.string.more),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier
                    .padding(horizontal = horizontalPadding, vertical = 4.dp)
                    .clickable { expanded = !expanded },
            )
        }
        if (stats != null) {
            Spacer(Modifier.height(if (text != null) 12.dp else 4.dp))
            stats()
        }
        footer?.invoke()
    }
}

@Composable
private fun SectionHeading(
    title: String,
    palette: ArtworkPalette,
    onShowAll: (() -> Unit)? = null,
    horizontalPadding: Dp = PAGE_GUTTER,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 10.dp,
                bottom = 8.dp,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onBackground,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onShowAll != null) {
            Text(
                text = stringResource(R.string.show_all),
                style = MaterialTheme.typography.titleSmall,
                color = palette.accent,
                modifier = Modifier
                    .clickable(onClick = onShowAll)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Compact row used inside the artist song grid; no swipe, to keep the
 *  horizontal pager's gestures unambiguous. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactSongRow(
    song: Song,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    downloadedTint: Color? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.trackArtSize(48.dp, song.isVideo)) {
            AsyncImage(
                model = song.artworkAt(ROW_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .thumbnailBorder(RoundedCornerShape(7.dp))
                    .background(palette.elevated),
            )
            if (isCurrent && isPlaying) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            ExplicitSongTitle(
                song = song,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) palette.accent else palette.onBackground,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (downloadedTint != null) {
            DownloadedBadge(song.videoId, downloadedTint)
        }
        RowMoreButton(onClick = onLongPress, tint = palette.onBackgroundVariant)
    }
}

/**
 * A row under "Suggested" — a track YouTube offers to round the playlist
 * out but that was never added. [onAdd] is the point of the row, so it gets
 * the trailing spot a track already on the playlist spends on "more"; the
 * long-press sheet is still one gesture away for anything else.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestedSongRow(
    song: Song,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onAdd: () -> Unit,
    downloadedTint: Color? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .longPressMenuClickable(
                onClick = onClick,
                onLongClick = onLongPress,
                liftPadding = PaddingValues(horizontal = PAGE_GUTTER),
            )
            .padding(horizontal = PAGE_GUTTER, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.trackArtSize(52.dp, song.isVideo)) {
            AsyncImage(
                model = song.artworkAt(ROW_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .thumbnailBorder(RoundedCornerShape(8.dp))
                    .background(palette.elevated),
            )
            if (isCurrent && isPlaying) SearchPlayingBars(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            ExplicitSongTitle(
                song = song,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) palette.accent else palette.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (downloadedTint != null) {
            DownloadedBadge(song.videoId, downloadedTint)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.16f))
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.add_to_playlist),
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * The newest release on an artist's shelves — an album, or a single or EP that
 * came out after it. Playlists, videos and related artists share these shelves
 * and are skipped: only an `MPRE…` browse id is a release.
 *
 * Newest by the year in the card's subtitle, which is all a shelf item says
 * about when. Ties and releases with no year keep YouTube's own order, which
 * lists albums first.
 */
private fun List<HomeShelf>.topRelease(): ShelfItem? =
    asSequence()
        .flatMap { it.items.asSequence() }
        .filter { it.browseId?.startsWith("MPRE") == true }
        .withIndex()
        .maxWithOrNull(
            compareBy<IndexedValue<ShelfItem>> { it.value.releaseYear() ?: 0 }
                .thenByDescending { it.index },
        )?.value

private val RELEASE_YEAR = Regex("""\b(19|20)\d{2}\b""")

private fun ShelfItem.releaseYear(): Int? =
    RELEASE_YEAR.find(subtitle)?.value?.toIntOrNull()

/** "Recent Single" and "Recent EP" where the card says so, otherwise "Recent Album". */
@androidx.annotation.StringRes
private fun ShelfItem.recentLabel(): Int {
    val kind = subtitle.lowercase()
    return when {
        kind.contains("single") -> R.string.recent_single
        Regex("""\bep\b""").containsMatchIn(kind) -> R.string.recent_ep
        else -> R.string.recent_album
    }
}

/**
 * The artist page's top-release card: sleeve, what it is and when, and its
 * title, in a squircle panel the width of the page.
 *
 * Proportioned off Apple Music's: a 24pt continuous corner, a 96pt sleeve 12pt
 * in from the edge, the text 12pt after it, and a 32pt add button 19pt in
 * from the end. The panel and its button are a light veil with a light
 * hairline, as Apple's containers read slightly white against the page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopReleaseCard(
    item: ShelfItem,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    /** Whether the album is in the library; null while that is still being read. */
    saved: Boolean?,
    /** Null hides the button. */
    onToggleSaved: (() -> Unit)?,
) {
    val shape = remember { RoundedCornerShape(TOP_RELEASE_CORNER).continuous() }
    // Concentric with the panel: its corner less the inset the sleeve sits at.
    val coverShape = remember { RoundedCornerShape(TOP_RELEASE_CORNER - TOP_RELEASE_INSET).continuous() }
    val haptics = rememberHaptics()
    val hasButton = onToggleSaved != null && saved != null
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ARTIST_CONTENT_GUTTER)
            .padding(top = 4.dp, bottom = 22.dp)
            .liquidGlassControlSurface(
                shape = shape,
                preset = OpticalLensPreset.MENU_PANEL,
                useLightOnDarkVeil = true,
                castShadow = false,
                editorialFallbackColor = Color.White.copy(alpha = LIGHT_FILL_ALPHA),
                editorialBorderColor = Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA),
            )
            .longPressMenuClickable(onClick = openCard, onLongClick = onLongPress)
            .padding(
                start = TOP_RELEASE_INSET,
                top = TOP_RELEASE_INSET,
                bottom = TOP_RELEASE_INSET,
                end = if (hasButton) 19.dp else TOP_RELEASE_INSET,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
            contentDescription = null,
            modifier = Modifier
                .size(96.dp)
                .clip(coverShape)
                .coverSharedElement(item.browseId, coverShape, cardToken)
                .border(1.dp, Color.White.copy(alpha = TOP_RELEASE_COVER_EDGE_ALPHA), coverShape)
                .background(palette.elevated),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // The lines either side of the title in the player's secondary
            // treatment, the artist line's: the page's own colour, partly
            // transparent.
            val secondary = palette.onBackground.copy(alpha = TOP_RELEASE_SECONDARY_ALPHA)
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Faded out at the end of its last line, as the player's title is,
            // and set a little tighter than the scale for when it takes two.
            FadingText(
                text = item.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    lineHeight = TOP_RELEASE_TITLE_LINE_HEIGHT,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
                color = palette.onBackground,
                maxLines = 2,
            )
            Text(
                text = stringResource(item.recentLabel()),
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
                maxLines = 1,
            )
        }
        if (onToggleSaved != null && saved != null) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .liquidGlassControlSurface(
                        shape = CircleShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        useLightOnDarkVeil = true,
                        editorialFallbackColor = Color.White.copy(alpha = LIGHT_FILL_ALPHA),
                        editorialBorderColor = Color.White.copy(alpha = TOP_RELEASE_EDGE_ALPHA),
                    )
                    .clickable {
                        haptics.play(if (saved) Haptic.ToggleOff else Haptic.ToggleOn)
                        onToggleSaved()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (saved) R.string.remove_from_library else R.string.add_to_library,
                    ),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

/** The top-release panel's continuous corner, and the inset its sleeve sits at. */
private val TOP_RELEASE_CORNER = 24.dp
private val TOP_RELEASE_INSET = 12.dp

/** The panel's secondary lines, at the player's artist line's strength. */
private const val TOP_RELEASE_SECONDARY_ALPHA = 0.55f

/** The panel's title on two lines: a little under titleLarge's natural 24sp. */
private val TOP_RELEASE_TITLE_LINE_HEIGHT = 22.sp

/** The white veil under Apple-style containers and their buttons. */
private const val LIGHT_FILL_ALPHA = 0.07f
/** A side button this user can't use — a guest's Add or Subscribe. */
private const val DISABLED_ACTION_ALPHA = 0.38f

/** Brighter than the default 0.15 hairlines, as on Apple Music's own card. */
private const val TOP_RELEASE_EDGE_ALPHA = 0.10f
private const val TOP_RELEASE_COVER_EDGE_ALPHA = 0.215f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionCard(
    item: ShelfItem,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(SHELF_CARD_WIDTH),
    onLongPress: (() -> Unit)? = null,
) {
    // An artist's Videos shelf: widescreen, as on the web player.
    if (item.isVideo) {
        VideoShelfCard(
            item = item,
            onClick = onClick,
            onLongPress = onLongPress,
            modifier = modifier,
            titleColor = palette.onBackground,
            subtitleColor = palette.onBackgroundVariant,
            placeholderColor = palette.elevated,
        )
        return
    }
    var hasError by remember(item.thumbnailUrl) { mutableStateOf(item.thumbnailUrl.isNullOrBlank()) }
    if (hasError) return
    val context = LocalPlatformContext.current
    val artUrl = remember(item.thumbnailUrl) { item.thumbnailUrl.artworkAt(CARD_ART_PX) }
    val imageRequest = remember(artUrl, context) {
        artUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .build()
        }
    }
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)
    Column(
        modifier = modifier
            .longPressMenuClickable(onClick = openCard, onLongClick = onLongPress),
    ) {
        AsyncImage(
            model = imageRequest ?: artUrl,
            contentDescription = null,
            onError = { hasError = true },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .coverSharedElement(item.browseId, RoundedCornerShape(10.dp), cardToken)
                .thumbnailBorder(RoundedCornerShape(10.dp))
                .background(palette.elevated),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onBackgroundVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RelatedPlaylistCard(
    item: ShelfItem,
    palette: ArtworkPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(SHELF_CARD_WIDTH),
    onLongPress: (() -> Unit)? = null,
) {
    var hasError by remember(item.thumbnailUrl) { mutableStateOf(item.thumbnailUrl.isNullOrBlank()) }
    if (hasError) return
    val context = LocalPlatformContext.current
    val artUrl = remember(item.thumbnailUrl) { item.thumbnailUrl.artworkAt(CARD_ART_PX) }
    val imageRequest = remember(artUrl, context) {
        artUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .build()
        }
    }
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)
    Column(
        modifier = modifier
            .longPressMenuClickable(onClick = openCard, onLongClick = onLongPress),
    ) {
        AsyncImage(
            model = imageRequest ?: artUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { hasError = true },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .coverSharedElement(item.browseId, RoundedCornerShape(12.dp), cardToken)
                .thumbnailBorder(RoundedCornerShape(12.dp))
                .background(palette.elevated),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackgroundVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArtistShelfGridPage(
    shelf: HomeShelf,
    palette: ArtworkPalette,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: ((ShelfItem) -> Unit)?,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    BoxWithConstraints(modifier.fillMaxSize().background(palette.background)) {
        val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = PaddingValues(
                top = topBarContentPadding(),
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PAGE_GUTTER),
        ) {
            itemsIndexed(
                items = shelf.items,
                key = { idx, item -> "artist-grid-$idx-${item.browseId ?: item.videoId ?: item.title}" },
                contentType = { _, item -> if (item.isVideo) "video_card" else "section_card" },
            ) { _, item ->
                val onCardClick = remember(item, onItemClick) { { onItemClick(item) } }
                val onCardLongPress = remember(item, onItemLongPress) { onItemLongPress?.let { cb -> { cb(item) } } }
                SectionCard(
                    item = item,
                    palette = palette,
                    onClick = onCardClick,
                    onLongPress = onCardLongPress,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Splits the one subtitle a browse row hands over — "Album • Travis Scott •
 * 2023", or sometimes just "Travis Scott" — into the credit line and the
 * metadata line the header shows separately.
 *
 * Everything is optional, because every caller supplies a different amount of
 * it: the player knows an album's artist but not its year, search knows both,
 * and a home card frequently knows neither.
 */
@Composable
private fun DetailPage.headerLines(trackCount: Int, playtime: String? = null): Pair<String, String> {
    val parts = subtitle.split("•", "·").map { it.trim() }.filter { it.isNotEmpty() }
    val year = parts.lastOrNull { it.length == 4 && it.all(Char::isDigit) }
    val kind = parts.firstOrNull { it.lowercase(Locale.ROOT) in KIND_WORDS }
    val parsedCredit = parts.filter { it != year && it != kind }.joinToString(", ")
    val fallbackAuthor = com.music.bitchord.data.canvas.PlaylistMotionStore.getAuthor(browseId)
        ?: (if (com.music.bitchord.data.canvas.PlaylistMotionStore.getApplePlaylistId(browseId) != null) "Apple Music" else null)
        ?: com.music.bitchord.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.author
    val credit = if (parsedCredit.isNotBlank() && !parsedCredit.contains("song", ignoreCase = true) && !parsedCredit.contains("cancion", ignoreCase = true) && !parsedCredit.contains("pista", ignoreCase = true)) {
        parsedCredit
    } else {
        fallbackAuthor ?: parsedCredit
    }
    // Title case, "Playlist · 2022 · 10 Tracks · 38 min" — except the
    // playtime, whose "min" and "1h 25m" are units, not words.
    // An artist grouped out of a device folder is a plain track list, not an
    // artist page, but it is still billed as the artist it is.
    // A device directory plays like a playlist, but it is billed as a folder.
    val localKind = when {
        LocalGroups.isArtist(browseId) -> stringResource(R.string.artist)
        LocalGroups.isDirectory(browseId) -> stringResource(R.string.folder)
        else -> null
    }
    val meta = listOfNotNull(
        (kind ?: localKind ?: type.localizedLabel())?.capitalizeWords(),
        year,
        trackCount.takeIf { it > 0 || type == BrowseType.PLAYLIST }?.let {
            pluralStringResource(R.plurals.track_count_plural, it, it).capitalizeWords()
        },
        playtime,
    ).joinToString(" · ")
    return credit to meta
}

/** The glyph on a release page's placeholder sleeve: what kind of thing has no cover. */
private fun DetailPage.placeholderIcon(): ImageVector = deviceFolderIcon(browseId) ?: when {
    LocalGroups.isArtist(browseId) -> Icons.Rounded.Person
    OfflinePlaylists.isLikedPage(browseId) -> Icons.Rounded.Favorite
    LocalGroups.isDirectory(browseId) -> Icons.Rounded.Folder
    type == BrowseType.ALBUM -> Icons.Rounded.Album
    type == BrowseType.PLAYLIST -> Icons.AutoMirrored.Rounded.QueueMusic
    else -> BitChordIcons.MusicNote
}

/** "10 tracks" → "10 Tracks", "playlist" → "Playlist". */
private fun String.capitalizeWords(): String =
    split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

/** Subtitle words that name what a page *is* rather than who made it. */
private val KIND_WORDS = setOf(
    "album", "single", "ep", "playlist", "artist", "podcast", "episode", "song", "video",
)

@Composable
private fun BrowseType.localizedLabel(): String? = when (this) {
        BrowseType.ALBUM -> stringResource(R.string.album)
        BrowseType.PLAYLIST -> stringResource(R.string.playlist)
        BrowseType.ARTIST -> stringResource(R.string.artist)
        BrowseType.OTHER -> null
    }

/**
 * How long the page plays for — "41 min", "1h 25m" — summed over the rows
 * on it, or null when none of them carry a duration. A playlist still filling
 * in counts up with it, so the figure is never ahead of the list it sits over.
 */
@Composable
private fun List<Song>.playtime(): String? {
    val minutes = sumOf { it.durationMillis() } / 60_000
    return when {
        minutes <= 0 -> null
        minutes < 60 -> stringResource(R.string.minutes_short, minutes.toInt())
        else -> stringResource(R.string.hours_minutes_short, (minutes / 60).toInt(), (minutes % 60).toInt())
    }
}
