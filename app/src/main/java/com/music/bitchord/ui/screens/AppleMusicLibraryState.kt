package com.music.bitchord.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.LibraryRecentsStore
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.ui.icons.SfIcons
import org.jetbrains.compose.resources.DrawableResource

/** Ordered categories shown in the Apple Music style Library screen. */
enum class AppleMusicLibraryCategory {
    PLAYLISTS,
    ARTISTS,
    ALBUMS,
    SONGS,
    FAVORITES,
    DOWNLOADS,
    STATS,
    PODCASTS,
    LOCAL_MUSIC,
    SPOTIFY,
    CACHED,
    FAVORITE_STATIONS,
    WEBDAV,
    SMB,
}

@Immutable
data class AppleMusicLibraryCategoryItem(
    val category: AppleMusicLibraryCategory,
    val title: String,
    val icon: ImageVector? = null,
    val logo: DrawableResource? = null,
)

@Immutable
data class AppleMusicLibraryLabels(
    val playlists: String,
    val artists: String,
    val albums: String,
    val songs: String,
    val favorites: String,
    val downloads: String,
    val stats: String,
    val podcasts: String,
    val localMusic: String,
    val spotify: String,
    val cached: String,
    val favoriteStations: String,
    val webdav: String,
    val smb: String,
    val likedMusicTitle: String,
    val likedMusicSubtitle: String,
)

@Immutable
data class AppleMusicLibraryUiState(
    val categories: List<AppleMusicLibraryCategoryItem>,
    val likedMusicCard: ShelfItem,
    val recentlyAddedItems: List<ShelfItem>,
    val playlistsShelf: HomeShelf,
    val artistsShelf: HomeShelf,
    val albumsShelf: HomeShelf,
    val podcastsShelf: HomeShelf,
    val songsCoverUrl: String?,
    val pinnedPlaylists: List<String>,
    val signedIn: Boolean,
    val isLoading: Boolean,
    val errorMessage: String?,
)

@Composable
fun rememberAppleMusicLibraryUiState(
    signedIn: Boolean,
    libraryState: UiState<LibraryPage>,
    savedPlaylistItems: List<ShelfItem>,
    deviceItems: List<ShelfItem>,
    downloadedReleases: List<SavedCollection>,
    hasRadioFavorites: Boolean,
): AppleMusicLibraryUiState {
    val spotifySpdcToken by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val pinnedPlaylists by AppSettings.pinnedPlaylists.collectAsStateWithLifecycle()
    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val recentTimestamps by LibraryRecentsStore.timestamps.collectAsStateWithLifecycle()

    val labels = AppleMusicLibraryLabels(
        playlists = stringResource(R.string.library_category_playlists),
        artists = stringResource(R.string.library_category_artists),
        albums = stringResource(R.string.library_category_albums),
        songs = stringResource(R.string.library_category_songs),
        favorites = stringResource(R.string.library_category_favorites),
        downloads = stringResource(R.string.library_category_downloads),
        stats = stringResource(R.string.library_category_stats),
        podcasts = stringResource(R.string.library_category_podcasts),
        localMusic = stringResource(R.string.library_category_local_music),
        spotify = stringResource(R.string.spotify),
        cached = stringResource(R.string.library_category_cached),
        favoriteStations = stringResource(R.string.library_category_favorite_stations),
        webdav = stringResource(R.string.webdav),
        smb = stringResource(R.string.smb),
        likedMusicTitle = stringResource(R.string.library_liked_music),
        likedMusicSubtitle = stringResource(R.string.library_liked_music_subtitle),
    )

    val spotifyConnected = spotifySpdcToken.isNotBlank()
    val webdavConfigured = webdavUrl.isNotBlank()
    val smbConfigured = smbHost.isNotBlank() && smbShare.isNotBlank()

    return remember(
        signedIn,
        libraryState,
        savedPlaylistItems,
        deviceItems,
        downloadedReleases,
        hasRadioFavorites,
        spotifyConnected,
        showCacheFolder,
        pinnedPlaylists,
        webdavConfigured,
        smbConfigured,
        recentTimestamps,
        labels,
    ) {
        buildAppleMusicLibraryUiState(
            signedIn = signedIn,
            libraryState = libraryState,
            savedPlaylistItems = savedPlaylistItems,
            deviceItems = deviceItems,
            downloadedReleases = downloadedReleases,
            hasRadioFavorites = hasRadioFavorites,
            spotifyConnected = spotifyConnected,
            showCacheFolder = showCacheFolder,
            pinnedPlaylists = pinnedPlaylists,
            webdavConfigured = webdavConfigured,
            smbConfigured = smbConfigured,
            recentTimestamps = recentTimestamps,
            labels = labels,
        )
    }
}

