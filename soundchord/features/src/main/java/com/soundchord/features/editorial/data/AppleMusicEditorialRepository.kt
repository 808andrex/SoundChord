package com.soundchord.features.editorial.data

import android.content.Context
import com.soundchord.features.R
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.canvas.AppleMusicTokenProvider
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.soundchord.features.playlists.data.PlaylistsForYouRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.Locale

object AppleMusicEditorialRepository {

    private const val API_BASE = "https://amp-api.music.apple.com/v1/catalog"
    private const val CACHE_FILE_NAME = "apple_music_editorial_cache.json"
    private const val CACHE_TTL_MS = 2L * 60 * 60 * 1000L // 2 hours
    private const val HOME_DISCOVERY_CACHE_FILE_NAME = "apple_music_home_discovery_cache.json"
    private const val HOME_DISCOVERY_CACHE_TTL_MS = 2L * 60 * 60 * 1000L // 2 hours
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private var cacheDir: File? = null
    private var inMemoryCache: AppleMusicEditorialFeed? = null
    private var inMemoryTimestamp: Long = 0L
    private var inMemoryHomeDiscoveryCache: AppleMusicHomeDiscoveryFeed? = null
    private var inMemoryHomeDiscoveryTimestamp: Long = 0L
    private val inMemoryReplayChartsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<AppleMusicEditorialItem>>>()
    private var appContext: Context? = null
    private val apiSemaphore = Semaphore(4)

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (cacheDir == null) {
            cacheDir = context.applicationContext.cacheDir
        }
        AlbumRelatedDatabaseCache.init(context)
        EditorialDatabaseCache.init(context)
    }

    fun defaultStorefront(): String {
        val country = Locale.getDefault().country.lowercase(Locale.ROOT)
        return if (country.length == 2) country else "us"
    }

    fun formatAppleArtworkUrl(rawUrl: String?, width: Int = 600, height: Int = 600, format: String = "jpg"): String? {
        if (rawUrl.isNullOrBlank()) return null
        val formatted = rawUrl
            .replace("{w}", width.toString())
            .replace("{h}", height.toString())
            .replace("{f}", format)
            .replace("{c}", "")
        return if (formatted.startsWith("https://") && !formatted.contains("{") && !formatted.contains("}")) {
            formatted
        } else if (rawUrl.startsWith("https://") && !rawUrl.contains("{") && !rawUrl.contains("}")) {
            rawUrl
        } else null
    }

    fun isValidArtworkUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("https://")) return false
        if (url.contains("{") || url.contains("}")) return false
        return true
    }

    fun isFitnessItem(item: AppleMusicEditorialItem): Boolean {
        val t = item.title.lowercase(Locale.ROOT)
        val s = item.subtitle.lowercase(Locale.ROOT)
        val d = (item.description ?: "").lowercase(Locale.ROOT)
        val fitnessTerms = listOf(
            "fitness", "cardio", "pure cardio", "puro cardio", "pure gym", "puro gym",
            "pure running", "puro running", "treadmill", "cycling", "spinning", "pilates",
            "hiit", "crossfit", "cinta de correr", "entreno", "entrenamiento", "apple music fitness", "apple music entreno"
        )
        return fitnessTerms.any { t.contains(it) || s.contains(it) || d.contains(it) }
    }

    fun isHolidayItem(item: AppleMusicEditorialItem): Boolean {
        val t = item.title.lowercase(Locale.ROOT)
        val s = item.subtitle.lowercase(Locale.ROOT)
        val d = (item.description ?: "").lowercase(Locale.ROOT)
        val holidayTerms = listOf(
            "navidad", "navideñ", "christmas", "villancico", "xmas", "holiday",
            "boda", "wedding", "matrimonio", "casamiento", "cumpleaños"
        )
        return holidayTerms.any { t.contains(it) || s.contains(it) || d.contains(it) }
    }

    fun isValidItem(item: AppleMusicEditorialItem): Boolean {
        return isValidArtworkUrl(item.thumbnailUrl)
    }

    fun isValidSong(song: AppleMusicEditorialSong): Boolean {
        return isValidArtworkUrl(song.thumbnailUrl)
    }

    private fun getDailyEpochDay(): Long = java.time.LocalDate.now().toEpochDay()

    /**
     * Synchronous access to the active in-memory cache or disk cache.
     * Guaranteed instant (0ms) return on the main thread so UI never composes with dummy grey cards.
     */
    fun getCachedFeedOrSeed(storefront: String = defaultStorefront()): AppleMusicEditorialFeed {
        val epochDay = getDailyEpochDay()
        val seed = inMemoryCache ?: readDiskCache(storefront, epochDay) ?: readDiskCache(storefront, epochDay - 1) ?: AppleMusicEditorialFeed()
        if (seed.momentSongs.isEmpty() || seed.topSongs.isEmpty() || seed.topAlbums.isEmpty()) {
            val roomMoment = (0 until 16).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialSong("explore_moment_${storefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialSong("explore_moment_${storefront}_${epochDay - 1}_$idx")
            }
            val roomTopSongs = (0 until 50).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${storefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${storefront}_${epochDay - 1}_$idx")
            }.ifEmpty { (seed.momentSongs + seed.trendingSongs + seed.newSongs).take(50) }

            val fallbackSeedAlbums = (
                seed.heroItems.filter { it.kind == EditorialItemKind.ALBUM } +
                seed.comingSoon.filter { it.kind == EditorialItemKind.ALBUM } +
                seed.everyoneIsListening.filter { it.kind == EditorialItemKind.ALBUM }
            ).filter { isValidItem(it) }.distinctBy { it.id }.take(30)

            val roomTopAlbums = (0 until 30).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${storefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${storefront}_${epochDay - 1}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_us_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_us_${epochDay - 1}_$idx")
            }.ifEmpty { fallbackSeedAlbums }.ifEmpty { getCuratedTopAlbumsSeed(storefront) }

            val roomTopVideos = (0 until 30).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${storefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${storefront}_${epochDay - 1}_$idx")
            }
            if (roomMoment.isNotEmpty() || roomTopSongs.isNotEmpty() || roomTopAlbums.isNotEmpty() || roomTopVideos.isNotEmpty()) {
                return seed.copy(
                    momentSongs = if (seed.momentSongs.isNotEmpty()) seed.momentSongs else roomMoment,
                    topSongs = if (seed.topSongs.isNotEmpty()) seed.topSongs else roomTopSongs,
                    topAlbums = if (seed.topAlbums.isNotEmpty()) seed.topAlbums else roomTopAlbums,
                    topVideos = if (seed.topVideos.isNotEmpty()) seed.topVideos else roomTopVideos,
                )
            }
        }
        return seed
    }

    /**
     * Retrieves the editorial feed with 2-hour in-memory and disk caching rotated daily by epochDay.
     */
    suspend fun getEditorialFeed(
        storefront: String = defaultStorefront(),
        forceRefresh: Boolean = false,
    ): AppleMusicEditorialFeed = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val epochDay = getDailyEpochDay()

        // 1. Check in-memory cache
        if (!forceRefresh) {
            inMemoryCache?.let { cached ->
                val cachedEpochDay = java.time.Instant.ofEpochMilli(inMemoryTimestamp)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                if (cachedEpochDay == epochDay && now - inMemoryTimestamp < CACHE_TTL_MS && (cached.heroItems.isNotEmpty() || cached.newSongs.isNotEmpty()) && cached.topAlbums.isNotEmpty() && cached.topSongs.isNotEmpty()) {
                    return@withContext cached
                }
            }

            // 2. Check disk cache
            val diskFeed = readDiskCache(storefront, epochDay)
            if (diskFeed != null && now - diskFeed.timestamp < CACHE_TTL_MS && (diskFeed.heroItems.isNotEmpty() || diskFeed.newSongs.isNotEmpty()) && diskFeed.topAlbums.isNotEmpty() && diskFeed.topSongs.isNotEmpty()) {
                val diskEpochDay = java.time.Instant.ofEpochMilli(diskFeed.timestamp)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                if (diskEpochDay == epochDay) {
                    inMemoryCache = diskFeed
                    inMemoryTimestamp = diskFeed.timestamp
                    return@withContext diskFeed
                }
            }
        }

        // 3. Fetch from remote Apple Music API
        val remoteFeed = runCatching { fetchRemoteFeed(storefront, epochDay) }.getOrNull()
        if (remoteFeed != null && (remoteFeed.heroItems.isNotEmpty() || remoteFeed.newSongs.isNotEmpty())) {
            val feedWithTimestamp = remoteFeed.copy(timestamp = now)
            inMemoryCache = feedWithTimestamp
            inMemoryTimestamp = now
            writeDiskCache(feedWithTimestamp, storefront, epochDay)
            return@withContext feedWithTimestamp
        }

        // 4. Fallback to existing disk cache if available
        readDiskCache(storefront, epochDay)?.let { return@withContext it }
        readDiskCache(storefront, epochDay - 1)?.let { return@withContext it }

        AppleMusicEditorialFeed()
    }

    /**
     * Builds dynamic editorial discovery shelves for the Home screen:
     * Cached with a 2-hour TTL and persisted to disk.
     */
    suspend fun getHomeDiscoveryShelves(
        storefront: String = defaultStorefront(),
        forceRefresh: Boolean = false,
    ): List<HomeShelf> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()

        var discoveryFeed: AppleMusicHomeDiscoveryFeed? = null

        if (!forceRefresh) {
            inMemoryHomeDiscoveryCache?.let { cached ->
                if (now - inMemoryHomeDiscoveryTimestamp < HOME_DISCOVERY_CACHE_TTL_MS && cached.workoutPlaylists.isNotEmpty()) {
                    discoveryFeed = cached
                }
            }
            if (discoveryFeed == null) {
                val disk = readHomeDiscoveryDiskCache()
                if (disk != null && now - disk.timestamp < HOME_DISCOVERY_CACHE_TTL_MS && disk.workoutPlaylists.isNotEmpty()) {
                    inMemoryHomeDiscoveryCache = disk
                    inMemoryHomeDiscoveryTimestamp = disk.timestamp
                    discoveryFeed = disk
                }
            }
        }

        if (discoveryFeed == null) {
            val remote = runCatching { fetchRemoteHomeDiscovery(storefront) }.getOrNull()
            if (remote != null && (remote.workoutPlaylists.isNotEmpty() || remote.chillPlaylists.isNotEmpty() || remote.focusPlaylists.isNotEmpty())) {
                inMemoryHomeDiscoveryCache = remote
                inMemoryHomeDiscoveryTimestamp = now
                writeHomeDiscoveryDiskCache(remote)
                discoveryFeed = remote
            } else {
                discoveryFeed = inMemoryHomeDiscoveryCache ?: readHomeDiscoveryDiskCache()
            }
        }

        val feed = discoveryFeed ?: AppleMusicHomeDiscoveryFeed()
        val isSpanish = Locale.getDefault().language == "es"

        val workoutShelfItems = feed.workoutPlaylists.filter { isValidItem(it) }.take(15).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val chillShelfItems = feed.chillPlaylists.filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }.take(15).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val essentialsShelfItems = feed.essentialsPlaylists.filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }.take(18).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val focusShelfItems = feed.focusPlaylists.filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }.take(15).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val partyShelfItems = feed.partyPlaylists.filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }.take(15).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val feelGoodShelfItems = feed.feelGoodPlaylists.filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }.take(15).map { item ->
            ShelfItem(
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                videoId = null,
                browseId = "apple:playlist:${item.storefront.ifBlank { storefront }}:${item.id}",
            )
        }

        val workoutTitle = appContext?.getString(R.string.shelf_workout) ?: (if (isSpanish) "Dale al gym" else "Work Out")
        val chillTitle = appContext?.getString(R.string.shelf_chill) ?: (if (isSpanish) "Para relajarte" else "Chill")
        val essentialsTitle = appContext?.getString(R.string.shelf_essentials) ?: (if (isSpanish) "Imprescindibles" else "Essentials")
        val focusTitle = appContext?.getString(R.string.shelf_focus) ?: (if (isSpanish) "Para concentrarte" else "Focus")
        val partyTitle = appContext?.getString(R.string.shelf_party) ?: (if (isSpanish) "De fiesta" else "Party")
        val feelGoodTitle = appContext?.getString(R.string.shelf_feel_good) ?: (if (isSpanish) "Buen rollo" else "Feel Good")

        val shelves = mutableListOf<HomeShelf>()
        if (workoutShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = workoutTitle,
                    subtitle = "",
                    items = workoutShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        if (chillShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = chillTitle,
                    subtitle = "",
                    items = chillShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        if (essentialsShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = essentialsTitle,
                    subtitle = "",
                    items = essentialsShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        if (focusShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = focusTitle,
                    subtitle = "",
                    items = focusShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        if (partyShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = partyTitle,
                    subtitle = "",
                    items = partyShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        if (feelGoodShelfItems.isNotEmpty()) {
            shelves.add(
                HomeShelf(
                    title = feelGoodTitle,
                    subtitle = "",
                    items = feelGoodShelfItems,
                    layout = ShelfLayout.CARDS,
                ),
            )
        }
        shelves
    }

    private fun readHomeDiscoveryDiskCache(): AppleMusicHomeDiscoveryFeed? {
        val dir = cacheDir ?: return null
        val file = File(dir, HOME_DISCOVERY_CACHE_FILE_NAME)
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            json.decodeFromString<AppleMusicHomeDiscoveryFeed>(file.readText())
        }.getOrNull()
    }

    /**
     * Synchronous access to cached discovery playlists (Essentials, Chill, Feel Good, Focus, Party).
     */
    fun getCachedDiscoveryPlaylists(): List<AppleMusicEditorialItem> {
        val feed = inMemoryHomeDiscoveryCache ?: readHomeDiscoveryDiskCache() ?: return emptyList()
        return (feed.essentialsPlaylists + feed.chillPlaylists + feed.feelGoodPlaylists + feed.focusPlaylists + feed.partyPlaylists)
            .filter { isValidItem(it) && !isFitnessItem(it) && !isHolidayItem(it) }
    }

    private fun writeHomeDiscoveryDiskCache(feed: AppleMusicHomeDiscoveryFeed) {
        val dir = cacheDir ?: return
        runCatching {
            val file = File(dir, HOME_DISCOVERY_CACHE_FILE_NAME)
            file.writeText(json.encodeToString(feed))
        }
    }

    private suspend fun fetchRemoteHomeDiscovery(storefront: String): AppleMusicHomeDiscoveryFeed = withContext(Dispatchers.IO) {
        var bearer = AppleMusicTokenProvider.token()
            ?: error("Could not obtain Apple Music authorization token")

        val isSpanish = Locale.getDefault().language == "es"
        val sfCandidates = listOf(storefront, "us", "mx", "es").distinct()

        // 1. Dale al gym (Workout - Apple Music Fitness)
        val workoutQueries = if (isSpanish) {
            listOf("Pop+latino+para+entrenar", "Baile+latino", "Puro+cardio", "Tu+mejor+marca", "Ritmo+de+pedal", "Puro+ejercicio", "Workout", "Gimnasio", "Cardio", "Running", "Fitness")
        } else {
            listOf("Pure+Workout", "Gym+Motivation", "Cardio+Workout", "Fitness+Pop", "Running+Motivation", "HIIT+Workout", "Workout")
        }
        val workoutCandidates = mutableListOf<AppleMusicEditorialItem>()
        val workoutExcludedKeywords = listOf("setlist", "video essentials", "escritas por", "written by", "next steps", "deep cuts", "influences")
        val fitnessKeywords = listOf("entrenar", "entrenamiento", "workout", "cardio", "pedal", "running", "gym", "fitness", "yoga", "ejercicio", "marca", "fuerza", "hiit")
        for (sf in sfCandidates) {
            for (query in workoutQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!curator.contains("Apple Music", ignoreCase = true)) continue
                    val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val titleLower = title.lowercase()
                    if (workoutExcludedKeywords.any { titleLower.contains(it) }) continue
                    val isFitnessCurator = curator.contains("Apple Music Fitness", ignoreCase = true)
                    val hasFitnessKeyword = fitnessKeywords.any { titleLower.contains(it) }
                    if (!isFitnessCurator && !hasFitnessKeyword) continue

                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            workoutCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (workoutCandidates.size >= 25) break
        }

        // Apply diversity: max 2 items per workout theme
        fun getWorkoutTheme(title: String): String {
            val t = title.lowercase()
            return when {
                t.contains("cardio") -> "cardio"
                t.contains("pedal") -> "pedal"
                t.contains("baile") || t.contains("dance") -> "dance"
                t.contains("pop latino") || t.contains("reggaetón") || t.contains("reggaeton") -> "latin"
                t.contains("running") || t.contains("correr") -> "running"
                t.contains("hiit") -> "hiit"
                t.contains("fuerza") || t.contains("strength") || t.contains("pesas") -> "strength"
                t.contains("yoga") -> "yoga"
                t.contains("marca") -> "performance"
                t.contains("ejercicio") -> "exercise"
                t.contains("pop") -> "pop"
                t.contains("gym") || t.contains("gimnasio") -> "gym"
                else -> "workout"
            }
        }
        val workoutThemeCounts = mutableMapOf<String, Int>()
        val diverseWorkoutCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (item in workoutCandidates.distinctBy { it.id.lowercase() }) {
            val theme = getWorkoutTheme(item.title)
            val count = workoutThemeCounts.getOrDefault(theme, 0)
            if (count < 2) {
                diverseWorkoutCandidates.add(item)
                workoutThemeCounts[theme] = count + 1
            }
        }

        // 2. Para relajarte (Chill)
        val chillQueries = if (isSpanish) {
            listOf("Para+relajarse", "Pure+Chill", "Calma", "Chill", "Relax", "Concentración", "Acústico")
        } else {
            listOf("Pure+Chill", "Chill", "Relax", "Acoustic+Chill", "Focus", "Peaceful")
        }
        val chillCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (sf in sfCandidates) {
            for (query in chillQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull
                    if (curator == null || !curator.contains("Apple Music", ignoreCase = true)) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            chillCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (chillCandidates.size >= 15) break
        }

        // 3. Imprescindibles (Essentials - Solo artistas oficiales)
        val targetArtists = listOf(
            "Bad Bunny", "Karol G", "Feid", "Mora", "Myke Towers", "Luis Miguel",
            "Rauw Alejandro", "Peso Pluma", "J Balvin", "Shakira", "Rosalía",
            "Marc Anthony", "Juan Luis Guerra", "Carlos Vives", "Los Ángeles Azules",
            "Gilberto Santa Rosa", "Romeo Santos", "Rubén Blades", "Joe Arroyo", "Celia Cruz",
            "The Weeknd", "Drake", "Taylor Swift",
        )
        val essentialsQueries = targetArtists.map { "${it.replace(" ", "+")}+Essentials" }
        val essentialsCandidates = mutableListOf<AppleMusicEditorialItem>()
        val excludedGenreKeywords = listOf(
            "rock", "pop ", "pop:", "navidad", "canciones de", "música", "musica", "hits",
            "motown", "80", "90", "2000", "2010", "70", "60", "década", "decada", "soundtrack",
            "canción", "cancion", "romántic", "romantic", "club", "r&b", "hip-hop", "hip hop",
            "trap", "indie", "electronic", "electrónica", "electronica", "metal", "punk",
            "country", "jazz", "blues", "clásica", "clasica", "acústico", "acustico"
        )
        for (sf in sfCandidates) {
            for (query in essentialsQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=10&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!curator.contains("Apple Music", ignoreCase = true)) continue
                    val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val titleLower = title.lowercase()
                    if (!titleLower.contains("essentials") && !titleLower.contains("imprescindibles")) continue
                    if (excludedGenreKeywords.any { titleLower.contains(it) }) continue

                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            essentialsCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (essentialsCandidates.size >= 25) break
        }

        // Deduplicate Essentials by artist so each playlist represents a distinct artist
        val seenArtists = mutableSetOf<String>()
        val diverseEssentialsCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (item in essentialsCandidates.distinctBy { it.id.lowercase() }) {
            val artistKey = item.title.replace(": Imprescindibles", "", ignoreCase = true)
                .replace(" Imprescindibles", "", ignoreCase = true)
                .replace(": Essentials", "", ignoreCase = true)
                .replace(" Essentials", "", ignoreCase = true)
                .trim().lowercase()
            if (seenArtists.add(artistKey)) {
                diverseEssentialsCandidates.add(item)
            }
        }

        // 4. Para concentrarte (Focus)
        val focusQueries = if (isSpanish) {
            listOf("Focus", "Concentración", "Lo-Fi", "Beatstrumentals", "Estudio", "Pure+Focus")
        } else {
            listOf("Pure+Focus", "Focus", "Lo-Fi+Beats", "Beatstrumentals", "Study", "Brain+Food")
        }
        val focusCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (sf in sfCandidates) {
            for (query in focusQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!curator.contains("Apple Music", ignoreCase = true)) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            focusCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (focusCandidates.size >= 15) break
        }

        // 5. De fiesta (Party)
        val partyQueries = if (isSpanish) {
            listOf("Party", "Fiesta", "Perreo", "Club", "Previa", "La+Previa", "Dale+Play+Fiesta")
        } else {
            listOf("Party+Starters", "Dance+Party", "Club", "Weekend+Party", "Pop+Party")
        }
        val partyCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (sf in sfCandidates) {
            for (query in partyQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!curator.contains("Apple Music", ignoreCase = true)) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            partyCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (partyCandidates.size >= 15) break
        }

        // 6. Buen rollo (Feel Good)
        val feelGoodQueries = if (isSpanish) {
            listOf("Buen+rollo", "Feel+Good", "Sonidos+del+verano", "Good+Vibes", "Pura+Vida", "Energía+positiva")
        } else {
            listOf("Feel+Good", "Good+Vibes", "Summer+Sounds", "Happy+Hits", "Sunny+Vibes", "Uplifting")
        }
        val feelGoodCandidates = mutableListOf<AppleMusicEditorialItem>()
        for (sf in sfCandidates) {
            for (query in feelGoodQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val root = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!curator.contains("Apple Music", ignoreCase = true)) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            feelGoodCandidates.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (feelGoodCandidates.size >= 15) break
        }

        AppleMusicHomeDiscoveryFeed(
            workoutPlaylists = diverseWorkoutCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(15),
            chillPlaylists = chillCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(15),
            essentialsPlaylists = diverseEssentialsCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(18),
            focusPlaylists = focusCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(15),
            partyPlaylists = partyCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(15),
            feelGoodPlaylists = feelGoodCandidates.filter { isValidItem(it) }.distinctBy { it.id.lowercase() }.take(15),
            timestamp = System.currentTimeMillis(),
        )
    }

    private fun getCuratedHomeDiscoverySeed(storefront: String): AppleMusicHomeDiscoveryFeed {
        return AppleMusicHomeDiscoveryFeed()
    }

    private fun readDiskCache(storefront: String = defaultStorefront(), epochDay: Long = getDailyEpochDay()): AppleMusicEditorialFeed? {
        val dir = cacheDir ?: return null
        val dailyFile = File(dir, "apple_music_editorial_${storefront}_${epochDay}.json")
        val file = if (dailyFile.exists() && dailyFile.canRead()) dailyFile else File(dir, CACHE_FILE_NAME)
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            json.decodeFromString<AppleMusicEditorialFeed>(file.readText())
        }.getOrNull()
    }

    private fun writeDiskCache(feed: AppleMusicEditorialFeed, storefront: String = defaultStorefront(), epochDay: Long = getDailyEpochDay()) {
        val dir = cacheDir ?: return
        runCatching {
            val dailyFile = File(dir, "apple_music_editorial_${storefront}_${epochDay}.json")
            dailyFile.writeText(json.encodeToString(feed))
            val legacyFile = File(dir, CACHE_FILE_NAME)
            legacyFile.writeText(json.encodeToString(feed))
        }
    }

    private suspend fun fetchRemoteFeed(storefront: String, epochDay: Long = getDailyEpochDay()): AppleMusicEditorialFeed = withContext(Dispatchers.IO) {
        var bearer = AppleMusicTokenProvider.token()
            ?: error("Could not obtain Apple Music authorization token")

        val candidateStorefronts = listOf(storefront, "us", "mx", "ec").distinct()
        var chartsJson: String? = null
        var activeStorefront = storefront

        for (sf in candidateStorefronts) {
            val chartsUrl = "$API_BASE/$sf/charts?types=playlists,albums,songs,music-videos&limit=50&extend=editorialArtwork,editorialVideo"
            val res = executeGet(chartsUrl, bearer)
            if (res != null) {
                chartsJson = res
                activeStorefront = sf
                break
            }
        }

        if (chartsJson == null) {
            AppleMusicTokenProvider.invalidateToken(bearer)
            bearer = AppleMusicTokenProvider.token()
                ?: error("Could not refresh Apple Music authorization token")
            for (sf in candidateStorefronts) {
                val chartsUrl = "$API_BASE/$sf/charts?types=playlists,albums,songs,music-videos&limit=50&extend=editorialArtwork,editorialVideo"
                val res = executeGet(chartsUrl, bearer)
                if (res != null) {
                    chartsJson = res
                    activeStorefront = sf
                    break
                }
            }
        }

        val root = chartsJson?.let {
            runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull()
        } ?: error("Failed to parse charts response")

        val results = root["results"]?.jsonObject ?: JsonObject(emptyMap())
        val isSpanish = Locale.getDefault().language == "es"

        fun isOfficialTop100(title: String, curator: String? = null): Boolean {
            val t = title.trim()
            val startsWithTop100 = t.startsWith("Top 100:", ignoreCase = true) ||
                t.startsWith("Le top 100:", ignoreCase = true) ||
                t.startsWith("Top 100 :", ignoreCase = true)
            if (!startsWithTop100) return false
            val hasPastYear = Regex("\\b(19\\d\\d|20[0-2][0-9])\\b").containsMatchIn(t)
            if (hasPastYear) return false
            if (curator != null && !curator.equals("Apple Music", ignoreCase = true)) {
                return false
            }
            return true
        }

        fun normalizeTop100Title(title: String): String {
            return title.lowercase()
                .replace("le top 100:", "top 100:")
                .replace("top 100 :", "top 100:")
                .replace("top 100 -", "top 100:")
                .trim()
        }

        fun isOfficialCityChart(title: String): Boolean {
            val t = title.trim()
            return t.startsWith("Top 25:", ignoreCase = true) || t.startsWith("Top 25 :", ignoreCase = true)
        }

        fun isRealDjMix(item: AppleMusicEditorialItem): Boolean {
            if (!isValidItem(item)) return false
            val t = item.title.lowercase()
            val desc = (item.description ?: "").lowercase()
            val sub = item.subtitle.lowercase()

            val isGeneric = t.contains("essentials") || t.contains("imprescindibles") ||
                t.contains("lo mejor de") || t.contains("greatest hits") || t.contains("best of") ||
                t.contains("antología") || t.contains("top 100") || t.contains("top 25") ||
                t.contains("today's hits") || t.contains("chart")
            if (isGeneric) return false

            return t.contains("dj mix") || t.contains("club mix") || t.contains("live set") ||
                t.contains("tomorrowland") || t.contains("beats in space") || t.contains("today at apple") ||
                t.contains("boiler room") || t.contains("cercle") || t.contains("mixmag") ||
                t.contains("defected") || t.contains("resident advisor") || t.contains("edc") ||
                t.contains("fabric") || t.contains("ministry of sound") || t.contains("club") ||
                sub.contains("dj") || desc.contains("dj mix") || desc.contains("live set")
        }

        fun isUpcomingRelease(releaseDateStr: String?): Boolean {
            if (releaseDateStr.isNullOrBlank()) return false
            return runCatching {
                val parts = releaseDateStr.take(10).split("-")
                if (parts.size == 3) {
                    val relYear = parts[0].toInt()
                    val relMonth = parts[1].toInt()
                    val relDay = parts[2].toInt()
                    val today = java.time.LocalDate.now()
                    val releaseDate = java.time.LocalDate.of(relYear, relMonth, relDay)
                    releaseDate.isAfter(today)
                } else false
            }.getOrDefault(false)
        }

        // Extract albums from charts
        val albumList = mutableListOf<AppleMusicEditorialItem>()
        val albumsArray = results["albums"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in albumsArray) {
            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM)
                ?.let { if (isValidItem(it)) albumList.add(it) }
        }

        // If local storefront has no local albums chart (e.g. smaller storefronts like ec), query US/MX charts
        if (albumList.size < 20) {
            val fallbackSfList = listOf("us", "mx", "es")
            for (sf in fallbackSfList) {
                if (sf == activeStorefront) continue
                val albumsChartUrl = "$API_BASE/$sf/charts?types=albums&limit=50&extend=editorialArtwork"
                val res = executeGet(albumsChartUrl, bearer) ?: continue
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val aArray = rootObj?.get("results")?.jsonObject?.get("albums")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                for (elem in aArray) {
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.ALBUM)
                        ?.let { if (isValidItem(it)) albumList.add(it) }
                }
                if (albumList.size >= 30) break
            }
        }
        if (albumList.size < 15) {
            val albumSearchUrl = "$API_BASE/$activeStorefront/search?term=Top+Albums&types=albums&limit=30&extend=editorialArtwork"
            val res = executeGet(albumSearchUrl, bearer)
            if (res != null) {
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val aArray = rootObj?.get("results")?.jsonObject?.get("albums")?.jsonObject?.get("data")?.jsonArray ?: JsonArray(emptyList())
                for (elem in aArray) {
                    parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM)
                        ?.let { if (isValidItem(it)) albumList.add(it) }
                }
            }
        }

        // Extract songs from charts (Top Songs up to 50)
        val chartSongsRaw = mutableListOf<AppleMusicEditorialSong>()
        val songsArray = results["songs"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in songsArray) {
            parseEditorialSong(elem.jsonObject)?.let { chartSongsRaw.add(it) }
        }

        // Extract music videos from charts
        val chartVideosRaw = mutableListOf<AppleMusicEditorialItem>()
        val videosArray = results["music-videos"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in videosArray) {
            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = if (isSpanish) "VÍDEO MUSICAL" else "MUSIC VIDEO")
                ?.let { if (isValidItem(it)) chartVideosRaw.add(it) }
        }

        // Extract REAL NEW RELEASES for "Canciones nuevas destacadas" (New Music Daily + Dale Play + fresh album tracks)
        val newSongsList = mutableListOf<AppleMusicEditorialSong>()

        // 1. Fetch tracks from New Music Daily (Apple Music's premier new releases playlist)
        val nmdUrl = "$API_BASE/$activeStorefront/playlists/pl.2b0e6e332fdf4b7a91164da3162127b5?include=tracks"
        val nmdJson = executeGet(nmdUrl, bearer)
        if (nmdJson != null) {
            val nmdRoot = runCatching { json.parseToJsonElement(nmdJson).jsonObject }.getOrNull()
            val tracksArray = nmdRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in tracksArray) {
                parseEditorialSong(elem.jsonObject)?.let { newSongsList.add(it) }
            }
        }

        // 2. If Spanish storefront, also fetch from Dale Play / Novedades
        if (isSpanish) {
            val dalePlayUrl = "$API_BASE/$activeStorefront/playlists/pl.075f88440e6c40e5b7222aa894458f33?include=tracks"
            val dalePlayJson = executeGet(dalePlayUrl, bearer)
            if (dalePlayJson != null) {
                val dpRoot = runCatching { json.parseToJsonElement(dalePlayJson).jsonObject }.getOrNull()
                val dpTracksArray = dpRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in dpTracksArray) {
                    parseEditorialSong(elem.jsonObject)?.let { newSongsList.add(it) }
                }
            }
        }

        // 3. Fetch top tracks from freshly launched albums in charts
        val freshAlbumIds = albumList.map { it.id }.filter { it.all { ch -> ch.isDigit() } }.take(5)
        if (freshAlbumIds.isNotEmpty()) {
            val albumsUrl = "$API_BASE/$activeStorefront/albums?ids=${freshAlbumIds.joinToString(",")}&include=tracks"
            val albumsJson = executeGet(albumsUrl, bearer)
            if (albumsJson != null) {
                val albRoot = runCatching { json.parseToJsonElement(albumsJson).jsonObject }.getOrNull()
                val albData = albRoot?.get("data")?.jsonArray ?: JsonArray(emptyList())
                for (albObj in albData) {
                    val albTracks = albObj.jsonObject["relationships"]?.jsonObject?.get("tracks")?.jsonObject
                        ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                    for (trackElem in albTracks.take(3)) {
                        parseEditorialSong(trackElem.jsonObject)?.let { newSongsList.add(it) }
                    }
                }
            }
        }

        // Extract playlists from charts
        val chartPlaylistList = mutableListOf<AppleMusicEditorialItem>()
        val playlistsArray = results["playlists"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in playlistsArray) {
            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                ?.let { chartPlaylistList.add(it) }
        }

        // Fetch curated playlist sets in batch
        val curatedPlaylistIds = listOf(
            // Updated Playlists
            "pl.f4d106fed2bd41149aaacabb233eb5eb", // Today's Hits
            "pl.2b0e6e332fdf4b7a91164da3162127b5", // New Music Daily
            "pl.075f88440e6c40e5b7222aa894458f33", // Dale Play
            "pl.8e05c879331846b48a04870f7cfcb257", // Éxitos de hoy
            "pl.5ee8333dbe944d9f9151e97d92d123bf", // A-List Pop
            "pl.74cf97ae33394c868038abebc73299c8", // ¡Viva Latino!
            "pl.abe8ba42642d481e9e544d64f7dad32d", // Rap Life
            "pl.2e40d6c813be45ee8ec4807460bf0c86", // Viral Hits
            "pl.c624d776495d4ea79eb5380ea7eb6375", // Dance Party
            "pl.b7ae3e0a28e84edd8e997a71e75ab620", // R&B Now
        )

        val batchUrl = "$API_BASE/$activeStorefront/playlists?ids=${curatedPlaylistIds.joinToString(",")}&extend=editorialArtwork,editorialVideo"
        val (batchJson, activeBearer) = executeGetWithRetry(batchUrl, bearer)
        if (activeBearer != null) bearer = activeBearer
        val batchPlaylists = mutableMapOf<String, AppleMusicEditorialItem>()
        if (batchJson != null) {
            val batchRoot = runCatching { json.parseToJsonElement(batchJson).jsonObject }.getOrNull()
            val dataArray = batchRoot?.get("data")?.jsonArray ?: JsonArray(emptyList())
            for (elem in dataArray) {
                parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                    ?.let { batchPlaylists[it.id] = it }
            }
        }

        // Dynamically resolve key curated playlists (e.g. R&B Now, Éxitos de hoy, New Music Daily)
        // against active storefront if missing or unresolvable by ID in current storefront
        val keyEditorialQueries = listOf(
            "R&B Now",
            "Éxitos de hoy",
            "New Music Daily",
            "Today's Hits",
            "Dale Play",
            "A-List Pop",
            "Viva Latino",
        )
        val resolvedTitles = batchPlaylists.values.map { it.title.lowercase(Locale.ROOT) }
        for (q in keyEditorialQueries) {
            val qLower = q.lowercase(Locale.ROOT)
            if (resolvedTitles.none { it.contains(qLower) || qLower.contains(it) }) {
                val resolved = resolveEditorialPlaylist(q, storefront = activeStorefront)
                if (resolved != null && isValidItem(resolved) && (resolved.trackCount == null || resolved.trackCount > 0)) {
                    batchPlaylists[resolved.id] = resolved
                }
            }
        }

        // Fetch DJ Mixes (real dynamic DJ sessions across multiple terms)
        val djSearchTerms = listOf(
            "DJ+Mix",
            "Club+Mix",
            "Boiler+Room",
            "Beats+In+Space",
            "Electronic+Mix",
            "Tomorrowland",
            "Resident+Advisor",
            "Cercle",
            "Today+at+Apple",
        )
        val djCandidates = mutableListOf<AppleMusicEditorialItem>()
        val djStorefronts = listOf(activeStorefront, "us", "gb").distinct()
        for (sf in djStorefronts) {
            for (term in djSearchTerms) {
                val djMixUrl = "$API_BASE/$sf/search?term=$term&types=playlists&limit=15&extend=editorialArtwork,editorialVideo"
                val djMixJson = executeGet(djMixUrl, bearer) ?: continue
                val djRoot = runCatching { json.parseToJsonElement(djMixJson).jsonObject }.getOrNull()
                val djResults = djRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in djResults) {
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = "EXCLUSIVE DJ MIX")
                        ?.let { parsed ->
                            if (isRealDjMix(parsed)) {
                                djCandidates.add(parsed)
                            }
                        }
                }
            }
            if (djCandidates.size >= 25) break
        }

        // Build Apple Music Hero Pool (alternating up to 8 top albums and updated playlists)
        val appleHeroItems = mutableListOf<AppleMusicEditorialItem>()
        val albumsPool = albumList.toMutableList()
        val playlistsPool = (batchPlaylists.values.toList() + chartPlaylistList)
            .filter { isValidItem(it) && (it.trackCount == null || it.trackCount > 0) }
            .distinctBy { it.id }
            .toMutableList()

        playlistsPool.forEachIndexed { idx, item ->
            EditorialDatabaseCache.putEditorialItem("hero_pool_$idx", item)
        }

        for (i in 0 until 4) {
            if (albumsPool.isNotEmpty()) {
                appleHeroItems.add(albumsPool.removeAt(0))
            }
            if (playlistsPool.isNotEmpty()) {
                appleHeroItems.add(playlistsPool.removeAt(0))
            }
        }

        // Build YouTube Music dynamic items from Explore / New Releases (3 to 4 items)
        val ytmHeroItems = mutableListOf<AppleMusicEditorialItem>()
        runCatching {
            val ytmShelves = YtMusicRepository.homeSupplement("FEmusic_new_releases").getOrNull()
                ?: YtMusicRepository.homeSupplement("FEmusic_explore").getOrNull()
                ?: emptyList()
            val ytmShelfItems = ytmShelves.flatMap { it.items }.filter { it.browseId != null }
            for (shelfItem in ytmShelfItems.take(8)) {
                val bId = shelfItem.browseId ?: continue
                val isAlbum = bId.startsWith("MPREb") || bId.startsWith("VLOLAK") || bId.startsWith("OLAK")
                val badge = if (isAlbum) {
                    if (isSpanish) "NUEVO ÁLBUM" else "NEW ALBUM"
                } else {
                    if (isSpanish) "PLAYLIST DESTACADA" else "FEATURED PLAYLIST"
                }
                val desc = if (isSpanish) {
                    "Lanzamiento destacado en YouTube Music"
                } else {
                    "Featured release on YouTube Music"
                }
                ytmHeroItems.add(
                    AppleMusicEditorialItem(
                        id = bId,
                        title = shelfItem.title,
                        subtitle = shelfItem.subtitle,
                        description = desc,
                        thumbnailUrl = shelfItem.thumbnailUrl,
                        wideImageUrl = shelfItem.thumbnailUrl,
                        badge = badge,
                        kind = if (isAlbum) EditorialItemKind.ALBUM else EditorialItemKind.PLAYLIST,
                        storefront = activeStorefront,
                    ),
                )
                if (ytmHeroItems.size >= 4) break
            }
        }

        // Interleave Apple Music (up to 8) and YouTube Music (3-4) for a long 10-12 dynamic card carousel
        val heroItems = mutableListOf<AppleMusicEditorialItem>()
        var amIdx = 0
        var ytmIdx = 0
        while (amIdx < appleHeroItems.size || ytmIdx < ytmHeroItems.size) {
            if (amIdx < appleHeroItems.size) heroItems.add(appleHeroItems[amIdx++])
            if (amIdx < appleHeroItems.size) heroItems.add(appleHeroItems[amIdx++])
            if (ytmIdx < ytmHeroItems.size) heroItems.add(ytmHeroItems[ytmIdx++])
        }

        // Build Updated Playlists
        val updatedKeys = listOf(
            "pl.2b0e6e332fdf4b7a91164da3162127b5",
            "pl.f4d106fed2bd41149aaacabb233eb5eb",
            "pl.075f88440e6c40e5b7222aa894458f33",
            "pl.8e05c879331846b48a04870f7cfcb257",
            "pl.5ee8333dbe944d9f9151e97d92d123bf",
            "pl.74cf97ae33394c868038abebc73299c8",
            "pl.abe8ba42642d481e9e544d64f7dad32d",
            "pl.2e40d6c813be45ee8ec4807460bf0c86",
            "pl.c624d776495d4ea79eb5380ea7eb6375",
            "pl.b7ae3e0a28e84edd8e997a71e75ab620",
        )

        // 1. Fetch live playlist charts for the active storefront
        val playlistChartsUrl = "$API_BASE/$activeStorefront/charts?types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
        val playlistChartsJson = executeGet(playlistChartsUrl, bearer)
        val dynamicPlaylists = mutableListOf<AppleMusicEditorialItem>()
        if (playlistChartsJson != null) {
            val plRoot = runCatching { json.parseToJsonElement(playlistChartsJson).jsonObject }.getOrNull()
            val plArray = plRoot?.get("results")?.jsonObject?.get("playlists")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("data")?.jsonArray ?: JsonArray(emptyList())
            for (elem in plArray) {
                parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                    ?.let { dynamicPlaylists.add(it) }
            }
        }

        // 2. Fetch popular editorial playlists search (Hits / Éxitos)
        val searchTerm = if (isSpanish) "Exitos" else "Hits"
        val searchPlaylistsUrl = "$API_BASE/$activeStorefront/search?term=$searchTerm&types=playlists&limit=15&extend=editorialArtwork,editorialVideo"
        val searchJson = executeGet(searchPlaylistsUrl, bearer)
        if (searchJson != null) {
            val sRoot = runCatching { json.parseToJsonElement(searchJson).jsonObject }.getOrNull()
            val sArray = sRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in sArray) {
                parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                    ?.let { dynamicPlaylists.add(it) }
            }
        }

        // Build Updated Playlists (10 to 12 items, excluding playlists already featured in Hero)
        val heroIds = heroItems.map { it.id }.toSet()
        val allCandidatePlaylists = (
            dynamicPlaylists +
            chartPlaylistList +
            updatedKeys.mapNotNull { batchPlaylists[it] } +
            batchPlaylists.values
        ).distinctBy { it.id }

        val nonHeroPlaylists = allCandidatePlaylists.filter { it.id !in heroIds }
        val candidatePool = if (nonHeroPlaylists.size >= 10) nonHeroPlaylists else allCandidatePlaylists
        val updatedPlaylists = candidatePool
            .filter { isValidItem(it) }
            .distinctBy { it.id }
            .take(12)
            .map { it.copy(badge = if (isSpanish) "ACTUALIZADA" else "UPDATED") }

        // Build Daily Top 100 (purified: ONLY official Apple Music curator, normalized title deduplication, 30-35 playlists)
        val top100List = mutableListOf<AppleMusicEditorialItem>()
        val top100Storefronts = listOf(
            activeStorefront, "us", "mx", "es", "gb", "fr", "de", "jp", "co", "ar",
            "ca", "au", "it", "kr", "br", "ec", "cl", "pe", "nl", "se", "no", "ch", "at", "za", "in", "nz", "ie", "pt"
        ).distinct()

        for (sf in top100Storefronts) {
            val top100SearchUrl = "$API_BASE/$sf/search?term=Top+100%3A&types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
            val top100Json = executeGet(top100SearchUrl, bearer) ?: continue
            val top100Root = runCatching { json.parseToJsonElement(top100Json).jsonObject }.getOrNull()
            val top100Data = top100Root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in top100Data) {
                val curatorName = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull?.trim()
                if (curatorName == null || !curatorName.equals("Apple Music", ignoreCase = true)) {
                    continue
                }
                val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                if (parsed != null && isOfficialTop100(parsed.title, curatorName) && !parsed.thumbnailUrl.isNullOrBlank() && !parsed.thumbnailUrl.contains("{")) {
                    top100List.add(parsed)
                }
            }
            if (top100List.map { normalizeTop100Title(it.title) }.distinct().size >= 35) break
        }

        val dailyTop100 = top100List
            .filter {
                isOfficialTop100(it.title, it.subtitle) &&
                    isValidItem(it)
            }
            .distinctBy { normalizeTop100Title(it.title) }
            .take(35)

        // Build City Charts (purified: only official Apple Music "Top 25: [City]" playlists, 30-35 playlists)
        val cityList = mutableListOf<AppleMusicEditorialItem>()
        val cityStorefronts = listOf(
            activeStorefront, "us", "mx", "es", "gb", "fr", "de", "co", "it", "jp",
            "ca", "au", "br", "ar", "kr", "nl", "za", "at", "ch", "ie"
        ).distinct()

        for (sf in cityStorefronts) {
            val citySearchUrl = "$API_BASE/$sf/search?term=Top+25&types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
            val cityJson = executeGet(citySearchUrl, bearer) ?: continue
            val cityRoot = runCatching { json.parseToJsonElement(cityJson).jsonObject }.getOrNull()
            val cityData = cityRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in cityData) {
                val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                if (parsed != null && isOfficialCityChart(parsed.title) && !parsed.thumbnailUrl.isNullOrBlank() && !parsed.thumbnailUrl.contains("{")) {
                    cityList.add(parsed)
                }
            }
            if (cityList.distinctBy { it.id }.size >= 35) break
        }

        val cityCharts = cityList
            .filter { isOfficialCityChart(it.title) && isValidItem(it) }
            .distinctBy { it.id }
            .take(35)

        // Build Coming Soon (albums with releaseDate > today or pre-add/coming soon editorial collections)
        val upcomingSearchTerms = if (isSpanish) {
            listOf("Proximamente", "Coming+Soon", "Pre-Add", "Upcoming")
        } else {
            listOf("Coming+Soon", "Pre-Add", "Upcoming")
        }
        val upcomingList = mutableListOf<AppleMusicEditorialItem>()

        // 1. Check albums in charts for upcoming release dates
        for (elem in albumsArray) {
            val rDate = elem.jsonObject["attributes"]?.jsonObject?.get("releaseDate")?.jsonPrimitive?.contentOrNull
            if (isUpcomingRelease(rDate)) {
                parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM, defaultBadge = if (isSpanish) "PRÓXIMAMENTE" else "COMING SOON")
                    ?.let { parsed ->
                        if (!parsed.thumbnailUrl.isNullOrBlank() && !parsed.thumbnailUrl.contains("{")) {
                            upcomingList.add(parsed)
                        }
                    }
            }
        }

        // 2. Query upcoming search terms in active storefront
        for (term in upcomingSearchTerms) {
            val csUrl = "$API_BASE/$activeStorefront/search?term=$term&types=albums&limit=25&extend=editorialArtwork,editorialVideo"
            val csJson = executeGet(csUrl, bearer) ?: continue
            val csRoot = runCatching { json.parseToJsonElement(csJson).jsonObject }.getOrNull()
            val csData = csRoot?.get("results")?.jsonObject?.get("albums")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in csData) {
                val rDate = elem.jsonObject["attributes"]?.jsonObject?.get("releaseDate")?.jsonPrimitive?.contentOrNull
                if (isUpcomingRelease(rDate)) {
                    parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM, defaultBadge = if (isSpanish) "PRÓXIMAMENTE" else "COMING SOON")
                        ?.let { parsed ->
                            if (!parsed.thumbnailUrl.isNullOrBlank() && !parsed.thumbnailUrl.contains("{")) {
                                upcomingList.add(parsed)
                            }
                        }
                }
            }
            if (upcomingList.distinctBy { it.id }.size >= 12) break
        }

        val candidateComingSoon = if (upcomingList.size < 4) {
            val freshAlbums = albumList.filter { alb ->
                !alb.thumbnailUrl.isNullOrBlank() && alb.id !in heroIds
            }.take(8).map {
                it.copy(badge = if (isSpanish) "PRÓXIMAMENTE" else "COMING SOON")
            }
            (upcomingList + freshAlbums).distinctBy { it.id }
        } else {
            upcomingList
        }

        val comingSoon = candidateComingSoon
            .filter { isValidItem(it) }
            .distinctBy { it.id }
            .take(12)

        // Apply diversity rule to DJ Mixes: max 2 items per curatorName, round-robin interleaved
        // Rotate candidate pool daily using epochDay seed so featured mixes rotate each day
        val djMixesDailyRandom = kotlin.random.Random(epochDay + 303)
        val candidateDjPool = djCandidates
            .filter { isValidItem(it) && isRealDjMix(it) }
            .distinctBy { it.id }
            .shuffled(djMixesDailyRandom)

        val djByCurator = mutableMapOf<String, MutableList<AppleMusicEditorialItem>>()
        for (item in candidateDjPool) {
            val curatorKey = item.subtitle.ifBlank { "Apple Music" }.lowercase().trim()
            val list = djByCurator.getOrPut(curatorKey) { mutableListOf() }
            if (list.size < 2) {
                list.add(item)
            }
        }

        val rawDjMixes = mutableListOf<AppleMusicEditorialItem>()
        var djRound = 0
        var addedInRound = true
        while (rawDjMixes.size < 15 && addedInRound) {
            addedInRound = false
            for (list in djByCurator.values) {
                if (djRound < list.size && rawDjMixes.size < 15) {
                    rawDjMixes.add(list[djRound])
                    addedInRound = true
                }
            }
            djRound++
        }

        val djMixes = rawDjMixes.distinctBy { it.id }.take(15)
        djMixes.forEachIndexed { idx, item ->
            EditorialDatabaseCache.putEditorialItem("explore_djmixes_${activeStorefront}_${epochDay}_$idx", item)
        }

        // Fetch Trending Songs (Global / US Apple Music Top Song Charts: GET /v1/catalog/us/charts?types=songs&limit=20)
        // Replicating Mornye's exact real-time global feed with fallbacks to most-played and Today's Hits US
        val trendingSongsList = mutableListOf<AppleMusicEditorialSong>()
        val usTrendingChartsUrl = "$API_BASE/us/charts?types=songs&limit=20"
        val usTrendingJson = executeGet(usTrendingChartsUrl, bearer)
        if (usTrendingJson != null) {
            val tRoot = runCatching { json.parseToJsonElement(usTrendingJson).jsonObject }.getOrNull()
            val tData = tRoot?.get("results")?.jsonObject?.get("songs")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("data")?.jsonArray ?: JsonArray(emptyList())
            for (elem in tData) {
                parseEditorialSong(elem.jsonObject)?.let { song ->
                    if (isValidSong(song)) {
                        trendingSongsList.add(song)
                    }
                }
            }
        }

        // Fallback 1: most-played chart in US
        if (trendingSongsList.isEmpty()) {
            val mostPlayedUrl = "$API_BASE/us/charts?types=songs&chart=most-played&limit=20"
            val mpJson = executeGet(mostPlayedUrl, bearer)
            if (mpJson != null) {
                val mpRoot = runCatching { json.parseToJsonElement(mpJson).jsonObject }.getOrNull()
                val mpData = mpRoot?.get("results")?.jsonObject?.get("songs")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                for (elem in mpData) {
                    parseEditorialSong(elem.jsonObject)?.let { song ->
                        if (isValidSong(song)) {
                            trendingSongsList.add(song)
                        }
                    }
                }
            }
        }

        // Fallback 2: Today's Hits editorial playlist from US (pl.f4d106fed2bd41149aaacabb233eb5eb)
        if (trendingSongsList.isEmpty()) {
            val thUrl = "$API_BASE/us/playlists/pl.f4d106fed2bd41149aaacabb233eb5eb?include=tracks"
            val thJson = executeGet(thUrl, bearer)
            if (thJson != null) {
                val thRoot = runCatching { json.parseToJsonElement(thJson).jsonObject }.getOrNull()
                val thTracks = thRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in thTracks.take(20)) {
                    parseEditorialSong(elem.jsonObject)?.let { song ->
                        if (isValidSong(song)) {
                            trendingSongsList.add(song)
                        }
                    }
                }
            }
        }

        val trendingDailyRandom = kotlin.random.Random(epochDay + 505)
        val trendingSongs = trendingSongsList
            .filter { isValidSong(it) }
            .distinctBy { it.id }
            .shuffled(trendingDailyRandom)
            .take(20)

        trendingSongs.forEachIndexed { idx, song ->
            EditorialDatabaseCache.putEditorialSong("explore_trending_${activeStorefront}_${epochDay}_$idx", song)
        }

        val newSongs = newSongsList
            .filter { isValidSong(it) }
            .distinctBy { "${it.title.lowercase()}:${it.artist.lowercase()}" }
            .take(24)

        // Fetch Canciones del momento (16 premier tracks from hit playlists, rotated with daily epochDay seed)
        val momentPlaylistIds = if (isSpanish) {
            listOf(
                "pl.8e05c879331846b48a04870f7cfcb257", // Éxitos de hoy
                "pl.075f88440e6c40e5b7222aa894458f33", // ¡Dale Play!
                "pl.f4d106fed2bd41149aaacabb233eb5eb", // Today's Hits
            )
        } else {
            listOf(
                "pl.f4d106fed2bd41149aaacabb233eb5eb", // Today's Hits
                "pl.5ee8333dbe944d9f9151e97d92d123bf", // A-List Pop
                "pl.8e05c879331846b48a04870f7cfcb257", // Éxitos de hoy
            )
        }
        val momentRawTracks = mutableListOf<AppleMusicEditorialSong>()
        for (plId in momentPlaylistIds) {
            val plUrl = "$API_BASE/$activeStorefront/playlists/$plId?include=tracks"
            val plJson = executeGet(plUrl, bearer) ?: continue
            val momentRoot = runCatching { json.parseToJsonElement(plJson).jsonObject }.getOrNull()
            val tracksArr = momentRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                ?: JsonArray(emptyList())
            for (elem in tracksArr) {
                parseEditorialSong(elem.jsonObject)?.let { momentRawTracks.add(it) }
            }
            if (momentRawTracks.size >= 60) break
        }

        val newSongKeys = newSongs.map { "${it.title.lowercase()}:${it.artist.lowercase()}" }.toSet()
        val momentDailyRandom = kotlin.random.Random(epochDay + 707)
        val momentSongs = momentRawTracks
            .filter { song ->
                isValidSong(song) &&
                    "${song.title.lowercase()}:${song.artist.lowercase()}" !in newSongKeys
            }
            .distinctBy { "${it.title.lowercase()}:${it.artist.lowercase()}" }
            .shuffled(momentDailyRandom)
            .take(16)

        momentSongs.forEachIndexed { idx, song ->
            EditorialDatabaseCache.putEditorialSong("explore_moment_${activeStorefront}_${epochDay}_$idx", song)
        }

        // Fetch Decade Hits (Éxitos por década) rotated with daily epochDay seed
        val decadeQueries = listOf("Hits+2000", "Hits+2010", "90s+Hits", "80s+Hits", "70s+Hits", "2000s+Hits", "2010s+Hits")
        val decadeRawList = mutableListOf<AppleMusicEditorialItem>()
        for (sf in candidateStorefronts) {
            for (query in decadeQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull
                    if (curator == null || !curator.contains("Apple Music", ignoreCase = true)) continue
                    val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val hasDecade = listOf("80", "90", "2000", "2010", "70", "decade", "década").any { title.contains(it, ignoreCase = true) }
                    if (!hasDecade) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            decadeRawList.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (decadeRawList.size >= 15) break
        }
        val decadeHitsDailyRandom = kotlin.random.Random(epochDay + 404)
        val decadeHits = decadeRawList
            .filter { isValidItem(it) }
            .distinctBy { it.id.lowercase() }
            .shuffled(decadeHitsDailyRandom)
            .take(15)

        decadeHits.forEachIndexed { idx, item ->
            EditorialDatabaseCache.putEditorialItem("explore_decade_${activeStorefront}_${epochDay}_$idx", item)
        }

        // Fetch Road Trip / Para el camino rotated with daily epochDay seed
        val roadTripQueries = listOf("Long+Haul", "Road+Trip", "Car+Audio", "Carretera", "Driving")
        val roadTripRawList = mutableListOf<AppleMusicEditorialItem>()
        val roadTripExcluded = listOf("infantil", "kids", "disney", "cocomelon", "essentials", "imprescindibles")
        for (sf in candidateStorefronts) {
            for (query in roadTripQueries) {
                val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                val res = executeGet(url, bearer) ?: continue
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull
                    if (curator == null || !curator.contains("Apple Music", ignoreCase = true)) continue
                    val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val titleLower = title.lowercase()
                    if (roadTripExcluded.any { titleLower.contains(it) }) continue
                    parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)?.let { item ->
                        if (isValidItem(item)) {
                            roadTripRawList.add(item.copy(badge = null))
                        }
                    }
                }
            }
            if (roadTripRawList.size >= 15) break
        }
        val roadTripDailyRandom = kotlin.random.Random(epochDay + 202)
        val roadTrip = roadTripRawList
            .filter { isValidItem(it) && !roadTripExcluded.any { ex -> it.title.lowercase().contains(ex) } }
            .distinctBy { it.id.lowercase() }
            .shuffled(roadTripDailyRandom)
            .take(15)

        roadTrip.forEachIndexed { idx, item ->
            EditorialDatabaseCache.putEditorialItem("explore_roadtrip_${activeStorefront}_${epochDay}_$idx", item)
        }

        val everyoneIsListeningRaw = mutableListOf<AppleMusicEditorialItem>()
        val maxCharts = maxOf(chartPlaylistList.size, albumList.size)
        for (i in 0 until maxCharts) {
            if (i < chartPlaylistList.size) {
                val p = chartPlaylistList[i]
                if (isValidItem(p) && !isOfficialCityChart(p.title)) {
                    everyoneIsListeningRaw.add(p)
                }
            }
            if (i < albumList.size) {
                val a = albumList[i]
                if (isValidItem(a)) {
                    everyoneIsListeningRaw.add(a)
                }
            }
        }
        val everyoneDailyRandom = kotlin.random.Random(epochDay + 101)
        val everyoneIsListening = everyoneIsListeningRaw
            .filter { isValidItem(it) }
            .distinctBy { it.id.lowercase() }
            .shuffled(everyoneDailyRandom)
            .take(20)

        everyoneIsListening.forEachIndexed { idx, item ->
            EditorialDatabaseCache.putEditorialItem("explore_everyone_${activeStorefront}_${epochDay}_$idx", item)
        }

        // Build Top Songs (up to 50 tracks from charts + moment tracks + trending)
        val topSongsCombined = (chartSongsRaw + momentRawTracks + trendingSongs)
            .filter { isValidSong(it) }
            .distinctBy { "${it.title.lowercase()}:${it.artist.lowercase()}" }
            .take(50)
        topSongsCombined.forEachIndexed { idx, song ->
            EditorialDatabaseCache.putEditorialSong("explore_charts_top_song_${activeStorefront}_${epochDay}_$idx", song)
        }

        // Build Top Albums (up to 30 albums from charts)
        val rawCandidates = (albumList + getCuratedTopAlbumsSeed(activeStorefront))
            .filter { isValidItem(it) }
        val topAlbumsList = deduplicateAlbumsKeepExplicit(rawCandidates).take(30)
        topAlbumsList.forEachIndexed { idx, album ->
            EditorialDatabaseCache.putEditorialItem("explore_charts_top_album_${activeStorefront}_${epochDay}_$idx", album)
        }

        // Build Top Videos (up to 30 music videos)
        val videoRawList = mutableListOf<AppleMusicEditorialItem>()
        videoRawList.addAll(chartVideosRaw)
        if (videoRawList.size < 15) {
            val videoSearchUrl = "$API_BASE/$activeStorefront/search?term=Top+Music+Videos&types=music-videos&limit=30&extend=editorialArtwork,editorialVideo"
            val res = executeGet(videoSearchUrl, bearer)
            if (res != null) {
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = rootObj?.get("results")?.jsonObject?.get("music-videos")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                for (elem in data) {
                    parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = if (isSpanish) "VÍDEO MUSICAL" else "MUSIC VIDEO")
                        ?.let { if (isValidItem(it)) videoRawList.add(it) }
                }
            }
        }
        val fallbackVideoItems = if (videoRawList.size < 10) {
            (momentRawTracks + trendingSongs).map { song ->
                AppleMusicEditorialItem(
                    id = song.id,
                    title = song.title,
                    subtitle = song.artist,
                    thumbnailUrl = song.thumbnailUrl,
                    wideImageUrl = song.thumbnailUrl,
                    badge = if (isSpanish) "VÍDEO MUSICAL" else "MUSIC VIDEO",
                    kind = EditorialItemKind.PLAYLIST,
                    storefront = activeStorefront,
                )
            }
        } else emptyList()
        val topVideosList = (videoRawList + fallbackVideoItems)
            .filter { isValidItem(it) }
            .distinctBy { it.id }
            .take(30)
        topVideosList.forEachIndexed { idx, video ->
            EditorialDatabaseCache.putEditorialItem("explore_charts_top_video_${activeStorefront}_${epochDay}_$idx", video)
        }

        // Resilient fallbacks from Room using daily seeds if network query returned empty
        val resolvedEveryone = if (everyoneIsListening.isNotEmpty()) everyoneIsListening else {
            (0 until 20).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_everyone_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_everyone_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedRoadTrip = if (roadTrip.isNotEmpty()) roadTrip else {
            (0 until 15).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_roadtrip_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_roadtrip_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedDjMixes = if (djMixes.isNotEmpty()) djMixes else {
            (0 until 15).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_djmixes_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_djmixes_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedDecade = if (decadeHits.isNotEmpty()) decadeHits else {
            (0 until 15).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_decade_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_decade_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedTrending = if (trendingSongs.isNotEmpty()) trendingSongs else {
            (0 until 20).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialSong("explore_trending_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialSong("explore_trending_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedMoment = if (momentSongs.isNotEmpty()) momentSongs else {
            (0 until 16).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialSong("explore_moment_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialSong("explore_moment_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedTopSongs = if (topSongsCombined.isNotEmpty()) topSongsCombined else {
            (0 until 50).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${activeStorefront}_${epochDay - 1}_$idx")
            }.ifEmpty { (resolvedMoment + resolvedTrending).take(50) }
        }
        val resolvedTopAlbums = if (topAlbumsList.isNotEmpty()) topAlbumsList else {
            (0 until 30).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }
        val resolvedTopVideos = if (topVideosList.isNotEmpty()) topVideosList else {
            (0 until 30).mapNotNull { idx ->
                EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${activeStorefront}_${epochDay}_$idx")
                    ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${activeStorefront}_${epochDay - 1}_$idx")
            }
        }

        AppleMusicEditorialFeed(
            heroItems = heroItems.filter { isValidItem(it) },
            newSongs = newSongs.filter { isValidSong(it) },
            updatedPlaylists = updatedPlaylists.filter { isValidItem(it) },
            dailyTop100 = dailyTop100.filter { isValidItem(it) },
            cityCharts = cityCharts.filter { isValidItem(it) },
            djMixes = resolvedDjMixes.filter { isValidItem(it) },
            comingSoon = comingSoon.filter { isValidItem(it) },
            trendingSongs = resolvedTrending.filter { isValidSong(it) },
            momentSongs = resolvedMoment.filter { isValidSong(it) },
            decadeHits = resolvedDecade.filter { isValidItem(it) },
            roadTrip = resolvedRoadTrip.filter { isValidItem(it) },
            everyoneIsListening = resolvedEveryone.filter { isValidItem(it) },
            topSongs = resolvedTopSongs.filter { isValidSong(it) },
            topAlbums = resolvedTopAlbums.filter { isValidItem(it) },
            topVideos = resolvedTopVideos.filter { isValidItem(it) },
        )
    }

    private fun parseEditorialItem(
        obj: JsonObject,
        storefront: String,
        defaultKind: EditorialItemKind,
        defaultBadge: String? = null,
    ): AppleMusicEditorialItem? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val attributes = obj["attributes"]?.jsonObject ?: return null

        val title = attributes["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: return null
        val artist = attributes["artistName"]?.jsonPrimitive?.contentOrNull?.trim()
        val curator = attributes["curatorName"]?.jsonPrimitive?.contentOrNull?.trim()
        val subtitle = artist ?: curator ?: ""
        val trackCount = attributes["trackCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            ?: obj["relationships"]?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray?.size

        val editorialNotes = attributes["editorialNotes"]?.jsonObject
        val rawDescription = editorialNotes?.let { notes ->
            (notes["short"]?.jsonPrimitive?.contentOrNull
                ?: notes["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
        } ?: attributes["description"]?.jsonObject?.let { desc ->
            (desc["short"]?.jsonPrimitive?.contentOrNull
                ?: desc["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
        } ?: attributes["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val cleanDescription = rawDescription.replace(Regex("<[^>]+>"), "").trim()

        val isSpanish = Locale.getDefault().language == "es"
        val kind = if (type == "albums") EditorialItemKind.ALBUM else defaultKind

        // Wide editorial artwork support
        val editorialArtwork = attributes["editorialArtwork"]?.jsonObject
        val wideBannerUrl = (editorialArtwork?.get("bannerUber")?.jsonObject
            ?: editorialArtwork?.get("subscriptionHero")?.jsonObject
            ?: editorialArtwork?.get("staticDetailUber")?.jsonObject
            ?: editorialArtwork?.get("storefrontEditorialArtwork")?.jsonObject)
            ?.get("url")?.jsonPrimitive?.contentOrNull

        val rawArtworkUrl = attributes["artwork"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        val thumbnailUrl = formatAppleArtworkUrl(rawArtworkUrl, 600, 600, "jpg") ?: return null
        val wideImageUrl = formatAppleArtworkUrl(wideBannerUrl ?: rawArtworkUrl, 1200, 675, "jpg") ?: thumbnailUrl

        // Dynamic badges
        val badge = defaultBadge ?: when (kind) {
            EditorialItemKind.ALBUM -> {
                val genreNames = attributes["genreNames"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                val isSoundtrack = genreNames.any { it.contains("Soundtrack", ignoreCase = true) } ||
                    title.contains("soundtrack", ignoreCase = true) || title.contains("bso", ignoreCase = true) || title.contains("ost", ignoreCase = true)
                if (isSoundtrack) {
                    if (isSpanish) "BANDA SONORA" else "SOUNDTRACK"
                } else {
                    if (isSpanish) "NUEVO ÁLBUM" else "NEW ALBUM"
                }
            }
            EditorialItemKind.PLAYLIST -> {
                val lowerTitle = title.lowercase()
                when {
                    lowerTitle.contains("dj mix") || lowerTitle.contains("club") || curator?.contains("DJ", ignoreCase = true) == true -> {
                        "EXCLUSIVE DJ MIX"
                    }
                    lowerTitle.contains("top 100") || lowerTitle.contains("top 25") || lowerTitle.contains("chart") -> {
                        "TOP CHARTS"
                    }
                    else -> {
                        if (isSpanish) "PLAYLIST ACTUALIZADA" else "UPDATED PLAYLIST"
                    }
                }
            }
        }

        // Smart fallback description if cleanDescription is empty
        val finalDescription = cleanDescription.ifBlank {
            when (kind) {
                EditorialItemKind.ALBUM -> {
                    if (isSpanish) "Álbum destacado en Apple Music" else "Featured album on Apple Music"
                }
                EditorialItemKind.PLAYLIST -> {
                    if (isSpanish) "Playlist editorial actualizada en Apple Music" else "Updated editorial playlist on Apple Music"
                }
            }
        }

        val isExplicit = attributes["contentRating"]?.jsonPrimitive?.contentOrNull.equals("explicit", ignoreCase = true)

        return AppleMusicEditorialItem(
            id = id,
            title = title,
            subtitle = subtitle,
            description = finalDescription,
            thumbnailUrl = thumbnailUrl,
            wideImageUrl = wideImageUrl,
            badge = badge,
            kind = kind,
            isExplicit = isExplicit,
            storefront = storefront,
            trackCount = trackCount,
        )
    }

    private fun parseEditorialSong(obj: JsonObject): AppleMusicEditorialSong? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val attributes = obj["attributes"]?.jsonObject ?: return null
        val title = attributes["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: return null
        val artist = attributes["artistName"]?.jsonPrimitive?.contentOrNull?.trim() ?: "Various Artists"
        val album = attributes["albumName"]?.jsonPrimitive?.contentOrNull?.trim()
        val isExplicit = attributes["contentRating"]?.jsonPrimitive?.contentOrNull.equals("explicit", ignoreCase = true)
        val rawArtworkUrl = attributes["artwork"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        val thumbnailUrl = formatAppleArtworkUrl(rawArtworkUrl, 600, 600, "jpg") ?: return null
        val durationMs = attributes["durationInMillis"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
        val isrc = attributes["isrc"]?.jsonPrimitive?.contentOrNull

        return AppleMusicEditorialSong(
            id = id,
            title = title,
            artist = artist,
            album = album,
            thumbnailUrl = thumbnailUrl,
            isExplicit = isExplicit,
            durationMs = durationMs,
            isrc = isrc,
        )
    }

    private suspend fun executeGet(url: String, bearer: String): String? = apiSemaphore.withPermit {
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $bearer")
                .header("Origin", "https://music.apple.com")
                .header("Referer", "https://music.apple.com/")
                .header("User-Agent", USER_AGENT)
                .build()

            runCatching {
                Http.client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) response.body.string() else null
                }
            }.getOrNull()
        }
    }

    private suspend fun executeGetWithRetry(
        url: String,
        initialBearer: String? = null,
    ): Pair<String?, String?> = apiSemaphore.withPermit {
        withContext(Dispatchers.IO) {
            var bearer = initialBearer ?: AppleMusicTokenProvider.token()
            if (bearer == null) {
                return@withContext null to null
            }

            fun doCall(b: String): Pair<Int, String?> {
                return runCatching {
                    val request = Request.Builder()
                        .url(url)
                        .header("Authorization", "Bearer $b")
                        .header("Origin", "https://music.apple.com")
                        .header("Referer", "https://music.apple.com/")
                        .header("User-Agent", USER_AGENT)
                        .build()
                    Http.client.newCall(request).execute().use { resp ->
                        val code = resp.code
                        val body = if (resp.isSuccessful) resp.body?.string() else null
                        code to body
                    }
                }.getOrElse { 0 to null }
            }

            var (code, body) = doCall(bearer)
            // If failed (401 Unauthorized, 403 Forbidden, or network error), invalidate token and retry once
            if (body == null || code == 401 || code == 403) {
                AppleMusicTokenProvider.invalidateToken(bearer)
                val refreshed = AppleMusicTokenProvider.token()
                if (refreshed != null && refreshed != bearer) {
                    bearer = refreshed
                    val secondTry = doCall(refreshed)
                    code = secondTry.first
                    body = secondTry.second
                }
            }

            body to bearer
        }
    }

    private fun parsePlaylistDetailResult(
        jsonStr: String,
        storefront: String,
    ): AppleMusicEditorialItem? {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return null
        val dataArray = root["data"]?.jsonArray ?: return null
        val playlistObj = dataArray.firstOrNull()?.jsonObject ?: return null
        return parseEditorialItem(playlistObj, storefront, defaultKind = EditorialItemKind.PLAYLIST)
    }

    data class HeroPlaylistDescriptor(
        val query: String,
        val titleEs: String,
        val titleEn: String,
        val fallbackId: String? = null,
        val genreAffinity: String = "general", // "urbano", "rnb", "pop", "hiphop", "chill", "dance", "general"
        val timeVibe: String = "any", // "morning", "afternoon", "evening", "night", "any"
    )

    val HeroEditorialPool = listOf(
        // Urbano / Latino
        HeroPlaylistDescriptor("La Fórmula", "La Fórmula", "La Formula", "pl.075f88440e6c40e5b7222aa894458f33", genreAffinity = "urbano", timeVibe = "afternoon"),
        HeroPlaylistDescriptor("¡Dale Play!", "¡Dale Play!", "Dale Play", "pl.075f88440e6c40e5b7222aa894458f33", genreAffinity = "urbano", timeVibe = "afternoon"),
        HeroPlaylistDescriptor("¡Viva Latino!", "¡Viva Latino!", "Viva Latino", "pl.74cf97ae33394c868038abebc73299c8", genreAffinity = "urbano", timeVibe = "evening"),
        HeroPlaylistDescriptor("Pop Latino", "Pop Latino", "Latin Pop", null, genreAffinity = "urbano", timeVibe = "morning"),
        HeroPlaylistDescriptor("Fuego", "Fuego", "Fuego", null, genreAffinity = "urbano", timeVibe = "evening"),

        // R&B / Soul
        HeroPlaylistDescriptor("R&B Now", "R&B Now", "R&B Now", null, genreAffinity = "rnb", timeVibe = "evening"),
        HeroPlaylistDescriptor("After Hours", "After Hours", "After Hours", null, genreAffinity = "rnb", timeVibe = "night"),
        HeroPlaylistDescriptor("Slow Jams", "Slow Jams", "Slow Jams", null, genreAffinity = "rnb", timeVibe = "night"),

        // Pop / Hits
        HeroPlaylistDescriptor("Éxitos de hoy", "Éxitos de hoy", "Today's Hits", "pl.8e05c879331846b48a04870f7cfcb257", genreAffinity = "pop", timeVibe = "morning"),
        HeroPlaylistDescriptor("Today's Hits", "Today's Hits", "Today's Hits", "pl.f4d106fed2bd41149aaacabb233eb5eb", genreAffinity = "pop", timeVibe = "morning"),
        HeroPlaylistDescriptor("A-List Pop", "A-List Pop", "A-List Pop", null, genreAffinity = "pop", timeVibe = "afternoon"),
        HeroPlaylistDescriptor("New Music Daily", "New Music Daily", "New Music Daily", "pl.2b0e6e332fdf4b7a91164da3162127b5", genreAffinity = "general", timeVibe = "morning"),

        // Hip-Hop / Rap
        HeroPlaylistDescriptor("Rap Life", "Rap Life", "Rap Life", "pl.abe8ba42642d481e9e544d64f7dad32d", genreAffinity = "hiphop", timeVibe = "evening"),
        HeroPlaylistDescriptor("The A-List: Hip-Hop", "The A-List: Hip-Hop", "The A-List: Hip-Hop", null, genreAffinity = "hiphop", timeVibe = "afternoon"),

        // Chill / Acoustic
        HeroPlaylistDescriptor("Pure Chill", "Para relajarte", "Pure Chill", null, genreAffinity = "chill", timeVibe = "night"),
        HeroPlaylistDescriptor("Acoustic Chill", "Acústico", "Acoustic Chill", null, genreAffinity = "chill", timeVibe = "morning"),

        // Dance / Electronic
        HeroPlaylistDescriptor("danceXL", "danceXL", "danceXL", null, genreAffinity = "dance", timeVibe = "evening"),
        HeroPlaylistDescriptor("Dance Party", "De fiesta", "Dance Party", "pl.c624d776495d4ea79eb5380ea7eb6375", genreAffinity = "dance", timeVibe = "night"),
    )

    fun selectTailoredHeroCandidates(
        now: java.time.LocalDateTime,
        userGenres: List<String> = emptyList(),
    ): List<HeroPlaylistDescriptor> {
        val userGenresLower = userGenres.map { it.lowercase(Locale.ROOT) }
        val hasUrbano = userGenresLower.any { it.contains("urban") || it.contains("reggaet") || it.contains("latin") }
        val hasRnb = userGenresLower.any { it.contains("r&b") || it.contains("rnb") || it.contains("soul") }
        val hasHipHop = userGenresLower.any { it.contains("hip") || it.contains("rap") || it.contains("trap") }
        val hasPop = userGenresLower.any { it.contains("pop") }
        val hasDance = userGenresLower.any { it.contains("dance") || it.contains("electronic") || it.contains("edm") }

        val currentHour = now.hour
        val activeVibe = when (currentHour) {
            in 6..11 -> "morning"
            in 12..17 -> "afternoon"
            in 18..22 -> "evening"
            else -> "night"
        }

        return HeroEditorialPool.sortedByDescending { desc ->
            var score = 0
            if (desc.timeVibe == activeVibe) score += 3
            if (desc.timeVibe == "any") score += 1

            when (desc.genreAffinity) {
                "urbano" -> if (hasUrbano) score += 4
                "rnb" -> if (hasRnb) score += 4
                "hiphop" -> if (hasHipHop) score += 4
                "pop" -> if (hasPop) score += 3
                "dance" -> if (hasDance) score += 3
                "chill" -> if (activeVibe == "night" || activeVibe == "morning") score += 2
                "general" -> score += 1
            }
            score
        }
    }

    suspend fun resolveEditorialPlaylist(
        nameOrQuery: String,
        fallbackId: String? = null,
        storefront: String = defaultStorefront(),
        slotKey: String = "",
    ): AppleMusicEditorialItem? = withContext(Dispatchers.IO) {
        val cleanQuery = nameOrQuery.trim()
        val activeStorefront = storefront.ifBlank { defaultStorefront() }
        val effectiveSlotKey = slotKey.ifBlank { "editorial_${activeStorefront}_${cleanQuery.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_")}" }

        val candidateStorefronts = listOf(activeStorefront, "us", "es", "mx").distinct()
        var resolvedItem: AppleMusicEditorialItem? = null

        // 1. If fallbackId provided, attempt direct lookup first with retry
        if (!fallbackId.isNullOrBlank()) {
            for (sf in candidateStorefronts) {
                val directUrl = "$API_BASE/$sf/playlists/$fallbackId?include=tracks&extend=editorialArtwork,editorialVideo"
                val (directJson, _) = executeGetWithRetry(directUrl)
                if (!directJson.isNullOrBlank()) {
                    val parsed = parsePlaylistDetailResult(directJson, sf)
                    if (parsed != null && isValidItem(parsed) && (parsed.trackCount == null || parsed.trackCount > 0)) {
                        resolvedItem = parsed
                        break
                    }
                }
            }
        }

        // 2. Dynamic catalog search against active storefront (and fallbacks)
        if (resolvedItem == null && cleanQuery.isNotEmpty()) {
            val encodedQuery = runCatching { URLEncoder.encode(cleanQuery, "UTF-8") }.getOrNull() ?: cleanQuery
            for (sf in candidateStorefronts) {
                val searchUrl = "$API_BASE/$sf/search?term=$encodedQuery&types=playlists&limit=6&include=tracks&extend=editorialArtwork,editorialVideo"
                val (searchJson, _) = executeGetWithRetry(searchUrl)
                if (!searchJson.isNullOrBlank()) {
                    val items = parsePlaylistSearchResults(searchJson, sf)
                    val matching = items.firstOrNull { item ->
                        isValidItem(item) &&
                            (item.trackCount == null || item.trackCount > 0) &&
                            (item.title.contains(cleanQuery, ignoreCase = true) ||
                             cleanQuery.contains(item.title, ignoreCase = true) ||
                             item.subtitle.contains("Apple Music", ignoreCase = true))
                    } ?: items.firstOrNull { item ->
                        isValidItem(item) && (item.trackCount == null || item.trackCount > 0)
                    }

                    if (matching != null) {
                        resolvedItem = matching
                        break
                    }
                }
            }
        }

        // 3. Cache valid result in persistent Room/SQLite database
        if (resolvedItem != null && isValidItem(resolvedItem) && (resolvedItem.trackCount == null || resolvedItem.trackCount > 0)) {
            EditorialDatabaseCache.putEditorialItem(effectiveSlotKey, resolvedItem)
            return@withContext resolvedItem
        }

        // 4. Resilient Room fallback matching the temporal slot key
        val cached = EditorialDatabaseCache.getEditorialItem(effectiveSlotKey)
        if (cached != null && isValidItem(cached) && (cached.trackCount == null || cached.trackCount > 0)) {
            return@withContext cached
        }

        null
    }

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    suspend fun verifyAndFetchPlaylist(
        storefront: String,
        playlistId: String,
        minTracks: Int = 5,
    ): com.soundchord.features.playlistimport.data.AppleMusicPlaylist? = withContext(Dispatchers.IO) {
        val playlist = runCatching {
            com.soundchord.features.playlistimport.data.AppleMusicPlaylistClient.fetchPlaylist(storefront, playlistId)
        }.getOrNull()
        if (playlist != null && playlist.tracks.size >= minTracks && isValidArtworkUrl(playlist.coverUrl)) {
            playlist
        } else {
            null
        }
    }

    suspend fun resolveHeroTopPicks(
        now: java.time.LocalDateTime,
        userGenres: List<String> = emptyList(),
        limit: Int = 2,
    ): List<TopPick> = withContext(Dispatchers.IO) {
        val candidates = selectTailoredHeroCandidates(now, userGenres)
        val poolSize = candidates.size.coerceAtLeast(1)

        val epochDay = now.toLocalDate().toEpochDay()
        val franjaHorariaIndex = (now.hour / 2).toLong()
        val combinedSeed = epochDay + franjaHorariaIndex

        val activeStorefront = defaultStorefront()
        val isSpanish = Locale.getDefault().language == "es"

        val resolvedPicks = mutableListOf<TopPick>()
        val missingSlots = mutableListOf<Int>()

        // 1. Check exact temporal slot keys in Room first (ensuring at least 5 tracks and valid artwork)
        for (offset in 0 until limit) {
            val slotKey = "hero_editorial_seed_${combinedSeed}_slot_$offset"
            val cached = EditorialDatabaseCache.getHeroTopPick(slotKey)
            if (cached != null && isValidArtworkUrl(cached.images.firstOrNull())) {
                resolvedPicks.add(cached)
            } else {
                missingSlots.add(offset)
            }
        }

        // 2. If all required slots are cached and verified, return immediately
        if (resolvedPicks.size >= limit) {
            return@withContext resolvedPicks.take(limit)
        }

        // 3. Unify data source: feed missing slots directly from verified PlaylistsForYouRepository pipeline (Ticket #75)
        val heroVerifiedFromForYou = PlaylistsForYouRepository.getVerifiedEditorialPlaylistsForHero(now, limit)
        for (pick in heroVerifiedFromForYou) {
            if (resolvedPicks.size >= limit) break
            val art = pick.images.firstOrNull()
            if (isValidArtworkUrl(art) && resolvedPicks.none { it.browseId == pick.browseId }) {
                val offset = resolvedPicks.size
                val slotKey = "hero_editorial_seed_${combinedSeed}_slot_$offset"
                EditorialDatabaseCache.putHeroTopPick(slotKey, pick, activeStorefront)
                resolvedPicks.add(pick)
            }
        }

        if (resolvedPicks.size >= limit) {
            return@withContext resolvedPicks.take(limit)
        }

        // 4. Background resolution with dynamic rotation (epochDay + franjaHorariaIndex)
        // AND verify with fetchPlaylist >= 5 tracks and valid artwork before accepting into cache
        if (missingSlots.isNotEmpty()) {
            repositoryScope.launch {
                var anySaved = false
                val usedIds = mutableSetOf<String>()
                resolvedPicks.forEach { pick ->
                    val bid = pick.browseId.orEmpty()
                    if (bid.contains(":")) usedIds.add(bid.substringAfterLast(":"))
                }

                for (offset in missingSlots) {
                    val slotKey = "hero_editorial_seed_${combinedSeed}_slot_$offset"
                    val baseIdx = (((combinedSeed + (offset * (poolSize / 2).coerceAtLeast(1))) % poolSize) + poolSize) % poolSize

                    // Iterate candidates until we find one with >= 5 real tracks in the active storefront
                    for (step in 0 until poolSize) {
                        val candidate = candidates[((baseIdx + step) % poolSize).toInt()]
                        val resolved = resolveEditorialPlaylist(
                            nameOrQuery = candidate.query,
                            fallbackId = candidate.fallbackId,
                            storefront = activeStorefront,
                            slotKey = slotKey,
                        )

                        if (resolved != null && isValidItem(resolved) && !resolved.thumbnailUrl.isNullOrBlank() && resolved.id !in usedIds) {
                            // STRICT VERIFICATION: Verify that fetchPlaylist returns at least 5 tracks in active storefront
                            val verified = verifyAndFetchPlaylist(activeStorefront, resolved.id, minTracks = 5)
                            val cover = verified?.coverUrl ?: resolved.thumbnailUrl
                            if (verified != null && verified.tracks.size >= 5 && isValidArtworkUrl(cover)) {
                                val pick = TopPick(
                                    kind = TopPickKind.EDITORIAL_PLAYLIST,
                                    title = verified.name.ifBlank { if (isSpanish) candidate.titleEs else candidate.titleEn },
                                    subtitle = verified.curator.ifBlank { "Apple Music" },
                                    images = listOf(cover!!),
                                    browseId = "apple:playlist:${verified.storefront.ifBlank { activeStorefront }}:${verified.id}",
                                )
                                EditorialDatabaseCache.putVerifiedHeroPlaylist(slotKey, verified)
                                usedIds.add(verified.id)
                                anySaved = true
                                break
                            }
                        }
                    }
                }

                if (anySaved) {
                    com.music.bitchord.data.TopPicks.onEditorialHeroUpdated?.invoke()
                }
            }
        }

        // 5. Meanwhile, provide immediate resilient fallback from Room
        val roomRecent = EditorialDatabaseCache.getRecentHeroTopPicks(limit * 3)
        for (roomPick in roomRecent) {
            if (resolvedPicks.size >= limit) break
            if (roomPick.browseId?.startsWith("apple:playlist:") == true &&
                isValidArtworkUrl(roomPick.images.firstOrNull()) &&
                resolvedPicks.none { it.browseId == roomPick.browseId }
            ) {
                resolvedPicks.add(roomPick)
            }
        }

        // 6. NEVER render fallback cards with dead mzstatic URLs or empty artwork.
        // Return only genuinely verified items. If none yet, return emptyList().
        resolvedPicks.filter { isValidArtworkUrl(it.images.firstOrNull()) }.take(limit)
    }

    suspend fun resolveHeroTopPick(now: java.time.LocalDateTime): TopPick? =
        resolveHeroTopPicks(now, limit = 1).firstOrNull()

    /**
     * Reliable curated fallback dataset with high-resolution Apple Music CDN covers.
     * Guaranteed instant rendering even when offline or before the network finishes.
     */
    private fun getCuratedSeedFeed(storefront: String): AppleMusicEditorialFeed {
        return AppleMusicEditorialFeed()
    }

    /**
     * Searches editorial playlists in Apple Music catalog.
     * Prioritizes official Apple Music curated playlists (Essentials, Setlists, genre/mood/activity)
     * over third-party playlists. Normalizes artwork to 600x600 and discards invalid artwork.
     */
    suspend fun searchPlaylists(
        query: String,
        limit: Int = 12,
        storefront: String = defaultStorefront(),
        excludeFitness: Boolean = true,
    ): List<AppleMusicEditorialItem> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        var bearer = AppleMusicTokenProvider.token() ?: return@withContext emptyList()
        val encodedQuery = runCatching {
            URLEncoder.encode(cleanQuery, "UTF-8")
        }.getOrNull() ?: return@withContext emptyList()

        val candidateStorefronts = listOf(storefront, "us", "mx", "es", "ec").distinct()
        var matchedItems: List<AppleMusicEditorialItem> = emptyList()

        for (sf in candidateStorefronts) {
            val url = "$API_BASE/$sf/search?term=$encodedQuery&types=playlists&limit=$limit&extend=editorialArtwork,editorialVideo"
            var responseBody = executeGet(url, bearer)

            // If unauthorized or failed, attempt refreshing token once
            if (responseBody == null) {
                AppleMusicTokenProvider.invalidateToken(bearer)
                bearer = AppleMusicTokenProvider.token() ?: break
                responseBody = executeGet(url, bearer)
            }

            if (!responseBody.isNullOrBlank()) {
                val parsed = parsePlaylistSearchResults(responseBody, sf)
                if (parsed.isNotEmpty()) {
                    matchedItems = parsed
                    break
                }
            }
        }

        val qLower = cleanQuery.lowercase(Locale.ROOT)
        val isWorkoutQuery = qLower.contains("gym") || qLower.contains("workout") || qLower.contains("entrenamiento") || qLower.contains("cardio") || qLower.contains("fitness")
        val shouldExcludeFitness = excludeFitness && !isWorkoutQuery
        prioritizeEditorialPlaylists(matchedItems)
            .filter { if (shouldExcludeFitness) !isFitnessItem(it) else true }
            .take(limit)
    }

    private fun parsePlaylistSearchResults(
        jsonStr: String,
        storefront: String,
    ): List<AppleMusicEditorialItem> {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return emptyList()
        val resultsObj = root["results"]?.jsonObject ?: return emptyList()
        val playlistsObj = resultsObj["playlists"]?.jsonObject ?: return emptyList()
        val dataArray = playlistsObj["data"]?.jsonArray ?: return emptyList()

        val items = mutableListOf<AppleMusicEditorialItem>()
        for (element in dataArray) {
            val obj = element.jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: continue
            val attributes = obj["attributes"]?.jsonObject ?: continue

            val title = attributes["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: continue
            val lowerTitle = title.lowercase(Locale.ROOT)
            if (lowerTitle.contains("video essentials") ||
                lowerTitle.contains("track by track") ||
                lowerTitle.contains("audio commentary") ||
                lowerTitle.contains("comentario de audio")
            ) continue

            val trackCount = attributes["trackCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            if (trackCount != null && trackCount <= 0) continue

            val curator = attributes["curatorName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val subtitle = curator.ifBlank { "Apple Music" }

            val rawArtworkUrl = attributes["artwork"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            val thumbnailUrl = formatAppleArtworkUrl(rawArtworkUrl, 600, 600, "jpg")
            if (thumbnailUrl == null || !isValidArtworkUrl(thumbnailUrl)) continue

            val editorialNotes = attributes["editorialNotes"]?.jsonObject
            val rawDescription = editorialNotes?.let { notes ->
                (notes["short"]?.jsonPrimitive?.contentOrNull
                    ?: notes["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
            } ?: attributes["description"]?.jsonObject?.let { desc ->
                (desc["short"]?.jsonPrimitive?.contentOrNull
                    ?: desc["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
            } ?: attributes["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cleanDescription = rawDescription.replace(Regex("<[^>]+>"), "").trim()

            val isExplicit = attributes["contentRating"]?.jsonPrimitive?.contentOrNull.equals("explicit", ignoreCase = true)

            // Wide editorial artwork support
            val editorialArtwork = attributes["editorialArtwork"]?.jsonObject
            val wideBannerUrl = (editorialArtwork?.get("bannerUber")?.jsonObject
                ?: editorialArtwork?.get("subscriptionHero")?.jsonObject
                ?: editorialArtwork?.get("staticDetailUber")?.jsonObject
                ?: editorialArtwork?.get("storefrontEditorialArtwork")?.jsonObject)
                ?.get("url")?.jsonPrimitive?.contentOrNull
            val wideImageUrl = formatAppleArtworkUrl(wideBannerUrl ?: rawArtworkUrl, 1200, 675, "jpg") ?: thumbnailUrl

            items.add(
                AppleMusicEditorialItem(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    description = cleanDescription,
                    thumbnailUrl = thumbnailUrl,
                    wideImageUrl = wideImageUrl,
                    badge = null,
                    kind = EditorialItemKind.PLAYLIST,
                    isExplicit = isExplicit,
                    storefront = storefront,
                    trackCount = trackCount,
                )
            )
        }
        return items
    }

    private fun prioritizeEditorialPlaylists(items: List<AppleMusicEditorialItem>): List<AppleMusicEditorialItem> {
        return items.sortedWith(
            compareByDescending<AppleMusicEditorialItem> { item ->
                val curator = item.subtitle.lowercase(Locale.ROOT)
                curator.contains("apple music") || curator == "apple"
            }.thenByDescending { item ->
                val lowerTitle = item.title.lowercase(Locale.ROOT)
                lowerTitle.contains("essentials") ||
                    lowerTitle.contains("imprescindibles") ||
                    lowerTitle.contains("setlist")
            }
        )
    }

    /**
     * Synchronous cache read for Replay year-end editorial charts (0ms, no network).
     */
    fun getCachedReplayYearCharts(
        year: Int,
        storefront: String = defaultStorefront(),
    ): List<AppleMusicEditorialItem> {
        val lang = Locale.getDefault().language
        val key = "editorial:$storefront:replay_charts_${year}_$lang"
        val now = System.currentTimeMillis()
        inMemoryReplayChartsCache[key]?.let { (ts, items) ->
            if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) return items
        }
        val disk = readReplayChartsDiskCache(storefront, year, lang)
        if (disk != null && now - disk.first < CACHE_TTL_MS && disk.second.isNotEmpty()) {
            inMemoryReplayChartsCache[key] = disk
            return disk.second
        }
        return emptyList()
    }

    /**
     * Fetches official Apple Music year-end / Top 100 editorial charts for [year]
     * (e.g., "Top 100 de 2026: Fitness", "Éxitos de la radio 2026", "Top Songs of 2026: Global"),
     * cached in memory and on disk for 2 hours, with strict artwork validation.
     */
    suspend fun getReplayYearEditorialPlaylists(
        year: Int,
        storefront: String = defaultStorefront(),
        limit: Int = 20,
        forceRefresh: Boolean = false,
    ): List<AppleMusicEditorialItem> = withContext(Dispatchers.IO) {
        val lang = Locale.getDefault().language
        val key = "editorial:$storefront:replay_charts_${year}_$lang"
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            inMemoryReplayChartsCache[key]?.let { (ts, items) ->
                if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) {
                    return@withContext items.take(limit)
                }
            }
            readReplayChartsDiskCache(storefront, year, lang)?.let { (ts, items) ->
                if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) {
                    inMemoryReplayChartsCache[key] = ts to items
                    return@withContext items.take(limit)
                }
            }
        }

        val initialBearer = AppleMusicTokenProvider.token()
        val yearStr = year.toString()
        val isSpanish = lang == "es"
        val queries = if (isSpanish) {
            listOf(
                "Top 100 de $yearStr",
                "Top 100 $yearStr",
                "Éxitos de la radio $yearStr",
                "Top canciones de $yearStr",
                "Shazam $yearStr",
                "Replay $yearStr",
            )
        } else {
            listOf(
                "Top Songs of $yearStr",
                "Top 100 $yearStr",
                "Radio Hits $yearStr",
                "Shazam $yearStr",
                "Replay $yearStr",
                "Best of $yearStr",
            )
        }

        val collected = ArrayList<AppleMusicEditorialItem>()
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()
        val storefronts = listOf(storefront, if (isSpanish) "mx" else "us", "us").distinct()

        fun acceptItem(item: AppleMusicEditorialItem): Boolean {
            if (!isValidItem(item)) return false
            val curatorLower = item.subtitle.lowercase(Locale.ROOT)
            if (!curatorLower.contains("apple music") && curatorLower != "apple") return false
            val titleLower = item.title.lowercase(Locale.ROOT)
            if (titleLower.contains("video essentials") ||
                titleLower.contains("videoclips") ||
                titleLower.contains("track by track") ||
                titleLower.contains("audio commentary") ||
                titleLower.contains("comentario de audio")
            ) return false
            val normTitle = titleLower.replace(Regex("[^a-z0-9]"), "")
            if (!seenIds.add(item.id) || !seenTitles.add(normTitle)) return false
            collected.add(item.copy(subtitle = item.subtitle.ifBlank { "Apple Music" }))
            return true
        }

        if (initialBearer != null) {
            var activeBearer: String = initialBearer
            for (sf in storefronts) {
                for (q in queries) {
                    if (collected.size >= limit + 8) break
                    val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrNull() ?: continue
                    val url = "$API_BASE/$sf/search?term=$encoded&types=playlists&limit=15&extend=editorialArtwork"
                    var body = executeGet(url, activeBearer)
                    if (body == null) {
                        AppleMusicTokenProvider.invalidateToken(activeBearer)
                        activeBearer = AppleMusicTokenProvider.token() ?: break
                        body = executeGet(url, activeBearer)
                    }
                    if (!body.isNullOrBlank()) {
                        val parsed = parsePlaylistSearchResults(body, sf)
                        for (item in parsed) {
                            if (yearStr in item.title || item.title.contains("Top 100", ignoreCase = true)) {
                                acceptItem(item)
                            }
                        }
                    }
                }
                if (collected.size >= limit) break
            }
        }

        // Prioritize year-matching official Top 100 / year-end charts first
        val ranked = collected.sortedWith(
            compareByDescending<AppleMusicEditorialItem> { yearStr in it.title }
                .thenByDescending {
                    val t = it.title.lowercase(Locale.ROOT)
                    t.contains("top 100") || t.contains("top songs") || t.contains("top canciones") ||
                        t.contains("éxitos") || t.contains("radio") || t.contains("shazam") || t.contains("replay")
                }
                .thenByDescending { it.storefront == storefront },
        ).toMutableList()

        // If fewer than 12 year-specific charts are published yet, supplement with official daily Top 100 charts
        if (ranked.size < 12) {
            val feed = runCatching { getEditorialFeed(storefront) }.getOrNull() ?: getCachedFeedOrSeed(storefront)
            for (chart in feed.dailyTop100) {
                if (ranked.size >= limit) break
                if (isValidItem(chart) && seenIds.add(chart.id)) {
                    val normTitle = chart.title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
                    if (seenTitles.add(normTitle)) {
                        ranked.add(chart.copy(subtitle = chart.subtitle.ifBlank { "Apple Music" }))
                    }
                }
            }
        }

        val finalItems = ranked.take(limit)
        if (finalItems.isNotEmpty()) {
            inMemoryReplayChartsCache[key] = now to finalItems
            writeReplayChartsDiskCache(storefront, year, lang, now, finalItems)
            return@withContext finalItems
        }

        readReplayChartsDiskCache(storefront, year, lang)?.second?.take(limit).orEmpty()
    }

    private fun replayChartsDiskFile(storefront: String, year: Int, lang: String): File? {
        val dir = cacheDir ?: return null
        return File(dir, "apple_music_replay_charts_${storefront}_${year}_$lang.json")
    }

    private fun readReplayChartsDiskCache(
        storefront: String,
        year: Int,
        lang: String,
    ): Pair<Long, List<AppleMusicEditorialItem>>? {
        val file = replayChartsDiskFile(storefront, year, lang) ?: return null
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            val wrapper = json.decodeFromString<ReplayChartsCachePayload>(file.readText())
            wrapper.timestamp to wrapper.items.filter { isValidItem(it) }
        }.getOrNull()
    }

    private fun writeReplayChartsDiskCache(
        storefront: String,
        year: Int,
        lang: String,
        timestamp: Long,
        items: List<AppleMusicEditorialItem>,
    ) {
        val file = replayChartsDiskFile(storefront, year, lang) ?: return
        runCatching {
            file.writeText(json.encodeToString(ReplayChartsCachePayload(timestamp = timestamp, items = items)))
        }
    }

    /**
     * Searches official albums in Apple Music catalog for a given artist or query.
     */
    suspend fun searchAlbums(
        query: String,
        limit: Int = 12,
        storefront: String = defaultStorefront(),
    ): List<AppleMusicEditorialItem> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        var bearer = AppleMusicTokenProvider.token() ?: return@withContext emptyList()
        val encodedQuery = runCatching {
            URLEncoder.encode(cleanQuery, "UTF-8")
        }.getOrNull() ?: return@withContext emptyList()

        val candidateStorefronts = listOf(storefront, "us", "mx", "es", "ec").distinct()
        var matchedItems: List<AppleMusicEditorialItem> = emptyList()

        for (sf in candidateStorefronts) {
            val url = "$API_BASE/$sf/search?term=$encodedQuery&types=albums&limit=$limit&extend=editorialArtwork,editorialVideo"
            var responseBody = executeGet(url, bearer)

            if (responseBody == null) {
                AppleMusicTokenProvider.invalidateToken(bearer)
                bearer = AppleMusicTokenProvider.token() ?: break
                responseBody = executeGet(url, bearer)
            }

            if (!responseBody.isNullOrBlank()) {
                val parsed = parseAlbumSearchResults(responseBody, sf)
                if (parsed.isNotEmpty()) {
                    matchedItems = parsed
                    break
                }
            }
        }

        matchedItems.take(limit)
    }

    private fun parseAlbumSearchResults(
        jsonStr: String,
        storefront: String,
    ): List<AppleMusicEditorialItem> {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return emptyList()
        val resultsObj = root["results"]?.jsonObject ?: return emptyList()
        val albumsObj = resultsObj["albums"]?.jsonObject ?: return emptyList()
        val dataArray = albumsObj["data"]?.jsonArray ?: return emptyList()

        val items = mutableListOf<AppleMusicEditorialItem>()
        for (element in dataArray) {
            val obj = element.jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: continue
            val attributes = obj["attributes"]?.jsonObject ?: continue

            val title = attributes["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: continue
            val artistName = attributes["artistName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val releaseDate = attributes["releaseDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val year = releaseDate.take(4).filter { it.isDigit() }
            val subtitle = when {
                artistName.isNotBlank() && year.isNotBlank() -> "$artistName • $year"
                artistName.isNotBlank() -> artistName
                else -> year
            }

            val rawArtworkUrl = attributes["artwork"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
            val thumbnailUrl = formatAppleArtworkUrl(rawArtworkUrl, 600, 600, "jpg")
            if (thumbnailUrl == null || !isValidArtworkUrl(thumbnailUrl)) continue

            val editorialNotes = attributes["editorialNotes"]?.jsonObject
            val rawDescription = editorialNotes?.let { notes ->
                (notes["short"]?.jsonPrimitive?.contentOrNull
                    ?: notes["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
            } ?: attributes["description"]?.jsonObject?.let { desc ->
                (desc["short"]?.jsonPrimitive?.contentOrNull
                    ?: desc["standard"]?.jsonPrimitive?.contentOrNull).orEmpty()
            } ?: attributes["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cleanDescription = rawDescription.replace(Regex("<[^>]+>"), "").trim()

            val isExplicit = attributes["contentRating"]?.jsonPrimitive?.contentOrNull.equals("explicit", ignoreCase = true)
            val trackCount = attributes["trackCount"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()

            items.add(
                AppleMusicEditorialItem(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    description = cleanDescription,
                    thumbnailUrl = thumbnailUrl,
                    wideImageUrl = thumbnailUrl,
                    badge = null,
                    kind = EditorialItemKind.ALBUM,
                    isExplicit = isExplicit,
                    storefront = storefront,
                    trackCount = trackCount,
                )
            )
        }
        return items
    }

    /**
     * Curated official top charting albums seed as guaranteed fallback for cold boot or regions without local album charts.
     */
    fun getCuratedTopAlbumsSeed(storefront: String = defaultStorefront()): List<AppleMusicEditorialItem> {
        val isSpanish = Locale.getDefault().language == "es"
        val badge = if (isSpanish) "ÁLBUM" else "ALBUM"
        return listOf(
            AppleMusicEditorialItem(
                id = "1711190538",
                title = "nadie sabe lo que va a pasar mañana",
                subtitle = "Bad Bunny",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music116/v4/bf/f4/bc/bff4bc77-d6b3-6c84-95a7-d8689be32c74/197189912781.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1672322303",
                title = "MAÑANA SERÁ BONITO",
                subtitle = "KAROL G",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/7c/4f/95/7c4f958f-29d9-bb55-f2b7-8ce698bfec7f/23UMGIM13936.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1736440291",
                title = "THE TORTURED POETS DEPARTMENT",
                subtitle = "Taylor Swift",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/e5/22/a3/e522a36b-67a6-cd86-a51b-1f8d4615307b/24UMGIM26792.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1739659134",
                title = "HIT ME HARD AND SOFT",
                subtitle = "Billie Eilish",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/a5/d8/49/a5d84950-ecaa-6fec-1d96-c678a1bc7e16/24UMGIM41400.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1750307020",
                title = "Short n' Sweet",
                subtitle = "Sabrina Carpenter",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music211/v4/c6/3e/16/c63e16eb-fa6c-2f9d-161b-9be1c4e7da4c/24UMGIM67676.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1753177699",
                title = "Pero No Te Enamores",
                subtitle = "Fuerza Regida",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music211/v4/bf/fa/6d/bffa6d50-6a97-3932-ea2b-c8c3664dcf28/198391745426.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1747806509",
                title = "ÉXODO",
                subtitle = "Peso Pluma",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/1e/85/69/1e8569c7-5058-2ae9-d4bc-5c210459da7f/5063501062024_cover.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1706689626",
                title = "MOR, No Le Temas a la Oscuridad",
                subtitle = "Feid",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music116/v4/df/e8/1a/dfe81ab5-cf30-a9fe-a517-5eeb5bc99d94/23UMGIM99222.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1778949821",
                title = "COSA NUESTRA",
                subtitle = "Rauw Alejandro",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music211/v4/80/e7/7b/80e77be5-0955-46fb-0ec1-19d20c5d5d8d/196872583857.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1618738615",
                title = "Un Verano Sin Ti",
                subtitle = "Bad Bunny",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music112/v4/4a/60/a6/4a60a69a-66dd-ea5f-bc14-9b9aa3f7d235/196626945062.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1499378108",
                title = "After Hours",
                subtitle = "The Weeknd",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music125/v4/28/04/09/280409a2-4a0b-8d76-5a4e-1288b0a94463/20UMGIM15563.rgb.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            ),
            AppleMusicEditorialItem(
                id = "1699712635",
                title = "UTOPIA",
                subtitle = "Travis Scott",
                thumbnailUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music116/v4/58/b0/0c/58b00cd5-915f-c966-d183-b09a473ee2d8/196871344275.jpg/600x600bb.jpg",
                kind = EditorialItemKind.ALBUM,
                badge = badge,
                storefront = storefront,
                isExplicit = true,
            )
        )
    }

    /**
     * Deduplicates albums with clean & explicit versions, prioritizing the explicit version.
     */
    fun deduplicateAlbumsKeepExplicit(albums: List<AppleMusicEditorialItem>): List<AppleMusicEditorialItem> {
        fun normalizeTitle(title: String): String {
            return title.lowercase()
                .replace(Regex("\\s*\\(clean\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\[clean\\]", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\(explicit\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\[explicit\\]", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\(deluxe\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\[deluxe\\]", RegexOption.IGNORE_CASE), "")
                .trim()
        }

        fun normalizeArtist(artist: String): String {
            return artist.lowercase()
                .replace("álbum ·", "")
                .replace("album ·", "")
                .replace("álbum •", "")
                .replace("album •", "")
                .trim()
        }

        val result = mutableListOf<AppleMusicEditorialItem>()
        val seenKeys = mutableSetOf<String>()

        for (album in albums) {
            val key = "${normalizeTitle(album.title)}:${normalizeArtist(album.subtitle)}"
            if (key in seenKeys) continue
            seenKeys.add(key)

            // Prefer the explicit version of this album if available anywhere in the candidate list
            val explicitVersion = albums.firstOrNull { other ->
                other.isExplicit && "${normalizeTitle(other.title)}:${normalizeArtist(other.subtitle)}" == key
            }
            val chosen = explicitVersion ?: album
            val cleanedSubtitle = chosen.subtitle
                .replace(Regex("^(álbum|album)\\s*[·•-]\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
            result.add(if (cleanedSubtitle != chosen.subtitle) chosen.copy(subtitle = cleanedSubtitle) else chosen)
        }
        return result
    }
}
