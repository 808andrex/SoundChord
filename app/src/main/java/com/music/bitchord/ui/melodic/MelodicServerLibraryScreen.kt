package com.music.bitchord.ui.melodic

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.subsonic.Subsonic
import com.music.bitchord.data.subsonic.SubsonicLibraryUiBridge
import com.music.bitchord.ui.components.GlassSegmentedControl
import com.music.bitchord.ui.components.OpticalLensPreset
import com.music.bitchord.ui.components.ThreeDotsLoadingIndicator
import com.music.bitchord.ui.components.liquidGlassControlSurface
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ServerLibraryTab {
    ALBUMS,
    PLAYLISTS,
    ARTISTS,
}

private enum class ServerAlbumFilter(val apiType: String) {
    RECENT("recent"),
    FREQUENT("frequent"),
    NEWEST("newest"),
}

private sealed interface ServerDetailTarget {
    data class Album(val id: String, val title: String, val subtitle: String, val cover: String?) : ServerDetailTarget
    data class Playlist(val id: String, val title: String, val cover: String?) : ServerDetailTarget
    data class Artist(val id: String, val name: String, val cover: String?) : ServerDetailTarget
}

@Composable
private fun rememberServerExplorerPalette(): MelodicSettingsPalette {
    val base = rememberMelodicSettingsPalette()
    if (!LocalSoundChordVisualConfig.current.isLiquidGlass) return base
    val scheme = MaterialTheme.colorScheme
    return base.copy(
        background = scheme.background,
        cardBg = scheme.surfaceVariant.copy(alpha = if (base.isLight) 0.72f else 0.44f),
        rowBg = scheme.surfaceVariant.copy(alpha = if (base.isLight) 0.56f else 0.34f),
        searchBg = scheme.surfaceVariant.copy(alpha = if (base.isLight) 0.72f else 0.48f),
        border = scheme.onSurface.copy(alpha = 0.14f),
        textPrimary = scheme.onBackground,
        textSecondary = scheme.onSurfaceVariant,
        pillSelectedBg = scheme.primary,
        pillSelectedBorder = scheme.primary,
    )
}

/**
 * Explorer for the connected Subsonic / OpenSubsonic music server, adapting
 * between Melodic Dark (#1A1A1A cards, white pills) and Liquid Glass
 * (translucent glass surfaces and theme accent).
 */
