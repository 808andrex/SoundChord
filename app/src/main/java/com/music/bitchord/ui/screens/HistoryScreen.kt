package com.music.bitchord.ui.screens

import com.music.bitchord.R

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.playingRowMatcher
import com.music.bitchord.download.DownloadState
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.songListSkeleton
import com.music.bitchord.ui.melodic.MelodicDownloadStatus
import com.music.bitchord.ui.melodic.MelodicExplicitBadge
import com.music.bitchord.ui.melodic.MelodicScale
import com.music.bitchord.ui.melodic.MelodicTrackDownloadBadge
import com.music.bitchord.ui.melodic.melodicDownloadStatus
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * What the account has been listening to, most recent first.
 *
 * A plain list rather than a page with a header: no single cover stands for a
 * history, and borrowing one — the newest track's, say — would claim the page
 * belonged to it.
 *
 * Tapping a row plays it with the rest of the history behind it, so the list
 * doubles as a queue that has already been approved once. That is the useful
 * reading of a history: not a receipt, but everything worth playing again.
 */
@Composable
fun HistoryScreen(
    state: UiState<List<Song>>,
    listState: LazyListState,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    title: String = stringResource(R.string.history),
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isMelodicDark = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.MELODIC_DARK
    if (isMelodicDark) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val downloadState by Downloads.active.collectAsStateWithLifecycle()
        val downloadedSongs by Downloads.saved.collectAsStateWithLifecycle()
        val showCollapsedBar by remember(listState) {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 96
            }
        }
        val barProgress by animateFloatAsState(
            targetValue = if (showCollapsedBar) 1f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "melodic-history-top-bar",
        )
        Box(modifier = modifier.fillMaxSize().background(Color(0xFF0D0D0D))) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = statusTop + 56.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
            ) {
                item(key = "melodic_history_title") {
                    Column(modifier = Modifier.padding(horizontal = PAGE_GUTTER)) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = title,
                            color = Color(0xFFF2F2F5),
                            fontSize = 29.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
                when (state) {
                    is UiState.Loading -> item(key = "melodic_history_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillParentMaxHeight(0.65f),
                            contentAlignment = Alignment.Center,
                        ) {
                            ThreeDotsLoadingIndicator()
                        }
                    }

                    is UiState.Error -> item(key = "history:message") {
                        MessageState(
                            message = state.message,
                            actionLabel = stringResource(R.string.try_again),
                            onAction = onRetry,
                        )
                    }

                    is UiState.Success -> {
                        val songs = state.data
                        val isCurrentRow = playingRowMatcher(songs, currentSong)
                        itemsIndexed(songs) { index, song ->
                            val isRowCurrent = isCurrentRow(song)
                            MelodicHistoryTrackRow(
                                song = song,
                                isCurrent = isRowCurrent,
                                isPlaying = isRowCurrent && isPlaying,
                                onClick = { onSongClick(songs, index) },
                                onLongPress = { onSongLongPress(song) },
                                downloadState = downloadState,
                                downloadedSongs = downloadedSongs,
                                showDivider = index < songs.lastIndex,
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0xFF1A1A1D).copy(alpha = barProgress))
                    .statusBarsPadding()
                    .height(56.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = Color(0xFFF2F2F5),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                    Text(
                        text = title,
                        color = Color(0xFFF2F2F5).copy(alpha = barProgress),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(48.dp))
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        when (state) {
            is UiState.Loading -> songListSkeleton(count = 10, keyPrefix = "skeleton:history")

            is UiState.Error -> item(key = "history:message") {
                MessageState(
                    message = state.message,
                    actionLabel = stringResource(R.string.try_again),
                    onAction = onRetry,
                )
            }

            is UiState.Success -> {
                val songs = state.data
                val isCurrentRow = playingRowMatcher(songs, currentSong)
                // The videoId alone is not a key here: the feed is deduplicated
                // on it, but a list keyed on something that could repeat is one
                // bad response away from a crash. The index makes it total.
                itemsIndexed(songs) { index, song ->
                    SongRow(
                        song = song,
                        onClick = { onSongClick(songs, index) },
                        onLongPress = { onSongLongPress(song) },
                        onSwipeToQueue = { onSongSwipe(song) },
                        isCurrent = isCurrentRow(song),
                        isPlaying = isCurrentRow(song) && isPlaying,
                        searchPlayingStyle = true,
                    )
                    if (index < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

/** Keyed on both, for the reason given at the call site. */
private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexed(
    songs: List<Song>,
    row: @Composable (Int, Song) -> Unit,
) = items(
    count = songs.size,
    key = { "${songs[it].videoId}:$it" },
) { index -> row(index, songs[index]) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicHistoryTrackRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    downloadState: Map<String, DownloadState>,
    downloadedSongs: Map<String, String>,
    showDivider: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (song.isVideo) {
                    Modifier.heightIn(min = MelodicScale.trackRowHeight).padding(horizontal = 18.dp, vertical = 6.dp)
                } else {
                    Modifier.height(MelodicScale.trackRowHeight).padding(horizontal = 18.dp)
                },
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = if (song.isVideo) {
                Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF242428))
            } else {
                Modifier
                    .size(MelodicScale.trackArtworkSize)
                    .clip(MelodicScale.trackArtworkShape)
                    .background(Color(0xFF222226))
            },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (song.isVideo && !(isCurrent && isPlaying)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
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
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = song.title,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                fontSize = MelodicScale.songTitleSize,
                lineHeight = MelodicScale.songTitleLineHeight,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val downloadStatus = melodicDownloadStatus(song.videoId, downloadState, downloadedSongs)
            if (song.artist.isNotBlank() || song.isExplicit == true || downloadStatus != MelodicDownloadStatus.NONE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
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
        }
        IconButton(onClick = onLongPress, modifier = Modifier.size(MelodicScale.actionTouchTarget)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more),
                tint = Color(0xFFB0B0B7),
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(start = if (song.isVideo) 158.dp else 78.dp, end = 18.dp),
            color = Color.White.copy(alpha = 0.07f),
            thickness = 0.5.dp,
        )
    }
}
