package com.music.bitchord.data.spotify

import android.content.Context
import android.net.Uri
import android.content.SharedPreferences
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.PlaylistCovers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class LocalPlaylist(
    val id: String,
    val title: String,
    val songs: List<Song>,
    val customCoverUri: String? = null,
    val motionVideoUrl: String? = null,
    val coverUrl: String? = null,
    val applePlaylistId: String? = null,
    val storefront: String? = null,
    val description: String? = null,
    val author: String? = null,
) {
    val browseId: String get() = "local:playlist:$id"
}

object LocalPlaylistStore {
    private const val PREF_NAME = "bitchord_local_playlists"
    private const val KEY_PLAYLISTS = "playlists_json"
    private const val KEY_REPLAY_COVER_VERSION = "replay_cover_version"
    private const val CURRENT_REPLAY_COVER_VERSION = 3

    const val REPLAY_YEAR_ID_PREFIX = "replay_year_"
    private const val REPLAY_LEGACY_ID_PREFIX = "replay_"
    private val REPLAY_TITLE_REGEX = Regex("""^replay[\s’'`]*(\d{2}|\d{4})$""", RegexOption.IGNORE_CASE)

    fun replayYearId(year: Int): String = "$REPLAY_YEAR_ID_PREFIX$year"

    /** Extracts the 4-digit year from canonical (`replay_year_2026`) or legacy (`replay_2026`) IDs. */
    fun replayYearOfId(id: String?): Int? {
        if (id.isNullOrBlank()) return null
        val clean = id.trim().removePrefix("local:playlist:").removePrefix("VL")
        val suffix = when {
            clean.startsWith(REPLAY_YEAR_ID_PREFIX) -> clean.removePrefix(REPLAY_YEAR_ID_PREFIX)
            clean.startsWith(REPLAY_LEGACY_ID_PREFIX) -> clean.removePrefix(REPLAY_LEGACY_ID_PREFIX)
            else -> return null
        }
        return suffix.toIntOrNull()?.takeIf { it in 2020..2100 }
    }

    /** Matches titles like `Replay ’26`, `Replay '26`, or `Replay 2026` and returns the 4-digit year. */
    fun replayYearOfTitle(title: String?): Int? {
        if (title.isNullOrBlank()) return null
        val match = REPLAY_TITLE_REGEX.matchEntire(title.trim()) ?: return null
        val num = match.groupValues[1].toIntOrNull() ?: return null
        val year = if (num < 100) 2000 + num else num
        return year.takeIf { it in 2020..2100 }
    }

    fun replayYearOf(playlist: LocalPlaylist): Int? =
        replayYearOfId(playlist.id) ?: replayYearOfTitle(playlist.title)

    fun isReplayAnnualId(id: String?): Boolean = replayYearOfId(id) != null

    private fun mergeUniqueSongs(primary: List<Song>, secondary: List<Song>, maxSize: Int = 100): List<Song> {
        val seen = HashSet<String>()
        return buildList {
            for (song in primary) {
                if (song.videoId.isNotBlank() && seen.add(song.videoId) && size < maxSize) add(song)
            }
            for (song in secondary) {
                if (song.videoId.isNotBlank() && seen.add(song.videoId) && size < maxSize) add(song)
            }
        }
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var coverObserverStarted = false

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists = _playlists.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        PlaylistCovers.init(appContext)
        com.music.bitchord.data.canvas.PlaylistMotionStore.init(appContext)
        prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        load()
        repairReplayPlaylistsIfNeeded()
        if (!coverObserverStarted) {
            coverObserverStarted = true
            scope.launch {
                PlaylistCovers.covers.collect { covers ->
                    val updated = _playlists.value.map { playlist ->
                        val resolved = covers[PlaylistCovers.normalizePlaylistId(playlist.id)]?.toString()
                        playlist.copy(
                            customCoverUri = resolved,
                            coverUrl = if (replayYearOf(playlist) != null && resolved != null) resolved else playlist.coverUrl,
                        )
                    }
                    if (updated != _playlists.value) {
                        _playlists.value = updated
                        persist(updated)
                    }
                }
            }
        }
    }

