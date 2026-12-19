package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.replay.ReplayState
import com.music.bitchord.ui.replay.ReplayStoryPage
import com.music.bitchord.ui.replay.formatListening
import com.music.bitchord.ui.replay.year.ReplayTopAlbumsSection
import com.music.bitchord.ui.replay.year.ReplayTopArtistsSection
import com.music.bitchord.ui.replay.year.ReplayTopSongsGridSection
import java.util.Locale

private val MelodicReplayBackground = Color(0xFF0D0D0D)
private val MelodicReplaySurface = Color(0xFF1C1C1F)
private val MelodicReplayBorder = Color.White.copy(alpha = 0.08f)
private val MelodicReplaySecondary = Color.White.copy(alpha = 0.65f)

@Composable
fun MelodicReplayScreen(
    state: ReplayState,
    holder: String,
    currentSong: Song?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPeriodChange: (ReplayPeriod) -> Unit,
    onOpenStory: (ReplayStoryPage) -> Unit,
    onPlaySongs: (songs: List<Song>, index: Int, queueTitle: String) -> Unit,
    onSongMenu: (Song) -> Unit,
    onOpenArtist: (String?, String) -> Unit,
    onOpenAlbum: (String?, String, String?, String?) -> Unit,
    onShare: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val summary = state.summary
    val replayTitle = stringResource(R.string.melodic_replay_title)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MelodicReplayBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        MelodicReplayTopBar(
            onBack = onBack,
            onShare = onShare,
            canShare = summary != null && !summary.isEmpty,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "melodic_replay_title") {
                Text(
                    text = replayTitle,
                    color = Color.White,
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 6.dp, bottom = 12.dp),
                )
            }

            item(key = "melodic_replay_periods") {
                MelodicReplayPeriodRow(
                    selected = state.period,
                    onSelect = onPeriodChange,
                )
            }

            if (state.loading && summary == null) {
                item(key = "melodic_replay_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThreeDotsLoadingIndicator(color = Color.White)
                    }
                }
            } else if (summary == null || summary.isEmpty) {
                item(key = "melodic_replay_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MessageState(
                            message = when (state.period) {
                                ReplayPeriod.THIS_WEEK -> stringResource(R.string.not_enough_this_week)
                                ReplayPeriod.THIS_MONTH -> stringResource(R.string.not_enough_this_month)
                                else -> stringResource(R.string.replay_empty_description)
                            },
                        )
                    }
                }
            } else {
                item(key = "melodic_replay_hero") {
                    MelodicReplayHeroCard(
                        summary = summary,
                        onPlayReplay = { onOpenStory(ReplayStoryPage.INTRO) },
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = 14.dp, bottom = 24.dp),
                    )
                }

                if (summary.artists.isNotEmpty()) {
                    item(key = "melodic_replay_top_artists") {
                        ReplayTopArtistsSection(
                            title = stringResource(R.string.top_artists),
                            artists = summary.artists.take(15),
                            onOpenArtist = onOpenArtist,
                            cardWidth = 192.dp,
                            cardHeight = 256.dp,
                            modifier = Modifier.padding(bottom = 26.dp),
                        )
                    }
                }

                if (summary.songs.isNotEmpty()) {
                    val topSongs = summary.songs.take(24)
                    item(key = "melodic_replay_top_songs") {
                        ReplayTopSongsGridSection(
                            title = stringResource(R.string.top_songs),
                            songs = topSongs,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onPlayAt = { index ->
                                onPlaySongs(topSongs.map { it.song }, index, replayTitle)
                            },
                            onSongMenu = onSongMenu,
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                }

                if (summary.albums.isNotEmpty()) {
                    item(key = "melodic_replay_top_albums") {
                        ReplayTopAlbumsSection(
                            title = stringResource(R.string.top_albums),
                            albums = summary.albums.take(15),
                            onOpenAlbum = onOpenAlbum,
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                }

                item(key = "melodic_replay_habits") {
                    MelodicReplayHabitsSection(
                        summary = summary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MelodicReplayTopBar(
    onBack: () -> Unit,
    onShare: () -> Unit,
    canShare: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MelodicReplaySurface)
                .border(0.8.dp, MelodicReplayBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        if (canShare) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MelodicReplaySurface)
                    .border(0.8.dp, MelodicReplayBorder, CircleShape)
                    .clickable(onClick = onShare),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.share_my_replay),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicReplayPeriodRow(
    selected: ReplayPeriod,
    onSelect: (ReplayPeriod) -> Unit,
) {
    val periods = listOf(
        ReplayPeriod.THIS_WEEK to R.string.melodic_replay_period_week,
        ReplayPeriod.THIS_MONTH to R.string.melodic_replay_period_month,
        ReplayPeriod.THIS_YEAR to R.string.melodic_replay_period_year,
        ReplayPeriod.ALL_TIME to R.string.melodic_replay_period_all,
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(periods, key = { it.first.name }) { (period, labelRes) ->
            val isSelected = selected == period
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color.White else MelodicReplaySurface)
                    .then(
                        if (isSelected) Modifier
                        else Modifier.border(0.8.dp, MelodicReplayBorder, CircleShape),
                    )
                    .clickable { onSelect(period) }
                    .padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (isSelected) MelodicReplayBackground else Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun MelodicReplayHeroCard(
    summary: ReplaySummary,
    onPlayReplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val periodSubtitle = when (summary.period) {
        ReplayPeriod.THIS_WEEK -> stringResource(R.string.replay_this_week)
        ReplayPeriod.THIS_MONTH -> stringResource(R.string.melodic_replay_this_month)
        ReplayPeriod.THIS_YEAR -> stringResource(R.string.melodic_replay_this_year)
        ReplayPeriod.ALL_TIME -> stringResource(R.string.melodic_replay_all_time)
    }
    val playsText = pluralStringResource(R.plurals.replay_play_count, summary.totalPlays, summary.totalPlays)
    val cardColor = Color(0xFFD96B1C)
    val isLight = cardColor.luminance() > 0.5f
    val contentColor = if (isLight) Color(0xFF141414) else Color.White
    val secondaryColor = if (isLight) Color(0xFF141414).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.90f)
    val badgeBg = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)
    val buttonBg = if (isLight) Color(0xFF141414) else Color.White
    val buttonContent = if (isLight) Color.White else Color(0xFF141414)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardColor)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.melodic_replay_hero_eyebrow),
                    color = contentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            }
            Icon(
                painter = org.jetbrains.compose.resources.painterResource(SharedRes.drawable.ic_logo),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = formatListening(context, summary.totalMs),
            color = contentColor,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$playsText • $periodSubtitle",
            color = secondaryColor,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(buttonBg)
                .clickable(onClick = onPlayReplay)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = buttonContent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.play_your_replay),
                color = buttonContent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MelodicReplayHabitsSection(
    summary: ReplaySummary,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.listening_shape),
            color = Color.White,
            fontSize = MelodicScale.sectionTitleSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MelodicHabitTile(
                label = stringResource(R.string.songs),
                value = summary.distinctSongs.toString(),
                modifier = Modifier.weight(1f),
            )
            MelodicHabitTile(
                label = stringResource(R.string.artists),
                value = summary.distinctArtists.toString(),
                modifier = Modifier.weight(1f),
            )
            MelodicHabitTile(
                label = stringResource(R.string.albums),
                value = summary.distinctAlbums.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MelodicHabitTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MelodicReplaySurface)
            .border(0.8.dp, MelodicReplayBorder, shape)
            .padding(horizontal = 14.dp, vertical = 16.dp),
    ) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = MelodicReplaySecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MelodicReplayShareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(MelodicReplaySurface)
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.share_my_replay),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