fun buildAppleMusicLibraryUiState(
    signedIn: Boolean,
    libraryState: UiState<LibraryPage>,
    savedPlaylistItems: List<ShelfItem>,
    deviceItems: List<ShelfItem>,
    downloadedReleases: List<SavedCollection>,
    hasRadioFavorites: Boolean,
    spotifyConnected: Boolean,
    showCacheFolder: Boolean,
    pinnedPlaylists: List<String>,
    webdavConfigured: Boolean,
    smbConfigured: Boolean,
    recentTimestamps: Map<String, Long> = emptyMap(),
    labels: AppleMusicLibraryLabels,
): AppleMusicLibraryUiState {
    val categories = buildList {
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.PLAYLISTS, labels.playlists, icon = SfIcons.PlaylistPlay))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.ARTISTS, labels.artists, icon = SfIcons.Artist))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.ALBUMS, labels.albums, icon = SfIcons.Album))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SONGS, labels.songs, icon = SfIcons.MusicNote))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.FAVORITES, labels.favorites, icon = SfIcons.Heart))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.DOWNLOADS, labels.downloads, icon = SfIcons.Download))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.STATS, labels.stats, icon = SfIcons.BarChart))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.PODCASTS, labels.podcasts, icon = Icons.Rounded.Podcasts))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.LOCAL_MUSIC, labels.localMusic, icon = SfIcons.Folder))
        if (spotifyConnected) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SPOTIFY, labels.spotify, logo = Res.drawable.spotify_logo))
        }
        if (showCacheFolder) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.CACHED, labels.cached, icon = Icons.Rounded.Storage))
        }
        if (hasRadioFavorites) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.FAVORITE_STATIONS, labels.favoriteStations, icon = Icons.Rounded.Radio))
        }
        if (webdavConfigured) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.WEBDAV, labels.webdav, icon = Icons.Rounded.Cloud))
        }
        if (smbConfigured) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SMB, labels.smb, icon = Icons.Rounded.Lan))
        }
    }

    val libraryData = (libraryState as? UiState.Success)?.data
    val shelves = libraryData?.shelves.orEmpty()

    val rawPlaylists = shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items.orEmpty()
    val rawAlbums = shelves.firstOrNull { it.title == YtMusicRepository.ALBUMS_SHELF }?.items.orEmpty()
    val rawArtists = shelves.firstOrNull { it.title == YtMusicRepository.ARTISTS_SHELF }?.items.orEmpty()
    val rawSubscriptions = shelves.firstOrNull { it.title == YtMusicRepository.SUBSCRIPTIONS_SHELF }?.items.orEmpty()
    val rawPodcasts = shelves.firstOrNull { it.title == YtMusicRepository.PODCASTS_SHELF }?.items.orEmpty()

    val downloadedAlbumItems = downloadedReleases
        .filter { !it.playlist }
        .map { release ->
            ShelfItem(
                title = release.title,
                subtitle = release.subtitle,
                thumbnailUrl = release.thumbnailUrl,
                videoId = null,
                browseId = Downloads.pageIdFor(release.id),
            )
        }

    val mergedPlaylists = (savedPlaylistItems + rawPlaylists).distinctByNormalizedKey()
    val userOnlyPlaylists = mergedPlaylists.filterNot { it.isAppleMusicExcludedPlaylistCard() }
    val mergedArtists = (rawArtists + rawSubscriptions).distinctBy { it.browseId ?: it.title.lowercase() }
    val mergedAlbums = (rawAlbums + downloadedAlbumItems).distinctByNormalizedKey()
    val mergedPodcasts = rawPodcasts.distinctBy { it.browseId ?: it.title.lowercase() }

    val existingLikedItem = rawPlaylists.firstOrNull { it.isLikedMusicItem() }
    val likedMusicCard = if (signedIn) {
        ShelfItem(
            title = labels.likedMusicTitle,
            subtitle = existingLikedItem?.subtitle?.takeIf { it.isNotBlank() } ?: labels.likedMusicSubtitle,
            thumbnailUrl = existingLikedItem?.thumbnailUrl,
            videoId = null,
            browseId = YtMusicRepository.LIKED_MUSIC,
        )
    } else {
        ShelfItem(
            title = labels.likedMusicTitle,
            subtitle = labels.likedMusicSubtitle,
            thumbnailUrl = null,
            videoId = null,
            browseId = OfflinePlaylists.PREFIX + OfflinePlaylists.LIKED_ID,
        )
    }

    val recentPlaylistsPool = mergedPlaylists
        .filterNot { it.isAppleMusicExcludedPlaylistCard() || it.isSystemFolderItem() }
    val recentAlbumsPool = rawAlbums
        .filterNot { it.isSystemFolderItem() }
    val recentDevicePool = deviceItems
        .filterNot { it.isAppleMusicExcludedPlaylistCard() || it.isSystemFolderItem() }

    // Unified pool combining playlists, saved albums, and local/downloaded collections
    // without giving fixed priority to playlists over albums. Sorted strictly descending
    // by recorded bookmarkedAt/addedAt timestamp, falling back to natural feed position
    // for pre-existing items that have not been bookmarked locally yet.
    val unifiedByKey = LinkedHashMap<String, RecentCandidate>()
    fun addPool(items: List<ShelfItem>, sourceOrder: Int) {
        items.forEachIndexed { index, item ->
            val key = item.normalizedKey()
            val addedAt = LibraryRecentsStore.timestampFor(recentTimestamps, item.browseId, item.title)
            val existing = unifiedByKey[key]
            if (existing == null) {
                unifiedByKey[key] = RecentCandidate(
                    item = item,
                    addedAt = addedAt,
                    feedPosition = index,
                    sourceOrder = sourceOrder,
                )
            } else if (addedAt > existing.addedAt) {
                unifiedByKey[key] = existing.copy(addedAt = addedAt)
            }
        }
    }
    addPool(recentAlbumsPool, sourceOrder = 0)
    addPool(recentPlaylistsPool, sourceOrder = 1)
    addPool(recentDevicePool, sourceOrder = 2)

    val recentlyAddedItems = unifiedByKey.values
        .sortedWith(
            compareByDescending<RecentCandidate> { it.addedAt }
                .thenBy { it.feedPosition }
                .thenBy { it.sourceOrder },
        )
        .map { it.item }

    val songsCoverUrl = libraryData?.let { page ->
        page.librarySongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            ?: page.likedSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    }

    return AppleMusicLibraryUiState(
        categories = categories,
        likedMusicCard = likedMusicCard,
        recentlyAddedItems = recentlyAddedItems,
        playlistsShelf = HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, userOnlyPlaylists),
        artistsShelf = HomeShelf(YtMusicRepository.ARTISTS_SHELF, mergedArtists),
        albumsShelf = HomeShelf(YtMusicRepository.ALBUMS_SHELF, mergedAlbums),
        podcastsShelf = HomeShelf(YtMusicRepository.PODCASTS_SHELF, mergedPodcasts),
        songsCoverUrl = songsCoverUrl,
        pinnedPlaylists = pinnedPlaylists,
        signedIn = signedIn,
        isLoading = signedIn && libraryState is UiState.Loading,
        errorMessage = (libraryState as? UiState.Error)?.message?.takeIf { signedIn },
    )
}

