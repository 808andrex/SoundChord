package com.soundchord.features.playlistimport.data

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Result of importing and resolving an Apple Music playlist.
 */
data class AppleMusicImportResult(
    val playlist: AppleMusicPlaylist,
    val matchedSongs: List<Song>,
    val unmatchedTracks: List<AppleMusicTrack>,
)

object AppleMusicPlaylistRepository {

    private val knownLanguages = listOf(
        "Tamil", "Telugu", "Kannada", "Malayalam", "Hindi",
        "English", "Punjabi", "Marathi", "Bengali", "Bhojpuri", "Gujarati",
    )

    /**
     * Parses an Apple Music link or ID and fetches the remote playlist with all tracks.
     */
    suspend fun fetchPlaylist(urlOrId: String): Result<AppleMusicPlaylist> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = AppleMusicPlaylistClient.parsePlaylistUrl(urlOrId)
                ?: error("Invalid Apple Music playlist URL or ID")
            AppleMusicPlaylistClient.fetchPlaylist(parsed.first, parsed.second)
        }
    }

    /**
     * Resolves a single Apple Music track to a YouTube Music Song using [TrackMatcher].
     */
    suspend fun resolveTrack(
        track: AppleMusicTrack,
        language: String? = null,
    ): Song? {
        val cleanLang = language?.trim()?.takeIf {
            !it.equals("No Preference", ignoreCase = true) &&
                !it.equals("Multilingual", ignoreCase = true) &&
                it.isNotBlank()
        }

        val target = TrackMatcher.Target(
            title = track.title,
            artist = track.artist,
            durationSec = if (track.durationMs > 0) (track.durationMs / 1000).toInt() else null,
            album = track.album,
        )

        val primaryArtist = track.artist
            .split(Regex("\\s*(?:,|&|\\bfeat\\.?|\\bft\\.?)\\s*", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: track.artist.trim()
        val flexibleTitle = track.title
            .replace(Regex("\\s*\\([^)]*\\)|\\s*\\[[^\\]]*\\]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val queries = buildList {
            add(listOf(track.title, track.artist, cleanLang).filterNotNull().joinToString(" ").trim())
            if (flexibleTitle.isNotBlank()) {
                add(listOf(flexibleTitle, primaryArtist, cleanLang).filterNotNull().joinToString(" ").trim())
                add("$flexibleTitle $primaryArtist".trim())
            }
        }.distinct().filter(String::isNotBlank)

        val candidateMap = LinkedHashMap<String, Song>()
        var matched: Song? = null
        for (query in queries) {
            val searchResult = try {
                YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            searchResult?.filterIsInstance<SearchResult.Track>()
                ?.map { it.song }
                .orEmpty()
                .forEach { candidateMap.putIfAbsent(it.videoId, it) }
            val candidates = candidateMap.values.toList()
            matched = TrackMatcher.best(candidates, target)
            if (matched != null) break
        }
        val candidates = candidateMap.values.toList()
        val bestMatch = matched ?: candidates.firstOrNull()

        return if (cleanLang != null && candidates.isNotEmpty()) {
            val conflictingLangs = knownLanguages.filter { !it.equals(cleanLang, ignoreCase = true) }
            val nonConflictingCandidates = candidates.filter { candidate ->
                val meta = "${candidate.title} ${candidate.artist} ${candidate.albumName.orEmpty()}".lowercase()
                !conflictingLangs.any {
                    meta.contains("(${it.lowercase()})") ||
                        meta.contains("${it.lowercase()} version") ||
                        meta.contains("${it.lowercase()} song")
                }
            }
            TrackMatcher.best(nonConflictingCandidates, target)
                ?: nonConflictingCandidates.firstOrNull()
                ?: bestMatch
        } else {
            bestMatch
        }
    }

    /**
     * Resolves tracks progressively:
     * 1. Resolves first [initialBatchSize] (default 20) with [concurrency] (default 8)
     *    and fires [onInitialBatchReady] immediately in ~1-1.5s so UI renders top tracks instantly.
     * 2. Continues resolving remaining tracks in background, firing [onProgressiveUpdate]
     *    as new tracks or batches finish.
     */
    suspend fun resolveAndMatchTracksProgressive(
        tracks: List<AppleMusicTrack>,
        language: String? = null,
        initialBatchSize: Int = 20,
        concurrency: Int = 8,
        onInitialBatchReady: (List<Song>) -> Unit = {},
        onProgressiveUpdate: (List<Song>) -> Unit = {},
    ): Pair<List<Song>, List<AppleMusicTrack>> = coroutineScope {
        val semaphore = Semaphore(concurrency)
        val initialTracks = tracks.take(initialBatchSize)
        val remainingTracks = tracks.drop(initialBatchSize)
        val matchedByIndex = arrayOfNulls<Song>(tracks.size)

        // 1. Resolve first batch
        val initialDeferred = initialTracks.mapIndexed { index, track ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    index to resolveTrackSafely(track, language)
                }
            }
        }
        val initialResults = initialDeferred.awaitAll()
        initialResults.forEach { (index, song) -> matchedByIndex[index] = song }
        val initialMatchedSongs = matchedByIndex.take(initialTracks.size).filterNotNull()

        if (initialMatchedSongs.isNotEmpty()) {
            onInitialBatchReady(initialMatchedSongs)
        }

        // 2. Resolve every remaining source index with bounded parallelism.
        if (remainingTracks.isNotEmpty()) {
            val results = Channel<Pair<Int, Song?>>(Channel.UNLIMITED)
            val remainingDeferred = remainingTracks.mapIndexed { localIndex, track ->
                async(Dispatchers.IO) {
                    val song = semaphore.withPermit { resolveTrackSafely(track, language) }
                    results.send((initialTracks.size + localIndex) to song)
                }
            }

            var completedSinceUpdate = 0
            repeat(remainingTracks.size) {
                val (index, song) = results.receive()
                matchedByIndex[index] = song
                completedSinceUpdate++
                if (completedSinceUpdate >= 5) {
                    completedSinceUpdate = 0
                    onProgressiveUpdate(matchedByIndex.filterNotNull())
                }
            }
            remainingDeferred.awaitAll()
            results.close()
            onProgressiveUpdate(matchedByIndex.filterNotNull())
        }

        val matchedSongs = matchedByIndex.filterNotNull()
        val unmatchedTracks = tracks.filterIndexed { index, _ -> matchedByIndex[index] == null }
        Pair(matchedSongs, unmatchedTracks)
    }

    private suspend fun resolveTrackSafely(track: AppleMusicTrack, language: String?): Song? = try {
        resolveTrack(track, language)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    /**
     * Resolves Apple Music tracks to YouTube Music Song objects using [TrackMatcher].
     * Uses bounded concurrency with Semaphore(8) to prevent network saturation.
     * Reports real-time progress via [onProgress].
     */
    suspend fun resolveAndMatchTracks(
        tracks: List<AppleMusicTrack>,
        language: String? = null,
        onProgress: (completed: Int, total: Int) -> Unit,
    ): Pair<List<Song>, List<AppleMusicTrack>> = coroutineScope {
        val total = tracks.size
        val completedCount = AtomicInteger(0)
        val semaphore = Semaphore(8)

        val deferredResults = tracks.map { track ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val song = resolveTrackSafely(track, language)
                    val done = completedCount.incrementAndGet()
                    onProgress(done, total)

                    if (song != null) {
                        Pair(song, null)
                    } else {
                        Pair(null, track)
                    }
                }
            }
        }

        val results = deferredResults.awaitAll()
        val songs = results.mapNotNull { it.first }
        val unmatched = results.mapNotNull { it.second }

        Pair(songs, unmatched)
    }

    /**
     * Complete pipeline: downloads the Apple Music playlist and resolves all tracks.
     */
    suspend fun importPlaylist(
        urlOrId: String,
        language: String? = null,
        onProgress: (completed: Int, total: Int) -> Unit,
    ): Result<AppleMusicImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = fetchPlaylist(urlOrId).getOrThrow()
            val (matchedSongs, unmatchedTracks) = resolveAndMatchTracks(playlist.tracks, language, onProgress)
            AppleMusicImportResult(
                playlist = playlist,
                matchedSongs = matchedSongs,
                unmatchedTracks = unmatchedTracks,
            )
        }
    }
}
