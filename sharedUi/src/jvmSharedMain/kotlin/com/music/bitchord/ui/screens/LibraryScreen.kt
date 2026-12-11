package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import com.music.bitchord.ui.components.ShelfRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.components.LIBRARY_GRID_SPACING
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.libraryGrid
import com.music.bitchord.ui.components.librarySkeleton
import com.music.bitchord.ui.components.PinnedGridSkeleton

/**
 * The signed-in library: the saved collections, as shelves of cards.
 *
 * Deliberately only the collections. This page used to end with two runs of
 * track rows — "Liked Music" and "Songs" — which are two overlapping answers
 * to the same question and read as one list that couldn't make up its mind: a
 * track that stopped being liked didn't leave the page, it moved down it, into
 * a section most people had taken for more of the same. Liked Music is a
 * playlist, and it is reached the way every other playlist here is, by opening
 * its card.
 *
 * The liked list is still fetched — it is what the rest of the app reads a
 * track's rating off (see MainViewModel's `likeStatuses`); it just isn't a
 * second place to browse it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    signedIn: Boolean,
    state: UiState<LibraryPage>,
    listState: LazyListState,
    onShelfItemClick: (ShelfItem) -> Unit,
    onShelfItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: (() -> Unit)? = null,
    onImportAppleMusicPlaylist: (() -> Unit)? = null,
    /**
     * A shelf's "Show all" — every shelf's row here stops at five cards (see
     * [LibraryGridShelf]), so this is the only way to reach whatever didn't
     * fit.
     */
    onShowAll: (HomeShelf) -> Unit,
    /**
     * The way in to Replay at the head of the page — the row of Replay cards,
     * their placeholders while the history is read, or nothing at all.
     */
    replay: @Composable () -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    /**
     * The device's folders — downloads, local files, the remote libraries this
     * build supports — drawn as a list under the Replay cards. Built by the
     * app, since which of those exist is the platform's business.
     */
    links: List<LibraryLink>,
    /**
     * The "On device" shelf under that list: the releases kept on this device
     * whole. Left off the page entirely while there are none.
     */
    deviceItems: List<ShelfItem>,
    /**
     * SoundChord-managed saved playlists (e.g. annual Replay ’26) that belong in
     * the main "Playlists" shelf whenever YouTube Music or Google Drive is active.
     */
    savedPlaylistItems: List<ShelfItem> = emptyList(),
    /** The big "Library" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
) {
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val onDevice = stringResource(Res.string.on_device)
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (showTitle) {
                item {
                    Text(
                        text = stringResource(Res.string.library),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
                    )
                }
            }
            item(key = "replay") { replay() }
            if (links.isNotEmpty()) {
                item(key = "links") { LibraryLinkList(links = links, onClick = onShelfItemClick) }
            }
            if (deviceItems.isNotEmpty()) {
                item(key = "shelf:$onDevice") {
                    val onDeviceShelf = HomeShelf(title = onDevice, items = deviceItems)
                    LibraryGridShelf(
                        shelf = onDeviceShelf,
                        onItemClick = onShelfItemClick,
                        onItemLongPress = onShelfItemLongPress,
                        onShowAll = { onShowAll(onDeviceShelf) },
                    )
                }
            }
            if (!signedIn) {
                item(key = "shelf:$PLAYLISTS") {
                    val savedPlaylistsShelf = remember(savedPlaylistItems, pinnedPlaylists) {
                        HomeShelf(
                            title = PLAYLISTS,
                            items = savedPlaylistItems.distinctBy { it.browseId ?: it.title },
                        ).pinnedFirst(pinnedPlaylists)
                    }
                    PlaylistShelf(
                        shelf = savedPlaylistsShelf,
                        onItemClick = onShelfItemClick,
                        onItemLongPress = onShelfItemLongPress,
                        onNewPlaylist = onNewPlaylist,
                        onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                        onImportAppleMusicPlaylist = onImportAppleMusicPlaylist,
                        onShowAll = { onShowAll(savedPlaylistsShelf) },
                        pinnedPlaylists = pinnedPlaylists,
                    )
                }
                item {
                    MessageState(
                        message = stringResource(Res.string.library_sign_in_description),
                        actionLabel = stringResource(Res.string.sign_in),
                        onAction = onSignIn,
                    )
                }
                return@LazyColumn
            }
            when (state) {
                is UiState.Loading -> {
                    if (pinnedPlaylists.isNotEmpty()) {
                        item(key = "pinned_skeleton") { PinnedGridSkeleton(count = pinnedPlaylists.size) }
                    }
                    librarySkeleton()
                }
                is UiState.Error -> item {
                    MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                }
                is UiState.Success -> {
                    // A fresh account has no Playlists shelf at all, and that
                    // is exactly the account most in need of the button that
                    // makes one — so the row is drawn either way, empty but
                    // for the tile that creates the first playlist.
                    val shelves = state.data.shelves
                    if (shelves.none { it.title == PLAYLISTS }) {
                        item(key = "shelf:$PLAYLISTS") {
                            val savedPlaylistsShelf = remember(savedPlaylistItems, pinnedPlaylists) {
                                HomeShelf(
                                    title = PLAYLISTS,
                                    items = savedPlaylistItems.distinctBy { it.browseId ?: it.title },
                                ).pinnedFirst(pinnedPlaylists)
                            }
                            PlaylistShelf(
                                shelf = savedPlaylistsShelf,
                                onItemClick = onShelfItemClick,
                                onItemLongPress = onShelfItemLongPress,
                                onNewPlaylist = onNewPlaylist,
                                onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                                onImportAppleMusicPlaylist = onImportAppleMusicPlaylist,
                                onShowAll = { onShowAll(savedPlaylistsShelf) },
                                pinnedPlaylists = pinnedPlaylists,
                            )
                        }
                    }
                    shelves.forEach { shelf ->
                        item(key = "shelf:${shelf.title}") {
                            if (shelf.title == PLAYLISTS) {
                                val pinnedFirst = remember(shelf, savedPlaylistItems, pinnedPlaylists) {
                                    val mergedItems = (savedPlaylistItems + shelf.items)
                                        .distinctBy { it.browseId ?: it.title }
                                    shelf.copy(items = mergedItems).pinnedFirst(pinnedPlaylists)
                                }
                                PlaylistShelf(
                                    shelf = pinnedFirst,
                                    onItemClick = onShelfItemClick,
                                    onItemLongPress = onShelfItemLongPress,
                                    onNewPlaylist = onNewPlaylist,
                                    onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                                    onImportAppleMusicPlaylist = onImportAppleMusicPlaylist,
                                    onShowAll = { onShowAll(pinnedFirst) },
                                    pinnedPlaylists = pinnedPlaylists,
                                )
                            } else {
                                LibraryGridShelf(
                                    shelf = shelf,
                                    onItemClick = onShelfItemClick,
                                    onItemLongPress = onShelfItemLongPress,
                                    onShowAll = { onShowAll(shelf) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One of the Library's folder rows: the page [item] opens, behind [icon]. */
