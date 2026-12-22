package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.TAB_HOME
import com.music.bitchord.TAB_LIBRARY
import com.music.bitchord.TAB_SEARCH
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.download.Downloads
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.components.OfflineStatusBanner
import com.music.bitchord.ui.components.QueueActionNotice
import com.music.bitchord.ui.components.OfflineStatusBanner
import com.music.bitchord.ui.components.QueueActionNoticeHost
import com.music.bitchord.ui.components.rememberRemoteArtworkUrl
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.rememberArtworkPalette


private fun melodicStrokeIcon(name: String, pathData: String, strokeWidth: Float): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()

private val MelodicHomeIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_home",
        pathData = "M12.8924 2.80982L21.4876 9.59547C21.8112 9.85095 22 10.2405 22 10.6528C22 11.3969 21.3969 12 20.6528 12H20V15.5C20 18.3284 20 19.7426 19.1213 20.6213C18.2426 21.5 16.8284 21.5 14 21.5H10C7.17157 21.5 5.75736 21.5 4.87868 20.6213C4 19.7426 4 18.3284 4 15.5V12H3.34716C2.60315 12 2 11.3969 2 10.6528C2 10.2405 2.1888 9.85095 2.5124 9.59547L11.1076 2.80982C11.3617 2.60915 11.6761 2.5 12 2.5C12.3239 2.5 12.6383 2.60915 12.8924 2.80982Z M14.5 21.5V17C14.5 16.0654 14.5 15.5981 14.299 15.25C14.1674 15.022 13.978 14.8326 13.75 14.701C13.4019 14.5 12.9346 14.5 12 14.5C11.0654 14.5 10.5981 14.5 10.25 14.701C10.022 14.8326 9.83261 15.022 9.70096 15.25C9.5 15.5981 9.5 16.0654 9.5 17V21.5",
        strokeWidth = 1.5f,
    )
}

private val MelodicLibraryIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_library",
        pathData = "M3 15C3 12.1911 3 10.7866 3.67412 9.77772C3.96596 9.34096 4.34096 8.96596 4.77772 8.67412C5.78661 8 7.19108 8 10 8H14C16.8089 8 18.2134 8 19.2223 8.67412C19.659 8.96596 20.034 9.34096 20.3259 9.77772C21 10.7866 21 12.1911 21 15C21 17.8089 21 19.2134 20.3259 20.2223C20.034 20.659 19.659 21.034 19.2223 21.3259C18.2134 22 16.8089 22 14 22H10C7.19108 22 5.78661 22 4.77772 21.3259C4.34096 21.034 3.96596 20.659 3.67412 20.2223C3 19.2134 3 17.8089 3 15Z M12.5 16.5C12.5 17.3284 11.8284 18 11 18C10.1716 18 9.5 17.3284 9.5 16.5C9.5 15.6716 10.1716 15 11 15C11.8284 15 12.5 15.6716 12.5 16.5ZM12.5 16.5V11.5C12.5 11.5 12.9 13.2333 14.5 13.5 M19 8C18.9821 6.76022 18.89 6.05733 18.4182 5.58579C17.8321 5 16.8888 5 15.0022 5H8.99783C7.11118 5 6.16786 5 5.58176 5.58579C5.10996 6.05733 5.01794 6.76022 5 8 M17 5C17 4.06812 17 3.60218 16.8478 3.23463C16.6448 2.74458 16.2554 2.35523 15.7654 2.15224C15.3978 2 14.9319 2 14 2H10C9.06812 2 8.60218 2 8.23463 2.15224C7.74458 2.35523 7.35523 2.74458 7.15224 3.23463C7 3.60218 7 4.06812 7 5",
        strokeWidth = 1.5f,
    )
}

private val MelodicDownloadIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_download",
        pathData = "M22 12C22 17.5228 17.5228 22 12 22C6.47715 22 2 17.5228 2 12C2 6.47715 6.47715 2 12 2C17.5228 2 22 6.47715 22 12Z M16 12.5C16 12.5 13.054 16.4999 12 16.4999C10.9459 16.4999 8 12.4999 8 12.4999M12 15.9999V7.49994",
        strokeWidth = 1.5f,
    )
}

