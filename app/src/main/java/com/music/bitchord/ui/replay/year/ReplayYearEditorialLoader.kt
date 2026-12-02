package com.music.bitchord.ui.replay.year

import android.content.Context
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.soundchord.features.editorial.data.AppleMusicEditorialItem
import com.soundchord.features.editorial.data.AppleMusicEditorialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ReplayYearEditorialContent(
    val appleCharts: List<ShelfItem> = emptyList(),
    val ytMusicPlaylists: List<ShelfItem> = emptyList(),
)

@Serializable
private data class CachedYtmPlaylistItem(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
)

@Serializable
private data class CachedYtmReplayPayload(
    val timestamp: Long = System.currentTimeMillis(),
    val items: List<CachedYtmPlaylistItem> = emptyList(),
)

/**
 * Loads and caches the two editorial year-end playlist shelves for [ReplayYearDetailScreen]:
 * 1. Apple Music Charts ("Top canciones de 2026" / "Top Songs of 2026")
 * 2. Official YouTube Music Recap year-end playlists ("Listas de YouTube Music" / "YouTube Music Playlists")
 *
 * Strategy for YouTube Music:
 * - Layer 1 (when signed in): directly queries YouTube Music's own Recap page (`FEmusic_listening_review`)
 *   and extracts the official "Listas de YouTube Music" / "Playlists from YouTube Music" shelf.
 * - Layer 2 (signed out or supplement up to 20): queries InnerTube's `FEATURED_PLAYLISTS` filter
 *   for the exact official year-end Recap genre series ("Los hits de 2026", "Éxitos de Reggaetón 2026",
 *   "Éxitos de Música Mexicana 2026", "Éxitos Latinos del 2026", "Éxitos de Pop 2026", etc.),
 *   strictly requiring official YouTube Music ownership AND the exact target year (`2026`) in the title.
 */
object ReplayYearEditorialLoader {

    private const val CACHE_TTL_MS = 2L * 60 * 60 * 1000L // 2 hours
    private const val MAX_ITEMS = 20
    private const val YTM_CACHE_VERSION = "v4"

    /** InnerTube search filter protobuf for official YouTube Music Featured Playlists. */
    private const val FEATURED_PLAYLISTS_PARAMS = "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ="

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val ytmMemoryCache = ConcurrentHashMap<String, Pair<Long, List<ShelfItem>>>()
    private val ytmQueryGate = Semaphore(4)

    private val yearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")
    private val decadeRegex = Regex("'?\\b(60|70|80|90|00|10)s\\b", RegexOption.IGNORE_CASE)

    private val junkTerms = listOf(
        "karaoke",
        "sing king",
        "instrumental",
        "8d audio",
        "sped up",
        "slowed",
        "lyrics",
        "letra",
        "nightcore",
        "bass boosted",
        "tribute",
        "cover version",
        "piano cover",
        "music box",
        "lullaby",
    )

    /** Seasonal, awards or unrelated regional charts that should not dilute the official Recap year-end series. */
    private val excludedSeriesTerms = listOf(
        "grammy",
        "nominees",
        "nominados",
        "awards",
        "premios",
        "billboard",
        "coachella",
        "lollapalooza",
        "festival",
        "soundtrack",
        "verano",
        "summer",
        "navidad",
        "christmas",
        "holiday",
        "house music",
        "música house",
        "musica house",
        "naija",
        "punjabi",
        "telugu",
        "tamil",
        "bhojpuri",
        "malayalam",
        "kannada",
        "marathi",
        "bengali",
        "gujarati",
        "haryanvi",
        "tollywood",
        "kollywood",
        "bollywood",
        "afrogospel",
        "gospel",
        "opm",
        "mandopop",
        "cantopop",
        "j-pop",
        "c-pop",
        "sertanejo",
        "pagode",
        "forró",
        "forro",
        "funk",
    )

    fun getCached(context: Context, year: Int): ReplayYearEditorialContent {
        AppleMusicEditorialRepository.init(context)
        val storefront = AppleMusicEditorialRepository.defaultStorefront()
        val apple = AppleMusicEditorialRepository
            .getCachedReplayYearCharts(year, storefront)
            .filter { AppleMusicEditorialRepository.isStrictYearEndAppleChart(it, year) }
            .mapNotNull { it.toShelfItem(storefront) }
            .take(MAX_ITEMS)

        val lang = Locale.getDefault().language
        val ytm = getCachedYtmPlaylists(context, year, lang)
        return ReplayYearEditorialContent(
            appleCharts = apple,
            ytMusicPlaylists = ytm,
        )
    }

