package com.music.bitchord.ui.screens

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.music.bitchord.R
import com.music.bitchord.data.LibraryRecentsStore
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.PlaylistCovers
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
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
    SUBSONIC,
    WEBDAV,
    SMB,
}

@Immutable
data class AppleMusicLibraryCategoryItem(
    val category: AppleMusicLibraryCategory,
    @StringRes val titleRes: Int,
    val icon: ImageVector? = null,
    val logo: DrawableResource? = null,
)

@Immutable
sealed interface RecentlyAddedSlot {
    val key: String

    @Immutable
    data class LikedCard(
        val item: ShelfItem,
        val customCoverUri: String?,
    ) : RecentlyAddedSlot {
        override val key: String get() = "liked:${item.browseId ?: item.title}"
    }

    @Immutable
    data class MediaCard(
        val item: ShelfItem,
        val isPinned: Boolean,
        val stableKey: String,
    ) : RecentlyAddedSlot {
        override val key: String get() = stableKey
    }

    @Immutable
    data class Skeleton(val index: Int) : RecentlyAddedSlot {
        override val key: String get() = "skeleton:$index"
    }
}

@Immutable
data class RecentlyAddedRow(
    val key: String,
    val first: RecentlyAddedSlot,
    val second: RecentlyAddedSlot? = null,
)

@Immutable
data class AppleMusicLibraryUiState(
    val categories: List<AppleMusicLibraryCategoryItem>,
    val likedMusicCard: ShelfItem,
    val recentlyAddedItems: List<ShelfItem>,
    val recentRows: List<RecentlyAddedRow>,
    val playlistsShelf: HomeShelf,
    val artistsShelf: HomeShelf,
    val albumsShelf: HomeShelf,
    val podcastsShelf: HomeShelf,
    val songsCoverUrl: String?,
    val pinnedPlaylists: List<String>,
    val signedIn: Boolean,
    val isLoading: Boolean,
    val errorMessage: String?,
) {
    companion object {
        fun initial(
            signedIn: Boolean,
            likedMusicTitle: String,
            likedMusicSubtitle: String,
        ): AppleMusicLibraryUiState = buildAppleMusicLibraryUiState(
            signedIn = signedIn,
            libraryState = UiState.Loading,
            savedPlaylistItems = emptyList(),
            deviceItems = emptyList(),
            downloadedReleases = emptyList(),
            hasRadioFavorites = false,
            spotifyConnected = false,
            showCacheFolder = false,
            pinnedPlaylists = emptyList(),
            webdavConfigured = false,
            smbConfigured = false,
            recentTimestamps = emptyMap(),
            playlistCovers = emptyMap(),
            likedMusicTitle = likedMusicTitle,
            likedMusicSubtitle = likedMusicSubtitle,
        )
    }
}

