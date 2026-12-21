package com.music.bitchord.data

import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.AccountChannel
import com.music.bitchord.data.model.isExactArtistMatch
import com.music.bitchord.data.model.normalizedArtistName
import com.music.bitchord.data.model.ArtistPage
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.HomeFeed
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.playlistMoves
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.SongMenu
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.VersionTimeMap
import com.music.bitchord.data.model.WatchTarget
import com.music.bitchord.data.model.deduplicatePreferExplicit
import com.music.bitchord.data.model.isOfficialMusicVideoItem
import com.music.bitchord.data.model.isOfficialQuickPickSong
import com.music.bitchord.data.model.isRealAlbumItem
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import java.util.Locale
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/** Suspend API over Innertube. Every call returns a Result so the UI can show a real error. */
object YtMusicRepository {

    private const val TAG = "BitChord"
    private val moodGenreShelfCache = ConcurrentHashMap<String, List<HomeShelf>>()
    // Includes unchanged video fallbacks as well as successful matches. The
    // queue prefetcher asks before a track becomes current; remembering its
    // answer makes the eventual player switch use the exact rendition whose
    // bytes were warmed, without repeating a 10–30 second catalogue search.
    private val audioVersionCache = ConcurrentHashMap<String, Song>()
    // Cache for video version lookups from audio tracks (null means no video found).
    private val videoVersionCache = ConcurrentHashMap<String, Song?>()

    // (from, to) -> YouTube's own alignment between two versions, kept for
    // both directions so switching back lines up without asking again.
    private val versionTimeMaps = ConcurrentHashMap<Pair<String, String>, VersionTimeMap>()

    fun cachedAudioVersion(videoId: String): Song? = audioVersionCache[videoId]
    fun cachedVideoVersion(videoId: String): Song? = videoVersionCache[videoId]

    /** Switching [audioId] back to video returns to [video], the row it was converted from. */
    fun rememberVideoVersion(audioId: String, video: Song) {
        videoVersionCache[audioId] = video
    }

    /**
     * How a position in [fromId] maps into [toId], when YouTube Music paired
     * the two itself and said how they line up. Null for a pair found by
     * search, which still has to be measured.
     */
    fun versionTimeMap(fromId: String, toId: String): VersionTimeMap? = versionTimeMaps[fromId to toId]

    /**
     * The core personalised feed. It stays deliberately independent from the
     * optional shelves below: callers can paint this response immediately,
     * rather than making the Play page wait for every supplementary endpoint.
     *
     * FEmusic_home's own continuation token comes back, for [moreHome] —
     * signed in, it keeps paging into mood mixes and more personalised
     * shelves the same way the official app does as you scroll; signed out
     * it's empty and there's nothing more to fetch.
     */
    private fun isNewReleasesTitle(title: String): Boolean {
        val t = title.trim().lowercase(Locale.ROOT)
        return t.contains("new release") || t.contains("novedades") ||
            t.contains("lanzamientos") || t.contains("albums & singles") ||
            t.contains("álbumes y singles")
    }

    private fun isQuickPicksTitle(title: String): Boolean {
        val t = title.trim().lowercase(Locale.ROOT)
        return t.contains("quick") || t.contains("picks") ||
            t.contains("selección") || t.contains("seleccion") ||
            t.contains("song mix") || t.contains("mixes de canciones") ||
            t.contains("start radio") || t.contains("empezar una radio") ||
            t.contains("para empezar")
    }

    private fun normalizeHomeShelves(shelves: List<HomeShelf>): List<HomeShelf> =
        shelves.mapNotNull { shelf ->
            when {
                isNewReleasesTitle(shelf.title) && shelf.layout != ShelfLayout.VIDEO -> {
                    val clean = shelf.items.filter { !it.isVideo }.deduplicatePreferExplicit()
                    if (clean.isEmpty()) null else shelf.copy(items = clean)
                }
                isQuickPicksTitle(shelf.title) && shelf.layout != ShelfLayout.VIDEO -> {
                    val strict = shelf.items.filter { it.isOfficialQuickPickSong() }
                    val resolved = strict.ifEmpty {
                        shelf.items.filter { it.isOfficialQuickPickSong(allowUnclassifiedFallback = true) }
                    }
                    if (resolved.isEmpty()) null else shelf.copy(items = resolved)
                }
                else -> shelf
            }
        }

    suspend fun home(): Result<HomeFeed> = call("home") {
        val home = Innertube.browse("FEmusic_home", authenticated = Innertube.personalizeFeeds)
        HomeFeed(
            shelves = normalizeHomeShelves(InnertubeParser.parseHome(home)),
            continuation = InnertubeParser.continuationToken(home),
        )
    }

    /** Recently played is rendered independently, at the top of the Play page. */
    suspend fun homeRecentlyPlayed(): Result<HomeShelf?> = call("home:recent") { recentlyPlayed() }

    /** Extra Play shelves are independently fetchable so each can appear as soon as it arrives. */
    suspend fun homeSupplement(browseId: String): Result<List<HomeShelf>> = call("home:$browseId") {
        normalizeHomeShelves(shelvesOf(browseId))
    }

    val HOME_SUPPLEMENT_BROWSE_IDS = listOf(
        "FEmusic_new_releases",
        "FEmusic_explore",
    )

    /**
     * More Home shelves past [home]'s first page, following FEmusic_home's
     * own continuation — the lever the official app pulls as you scroll
     * rather than a fixed one-shot page. "Recently played" and
     * FEmusic_new_releases are one-shot and don't participate.
     */
    suspend fun moreHome(token: String): Result<HomeFeed> = call("home:more") {
        val response = Innertube.browseContinuation(token, authenticated = Innertube.personalizeFeeds)
        HomeFeed(
            shelves = normalizeHomeShelves(InnertubeParser.parseHomeContinuation(response)),
            continuation = InnertubeParser.continuationToken(response),
        )
    }