    suspend fun load(context: Context, year: Int): ReplayYearEditorialContent = coroutineScope {
        AppleMusicEditorialRepository.init(context)
        val storefront = AppleMusicEditorialRepository.defaultStorefront()
        val lang = Locale.getDefault().language

        val appleDeferred = async(Dispatchers.IO) {
            runCatching {
                AppleMusicEditorialRepository
                    .getReplayYearEditorialPlaylists(year = year, storefront = storefront, limit = MAX_ITEMS)
                    .filter { AppleMusicEditorialRepository.isStrictYearEndAppleChart(it, year) }
                    .mapNotNull { it.toShelfItem(storefront) }
                    .take(MAX_ITEMS)
            }.getOrElse { emptyList() }
        }

        val ytmDeferred = async(Dispatchers.IO) {
            runCatching {
                loadOfficialYtmRecapPlaylists(context, year, lang)
            }.getOrElse { emptyList() }
        }

        ReplayYearEditorialContent(
            appleCharts = appleDeferred.await(),
            ytMusicPlaylists = ytmDeferred.await(),
        )
    }

    private fun AppleMusicEditorialItem.toShelfItem(defaultStorefront: String): ShelfItem? {
        val art = thumbnailUrl?.takeIf { AppleMusicEditorialRepository.isValidArtworkUrl(it) } ?: return null
        if (id.isBlank() || title.isBlank()) return null
        val sf = storefront.ifBlank { defaultStorefront }
        return ShelfItem(
            title = title,
            subtitle = subtitle.ifBlank { "Apple Music" },
            thumbnailUrl = art,
            videoId = null,
            browseId = "apple:playlist:$sf:$id",
        )
    }

