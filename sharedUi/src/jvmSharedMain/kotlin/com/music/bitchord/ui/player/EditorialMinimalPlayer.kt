package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.audio_output
import com.music.bitchord.sharedui.resources.close_lyrics
import com.music.bitchord.sharedui.resources.like
import com.music.bitchord.sharedui.resources.minimize_player
import com.music.bitchord.sharedui.resources.more
import com.music.bitchord.sharedui.resources.open_lyrics
import com.music.bitchord.sharedui.resources.pause
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.played_by
import com.music.bitchord.sharedui.resources.playing_radio
import com.music.bitchord.sharedui.resources.queue
import com.music.bitchord.sharedui.resources.remove_from_liked
import com.music.bitchord.sharedui.resources.repeat_all
import com.music.bitchord.sharedui.resources.repeat_off
import com.music.bitchord.sharedui.resources.repeat_one
import com.music.bitchord.sharedui.resources.share
import com.music.bitchord.sharedui.resources.shuffle_off
import com.music.bitchord.sharedui.resources.shuffle_on
import com.music.bitchord.sharedui.resources.up_next
import com.music.bitchord.sharedui.resources.widget_next
import com.music.bitchord.sharedui.resources.widget_previous
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.ui.theme.stableStatusBarInsets
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

/**
 * Editorial Minimal main player (Ticket #105) active when
 * `LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.EDITORIAL_MINIMAL`:
 *
 * - Pure `#FFFFFF` (light) / `#000000` (AMOLED dark) solid backdrop with zero blur passes.
 * - Minimalist top bar (`⌄` minimize, playback origin label, `⋮` options menu).
 * - Centered 1:1 framed cover (`24.dp` horizontal margins, `20.dp` corners) with a soft
 *   tonal ambient glow beneath derived from [rememberArtworkPalette].
 * - Bold title + secondary artist + `12.dp` compact audio/status pill (`((o))`) + Favorite button.
 * - Ultra-thin `2.dp` scrubber with solid accent drag dot and tabular timestamps.
 * - 5 central transport controls featuring a `64.dp` high-contrast solid circular Play/Pause.
 * - Bottom row with `50%` rounded Audio Output pill chip on the left and linear Lyrics, Queue,
 *   and Share actions on the right.
 */
