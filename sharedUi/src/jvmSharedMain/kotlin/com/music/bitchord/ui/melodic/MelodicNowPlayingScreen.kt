package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import com.music.bitchord.ui.components.VideoThumbnails
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.lyrics.LyricAlignment
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.SongAboutRepository
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.LyricsAnimationStyle
import com.music.bitchord.data.settings.MelodicLyricsCardStyle
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.close_lyrics
import com.music.bitchord.sharedui.resources.connect
import com.music.bitchord.sharedui.resources.downloaded
import com.music.bitchord.sharedui.resources.choose_lyrics_provider
import com.music.bitchord.sharedui.resources.cancel
import com.music.bitchord.sharedui.resources.lyrics_provider_change
import com.music.bitchord.sharedui.resources.lyrics_provider_current
import com.music.bitchord.sharedui.resources.lyrics_provider_footer
import com.music.bitchord.sharedui.resources.lyrics_provider_not_found
import com.music.bitchord.sharedui.resources.lyrics_provider_fetching
import com.music.bitchord.sharedui.resources.lyrics_provider_found
import com.music.bitchord.sharedui.resources.lyrics_provider_local
import com.music.bitchord.sharedui.resources.lyrics_provider_not_fetched
import com.music.bitchord.sharedui.resources.translate_lyrics
import com.music.bitchord.sharedui.resources.like
import com.music.bitchord.sharedui.resources.listen_together_open
import com.music.bitchord.sharedui.resources.lyrics_not_available
import com.music.bitchord.sharedui.resources.melodic_more_options
import com.music.bitchord.sharedui.resources.melodic_save_to_library
import com.music.bitchord.sharedui.resources.minimize_player
import com.music.bitchord.sharedui.resources.now_playing
import com.music.bitchord.sharedui.resources.open_lyrics
import com.music.bitchord.sharedui.resources.pause
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.previously_played
import com.music.bitchord.sharedui.resources.queue
import com.music.bitchord.sharedui.resources.repeat_all
import com.music.bitchord.sharedui.resources.repeat_off
import com.music.bitchord.sharedui.resources.repeat_one
import com.music.bitchord.sharedui.resources.share
import com.music.bitchord.sharedui.resources.share_link_copied
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.sharedui.resources.shuffle_off
import com.music.bitchord.sharedui.resources.shuffle_on
import com.music.bitchord.sharedui.resources.video_quality
import com.music.bitchord.sharedui.resources.widget_next
import com.music.bitchord.sharedui.resources.widget_previous
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.LyricsProviderState
import com.music.bitchord.ui.player.ART_PX
import com.music.bitchord.ui.player.ArtistCreditsMarquee
import com.music.bitchord.ui.player.ArtworkDissolve
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.player.CanvasContentMode
import com.music.bitchord.ui.player.LyricPlayhead
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.MusicVideoSurface
import com.music.bitchord.ui.player.PlayerArtwork
import com.music.bitchord.ui.player.rememberArtworkColors
import com.music.bitchord.ui.player.rememberCanvasArtwork
import com.music.bitchord.ui.player.NerdStatsLines
import com.music.bitchord.ui.player.PlaybackOriginCaption
import com.music.bitchord.ui.player.lyricsShareAvailable
import com.music.bitchord.ui.player.rememberLyricsPicker
import com.music.bitchord.ui.player.PlayerSettings
import com.music.bitchord.ui.player.QueueDrag
import com.music.bitchord.ui.player.QueueSection
import com.music.bitchord.ui.player.QueueTrack
import com.music.bitchord.ui.player.RepeatModes
import com.music.bitchord.ui.player.SweptLyricLine
import com.music.bitchord.ui.player.VideoCornerControls
import com.music.bitchord.ui.player.VideoLoadingBackdrop
import com.music.bitchord.ui.player.activeLyricRows
import com.music.bitchord.ui.player.artistCredits
import com.music.bitchord.ui.player.fadingEdges
import com.music.bitchord.ui.player.keepScrollInList
import com.music.bitchord.ui.player.opensPage
import com.music.bitchord.ui.player.rememberLyricClock
import com.music.bitchord.ui.player.rememberQueueDrag
import com.music.bitchord.ui.player.rememberRemoteArtworkUrl
import com.music.bitchord.ui.player.renderEffectBlurSupported
import com.music.bitchord.ui.player.revealBacking
import com.music.bitchord.ui.player.splitQueue
import com.music.bitchord.ui.player.voiceStyle
import com.music.bitchord.ui.player.withLyricsFont
import com.music.bitchord.ui.player.withoutBracketPunctuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private val MelodicInk = Color.White
private val MelodicActionFill = Color.White.copy(alpha = 0.08f)
private val MelodicControlFill = Color.White.copy(alpha = 0.10f)
private val MelodicMiniActionFill = Color.White.copy(alpha = 0.10f)
private val MelodicCollapseFill = Color.White.copy(alpha = 0.22f)
private val MELODIC_LINE_FALLOFF_BLUR = arrayOf(0.dp, 1.dp, 1.dp, 1.7.dp, 2.4.dp)
private val MELODIC_LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)

private val MelodicLyricsOpenSpring =
    spring<Float>(dampingRatio = 0.92f, stiffness = 260f, visibilityThreshold = 0.0005f)
private val MelodicLyricsCloseSpring =
    spring<Float>(dampingRatio = 0.92f, stiffness = 260f, visibilityThreshold = 0.0005f)
private val MelodicQueueSpring =
    spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.0005f)
private const val MelodicFlingDecides = 1.4f
private const val MelodicReleaseProjectionSec = 0.14f
private const val MelodicOpenThreshold = 0.38f
private const val MelodicMaxCarriedVelocity = 4.5f

private enum class MelodicPlayerPane { MAIN, LYRICS, QUEUE }

private data class MelodicLyricEntry(
    val displayIndex: Int,
    val line: LyricLine,
    val subLine: LyricLine?,
)

/**
 * Full-screen player, integrated Lyrics, and integrated Queue for [AppVisualTheme.MELODIC_DARK].
 * Playback state and action callbacks remain owned by [NowPlayingScreen].
 */
