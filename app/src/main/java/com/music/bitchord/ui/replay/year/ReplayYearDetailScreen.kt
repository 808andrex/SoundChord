package com.music.bitchord.ui.replay.year

import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.ui.components.OpticalLensPreset
import com.music.bitchord.ui.components.liquidGlassControlSurface
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.ui.components.OrganicFluidBackground
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.ReplayYearFluidPalette
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.rememberCoverTap
import com.music.bitchord.ui.components.thumbnailBorder
import com.soundchord.features.editorial.data.AppleMusicEditorialRepository
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.replay.ReplayHabitsSection
import com.music.bitchord.ui.replay.formatHour
import com.music.bitchord.ui.replay.formatListening
import com.music.bitchord.ui.replay.grouped
import com.music.bitchord.ui.replay.replayInitials
import com.music.bitchord.ui.screens.LocalArtworkMotion
import com.music.bitchord.ui.screens.LocalArtworkScrolling
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ARTIST_CARD_WIDTH = 168.dp
private val ARTIST_CARD_HEIGHT = 224.dp
private val ARTIST_CARD_SHAPE = RoundedCornerShape(18.dp)
private val ALBUM_CARD_SIZE = 156.dp
private val EDITORIAL_CARD_SIZE = 156.dp
private val HERO_BANNER_SHAPE = RoundedCornerShape(24.dp)
private val GOLDEN_HOUR_CARD_SHAPE = RoundedCornerShape(24.dp)
private const val TOP_SONGS_LIMIT = 50
private const val SONGS_PER_COLUMN = 4

/**
 * Dedicated immersive page for Replay 2026 (Ticket #92), opened exclusively by tapping
 * the Replay '26 Hero card inside Home's "Top Picks for You" carousel.
 *
 * Sections rendered in exact order:
 * 1. Top Hero Banner ("Replay your year" / "Tu Replay del año")
 * 2. Top Artists carousel (up to Top 20 or Top 10)
 * 3. Top Songs paged 4-row grid (up to Top 50)
 * 4. Featured Replay '26 Playlist block + reactive Library/Drive save button
 * 5. Top Albums carousel (up to Top 20 or Top 10)
 * 6. Adapted animated Golden Hour / Clock card
 * 7. Editorial Apple Music Charts shelf ("Top canciones de 2026")
 * 8. Editorial YouTube Music Playlists shelf ("Listas de YouTube Music")
 * 9. Listening Habits stat tiles (reused from [ReplayScreen])
 */
