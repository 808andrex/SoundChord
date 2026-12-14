package com.music.bitchord.data.stats

import android.content.Context
import android.net.Uri
import android.util.Log
import com.music.bitchord.BuildConfig
import com.music.bitchord.data.AppleArtistPhotos
import com.music.bitchord.data.AppleCatalogue
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.isExactArtistMatch
import com.music.bitchord.data.model.normalizedArtistName
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * What the Replay knows about an artist beyond their name: their picture, their
 * page, and what kind of music they make.
 *
 * ## Why any of this needs looking up
 *
 * Listening is counted per *name*, because a name is the only thing every track
 * carries — see [ListeningStats]. That is enough to rank artists and nothing
 * else. Three things the artist chart wants are simply not in the listening:
 *
 *  - **A picture of the artist.** Every track carries its own sleeve, and using
 *    that gave an artist chart illustrated with album covers — the same cover as
 *    the song chart above it, which reads as the page having drawn the wrong
 *    list rather than as a deliberate choice.
 *  - **A page to open.** A browse id only rides along when the row that queued
 *    the track happened to have one, which for a home-feed card or an AutoPlay
 *    suggestion it does not.
 *  - **A genre.** Nothing this app already talks to states one. YouTube Music's
 *    browse responses carry none — an album page bills itself "Album • 2023" —
 *    and the source modules hand back audio, not taxonomy.
 *
 * ## One store, two sources, two gates
 *
 * The picture and the page come from a YouTube Music artist search, which this
 * app is already talking to constantly and which is therefore not worth a
 * setting. The genre comes from Last.fm's `artist.getTopTags`, which is a
 * different service and *is* a setting ([AppSettings.replayGenres]): it sends an
 * artist's name and nothing else — no track, no time, no id, no indication that
 * anything was played — and turned off, the genre chart simply isn't drawn while
 * every other chart is unaffected.
 *
 * Both are asked once per artist and kept on this device for good, so the cost
 * is a couple of requests the first time somebody new turns up.
 *
 * ## Why the tags are filtered rather than used
 *
 * Last.fm tags are folksonomy, not taxonomy: alongside "shoegaze" sit "seen
 * live", "favourites", "albums i own" and several thousand more that describe
 * the tagger rather than the music. Taking the top tag verbatim produces a chart
 * whose leading genre is "awesome". So a tag only counts if it matches
 * [VOCABULARY] — a fixed list of things that are actually genres — and an artist
 * with no matching tag contributes nothing rather than a wrong answer.
 */
object ArtistFacts {

    private lateinit var file: File

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** artist (lowercased) → what is known about them. */
    private val known = ConcurrentHashMap<String, StoredArtist>()

    /** Names already queued this session, so a track on repeat asks once. */
    private val queued = ConcurrentHashMap.newKeySet<String>()

    /** Names currently being resolved by [resolveTopArtistsBatch]. */
    private val batchInFlight = ConcurrentHashMap.newKeySet<String>()

    /** Names already checked in this session via [resolveTopArtistsBatch]. */
    private val batchAttempted = ConcurrentHashMap.newKeySet<String>()

    private val requests = Channel<String>(Channel.UNLIMITED)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val saveLock = Any()

    private val loaded = CompletableDeferred<Unit>()

    @Volatile
    private var dirty = false

    /**
     * Request to resolve and cache an artist's official profile portrait.
     *
     * @property name Display name of the artist.
     * @property browseId Known YouTube Music channel id (`UC...`) if available.
     * @property catalogueTitles Song/album titles by this artist used to verify identity on Apple Music.
     * @property disallowedArtworkKeys Canonical URL keys of this artist's track/album covers so a
     *   contaminated or album-cover image is rejected and replaced with a real artist portrait.
     */
    data class ArtistResolveRequest(
        val name: String,
        val browseId: String? = null,
        val catalogueTitles: Collection<String> = emptyList(),
        val disallowedArtworkKeys: Set<String> = emptySet(),
    )

