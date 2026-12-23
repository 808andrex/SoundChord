package com.music.bitchord.data.canvas

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.CanvasProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Finds the looping video that belongs behind a track's or a release's cover
 * art — Spotify's Canvas, Apple's motion artwork.
 *
 * Four sources, asked in turn until one answers. They cover genuinely
 * different ground rather than being four routes to the same catalogue:
 * Apple has the most, Tidal has square covers on a lot of what Apple misses,
 * the community index is the only one that reaches back catalogue, and
 * Spotify has the original Canvas but needs the listener's own session
 * cookie to reach (see [SpotifyCanvas]) and is a free no-op without one.
 * Spotify goes last by default even once it's set up: it's the heaviest of the
 * four to reach (an offscreen WebView, not just a request) and the other three
 * between them already cover most of what it would have answered. The Spotify
 * integration setting can deliberately put it first when its original Canvas
 * is more important to the listener than that lookup cost.
 *
 * Every one of them is a public endpoint belonging to someone else, reached
 * without an account, and all of them will confidently answer a search with
 * the wrong record. So the shape of this is: ask, then re-check the answer
 * against what was asked for ([CanvasArtwork.matches]), and treat any failure
 * — network, parse, mismatch — as simply no canvas. The still art is always
 * underneath, so nothing here can break the player or the album page.
 *
 * Results are cached, misses included: nothing having a canvas is the common
 * case, and without negative caching every revisit would pay for three
 * lookups again to learn the same thing.
 */
object CanvasRepository {

    private const val TAG = "CanvasRepository"
    private const val CACHE_SIZE = 64

    /**
     * A settled answer for one track or release.
     *
     * [withAlbum] records whether the album name was known when this was
     * worked out. It is the one thing that can turn a miss into a hit later:
     * the album is what makes the catalogue searches land, and on the player
     * it resolves a beat after the track starts. A miss reached without it is
     * therefore provisional; everything else is final.
     */
    private class Entry(val artwork: CanvasArtwork?, val withAlbum: Boolean)