@Composable
fun ReplayYearDetailScreen(
    replayYear: ReplayYear?,
    targetYear: Int,
    currentSong: Song?,
    isPlaying: Boolean,
    artworkMotion: Boolean,
    contentPadding: PaddingValues,
    onOpenStories: () -> Unit,
    onPlaySongs: (songs: List<Song>, index: Int, queueTitle: String) -> Unit,
    onSongMenu: (Song) -> Unit,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    onOpenAlbum: (browseId: String?, title: String, subtitle: String?, artworkUrl: String?) -> Unit,
    onOpenPlaylist: (browseId: String, title: String, subtitle: String, thumbnailUrl: String?) -> Unit,
    onPlaylistLongPress: (ShelfItem) -> Unit,
    onDriveNoticeNeeded: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val isMelodicDark = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.MELODIC_DARK
    val dark = isMelodicDark || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val listState = rememberSaveable(targetYear, saver = LazyListState.Saver) { LazyListState() }

    // Ensure year data is available immediately even if navigated before Home's settle delay
    var localYear by remember(targetYear) { mutableStateOf(replayYear) }
    var loadingStats by remember(targetYear) { mutableStateOf(replayYear == null) }
    LaunchedEffect(replayYear, targetYear) {
        if (replayYear != null && replayYear.year == targetYear) {
            localYear = replayYear
            loadingStats = false
        } else {
            loadingStats = true
            localYear = withContext(Dispatchers.Default) {
                val data = ListeningStats.year(targetYear)
                if (data.summary.isEmpty) null else ReplayYear(data)
            }
            loadingStats = false
        }
    }

    val effectiveYear = localYear
    val displayYear = effectiveYear?.year ?: targetYear
    val yearStr = displayYear.toString()
    val summary = effectiveYear?.data?.summary

    val topArtists = remember(summary) {
        val all = summary?.artists.orEmpty()
        val cap = if (all.size >= 15) 20 else 10
        all.take(cap)
    }

    // Resolve missing or contaminated official portraits for the split Top 20 individual artists
    // in parallel, and keep the year model synced reactively as cached avatars arrive.
    val topArtistSignature = remember(topArtists) {
        topArtists.joinToString("|") { it.title }
    }
    LaunchedEffect(targetYear, topArtistSignature) {
        val currentSummary = localYear?.data?.summary ?: return@LaunchedEffect
        val resolveRequests = withContext(Dispatchers.Default) {
            buildReplayArtistResolveRequests(currentSummary)
        }
        if (resolveRequests.isNotEmpty()) {
            ArtistFacts.resolveTopArtistsBatch(resolveRequests)
        }
    }
    val hasLocalYear = localYear != null
    LaunchedEffect(targetYear, hasLocalYear) {
        if (!hasLocalYear) return@LaunchedEffect
        ArtistFacts.revision.drop(1).collectLatest {
            delay(200L)
            val refreshedYear = withContext(Dispatchers.Default) {
                val refreshed = ListeningStats.year(targetYear)
                if (refreshed.summary.isEmpty) null else ReplayYear(refreshed)
            }
            if (refreshedYear != null) {
                localYear = refreshedYear
            }
        }
    }

    // Non-blocking cached read + background refresh for Apple Music & YouTube Music 2026 playlists
    var editorialContent by remember(displayYear) {
        mutableStateOf(ReplayYearEditorialContent(emptyList(), emptyList()))
    }
    var editorialLoading by remember(displayYear) {
        mutableStateOf(true)
    }
    val sharedReplayChartsByYear by AppleMusicEditorialRepository.replayYearChartsFlow.collectAsStateWithLifecycle()
    val effectiveAppleCharts = remember(displayYear, sharedReplayChartsByYear, editorialContent.appleCharts) {
        val defaultSf = AppleMusicEditorialRepository.defaultStorefront()
        val fromSharedRepo = sharedReplayChartsByYear[displayYear]
            ?.filter { AppleMusicEditorialRepository.isStrictYearEndAppleChart(it, displayYear) }
            ?.mapNotNull { item ->
                val art = item.thumbnailUrl?.takeIf { AppleMusicEditorialRepository.isValidArtworkUrl(it) } ?: return@mapNotNull null
                val sf = item.storefront.ifBlank { defaultSf }
                ShelfItem(
                    title = item.title,
                    subtitle = item.subtitle.ifBlank { "Apple Music" },
                    thumbnailUrl = art,
                    videoId = null,
                    browseId = "apple:playlist:$sf:${item.id}",
                )
            }
            .orEmpty()
        fromSharedRepo.ifEmpty { editorialContent.appleCharts }
    }
    LaunchedEffect(displayYear) {
        delay(160L)
        val cached = withContext(Dispatchers.IO) {
            ReplayYearEditorialLoader.getCached(context, displayYear)
        }
        if (cached.appleCharts.isNotEmpty() || cached.ytMusicPlaylists.isNotEmpty()) {
            editorialContent = cached
            editorialLoading = false
        } else {
            editorialLoading = effectiveAppleCharts.isEmpty()
        }
        val loaded = ReplayYearEditorialLoader.load(context, displayYear)
        editorialContent = loaded
        editorialLoading = false
    }

    val topSongs = remember(summary) {
        summary?.songs.orEmpty().take(TOP_SONGS_LIMIT)
    }
    val topAlbums = remember(summary) {
        val all = summary?.albums.orEmpty()
        val cap = if (all.size >= 15) 20 else 10
        all.take(cap)
    }
    val playlistTitle = remember(displayYear) { ReplayYearPlaylistSaver.playlistTitle(displayYear) }
    val scrollCheck = remember(listState) { { listState.isScrollInProgress } }
    var transitionSettled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(220L)
        transitionSettled = true
    }

    CompositionLocalProvider(
        LocalArtworkMotion provides (artworkMotion && transitionSettled),
        LocalArtworkScrolling provides scrollCheck,
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(if (isMelodicDark) Color(0xFF0D0D0D) else MaterialTheme.colorScheme.background),
        ) {
            // Subtle warm ambient glow at the top echoing Replay '26's signature amber/orange mood
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFFFF7A00).copy(alpha = if (dark) 0.22f else 0.14f),
                            0.55f to Color(0xFFFF9F0A).copy(alpha = if (dark) 0.08f else 0.05f),
                            1.0f to Color.Transparent,
                        ),
                    ),
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = if (isMelodicDark) {
                    PaddingValues(
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    )
                } else {
                    contentPadding
                },
            ) {
                if (isMelodicDark && loadingStats && summary == null) {
                    item(key = "replay-detail-melodic-loading") {
                        Box(
                            modifier = Modifier
                                .fillParentMaxSize()
                                .padding(bottom = contentPadding.calculateBottomPadding()),
                            contentAlignment = Alignment.Center,
                        ) {
                            ThreeDotsLoadingIndicator(color = Color.White)
                        }
                    }
                } else {
                    // Page Title ("Replay")
                    item(key = "replay-detail-heading") {
                        Text(
                            text = stringResource(R.string.replay),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.W800,
                                letterSpacing = (-0.6).sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .padding(horizontal = PAGE_GUTTER)
                                .padding(top = 4.dp, bottom = 14.dp),
                        )
                    }

                    // 1. Cabecera / Banner Hero superior ("Tu Replay del año" / "Replay your year")
                    item(key = "replay-detail-hero") {
                        ReplayHeroBannerCard(
                            year = displayYear,
                            canOpenStories = effectiveYear != null,
                            onWatchStories = onOpenStories,
                            isMelodicDark = isMelodicDark,
                            shaderActive = transitionSettled,
                            modifier = Modifier
                                .padding(horizontal = PAGE_GUTTER)
                                .padding(bottom = 28.dp),
                        )
                    }

                    if (loadingStats && summary == null) {
                        item(key = "replay-detail-loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFFFF9F0A),
                                    strokeWidth = 2.5.dp,
                                )
                            }
                        }
                    } else if (summary == null || summary.isEmpty) {
                    item(key = "replay-detail-empty-stats") {
                        Text(
                            text = stringResource(R.string.replay_detail_empty_stats, yearStr),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = PAGE_GUTTER)
                                .padding(bottom = 26.dp),
                        )
                    }
                } else {
                    // 2. Carrusel "Tus artistas principales de 2026"
                    if (topArtists.isNotEmpty()) {
                        item(key = "replay-detail-top-artists") {
                            ReplayTopArtistsSection(
                                title = stringResource(R.string.replay_detail_top_artists, yearStr),
                                artists = topArtists,
                                onOpenArtist = onOpenArtist,
                                modifier = Modifier.padding(bottom = 28.dp),
                            )
                        }
                    }

                    // 3. Cuadrícula paginada "Tus canciones principales de 2026" (hasta Top 50)
                    if (topSongs.isNotEmpty()) {
                        item(key = "replay-detail-top-songs") {
                            ReplayTopSongsGridSection(
                                title = stringResource(R.string.replay_detail_top_songs, yearStr),
                                songs = topSongs,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                onPlayAt = { index ->
                                    onPlaySongs(topSongs.map { it.song }, index, playlistTitle)
                                },
                                onSongMenu = onSongMenu,
                                modifier = Modifier.padding(bottom = 32.dp),
                            )
                        }
                    }

                    // 4. Bloque destacado "Playlist Replay ’26" + botón reactivo de guardado
                    if (effectiveYear != null && topSongs.isNotEmpty()) {
                        item(key = "replay-detail-playlist-block") {
                            ReplayFeaturedPlaylistBlock(
                                year = effectiveYear,
                                fallbackTrackCount = topSongs.size,
                                onPlayFallback = {
                                    onPlaySongs(topSongs.map { it.song }, 0, playlistTitle)
                                },
                                onOpenSavedPlaylist = { browseId, title, coverUri ->
                                    onOpenPlaylist(
                                        browseId,
                                        title,
                                        "SoundChord",
                                        coverUri.takeIf { it.isNotBlank() },
                                    )
                                },
                                onDriveNoticeNeeded = onDriveNoticeNeeded,
                                modifier = Modifier.padding(bottom = 32.dp),
                            )
                        }
                    }

                    // 5. Carrusel "Tus álbumes principales de 2026"
                    if (topAlbums.isNotEmpty()) {
                        item(key = "replay-detail-top-albums") {
                            ReplayTopAlbumsSection(
                                title = stringResource(R.string.replay_detail_top_albums, yearStr),
                                albums = topAlbums,
                                onOpenAlbum = onOpenAlbum,
                                modifier = Modifier.padding(bottom = 28.dp),
                            )
                        }
                    }

                    // 6. Tarjeta adaptada de "Hora dorada" (reloj animado de las historias)
                    val peakHour = summary.peakHour
                    val personality = effectiveYear?.personality
                    if (peakHour != null && personality != null) {
                        item(key = "replay-detail-golden-hour") {
                            ReplayGoldenHourCard(
                                summary = summary,
                                peakHour = peakHour,
                                personality = personality,
                                modifier = Modifier
                                    .padding(horizontal = PAGE_GUTTER)
                                    .padding(bottom = 30.dp),
                            )
                        }
                    }
                }

                // 7. Estante editorial "Top canciones de 2026" (Apple Music Charts)
                if (!(isMelodicDark && loadingStats && summary == null)) {
                if (effectiveAppleCharts.isNotEmpty()) {
                    item(key = "replay-detail-apple-charts") {
                        ReplayEditorialShelfSection(
                            title = stringResource(R.string.replay_detail_apple_charts, yearStr),
                            items = effectiveAppleCharts,
                            defaultSubtitle = "Apple Music",
                            onItemClick = { item ->
                                item.browseId?.let { id ->
                                    onOpenPlaylist(id, item.title, item.subtitle.ifBlank { "Apple Music" }, item.thumbnailUrl)
                                }
                            },
                            onItemLongPress = onPlaylistLongPress,
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                } else if (editorialLoading) {
                    item(key = "replay-detail-apple-charts-skeleton") {
                        ReplayEditorialShelfSkeleton(
                            title = stringResource(R.string.replay_detail_apple_charts, yearStr),
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                }

                // 8. Estante editorial "Listas de YouTube Music" (Recap / Hits 2026)
                if (editorialContent.ytMusicPlaylists.isNotEmpty()) {
                    item(key = "replay-detail-ytm-playlists") {
                        ReplayEditorialShelfSection(
                            title = stringResource(R.string.replay_detail_ytm_playlists),
                            items = editorialContent.ytMusicPlaylists,
                            defaultSubtitle = "YouTube Music",
                            onItemClick = { item ->
                                item.browseId?.let { id ->
                                    onOpenPlaylist(id, item.title, item.subtitle.ifBlank { "YouTube Music" }, item.thumbnailUrl)
                                }
                            },
                            onItemLongPress = onPlaylistLongPress,
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                } else if (editorialLoading) {
                    item(key = "replay-detail-ytm-playlists-skeleton") {
                        ReplayEditorialShelfSkeleton(
                            title = stringResource(R.string.replay_detail_ytm_playlists),
                            modifier = Modifier.padding(bottom = 28.dp),
                        )
                    }
                }

                // 9. Sección final "Tus hábitos de reproducción" (reutilizando componente de ReplayScreen)
                if (summary != null && !summary.isEmpty) {
                    item(key = "replay-detail-habits") {
                        ReplayHabitsSection(
                            summary = summary,
                            dark = dark,
                            title = stringResource(R.string.replay_detail_listening_habits),
                            showNotes = false,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                    }
                }
                }
                }
            }

            if (isMelodicDark && onBack != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1F))
                        .border(0.8.dp, Color.White.copy(alpha = 0.08f), CircleShape)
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
            }
        }
    }
}

