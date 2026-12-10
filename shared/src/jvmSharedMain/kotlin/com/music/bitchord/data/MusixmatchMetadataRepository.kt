package com.music.bitchord.data

import com.music.bitchord.data.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TrackExtendedMetadata(
    val description: String? = null,
    val descriptionProvider: String = "musixmatch",
    val genres: List<String> = emptyList(),
    val releaseDate: String? = null,
    val writers: List<String> = emptyList(),
    val producers: List<String> = emptyList(),
    val isrc: String? = null,
)

/** Metadata lookups are optional UI enrichment; failures never interrupt playback. */
object MusixmatchMetadataRepository {
    private const val LOOKUP_TIMEOUT_MS = 5_000L
    private const val SUCCESS_CACHE_MS = 24 * 60 * 60 * 1_000L
    private const val MISS_CACHE_MS = 5 * 60 * 1_000L

    private data class CacheEntry(val value: TrackExtendedMetadata?, val expiresAtMs: Long)
    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    suspend fun load(song: Song): TrackExtendedMetadata? {
        if (song.localUri != null || song.title.isBlank() || song.artist.isBlank()) return null
        val key = song.videoId.takeIf { it.isNotBlank() }
            ?: "${song.title.trim().lowercase(Locale.ROOT)}|${song.artist.trim().lowercase(Locale.ROOT)}"
        cache[key]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let { return it.value }
        return try {
            withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
                locks.computeIfAbsent(key) { Mutex() }.withLock {
                    cache[key]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let { return@withLock it.value }
                    val value = MusixmatchMetadataClient.lookup(song)
                    val ttl = if (value == null) MISS_CACHE_MS else SUCCESS_CACHE_MS
                    cache[key] = CacheEntry(value, System.currentTimeMillis() + ttl)
                    value
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}

/** HTTP/token details are kept separate from the UI repository. */
internal object MusixmatchMetadataClient {
    private const val LOOKUP_TIMEOUT_MS = 5_000L
    private const val BASE_URL = "https://apic-desktop.musixmatch.com/ws/1.1/"
    private const val APP_ID = "web-desktop-app-v1.0"
    private const val TOKEN_TTL_MS = 18 * 60 * 60 * 1_000L
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = HttpClient(OkHttp) {
        engine { preconfigured = Http.transportClient }
        install(HttpTimeout) {
            requestTimeoutMillis = LOOKUP_TIMEOUT_MS
            connectTimeoutMillis = 3_000
            socketTimeoutMillis = LOOKUP_TIMEOUT_MS
        }
    }

    private data class Token(val value: String, val expiresAtMs: Long)
    private data class ApiResponse(val httpStatus: Int, val body: JsonElement?, val apiStatus: Int?)
    private val tokenLock = Mutex()
    private val cookieLock = Any()
    @Volatile private var token: Token? = null
    @Volatile private var cookiePairs: List<String> = emptyList()

    suspend fun lookup(song: Song): TrackExtendedMetadata? {
        val title = cleanTitle(song.title)
        val artist = song.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: song.artist
        val match = requestAuthorized(
            "matcher.track.get",
            mapOf("q_track" to title, "q_artist" to artist, "f_has_lyrics" to "1"),
        ) ?: return null
        val matchedTrack = findNamedObject(match.body, "track") ?: return null
        val commonTrackId = matchedTrack.string("commontrack_id")

        val extra = if (!commonTrackId.isNullOrBlank()) {
            coroutineScope {
                val trackRequest = async {
                    requestAuthorized("track.get", mapOf("commontrack_id" to commonTrackId))
                }
                val meaningRequest = async {
                    requestAuthorized("track.lyrics.mood.get", mapOf("commontrack_id" to commonTrackId))
                }
                trackRequest.await()?.body to meaningRequest.await()?.body
            }
        } else {
            null to null
        }
        val (trackDetails, meaningDetails) = extra
        val track = findNamedObject(trackDetails, "track") ?: matchedTrack
        val description = listOfNotNull(
            descriptionFrom(meaningDetails),
            descriptionFrom(trackDetails),
            descriptionFrom(match.body),
        ).firstOrNull { it.isNotBlank() }

        return TrackExtendedMetadata(
            description = description,
            genres = genres(track),
            releaseDate = formatReleaseDate(track.string("first_release_date")),
            writers = names(track, "writer_list", "writers", "writer"),
            producers = names(track, "producer_list", "producers", "producer"),
            isrc = track.string("track_isrc")?.takeIf { it.isNotBlank() },
        )
    }

    private suspend fun requestAuthorized(endpoint: String, params: Map<String, String>): ApiResponse? {
        var current = getToken() ?: return null
        var response = request(endpoint, params, current) ?: return null
        if (response.httpStatus in setOf(401, 402) || response.apiStatus in setOf(401, 402)) {
            current = refreshRejectedToken(current) ?: return null
            response = request(endpoint, params, current) ?: return null
        }
        if (response.httpStatus !in 200..299 || response.apiStatus?.let { it !in 200..299 } == true) return null
        return response
    }

    private suspend fun getToken(): String? = tokenLock.withLock {
        val now = System.currentTimeMillis()
        token?.takeIf { it.expiresAtMs > now }?.let { return@withLock it.value }
        fetchTokenLocked()
    }

    private suspend fun refreshRejectedToken(rejected: String): String? = tokenLock.withLock {
        val now = System.currentTimeMillis()
        token?.takeIf { it.value != rejected && it.expiresAtMs > now }?.let { return@withLock it.value }
        token = null
        fetchTokenLocked()
    }

    private suspend fun fetchTokenLocked(): String? {
        val response = request(
            endpoint = "token.get",
            params = mapOf("app_id" to APP_ID),
            userToken = null,
        ) ?: return null
        if (response.httpStatus !in 200..299) return null
        val value = findString(response.body, setOf("user_token", "usertoken", "token"))?.takeIf { it.isNotBlank() }
            ?: return null
        token = Token(value, System.currentTimeMillis() + TOKEN_TTL_MS)
        return value
    }

    private suspend fun request(endpoint: String, params: Map<String, String>, userToken: String?): ApiResponse? =
        try {
            val response = client.get(BASE_URL + endpoint) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Accept, "application/json, text/plain, */*")
                header("Referer", "https://www.musixmatch.com/")
                header(HttpHeaders.Origin, "https://www.musixmatch.com")
                cookiePairs.takeIf { it.isNotEmpty() }?.let { header(HttpHeaders.Cookie, it.joinToString("; ")) }
                params.forEach { (name, value) -> parameter(name, value) }
                if (userToken != null) parameter("usertoken", userToken)
            }
            response.headers.getAll(HttpHeaders.SetCookie).orEmpty().forEach(::rememberCookie)
            val body = response.bodyAsText().takeIf { it.isNotBlank() }?.let { raw -> runCatching { json.parseToJsonElement(raw) }.getOrNull() }
            ApiResponse(response.status.value, body, body?.let(::apiStatus))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    private fun rememberCookie(setCookie: String) {
        val pair = setCookie.substringBefore(';').trim().takeIf { '=' in it } ?: return
        val name = pair.substringBefore('=')
        synchronized(cookieLock) {
            cookiePairs = (cookiePairs.filterNot { it.substringBefore('=') == name } + pair)
        }
    }

    private fun cleanTitle(raw: String): String = raw
        .replace(Regex("""\s*\(.*(?:official\s+)?(?:music\s+)?(?:video|audio).*?\)\s*$""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\s*\[.*(?:official\s+)?(?:music\s+)?(?:video|audio).*?\]\s*$""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s*[-–—]\\s*(?:official\\s+)?(?:music\\s+)?(?:video|audio)\\s*$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun findNamedObject(root: JsonElement?, name: String): JsonObject? {
        if (root == null) return null
        if (root is JsonObject) {
            root[name]?.let { (it as? JsonObject)?.let { found -> return found } }
            root.values.forEach { child -> findNamedObject(child, name)?.let { return it } }
        } else if (root is JsonArray) {
            root.forEach { child -> findNamedObject(child, name)?.let { return it } }
        }
        return null
    }

    private fun findString(root: JsonElement?, keys: Set<String>): String? {
        if (root == null) return null
        if (root is JsonObject) {
            root.forEach { (key, value) ->
                if (key.lowercase(Locale.ROOT) in keys) value.primitiveString()?.takeIf { it.isNotBlank() }?.let { return it }
                findString(value, keys)?.let { return it }
            }
        } else if (root is JsonArray) {
            root.forEach { child -> findString(child, keys)?.let { return it } }
        }
        return null
    }

    private fun apiStatus(root: JsonElement): Int? = findString(root, setOf("status_code"))?.toIntOrNull()

    private fun descriptionFrom(root: JsonElement?): String? = findString(
        root,
        setOf("meaning", "description", "track_description", "about", "song_meaning", "lyric_summary", "track_comment"),
    )?.trim()?.takeIf { it.isNotBlank() }

    private fun genres(track: JsonObject): List<String> {
        val genreRoot = track["primary_genres"] ?: return emptyList()
        val list = (genreRoot as? JsonObject)?.get("music_genre_list") as? JsonArray ?: return emptyList()
        return list.mapNotNull { item ->
            val genre = (item as? JsonObject)?.get("music_genre") as? JsonObject
            genre?.string("music_genre_name_extended")?.takeIf { it.isNotBlank() }
                ?: genre?.string("music_genre_name")?.takeIf { it.isNotBlank() }
        }.distinct()
    }

    private fun names(track: JsonObject, vararg fields: String): List<String> {
        val values = fields.firstNotNullOfOrNull { track[it] } ?: return emptyList()
        return collectNames(values).distinct()
    }

    private fun collectNames(element: JsonElement): List<String> = when (element) {
        is JsonPrimitive -> listOfNotNull(element.contentOrNull?.takeIf { it.isNotBlank() })
        is JsonArray -> element.flatMap(::collectNames)
        is JsonObject -> {
            val name = findString(element, setOf("writer_name", "producer_name", "name", "artist_name"))
            if (name != null) listOf(name) else element.values.flatMap(::collectNames)
        }
        else -> emptyList()
    }

    private fun formatReleaseDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(raw.take(10)).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)) }.getOrNull()
            ?: runCatching { YearMonth.parse(raw.take(7)).format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)) }.getOrNull()
            ?: raw.take(4).takeIf { it.all(Char::isDigit) && it.length == 4 }
        return date?.lowercase(Locale.ROOT) ?: raw
    }

    private fun JsonObject.string(key: String): String? = this[key]?.primitiveString()
    private fun JsonElement.primitiveString(): String? = runCatching { jsonPrimitive.contentOrNull }.getOrNull()
}