    private fun getCachedYtmPlaylists(context: Context, year: Int, lang: String): List<ShelfItem> {
        val key = "ytm_official_replay_${YTM_CACHE_VERSION}_${lang}_$year"
        val now = System.currentTimeMillis()
        ytmMemoryCache[key]?.let { (ts, items) ->
            if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) return items
        }
        val disk = readYtmDiskCache(context, year, lang)
        if (disk != null && now - disk.first < CACHE_TTL_MS && disk.second.isNotEmpty()) {
            ytmMemoryCache[key] = disk
            return disk.second
        }
        return emptyList()
    }

    private suspend fun loadOfficialYtmRecapPlaylists(
        context: Context,
        year: Int,
        lang: String,
    ): List<ShelfItem> = withContext(Dispatchers.IO) {
        val key = "ytm_official_replay_${YTM_CACHE_VERSION}_${lang}_$year"
        val now = System.currentTimeMillis()

        ytmMemoryCache[key]?.let { (ts, items) ->
            if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) return@withContext items
        }
        readYtmDiskCache(context, year, lang)?.let { (ts, items) ->
            if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) {
                ytmMemoryCache[key] = ts to items
                return@withContext items
            }
        }

        val yearStr = year.toString()
        val isSpanish = lang == "es"
        val orderedResults = ArrayList<ShelfItem>()
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()

        fun addIfValid(
            browseId: String?,
            title: String,
            subtitle: String,
            thumbnailUrl: String?,
            fromRecapEndpoint: Boolean,
        ): Boolean {
            if (browseId.isNullOrBlank()) return false
            val isOfficialId = browseId.startsWith("VLRDCLAK5uy_") || browseId.startsWith("RDCLAK5uy_")
            val isOfficialOwner = subtitle.contains("YouTube Music", ignoreCase = true)
            if (!isOfficialId && !isOfficialOwner) return false

            // Exclude personal user Recap mixes ("Especialmente para...", "Made for...")
            val subLower = subtitle.lowercase(Locale.ROOT)
            if (subLower.contains("especialmente para") || subLower.contains("made for")) return false

            val art = thumbnailUrl?.takeIf {
                it.startsWith("https://") && !it.contains("{") && !it.contains("}")
            } ?: return false

            val cleanTitle = title.trim()
            if (cleanTitle.isBlank() || isJunkPlaylist(cleanTitle, subtitle)) return false

            if (!fromRecapEndpoint) {
                // Strictly require the exact target year (e.g. 2026) and forbid other years / decades / unrelated series
                if (!matchesExactRecapYear(cleanTitle, yearStr)) return false
                if (isExcludedSeries(cleanTitle)) return false
            }

            val normTitle = cleanTitle.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
            if (!seenIds.add(browseId) || !seenTitles.add(normTitle)) return false

            orderedResults.add(
                ShelfItem(
                    title = cleanTitle,
                    subtitle = "YouTube Music",
                    thumbnailUrl = art,
                    videoId = null,
                    browseId = browseId,
                ),
            )
            return true
        }

        // Layer 1: Direct YouTube Music Recap page ("Listas de YouTube Music" shelf) when signed in
        if (!Innertube.cookie.isNullOrBlank()) {
            val recapShelves = runCatching {
                InnertubeParser.parseHome(Innertube.browse("FEmusic_listening_review"))
            }.getOrNull().orEmpty()

            // Prefer the dedicated "Listas de YouTube Music" / "YouTube Music" playlists shelf first
            val prioritizedShelves = recapShelves.sortedByDescending { shelf ->
                val t = shelf.title.lowercase(Locale.ROOT)
                when {
                    t.contains("youtube music") -> 3
                    t.contains("hits") || t.contains("éxitos") || t.contains("exitos") || t.contains("listas") || t.contains("playlists") -> 2
                    else -> 1
                }
            }
            for (shelf in prioritizedShelves) {
                for (item in shelf.items) {
                    if (item.videoId != null) continue
                    val titleLower = item.title.lowercase(Locale.ROOT)
                    if (titleLower.contains("recap") && !titleLower.contains("hits") && !titleLower.contains("éxitos")) {
                        continue
                    }
                    addIfValid(
                        browseId = item.browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        fromRecapEndpoint = true,
                    )
                }
            }
        }

        // Layer 2: Exact official YouTube Music 2026 Recap genre-hits series via FEATURED_PLAYLISTS search
        if (orderedResults.size < MAX_ITEMS) {
            val officialQueries = if (isSpanish) {
                listOf(
                    "Los hits de $yearStr",
                    "Éxitos de Música Mexicana $yearStr",
                    "Éxitos de Reggaetón $yearStr",
                    "Éxitos Latinos del $yearStr",
                    "Éxitos de Música Tropical $yearStr",
                    "Éxitos Alternativos Latinos $yearStr",
                    "Éxitos de K-Pop $yearStr",
                    "Éxitos de Dance y Electrónica $yearStr",
                    "Éxitos Alternativos $yearStr",
                    "Éxitos Indie $yearStr",
                    "Éxitos de Pop $yearStr",
                    "Éxitos de Urbano $yearStr",
                    "Éxitos de Hip-Hop $yearStr",
                    "Éxitos de Rock $yearStr",
                    "Éxitos de R&B $yearStr",
                    "Éxitos de Country $yearStr",
                )
            } else {
                listOf(
                    "The Hits of $yearStr",
                    "Pop Hits $yearStr",
                    "Hip-Hop Hits $yearStr",
                    "Reggaeton Hits $yearStr",
                    "Latin Hits $yearStr",
                    "Música Mexicana Hits $yearStr",
                    "Tropical Music Hits $yearStr",
                    "Latin Alternative & Indie Hits $yearStr",
                    "K-Pop Hits $yearStr",
                    "Dance & Electronic Hits $yearStr",
                    "Alternative Hits $yearStr",
                    "Indie Hits $yearStr",
                    "Urbano Hits $yearStr",
                    "Rock Hits $yearStr",
                    "R&B Hits $yearStr",
                    "Country Hits $yearStr",
                )
            }

            // Run targeted queries concurrently (bounded by Semaphore(4)), keeping exact official order
            val queryBuckets = coroutineScope {
                officialQueries.mapIndexed { orderIndex, query ->
                    async(Dispatchers.IO) {
                        ytmQueryGate.withPermit {
                            val response = runCatching {
                                Innertube.search(query, params = FEATURED_PLAYLISTS_PARAMS, anonymous = true)
                            }.getOrNull() ?: return@withPermit orderIndex to emptyList<SearchResult.Browse>()
                            val rows = runCatching {
                                InnertubeParser.parseSearchPage(response, includeVideos = false).rows
                            }.getOrNull().orEmpty().filterIsInstance<SearchResult.Browse>()
                            orderIndex to rows
                        }
                    }
                }.awaitAll()
            }.sortedBy { it.first }

            // First take the top exact match per query to preserve the clean curated variety in official order
            for ((_, rows) in queryBuckets) {
                if (orderedResults.size >= MAX_ITEMS) break
                val match = rows.firstOrNull { row ->
                    row.item.type == BrowseType.PLAYLIST &&
                        isOfficialCandidate(row.item.browseId, row.item.title, row.item.subtitle, row.item.thumbnailUrl, yearStr)
                }
                if (match != null) {
                    addIfValid(
                        browseId = match.item.browseId,
                        title = match.item.title,
                        subtitle = match.item.subtitle,
                        thumbnailUrl = match.item.thumbnailUrl,
                        fromRecapEndpoint = false,
                    )
                }
            }

            // Second sweep over remaining exact 2026 official matches across those buckets up to MAX_ITEMS
            if (orderedResults.size < MAX_ITEMS) {
                for ((_, rows) in queryBuckets) {
                    for (row in rows) {
                        if (orderedResults.size >= MAX_ITEMS) break
                        if (row.item.type != BrowseType.PLAYLIST) continue
                        addIfValid(
                            browseId = row.item.browseId,
                            title = row.item.title,
                            subtitle = row.item.subtitle,
                            thumbnailUrl = row.item.thumbnailUrl,
                            fromRecapEndpoint = false,
                        )
                    }
                }
            }
        }

        val finalItems = orderedResults.take(MAX_ITEMS)
        if (finalItems.isNotEmpty()) {
            ytmMemoryCache[key] = now to finalItems
            writeYtmDiskCache(context, year, lang, now, finalItems)
            return@withContext finalItems
        }

        readYtmDiskCache(context, year, lang)?.second.orEmpty()
    }

    private fun isOfficialCandidate(
        browseId: String?,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        yearStr: String,
    ): Boolean {
        if (browseId.isNullOrBlank()) return false
        val isOfficialId = browseId.startsWith("VLRDCLAK5uy_") || browseId.startsWith("RDCLAK5uy_")
        val isOfficialOwner = subtitle.contains("YouTube Music", ignoreCase = true)
        if (!isOfficialId && !isOfficialOwner) return false
        if (thumbnailUrl.isNullOrBlank() || !thumbnailUrl.startsWith("https://")) return false
        if (isJunkPlaylist(title, subtitle) || isExcludedSeries(title)) return false
        return matchesExactRecapYear(title, yearStr)
    }

    /**
     * Requires the playlist title to belong to the official YouTube Music year-end Recap
     * hits series (e.g., "Los hits de 2026", "Éxitos de Reggaetón 2026", "Pop Hits 2026"):
     * - explicitly names [yearStr] and NO other year/decade
     * - includes "hits" or "éxitos"/"exitos" (filters out generic "Urbano 2026", "2026 Grammy Nominees", etc.)
     */
    private fun matchesExactRecapYear(title: String, yearStr: String): Boolean {
        if (decadeRegex.containsMatchIn(title)) return false
        val yearsFound = yearRegex.findAll(title).map { it.value }.toList()
        if (yearsFound.isEmpty() || !yearsFound.all { it == yearStr }) return false
        val tLower = title.lowercase(Locale.ROOT)
        return tLower.contains("hits") || tLower.contains("éxitos") || tLower.contains("exitos")
    }

    private fun isExcludedSeries(title: String): Boolean {
        val tLower = title.lowercase(Locale.ROOT)
        return excludedSeriesTerms.any { term -> tLower.contains(term) }
    }

    private fun isJunkPlaylist(title: String, subtitle: String): Boolean {
        val tLower = title.lowercase(Locale.ROOT)
        val sLower = subtitle.lowercase(Locale.ROOT)
        if (junkTerms.any { it in tLower || it in sLower }) return true
        val words = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 1 && !Regex("\\d{4}").containsMatchIn(title)) return true
        return false
    }

    private fun ytmCacheFile(context: Context, year: Int, lang: String): File =
        File(context.applicationContext.cacheDir, "ytm_official_replay_${YTM_CACHE_VERSION}_${lang}_$year.json")

    private fun readYtmDiskCache(context: Context, year: Int, lang: String): Pair<Long, List<ShelfItem>>? {
        val file = ytmCacheFile(context, year, lang)
        if (!file.exists() || !file.canRead()) return null
        val yearStr = year.toString()
        return runCatching {
            val payload = json.decodeFromString<CachedYtmReplayPayload>(file.readText())
            val items = payload.items.mapNotNull { entry ->
                val isOfficial = entry.browseId.startsWith("VLRDCLAK5uy_") ||
                    entry.browseId.startsWith("RDCLAK5uy_") ||
                    entry.subtitle.equals("YouTube Music", ignoreCase = true)
                if (!isOfficial || !entry.thumbnailUrl.startsWith("https://")) return@mapNotNull null
                val years = yearRegex.findAll(entry.title).map { it.value }.toList()
                if (years.any { it != yearStr } || decadeRegex.containsMatchIn(entry.title)) return@mapNotNull null
                ShelfItem(
                    title = entry.title,
                    subtitle = "YouTube Music",
                    thumbnailUrl = entry.thumbnailUrl,
                    videoId = null,
                    browseId = entry.browseId,
                )
            }
            payload.timestamp to items
        }.getOrNull()
    }

    private fun writeYtmDiskCache(
        context: Context,
        year: Int,
        lang: String,
        timestamp: Long,
        items: List<ShelfItem>,
    ) {
        val file = ytmCacheFile(context, year, lang)
        runCatching {
            val payload = CachedYtmReplayPayload(
                timestamp = timestamp,
                items = items.mapNotNull { item ->
                    val id = item.browseId ?: return@mapNotNull null
                    val art = item.thumbnailUrl ?: return@mapNotNull null
                    CachedYtmPlaylistItem(
                        browseId = id,
                        title = item.title,
                        subtitle = "YouTube Music",
                        thumbnailUrl = art,
                    )
                },
            )
            file.writeText(json.encodeToString(payload))
        }
    }
}