private val MelodicShareIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_share",
        pathData = "M8 7C8 7 10.1958 4.28386 11.4044 3.23889C11.5987 3.0709 11.8169 2.99152 12.0337 3.00072C12.2282 3.00897 12.4215 3.08844 12.5958 3.23912C13.8041 4.28428 16 7 16 7M12.0337 4L12.0337 15 M8 11C6.59987 11 5.8998 11 5.36502 11.2725C4.89462 11.5122 4.51217 11.8946 4.27248 12.365C4 12.8998 4 13.5999 4 15V16C4 18.357 4 19.5355 4.73223 20.2678C5.46447 21 6.64298 21 9 21H15C17.357 21 18.5355 21 19.2678 20.2678C20 19.5355 20 18.357 20 16V15C20 13.5999 20 12.8998 19.7275 12.365C19.4878 11.8946 19.1054 11.5122 18.635 11.2725C18.1002 11 17.4001 11 16 11",
        strokeWidth = 1.5f,
    )
}

private val MelodicPlayIcon: ImageVector by lazy {
    ImageVector.Builder("melodic_mini_play", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes("M18.8906 12.846C18.5371 14.189 16.8667 15.138 13.5257 17.0361C10.296 18.8709 8.6812 19.7884 7.37983 19.4196C6.8418 19.2671 6.35159 18.9776 5.95624 18.5787C5 17.6139 5 15.7426 5 12C5 8.2574 5 6.3861 5.95624 5.42132C6.35159 5.02245 6.8418 4.73288 7.37983 4.58042C8.6812 4.21165 10.296 5.12907 13.5257 6.96393C16.8667 8.86197 18.5371 9.811 18.8906 11.154C19.0365 11.7084 19.0365 12.2916 18.8906 12.846Z"),
            fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

private val MelodicSkipNextIcon: ImageVector by lazy {
    ImageVector.Builder("melodic_mini_skip_next", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes("M15.9273 12.6258C15.6729 13.8374 14.3192 14.7077 11.6119 16.4481C8.66747 18.3411 7.19522 19.2876 6.0027 18.9229C5.59881 18.7994 5.22681 18.5823 4.91445 18.2876C3.99219 17.4178 3.99219 15.6118 3.99219 12C3.99219 8.38816 3.99219 6.58224 4.91445 5.71235C5.22681 5.41773 5.59881 5.20057 6.0027 5.07707C7.19522 4.71243 8.66746 5.6589 11.6119 7.55186C14.3192 9.29233 15.6729 10.1626 15.9273 11.3742C16.0138 11.7865 16.0138 12.2135 15.9273 12.6258Z"),
            fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("M19.9922 5V19"),
            fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter,
        )
    }.build()
}

private val MelodicAddToPlaylistIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_add_to_playlist",
        pathData = "M3 5H17 M3 12H11 M15 12.0009H21 M17.995 15.0059L17.995 9.00586 M3 19H17",
        strokeWidth = 1.5f,
    )
}
private val MELODIC_MINI_PLAYER_BG = Color(0xFF141416)
private val MELODIC_MINI_PLAYER_BORDER = Color.White.copy(alpha = 0.06f)
private val MELODIC_MINI_PLAY_BG = Color(0xFF28282C)
private val MELODIC_MINI_ART_FALLBACK_BG = Color(0xFF222226)
private val MELODIC_MINI_SUBTITLE_COLOR = Color(0xFF8E8E93)
private val MELODIC_PROGRESS_TRACK_COLOR = Color.White.copy(alpha = 0.18f)
private val MELODIC_DOWNLOAD_BADGE_BG = Color(0xFFC8C8CC)
private val MELODIC_NAV_INACTIVE_COLOR = Color(0xFF7C7C82)

