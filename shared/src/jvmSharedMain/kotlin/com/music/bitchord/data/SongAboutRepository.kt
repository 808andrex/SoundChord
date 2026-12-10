package com.music.bitchord.data

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.Locale

/** Player-facing song description and artist image, sourced only from YouTube Music. */
object SongAboutRepository {
    private data class CachedValue<T>(val value: T?)

    private val descriptions = ConcurrentHashMap<String, CachedValue<String>>()
    private val artistNames = ConcurrentHashMap<String, CachedValue<String>>()
    private val artistImages = ConcurrentHashMap<String, CachedValue<String>>()
    private val descriptionLocks = ConcurrentHashMap<String, Mutex>()
    private val artistNameLocks = ConcurrentHashMap<String, Mutex>()
    private val artistLocks = ConcurrentHashMap<String, Mutex>()

    private val nonArtistEntityLabels = setOf(
        "canción", "song", "vídeo", "video", "álbum", "album", "ep", "sencillo", "single", "artista",
    )

    /** Removes YouTube Music item-type prefixes and rejects type labels as artist names. */
    fun validArtistName(name: String?): String? {
        val raw = name?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val parts = raw.split(Regex("\\s*[•·]\\s*")).map(String::trim).filter(String::isNotEmpty)
        if (parts.isEmpty()) return null
        val first = parts.first().lowercase(Locale.ROOT)
        val artist = if (first in nonArtistEntityLabels) {
            parts.drop(1).firstOrNull(::isArtistSegment)
        } else {
            raw
        }
        return artist?.takeIf(::isArtistSegment)
    }

    private fun isArtistSegment(value: String): Boolean =
        value.isNotEmpty() && value.lowercase(Locale.ROOT) !in nonArtistEntityLabels &&
            !value.matches(Regex("\\d+:\\d{2}"))

    /** Resolves a display name from the artist page, falling back to a valid track credit. */
    suspend fun artistName(browseId: String?, fallback: String?): String? {
        val id = browseId?.takeIf { it.isNotBlank() } ?: return validArtistName(fallback)
        artistNames[id]?.let { return it.value ?: validArtistName(fallback) }
        return artistNameLocks.computeIfAbsent(id) { Mutex() }.withLock {
            artistNames[id]?.let { return@withLock it.value ?: validArtistName(fallback) }
            val result = withContext(Dispatchers.IO) {
                YtMusicRepository.artistLanding(id).getOrNull()?.name?.let(::validArtistName)
            }
            artistNames[id] = CachedValue(result)
            result ?: validArtistName(fallback)
        }
    }

    suspend fun description(song: Song): String? {
        val albumId = song.albumId?.takeIf { it.isNotBlank() } ?: return null
        descriptions[albumId]?.let { return it.value }
        return descriptionLocks.computeIfAbsent(albumId) { Mutex() }.withLock {
            descriptions[albumId]?.let { return@withLock it.value }
            val result = withContext(Dispatchers.IO) {
                YtMusicRepository.browseSongs(albumId).getOrNull()?.description?.trim()?.takeIf(String::isNotEmpty)
            }
            descriptions[albumId] = CachedValue(result)
            result
        }
    }

    suspend fun artistImage(browseId: String?): String? {
        val id = browseId?.takeIf { it.isNotBlank() } ?: return null
        artistImages[id]?.let { return it.value }
        return artistLocks.computeIfAbsent(id) { Mutex() }.withLock {
            artistImages[id]?.let { return@withLock it.value }
            val result = withContext(Dispatchers.IO) {
                YtMusicRepository.artistLanding(id).getOrNull()?.thumbnailUrl?.takeIf { it.isNotBlank() }
            }
            artistImages[id] = CachedValue(result)
            result
        }
    }
}