@Composable
internal fun EditorialMinimalPlayerLayout(
    song: Song,
    radioTrackTitle: String?,
    playedBy: String?,
    accountName: String?,
    artRequest: Any?,
    remoteArtUrl: String?,
    onArtState: (AsyncImagePainter.State) -> Unit,
    isPlaying: Boolean,
    isLoading: Boolean,
    mixing: Boolean,
    radioPlaying: Boolean,
    durationMs: Long,
    shown: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    controlsLocked: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onBlockedControl: () -> Unit,
    onDismiss: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenPlaybackOrigin: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    onOpenAudioQualityInfo: () -> Unit,
    onOpenOutput: () -> Unit,
    onShare: () -> Unit,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onClosePanes: () -> Unit,
    lyricsPane: @Composable () -> Unit,
    queuePane: @Composable () -> Unit,
    skipSwipeGesture: Modifier,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val haptics = rememberHaptics()
    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
    val hideSongStatus by PlayerSettings.hideSongStatus.collectAsStateWithLifecycle()
    val artworkPalette = rememberArtworkPalette(
        imageUrl = remoteArtUrl,
        dark = visualConfig.darkTheme,
    )
    val glowColor by animateColorAsState(
        targetValue = artworkPalette.accent,
        animationSpec = if (visualConfig.reduceMotion) snap() else tween(320, easing = FastOutSlowInEasing),
        label = "editorialArtGlowColor",
    )

    val displayTitle = radioTrackTitle?.takeIf { radioPlaying && it.isNotBlank() } ?: song.title
    val displayArtist = if (radioPlaying && !song.radioName.isNullOrBlank()) {
        song.radioName!!
    } else {
        song.artist
    }
    val originLabel = when {
        playedBy != null -> stringResource(Res.string.played_by, playedBy)
        !song.radioName.isNullOrBlank() -> stringResource(Res.string.playing_radio, song.radioName!!)
        !song.playbackSource.isNullOrBlank() -> song.playbackSource!!
        !song.albumName.isNullOrBlank() -> song.albumName!!
        else -> stringResource(Res.string.queue)
    }
    val paneOpen = lyricsOpen || queueOpen

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(visualConfig.editorialBackground)
            .windowInsetsPadding(stableStatusBarInsets())
            .navigationBarsPadding(),
    ) {
        // 1. Minimalist Top Header (⌄ minimize · subtle origin · ⋮ menu)
        EditorialPlayerTopHeader(
            originLabel = if (hideSongStatus) null else originLabel,
            isRadio = radioPlaying,
            paneOpen = paneOpen,
            onDismiss = if (paneOpen) onClosePanes else onDismiss,
            onOriginClick = onOpenPlaybackOrigin,
            onOpenMenu = onOpenMenu,
        )

        // 2. Main Player Body OR Lyrics/Queue Pane
        AnimatedContent(
            targetState = when {
                lyricsOpen -> 1
                queueOpen -> 2
                else -> 0
            },
            transitionSpec = {
                if (visualConfig.reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    fadeIn(tween(200, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(160, easing = FastOutSlowInEasing))
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "editorialPlayerPaneSwap",
        ) { activePane ->
            if (activePane == 0) {
                EditorialMainPlayerBody(
                    song = song,
                    displayTitle = displayTitle,
                    displayArtist = displayArtist,
                    artRequest = artRequest,
                    onArtState = onArtState,
                    glowColor = glowColor,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    mixing = mixing,
                    radioPlaying = radioPlaying,
                    nerdStats = nerdStats,
                    durationMs = durationMs,
                    shown = shown,
                    onScrub = onScrub,
                    onScrubFinished = onScrubFinished,
                    likeStatus = likeStatus,
                    onToggleLike = onToggleLike,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    controlsLocked = controlsLocked,
                    onPlayPause = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                    onNext = {
                        if (controlsLocked) onBlockedControl() else {
                            haptics.play(Haptic.SkipNext)
                            onNext()
                        }
                    },
                    onPrevious = {
                        if (controlsLocked) onBlockedControl() else {
                            haptics.play(Haptic.SkipPrevious)
                            onPrevious()
                        }
                    },
                    onToggleShuffle = {
                        if (controlsLocked) onBlockedControl() else {
                            haptics.play(Haptic.Select)
                            onToggleShuffle()
                        }
                    },
                    onCycleRepeat = {
                        if (controlsLocked) onBlockedControl() else {
                            haptics.play(Haptic.Select)
                            onCycleRepeat()
                        }
                    },
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenAudioQualityInfo = onOpenAudioQualityInfo,
                    skipSwipeGesture = skipSwipeGesture,
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Compact track header while browsing Lyrics or Queue
                    EditorialCompactTrackStrip(
                        title = displayTitle,
                        artist = displayArtist,
                        artRequest = artRequest,
                        isPlaying = isPlaying,
                        onPlayPause = {
                            haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                            onPlayPause()
                        },
                        onTapHeader = onClosePanes,
                    )

                    // Dark high-contrast surface keeps white SyncedLyrics & InlineQueue legible in Light & Dark modes
                    val paneShape = RoundedCornerShape(if (visualConfig.darkTheme) 0.dp else 20.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = if (visualConfig.darkTheme) 0.dp else 14.dp)
                            .clip(paneShape)
                            .background(if (visualConfig.darkTheme) Color.Black else Color(0xFF0B0B0D))
                            .then(
                                if (!visualConfig.darkTheme) {
                                    Modifier.border(0.5.dp, visualConfig.editorialDivider, paneShape)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        if (activePane == 1) lyricsPane() else queuePane()
                    }
                }
            }
        }

        // 3. Bottom Row: Audio Output pill chip (left) + minimal linear Lyrics / Queue / Share (right)
        EditorialPlayerBottomRow(
            accountName = accountName,
            radioPlaying = radioPlaying,
            lyricsOpen = lyricsOpen,
            queueOpen = queueOpen,
            onOpenOutput = {
                haptics.play(Haptic.Tap)
                onOpenOutput()
            },
            onToggleLyrics = {
                haptics.play(Haptic.Select)
                onToggleLyrics()
            },
            onToggleQueue = {
                haptics.play(Haptic.Select)
                onToggleQueue()
            },
            onShare = {
                haptics.play(Haptic.Tap)
                onShare()
            },
        )
    }
}

@Composable
private fun EditorialPlayerTopHeader(
    originLabel: String?,
    isRadio: Boolean,
    paneOpen: Boolean,
    onDismiss: () -> Unit,
    onOriginClick: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (paneOpen) Res.string.close_lyrics else Res.string.minimize_player,
                ),
                tint = visualConfig.editorialOnBackground,
                modifier = Modifier.size(26.dp),
            )
        }

        if (!originLabel.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable(onClick = onOriginClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isRadio) Icons.Rounded.Radio else Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = visualConfig.editorialSecondaryText,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = originLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                    color = visualConfig.editorialSecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(Res.string.more),
                tint = visualConfig.editorialOnBackground,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun EditorialMainPlayerBody(
    song: Song,
    displayTitle: String,
    displayArtist: String,
    artRequest: Any?,
    onArtState: (AsyncImagePainter.State) -> Unit,
    glowColor: Color,
    isPlaying: Boolean,
    isLoading: Boolean,
    mixing: Boolean,
    radioPlaying: Boolean,
    nerdStats: NerdStats.Snapshot?,
    durationMs: Long,
    shown: () -> Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    controlsLocked: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    onOpenAudioQualityInfo: () -> Unit,
    skipSwipeGesture: Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val artScale by animateFloatAsState(
        targetValue = if (!isPlaying && !visualConfig.reduceMotion) 0.96f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else tween(220, easing = FastOutSlowInEasing),
        label = "editorialArtScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(skipSwipeGesture),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(4.dp))

        // 2. Framed 20.dp square cover art with subtle diffused tonal glow beneath
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle tonal ambient wash spilling softly beneath the album art (zero heavy blur)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f),
            ) {
                val glowCenter = Offset(size.width * 0.5f, size.height * 0.80f)
                val glowRadius = size.width * 0.54f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to glowColor.copy(alpha = if (visualConfig.darkTheme) 0.24f else 0.19f),
                        0.45f to glowColor.copy(alpha = if (visualConfig.darkTheme) 0.10f else 0.08f),
                        1.0f to Color.Transparent,
                        center = glowCenter,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = glowCenter,
                )
            }

            val artShape = RoundedCornerShape(20.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
                    .clip(artShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(0.5.dp, visualConfig.editorialDivider, artShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = visualConfig.editorialSecondaryText.copy(alpha = 0.5f),
                    modifier = Modifier.size(64.dp),
                )
                AsyncImage(
                    model = artRequest,
                    contentDescription = displayTitle,
                    contentScale = ContentScale.Crop,
                    onState = onArtState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // 3. Track Title + Artist + Compact 12.dp Audio/Status Pill + Clean Favorite Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = visualConfig.editorialOnBackground,
                        maxLines = 1,
                        modifier = Modifier
                            .then(
                                if (!visualConfig.reduceMotion) {
                                    Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                if (!song.albumId.isNullOrBlank()) {
                                    Modifier.clickable { onOpenAlbum(song.albumId!!) }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                    Text(
                        text = displayArtist,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = visualConfig.editorialSecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            onOpenArtist(song.artistId, displayArtist)
                        },
                    )
                }

                // Compact 12.dp rounded status/audio pill ((o))
                val qualityBadgeText = remember(mixing, nerdStats, radioPlaying) {
                    editorialAudioBadgeText(
                        mixing = mixing,
                        nerdStats = nerdStats,
                        radioPlaying = radioPlaying,
                    )
                }
                val badgeShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onOpenAudioQualityInfo)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = qualityBadgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Clean Favorite toggle
                val liked = likeStatus == LikeStatus.LIKE
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(
                            if (liked) Res.string.remove_from_liked else Res.string.like,
                        ),
                        tint = if (liked) MaterialTheme.colorScheme.primary else visualConfig.editorialSecondaryText,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            // 4a. Ultra-thin 2.dp Progress Bar with solid accent drag dot
            EditorialPlayerScrubber(
                shown = shown,
                durationMs = durationMs,
                seekEnabled = !controlsLocked && !radioPlaying && durationMs > 0L,
                mixing = mixing,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
            )

            val showNerdStats by PlayerSettings.showNerdStats.collectAsStateWithLifecycle()
            if (showNerdStats) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NerdStatsLines(
                        song = song,
                        textColor = visualConfig.editorialSecondaryText,
                    )
                }
            }

            // 4b. 5 Central High-Contrast Transport Controls
            EditorialTransportRow(
                isPlaying = isPlaying,
                isLoading = isLoading,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                controlsLocked = controlsLocked,
                onToggleShuffle = onToggleShuffle,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onCycleRepeat = onCycleRepeat,
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun EditorialPlayerScrubber(
    shown: () -> Float,
    durationMs: Long,
    seekEnabled: Boolean,
    mixing: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val showShuffleRepeat by PlayerSettings.showPlayerShuffleRepeatButtons.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val trackColor = visualConfig.editorialDivider
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val mixBlend = PlayerSettings.smartMixBlend.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val mixPulse = rememberMixPulse({ mixBlend.value }, enabled = !reduceAnimation)

    val safeDuration = durationMs.coerceAtLeast(0L)
    val liveFraction = shown().coerceIn(0f, 1f)
    val displayFraction = if (dragging) dragFraction else liveFraction
    val displayElapsedMs = if (safeDuration > 0L) {
        (displayFraction * safeDuration).toLong().coerceIn(0L, safeDuration)
    } else {
        0L
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .then(
                    if (seekEnabled) {
                        Modifier
                            .pointerInput(safeDuration) {
                                detectTapGestures { offset ->
                                    val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    onScrub(frac)
                                    onScrubFinished()
                                }
                            }
                            .pointerInput(safeDuration) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        dragging = true
                                        dragFraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                        onScrub(dragFraction)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        dragFraction = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                                        onScrub(dragFraction)
                                    },
                                    onDragEnd = {
                                        dragging = false
                                        onScrubFinished()
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        onScrubFinished()
                                    },
                                )
                            }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
            ) {
                val cy = size.height / 2f
                val strokePx = 2.dp.toPx()
                val dotRadius = (if (dragging) 7.dp else 5.dp).toPx()

                // 2.dp base track
                drawLine(
                    color = trackColor,
                    start = Offset(0f, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )

                val fillX = (size.width * displayFraction).coerceIn(0f, size.width)
                // 2.dp accent active line
                drawLine(
                    color = accent,
                    start = Offset(0f, cy),
                    end = Offset(fillX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )

                // Solid accent drag dot
                drawCircle(
                    color = accent,
                    radius = dotRadius,
                    center = Offset(fillX.coerceIn(dotRadius, (size.width - dotRadius).coerceAtLeast(dotRadius)), cy),
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatEditorialTime(displayElapsedMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                    color = visualConfig.editorialSecondaryText,
                )
                val showTotalDuration by PlayerSettings.showTotalDuration.collectAsStateWithLifecycle()
                Text(
                    text = when {
                        safeDuration <= 0L -> "--:--"
                        showTotalDuration -> formatEditorialTime(safeDuration)
                        else -> "-${formatEditorialTime((safeDuration - displayElapsedMs).coerceAtLeast(0L))}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                    color = visualConfig.editorialSecondaryText,
                )
            }
            val mixingShown by remember { derivedStateOf { mixPulse.cover > 0f } }
            if (mixingShown || mixing) {
                MixingLabel(
                    pulse = mixPulse,
                    modifier = Modifier.align(Alignment.Center),
                    tint = accent,
                    color = visualConfig.editorialOnBackground,
                )
            }
        }
    }
}

@Composable
private fun EditorialTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    controlsLocked: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val showShuffleRepeat by PlayerSettings.showPlayerShuffleRepeatButtons.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val fg = visualConfig.editorialOnBackground
    val bg = visualConfig.editorialBackground
    val mutedAlpha = if (controlsLocked) 0.30f else 1f

    val repeatActive = repeatMode == RepeatModes.ALL || repeatMode == RepeatModes.ONE
    val repeatIcon = if (repeatMode == RepeatModes.ONE) BitChordIcons.RepeatOne else BitChordIcons.Repeat
    val repeatDesc = stringResource(
        when (repeatMode) {
            RepeatModes.ONE -> Res.string.repeat_one
            RepeatModes.ALL -> Res.string.repeat_all
            else -> Res.string.repeat_off
        },
    )

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed && !visualConfig.reduceMotion) 0.94f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else tween(150, easing = FastOutSlowInEasing),
        label = "editorialPlayButtonScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (showShuffleRepeat) {
            Arrangement.SpaceBetween
        } else {
            Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)
        },
    ) {
        if (showShuffleRepeat) {
            // 1. Shuffle (linear)
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = BitChordIcons.Shuffle,
                    contentDescription = stringResource(
                        if (shuffleEnabled) Res.string.shuffle_on else Res.string.shuffle_off,
                    ),
                    tint = if (shuffleEnabled) accent.copy(alpha = mutedAlpha) else fg.copy(alpha = 0.65f * mutedAlpha),
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // 2. Previous (compact solid)
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(Res.string.widget_previous),
                tint = fg.copy(alpha = mutedAlpha),
                modifier = Modifier.size(30.dp),
            )
        }

        // 3. Central 64.dp solid circular Play/Pause in maximum contrast
        Box(
            modifier = Modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .clip(CircleShape)
                .background(fg)
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    onClick = onPlayPause,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = bg,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                    tint = bg,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        // 4. Next (compact solid)
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(Res.string.widget_next),
                tint = fg.copy(alpha = mutedAlpha),
                modifier = Modifier.size(30.dp),
            )
        }

        if (showShuffleRepeat) {
            // 5. Repeat (linear)
            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = repeatDesc,
                    tint = if (repeatActive) accent.copy(alpha = mutedAlpha) else fg.copy(alpha = 0.65f * mutedAlpha),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun EditorialPlayerBottomRow(
    accountName: String?,
    radioPlaying: Boolean,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    onOpenOutput: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onShare: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val outputs = rememberAudioOutputs()
    val activeOutput = outputs.firstOrNull { it.isActive }
    val outputName = rememberAudioOutputName(accountName)
    val outputIcon = when (activeOutput?.kind) {
        AudioOutputKind.USB -> Icons.Outlined.Usb
        AudioOutputKind.WIRED, AudioOutputKind.BLUETOOTH -> Icons.Outlined.Headphones
        AudioOutputKind.HDMI -> Icons.Outlined.Tv
        else -> Icons.Outlined.Speaker
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Bottom-left: 50% rounded Audio Output pill chip connected to SoundChord's output/USB DAC selector
        Row(
            modifier = Modifier
                .widthIn(max = 200.dp)
                .clip(CircleShape)
                .background(
                    if (visualConfig.darkTheme) Color(0xFF141416) else Color(0xFFF5F5F7),
                )
                .border(0.5.dp, visualConfig.editorialDivider, CircleShape)
                .clickable(onClick = onOpenOutput)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = outputIcon,
                contentDescription = stringResource(Res.string.audio_output),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = outputName,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = visualConfig.editorialOnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom-right: minimal linear quick actions (Lyrics, Queue, Share)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onToggleLyrics,
                enabled = !radioPlaying,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = BitChordIcons.LyricsQuote,
                    contentDescription = stringResource(
                        if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics,
                    ),
                    tint = when {
                        radioPlaying -> visualConfig.editorialSecondaryText.copy(alpha = 0.32f)
                        lyricsOpen -> MaterialTheme.colorScheme.primary
                        else -> visualConfig.editorialOnBackground
                    },
                    modifier = Modifier.size(21.dp),
                )
            }

            IconButton(
                onClick = onToggleQueue,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = BitChordIcons.Queue,
                    contentDescription = stringResource(Res.string.up_next),
                    tint = if (queueOpen) MaterialTheme.colorScheme.primary else visualConfig.editorialOnBackground,
                    modifier = Modifier.size(21.dp),
                )
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(Res.string.share),
                    tint = visualConfig.editorialOnBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EditorialCompactTrackStrip(
    title: String,
    artist: String,
    artRequest: Any?,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onTapHeader: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val thumbShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTapHeader)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(0.5.dp, visualConfig.editorialDivider, thumbShape),
        ) {
            AsyncImage(
                model = artRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = visualConfig.editorialOnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = visualConfig.editorialSecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                tint = visualConfig.editorialOnBackground,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun editorialAudioBadgeText(
    mixing: Boolean,
    nerdStats: NerdStats.Snapshot?,
    radioPlaying: Boolean,
): String {
    if (mixing) return "AutoMix"
    if (radioPlaying) return "LIVE"
    if (nerdStats != null) {
        if (nerdStats.isDolbyAtmos) return "Atmos"
        if (nerdStats.isLossless) {
            val codec = when {
                nerdStats.mimeType?.contains("flac", ignoreCase = true) == true -> "FLAC"
                nerdStats.mimeType?.contains("alac", ignoreCase = true) == true -> "ALAC"
                nerdStats.container?.equals("DSF", ignoreCase = true) == true -> "DSD"
                else -> "LOSSLESS"
            }
            val khz = nerdStats.sampleRateHz?.takeIf { it >= 88_200 }?.let { it / 1000 }
            return if (khz != null) "$codec · ${khz}k" else codec
        }
        nerdStats.bitrateKbps?.takeIf { it > 0 }?.let { return "${it}k" }
    }
    return "HQ"
}

private fun formatEditorialTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}