// ── Section 1: Hero Banner ───────────────────────────────────────────────────

@Composable
private fun ReplayHeroBannerCard(
    year: Int,
    canOpenStories: Boolean,
    onWatchStories: () -> Unit,
    isMelodicDark: Boolean = false,
    shaderActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val shortYear = (year % 100).toString().padStart(2, '0')
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(HERO_BANNER_SHAPE)
            .thumbnailBorder(HERO_BANNER_SHAPE)
            .background(
                if (isMelodicDark) {
                    Color(0xFFD96B1C)
                } else {
                    Color(0xFFFF6B00)
                },
            )
            .clickable(enabled = canOpenStories) {
                haptics.play(Haptic.Select)
                onWatchStories()
            },
    ) {
        if (!isMelodicDark) {
            if (shaderActive) {
                OrganicFluidBackground(
                    modifier = Modifier.fillMaxSize(),
                    colors = ReplayYearFluidPalette,
                    animationSpeed = 0.9f,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFF9F0A),
                                    Color(0xFFFF6B00),
                                    Color(0xFFE05200),
                                ),
                            ),
                        ),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.08f),
                            0.55f to Color.Black.copy(alpha = 0.16f),
                            1.0f to Color.Black.copy(alpha = 0.42f),
                        ),
                    ),
            )
        }

        // SoundChord wave isotype in the top-right corner
        Icon(
            painter = painterResource(R.drawable.ic_logo),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp)
                .height(16.dp)
                .aspectRatio(730f / 484f),
        )

        // Small Replay '26 eyebrow top-start
        Text(
            text = "REPLAY ’$shortYear",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = 1.2.sp,
            ),
            color = Color.White.copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 16.dp, start = 18.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.replay_detail_hero_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.W900,
                    letterSpacing = (-0.5).sp,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.replay_detail_hero_subtitle, year.toString()),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(enabled = canOpenStories) {
                        haptics.play(Haptic.Select)
                        onWatchStories()
                    }
                    .padding(horizontal = 22.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF141416),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.replay_detail_watch_stories),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.W700,
                        fontSize = 14.sp,
                    ),
                    color = Color(0xFF141416),
                    maxLines = 1,
                )
            }
        }
    }
}

