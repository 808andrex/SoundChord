package com.music.bitchord.ui.melodic

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.music.bitchord.R
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.PlaylistCovers
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.DownloadState
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.LiquidGlassDialog
import com.music.bitchord.ui.components.LiquidGlassDialogButton
import com.music.bitchord.ui.components.LiquidGlassDialogDivider
import com.music.bitchord.ui.components.SwipeToQueueBox
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.share_album_title
import com.soundchord.features.editorial.data.AlbumRelatedRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private val MelodicAlbumBackground = Color(0xFF0D0D0D)
private val MelodicAlbumPillSurface = Color(0xFF1A1A1D)
private val MelodicAlbumTopButtonSurface = Color(0xFF1F1F23)
private val MelodicAlbumBorder = Color.White.copy(alpha = 0.12f)
private val MelodicAlbumMuted = Color(0xFF9E9EA6)
private val MelodicAlbumDivider = Color.White.copy(alpha = 0.08f)
private val MelodicAlbumCoverShape = RoundedCornerShape(12.dp)
private val MelodicAlbumCardShape = RoundedCornerShape(10.dp)

@Composable
fun MelodicAlbumScreen(
    page: DetailPage,
    currentSong: Song?,
    isPlaying: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    releaseLibrary: Map<String, LibraryState>,
    onBack: () -> Unit,
    onPlay: (List<Song>) -> Unit,
    onPlayPause: () -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onArtistClick: (String, String) -> Unit,
    onLoadReleaseLibrary: (String) -> Unit,
    onToggleReleaseLibrary: ((String) -> Unit)?,
    onDownloadRelease: (List<Song>) -> Unit,
    onDownloadDeleted: () -> Unit,
    onLoadAlbumRelated: (DetailPage) -> Unit,
    onSectionItemClick: (ShelfItem) -> Unit,
    onMoreByArtistSeeAll: (artistId: String, shelf: HomeShelf) -> Unit,
    onMoreOptions: (List<Song>) -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val imageContext = LocalPlatformContext.current
    val activeShuffle by com.music.bitchord.playback.QueueShuffle.enabled.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val firstAlbumSong = (page.songs as? UiState.Success)?.data?.firstOrNull()
    val remoteAlbumCover = com.music.bitchord.ui.components.rememberRemoteArtworkUrl(firstAlbumSong)
    val resolvedThumbnailUrl = page.thumbnailUrl?.takeIf { it.isNotBlank() } ?: remoteAlbumCover
    val artworkPalette = rememberArtworkPalette(resolvedThumbnailUrl, dark = true)
    val albumTopColor = lerp(artworkPalette.background, artworkPalette.accent, 0.48f)
        .copy(alpha = 0.72f)
    val albumMidColor = lerp(albumTopColor, MelodicAlbumBackground, 0.66f)
    val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(page.browseId) {
        onLoadReleaseLibrary(page.browseId)
    }
    LaunchedEffect(page.browseId, (page.songs as? UiState.Success)?.data?.size) {
        if (!page.albumRelated.isLoaded) {
            onLoadAlbumRelated(page)
        }
    }

    val songs = (page.songs as? UiState.Success)?.data.orEmpty()
    val related = page.albumRelated

    val primaryArtistName = remember(page.subtitle, songs) {
        val raw = songs.firstOrNull { it.artist.isNotBlank() }?.artist
            ?: page.subtitle.split("•", "·")
                .map { it.trim() }
                .firstOrNull {
                    it.isNotBlank() &&
                        !(it.length == 4 && it.all(Char::isDigit)) &&
                        !it.equals("album", ignoreCase = true) &&
                        !it.equals("álbum", ignoreCase = true) &&
                        !it.equals("single", ignoreCase = true) &&
                        !it.equals("ep", ignoreCase = true)
                }.orEmpty()
        AlbumRelatedRepository.extractPrimaryArtist(raw).ifBlank { raw }
    }
    val primaryArtistId = remember(songs, related.artistBrowseId) {
        related.artistBrowseId
            ?: songs.firstOrNull { !it.artistId.isNullOrBlank() }?.artistId
            ?: songs.flatMap { it.artists }.firstOrNull { !it.browseId.isNullOrBlank() }?.browseId
    }
    var artistAvatarUrl by remember(page.browseId, primaryArtistName) {
        mutableStateOf(
            related.artistAvatarUrl
                ?: ArtistFacts.validArtistImageFor(primaryArtistName)
        )
    }

    LaunchedEffect(page.browseId, primaryArtistName, primaryArtistId, related.artistAvatarUrl) {
        val cachedAvatar = ArtistFacts.cachedArtistImageFor(primaryArtistName)
        val pageAvatar = related.artistAvatarUrl
        val immediateAvatar = pageAvatar ?: cachedAvatar
        if (!immediateAvatar.isNullOrBlank()) {
            artistAvatarUrl = immediateAvatar
            if (pageAvatar != null) {
                ArtistFacts.rememberArtistImage(primaryArtistName, primaryArtistId, pageAvatar)
            }
            return@LaunchedEffect
        }

        val browseId = primaryArtistId?.takeIf(ArtistFacts::isValidArtistBrowseId)
            ?: ArtistFacts.browseIdFor(primaryArtistName)
                ?.takeIf(ArtistFacts::isValidArtistBrowseId)
            ?: return@LaunchedEffect
        val fetchedAvatar = withTimeoutOrNull(4_000L) {
            YtMusicRepository.artistThumbnail(browseId).getOrNull()
        }?.takeIf { !it.isNullOrBlank() } ?: return@LaunchedEffect
        artistAvatarUrl = fetchedAvatar
        ArtistFacts.rememberArtistImage(primaryArtistName, browseId, fetchedAvatar)
    }

    val releaseYear = remember(page.subtitle) {
        page.subtitle.split("•", "·")
            .map { it.trim() }
            .lastOrNull { it.length == 4 && it.all(Char::isDigit) }
    }
    val isAlbumExplicit = remember(songs) {
        songs.any { it.isExplicit == true }
    }

    // Library & Download states
    val releaseLibraryIds = remember(page.browseId, page.library?.playlistId, songs) {
        buildSet {
            add(page.browseId)
            add(PlaylistCovers.normalizePlaylistId(page.browseId))
            page.library?.playlistId?.let { id ->
                add(id)
                add(PlaylistCovers.normalizePlaylistId(id))
            }
            songs.mapNotNullTo(this) { it.albumId }
            songs.mapNotNullTo(this) { song ->
                song.albumId?.let { id -> PlaylistCovers.normalizePlaylistId(id) }
            }
        }.filterTo(linkedSetOf()) { it.isNotBlank() }
    }
    val isInLibrary = page.library?.saved == true ||
        releaseLibraryIds.any { releaseLibrary[it]?.saved == true }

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
    val isDownloading = page.browseId in activeCollectionDownloads ||
        collectionRecordId in activeCollectionDownloads ||
        collectionDownloadStates.any { it is DownloadState.Queued || it is DownloadState.Running }
    val downloadProgress = if (requestedIds.isEmpty()) null else {
        requestedIds.sumOf { id ->
            when (val state = downloadActive[id]) {
                is DownloadState.Running -> state.fraction.toDouble()
                else -> if (id in downloadedSongs) 1.0 else 0.0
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

    val isDownloadedLocalPage = Downloads.recordIdOf(page.browseId) != null ||
        LocalGroups.folderOf(page.browseId) == "local:downloads"
    val isLocalMusicReleasePage = LocalGroups.folderOf(page.browseId) == "local:all" ||
        OfflinePlaylists.isOfflinePlaylist(page.browseId)
    val isDeviceReleasePage = isDownloadedLocalPage || isLocalMusicReleasePage
    val canRemoveFromLibrary = isInLibrary && !isDeviceReleasePage && onToggleReleaseLibrary != null

    var showDownloadRemovalDialog by remember(page.browseId) { mutableStateOf(false) }
    var showShareSheet by remember(page.browseId) { mutableStateOf(false) }
    var deletingDownload by remember(page.browseId) { mutableStateOf(false) }

    val deleteReleaseDownload: (Boolean) -> Unit = { removeFromLibrary ->
        if (!deletingDownload) {
            deletingDownload = true
            scope.launch {
                val collectionAliases = buildSet {
                    add(page.browseId)
                    add(collectionRecordId)
                    add(PlaylistCovers.normalizePlaylistId(page.browseId))
                    page.library?.playlistId?.let { id ->
                        add(id)
                        add(PlaylistCovers.normalizePlaylistId(id))
                    }
                }
                val normalizedCollectionAliases = collectionAliases.mapTo(HashSet()) {
                    PlaylistCovers.normalizePlaylistId(it)
                }
                val collectionIds = collectionAliases + downloadedCollections.keys.filter { id ->
                    PlaylistCovers.normalizePlaylistId(id) in normalizedCollectionAliases
                }
                Downloads.deleteCollectionsAndTracks(
                    context = context,
                    collectionIds = collectionIds,
                    videoIds = songs.map { it.videoId },
                    localUris = songs.mapNotNull { it.localUri },
                )
                if (removeFromLibrary) onToggleReleaseLibrary?.invoke(page.browseId)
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
                        if (!canRemoveFromLibrary) {
                            R.string.delete_album_download_only_message
                        } else {
                            R.string.delete_album_download_message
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

    val isSubsonicRelease = page.browseId.startsWith(com.music.bitchord.data.subsonic.Subsonic.PREFIX)
    val canShare = page.browseId.isNotBlank() && !page.browseId.startsWith("local:") && !isSubsonicRelease
    val albumShareUrl = "https://music.youtube.com/browse/${page.browseId}"
    val onShare: () -> Unit = { showShareSheet = true }

    if (showShareSheet && canShare) {
        com.music.bitchord.ui.melodic.MelodicShareLinkSheet(
            title = org.jetbrains.compose.resources.stringResource(SharedRes.string.share_album_title),
            url = albumShareUrl,
            onShareApp = {
                showShareSheet = false
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, albumShareUrl)
                }
                context.startActivity(Intent.createChooser(sendIntent, page.title))
            },
            onCopyLink = { showShareSheet = false },
            onDismiss = { showShareSheet = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MelodicAlbumBackground),
    ) {
        AnimatedVisibility(
            visible = page.songs is UiState.Success,
            modifier = Modifier.fillMaxSize(),
            enter = if (reduceAnimation) EnterTransition.None else fadeIn(animationSpec = tween(200)),
            exit = if (reduceAnimation) ExitTransition.None else fadeOut(animationSpec = tween(100)),
        ) {
            LazyColumn(
                state = listState,
                overscrollEffect = null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 0.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp,
                ),
            ) {
                // Keep the artwork gradient inside one scrollable header item so it leaves with the header.
                item(key = "album-header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to albumTopColor,
                                        0.42f to albumTopColor,
                                        0.72f to albumMidColor,
                                        0.94f to MelodicAlbumBackground,
                                        1f to MelodicAlbumBackground,
                                    ),
                                ),
                            ),
                    ) {
                        Column(Modifier.padding(top = statusBarInset)) {
                    // 1. Centered album artwork (below top bar)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 60.dp, bottom = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(MelodicScale.detailArtworkSize)
                                    .clip(MelodicAlbumCoverShape)
                                    .coverSharedElement(page.browseId, MelodicAlbumCoverShape)
                                    .background(Color(0xFF1C1C20)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!resolvedThumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = resolvedThumbnailUrl,
                                        contentDescription = page.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = MelodicAlbumMuted,
                                        modifier = Modifier.size(64.dp),
                                    )
                                }
                            }
                        }

                    // 2. Title, artist row (avatar + clickable name), and metadata line with Explicit badge
                        val albumLabel = stringResource(R.string.album).replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                        }
                        val trackCountLabel = if (songs.isNotEmpty()) {
                            pluralStringResource(R.plurals.track_count_plural, songs.size, songs.size)
                        } else null
                        val playtimeLabel = songs.albumPlaytime()
                        val countAndDuration = listOfNotNull(trackCountLabel, playtimeLabel)
                            .joinToString(", ")
                            .takeIf { it.isNotBlank() }
                        val metaText = listOfNotNull(
                            albumLabel,
                            releaseYear,
                            countAndDuration,
                        ).joinToString(" • ")

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        ) {
                            Text(
                                text = page.title,
                                color = Color.White,
                                fontSize = MelodicScale.detailTitleSize,
                                fontWeight = FontWeight.Bold,
                                lineHeight = MelodicScale.detailTitleLineHeight,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (primaryArtistName.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = primaryArtistId != null) {
                                            primaryArtistId?.let { id -> onArtistClick(id, primaryArtistName) }
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF242428)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!artistAvatarUrl.isNullOrBlank()) {
                                            val avatarRequest = remember(artistAvatarUrl) {
                                                ImageRequest.Builder(imageContext)
                                                    .data(artistAvatarUrl)
                                                    .size(96)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = avatarRequest,
                                                contentDescription = primaryArtistName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = MelodicAlbumMuted,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = primaryArtistName,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (metaText.isNotBlank() || isAlbumExplicit) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (isAlbumExplicit && metaText.isNotBlank()) "$metaText •" else metaText,
                                        color = MelodicAlbumMuted,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isAlbumExplicit) {
                                        MelodicExplicitBadge()
                                    }
                                }
                            }
                        }

                    // 3. Action bar: Save, Download and Share on the left; Shuffle and Play on the right.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onToggleReleaseLibrary != null && !isDeviceReleasePage && !isSubsonicRelease) {
                                    Box(
                                        modifier = Modifier.size(MelodicScale.actionTouchTarget)
                                            .clickable { onToggleReleaseLibrary(page.browseId) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isInLibrary) MelodicMenuIcons.HeartFilled else MelodicMenuIcons.HeartOutline,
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
                                    onClick = {
                                        when {
                                            isDownloaded -> showDownloadRemovalDialog = true
                                            songs.isNotEmpty() -> onDownloadRelease(songs)
                                        }
                                    },
                                    modifier = Modifier.size(MelodicScale.actionTouchTarget),
                                )
                                if (canShare) {
                                    Box(
                                        modifier = Modifier.size(MelodicScale.actionTouchTarget).clickable(onClick = onShare),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MelodicMenuIcons.Share,
                                            contentDescription = stringResource(R.string.share),
                                            tint = Color.White,
                                            modifier = Modifier.size(MelodicScale.actionIconSize),
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {

                                // Shuffle without a surface or outline.
                                Box(
                                    modifier = Modifier
                                        .size(MelodicScale.actionTouchTarget)
                                        .clickable(enabled = songs.isNotEmpty()) { onShuffle(songs) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MelodicMenuIcons.Shuffle,
                                        contentDescription = stringResource(R.string.shuffle),
                                        tint = if (activeShuffle) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.size(MelodicScale.actionIconSize),
                                    )
                                }

                                // Solid brand-red Play/Pause circle, including for the active album.
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable(enabled = songs.isNotEmpty()) {
                                            val currentTrackIsFromAlbum = currentSong?.videoId?.let { currentId ->
                                                songs.any { it.videoId == currentId }
                                            } == true
                                            if (currentTrackIsFromAlbum) onPlayPause() else onPlay(songs)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (
                                            isPlaying && currentSong?.videoId?.let { id -> songs.any { it.videoId == id } } == true
                                        ) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying && currentSong?.videoId?.let { id -> songs.any { it.videoId == id } } == true) {
                                                R.string.pause
                                            } else R.string.play,
                                        ),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(MelodicScale.actionIconSize),
                                    )
                                }
                            }
                        }
                        }
                    }
                }

                // 4. Numbered Tracklist
                itemsIndexed(
                    items = songs,
                    key = { idx, song -> "melodic-album-track-$idx-${song.videoId}" },
                ) { index, song ->
                    val isCurrent = song.videoId == currentSong?.videoId
                    SwipeToQueueBox(
                        onSwipeToQueue = {},
                        song = song,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(Modifier.fillMaxWidth().background(MelodicAlbumBackground)) {
                            MelodicAlbumTrackRow(
                                trackNumber = index + 1,
                                song = song,
                                isCurrent = isCurrent,
                                onClick = { onSongClick(songs, index) },
                                onMoreClick = { onSongLongPress(song) },
                                downloadState = downloadActive,
                                downloadedSongs = downloadedSongs,
                            )
                        }
                    }
                    if (index < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MelodicAlbumDivider,
                        )
                    }
                }

                // 5a. "More by [Artist]" horizontal carousel
                if (related.moreByArtist.isNotEmpty()) {
                    item(key = "melodic-album-more-by-artist") {
                        val sectionTitle = if (primaryArtistName.isNotBlank()) {
                            stringResource(R.string.more_by_artist, primaryArtistName)
                        } else {
                            stringResource(R.string.more_by_artist_generic)
                        }
                        val canSeeAll = !related.moreByArtistBrowseId.isNullOrBlank() && !primaryArtistId.isNullOrBlank()
                        Column(modifier = Modifier.padding(top = 28.dp)) {
                            MelodicAlbumSectionHeader(
                                title = sectionTitle,
                                actionLabel = if (canSeeAll) stringResource(R.string.see_all) else null,
                                onActionClick = {
                                    val artistId = primaryArtistId ?: return@MelodicAlbumSectionHeader
                                    val moreBrowseId = related.moreByArtistBrowseId ?: return@MelodicAlbumSectionHeader
                                    onMoreByArtistSeeAll(
                                        artistId,
                                        HomeShelf(
                                            title = sectionTitle,
                                            items = related.moreByArtist,
                                            moreBrowseId = moreBrowseId,
                                            moreParams = related.moreByArtistParams,
                                            layout = ShelfLayout.CARDS,
                                        ),
                                    )
                                },
                            )
                            val rowState = rememberLazyListState()
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState),
                            ) {
                                itemsIndexed(
                                    items = related.moreByArtist,
                                    key = { idx, item -> "melodic-more-$idx-${item.browseId ?: item.title}" },
                                ) { _, item ->
                                    MelodicAlbumReleaseCard(
                                        item = item,
                                        onClick = { onSectionItemClick(item) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 5b. "Similar artists" horizontal carousel
                if (related.similarArtists.isNotEmpty()) {
                    item(key = "melodic-album-similar-artists") {
                        Column(modifier = Modifier.padding(top = 28.dp)) {
                            MelodicAlbumSectionHeader(
                                title = stringResource(R.string.similar_artists),
                                actionLabel = null,
                                onActionClick = {},
                            )
                            val rowState = rememberLazyListState()
                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState),
                            ) {
                                itemsIndexed(
                                    items = related.similarArtists,
                                    key = { idx, item -> "melodic-similar-artist-$idx-${item.browseId ?: item.title}" },
                                ) { _, item ->
                                    MelodicSimilarArtistCard(
                                        item = item,
                                        onClick = {
                                            val artistId = item.browseId
                                            if (!artistId.isNullOrBlank()) {
                                                onArtistClick(artistId, item.title)
                                            } else {
                                                onSectionItemClick(item)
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

        when (val loadState = page.songs) {
            UiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MelodicAlbumBackground),
                contentAlignment = Alignment.Center,
            ) {
                ThreeDotsLoadingIndicator()
            }
            is UiState.Error -> {
                val offlineMode by com.music.bitchord.data.Http.offlineModeState.collectAsStateWithLifecycle()
                val hasNetwork by com.music.bitchord.data.Http.hasNetworkState.collectAsStateWithLifecycle()
                if (offlineMode || !hasNetwork || loadState.message == "Offline mode is enabled") {
                    com.music.bitchord.ui.components.OfflineStateView(
                        onRetry = onRetry,
                        fillScreen = true,
                        modifier = Modifier.background(MelodicAlbumBackground),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MelodicAlbumBackground)
                            .padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = loadState.message,
                                color = MelodicAlbumMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.retry),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MelodicAlbumPillSurface)
                                    .border(0.8.dp, MelodicAlbumBorder, CircleShape)
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 18.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
            is UiState.Success -> Unit
        }

        // Top Bar: Back on left; More (three vertical dots) on right.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MelodicTopCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack,
            )

            MelodicTopCircleButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more),
                onClick = { onMoreOptions(songs) },
            )
        }
    }
}

@Composable
private fun MelodicTopCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MelodicAlbumTopButtonSurface.copy(alpha = 0.86f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun MelodicAlbumTrackRow(
    trackNumber: Int,
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    downloadState: Map<String, DownloadState>,
    downloadedSongs: Map<String, String>,
) {
    val subtitleText = remember(song.artist) { song.artist }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick,
            )
            .padding(start = 20.dp, end = 8.dp, top = MelodicScale.numberedTrackRowVerticalPadding, bottom = MelodicScale.numberedTrackRowVerticalPadding)
            .heightIn(min = MelodicScale.numberedTrackRowMinHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = trackNumber.toString(),
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MelodicAlbumMuted,
            fontSize = 14.sp,
            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.width(MelodicScale.trackNumberColumnWidth),
        )

        Column(
            modifier = Modifier.weight(1f),
        ) {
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
            if (subtitleText.isNotBlank() || song.isExplicit == true || downloadStatus != MelodicDownloadStatus.NONE) {
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    MelodicTrackDownloadBadge(song.videoId, downloadState, downloadedSongs)
                    if (song.isExplicit == true) {
                        MelodicExplicitBadge()
                    }
                    if (subtitleText.isNotBlank()) {
                        Text(
                            text = subtitleText,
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

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onMoreClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more),
                tint = MelodicAlbumMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MelodicAlbumSectionHeader(
    title: String,
    actionLabel: String?,
    onActionClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = MelodicScale.sectionTitleSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                color = MelodicAlbumMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .height(MelodicScale.secondaryPillHeight)
                    .clip(CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp),
            )
        }
    }
}

@Composable
private fun MelodicAlbumReleaseCard(
    item: ShelfItem,
    onClick: () -> Unit,
) {
    val year = remember(item.subtitle, item.title) {
        Regex("\\b(19|20)\\d{2}\\b").find(item.subtitle)?.value
            ?: item.subtitle.takeIf { it.isNotBlank() }
    }
    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(148.dp)
                .clip(MelodicAlbumCardShape)
                .background(Color(0xFF1C1C20)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = MelodicScale.cardTitleSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        if (!year.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = year,
                color = MelodicAlbumMuted,
                fontSize = MelodicScale.cardSubtitleSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun MelodicSimilarArtistCard(
    item: ShelfItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(Color(0xFF1C1C20)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = MelodicScale.cardTitleSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun List<Song>.albumPlaytime(): String? {
    val minutes = sumOf { it.durationMillis() } / 60_000
    return when {
        minutes <= 0 -> null
        minutes < 60 -> stringResource(R.string.minutes_short, minutes.toInt())
        else -> stringResource(R.string.hours_minutes_short, (minutes / 60).toInt(), (minutes % 60).toInt())
    }
}