    /**
     * Bumped whenever a lookup lands.
     *
     * The Replay reads these facts once, while it is building its charts, so a
     * picture that arrives a second after the page opened would otherwise not
     * appear until the page was opened again — which for a page opened a few
     * times a year means never. Watching this lets it rebuild.
     */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
        scope.launch {
            load()
            loaded.complete(Unit)
            worker()
        }
        // Writes are on a timer rather than one per answer. The cache holds
        // every artist ever played, so rewriting it after each lookup meant a
        // few hundred kilobytes per artist during a backfill — for a file that
        // is only read once, at launch.
        scope.launch {
            while (true) {
                delay(SAVE_INTERVAL_MS)
                save()
            }
        }
    }

    private val ready: Boolean get() = this::file.isInitialized

    /** Whether a genre chart can be drawn at all on this build and these settings. */
    val genresAvailable: Boolean
        get() = AppSettings.replayGenres.value && BuildConfig.LASTFM_API_KEY.isNotBlank()

    // ── Reading & Validation ────────────────────────────────────────────────
    //
    // None of these reach the network. The Replay is drawn from what is already
    // known, and missing or contaminated artist portraits stay null so the UI
    // renders a clean initials avatar while [resolveTopArtistsBatch] fetches
    // the official profile photo in parallel.

    fun genresFor(artist: String): List<String> {
        if (!genresAvailable) return emptyList()
        return known[key(artist)]?.genres.orEmpty()
    }

    /** A picture of the artist, or null if none is cached. */
    fun imageFor(artist: String): String? = known[key(artist)]?.image

    /**
     * Returns the cached official portrait for [artist], or null if missing,
     * obviously not an artist avatar (e.g. YouTube video thumbnail or Apple Music
     * album bucket), or contaminated with any cover in [disallowedArtworkKeys].
     */
    fun validArtistImageFor(
        artist: String,
        disallowedArtworkKeys: Set<String> = emptySet(),
    ): String? {
        val cached = known[key(artist)]?.image ?: return null
        return cached.takeIf { isValidOfficialArtistImage(it, disallowedArtworkKeys) }
    }

    /** Waits for the disk cache to load, then returns an already-known portrait. */
    suspend fun cachedArtistImageFor(artist: String): String? {
        if (ready && !loaded.isCompleted) runCatching { loaded.await() }
        return validArtistImageFor(artist)
    }

    /** Stores a resolved portrait immediately in memory and persists it locally. */
    suspend fun rememberArtistImage(artist: String, browseId: String?, imageUrl: String) {
        if (ready && !loaded.isCompleted) runCatching { loaded.await() }
        val normalizedName = artist.trim()
        val normalizedKey = key(normalizedName)
        val cleanUrl = sanitizeArtistAvatarUrl(imageUrl)
            ?.takeIf { isValidOfficialArtistImage(it) }
            ?: return
        if (normalizedKey.isEmpty() || normalizedKey.length > MAX_NAME_LENGTH) return

        withContext(Dispatchers.IO) {
            val existing = known[normalizedKey] ?: StoredArtist(key = normalizedKey)
            known[normalizedKey] = existing.copy(
                image = cleanUrl,
                browseId = browseId?.takeIf(::isValidArtistBrowseId) ?: existing.browseId,
                cardAt = System.currentTimeMillis(),
                avatarResolvedAt = System.currentTimeMillis(),
            )
            dirty = true
            _revision.value++
            save()
        }
    }

    /** The artist's page, so a chart row opens it without searching first. */
    fun browseIdFor(artist: String): String? = known[key(artist)]?.browseId

    /** Whether [browseId] is a real YouTube Music artist channel id (`UC...`). */
    fun isValidArtistBrowseId(browseId: String?): Boolean =
        !browseId.isNullOrBlank() && browseId.startsWith("UC") && browseId.length >= 10

    /**
     * Normalises an artwork URL down to its underlying asset identity, stripping
     * query parameters and provider resize suffixes so two renditions of the same
     * song/album cover (e.g. `=w120-h120` vs `=w544-h544`) compare equal.
     */
    fun canonicalArtworkKey(url: String?): String? {
        val raw = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val noQuery = raw.substringBefore('?').substringBefore('#')
        val lower = noQuery.lowercase(Locale.ROOT)
        return when {
            "googleusercontent.com" in lower || "ggpht.com" in lower -> noQuery.substringBefore('=')
            "mzstatic.com/image/thumb/" in lower -> noQuery.substringBeforeLast('/')
            "ytimg.com/vi/" in lower -> noQuery.substringBeforeLast('/')
            else -> noQuery
        }
    }

    /**
     * Rejects URLs that structurally cannot be an official artist profile photo:
     * unresolved templates, YouTube video thumbnails, and Apple Music album-cover
     * buckets (`Music...` instead of `Features...` / `AMCArtistImages...`).
     */
    fun isObviouslyNotArtistAvatar(url: String?): Boolean {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return true
        val lower = raw.lowercase(Locale.ROOT)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return true
        if ("{w}" in lower || "{h}" in lower) return true
        if ("i.ytimg.com" in lower || "img.youtube.com" in lower || ".ytimg.com/vi/" in lower) return true
        if ("mzstatic.com/image/thumb/" in lower) {
            val bucket = raw.substringAfter("mzstatic.com/image/thumb/", "").substringBefore('/')
            if (!bucket.startsWith("Features") && !bucket.startsWith("AMCArtistImages")) {
                return true
            }
        }
        return false
    }

    /** True only when [url] looks like a real artist portrait and does not match any track/album cover. */
    fun isValidOfficialArtistImage(
        url: String?,
        disallowedArtworkKeys: Set<String> = emptySet(),
    ): Boolean {
        if (isObviouslyNotArtistAvatar(url)) return false
        val key = canonicalArtworkKey(url) ?: return false
        return key !in disallowedArtworkKeys
    }

    /**
     * Cleans a resolved artist avatar URL for storage and display:
     * - Apple Music artist `og:image` URLs are normalised to `/720x720cc.jpg`
     *   (smart subject crop, dropping social-card `1200x630cw.png` framing).
     * - Google/YouTube channel avatar URLs have white border/padding flags stripped.
     */
    fun sanitizeArtistAvatarUrl(url: String?): String? {
        val raw = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if ("mzstatic.com/image/thumb/" in raw) {
            val bucket = raw.substringAfter("mzstatic.com/image/thumb/", "").substringBefore('/')
            if (bucket.startsWith("Features") || bucket.startsWith("AMCArtistImages")) {
                return raw.substringBeforeLast('/') + "/720x720cc.jpg"
            }
            return null
        }
        if ("ggpht.com" in raw || "googleusercontent.com" in raw) {
            return raw
                .replace("-k-c0x00ffffff", "")
                .replace("-c0x00ffffff", "")
                .replace("-c0xffffffff", "")
                .replace("-k-no-rj", "-no-rj")
                .replace("-k-no", "-no")
        }
        return raw
    }

    /**
     * Formats an artist portrait URL for a target frame of [width] × [height] px:
     * - Apple Music artist photos use `/${side}x${side}cc.jpg` (smart crop).
     * - Google/YouTube banner/avatar URLs use `-p` smart face-centred crop when `=w...`
     *   or clean `=s{side}-c-rp-mo` when `=s...`.
     */
    fun formatArtistPortraitUrl(url: String?, width: Int, height: Int = width): String? {
        val clean = sanitizeArtistAvatarUrl(url) ?: return null
        val side = maxOf(width, height)
        if ("mzstatic.com/image/thumb/" in clean) {
            return clean.substringBeforeLast('/') + "/${side}x${side}cc.jpg"
        }
        if ("ggpht.com" in clean || "googleusercontent.com" in clean) {
            return when {
                GOOGLE_SIZE_SUFFIX.containsMatchIn(clean) ->
                    clean.replace(GOOGLE_SIZE_SUFFIX, "=w$width-h$height-p-l90-rj")
                GOOGLE_S_SUFFIX.containsMatchIn(clean) ->
                    clean.replace(GOOGLE_S_SUFFIX, "=s$side-c-rp-mo")
                else -> clean.artworkAt(side)
            }
        }
        return clean.artworkAt(side)
    }

    /**
     * An artist was played. Looks them up if anything about them is missing.
     *
     * Called from the recording path rather than from the Replay page, so the
     * answers accumulate quietly while music plays and the page has them in hand
     * when it opens.
     */
    fun noticed(artist: String) {
        if (!ready) return
        val key = key(artist)
        if (key.isEmpty() || key.length > MAX_NAME_LENGTH) return
        val entry = known[key]
        if (entry != null && !entry.wants()) return
        if (!queued.add(key)) return
        requests.trySend(artist.trim())
    }

    /**
     * Resolves missing or contaminated official artist portraits in parallel
     * (e.g. for the Top 20 artists of Replay '26) and persists them to the local
     * cache so Replay screens and stories update reactively without refetching on
     * subsequent opens.
     *
     * @return true if any cached artist entry was created, scrubbed, or updated.
     */
    suspend fun resolveTopArtistsBatch(
        requests: List<ArtistResolveRequest>,
        maxConcurrency: Int = BATCH_CONCURRENCY,
    ): Boolean = withContext(Dispatchers.IO) {
        if (ready && !loaded.isCompleted) {
            runCatching { loaded.await() }
        }
        if (requests.isEmpty()) return@withContext false

        val now = System.currentTimeMillis()
        var scrubbedAny = false
        val pending = ArrayList<ArtistResolveRequest>()

        requests.forEach { req ->
            val trimmed = req.name.trim()
            val k = key(trimmed)
            if (k.isEmpty() || k.length > MAX_NAME_LENGTH) return@forEach

            val existing = known[k]
            val existingImage = existing?.image
            val hasValidImage = isValidOfficialArtistImage(existingImage, req.disallowedArtworkKeys)

            // If the cache was contaminated with a song/album cover, clear it immediately.
            if (existing != null && existingImage != null && !hasValidImage) {
                known[k] = existing.copy(image = null, avatarResolvedAt = 0L)
                dirty = true
                scrubbedAny = true
            }

            if (hasValidImage) {
                // Keep valid image; fill in missing browseId if the request brought a valid one.
                if (existing != null && !isValidArtistBrowseId(existing.browseId) && isValidArtistBrowseId(req.browseId)) {
                    known[k] = existing.copy(browseId = req.browseId)
                    dirty = true
                }
                return@forEach
            }

            // Skip if already checked recently (e.g. independent artist with no photo online)
            // unless we just detected & scrubbed a contaminated cover.
            val wasContaminated = existingImage != null && !hasValidImage
            val checkedRecently = existing != null &&
                existing.avatarResolvedAt > 0L &&
                now - existing.avatarResolvedAt <= TimeUnit.DAYS.toMillis(RETRY_DAYS)
            if (!wasContaminated && (checkedRecently || k in batchAttempted)) {
                return@forEach
            }

            if (batchInFlight.add(k)) {
                pending.add(req.copy(name = trimmed))
            }
        }

        if (scrubbedAny) {
            _revision.value++
        }
        if (pending.isEmpty()) {
            if (scrubbedAny) save()
            return@withContext scrubbedAny
        }

        val gate = Semaphore(maxConcurrency.coerceIn(1, 8))
        val updatedCount = coroutineScope {
            pending.map { req ->
                async(Dispatchers.IO) {
                    val k = key(req.name)
                    try {
                        gate.withPermit {
                            val outcome = resolveAndStoreArtist(req)
                            if (outcome.settled) batchAttempted.add(k)
                            outcome.changed
                        }
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.CancellationException) throw t
                        Log.w(TAG, "Parallel artist avatar lookup failed for ${req.name}", t)
                        false
                    } finally {
                        batchInFlight.remove(k)
                    }
                }
            }.awaitAll().count { it }
        }

        if (updatedCount > 0 || scrubbedAny) {
            save()
        }
        updatedCount > 0 || scrubbedAny
    }

    /** What is still worth asking about for this artist. */
    private fun StoredArtist.wants(): Boolean {
        // A miss is remembered too, or an artist neither service has heard of is
        // asked about on every play forever. It expires, because the reason for
        // a miss is as often a dropped connection as an unknown artist.
        val now = System.currentTimeMillis()
        val missingOrInvalidImage = image.isNullOrBlank() || isObviouslyNotArtistAvatar(image)
        val wantsCard = (!isValidArtistBrowseId(browseId) || missingOrInvalidImage) &&
            now - maxOf(cardAt, avatarResolvedAt) > TimeUnit.DAYS.toMillis(RETRY_DAYS)
        val wantsGenres = genresAvailable && genres.isEmpty() &&
            now - genresAt > TimeUnit.DAYS.toMillis(RETRY_DAYS)
        return wantsCard || wantsGenres
    }

    // ── The lookups ─────────────────────────────────────────────────────────

    /**
     * One artist at a time, spaced out.
     *
     * Serial and slow on purpose: this is background enrichment for a page that
     * may not be opened for months, and it shares [Http.client] and the Innertube
     * session with playback. Nothing here is worth a millisecond of a stream's
     * latency.
     */
    private suspend fun worker() {
        for (name in requests) {
            val existing = known[key(name)]
            val needsCard = existing == null ||
                !isValidArtistBrowseId(existing.browseId) ||
                existing.image.isNullOrBlank() ||
                isObviouslyNotArtistAvatar(existing.image)
            if (needsCard) {
                runCatching { fetchCard(name) }
                    .onFailure { Log.w(TAG, "Artist lookup failed for $name", it) }
            }
            if (genresAvailable && existing?.genres.isNullOrEmpty()) {
                runCatching { fetchGenres(name) }
                    .onFailure { Log.w(TAG, "Genre lookup failed for $name", it) }
            }
            // Published straight away so an open Replay picks the answer up;
            // the disk copy follows on its own timer, above.
            _revision.value++
            delay(REQUEST_SPACING_MS)
        }
    }

    /**
     * The artist's official portrait and page, combining YouTube Music (landing
     * page via channel id or filtered artist search) and Apple Music editorial
     * artist photos.
     */
    private suspend fun fetchCard(name: String) {
        val existing = known[key(name)]
        resolveAndStoreArtist(
            ArtistResolveRequest(
                name = name,
                browseId = existing?.browseId,
            ),
        )
    }

    private data class YouTubeArtistLookup(
        val browseId: String?,
        val imageUrl: String?,
        val catalogueTitles: List<String>,
        val anyNetworkSuccess: Boolean = false,
    )

    private data class ResolveOutcome(
        val changed: Boolean,
        val settled: Boolean,
    )

    private suspend fun resolveAndStoreArtist(req: ArtistResolveRequest): ResolveOutcome {
        val k = key(req.name)
        val existing = known[k]
        val initialBrowseId = req.browseId?.takeIf(::isValidArtistBrowseId)
            ?: existing?.browseId?.takeIf(::isValidArtistBrowseId)

        var applePhoto: String? = null
        var ytLookup = YouTubeArtistLookup(browseId = initialBrowseId, imageUrl = null, catalogueTitles = emptyList())

        coroutineScope {
            val ytDeferred = async(Dispatchers.IO) {
                resolveYouTubeArtist(req.name, initialBrowseId, req.disallowedArtworkKeys)
            }
            val appleDeferred = async(Dispatchers.IO) {
                if (req.catalogueTitles.isNotEmpty()) {
                    runCatching {
                        AppleArtistPhotos.photoFor(req.name) { req.catalogueTitles }
                    }.getOrNull()
                } else {
                    null
                }
            }
            ytLookup = ytDeferred.await()
            applePhoto = appleDeferred.await()
        }

        // If we had no listened catalogue titles (or Apple missed on them) and YouTube
        // Music gave us the artist's official songs/releases, try Apple Music once with those.
        if (applePhoto == null && ytLookup.catalogueTitles.isNotEmpty()) {
            val combinedTitles = (req.catalogueTitles + ytLookup.catalogueTitles).distinct()
            if (combinedTitles.size > req.catalogueTitles.size) {
                applePhoto = runCatching {
                    AppleArtistPhotos.photoFor(req.name) { combinedTitles }
                }.getOrNull()
            }
        }

        val validApple = sanitizeArtistAvatarUrl(applePhoto)
            ?.takeIf { isValidOfficialArtistImage(it, req.disallowedArtworkKeys) }
        val validYt = sanitizeArtistAvatarUrl(ytLookup.imageUrl)
            ?.takeIf { isValidOfficialArtistImage(it, req.disallowedArtworkKeys) }

        val resolvedImage = validApple ?: validYt
        val resolvedBrowseId = ytLookup.browseId?.takeIf(::isValidArtistBrowseId)
            ?: initialBrowseId
            ?: existing?.browseId

        val settled = resolvedImage != null || ytLookup.anyNetworkSuccess
        val now = System.currentTimeMillis()
        val entry = known[k] ?: StoredArtist(key = k)
        val preservedValidImage = entry.image?.takeIf { isValidOfficialArtistImage(it, req.disallowedArtworkKeys) }
        val finalImage = resolvedImage ?: preservedValidImage
        val changed = finalImage != entry.image || resolvedBrowseId != entry.browseId

        if (settled || changed) {
            known[k] = entry.copy(
                image = finalImage,
                browseId = resolvedBrowseId,
                cardAt = if (settled) now else entry.cardAt,
                avatarResolvedAt = if (settled) now else entry.avatarResolvedAt,
            )
            dirty = true
        }
        if (changed) {
            _revision.value++
        }
        return ResolveOutcome(changed = changed, settled = settled)
    }

    private suspend fun resolveYouTubeArtist(
        name: String,
        knownBrowseId: String?,
        disallowedArtworkKeys: Set<String>,
    ): YouTubeArtistLookup {
        var resolvedBrowseId = knownBrowseId?.takeIf(::isValidArtistBrowseId)
        var imageUrl: String? = null
        var catalogueTitles: List<String> = emptyList()
        var anyNetworkSuccess = false

        // 1. Direct artist landing page lookup via known channel browseId (`UC...`).
        if (resolvedBrowseId != null) {
            val landingResult = YtMusicRepository.artistLanding(resolvedBrowseId)
            if (landingResult.isSuccess) anyNetworkSuccess = true
            val page = landingResult.getOrNull()
            if (page != null) {
                catalogueTitles = AppleCatalogue.titlesOf(page)
                imageUrl = sanitizeArtistAvatarUrl(page.thumbnailUrl)
                    ?.takeIf { isValidOfficialArtistImage(it, disallowedArtworkKeys) }
            }
        }

        // 2. If no valid browseId or landing page had no valid portrait, run filtered
        //    YouTube Music Artist search (`SearchFilter.ARTISTS`) matching the exact artist name.
        if (resolvedBrowseId == null || imageUrl == null) {
            val searchResult = YtMusicRepository.search(name, SearchFilter.ARTISTS)
            if (searchResult.isSuccess) anyNetworkSuccess = true
            val candidates = searchResult
                .getOrNull()
                ?.filterIsInstance<SearchResult.Browse>()
                ?.map { it.item }
                ?.filter { it.type == BrowseType.ARTIST && isValidArtistBrowseId(it.browseId) }
                .orEmpty()

            val wantedMatchKey = AppleCatalogue.matchKey(name)
            val hit = candidates.firstOrNull { isExactArtistMatch(it.title, name) }
                ?: candidates.firstOrNull {
                    wantedMatchKey.length >= 2 && AppleCatalogue.matchKey(it.title) == wantedMatchKey
                }

            if (hit != null) {
                if (resolvedBrowseId == null) {
                    resolvedBrowseId = hit.browseId
                }
                if (imageUrl == null) {
                    imageUrl = sanitizeArtistAvatarUrl(hit.thumbnailUrl)
                        ?.takeIf { isValidOfficialArtistImage(it, disallowedArtworkKeys) }
                }
                // If search gave us a new channel id without a valid portrait (or we still
                // want official catalogue titles for Apple Music verification), load landing.
                if (catalogueTitles.isEmpty() && isValidArtistBrowseId(hit.browseId) &&
                    (imageUrl == null || knownBrowseId == null)
                ) {
                    val landingResult = YtMusicRepository.artistLanding(hit.browseId)
                    if (landingResult.isSuccess) anyNetworkSuccess = true
                    val page = landingResult.getOrNull()
                    if (page != null) {
                        catalogueTitles = AppleCatalogue.titlesOf(page)
                        if (imageUrl == null) {
                            imageUrl = sanitizeArtistAvatarUrl(page.thumbnailUrl)
                                ?.takeIf { isValidOfficialArtistImage(it, disallowedArtworkKeys) }
                        }
                    }
                }
            }
        }

        return YouTubeArtistLookup(
            browseId = resolvedBrowseId,
            imageUrl = imageUrl,
            catalogueTitles = catalogueTitles,
            anyNetworkSuccess = anyNetworkSuccess,
        )
    }

    private fun fetchGenres(name: String) {
        val url = "https://ws.audioscrobbler.com/2.0/?method=artist.gettoptags" +
            "&artist=${Uri.encode(name)}" +
            "&api_key=${Uri.encode(BuildConfig.LASTFM_API_KEY)}" +
            "&autocorrect=1&format=json"
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        val body = Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return
            response.body?.string()
        } ?: return

        val tags = runCatching {
            Json.parseToJsonElement(body).jsonObject["toptags"]
                ?.jsonObject?.get("tag")?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
        }.getOrNull().orEmpty()

        val genres = tags.asSequence()
            .mapNotNull { canonical(it) }
            .distinct()
            .take(MAX_GENRES_PER_ARTIST)
            .toList()

        val entry = known[key(name)] ?: StoredArtist(key = key(name))
        known[key(name)] = entry.copy(genres = genres, genresAt = System.currentTimeMillis())
        dirty = true
    }

    /**
     * A tag as a genre, or null if it isn't one.
     *
     * Matched against [VOCABULARY] after normalising punctuation and a handful
     * of spellings that are the same genre — "hip-hop" and "hip hop", "r&b" and
     * "rnb" — because splitting one genre across two rows is the same failure as
     * admitting "seen live", just less obvious on the page.
     */
    private fun canonical(tag: String): String? {
        val cleaned = tag.trim().lowercase(Locale.ROOT)
            .replace('-', ' ')
            .replace("&", "and")
            .replace(Regex("[^a-z0-9 ]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return null
        return VOCABULARY[cleaned] ?: VOCABULARY[ALIASES[cleaned] ?: return null]
    }

    private fun key(artist: String): String = normalizedArtistName(artist)

    // ── Persistence ─────────────────────────────────────────────────────────

    private fun load() {
        if (!ready || !file.exists()) return
        runCatching {
            json.decodeFromString(Stored.serializer(), file.readText())
        }.onSuccess { stored ->
            stored.artists.forEach { artist ->
                val normalizedKey = key(artist.key)
                if (normalizedKey.isEmpty()) return@forEach
                val cleanImage = artist.image
                    ?.takeUnless(::isObviouslyNotArtistAvatar)
                    ?.let(::sanitizeArtistAvatarUrl)
                val normalized = if (cleanImage != artist.image || normalizedKey != artist.key) {
                    dirty = true
                    artist.copy(key = normalizedKey, image = cleanImage)
                } else {
                    artist
                }
                val existing = known[normalizedKey]
                if (existing == null || (existing.image == null && normalized.image != null)) {
                    known[normalizedKey] = normalized
                }
            }
            if (stored.artists.isNotEmpty()) {
                _revision.value++
            }
        }.onFailure {
            Log.w(TAG, "Discarding unreadable artist cache", it)
            file.delete()
        }
    }

    private fun save() {
        if (!ready) return
        synchronized(saveLock) {
            if (!dirty) return
            dirty = false
            runCatching {
                val stored = Stored(
                    artists = known.values
                        .sortedByDescending { maxOf(it.cardAt, it.genresAt, it.avatarResolvedAt) }
                        .take(MAX_ARTISTS),
                )
                val tmp = File(file.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(json.encodeToString(Stored.serializer(), stored))
                if (!tmp.renameTo(file)) {
                    if (file.delete() && tmp.renameTo(file)) Unit else tmp.delete()
                }
            }.onFailure { Log.w(TAG, "Could not write artist cache", it) }
        }
    }

    @Serializable
    private data class Stored(val version: Int = 3, val artists: List<StoredArtist> = emptyList())

    @Serializable
    data class StoredArtist(
        val key: String,
        val genres: List<String> = emptyList(),
        val genresAt: Long = 0L,
        val image: String? = null,
        val browseId: String? = null,
        val cardAt: Long = 0L,
        val avatarResolvedAt: Long = 0L,
    )

    private const val TAG = "BitChordArtists"
    private const val FILE_NAME = "artist_facts.json"
    private const val USER_AGENT = "BitChord/${BuildConfig.VERSION_NAME}"
    private const val MAX_NAME_LENGTH = 120
    private const val MAX_GENRES_PER_ARTIST = 2
    private const val MAX_ARTISTS = 4_000
    private const val BATCH_CONCURRENCY = 5
    private const val REQUEST_SPACING_MS = 1_500L
    private const val SAVE_INTERVAL_MS = 5_000L
    private const val RETRY_DAYS = 14L
    private val GOOGLE_SIZE_SUFFIX = Regex("""=w\d+-h\d+[^/?]*$""")
    private val GOOGLE_S_SUFFIX = Regex("""=s\d+[^/?]*$""")

    /**
     * Genres whose display name isn't just their words capitalised.
     *
     * Declared before [VOCABULARY] because that is where it is read: an object's
     * properties initialise in source order, and a lookup table consulted by an
     * earlier initialiser is still null when it runs.
     */
    private val SPELLINGS = mapOf(
        "randb" to "R&B",
        "edm" to "EDM",
        "lo fi" to "Lo-Fi",
        "hip hop" to "Hip-Hop",
        "k pop" to "K-Pop",
        "j pop" to "J-Pop",
        "j rock" to "J-Rock",
        "c pop" to "C-Pop",
        "drum and bass" to "Drum & Bass",
        "singer songwriter" to "Singer-Songwriter",
        "post punk" to "Post-Punk",
        "post rock" to "Post-Rock",
        "bossa nova" to "Bossa Nova",
    )

    /**
     * The genres a chart may name, mapped from their normalised form to how they
     * are spelt on screen.
     *
     * A fixed list rather than a heuristic because the failure mode of a
     * heuristic here is silent and permanent: a tag that slips through becomes a
     * row on someone's Replay, and there is no signal anywhere that it was
     * wrong. Adding to this list is cheap; letting it grow itself is not.
     */
    private val VOCABULARY: Map<String, String> = listOf(
        "pop", "rock", "hip hop", "rap", "randb", "soul", "funk", "jazz", "blues",
        "country", "folk", "indie", "indie pop", "indie rock", "alternative",
        "alternative rock", "metal", "heavy metal", "punk", "punk rock", "hardcore",
        "electronic", "house", "deep house", "techno", "trance", "dubstep",
        "drum and bass", "edm", "ambient", "lo fi", "synthpop", "disco",
        "classical", "opera", "soundtrack", "instrumental", "acoustic",
        "reggae", "reggaeton", "dancehall", "ska", "latin", "salsa", "bossa nova",
        "afrobeats", "afrobeat", "k pop", "j pop", "j rock", "c pop",
        "bollywood", "punjabi", "desi", "bhangra", "hindi", "sufi", "ghazal",
        "singer songwriter", "emo", "grunge", "shoegaze", "psychedelic",
        "progressive rock", "hard rock", "garage rock", "post punk", "new wave",
        "gospel", "christian", "world", "experimental", "trap", "drill", "grime",
        "phonk", "hyperpop", "chillout", "downtempo", "jungle", "garage",
        "bluegrass", "americana", "swing", "big band", "motown", "britpop",
        "dream pop", "art pop", "noise", "industrial", "gothic", "doom metal",
        "black metal", "death metal", "thrash metal", "metalcore", "post rock",
        "math rock", "jam band", "surf rock", "rockabilly", "boom bap",
        "cloud rap", "conscious hip hop", "west coast rap", "east coast rap",
    ).associateWith { normalised ->
        SPELLINGS[normalised] ?: normalised.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase(Locale.ROOT) }
        }
    }

    /** Tags that are a genre in [VOCABULARY] under another name. */
    private val ALIASES = mapOf(
        "rnb" to "randb",
        "r and b" to "randb",
        "rhythm and blues" to "randb",
        "contemporary randb" to "randb",
        "hiphop" to "hip hop",
        "hip hop rap" to "hip hop",
        "lofi" to "lo fi",
        "lo fi hip hop" to "lo fi",
        "chillhop" to "lo fi",
        "kpop" to "k pop",
        "jpop" to "j pop",
        "jrock" to "j rock",
        "cpop" to "c pop",
        "korean" to "k pop",
        "dnb" to "drum and bass",
        "drum n bass" to "drum and bass",
        "drumandbass" to "drum and bass",
        "electronica" to "electronic",
        "electro" to "electronic",
        "dance" to "electronic",
        "electropop" to "synthpop",
        "synth pop" to "synthpop",
        "indierock" to "indie rock",
        "indiepop" to "indie pop",
        "alt rock" to "alternative rock",
        "altrock" to "alternative rock",
        "singersongwriter" to "singer songwriter",
        "female vocalists" to "pop",
        "hindi pop" to "bollywood",
        "indian" to "desi",
        "filmi" to "bollywood",
        "afro beats" to "afrobeats",
        "afropop" to "afrobeats",
        "amapiano" to "afrobeats",
        "regueton" to "reggaeton",
        "latin pop" to "latin",
        "trip hop" to "downtempo",
        "nu metal" to "metal",
        "classic rock" to "rock",
        "soft rock" to "rock",
        "pop rock" to "rock",
        "pop punk" to "punk",
        "hardcore punk" to "hardcore",
        "orchestral" to "classical",
        "film score" to "soundtrack",
        "score" to "soundtrack",
        "ost" to "soundtrack",
        "chill" to "chillout",
        "chillwave" to "chillout",
        "worship" to "christian",
        "rap rock" to "rap",
        "gangsta rap" to "rap",
        "underground hip hop" to "hip hop",
    )
}