// ── Section 2: Top Artists Carousel ──────────────────────────────────────────

@Composable
internal fun ReplayTopArtistsSection(
    title: String,
    artists: List<RankedEntry>,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = ARTIST_CARD_WIDTH,
    cardHeight: Dp = ARTIST_CARD_HEIGHT,
) {
    val rowState = rememberLazyListState()
    Column(modifier) {
        DetailSectionHeading(title)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = artists,
                key = { _, artist -> "artist-${artist.title}" },
            ) { index, artist ->
                ReplayTopArtistCard(
                    rank = index + 1,
                    artist = artist,
                    onClick = { onOpenArtist(artist.browseId, artist.title) },
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                )
            }
        }
    }
}

@Composable
private fun ReplayTopArtistCard(
    rank: Int,
    artist: RankedEntry,
    onClick: () -> Unit,
    cardWidth: Dp = ARTIST_CARD_WIDTH,
    cardHeight: Dp = ARTIST_CARD_HEIGHT,
) {
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(artist.browseId, cardToken, onClick)
    val mins = (artist.ms / 60_000L).coerceAtLeast(1L)
    val minutesLabel = pluralStringResource(
        R.plurals.replay_detail_minutes_listened,
        mins.toInt().coerceAtMost(Int.MAX_VALUE),
        grouped(mins),
    )

    val portraitUrl = remember(artist.artworkUrl) {
        ArtistFacts.formatArtistPortraitUrl(
            url = artist.artworkUrl,
            width = HEADER_ART_PX * 3 / 4,
            height = HEADER_ART_PX,
        )
    }
    var imageLoaded by remember(portraitUrl) { mutableStateOf(false) }
    var imageFailed by remember(portraitUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(ARTIST_CARD_SHAPE)
            .coverSharedElement(artist.browseId, ARTIST_CARD_SHAPE, cardToken)
            .thumbnailBorder(ARTIST_CARD_SHAPE)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2B2430), Color(0xFF1A161E)),
                ),
            )
            .clickable(onClick = openCard),
    ) {
        if (portraitUrl == null || imageFailed || !imageLoaded) {
            ReplayArtistInitialsAvatar(
                name = artist.title,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (portraitUrl != null && !imageFailed) {
            AsyncImage(
                model = portraitUrl,
                contentDescription = artist.title,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = { imageFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top-left & bottom legibility scrims (keeps portraits crisp even on light backgrounds)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.36f),
                        0.28f to Color.Transparent,
                        0.56f to Color.Transparent,
                        0.82f to Color.Black.copy(alpha = 0.62f),
                        1.00f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
        )

        // Numeric rank badge in top-left corner
        Text(
            text = rank.toString(),
            style = TextStyle(
                fontSize = 26.sp,
                fontWeight = FontWeight.W900,
                color = Color.White,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.55f),
                    offset = Offset(0f, 2f),
                    blurRadius = 10f,
                ),
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp),
        )

        // Artist name (bold) + minutes listened at bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = minutesLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val ARTIST_INITIALS_GRADIENTS = listOf(
    Color(0xFF9C4221) to Color(0xFF3A1A14), // Warm terracotta amber
    Color(0xFF6B2D5C) to Color(0xFF261326), // Deep editorial plum
    Color(0xFF284B7A) to Color(0xFF132038), // Midnight cobalt
    Color(0xFF2B6258) to Color(0xFF122B28), // Deep oceanic teal
    Color(0xFF7B2D3B) to Color(0xFF2C1219), // Burgundy crimson
    Color(0xFF4A3D7C) to Color(0xFF1D1836), // Indigo dusk
    Color(0xFF7C5A28) to Color(0xFF2E2212), // Warm bronze gold
    Color(0xFF3C5A6B) to Color(0xFF182630), // Slate steel blue
)

@Composable
private fun ReplayArtistInitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
) {
    val initials = remember(name) { replayInitials(name) }
    val paletteIndex = remember(name) {
        val hash = name.trim().lowercase(Locale.ROOT).hashCode()
        ((hash % ARTIST_INITIALS_GRADIENTS.size) + ARTIST_INITIALS_GRADIENTS.size) % ARTIST_INITIALS_GRADIENTS.size
    }
    val (topColor, bottomColor) = ARTIST_INITIALS_GRADIENTS[paletteIndex]

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(topColor, bottomColor),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle radial highlight behind the monogram for liquid-glass depth
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.16f),
                        0.65f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .padding(bottom = 26.dp)
                .size(88.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.13f))
                .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (initials.length > 1) 34.sp else 40.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (-0.8).sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.35f),
                        offset = Offset(0f, 2f),
                        blurRadius = 8f,
                    ),
                ),
                color = Color.White.copy(alpha = 0.94f),
                maxLines = 1,
            )
        }
    }
}