    /**
     * Repairs and migrates any persisted annual Replay playlist (`replay_year_*` / legacy `replay_*`)
     * so its ID is canonical (`replay_year_<year>`), its author is `"SoundChord"`, and its static
     * cover is exported from `R.drawable.cover_replay_26` to a real `file://` JPEG inside
     * `filesDir/playlist_covers/` without requiring the user to clear app data.
     */
    private fun repairReplayPlaylistsIfNeeded() {
        if (!this::appContext.isInitialized || !this::prefs.isInitialized) return
        val hasReplayPlaylists = _playlists.value.any { replayYearOf(it) != null }
        if (!hasReplayPlaylists) return
        val storedVersion = prefs.getInt(KEY_REPLAY_COVER_VERSION, 0)
        val forceRefreshCover = storedVersion < CURRENT_REPLAY_COVER_VERSION
        val needsRepair = forceRefreshCover || _playlists.value.any { playlist ->
            val year = replayYearOf(playlist) ?: return@any false
            val canonicalId = replayYearId(year)
            playlist.id != canonicalId ||
                playlist.author.isNullOrBlank() ||
                playlist.customCoverUri.isNullOrBlank() ||
                playlist.customCoverUri.startsWith("android.resource://") ||
                playlist.coverUrl.isNullOrBlank() ||
                playlist.coverUrl.startsWith("android.resource://") ||
                PlaylistCovers.getCoverUri(appContext, canonicalId) == null
        }
        if (!needsRepair) return
        scope.launch(Dispatchers.IO) {
            val repairedByYear = mutableMapOf<Int, String>()
            for (playlist in _playlists.value) {
                val year = replayYearOf(playlist) ?: continue
                val canonicalId = replayYearId(year)
                val existing = if (forceRefreshCover) null else PlaylistCovers.getCoverUri(appContext, canonicalId)?.toString()
                val fileUri = existing
                    ?: PlaylistCovers.saveDrawable(appContext, canonicalId, R.drawable.cover_replay_26)?.toString()
                if (fileUri != null) {
                    repairedByYear[year] = fileUri
                }
                val legacyId = "$REPLAY_LEGACY_ID_PREFIX$year"
                if (legacyId != canonicalId) {
                    PlaylistCovers.delete(appContext, legacyId)
                }
            }
            if (repairedByYear.isEmpty()) return@launch
            prefs.edit().putInt(KEY_REPLAY_COVER_VERSION, CURRENT_REPLAY_COVER_VERSION).apply()
            val updated = _playlists.value.map { playlist ->
                val year = replayYearOf(playlist) ?: return@map playlist
                val canonicalId = replayYearId(year)
                val fixed = repairedByYear[year] ?: return@map playlist
                val author = playlist.author?.takeIf { it.isNotBlank() } ?: "SoundChord"
                com.music.bitchord.data.canvas.PlaylistMotionStore.setEntry(
                    playlistIdOrBrowseId = canonicalId,
                    motionVideoUrl = playlist.motionVideoUrl,
                    coverUrl = fixed,
                    applePlaylistId = playlist.applePlaylistId,
                    storefront = playlist.storefront,
                    description = playlist.description,
                    author = author,
                )
                playlist.copy(
                    id = canonicalId,
                    author = author,
                    customCoverUri = fixed,
                    coverUrl = fixed,
                )
            }
            if (updated != _playlists.value) {
                _playlists.value = updated
                persist(updated)
            }
        }
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return
        runCatching {
            val list = mutableListOf<LocalPlaylist>()
            val seenIds = HashSet<String>()
            val jsonArray = JSONArray(raw)
            var sanitized = false
            for (i in 0 until jsonArray.length()) {
                runCatching {
                    val obj = jsonArray.getJSONObject(i)
                    val rawId = obj.optString("id", "").trim()
                    if (rawId.isBlank()) {
                        sanitized = true
                        return@runCatching
                    }
                    val title = obj.optString("title", "").ifBlank { rawId }
                    val replayYear = replayYearOfId(rawId) ?: replayYearOfTitle(title)
                    val id = if (replayYear != null) replayYearId(replayYear) else rawId
                    if (id != rawId) sanitized = true
                    val songsArray = obj.optJSONArray("songs") ?: JSONArray()
                    val songs = mutableListOf<Song>()
                    for (j in 0 until songsArray.length()) {
                        val sObj = songsArray.optJSONObject(j) ?: continue
                        val videoId = sObj.optString("videoId", "")
                        if (videoId.isBlank()) continue
                        val song = Song(
                            videoId = videoId,
                            title = sObj.optString("title", ""),
                            artist = sObj.optString("artist", ""),
                            thumbnailUrl = sObj.optString("thumbnailUrl", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            durationText = sObj.optString("durationText", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            artistId = sObj.optString("artistId", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            albumId = sObj.optString("albumId", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            albumName = sObj.optString("albumName", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            isVideo = sObj.optBoolean("isVideo", false),
                        )
                        songs.add(song)
                    }
                    val rawStoredCover = obj.optString("customCoverUri", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val diskCover = PlaylistCovers.getCoverUri(appContext, id)?.toString()
                        ?: PlaylistCovers.getCoverUri(appContext, rawId)?.toString()
                    val cover = diskCover ?: rawStoredCover?.takeUnless { it.startsWith("android.resource://") }
                    val motionVideo = obj.optString("motionVideoUrl", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val rawCoverUrl = obj.optString("coverUrl", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val coverUrl = diskCover ?: rawCoverUrl?.takeUnless { it.startsWith("android.resource://") }
                    if (cover != rawStoredCover || coverUrl != rawCoverUrl) sanitized = true
                    val applePlaylistId = obj.optString("applePlaylistId", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val storefront = obj.optString("storefront", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val description = obj.optString("description", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val rawAuthor = obj.optString("author", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val author = rawAuthor ?: if (replayYear != null) "SoundChord" else null
                    if (author != rawAuthor) sanitized = true

                    if (!seenIds.add(id)) {
                        // Deduplicate any pre-existing legacy + canonical Replay entries by merging songs.
                        val existingIdx = list.indexOfFirst { it.id == id }
                        if (existingIdx >= 0 && replayYear != null) {
                            val existing = list[existingIdx]
                            list[existingIdx] = existing.copy(
                                songs = mergeUniqueSongs(existing.songs, songs),
                                customCoverUri = existing.customCoverUri ?: cover,
                                coverUrl = existing.coverUrl ?: coverUrl,
                                description = existing.description ?: description,
                                author = existing.author ?: author,
                            )
                        }
                        sanitized = true
                        return@runCatching
                    }
                    if (motionVideo != null || coverUrl != null || applePlaylistId != null || description != null || author != null) {
                        com.music.bitchord.data.canvas.PlaylistMotionStore.setEntry(
                            playlistIdOrBrowseId = id,
                            motionVideoUrl = motionVideo,
                            coverUrl = coverUrl,
                            applePlaylistId = applePlaylistId,
                            storefront = storefront,
                            description = description,
                            author = author,
                        )
                    }
                    list.add(LocalPlaylist(id, title, songs, cover, motionVideo, coverUrl, applePlaylistId, storefront, description, author))
                }.onFailure { sanitized = true }
            }
            _playlists.value = list
            if (sanitized) persist(list)
        }
    }

    suspend fun savePlaylist(
        title: String,
        songs: List<Song>,
        coverUri: Uri? = null,
        motionVideoUrl: String? = null,
        coverUrl: String? = null,
        applePlaylistId: String? = null,
        storefront: String? = null,
        description: String? = null,
        author: String? = null,
        fixedId: String? = null,
        staticCoverUri: String? = null,
    ): LocalPlaylist {
        val id = fixedId ?: ("sp_local_" + java.util.UUID.randomUUID().toString())
        val savingReplayYear = replayYearOfId(id) ?: replayYearOfTitle(title)
        val playlist = LocalPlaylist(
            id = id,
            title = title,
            songs = songs,
            customCoverUri = staticCoverUri,
            motionVideoUrl = motionVideoUrl,
            coverUrl = coverUrl ?: staticCoverUri,
            applePlaylistId = applePlaylistId,
            storefront = storefront,
            description = description,
            author = author,
        )
        val updated = listOf(playlist) + _playlists.value.filterNot { existing ->
            existing.id == id || (savingReplayYear != null && replayYearOf(existing) == savingReplayYear)
        }
        _playlists.value = updated
        persist(updated)
        com.music.bitchord.data.LibraryRecentsStore.recordAdded(
            ids = listOfNotNull(playlist.browseId, playlist.id, applePlaylistId),
            title = playlist.title,
        )
        if ((motionVideoUrl != null || coverUrl != null || applePlaylistId != null || description != null || author != null) && this::appContext.isInitialized) {
            com.music.bitchord.data.canvas.PlaylistMotionStore.setEntry(
                playlistIdOrBrowseId = id,
                motionVideoUrl = motionVideoUrl,
                coverUrl = coverUrl,
                applePlaylistId = applePlaylistId,
                storefront = storefront,
                description = description,
                author = author,
            )
        }
        if (coverUri != null && this::appContext.isInitialized) {
            val saved = com.music.bitchord.data.PlaylistCovers.save(appContext, id, coverUri)?.toString()
            val withCover = _playlists.value.map { item ->
                if (item.id == id) item.copy(customCoverUri = saved) else item
            }
            _playlists.value = withCover
            persist(withCover)
            return withCover.first { it.id == id }
        }
        return playlist
    }

    fun deletePlaylist(id: String) {
        if (this::appContext.isInitialized) {
            PlaylistCovers.delete(appContext, id)
            com.music.bitchord.data.canvas.PlaylistMotionStore.removeMotionVideoUrl(id)
        }
        val cleanId = id.removePrefix("local:playlist:")
        val removed = _playlists.value.filter { it.id == id || it.browseId == id || it.id == cleanId }
        val updated = _playlists.value.filterNot { it.id == id || it.browseId == id || it.id == cleanId }
        _playlists.value = updated
        persist(updated)
        removed.forEach { playlist ->
            com.music.bitchord.data.LibraryRecentsStore.remove(
                ids = listOfNotNull(playlist.browseId, playlist.id, playlist.applePlaylistId),
                title = playlist.title,
            )
        }
    }

    fun renamePlaylist(id: String, newTitle: String) {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        val updated = _playlists.value.map {
            if (it.id == cleanId || it.id == id || it.browseId == id) {
                it.copy(title = newTitle)
            } else it
        }
        _playlists.value = updated
        persist(updated)
    }

    /**
     * Takes one row of [song] out of the playlist at [browseId]. The first
     * copy, when the playlist holds it twice: rows here carry no per-row id
     * to say which copy was picked, and they play the same either way.
     */
    fun removeSong(browseId: String, song: Song) {
        val updated = _playlists.value.map { playlist ->
            if (playlist.browseId != browseId) return@map playlist
            val index = playlist.songs.indexOfFirst { it.videoId == song.videoId }
            if (index < 0) playlist else playlist.copy(songs = playlist.songs.filterIndexed { i, _ -> i != index })
        }
        _playlists.value = updated
        persist(updated)
    }

    fun reorderSongs(browseId: String, songs: List<Song>): Boolean {
        val cleanId = browseId.removePrefix("local:playlist:").removePrefix("VL")
        var matched = false
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == cleanId || playlist.id == browseId || playlist.browseId == browseId) {
                matched = true
                playlist.copy(songs = songs)
            } else {
                playlist
            }
        }
        if (!matched) return false
        _playlists.value = updated
        persist(updated)
        return true
    }

    fun getPlaylist(id: String): LocalPlaylist? {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        val direct = _playlists.value.firstOrNull {
            it.id == cleanId || it.id == id || it.browseId == id || it.applePlaylistId == cleanId
        }
        if (direct != null) return direct
        val replayYear = replayYearOfId(cleanId) ?: return null
        return _playlists.value.firstOrNull { replayYearOf(it) == replayYear }
    }

    fun updatePlaylistFromAppleMusic(
        id: String,
        title: String? = null,
        songs: List<Song>? = null,
        coverUrl: String? = null,
        motionVideoUrl: String? = null,
        description: String? = null,
        author: String? = null,
    ) {
        val cleanId = id.removePrefix("local:playlist:").removePrefix("VL")
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == cleanId || playlist.id == id || playlist.browseId == id || playlist.applePlaylistId == cleanId) {
                playlist.copy(
                    title = title ?: playlist.title,
                    songs = songs ?: playlist.songs,
                    coverUrl = coverUrl ?: playlist.coverUrl,
                    motionVideoUrl = motionVideoUrl ?: playlist.motionVideoUrl,
                    description = description ?: playlist.description,
                    author = author ?: playlist.author,
                )
            } else playlist
        }
        _playlists.value = updated
        persist(updated)
    }

    fun refreshCovers() {
        if (!this::prefs.isInitialized) return
        val covers = PlaylistCovers.covers.value
        val updated = _playlists.value.map { playlist ->
            val coverUri = covers[PlaylistCovers.normalizePlaylistId(playlist.id)]?.toString()
                ?: PlaylistCovers.getCoverUri(appContext, playlist.id)?.toString()
                ?: playlist.customCoverUri
            playlist.copy(customCoverUri = coverUri)
        }
        if (updated != _playlists.value) {
            _playlists.value = updated
            persist(updated)
        }
    }

    fun exportPlaylistsJson(): String? = if (this::prefs.isInitialized) prefs.getString(KEY_PLAYLISTS, null) else null

    fun importPlaylistsJson(raw: String?) {
        if (raw.isNullOrBlank() || !this::prefs.isInitialized) return
        runCatching {
            val incoming = mutableListOf<LocalPlaylist>()
            val jsonArray = JSONArray(raw)
            for (i in 0 until jsonArray.length()) {
                runCatching {
                    val obj = jsonArray.getJSONObject(i)
                    val rawId = obj.optString("id", "").trim()
                    if (rawId.isBlank()) return@runCatching
                    val title = obj.optString("title", "").ifBlank { rawId }
                    val replayYear = replayYearOfId(rawId) ?: replayYearOfTitle(title)
                    val id = if (replayYear != null) replayYearId(replayYear) else rawId
                    val songsArray = obj.optJSONArray("songs") ?: JSONArray()
                    val songs = mutableListOf<Song>()
                    for (j in 0 until songsArray.length()) {
                        val sObj = songsArray.optJSONObject(j) ?: continue
                        val videoId = sObj.optString("videoId", "")
                        if (videoId.isBlank()) continue
                        val song = Song(
                            videoId = videoId,
                            title = sObj.optString("title", ""),
                            artist = sObj.optString("artist", ""),
                            thumbnailUrl = sObj.optString("thumbnailUrl", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            durationText = sObj.optString("durationText", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            artistId = sObj.optString("artistId", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            albumId = sObj.optString("albumId", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            albumName = sObj.optString("albumName", null).takeIf { !it.isNullOrBlank() && it != "null" },
                            isVideo = sObj.optBoolean("isVideo", false),
                        )
                        songs.add(song)
                    }
                    val rawStoredCover = obj.optString("customCoverUri", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val diskCover = PlaylistCovers.getCoverUri(appContext, id)?.toString()
                        ?: PlaylistCovers.getCoverUri(appContext, rawId)?.toString()
                    val cover = diskCover ?: rawStoredCover?.takeUnless { it.startsWith("android.resource://") }
                    val motionVideo = obj.optString("motionVideoUrl", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val rawCoverUrl = obj.optString("coverUrl", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val coverUrl = diskCover ?: rawCoverUrl?.takeUnless { it.startsWith("android.resource://") }
                    val applePlaylistId = obj.optString("applePlaylistId", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val storefront = obj.optString("storefront", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val description = obj.optString("description", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                    val author = obj.optString("author", null)?.takeIf { !it.isNullOrBlank() && it != "null" }
                        ?: if (replayYear != null) "SoundChord" else null
                    if (motionVideo != null || coverUrl != null || applePlaylistId != null || description != null || author != null) {
                        com.music.bitchord.data.canvas.PlaylistMotionStore.setEntry(
                            playlistIdOrBrowseId = id,
                            motionVideoUrl = motionVideo,
                            coverUrl = coverUrl,
                            applePlaylistId = applePlaylistId,
                            storefront = storefront,
                            description = description,
                            author = author,
                        )
                    }
                    incoming.add(LocalPlaylist(id, title, songs, cover, motionVideo, coverUrl, applePlaylistId, storefront, description, author))
                }
            }

            // Merge incoming playlists without ever creating duplicate annual Replay playlists.
            val merged = _playlists.value.toMutableList()
            for (item in incoming) {
                val itemReplayYear = replayYearOf(item)
                val existingIdx = if (itemReplayYear != null) {
                    merged.indexOfFirst { replayYearOf(it) == itemReplayYear }
                } else {
                    merged.indexOfFirst { it.id == item.id }
                }
                if (existingIdx >= 0) {
                    if (itemReplayYear != null) {
                        // Reuse the existing annual Replay playlist, canonicalizing ID and merging tracks.
                        val existing = merged[existingIdx]
                        val canonicalId = replayYearId(itemReplayYear)
                        val resolvedCover = PlaylistCovers.getCoverUri(appContext, canonicalId)?.toString()
                            ?: existing.customCoverUri
                            ?: item.customCoverUri
                        val updatedSongs = if (existing.songs.isEmpty()) {
                            item.songs
                        } else {
                            mergeUniqueSongs(existing.songs, item.songs)
                        }
                        merged[existingIdx] = existing.copy(
                            id = canonicalId,
                            songs = updatedSongs,
                            customCoverUri = resolvedCover,
                            coverUrl = resolvedCover ?: existing.coverUrl ?: item.coverUrl,
                            description = existing.description ?: item.description,
                            author = existing.author?.takeIf { it.isNotBlank() } ?: item.author ?: "SoundChord",
                        )
                    }
                } else {
                    merged.add(item)
                }
            }
            _playlists.value = merged
            persist(merged)
            repairReplayPlaylistsIfNeeded()
        }
    }

    private fun persist(list: List<LocalPlaylist>) {
        if (!this::prefs.isInitialized) return
        runCatching {
            val jsonArray = JSONArray()
            for (playlist in list) {
                val pObj = JSONObject()
                pObj.put("id", playlist.id)
                pObj.put("title", playlist.title)
                pObj.put("customCoverUri", playlist.customCoverUri)
                if (playlist.motionVideoUrl != null) {
                    pObj.put("motionVideoUrl", playlist.motionVideoUrl)
                }
                if (playlist.coverUrl != null) {
                    pObj.put("coverUrl", playlist.coverUrl)
                }
                if (playlist.applePlaylistId != null) {
                    pObj.put("applePlaylistId", playlist.applePlaylistId)
                }
                if (playlist.storefront != null) {
                    pObj.put("storefront", playlist.storefront)
                }
                if (playlist.description != null) {
                    pObj.put("description", playlist.description)
                }
                if (playlist.author != null) {
                    pObj.put("author", playlist.author)
                }
                val songsArray = JSONArray()
                for (song in playlist.songs) {
                    val sObj = JSONObject()
                    sObj.put("videoId", song.videoId)
                    sObj.put("title", song.title)
                    sObj.put("artist", song.artist)
                    sObj.put("thumbnailUrl", song.thumbnailUrl)
                    sObj.put("durationText", song.durationText)
                    sObj.put("artistId", song.artistId)
                    sObj.put("albumId", song.albumId)
                    sObj.put("albumName", song.albumName)
                    sObj.put("isVideo", song.isVideo)
                    songsArray.put(sObj)
                }
                pObj.put("songs", songsArray)
                jsonArray.put(pObj)
            }
            prefs.edit().putString(KEY_PLAYLISTS, jsonArray.toString()).apply()
        }
    }
}
