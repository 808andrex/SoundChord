package com.music.bitchord.ui.editorial

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.TAB_EXPLORE
import com.music.bitchord.TAB_HOME
import com.music.bitchord.TAB_LIBRARY
import com.music.bitchord.TAB_RADIO
import com.music.bitchord.TAB_SEARCH
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.components.QueueActionNotice
import com.music.bitchord.ui.components.QueueActionNoticeHost
import com.music.bitchord.ui.components.rememberRemoteArtworkUrl
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.soundchord.features.R as FeaturesR

private val EDITORIAL_MINI_ART_SIZE = 44.dp
private val EDITORIAL_MINI_ART_CORNER = 10.dp
private val EDITORIAL_PROGRESS_HEIGHT = 1.5.dp
private val EDITORIAL_MINI_CONTROL_SLOT = 40.dp
private val EDITORIAL_SWIPE_THRESHOLD = 48.dp

@Immutable
private data class EditorialNavDestination(
    val tabIndex: Int,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
)

/**
 * Complete docked bottom chrome built 100% from scratch for
 * [com.music.bitchord.ui.theme.AppVisualTheme.EDITORIAL_MINIMAL].
 *
 * Stacks the queue toast host, [EditorialMiniPlayerBar] (when a track is active), and
 * [EditorialNavBar] with pure solid `#FFFFFF` / `#000000` AMOLED surfaces and zero GPU blur.
 */
@Composable
fun EditorialBottomChrome(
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        QueueActionNoticeHost(queueNotice)
        if (song != null) {
            EditorialMiniPlayerBar(
                song = song,
                isPlaying = isPlaying,
                isLoading = isLoading,
                playbackPosition = playbackPosition,
                durationMs = durationMs,
                controlsLocked = controlsLocked,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onExpand = onExpand,
                onBlockedControl = onBlockedControl,
            )
        }
        EditorialNavBar(
            selectedTab = selectedTab,
            onTabSelected = onTabSelected,
            onActiveTabTap = onActiveTabTap,
        )
    }
}

/**
 * Editorial Minimal mini-player anchored flush above [EditorialNavBar].
 *
 * Features:
 * - Pure solid background (`#FFFFFF` light / `#000000` AMOLED dark).
 * - Ultra-thin `1.5.dp` top progress bar driven directly in the draw phase from [PlaybackPosition]
 *   so playhead ticks never trigger recompositions.
 * - `10.dp` rounded square cover art (`44.dp`), crisp two-line metadata, horizontal swipe to skip,
 *   and standalone Play/Pause + Next transport controls.
 */
