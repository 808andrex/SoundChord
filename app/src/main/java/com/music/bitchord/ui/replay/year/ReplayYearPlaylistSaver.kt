package com.music.bitchord.ui.replay.year

import android.content.Context
import android.util.Log
import com.music.bitchord.R
import com.music.bitchord.data.PlaylistCovers
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.backup.BackupFrequency
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.spotify.LocalPlaylist
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.data.stats.ListeningStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Hybrid playlist builder & saver for the annual Replay '26 playlist in SoundChord.
 *
 * - Signed in to YouTube Music: looks up the user's personalized "<year> Recap" playlist
 *   in their library / personalized results, extracts its tracks and supplements them with
 *   local Top 50 listening stats when needed, then saves under the unified SoundChord cover
 *   (`R.drawable.cover_replay_26`) and title (`Replay ’26`).
 * - Signed out or no remote Recap found: creates the playlist locally with the user's Top 50
 *   tracks from [ListeningStats.year] using the same unified cover (`R.drawable.cover_replay_26`).
 */
object ReplayYearPlaylistSaver {

    private const val TAG = "ReplayPlaylistSaver"
    private const val MAX_LOCAL_TRACKS = 50
    private const val MAX_COMBINED_TRACKS = 100
    private const val REMOTE_TIMEOUT_MS = 8_000L

    fun playlistId(year: Int): String = LocalPlaylistStore.replayYearId(year)

    fun playlistBrowseId(year: Int): String = "local:playlist:${playlistId(year)}"

    fun playlistTitle(year: Int): String =
        "Replay ’${(year % 100).toString().padStart(2, '0')}"

    fun staticCoverUri(context: Context, year: Int = 2026): String =
        PlaylistCovers.getCoverUri(context, playlistId(year))?.toString().orEmpty()

    /**
     * Ensures `R.drawable.cover_replay_26` is exported as a real JPEG file inside
     * `filesDir/playlist_covers/` for [playlistId] and returns its `file://` URI.
     */
    suspend fun ensureLocalCoverFile(context: Context, playlistId: String): String? {
        PlaylistCovers.getCoverUri(context, playlistId)?.toString()?.let { return it }
        return PlaylistCovers.saveDrawable(context, playlistId, R.drawable.cover_replay_26)?.toString()
    }

    fun isDriveBackupActive(): Boolean {
        val s = DriveBackup.settings.value
        return s.account != null &&
            !s.needsDevice &&
            !s.needsSignIn &&
            s.frequency != BackupFrequency.OFF
    }

    fun existingPlaylist(year: Int): LocalPlaylist? =
        LocalPlaylistStore.playlists.value.firstOrNull { LocalPlaylistStore.replayYearOf(it) == year }

    suspend fun saveToLibrary(context: Context, year: ReplayYear): LocalPlaylist = withContext(Dispatchers.IO) {
        val targetYear = year.year
        val localTopSongs = year.data.summary.songs
            .take(MAX_LOCAL_TRACKS)
            .map { it.song }
            .ifEmpty {
                ListeningStats.year(targetYear).summary.songs
                    .take(MAX_LOCAL_TRACKS)
                    .map { it.song }
            }

        val remoteRecapSongs = if (!Innertube.cookie.isNullOrBlank()) {
            withTimeoutOrNull(REMOTE_TIMEOUT_MS) {
                fetchRemoteRecapTracks(targetYear)
            }.orEmpty()
        } else {
            emptyList()
        }

        val mergedSongs = buildList {
            val seen = HashSet<String>()
            fun appendUnique(song: Song) {
                if (song.videoId.isBlank() || size >= MAX_COMBINED_TRACKS) return
                if (seen.add(song.videoId)) add(song)
            }
            remoteRecapSongs.forEach(::appendUnique)
            if (size < MAX_LOCAL_TRACKS) {
                localTopSongs.forEach { song ->
                    if (size < MAX_LOCAL_TRACKS) appendUnique(song)
                }
            }
        }

        val id = playlistId(targetYear)
        val coverUri = PlaylistCovers.saveDrawable(context, id, R.drawable.cover_replay_26)?.toString()
            ?: PlaylistCovers.getCoverUri(context, id)?.toString()
        val title = playlistTitle(targetYear)
        val description = context.getString(R.string.replay_year_playlist_description, targetYear.toString())

        val saved = LocalPlaylistStore.savePlaylist(
            title = title,
            songs = mergedSongs,
            coverUrl = coverUri,
            staticCoverUri = coverUri,
            author = "SoundChord",
            description = description,
            fixedId = id,
        )

        // If Google Drive backup is active, push the updated playlist + cover silently in background.
        if (isDriveBackupActive()) {
            DriveBackup.syncSilently(context.applicationContext)
        }
        saved
    }

    private suspend fun fetchRemoteRecapTracks(year: Int): List<Song> {
        val browseId = findRemoteRecapBrowseId(year) ?: return emptyList()
        val firstPage = runCatching { YtMusicRepository.browseSongs(browseId).getOrNull() }.getOrNull()
            ?: return emptyList()
        val tracks = ArrayList<Song>(firstPage.songs)
        val token = firstPage.continuation
        if (tracks.size < MAX_LOCAL_TRACKS && !token.isNullOrBlank()) {
            runCatching { YtMusicRepository.moreSongs(token).getOrNull() }
                .getOrNull()
                ?.songs
                ?.let { tracks.addAll(it) }
        }
        Log.d(TAG, "Loaded ${tracks.size} remote Recap tracks for $year from $browseId")
        return tracks.take(MAX_COMBINED_TRACKS)
    }

    private suspend fun findRemoteRecapBrowseId(year: Int): String? {
        val yearStr = year.toString()

        // 1. Check all playlists in the user's YouTube Music library (includes saved/auto-generated Recaps)
        val libraryItems = runCatching { YtMusicRepository.libraryPlaylists().getOrNull() }.getOrNull().orEmpty()
        libraryItems.firstOrNull { item ->
            !item.browseId.isNullOrBlank() && matchesRecapTitle(item.title, yearStr)
        }?.browseId?.let { return it }

        // 2. Check user-created / editable playlists
        val userItems = runCatching { YtMusicRepository.userPlaylists().getOrNull() }.getOrNull().orEmpty()
        userItems.firstOrNull { playlist ->
            matchesRecapTitle(playlist.title, yearStr)
        }?.browseId?.let { return it }

        // 3. Personalized library search for "<year> Recap"
        val librarySearch = runCatching {
            YtMusicRepository.searchPage("$yearStr Recap", SearchFilter.LIBRARY, anonymous = false).getOrNull()
        }.getOrNull()?.rows.orEmpty()
        librarySearch
            .filterIsInstance<SearchResult.Browse>()
            .firstOrNull { result ->
                result.item.type == BrowseType.PLAYLIST && matchesRecapTitle(result.item.title, yearStr)
            }?.item?.browseId?.let { return it }

        return null
    }

    private fun matchesRecapTitle(title: String, yearStr: String): Boolean {
        val normalized = title.trim().lowercase(Locale.ROOT)
        if (yearStr !in normalized) return false
        return normalized.contains("recap") || normalized.contains("resumen")
    }
}