private val MELODIC_MINI_CARD_CORNER = 26.dp
private val MELODIC_MINI_ART_SIZE = 56.dp
private val MELODIC_MINI_ART_CORNER = 12.dp
private val MELODIC_SWIPE_THRESHOLD = 48.dp

private val MelodicSearchIcon: ImageVector by lazy {
    melodicStrokeIcon(
        name = "melodic_search",
        pathData = "M17 17L21 21 M19 11C19 6.58172 15.4183 3 11 3C6.58172 3 3 6.58172 3 11C3 15.4183 6.58172 19 11 19C15.4183 19 19 15.4183 19 11Z",
        strokeWidth = 1.5f,
    )
}

@Immutable
private data class MelodicNavDestination(
    val tabIndex: Int,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
)

/**
 * Combined docked bottom chrome exclusively for [com.music.bitchord.ui.theme.AppVisualTheme.MELODIC_DARK]
 * (Ticket #131), matching `docs/figma-ref/main nav/Main nav.png`.
 */
@Composable
fun MelodicBottomChrome(
    selectedTab: Int,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackPosition: PlaybackPosition,
    durationMs: Long,
    controlsLocked: Boolean,
    queueNotice: QueueActionNotice?,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    onBlockedControl: () -> Unit,
    onHeightChanged: (Int) -> Unit,
    onToggleLike: (Song) -> Unit = {},
    likeStatusOf: (Song) -> LikeStatus = { LikeStatus.INDIFFERENT },
    onOpenSongMenu: (Song) -> Unit = {},
    onShareSong: (Song) -> Unit = {},
    onStartDownload: (List<Song>, com.music.bitchord.download.DownloadTarget?) -> Unit = { _, _ -> },
    onDeleteDownload: (Song) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.36f to Color(0xD90A0A0C),
                        0.72f to Color(0xF50A0A0C),
                        1.0f to Color.Black,
                    ),
                ),
            )
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        QueueActionNoticeHost(queueNotice)
        if (song != null) {
            val isDownloaded = savedDownloads.containsKey(song.videoId)
            MelodicMiniPlayer(
                song = song,
                isPlaying = isPlaying,
                isLoading = isLoading,
                isDownloaded = isDownloaded,
                playbackPosition = playbackPosition,
                durationMs = durationMs,
                controlsLocked = controlsLocked,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onExpand = onExpand,
                onBlockedControl = onBlockedControl,
                onToggleLike = onToggleLike,
                likeStatus = likeStatusOf(song),
                onOpenSongMenu = onOpenSongMenu,
                onShareSong = onShareSong,
                onStartDownload = { onStartDownload(listOf(song), null) },
                onDeleteDownload = { onDeleteDownload(song) },
            )
            Spacer(Modifier.height(10.dp))
        }
        OfflineStatusBanner(backgroundColor = Color(0xFF000000))
        MelodicBottomBar(
            selectedTab = selectedTab,
            onTabSelected = onTabSelected,
            onActiveTabTap = onActiveTabTap,
        )
    }
}

/**
 * Floating dark mini-player card for Melodic Dark (`#141416`, `26.dp` radius) with
 * downloaded badge, embedded `2.5.dp` progress track, skip control, and elevated Play/Pause button.
 */