@Composable
fun EditorialMiniPlayerBar(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackPosition: PlaybackPosition,
    durationMs: Long,
    controlsLocked: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    onBlockedControl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { EDITORIAL_SWIPE_THRESHOLD.toPx() } }

    val latestControlsLocked by rememberUpdatedState(controlsLocked)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val latestOnBlocked by rememberUpdatedState(onBlockedControl)

    val backgroundColor = visualConfig.editorialBackground
    val primaryTextColor = visualConfig.editorialOnBackground
    val secondaryTextColor = visualConfig.editorialSecondaryText
    val dividerColor = visualConfig.editorialDivider
    val accentColor = MaterialTheme.colorScheme.primary
    val artShape = remember { RoundedCornerShape(EDITORIAL_MINI_ART_CORNER) }
    val artworkUrl = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .pointerInput(swipeThresholdPx) {
                var totalDragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDragX = 0f },
                    onDragCancel = { totalDragX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        totalDragX += dragAmount
                    },
                    onDragEnd = {
                        when {
                            totalDragX <= -swipeThresholdPx -> {
                                if (latestControlsLocked) {
                                    latestOnBlocked()
                                } else {
                                    haptics.play(Haptic.SkipNext)
                                    latestOnNext()
                                }
                            }
                            totalDragX >= swipeThresholdPx -> {
                                if (latestControlsLocked) {
                                    latestOnBlocked()
                                } else {
                                    haptics.play(Haptic.SkipPrevious)
                                    latestOnPrevious()
                                }
                            }
                        }
                        totalDragX = 0f
                    },
                )
            }
            .clickable(onClick = onExpand),
    ) {
        // Ultra-thin 1.5.dp top progress bar: reads playbackPosition.positionMs inside draw scope only.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(EDITORIAL_PROGRESS_HEIGHT),
        ) {
            drawRect(
                color = dividerColor,
                topLeft = Offset.Zero,
                size = size,
            )
            if (durationMs > 0L) {
                val fraction = (playbackPosition.positionMs.toFloat() / durationMs.toFloat())
                    .coerceIn(0f, 1f)
                if (fraction > 0f) {
                    drawRect(
                        color = accentColor,
                        topLeft = Offset.Zero,
                        size = Size(width = size.width * fraction, height = size.height),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(EDITORIAL_MINI_ART_SIZE)
                    .clip(artShape)
                    .background(dividerColor.copy(alpha = 0.45f))
                    .border(0.5.dp, dividerColor, artShape),
                contentAlignment = Alignment.Center,
            ) {
                if (artworkUrl != null) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                    ),
                    color = primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artist.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier.size(EDITORIAL_MINI_CONTROL_SLOT),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = primaryTextColor,
                        strokeWidth = 1.8.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                    modifier = Modifier.size(EDITORIAL_MINI_CONTROL_SLOT),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                        tint = primaryTextColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            IconButton(
                onClick = {
                    if (controlsLocked) {
                        onBlockedControl()
                    } else {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    }
                },
                enabled = !controlsLocked,
                modifier = Modifier.size(EDITORIAL_MINI_CONTROL_SLOT),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.widget_next),
                    tint = primaryTextColor.copy(alpha = if (controlsLocked) 0.3f else 1f),
                    modifier = Modifier.size(25.dp),
                )
            }
        }
    }
}

/**
 * Pure docked 5-tab Editorial Minimal bottom navigation bar.
 *
 * Solid `#FFFFFF` (light) / `#000000` (AMOLED dark) surface, `0.5.dp` top hairline divider,
 * clean vector icons (filled active / outlined inactive), and accent-colored bottom labels.
 */
@Composable
fun EditorialNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val haptics = rememberHaptics()
    val accentColor = MaterialTheme.colorScheme.primary
    val inactiveColor = visualConfig.editorialSecondaryText
    val dividerColor = visualConfig.editorialDivider
    val colorSpec = remember(visualConfig.reduceMotion) {
        if (visualConfig.reduceMotion) snap<Color>() else tween(180, easing = FastOutSlowInEasing)
    }

    val homeLabel = stringResource(R.string.home)
    val exploreLabel = stringResource(R.string.explore)
    val radioLabel = stringResource(FeaturesR.string.radio_name)
    val libraryLabel = stringResource(R.string.library)
    val searchLabel = stringResource(R.string.search)

    val destinations = remember(homeLabel, exploreLabel, radioLabel, libraryLabel, searchLabel) {
        listOf(
            EditorialNavDestination(TAB_HOME, homeLabel, Icons.Rounded.Home, Icons.Outlined.Home),
            EditorialNavDestination(TAB_EXPLORE, exploreLabel, Icons.Rounded.Explore, Icons.Outlined.Explore),
            EditorialNavDestination(TAB_RADIO, radioLabel, Icons.Rounded.Radio, Icons.Outlined.Radio),
            EditorialNavDestination(TAB_LIBRARY, libraryLabel, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
            EditorialNavDestination(TAB_SEARCH, searchLabel, Icons.Rounded.Search, Icons.Outlined.Search),
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(visualConfig.editorialBackground)
            .drawBehind {
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 0.5.dp.toPx(),
                )
            }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.forEach { destination ->
            val selected = destination.tabIndex == selectedTab
            val tint by animateColorAsState(
                targetValue = if (selected) accentColor else inactiveColor,
                animationSpec = colorSpec,
                label = "editorialNavTint",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptics.play(Haptic.Select)
                            onTabSelected(destination.tabIndex)
                            if (selected) {
                                onActiveTabTap()
                            }
                        },
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) destination.activeIcon else destination.inactiveIcon,
                    contentDescription = destination.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = destination.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = 0.15.sp,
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
