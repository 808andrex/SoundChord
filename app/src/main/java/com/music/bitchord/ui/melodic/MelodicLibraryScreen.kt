package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.LibraryRecentsStore
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.ic_logo
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.components.rememberCoverTap
import com.music.bitchord.ui.replay.ReplayHeroCard
import com.music.bitchord.ui.replay.ReplayStoryPage
import com.music.bitchord.ui.screens.AppleMusicLibraryUiState
import com.music.bitchord.ui.theme.rememberArtworkPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val MelodicLibraryBackground = Color(0xFF0D0D0D)
private val MelodicLibrarySurface = Color(0xFF1C1C1F)
private val MelodicLibraryBorder = Color.White.copy(alpha = 0.08f)
private val MelodicLibrarySecondary = Color.White.copy(alpha = 0.65f)
private val MelodicLibraryCrimsonBorder = Color(0xFFD9385A)
private val MelodicLibraryDownloadGreen = Color(0xFF22C55E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicLibraryScreen(
    uiState: AppleMusicLibraryUiState,
    libraryState: UiState<LibraryPage>,
    downloadedReleases: List<SavedCollection>,
    listState: LazyListState,
    avatarUrl: String?,
    onOpenSearch: () -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenProfile: () -> Unit,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onShowAll: (HomeShelf) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLocalFiles: () -> Unit,
    onOpenMusicServer: () -> Unit = {},
    onOpenSmb: () -> Unit = {},
    onOpenWebDav: () -> Unit = {},
    replayCards: List<ReplayHeroCard> = emptyList(),
    replayHolder: String = "",
    replayMemberSince: String? = null,
    isReplay26Active: Boolean = false,
    replay26Year: Int = 2026,
    onOpenReplayCard: (ReplayStoryPage) -> Unit = {},
    onOpenReplay26: () -> Unit = {},
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val subsonicServer by com.music.bitchord.data.subsonic.Subsonic.server.collectAsStateWithLifecycle()
    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val showWebDav = com.music.bitchord.data.webdav.WebDavConfig.isConfigured(webdavUrl)
    val showSmb = com.music.bitchord.data.smb.SmbConfig.isConfigured(smbHost, smbShare)
    val webdavTitle = stringResource(R.string.webdav)
    val webdavSubtitle = stringResource(R.string.webdav_subtitle)
    val smbTitle = stringResource(R.string.smb)
    val smbSubtitle = stringResource(R.string.smb_subtitle)
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()
    val recentTimestamps by LibraryRecentsStore.timestamps.collectAsStateWithLifecycle(initialValue = emptyMap())
    val spotifyToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val cachedSpotifyPlaylists by com.music.bitchord.data.spotify.SpotifyLibrary.cachedPlaylists.collectAsStateWithLifecycle()
    LaunchedEffect(spotifyToken) {
        if (spotifyToken.isNotBlank()) {
            runCatching { com.music.bitchord.data.spotify.SpotifyLibrary.refreshPlaylists() }
        }
    }
    val localFilesCount by produceState(initialValue = 0, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { LocalMediaRepository.getLocalMusic(context).size }.getOrDefault(0)
        }
    }

    val isInitialLoading = uiState.isLoading || (uiState.signedIn && libraryState is UiState.Loading)

    val downloadedCount = remember(savedDownloads, downloadedReleases) {
        if (downloadedReleases.isNotEmpty()) downloadedReleases.size else savedDownloads.size
    }
    val downloadedThumbUrl = remember(downloadedReleases) {
        downloadedReleases.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    }

    val likedSongsCount = remember(libraryState, uiState.likedMusicCard.subtitle) {
        val listSize = (libraryState as? UiState.Success)?.data?.likedSongs?.size ?: 0
        if (listSize > 0) {
            listSize
        } else {
            Regex("""(\d+)""").find(uiState.likedMusicCard.subtitle)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        }
    }

    val melodicSectionSorts by AppSettings.melodicSectionSorts.collectAsStateWithLifecycle()
    val playlistLastPlayed by AppSettings.playlistLastPlayed.collectAsStateWithLifecycle()
    val playlistsSortMode = melodicSectionSorts["sort_order_playlists"]
        ?: AppSettings.getMelodicSectionSort("sort_order_playlists", "RECENT")

    val playlistCards = remember(
        uiState.playlistsShelf.items,
        uiState.likedMusicCard.browseId,
        cachedSpotifyPlaylists,
        spotifyToken,
        recentTimestamps,
        playlistLastPlayed,
        playlistsSortMode,
    ) {
        val likedId = uiState.likedMusicCard.browseId
        val basePlaylists = uiState.playlistsShelf.items.filterNot { item ->
            likedId != null && item.browseId == likedId
        }
        val spotifyItems = if (spotifyToken.isNotBlank()) {
            cachedSpotifyPlaylists.map { playlist ->
                ShelfItem(
                    title = playlist.name,
                    subtitle = playlist.owner ?: context.getString(R.string.spotify),
                    thumbnailUrl = playlist.imageUrl,
                    videoId = null,
                    browseId = com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX + playlist.id,
                )
            }
        } else {
            emptyList()
        }
        val distinct = (basePlaylists + spotifyItems)
            .distinctBy { it.browseId ?: it.title }
        when (playlistsSortMode) {
            "RECENTLY_PLAYED" -> distinct.sortedByDescending { item ->
                AppSettings.lastPlayedAt(playlistLastPlayed, item.browseId)
            }
            "DEFAULT" -> distinct
            "TITLE_ASC" -> distinct.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            "TITLE_DESC" -> distinct.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
            else -> distinct.sortedByDescending { item ->
                LibraryRecentsStore.timestampFor(recentTimestamps, item.browseId, item.title)
            }
        }
    }

    val libraryAlbums = remember(uiState.albumsShelf.items) {
        uiState.albumsShelf.items
            .filterNot { item -> item.browseId?.let(Downloads::recordIdOf) != null }
            .distinctBy { item ->
                item.browseId?.removePrefix("VL")?.lowercase()
                    ?: "${item.title.trim().lowercase()}|${item.subtitle.trim().lowercase()}"
            }
    }
    val playlistsCount = playlistCards.size
    val albumsCount = libraryAlbums.size
    val podcastsCount = uiState.podcastsShelf.items.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MelodicLibraryBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        MelodicLibraryHeader(
            avatarUrl = avatarUrl,
            onOpenSearch = onOpenSearch,
            onNewPlaylist = onNewPlaylist,
            onOpenProfile = onOpenProfile,
        )

        AnimatedContent(
            targetState = isInitialLoading,
            transitionSpec = {
                val dur = if (reduceAnimation) 0 else 200
                fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
            },
            label = "melodic-library-loading",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { loading ->
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = contentPadding.calculateBottomPadding()),
                    contentAlignment = Alignment.Center,
                ) {
                    ThreeDotsLoadingIndicator(color = Color.White)
                }
            } else {
                PullToRefresh(
                    refreshing = refreshing,
                    onRefresh = onRefresh,
                    state = pullState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = contentPadding.calculateBottomPadding() + 18.dp,
                        ),
                    ) {
                        if (playlistCards.isNotEmpty()) {
                            item(key = "melodic_lib_playlists", contentType = "melodic_playlists_row") {
                                MelodicLibraryPlaylistsSection(
                                    playlists = playlistCards,
                                    totalCount = playlistsCount,
                                    onItemClick = onShelfItemClick,
                                    onItemLongPress = onShelfItemLongPress,
                                    onMoreClick = { onShowAll(uiState.playlistsShelf) },
                                )
                            }
                        }

                        item(key = "melodic_lib_collection", contentType = "melodic_collection") {
                            val likedCoverUrl = remember(uiState.recentRows, uiState.likedMusicCard.thumbnailUrl) {
                                uiState.recentRows
                                    .asSequence()
                                    .flatMap { listOfNotNull(it.first, it.second) }
                                    .filterIsInstance<com.music.bitchord.ui.screens.RecentlyAddedSlot.LikedCard>()
                                    .firstOrNull()
                                    ?.customCoverUri
                                    ?: uiState.likedMusicCard.thumbnailUrl
                            }
                            MelodicLibraryCollectionSection(
                                downloadedCount = downloadedCount,
                                downloadedThumbUrl = downloadedThumbUrl,
                                albumsCount = albumsCount,
                                albumThumbUrl = libraryAlbums.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                                likedSongsCount = likedSongsCount,
                                likedCoverUrl = likedCoverUrl,
                                podcastsCount = podcastsCount,
                                podcastThumbUrl = uiState.podcastsShelf.items.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                                localFilesCount = localFilesCount,
                                onDownloadsClick = onOpenDownloads,
                                onAlbumsClick = { onShowAll(uiState.albumsShelf) },
                                onLikedMusicClick = { onShelfItemClick(uiState.likedMusicCard) },
                                onPodcastsClick = { onShowAll(uiState.podcastsShelf) },
                                onLocalFilesClick = onOpenLocalFiles,
                                showMusicServer = subsonicServer != null,
                                onMusicServerClick = onOpenMusicServer,
                                showSmb = showSmb,
                                onSmbClick = onOpenSmb,
                                showWebDav = showWebDav,
                                onWebDavClick = onOpenWebDav,
                            )
                        }

                        item(key = "melodic_lib_followed_artists", contentType = "melodic_followed_artists") {
                            MelodicLibraryFollowedArtistsSection(
                                artists = uiState.artistsShelf.items,
                                signedIn = uiState.signedIn,
                                onArtistClick = onShelfItemClick,
                                onArtistLongPress = onShelfItemLongPress,
                                onSeeAllClick = { onShowAll(uiState.artistsShelf) },
                                onSignIn = onSignIn,
                            )
                        }

                        if (isReplay26Active || replayCards.isNotEmpty()) {
                            item(key = "melodic_lib_replay_carousel", contentType = "melodic_replay_carousel") {
                                MelodicLibraryReplaySection(
                                    isReplay26Active = isReplay26Active,
                                    replay26Year = replay26Year,
                                    cards = replayCards,
                                    onOpenReplay26 = onOpenReplay26,
                                    onOpenReplayCard = onOpenReplayCard,
                                )
                            }
                        }

                        if (uiState.signedIn && libraryState is UiState.Error) {
                            item(key = "melodic_lib_error") {
                                MessageState(
                                    message = libraryState.message,
                                    actionLabel = stringResource(R.string.retry),
                                    onAction = onRetry,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodicLibraryHeader(
    avatarUrl: String?,
    onOpenSearch: () -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFF242428))
                .clickable(onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = stringResource(R.string.editorial_open_profile),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.editorial_open_profile),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.library),
            color = Color.White,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = MelodicLibSearchIcon,
                    contentDescription = stringResource(R.string.search),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
            IconButton(
                onClick = onNewPlaylist,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = MelodicLibPlusCircleIcon,
                    contentDescription = stringResource(R.string.melodic_library_create_playlist),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
    }
}

@Composable
private fun MelodicLibraryPlaylistsSection(
    playlists: List<ShelfItem>,
    totalCount: Int,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onMoreClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_library_playlists),
                color = Color.White,
                fontSize = MelodicScale.sectionTitleSize,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = totalCount.toString(),
                    color = MelodicLibrarySecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                MelodicSectionMorePill(
                    label = stringResource(R.string.melodic_library_more),
                    onClick = onMoreClick,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = playlists,
                key = { item -> "melodic_pl_${item.browseId ?: item.title}" },
            ) { item ->
                MelodicLibraryPlaylistCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicLibraryPlaylistCard(
    item: ShelfItem,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)
    val subtitleText = item.subtitle

    Column(
        modifier = Modifier
            .width(140.dp)
            .combinedClickable(
                onClick = openCard,
                onLongClick = onLongPress,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(shape)
                .coverSharedElement(item.browseId, shape, cardToken)
                .background(MelodicLibrarySurface)
                .border(0.5.dp, MelodicLibraryBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = MelodicScale.cardTitleSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitleText.isNotBlank()) {
            Text(
                text = subtitleText,
                color = MelodicLibrarySecondary,
                fontSize = MelodicScale.cardSubtitleSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MelodicLibraryCollectionSection(
    downloadedCount: Int,
    downloadedThumbUrl: String?,
    albumsCount: Int,
    albumThumbUrl: String?,
    likedSongsCount: Int,
    likedCoverUrl: String?,
    podcastsCount: Int,
    podcastThumbUrl: String?,
    localFilesCount: Int,
    onDownloadsClick: () -> Unit,
    onAlbumsClick: () -> Unit,
    onLikedMusicClick: () -> Unit,
    onPodcastsClick: () -> Unit,
    onLocalFilesClick: () -> Unit,
    showMusicServer: Boolean,
    onMusicServerClick: () -> Unit,
    showSmb: Boolean,
    onSmbClick: () -> Unit,
    showWebDav: Boolean,
    onWebDavClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.melodic_library_collection),
            color = Color.White,
            fontSize = MelodicScale.sectionTitleSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))

        // 1. Música descargada
        MelodicCollectionRow(
            title = stringResource(R.string.melodic_library_downloaded_music),
            count = downloadedCount,
            onClick = onDownloadsClick,
            leading = {
                Box(modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MelodicLibrarySurface)
                            .border(0.5.dp, MelodicLibraryBorder, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!downloadedThumbUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = downloadedThumbUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MelodicLibraryDownloadGreen)
                            .border(1.5.dp, MelodicLibraryBackground, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = Color(0xFF0A0A0C),
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            },
        )

        // 2. Álbumes
        MelodicCollectionRow(
            title = stringResource(R.string.library_category_albums),
            count = albumsCount,
            onClick = onAlbumsClick,
            leading = {
                MelodicCollectionThumb(
                    imageUrl = albumThumbUrl,
                    fallbackIcon = Icons.Rounded.Album,
                    isCircle = false,
                )
            },
        )

        // 3. Música que me gusta
        MelodicCollectionRow(
            title = stringResource(R.string.library_liked_music),
            count = likedSongsCount,
            onClick = onLikedMusicClick,
            leading = {
                val shape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(shape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF7B1F4E),
                                    Color(0xFF3E183C),
                                    Color(0xFF151319),
                                ),
                            ),
                        )
                        .border(0.5.dp, MelodicLibraryBorder, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!likedCoverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = likedCoverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = MelodicLibHeartFilled,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
        )

        // 4. Podcasts
        MelodicCollectionRow(
            title = stringResource(R.string.melodic_library_podcasts),
            count = podcastsCount,
            onClick = onPodcastsClick,
            leading = {
                MelodicCollectionThumb(
                    imageUrl = podcastThumbUrl,
                    fallbackIcon = Icons.Rounded.Mic,
                    isCircle = false,
                )
            },
        )

        // 5. Archivos locales (solo si hay música local en el dispositivo)
        if (localFilesCount > 0) {
            MelodicCollectionRow(
                title = stringResource(R.string.melodic_library_local_files),
                count = localFilesCount,
                onClick = onLocalFilesClick,
                leading = {
                    MelodicCollectionThumb(
                        imageUrl = null,
                        fallbackIcon = Icons.Outlined.Folder,
                        isCircle = false,
                    )
                },
            )
        }

        // 6. Servidor de música (Subsonic / OpenSubsonic)
        if (showMusicServer) {
            MelodicCollectionRow(
                title = stringResource(R.string.melodic_server_title),
                count = null,
                onClick = onMusicServerClick,
                leading = {
                    MelodicCollectionThumb(
                        imageUrl = null,
                        fallbackIcon = Icons.Rounded.Dns,
                        isCircle = false,
                    )
                },
            )
        }

        // 7. SMB (Carpeta compartida en red local)
        if (showSmb) {
            MelodicCollectionRow(
                title = stringResource(R.string.smb),
                count = null,
                onClick = onSmbClick,
                leading = {
                    MelodicCollectionThumb(
                        imageUrl = null,
                        fallbackIcon = Icons.Rounded.Storage,
                        isCircle = false,
                    )
                },
            )
        }

        // 8. WebDAV
        if (showWebDav) {
            MelodicCollectionRow(
                title = stringResource(R.string.webdav),
                count = null,
                onClick = onWebDavClick,
                leading = {
                    MelodicCollectionThumb(
                        imageUrl = null,
                        fallbackIcon = Icons.Rounded.Cloud,
                        isCircle = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun MelodicCollectionThumb(
    imageUrl: String?,
    fallbackIcon: ImageVector,
    isCircle: Boolean,
) {
    val shape = if (isCircle) CircleShape else RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(shape)
            .background(MelodicLibrarySurface)
            .border(0.5.dp, MelodicLibraryBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun MelodicCollectionRow(
    title: String,
    count: Int?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                color = MelodicLibrarySecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MelodicLibraryFollowedArtistsSection(
    artists: List<ShelfItem>,
    signedIn: Boolean,
    onArtistClick: (ShelfItem) -> Unit,
    onArtistLongPress: (ShelfItem) -> Unit,
    onSeeAllClick: () -> Unit,
    onSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_library_followed_artists),
                color = Color.White,
                fontSize = MelodicScale.sectionTitleSize,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            MelodicSectionMorePill(
                label = stringResource(R.string.melodic_library_see_all),
                onClick = onSeeAllClick,
            )
        }
        Spacer(Modifier.height(14.dp))
        if (artists.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(
                    items = artists,
                    key = { artist -> "melodic_artist_${artist.browseId ?: artist.title}" },
                ) { artist ->
                    MelodicFollowedArtistItem(
                        artist = artist,
                        onClick = { onArtistClick(artist) },
                        onLongPress = { onArtistLongPress(artist) },
                    )
                }
            }
        } else if (!signedIn) {
            MessageState(
                message = stringResource(R.string.library_sign_in_description),
                actionLabel = stringResource(R.string.sign_in),
                onAction = onSignIn,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicFollowedArtistItem(
    artist: ShelfItem,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val cardToken = remember { Any() }
    val openArtist = rememberCoverTap(artist.browseId, cardToken, onClick)
    Column(
        modifier = Modifier
            .width(96.dp)
            .combinedClickable(
                onClick = openArtist,
                onLongClick = onLongPress,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(90.dp)
                .border(1.5.dp, MelodicLibraryCrimsonBorder, CircleShape)
                .padding(2.dp)
                .clip(CircleShape)
                .coverSharedElement(artist.browseId, CircleShape, cardToken)
                .background(MelodicLibrarySurface),
            contentAlignment = Alignment.Center,
        ) {
            if (!artist.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artist.thumbnailUrl,
                    contentDescription = artist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = artist.title,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.title,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MelodicLibraryReplaySection(
    isReplay26Active: Boolean,
    replay26Year: Int,
    cards: List<ReplayHeroCard>,
    onOpenReplay26: () -> Unit,
    onOpenReplayCard: (ReplayStoryPage) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isReplay26Active) {
            item(key = "melodic_replay_26_featured") {
                MelodicReplayYearFeaturedCard(
                    year = replay26Year,
                    onClick = onOpenReplay26,
                )
            }
        }
        items(
            items = cards,
            key = { card -> "melodic_replay_stat_${card.label}" },
        ) { card ->
            MelodicReplayStatCard(
                card = card,
                onClick = { onOpenReplayCard(card.page) },
            )
        }
    }
}

@Composable
private fun MelodicReplayYearFeaturedCard(
    year: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val shortYear = (year % 100).toString().padStart(2, '0')
    val cardColor = Color(0xFFD96B1C)
    val isLight = cardColor.luminance() > 0.5f
    val contentColor = if (isLight) Color(0xFF141414) else Color.White
    val secondaryColor = if (isLight) Color(0xFF141414).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.90f)
    val badgeBg = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)
    val buttonBg = if (isLight) Color(0xFF141414) else Color.White
    val buttonContent = if (isLight) Color.White else Color(0xFF141414)

    Column(
        modifier = Modifier
            .width(292.dp)
            .height(176.dp)
            .clip(shape)
            .background(cardColor)
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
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
                    text = stringResource(R.string.melodic_replay_badge, shortYear),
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
        Column {
            Text(
                text = stringResource(R.string.melodic_replay_year_title, year),
                color = contentColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.melodic_replay_year_subtitle),
                color = secondaryColor,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(buttonBg)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        ) {
            Text(
                text = stringResource(R.string.melodic_replay_discover),
                color = buttonContent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val MelodicMinutesCuratedPalette = listOf(
    Color(0xFF353275), // Índigo profundo
    Color(0xFF1D634A), // Verde esmeralda oscuro
    Color(0xFF1E4F6B), // Azul petróleo
    Color(0xFF702442), // Borgoña / vino oscuro
    Color(0xFF522C6E), // Ciruela profundo
)

@Composable
private fun MelodicReplayStatCard(
    card: ReplayHeroCard,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val baseSurface = Color(0xFF28282E)

    val targetColor = if (!card.artworkUrl.isNullOrBlank()) {
        val palette = rememberArtworkPalette(
            imageUrl = card.artworkUrl,
            dark = true,
            artPx = CARD_ART_PX,
        )
        lerp(baseSurface, palette.accent, 0.58f)
    } else {
        val slot = remember {
            val dayOfYear = java.time.LocalDate.now().dayOfYear
            (dayOfYear / 7) % MelodicMinutesCuratedPalette.size
        }
        MelodicMinutesCuratedPalette[slot]
    }

    val solidColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 420),
        label = "melodic-replay-card-solid",
    )

    val isLight = solidColor.luminance() > 0.5f
    val contentColor = if (isLight) Color(0xFF141414) else Color.White
    val secondaryColor = if (isLight) Color(0xFF141414).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f)
    val badgeBg = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)

    Column(
        modifier = Modifier
            .width(292.dp)
            .height(176.dp)
            .clip(shape)
            .background(solidColor)
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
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
                    text = card.label.uppercase(java.util.Locale.getDefault()),
                    color = contentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = org.jetbrains.compose.resources.painterResource(SharedRes.drawable.ic_logo),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Column {
            Text(
                text = card.value,
                color = contentColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!card.detail.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = card.detail,
                    color = secondaryColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val MelodicLibSearchIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MelodicLibSearchIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(17f, 17f)
            lineTo(21f, 21f)
            moveTo(19f, 11f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 11f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19f, 11f)
            close()
        }
    }.build()
}

private val MelodicLibPlusCircleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MelodicLibPlusCircleIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 8f)
            lineTo(12f, 16f)
            moveTo(8f, 12f)
            lineTo(16f, 12f)
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
            close()
        }
    }.build()
}

private val MelodicLibHeartFilled: ImageVector by lazy {
    ImageVector.Builder(
        name = "MelodicLibHeartFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M2 8.69444C2 13.0348 7.58942 17.858 10.4107 19.9677C11.3601 20.6776 12.6399 20.6776 13.5893 19.9677C16.4106 17.858 22 13.0348 22 8.69444C22 5.82563 19.8947 3.5 17 3.5C15.5 3.5 14 4 12 6C10 4 8.5 3.5 7 3.5C4.10526 3.5 2 5.82563 2 8.69444Z",
            ),
            fill = SolidColor(Color.White),
        )
    }.build()
}