/** [logo], when set, is drawn in place of [icon] — a service's own mark. */
data class LibraryLink(val item: ShelfItem, val icon: ImageVector, val logo: DrawableResource? = null)

/**
 * The folders as a plain list — icon, name, chevron, hairlines between — the
 * way a music app's library has always opened, rather than as cards that all
 * look alike because none of them has artwork.
 */
@Composable
private fun LibraryLinkList(links: List<LibraryLink>, onClick: (ShelfItem) -> Unit) {
    Column(Modifier.padding(top = 4.dp, bottom = 22.dp)) {
        links.forEachIndexed { index, link ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clickable { onClick(link.item) }
                    .padding(horizontal = PAGE_GUTTER),
            ) {
                if (link.logo != null) {
                    // A mark, not a glyph: white on dark, black on light, with
                    // its cut-outs left clear.
                    Icon(
                        painter = painterResource(link.logo),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(LINK_ICON_SIZE),
                    )
                } else {
                    Icon(
                        imageVector = link.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(LINK_ICON_SIZE),
                    )
                }
                Spacer(Modifier.width(LINK_ICON_GAP))
                Text(
                    text = link.item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = BitChordIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (index < links.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = PAGE_GUTTER + LINK_ICON_SIZE + LINK_ICON_GAP),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

private val LINK_ICON_SIZE = 24.dp
private val LINK_ICON_GAP = 16.dp

/**
 * The one shelf on this page that can be written to: it leads with the tile
 * that creates a playlist, and holding a card gets rename and delete on top of
 * the queue actions every other shelf's menu offers.
 */
@Composable
private fun PlaylistShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: (() -> Unit)? = null,
    onImportAppleMusicPlaylist: (() -> Unit)? = null,
    onShowAll: () -> Unit,
    pinnedPlaylists: List<String> = emptyList(),
) {
    LibraryGridShelf(
        shelf = shelf,
        onItemClick = onItemClick,
        onItemLongPress = onItemLongPress,
        onShowAll = onShowAll,
        pinnedPlaylists = pinnedPlaylists,
        flingBehavior = ScrollableDefaults.flingBehavior(),
        leadingCard = {
            Row(horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING)) {
                NewShelfCard(
                    icon = BitChordIcons.Plus,
                    label = stringResource(Res.string.new_playlist),
                    subtitle = stringResource(Res.string.saved_to_youtube_music),
                    onClick = onNewPlaylist,
                )
                if (onImportSpotifyPlaylist != null) {
                    NewShelfCard(
                        icon = BitChordIcons.Download,
                        label = stringResource(Res.string.import_spotify),
                        subtitle = stringResource(Res.string.import_spotify_subtitle),
                        onClick = onImportSpotifyPlaylist,
                        logo = Res.drawable.spotify_logo,
                    )
                }
                if (onImportAppleMusicPlaylist != null) {
                    NewShelfCard(
                        icon = BitChordIcons.MusicNote,
                        label = stringResource(Res.string.import_apple_music),
                        subtitle = stringResource(Res.string.import_apple_music_subtitle),
                        onClick = onImportAppleMusicPlaylist,
                    )
                }
            }
        },
    )
}

/** A Library shelf's preview row never swipes past this many cards. */
private const val LIBRARY_ROW_MAX_ITEMS = 5

/**
 * A Library shelf: a sideways-scrolling row of [SHELF_CARD_WIDTH] cards, the
 * same as every other shelf, but stopped at [LIBRARY_ROW_MAX_ITEMS] rather
 * than left to run the shelf's whole length — with a "Show all" beside the
 * title whenever there's more than that, opening the rest as a
 * vertically-scrolling grid instead. See [LibraryGridPage].
 *
 * [leadingCard], if given, occupies the first slot and counts against that
 * cap — see [PlaylistShelf].
 */
@Composable
internal fun LibraryGridShelf(
    shelf: HomeShelf,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    onShowAll: () -> Unit,
    leadingCard: (@Composable () -> Unit)? = null,
    pinnedPlaylists: List<String> = emptyList(),
    flingBehavior: FlingBehavior? = null,
) {
    val leadingCount = if (leadingCard != null) 1 else 0
    val visibleItems = remember(shelf.items, leadingCount) {
        shelf.items
            .distinctBy { it.browseId ?: it.title }
            .take((LIBRARY_ROW_MAX_ITEMS - leadingCount).coerceAtLeast(0))
    }
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeader(
            title = shelf.title,
            subtitle = shelf.subtitle,
            onShowAll = onShowAll.takeIf { shelf.items.size + leadingCount > LIBRARY_ROW_MAX_ITEMS },
        )
        val rowState = rememberLazyListState()
        val effectiveFling = flingBehavior ?: rememberSnapFlingBehavior(lazyListState = rowState)
        ShelfRow(
            state = rowState,
            flingBehavior = effectiveFling,
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
        ) {
            leadingCard?.let { card -> item(key = "leading", contentType = "leading") { card() } }
            items(
                items = visibleItems,
                key = { it.browseId ?: it.title },
                contentType = { "library_shelf_card" },
            ) { item ->
                ShelfCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongPress = { onItemLongPress(item) },
                    isPinned = item.browseId != null && item.browseId in pinnedPlaylists,
                )
            }
        }
    }
}