    /**
     * The lead shelf: the account's listening history, newest first.
     *
     * YouTube's home already carries a "Listen again", but it ranks by how
     * *often* something has been played rather than how recently — so it keeps
     * leading with last month's favourites for days after a change of mood,
     * which reads as the feed being broken. The history feed reflects a play
     * the moment it's registered, so it's what the top of the page is built
     * from. YouTube's own shelf stays below, where its ranking is a feature.
     *
     * Signed-in only; there is no history to read as a guest.
     */
    private suspend fun recentlyPlayed(): HomeShelf? {
        val ytSongs = if (Innertube.cookie != null) {
            runCatching { fetchHistory() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val allSongs = ytSongs.distinctBy { it.videoId }.take(RECENT_LIMIT)
        if (allSongs.isEmpty()) return null
        return HomeShelf(
            title = RECENT_TITLE,
            items = allSongs.map {
                ShelfItem(
                    title = it.title,
                    subtitle = it.artist,
                    thumbnailUrl = it.thumbnailUrl,
                    videoId = it.videoId,
                    browseId = null,
                )
            },
        )
    }

    /**
     * The raw fetch behind both [recentlyPlayed] and [history]: the account's
     * listening history, newest first, one row per play collapsed to one row
     * per track.
     *
     * A track played three times today is three rows in the feed — what that
     * dedupe costs is the times, which is fine for "what you have been
     * listening to" but would matter for a log. YouTube's own page groups them
     * under Today and Yesterday headings that the shelf parser doesn't carry
     * through either.
     */
    private suspend fun fetchHistory(): List<Song> = historyLock.withLock {
        val cookie = Innertube.cookie
        // Recents and Top Picks both want the history the moment Home opens;
        // whichever asks second waits for the first and shares its answer
        // instead of sending the same request again.
        historyMemo?.takeIf { it.cookie == cookie && System.currentTimeMillis() - it.at < HISTORY_SHARE_MS }
            ?.let { return@withLock it.songs }
        InnertubeParser.collectSongsDeep(Innertube.browse(HISTORY)).distinctBy { it.videoId }
            .also { historyMemo = HistoryMemo(cookie, System.currentTimeMillis(), it) }
    }

    private val historyLock = Mutex()

    /** Two requests for the history this close together are the same request. */
    private const val HISTORY_SHARE_MS = 5_000L

    /**
     * The account's listening history, in the order YouTube Music keeps it.
     *
     * The same feed [recentlyPlayed] reads, without the truncation: that one is
     * a shelf on the home page and stops at [RECENT_LIMIT] so it stays a shelf,
     * whereas this is the page you open when twenty is not enough.
     */
    suspend fun history(): Result<List<Song>> = call("history") { fetchHistory() }

    /** Account listening history for the Recents feed. */
    suspend fun recents(): Result<List<Song>> = call("recents") {
        if (Innertube.cookie != null) {
            val history = runCatching { fetchHistory() }.getOrDefault(emptyList())
            if (history.isNotEmpty()) return@call history
        }
        emptyList()
    }

    /** Removes a track from the account's listening history via its feedback token. */
    suspend fun removeFromHistory(token: String): Result<Unit> = call("removeFromHistory") {
        Innertube.sendFeedback(token)
    }

    /** Invalidates the in-memory history cache so the next load fetches fresh data. */
    fun invalidateHistoryCache() {
        historyMemo = null
    }

    /**
     * Recommended discovery tracks for Quick Picks, strictly excluding listening history and recents.
     */
    suspend fun quickPicks(excludeSongIds: Set<String> = emptySet()): Result<List<Song>> = call("quickPicks") {
        val homeRaw = runCatching { Innertube.browse("FEmusic_home") }.getOrNull()
        val shelves = if (homeRaw != null) InnertubeParser.parseHome(homeRaw) else emptyList()

        // 1. Direct "Quick picks" or "Mix" or "Recommendations" shelf
        val qpShelf = shelves.firstOrNull {
            it.title.contains("quick", ignoreCase = true) ||
                it.title.contains("pick", ignoreCase = true) ||
                it.title.contains("mix", ignoreCase = true) ||
                it.title.contains("recommend", ignoreCase = true)
        }
        val qpSongs = qpShelf?.items?.mapNotNull { item ->
            if (!item.isOfficialQuickPickSong()) return@mapNotNull null
            item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                Song(
                    videoId = vid,
                    title = item.title,
                    artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                    thumbnailUrl = item.thumbnailUrl,
                    artistId = item.artistId,
                    isExplicit = item.isExplicit,
                    isOfficialAudio = item.isOfficialAudio,
                )
            }
        }.orEmpty()
        if (qpSongs.isNotEmpty()) return@call qpSongs

        // 2. All shelves on Home (excluding shelves mentioning recent/history, and skipping top shelf if multiple exist)
        val candidateShelves = if (shelves.size > 1) {
            shelves.drop(1).filterNot {
                it.title.contains("recent", ignoreCase = true) ||
                    it.title.contains("history", ignoreCase = true) ||
                    it.title.contains("listen again", ignoreCase = true)
            }
        } else shelves

        val homeShelfSongs = candidateShelves.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                if (!item.isOfficialQuickPickSong()) return@mapNotNull null
                item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                        artistId = item.artistId,
                        isExplicit = item.isExplicit,
                        isOfficialAudio = item.isOfficialAudio,
                    )
                }
            }
        }.distinctBy { it.videoId }

        if (homeShelfSongs.isNotEmpty()) return@call homeShelfSongs

        // 3. Any shelf items on Home that have videoId
        val allHomeTrackSongs = shelves.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                if (!item.isOfficialQuickPickSong()) return@mapNotNull null
                item.videoId?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                        artistId = item.artistId,
                        isExplicit = item.isExplicit,
                        isOfficialAudio = item.isOfficialAudio,
                    )
                }
            }
        }.distinctBy { it.videoId }

        val uniqueAllHome = allHomeTrackSongs.filterNot { it.videoId in excludeSongIds }
        if (uniqueAllHome.isNotEmpty()) return@call uniqueAllHome

        // 4. Explore / New releases
        val explore = runCatching { shelvesOf("FEmusic_new_releases") }.getOrDefault(emptyList())
        val exploreSongs = explore.flatMap { shelf ->
            shelf.items.mapNotNull { item ->
                if (!item.isOfficialQuickPickSong()) return@mapNotNull null
                item.videoId?.takeUnless { it in excludeSongIds }?.let { vid ->
                    Song(
                        videoId = vid,
                        title = item.title,
                        artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                        thumbnailUrl = item.thumbnailUrl,
                        artistId = item.artistId,
                        isExplicit = item.isExplicit,
                        isOfficialAudio = item.isOfficialAudio,
                    )
                }
            }
        }.distinctBy { it.videoId }

        if (exploreSongs.isNotEmpty()) return@call exploreSongs

        // 5. Fallback if everything was filtered out
        allHomeTrackSongs.ifEmpty { exploreSongs }
    }

    /**
     * Expands New Releases up to [targetCount] items (30–40) by querying the shelf's
     * "More" endpoint (with continuations) and YouTube Music's full New Releases albums
     * browse feed, then deduplicating Clean vs. Explicit pairs in favor of Explicit.
     */
    suspend fun expandedNewReleases(
        seedItems: List<ShelfItem> = emptyList(),
        moreBrowseId: String? = null,
        moreParams: String? = null,
        targetCount: Int = 40,
    ): Result<List<ShelfItem>> = call("home:expandedNewReleases") {
        val rawCollected = mutableListOf<ShelfItem>()
        rawCollected += seedItems

        suspend fun collectBrowseItems(browseId: String, params: String?, maxContinuations: Int) {
            val first = runCatching { Innertube.browse(browseId, params) }.getOrNull() ?: return
            rawCollected += InnertubeParser.parseTwoRowItemsDeep(first)
            rawCollected += InnertubeParser.parseHome(first).flatMap { it.items }
            var token = InnertubeParser.continuationToken(first)
            var page = 0
            while (token != null && page < maxContinuations && rawCollected.size < targetCount * 2) {
                val next = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
                rawCollected += InnertubeParser.parseTwoRowItemsDeep(next)
                rawCollected += InnertubeParser.parseHomeContinuation(next).flatMap { it.items }
                val nextToken = InnertubeParser.continuationToken(next)?.takeIf { it != token }
                token = nextToken
                page++
            }
        }

        fun normalizeAndFilter(items: List<ShelfItem>): List<ShelfItem> =
            items.filter { item ->
                !item.isVideo &&
                    !item.thumbnailUrl.isNullOrBlank() &&
                    (item.thumbnailUrl.startsWith("http://") || item.thumbnailUrl.startsWith("https://"))
            }.deduplicatePreferExplicit()
                .distinctBy { it.browseId ?: it.videoId ?: "${it.title.lowercase(Locale.ROOT)}:${it.subtitle.lowercase(Locale.ROOT)}" }

        if (!moreBrowseId.isNullOrBlank()) {
            collectBrowseItems(moreBrowseId, moreParams, maxContinuations = 2)
        }
        if (normalizeAndFilter(rawCollected).size < targetCount) {
            collectBrowseItems("FEmusic_new_releases_albums", null, maxContinuations = 2)
        }
        if (normalizeAndFilter(rawCollected).size < 30) {
            runCatching { shelvesOf("FEmusic_new_releases") }.getOrNull()?.forEach { rawCollected += it.items }
        }
        if (normalizeAndFilter(rawCollected).size < 30) {
            runCatching { shelvesOf("FEmusic_explore") }.getOrNull()
                ?.filter { isNewReleasesTitle(it.title) || it.items.any { item -> !item.browseId.isNullOrBlank() } }
                ?.forEach { rawCollected += it.items }
        }

        normalizeAndFilter(rawCollected).take(targetCount)
    }

    /**
     * Expands Quick Picks up to [targetCount] items (30–40) containing strictly official
     * YouTube Music catalogue songs (`MUSIC_VIDEO_TYPE_ATV` / official artist or Topic channel),
     * excluding unofficial uploads, amateur remixes, lyric videos, and third-party channels.
     */
    suspend fun expandedOfficialQuickPicks(
        seedItems: List<ShelfItem> = emptyList(),
        excludeSongIds: Set<String> = emptySet(),
        targetCount: Int = 40,
    ): Result<List<ShelfItem>> = call("home:expandedQuickPicks") {
        val collected = mutableListOf<ShelfItem>()
        val seenIds = HashSet<String>(excludeSongIds)
        val seenKeys = HashSet<String>()

        fun hasValidArtwork(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            if (!url.startsWith("http://") && !url.startsWith("https://")) return false
            return !url.contains("{w}") && !url.contains("{h}")
        }

        fun addIfOfficial(item: ShelfItem) {
            if (collected.size >= targetCount) return
            if (!item.isOfficialQuickPickSong()) return
            if (!hasValidArtwork(item.thumbnailUrl)) return
            val vid = item.videoId ?: return
            val key = "${item.title.trim().lowercase(Locale.ROOT)}:${item.subtitle.trim().lowercase(Locale.ROOT)}"
            if (seenIds.add(vid) && seenKeys.add(key)) {
                collected += item
            }
        }

        fun Song.toOfficialShelfItem(): ShelfItem = ShelfItem(
            title = title,
            subtitle = artist,
            thumbnailUrl = thumbnailUrl,
            videoId = videoId,
            browseId = null,
            isVideo = false,
            isExplicit = isExplicit == true,
            isOfficialAudio = isOfficialAudio,
            artistId = artistId,
        )

        seedItems.forEach(::addIfOfficial)

        if (collected.size < targetCount) {
            val homeRaw = runCatching { Innertube.browse("FEmusic_home") }.getOrNull()
            if (homeRaw != null) {
                val homeShelves = mutableListOf<HomeShelf>()
                homeShelves += InnertubeParser.parseHome(homeRaw)
                var token = InnertubeParser.continuationToken(homeRaw)
                var page = 0
                while (token != null && page < 2 && homeShelves.sumOf { it.items.size } < targetCount * 2) {
                    val cont = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
                    homeShelves += InnertubeParser.parseHomeContinuation(cont)
                    token = InnertubeParser.continuationToken(cont)?.takeIf { it != token }
                    page++
                }
                val prioritized = homeShelves.sortedByDescending { shelf ->
                    val t = shelf.title.lowercase(Locale.ROOT)
                    when {
                        isQuickPicksTitle(t) -> 3
                        t.contains("mix") || t.contains("recommend") || t.contains("discovery") -> 2
                        t.contains("recent") || t.contains("history") || t.contains("listen again") -> 0
                        else -> 1
                    }
                }
                prioritized.forEach { shelf ->
                    if (shelf.layout != ShelfLayout.VIDEO) {
                        shelf.items.forEach(::addIfOfficial)
                    }
                }
            }
        }

        if (collected.size < targetCount) {
            val seedVideoIds = buildList {
                collected.forEach { it.videoId?.let(::add) }
                seedItems.forEach { it.videoId?.let(::add) }
                if (size < 4 && Innertube.cookie != null) {
                    runCatching { fetchHistory() }.getOrDefault(emptyList())
                        .filter { it.isOfficialQuickPickSong() }
                        .forEach { add(it.videoId) }
                }
            }.distinct().take(4)

            for (seedId in seedVideoIds) {
                if (collected.size >= targetCount) break
                val radioSongs = runCatching { radio(seedId, preferVideo = false) }
                    .getOrNull()?.getOrNull().orEmpty()
                radioSongs.filter { it.isOfficialQuickPickSong() }
                    .forEach { addIfOfficial(it.toOfficialShelfItem()) }
            }
        }

        collected.take(targetCount)
    }

    private fun isValidRemoteArtwork(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        return !url.contains("{w}") && !url.contains("{h}")
    }

    private fun Song.toMelodicAudioShelfItem(): ShelfItem = ShelfItem(
        title = title,
        subtitle = artist,
        thumbnailUrl = thumbnailUrl,
        videoId = videoId,
        browseId = null,
        isVideo = false,
        isExplicit = isExplicit == true,
        isOfficialAudio = isOfficialAudio,
        artistId = artistId,
        isOfficialMusicVideo = isOfficialMusicVideo,
        durationText = durationText,
    )

    private fun Song.toMelodicVideoShelfItem(): ShelfItem = ShelfItem(
        title = title,
        subtitle = artist,
        thumbnailUrl = thumbnailUrl,
        videoId = videoId,
        browseId = null,
        isVideo = true,
        isExplicit = isExplicit == true,
        isOfficialAudio = false,
        artistId = artistId,
        isOfficialMusicVideo = isOfficialMusicVideo,
        durationText = durationText,
    )

    /**
     * Expands Trending Songs up to [targetCount] (30–40) strictly official YouTube Music
     * catalogue songs (`MUSIC_VIDEO_TYPE_ATV` / verified official artist or Topic channel),
     * excluding third-party user uploads, amateur remixes, and slowed edits.
     */
    suspend fun expandedOfficialTrendingSongs(
        targetCount: Int = 40,
    ): Result<List<ShelfItem>> = call("home:expandedTrending") {
        val collected = mutableListOf<ShelfItem>()
        val seenIds = HashSet<String>()
        val seenKeys = HashSet<String>()

        fun isOfficialAudioTrack(item: ShelfItem): Boolean {
            if (item.title.isBlank()) return false
            if (!isValidRemoteArtwork(item.thumbnailUrl)) return false
            val vid = item.videoId?.takeIf { it.isNotBlank() } ?: return false
            val lowerTitle = item.title.trim().lowercase(Locale.ROOT)
            val lowerSub = item.subtitle.trim().lowercase(Locale.ROOT)
            if ((lowerTitle.startsWith("\"") && lowerTitle.endsWith("\"")) ||
                lowerTitle.contains("official video") ||
                lowerTitle.contains("video oficial") ||
                lowerTitle.contains("videoclip") ||
                lowerTitle.contains("music video") ||
                lowerTitle.contains("lyric video") ||
                lowerTitle.contains("en vivo") ||
                lowerTitle.contains("(letra)") ||
                lowerTitle.contains("[letra]") ||
                lowerTitle.contains("lyrics") ||
                lowerTitle.contains("fede vigevani") ||
                lowerSub.contains("fede vigevani")
            ) return false
            return true
        }

        fun normalizeSquareArtwork(url: String?): String? {
            if (url.isNullOrBlank()) return url
            return if (url.contains("lh3.googleusercontent.com")) {
                url.replace(Regex("w\\d+-h\\d+"), "w544-h544")
            } else url
        }

        fun addIfOfficial(item: ShelfItem) {
            if (collected.size >= targetCount) return
            if (!isOfficialAudioTrack(item)) return
            val vid = item.videoId ?: return
            val key = "${item.title.trim().lowercase(Locale.ROOT)}:${item.subtitle.trim().lowercase(Locale.ROOT)}"
            if (seenIds.add(vid) && seenKeys.add(key)) {
                collected += item.copy(thumbnailUrl = normalizeSquareArtwork(item.thumbnailUrl))
            }
        }

        // Official YouTube Music "Top 100 Songs Global" playlist first so we don't get local viral videos.
        val globalTop100Ids = listOf("PL4fGSI1pDJn6puJdseH2Rt9sMvt9E2M4i")
        coroutineScope {
            globalTop100Ids.map { rawPlaylistId ->
                async {
                    runCatching { playlistAsAudio(rawPlaylistId) }
                        .getOrNull()?.getOrNull().orEmpty()
                        .ifEmpty {
                            runCatching { browseSongs("VL$rawPlaylistId") }.getOrNull()?.getOrNull()?.songs.orEmpty()
                        }
                }
            }.awaitAll()
        }.flatten().forEach { addIfOfficial(it.toMelodicAudioShelfItem()) }

        val chartShelves = mutableListOf<HomeShelf>()
        if (collected.size < targetCount) {
            runCatching { Innertube.charts(null) }.getOrNull()?.let { chartsRaw ->
                InnertubeParser.collectSongsDeep(chartsRaw)
                    .forEach { addIfOfficial(it.toMelodicAudioShelfItem()) }
                chartShelves += InnertubeParser.parseHome(chartsRaw)
            }
        }

        // The Explore page contains the public trending/top-hit shelves even when the
        // Charts page only returns artist and video charts (or hides Top Songs).
        val exploreShelves = runCatching { shelvesOf("FEmusic_explore") }.getOrDefault(emptyList())
        val trendShelves = (chartShelves + exploreShelves).filter { shelf ->
            val title = shelf.title.trim().lowercase(Locale.ROOT)
            !title.contains("artist") && !title.contains("artista") &&
                !title.contains("album") && !title.contains("álbum") &&
                !title.contains("history") && !title.contains("historial") &&
                !title.contains("quick pick") && !title.contains("selección rápida") &&
                (title.contains("trend") || title.contains("tendenc") || title.contains("chart") ||
                    title.contains("top") || title.contains("hit") || title.contains("popular"))
        }
        trendShelves.flatMap { it.items }.forEach(::addIfOfficial)

        val playlistIds = (chartShelves + trendShelves)
            .flatMap { shelf -> listOfNotNull(shelf.moreBrowseId) + shelf.items.mapNotNull { it.browseId } }
            .filter { id -> id.startsWith("VL") || id.startsWith("PL") }
            .distinct()
            .take(8)

        val playlistSongs = coroutineScope {
            playlistIds.map { browseId ->
                async {
                    val rawPlaylistId = browseId.removePrefix("VL")
                    runCatching { playlistAsAudio(rawPlaylistId) }
                        .getOrNull()?.getOrNull().orEmpty()
                        .ifEmpty {
                            runCatching { browseSongs(browseId) }.getOrNull()?.getOrNull()?.songs.orEmpty()
                        }
                }
            }.awaitAll()
        }
        playlistSongs.flatten()
            .forEach { addIfOfficial(it.toMelodicAudioShelfItem()) }

        if (collected.size < 20) {
            exploreShelves.flatMap { it.items }.forEach(::addIfOfficial)
        }

        collected.take(targetCount)
    }

    /**
     * Loads real studio albums/EPs (`MPREb_...` / `isAlbum`) recommended from listened artists
     * and Home shelves, filtering out playlists (`VL...` / Apple Music) and deduplicating Clean vs. Explicit.
     */
    suspend fun recommendedAlbumsForArtists(
        artistBrowseIds: List<String> = emptyList(),
        homeShelves: List<HomeShelf> = emptyList(),
        excludeBrowseIds: Set<String> = emptySet(),
        targetCount: Int = 24,
    ): Result<List<ShelfItem>> = call("home:recommendedAlbums") {
        val rawAlbums = mutableListOf<ShelfItem>()

        val prioritizedShelves = homeShelves.sortedByDescending { shelf ->
            val t = shelf.title.lowercase(Locale.ROOT)
            when {
                t.contains("recommended") || t.contains("recomendad") -> 4
                (t.contains("album") || t.contains("álbum")) && !isNewReleasesTitle(t) -> 3
                t.contains("for you") || t.contains("para ti") -> 2
                else -> 1
            }
        }
        prioritizedShelves.forEach { shelf ->
            shelf.items.filter { it.isRealAlbumItem() && isValidRemoteArtwork(it.thumbnailUrl) }
                .filterNot { it.browseId in excludeBrowseIds }
                .forEach(rawAlbums::add)
        }

        val targetArtists = artistBrowseIds
            .filter { it.startsWith("UC") }
            .distinct()
            .take(6)

        if (targetArtists.isNotEmpty()) {
            val gate = Semaphore(3)
            val perArtistAlbums = coroutineScope {
                targetArtists.map { artistId ->
                    async {
                        gate.withPermit {
                            val page = runCatching { artistLanding(artistId) }.getOrNull()?.getOrNull()
                                ?: return@withPermit emptyList()
                            page.sections
                                .filter { section ->
                                    val t = section.title.lowercase(Locale.ROOT)
                                    t.contains("album") || t.contains("álbum") || t.contains("single") || t.contains("ep")
                                }
                                .flatMap { it.items }
                                .filter { it.isRealAlbumItem() && isValidRemoteArtwork(it.thumbnailUrl) }
                                .filterNot { it.browseId in excludeBrowseIds }
                                .take(3)
                        }
                    }
                }.awaitAll()
            }
            val maxPerArtist = perArtistAlbums.maxOfOrNull { it.size } ?: 0
            for (round in 0 until maxPerArtist) {
                for (bucket in perArtistAlbums) {
                    bucket.getOrNull(round)?.let(rawAlbums::add)
                }
            }
        }

        if (rawAlbums.size < 12) {
            runCatching { shelvesOf("FEmusic_explore") }.getOrNull().orEmpty()
                .flatMap { it.items }
                .filter { it.isRealAlbumItem() && isValidRemoteArtwork(it.thumbnailUrl) }
                .filterNot { it.browseId in excludeBrowseIds }
                .forEach(rawAlbums::add)
        }

        rawAlbums
            .deduplicatePreferExplicit()
            .distinctBy { it.browseId ?: "${it.title.lowercase(Locale.ROOT)}:${it.subtitle.lowercase(Locale.ROOT)}" }
            .take(targetCount)
    }

    /**
     * Loads exclusively official music videos (`MUSIC_VIDEO_TYPE_OMV` or verified video uploads
     * with 16:9 thumbnail), NEVER falling back to audio-only tracks (`MUSIC_VIDEO_TYPE_ATV`).
     */
    suspend fun latestOfficialMusicVideos(
        artistBrowseIds: List<String> = emptyList(),
        artistNames: List<String> = emptyList(),
        homeShelves: List<HomeShelf> = emptyList(),
        targetCount: Int = 16,
    ): Result<List<ShelfItem>> = call("home:latestVideos") {
        val collected = mutableListOf<ShelfItem>()
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()

        fun addIfVideo(item: ShelfItem) {
            if (collected.size >= targetCount) return
            if (!item.isOfficialMusicVideoItem()) return
            if (!isValidRemoteArtwork(item.thumbnailUrl)) return
            val vid = item.videoId ?: return
            val normTitle = item.title.trim().lowercase(Locale.ROOT)
            if (seenIds.add(vid) && seenTitles.add(normTitle)) {
                collected += item
            }
        }

        homeShelves
            .filter { shelf ->
                val t = shelf.title.trim().lowercase(Locale.ROOT)
                !t.contains("shorts") && t != "clips" &&
                    (shelf.layout == ShelfLayout.VIDEO || t.contains("music video") || t.contains("vídeo") || t.contains("video"))
            }
            .flatMap { it.items }
            .forEach(::addIfVideo)

        val targetArtists = artistBrowseIds
            .filter { it.startsWith("UC") }
            .distinct()
            .take(5)

        if (collected.size < targetCount && targetArtists.isNotEmpty()) {
            val gate = Semaphore(3)
            val perArtistVideos = coroutineScope {
                targetArtists.map { artistId ->
                    async {
                        gate.withPermit {
                            val page = runCatching { artistLanding(artistId) }.getOrNull()?.getOrNull()
                                ?: return@withPermit emptyList()
                            page.sections
                                .filter { section ->
                                    val t = section.title.trim().lowercase(Locale.ROOT)
                                    !t.contains("shorts") && t != "clips" &&
                                        (section.layout == ShelfLayout.VIDEO || t.contains("video") || t.contains("vídeo"))
                                }
                                .flatMap { it.items }
                                .filter { it.isOfficialMusicVideoItem() && isValidRemoteArtwork(it.thumbnailUrl) }
                                .take(3)
                        }
                    }
                }.awaitAll()
            }
            val maxPerArtist = perArtistVideos.maxOfOrNull { it.size } ?: 0
            for (round in 0 until maxPerArtist) {
                for (bucket in perArtistVideos) {
                    bucket.getOrNull(round)?.let(::addIfVideo)
                }
            }
        }

        if (collected.size < 10 && artistNames.isNotEmpty()) {
            val gate = Semaphore(3)
            val searchBuckets = coroutineScope {
                artistNames.distinct().take(4).map { name ->
                    async {
                        gate.withPermit {
                            val results = runCatching { search("$name official music video", SearchFilter.VIDEOS) }
                                .getOrNull()?.getOrNull().orEmpty()
                            results.mapNotNull { res ->
                                when (res) {
                                    is SearchResult.TopTrack -> res.song
                                    is SearchResult.Track -> res.song
                                    is SearchResult.Browse -> null
                                }
                            }
                                .filter { it.isOfficialMusicVideoItem() && isValidRemoteArtwork(it.thumbnailUrl) }
                                .sortedByDescending { it.isOfficialMusicVideo == true }
                                .map { it.toMelodicVideoShelfItem() }
                                .take(3)
                        }
                    }
                }.awaitAll()
            }
            val maxPerArtist = searchBuckets.maxOfOrNull { it.size } ?: 0
            for (round in 0 until maxPerArtist) {
                for (bucket in searchBuckets) {
                    bucket.getOrNull(round)?.let(::addIfVideo)
                }
            }
        }

        collected.take(targetCount)
    }

    /**
     * Loads YouTube Music "From the community" / "De la comunidad" playlists from Home shelves,
     * Home continuations, Explore, or community playlist search fallback.
     */
    suspend fun communityPlaylists(
        homeShelves: List<HomeShelf> = emptyList(),
        targetCount: Int = 6,
    ): Result<List<ShelfItem>> = call("home:communityPlaylists") {
        val collected = mutableListOf<ShelfItem>()
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()

        fun isCommunityShelfTitle(title: String): Boolean {
            val t = title.trim().lowercase(Locale.ROOT)
            return t.contains("from the community") ||
                t.contains("de la comunidad") ||
                t.contains("community playlist") ||
                t.contains("trending community") ||
                t.contains("listas populares de la comunidad") ||
                t.contains("listas de la comunidad") ||
                t.contains("comunidad")
        }

        val excludedAutoPrefixes = setOf("vllm", "vlse", "vlrd", "vlolak")
        val junkTerms = listOf(
            "karaoke", "sing king", "instrumental", "8d audio", "sped up",
            "slowed", "lyrics", "letra", "nightcore", "bass boosted", "tribute",
        )

        fun isValidCommunityPlaylistItem(item: ShelfItem): Boolean {
            if (item.isVideo || !isValidRemoteArtwork(item.thumbnailUrl)) return false
            val bId = item.browseId?.trim() ?: return false
            val lowerId = bId.lowercase(Locale.ROOT)
            if (!lowerId.startsWith("vl") && !lowerId.startsWith("pl")) return false
            if (excludedAutoPrefixes.any { lowerId.startsWith(it) }) return false
            val lowerTitle = item.title.lowercase(Locale.ROOT)
            if (junkTerms.any { lowerTitle.contains(it) }) return false
            return true
        }

        fun addCandidate(item: ShelfItem) {
            if (collected.size >= targetCount) return
            if (!isValidCommunityPlaylistItem(item)) return
            val bId = item.browseId?.trim() ?: return
            val normTitle = item.title.trim().lowercase(Locale.ROOT)
            if (seenIds.add(bId) && seenTitles.add(normTitle)) {
                collected += item
            }
        }

        homeShelves
            .filter { isCommunityShelfTitle(it.title) }
            .flatMap { it.items }
            .forEach(::addCandidate)

        if (collected.size < targetCount) {
            val homeRaw = runCatching { Innertube.browse("FEmusic_home") }.getOrNull()
            if (homeRaw != null) {
                InnertubeParser.parseHome(homeRaw)
                    .filter { isCommunityShelfTitle(it.title) }
                    .flatMap { it.items }
                    .forEach(::addCandidate)
                var token = InnertubeParser.continuationToken(homeRaw)
                var page = 0
                while (token != null && page < 2 && collected.size < targetCount) {
                    val cont = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
                    InnertubeParser.parseHomeContinuation(cont)
                        .filter { isCommunityShelfTitle(it.title) }
                        .flatMap { it.items }
                        .forEach(::addCandidate)
                    token = InnertubeParser.continuationToken(cont)?.takeIf { it != token }
                    page++
                }
            }
        }

        if (collected.size < targetCount) {
            runCatching { shelvesOf("FEmusic_explore") }.getOrNull().orEmpty()
                .filter { isCommunityShelfTitle(it.title) }
                .flatMap { it.items }
                .forEach(::addCandidate)
        }

        if (collected.size < 4) {
            val results = runCatching { search("community playlist", SearchFilter.PLAYLISTS) }
                .getOrNull()?.getOrNull().orEmpty()
            results.mapNotNull { res ->
                val item = (res as? SearchResult.Browse)?.item ?: return@mapNotNull null
                ShelfItem(
                    title = item.title,
                    subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl,
                    videoId = null,
                    browseId = item.browseId,
                )
            }.forEach(::addCandidate)
        }

        collected.take(targetCount)
    }

    private const val HISTORY = "FEmusic_history"
    const val RECENT_TITLE = "Recents"

    /** Enough to scroll through, short of turning the shelf into the history page. */
    private const val RECENT_LIMIT = 20

    private suspend fun shelvesOf(browseId: String): List<HomeShelf> =
        InnertubeParser.parseHome(Innertube.browse(browseId, authenticated = Innertube.personalizeFeeds))

    /** The server-defined mood and genre categories used by Explore. */
    suspend fun moodAndGenres(includeForYou: Boolean = false): Result<List<MoodGenreSection>> = call("moods-and-genres") {
        InnertubeParser.parseMoodAndGenres(
            Innertube.browse("FEmusic_moods_and_genres", authenticated = Innertube.personalizeFeeds),
            includeForYou = includeForYou,
        )
    }

    /**
     * The playlist shelves behind one mood/genre category. This result also
     * supplies its tile artwork, so caching it avoids a second request when a
     * user taps a category whose cover has already appeared.
     */
    suspend fun moodGenreShelves(browseId: String, params: String?): Result<List<HomeShelf>> {
        val key = "$browseId:${params.orEmpty()}"
        moodGenreShelfCache[key]?.let { return Result.success(it) }
        return call("mood-genre:$browseId") {
            val response = Innertube.browse(browseId, params, authenticated = Innertube.personalizeFeeds)
            val shelves = InnertubeParser.parseHome(response)
            val description = InnertubeParser.parseDescription(response)?.trim()?.takeIf(String::isNotEmpty)
            if (description != null && shelves.isNotEmpty()) {
                shelves.mapIndexed { index, shelf -> if (index == 0) shelf.copy(subtitle = description) else shelf }
            } else shelves
        }.also { result -> result.getOrNull()?.let { moodGenreShelfCache.putIfAbsent(key, it) } }
    }

    /** A category card borrows the first real cover from the playlists it opens. */
    suspend fun moodGenreArtwork(browseId: String, params: String?): Result<List<String>> =
        moodGenreShelves(browseId, params).map { shelves ->
            shelves.asSequence().flatMap { it.items.asSequence() }
                .mapNotNull(ShelfItem::thumbnailUrl)
                .distinct()
                .take(2)
                .toList()
        }

    /** One page of a search response, with the token for its next page if present. */
    data class SearchPage(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    /**
     * Fetches only the first search page. Publishing it immediately keeps the
     * search responsive; the UI asks [searchContinuation] for later pages as
     * the listener reaches the end of the list.
     */
    suspend fun searchPage(query: String, filter: SearchFilter, anonymous: Boolean = true): Result<SearchPage> =
        call("search:${filter.name}") {
            InnertubeParser.parseSearchPage(
                Innertube.search(query, filter.params, anonymous),
                includeVideos = filter == SearchFilter.VIDEOS,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    /** Fetches the next page of a search only when the result list needs it. */
    suspend fun searchContinuation(token: String, filter: SearchFilter): Result<SearchPage> = call("search:continuation") {
        InnertubeParser.parseSearchPage(
            Innertube.searchContinuation(token),
            includeVideos = filter == SearchFilter.VIDEOS,
        ).let { page ->
            SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
        }
    }

    /** Search-page quality filters used only by the Melodic Dark presentation. */
    suspend fun searchMelodicPage(query: String, filter: SearchFilter, anonymous: Boolean = true): Result<SearchPage> =
        searchPage(query, filter, anonymous).map { page ->
            page.copy(rows = filterMelodicSearchResults(query, filter, page.rows))
        }

    suspend fun searchMelodicContinuation(token: String, query: String, filter: SearchFilter): Result<SearchPage> =
        searchContinuation(token, filter).map { page ->
            page.copy(rows = filterMelodicSearchResults(query, filter, page.rows))
        }

    /** Filters catalog rows for the Melodic Dark search shelves without changing other themes. */
    fun filterMelodicSearchResults(query: String, filter: SearchFilter, rows: List<SearchResult>): List<SearchResult> {
        val allowAlternateVideos = hasAlternativeVideoIntent(query)
        val queryTokens = searchTokens(query).filterNot { it in SEARCH_QUERY_STOP_WORDS }
        val seenSongs = HashSet<String>()
        return buildList {
            rows.forEach { result ->
                val song = when (result) {
                    is SearchResult.TopTrack -> result.song
                    is SearchResult.Track -> result.song
                    is SearchResult.Browse -> null
                }
                if (song != null) {
                    val keep = when (filter) {
                        SearchFilter.VIDEOS -> song.isVideo && isRelevantMusicVideo(song, queryTokens, allowAlternateVideos)
                        // Keep YouTube Music's promoted Top result intact: its
                        // shelf classification is stronger than row heuristics.
                        SearchFilter.ALL -> result is SearchResult.TopTrack || if (song.isVideo) {
                            isRelevantMusicVideo(song, queryTokens, allowAlternateVideos)
                        } else {
                            isLikelyMusicalSearchResult(song, queryTokens)
                        }
                        SearchFilter.SONGS -> isRealSearchSong(song, queryTokens)
                        else -> false
                    }
                    if (keep) {
                        val mediaType = if (song.isVideo) "video" else "audio"
                        val key = "$mediaType|${normalizedSearchText(song.title)}|${normalizedSearchText(song.artist)}"
                        if (seenSongs.add(key)) add(result)
                    }
                } else if (result is SearchResult.Browse) {
                    val item = result.item
                    when (filter) {
                        SearchFilter.ALL -> if (
                            item.type != BrowseType.ALBUM || isFullAlbumSearchResult(item.title, item.subtitle)
                        ) add(result)
                        SearchFilter.ALBUMS -> if (item.type == BrowseType.ALBUM && isFullAlbumSearchResult(item.title, item.subtitle)) add(result)
                        SearchFilter.ARTISTS -> if (item.type == BrowseType.ARTIST) add(result)
                        else -> Unit
                    }
                }
            }
        }.let { filtered ->
            if (filter == SearchFilter.VIDEOS && !allowAlternateVideos) {
                filtered.sortedByDescending { result ->
                    val song = (result as? SearchResult.Track)?.song ?: return@sortedByDescending 0
                    (if (artistMatchesQuery(song.artist, queryTokens)) 100 else 0) +
                        (if (song.isOfficialMusicVideo == true) 50 else 0)
                }
            } else filtered
        }
    }

    /**
     * Compatibility helper for callers that need candidates but not a scrolling
     * result screen. Those callers need the first, most relevant page only.
     */
    suspend fun search(query: String, filter: SearchFilter): Result<List<SearchResult>> =
        searchPage(query, filter).map { it.rows }

    /** Native YouTube Music video search, ranked against the requested artist or song. */
    suspend fun searchRelevantVideos(query: String): Result<List<SearchResult.Track>> =
        searchPage(query, SearchFilter.VIDEOS).map { page ->
            filterMelodicSearchResults(query, SearchFilter.VIDEOS, page.rows)
                .filterIsInstance<SearchResult.Track>()
                .take(10)
        }

    /** Fills sparse Melodic Dark search shelves in parallel using the detected primary artist. */
    suspend fun enrichMelodicSearchResults(
        query: String,
        filter: SearchFilter,
        rows: List<SearchResult>,
    ): List<SearchResult> {
        if (filter !in setOf(SearchFilter.ALL, SearchFilter.SONGS, SearchFilter.VIDEOS, SearchFilter.ALBUMS, SearchFilter.ARTISTS)) return rows

        val songCount = rows.count { it is SearchResult.Track && !it.song.isVideo }
        val videoCount = rows.count { it is SearchResult.Track && it.song.isVideo }
        val albumCount = rows.count { it is SearchResult.Browse && it.item.type == BrowseType.ALBUM }
        val artistCount = rows.count { it is SearchResult.Browse && it.item.type == BrowseType.ARTIST }

        val needSongs = (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) && songCount < 5
        val needVideos = (filter == SearchFilter.ALL || filter == SearchFilter.VIDEOS) && videoCount < 4
        val needAlbums = (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) && albumCount < 3
        val needArtists = (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) && artistCount < 4
        if (!needSongs && !needVideos && !needAlbums && !needArtists) return rows

        val directArtist = rows.filterIsInstance<SearchResult.Browse>()
            .firstOrNull { it.item.type == BrowseType.ARTIST }?.item
        val firstTrackSong = rows.firstNotNullOfOrNull { row ->
            when (row) {
                is SearchResult.TopTrack -> row.song
                is SearchResult.Track -> row.song
                is SearchResult.Browse -> null
            }?.takeIf { it.artist.isNotBlank() }
        }
        val firstAlbum = rows.filterIsInstance<SearchResult.Browse>()
            .firstOrNull { it.item.type == BrowseType.ALBUM }?.item

        var matchedArtistItem = directArtist
        var primaryArtistId = directArtist?.browseId ?: firstTrackSong?.artistId
        var primaryArtistName = directArtist?.title
            ?: firstTrackSong?.artist?.let(::extractPrimaryArtistName)
            ?: firstAlbum?.subtitle?.let(::extractArtistFromAlbumSubtitle)

        if (primaryArtistId == null || primaryArtistName.isNullOrBlank()) {
            val artistLookupQuery = primaryArtistName?.takeIf { it.isNotBlank() } ?: query
            val matchedArtist = searchPage(artistLookupQuery, SearchFilter.ARTISTS).getOrNull()?.rows
                ?.filterIsInstance<SearchResult.Browse>()
                ?.firstOrNull { it.item.type == BrowseType.ARTIST }
                ?.item
            if (matchedArtist != null) {
                matchedArtistItem = matchedArtist
                if (primaryArtistId == null) primaryArtistId = matchedArtist.browseId
                if (primaryArtistName.isNullOrBlank()) primaryArtistName = matchedArtist.title
            }
        }
        val artistName = primaryArtistName?.takeIf { it.isNotBlank() } ?: return rows
        val artistTokens = searchTokens(artistName).filterNot { it in SEARCH_QUERY_STOP_WORDS }
        val allowAlternateVideos = hasAlternativeVideoIntent(query)

        return coroutineScope {
            val artistPageDeferred = primaryArtistId?.let { id ->
                async { artistLanding(id).getOrNull() }
            }
            val videosDeferred = if (needVideos) {
                async { searchPage(artistName, SearchFilter.VIDEOS).getOrNull()?.rows.orEmpty() }
            } else null
            val albumsDeferred = if (needAlbums) {
                async { searchPage(artistName, SearchFilter.ALBUMS).getOrNull()?.rows.orEmpty() }
            } else null
            val artistsDeferred = if (needArtists) {
                async { searchPage(artistName, SearchFilter.ARTISTS).getOrNull()?.rows.orEmpty() }
            } else null
            val songsDeferred = if (needSongs) {
                async { searchPage(artistName, SearchFilter.SONGS).getOrNull()?.rows.orEmpty() }
            } else null

            val page = artistPageDeferred?.await()
            val resolvedArtistName = page?.name?.takeIf { it.isNotBlank() } ?: artistName
            val shelves = page?.sections.orEmpty()
            val additions = mutableListOf<SearchResult>()

            if (needSongs) {
                val seenSongIds = rows.filterIsInstance<SearchResult.Track>()
                    .filterNot { it.song.isVideo }
                    .mapTo(HashSet()) { it.song.videoId }
                val seenSongKeys = rows.filterIsInstance<SearchResult.Track>()
                    .filterNot { it.song.isVideo }
                    .mapTo(HashSet()) { "${normalizedSearchText(it.song.title)}|${normalizedSearchText(it.song.artist)}" }
                val targetSongs = if (filter == SearchFilter.SONGS) 8 else 6
                val needed = (targetSongs - songCount).coerceAtLeast(0)
                val songCandidates = (
                    songsDeferred?.await().orEmpty().filterIsInstance<SearchResult.Track>().map { it.song } +
                        page?.songs.orEmpty()
                    ).asSequence()
                    .filter { song ->
                        val effectiveSong = if (song.artist.isBlank()) song.copy(artist = resolvedArtistName) else song
                        isRealSearchSong(effectiveSong, artistTokens)
                    }
                    .map { song -> if (song.artist.isBlank()) song.copy(artist = resolvedArtistName) else song }
                    .filter { song ->
                        val key = "${normalizedSearchText(song.title)}|${normalizedSearchText(song.artist)}"
                        seenSongIds.add(song.videoId) && seenSongKeys.add(key)
                    }
                    .take(needed)
                songCandidates.forEach { additions += SearchResult.Track(it) }
            }

            if (needVideos) {
                val seenVideoIds = rows.filterIsInstance<SearchResult.Track>()
                    .filter { it.song.isVideo }
                    .mapTo(HashSet()) { it.song.videoId }
                val seenVideoKeys = rows.filterIsInstance<SearchResult.Track>()
                    .filter { it.song.isVideo }
                    .mapTo(HashSet()) { "${normalizedSearchText(it.song.title)}|${normalizedSearchText(it.song.artist)}" }
                val targetVideos = if (filter == SearchFilter.VIDEOS) 6 else 5
                val needed = (targetVideos - videoCount).coerceAtLeast(0)

                val searchVideoCandidates = videosDeferred?.await().orEmpty()
                    .filterIsInstance<SearchResult.Track>()
                    .map { it.song }
                    .filter { it.isVideo && isRelevantMusicVideo(it, artistTokens, allowAlternateVideos) }
                val shelfVideoCandidates = shelves.filter { shelf ->
                    val title = normalizedSearchText(shelf.title)
                    "video" in title || "music" in title
                }.flatMap { it.items }.filter { item ->
                    item.isVideo && item.videoId != null &&
                        (item.isOfficialMusicVideo == true || item.artistId == primaryArtistId) &&
                        (allowAlternateVideos || SEARCH_UNOFFICIAL_VIDEO_MARKERS.none { marker ->
                            marker in normalizedSearchText("${item.title} ${item.subtitle}")
                        })
                }.map { item ->
                    Song(
                        item.videoId!!,
                        item.title,
                        resolvedArtistName,
                        item.thumbnailUrl,
                        artistId = item.artistId,
                        isVideo = true,
                        isOfficialMusicVideo = item.isOfficialMusicVideo,
                    )
                }

                (searchVideoCandidates + shelfVideoCandidates).asSequence()
                    .filter { song ->
                        val key = "${normalizedSearchText(song.title)}|${normalizedSearchText(song.artist)}"
                        seenVideoIds.add(song.videoId) && seenVideoKeys.add(key)
                    }
                    .take(needed)
                    .forEach { additions += SearchResult.Track(it) }
            }

            if (needAlbums) {
                val seenAlbumIds = rows.filterIsInstance<SearchResult.Browse>()
                    .filter { it.item.type == BrowseType.ALBUM }
                    .mapTo(HashSet()) { it.item.browseId }
                val seenAlbumTitles = rows.filterIsInstance<SearchResult.Browse>()
                    .filter { it.item.type == BrowseType.ALBUM }
                    .mapTo(HashSet()) { normalizedSearchText(it.item.title) }
                val targetAlbums = if (filter == SearchFilter.ALBUMS) 6 else 4
                val needed = (targetAlbums - albumCount).coerceAtLeast(0)

                val shelfAlbums = shelves.filter { shelf ->
                    val title = normalizedSearchText(shelf.title)
                    "album" in title || "discograph" in title || "discograf" in title || "release" in title || "lanzamiento" in title
                }.flatMap { it.items }
                    .filter { it.browseId != null && it.isAlbum && isFullAlbumSearchResult(it.title, it.subtitle) }
                    .map { item -> BrowseItem(item.browseId!!, item.title, item.subtitle, item.thumbnailUrl, BrowseType.ALBUM) }

                val searchAlbums = albumsDeferred?.await().orEmpty()
                    .filterIsInstance<SearchResult.Browse>()
                    .map { it.item }
                    .filter { it.type == BrowseType.ALBUM && isFullAlbumSearchResult(it.title, it.subtitle) }

                (shelfAlbums + searchAlbums).asSequence()
                    .filter { item ->
                        seenAlbumIds.add(item.browseId) && seenAlbumTitles.add(normalizedSearchText(item.title))
                    }
                    .take(needed)
                    .forEach { additions += SearchResult.Browse(it) }
            }

            if (needArtists) {
                val seenArtistIds = rows.filterIsInstance<SearchResult.Browse>()
                    .filter { it.item.type == BrowseType.ARTIST }
                    .mapTo(HashSet()) { it.item.browseId }
                val targetArtists = if (filter == SearchFilter.ARTISTS) 6 else 5
                val needed = (targetArtists - artistCount).coerceAtLeast(0)

                val shelfArtists = shelves.filter { shelf ->
                    val title = normalizedSearchText(shelf.title)
                    SEARCH_SIMILAR_ARTIST_SHELF_TITLES.any { it in title }
                }.flatMap { it.items }
                    .filter { it.browseId?.startsWith("UC") == true }
                    .map { item ->
                        BrowseItem(
                            item.browseId!!,
                            item.title,
                            item.subtitle.ifBlank { "Artist" },
                            item.thumbnailUrl,
                            BrowseType.ARTIST,
                        )
                    }

                val searchArtists = artistsDeferred?.await().orEmpty()
                    .filterIsInstance<SearchResult.Browse>()
                    .map { it.item }
                    .filter { it.type == BrowseType.ARTIST }

                val primaryArtistEntry = matchedArtistItem?.let { listOf(it) } ?: emptyList()

                (primaryArtistEntry + shelfArtists + searchArtists).asSequence()
                    .filter { item -> seenArtistIds.add(item.browseId) }
                    .take(needed)
                    .forEach { additions += SearchResult.Browse(it) }
            }

            (rows + additions).distinctBy(::searchResultIdentity)
        }
    }

    private fun extractPrimaryArtistName(artist: String): String =
        artist.split(Regex("\\s*(?:,|&|\\bfeat\\.|\\bft\\.|\\bx\\b|/)\\s*", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: artist.trim()

    private fun extractArtistFromAlbumSubtitle(subtitle: String): String? {
        val parts = subtitle.split("•").map { it.trim() }.filter { it.isNotBlank() }
        return parts.firstOrNull { part ->
            val norm = normalizedSearchText(part)
            norm !in setOf("album", "ep", "single", "sencillo") && !Regex("^\\d{4}$").matches(norm)
        }
    }

    private fun searchResultIdentity(result: SearchResult): String = when (result) {
        is SearchResult.TopTrack -> "top:${result.song.videoId}"
        is SearchResult.Track -> "track:${result.song.videoId}"
        is SearchResult.Browse -> "browse:${result.item.browseId}"
    }

    private fun isRealSearchSong(song: Song, queryTokens: List<String>): Boolean {
        if (song.videoId.isBlank() || song.title.isBlank() || song.artist.isBlank() || song.isVideo) return false
        if (song.isOfficialAudio == false || song.isOfficialMusicVideo == true) return false
        val metadata = normalizedSearchText("${song.title} ${song.artist}")
        if (SEARCH_SPOKEN_OR_FAN_MARKERS.any { marker -> marker in metadata }) return false
        val artistMatch = artistMatchesQuery(song.artist, queryTokens)
        if (song.isOfficialAudio != true && !artistMatch) return false
        if (queryTokens.isEmpty()) return true
        val contentTokens = searchTokens("${song.title} ${song.artist}")
        val matched = queryTokens.count { queryToken ->
            contentTokens.any { contentToken -> contentToken.startsWith(queryToken) || queryToken.startsWith(contentToken) }
        }
        return matched >= ((queryTokens.size + 1) / 2).coerceAtLeast(1)
    }

    /** Less strict qualification for mixed search so generic artist queries keep catalogue tracks. */
    private fun isLikelyMusicalSearchResult(song: Song, queryTokens: List<String>): Boolean {
        if (song.videoId.isBlank() || song.title.isBlank() || song.isVideo) return false
        if (song.isOfficialAudio == false || song.isOfficialMusicVideo == true) return false
        val metadata = normalizedSearchText("${song.title} ${song.artist}")
        if (SEARCH_SPOKEN_OR_FAN_MARKERS.any { marker -> marker in metadata }) return false
        if (song.artist.isBlank() && song.isOfficialAudio != true) return false
        if (queryTokens.isEmpty() || song.isOfficialAudio == true) return true
        return queryTokens.any { token -> token in searchTokens("${song.title} ${song.artist}") }
    }

    private fun isRelevantMusicVideo(song: Song, queryTokens: List<String>, allowAlternateVideos: Boolean): Boolean {
        if (song.videoId.isBlank() || song.title.isBlank() || song.isOfficialAudio == true) return false
        val titleAndArtist = normalizedSearchText("${song.title} ${song.artist}")
        if (!allowAlternateVideos && SEARCH_SPOKEN_MARKERS.any { it in titleAndArtist }) return false
        if (queryTokens.isNotEmpty()) {
            val allTokens = searchTokens("${song.title} ${song.artist}")
            val matched = queryTokens.count { queryToken ->
                allTokens.any { contentToken -> contentToken.startsWith(queryToken) || queryToken.startsWith(contentToken) }
            }
            if (matched < ((queryTokens.size + 1) / 2).coerceAtLeast(1)) return false
        }
        if (allowAlternateVideos) return true
        val artistMatch = artistMatchesQuery(song.artist, queryTokens)
        val fanUpload = SEARCH_UNOFFICIAL_VIDEO_MARKERS.any { it in titleAndArtist }
        return !fanUpload && (song.isOfficialMusicVideo == true || artistMatch)
    }

    private fun isFullAlbumSearchResult(title: String, subtitle: String): Boolean {
        val metadata = normalizedSearchText("$title $subtitle")
        val releaseType = normalizedSearchText(subtitle)
        return !Regex("\\b(single|sencillo)\\b").containsMatchIn(releaseType) &&
            SEARCH_UNOFFICIAL_ALBUM_MARKERS.none { it in metadata }
    }

    private fun artistMatchesQuery(artist: String, queryTokens: List<String>): Boolean {
        if (artist.isBlank() || queryTokens.isEmpty()) return false
        val artistTokens = searchTokens(artist)
        return queryTokens.any { queryToken ->
            artistTokens.any { artistToken -> artistToken.startsWith(queryToken) || queryToken.startsWith(artistToken) }
        }
    }

    private fun searchTokens(value: String): List<String> =
        normalizedSearchText(value).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 1 }

    private fun normalizedSearchText(value: String): String = Normalizer
        .normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

    private fun hasAlternativeVideoIntent(query: String): Boolean {
        val normalized = " ${searchTokens(query).joinToString(" ")} "
        return SEARCH_ALTERNATIVE_VIDEO_INTENTS.any { intent ->
            normalized.contains(" ${normalizedSearchText(intent)} ")
        }
    }

    private val SEARCH_QUERY_STOP_WORDS = setOf("the", "a", "an", "and", "de", "del", "la", "el", "los", "las", "by", "official", "video", "music", "song")
    private val SEARCH_SPOKEN_MARKERS = listOf("interview", "entrevista", "podcast", "podcasts", "episode", "episodio", "reaction", "reaccion", "reacciona", "reaccionando", "review", "commentary", "comentario", "analisis")
    private val SEARCH_SPOKEN_OR_FAN_MARKERS = SEARCH_SPOKEN_MARKERS + listOf("type beat", "instrumental", "karaoke", "cover", "slowed", "reverb", "lofi", "lo fi", "piano version", "originally performed by", "la reaccion de")
    private val SEARCH_UNOFFICIAL_VIDEO_MARKERS = listOf("type beat", "pianonest", "tomo beats", "fan made", "fan-made", "reaction", "reaccion", "slowed", "reverb", "lofi", "lo fi", "instrumental", "karaoke", "cover", "live", "en vivo", "concert", "concierto", "piano")
    private val SEARCH_UNOFFICIAL_ALBUM_MARKERS = listOf("type beat", "beat instrumental", "originally performed by", "karaoke", "cover album")
    private val SEARCH_ALTERNATIVE_VIDEO_INTENTS = listOf("concierto", "concert", "live", "en vivo", "cover", "remix", "instrumental", "piano", "lofi", "lo-fi", "slowed", "reverb", "reaccion", "reaction")
    private val SEARCH_SIMILAR_ARTIST_SHELF_TITLES = listOf(
        "similar",
        "related",
        "fans also like",
        "fans might also like",
        "listeners also like",
        "a los fans tambien les gusta",
        "artistas similares",
        "relacionados",
    )

    /** Popular artist channels from the regional Charts page, with global fallback. */
    suspend fun chartArtists(country: String?): Result<List<BrowseItem>> = call("charts:artists") {
        suspend fun artists(region: String?) = InnertubeParser.parseHome(Innertube.charts(region))
            .firstOrNull { shelf -> shelf.items.any { it.videoId == null && it.browseId?.startsWith("UC") == true } }
            ?.items.orEmpty()
            .filter { it.videoId == null && it.browseId?.startsWith("UC") == true }
            .map { BrowseItem(it.browseId!!, it.title, it.subtitle, it.thumbnailUrl, BrowseType.ARTIST) }
        val regional = country?.let { artists(it) }.orEmpty()
        regional.ifEmpty { artists(null) }
    }

    private fun SearchResult.identityKey(): String = when (this) {
        is SearchResult.TopTrack -> "v:${song.videoId}"
        is SearchResult.Track -> "v:${song.videoId}"
        is SearchResult.Browse -> "b:${item.browseId}"
    }

    /**
     * What YouTube Music would suggest completing [input] to, for the search
     * field's typeahead. Unfiltered on purpose: a suggestion is a query, and
     * which tab it is then run against is the user's to pick afterwards.
     */
    suspend fun searchSuggestions(input: String): Result<List<String>> =
        call("suggest") {
            InnertubeParser.parseSearchSuggestions(Innertube.searchSuggestions(input))
        }

    /**
     * Live media results for the typeahead phase — a lightweight search that
     * returns tracks, artists, and albums so the dropdown can show playable
     * cards alongside text completions. Uses the ALL filter to get mixed
     * results quickly; callers may want to limit how many they display.
     *
     * Deliberately unauthenticated: [Innertube.searchTypeahead] strips the
     * session cookie so YouTube Music does not log each debounced keystroke
     * to the account's server-side search history. Confirmed searches (Enter /
     * IME Search / tapping a suggestion) still use the normal authenticated
     * [searchPage] path and are recorded properly.
     */
    suspend fun searchTypeahead(input: String): Result<SearchPage> =
        call("typeahead:$input") {
            InnertubeParser.parseSearchPage(
                Innertube.searchTypeahead(input),
                includeVideos = false,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    /**
     * The catalogue (audio-only) release of a music-video upload: YouTube
     * Music's own pairing when it has one (see [officialVersion]), otherwise
     * a search on the title and artist, taking the closest song match.
     * Called before a video-tagged [Song] ever reaches the queue, so
     * playback, the mini player/notification, and YouTube's own history all
     * see the audio track — never the video upload's title, art or id.
     *
     * Matched through [TrackMatcher] rather than a bare title compare, for
     * the same reason [SourceResolver][com.music.bitchord.data.sources.SourceResolver]
     * does: a query for a niche title can come back with nothing that is
     * really the recording, and taking the first row regardless was landing
     * on a same-language, wrong-song hit — a Telugu folk video resolving to
     * an unrelated devotional track was reported from exactly this path.
     * [TrackMatcher.best] returning null is a normal answer, not a failure to
     * work around.
     *
     * Returns [song] unchanged when it isn't a video, or when nothing better
     * turns up — playing the video's own audio track beats guessing at a
     * substitute. It only runs when asked for: the player's switch, or the
     * music-only setting, never otherwise as part of queueing or playback.
     *
     * "Nothing turned up" is only remembered when the searches actually
     * answered. A search that failed says nothing about the song, and caching
     * it left the track on its video for the rest of the session.
     *
     * [search] already drops video rows from its results (see
     * [InnertubeParser.parseSearch]), so every candidate here is audio-only
     * without a second check.
     */
    suspend fun resolveAudio(song: Song): Song {
        if (!song.isVideo) return song
        audioVersionCache[song.videoId]?.let { return it }
        officialVersion(song, wantAudio = true)?.let { audio ->
            audioVersionCache[song.videoId] = audio
            return audio
        }
        val target = TrackMatcher.targetOf(song)
        var searchFailed = false
        for (query in TrackMatcher.queries(target)) {
            val candidates = search(query, SearchFilter.SONGS)
                .onFailure { searchFailed = true }
                .getOrNull()
                ?.filterIsInstance<SearchResult.Track>()
                ?.map { it.song }
                .orEmpty()
            TrackMatcher.best(candidates, target)?.let { match ->
                Log.d(TAG, "audio switch: '${song.title}' -> '${match.title}' ($query)")
                audioVersionCache[song.videoId] = match
                return match
            }
            // Music-video timing is visual timing, not the audio release's
            // timing. The manual switch may therefore use the exact official
            // song/artist match even when the video has a long intro or outro.
            TrackMatcher.bestOfficialAudioForVideo(candidates, target)?.let { match ->
                Log.d(TAG, "audio switch: accepted video/runtime drift '${song.title}' -> '${match.title}' ($query)")
                audioVersionCache[song.videoId] = match
                return match
            }
        }
        Log.w(TAG, "audio switch: no official song match for '${song.title}' by '${song.artist}'")
        if (!searchFailed) audioVersionCache[song.videoId] = song
        return song
    }

    /**
     * The inverse of [resolveAudio]: finds the video/music-video version of an
     * audio-only track, used when switching back from audio to video.
     * Resolves an audio-only track to its video version.
     *
     * This is the inverse of [resolveAudio] - it finds the music video
     * for a catalogue track. Returns null when no video version is found.
     */
    suspend fun resolveVideo(song: Song): Song? {
        if (song.isVideo) return null
        videoVersionCache[song.videoId]?.let { return it }
        officialVersion(song, wantAudio = false)?.let { video ->
            videoVersionCache[song.videoId] = video
            return video
        }
        val target = TrackMatcher.targetOf(song)
        for (query in TrackMatcher.queries(target)) {
            val candidates = search(query, SearchFilter.VIDEOS)
                .getOrNull()
                ?.filterIsInstance<SearchResult.Track>()
                ?.map { it.song }
                .orEmpty()
            TrackMatcher.best(candidates, target)?.let { match ->
                Log.d(TAG, "video switch: '${song.title}' -> '${match.title}' ($query)")
                videoVersionCache[song.videoId] = match
                return match
            }
        }
        Log.w(TAG, "video switch: no video match for '${song.title}' by '${song.artist}'")
        videoVersionCache[song.videoId] = null
        return null
    }

    /**
     * The other version of [song] as YouTube Music pairs it — the pairing
     * behind its own Song/Video switch — or null when it offers none. Asked
     * before any search, because this is an answer rather than a guess: the
     * search can land on a same-titled cover or a different release, this
     * cannot. Its time map, when there is one, is kept for the service, so
     * the swap seeks straight to the matching moment instead of measuring it.
     *
     * Signed out, YouTube pairs nothing, so the request is not made at all.
     */
    private suspend fun officialVersion(song: Song, wantAudio: Boolean): Song? {
        if (Innertube.cookie == null) return null
        val pair = try {
            InnertubeParser.parseVersionPair(Innertube.next(song.videoId), song.videoId, wantAudio)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "version pair lookup failed for '${song.title}': ${e.message}")
            null
        } ?: run {
            Log.d(TAG, "version pair: YouTube pairs nothing with '${song.title}'")
            return null
        }
        pair.timeMap?.let { map ->
            versionTimeMaps[song.videoId to pair.song.videoId] = map
            versionTimeMaps[pair.song.videoId to song.videoId] = map.inverted()
        }
        Log.d(
            TAG,
            "version pair: '${song.title}' -> '${pair.song.title}' (${pair.song.videoId}), " +
                "segments=${pair.timeMap?.segments?.size ?: 0}",
        )
        return pair.song
    }

    /** Signed-in profile for the settings header. Null when signed out. */
    suspend fun account(): Result<Account> = call("account") {
        InnertubeParser.parseAccount(Innertube.accountMenu())
            ?: error("No account details")
    }

    /**
     * The channels this login can act as — its own, plus any brand channels.
     *
     * Two endpoints are asked in turn because either can come back with an
     * envelope holding no `accountItem` at all, and the two do not fail
     * together: `accounts_list` is the first-party route and the switcher is
     * what youtube.com's own avatar menu uses. An empty list from the first is
     * not an answer, it is a shape this parser didn't recognise, so it is
     * treated the same as a failure and the other route is tried.
     */
    suspend fun accountChannels(): Result<List<AccountChannel>> = call("channels") {
        val viaInnertube = runCatching {
            InnertubeParser.parseAccountChannels(Innertube.accountsList())
        }.onFailure { Log.w(TAG, "accounts_list unavailable: ${it.message}") }
            .getOrNull()
            .orEmpty()
        if (viaInnertube.isNotEmpty()) return@call viaInnertube
        InnertubeParser.parseAccountChannels(Innertube.accountSwitcher())
    }

    /**
     * The whole library in one shot — requires a signed-in session.
     *
     * YouTube Music has no single "my library" feed: Liked Music is the `LM`
     * auto-playlist, the songs added to the library are a separate feed, and
     * every saved collection has its own browse id. They're fetched in
     * parallel and a feed that fails or is simply empty (a fresh account has
     * no saved albums) is dropped rather than failing the whole page.
     */
    suspend fun library(): Result<LibraryPage> = call("library") {
        coroutineScope {
            // Liked Music is read one page at a time. The first page is what
            // the Library tab needs to fill and is published straight away;
            // the rest of the collection is synced into LikeState in the
            // background, so a liked track past the first page still reads as
            // liked without holding this page open behind the whole list —
            // see [syncLikedMusic] and MainViewModel's fetchLibrary.
            val liked = async { browseSongs(LIKED_MUSIC).getOrNull() }
            val added = async { runCatching { songsPaged(LIBRARY_SONGS) }.getOrDefault(emptyList()) }
            val shelves = LIBRARY_FEEDS
                .map { (title, browseId) ->
                    async {
                        HomeShelf(title, runCatching { libraryItemsPaged(browseId) }.getOrDefault(emptyList()))
                    }
                }
                .awaitAll()
                .filter { it.items.isNotEmpty() }

            val likedPage = liked.await()
            val likedSongs = likedPage?.songs.orEmpty()
            val likedIds = likedSongs.mapTo(HashSet()) { it.videoId }
            LikeState.seedLiked(likedIds)
            LibraryPage(
                likedSongs = likedSongs,
                // Thumbs-up'd tracks are also in the library feed; only what
                // the "Liked Music" list doesn't already cover is worth a
                // second section.
                librarySongs = added.await().filterNot { it.videoId in likedIds },
                shelves = shelves,
                likedContinuation = likedPage?.continuation,
            )
        }
    }

    /**
     * Finishes syncing the liked collection into [LikeState], following
     * [firstToken] page by page until the feed runs dry.
     *
     * Unlike [songsPaged]'s [MAX_PAGES], this is deliberately unbounded: it
     * seeds only video ids (not the full [Song]s), so syncing a long Liked
     * Music library stays cheap, and stopping at a page cap would leave every
     * liked track past that page reading as "not liked" — the very symptom
     * #219 reported.
     *
     * [loadNext] is injectable so the pagination loop is unit-testable; the
     * default reads through [moreSongs] and stops on a failed page rather
     * than surfacing an error for a background sync. Cancellation is
     * cooperative and the caller (a ViewModel scope in the app) decides when
     * this outlives its usefulness.
     *
     * Guards only against a token repeating — a page pointing back at one
     * already read, which would otherwise spin forever — rather than a page
     * count, since a genuinely large library is exactly what this exists to
     * keep reading.
     */
    suspend fun syncLikedMusic(
        firstToken: String?,
        loadNext: suspend (String) -> SongPage? = { moreSongs(it).getOrNull() },
    ) {
        if (firstToken == null) return
        val seen = HashSet<String>()
        var next: String? = firstToken
        while (next != null && seen.add(next)) {
            val page = loadNext(next) ?: return
            LikeState.seedLiked(page.songs.mapTo(HashSet()) { it.videoId })
            next = page.continuation
        }
    }

    /**
     * What YouTube Music would play on after [videoId]. Feeds AutoPlay; the
     * seed track itself comes back first, so callers filter what they have.
     * [preferVideo] takes each song YouTube pairs with its music video as the
     * video — a station played on from a video stays videos.
     */
    suspend fun radio(videoId: String, preferVideo: Boolean = false): Result<List<Song>> =
        call("radio:$videoId:$preferVideo") {
            InnertubeParser.parseWatchQueue(Innertube.next(videoId), preferVideo = preferVideo)
        }

    /**
     * The page of the artist called exactly [name], or null when there is none.
     *
     * YouTube does not link every credited artist. On a real two-artist track
     * the byline and even the album header linked only the first name, so
     * there is no channel behind the second name anywhere in the response. A
     * name is all that is left, and the first search hit for one is not it: ask
     * for `2115` and the results are White 2115, Bedoes 2115, Blacha 2115 and
     * Kuqe 2115, four different people.
     *
     * So a hit is accepted only when its own title is the name asked for. That
     * one rule is the whole of the safety here: `Monday Waxie` finds its page,
     * and `2115` finds nothing and opens nothing rather than somebody else.
     * Asking for `Mate` can land on either of two artists of that name, which
     * is the honest answer to an ambiguous question rather than a wrong one.
     */
    suspend fun findArtistPageId(name: String): Result<String?> = call("artistByName:$name") {
        if (normalizedArtistName(name).isEmpty()) return@call null
        val filter = SearchFilter.ARTISTS
        InnertubeParser.parseSearchPage(Innertube.search(name, filter.params)).rows
            .filterIsInstance<SearchResult.Browse>()
            .map { it.item }
            .firstOrNull { it.type == BrowseType.ARTIST && isExactArtistMatch(it.title, name) }
            ?.browseId
    }

    /**
     * The artist and album pages a track links out to.
     *
     * Search rows carry them, but home cards and anything already sitting in a
     * queue often don't — and the credits in the player have to lead somewhere
     * either way. A track's own watch queue entry always names both.
     */
    suspend fun trackLinks(videoId: String): Result<Song> = call("links:$videoId") {
        InnertubeParser.parseWatchQueue(Innertube.next(videoId))
            .firstOrNull { it.videoId == videoId }
            ?: error("no watch entry for $videoId")
    }

    /**
     * One page of a browse feed's tracks, and the token for the page after
     * it — null once there is nothing more. [suggested] is only ever
     * non-empty for a playlist page — see [InnertubeParser.parsePlaylistShelf].
     */
    data class SongPage(
        val songs: List<Song>,
        val continuation: String?,
        val suggested: List<Song> = emptyList(),
        /**
         * Whether the release this page describes is in the library. Only the
         * first page can answer — a continuation carries rows and nothing else
         * — so it is null from [moreSongs] and must not overwrite what
         * [browseSongs] already established.
         */
        val library: LibraryState? = null,
        /**
         * Whether this page's playlist is one the account made rather than one
         * it saved — see [InnertubeParser.parsePlaylistOwned]. Null for an
         * album, a continuation, or a page that doesn't say.
         */
        val owned: Boolean? = null,
        /**
         * What the page calls itself — only needed by callers that opened it
         * with nothing but a browse id, i.e. a tapped link. Null on a
         * continuation, which carries rows and no header.
         */
        val header: InnertubeParser.BrowseHeader? = null,
        /**
         * The editorial blurb YouTube Music writes for the release, when it
         * has one — see [InnertubeParser.parseDescription]. Null from a
         * continuation, same as [header].
         */
        val description: String? = null,
    )

    /**
     * The first page of an album/playlist's tracks, and nothing more.
     *
     * Deliberately not the whole list. Following every continuation before
     * returning meant a long playlist spent up to ten round trips showing a
     * spinner, when every row needed to fill the first screenful was in the
     * first response. The rest arrives behind a page that is by then already
     * being read — see [moreSongs].
     */
    suspend fun browseSongs(browseId: String): Result<SongPage> = call("browse:$browseId") {
        val response = Innertube.browse(browseId)
        val page = if (browseId.startsWith("MPREb")) {
            albumPageOf(response)
        } else {
            pageOf(response)
        }
        // Only a playlist has an owner in the sense that matters — see
        // parsePlaylistOwned — and only its own first response can be asked.
        if (!browseId.startsWith("VL")) page
        else page.copy(owned = InnertubeParser.parsePlaylistOwned(response))
    }

    /**
     * Joins an album's metadata page to its authoritative track listing.
     *
     * Catalogue album pages sometimes carry only a handful of preview rows.
     * Their header play action names a backing playlist containing every track,
     * so read songs and pagination from there while retaining the richer album
     * header and controls from the original response.
     *
     * Only when that playlist is actually the better listing — see
     * [albumPlaylistOf]. Otherwise the album's own rows stand.
     */
    private suspend fun albumPageOf(albumResponse: JsonObject): SongPage {
        val metadata = pageOf(albumResponse)
        val playlist = albumPlaylistOf(albumResponse, metadata.songs.size) ?: return metadata
        return pageOf(playlist).copy(
            library = metadata.library,
            header = metadata.header,
            description = metadata.description,
        )
    }

    /**
     * The first response of the playlist backing an album, or null when the
     * album page's own rows are the better listing.
     *
     * Not every backing playlist can be browsed. Drake's "Views"
     * (`MPREb_g9nBVaaauTA`) names `OLAK5uy_mmdeq…` in its play button, and
     * browsing that answers 200 with no `contents` at all — only a `noindex`
     * microformat — while the album page itself lists all twenty tracks.
     * Swapping the playlist in unconditionally showed such an album empty.
     *
     * Row counts alone can't decide it, though: an album page stops at 200
     * rows with no continuation, while its playlist pages 100 at a time —
     * `MPREb_pCTElvzIlpy` is 200 rows on the album, 100 + a token on the
     * playlist, and 233 once that is followed. So the album's rows win only
     * when the playlist has fewer *and* nothing more to page.
     */
    private suspend fun albumPlaylistOf(albumResponse: JsonObject, albumRows: Int): JsonObject? {
        val playlistId = InnertubeParser.parseAlbumPlaylistId(albumResponse) ?: return null
        val response = try {
            Innertube.browse("VL${playlistId.removePrefix("VL")}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "album playlist $playlistId failed, keeping album rows: ${e.message}")
            return null
        }
        val shelf = InnertubeParser.parsePlaylistShelf(response)
        val rows = (shelf?.songs ?: InnertubeParser.collectSongsDeep(response)).size
        val more = (shelf?.continuation ?: InnertubeParser.continuationToken(response)) != null
        if (rows < albumRows && !more) {
            Log.w(TAG, "album playlist $playlistId has $rows rows vs album's $albumRows, keeping album rows")
            return null
        }
        return response
    }

    /** The page [SongPage.continuation] points at. */
    suspend fun moreSongs(token: String): Result<SongPage> = call("browse:more") {
        pageOf(Innertube.browseContinuation(token), showByToken[token])
    }

    /**
     * The podcast each continuation token pages through — see
     * [InnertubeParser.podcastShow].
     *
     * Kept here rather than handed back with the token, because a token goes
     * on to places that know nothing about podcasts — the detail page's
     * fill-in, the playback service's own paging — and each of them only ever
     * calls [moreSongs] with it.
     */
    private val showByToken = ConcurrentHashMap<String, String>()

    /**
     * Whether [browseId] is a playlist the account made — see
     * [InnertubeParser.parsePlaylistOwned].
     *
     * The same question [browseSongs] answers on the way past, asked on its own
     * by whatever needs it without a page open: holding a playlist card offers
     * Rename and Delete, and the card itself cannot say whether either applies.
     * The rows it fetches are thrown away, which is the price of one request for
     * a menu that would otherwise have to guess.
     */
    suspend fun playlistOwned(browseId: String): Result<Boolean?> = call("owner:$browseId") {
        InnertubeParser.parsePlaylistOwned(Innertube.browse(browseId))
    }

    /** [show] is the podcast a continuation [response] pages through, if any — see [showByToken]. */
    private fun pageOf(response: JsonObject, show: String? = null): SongPage {
        val library = InnertubeParser.parseLibraryState(response)
        val header = InnertubeParser.parseBrowseHeader(response)
        // A playlist page is scoped to its own shelf so its "Suggested
        // tracks" never read as songs the user added — see
        // parsePlaylistShelf. Anything else (album, library, history,
        // podcast) has no such shelf, and falls back to the layout-agnostic walk.
        InnertubeParser.parsePlaylistShelf(response)?.let { shelf ->
            return SongPage(shelf.songs, shelf.continuation, shelf.suggested, library, header = header)
        }
        val podcast = InnertubeParser.podcastShow(response) ?: show
        val continuation = InnertubeParser.continuationToken(response)
        if (podcast != null && continuation != null) showByToken[continuation] = podcast
        return SongPage(
            // One response can name the same track twice — an album page that
            // also carries a "you might also like" shelf, say. Collecting into a
            // map used to take care of that; paging by hand means saying so.
            songs = InnertubeParser.collectSongsDeep(response, podcast).distinctBy { it.videoId },
            continuation = continuation,
            library = library,
            header = header,
            description = InnertubeParser.parseDescription(response),
        )
    }

    /**
     * The complete track listing behind an album or playlist browse id.
     *
     * The whole list rather than [browseSongs]' first page, because the callers
     * are the ones that act on all of it at once — "Add to queue" on a card
     * whose page was never opened. Queueing the first hundred rows of a
     * three-hundred-track playlist and calling it the playlist would be a
     * quieter kind of wrong than failing outright.
     *
     * Takes as long as the list is long — see [songsPaged].
     */
    suspend fun allSongs(browseId: String): Result<List<Song>> = call("all:$browseId") {
        songsPaged(browseId).ifEmpty { error("No tracks here") }
    }

    /**
     * Every track behind a browse id, following continuations.
     *
     * A playlist page returns its first ~100 rows and a token for the rest, so
     * a long list otherwise arrives silently truncated. Capped at
     * [MAX_PAGES] so a runaway feed can't hold the UI open forever, and a
     * failed page keeps whatever was already collected.
     *
     * Holds its caller until the last page lands, so it belongs behind things
     * nobody is watching — the library sync, an artist's back catalogue. For
     * anything a screen is waiting on, use [browseSongs] and [moreSongs].
     */
    private suspend fun songsPaged(browseId: String, params: String? = null): List<Song> {
        val out = LinkedHashMap<String, Song>()
        var response = Innertube.browse(browseId, params)
        if (browseId.startsWith("MPREb")) {
            val albumRows = InnertubeParser.collectSongsDeep(response).size
            albumPlaylistOf(response, albumRows)?.let { response = it }
        }
        var page = 1
        // Named by the first page alone; see [InnertubeParser.podcastShow].
        val show = InnertubeParser.podcastShow(response)
        while (true) {
            // Same shelf-scoping as pageOf: a playlist (Liked Music and the
            // Library Songs auto-playlist included) is read from its own
            // shelf so a trailing "Suggested tracks" shelf never joins in.
            val shelf = InnertubeParser.parsePlaylistShelf(response)
            (shelf?.songs ?: InnertubeParser.collectSongsDeep(response, show)).forEach { out[it.videoId] = it }
            val token = shelf?.continuation ?: InnertubeParser.continuationToken(response)
            if (token == null || page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    /**
     * Every saved library card behind a feed browse id, following continuations.
     *
     * The library shelves are capped by YouTube's first page just like search:
     * playlists, albums and artists often stop at about twenty-five rows unless
     * their feed continuation is followed. These are background library loads,
     * so collecting the full bounded set before publishing is preferable to a
     * shelf that looks complete and silently is not.
     */
    private suspend fun itemsPaged(browseId: String, params: String? = null): List<ShelfItem> {
        val out = LinkedHashMap<String, ShelfItem>()
        var response = Innertube.browse(browseId, params)
        var page = 1
        while (true) {
            val parsed = InnertubeParser.parseLibraryItemPage(response)
            parsed.items.forEach { item ->
                val key = item.browseId ?: item.videoId ?: "${item.title}\n${item.subtitle}"
                out.putIfAbsent(key, item)
            }
            val token = parsed.continuation ?: break
            if (page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    /** Music video browse pages use playable two-row cards, not library cards. */
    private suspend fun artistVideosPaged(browseId: String, params: String? = null): List<ShelfItem> {
        val out = LinkedHashMap<String, ShelfItem>()
        var response = Innertube.browse(browseId, params)
        var page = 1
        while (true) {
            InnertubeParser.parseTwoRowItemsDeep(response)
                .filter { it.isVideo && !it.videoId.isNullOrBlank() }
                .forEach { item -> out.putIfAbsent(item.videoId!!, item) }
            val token = InnertubeParser.continuationToken(response) ?: break
            if (page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    private suspend fun libraryItemsPaged(browseId: String): List<ShelfItem> = itemsPaged(browseId, null)

    const val MAX_PAGES = 10

    /**
     * Liked Music: the `LM` auto-playlist, addressed as a playlist browse id.
     * Public because it is also the page a track has to disappear from the
     * moment it stops being liked — see MainViewModel's `dropFromLikedLists`.
     */
    const val LIKED_MUSIC = "VLLM"

    /** Songs explicitly added to the library — distinct from Liked Music. */
    const val LIBRARY_SONGS = "FEmusic_liked_videos"

    /** Saved and own playlists; also what the "add to playlist" picker lists. */
    private const val LIBRARY_PLAYLISTS = "FEmusic_liked_playlists"

    /**
     * What the playlists shelf is called in a [LibraryPage].
     *
     * Coined here, and named here rather than spelt out at each use, because it
     * is the only shelf in the library anything else looks for by name: it is
     * the one the create tile leads (see LibraryScreen) and the one a rename or
     * a delete has to reach into (see MainViewModel's `editPlaylistShelf`).
     * Three copies of a bare "Playlists" is three places a retitling silently
     * turns those features off.
     */
    const val PLAYLISTS_SHELF = "Playlists"
    const val ALBUMS_SHELF = "Albums"
    const val ARTISTS_SHELF = "Artists"
    const val SUBSCRIPTIONS_SHELF = "Subscriptions"
    const val PODCASTS_SHELF = "Podcasts"

    private val LIBRARY_FEEDS = listOf(
        PLAYLISTS_SHELF to LIBRARY_PLAYLISTS,
        ALBUMS_SHELF to "FEmusic_liked_albums",
        ARTISTS_SHELF to "FEmusic_library_corpus_track_artists",
        SUBSCRIPTIONS_SHELF to "FEmusic_library_corpus_artists",
        PODCASTS_SHELF to "FEmusic_library_non_music_audio_list",
    )

    // ---- Writes -------------------------------------------------------------

    /**
     * The account's own state for one track — rating and library membership.
     *
     * Deliberately a lookup rather than something cached with the [Song]: a
     * track reaching the player through the queue has been round-tripped
     * through a MediaItem, which carries an id and little else, and the
     * feedback tokens are per-row anyway. Fetched when a menu is opened, which
     * is the only moment the answer is looked at.
     */
    suspend fun songMenu(videoId: String): Result<SongMenu> = call("menu:$videoId") {
        InnertubeParser.parseSongMenu(Innertube.next(videoId), videoId)
            ?: error("no menu for $videoId")
    }

    suspend fun rate(videoId: String, status: LikeStatus): Result<Unit> =
        call("rate:$videoId") { Innertube.rate(videoId, status) }

    /** Adds or removes a track from the library; [token] says which. */
    suspend fun setLibraryStatus(token: String): Result<Unit> =
        call("library:feedback") { Innertube.sendFeedback(token) }

    /**
     * Saves an album or playlist to the library, or removes it. [playlistId] is
     * the one the page named — see [LibraryState].
     */
    /**
     * Whether the release at [browseId] is in the library, and the playlist that
     * saving it acts on — read off the release's own page, since a card that
     * only knows the browse id has neither. Null where the page offers no save
     * button (a signed-out response, or a release YouTube marks unsaveable).
     */
    suspend fun releaseLibraryState(browseId: String): Result<LibraryState?> =
        call("library-state:$browseId") { InnertubeParser.parseLibraryState(Innertube.browse(browseId)) }

    suspend fun setSaved(playlistId: String, saved: Boolean): Result<Unit> =
        call("library:$playlistId") { Innertube.ratePlaylist(playlistId, saved) }

    /**
     * Subscribes to an artist's channel, or unsubscribes. [channelId] is the one
     * the page's own subscribe button named — see
     * [com.music.bitchord.data.model.SubscriptionState].
     */
    suspend fun setSubscribed(channelId: String, subscribed: Boolean): Result<Unit> =
        call("subscription:$channelId") { Innertube.setSubscribed(channelId, subscribed) }

    /**
     * The playlists a track can be added to. Paged because accounts with long
     * playlist collections otherwise lose everything past YouTube's first
     * library-feed response.
     */
    suspend fun userPlaylists(): Result<List<UserPlaylist>> = call("playlists") {
        InnertubeParser.parseUserPlaylists(libraryItemsPaged(LIBRARY_PLAYLISTS))
    }

    /**
     * All playlists in user library (including Liked Music and saved playlists).
     */
    suspend fun libraryPlaylists(): Result<List<ShelfItem>> = call("libraryPlaylists") {
        InnertubeParser.parseLibraryItems(Innertube.browse(LIBRARY_PLAYLISTS))
    }

    /** Creates a playlist, optionally seeded with [videoIds]; returns its id. */
    suspend fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String> = emptyList(),
    ): Result<String> = call("playlist:create") {
        Innertube.createPlaylist(title, privacy, videoIds = videoIds)
    }

    /**
     * Adds tracks to a playlist. Succeeds with the per-entry ids YouTube minted
     * for them — see [Innertube.addToPlaylist]. A caller with nothing on screen
     * to update can ignore the map; one splicing the row into a playlist it is
     * looking at needs it for the row's "remove".
     */
    suspend fun addToPlaylist(
        playlistId: String,
        videoIds: List<String>,
    ): Result<Map<String, String>> =
        call("playlist:add") { Innertube.addToPlaylist(playlistId, videoIds) }

    /** [entries] are (setVideoId, videoId) pairs — see [Song.setVideoId]. */
    suspend fun removeFromPlaylist(
        playlistId: String,
        entries: List<Pair<String, String>>,
    ): Result<Unit> = call("playlist:remove") {
        Innertube.removeFromPlaylist(playlistId, entries)
    }

    /**
     * A playlist's entries in their current order, every page of them, for
     * rearranging.
     *
     * Fetched fresh rather than read off the open page, because a reorder is
     * sent as moves relative to neighbours (see [playlistMoves]) and a list
     * that stops short of the end — the open page while it is still filling
     * in — would send the last row it has "to the end" past rows it never saw.
     * Fails when an entry comes back without the set-video-id a move has to
     * name, rather than offering to reorder something it can't.
     */
    suspend fun playlistEntries(browseId: String): Result<List<Song>> = call("entries:$browseId") {
        val out = LinkedHashMap<String, Song>()
        var response = Innertube.browse(browseId)
        var page = 1
        while (true) {
            val shelf = InnertubeParser.parsePlaylistShelf(response) ?: break
            shelf.songs.forEach { song ->
                val setVideoId = song.setVideoId ?: error("playlist entry without an id")
                out.putIfAbsent(setVideoId, song)
            }
            val token = shelf.continuation ?: break
            // Same cap as [songsPaged] — a playlist past it can't be listed
            // whole, and a partial list can't be reordered safely.
            if (page++ >= MAX_PAGES) error("playlist too long to reorder")
            response = Innertube.browseContinuation(token)
        }
        out.values.toList()
    }

    /**
     * Rearranges a playlist from [current] to [target], both its entries'
     * set-video-ids — see [playlistMoves]. Sent in batches so a large
     * rearrangement doesn't become one oversized request.
     */
    suspend fun reorderPlaylist(
        playlistId: String,
        current: List<String>,
        target: List<String>,
    ): Result<Unit> = call("playlist:reorder") {
        playlistMoves(current, target).chunked(MOVE_BATCH).forEach { batch ->
            Innertube.movePlaylistItems(playlistId, batch)
        }
    }

    private const val MOVE_BATCH = 50

    suspend fun renamePlaylist(playlistId: String, title: String): Result<Unit> =
        call("playlist:rename") { Innertube.renamePlaylist(playlistId, title) }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        call("playlist:delete") { Innertube.deletePlaylist(playlistId) }

    /**
     * Artist page. The landing page only lists ~5 songs, so the linked
     * "Top songs" playlist is fetched to fill the list out, and any linked
     * full release shelves (Albums, Singles & EPs) are fetched to populate
     * their complete discography.
     */
    suspend fun artistPage(browseId: String): Result<ArtistPage> = call("artist:$browseId") {
        val page = InnertubeParser.parseArtistPage(Innertube.browse(browseId))
        coroutineScope {
            val fullSongsDeferred = async {
                page.moreSongsBrowseId?.let { playlistId ->
                    runCatching { songsPaged(playlistId, page.moreSongsParams) }.getOrNull()
                }
            }
            val shelvesDeferred = page.sections.map { shelf ->
                async {
                    val moreBrowseId = shelf.moreBrowseId
                    if (moreBrowseId != null) {
                        val fullItems = runCatching {
                            itemsPaged(moreBrowseId, shelf.moreParams)
                        }.getOrNull()
                        if (!fullItems.isNullOrEmpty()) {
                            shelf.copy(items = fullItems)
                        } else {
                            shelf
                        }
                    } else {
                        shelf
                    }
                }
            }
            val fullSongs = fullSongsDeferred.await()
            val fullShelves = shelvesDeferred.awaitAll()
            val resolvedSongs = if (!fullSongs.isNullOrEmpty()) fullSongs else page.songs
            page.copy(songs = resolvedSongs, sections = fullShelves)
        }
    }

    /** Resolves only the channel image for a playlist owner without loading its catalogue. */
    suspend fun artistThumbnail(browseId: String): Result<String?> = call("artist-thumbnail:$browseId") {
        InnertubeParser.parseArtistThumbnail(Innertube.browse(browseId))
    }

    /** Load all items behind an artist shelf's YouTube Music "More" endpoint. */
    suspend fun expandArtistShelf(shelf: HomeShelf, artistName: String? = null): Result<HomeShelf> = call("artistShelf:${shelf.title}") {
        val browseId = shelf.moreBrowseId
        val expanded = if (!browseId.isNullOrBlank() && shelf.title == ARTIST_POPULAR_SHELF) {
            songsPaged(browseId, shelf.moreParams).map { song ->
                ShelfItem(song.title, song.artist, song.thumbnailUrl, song.videoId, null, isVideo = song.isVideo)
            }
        } else if (!browseId.isNullOrBlank() && shelf.layout == ShelfLayout.VIDEO) {
            artistVideosPaged(browseId, shelf.moreParams)
        } else if (!browseId.isNullOrBlank()) {
            itemsPaged(browseId, shelf.moreParams)
        } else {
            val filter = when {
                shelf.layout == ShelfLayout.VIDEO -> SearchFilter.VIDEOS
                shelf.layout == ShelfLayout.LIST || shelf.title == ARTIST_POPULAR_SHELF -> SearchFilter.SONGS
                shelf.title.contains("playlist", true) || shelf.title.contains("aparece", true) -> SearchFilter.PLAYLISTS
                else -> SearchFilter.ALBUMS
            }
            search(listOfNotNull(artistName?.takeIf(String::isNotBlank), shelf.title.takeUnless { it == ARTIST_POPULAR_SHELF }).joinToString(" "), filter)
                .getOrNull().orEmpty().mapNotNull { result ->
                    when (result) {
                        is SearchResult.Track -> ShelfItem(result.song.title, result.song.artist, result.song.thumbnailUrl, result.song.videoId, null, isVideo = result.song.isVideo, durationText = result.song.durationText)
                        is SearchResult.TopTrack -> ShelfItem(result.song.title, result.song.artist, result.song.thumbnailUrl, result.song.videoId, null, isVideo = result.song.isVideo, durationText = result.song.durationText)
                        is SearchResult.Browse -> ShelfItem(result.item.title, result.item.subtitle, result.item.thumbnailUrl, null, result.item.browseId, isAlbum = result.item.type == BrowseType.ALBUM)
                    }
                }
        }
        shelf.copy(items = expanded.ifEmpty { shelf.items })
    }

    /** Internal title used only to route the full Top Songs list through shelf UI. */
    const val ARTIST_POPULAR_SHELF = "__artist_popular__"

    /**
     * The artist's landing page alone — one request. [artistPage] goes on to
     * page out every song and release, which a Top Picks card has no use for:
     * it needs the header (photo, Mix and Shuffle) and the first card of each
     * shelf.
     */
    suspend fun artistLanding(browseId: String): Result<ArtistPage> = call("artistLanding:$browseId") {
        InnertubeParser.parseArtistPage(Innertube.browse(browseId))
    }

    /**
     * The queue a watch target starts — a mix, a playlist radio, or an artist's
     * Mix or Shuffle button. Music videos are dropped, as everywhere a queue is
     * built for the listener rather than picked by them.
     */
    suspend fun watchQueue(target: WatchTarget): Result<List<Song>> = call("watch:${target.playlistId}") {
        InnertubeParser.parseWatchQueue(
            Innertube.nextPlaylist(target.playlistId, target.videoId, target.params),
        ).filterNot { it.isVideo }
    }

    /**
     * A playlist's tracks as a watch queue, each one as audio where YouTube
     * can say what the audio version is. Editorial playlists list mostly
     * official videos; signed in, `next` pairs each with the song it's a
     * video of, so the song is taken directly instead of being searched for
     * when it comes to play. A row with no pair stays the video — the player's
     * own video-to-audio step still covers it.
     */
    suspend fun playlistAsAudio(playlistId: String): Result<List<Song>> = call("watchAudio:$playlistId") {
        val response = Innertube.nextPlaylist(playlistId)
        val songs = InnertubeParser.parseWatchQueue(response, preferAudio = true)
        val (pairs, audioPairs) = InnertubeParser.watchQueuePairs(response)
        Log.d(TAG, "watchAudio $playlistId rows=${songs.size} pairs=$pairs audioPairs=$audioPairs videosLeft=${songs.count { it.isVideo }}")
        songs
    }

    /**
     * The cards of the signed-in "Mixed for you" page — My Supermix, Discover
     * Mix, New Release Mix and the numbered My Mixes. Home carries the same
     * cards as a shelf, but not always on its first page; this is the page
     * that shelf's More opens, and it answers in one request.
     */
    suspend fun mixedForYou(): Result<List<ShelfItem>> = call("mixedForYou") {
        if (Innertube.cookie == null) return@call emptyList()
        InnertubeParser.parseTwoRowItemsDeep(Innertube.browse("FEmusic_mixed_for_you"))
    }

    /** Signed-in personalized mixes, retaining localized display names and matching English names. */
    suspend fun mixedForYouKeyed(): Result<List<KeyedMix>> = call("mixedForYouKeyed") {
        if (Innertube.cookie == null) return@call emptyList()
        InnertubeParser.parseTwoRowItemsDeep(Innertube.browse("FEmusic_mixed_for_you"))
            .map { item -> KeyedMix(item, item.title) }
    }

    /**
     * Listening history for a caller that can live with it being a minute or
     * two old — Top Picks, built right after Recents fetched the same feed.
     * Every real fetch refreshes the memo, so nothing reading [history] or
     * [recentlyPlayed] ever sees a stale copy.
     */
    suspend fun recentHistory(): Result<List<Song>> = call("history:recent") {
        if (Innertube.cookie == null) return@call emptyList()
        val memo = historyMemo
        if (memo != null && memo.cookie == Innertube.cookie &&
            System.currentTimeMillis() - memo.at < HISTORY_MEMO_MS
        ) {
            memo.songs
        } else {
            fetchHistory()
        }
    }

    private class HistoryMemo(val cookie: String?, val at: Long, val songs: List<Song>)

    @Volatile
    private var historyMemo: HistoryMemo? = null

    private const val HISTORY_MEMO_MS = 120_000L

    private suspend fun <T> call(label: String, block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching { block() }.recoverCatching { failure ->
                // Context cookies can rotate while a process is alive. Refresh
                // once and retry; never loop or silently sign the listener out.
                val rejected = failure.message?.contains("401") == true ||
                    failure.message?.contains("403") == true ||
                    failure.message?.contains("rejected", true) == true
                if (!rejected || Innertube.cookie == null) throw failure
                Log.w(TAG, "$label rejected; refreshing active session context once")
                Innertube.refreshSessionScope()
                block()
            }
                // runCatching catches Throwable, cancellation included, which
                // would turn "the user typed another letter" into a failed
                // Result and put the abandoned request's error on screen.
                // Cancellation isn't this call's to answer for.
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { Log.d(TAG, "$label ok") }
                .onFailure { Log.w(TAG, "$label failed: ${it.message}") }
        }
}