    private val cache = object : LinkedHashMap<String, Entry>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) =
            size > CACHE_SIZE
    }

    // Skipping through a queue fires a lookup per track. Serialising them
    // keeps three providers' worth of requests off the wire at once, and means
    // a track that was already resolved by the time its turn comes up is
    // answered from the cache instead of fetched again.
    private val lock = Mutex()

    /** Drops all cached Canvas lookups (e.g. when provider order or toggles change). */
    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    /**
     * The canvas for [song], or null when there isn't one. Never throws.
     *
     * A local file with no catalogue identity (no [Song.videoId]) is answered
     * as a miss without a request — there is nothing to search on.  Downloaded
     * tracks carry a videoId and full metadata, so they get the same canvas
     * lookup as streaming ones; network guards live in the caller
     * ([NowPlayingScreen], which checks [AppSettings.canvasOverCellular]).
     */
    suspend fun canvasFor(song: Song): CanvasArtwork? {
        // Only skip when there is no catalogue identity to search on.
        if (song.videoId.isBlank() && (song.localUri != null || song.localPath != null)) {
            android.util.Log.e("SpotifyCanvas", "canvasFor(${song.title}) -> null: local track sin videoId")
            return null
        }

        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank()) {
            android.util.Log.e("SpotifyCanvas", "canvasFor(${song.videoId}) -> null: title/artist vacío (title='$title', artist='$artist')")
            return null
        }
        val cleanTitle = title.cleanCanvasTitle()
        val primaryArtist = primaryArtistRaw(artist)
        val hasExtraMetadata = cleanTitle != title || primaryArtist != artist

        // Keyed on the track alone. The album is deliberately not part of
        // this: it arrives after the player opens, and keying on it made the
        // late arrival look like a different question and run the whole chain
        // a second time. [reusable] decides when the earlier answer still
        // stands instead.
        val album = song.albumName
        val activeProviders = activeProviders()
        android.util.Log.e(
            "SpotifyCanvas",
            "canvasFor('${song.title}' / '${song.artist}') activeProviders=$activeProviders, enabled=${AppSettings.enabledCanvasProviders.value}, order=${AppSettings.canvasProviderOrder.value}, fullBleed=${AppSettings.fullBleedArtwork.value}, disableSpotify=${AppSettings.disableSpotifyCanvas.value}",
        )
        if (activeProviders.isEmpty()) {
            android.util.Log.e("SpotifyCanvas", "canvasFor -> null: activeProviders está vacío")
            return null
        }
        val key = cacheKey("song|${song.videoId}", activeProviders)

        val result = resolve(key, album != null) {
            firstHit(
                sources = activeProviders.map { provider ->
                    suspend {
                        when (provider) {
                            CanvasProvider.APPLE -> AppleMusicCanvas.search(title, artist, album)
                            CanvasProvider.TIDAL -> TidalCanvas.search(title, artist, album)
                            CanvasProvider.COMMUNITY -> CommunityCanvas.search(title, artist, album)
                            CanvasProvider.SPOTIFY -> SpotifyCanvas.search(title, artist, album)
                        }
                    }
                },
            ) {
                it.matches(title, artist, album) ||
                    (hasExtraMetadata && it.matches(cleanTitle, primaryArtist, null))
            } ?: if (hasExtraMetadata) {
                firstHit(
                    sources = activeProviders.map { provider ->
                        suspend {
                            when (provider) {
                                CanvasProvider.APPLE -> AppleMusicCanvas.search(cleanTitle, primaryArtist, null)
                                CanvasProvider.TIDAL -> TidalCanvas.search(cleanTitle, primaryArtist, album)
                                CanvasProvider.COMMUNITY -> CommunityCanvas.search(cleanTitle, primaryArtist, album)
                                CanvasProvider.SPOTIFY -> SpotifyCanvas.search(cleanTitle, primaryArtist, album)
                            }
                        }
                    },
                ) { it.matches(cleanTitle, primaryArtist, null) }
            } else {
                null
            }
        }
        android.util.Log.e(
            "SpotifyCanvas",
            "canvasFor('${song.title}') resultado: ${if (result != null) "source=${result.source}, mp4=${result.url}" else "null (sin coincidencia o todos los proveedores devolvieron null)"}",
        )
        return result
    }

    /**
     * The animated covers the lyrics share can offer for [song], by source.
     *
     * Starts from the clip the player is already showing ([cached]) — that is
     * the one the listener has seen, and it was found with the album in hand,
     * which is what lets Apple's search land. Searching again here without it
     * was turning the player's own clip down. Whatever source the player's
     * clip didn't come from is then looked up on its own, Apple and Spotify
     * each, rather than first-hit-wins. A clip from Tidal or the community
     * index comes back under [CanvasSource.OTHER]. Each search is held to
     * [CanvasArtwork.matches].
     */
    suspend fun shareClipsFor(song: Song): Map<CanvasSource, CanvasArtwork> = coroutineScope {
        val playing = cached(song)
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank()) {
            return@coroutineScope playing?.let { mapOf(it.source to it) }.orEmpty()
        }
        val album = song.albumName ?: playing?.album
        fun CanvasArtwork?.ok() = this?.takeIf { it.matches(title, artist, album) }
        val spotifyDisabled = CanvasProvider.SPOTIFY !in AppSettings.enabledCanvasProviders.value
        val apple = async(Dispatchers.IO) {
            if (playing?.source == CanvasSource.APPLE) playing
            else runCatching { AppleMusicCanvas.search(title, artist, album) }.getOrNull().ok()
        }
        val spotify = async(Dispatchers.IO) {
            when {
                spotifyDisabled -> null
                playing?.source == CanvasSource.SPOTIFY -> playing
                else -> runCatching { SpotifyCanvas.search(title, artist, album) }.getOrNull().ok()
            }
        }
        buildMap {
            if (playing?.source == CanvasSource.OTHER) put(CanvasSource.OTHER, playing)
            apple.await()?.let { put(CanvasSource.APPLE, it) }
            spotify.await()?.let { put(CanvasSource.SPOTIFY, it) }
        }
    }

    /**
     * A canvas already worked out for [song], without going near the network.
     *
     * Lets a caller paint what it knows before it starts waiting on anything —
     * reopening the player on a track resolved a minute ago should not go
     * through the settling delay again to arrive back at the same clip.
     */
    fun cached(song: Song): CanvasArtwork? {
        val activeProviders = activeProviders()
        if (activeProviders.isEmpty()) return null
        val key = cacheKey(
            base = "song|${song.videoId}",
            providers = activeProviders,
        )
        return synchronized(cache) { cache[key]?.artwork }
            ?.takeUnless { CanvasProvider.SPOTIFY !in activeProviders && it.source == CanvasSource.SPOTIFY }
    }

    /**
     * The canvas for a release, for the album page's header artwork.
     *
     * A separate lookup rather than the first track's: the services hang
     * motion artwork off the album, so asking for it directly is both fewer
     * requests and a better match than picking a song and hoping it sits on
     * the right edition.
     */
    suspend fun canvasForAlbum(album: String, artist: String): CanvasArtwork? {
        val name = album.cleaned()
        val credit = artist.cleaned()
        if (name.isBlank() || credit.isBlank()) return null

        val activeProviders = activeProviders()
        if (activeProviders.isEmpty()) return null
        return resolve(cacheKey("album|$name|$credit", activeProviders), withAlbum = true) {
            firstHit(
                sources = activeProviders.map { provider ->
                    suspend {
                        when (provider) {
                            CanvasProvider.APPLE -> AppleMusicCanvas.searchAlbum(name, credit)
                            CanvasProvider.TIDAL -> TidalCanvas.searchAlbum(name, credit)
                            CanvasProvider.COMMUNITY -> CommunityCanvas.searchAlbum(name, credit)
                            CanvasProvider.SPOTIFY -> SpotifyCanvas.searchAlbum(name, credit)
                        }
                    }
                },
            ) { it.matches(name, credit, name) }
        }
    }

    private fun activeProviders(): List<CanvasProvider> {
        val enabled = AppSettings.enabledCanvasProviders.value
        if (!AppSettings.fullBleedArtwork.value || !AppSettings.animatedCanvas.value) {
            return if (AppSettings.disableSpotifyCanvas.value || CanvasProvider.SPOTIFY !in enabled) {
                emptyList()
            } else {
                listOf(CanvasProvider.SPOTIFY)
            }
        }
        return AppSettings.canvasProviderOrder.value.filter { it in enabled && it != CanvasProvider.TIDAL }
    }

    /** Provider settings are part of the question, not just the search order. */
    private fun cacheKey(base: String, providers: List<CanvasProvider>): String =
        "$base|providers=${providers.joinToString(",") { it.name }}"

    private suspend fun resolve(
        key: String,
        withAlbum: Boolean,
        lookUp: suspend () -> CanvasArtwork?,
    ): CanvasArtwork? = lock.withLock {
        synchronized(cache) {
            cache[key]?.let {
                if (it.reusable(withAlbum) &&
                    !(AppSettings.disableSpotifyCanvas.value && it.artwork?.source == CanvasSource.SPOTIFY)
                ) return@withLock it.artwork
            }
        }
        TidalCanvas.resetRequestStatus()
        val found = withContext(Dispatchers.IO) { lookUp() }
        if (AppSettings.disableSpotifyCanvas.value && found?.source == CanvasSource.SPOTIFY) return@withLock null
        // Do not cache null when Tidal failed due to an HTTP/auth/network error (e.g. 401/403/timeout).
        val skipNegativeCache = found == null && TidalCanvas.lastRequestFailed
        if (!skipNegativeCache) {
            synchronized(cache) { cache[key] = Entry(found, withAlbum) }
        }
        found
    }

    /**
     * Whether this answer can stand in for a lookup that now knows [withAlbum].
     *
     * A hit is a hit — the album could only have confirmed it. A miss stands
     * too, unless it was reached blind and there is now an album name to try,
     * which is the one case worth spending a second round of requests on.
     */
    private fun Entry.reusable(withAlbum: Boolean): Boolean =
        artwork != null || this.withAlbum || !withAlbum

    /**
     * The first source that answers with something that survives [accept].
     *
     * Sources are passed unevaluated so each is only reached — and only paid
     * for — if the ones before it came up empty. One that throws is treated as
     * one that found nothing: none of these hosts are ours, and a missing
     * canvas is not worth surfacing as an error.
     */
    private suspend fun firstHit(
        sources: List<suspend () -> CanvasArtwork?>,
        accept: (CanvasArtwork) -> Boolean,
    ): CanvasArtwork? {
        for (source in sources) {
            val found = runCatching { source() }
                .onFailure { Log.d(TAG, "source failed: ${it.message}") }
                .getOrNull()
                ?: continue
            if (!accept(found)) {
                Log.d(TAG, "rejected '${found.title}' by '${found.artist}'")
                continue
            }
            return found
        }
        return null
    }

    /**
     * YouTube Music titles carry packaging the catalogue services never see —
     * "| Official Video", bracketed tags, "(Lyrical)". Searching with it finds
     * nothing and matching against it rejects everything, so it comes off
     * before either. Same treatment as the lyrics lookup gives it.
     */
    private fun String.cleaned(): String = replace(NOISE, " ")
        .substringBefore(" | ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { this }

    private val NOISE = Regex(
        """\((?:from|official|lyrical|video|audio)[^)]*\)|\[[^]]*]|""" +
            """\b(?:official (?:video|audio|music video)|lyrical|full song|4k video)\b""",
        RegexOption.IGNORE_CASE,
    )
}