// ── Section 3: Top Songs Paged 4-Row Grid (up to Top 50) ─────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReplayTopSongsGridSection(
    title: String,
    songs: List<RankedSong>,
    currentSong: Song?,
    isPlaying: Boolean,
    onPlayAt: (Int) -> Unit,
    onSongMenu: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columns = remember(songs) { songs.chunked(SONGS_PER_COLUMN) }
    val rowState = rememberLazyListState()
    val snap = rememberSnapFlingBehavior(lazyListState = rowState)

    Column(modifier) {
        DetailSectionHeading(title)
        BoxWithConstraints {
            val columnWidth = trackColumnWidth(maxWidth)
            LazyRow(
                state = rowState,
                flingBehavior = snap,
                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = columns,
                    key = { colIdx, _ -> "songs-col-$colIdx" },
                ) { colIdx, columnSongs ->
                    Column(modifier = Modifier.width(columnWidth)) {
                        columnSongs.forEachIndexed { rowIdx, ranked ->
                            val globalIndex = colIdx * SONGS_PER_COLUMN + rowIdx
                            val isCurrent = currentSong?.videoId == ranked.song.videoId
                            ReplayRankedSongRow(
                                rank = globalIndex + 1,
                                ranked = ranked,
                                isCurrent = isCurrent,
                                isPlaying = isPlaying,
                                onClick = { onPlayAt(globalIndex) },
                                onMenuClick = { onSongMenu(ranked.song) },
                            )
                            if (rowIdx < columnSongs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 88.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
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
private fun ReplayRankedSongRow(
    rank: Int,
    ranked: RankedSong,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
) {
    val context = LocalContext.current
    val thumbShape = RoundedCornerShape(8.dp)
    val subtitle = remember(ranked.song.artist, ranked.ms) {
        listOfNotNull(
            ranked.song.artist.takeIf { it.isNotBlank() },
            formatListening(context, ranked.ms),
        ).joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .longPressMenuClickable(onClick = onClick, onLongClick = onMenuClick)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(thumbShape)
                .thumbnailBorder(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!ranked.song.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ranked.song.thumbnailUrl.artworkAt(ROW_ART_PX),
                    contentDescription = ranked.song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPlaying) {
                        SearchPlayingBars(modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.W700,
            ),
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(26.dp),
        )

        Spacer(Modifier.width(4.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ranked.song.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ── Section 4: Featured Playlist Replay '26 Block + Reactive Save Button ─────

@Composable
private fun ReplayFeaturedPlaylistBlock(
    year: ReplayYear,
    fallbackTrackCount: Int,
    onPlayFallback: () -> Unit,
    onOpenSavedPlaylist: (browseId: String, title: String, coverUri: String) -> Unit,
    onDriveNoticeNeeded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val localPlaylists by LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val savedPlaylist = remember(localPlaylists, year.year) {
        localPlaylists.firstOrNull { LocalPlaylistStore.replayYearOf(it) == year.year }
    }
    var saving by remember { mutableStateOf(false) }

    val playlistTitle = remember(year.year) { ReplayYearPlaylistSaver.playlistTitle(year.year) }
    val trackCount = savedPlaylist?.songs?.size ?: fallbackTrackCount.coerceAtMost(TOP_SONGS_LIMIT)
    val coverShape = RoundedCornerShape(22.dp)
    val isSaved = savedPlaylist != null
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Large centered official Replay '26 artwork card
        Image(
            painter = painterResource(R.drawable.cover_replay_26),
            contentDescription = playlistTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(224.dp)
                .shadow(20.dp, coverShape, clip = false)
                .clip(coverShape)
                .thumbnailBorder(coverShape)
                .clickable {
                    haptics.play(Haptic.Select)
                    if (savedPlaylist != null) {
                        onOpenSavedPlaylist(
                            savedPlaylist.browseId,
                            savedPlaylist.title,
                            savedPlaylist.customCoverUri
                                ?: savedPlaylist.coverUrl
                                ?: ReplayYearPlaylistSaver.staticCoverUri(context, year.year),
                        )
                    } else {
                        onPlayFallback()
                    }
                },
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = playlistTitle,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.4).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.replay_playlist_card_subtitle, trackCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(16.dp))

        val pillShape = RoundedCornerShape(26.dp)
        val buttonBg = when {
            isSaved -> if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.primary
        }
        val buttonFg = when {
            isSaved -> MaterialTheme.colorScheme.onSurface
            else -> Color.White
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .then(
                    if (isSaved) {
                        Modifier.liquidGlassControlSurface(
                            shape = pillShape,
                            preset = OpticalLensPreset.PLAYER_CONTROL,
                            useLightOnDarkVeil = dark,
                            darkFillAlpha = 0.50f,
                            lightFillAlpha = 0.72f,
                            castShadow = true,
                            editorialFallbackColor = buttonBg,
                            editorialBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        )
                    } else {
                        Modifier
                            .clip(pillShape)
                            .background(buttonBg)
                    },
                )
                .clickable(enabled = !saving) {
                    if (savedPlaylist != null) {
                        haptics.play(Haptic.Select)
                        onOpenSavedPlaylist(
                            savedPlaylist.browseId,
                            savedPlaylist.title,
                            savedPlaylist.customCoverUri
                                ?: savedPlaylist.coverUrl
                                ?: ReplayYearPlaylistSaver.staticCoverUri(context, year.year),
                        )
                    } else {
                        haptics.play(Haptic.Tap)
                        saving = true
                        scope.launch {
                            runCatching {
                                ReplayYearPlaylistSaver.saveToLibrary(context, year)
                            }.onSuccess {
                                haptics.play(Haptic.ToggleOn)
                                if (!ReplayYearPlaylistSaver.isDriveBackupActive()) {
                                    onDriveNoticeNeeded()
                                }
                            }
                            saving = false
                        }
                    }
                }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val buttonState = when {
                saving -> 1
                isSaved -> 2
                else -> 0
            }
            Crossfade(targetState = buttonState, label = "replay_detail_save_btn") { st ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    when (st) {
                        1 -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = buttonFg,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.replay_year_playlist_saving),
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.W700),
                                color = buttonFg,
                                maxLines = 1,
                            )
                        }
                        2 -> {
                            Text(
                                text = stringResource(R.string.replay_year_playlist_saved),
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.W700),
                                color = buttonFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.LibraryAdd,
                                contentDescription = null,
                                tint = buttonFg,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = stringResource(R.string.replay_year_playlist_save),
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.W700),
                                color = buttonFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (isSaved) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.replay_year_playlist_tap_to_open),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ── Section 5: Top Albums Carousel ───────────────────────────────────────────

@Composable
internal fun ReplayTopAlbumsSection(
    title: String,
    albums: List<RankedEntry>,
    onOpenAlbum: (browseId: String?, title: String, subtitle: String?, artworkUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowState = rememberLazyListState()
    Column(modifier) {
        DetailSectionHeading(title)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = albums,
                key = { idx, album -> "album-$idx-${album.title}-${album.subtitle.orEmpty()}" },
            ) { index, album ->
                ReplayTopAlbumCard(
                    rank = index + 1,
                    album = album,
                    onClick = { onOpenAlbum(album.browseId, album.title, album.subtitle, album.artworkUrl) },
                )
            }
        }
    }
}

@Composable
private fun ReplayTopAlbumCard(
    rank: Int,
    album: RankedEntry,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(album.browseId, cardToken, onClick)
    val mins = (album.ms / 60_000L).coerceAtLeast(1L)
    val minutesLabel = pluralStringResource(
        R.plurals.replay_detail_minutes_listened,
        mins.toInt().coerceAtMost(Int.MAX_VALUE),
        grouped(mins),
    )

    Column(
        modifier = Modifier
            .width(ALBUM_CARD_SIZE)
            .clickable(onClick = openCard),
    ) {
        Box(
            modifier = Modifier
                .size(ALBUM_CARD_SIZE)
                .clip(shape)
                .coverSharedElement(album.browseId, shape, cardToken)
                .thumbnailBorder(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!album.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = album.artworkUrl.artworkAt(CARD_ART_PX),
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = album.title.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.W800),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.W800,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp, top = 1.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = minutesLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── Section 6: Adapted Interactive Golden Hour / Clock Card ──────────────────

@Composable
private fun ReplayGoldenHourCard(
    summary: ReplaySummary,
    peakHour: Int,
    personality: ListeningPersonality,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val reducePref by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val systemMotionOff = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val reduceMotion = reducePref || systemMotionOff
    val artworkMotion = LocalArtworkMotion.current
    val isScrolling = LocalArtworkScrolling.current

    val hoursNormalized = remember(summary) {
        val max = summary.hourOfDay.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        FloatArray(24) { summary.hourOfDay.getOrElse(it) { 0L }.toFloat() / max }
    }

    var replayKey by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    val elapsedMs = remember { mutableFloatStateOf(if (reduceMotion) 3_000f else 0f) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, reduceMotion, replayKey) {
        if (reduceMotion) {
            elapsedMs.floatValue = 3_000f
            return@LaunchedEffect
        }
        elapsedMs.floatValue = 0f
        var lastNanos = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { visible && artworkMotion && !isScrolling() }.collectLatest { running ->
                if (!running) {
                    lastNanos = 0L
                    return@collectLatest
                }
                while (true) {
                    val now = withFrameNanos { it }
                    if (lastNanos != 0L) {
                        val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 50f)
                        elapsedMs.floatValue += dtMs
                    }
                    lastNanos = now
                }
            }
        }
    }

    val screenW = LocalConfiguration.current.screenWidthDp * LocalDensity.current.density
    val screenH = LocalConfiguration.current.screenHeightDp * LocalDensity.current.density

    val accent = when (personality) {
        ListeningPersonality.NIGHT_OWL -> Color(0xFFFF88A8)
        ListeningPersonality.EARLY_BIRD -> Color(0xFFFFC266)
        ListeningPersonality.GOLDEN_HOUR -> Color(0xFFFF9F4A)
        ListeningPersonality.DAYTIME -> Color(0xFFFFB86B)
        ListeningPersonality.ALL_DAY -> Color(0xFFFFA573)
    }

    val (titleRes, detailRes) = when (personality) {
        ListeningPersonality.NIGHT_OWL -> R.string.replay_year_night_owl to R.string.replay_year_night_owl_detail
        ListeningPersonality.EARLY_BIRD -> R.string.replay_year_early_bird to R.string.replay_year_early_bird_detail
        ListeningPersonality.GOLDEN_HOUR -> R.string.replay_year_golden_hour to R.string.replay_year_golden_hour_detail
        ListeningPersonality.DAYTIME -> R.string.replay_year_daytime to R.string.replay_year_daytime_detail
        ListeningPersonality.ALL_DAY -> R.string.replay_year_all_day to R.string.replay_year_all_day_detail
    }

    val bgGradient = when (personality) {
        ListeningPersonality.NIGHT_OWL -> listOf(Color(0xFF471B2F), Color(0xFF28121E), Color(0xFF170B13))
        ListeningPersonality.EARLY_BIRD -> listOf(Color(0xFF4A2B16), Color(0xFF2C1810), Color(0xFF180E0A))
        ListeningPersonality.GOLDEN_HOUR -> listOf(Color(0xFF522519), Color(0xFF311514), Color(0xFF1B0C0E))
        ListeningPersonality.DAYTIME -> listOf(Color(0xFF3E2918), Color(0xFF241712), Color(0xFF150E0C))
        ListeningPersonality.ALL_DAY -> listOf(Color(0xFF452028), Color(0xFF28131A), Color(0xFF160B10))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!coords.isAttached) {
                    visible = false
                } else {
                    val r = coords.boundsInWindow()
                    visible = r.width > 0f && r.height > 0f && r.bottom > 0f && r.top < screenH &&
                        r.right > 0f && r.left < screenW
                }
            }
            .clip(GOLDEN_HOUR_CARD_SHAPE)
            .background(Brush.verticalGradient(bgGradient))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), GOLDEN_HOUR_CARD_SHAPE)
            .clickable {
                haptics.play(Haptic.Tick)
                replayKey += 1
            }
            .padding(horizontal = 22.dp, vertical = 22.dp),
    ) {
        Text(
            text = stringResource(R.string.replay_year_clock_start),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.3).sp,
            ),
            color = Color.White,
        )

        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            contentAlignment = Alignment.Center,
        ) {
            Spacer(
                modifier = Modifier
                    .size(216.dp)
                    .drawBehind {
                        val t = elapsedMs.floatValue
                        val outer = size.minDimension / 2f
                        val inner = outer * 0.44f
                        val revealAt = 1_100f
                        for (h in 0 until 24) {
                            val grow = if (reduceMotion) {
                                1f
                            } else {
                                easeOutBack(window(t, 80L + h * 36L, 460L))
                            }
                            if (grow <= 0f) continue
                            val angle = (h / 24f) * 2f * PI.toFloat() - PI.toFloat() / 2f
                            val length = (outer - inner) * (0.14f + 0.86f * hoursNormalized[h]) * grow
                            val isPeak = h == peakHour
                            val pulse = if (isPeak && !reduceMotion && t > revealAt) {
                                1f + 0.08f * sin((t - revealAt) / 220f)
                            } else {
                                1f
                            }
                            val start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner)
                            val end = Offset(
                                center.x + cos(angle) * (inner + length * pulse),
                                center.y + sin(angle) * (inner + length * pulse),
                            )
                            drawLine(
                                color = if (isPeak && (reduceMotion || t > revealAt * 0.75f)) {
                                    accent
                                } else {
                                    Color.White.copy(alpha = 0.52f)
                                },
                                start = start,
                                end = end,
                                strokeWidth = (if (isPeak) 8.dp else 4.5.dp).toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    },
            )

            Text(
                text = formatHour(context, peakHour),
                style = TextStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.W900,
                    letterSpacing = (-0.8).sp,
                    color = Color.White,
                ),
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.W900,
                letterSpacing = (-0.8).sp,
            ),
            color = accent,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(detailRes),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = Color.White.copy(alpha = 0.86f),
        )
    }
}

// ── Sections 7 & 8: Editorial Playlist Shelves (Apple Music & YouTube Music) ─

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplayEditorialShelfSection(
    title: String,
    items: List<ShelfItem>,
    defaultSubtitle: String,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowState = rememberLazyListState()
    val cardShape = RoundedCornerShape(12.dp)

    Column(modifier) {
        DetailSectionHeading(title)
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { item -> "${item.browseId ?: item.title}-${defaultSubtitle}" },
            ) { item ->
                val cardToken = remember { Any() }
                val openCard = rememberCoverTap(item.browseId, cardToken) { onItemClick(item) }
                Column(
                    modifier = Modifier
                        .width(EDITORIAL_CARD_SIZE)
                        .longPressMenuClickable(
                            onClick = openCard,
                            onLongClick = { onItemLongPress(item) },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .size(EDITORIAL_CARD_SIZE)
                            .clip(cardShape)
                            .coverSharedElement(item.browseId, cardShape, cardToken)
                            .thumbnailBorder(cardShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        // Clean square artwork with ZERO overlaid badges per editorial curation guidelines
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    // Left-gutter padding(horizontal = 2.dp) prevents edge clipping on bold typography
                    Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.subtitle.ifBlank { defaultSubtitle },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayEditorialShelfSkeleton(
    title: String,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(12.dp)
    Column(modifier) {
        DetailSectionHeading(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            items(3) {
                Column(modifier = Modifier.width(EDITORIAL_CARD_SIZE)) {
                    ShimmerBox(
                        modifier = Modifier.size(EDITORIAL_CARD_SIZE),
                        shape = cardShape,
                    )
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .height(14.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Spacer(Modifier.height(5.dp))
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.50f)
                            .height(11.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
            }
        }
    }
}

// ── Shared Heading ───────────────────────────────────────────────────────────

@Composable
private fun DetailSectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(
            fontSize = 21.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.W800,
            letterSpacing = (-0.3).sp,
        ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER)
            .padding(bottom = 12.dp),
    )
}