@Composable
fun MelodicMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    isDownloaded: Boolean,
    playbackPosition: PlaybackPosition,
    durationMs: Long,
    controlsLocked: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    onBlockedControl: () -> Unit,
    onToggleLike: (Song) -> Unit = {},
    likeStatus: LikeStatus = LikeStatus.INDIFFERENT,
    onOpenSongMenu: (Song) -> Unit = {},
    onShareSong: (Song) -> Unit = {},
    onStartDownload: () -> Unit = {},
    onDeleteDownload: (Song) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember(song.videoId) { mutableStateOf(false) }
    val palette = rememberArtworkPalette(imageUrl = song.thumbnailUrl, dark = true, artPx = ROW_ART_PX)
    val mutedArtworkAccent = lerp(Color(0xFF77777A), palette.accent, 0.28f)
    val artworkTint by animateColorAsState(lerp(MELODIC_MINI_PLAYER_BG, mutedArtworkAccent, 0.16f), tween(420, easing = FastOutSlowInEasing), label = "melodicMiniPlayerArtworkTint")
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { MELODIC_SWIPE_THRESHOLD.toPx() } }

    val latestControlsLocked by rememberUpdatedState(controlsLocked)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val latestOnBlocked by rememberUpdatedState(onBlockedControl)
    val latestOnExpand by rememberUpdatedState(onExpand)
    val dragToOpen by AppSettings.playerDragToOpen.collectAsStateWithLifecycle()
    val dragOpenThresholdPx = remember(density) { with(density) { 36.dp.toPx() } }

    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val cardShape = remember { RoundedCornerShape(MELODIC_MINI_CARD_CORNER) }
    val artShape = remember { RoundedCornerShape(MELODIC_MINI_ART_CORNER) }
    val artworkUrl = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX)

    Box(Modifier.fillMaxWidth()) {
        if (isExpanded) Box(Modifier.matchParentSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { isExpanded = false })
        Column(
            modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(cardShape).background(artworkTint)
                .border(1.dp, MELODIC_MINI_PLAYER_BORDER, cardShape)
                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 420f))
                .pointerInput(swipeThresholdPx, dragOpenThresholdPx, dragToOpen) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var mode = 0 // 1 = horizontal, 2 = vertical
                        var totalX = 0f
                        var totalY = 0f

                        while (mode == 0) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                            if (!change.pressed || change.isConsumed) return@awaitEachGesture
                            val moved = change.position - down.position
                            if (moved.getDistance() < touchSlop) continue
                            if (dragToOpen && moved.y < 0f && abs(moved.x) < -moved.y * 0.8f) {
                                mode = 2
                                totalY = moved.y
                                change.consume()
                            } else if (abs(moved.x) > abs(moved.y)) {
                                mode = 1
                                totalX = moved.x
                                change.consume()
                            } else {
                                return@awaitEachGesture
                            }
                        }

                        if (mode == 1) {
                            val finished = drag(down.id) { change ->
                                totalX += change.positionChange().x
                                change.consume()
                            }
                            if (finished) {
                                when {
                                    totalX <= -swipeThresholdPx -> if (latestControlsLocked) latestOnBlocked() else { haptics.play(Haptic.SkipNext); latestOnNext() }
                                    totalX >= swipeThresholdPx -> if (latestControlsLocked) latestOnBlocked() else { haptics.play(Haptic.SkipPrevious); latestOnPrevious() }
                                }
                            }
                        } else if (mode == 2) {
                            val finished = drag(down.id) { change ->
                                totalY += change.positionChange().y
                                change.consume()
                            }
                            if (finished && totalY <= -dragOpenThresholdPx) {
                                haptics.play(Haptic.Expand)
                                latestOnExpand()
                            }
                        }
                    }
                }
                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onExpand, onLongClick = {
                    isExpanded = !isExpanded
                    haptics.play(if (isExpanded) Haptic.ToggleOn else Haptic.ToggleOff)
                })
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            AnimatedVisibility(isExpanded, enter = fadeIn(tween(140)), exit = fadeOut(tween(100))) {
                Column {
                    Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MelodicMiniActionButton(if (likeStatus == LikeStatus.LIKE) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.like), active = likeStatus == LikeStatus.LIKE) { onToggleLike(song) }
                        MelodicMiniActionButton(MelodicAddToPlaylistIcon, stringResource(R.string.add_to_playlist)) { onOpenSongMenu(song) }
                        MelodicMiniActionButton(MelodicShareIcon, stringResource(R.string.share)) { onShareSong(song) }
                        MelodicMiniActionButton(if (isDownloaded) Icons.Rounded.Check else MelodicDownloadIcon, if (isDownloaded) stringResource(R.string.downloaded) else stringResource(R.string.download)) {
                            if (isDownloaded) onDeleteDownload(song) else onStartDownload()
                        }
                        Spacer(Modifier.weight(1f))
                        MelodicMiniActionButton(Icons.Rounded.MoreVert, stringResource(R.string.more)) { onOpenSongMenu(song) }
                    }
                    HorizontalDivider(Modifier.padding(top = 7.dp, bottom = 10.dp), thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(MELODIC_MINI_ART_SIZE).clip(artShape).background(MELODIC_MINI_ART_FALLBACK_BG), contentAlignment = Alignment.Center) {
                    if (artworkUrl != null) AsyncImage(model = artworkUrl, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(24.dp))
                    if (isDownloaded) Box(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(18.dp).clip(CircleShape).background(MELODIC_DOWNLOAD_BADGE_BG).border(1.dp, MELODIC_MINI_PLAYER_BG, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.downloaded), tint = MELODIC_MINI_PLAYER_BG, modifier = Modifier.size(12.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(song.title, style = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (song.artist.isNotBlank()) Text(song.artist, style = TextStyle(fontFamily = fontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Normal, lineHeight = 17.sp), color = MELODIC_MINI_SUBTITLE_COLOR, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(onClick = { if (controlsLocked) onBlockedControl() else { haptics.play(Haptic.SkipNext); onNext() } }, enabled = !controlsLocked, modifier = Modifier.size(36.dp)) {
                                Icon(MelodicSkipNextIcon, contentDescription = stringResource(R.string.widget_next), tint = Color.White.copy(alpha = if (controlsLocked) 0.35f else 1f), modifier = Modifier.size(22.dp))
                            }
                            Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(MELODIC_MINI_PLAY_BG).clickable(enabled = !controlsLocked || !isLoading) { if (controlsLocked) onBlockedControl() else { haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume); onPlayPause() } }, contentAlignment = Alignment.Center) {
                                if (isLoading) CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(18.dp))
                                else Icon(if (isPlaying) Icons.Rounded.Pause else MelodicPlayIcon, contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play), tint = Color.White.copy(alpha = if (controlsLocked) 0.35f else 1f), modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(2.5.dp).clip(CircleShape)) {
                        drawRect(MELODIC_PROGRESS_TRACK_COLOR, Offset.Zero, size)
                        if (durationMs > 0L) {
                            val fraction = (playbackPosition.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            if (fraction > 0f) drawRect(Color.White, Offset.Zero, Size(size.width * fraction, size.height))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicMiniActionButton(
    icon: ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(42.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = if (active) 0.16f else 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/**
 * Edge-to-edge 3-tab bottom navigation bar for Melodic Dark (Home, Search, Library).
 */
@Composable
fun MelodicBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val haptics = rememberHaptics()
    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val colorSpec = remember(visualConfig.reduceMotion) {
        if (visualConfig.reduceMotion) snap<Color>() else tween(180, easing = FastOutSlowInEasing)
    }

    val homeLabel = stringResource(R.string.home)
    val searchLabel = stringResource(R.string.search)
    val libraryLabel = stringResource(R.string.library)

    val destinations = remember(homeLabel, searchLabel, libraryLabel) {
        listOf(
            MelodicNavDestination(TAB_HOME, homeLabel, MelodicHomeIcon, MelodicHomeIcon),
            MelodicNavDestination(TAB_SEARCH, searchLabel, MelodicSearchIcon, MelodicSearchIcon),
            MelodicNavDestination(TAB_LIBRARY, libraryLabel, MelodicLibraryIcon, MelodicLibraryIcon),
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.forEach { destination ->
            val selected = destination.tabIndex == selectedTab
            val tint by animateColorAsState(
                targetValue = if (selected) Color.White else MELODIC_NAV_INACTIVE_COLOR,
                animationSpec = colorSpec,
                label = "melodicNavTint",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptics.play(Haptic.Select)
                            if (selected) {
                                onActiveTabTap()
                            } else {
                                onTabSelected(destination.tabIndex)
                            }
                        },
                    )
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) destination.activeIcon else destination.inactiveIcon,
                    contentDescription = destination.label,
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = destination.label,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 14.sp,
                    ),
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
