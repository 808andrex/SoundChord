package com.soundchord.features.editorial.data

import android.content.Context
import android.telephony.TelephonyManager
import com.soundchord.features.R
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.canvas.AppleMusicTokenProvider
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.soundchord.features.playlists.data.PlaylistsForYouRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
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
import java.text.Normalizer
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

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
    @Volatile
    private var inMemoryCache: AppleMusicEditorialFeed? = null
    @Volatile
    private var inMemoryLocaleKey: String? = null
    @Volatile
    private var inMemoryTimestamp: Long = 0L
    private var inMemoryHomeDiscoveryCache: AppleMusicHomeDiscoveryFeed? = null
    private var inMemoryHomeDiscoveryTimestamp: Long = 0L
    private val inMemoryReplayChartsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<AppleMusicEditorialItem>>>()
    private var appContext: Context? = null
    private val apiSemaphore = Semaphore(4)
    private val editorialFetchMutex = Mutex()
    private val replayChartsFetchMutex = Mutex()
    private val networkCountryMutex = Mutex()

    @Volatile
    private var networkDetectedCountry: String? = null
    @Volatile
    private var networkCountryCheckedAt: Long = 0L
    private const val NETWORK_COUNTRY_TTL_MS = 60_000L // 1 minute so VPN toggles reflect promptly

    private val ipGeoClient by lazy {
        Http.client.newBuilder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .callTimeout(2500, TimeUnit.MILLISECONDS)
            .build()
    }

    private val _editorialFeedFlow = MutableStateFlow(AppleMusicEditorialFeed())
    val editorialFeedFlow: StateFlow<AppleMusicEditorialFeed> = _editorialFeedFlow.asStateFlow()

    private val _replayYearChartsFlow = MutableStateFlow<Map<Int, List<AppleMusicEditorialItem>>>(emptyMap())
    val replayYearChartsFlow: StateFlow<Map<Int, List<AppleMusicEditorialItem>>> = _replayYearChartsFlow.asStateFlow()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (cacheDir == null) {
            cacheDir = context.applicationContext.cacheDir
        }
        AlbumRelatedDatabaseCache.init(context)
        EditorialDatabaseCache.init(context)
        ExploreDatabaseCache.init(context)
        // Hydrate in-memory & StateFlow synchronously from persistent SWR cache on startup
        if (!_editorialFeedFlow.value.hasAnyValidContent()) {
            val hydrated = getCachedFeedOrSeed()
            if (hydrated.hasAnyValidContent()) {
                _editorialFeedFlow.value = hydrated
            }
        }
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

    private fun stripAccentsLower(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .trim()

    private fun normalizedTop100Key(title: String): String =
        stripAccentsLower(title)
            .replace("le top 100:", "top 100:")
            .replace("top 100 :", "top 100:")
            .replace("top 100 -", "top 100:")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isOfficialTop100Title(title: String, curator: String? = null): Boolean {
        val t = title.trim()
        val startsWithTop100 = t.startsWith("Top 100:", ignoreCase = true) ||
            t.startsWith("Le top 100:", ignoreCase = true) ||
            t.startsWith("Top 100 :", ignoreCase = true)
        if (!startsWithTop100) return false
        if (Regex("\\b(19\\d\\d|20[0-2][0-9])\\b").containsMatchIn(t)) return false
        if (curator != null && !curator.equals("Apple Music", ignoreCase = true)) {
            return false
        }
        return true
    }

    /** Clears the cached network/IP country so the next refresh/network check probes fresh IP geolocation. */
    fun invalidateNetworkCountry() {
        networkDetectedCountry = null
        networkCountryCheckedAt = 0L
    }

    /** Records a live network/IP country ISO code (strictly from real IP geolocation, never editorial storefront). */
    fun updateNetworkCountry(countryIso: String?) {
        val clean = countryIso?.trim()?.lowercase(Locale.ROOT)
        if (!clean.isNullOrBlank() && clean.length == 2 && clean.all(Char::isLetter)) {
            networkDetectedCountry = clean
            networkCountryCheckedAt = System.currentTimeMillis()
        }
    }

    /**
     * Detects the live IP/VPN country code over the active network connection (2s timeout)
     * without ever confusing it with Apple Music's default "us" editorial storefront:
     * 1. `https://api.country.is/` -> JSON `{"country":"EC"|"MX"|"US"}` (fast, VPN-accurate).
     * 2. `https://ipapi.co/country/` -> plain 2-letter ISO text fallback.
     * 3. Fresh anonymous YouTube Music `INNERTUBE_CONTEXT_GL` / `GL` (`Innertube.probeNetworkCountry()`).
     */
    suspend fun detectNetworkCountryFromIp(force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && networkDetectedCountry != null && (now - networkCountryCheckedAt) < NETWORK_COUNTRY_TTL_MS) {
            return@withContext networkDetectedCountry
        }
        networkCountryMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (!force && networkDetectedCountry != null && (lockedNow - networkCountryCheckedAt) < NETWORK_COUNTRY_TTL_MS) {
                return@withLock networkDetectedCountry
            }

            fun parseIso2(raw: String?): String? {
                val clean = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
                return clean.takeIf { it.length == 2 && it.all(Char::isLetter) }
            }

            // Probe 1: api.country.is (2s timeout, returns {"ip":"...","country":"XX"})
            val fromCountryIs = runCatching {
                val req = Request.Builder()
                    .url("https://api.country.is/")
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                ipGeoClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body.string()
                    val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    parseIso2(obj?.get("country")?.jsonPrimitive?.contentOrNull)
                }
            }.getOrNull()

            // Probe 2: ipapi.co/country/ (2s timeout, plain ISO-2 text)
            val fromIpApi = fromCountryIs ?: runCatching {
                val req = Request.Builder()
                    .url("https://ipapi.co/country/")
                    .header("User-Agent", USER_AGENT)
                    .build()
                ipGeoClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    parseIso2(resp.body.string())
                }
            }.getOrNull()

            // Probe 3: Fresh anonymous Innertube INNERTUBE_CONTEXT_GL / GL (no session cookie / no stale cache)
            val fromInnertube = fromIpApi ?: runCatching {
                parseIso2(Innertube.probeNetworkCountry())
            }.getOrNull()

            if (fromInnertube != null) {
                networkDetectedCountry = fromInnertube
                networkCountryCheckedAt = System.currentTimeMillis()
                fromInnertube
            } else {
                if (force) {
                    // Offline or failed during explicit refresh/network change: fall back to real device country
                    networkDetectedCountry = null
                    networkCountryCheckedAt = 0L
                }
                networkDetectedCountry
            }
        }
    }

    /**
     * Refreshes the active IP/VPN country and ensures `Top 100 diario` places
     * `[Top 100: Global, Top 100: <ActiveCountry>]` at indices 0–1, fetching the active
     * country's Top 100 from Apple Music if missing, and persisting to `ExploreDatabaseCache`.
     */
    suspend fun syncNetworkCountryAndTop100(forceProbe: Boolean = true) = withContext(Dispatchers.IO) {
        detectNetworkCountryFromIp(force = forceProbe)
        val activeCountry = resolveUserCountryCode()
        editorialFetchMutex.withLock {
            val epochDay = getDailyEpochDay()
            val localeKey = ExploreDatabaseCache.localeKey(activeCountry)
            val current = _editorialFeedFlow.value.takeIf { it.hasAnyValidContent() }
                ?: getCachedFeedOrSeed(activeCountry)
            if (!current.hasAnyValidContent()) return@withLock

            val hasGlobal = current.dailyTop100.any { isGlobalTop100Item(it) }
            val hasCountry = current.dailyTop100.any { isCountryTop100Item(it, activeCountry) }
            val extra = if (!hasGlobal || !hasCountry) {
                val bearer = AppleMusicTokenProvider.token()
                if (bearer != null) {
                    runCatching {
                        fetchTargetedTop100Items(
                            userCountryCode = activeCountry,
                            activeStorefront = activeCountry,
                            bearer = bearer,
                            includeGlobal = !hasGlobal,
                            includeUserCountry = !hasCountry,
                        )
                    }.getOrDefault(emptyList())
                } else emptyList()
            } else emptyList()

            val reordered = prioritizeDailyTop100(
                items = extra + current.dailyTop100,
                countryIso = activeCountry,
            ).take(35)

            if (reordered != current.dailyTop100 || inMemoryLocaleKey != localeKey) {
                val updated = current.copy(dailyTop100 = reordered)
                inMemoryCache = updated
                inMemoryLocaleKey = localeKey
                inMemoryTimestamp = updated.timestamp
                _editorialFeedFlow.value = updated
                ExploreDatabaseCache.putFeed(localeKey, updated)
                writeDiskCache(updated, activeCountry, epochDay)
            }
        }
    }

    /**
     * Resolves the user's real ISO-2 country code (lowercase, e.g. "ec", "mx", "us"):
     * 1. Live IP/VPN country detected via [detectNetworkCountryFromIp] (prioritized when online).
     * 2. Real device country fallback when offline or before first IP probe:
     *    SIM (`simCountryIso`) -> mobile network (`networkCountryIso`) -> device IANA [TimeZone]
     *    (e.g. `America/Guayaquil` -> `ec`) -> [Locale.getDefault] country.
     * Never substitutes Apple Music's base editorial storefront `"us"` as the user's real country.
     */
    fun resolveUserCountryCode(): String {
        val fromNetwork = networkDetectedCountry?.takeIf { it.length == 2 && it.all(Char::isLetter) }
        if (!fromNetwork.isNullOrBlank()) return fromNetwork

        val telephonyCode = runCatching {
            val tm = appContext?.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val sim = tm?.simCountryIso?.trim()?.lowercase(Locale.ROOT)
            val network = tm?.networkCountryIso?.trim()?.lowercase(Locale.ROOT)
            listOf(sim, network).firstOrNull { !it.isNullOrBlank() && it.length == 2 && it.all(Char::isLetter) }
        }.getOrNull()
        if (!telephonyCode.isNullOrBlank()) return telephonyCode

        val tzCode = countryCodeFromTimeZone(TimeZone.getDefault().id)
        if (!tzCode.isNullOrBlank()) return tzCode

        val localeCountry = Locale.getDefault().country.trim().lowercase(Locale.ROOT)
        if (localeCountry.length == 2 && localeCountry.all(Char::isLetter)) return localeCountry

        return "us"
    }

    private fun countryCodeFromTimeZone(tzId: String?): String? {
        if (tzId.isNullOrBlank()) return null
        val id = tzId.trim()
        return when {
            id == "America/Guayaquil" || id == "Pacific/Galapagos" -> "ec"
            id == "America/Bogota" -> "co"
            id == "America/Lima" -> "pe"
            id.startsWith("America/Argentina/") || id == "America/Buenos_Aires" || id == "America/Cordoba" -> "ar"
            id == "America/Santiago" || id == "Pacific/Easter" || id == "America/Punta_Arenas" -> "cl"
            id == "America/Mexico_City" || id == "America/Monterrey" || id == "America/Cancun" ||
                id == "America/Tijuana" || id == "America/Merida" || id == "America/Mazatlan" ||
                id == "America/Chihuahua" || id == "America/Hermosillo" || id == "America/Matamoros" ||
                id == "America/Ciudad_Juarez" -> "mx"
            id == "America/Caracas" -> "ve"
            id == "America/La_Paz" -> "bo"
            id == "America/Asuncion" -> "py"
            id == "America/Montevideo" -> "uy"
            id == "America/Panama" -> "pa"
            id == "America/Costa_Rica" -> "cr"
            id == "America/Guatemala" -> "gt"
            id == "America/El_Salvador" -> "sv"
            id == "America/Tegucigalpa" -> "hn"
            id == "America/Managua" -> "ni"
            id == "America/Santo_Domingo" -> "do"
            id == "America/Puerto_Rico" -> "pr"
            id == "America/Havana" -> "cu"
            id == "America/Sao_Paulo" || id == "America/Fortaleza" || id == "America/Recife" ||
                id == "America/Bahia" || id == "America/Belem" || id == "America/Manaus" ||
                id == "America/Cuiaba" || id == "America/Porto_Velho" -> "br"
            id == "Europe/Madrid" || id == "Atlantic/Canary" || id == "Africa/Ceuta" -> "es"
            id == "Europe/London" -> "gb"
            id == "Europe/Paris" -> "fr"
            id == "Europe/Berlin" -> "de"
            id == "Europe/Rome" -> "it"
            id == "Europe/Lisbon" || id == "Atlantic/Madeira" || id == "Atlantic/Azores" -> "pt"
            id == "Europe/Amsterdam" -> "nl"
            id == "Europe/Stockholm" -> "se"
            id == "Europe/Oslo" -> "no"
            id == "Europe/Zurich" -> "ch"
            id == "Europe/Vienna" -> "at"
            id == "Europe/Dublin" -> "ie"
            id == "Asia/Tokyo" -> "jp"
            id == "Asia/Seoul" -> "kr"
            id == "Asia/Kolkata" || id == "Asia/Calcutta" -> "in"
            id == "Africa/Johannesburg" -> "za"
            id.startsWith("Australia/") -> "au"
            id == "Pacific/Auckland" -> "nz"
            id == "America/Toronto" || id == "America/Vancouver" || id == "America/Edmonton" ||
                id == "America/Winnipeg" || id == "America/Halifax" || id == "America/Montreal" -> "ca"
            id == "America/New_York" || id == "America/Chicago" || id == "America/Denver" ||
                id == "America/Los_Angeles" || id == "America/Phoenix" || id == "America/Anchorage" ||
                id == "Pacific/Honolulu" || id.startsWith("US/") -> "us"
            else -> null
        }
    }

    private fun countryNameCandidates(countryIso: String): Set<String> {
        val code = countryIso.trim().ifBlank { "us" }.uppercase(Locale.ROOT)
        val locale = Locale("", code)
        val raw = mutableSetOf<String>()
        listOf(
            locale.getDisplayCountry(Locale.getDefault()),
            locale.getDisplayCountry(Locale.ENGLISH),
            locale.getDisplayCountry(Locale("es")),
        ).forEach { name ->
            val clean = stripAccentsLower(name)
            if (clean.isNotBlank() && clean != code.lowercase(Locale.ROOT)) {
                raw.add(clean)
            }
        }
        val extraAliases = when (code) {
            "US" -> listOf("usa", "u.s.", "u.s.a.", "united states", "estados unidos", "ee. uu.", "eeuu")
            "GB" -> listOf("uk", "u.k.", "united kingdom", "reino unido", "great britain")
            "MX" -> listOf("mexico", "mejico")
            "ES" -> listOf("spain", "espana")
            "EC" -> listOf("ecuador")
            "CO" -> listOf("colombia")
            "AR" -> listOf("argentina")
            "PE" -> listOf("peru")
            "CL" -> listOf("chile")
            "BR" -> listOf("brazil", "brasil")
            "VE" -> listOf("venezuela")
            "BO" -> listOf("bolivia")
            "PY" -> listOf("paraguay")
            "UY" -> listOf("uruguay")
            "PA" -> listOf("panama")
            "KR" -> listOf("south korea", "korea", "corea del sur", "republic of korea")
            "JP" -> listOf("japan", "japon")
            "DE" -> listOf("germany", "alemania")
            "FR" -> listOf("france", "francia")
            "IT" -> listOf("italy", "italia")
            "CA" -> listOf("canada")
            "DO" -> listOf("dominican republic", "republica dominicana")
            "PR" -> listOf("puerto rico")
            "CR" -> listOf("costa rica")
            else -> emptyList()
        }
        raw.addAll(extraAliases.map(::stripAccentsLower))
        return raw.filter { it.length >= 2 }.toSet()
    }

    private fun isGlobalTop100Item(item: AppleMusicEditorialItem): Boolean {
        val region = normalizedTop100Key(item.title)
            .substringAfter(":", normalizedTop100Key(item.title))
            .trim()
        return region == "global" || region.startsWith("global ")
    }

    private fun isCountryTop100Item(item: AppleMusicEditorialItem, countryIso: String): Boolean {
        val region = normalizedTop100Key(item.title)
            .substringAfter(":", normalizedTop100Key(item.title))
            .trim()
        if (region.isBlank() || region == "global") return false
        return countryNameCandidates(countryIso).any { candidate ->
            region == candidate ||
                region.startsWith("$candidate ") ||
                region.endsWith(" $candidate")
        }
    }

    /**
     * Dynamically orders "Top 100 diario" with exact priority:
     * 1. Index 0: Always "Top 100: Global".
     * 2. Index 1: Always the user's real detected country Top 100 (e.g. "Top 100: Ecuador" for EC,
     *    "Top 100: Mexico" when connected to a Mexico VPN, "Top 100: USA" only when IP/country is US).
     * 3. Index 2+: All remaining countries without duplicates.
     */
    fun prioritizeDailyTop100(
        items: List<AppleMusicEditorialItem>,
        countryIso: String = resolveUserCountryCode(),
    ): List<AppleMusicEditorialItem> {
        if (items.isEmpty()) return emptyList()
        val userCountry = countryIso.trim().lowercase(Locale.ROOT)
            .takeIf { it.length == 2 && it.all(Char::isLetter) }
            ?: resolveUserCountryCode()

        val deduplicated = items
            .filter { isValidItem(it) }
            .distinctBy { it.id.lowercase(Locale.ROOT) }
            .distinctBy { normalizedTop100Key(it.title) }

        val globalItems = mutableListOf<AppleMusicEditorialItem>()
        val userCountryItems = mutableListOf<AppleMusicEditorialItem>()
        val otherItems = mutableListOf<AppleMusicEditorialItem>()

        for (item in deduplicated) {
            when {
                isGlobalTop100Item(item) -> globalItems.add(item)
                isCountryTop100Item(item, userCountry) -> userCountryItems.add(item)
                else -> otherItems.add(item)
            }
        }
        val sortedUserCountry = userCountryItems.sortedByDescending {
            it.storefront.equals(userCountry, ignoreCase = true)
        }
        return (globalItems + sortedUserCountry + otherItems)
            .distinctBy { normalizedTop100Key(it.title) }
    }

    /**
     * Targeted fetch for "Top 100: Global" and the user's real country Top 100
     * (e.g. "Top 100: Ecuador" from storefront `ec`, "Top 100: Mexico" from storefront `mx`),
     * guaranteeing both exist even when the base editorial feed comes from storefront `us`.
     *
     * Strategy:
     * 1. Query Apple Music's canonical `/v1/catalog/{country}/charts?types=playlists` endpoint
     *    directly for [userCountryCode] (and `us` for Global if needed) — every regional storefront
     *    publishes its own official `Top 100: <Country>` directly in playlist charts.
     * 2. Fall back to targeted playlist search (`Top 100: <Country>` / `Top 100: Global`) if
     *    either chart was not already returned by Step 1.
     */
    private suspend fun fetchTargetedTop100Items(
        userCountryCode: String,
        activeStorefront: String,
        bearer: String,
        includeGlobal: Boolean = true,
        includeUserCountry: Boolean = true,
    ): List<AppleMusicEditorialItem> = coroutineScope {
        val countryLower = userCountryCode.trim().lowercase(Locale.ROOT)
            .takeIf { it.length == 2 && it.all(Char::isLetter) } ?: "us"
        val results = mutableListOf<AppleMusicEditorialItem>()

        // 1. Direct Apple Music playlist charts for the user's real country storefront (and US for Global)
        val chartStorefronts = buildList {
            if (includeUserCountry) add(countryLower)
            if (includeGlobal && countryLower != "us") add("us")
        }.distinct()

        val fromCharts = chartStorefronts.map { sf ->
            async {
                val url = "$API_BASE/$sf/charts?types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
                val body = executeGet(url, bearer) ?: return@async emptyList()
                val rootObj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                val dataArr = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonArray
                    ?.firstOrNull()?.jsonObject?.get("data")?.jsonArray ?: JsonArray(emptyList())
                dataArr.mapNotNull { elem ->
                    val curatorName = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull?.trim()
                    if (curatorName == null || !curatorName.equals("Apple Music", ignoreCase = true)) {
                        return@mapNotNull null
                    }
                    val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                    if (parsed != null && isOfficialTop100Title(parsed.title, curatorName) && isValidItem(parsed)) {
                        parsed
                    } else {
                        null
                    }
                }
            }
        }.awaitAll().flatten()
        results.addAll(fromCharts)

        val stillNeedsGlobal = includeGlobal && results.none { isGlobalTop100Item(it) }
        val stillNeedsCountry = includeUserCountry && results.none { isCountryTop100Item(it, countryLower) }
        if (!stillNeedsGlobal && !stillNeedsCountry) {
            return@coroutineScope results.toList()
        }

        // 2. Targeted search fallback for any chart not returned by the regional charts endpoint
        val codeUpper = countryLower.uppercase(Locale.ROOT)
        val userLocale = Locale("", codeUpper)
        val targetedTerms = buildList {
            if (stillNeedsGlobal) add("Top 100: Global")
            if (stillNeedsCountry) {
                userLocale.getDisplayCountry(Locale.ENGLISH).takeIf { it.isNotBlank() }?.let { add("Top 100: $it") }
                userLocale.getDisplayCountry(Locale("es")).takeIf { it.isNotBlank() }?.let { add("Top 100: $it") }
                userLocale.getDisplayCountry(Locale.getDefault()).takeIf { it.isNotBlank() }?.let { add("Top 100: $it") }
            }
        }.distinct()

        val sfTargets = listOf(countryLower, activeStorefront.lowercase(Locale.ROOT), "us")
            .filter { it.length == 2 }
            .distinct()

        val fromSearch = targetedTerms.map { term ->
            async {
                val encoded = URLEncoder.encode(term, "UTF-8")
                for (sf in sfTargets) {
                    val url = "$API_BASE/$sf/search?term=$encoded&types=playlists&limit=15&extend=editorialArtwork,editorialVideo"
                    val body = executeGet(url, bearer) ?: continue
                    val rootObj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    val dataArr = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                        ?: JsonArray(emptyList())
                    val matches = dataArr.mapNotNull { elem ->
                        val curatorName = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull?.trim()
                        if (curatorName == null || !curatorName.equals("Apple Music", ignoreCase = true)) {
                            return@mapNotNull null
                        }
                        val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                        if (parsed != null && isOfficialTop100Title(parsed.title, curatorName) && isValidItem(parsed)) {
                            parsed
                        } else {
                            null
                        }
                    }
                    val hasDesired = matches.any { item ->
                        if (term.contains("Global", ignoreCase = true)) isGlobalTop100Item(item)
                        else isCountryTop100Item(item, countryLower)
                    }
                    if (hasDesired) return@async matches
                }
                emptyList()
            }
        }.awaitAll().flatten()
        results.addAll(fromSearch)
        results.toList()
    }

    /**
     * Checks whether all primary Explore sections are already populated so SWR can skip
     * unnecessary network refreshes within the TTL window, while revalidating early if any
     * key shelf (Top 100 diario, Éxitos por ciudad, Para el camino, Éxitos por década, etc.)
     * is still empty.
     */
    private fun AppleMusicEditorialFeed.hasAllCoreExploreSections(): Boolean =
        heroItems.isNotEmpty() &&
            newSongs.isNotEmpty() &&
            updatedPlaylists.isNotEmpty() &&
            dailyTop100.isNotEmpty() &&
            cityCharts.isNotEmpty() &&
            decadeHits.isNotEmpty() &&
            roadTrip.isNotEmpty() &&
            djMixes.isNotEmpty() &&
            everyoneIsListening.isNotEmpty() &&
            momentSongs.isNotEmpty() &&
            trendingSongs.isNotEmpty() &&
            topSongs.isNotEmpty() &&
            topAlbums.isNotEmpty()

    /**
     * Merges a freshly fetched editorial feed with the last valid cached snapshot (SWR).
     * Guarantees no cached section is ever erased by an empty or failed remote query,
     * and protects large carousels from suddenly collapsing into abnormally short slivers
     * during transient network/rate-limit hiccups.
     */
    private fun AppleMusicEditorialFeed.mergeNonEmptyWith(
        previous: AppleMusicEditorialFeed,
        storefront: String = defaultStorefront(),
    ): AppleMusicEditorialFeed {
        fun mergeItems(
            incoming: List<AppleMusicEditorialItem>,
            cached: List<AppleMusicEditorialItem>,
            minHealthy: Int,
            maxSize: Int,
        ): List<AppleMusicEditorialItem> {
            val validIncoming = incoming.filter { isValidItem(it) }
            val validCached = cached.filter { isValidItem(it) }
            return when {
                validIncoming.isEmpty() -> validCached
                validIncoming.size >= minHealthy || validCached.size <= validIncoming.size -> validIncoming.take(maxSize)
                else -> (validIncoming + validCached).distinctBy { it.id.lowercase(Locale.ROOT) }.take(maxSize)
            }
        }

        fun mergeSongs(
            incoming: List<AppleMusicEditorialSong>,
            cached: List<AppleMusicEditorialSong>,
            minHealthy: Int,
            maxSize: Int,
        ): List<AppleMusicEditorialSong> {
            val validIncoming = incoming.filter { isValidSong(it) }
            val validCached = cached.filter { isValidSong(it) }
            return when {
                validIncoming.isEmpty() -> validCached
                validIncoming.size >= minHealthy || validCached.size <= validIncoming.size -> validIncoming.take(maxSize)
                else -> (validIncoming + validCached)
                    .distinctBy { "${it.title.lowercase(Locale.ROOT)}:${it.artist.lowercase(Locale.ROOT)}" }
                    .take(maxSize)
            }
        }

        val mergedTop100 = prioritizeDailyTop100(
            items = mergeItems(dailyTop100, previous.dailyTop100, minHealthy = 10, maxSize = 35) +
                previous.dailyTop100.filter { isValidItem(it) },
            countryIso = resolveUserCountryCode(),
        ).take(35)

        return AppleMusicEditorialFeed(
            heroItems = mergeItems(heroItems, previous.heroItems, minHealthy = 4, maxSize = 12),
            newSongs = mergeSongs(newSongs, previous.newSongs, minHealthy = 8, maxSize = 24),
            updatedPlaylists = mergeItems(updatedPlaylists, previous.updatedPlaylists, minHealthy = 6, maxSize = 12),
            dailyTop100 = mergedTop100,
            cityCharts = mergeItems(cityCharts, previous.cityCharts, minHealthy = 10, maxSize = 35),
            djMixes = mergeItems(djMixes, previous.djMixes, minHealthy = 6, maxSize = 15),
            comingSoon = mergeItems(comingSoon, previous.comingSoon, minHealthy = 4, maxSize = 12),
            trendingSongs = mergeSongs(trendingSongs, previous.trendingSongs, minHealthy = 8, maxSize = 20),
            momentSongs = mergeSongs(momentSongs, previous.momentSongs, minHealthy = 8, maxSize = 16),
            decadeHits = mergeItems(decadeHits, previous.decadeHits, minHealthy = 6, maxSize = 15),
            roadTrip = mergeItems(roadTrip, previous.roadTrip, minHealthy = 6, maxSize = 15),
            everyoneIsListening = mergeItems(everyoneIsListening, previous.everyoneIsListening, minHealthy = 6, maxSize = 20),
            topSongs = mergeSongs(topSongs, previous.topSongs, minHealthy = 12, maxSize = 50),
            topAlbums = mergeItems(topAlbums, previous.topAlbums, minHealthy = 8, maxSize = 30),
            topVideos = mergeItems(topVideos, previous.topVideos, minHealthy = 6, maxSize = 30),
            replayYearCharts = mergeItems(
                replayYearCharts.filter { replayYearRegex.containsMatchIn(it.title) },
                previous.replayYearCharts.filter { replayYearRegex.containsMatchIn(it.title) },
                minHealthy = 4,
                maxSize = 20,
            ),
            timestamp = timestamp,
        )
    }

    /**
     * Synchronous access to the active in-memory or persistent SQLite SWR cache keyed by
     * country-language (e.g. "EC-es"). Guaranteed instant (0ms) return so Explore renders
     * immediately on cold start with zero blank screens or scroll shrinkage.
     */
    fun getCachedFeedOrSeed(storefront: String = defaultStorefront()): AppleMusicEditorialFeed {
        val epochDay = getDailyEpochDay()
        val effectiveCountry = resolveUserCountryCode()
        val localeKey = ExploreDatabaseCache.localeKey(effectiveCountry)

        val memSeed = inMemoryCache?.takeIf { inMemoryLocaleKey == localeKey && it.hasAnyValidContent() }
        val dbSeed = memSeed
            ?: ExploreDatabaseCache.getFeed(localeKey)?.takeIf { it.hasAnyValidContent() }
            ?: ExploreDatabaseCache.getFeed(ExploreDatabaseCache.localeKey(storefront))?.takeIf { it.hasAnyValidContent() }
        val legacySeed = dbSeed
            ?: readDiskCache(effectiveCountry, epochDay)
            ?: readDiskCache(effectiveCountry, epochDay - 1)
            ?: readDiskCache(storefront, epochDay)
            ?: readDiskCache(storefront, epochDay - 1)
        var seed = legacySeed ?: AppleMusicEditorialFeed()

        if (!seed.hasAllCoreExploreSections()) {
            val roomMoment = if (seed.momentSongs.isEmpty()) {
                (0 until 16).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialSong("explore_moment_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialSong("explore_moment_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.momentSongs

            val roomTrending = if (seed.trendingSongs.isEmpty()) {
                (0 until 20).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialSong("explore_trending_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialSong("explore_trending_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.trendingSongs

            val roomDecade = if (seed.decadeHits.isEmpty()) {
                (0 until 15).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_decade_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_decade_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.decadeHits

            val roomRoadTrip = if (seed.roadTrip.isEmpty()) {
                (0 until 15).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_roadtrip_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_roadtrip_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.roadTrip

            val roomDjMixes = if (seed.djMixes.isEmpty()) {
                (0 until 15).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_djmixes_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_djmixes_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.djMixes

            val roomEveryone = if (seed.everyoneIsListening.isEmpty()) {
                (0 until 20).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_everyone_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_everyone_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.everyoneIsListening

            val roomTopSongs = if (seed.topSongs.isEmpty()) {
                (0 until 50).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialSong("explore_charts_top_song_${storefront}_${epochDay - 1}_$idx")
                }.ifEmpty { (roomMoment + roomTrending + seed.newSongs).take(50) }
            } else seed.topSongs

            val fallbackSeedAlbums = (
                seed.heroItems.filter { it.kind == EditorialItemKind.ALBUM } +
                    seed.comingSoon.filter { it.kind == EditorialItemKind.ALBUM } +
                    roomEveryone.filter { it.kind == EditorialItemKind.ALBUM }
                ).filter { isValidItem(it) }.distinctBy { it.id }.take(30)

            val roomTopAlbums = if (seed.topAlbums.isEmpty()) {
                (0 until 30).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_${storefront}_${epochDay - 1}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_us_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_album_us_${epochDay - 1}_$idx")
                }.ifEmpty { fallbackSeedAlbums }.ifEmpty { getCuratedTopAlbumsSeed(storefront) }
            } else seed.topAlbums

            val roomTopVideos = if (seed.topVideos.isEmpty()) {
                (0 until 30).mapNotNull { idx ->
                    EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${storefront}_${epochDay}_$idx")
                        ?: EditorialDatabaseCache.getEditorialItem("explore_charts_top_video_${storefront}_${epochDay - 1}_$idx")
                }
            } else seed.topVideos

            seed = seed.copy(
                momentSongs = roomMoment,
                trendingSongs = roomTrending,
                decadeHits = roomDecade,
                roadTrip = roomRoadTrip,
                djMixes = roomDjMixes,
                everyoneIsListening = roomEveryone,
                topSongs = roomTopSongs,
                topAlbums = roomTopAlbums,
                topVideos = roomTopVideos,
            )
        }

        if (seed.dailyTop100.isNotEmpty()) {
            seed = seed.copy(dailyTop100 = prioritizeDailyTop100(seed.dailyTop100, effectiveCountry))
        }

        if (seed.hasAnyValidContent()) {
            inMemoryCache = seed
            inMemoryLocaleKey = localeKey
            inMemoryTimestamp = seed.timestamp
            if (!_editorialFeedFlow.value.hasAnyValidContent()) {
                _editorialFeedFlow.value = seed
            }
        }
        return seed
    }

    /**
     * Stale-While-Revalidate (SWR) loader for the Explore editorial feed.
     * - Returns immediately if the cached locale snapshot is still fresh and complete.
     * - Otherwise revalidates silently in parallel via [fetchRemoteFeed], merges only valid
     *   non-empty sections over the cached snapshot, persists to SQLite keyed by country-language
     *   (e.g. "EC-es"), and emits to [editorialFeedFlow].
     * - Never overwrites valid cached shelves with empty lists or network errors.
     */
    suspend fun getEditorialFeed(
        storefront: String = defaultStorefront(),
        forceRefresh: Boolean = false,
    ): AppleMusicEditorialFeed = withContext(Dispatchers.IO) {
        // Hydrate immediately so observers paint cached content right away (0ms)
        val initialCached = getCachedFeedOrSeed(storefront)
        if (initialCached.hasAnyValidContent() && !_editorialFeedFlow.value.hasAnyValidContent()) {
            _editorialFeedFlow.value = initialCached
        }

        // Only probe IP geolocation on explicit refresh or if no network country has been detected yet
        if (forceRefresh || networkDetectedCountry == null) {
            detectNetworkCountryFromIp(force = forceRefresh)
        }
        val effectiveCountry = resolveUserCountryCode()
        val localeKey = ExploreDatabaseCache.localeKey(effectiveCountry)

        editorialFetchMutex.withLock {
            val now = System.currentTimeMillis()
            val epochDay = getDailyEpochDay()
            val cached = getCachedFeedOrSeed(effectiveCountry)

            if (!forceRefresh && cached.hasAllCoreExploreSections()) {
                val cachedEpochDay = java.time.Instant.ofEpochMilli(cached.timestamp)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                if (cachedEpochDay == epochDay && now - cached.timestamp < CACHE_TTL_MS) {
                    val hasGlobal = cached.dailyTop100.any { isGlobalTop100Item(it) }
                    val hasUserCountry = cached.dailyTop100.any { isCountryTop100Item(it, effectiveCountry) }
                    val finalCached = if (!hasGlobal || !hasUserCountry) {
                        val bearer = AppleMusicTokenProvider.token()
                        val targeted = if (bearer != null) {
                            runCatching {
                                fetchTargetedTop100Items(
                                    userCountryCode = effectiveCountry,
                                    activeStorefront = effectiveCountry,
                                    bearer = bearer,
                                    includeGlobal = !hasGlobal,
                                    includeUserCountry = !hasUserCountry,
                                )
                            }.getOrDefault(emptyList())
                        } else emptyList()
                        val updatedTop100 = prioritizeDailyTop100(
                            items = targeted + cached.dailyTop100,
                            countryIso = effectiveCountry,
                        ).take(35)
                        cached.copy(dailyTop100 = updatedTop100).also { updated ->
                            ExploreDatabaseCache.putFeed(localeKey, updated)
                            writeDiskCache(updated, effectiveCountry, epochDay)
                        }
                    } else {
                        val reordered = prioritizeDailyTop100(cached.dailyTop100, effectiveCountry).take(35)
                        if (reordered != cached.dailyTop100) {
                            cached.copy(dailyTop100 = reordered).also { updated ->
                                ExploreDatabaseCache.putFeed(localeKey, updated)
                                writeDiskCache(updated, effectiveCountry, epochDay)
                            }
                        } else {
                            cached
                        }
                    }
                    inMemoryCache = finalCached
                    inMemoryLocaleKey = localeKey
                    inMemoryTimestamp = finalCached.timestamp
                    _editorialFeedFlow.value = finalCached
                    return@withLock finalCached
                }
            }

            // Silent background revalidation with parallel remote queries
            val remoteFeed = runCatching { fetchRemoteFeed(effectiveCountry, epochDay) }.getOrNull()
            if (remoteFeed != null && remoteFeed.hasAnyValidContent()) {
                val merged = remoteFeed.mergeNonEmptyWith(cached, effectiveCountry).copy(timestamp = now)
                inMemoryCache = merged
                inMemoryLocaleKey = localeKey
                inMemoryTimestamp = now
                _editorialFeedFlow.value = merged
                ExploreDatabaseCache.putFeed(localeKey, merged)
                writeDiskCache(merged, effectiveCountry, epochDay)
                return@withLock merged
            }

            // Network failed or returned empty: preserve last valid cached snapshot untouched
            if (cached.hasAnyValidContent()) {
                _editorialFeedFlow.value = cached
                return@withLock cached
            }

            AppleMusicEditorialFeed()
        }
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

        // Extract initial albums, songs, music videos and playlists from core charts response (synchronous)
        val initialAlbums = mutableListOf<AppleMusicEditorialItem>()
        val albumsArray = results["albums"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in albumsArray) {
            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM)
                ?.let { if (isValidItem(it)) initialAlbums.add(it) }
        }

        val chartSongsRaw = mutableListOf<AppleMusicEditorialSong>()
        val songsArray = results["songs"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in songsArray) {
            parseEditorialSong(elem.jsonObject)?.let { chartSongsRaw.add(it) }
        }

        val chartVideosRaw = mutableListOf<AppleMusicEditorialItem>()
        val videosArray = results["music-videos"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in videosArray) {
            parseEditorialItem(
                elem.jsonObject,
                activeStorefront,
                defaultKind = EditorialItemKind.PLAYLIST,
                defaultBadge = if (isSpanish) "VÍDEO MUSICAL" else "MUSIC VIDEO",
            )?.let { if (isValidItem(it)) chartVideosRaw.add(it) }
        }

        val chartPlaylistList = mutableListOf<AppleMusicEditorialItem>()
        val playlistsArray = results["playlists"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
        for (elem in playlistsArray) {
            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                ?.let { chartPlaylistList.add(it) }
        }

        // Launch all independent editorial sections in parallel (bounded by apiSemaphore = Semaphore(4))
        val activeBearerSnapshot = bearer
        coroutineScope {
            val extraAlbumsDeferred = async {
                val extra = mutableListOf<AppleMusicEditorialItem>()
                if (initialAlbums.size < 20) {
                    val fallbackSfList = listOf("us", "mx", "es").filter { it != activeStorefront }
                    val waveResults = fallbackSfList.map { sf ->
                        async {
                            val albumsChartUrl = "$API_BASE/$sf/charts?types=albums&limit=50&extend=editorialArtwork"
                            val res = executeGet(albumsChartUrl, activeBearerSnapshot) ?: return@async emptyList()
                            val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                            val aArray = rootObj?.get("results")?.jsonObject?.get("albums")?.jsonArray?.firstOrNull()?.jsonObject
                                ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                            aArray.mapNotNull { elem ->
                                parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.ALBUM)
                                    ?.takeIf { isValidItem(it) }
                            }
                        }
                    }.awaitAll()
                    waveResults.forEach { extra.addAll(it) }
                }
                if (initialAlbums.size + extra.size < 15) {
                    val albumSearchUrl = "$API_BASE/$activeStorefront/search?term=Top+Albums&types=albums&limit=30&extend=editorialArtwork"
                    val res = executeGet(albumSearchUrl, activeBearerSnapshot)
                    if (res != null) {
                        val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                        val aArray = rootObj?.get("results")?.jsonObject?.get("albums")?.jsonObject?.get("data")?.jsonArray ?: JsonArray(emptyList())
                        for (elem in aArray) {
                            parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.ALBUM)
                                ?.let { if (isValidItem(it)) extra.add(it) }
                        }
                    }
                }
                extra.toList()
            }

            val newSongsDeferred = async {
                val nmdDeferred = async {
                    val nmdUrl = "$API_BASE/$activeStorefront/playlists/pl.2b0e6e332fdf4b7a91164da3162127b5?include=tracks"
                    val nmdJson = executeGet(nmdUrl, activeBearerSnapshot) ?: return@async emptyList()
                    val nmdRoot = runCatching { json.parseToJsonElement(nmdJson).jsonObject }.getOrNull()
                    val tracksArray = nmdRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                        ?: JsonArray(emptyList())
                    tracksArray.mapNotNull { parseEditorialSong(it.jsonObject) }
                }
                val dalePlayDeferred = async {
                    if (!isSpanish) return@async emptyList()
                    val dalePlayUrl = "$API_BASE/$activeStorefront/playlists/pl.075f88440e6c40e5b7222aa894458f33?include=tracks"
                    val dalePlayJson = executeGet(dalePlayUrl, activeBearerSnapshot) ?: return@async emptyList()
                    val dpRoot = runCatching { json.parseToJsonElement(dalePlayJson).jsonObject }.getOrNull()
                    val dpTracksArray = dpRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                        ?: JsonArray(emptyList())
                    dpTracksArray.mapNotNull { parseEditorialSong(it.jsonObject) }
                }
                val albumTracksDeferred = async {
                    val freshAlbumIds = initialAlbums.map { it.id }.filter { it.all { ch -> ch.isDigit() } }.take(5)
                    if (freshAlbumIds.isEmpty()) return@async emptyList()
                    val albumsUrl = "$API_BASE/$activeStorefront/albums?ids=${freshAlbumIds.joinToString(",")}&include=tracks"
                    val albumsJson = executeGet(albumsUrl, activeBearerSnapshot) ?: return@async emptyList()
                    val albRoot = runCatching { json.parseToJsonElement(albumsJson).jsonObject }.getOrNull()
                    val albData = albRoot?.get("data")?.jsonArray ?: JsonArray(emptyList())
                    buildList {
                        for (albObj in albData) {
                            val albTracks = albObj.jsonObject["relationships"]?.jsonObject?.get("tracks")?.jsonObject
                                ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                            for (trackElem in albTracks.take(3)) {
                                parseEditorialSong(trackElem.jsonObject)?.let(::add)
                            }
                        }
                    }
                }
                nmdDeferred.await() + dalePlayDeferred.await() + albumTracksDeferred.await()
            }

            val batchPlaylistsDeferred = async {
                val curatedPlaylistIds = listOf(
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
                val (batchJson, _) = executeGetWithRetry(batchUrl, activeBearerSnapshot)
                val map = linkedMapOf<String, AppleMusicEditorialItem>()
                if (batchJson != null) {
                    val batchRoot = runCatching { json.parseToJsonElement(batchJson).jsonObject }.getOrNull()
                    val dataArray = batchRoot?.get("data")?.jsonArray ?: JsonArray(emptyList())
                    for (elem in dataArray) {
                        parseEditorialItem(elem.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST)
                            ?.let { map[it.id] = it }
                    }
                }
                val keyEditorialQueries = listOf(
                    "R&B Now",
                    "Éxitos de hoy",
                    "New Music Daily",
                    "Today's Hits",
                    "Dale Play",
                    "A-List Pop",
                    "Viva Latino",
                )
                val resolvedTitles = map.values.map { it.title.lowercase(Locale.ROOT) }
                val missingQueries = keyEditorialQueries.filter { q ->
                    val qLower = q.lowercase(Locale.ROOT)
                    resolvedTitles.none { it.contains(qLower) || qLower.contains(it) }
                }
                val resolvedMissing = missingQueries.map { q ->
                    async { resolveEditorialPlaylist(q, storefront = activeStorefront) }
                }.awaitAll()
                resolvedMissing.forEach { resolved ->
                    if (resolved != null && isValidItem(resolved) && (resolved.trackCount == null || resolved.trackCount > 0)) {
                        map[resolved.id] = resolved
                    }
                }
                map.toMap()
            }

            val dynamicPlaylistsDeferred = async {
                val chartsPlDeferred = async {
                    val playlistChartsUrl = "$API_BASE/$activeStorefront/charts?types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
                    val playlistChartsJson = executeGet(playlistChartsUrl, activeBearerSnapshot) ?: return@async emptyList()
                    val plRoot = runCatching { json.parseToJsonElement(playlistChartsJson).jsonObject }.getOrNull()
                    val plArray = plRoot?.get("results")?.jsonObject?.get("playlists")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                    plArray.mapNotNull { parseEditorialItem(it.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST) }
                }
                val searchPlDeferred = async {
                    val searchTerm = if (isSpanish) "Exitos" else "Hits"
                    val searchPlaylistsUrl = "$API_BASE/$activeStorefront/search?term=$searchTerm&types=playlists&limit=15&extend=editorialArtwork,editorialVideo"
                    val searchJson = executeGet(searchPlaylistsUrl, activeBearerSnapshot) ?: return@async emptyList()
                    val sRoot = runCatching { json.parseToJsonElement(searchJson).jsonObject }.getOrNull()
                    val sArray = sRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                        ?: JsonArray(emptyList())
                    sArray.mapNotNull { parseEditorialItem(it.jsonObject, activeStorefront, defaultKind = EditorialItemKind.PLAYLIST) }
                }
                chartsPlDeferred.await() + searchPlDeferred.await()
            }

            val ytmHeroDeferred = async {
                val ytmList = mutableListOf<AppleMusicEditorialItem>()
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
                        ytmList.add(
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
                        if (ytmList.size >= 4) break
                    }
                }
                ytmList.toList()
            }

            val djMixesDeferred = async {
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
                val collected = mutableListOf<AppleMusicEditorialItem>()
                val djStorefronts = listOf(activeStorefront, "us", "gb").distinct()
                for (sf in djStorefronts) {
                    val wave = djSearchTerms.map { term ->
                        async {
                            val djMixUrl = "$API_BASE/$sf/search?term=$term&types=playlists&limit=15&extend=editorialArtwork,editorialVideo"
                            val djMixJson = executeGet(djMixUrl, activeBearerSnapshot) ?: return@async emptyList()
                            val djRoot = runCatching { json.parseToJsonElement(djMixJson).jsonObject }.getOrNull()
                            val djResults = djRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                                ?: JsonArray(emptyList())
                            djResults.mapNotNull { elem ->
                                parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = "EXCLUSIVE DJ MIX")
                                    ?.takeIf { isRealDjMix(it) }
                            }
                        }
                    }.awaitAll().flatten()
                    collected.addAll(wave)
                    if (collected.distinctBy { it.id }.size >= 25) break
                }
                collected.toList()
            }

            val dailyTop100Deferred = async {
                val collected = mutableListOf<AppleMusicEditorialItem>()
                val userCountryCode = resolveUserCountryCode()

                // Explicitly fetch "Top 100: Global" and the user's real country Top 100 first
                // so they are guaranteed present even when the base editorial storefront is "us".
                val targetedWave = fetchTargetedTop100Items(
                    userCountryCode = userCountryCode,
                    activeStorefront = activeStorefront,
                    bearer = activeBearerSnapshot,
                    includeGlobal = true,
                    includeUserCountry = true,
                )
                collected.addAll(targetedWave)

                val top100Storefronts = listOf(
                    userCountryCode, activeStorefront, "us", "mx", "es", "gb", "fr", "de", "jp", "co", "ar",
                    "ca", "au", "it", "kr", "br", "ec", "cl", "pe", "nl", "se", "no", "ch", "at", "za", "in", "nz", "ie", "pt",
                ).distinct()
                for (waveStorefronts in top100Storefronts.chunked(4)) {
                    val wave = waveStorefronts.map { sf ->
                        async {
                            val top100SearchUrl = "$API_BASE/$sf/search?term=Top+100%3A&types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
                            val top100Json = executeGet(top100SearchUrl, activeBearerSnapshot) ?: return@async emptyList()
                            val top100Root = runCatching { json.parseToJsonElement(top100Json).jsonObject }.getOrNull()
                            val top100Data = top100Root?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                                ?: JsonArray(emptyList())
                            top100Data.mapNotNull { elem ->
                                val curatorName = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull?.trim()
                                if (curatorName == null || !curatorName.equals("Apple Music", ignoreCase = true)) {
                                    return@mapNotNull null
                                }
                                val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                                if (parsed != null && isOfficialTop100(parsed.title, curatorName) && isValidItem(parsed)) {
                                    parsed
                                } else {
                                    null
                                }
                            }
                        }
                    }.awaitAll().flatten()
                    collected.addAll(wave)
                    if (collected.map { normalizeTop100Title(it.title) }.distinct().size >= 35) break
                }
                prioritizeDailyTop100(
                    items = collected.filter { isOfficialTop100(it.title, it.subtitle) && isValidItem(it) },
                    countryIso = userCountryCode,
                ).take(35)
            }

            val cityChartsDeferred = async {
                val collected = mutableListOf<AppleMusicEditorialItem>()
                val cityStorefronts = listOf(
                    activeStorefront, "us", "mx", "es", "gb", "fr", "de", "co", "it", "jp",
                    "ca", "au", "br", "ar", "kr", "nl", "za", "at", "ch", "ie",
                ).distinct()
                for (waveStorefronts in cityStorefronts.chunked(4)) {
                    val wave = waveStorefronts.map { sf ->
                        async {
                            val citySearchUrl = "$API_BASE/$sf/search?term=Top+25&types=playlists&limit=25&extend=editorialArtwork,editorialVideo"
                            val cityJson = executeGet(citySearchUrl, activeBearerSnapshot) ?: return@async emptyList()
                            val cityRoot = runCatching { json.parseToJsonElement(cityJson).jsonObject }.getOrNull()
                            val cityData = cityRoot?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                                ?: JsonArray(emptyList())
                            cityData.mapNotNull { elem ->
                                val parsed = parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST)
                                if (parsed != null && isOfficialCityChart(parsed.title) && isValidItem(parsed)) {
                                    parsed
                                } else {
                                    null
                                }
                            }
                        }
                    }.awaitAll().flatten()
                    collected.addAll(wave)
                    if (collected.distinctBy { it.id }.size >= 35) break
                }
                collected
                    .filter { isOfficialCityChart(it.title) && isValidItem(it) }
                    .distinctBy { it.id }
                    .take(35)
            }

            val comingSoonDeferred = async {
                val upcomingSearchTerms = if (isSpanish) {
                    listOf("Proximamente", "Coming+Soon", "Pre-Add", "Upcoming")
                } else {
                    listOf("Coming+Soon", "Pre-Add", "Upcoming")
                }
                val fromCharts = albumsArray.mapNotNull { elem ->
                    val rDate = elem.jsonObject["attributes"]?.jsonObject?.get("releaseDate")?.jsonPrimitive?.contentOrNull
                    if (isUpcomingRelease(rDate)) {
                        parseEditorialItem(
                            elem.jsonObject,
                            activeStorefront,
                            defaultKind = EditorialItemKind.ALBUM,
                            defaultBadge = if (isSpanish) "PRÓXIMAMENTE" else "COMING SOON",
                        )?.takeIf { isValidItem(it) }
                    } else null
                }
                val fromSearch = upcomingSearchTerms.map { term ->
                    async {
                        val csUrl = "$API_BASE/$activeStorefront/search?term=$term&types=albums&limit=25&extend=editorialArtwork,editorialVideo"
                        val csJson = executeGet(csUrl, activeBearerSnapshot) ?: return@async emptyList()
                        val csRoot = runCatching { json.parseToJsonElement(csJson).jsonObject }.getOrNull()
                        val csData = csRoot?.get("results")?.jsonObject?.get("albums")?.jsonObject?.get("data")?.jsonArray
                            ?: JsonArray(emptyList())
                        csData.mapNotNull { elem ->
                            val rDate = elem.jsonObject["attributes"]?.jsonObject?.get("releaseDate")?.jsonPrimitive?.contentOrNull
                            if (isUpcomingRelease(rDate)) {
                                parseEditorialItem(
                                    elem.jsonObject,
                                    activeStorefront,
                                    defaultKind = EditorialItemKind.ALBUM,
                                    defaultBadge = if (isSpanish) "PRÓXIMAMENTE" else "COMING SOON",
                                )?.takeIf { isValidItem(it) }
                            } else null
                        }
                    }
                }.awaitAll().flatten()
                (fromCharts + fromSearch).distinctBy { it.id }
            }

            val trendingSongsDeferred = async {
                val list = mutableListOf<AppleMusicEditorialSong>()
                val usTrendingChartsUrl = "$API_BASE/us/charts?types=songs&limit=20"
                val usTrendingJson = executeGet(usTrendingChartsUrl, activeBearerSnapshot)
                if (usTrendingJson != null) {
                    val tRoot = runCatching { json.parseToJsonElement(usTrendingJson).jsonObject }.getOrNull()
                    val tData = tRoot?.get("results")?.jsonObject?.get("songs")?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                    for (elem in tData) {
                        parseEditorialSong(elem.jsonObject)?.let { song ->
                            if (isValidSong(song)) list.add(song)
                        }
                    }
                }
                if (list.isEmpty()) {
                    val mostPlayedUrl = "$API_BASE/us/charts?types=songs&chart=most-played&limit=20"
                    val mpJson = executeGet(mostPlayedUrl, activeBearerSnapshot)
                    if (mpJson != null) {
                        val mpRoot = runCatching { json.parseToJsonElement(mpJson).jsonObject }.getOrNull()
                        val mpData = mpRoot?.get("results")?.jsonObject?.get("songs")?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("data")?.jsonArray ?: JsonArray(emptyList())
                        for (elem in mpData) {
                            parseEditorialSong(elem.jsonObject)?.let { song ->
                                if (isValidSong(song)) list.add(song)
                            }
                        }
                    }
                }
                if (list.isEmpty()) {
                    val thUrl = "$API_BASE/us/playlists/pl.f4d106fed2bd41149aaacabb233eb5eb?include=tracks"
                    val thJson = executeGet(thUrl, activeBearerSnapshot)
                    if (thJson != null) {
                        val thRoot = runCatching { json.parseToJsonElement(thJson).jsonObject }.getOrNull()
                        val thTracks = thRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                            ?: JsonArray(emptyList())
                        for (elem in thTracks.take(20)) {
                            parseEditorialSong(elem.jsonObject)?.let { song ->
                                if (isValidSong(song)) list.add(song)
                            }
                        }
                    }
                }
                list.toList()
            }

            val momentSongsRawDeferred = async {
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
                momentPlaylistIds.map { plId ->
                    async {
                        val plUrl = "$API_BASE/$activeStorefront/playlists/$plId?include=tracks"
                        val plJson = executeGet(plUrl, activeBearerSnapshot) ?: return@async emptyList()
                        val momentRoot = runCatching { json.parseToJsonElement(plJson).jsonObject }.getOrNull()
                        val tracksArr = momentRoot?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject?.get("data")?.jsonArray
                            ?: JsonArray(emptyList())
                        tracksArr.mapNotNull { parseEditorialSong(it.jsonObject) }
                    }
                }.awaitAll().flatten()
            }

            val decadeHitsDeferred = async {
                val decadeQueries = listOf("Hits+2000", "Hits+2010", "90s+Hits", "80s+Hits", "70s+Hits", "2000s+Hits", "2010s+Hits")
                val collected = mutableListOf<AppleMusicEditorialItem>()
                for (sf in candidateStorefronts) {
                    val wave = decadeQueries.map { query ->
                        async {
                            val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                            val res = executeGet(url, activeBearerSnapshot) ?: return@async emptyList()
                            val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                            val data = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                                ?: JsonArray(emptyList())
                            data.mapNotNull { elem ->
                                val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull
                                if (curator == null || !curator.contains("Apple Music", ignoreCase = true)) return@mapNotNull null
                                val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                                val hasDecade = listOf("80", "90", "2000", "2010", "70", "decade", "década").any { title.contains(it, ignoreCase = true) }
                                if (!hasDecade) return@mapNotNull null
                                parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)
                                    ?.takeIf { isValidItem(it) }
                                    ?.copy(badge = null)
                            }
                        }
                    }.awaitAll().flatten()
                    collected.addAll(wave)
                    if (collected.distinctBy { it.id.lowercase(Locale.ROOT) }.size >= 15) break
                }
                val decadeHitsDailyRandom = kotlin.random.Random(epochDay + 404)
                collected
                    .filter { isValidItem(it) }
                    .distinctBy { it.id.lowercase(Locale.ROOT) }
                    .shuffled(decadeHitsDailyRandom)
                    .take(15)
            }

            val roadTripDeferred = async {
                val roadTripQueries = listOf("Long+Haul", "Road+Trip", "Car+Audio", "Carretera", "Driving")
                val roadTripExcluded = listOf("infantil", "kids", "disney", "cocomelon", "essentials", "imprescindibles")
                val collected = mutableListOf<AppleMusicEditorialItem>()
                for (sf in candidateStorefronts) {
                    val wave = roadTripQueries.map { query ->
                        async {
                            val url = "$API_BASE/$sf/search?term=$query&types=playlists&limit=15&extend=editorialArtwork"
                            val res = executeGet(url, activeBearerSnapshot) ?: return@async emptyList()
                            val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                            val data = rootObj?.get("results")?.jsonObject?.get("playlists")?.jsonObject?.get("data")?.jsonArray
                                ?: JsonArray(emptyList())
                            data.mapNotNull { elem ->
                                val curator = elem.jsonObject["attributes"]?.jsonObject?.get("curatorName")?.jsonPrimitive?.contentOrNull
                                if (curator == null || !curator.contains("Apple Music", ignoreCase = true)) return@mapNotNull null
                                val title = elem.jsonObject["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                                val titleLower = title.lowercase(Locale.ROOT)
                                if (roadTripExcluded.any { titleLower.contains(it) }) return@mapNotNull null
                                parseEditorialItem(elem.jsonObject, sf, defaultKind = EditorialItemKind.PLAYLIST, defaultBadge = null)
                                    ?.takeIf { isValidItem(it) }
                                    ?.copy(badge = null)
                            }
                        }
                    }.awaitAll().flatten()
                    collected.addAll(wave)
                    if (collected.distinctBy { it.id.lowercase(Locale.ROOT) }.size >= 15) break
                }
                val roadTripDailyRandom = kotlin.random.Random(epochDay + 202)
                collected
                    .filter { isValidItem(it) && !roadTripExcluded.any { ex -> it.title.lowercase(Locale.ROOT).contains(ex) } }
                    .distinctBy { it.id.lowercase(Locale.ROOT) }
                    .shuffled(roadTripDailyRandom)
                    .take(15)
            }

            val extraVideosDeferred = async {
                if (chartVideosRaw.size >= 15) return@async emptyList()
                val videoSearchUrl = "$API_BASE/$activeStorefront/search?term=Top+Music+Videos&types=music-videos&limit=30&extend=editorialArtwork,editorialVideo"
                val res = executeGet(videoSearchUrl, activeBearerSnapshot) ?: return@async emptyList()
                val rootObj = runCatching { json.parseToJsonElement(res).jsonObject }.getOrNull()
                val data = rootObj?.get("results")?.jsonObject?.get("music-videos")?.jsonObject?.get("data")?.jsonArray
                    ?: JsonArray(emptyList())
                data.mapNotNull { elem ->
                    parseEditorialItem(
                        elem.jsonObject,
                        activeStorefront,
                        defaultKind = EditorialItemKind.PLAYLIST,
                        defaultBadge = if (isSpanish) "VÍDEO MUSICAL" else "MUSIC VIDEO",
                    )?.takeIf { isValidItem(it) }
                }
            }

            val albumList = (initialAlbums + extraAlbumsDeferred.await()).distinctBy { it.id }
            val newSongsList = newSongsDeferred.await()
            val batchPlaylists = batchPlaylistsDeferred.await()
            val dynamicPlaylists = dynamicPlaylistsDeferred.await()
            val ytmHeroItems = ytmHeroDeferred.await()
            val djCandidates = djMixesDeferred.await()
            val dailyTop100 = dailyTop100Deferred.await()
            val cityCharts = cityChartsDeferred.await()
            val upcomingList = comingSoonDeferred.await()
            val trendingSongsList = trendingSongsDeferred.await()
            val momentRawTracks = momentSongsRawDeferred.await()
            val decadeHits = decadeHitsDeferred.await()
            val roadTrip = roadTripDeferred.await()
            val extraVideos = extraVideosDeferred.await()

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

            // Interleave Apple Music (up to 8) and YouTube Music (3-4) for a long 10-12 dynamic card carousel
            val heroItems = mutableListOf<AppleMusicEditorialItem>()
            var amIdx = 0
            var ytmIdx = 0
            while (amIdx < appleHeroItems.size || ytmIdx < ytmHeroItems.size) {
                if (amIdx < appleHeroItems.size) heroItems.add(appleHeroItems[amIdx++])
                if (amIdx < appleHeroItems.size) heroItems.add(appleHeroItems[amIdx++])
                if (ytmIdx < ytmHeroItems.size) heroItems.add(ytmHeroItems[ytmIdx++])
            }

            // Build Updated Playlists (10 to 12 items, excluding playlists already featured in Hero)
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
            val djMixesDailyRandom = kotlin.random.Random(epochDay + 303)
            val candidateDjPool = djCandidates
                .filter { isValidItem(it) && isRealDjMix(it) }
                .distinctBy { it.id }
                .shuffled(djMixesDailyRandom)

            val djByCurator = mutableMapOf<String, MutableList<AppleMusicEditorialItem>>()
            for (item in candidateDjPool) {
                val curatorKey = item.subtitle.ifBlank { "Apple Music" }.lowercase(Locale.ROOT).trim()
                val list = djByCurator.getOrPut(curatorKey) { mutableListOf() }
                if (list.size < 2) list.add(item)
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
                .distinctBy { "${it.title.lowercase(Locale.ROOT)}:${it.artist.lowercase(Locale.ROOT)}" }
                .take(24)

            val newSongKeys = newSongs.map { "${it.title.lowercase(Locale.ROOT)}:${it.artist.lowercase(Locale.ROOT)}" }.toSet()
            val momentDailyRandom = kotlin.random.Random(epochDay + 707)
            val momentSongs = momentRawTracks
                .filter { song ->
                    isValidSong(song) &&
                        "${song.title.lowercase(Locale.ROOT)}:${song.artist.lowercase(Locale.ROOT)}" !in newSongKeys
                }
                .distinctBy { "${it.title.lowercase(Locale.ROOT)}:${it.artist.lowercase(Locale.ROOT)}" }
                .shuffled(momentDailyRandom)
                .take(16)
            momentSongs.forEachIndexed { idx, song ->
                EditorialDatabaseCache.putEditorialSong("explore_moment_${activeStorefront}_${epochDay}_$idx", song)
            }

            decadeHits.forEachIndexed { idx, item ->
                EditorialDatabaseCache.putEditorialItem("explore_decade_${activeStorefront}_${epochDay}_$idx", item)
            }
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
                .distinctBy { it.id.lowercase(Locale.ROOT) }
                .shuffled(everyoneDailyRandom)
                .take(20)
            everyoneIsListening.forEachIndexed { idx, item ->
                EditorialDatabaseCache.putEditorialItem("explore_everyone_${activeStorefront}_${epochDay}_$idx", item)
            }

            val topSongsCombined = (chartSongsRaw + momentRawTracks + trendingSongs)
                .filter { isValidSong(it) }
                .distinctBy { "${it.title.lowercase(Locale.ROOT)}:${it.artist.lowercase(Locale.ROOT)}" }
                .take(50)
            topSongsCombined.forEachIndexed { idx, song ->
                EditorialDatabaseCache.putEditorialSong("explore_charts_top_song_${activeStorefront}_${epochDay}_$idx", song)
            }

            val rawCandidates = (albumList + getCuratedTopAlbumsSeed(activeStorefront))
                .filter { isValidItem(it) }
            val topAlbumsList = deduplicateAlbumsKeepExplicit(rawCandidates).take(30)
            topAlbumsList.forEachIndexed { idx, album ->
                EditorialDatabaseCache.putEditorialItem("explore_charts_top_album_${activeStorefront}_${epochDay}_$idx", album)
            }

            val videoRawList = chartVideosRaw + extraVideos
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

            // Resilient fallbacks from SQLite if any network query returned empty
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

    private val replayYearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")
    private val replayDecadeRegex = Regex("'?\\b(60|70|80|90|00|10)s\\b", RegexOption.IGNORE_CASE)
    private val replaySingWordRegex = Regex("\\bsing\\b", RegexOption.IGNORE_CASE)

    private val replayExcludedTerms = listOf(
        "video essentials",
        "videoclips",
        "track by track",
        "audio commentary",
        "comentario de audio",
        "karaoke",
        "instrumental",
        "tribute",
        "grammy",
        "nominees",
        "nominados",
        "coachella",
        "oscars",
    )

    private val replayYearChartKeywords = listOf(
        "top 100",
        "top songs",
        "top canciones",
        "shazam",
        "lyrics",
        "letras",
        "sing",
        "spatial audio",
        "audio espacial",
        "fitness",
        "radio",
        "éxitos",
        "exitos",
        "hits",
        "replay",
        "best of",
        "lo mejor",
        "mejores canciones",
        "canciones de",
        "songs of",
        "most-read",
        "más leídas",
        "mas leidas",
        "más vistas",
        "mas vistas",
        "global",
        "spins",
        "most played",
        "más escuchadas",
        "mas escuchadas",
    )

    /**
     * Strictly validates that [item] belongs to Apple Music's official year-end collection for [year]
     * (e.g. "Top 100 2026: Global", "Top 100 2026: Most-Read Lyrics", "Top 100 2026: Sing",
     * "Top 100 2026: Spatial Audio", "Top 100 2026: Fitness", "Éxitos de la radio 2026").
     *
     * Explicitly rejects daily country charts ("Top 100: Global", "Top 100: Ecuador") which do not
     * belong to a specific year-end collection, as well as playlists from other years/decades.
     */
    fun isStrictYearEndAppleChart(item: AppleMusicEditorialItem, year: Int): Boolean {
        if (!isValidItem(item)) return false
        val curatorLower = item.subtitle.lowercase(Locale.ROOT)
        val isOfficialCurator = curatorLower.contains("apple music") ||
            curatorLower == "apple" ||
            curatorLower.contains("apple fitness") ||
            curatorLower.contains("shazam")
        if (!isOfficialCurator) return false

        val title = item.title.trim()
        if (replayDecadeRegex.containsMatchIn(title)) return false
        val yearStr = year.toString()
        val yearsFound = replayYearRegex.findAll(title).map { it.value }.toList()
        if (yearsFound.isEmpty() || !yearsFound.all { it == yearStr }) return false

        val titleLower = title.lowercase(Locale.ROOT)
        if (replayExcludedTerms.any { titleLower.contains(it) }) return false
        return replayYearChartKeywords.any { titleLower.contains(it) }
    }

    private fun replayYearChartPriority(item: AppleMusicEditorialItem): Int {
        val t = item.title.lowercase(Locale.ROOT)
        return when {
            (t.contains("top 100") || t.contains("top songs") || t.contains("top canciones")) &&
                t.contains("global") &&
                !t.contains("radio") &&
                !t.contains("shazam") -> 100
            t.contains("most-read") || t.contains("lyrics") || t.contains("letras más") || t.contains("letras mas") -> 95
            replaySingWordRegex.containsMatchIn(t) -> 90
            t.contains("spatial audio") || t.contains("audio espacial") -> 85
            t.contains("fitness") -> 80
            t.contains("shazam") && !t.contains("radio") -> 78
            t.contains("radio") || t.contains("spins") -> 75
            t.contains("top 100") || t.contains("top songs") || t.contains("top canciones") -> 65
            t.contains("replay") -> 55
            else -> 50
        }
    }

    private fun publishReplayYearCharts(year: Int, items: List<AppleMusicEditorialItem>) {
        val valid = items.filter { isStrictYearEndAppleChart(it, year) }
        if (valid.isEmpty()) return
        val current = _replayYearChartsFlow.value
        if (current[year] != valid) {
            _replayYearChartsFlow.value = current + (year to valid)
        }
    }

    private fun syncReplayChartsIntoFeed(
        year: Int,
        items: List<AppleMusicEditorialItem>,
        localeKey: String,
    ) {
        val valid = items.filter { isStrictYearEndAppleChart(it, year) }
        if (valid.isEmpty()) return
        val baseFeed = _editorialFeedFlow.value.takeIf { it.hasAnyValidContent() }
            ?: inMemoryCache?.takeIf { it.hasAnyValidContent() }
            ?: ExploreDatabaseCache.getFeed(localeKey)
            ?: AppleMusicEditorialFeed()
        if (baseFeed.replayYearCharts != valid) {
            val updated = baseFeed.copy(replayYearCharts = valid)
            inMemoryCache = updated
            _editorialFeedFlow.value = updated
            ExploreDatabaseCache.putFeed(localeKey, updated)
        }
    }

    /**
     * Synchronous SWR cache read for Replay year-end editorial charts (0ms, no network).
     * Reads in-memory cache first, then persistent [ExploreDatabaseCache], then [AppleMusicEditorialFeed.replayYearCharts],
     * then versioned disk JSON — always strictly rejecting daily country Top 100 charts.
     */
    fun getCachedReplayYearCharts(
        year: Int,
        storefront: String = defaultStorefront(),
    ): List<AppleMusicEditorialItem> {
        val lang = Locale.getDefault().language
        val key = "editorial:$storefront:replay_charts_v2_${year}_$lang"
        inMemoryReplayChartsCache[key]?.let { (_, items) ->
            val strict = items.filter { isStrictYearEndAppleChart(it, year) }
            if (strict.isNotEmpty()) {
                publishReplayYearCharts(year, strict)
                return strict
            }
        }
        val localeKey = ExploreDatabaseCache.localeKey(storefront, lang)
        val dbCached = ExploreDatabaseCache.getReplayYearCharts(year, localeKey)
        if (dbCached != null) {
            val strict = dbCached.second.filter { isStrictYearEndAppleChart(it, year) }
            if (strict.isNotEmpty()) {
                inMemoryReplayChartsCache[key] = dbCached.first to strict
                publishReplayYearCharts(year, strict)
                return strict
            }
        }
        val feedCached = _editorialFeedFlow.value.replayYearCharts
            .filter { isStrictYearEndAppleChart(it, year) }
            .ifEmpty {
                ExploreDatabaseCache.getFeed(localeKey)?.replayYearCharts
                    ?.filter { isStrictYearEndAppleChart(it, year) }
                    .orEmpty()
            }
        if (feedCached.isNotEmpty()) {
            inMemoryReplayChartsCache[key] = System.currentTimeMillis() to feedCached
            publishReplayYearCharts(year, feedCached)
            return feedCached
        }
        val disk = readReplayChartsDiskCache(storefront, year, lang)
        if (disk != null) {
            val strict = disk.second.filter { isStrictYearEndAppleChart(it, year) }
            if (strict.isNotEmpty()) {
                inMemoryReplayChartsCache[key] = disk.first to strict
                ExploreDatabaseCache.putReplayYearCharts(
                    year = year,
                    items = strict,
                    localeKey = localeKey,
                    updatedAt = disk.first,
                )
                publishReplayYearCharts(year, strict)
                return strict
            }
        }
        return emptyList()
    }

    /**
     * Fetches official Apple Music year-end special charts for [year] ONLY
     * ("Top 100 2026: Global", "Top 100 2026: Most-Read Lyrics", "Top 100 2026: Sing",
     * "Top 100 2026: Spatial Audio", "Top 100 2026: Fitness", "Éxitos de la radio 2026", etc.).
     *
     * Never mixes or falls back to daily country Top 100 charts ("Top 100: Global", "Top 100: Ecuador").
     * Deduplicated across callers (Explore & ReplayYearDetailScreen), persisted in both
     * [AppleMusicEditorialFeed.replayYearCharts] and [ExploreDatabaseCache] with a 2-hour freshness window.
     */
    suspend fun getReplayYearEditorialPlaylists(
        year: Int,
        storefront: String = defaultStorefront(),
        limit: Int = 20,
        forceRefresh: Boolean = false,
    ): List<AppleMusicEditorialItem> = withContext(Dispatchers.IO) {
        // 0ms SWR hydration before acquiring the fetch lock
        val initialCached = getCachedReplayYearCharts(year, storefront)

        replayChartsFetchMutex.withLock {
            val lang = Locale.getDefault().language
            val key = "editorial:$storefront:replay_charts_v2_${year}_$lang"
            val localeKey = ExploreDatabaseCache.localeKey(storefront, lang)
            val now = System.currentTimeMillis()

            if (!forceRefresh) {
                inMemoryReplayChartsCache[key]?.let { (ts, items) ->
                    val strict = items.filter { isStrictYearEndAppleChart(it, year) }
                    if (now - ts < CACHE_TTL_MS && strict.isNotEmpty()) {
                        publishReplayYearCharts(year, strict)
                        syncReplayChartsIntoFeed(year, strict, localeKey)
                        return@withLock strict.take(limit)
                    }
                }
                ExploreDatabaseCache.getReplayYearCharts(year, localeKey)?.let { (ts, items) ->
                    val strict = items.filter { isStrictYearEndAppleChart(it, year) }
                    if (now - ts < CACHE_TTL_MS && strict.isNotEmpty()) {
                        inMemoryReplayChartsCache[key] = ts to strict
                        publishReplayYearCharts(year, strict)
                        syncReplayChartsIntoFeed(year, strict, localeKey)
                        return@withLock strict.take(limit)
                    }
                }
                readReplayChartsDiskCache(storefront, year, lang)?.let { (ts, items) ->
                    val strict = items.filter { isStrictYearEndAppleChart(it, year) }
                    if (now - ts < CACHE_TTL_MS && strict.isNotEmpty()) {
                        inMemoryReplayChartsCache[key] = ts to strict
                        ExploreDatabaseCache.putReplayYearCharts(year, strict, localeKey, ts)
                        publishReplayYearCharts(year, strict)
                        syncReplayChartsIntoFeed(year, strict, localeKey)
                        return@withLock strict.take(limit)
                    }
                }
            }

            val initialBearer = AppleMusicTokenProvider.token()
            val yearStr = year.toString()
            val isSpanish = lang == "es"
            val queries = if (isSpanish) {
                listOf(
                    "Top 100 de $yearStr: Global",
                    "Top canciones de $yearStr: global",
                    "Top 100 de $yearStr: letras más vistas",
                    "Top 100 de $yearStr: Letras más leídas",
                    "Top 100 de $yearStr: Sing",
                    "Top 100 de $yearStr: Audio espacial",
                    "Top 100 de $yearStr: Fitness",
                    "Top 100 de $yearStr: Shazam",
                    "Éxitos de la radio $yearStr",
                    "Top 100 $yearStr: Most-Read Lyrics",
                    "Top 100 $yearStr: Spatial Audio",
                    "Top Songs of $yearStr: Global",
                    "Las mejores canciones de $yearStr",
                    "Lo mejor de $yearStr",
                    "Replay $yearStr",
                )
            } else {
                listOf(
                    "Top Songs of $yearStr: Global",
                    "Top 100 $yearStr: Global",
                    "Top 100 $yearStr: Most-Read Lyrics",
                    "Top 100 $yearStr: Sing",
                    "Top 100 $yearStr: Spatial Audio",
                    "Top 100 $yearStr: Fitness",
                    "Top 100 $yearStr: Shazam",
                    "Shazam Global Radio Spins $yearStr",
                    "Radio Hits $yearStr",
                    "Best Songs of $yearStr",
                    "Best of $yearStr",
                    "Replay $yearStr",
                )
            }

            val storefronts = listOf(storefront, if (isSpanish) "mx" else "us", "us").distinct()
            val collected = ArrayList<AppleMusicEditorialItem>()
            val seenIds = HashSet<String>()
            val seenTitles = HashSet<String>()

            if (initialBearer != null) {
                // Run primary storefront queries in parallel (bounded by apiSemaphore inside executeGetWithRetry)
                val primarySf = storefronts.first()
                val primaryResults = coroutineScope {
                    queries.map { q ->
                        async(Dispatchers.IO) {
                            val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrNull() ?: return@async emptyList()
                            val url = "$API_BASE/$primarySf/search?term=$encoded&types=playlists&limit=15&extend=editorialArtwork"
                            val (body, _) = executeGetWithRetry(url, initialBearer)
                            if (body.isNullOrBlank()) emptyList() else parsePlaylistSearchResults(body, primarySf)
                        }
                    }.awaitAll().flatten()
                }

                fun acceptItem(item: AppleMusicEditorialItem): Boolean {
                    if (!isStrictYearEndAppleChart(item, year)) return false
                    val normTitle = item.title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
                    if (!seenIds.add(item.id) || !seenTitles.add(normTitle)) return false
                    collected.add(item.copy(subtitle = item.subtitle.ifBlank { "Apple Music" }))
                    return true
                }

                for (item in primaryResults) {
                    acceptItem(item)
                }

                // Supplement from fallback storefronts (e.g. "mx" / "us") if fewer than 10 official year-end playlists were found
                if (collected.size < 10 && storefronts.size > 1) {
                    val fallbackQueries = listOf(
                        "Top Songs of $yearStr: Global",
                        "Top 100 $yearStr: Most-Read Lyrics",
                        "Top 100 $yearStr: Sing",
                        "Top 100 $yearStr: Spatial Audio",
                        "Top 100 $yearStr: Fitness",
                        "Top 100 $yearStr: Shazam",
                        "Shazam Global Radio Spins $yearStr",
                        "Best of $yearStr",
                    )
                    for (sf in storefronts.drop(1)) {
                        if (collected.size >= limit) break
                        val fallbackResults = coroutineScope {
                            fallbackQueries.map { q ->
                                async(Dispatchers.IO) {
                                    val encoded = runCatching { URLEncoder.encode(q, "UTF-8") }.getOrNull() ?: return@async emptyList()
                                    val url = "$API_BASE/$sf/search?term=$encoded&types=playlists&limit=15&extend=editorialArtwork"
                                    val (body, _) = executeGetWithRetry(url, initialBearer)
                                    if (body.isNullOrBlank()) emptyList() else parsePlaylistSearchResults(body, sf)
                                }
                            }.awaitAll().flatten()
                        }
                        for (item in fallbackResults) {
                            acceptItem(item)
                        }
                    }
                }
            }

            // Rank flagship Apple Music year-end playlists first, never mixing daily country Top 100 charts
            val finalItems = collected
                .sortedWith(
                    compareByDescending<AppleMusicEditorialItem> { replayYearChartPriority(it) }
                        .thenByDescending { it.storefront.equals(storefront, ignoreCase = true) },
                )
                .take(limit)

            if (finalItems.isNotEmpty()) {
                inMemoryReplayChartsCache[key] = now to finalItems
                ExploreDatabaseCache.putReplayYearCharts(year, finalItems, localeKey, now)
                writeReplayChartsDiskCache(storefront, year, lang, now, finalItems)
                publishReplayYearCharts(year, finalItems)
                syncReplayChartsIntoFeed(year, finalItems, localeKey)
                return@withLock finalItems
            }

            // SWR fallback: preserve valid year-end cached snapshot on network failure (never daily Top 100)
            initialCached.filter { isStrictYearEndAppleChart(it, year) }.take(limit)
        }
    }

    private fun replayChartsDiskFile(storefront: String, year: Int, lang: String): File? {
        val dir = cacheDir ?: return null
        return File(dir, "apple_music_replay_charts_v2_${storefront}_${year}_$lang.json")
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
            val strict = wrapper.items.filter { isStrictYearEndAppleChart(it, year) }
            if (strict.isEmpty()) null else wrapper.timestamp to strict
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