/**
 * Pure state builder intended to execute off the main thread (e.g. inside a
 * reactive `Flow` on `Dispatchers.Default` in `MainViewModel`). Performs all
 * conditional category evaluation, collection deduplication, chronological
 * "Recently Added" sorting, and 2-column row chunking with stable unique keys.
 */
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
    subsonicConnected: Boolean = false,
    recentTimestamps: Map<String, Long> = emptyMap(),
    playlistCovers: Map<String, Uri> = emptyMap(),
    likedMusicTitle: String,
    likedMusicSubtitle: String,
): AppleMusicLibraryUiState {
    val categories = buildList(14) {
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.PLAYLISTS, R.string.library_category_playlists, icon = SfIcons.PlaylistPlay))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.ARTISTS, R.string.library_category_artists, icon = SfIcons.Artist))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.ALBUMS, R.string.library_category_albums, icon = SfIcons.Album))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SONGS, R.string.library_category_songs, icon = SfIcons.MusicNote))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.FAVORITES, R.string.library_category_favorites, icon = SfIcons.Heart))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.DOWNLOADS, R.string.library_category_downloads, icon = SfIcons.Download))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.STATS, R.string.library_category_stats, icon = SfIcons.BarChart))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.PODCASTS, R.string.library_category_podcasts, icon = Icons.Rounded.Podcasts))
        add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.LOCAL_MUSIC, R.string.library_category_local_music, icon = SfIcons.Folder))
        if (spotifyConnected) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SPOTIFY, R.string.spotify, logo = Res.drawable.spotify_logo))
        }
        if (showCacheFolder) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.CACHED, R.string.library_category_cached, icon = Icons.Rounded.Storage))
        }
        if (hasRadioFavorites) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.FAVORITE_STATIONS, R.string.library_category_favorite_stations, icon = Icons.Rounded.Radio))
        }
        if (subsonicConnected) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SUBSONIC, R.string.melodic_server_title, icon = Icons.Rounded.Dns))
        }
        if (webdavConfigured) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.WEBDAV, R.string.webdav, icon = Icons.Rounded.Cloud))
        }
        if (smbConfigured) {
            add(AppleMusicLibraryCategoryItem(AppleMusicLibraryCategory.SMB, R.string.smb, icon = Icons.Rounded.Lan))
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
        .filterNot { release ->
            release.playlist || Downloads.isSyntheticSystemPlaylist(release.id, release.title, release.subtitle)
        }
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
    val userOnlyPlaylists = mergedPlaylists.filterNot { item ->
        item.isAppleMusicExcludedPlaylistCard() ||
            Downloads.isSyntheticSystemPlaylist(item.browseId.orEmpty(), item.title, item.subtitle)
    }
    val mergedArtists = (rawArtists + rawSubscriptions).distinctBy { it.browseId ?: it.title.lowercase() }
    val mergedAlbums = (rawAlbums + downloadedAlbumItems).distinctByNormalizedKey()
    val mergedPodcasts = rawPodcasts.distinctBy { it.browseId ?: it.title.lowercase() }

    val existingLikedItem = rawPlaylists.firstOrNull { it.isLikedMusicItem() }
    val likedMusicCard = if (signedIn) {
        ShelfItem(
            title = likedMusicTitle,
            subtitle = existingLikedItem?.subtitle?.takeIf { it.isNotBlank() } ?: likedMusicSubtitle,
            thumbnailUrl = existingLikedItem?.thumbnailUrl,
            videoId = null,
            browseId = YtMusicRepository.LIKED_MUSIC,
        )
    } else {
        ShelfItem(
            title = likedMusicTitle,
            subtitle = likedMusicSubtitle,
            thumbnailUrl = null,
            videoId = null,
            browseId = OfflinePlaylists.PREFIX + OfflinePlaylists.LIKED_ID,
        )
    }
    val likedCustomCoverUri = likedMusicCard.browseId
        ?.let { PlaylistCovers.coverUriFrom(playlistCovers, it)?.toString() }

    val recentPlaylistsPool = userOnlyPlaylists
        .filterNot { it.isSystemFolderItem() }
    val recentAlbumsPool = rawAlbums
        .filterNot { it.isSystemFolderItem() }
    val applePlaylistTitles = recentPlaylistsPool
        .filter { it.appleMusicPlaylistId() != null }
        .mapTo(HashSet()) { it.titleSubtitleKey() }
    val libraryReleaseIds = (recentAlbumsPool + recentPlaylistsPool)
        .mapNotNullTo(HashSet()) { item ->
            item.browseId?.let { PlaylistCovers.normalizePlaylistId(it) }
        }
    val recentDevicePool = deviceItems
        .filterNot { item ->
            if (item.isAppleMusicExcludedPlaylistCard() || item.isSystemFolderItem()) return@filterNot true
            val recordId = item.browseId?.let(Downloads::recordIdOf)
            val appleId = item.appleMusicPlaylistId(recordId)
            if (appleId != null || item.titleSubtitleKey() in applePlaylistTitles) return@filterNot true
            val downloadedId = recordId ?: return@filterNot false
            if (Downloads.isSyntheticSystemPlaylist(downloadedId, item.title, item.subtitle)) return@filterNot true
            PlaylistCovers.normalizePlaylistId(downloadedId) in libraryReleaseIds
        }

    // Unified pool combining playlists, saved albums, and local/downloaded collections
    // without giving fixed priority to playlists over albums. Sorted strictly descending
    // by recorded bookmarkedAt/addedAt timestamp, falling back to natural feed position
    // for pre-existing items that have not been bookmarked locally yet.
    val unifiedByKey = LinkedHashMap<String, RecentCandidate>()
    fun addPool(items: List<ShelfItem>, sourceOrder: Int) {
        items.forEachIndexed { index, item ->
            val key = item.recentIdentityKey()
            val addedAt = LibraryRecentsStore.timestampFor(recentTimestamps, item.browseId, item.title)
            val existing = unifiedByKey[key]
            if (existing == null) {
                unifiedByKey[key] = RecentCandidate(
                    key = key,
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

    val sortedCandidates = unifiedByKey.values.sortedWith(
        compareByDescending<RecentCandidate> { it.addedAt }
            .thenBy { it.feedPosition }
            .thenBy { it.sourceOrder },
    )
    val recentlyAddedItems = sortedCandidates.map { it.item }

    val isLoading = signedIn && libraryState is UiState.Loading
    val pinnedSet = pinnedPlaylists.toHashSet()
    val slots = buildList<RecentlyAddedSlot>(
        1 + if (isLoading && sortedCandidates.isEmpty()) SKELETON_SLOT_COUNT else sortedCandidates.size,
    ) {
        add(RecentlyAddedSlot.LikedCard(item = likedMusicCard, customCoverUri = likedCustomCoverUri))
        if (isLoading && sortedCandidates.isEmpty()) {
            repeat(SKELETON_SLOT_COUNT) { idx ->
                add(RecentlyAddedSlot.Skeleton(idx))
            }
        } else {
            sortedCandidates.forEach { candidate ->
                val browseId = candidate.item.browseId
                add(
                    RecentlyAddedSlot.MediaCard(
                        item = candidate.item,
                        isPinned = browseId != null && (
                            browseId in pinnedSet ||
                                Downloads.recordIdOf(browseId)?.let { it in pinnedSet } == true ||
                                Downloads.pageIdFor(browseId) in pinnedSet
                            ),
                        stableKey = "media:${candidate.key}",
                    ),
                )
            }
        }
    }

    val recentRows = buildList<RecentlyAddedRow>((slots.size + 1) / 2) {
        var idx = 0
        while (idx < slots.size) {
            val first = slots[idx]
            val second = if (idx + 1 < slots.size) slots[idx + 1] else null
            add(
                RecentlyAddedRow(
                    key = "am_recent_row_${first.key}_${second?.key ?: "empty"}",
                    first = first,
                    second = second,
                ),
            )
            idx += 2
        }
    }

    val songsCoverUrl = libraryData?.let { page ->
        page.librarySongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            ?: page.likedSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    }

    return AppleMusicLibraryUiState(
        categories = categories,
        likedMusicCard = likedMusicCard,
        recentlyAddedItems = recentlyAddedItems,
        recentRows = recentRows,
        playlistsShelf = HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, userOnlyPlaylists),
        artistsShelf = HomeShelf(YtMusicRepository.ARTISTS_SHELF, mergedArtists),
        albumsShelf = HomeShelf(YtMusicRepository.ALBUMS_SHELF, mergedAlbums),
        podcastsShelf = HomeShelf(YtMusicRepository.PODCASTS_SHELF, mergedPodcasts),
        songsCoverUrl = songsCoverUrl,
        pinnedPlaylists = pinnedPlaylists,
        signedIn = signedIn,
        isLoading = isLoading,
        errorMessage = (libraryState as? UiState.Error)?.message?.takeIf { signedIn },
    )
}

private data class RecentCandidate(
    val key: String,
    val item: ShelfItem,
    val addedAt: Long,
    val feedPosition: Int,
    val sourceOrder: Int,
)

private const val SKELETON_SLOT_COUNT = 5

private val NEW_EPISODES_TITLES = setOf(
    "new episodes",
    "nuevos episodios",
    "nuevas episodios",
    "episodios nuevos",
    "new podcasts",
    "nuevos capítulos",
    "nuevos capitulos",
    "episodes for later",
    "episodios para después",
    "episodios para despues",
)

private val SYSTEM_FOLDER_BROWSE_IDS = setOf(
    "local:downloads",
    "local:all",
    CACHE_FOLDER_BROWSE_ID,
    SPOTIFY_BROWSE_ID,
    RADIO_FAVORITES_BROWSE_ID,
    com.music.bitchord.data.webdav.WebDavConfig.BROWSE_ID,
    com.music.bitchord.data.smb.SmbConfig.BROWSE_ID,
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

/** Prefer the Apple catalog identity shared by remote and on-device aliases. */
private fun ShelfItem.recentIdentityKey(): String = appleMusicPlaylistId()?.let {
    "apple:${it.trim().lowercase()}"
} ?: normalizedKey()

private fun ShelfItem.appleMusicPlaylistId(recordId: String? = null): String? {
    val ids = listOfNotNull(browseId, recordId)
    return ids.firstNotNullOfOrNull { id ->
        PlaylistMotionStore.getApplePlaylistId(id)
            ?: LocalPlaylistStore.getPlaylist(id)?.applePlaylistId
            ?: id.removePrefix("apple:playlist:").takeIf { id.startsWith("apple:playlist:") }
    }?.takeIf(String::isNotBlank)
}

private fun ShelfItem.titleSubtitleKey(): String =
    "${title.trim().lowercase()}|${subtitle.trim().lowercase()}"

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
    return title.trim().lowercase() in NEW_EPISODES_TITLES
}

private fun ShelfItem.isSystemFolderItem(): Boolean = browseId in SYSTEM_FOLDER_BROWSE_IDS