@Composable
internal fun MelodicNowPlayingScreen(
    song: Song,
    artworkUrl: String?,
    art: PlayerArtwork,
    dissolve: ArtworkDissolve,
    artistName: String,
    radioTrackTitle: String?,
    originText: String?,
    likeStatus: LikeStatus,
    downloaded: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    isVideoMode: Boolean,
    videoRendered: Boolean,
    onVideoRenderedChanged: (Boolean) -> Unit,
    onEnterFullscreen: () -> Unit,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    controlsLocked: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    lyrics: List<LyricLine>,
    subLines: List<LyricLine>?,
    lyricsSource: LyricsSource?,
    lyricsProviderStates: Map<LyricsSource, LyricsProviderState>,
    translationActive: Boolean,
    onToggleTranslation: () -> Unit,
    onSelectLyricsProvider: (LyricsSource) -> Unit,
    lyricsShareEnabled: Boolean,
    onStartLyricShare: () -> Unit,
    onCancelLyricShare: () -> Unit,
    onShareSelectedLyrics: () -> Unit,
    pickingLyrics: Boolean,
    pickedLyricLines: Set<Int>,
    onPickLyricLine: (Int) -> Unit,
    onTogglePickedLyricLine: (Int) -> Unit,
    lyricsPlayhead: LyricPlayhead,
    lyricsUnavailable: Boolean,
    lyricsLoadingText: String,
    onSeekToLyric: (Long) -> Unit,
    onLyricsScrollingChange: (Boolean) -> Unit,
    queue: List<Song>,
    queueIndex: Int,
    downloadedVideoIds: Set<String>,
    onJumpTo: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    onQueueDragActiveChange: (Boolean) -> Unit,
    onQueueSongMenu: (Int, Song) -> Unit,
    onQueueScrollingChange: (Boolean) -> Unit,
    lyricsPreview: (@Composable () -> Unit)?,
    scrubber: @Composable () -> Unit,
    volume: (@Composable () -> Unit)?,
    onToggleLike: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onShare: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onBlockedControl: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenPlaybackSource: () -> Unit,
    onListenTogether: () -> Unit,
    inListenTogetherParty: Boolean,
    onOpenPartyMembers: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    onDismiss: () -> Unit,
    onCloseSubView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val legacyPalette = rememberArtworkColors(artworkUrl)
    val fullScreenArtwork by PlayerSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val animatedCanvas by PlayerSettings.animatedCanvas.collectAsStateWithLifecycle()
    val disableSpotifyCanvas by PlayerSettings.disableSpotifyCanvas.collectAsStateWithLifecycle()
    val nonSpotifyCanvasAllowed = fullScreenArtwork && animatedCanvas
    val canvasAllowedForStyle = nonSpotifyCanvasAllowed || !disableSpotifyCanvas
    val canvas = if (canvasAllowedForStyle && !isVideoMode) {
        rememberCanvasArtwork(song)
            ?.takeIf { nonSpotifyCanvasAllowed || it.source == CanvasSource.SPOTIFY }
            ?.let {
                val tall = it.portraitUrl
                if (tall != null) it.copy(url = tall, fallbackUrl = it.url, portraitUrl = null) else it
            }
    } else {
        null
    }
    val showShuffleRepeat by PlayerSettings.showPlayerShuffleRepeatButtons.collectAsStateWithLifecycle()
    val showNerdStats by PlayerSettings.showNerdStats.collectAsStateWithLifecycle()
    val lyricsCardStyle by PlayerSettings.melodicLyricsCardStyle.collectAsStateWithLifecycle()
    val spotifyCanvasAutoHide by PlayerSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val spotifyCanvasPresentation = !isVideoMode && canvas?.source == CanvasSource.SPOTIFY
    val useStackCard = !spotifyCanvasPresentation && lyricsCardStyle == MelodicLyricsCardStyle.STACK
    var canvasRendered by remember(song.videoId, canvas?.url) { mutableStateOf(false) }
    var canvasCover by remember(song.videoId, canvas?.url) { mutableFloatStateOf(0f) }
    var canvasAspect by remember(canvas) { mutableFloatStateOf(0f) }
    var playerBounds by remember { mutableStateOf(IntSize.Zero) }
    var spotifyCanvasControlsOpen by remember(song.videoId, spotifyCanvasPresentation) { mutableStateOf(true) }
    val spotifyChromeAlpha by animateFloatAsState(
        targetValue = if (!spotifyCanvasPresentation || spotifyCanvasControlsOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "melodicSpotifyCanvasChrome",
    )
    val miniCardBg by animateColorAsState(
        targetValue = lerp(Color(0xFF1A191C), legacyPalette.colors.firstOrNull() ?: Color(0xFF1A191C), 0.42f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "melodicMiniCardBg",
    )

    val activePane = when {
        lyricsOpen -> MelodicPlayerPane.LYRICS
        queueOpen -> MelodicPlayerPane.QUEUE
        else -> MelodicPlayerPane.MAIN
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val lyricsProgress = remember { Animatable(if (lyricsOpen && !queueOpen) 1f else 0f) }
    val queueProgress by animateFloatAsState(
        targetValue = if (queueOpen) 1f else 0f,
        animationSpec = MelodicQueueSpring,
        label = "melodicQueueProgress",
    )
    var isDraggingLyrics by remember { mutableStateOf(false) }
    var showLyricsProviders by remember { mutableStateOf(false) }
    var showShareMusic by remember { mutableStateOf(false) }
    var showSongDetails by remember { mutableStateOf(false) }
    var selectedDetailsArtist by remember(song.videoId) { mutableStateOf<Pair<String?, String>?>(null) }

    LaunchedEffect(
        spotifyCanvasPresentation,
        spotifyCanvasControlsOpen,
        spotifyCanvasAutoHide,
        isPlaying,
        lyricsOpen,
        queueOpen,
        showSongDetails,
        showLyricsProviders,
    ) {
        if (!spotifyCanvasPresentation || !spotifyCanvasControlsOpen ||
            !spotifyCanvasAutoHide || !isPlaying || lyricsOpen || queueOpen ||
            showSongDetails || showLyricsProviders
        ) return@LaunchedEffect
        kotlinx.coroutines.delay(5_000L)
        spotifyCanvasControlsOpen = false
    }
    LaunchedEffect(spotifyCanvasPresentation, isPlaying) {
        if (spotifyCanvasPresentation && !isPlaying) {
            spotifyCanvasControlsOpen = true
        }
    }
    LaunchedEffect(spotifyCanvasPresentation, lyricsOpen, queueOpen) {
        if (spotifyCanvasPresentation && !lyricsOpen && !queueOpen) {
            spotifyCanvasControlsOpen = true
        }
    }

    LaunchedEffect(lyricsOpen, queueOpen) {
        if (isDraggingLyrics) return@LaunchedEffect
        val target = if (lyricsOpen && !queueOpen) 1f else 0f
        if (abs(lyricsProgress.value - target) > 0.001f) {
            lyricsProgress.animateTo(
                targetValue = target,
                animationSpec = if (target > 0.5f) MelodicLyricsOpenSpring else MelodicLyricsCloseSpring,
            )
        }
    }

    val p = lyricsProgress.value.coerceIn(0f, 1f)
    val q = queueProgress.coerceIn(0f, 1f)

    val haptics = rememberHaptics()
    val resolvedArtistName = remember(artistName, song.artist, song.artists) {
        SongAboutRepository.validArtistName(artistName)
            ?: song.artists.firstNotNullOfOrNull { SongAboutRepository.validArtistName(it.name) }
            ?: SongAboutRepository.validArtistName(song.artist)
            ?: ""
    }
    val validArtistRefs = remember(song.artists) {
        song.artists.mapNotNull { artist ->
            SongAboutRepository.validArtistName(artist.name)?.let { artist.copy(name = it) }
        }
    }
    val artistCreditItems = remember(resolvedArtistName, validArtistRefs, song.artistId, radioTrackTitle) {
        if (radioTrackTitle == null) artistCredits(resolvedArtistName, validArtistRefs, song.artistId) else emptyList()
    }
    val playPauseDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
    val repeatDescription = stringResource(
        when (repeatMode) {
            RepeatModes.ONE -> Res.string.repeat_one
            RepeatModes.ALL -> Res.string.repeat_all
            else -> Res.string.repeat_off
        },
    )

    val spotifyArtworkMode = !fullScreenArtwork && !isVideoMode
    val showMotionCover = fullScreenArtwork && !spotifyCanvasPresentation && canvas != null && p < 0.5f && q < 0.995f
    val clipPortrait = showMotionCover && canvasAspect > 0f && canvasAspect < 1f
    val heroHeightDp = if (playerBounds.height > 0) {
        with(density) { (playerBounds.height * 0.58f).toDp() }
    } else {
        0.dp
    }
    val clipBottom = if (clipPortrait && playerBounds.width > 0 && playerBounds.height > 0) {
        val viewAspect = playerBounds.width.toFloat() / playerBounds.height
        val videoHeight = if (canvasAspect >= viewAspect) playerBounds.width / canvasAspect
        else playerBounds.height.toFloat()
        with(density) { videoHeight.toDp() }
    } else {
        0.dp
    }
    val clipFadeFraction = if (clipBottom > 0.dp && heroHeightDp > 0.dp) {
        (heroHeightDp.value * 0.42f / clipBottom.value).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { playerBounds = it }
            .background(Color(0xFF121212)),
    ) {
        if (!spotifyCanvasPresentation || lyricsOpen || queueOpen) {
            val mixing by PlayerSettings.smartMixInProgress.collectAsStateWithLifecycle()
            val mixFadeMs by PlayerSettings.mixFadeMs.collectAsStateWithLifecycle()
            val skipCrossfadeMs by PlayerSettings.skipCrossfadeMs.collectAsStateWithLifecycle()
            val coverSlide by PlayerSettings.coverSlideAnimation.collectAsStateWithLifecycle()
            val coverFluid by PlayerSettings.coverFluidAnimation.collectAsStateWithLifecycle()
            val coverManualSkip by PlayerSettings.coverMixOnlyEffects.collectAsStateWithLifecycle()
            val transportFadeSeconds by PlayerSettings.transportFadeSeconds.collectAsStateWithLifecycle()
            val colorFadeMillis = when {
                coverSlide && coverFluid && mixing && skipCrossfadeMs <= 0L && mixFadeMs > 0L ->
                    (mixFadeMs * 0.88).toInt().coerceIn(1_400, 60_000)
                coverSlide && coverManualSkip && (!mixing || skipCrossfadeMs > 0L) ->
                    (transportFadeSeconds * 1000f).toInt().coerceIn(500, 5_000)
                else -> 1_400
            }
            MeshGradientBackground(
                palette = legacyPalette,
                trackKey = song.videoId,
                colorFadeMillis = colorFadeMillis,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (showMotionCover && heroHeightDp > 0.dp && canvas != null) {
            CanvasArtworkPlayer(
                canvas = canvas,
                isPlaying = isPlaying,
                contentMode = CanvasContentMode.FIT_PORTRAIT,
                alignPortraitTop = clipPortrait,
                onAspectRatioChanged = { canvasAspect = it },
                portraitRevealBounds = playerBounds,
                presentationAlpha = { (1f - 2f * p).coerceIn(0f, 1f) * (1f - q) },
                bottomFade = if (clipPortrait) clipFadeFraction else 0.42f,
                bottomFadeEndPx = if (clipPortrait) with(density) { clipBottom.toPx() } else null,
                pausedForTransition = lyricsOpen || queueOpen,
                onRenderedChanged = { canvasRendered = it },
                onCoverChanged = { canvasCover = it },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (clipPortrait) Modifier.fillMaxSize()
                        else Modifier.fillMaxWidth().height(heroHeightDp),
                    ),
            )
        }

        if (spotifyCanvasPresentation && canvas != null && p < 0.5f && q < 0.995f) {
            val canvasAlpha = (1f - p * 2f).coerceIn(0f, 1f) * (1f - q)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = canvasAlpha },
            ) {
                CanvasArtworkPlayer(
                    canvas = canvas,
                    isPlaying = isPlaying,
                    contentMode = CanvasContentMode.CROP,
                    alignPortraitTop = true,
                    pausedForTransition = lyricsOpen || queueOpen,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.24f + 0.10f * spotifyChromeAlpha),
                                    0.16f to Color.Transparent,
                                    (0.64f - 0.28f * spotifyChromeAlpha) to Color.Transparent,
                                    (0.80f - 0.26f * spotifyChromeAlpha) to Color.Black.copy(alpha = 0.50f + 0.06f * spotifyChromeAlpha),
                                    (0.90f - 0.18f * spotifyChromeAlpha) to Color.Black.copy(alpha = 0.70f + 0.10f * spotifyChromeAlpha),
                                    1.0f to Color.Black.copy(alpha = 0.82f + 0.08f * spotifyChromeAlpha),
                                ),
                            ),
                        ),
                )
            }
        }

        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding(),
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val dragDistancePx = (containerHeightPx * 0.58f).coerceAtLeast(1f)
                val queueSlidePx = with(density) { 90.dp.toPx() }
                val lyricsSlidePx = with(density) { 60.dp.toPx() }
                val coverTargetSizePx = with(density) { 48.dp.toPx() }
                val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
                val coverStartWidthDp = if (fullScreenArtwork) maxWidth else maxWidth - 48.dp
                val coverStartHeightDp = if (fullScreenArtwork) {
                    if (canvas != null && !spotifyCanvasPresentation) maxHeight * 0.68f + statusBarHeight else maxHeight * 0.58f
                } else {
                    maxWidth - 48.dp
                }
                val coverStartXDp = if (fullScreenArtwork) 0.dp else 24.dp
                val coverStartWidthPx = with(density) { coverStartWidthDp.toPx() }
                val coverStartHeightPx = with(density) { coverStartHeightDp.toPx() }
                val coverTargetXPx = with(density) { 20.dp.toPx() }
                val coverTargetYPx = with(density) { 8.dp.toPx() }
                val startCoverXPx = with(density) { coverStartXDp.toPx() }
                var squareArtworkTopPx by remember { mutableFloatStateOf(with(density) { 60.dp.toPx() }) }
                val startCoverYPx = if (fullScreenArtwork) {
                    with(density) { -statusBarHeight.toPx() }
                } else {
                    squareArtworkTopPx
                }
                val currentCoverXPx = startCoverXPx + (coverTargetXPx - startCoverXPx) * p
                val currentCoverYPx = startCoverYPx + (coverTargetYPx - startCoverYPx) * p
                val currentCoverWidthPx = coverStartWidthPx + (coverTargetSizePx - coverStartWidthPx) * p
                val currentCoverHeightPx = coverStartHeightPx + (coverTargetSizePx - coverStartHeightPx) * p
                val currentCoverWidthDp = with(density) { currentCoverWidthPx.toDp() }
                val currentCoverHeightDp = with(density) { currentCoverHeightPx.toDp() }
                val currentCoverCorner = lerpDp(if (fullScreenArtwork) 0.dp else 14.dp, 10.dp, p)

                fun settleLyricsDrag(velocityNorm: Float) {
                    val projected = lyricsProgress.value + velocityNorm * MelodicReleaseProjectionSec
                    val shouldOpen = if (abs(velocityNorm) > MelodicFlingDecides) {
                        velocityNorm > 0f
                    } else {
                        projected > MelodicOpenThreshold
                    }
                    isDraggingLyrics = false
                    if (shouldOpen != lyricsOpen) {
                        if (shouldOpen) onOpenLyrics() else onCloseSubView()
                    }
                    scope.launch {
                        lyricsProgress.animateTo(
                            targetValue = if (shouldOpen) 1f else 0f,
                            animationSpec = if (shouldOpen) MelodicLyricsOpenSpring else MelodicLyricsCloseSpring,
                            initialVelocity = velocityNorm.coerceIn(-MelodicMaxCarriedVelocity, MelodicMaxCarriedVelocity),
                        )
                    }
                }

                // 1. Main Player layer (fades out for Lyrics; contracts & fades for Queue)
                if (p < 0.995f && q < 0.995f) {
                    val mainAlpha = (1f - p / 0.45f).coerceIn(0f, 1f) * (1f - q)
                    val mainScale = 1f - 0.06f * q
                    Column(
                        Modifier
                            .fillMaxSize()
                            .zIndex(if (p < 0.3f) 3f else 0f)
                            .padding(horizontal = 24.dp)
                            .graphicsLayer {
                                alpha = mainAlpha
                                scaleX = mainScale
                                scaleY = mainScale
                                translationY = -p * 48f
                            }
                            .pointerInput(dragDistancePx, queueOpen, lyricsOpen) {
                                if (queueOpen) return@pointerInput
                                val touchSlop = viewConfiguration.touchSlop
                                val topDismissZonePx = 72.dp.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var draggingLyrics = false
                                    val tracker = VelocityTracker()
                                    tracker.addPointerInputChange(down)

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (draggingLyrics) {
                                                val vy = tracker.calculateVelocity().y
                                                settleLyricsDrag(-vy / dragDistancePx)
                                            }
                                            break
                                        }
                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y

                                        if (!draggingLyrics) {
                                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                                break
                                            }
                                            if (abs(totalDy) > touchSlop) {
                                                if (totalDy > 0f && lyricsProgress.value <= 0.02f && !lyricsOpen) {
                                                    val anywhere = com.music.bitchord.ui.AppUi.host.playerSwipeDownAnywhereToDismiss.value
                                                    if (anywhere || down.position.y <= topDismissZonePx) {
                                                        // Let PlayerSheetContainer minimize the sheet
                                                        break
                                                    } else {
                                                        // Consume downward drag outside the top handle when swipe-down-anywhere is off
                                                        change.consume()
                                                        while (true) {
                                                            val nextEvent = awaitPointerEvent()
                                                            val nextChange = nextEvent.changes.firstOrNull { it.id == down.id } ?: break
                                                            if (!nextChange.pressed) break
                                                            nextChange.consume()
                                                        }
                                                        break
                                                    }
                                                }
                                                draggingLyrics = true
                                                isDraggingLyrics = true
                                            }
                                        }

                                        if (draggingLyrics) {
                                            change.consume()
                                            tracker.addPointerInputChange(change)
                                            scope.launch {
                                                lyricsProgress.snapTo(
                                                    (lyricsProgress.value - delta.y / dragDistancePx).coerceIn(0f, 1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        horizontalAlignment = Alignment.Start,
                    ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .graphicsLayer { alpha = spotifyChromeAlpha },
                            ) {
                                val minimizeDescription = stringResource(Res.string.minimize_player)
                                Box(
                                    Modifier.align(Alignment.CenterStart)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .clickable(role = Role.Button, onClick = onDismiss)
                                        .semantics { contentDescription = minimizeDescription },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MelodicInk,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                if (fullScreenArtwork) {
                                    Box(
                                        Modifier.align(Alignment.Center)
                                            .size(width = 36.dp, height = 4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color.White.copy(alpha = 0.34f)),
                                    )
                                }
                                if (originText != null) {
                                    val origin = originText
                                    val captionAlpha = (1f - p).coerceIn(0f, 1f)
                                    Row(
                                        Modifier.align(Alignment.Center)
                                            .padding(horizontal = 56.dp)
                                            .graphicsLayer { alpha = captionAlpha }
                                            .clickable(onClick = onOpenPlaybackSource),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Text(origin, color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            if (isVideoMode) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(if (VideoThumbnails.square) 1f else 16f / 9f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.Black),
                                    ) {
                                        if (!videoRendered) {
                                            VideoLoadingBackdrop(Modifier.fillMaxSize())
                                        }
                                        MusicVideoSurface(
                                            videoId = song.videoId,
                                            fit = !VideoThumbnails.square,
                                            onRenderedChanged = onVideoRenderedChanged,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(34.dp)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = onEnterFullscreen,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = MelodicNowPlayingIcons.Fullscreen,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            } else if (spotifyArtworkMode) {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(top = 18.dp, bottom = 22.dp)
                                        .onGloballyPositioned { coordinates ->
                                            squareArtworkTopPx = coordinates.positionInParent().y +
                                                (coordinates.size.height - coverStartHeightPx) / 2f
                                        }
                                        .then(
                                            if (spotifyCanvasPresentation && !lyricsOpen && !queueOpen) {
                                                Modifier.pointerInput(spotifyCanvasPresentation) {
                                                    detectTapGestures {
                                                        spotifyCanvasControlsOpen = !spotifyCanvasControlsOpen
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    if (showNerdStats) {
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            NerdStatsLines(song = song)
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .then(
                                            if (spotifyCanvasPresentation && !lyricsOpen && !queueOpen) {
                                                Modifier.pointerInput(spotifyCanvasPresentation) {
                                                    detectTapGestures {
                                                        spotifyCanvasControlsOpen = !spotifyCanvasControlsOpen
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    if (showNerdStats) {
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            NerdStatsLines(song = song)
                                        }
                                    }
                                }
                            }

                            Text(
                                text = song.title,
                                color = MelodicInk,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    selectedDetailsArtist = null
                                    showSongDetails = true
                                },
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                            ) {
                                if (song.isExplicit == true) {
                                    MelodicExplicitBadge()
                                }
                                ArtistCreditsMarquee(
                                    text = resolvedArtistName,
                                    credits = artistCreditItems,
                                    style = TextStyle(fontSize = 15.sp),
                                    color = Color.White.copy(alpha = 0.72f),
                                    onOpenArtist = { id, name ->
                                        selectedDetailsArtist = id to name
                                        showSongDetails = true
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            AnimatedVisibility(
                                visible = !spotifyCanvasPresentation || spotifyCanvasControlsOpen,
                                enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(180)) + shrinkVertically(tween(260, easing = FastOutSlowInEasing)),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MelodicRoundAction(
                                            icon = if (likeStatus == LikeStatus.LIKE) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            description = stringResource(Res.string.like),
                                            tint = if (likeStatus == LikeStatus.LIKE) MaterialTheme.colorScheme.primary else MelodicInk,
                                            fillColor = if (spotifyCanvasPresentation) MelodicActionFill else Color.Black.copy(alpha = 0.26f),
                                            onClick = {
                                                haptics.play(if (likeStatus == LikeStatus.LIKE) Haptic.ToggleOff else Haptic.ToggleOn)
                                                onToggleLike()
                                            },
                                        )
                                        MelodicRoundAction(
                                            icon = MelodicNowPlayingIcons.AddToPlaylist,
                                            description = stringResource(Res.string.melodic_save_to_library),
                                            fillColor = if (spotifyCanvasPresentation) MelodicActionFill else Color.Black.copy(alpha = 0.26f),
                                            onClick = {
                                                haptics.play(Haptic.Tap)
                                                onSaveToLibrary()
                                            },
                                        )
                                        Spacer(Modifier.weight(1f))
                                        MelodicRoundAction(
                                            icon = Icons.Rounded.MoreVert,
                                            description = stringResource(Res.string.melodic_more_options),
                                            fillColor = if (spotifyCanvasPresentation) MelodicActionFill else Color.Black.copy(alpha = 0.26f),
                                            onClick = onOpenMenu,
                                        )
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    scrubber()
                                    Spacer(Modifier.height(14.dp))

                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (showShuffleRepeat) {
                                            Arrangement.SpaceBetween
                                        } else {
                                            Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)
                                        },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (showShuffleRepeat) {
                                            MelodicModeButton(
                                                icon = MelodicNowPlayingIcons.Shuffle,
                                                description = stringResource(if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off),
                                                active = shuffleEnabled,
                                                onClick = {
                                                    if (controlsLocked) onBlockedControl()
                                                    else {
                                                        haptics.play(if (shuffleEnabled) Haptic.ToggleOff else Haptic.ToggleOn)
                                                        onToggleShuffle()
                                                    }
                                                },
                                            )
                                        }
                                        val transportSideFill = if (spotifyCanvasPresentation) {
                                            MelodicControlFill
                                        } else {
                                            Color.Black.copy(alpha = 0.26f)
                                        }
                                        val transportPlayFill = if (spotifyCanvasPresentation) {
                                            Color.White.copy(alpha = 0.16f)
                                        } else {
                                            Color.Black.copy(alpha = 0.30f)
                                        }
                                        MelodicTransportButton(
                                            icon = MelodicNowPlayingIcons.SkipPrevious,
                                            description = stringResource(Res.string.widget_previous),
                                            size = 52.dp,
                                            iconSize = 28.dp,
                                            fillColor = transportSideFill,
                                            enabled = previousEnabled,
                                            blocked = controlsLocked,
                                            onBlockedControl = onBlockedControl,
                                            onClick = {
                                                haptics.play(Haptic.SkipPrevious)
                                                onPrevious()
                                            },
                                        )
                                        MelodicTransportButton(
                                            icon = if (isPlaying) MelodicNowPlayingIcons.Pause else MelodicNowPlayingIcons.Play,
                                            description = playPauseDescription,
                                            size = 66.dp,
                                            iconSize = 36.dp,
                                            fillColor = transportPlayFill,
                                            enabled = !isLoading,
                                            blocked = controlsLocked,
                                            onBlockedControl = onBlockedControl,
                                            onClick = {
                                                haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                                                onPlayPause()
                                            },
                                            loading = isLoading,
                                        )
                                        MelodicTransportButton(
                                            icon = MelodicNowPlayingIcons.SkipNext,
                                            description = stringResource(Res.string.widget_next),
                                            size = 52.dp,
                                            iconSize = 28.dp,
                                            fillColor = transportSideFill,
                                            enabled = nextEnabled,
                                            blocked = controlsLocked,
                                            onBlockedControl = onBlockedControl,
                                            onClick = {
                                                haptics.play(Haptic.SkipNext)
                                                onNext()
                                            },
                                        )
                                        if (showShuffleRepeat) {
                                            MelodicModeButton(
                                                icon = when (repeatMode) {
                                                    RepeatModes.ONE -> MelodicNowPlayingIcons.RepeatOne
                                                    RepeatModes.ALL -> MelodicNowPlayingIcons.RepeatAll
                                                    else -> MelodicNowPlayingIcons.RepeatOff
                                                },
                                                description = repeatDescription,
                                                active = repeatMode != RepeatModes.OFF,
                                                onClick = {
                                                    if (controlsLocked) onBlockedControl()
                                                    else {
                                                        haptics.play(Haptic.Select)
                                                        onCycleRepeat()
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    volume?.let {
                                        Spacer(Modifier.height(14.dp))
                                        it()
                                    }
                                }
                            }
                            Spacer(Modifier.height(if (fullScreenArtwork && !spotifyCanvasPresentation) 36.dp else 10.dp))
                        }
                    }

                    // 2. Lyrics layer (always pre-composed at activeLineIndex; pure graphicsLayer)
                    val lyricsNestedScroll = remember(dragDistancePx) {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                if (available.y < 0f && lyricsProgress.value < 1f && !queueOpen) {
                                    val next = (lyricsProgress.value - available.y / dragDistancePx).coerceIn(0f, 1f)
                                    scope.launch { lyricsProgress.snapTo(next) }
                                    return available
                                }
                                return Offset.Zero
                            }

                            override fun onPostScroll(
                                consumed: Offset,
                                available: Offset,
                                source: NestedScrollSource,
                            ): Offset {
                                if (available.y > 0f && source == NestedScrollSource.UserInput && !queueOpen && lyricsProgress.value > 0f) {
                                    isDraggingLyrics = true
                                    val next = (lyricsProgress.value - available.y / dragDistancePx).coerceIn(0f, 1f)
                                    scope.launch { lyricsProgress.snapTo(next) }
                                    return available
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                                if (isDraggingLyrics && !queueOpen) {
                                    settleLyricsDrag(-available.y / dragDistancePx)
                                    return available
                                }
                                return Velocity.Zero
                            }
                        }
                    }

                    val lyricsLayerVisible = p > 0.005f || lyricsOpen
                    val lyricsContentAlpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f) * (1f - q)
                    Column(
                        Modifier
                            .fillMaxSize()
                            .zIndex(if (lyricsLayerVisible) 1f else -1f)
                            .graphicsLayer {
                                alpha = if (lyricsLayerVisible) 1f else 0f
                            }
                            .then(if (lyricsLayerVisible) Modifier.nestedScroll(lyricsNestedScroll) else Modifier),
                    ) {
                        // Morphing Header: 48dp thumbnail slot + title/artist + collapse button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .then(
                                    if (p > 0.5f && !queueOpen) {
                                        Modifier.pointerInput(dragDistancePx) {
                                            val tracker = VelocityTracker()
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    tracker.resetTracking()
                                                    isDraggingLyrics = true
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    tracker.addPointerInputChange(change)
                                                    scope.launch {
                                                        lyricsProgress.snapTo(
                                                            (lyricsProgress.value - dragAmount / dragDistancePx).coerceIn(0f, 1f),
                                                        )
                                                    }
                                                },
                                                onDragEnd = {
                                                    val vy = tracker.calculateVelocity().y
                                                    settleLyricsDrag(-vy / dragDistancePx)
                                                },
                                                onDragCancel = { settleLyricsDrag(0f) },
                                            )
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.size(48.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                                    .graphicsLayer {
                                        alpha = lyricsContentAlpha
                                        translationY = (1f - p) * 20f
                                    },
                            ) {
                                Text(
                                    text = song.title,
                                    color = MelodicInk,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (song.isExplicit == true) {
                                        MelodicExplicitBadge()
                                    }
                                    Text(
                                        text = resolvedArtistName,
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val backDesc = stringResource(Res.string.close_lyrics)
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .graphicsLayer { alpha = lyricsContentAlpha }
                                    .clip(CircleShape)
                                    .background(MelodicCollapseFill)
                                    .clickable(enabled = p > 0.5f && !queueOpen, role = Role.Button, onClick = onCloseSubView)
                                    .semantics { contentDescription = backDesc },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MelodicInk,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }

                        Box(
                            Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            MelodicLyricsBody(
                                trackKey = song.videoId,
                                lyrics = lyrics,
                                subLines = subLines,
                                picking = pickingLyrics,
                                picked = pickedLyricLines,
                                canPick = lyricsShareEnabled,
                                onPickLine = onPickLyricLine,
                                onTogglePick = onTogglePickedLyricLine,
                                playhead = lyricsPlayhead,
                                isPlaying = isPlaying && position.advancing,
                                lyricsUnavailable = lyricsUnavailable,
                                loadingText = lyricsLoadingText,
                                onSeekToLine = onSeekToLyric,
                                onScrollingChange = onLyricsScrollingChange,
                                lyricsVisible = lyricsLayerVisible,
                                scrollSettled = p >= 0.95f && !isDraggingLyrics,
                                lyricsSource = lyricsSource,
                                onOpenLyricsProviders = { showLyricsProviders = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = lyricsContentAlpha
                                        translationY = (1f - p) * lyricsSlidePx
                                    },
                            )
                            if (pickingLyrics) {
                                MelodicLyricsPickBar(
                                    shareEnabled = pickedLyricLines.isNotEmpty(),
                                    onCancel = onCancelLyricShare,
                                    onShare = onShareSelectedLyrics,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = ((p - 0.25f) / 0.55f).coerceIn(0f, 1f) * (1f - q)
                                translationY = (1f - p) * 40f
                            },
                        ) {
                            MelodicSubViewMiniPlayer(
                                song = song,
                                artworkUrl = artworkUrl,
                                artistName = resolvedArtistName,
                                likeStatus = likeStatus,
                                downloaded = downloaded,
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                controlsLocked = controlsLocked,
                                nextEnabled = nextEnabled,
                                playbackPosition = position,
                                durationMs = durationMs,
                                cardColor = miniCardBg,
                                showQuickActions = true,
                                translationActive = translationActive,
                                onToggleTranslation = onToggleTranslation,
                                onOpenLyricsProviders = { showLyricsProviders = true },
                                onStartLyricShare = onStartLyricShare,
                                onToggleLike = onToggleLike,
                                onSaveToLibrary = onSaveToLibrary,
                                onShare = onShare,
                                onOpenMenu = onOpenMenu,
                                onPlayPause = onPlayPause,
                                onNext = onNext,
                                onBlockedControl = onBlockedControl,
                                onExpandPlayer = onCloseSubView,
                            )
                        }
                    }

                    // One image owns both the player artwork and the Lyrics thumbnail.
                    val coverBoxAlpha = if (spotifyCanvasPresentation) {
                        ((p - 0.35f) / 0.35f).coerceIn(0f, 1f) * (1f - q)
                    } else {
                        1f - q
                    }
                    val flowFeatherShown = if (fullScreenArtwork && !spotifyCanvasPresentation) {
                        (1f - p * 2f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    if (!isVideoMode && q < 0.995f && coverBoxAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(currentCoverXPx.roundToInt(), currentCoverYPx.roundToInt())
                                }
                                .size(width = currentCoverWidthDp, height = currentCoverHeightDp)
                                .clip(RoundedCornerShape(currentCoverCorner))
                                .zIndex(2f)
                                .graphicsLayer {
                                    alpha = coverBoxAlpha
                                    compositingStrategy = if (flowFeatherShown > 0f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                }
                                .drawWithContent {
                                    drawContent()
                                    if (flowFeatherShown > 0f) {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                                    val t = i / FADE_CURVE_STOPS.toFloat()
                                                    t to Color.Black.copy(alpha = 1f - flowFeatherShown * smootherStep(t))
                                                },
                                                startY = size.height * (1f - 0.42f),
                                                endY = size.height,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                },
                        ) {
                            val stillFadeAlpha = when {
                                !showMotionCover -> 1f
                                p > 0.005f -> (p * 2f).coerceIn(0f, 1f)
                                else -> (1f - canvasCover).coerceIn(0f, 1f)
                            }
                            if (stillFadeAlpha > 0.005f) {
                                val coverAlignment = if (fullScreenArtwork && !spotifyCanvasPresentation && p < 0.5f) {
                                    Alignment.TopCenter
                                } else {
                                    Alignment.Center
                                }
                                Box(Modifier.fillMaxSize().graphicsLayer { alpha = stillFadeAlpha }) {
                                    val fallbackRowUrl = remember(artworkUrl, song.thumbnailUrl) {
                                        (artworkUrl ?: song.thumbnailUrl)?.artworkAt(ROW_ART_PX)
                                    }
                                    if (fallbackRowUrl != null && fallbackRowUrl != artworkUrl &&
                                        dissolve.outgoing == null && !art.loaded
                                    ) {
                                        AsyncImage(
                                            model = fallbackRowUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alignment = coverAlignment,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    AsyncImage(
                                        model = art.request,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alignment = coverAlignment,
                                        onState = art::onState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val left = 1f - dissolve.progress
                                                val eased = left * left
                                                val fluid = dissolve.fluid && !dissolve.light && dissolve.outgoing != null
                                                scaleX = 1f + (if (fluid) 0.045f else 0.12f) * dissolve.punch * eased
                                                scaleY = 1f + (if (fluid) 0.045f else 0.12f) * dissolve.punch * eased
                                                translationX = if (dissolve.outgoing != null && !fluid && !dissolve.light) {
                                                    dissolve.direction * dissolve.punch * size.width * 0.05f * eased
                                                } else 0f
                                                renderEffect = if (fluid) {
                                                    dissolve.shaderIn.effect(
                                                        true,
                                                        dissolve.progress,
                                                        dissolve.direction,
                                                        dissolve.punch,
                                                        dissolve.seed,
                                                        size.width,
                                                        size.height,
                                                    )
                                                } else null
                                            },
                                    )
                                    AsyncImage(
                                        model = dissolve.held.request,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alignment = coverAlignment,
                                        onState = dissolve.held::onState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val active = dissolve.outgoing != null
                                                val t = dissolve.progress
                                                val fluid = active && dissolve.fluid && !dissolve.light
                                                alpha = when {
                                                    active && fluid -> 1f
                                                    active && dissolve.light -> 1f - smootherStep(t)
                                                    active -> 1f - smootherStep(((t - 0.62f) / 0.38f).coerceIn(0f, 1f))
                                                    dissolve.cutHold -> 1f
                                                    else -> 0f
                                                }
                                                translationX = if (active && !fluid && !dissolve.light) {
                                                    -dissolve.direction * size.width * 0.30f * t
                                                } else 0f
                                                scaleX = if (active) 1f - 0.08f * t else 1f
                                                scaleY = if (active) 1f - 0.08f * t else 1f
                                                renderEffect = if (fluid) {
                                                    dissolve.shaderOut.effect(
                                                        false,
                                                        t,
                                                        dissolve.direction,
                                                        dissolve.punch,
                                                        dissolve.seed,
                                                        size.width,
                                                        size.height,
                                                    )
                                                } else null
                                                compositingStrategy = if (active) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                                            }
                                            .drawWithContent {
                                                drawContent()
                                                if (dissolve.outgoing != null && !dissolve.fluid && !dissolve.light) {
                                                    val edge = size.width * if (dissolve.direction > 0f) {
                                                        1f - dissolve.progress
                                                    } else {
                                                        dissolve.progress
                                                    }
                                                    val stops = if (dissolve.direction > 0f) {
                                                        arrayOf(0f to Color.Black, 0.65f to Color.Black, 1f to Color.Transparent)
                                                    } else {
                                                        arrayOf(0f to Color.Transparent, 0.35f to Color.Black, 1f to Color.Black)
                                                    }
                                                    drawRect(
                                                        brush = Brush.horizontalGradient(
                                                            colorStops = stops,
                                                            startX = edge - size.width * 0.35f,
                                                            endX = edge + size.width * 0.35f,
                                                        ),
                                                        blendMode = BlendMode.DstIn,
                                                    )
                                                }
                                            },
                                    )
                                }
                            }
                        }
                    }

                    // 4. Queue layer (smooth slide-up + fade with queueProgress 0f..1f)
                    if (q > 0.005f) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(3f)
                                .graphicsLayer {
                                    alpha = q
                                    translationY = (1f - q) * queueSlidePx
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        var dragTotal = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { dragTotal = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                if (dragAmount > 0f) {
                                                    change.consume()
                                                    dragTotal += dragAmount
                                                }
                                            },
                                            onDragEnd = {
                                                if (dragTotal > 64f) onCloseSubView()
                                            },
                                        )
                                    },
                            ) {
                                MelodicSubViewTopBar(
                                    onBack = onCloseSubView,
                                    backDescription = stringResource(Res.string.minimize_player),
                                    showMore = true,
                                    onMore = onOpenMenu,
                                )
                            }
                            MelodicQueueBody(
                                queue = queue,
                                queueIndex = queueIndex,
                                downloadedVideoIds = downloadedVideoIds,
                                controlsLocked = controlsLocked,
                                onJumpTo = onJumpTo,
                                onMoveInQueue = onMoveInQueue,
                                onDragActiveChange = onQueueDragActiveChange,
                                onSongMenu = onQueueSongMenu,
                                onBlockedControl = onBlockedControl,
                                onScrollingChange = onQueueScrollingChange,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                            MelodicSubViewMiniPlayer(
                                song = song,
                                artworkUrl = artworkUrl,
                                artistName = resolvedArtistName,
                                likeStatus = likeStatus,
                                downloaded = downloaded,
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                controlsLocked = controlsLocked,
                                nextEnabled = nextEnabled,
                                playbackPosition = position,
                                durationMs = durationMs,
                                cardColor = miniCardBg,
                                showQuickActions = false,
                                translationActive = translationActive,
                                onToggleTranslation = onToggleTranslation,
                                onOpenLyricsProviders = { showLyricsProviders = true },
                                onStartLyricShare = {},
                                onToggleLike = onToggleLike,
                                onSaveToLibrary = onSaveToLibrary,
                                onShare = onShare,
                                onOpenMenu = onOpenMenu,
                                onPlayPause = onPlayPause,
                                onNext = onNext,
                                onBlockedControl = onBlockedControl,
                                onExpandPlayer = onCloseSubView,
                            )
                        }
                    }
            }

            // Compact player actions across Main Player, Lyrics, and Queue.
            AnimatedVisibility(
                visible = !spotifyCanvasPresentation || spotifyCanvasControlsOpen || lyricsOpen || queueOpen,
                enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(260, easing = FastOutSlowInEasing)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MelodicBottomAction(
                        icon = MelodicNowPlayingIcons.Connect,
                        label = stringResource(Res.string.connect),
                        selected = false,
                        onClick = onOpenOutput,
                        onLongClick = if (inListenTogetherParty) onOpenPartyMembers else onListenTogether,
                    )
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        MelodicBottomAction(
                            icon = MelodicNowPlayingIcons.Share,
                            label = stringResource(Res.string.share),
                            selected = false,
                            onClick = { showShareMusic = true },
                        )
                        MelodicBottomAction(
                            icon = MelodicNowPlayingIcons.Queue,
                            label = stringResource(Res.string.queue),
                            selected = activePane == MelodicPlayerPane.QUEUE,
                            onClick = onOpenQueue,
                        )
                    }
                }
            }

            if (p <= 0.5f && q <= 0.5f) {
                lyricsPreview?.let { preview ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp)
                            .then(
                                when {
                                    spotifyCanvasPresentation -> {
                                        Modifier
                                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 0.dp, bottomEnd = 0.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .drawBehind {
                                                val strokeWidth = 1.dp.toPx()
                                                val inset = strokeWidth / 2f
                                                val radius = 18.dp.toPx()
                                                val bounds = Rect(inset, inset, size.width - inset, size.height - inset)
                                                val path = Path().apply {
                                                    moveTo(bounds.left + radius, bounds.top)
                                                    arcTo(
                                                        Rect(bounds.left, bounds.top, bounds.left + radius * 2f, bounds.top + radius * 2f),
                                                        -90f,
                                                        -90f,
                                                        false,
                                                    )
                                                    lineTo(bounds.left, bounds.bottom)
                                                    moveTo(bounds.right, bounds.bottom)
                                                    lineTo(bounds.right, bounds.top + radius)
                                                    arcTo(
                                                        Rect(bounds.right - radius * 2f, bounds.top, bounds.right, bounds.top + radius * 2f),
                                                        0f,
                                                        -90f,
                                                        false,
                                                    )
                                                    lineTo(bounds.left + radius, bounds.top)
                                                }
                                                drawPath(path, Color.White.copy(alpha = 0.10f), style = Stroke(width = strokeWidth))
                                            }
                                    }
                                    useStackCard -> {
                                        Modifier
                                            .drawBehind {
                                                val strokeWidth = 1.dp.toPx()
                                                val radius = 22.dp.toPx()
                                                // Single clean translucent capsule (no bottom stroke so it flows into the nav inset)
                                                val inset = strokeWidth / 2f
                                                val frontPath = Path().apply {
                                                    moveTo(inset, size.height)
                                                    lineTo(inset, inset + radius)
                                                    arcTo(
                                                        Rect(inset, inset, inset + radius * 2f, inset + radius * 2f),
                                                        180f,
                                                        90f,
                                                        false,
                                                    )
                                                    lineTo(size.width - inset - radius, inset)
                                                    arcTo(
                                                        Rect(size.width - inset - radius * 2f, inset, size.width - inset, inset + radius * 2f),
                                                        -90f,
                                                        90f,
                                                        false,
                                                    )
                                                    lineTo(size.width - inset, size.height)
                                                }
                                                drawPath(frontPath, Color.White.copy(alpha = 0.06f))
                                                drawPath(frontPath, Color.White.copy(alpha = 0.14f), style = Stroke(width = strokeWidth))
                                            }
                                    }
                                    else -> Modifier.background(Color.Transparent)
                                },
                            )
                            .clickable(role = Role.Button, onClick = onOpenLyrics)
                            .pointerInput(onOpenLyrics) {
                                var dragDistance = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragDistance = 0f },
                                    onVerticalDrag = { change, amount ->
                                        dragDistance += amount
                                        if (amount < 0f) change.consume()
                                    },
                                    onDragEnd = {
                                        if (dragDistance < -32f) onOpenLyrics()
                                    },
                                )
                            }
                            .padding(
                                start = 18.dp,
                                end = 18.dp,
                                top = if (useStackCard) 8.dp else 12.dp,
                                bottom = if (useStackCard) 14.dp else 12.dp,
                            ),
                    ) {
                        val lyricCardStyle = MaterialTheme.typography.copy(
                            titleMedium = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        MaterialTheme(typography = lyricCardStyle) {
                            preview()
                        }
                    }
                }
            }
        }
        if (showLyricsProviders) {
            MelodicLyricsProviderSheet(
                currentSource = lyricsSource,
                states = lyricsProviderStates,
                onSelect = onSelectLyricsProvider,
                onDismiss = { showLyricsProviders = false },
            )
        }
        if (showShareMusic) {
            val linkCopiedMessage = stringResource(Res.string.share_link_copied)
            MelodicShareMusicSheet(
                song = song,
                onShareApp = {
                    showShareMusic = false
                    onShare()
                },
                onCopyLink = {
                    showShareMusic = false
                    PlayerPlatform.host.showMessage(linkCopiedMessage)
                },
                onDismiss = { showShareMusic = false },
            )
        }
        if (showSongDetails) {
            MelodicSongDetailsSheet(
                song = song,
                artworkUrl = artworkUrl,
                artistName = SongAboutRepository.validArtistName(selectedDetailsArtist?.second) ?: resolvedArtistName,
                artistId = selectedDetailsArtist?.first ?: validArtistRefs.firstOrNull { it.browseId != null }?.browseId ?: song.artistId,
                onOpenAlbum = { albumId ->
                    showSongDetails = false
                    onOpenAlbum(albumId)
                },
                onOpenArtist = { resolvedName ->
                    val selected = selectedDetailsArtist
                    showSongDetails = false
                    onOpenArtist(
                        selected?.first ?: validArtistRefs.firstOrNull { it.browseId != null }?.browseId ?: song.artistId,
                        resolvedName,
                    )
                },
                onDismiss = { showSongDetails = false },
            )
        }
        // Continue the lyric card surface through the navigation inset so it
        // reaches the screen edge without a visible closing stroke.
        if (p <= 0.5f && q <= 0.5f && lyricsPreview != null && (spotifyCanvasPresentation || useStackCard)) {
            val insetAlpha = if (spotifyCanvasPresentation) 0.08f else 0.06f
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(with(density) { WindowInsets.navigationBars.getBottom(this).toDp() + 2.dp })
                    .background(Color.White.copy(alpha = insetAlpha))
                    .then(
                        if (!spotifyCanvasPresentation && useStackCard) {
                            Modifier.drawBehind {
                                val strokeWidth = 1.dp.toPx()
                                val inset = strokeWidth / 2f
                                drawLine(
                                    color = Color.White.copy(alpha = 0.14f),
                                    start = Offset(inset, 0f),
                                    end = Offset(inset, size.height),
                                    strokeWidth = strokeWidth,
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.14f),
                                    start = Offset(size.width - inset, 0f),
                                    end = Offset(size.width - inset, size.height),
                                    strokeWidth = strokeWidth,
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

@Composable
private fun MelodicSubViewTopBar(
    onBack: () -> Unit,
    backDescription: String,
    showMore: Boolean,
    onMore: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp)
                .clip(CircleShape)
                .background(MelodicCollapseFill)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MelodicInk,
                modifier = Modifier.size(24.dp),
            )
        }
        if (showMore) {
            IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.melodic_more_options),
                    tint = MelodicInk,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicLyricsBody(
    trackKey: String,
    lyrics: List<LyricLine>,
    subLines: List<LyricLine>?,
    canPick: Boolean,
    picking: Boolean,
    picked: Set<Int>,
    onPickLine: (Int) -> Unit,
    onTogglePick: (Int) -> Unit,
    playhead: LyricPlayhead,
    isPlaying: Boolean,
    lyricsUnavailable: Boolean,
    loadingText: String,
    onSeekToLine: (Long) -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    lyricsVisible: Boolean = true,
    scrollSettled: Boolean = true,
    lyricsSource: LyricsSource? = null,
    onOpenLyricsProviders: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val entries = remember(lyrics, subLines) {
        var idx = 0
        lyrics.mapIndexedNotNull { origIndex, line ->
            if (line.isGap || line.text.isBlank()) null
            else MelodicLyricEntry(idx++, line, subLines?.getOrNull(origIndex)?.takeIf { it.text.isNotBlank() })
        }
    }
    if (entries.isEmpty()) {
        Box(modifier.padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
            if (lyricsUnavailable) {
                Text(
                    text = stringResource(Res.string.lyrics_not_available),
                    color = MelodicInk.copy(alpha = 0.65f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ThreeDotsLoadingIndicator(color = MelodicInk.copy(alpha = 0.82f), dotSize = 8.dp, spacing = 6.dp)
                    Text(
                        text = loadingText,
                        color = MelodicInk.copy(alpha = 0.65f),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        return
    }

    val entryLines = remember(entries) { entries.map { it.line } }
    val isSynced = remember(entryLines) { entryLines.any { it.timeMs > 0L } }
    val hasDuet = remember(entryLines) { entryLines.any { it.alignment == LyricAlignment.End } }
    val clock = rememberLyricClock(trackKey = trackKey, playhead = playhead, isPlaying = isPlaying)
    val activeRows by remember(entryLines, isSynced) {
        derivedStateOf {
            if (!isSynced) emptyList()
            else activeLyricRows(entryLines, clock.longValue)
        }
    }
    val scrollLine = activeRows.firstOrNull() ?: -1

    val lyricsBlur by PlayerSettings.lyricsBlur.collectAsStateWithLifecycle()
    val lyricsFont by PlayerSettings.lyricsFont.collectAsStateWithLifecycle()
    val animationStyle by PlayerSettings.lyricsAnimationStyle.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val blurEnabled = isSynced && lyricsBlur && renderEffectBlurSupported

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = scrollLine.coerceAtLeast(0),
    )
    val keepScroll = remember(listState) { keepScrollInList(listState) }
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    var browsing by remember(trackKey) { mutableStateOf(false) }
    var needsInstantJump by remember(trackKey) { mutableStateOf(true) }

    LaunchedEffect(lyricsVisible) {
        if (lyricsVisible) {
            browsing = false
            needsInstantJump = true
        } else {
            needsInstantJump = true
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                browsing = true
            }
        }
    }

    LaunchedEffect(browsing, listState.isScrollInProgress, isPlaying) {
        if (browsing && !listState.isScrollInProgress && isPlaying) {
            delay(3_500L)
            browsing = false
        }
    }

    LaunchedEffect(trackKey, scrollLine, browsing, scrollSettled, lyricsVisible) {
        if (!isSynced || scrollLine < 0 || browsing) return@LaunchedEffect
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val anchorOffset = if (viewportHeight > 0) -(viewportHeight / 4) else with(density) { -96.dp.roundToPx() }
        if (!lyricsVisible) {
            listState.scrollToItem(scrollLine, scrollOffset = anchorOffset)
            needsInstantJump = false
        } else if (needsInstantJump) {
            listState.scrollToItem(scrollLine, scrollOffset = anchorOffset)
            needsInstantJump = false
        } else if (scrollSettled) {
            listState.animateScrollToItem(scrollLine, scrollOffset = anchorOffset)
        }
    }

    val leadBaseStyle = MaterialTheme.typography.headlineLarge.copy(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
    ).withLyricsFont(lyricsFont)
    val backingBaseStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
    ).withLyricsFont(lyricsFont)
    val subBaseStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ).withLyricsFont(lyricsFont)
    val subBackingBaseStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ).withLyricsFont(lyricsFont)
    val lyricRoom = 6.dp

    LazyColumn(
        state = listState,
        overscrollEffect = null,
        modifier = modifier.fadingEdges().nestedScroll(keepScroll),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = { "${it.displayIndex}_${it.line.timeMs}" }) { entry ->
            val line = entry.line
            val isActive = isSynced && entry.displayIndex in activeRows
            val sung = isSynced && scrollLine >= 0 && entry.displayIndex < scrollLine
            val distance = if (scrollLine < 0) entry.displayIndex else abs(entry.displayIndex - scrollLine)
            val alignEnd = hasDuet && line.alignment == LyricAlignment.End

            val blur by animateDpAsState(
                targetValue = when {
                    picking || !blurEnabled || browsing || isActive -> 0.dp
                    else -> MELODIC_LINE_FALLOFF_BLUR[distance.coerceAtMost(MELODIC_LINE_FALLOFF_BLUR.lastIndex)]
                },
                animationSpec = tween(400, easing = MELODIC_LYRIC_EASING),
                label = "melodicLyricBlur",
            )
            val rowAlpha by animateFloatAsState(
                targetValue = when {
                    picking && entry.displayIndex in picked -> 1f
                    picking -> 0.45f
                    !isSynced -> 0.90f
                    isActive -> 1f
                    browsing -> 0.82f
                    line.isWordSynced -> when {
                        distance == 1 -> 0.62f
                        distance == 2 -> 0.44f
                        else -> 0.30f
                    }
                    else -> when {
                        distance == 1 -> 0.38f
                        distance == 2 -> 0.35f
                        else -> 0.28f
                    }
                },
                animationSpec = if (animationStyle == LyricsAnimationStyle.SIMPLE) snap() else tween(320, easing = FastOutSlowInEasing),
                label = "melodicLyricAlpha",
            )

            val backingOpen = line.background?.let { backing ->
                val due by remember(backing, clock) {
                    derivedStateOf {
                        val now = clock.longValue
                        now >= backing.timeMs - 250L && now < backing.endMs
                    }
                }
                val wanted = !isSynced || if (backing.isWordSynced) due else isActive
                animateFloatAsState(
                    targetValue = if (wanted) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (wanted) 360 else 320,
                        easing = FastOutSlowInEasing,
                    ),
                    label = "melodicBackingOpen",
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(
                            start = if (hasDuet && alignEnd) 40.dp else 0.dp,
                            end = if (hasDuet && !alignEnd) 40.dp else 0.dp,
                        )
                        .graphicsLayer {
                            alpha = rowAlpha
                            transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0.5f)
                        }
                        .blur(blur, BlurredEdgeTreatment.Unbounded)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (picking && entry.displayIndex in picked) {
                                Modifier.background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                            } else if (picking) {
                                Modifier.background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                            } else Modifier
                        )
                        .then(
                            if (picking && entry.displayIndex in picked) {
                                Modifier.border(1.5.dp, Color.White.copy(alpha = 0.80f), RoundedCornerShape(10.dp))
                            } else Modifier
                        )
                        .combinedClickable(
                            enabled = canPick || isSynced,
                            onClick = {
                                if (picking) onTogglePick(entry.displayIndex)
                                else if (isSynced) {
                                    haptics.play(Haptic.Select)
                                    browsing = false
                                    onSeekToLine(line.timeMs)
                                }
                            },
                            onLongClick = { if (canPick) onPickLine(entry.displayIndex) },
                        ),
                ) {
                    val useWordSweep = line.isWordSynced &&
                        (animationStyle == LyricsAnimationStyle.FLUID || animationStyle == LyricsAnimationStyle.GENTLE)
                    if (useWordSweep) {
                        val dimAlpha by animateFloatAsState(
                            targetValue = if (sung && !browsing) 1f else 0.35f,
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            label = "melodicLyricDim",
                        )
                        val glowAlpha by animateFloatAsState(
                            targetValue = if (isActive && !browsing && blurEnabled && !reduceAnimation) 0.50f else 0f,
                            animationSpec = tween(360, easing = FastOutSlowInEasing),
                            label = "melodicLyricGlow",
                        )
                        val effectiveGlowAlpha = when (animationStyle) {
                            LyricsAnimationStyle.FLUID -> glowAlpha
                            LyricsAnimationStyle.GENTLE -> glowAlpha * 0.45f
                            LyricsAnimationStyle.BASIC, LyricsAnimationStyle.SIMPLE -> 0f
                        }
                        val effectiveRise = !reduceAnimation && animationStyle == LyricsAnimationStyle.FLUID
                        SweptLyricLine(
                            line = line,
                            clock = clock,
                            style = voiceStyle(leadBaseStyle, line.text, alignEnd, hasDuet),
                            dimAlpha = dimAlpha,
                            glowAlpha = effectiveGlowAlpha,
                            glowRadius = 6.dp,
                            glowRoom = lyricRoom,
                            feather = isActive && !browsing,
                            rise = effectiveRise,
                            alignEnd = alignEnd,
                            laneLocked = hasDuet,
                            color = MelodicInk,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        val lit by animateFloatAsState(
                            targetValue = if (!isSynced || sung || isActive) 1f else 0.65f,
                            animationSpec = if (animationStyle == LyricsAnimationStyle.SIMPLE) snap() else tween(260, easing = FastOutSlowInEasing),
                            label = "melodicLyricLit",
                        )
                        Text(
                            text = line.text,
                            style = voiceStyle(leadBaseStyle, line.text, alignEnd, hasDuet),
                            color = MelodicInk.copy(alpha = lit),
                            modifier = Modifier.fillMaxWidth().padding(lyricRoom),
                        )
                    }

                    AnimatedVisibility(
                        visible = entry.subLine != null,
                        enter = fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(300, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(260, easing = FastOutSlowInEasing)),
                    ) {
                        entry.subLine?.let { sub ->
                            Text(
                                text = sub.text,
                                style = voiceStyle(subBaseStyle, sub.text, alignEnd, hasDuet),
                                color = MelodicInk.copy(alpha = 0.78f),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = lyricRoom, vertical = 2.dp),
                            )
                        }
                    }

                    line.background?.let { backing ->
                        val cleanBacking = remember(backing) { backing.withoutBracketPunctuation() }
                        Column(
                            Modifier.fillMaxWidth()
                                .then(backingOpen?.let { Modifier.revealBacking(it, alignEnd) } ?: Modifier),
                        ) {
                            val useBackingSweep = cleanBacking.isWordSynced &&
                                (animationStyle == LyricsAnimationStyle.FLUID || animationStyle == LyricsAnimationStyle.GENTLE)
                            if (useBackingSweep) {
                                val backingDim by animateFloatAsState(
                                    targetValue = if (sung && !browsing) 1f else 0.35f,
                                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                                    label = "melodicBackingDim",
                                )
                                SweptLyricLine(
                                    line = cleanBacking,
                                    clock = clock,
                                    style = voiceStyle(backingBaseStyle, cleanBacking.text, alignEnd, hasDuet),
                                    dimAlpha = backingDim,
                                    glowAlpha = 0f,
                                    glowRoom = 0.dp,
                                    feather = isActive && !browsing,
                                    rise = false,
                                    alignEnd = alignEnd,
                                    laneLocked = hasDuet,
                                    color = MelodicInk,
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(horizontal = lyricRoom)
                                        .graphicsLayer { alpha = 0.72f },
                                )
                            } else {
                                Text(
                                    text = cleanBacking.text,
                                    style = voiceStyle(backingBaseStyle, cleanBacking.text, alignEnd, hasDuet),
                                    color = MelodicInk.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = lyricRoom),
                                )
                            }
                            entry.subLine?.background
                                ?.takeIf { it.text.isNotBlank() && it.text != backing.text }
                                ?.let { subBacking ->
                                    val cleanSubBacking = remember(subBacking) { subBacking.withoutBracketPunctuation() }
                                    Text(
                                        text = cleanSubBacking.text,
                                        style = voiceStyle(subBackingBaseStyle, cleanSubBacking.text, alignEnd, hasDuet),
                                        color = MelodicInk.copy(alpha = 0.60f),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = lyricRoom, vertical = 2.dp),
                                    )
                                }
                        }
                    }
                }
            }
        }
        if (onOpenLyricsProviders != null) {
            item(key = "melodic_lyrics_provider_footer") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = lyricRoom, end = lyricRoom, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val providerLabel = lyricsSource?.label ?: stringResource(Res.string.lyrics_provider_local)
                    Text(
                        text = stringResource(Res.string.lyrics_provider_footer, providerLabel),
                        color = MelodicInk.copy(alpha = 0.58f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(Res.string.lyrics_provider_change),
                        color = MelodicInk.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onOpenLyricsProviders)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MelodicQueueBody(
    queue: List<Song>,
    queueIndex: Int,
    downloadedVideoIds: Set<String>,
    controlsLocked: Boolean,
    onJumpTo: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    onSongMenu: (Int, Song) -> Unit,
    onBlockedControl: () -> Unit,
    onScrollingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showHistory by PlayerSettings.showQueueHistory.collectAsStateWithLifecycle()
    val tracks = remember(queue, queueIndex, showHistory) { splitQueue(queue, queueIndex, showHistory = showHistory) }
    val nowPlayingIndex = if (tracks.history.isNotEmpty()) tracks.history.size + 1 else 0
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = nowPlayingIndex)
    val keepScroll = remember(listState) { keepScrollInList(listState) }
    val drag = rememberQueueDrag(listState, tracks, onMoveInQueue, onDragActiveChange)
    val haptics = rememberHaptics()
    var hasScrolledOnce by remember { mutableStateOf(false) }

    LaunchedEffect(tracks.nowPlaying?.key, showHistory, tracks.history.size) {
        if (tracks.nowPlaying != null) {
            if (hasScrolledOnce) {
                listState.animateScrollToItem(nowPlayingIndex)
            } else {
                listState.scrollToItem(nowPlayingIndex)
            }
            hasScrolledOnce = true
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }

    Box(modifier) {
        LazyColumn(
            state = listState,
            overscrollEffect = null,
            modifier = Modifier.fillMaxSize().fadingEdges().nestedScroll(keepScroll),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (tracks.history.isNotEmpty()) {
                item(key = "header-history") {
                    Text(
                        text = stringResource(Res.string.previously_played),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                    )
                }
                items(tracks.history, key = { it.key }) { track ->
                    MelodicQueueRow(
                        song = track.song,
                        isCurrent = false,
                        isDownloaded = track.song.localUri != null || track.song.videoId in downloadedVideoIds,
                        onClick = {
                            if (controlsLocked) onBlockedControl()
                            else {
                                haptics.play(Haptic.Tap)
                                onJumpTo(track.timelineIndex)
                            }
                        },
                        onOpenMenu = { onSongMenu(track.timelineIndex, track.song) },
                    )
                }
            }
            tracks.nowPlaying?.let { np ->
                item(key = np.key) {
                    MelodicQueueRow(
                        song = np.song,
                        isCurrent = true,
                        isDownloaded = np.song.localUri != null || np.song.videoId in downloadedVideoIds,
                        onClick = {
                            if (controlsLocked) onBlockedControl()
                            else {
                                haptics.play(Haptic.Tap)
                                onJumpTo(np.timelineIndex)
                            }
                        },
                        onOpenMenu = { onSongMenu(np.timelineIndex, np.song) },
                    )
                }
            }
            melodicQueueSection(
                rows = tracks.user,
                section = QueueSection.USER,
                drag = drag,
                downloadedVideoIds = downloadedVideoIds,
                controlsLocked = controlsLocked,
                onJumpTo = { idx ->
                    if (controlsLocked) onBlockedControl()
                    else {
                        haptics.play(Haptic.Tap)
                        onJumpTo(idx)
                    }
                },
                onSongMenu = onSongMenu,
                onStartDragHaptic = { haptics.play(Haptic.Select) },
            )
            melodicQueueSection(
                rows = tracks.context,
                section = QueueSection.CONTEXT,
                drag = drag,
                downloadedVideoIds = downloadedVideoIds,
                controlsLocked = controlsLocked,
                onJumpTo = { idx ->
                    if (controlsLocked) onBlockedControl()
                    else {
                        haptics.play(Haptic.Tap)
                        onJumpTo(idx)
                    }
                },
                onSongMenu = onSongMenu,
                onStartDragHaptic = { haptics.play(Haptic.Select) },
            )
            melodicQueueSection(
                rows = tracks.autoplay,
                section = QueueSection.AUTOPLAY,
                drag = drag,
                downloadedVideoIds = downloadedVideoIds,
                controlsLocked = controlsLocked,
                onJumpTo = { idx ->
                    if (controlsLocked) onBlockedControl()
                    else {
                        haptics.play(Haptic.Tap)
                        onJumpTo(idx)
                    }
                },
                onSongMenu = onSongMenu,
                onStartDragHaptic = { haptics.play(Haptic.Select) },
            )
        }

        drag.held?.let { held ->
            Box(Modifier.matchParentSize().padding(horizontal = 20.dp)) {
                MelodicQueueRow(
                    song = held.song,
                    isCurrent = false,
                    isDownloaded = held.song.localUri != null || held.song.videoId in downloadedVideoIds,
                    lifted = true,
                    onClick = {},
                    onOpenMenu = {},
                    modifier = Modifier.offset { IntOffset(0, drag.heldTop.roundToInt()) },
                )
            }
        }
    }
}

private fun LazyListScope.melodicQueueSection(
    rows: List<QueueTrack>,
    section: QueueSection,
    drag: QueueDrag,
    downloadedVideoIds: Set<String>,
    controlsLocked: Boolean,
    onJumpTo: (Int) -> Unit,
    onSongMenu: (Int, Song) -> Unit,
    onStartDragHaptic: () -> Unit,
) {
    items(rows, key = { it.key }) { track ->
        val held = drag.held?.key == track.key
        if (held) {
            DisposableEffect(Unit) { onDispose { drag.end(track.key) } }
        }
        val dragModifier = if (!controlsLocked) {
            Modifier.pointerInput(track.key, section) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        onStartDragHaptic()
                        drag.start(track.key, section)
                    },
                    onDragEnd = { drag.end(track.key) },
                    onDragCancel = { drag.end(track.key) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        drag.drag(dragAmount.y)
                    },
                )
            }
        } else {
            Modifier
        }
        MelodicQueueRow(
            song = track.song,
            isCurrent = false,
            isDownloaded = track.song.localUri != null || track.song.videoId in downloadedVideoIds,
            onClick = { onJumpTo(track.timelineIndex) },
            onOpenMenu = { onSongMenu(track.timelineIndex, track.song) },
            modifier = (if (held) Modifier.alpha(0f) else Modifier.animateItem()).then(dragModifier),
        )
    }
}

@Composable
private fun MelodicQueueRow(
    song: Song,
    isCurrent: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit,
    lifted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val artUrl = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    lifted -> Color.White.copy(alpha = 0.14f)
                    isCurrent -> Color.White.copy(alpha = 0.08f)
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            if (artUrl != null) {
                AsyncImage(
                    model = artUrl,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp),
                )
            }
            if (isDownloaded) {
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC8C8CC))
                        .border(1.dp, Color(0xFF141416), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(Res.string.downloaded),
                        tint = Color(0xFF141416),
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = song.title,
                color = MelodicInk,
                fontSize = 15.5.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = SongAboutRepository.validArtistName(song.artist) ?: "Unknown artist",
                color = Color.White.copy(alpha = 0.60f),
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = stringResource(Res.string.now_playing),
                tint = MelodicInk.copy(alpha = 0.85f),
                modifier = Modifier.padding(end = 6.dp).size(18.dp),
            )
        }
        IconButton(onClick = onOpenMenu, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(Res.string.melodic_more_options),
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MelodicSubViewMiniPlayer(
    song: Song,
    artworkUrl: String?,
    artistName: String,
    likeStatus: LikeStatus,
    downloaded: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    controlsLocked: Boolean,
    nextEnabled: Boolean,
    playbackPosition: PlaybackPosition,
    durationMs: Long,
    cardColor: Color,
    showQuickActions: Boolean,
    translationActive: Boolean,
    onToggleTranslation: () -> Unit,
    onOpenLyricsProviders: () -> Unit,
    onStartLyricShare: () -> Unit,
    onToggleLike: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onShare: () -> Unit,
    onOpenMenu: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onBlockedControl: () -> Unit,
    onExpandPlayer: () -> Unit,
) {
    val displayArtistName = SongAboutRepository.validArtistName(artistName)
        ?: SongAboutRepository.validArtistName(song.artist).orEmpty()
    val haptics = rememberHaptics()
    val cardShape = remember { RoundedCornerShape(22.dp) }
    val thumbUrl = remember(artworkUrl, song.thumbnailUrl) {
        (artworkUrl ?: song.thumbnailUrl)?.artworkAt(ROW_ART_PX)
    }

    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(cardShape)
            .background(cardColor.copy(alpha = 0.94f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onExpandPlayer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (showQuickActions) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MelodicMiniRoundAction(
                    icon = if (likeStatus == LikeStatus.LIKE) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    description = stringResource(Res.string.like),
                    tint = if (likeStatus == LikeStatus.LIKE) MaterialTheme.colorScheme.primary else MelodicInk,
                    onClick = {
                        haptics.play(if (likeStatus == LikeStatus.LIKE) Haptic.ToggleOff else Haptic.ToggleOn)
                        onToggleLike()
                    },
                )
                MelodicMiniRoundAction(
                    icon = MelodicNowPlayingIcons.TranslateLyrics,
                    description = stringResource(Res.string.translate_lyrics),
                    active = translationActive,
                    onClick = onToggleTranslation,
                )
                MelodicMiniRoundAction(
                    icon = MelodicNowPlayingIcons.Share,
                    description = stringResource(Res.string.share),
                    onClick = onStartLyricShare,
                )
                MelodicMiniRoundAction(
                    icon = MelodicNowPlayingIcons.LyricsProvider,
                    description = stringResource(Res.string.choose_lyrics_provider),
                    onClick = onOpenLyricsProviders,
                )
                Spacer(Modifier.weight(1f))
                MelodicMiniRoundAction(
                    icon = Icons.Rounded.MoreVert,
                    description = stringResource(Res.string.melodic_more_options),
                    onClick = onOpenMenu,
                )
            }
            HorizontalDivider(
                Modifier.padding(vertical = 10.dp),
                thickness = 0.5.dp,
                color = Color.White.copy(alpha = 0.10f),
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbUrl != null) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (downloaded) {
                    Box(
                        Modifier.align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC8C8CC))
                            .border(1.dp, Color(0xFF141416), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(Res.string.downloaded),
                            tint = Color(0xFF141416),
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }
            }
            Column(
                Modifier.weight(1f).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.weight(1f).padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = song.title,
                            color = MelodicInk,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (displayArtistName.isNotBlank() || song.isExplicit == true) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (song.isExplicit == true) {
                                    MelodicExplicitBadge()
                                }
                                if (displayArtistName.isNotBlank()) {
                                    Text(
                                        text = displayArtistName,
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = {
                                when {
                                    controlsLocked -> onBlockedControl()
                                    nextEnabled -> {
                                        haptics.play(Haptic.SkipNext)
                                        onNext()
                                    }
                                }
                            },
                            enabled = controlsLocked || nextEnabled,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = MelodicNowPlayingIcons.SkipNext,
                                contentDescription = stringResource(Res.string.widget_next),
                                tint = MelodicInk.copy(alpha = if (controlsLocked || !nextEnabled) 0.40f else 1f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Box(
                            Modifier.size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(enabled = !isLoading) {
                                    if (controlsLocked) onBlockedControl()
                                    else {
                                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                                        onPlayPause()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = MelodicInk,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else MelodicNowPlayingIcons.Play,
                                    contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                                    tint = MelodicInk.copy(alpha = if (controlsLocked) 0.45f else 1f),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                Canvas(Modifier.fillMaxWidth().height(2.5.dp).clip(CircleShape)) {
                    drawRect(Color.White.copy(alpha = 0.18f), Offset.Zero, size)
                    if (durationMs > 0L) {
                        val fraction = (playbackPosition.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        if (fraction > 0f) {
                            drawRect(Color.White, Offset.Zero, Size(size.width * fraction, size.height))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicRoundAction(
    icon: ImageVector,
    description: String,
    tint: Color = MelodicInk,
    fillColor: Color = MelodicActionFill,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(fillColor)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ).semantics { contentDescription = description; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun MelodicMiniRoundAction(
    icon: ImageVector,
    description: String,
    tint: Color = MelodicInk,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(38.dp).clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.22f) else MelodicMiniActionFill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun MelodicLyricsPickBar(
    shareEnabled: Boolean,
    onCancel: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Color(0xF01C1C20))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MelodicPickAction(stringResource(Res.string.cancel), false, true, Modifier.weight(1f), onCancel)
        MelodicPickAction(stringResource(Res.string.share), true, shareEnabled, Modifier.weight(1f), onShare)
    }
}

@Composable
private fun MelodicPickAction(
    label: String,
    accent: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Row(
        modifier.clip(CircleShape)
            .background(if (accent) Color.White.copy(alpha = if (enabled) 1f else 0.28f) else Color.White.copy(alpha = 0.10f))
            .clickable(enabled = enabled) {
                haptics.play(if (accent) Haptic.Select else Haptic.Tap)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (accent) Color(0xFF18181B).copy(alpha = if (enabled) 1f else 0.45f) else Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicLyricsProviderSheet(
    currentSource: LyricsSource?,
    states: Map<LyricsSource, LyricsProviderState>,
    onSelect: (LyricsSource) -> Unit,
    onDismiss: () -> Unit,
) {
    val savedOrder by PlayerSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val ordered = remember(savedOrder) { LyricsSource.ordered(savedOrder) }
    val sources = remember(ordered, states, currentSource) {
        val rank = { source: LyricsSource ->
            when {
                source == currentSource -> 0
                states[source] == LyricsProviderState.FOUND -> 1
                states[source] == LyricsProviderState.NOT_FOUND -> 3
                else -> 2
            }
        }
        ordered.sortedBy(rank)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val haptics = rememberHaptics()
    val pickLyricsFile = PlayerPlatform.host.rememberLyricsFilePicker(onApplied = onDismiss)

    LaunchedEffect(Unit) {
        PlayerPlatform.host.checkAllLyricsProviders()
    }
    LaunchedEffect(sheetState) { sheetState.partialExpand() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color(0xFF161618),
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = {
            Box(
                Modifier.padding(top = 12.dp, bottom = 12.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.30f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Proveedor de letras",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Column(
                Modifier.fillMaxWidth().drawBehind {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.35f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 10.dp.toPx())),
                        ),
                    )
                }.clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = pickLyricsFile != null) {
                        haptics.play(Haptic.Select)
                        pickLyricsFile?.invoke()
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("+", color = Color.White, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal)
                Text("Añadir letra", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Un archivo .lrc, .ttml o .txt", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
            }
            sources.forEach { source ->
                val state = states[source] ?: LyricsProviderState.NOT_FETCHED
                val current = source == currentSource
                val subtitle = when {
                    current -> "En uso"
                    state == LyricsProviderState.FOUND && source == LyricsSource.YOUTUBE_MUSIC -> "Texto simple"
                    state == LyricsProviderState.FOUND && source.wordSynced -> "Por palabra"
                    state == LyricsProviderState.FOUND -> "Por línea"
                    state == LyricsProviderState.NOT_FOUND -> "No encontrada"
                    else -> "Comprobando…"
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF222225))
                        .clickable(enabled = !current && state != LyricsProviderState.NOT_FOUND) {
                            haptics.play(Haptic.Select)
                            onSelect(source)
                            if (state == LyricsProviderState.FOUND) onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape)
                            .background(when (state) {
                                LyricsProviderState.FOUND -> Color(0xFF34C759)
                                LyricsProviderState.NOT_FOUND -> Color(0xFFFF453A)
                                else -> Color(0xFF77777D)
                            }),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(source.label, color = Color.White.copy(alpha = if (state == LyricsProviderState.NOT_FOUND) 0.5f else 1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(subtitle, color = if (current) Color.White else Color(0xFF9A9A9A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MelodicModeButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MelodicInk.copy(alpha = if (active) 1f else 0.72f),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun MelodicTransportButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    iconSize: Dp,
    fillColor: Color = if (size == 66.dp) Color.White.copy(alpha = 0.16f) else MelodicControlFill,
    enabled: Boolean,
    blocked: Boolean,
    onBlockedControl: () -> Unit,
    onClick: () -> Unit,
    loading: Boolean = false,
) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(fillColor)
            .clickable(role = Role.Button) {
                when {
                    blocked -> onBlockedControl()
                    enabled -> onClick()
                }
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = MelodicInk, strokeWidth = 2.dp, modifier = Modifier.size(27.dp))
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = MelodicInk.copy(alpha = if (enabled || blocked) 1f else 0.35f),
                modifier = Modifier.size(if (size == 66.dp) 31.dp else 25.dp),
            )
        }
    }
}

@Composable
private fun MelodicBottomAction(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val contentTint by animateColorAsState(
        targetValue = MelodicInk.copy(alpha = if (selected) 1f else 0.72f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "melodicBottomTabTint",
    )
    Box(
        modifier = (if (onLongClick == null) {
            modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            modifier.combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClickLabel = stringResource(Res.string.listen_together_open),
                onLongClick = onLongClick,
            )
        }).size(40.dp).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(21.dp))
    }
}

/** Exact 24dp line icons supplied for the Melodic Dark player footer and controls. */
internal object MelodicNowPlayingIcons {
    private val stroke = SolidColor(Color.White)

    val LyricsProvider: ImageVector by lazy {
        ImageVector.Builder("melodic_lyrics_provider", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M2.5 12C2.5 7.52166 2.5 5.28249 3.89124 3.89124C5.28249 2.5 7.52166 2.5 12 2.5C16.4783 2.5 18.7175 2.5 20.1088 3.89124C21.5 5.28249 21.5 7.52166 21.5 12C21.5 16.4783 21.5 18.7175 20.1088 20.1088C18.7175 21.5 16.4783 21.5 12 21.5C7.52166 21.5 5.28249 21.5 3.89124 20.1088C2.5 18.7175 2.5 16.4783 2.5 12Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(pathData = addPathNodes("M18 18H10"), fill = null, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            addPath(pathData = addPathNodes("M18 14H15M12 14H10"), fill = null, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }.build()
    }

    val TranslateLyrics: ImageVector by lazy {
        ImageVector.Builder("melodic_translate_lyrics", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(pathData = addPathNodes("M4 5H14M9 3V5M12 5C11.5 9 9 12 5 14"), fill = null, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            addPath(pathData = addPathNodes("M6 8C7 10 9 12 12 13M14 20L18 10L22 20M15.5 16H20.5"), fill = null, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }.build()
    }

    val Lyrics: ImageVector by lazy {
        ImageVector.Builder("melodic_lyrics", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.5f, 8.5f); lineTo(16.5f, 8.5f)
                moveTo(7.5f, 12.5f); lineTo(13f, 12.5f)
            }
            addPath(
                pathData = addPathNodes("M2 10.5C2 9.72921 2.01346 8.97679 2.03909 8.2503C2.12282 5.87683 2.16469 4.69009 3.13007 3.71745C4.09545 2.74481 5.3157 2.6926 7.7562 2.58819C9.09517 2.5309 10.5209 2.5 12 2.5C13.4791 2.5 14.9048 2.5309 16.2438 2.58819C18.6843 2.6926 19.9046 2.74481 20.8699 3.71745C21.8353 4.69009 21.8772 5.87683 21.9609 8.2503C21.9865 8.97679 22 9.72921 22 10.5C22 11.2708 21.9865 12.0232 21.9609 12.7497C21.8772 15.1232 21.8353 16.3099 20.8699 17.2826C19.9046 18.2552 18.6843 18.3074 16.2437 18.4118C15.5098 18.4432 14.7498 18.4667 13.9693 18.4815C13.2282 18.4955 12.8576 18.5026 12.532 18.6266C12.2064 18.7506 11.9325 18.9855 11.3845 19.4553L9.20503 21.3242C9.07273 21.4376 8.90419 21.5 8.72991 21.5C8.32679 21.5 8 21.1732 8 20.7701V18.4219C7.91842 18.4186 7.83715 18.4153 7.75619 18.4118C5.31569 18.3074 4.09545 18.2552 3.13007 17.2825C2.16469 16.3099 2.12282 15.1232 2.03909 12.7497C2.01346 12.0232 2 11.2708 2 10.5Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Connect: ImageVector by lazy {
        ImageVector.Builder("melodic_connect", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M3.5 10C3.5 6.22876 3.5 4.34315 4.7448 3.17157C5.98959 2 7.99306 2 12 2C16.0069 2 18.0104 2 19.2552 3.17157C20.5 4.34315 20.5 6.22876 20.5 10V14C20.5 17.7712 20.5 19.6569 19.2552 20.8284C18.0104 22 16.0069 22 12 22C7.99306 22 5.98959 22 4.7448 20.8284C3.5 19.6569 3.5 17.7712 3.5 14V10Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(pathData = addPathNodes("M12 11A3.5 3.5 0 1 0 12 18A3.5 3.5 0 1 0 12 11Z"), fill = null, stroke = stroke, strokeLineWidth = 1.5f)
            addPath(pathData = addPathNodes("M10 6H14"), fill = null, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round)
        }.build()
    }

    val Queue: ImageVector by lazy {
        ImageVector.Builder("melodic_queue", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 5f); lineTo(20f, 5f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 19f); lineTo(20f, 19f)
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder("melodic_download", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M22 12C22 17.5228 17.5228 22 12 22C6.47715 22 2 17.5228 2 12C2 6.47715 6.47715 2 12 2C17.5228 2 22 6.47715 22 12Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M16 12.5C16 12.5 13.054 16.4999 12 16.4999C10.9459 16.4999 8 12.4999 8 12.4999M12 15.9999V7.49994"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("melodic_share", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M8 7C8 7 10.1958 4.28386 11.4044 3.23889C11.5987 3.0709 11.8169 2.99152 12.0337 3.00072C12.2282 3.00897 12.4215 3.08844 12.5958 3.23912C13.8041 4.28428 16 7 16 7M12.0337 4L12.0337 15"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M8 11C6.59987 11 5.8998 11 5.36502 11.2725C4.89462 11.5122 4.51217 11.8946 4.27248 12.365C4 12.8998 4 13.5999 4 15V16C4 18.357 4 19.5355 4.73223 20.2678C5.46447 21 6.64298 21 9 21H15C17.357 21 18.5355 21 19.2678 20.2678C20 19.5355 20 18.357 20 16V15C20 13.5999 20 12.8998 19.7275 12.365C19.4878 11.8946 19.1054 11.5122 18.635 11.2725C18.1002 11 17.4001 11 16 11"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder("melodic_play", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M18.8906 12.846C18.5371 14.189 16.8667 15.138 13.5257 17.0361C10.296 18.8709 8.6812 19.7884 7.37983 19.4196C6.8418 19.2671 6.35159 18.9776 5.95624 18.5787C5 17.6139 5 15.7426 5 12C5 8.2574 5 6.3861 5.95624 5.42132C6.35159 5.02245 6.8418 4.73288 7.37983 4.58042C8.6812 4.21165 10.296 5.12907 13.5257 6.96393C16.8667 8.86197 18.5371 9.811 18.8906 11.154C19.0365 11.7084 19.0365 12.2916 18.8906 12.846Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder("melodic_pause", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M4 7C4 5.58579 4 4.87868 4.43934 4.43934C4.87868 4 5.58579 4 7 4C8.41421 4 9.12132 4 9.56066 4.43934C10 4.87868 10 5.58579 10 7V17C10 18.4142 10 19.1213 9.56066 19.5607C9.12132 20 8.41421 20 7 20C5.58579 20 4.87868 20 4.43934 19.5607C4 19.1213 4 18.4142 4 17V7Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M14 7C14 5.58579 14 4.87868 14.4393 4.43934C14.8787 4 15.5858 4 17 4C18.4142 4 19.1213 4 19.5607 4.43934C20 4.87868 20 5.58579 20 7V17C20 18.4142 20 19.1213 19.5607 19.5607C19.1213 20 18.4142 20 17 20C15.5858 20 14.8787 20 14.4393 19.5607C14 19.1213 14 18.4142 14 17V7Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder("melodic_skip_next", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M15.9273 12.6258C15.6729 13.8374 14.3192 14.7077 11.6119 16.4481C8.66747 18.3411 7.19522 19.2876 6.0027 18.9229C5.59881 18.7994 5.22681 18.5823 4.91445 18.2876C3.99219 17.4178 3.99219 15.6118 3.99219 12C3.99219 8.38816 3.99219 6.58224 4.91445 5.71235C5.22681 5.41773 5.59881 5.20057 6.0027 5.07707C7.19522 4.71243 8.66746 5.6589 11.6119 7.55186C14.3192 9.29233 15.6729 10.1626 15.9273 11.3742C16.0138 11.7865 16.0138 12.2135 15.9273 12.6258Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M19.9922 5V19"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }

    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder("melodic_skip_previous", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M8.06492 12.6258C8.31931 13.8374 9.67295 14.7077 12.3802 16.4481C15.3247 18.3411 16.797 19.2876 17.9895 18.9229C18.3934 18.7994 18.7654 18.5823 19.0777 18.2876C20 17.4178 20 15.6118 20 12C20 8.38816 20 6.58224 19.0777 5.71235C18.7654 5.41773 18.3934 5.20057 17.9895 5.07707C16.797 4.71243 15.3247 5.6589 12.3802 7.55186C9.67295 9.29233 8.31931 10.1626 8.06492 11.3742C7.97836 11.7865 7.97836 12.2135 8.06492 12.6258Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,            )
            addPath(
                pathData = addPathNodes("M4 4L4 20"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }

    val AddToPlaylist: ImageVector by lazy {
        ImageVector.Builder("melodic_add_to_playlist", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 5f); lineTo(17f, 5f)
                moveTo(3f, 12f); lineTo(11f, 12f)
                moveTo(15f, 12.0009f); lineTo(21f, 12.0009f)
                moveTo(17.995f, 15.0059f); lineTo(17.995f, 9.00586f)
                moveTo(3f, 19f); lineTo(17f, 19f)
            }
        }.build()
    }

    val Shuffle: ImageVector by lazy {
        ImageVector.Builder("melodic_shuffle", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M19.5576 4L20.4551 4.97574C20.8561 5.41165 21.0566 5.62961 20.9861 5.81481C20.9155 6 20.632 6 20.0649 6C18.7956 6 17.2771 5.79493 16.1111 6.4733C15.3903 6.89272 14.8883 7.62517 14.0392 9M3 18H4.58082C6.50873 18 7.47269 18 8.2862 17.5267C9.00708 17.1073 9.50904 16.3748 10.3582 15"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M19.5576 20L20.4551 19.0243C20.8561 18.5883 21.0566 18.3704 20.9861 18.1852C20.9155 18 20.632 18 20.0649 18C18.7956 18 17.2771 18.2051 16.1111 17.5267C15.2976 17.0534 14.7629 16.1815 13.6935 14.4376L10.7038 9.5624C9.63441 7.81853 9.0997 6.9466 8.2862 6.4733C7.47269 6 6.50873 6 4.58082 6H3"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    private const val REPEAT_LOOP_TOP =
        "M16.3884 3L17.3913 3.97574C17.8393 4.41165 18.0633 4.62961 17.9844 4.81481C17.9056 5 17.5888 5 16.9552 5H9.19422C5.22096 5 2 8.13401 2 12C2 13.4872 2.47668 14.8662 3.2895 16"
    private const val REPEAT_LOOP_BOTTOM =
        "M7.61156 21L6.60875 20.0243C6.16074 19.5883 5.93673 19.3704 6.01557 19.1852C6.09441 19 6.4112 19 7.04478 19H14.8058C18.779 19 22 15.866 22 12C22 10.5128 21.5233 9.13383 20.7105 8"

    private fun buildRepeatIcon(name: String, centerPath: String?): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes(REPEAT_LOOP_TOP),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes(REPEAT_LOOP_BOTTOM),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            if (centerPath != null) {
                addPath(
                    pathData = addPathNodes(centerPath),
                    fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val RepeatAll: ImageVector by lazy { buildRepeatIcon("melodic_repeat_all", null) }
    val RepeatOff: ImageVector by lazy { buildRepeatIcon("melodic_repeat_off", "M9 12H15") }
    val RepeatOne: ImageVector by lazy {
        buildRepeatIcon(
            name = "melodic_repeat_one",
            centerPath = "M13 15L13 9.31633C13 9.05613 12.7178 8.90761 12.52 9.06373L11 10.2636",
        )
    }

    val Fullscreen: ImageVector by lazy {
        ImageVector.Builder("melodic_fullscreen", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M15.5 21C16.8956 21 17.5933 21 18.1611 20.8278C19.4395 20.44 20.44 19.4395 20.8278 18.1611C21 17.5933 21 16.8956 21 15.5M21 8.5C21 7.10444 21 6.40666 20.8278 5.83886C20.44 4.56046 19.4395 3.56004 18.1611 3.17224C17.5933 3 16.8956 3 15.5 3M8.5 21C7.10444 21 6.40666 21 5.83886 20.8278C4.56046 20.44 3.56004 19.4395 3.17224 18.1611C3 17.5933 3 16.8956 3 15.5M3 8.5C3 7.10444 3 6.40666 3.17224 5.83886C3.56004 4.56046 4.56046 3.56004 5.83886 3.17224C6.40666 3 7.10444 3 8.5 3"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val VideoQualityHd: ImageVector by lazy {
        ImageVector.Builder("melodic_video_quality_hd", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M2 11C2 8.17157 2 6.75736 2.87868 5.87868C3.75736 5 5.17157 5 8 5H16C18.8284 5 20.2426 5 21.1213 5.87868C22 6.75736 22 8.17157 22 11V13C22 15.8284 22 17.2426 21.1213 18.1213C20.2426 19 18.8284 19 16 19H8C5.17157 19 3.75736 19 2.87868 18.1213C2 17.2426 2 15.8284 2 13V11Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M10 9V15M6 9V15M6 12H10"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M14 15V9H15C15.9319 9 16.3978 9 16.7654 9.15224C17.2554 9.35523 17.6448 9.74458 17.8478 10.2346C18 10.6022 18 11.0681 18 12C18 12.9319 18 13.3978 17.8478 13.7654C17.6448 14.2554 17.2554 14.6448 16.7654 14.8478C16.3978 15 15.9319 15 15 15H14Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val Replay10: ImageVector by lazy {
        ImageVector.Builder("melodic_replay_10", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12 5L10.8961 3.45459C10.4851 2.87911 10.2795 2.59137 10.4093 2.32411C10.5391 2.05684 10.8689 2.04153 11.5286 2.01092C11.6848 2.00367 11.842 2 12 2C17.5228 2 22 6.47715 22 12C22 17.5228 17.5228 22 12 22C6.47715 22 2 17.5228 2 12C2 8.72836 3.57111 5.82368 6 3.99927"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M7.99219 11.004C8.52019 10.584 9.00019 9.89143 9.30019 10.02C9.60019 10.1486 9.50419 10.572 9.50419 11.232C9.50419 11.892 9.50419 14.6847 9.50419 16.008"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M16.0022 12.6C16.0022 11.22 16.0682 10.848 15.8042 10.404C15.5402 9.96001 14.8802 9.99841 14.2202 9.99841C13.5602 9.99841 13.0802 9.96001 12.7622 10.32C12.3722 10.74 12.5402 11.52 12.4922 12.6C12.6002 14.04 12.3062 15.18 12.7562 15.66C13.0802 16.056 13.6553 15.996 14.3402 16.008C15.0201 15.9997 15.4322 16.032 15.7682 15.648C16.1402 15.312 15.9602 13.98 16.0022 12.6Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }

    val Forward10: ImageVector by lazy {
        ImageVector.Builder("melodic_forward_10", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12 5L13.1039 3.45459C13.5149 2.87911 13.7205 2.59137 13.5907 2.32411C13.4609 2.05684 13.1311 2.04153 12.4714 2.01092C12.3152 2.00367 12.158 2 12 2C6.4772 2 2 6.47715 2 12C2 17.5228 6.4772 22 12 22C17.5229 22 22 17.5228 22 12C22 8.72836 20.4289 5.82368 18 3.99927"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M7.99219 11.004C8.52019 10.584 9.00019 9.89143 9.30019 10.02C9.60019 10.1486 9.50419 10.572 9.50419 11.232C9.50419 11.892 9.50419 14.6847 9.50419 16.008"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
            addPath(
                pathData = addPathNodes("M16.0022 12.6C16.0022 11.22 16.0682 10.848 15.8042 10.404C15.5402 9.96001 14.8802 9.99841 14.2202 9.99841C13.5602 9.99841 13.0802 9.96001 12.7622 10.32C12.3722 10.74 12.5402 11.52 12.4922 12.6C12.6002 14.04 12.3062 15.18 12.7562 15.66C13.0802 16.056 13.6553 15.996 14.3402 16.008C15.0201 15.9997 15.4322 16.032 15.7682 15.648C16.1402 15.312 15.9602 13.98 16.0022 12.6Z"),
                fill = null, stroke = stroke, strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
            )
        }.build()
    }
}