@Composable
fun MelodicServerLibraryScreen(
    onPlaySongs: (songs: List<Song>, index: Int, queueTitle: String) -> Unit,
    onOpenNativeAlbum: ((Subsonic.Album) -> Unit)? = null,
    onOpenNativePlaylist: ((Subsonic.Playlist) -> Unit)? = null,
    onOpenNativeArtist: ((Subsonic.Artist) -> Unit)? = null,
    onOpenServerSettings: (() -> Unit)? = null,
    accountAvatarUrl: String? = null,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    if (LocalSoundChordVisualConfig.current.isLiquidGlass) {
        LiquidGlassServerLibraryScreen(
            onPlaySongs = onPlaySongs,
            onOpenNativeAlbum = onOpenNativeAlbum,
            onOpenNativePlaylist = onOpenNativePlaylist,
            onOpenNativeArtist = onOpenNativeArtist,
            onOpenServerSettings = onOpenServerSettings,
            accountAvatarUrl = accountAvatarUrl,
            onBack = onBack,
            contentPadding = contentPadding,
            modifier = modifier,
        )
        return
    }
    val palette = rememberServerExplorerPalette()
    val isLiquidGlass = LocalSoundChordVisualConfig.current.isLiquidGlass
    val primaryBg = if (isLiquidGlass) MaterialTheme.colorScheme.primary else palette.textPrimary
    val primaryText = if (isLiquidGlass) MaterialTheme.colorScheme.onPrimary else palette.background
    var detailStack by remember { mutableStateOf<List<ServerDetailTarget>>(emptyList()) }
    val activeDetail = detailStack.lastOrNull()

    BackHandler(enabled = activeDetail != null) {
        detailStack = detailStack.dropLast(1)
    }

    if (activeDetail != null) {
        ServerDetailContent(
            target = activeDetail,
            palette = palette,
            accountAvatarUrl = accountAvatarUrl,
            contentPadding = contentPadding,
            onPlaySongs = onPlaySongs,
            onOpenAlbum = { album ->
                if (onOpenNativeAlbum != null) {
                    onOpenNativeAlbum(album)
                } else {
                    detailStack = detailStack + ServerDetailTarget.Album(
                        id = album.id,
                        title = album.name,
                        subtitle = album.artist,
                        cover = album.cover,
                    )
                }
            },
            onBack = { detailStack = detailStack.dropLast(1) },
            modifier = modifier,
        )
        return
    }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(ServerLibraryTab.ALBUMS) }
    var albumFilter by remember { mutableStateOf(ServerAlbumFilter.RECENT) }
    var sortOrder by remember { mutableStateOf(0) } // 0 = default, 1 = A-Z, 2 = Z-A
    var isListView by remember { mutableStateOf(true) }
    var sortSheetOpen by remember { mutableStateOf(false) }

    var albums by remember { mutableStateOf<List<Subsonic.Album>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<Subsonic.Playlist>>(emptyList()) }
    var artists by remember { mutableStateOf<List<Subsonic.Artist>>(emptyList()) }
    var searchResults by remember { mutableStateOf<Subsonic.Results?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(activeTab, albumFilter, reloadKey) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        loading = true
        error = null
        runCatching {
            when (activeTab) {
                ServerLibraryTab.ALBUMS -> albums = Subsonic.albums(type = albumFilter.apiType)
                ServerLibraryTab.PLAYLISTS -> playlists = Subsonic.playlists()
                ServerLibraryTab.ARTISTS -> artists = Subsonic.artists()
            }
        }.onFailure { err ->
            error = err.message ?: "Failed to load server library"
        }
        loading = false
    }

    LaunchedEffect(searchQuery, reloadKey) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            searchResults = null
            return@LaunchedEffect
        }
        delay(350)
        loading = true
        error = null
        runCatching { Subsonic.search(trimmed) }
            .onSuccess { searchResults = it }
            .onFailure { err -> error = err.message ?: "Search failed" }
        loading = false
    }

    val melodicBg = Color.Black
    val melodicSurface = Color(0xFF1A1A1A)
    val melodicBorder = Color.White.copy(alpha = 0.14f)
    val melodicSecondary = Color.White.copy(alpha = 0.65f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(melodicBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
    ) {
        // Top bar matching Archivos locales (Melodic Dark): ← on left, Q on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        // Title header matching Archivos locales: title on left, Sort (≡) + View toggle (⊞) on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_server_title),
                color = Color.White,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { sortSheetOpen = true }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = stringResource(R.string.sort_music),
                    tint = melodicSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = { isListView = !isListView }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isListView) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = stringResource(if (isListView) R.string.switch_to_grid_view else R.string.switch_to_list_view),
                    tint = melodicSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Collapsible search bar (only visible when Q is tapped)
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
                    .background(melodicSurface)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = melodicSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.melodic_server_search_hint),
                            color = melodicSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = melodicSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (searchQuery.isBlank()) {
            // Horizontal filter chips matching Archivos locales
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MelodicLocalStyleChip(
                    label = stringResource(R.string.melodic_server_tab_albums),
                    selected = activeTab == ServerLibraryTab.ALBUMS,
                    surfaceColor = melodicSurface,
                    borderColor = melodicBorder,
                    bgColor = melodicBg,
                    onClick = { activeTab = ServerLibraryTab.ALBUMS },
                )
                MelodicLocalStyleChip(
                    label = stringResource(R.string.melodic_server_tab_playlists),
                    selected = activeTab == ServerLibraryTab.PLAYLISTS,
                    surfaceColor = melodicSurface,
                    borderColor = melodicBorder,
                    bgColor = melodicBg,
                    onClick = { activeTab = ServerLibraryTab.PLAYLISTS },
                )
                MelodicLocalStyleChip(
                    label = stringResource(R.string.melodic_server_tab_artists),
                    selected = activeTab == ServerLibraryTab.ARTISTS,
                    surfaceColor = melodicSurface,
                    borderColor = melodicBorder,
                    bgColor = melodicBg,
                    onClick = { activeTab = ServerLibraryTab.ARTISTS },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                ) {
                    ThreeDotsLoadingIndicator(color = Color.White)
                }
            }

            error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFF07A70),
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { reloadKey++ }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.retry),
                            color = melodicBg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            searchQuery.isNotBlank() -> {
                val results = searchResults
                if (results == null || (results.songs.isEmpty() && results.albums.isEmpty() && results.artists.isEmpty())) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.melodic_server_empty),
                            color = melodicSecondary,
                            fontSize = 14.sp,
                        )
                    }
                } else {
                    if (results.songs.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.melodic_server_songs_section),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        results.songs.forEachIndexed { index, song ->
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                ServerSongRow(
                                    song = song,
                                    palette = palette,
                                    onClick = { onPlaySongs(results.songs, index, searchQuery.trim()) },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (results.albums.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.melodic_server_tab_albums),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        results.albums.forEach { album ->
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                ServerAlbumRow(
                                    album = album,
                                    palette = palette,
                                    onClick = {
                                        if (onOpenNativeAlbum != null) {
                                            onOpenNativeAlbum(album)
                                        } else {
                                            detailStack = detailStack + ServerDetailTarget.Album(
                                                id = album.id,
                                                title = album.name,
                                                subtitle = album.artist,
                                                cover = album.cover,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (results.artists.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.melodic_server_tab_artists),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        results.artists.forEach { artist ->
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                ServerArtistRow(
                                    artist = artist,
                                    palette = palette,
                                    onClick = {
                                        detailStack = detailStack + ServerDetailTarget.Artist(
                                            id = artist.id,
                                            name = artist.name,
                                            cover = artist.cover,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            activeTab == ServerLibraryTab.ALBUMS -> {
                val sortedAlbums = remember(albums, sortOrder) {
                    when (sortOrder) {
                        1 -> albums.sortedBy { it.name.lowercase() }
                        2 -> albums.sortedByDescending { it.name.lowercase() }
                        else -> albums
                    }
                }
                if (sortedAlbums.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    ) {
                        Text(stringResource(R.string.melodic_server_empty), color = melodicSecondary, fontSize = 14.sp)
                    }
                } else if (isListView) {
                    sortedAlbums.forEach { album ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ServerAlbumRow(
                                album = album,
                                palette = palette,
                                onClick = {
                                    if (onOpenNativeAlbum != null) {
                                        onOpenNativeAlbum(album)
                                    } else {
                                        detailStack = detailStack + ServerDetailTarget.Album(
                                            id = album.id,
                                            title = album.name,
                                            subtitle = album.artist,
                                            cover = album.cover,
                                        )
                                    }
                                },
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        sortedAlbums.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { album ->
                                    MelodicLocalGridCard(
                                        title = album.name,
                                        subtitle = album.artist,
                                        coverUrl = album.cover,
                                        fallbackIcon = Icons.Rounded.Album,
                                        isCircle = false,
                                        surfaceColor = melodicSurface,
                                        secondaryColor = melodicSecondary,
                                        onClick = {
                                            if (onOpenNativeAlbum != null) {
                                                onOpenNativeAlbum(album)
                                            } else {
                                                detailStack = detailStack + ServerDetailTarget.Album(
                                                    id = album.id,
                                                    title = album.name,
                                                    subtitle = album.artist,
                                                    cover = album.cover,
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            activeTab == ServerLibraryTab.PLAYLISTS -> {
                val sortedPlaylists = remember(playlists, sortOrder) {
                    when (sortOrder) {
                        1 -> playlists.sortedBy { it.name.lowercase() }
                        2 -> playlists.sortedByDescending { it.name.lowercase() }
                        else -> playlists
                    }
                }
                if (sortedPlaylists.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    ) {
                        Text(stringResource(R.string.melodic_server_empty), color = melodicSecondary, fontSize = 14.sp)
                    }
                } else if (isListView) {
                    sortedPlaylists.forEach { playlist ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ServerPlaylistRow(
                                playlist = playlist,
                                palette = palette,
                                onClick = {
                                    if (onOpenNativePlaylist != null) {
                                        onOpenNativePlaylist(playlist)
                                    } else {
                                        detailStack = detailStack + ServerDetailTarget.Playlist(
                                            id = playlist.id,
                                            title = playlist.name,
                                            cover = playlist.cover,
                                        )
                                    }
                                },
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        sortedPlaylists.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { playlist ->
                                    MelodicLocalGridCard(
                                        title = playlist.name,
                                        subtitle = stringResource(R.string.melodic_server_tracks_count, playlist.songCount),
                                        coverUrl = playlist.cover,
                                        fallbackIcon = Icons.Rounded.QueueMusic,
                                        isCircle = false,
                                        surfaceColor = melodicSurface,
                                        secondaryColor = melodicSecondary,
                                        onClick = {
                                            if (onOpenNativePlaylist != null) {
                                                onOpenNativePlaylist(playlist)
                                            } else {
                                                detailStack = detailStack + ServerDetailTarget.Playlist(
                                                    id = playlist.id,
                                                    title = playlist.name,
                                                    cover = playlist.cover,
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            activeTab == ServerLibraryTab.ARTISTS -> {
                val sortedArtists = remember(artists, sortOrder) {
                    when (sortOrder) {
                        1 -> artists.sortedBy { it.name.lowercase() }
                        2 -> artists.sortedByDescending { it.name.lowercase() }
                        else -> artists
                    }
                }
                if (sortedArtists.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    ) {
                        Text(stringResource(R.string.melodic_server_empty), color = melodicSecondary, fontSize = 14.sp)
                    }
                } else if (isListView) {
                    sortedArtists.forEach { artist ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ServerArtistRow(
                                artist = artist,
                                palette = palette,
                                onClick = {
                                    detailStack = detailStack + ServerDetailTarget.Artist(
                                        id = artist.id,
                                        name = artist.name,
                                        cover = artist.cover,
                                    )
                                },
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        sortedArtists.chunked(3).forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                row.forEach { artist ->
                                    MelodicLocalGridCard(
                                        title = artist.name,
                                        subtitle = "",
                                        coverUrl = artist.cover,
                                        fallbackIcon = Icons.Rounded.Person,
                                        isCircle = true,
                                        surfaceColor = melodicSurface,
                                        secondaryColor = melodicSecondary,
                                        onClick = {
                                            detailStack = detailStack + ServerDetailTarget.Artist(
                                                id = artist.id,
                                                name = artist.name,
                                                cover = artist.cover,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (sortSheetOpen) {
        MelodicServerSortSheet(
            albumFilter = albumFilter,
            sortOrder = sortOrder,
            onSelectAlbumFilter = {
                albumFilter = it
                activeTab = ServerLibraryTab.ALBUMS
                sortSheetOpen = false
            },
            onSelectSortOrder = {
                sortOrder = it
                sortSheetOpen = false
            },
            onDismiss = { sortSheetOpen = false },
        )
    }
}

@Composable
private fun MelodicLocalStyleChip(
    label: String,
    selected: Boolean,
    surfaceColor: Color,
    borderColor: Color,
    bgColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else surfaceColor)
            .then(
                if (selected) Modifier else Modifier.border(0.8.dp, borderColor, CircleShape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) bgColor else Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun MelodicLocalGridCard(
    title: String,
    subtitle: String,
    coverUrl: String?,
    fallbackIcon: ImageVector,
    isCircle: Boolean,
    surfaceColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = if (isCircle) CircleShape else RoundedCornerShape(12.dp)
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = if (isCircle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(surfaceColor),
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(36.dp),
            )
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = secondaryColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicServerSortSheet(
    albumFilter: ServerAlbumFilter,
    sortOrder: Int,
    onSelectAlbumFilter: (ServerAlbumFilter) -> Unit,
    onSelectSortOrder: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1A1A1A),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.sort_music),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            val filterItems = listOf(
                ServerAlbumFilter.RECENT to stringResource(R.string.melodic_server_albums_recent),
                ServerAlbumFilter.FREQUENT to stringResource(R.string.melodic_server_albums_frequent),
                ServerAlbumFilter.NEWEST to stringResource(R.string.melodic_server_albums_newest),
            )
            filterItems.forEach { (filter, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectAlbumFilter(filter) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (albumFilter == filter) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 0.75.dp,
                color = Color.White.copy(alpha = 0.12f),
            )

            val sortItems = listOf(
                0 to stringResource(R.string.sort_default),
                1 to stringResource(R.string.sort_title_ascending),
                2 to stringResource(R.string.sort_title_descending),
            )
            sortItems.forEach { (order, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectSortOrder(order) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (sortOrder == order) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerDetailContent(
    target: ServerDetailTarget,
    palette: MelodicSettingsPalette,
    accountAvatarUrl: String?,
    contentPadding: PaddingValues,
    onPlaySongs: (List<Song>, Int, String) -> Unit,
    onOpenAlbum: (Subsonic.Album) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var songs by remember(target) { mutableStateOf<List<Song>>(emptyList()) }
    var artistAlbums by remember(target) { mutableStateOf<List<Subsonic.Album>>(emptyList()) }
    var headerTitle by remember(target) {
        mutableStateOf(
            when (target) {
                is ServerDetailTarget.Album -> target.title
                is ServerDetailTarget.Playlist -> target.title
                is ServerDetailTarget.Artist -> target.name
            },
        )
    }
    var headerSubtitle by remember(target) {
        mutableStateOf(
            when (target) {
                is ServerDetailTarget.Album -> target.subtitle
                is ServerDetailTarget.Playlist -> ""
                is ServerDetailTarget.Artist -> ""
            },
        )
    }
    var headerCover by remember(target) {
        mutableStateOf(
            when (target) {
                is ServerDetailTarget.Album -> target.cover
                is ServerDetailTarget.Playlist -> target.cover
                is ServerDetailTarget.Artist -> target.cover
            },
        )
    }
    var loading by remember(target) { mutableStateOf(true) }
    var error by remember(target) { mutableStateOf<String?>(null) }

    LaunchedEffect(target) {
        loading = true
        error = null
        runCatching {
            when (target) {
                is ServerDetailTarget.Album -> {
                    val (album, list) = Subsonic.album(target.id)
                    headerTitle = album.name
                    headerSubtitle = album.artist
                    headerCover = album.cover ?: target.cover
                    songs = list
                }
                is ServerDetailTarget.Playlist -> {
                    val (playlist, list) = Subsonic.playlist(target.id)
                    headerTitle = playlist.name
                    headerCover = playlist.cover ?: target.cover
                    songs = list
                }
                is ServerDetailTarget.Artist -> {
                    val (artist, list) = Subsonic.artist(target.id)
                    headerTitle = artist.name
                    headerCover = artist.cover ?: target.cover
                    artistAlbums = list
                }
            }
        }.onFailure { err ->
            error = err.message ?: "Failed to load details"
        }
        loading = false
    }

    if (target is ServerDetailTarget.Artist) {
        var sortOrder by remember { mutableStateOf(0) }
        var isListView by remember { mutableStateOf(false) }
        var sortSheetOpen by remember { mutableStateOf(false) }

        val melodicBg = Color.Black
        val melodicSurface = Color(0xFF1A1A1A)
        val melodicSecondary = Color.White.copy(alpha = 0.65f)

        val sortedAlbums = remember(artistAlbums, sortOrder) {
            when (sortOrder) {
                1 -> artistAlbums.sortedBy { it.name.lowercase() }
                2 -> artistAlbums.sortedByDescending { it.name.lowercase() }
                else -> artistAlbums
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(melodicBg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
        ) {
            // Top bar: dark circular ← on left + user avatar on right (matching local artist Melodic Dark)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(melodicSurface)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(melodicSurface),
                ) {
                    if (!accountAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = accountAvatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = melodicSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Header: artist name on left, Sort (≡) + Grid/List toggle (⊞) on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerTitle,
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { sortSheetOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.sort_music),
                        tint = melodicSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { isListView = !isListView }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isListView) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                        contentDescription = stringResource(if (isListView) R.string.switch_to_grid_view else R.string.switch_to_list_view),
                        tint = melodicSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when {
                loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    ) {
                        ThreeDotsLoadingIndicator(color = Color.White)
                    }
                }
                error != null -> {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFF07A70),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                sortedAlbums.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.melodic_server_empty),
                            color = melodicSecondary,
                            fontSize = 14.sp,
                        )
                    }
                }
                isListView -> {
                    sortedAlbums.forEach { album ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ServerAlbumRow(
                                album = album,
                                palette = palette,
                                onClick = { onOpenAlbum(album) },
                            )
                        }
                    }
                }
                else -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        sortedAlbums.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { album ->
                                    MelodicLocalGridCard(
                                        title = album.name,
                                        subtitle = if (album.songCount > 0) {
                                            stringResource(R.string.melodic_server_tracks_count, album.songCount)
                                        } else album.artist,
                                        coverUrl = album.cover,
                                        fallbackIcon = Icons.Rounded.Album,
                                        isCircle = false,
                                        surfaceColor = melodicSurface,
                                        secondaryColor = melodicSecondary,
                                        onClick = { onOpenAlbum(album) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (sortSheetOpen) {
            MelodicServerSortSheet(
                albumFilter = ServerAlbumFilter.RECENT,
                sortOrder = sortOrder,
                onSelectAlbumFilter = { sortSheetOpen = false },
                onSelectSortOrder = {
                    sortOrder = it
                    sortSheetOpen = false
                },
                onDismiss = { sortSheetOpen = false },
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        ServerBackButton(onClick = onBack, palette = palette)

        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            ServerCoverThumb(
                coverUrl = headerCover,
                fallbackIcon = when (target) {
                    is ServerDetailTarget.Album -> Icons.Rounded.Album
                    is ServerDetailTarget.Playlist -> Icons.Rounded.QueueMusic
                    is ServerDetailTarget.Artist -> Icons.Rounded.Person
                },
                size = 64.dp,
                cornerRadius = 14.dp,
                palette = palette,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headerTitle,
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (headerSubtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = headerSubtitle,
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (!loading && error == null && songs.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            val playInteraction = remember { MutableInteractionSource() }
            val isLiquidGlass = LocalSoundChordVisualConfig.current.isLiquidGlass
            val playBg = if (isLiquidGlass) MaterialTheme.colorScheme.primary else palette.textPrimary
            val playText = if (isLiquidGlass) MaterialTheme.colorScheme.onPrimary else palette.background
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(playBg)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null,
                    ) {
                        onPlaySongs(songs, 0, headerTitle)
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = playText,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.play),
                    color = playText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        when {
            loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                ) {
                    CircularProgressIndicator(
                        color = palette.textPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            error != null -> {
                Text(
                    text = error.orEmpty(),
                    color = Color(0xFFF07A70),
                    fontSize = 13.sp,
                )
            }

            songs.isEmpty() -> ServerEmptyState(palette)

            else -> {
                ServerCardColumn(palette = palette) {
                    songs.forEachIndexed { index, song ->
                        ServerSongRow(
                            song = song,
                            palette = palette,
                            onClick = { onPlaySongs(songs, index, headerTitle) },
                        )
                        if (index < songs.lastIndex) ServerDivider(palette)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerBackButton(onClick: () -> Unit, palette: MelodicSettingsPalette) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.back),
            tint = palette.textPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ServerFilterPill(
    label: String,
    selected: Boolean,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    val isLiquidGlass = LocalSoundChordVisualConfig.current.isLiquidGlass
    val selectedBg = if (isLiquidGlass) MaterialTheme.colorScheme.primary else palette.textPrimary
    val selectedText = if (isLiquidGlass) MaterialTheme.colorScheme.onPrimary else palette.background
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) selectedBg else palette.cardBg)
            .border(0.75.dp, if (selected) selectedBg else palette.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) selectedText else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ServerSectionHeader(title: String, palette: MelodicSettingsPalette) {
    Text(
        text = title,
        color = palette.textPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun ServerCardColumn(
    palette: MelodicSettingsPalette,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        content()
    }
}

@Composable
private fun ServerDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = palette.border,
        modifier = Modifier.padding(start = 58.dp),
    )
}

@Composable
private fun ServerCoverThumb(
    coverUrl: String?,
    fallbackIcon: ImageVector,
    size: androidx.compose.ui.unit.Dp,
    cornerRadius: androidx.compose.ui.unit.Dp,
    palette: MelodicSettingsPalette,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(palette.iconCircleBg),
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(size * 0.48f),
        )
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ServerSongRow(
    song: Song,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        ServerCoverThumb(
            coverUrl = song.thumbnailUrl,
            fallbackIcon = Icons.Rounded.MusicNote,
            size = 46.dp,
            cornerRadius = 10.dp,
            palette = palette,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (song.artist.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        song.durationText?.let { duration ->
            Spacer(Modifier.width(8.dp))
            Text(
                text = duration,
                color = palette.textSecondary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun ServerAlbumRow(
    album: Subsonic.Album,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        ServerCoverThumb(
            coverUrl = album.cover,
            fallbackIcon = Icons.Rounded.Album,
            size = 46.dp,
            cornerRadius = 10.dp,
            palette = palette,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = buildString {
                if (album.artist.isNotBlank()) append(album.artist)
                if (album.year != null && album.year > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(album.year)
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ServerPlaylistRow(
    playlist: Subsonic.Playlist,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        ServerCoverThumb(
            coverUrl = playlist.cover,
            fallbackIcon = Icons.Rounded.QueueMusic,
            size = 46.dp,
            cornerRadius = 10.dp,
            palette = palette,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.melodic_server_tracks_count, playlist.songCount),
                color = palette.textSecondary,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ServerArtistRow(
    artist: Subsonic.Artist,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        ServerCoverThumb(
            coverUrl = artist.cover,
            fallbackIcon = Icons.Rounded.Person,
            size = 46.dp,
            cornerRadius = 23.dp,
            palette = palette,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.albumCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${artist.albumCount} ${stringResource(R.string.melodic_server_tab_albums).lowercase()}",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ServerEmptyState(palette: MelodicSettingsPalette) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(24.dp),
    ) {
        Text(
            text = stringResource(R.string.melodic_server_empty),
            color = palette.textSecondary,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun LiquidGlassServerLibraryScreen(
    onPlaySongs: (songs: List<Song>, index: Int, queueTitle: String) -> Unit,
    onOpenNativeAlbum: ((Subsonic.Album) -> Unit)?,
    onOpenNativePlaylist: ((Subsonic.Playlist) -> Unit)?,
    onOpenNativeArtist: ((Subsonic.Artist) -> Unit)?,
    onOpenServerSettings: (() -> Unit)?,
    accountAvatarUrl: String?,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberServerExplorerPalette()
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val server by Subsonic.server.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(ServerLibraryTab.ALBUMS) }
    val albumFilterRaw by SubsonicLibraryUiBridge.albumFilter.collectAsStateWithLifecycle()
    val albumFilter = when (albumFilterRaw) {
        "frequent" -> ServerAlbumFilter.FREQUENT
        "newest" -> ServerAlbumFilter.NEWEST
        else -> ServerAlbumFilter.RECENT
    }
    val gridView by SubsonicLibraryUiBridge.gridView.collectAsStateWithLifecycle()
    val sortOrder by SubsonicLibraryUiBridge.sortOrder.collectAsStateWithLifecycle()
    val searchOpen by SubsonicLibraryUiBridge.searchOpen.collectAsStateWithLifecycle()
    val reloadKey by SubsonicLibraryUiBridge.reloadTrigger.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchOpen) {
        if (!searchOpen) searchQuery = ""
    }

    var albums by remember { mutableStateOf<List<Subsonic.Album>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<Subsonic.Playlist>>(emptyList()) }
    var artists by remember { mutableStateOf<List<Subsonic.Artist>>(emptyList()) }
    var searchResults by remember { mutableStateOf<Subsonic.Results?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var startingPlayback by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab, albumFilter, reloadKey) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        loading = true
        error = null
        runCatching {
            when (activeTab) {
                ServerLibraryTab.ALBUMS -> albums = Subsonic.albums(type = albumFilter.apiType)
                ServerLibraryTab.PLAYLISTS -> playlists = Subsonic.playlists()
                ServerLibraryTab.ARTISTS -> artists = Subsonic.artists()
            }
        }.onFailure { err ->
            error = err.message ?: "Failed to load server library"
        }
        loading = false
    }

    LaunchedEffect(searchQuery, reloadKey) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            searchResults = null
            return@LaunchedEffect
        }
        delay(350)
        loading = true
        error = null
        runCatching { Subsonic.search(trimmed) }
            .onSuccess { searchResults = it }
            .onFailure { err -> error = err.message ?: "Search failed" }
        loading = false
    }

    val serverTitle = stringResource(R.string.melodic_server_title)
    val hostText = server?.url
        ?.removePrefix("https://")
        ?.removePrefix("http://")
        .orEmpty()
    val subtitleText = buildString {
        if (hostText.isNotBlank()) append(hostText)
        server?.user?.takeIf { it.isNotBlank() }?.let { user ->
            if (isNotEmpty()) append(" · ")
            append(user)
        }
    }
    val metaText = server?.serverType?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.melodic_server_card_title)

    fun launchServerPlayback(shuffle: Boolean) {
        if (startingPlayback) return
        startingPlayback = true
        scope.launch {
            val tracks = runCatching { Subsonic.randomSongs(50) }.getOrDefault(emptyList())
            val finalTracks = if (shuffle) tracks.shuffled() else tracks
            if (finalTracks.isNotEmpty()) {
                onPlaySongs(finalTracks, 0, serverTitle)
            }
            startingPlayback = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        val sleeveSize = (maxWidth * 0.76f).coerceAtMost(maxHeight * 0.50f)
        val sleeveShape = RoundedCornerShape(12.dp)
        val sleeveBg = if (palette.isLight) Color(0xFFE5E5EA) else Color(0xFF232325)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = contentPadding.calculateBottomPadding() + 28.dp),
        ) {
            // Centered hero matching Local Music (DetailScreen) in Liquid Glass
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 64.dp, bottom = 14.dp, start = 20.dp, end = 20.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(sleeveSize)
                        .shadow(18.dp, sleeveShape)
                        .clip(sleeveShape)
                        .background(sleeveBg)
                        .border(
                            0.75.dp,
                            scheme.onSurface.copy(alpha = 0.10f),
                            sleeveShape,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(sleeveSize * 0.34f),
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = serverTitle,
                    color = scheme.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                if (subtitleText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitleText,
                        color = scheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = metaText,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(18.dp))

                // Side-by-side Shuffle (glass) & Play (white pill) buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .liquidGlassControlSurface(
                                shape = CircleShape,
                                preset = OpticalLensPreset.PLAYER_CONTROL,
                                useLightOnDarkVeil = !palette.isLight,
                                castShadow = false,
                            )
                            .clickable(enabled = !startingPlayback) { launchServerPlayback(shuffle = true) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = scheme.onBackground,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.shuffle),
                            color = scheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = !startingPlayback) { launchServerPlayback(shuffle = false) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.play),
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (searchOpen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .liquidGlassControlSurface(
                            shape = RoundedCornerShape(16.dp),
                            preset = OpticalLensPreset.PLAYER_CONTROL,
                            useLightOnDarkVeil = !palette.isLight,
                            castShadow = false,
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.melodic_server_search_hint),
                                color = scheme.onSurfaceVariant,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = scheme.onBackground,
                                fontSize = 15.sp,
                            ),
                            cursorBrush = SolidColor(scheme.onBackground),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }
            }

            if (searchQuery.isBlank()) {
                Spacer(Modifier.height(8.dp))
                GlassSegmentedControl(
                    options = listOf(
                        stringResource(R.string.melodic_server_tab_albums),
                        stringResource(R.string.melodic_server_tab_playlists),
                        stringResource(R.string.melodic_server_tab_artists),
                    ),
                    selectedIndex = activeTab.ordinal,
                    onSelect = { index -> activeTab = ServerLibraryTab.entries[index] },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )

                if (activeTab == ServerLibraryTab.ALBUMS) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                    ) {
                        LiquidGlassFilterChip(
                            label = stringResource(R.string.melodic_server_albums_recent),
                            selected = albumFilter == ServerAlbumFilter.RECENT,
                            isLight = palette.isLight,
                            onClick = { SubsonicLibraryUiBridge.setAlbumFilter("recent") },
                        )
                        LiquidGlassFilterChip(
                            label = stringResource(R.string.melodic_server_albums_frequent),
                            selected = albumFilter == ServerAlbumFilter.FREQUENT,
                            isLight = palette.isLight,
                            onClick = { SubsonicLibraryUiBridge.setAlbumFilter("frequent") },
                        )
                        LiquidGlassFilterChip(
                            label = stringResource(R.string.melodic_server_albums_newest),
                            selected = albumFilter == ServerAlbumFilter.NEWEST,
                            isLight = palette.isLight,
                            onClick = { SubsonicLibraryUiBridge.setAlbumFilter("newest") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                    ) {
                        CircularProgressIndicator(
                            color = scheme.onBackground,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                error != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                    ) {
                        Text(
                            text = error.orEmpty(),
                            color = Color(0xFFF07A70),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.onBackground)
                                .clickable { SubsonicLibraryUiBridge.reload() }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.retry),
                                color = scheme.background,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                searchQuery.isNotBlank() -> {
                    val results = searchResults
                    if (results == null || (results.songs.isEmpty() && results.albums.isEmpty() && results.artists.isEmpty())) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.melodic_server_empty),
                                color = scheme.onSurfaceVariant,
                                fontSize = 14.sp,
                            )
                        }
                    } else {
                        if (results.songs.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.melodic_server_songs_section),
                                color = scheme.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            results.songs.forEachIndexed { index, song ->
                                Box(Modifier.padding(horizontal = 20.dp)) {
                                    ServerSongRow(
                                        song = song,
                                        palette = palette,
                                        onClick = { onPlaySongs(results.songs, index, searchQuery.trim()) },
                                    )
                                }
                                if (index < results.songs.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = scheme.onSurface.copy(alpha = 0.10f),
                                        modifier = Modifier.padding(start = 78.dp, end = 20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                        if (results.albums.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.melodic_server_tab_albums),
                                color = scheme.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            results.albums.forEachIndexed { index, album ->
                                Box(Modifier.padding(horizontal = 20.dp)) {
                                    ServerAlbumRow(
                                        album = album,
                                        palette = palette,
                                        onClick = { onOpenNativeAlbum?.invoke(album) },
                                    )
                                }
                                if (index < results.albums.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = scheme.onSurface.copy(alpha = 0.10f),
                                        modifier = Modifier.padding(start = 78.dp, end = 20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                        if (results.artists.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.melodic_server_tab_artists),
                                color = scheme.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            results.artists.forEachIndexed { index, artist ->
                                Box(Modifier.padding(horizontal = 20.dp)) {
                                    ServerArtistRow(
                                        artist = artist,
                                        palette = palette,
                                        onClick = { onOpenNativeArtist?.invoke(artist) },
                                    )
                                }
                                if (index < results.artists.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = scheme.onSurface.copy(alpha = 0.10f),
                                        modifier = Modifier.padding(start = 78.dp, end = 20.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                activeTab == ServerLibraryTab.ALBUMS -> {
                    val sortedAlbums = remember(albums, sortOrder) {
                        when (sortOrder) {
                            1 -> albums.sortedBy { it.name.lowercase() }
                            2 -> albums.sortedByDescending { it.name.lowercase() }
                            else -> albums
                        }
                    }
                    if (gridView) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        ) {
                            sortedAlbums.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    pair.forEach { album ->
                                        LiquidGlassGridCard(
                                            title = album.name,
                                            subtitle = album.artist,
                                            coverUrl = album.cover,
                                            fallbackIcon = Icons.Rounded.Album,
                                            isCircle = false,
                                            palette = palette,
                                            onClick = { onOpenNativeAlbum?.invoke(album) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        sortedAlbums.forEach { album ->
                            LiquidGlassAlbumRow(
                                album = album,
                                palette = palette,
                                onClick = { onOpenNativeAlbum?.invoke(album) },
                            )
                        }
                    }
                }

                activeTab == ServerLibraryTab.PLAYLISTS -> {
                    val sortedPlaylists = remember(playlists, sortOrder) {
                        when (sortOrder) {
                            1 -> playlists.sortedBy { it.name.lowercase() }
                            2 -> playlists.sortedByDescending { it.name.lowercase() }
                            else -> playlists
                        }
                    }
                    if (gridView) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        ) {
                            sortedPlaylists.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    pair.forEach { playlist ->
                                        LiquidGlassGridCard(
                                            title = playlist.name,
                                            subtitle = stringResource(R.string.melodic_server_tracks_count, playlist.songCount),
                                            coverUrl = playlist.cover,
                                            fallbackIcon = Icons.Rounded.QueueMusic,
                                            isCircle = false,
                                            palette = palette,
                                            onClick = { onOpenNativePlaylist?.invoke(playlist) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        sortedPlaylists.forEach { playlist ->
                            LiquidGlassPlaylistRow(
                                playlist = playlist,
                                palette = palette,
                                onClick = { onOpenNativePlaylist?.invoke(playlist) },
                            )
                        }
                    }
                }

                activeTab == ServerLibraryTab.ARTISTS -> {
                    val sortedArtists = remember(artists, sortOrder) {
                        when (sortOrder) {
                            1 -> artists.sortedBy { it.name.lowercase() }
                            2 -> artists.sortedByDescending { it.name.lowercase() }
                            else -> artists
                        }
                    }
                    if (gridView) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        ) {
                            sortedArtists.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    pair.forEach { artist ->
                                        LiquidGlassGridCard(
                                            title = artist.name,
                                            subtitle = if (artist.albumCount > 0) {
                                                "${artist.albumCount} ${stringResource(R.string.melodic_server_tab_albums).lowercase()}"
                                            } else "",
                                            coverUrl = artist.cover,
                                            fallbackIcon = Icons.Rounded.Person,
                                            isCircle = true,
                                            palette = palette,
                                            onClick = { onOpenNativeArtist?.invoke(artist) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        sortedArtists.forEach { artist ->
                            LiquidGlassArtistRow(
                                artist = artist,
                                palette = palette,
                                onClick = { onOpenNativeArtist?.invoke(artist) },
                            )
                        }
                    }
                }
            }
        }

    }
}

@Composable
private fun LiquidGlassGridCard(
    title: String,
    subtitle: String,
    coverUrl: String?,
    fallbackIcon: ImageVector,
    isCircle: Boolean,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = if (isCircle) CircleShape else RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = if (isCircle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp)
                .clip(shape)
                .background(palette.iconCircleBg)
                .border(0.5.dp, scheme.onSurface.copy(alpha = 0.12f), shape),
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(48.dp),
            )
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = scheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiquidGlassAlbumRow(
    album: Subsonic.Album,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        ServerCoverThumb(
            coverUrl = album.cover,
            fallbackIcon = Icons.Rounded.Album,
            size = 56.dp,
            cornerRadius = 8.dp,
            palette = palette,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                color = scheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = buildString {
                if (album.artist.isNotBlank()) append(album.artist)
                if (album.songCount > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(stringResource(R.string.melodic_server_tracks_count, album.songCount))
                } else if (album.year != null && album.year > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(album.year)
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = scheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LiquidGlassPlaylistRow(
    playlist: Subsonic.Playlist,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        ServerCoverThumb(
            coverUrl = playlist.cover,
            fallbackIcon = Icons.Rounded.QueueMusic,
            size = 56.dp,
            cornerRadius = 8.dp,
            palette = palette,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = scheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.melodic_server_tracks_count, playlist.songCount),
                color = scheme.onSurfaceVariant,
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LiquidGlassArtistRow(
    artist: Subsonic.Artist,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        ServerCoverThumb(
            coverUrl = artist.cover,
            fallbackIcon = Icons.Rounded.Person,
            size = 56.dp,
            cornerRadius = 28.dp,
            palette = palette,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = scheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.albumCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${artist.albumCount} ${stringResource(R.string.melodic_server_tab_albums).lowercase()}",
                    color = scheme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LiquidGlassFilterChip(
    label: String,
    selected: Boolean,
    isLight: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .then(
                if (selected) {
                    Modifier
                        .clip(CircleShape)
                        .background(scheme.onSurface.copy(alpha = 0.18f))
                        .border(0.75.dp, scheme.onSurface.copy(alpha = 0.28f), CircleShape)
                } else {
                    Modifier.liquidGlassControlSurface(
                        shape = CircleShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        useLightOnDarkVeil = !isLight,
                        castShadow = false,
                    )
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) scheme.onBackground else scheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
