package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.LibraryRecentsStore
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.coverSharedElement
import com.music.bitchord.ui.components.rememberCoverTap
import com.music.bitchord.ui.components.rememberRemoteArtworkUrl
import com.music.bitchord.ui.screens.pinnedFirst

const val MELODIC_DOWNLOADS_SHELF = "melodic:downloads"
const val MELODIC_LOCAL_FILES_SHELF = "melodic:local_files"
const val MELODIC_SMB_SHELF = "melodic:smb"
const val MELODIC_WEBDAV_SHELF = "melodic:webdav"

enum class MelodicCollectionFilter {
    ALL,
    ALBUMS,
    PLAYLISTS,
    ARTISTS,
    SONGS,
    BY_YOU,
    FROM_SPOTIFY,
    FROM_YOUTUBE_MUSIC,
    FROM_SOUNDCHORD,
    FROM_APPLE_MUSIC,
}

private enum class MelodicGridSortMode {
    RECENTLY_PLAYED,
    RECENT,
    DEFAULT,
    TITLE_ASC,
    TITLE_DESC,
}

private val MelodicGridBackground = Color(0xFF0D0D0D)
private val MelodicGridSurface = Color(0xFF1C1C1F)
private val MelodicGridBorder = Color.White.copy(alpha = 0.08f)
private val MelodicGridSecondary = Color.White.copy(alpha = 0.65f)
private val MelodicGridCrimsonBorder = Color(0xFFD9385A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicLibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    downloadedReleaseIds: Set<String>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: (() -> Unit)? = null,
    itemCategories: Map<String, MelodicCollectionFilter> = emptyMap(),
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    sortSectionKeyOverride: String? = null,
    remoteArtworkSongs: Map<String, Song> = emptyMap(),
) {
    val pinnedPlaylists by AppSettings.pinnedPlaylists.collectAsStateWithLifecycle()
    val recentTimestamps by LibraryRecentsStore.timestamps.collectAsStateWithLifecycle(initialValue = emptyMap())
    val playlistLastPlayed by AppSettings.playlistLastPlayed.collectAsStateWithLifecycle()
    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()

    val isPlaylistsShelf = shelf.title == YtMusicRepository.PLAYLISTS_SHELF
    val isDownloadsShelf = shelf.title == MELODIC_DOWNLOADS_SHELF
    val isLocalFilesShelf = shelf.title == MELODIC_LOCAL_FILES_SHELF
    val isSmbShelf = shelf.title == MELODIC_SMB_SHELF
    val isWebDavShelf = shelf.title == MELODIC_WEBDAV_SHELF
    val isArtistsGrid = shelf.title == YtMusicRepository.ARTISTS_SHELF

    val sortSectionKey = sortSectionKeyOverride ?: when (shelf.title) {
        YtMusicRepository.PLAYLISTS_SHELF -> "sort_order_playlists"
        YtMusicRepository.ALBUMS_SHELF -> "sort_order_albums"
        MELODIC_DOWNLOADS_SHELF -> "sort_order_downloads"
        YtMusicRepository.PODCASTS_SHELF -> "sort_order_podcasts"
        MELODIC_LOCAL_FILES_SHELF -> "sort_order_local_files"
        MELODIC_SMB_SHELF -> "sort_order_smb"
        MELODIC_WEBDAV_SHELF -> "sort_order_webdav"
        YtMusicRepository.ARTISTS_SHELF -> "sort_order_followed_artists"
        else -> "sort_order_${shelf.title.trim().lowercase()}"
    }
    val defaultSortMode = MelodicGridSortMode.RECENT

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isListView by rememberSaveable(shelf.title) {
        mutableStateOf(isLocalFilesShelf || isSmbShelf || isWebDavShelf)
    }
    var sortSheetOpen by rememberSaveable { mutableStateOf(false) }
    var activeFilter by rememberSaveable(shelf.title) { mutableStateOf(MelodicCollectionFilter.ALL) }
    var sortMode by remember(sortSectionKey) {
        val savedName = AppSettings.getMelodicSectionSort(sortSectionKey, defaultSortMode.name)
        val initial = MelodicGridSortMode.entries.firstOrNull { it.name == savedName } ?: defaultSortMode
        mutableStateOf(initial)
    }

    val displayTitle = when (shelf.title) {
        YtMusicRepository.PLAYLISTS_SHELF -> stringResource(R.string.melodic_library_playlists)
        YtMusicRepository.ARTISTS_SHELF -> stringResource(R.string.melodic_library_followed_artists)
        YtMusicRepository.ALBUMS_SHELF -> stringResource(R.string.library_category_albums)
        YtMusicRepository.PODCASTS_SHELF -> stringResource(R.string.melodic_library_podcasts)
        MELODIC_DOWNLOADS_SHELF -> stringResource(R.string.melodic_library_downloaded_music)
        MELODIC_LOCAL_FILES_SHELF -> stringResource(R.string.melodic_library_local_files)
        MELODIC_SMB_SHELF -> stringResource(R.string.smb)
        MELODIC_WEBDAV_SHELF -> stringResource(R.string.webdav)
        else -> shelf.title
    }

    val availableFilters = remember(shelf.items, itemCategories) {
        if (itemCategories.isEmpty() || shelf.items.isEmpty()) {
            emptyList()
        } else {
            val present = shelf.items.mapNotNullTo(HashSet()) { item ->
                itemCategories[item.browseId ?: item.videoId ?: "${item.title}_${item.subtitle}"]
            }
            buildList {
                add(MelodicCollectionFilter.ALL)
                if (MelodicCollectionFilter.ALBUMS in present) add(MelodicCollectionFilter.ALBUMS)
                if (MelodicCollectionFilter.PLAYLISTS in present) add(MelodicCollectionFilter.PLAYLISTS)
                if (MelodicCollectionFilter.ARTISTS in present) add(MelodicCollectionFilter.ARTISTS)
                if (MelodicCollectionFilter.SONGS in present) add(MelodicCollectionFilter.SONGS)
                if (MelodicCollectionFilter.BY_YOU in present) add(MelodicCollectionFilter.BY_YOU)
                if (MelodicCollectionFilter.FROM_SPOTIFY in present) add(MelodicCollectionFilter.FROM_SPOTIFY)
                if (MelodicCollectionFilter.FROM_YOUTUBE_MUSIC in present) add(MelodicCollectionFilter.FROM_YOUTUBE_MUSIC)
                if (MelodicCollectionFilter.FROM_SOUNDCHORD in present) add(MelodicCollectionFilter.FROM_SOUNDCHORD)
                if (MelodicCollectionFilter.FROM_APPLE_MUSIC in present) add(MelodicCollectionFilter.FROM_APPLE_MUSIC)
            }
        }
    }

    val effectiveFilter = if (activeFilter in availableFilters) activeFilter else MelodicCollectionFilter.ALL

    val sortOptions = when {
        isPlaylistsShelf -> listOf(
            MelodicSortOption(MelodicGridSortMode.RECENTLY_PLAYED, stringResource(R.string.melodic_sort_recently_played)),
            MelodicSortOption(MelodicGridSortMode.RECENT, stringResource(R.string.melodic_sort_recently_added)),
            MelodicSortOption(MelodicGridSortMode.DEFAULT, stringResource(R.string.sort_default)),
            MelodicSortOption(MelodicGridSortMode.TITLE_ASC, stringResource(R.string.sort_title_ascending)),
            MelodicSortOption(MelodicGridSortMode.TITLE_DESC, stringResource(R.string.sort_title_descending)),
        )
        isDownloadsShelf -> listOf(
            MelodicSortOption(MelodicGridSortMode.RECENT, stringResource(R.string.melodic_sort_recently_downloaded)),
            MelodicSortOption(MelodicGridSortMode.TITLE_ASC, stringResource(R.string.sort_title_ascending)),
            MelodicSortOption(MelodicGridSortMode.TITLE_DESC, stringResource(R.string.sort_title_descending)),
        )
        isArtistsGrid -> listOf(
            MelodicSortOption(MelodicGridSortMode.RECENT, stringResource(R.string.melodic_sort_recently_added)),
            MelodicSortOption(MelodicGridSortMode.TITLE_ASC, stringResource(R.string.sort_title_ascending)),
            MelodicSortOption(MelodicGridSortMode.TITLE_DESC, stringResource(R.string.sort_title_descending)),
        )
        else -> listOf(
            MelodicSortOption(MelodicGridSortMode.RECENT, stringResource(R.string.sort_date_added_toggle)),
            MelodicSortOption(MelodicGridSortMode.TITLE_ASC, stringResource(R.string.sort_title_ascending)),
            MelodicSortOption(MelodicGridSortMode.TITLE_DESC, stringResource(R.string.sort_title_descending)),
        )
    }

    val sortedItems = remember(shelf, pinnedPlaylists, recentTimestamps, playlistLastPlayed, sortMode, searchQuery, effectiveFilter, itemCategories) {
        val base = shelf.pinnedFirst(pinnedPlaylists).items
            .distinctBy { it.browseId ?: it.videoId ?: "${it.title}_${it.subtitle}" }
            .let { items ->
                if (effectiveFilter == MelodicCollectionFilter.ALL || itemCategories.isEmpty()) {
                    items
                } else {
                    items.filter { item ->
                        itemCategories[item.browseId ?: item.videoId ?: "${item.title}_${item.subtitle}"] == effectiveFilter
                    }
                }
            }
        val sorted = when (sortMode) {
            MelodicGridSortMode.RECENTLY_PLAYED -> base.sortedByDescending { item ->
                AppSettings.lastPlayedAt(playlistLastPlayed, item.browseId)
            }
            MelodicGridSortMode.DEFAULT -> base
            MelodicGridSortMode.RECENT -> if (recentTimestamps.isEmpty()) {
                base
            } else {
                base.sortedByDescending { item ->
                    LibraryRecentsStore.timestampFor(recentTimestamps, item.browseId, item.title)
                }
            }
            MelodicGridSortMode.TITLE_ASC -> base.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            MelodicGridSortMode.TITLE_DESC -> base.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    val latestOnItemClick by rememberUpdatedState(onItemClick)
    val latestOnItemLongPress by rememberUpdatedState(onItemLongPress)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MelodicGridBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        MelodicGridTopBar(
            title = displayTitle,
            searchOpen = searchOpen,
            searchQuery = searchQuery,
            isListView = isListView,
            onBack = onBack,
            onToggleSearch = {
                searchOpen = !searchOpen
                if (!searchOpen) searchQuery = ""
            },
            onSearchQueryChange = { searchQuery = it },
            onNewPlaylist = onNewPlaylist,
            onCycleSort = { sortSheetOpen = true },
            onToggleViewMode = { isListView = !isListView },
        )

        if (availableFilters.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems(
                    items = availableFilters,
                    key = { it.name },
                ) { filter ->
                    val selected = effectiveFilter == filter
                    val label = when (filter) {
                        MelodicCollectionFilter.ALL -> stringResource(R.string.melodic_filter_all)
                        MelodicCollectionFilter.ALBUMS -> stringResource(R.string.library_category_albums)
                        MelodicCollectionFilter.PLAYLISTS -> stringResource(R.string.melodic_library_playlists)
                        MelodicCollectionFilter.ARTISTS -> stringResource(R.string.library_category_artists)
                        MelodicCollectionFilter.SONGS -> stringResource(R.string.library_category_songs)
                        MelodicCollectionFilter.BY_YOU -> stringResource(R.string.melodic_filter_by_you)
                        MelodicCollectionFilter.FROM_SPOTIFY -> stringResource(R.string.melodic_filter_spotify)
                        MelodicCollectionFilter.FROM_YOUTUBE_MUSIC -> stringResource(R.string.melodic_filter_youtube_music)
                        MelodicCollectionFilter.FROM_SOUNDCHORD -> stringResource(R.string.melodic_filter_soundchord)
                        MelodicCollectionFilter.FROM_APPLE_MUSIC -> stringResource(R.string.melodic_filter_apple_music)
                    }
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else MelodicGridSurface)
                            .then(
                                if (selected) Modifier
                                else Modifier.border(0.8.dp, MelodicGridBorder, CircleShape),
                            )
                            .clickable { activeFilter = filter }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MelodicGridBackground else Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        PullToRefresh(
            refreshing = refreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                isLoading && sortedItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThreeDotsLoadingIndicator(color = Color.White)
                    }
                }
                sortedItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                        contentAlignment = Alignment.Center,
                    ) {
                        MessageState(message = stringResource(R.string.library_category_empty))
                    }
                }
                else -> {
                    val columns = when {
                        isListView -> 1
                        isArtistsGrid -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(if (isArtistsGrid && !isListView) 16.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = sortedItems,
                            key = { item -> item.browseId ?: item.videoId ?: "${item.title}_${item.subtitle}" },
                        ) { item ->
                            val onClick = remember(item) { { latestOnItemClick(item) } }
                            val onLongPress = remember(item) { { latestOnItemLongPress(item) } }
                            val isDownloaded = remember(item, downloadedReleaseIds, savedDownloads) {
                                val browseId = item.browseId
                                (browseId != null && (browseId in downloadedReleaseIds || Downloads.recordIdOf(browseId) != null)) ||
                                    (item.videoId != null && item.videoId in savedDownloads)
                            }
                            val artworkUrl = rememberShelfItemArtUrl(item, remoteArtworkSongs)
                            when {
                                isArtistsGrid && !isListView -> MelodicGridArtistCard(
                                    item = item,
                                    artworkUrl = artworkUrl,
                                    onClick = onClick,
                                    onLongPress = onLongPress,
                                )
                                isListView -> MelodicGridListRow(
                                    item = item,
                                    isArtist = isArtistsGrid,
                                    isDownloaded = isDownloaded,
                                    artworkUrl = artworkUrl,
                                    onClick = onClick,
                                    onLongPress = onLongPress,
                                )
                                else -> MelodicGridMediaCard(
                                    item = item,
                                    isDownloaded = isDownloaded,
                                    artworkUrl = artworkUrl,
                                    onClick = onClick,
                                    onLongPress = onLongPress,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (sortSheetOpen) {
        MelodicSortBottomSheet(
            title = stringResource(R.string.sort_by),
            options = sortOptions,
            selected = sortMode,
            onSelect = { selectedMode ->
                sortMode = selectedMode
                AppSettings.setMelodicSectionSort(sortSectionKey, selectedMode.name)
            },
            onDismiss = { sortSheetOpen = false },
        )
    }
}

@Composable
private fun MelodicGridTopBar(
    title: String,
    searchOpen: Boolean,
    searchQuery: String,
    isListView: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNewPlaylist: (() -> Unit)?,
    onCycleSort: () -> Unit,
    onToggleViewMode: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
            if (onNewPlaylist != null) {
                IconButton(onClick = onNewPlaylist, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = MelodicGridPlusCircleIcon,
                        contentDescription = stringResource(R.string.melodic_library_create_playlist),
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCycleSort, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = null,
                    tint = MelodicGridSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onToggleViewMode, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isListView) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = null,
                    tint = MelodicGridSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = searchOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MelodicGridSurface)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MelodicGridSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search),
                            color = MelodicGridSecondary,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MelodicGridSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberShelfItemArtUrl(
    item: ShelfItem,
    remoteArtworkSongs: Map<String, Song>,
): String? {
    val key = item.browseId ?: item.videoId ?: item.title
    val fallbackSong = remoteArtworkSongs[key]
    val remoteResolved = rememberRemoteArtworkUrl(fallbackSong)
    return item.thumbnailUrl?.takeIf { it.isNotBlank() } ?: remoteResolved
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicGridMediaCard(
    item: ShelfItem,
    isDownloaded: Boolean,
    artworkUrl: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val cardToken = remember { Any() }
    val openCard = rememberCoverTap(item.browseId, cardToken, onClick)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = openCard,
                onLongClick = onLongPress,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .coverSharedElement(item.browseId, shape, cardToken)
                .background(MelodicGridSurface)
                .border(0.5.dp, MelodicGridBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(44.dp),
                )
            }
            if (isDownloaded) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC121214)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = MelodicScale.cardTitleSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank() || item.isExplicit) {
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (item.isExplicit) {
                    MelodicExplicitBadge()
                }
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        color = MelodicGridSecondary,
                        fontSize = MelodicScale.cardSubtitleSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicGridArtistCard(
    item: ShelfItem,
    artworkUrl: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val cardToken = remember { Any() }
    val openArtist = rememberCoverTap(item.browseId, cardToken, onClick)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = openArtist,
                onLongClick = onLongPress,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(1.5.dp, MelodicGridCrimsonBorder, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .coverSharedElement(item.browseId, CircleShape, cardToken)
                .background(MelodicGridSurface),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = item.title,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White.copy(alpha = 0.90f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MelodicGridListRow(
    item: ShelfItem,
    isArtist: Boolean,
    isDownloaded: Boolean,
    artworkUrl: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = if (isArtist) CircleShape else RoundedCornerShape(8.dp)
    val cardToken = remember { Any() }
    val openItem = rememberCoverTap(item.browseId, cardToken, onClick)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = openItem,
                onLongClick = onLongPress,
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .then(
                    if (isArtist) {
                        Modifier
                            .border(1.5.dp, MelodicGridCrimsonBorder, CircleShape)
                            .padding(2.dp)
                    } else {
                        Modifier.border(0.5.dp, MelodicGridBorder, shape)
                    },
                )
                .clip(shape)
                .coverSharedElement(item.browseId, shape, cardToken)
                .background(MelodicGridSurface),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = if (isArtist) Icons.Rounded.Person else Icons.Rounded.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank() || item.isExplicit) {
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (item.isExplicit) {
                        MelodicExplicitBadge()
                    }
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            color = MelodicGridSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (isDownloaded) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val MelodicGridPlusCircleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MelodicGridPlusCircleIcon",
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