/**
 * Everything a Library shelf's "Show all" opens onto — the same cards, at the
 * same [libraryGrid] width, run down the screen instead of stopping at one row.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun LibraryGridPage(
    shelf: HomeShelf,
    gridState: LazyGridState,
    onItemClick: (ShelfItem) -> Unit,
    onItemLongPress: (ShelfItem) -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onNewPlaylist: (() -> Unit)? = null,
    melodicMediaShelfLayout: Boolean = false,
    onBack: (() -> Unit)? = null,
) {
    // Re-read live rather than trusting [shelf] to already be sorted: this page
    // is opened from a snapshot (see `AppRoute.LibraryShowAll`), and a
    // pin toggled from this page's own long-press menu must move the card
    // immediately rather than waiting for the row underneath to be revisited.
    val pinnedPlaylists by AppUi.host.pinnedPlaylists.collectAsStateWithLifecycle()
    val librarySort by AppUi.host.librarySort.collectAsStateWithLifecycle()
    val sortedShelf = remember(shelf, pinnedPlaylists, librarySort) {
        shelf.pinnedFirst(pinnedPlaylists).sortedForLibrary(librarySort)
    }
    val uniqueItems = remember(sortedShelf.items) {
        sortedShelf.items.distinctBy { it.browseId ?: "${it.title}_${it.subtitle}" }
    }
    val pinnedSet = remember(pinnedPlaylists) { pinnedPlaylists.toSet() }
    val latestOnItemClick by rememberUpdatedState(onItemClick)
    val latestOnItemLongPress by rememberUpdatedState(onItemLongPress)

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        if (uniqueItems.isEmpty() && onNewPlaylist == null) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                MessageState(
                    message = stringResource(Res.string.library_category_empty),
                )
            }
        } else {
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val showCollapsedBar by remember(gridState, melodicMediaShelfLayout) {
                derivedStateOf {
                    melodicMediaShelfLayout &&
                        (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 96)
                }
            }
            val barProgress by animateFloatAsState(
                targetValue = if (showCollapsedBar) 1f else 0f,
                animationSpec = tween(durationMillis = 200),
                label = "melodic-show-all-top-bar",
            )
            val effectivePadding = if (melodicMediaShelfLayout) {
                PaddingValues(
                    top = statusTop + 56.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                )
            } else {
                contentPadding
            }
            Box(
                modifier = if (melodicMediaShelfLayout) {
                    Modifier.fillMaxSize().background(Color.Black)
                } else {
                    Modifier.fillMaxSize()
                },
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val grid = libraryGrid(maxWidth - PAGE_GUTTER * 2)
                    val useSingleColumn = melodicMediaShelfLayout && sortedShelf.layout == ShelfLayout.VIDEO
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (useSingleColumn) 1 else grid.columns),
                        state = gridState,
                        contentPadding = effectivePadding,
                        horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER),
                    ) {
                        if (melodicMediaShelfLayout) {
                            item(
                                span = { GridItemSpan(maxLineSpan) },
                                key = "melodic_show_all_title",
                            ) {
                                Text(
                                    text = sortedShelf.title,
                                    color = Color(0xFFF2F2F5),
                                    fontSize = 29.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                                )
                            }
                        }
                        if (onNewPlaylist != null) {
                            item(key = "leading", contentType = "library_leading_card") {
                                NewShelfCard(
                                    icon = BitChordIcons.Plus,
                                    label = stringResource(Res.string.new_playlist),
                                    subtitle = stringResource(Res.string.saved_to_youtube_music),
                                    onClick = onNewPlaylist,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        itemsIndexed(
                            items = uniqueItems,
                            key = { _, item -> item.browseId ?: "${item.title}_${item.subtitle}" },
                            contentType = { _, _ -> "library_grid_card" },
                        ) { _, item ->
                            val onCardClick = remember(item) { { latestOnItemClick(item) } }
                            val onCardLongPress = remember(item) { { latestOnItemLongPress(item) } }
                            if (melodicMediaShelfLayout && sortedShelf.layout == ShelfLayout.VIDEO) {
                                VideoShelfCard(
                                    item = item,
                                    onClick = onCardClick,
                                    onLongPress = onCardLongPress,
                                    modifier = Modifier.fillMaxWidth(),
                                    forceLandscape = true,
                                )
                            } else {
                                ShelfCard(
                                    item = item,
                                    onClick = onCardClick,
                                    onLongPress = onCardLongPress,
                                    modifier = Modifier.fillMaxWidth(),
                                    isPinned = item.browseId != null && item.browseId in pinnedSet,
                                )
                            }
                        }
                    }
                }
                if (melodicMediaShelfLayout) {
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
                                        contentDescription = null,
                                        tint = Color(0xFFF2F2F5),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(48.dp))
                            }
                            Text(
                                text = sortedShelf.title,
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
            }
        }
    }
}

/**
 * Moves whichever of this shelf's cards are in [pinned] to the front, in the
 * order they were pinned, leaving everything else in its existing order behind
 * them.
 *
 * A no-op on any shelf that isn't Playlists: [pinned] only ever holds playlist
 * browse ids, so an album or artist shelf never has a card that matches.
 */