private data class RecentCandidate(
    val item: ShelfItem,
    val addedAt: Long,
    val feedPosition: Int,
    val sourceOrder: Int,
)

private fun List<ShelfItem>.distinctByNormalizedKey(): List<ShelfItem> {
    val seen = HashSet<String>(size)
    return filter { seen.add(it.normalizedKey()) }
}

private fun ShelfItem.normalizedKey(): String {
    val id = browseId?.trim()?.takeIf { it.isNotEmpty() }
    return if (id != null) {
        id.removePrefix("VL").lowercase()
    } else {
        "title:${title.trim().lowercase()}"
    }
}

internal fun ShelfItem.isAppleMusicExcludedPlaylistCard(): Boolean =
    isLikedMusicItem() || isNewEpisodesItem()

private fun ShelfItem.isLikedMusicItem(): Boolean {
    val id = browseId?.trim() ?: return false
    return id.removePrefix("VL").equals(YtMusicRepository.LIKED_MUSIC.removePrefix("VL"), ignoreCase = true) ||
        OfflinePlaylists.isLikedPage(id)
}

private fun ShelfItem.isNewEpisodesItem(): Boolean {
    val id = browseId?.trim()?.removePrefix("VL")
    if (id.equals("SE", ignoreCase = true)) return true
    return title.trim().lowercase() in setOf(
        "new episodes", "nuevos episodios", "nuevas episodios", "episodios nuevos",
        "new podcasts", "nuevos capítulos", "nuevos capitulos",
        "episodes for later", "episodios para después", "episodios para despues",
    )
}

private fun ShelfItem.isSystemFolderItem(): Boolean = browseId in setOf(
    "local:downloads",
    "local:all",
    CACHE_FOLDER_BROWSE_ID,
    SPOTIFY_BROWSE_ID,
    RADIO_FAVORITES_BROWSE_ID,
    com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID,
    com.music.bitchord.data.smb.SmbConfig.BROWSE_ID,
)