private fun HomeShelf.pinnedFirst(pinned: List<String>): HomeShelf {
    val fixedItems = items.filter { it.isLikedMusicCard() || it.isNewEpisodesCard() }
        .sortedBy { if (it.isLikedMusicCard()) 0 else 1 }
    val ordinaryItems = items.filterNot { it.isLikedMusicCard() || it.isNewEpisodesCard() }
    if (pinned.isEmpty()) return copy(items = fixedItems + ordinaryItems)
    val byId = ordinaryItems.filter { it.browseId != null }.associateBy { it.browseId }
    val pinnedItems = pinned.mapNotNull { byId[it] }
    if (pinnedItems.isEmpty()) return copy(items = fixedItems + ordinaryItems)
    val pinnedSet = pinnedItems.toSet()
    return copy(items = fixedItems + pinnedItems + ordinaryItems.filter { it !in pinnedSet })
}

/**
 * A card's title is all a Library shelf carries, so [LibrarySort.DEFAULT] is
 * the only option that isn't alphabetical — everything else sorts on it.
 */
private fun HomeShelf.sortedForLibrary(sort: LibrarySort): HomeShelf = when (sort) {
    LibrarySort.DEFAULT -> this
    LibrarySort.TITLE_ASC -> sortOrdinaryItems { it.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { item -> item.title }) }
    LibrarySort.TITLE_DESC -> sortOrdinaryItems {
        it.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { item -> item.title })
    }
}

private fun HomeShelf.sortOrdinaryItems(sort: (List<ShelfItem>) -> List<ShelfItem>): HomeShelf {
    val fixedItems = items.filter { it.isLikedMusicCard() || it.isNewEpisodesCard() }
        .sortedBy { if (it.isLikedMusicCard()) 0 else 1 }
    val ordinaryItems = items.filterNot { it.isLikedMusicCard() || it.isNewEpisodesCard() }
    return copy(items = fixedItems + sort(ordinaryItems))
}

private fun ShelfItem.isLikedMusicCard(): Boolean =
    browseId?.trim()?.removePrefix("VL") == YtMusicRepository.LIKED_MUSIC.removePrefix("VL")

private fun ShelfItem.isNewEpisodesCard(): Boolean = title.trim().lowercase() in setOf(
    "new episodes", "nuevos episodios", "nuevas episodios", "episodios nuevos",
    "new podcasts", "nuevos capítulos", "nuevos capitulos",
)

/** The library feed whose cards are the account's own — see [PlaylistShelf]. */
private const val PLAYLISTS = YtMusicRepository.PLAYLISTS_SHELF
