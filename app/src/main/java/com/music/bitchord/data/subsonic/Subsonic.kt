package com.music.bitchord.data.subsonic

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.music.bitchord.data.Http
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Self-hosted music server client via the (Open)Subsonic REST API:
 * Navidrome, Gonic, Airsonic, Nextcloud Music, LMS, and compatible servers.
 *
 * Authentication uses Subsonic's salted token scheme (`md5(password + salt)`
 * with a random 12-byte hex salt). The plaintext password is never stored;
 * only `url`, `user`, `token`, `salt`, and `serverType` are persisted in
 * private [SharedPreferences].
 *
 * Streams use `format=raw` so FLAC and hi-res files play untouched.
 */
object Subsonic {
    const val PREFIX = "subsonic:"
    const val ALBUM_PAGE_PREFIX = "subsonic:album:"
    const val PLAYLIST_PAGE_PREFIX = "subsonic:playlist:"
    const val ARTIST_PAGE_PREFIX = "subsonic:artist:"
    private const val COVER_PREFIX = "subsonic://cover/"
    private const val API_VERSION = "1.16.1"
    private const val CLIENT = "SoundChord"
    private const val PREFS_NAME = "subsonic"

    data class Server(
        val url: String,
        val user: String,
        val token: String,
        val salt: String,
        val serverType: String?,
    )

    data class Album(
        val id: String,
        val name: String,
        val artist: String,
        val artistId: String?,
        val cover: String?,
        val songCount: Int,
        val year: Int?,
    )

    data class Artist(
        val id: String,
        val name: String,
        val cover: String?,
        val albumCount: Int,
    )

    data class Playlist(
        val id: String,
        val name: String,
        val songCount: Int,
        val cover: String?,
    )

    data class Results(
        val artists: List<Artist>,
        val albums: List<Album>,
        val songs: List<Song>,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private var prefs: SharedPreferences? = null
    private val _server = MutableStateFlow<Server?>(null)
    val server: StateFlow<Server?> = _server.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        val url = p.getString(K_URL, null)
        val user = p.getString(K_USER, null)
        val token = p.getString(K_TOKEN, null)
        val salt = p.getString(K_SALT, null)
        if (!url.isNullOrBlank() && !user.isNullOrBlank() && !token.isNullOrBlank() && !salt.isNullOrBlank()) {
            _server.value = Server(
                url = url,
                user = user,
                token = token,
                salt = salt,
                serverType = p.getString(K_TYPE, null),
            )
        }
    }

    fun isSubsonic(id: String): Boolean = id.startsWith(PREFIX)

    /**
     * Connects to [address] (if no scheme is provided, tries `https://` first and
     * falls back to `http://` for LAN servers), validates credentials with `/rest/ping`,
     * and persists the salted token.
     */
    suspend fun connect(
        address: String,
        user: String,
        password: String,
    ): Result<Server> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = user.trim()
            require(cleanUser.isNotEmpty()) { "Username is required" }
            require(password.isNotEmpty()) { "Password is required" }

            val salt = randomSalt()
            val token = md5(password + salt)
            val candidates = baseUrls(address)
            require(candidates.isNotEmpty()) { "Invalid server address" }

            var lastError: Throwable? = null
            for (base in candidates) {
                val trial = Server(base, cleanUser, token, salt, null)
                val pinged = runCatching { call(trial, "ping") }
                if (pinged.isSuccess) {
                    val body = pinged.getOrThrow()
                    val connected = trial.copy(serverType = body["type"].string())
                    saveServer(connected)
                    _server.value = connected
                    return@runCatching connected
                }
                lastError = pinged.exceptionOrNull()
            }
            throw lastError ?: IOException("Couldn't reach the server")
        }
    }

    /** Runs `/rest/ping` against the currently connected server. */
    suspend fun ping(): Result<Server> = withContext(Dispatchers.IO) {
        runCatching {
            val current = _server.value ?: throw IOException("No music server connected")
            val body = call(current, "ping")
            val detectedType = body["type"].string() ?: current.serverType
            val updated = if (detectedType != current.serverType) {
                current.copy(serverType = detectedType).also {
                    saveServer(it)
                    _server.value = it
                }
            } else {
                current
            }
            updated
        }
    }

    fun disconnect() {
        prefs?.edit { clear() }
        _server.value = null
    }

    suspend fun albums(type: String = "newest", size: Int = 40): List<Album> =
        get("getAlbumList2", "type" to type, "size" to size.toString())["albumList2"]
            .obj()["album"].list().map(::album)

    suspend fun album(id: String): Pair<Album, List<Song>> {
        val a = get("getAlbum", "id" to id)["album"].obj()
        return album(a) to a["song"].list().map(::song)
    }

    suspend fun artists(): List<Artist> =
        get("getArtists")["artists"].obj()["index"].list()
            .flatMap { it.obj()["artist"].list() }
            .map(::artist)

    suspend fun artist(id: String): Pair<Artist, List<Album>> {
        val a = get("getArtist", "id" to id)["artist"].obj()
        return artist(a) to a["album"].list().map(::album)
    }

    suspend fun topSongs(artistName: String, count: Int = 20): List<Song> =
        get("getTopSongs", "artist" to artistName, "count" to count.toString())["topSongs"]
            .obj()["song"].list().map(::song)

    suspend fun playlists(): List<Playlist> =
        get("getPlaylists")["playlists"].obj()["playlist"].list().map(::playlist)

    suspend fun playlist(id: String): Pair<Playlist, List<Song>> {
        val p = get("getPlaylist", "id" to id)["playlist"].obj()
        return playlist(p) to p["entry"].list().map(::song)
    }

    suspend fun randomSongs(size: Int = 50): List<Song> =
        get("getRandomSongs", "size" to size.toString())["randomSongs"]
            .obj()["song"].list().map(::song)

    suspend fun search(query: String): Results {
        val r = get(
            "search3",
            "query" to query,
            "artistCount" to "10",
            "albumCount" to "20",
            "songCount" to "50",
        )["searchResult3"].obj()
        return Results(
            artists = r["artist"].list().map(::artist),
            albums = r["album"].list().map(::album),
            songs = r["song"].list().map(::song),
        )
    }

    /** Raw stream URL (`format=raw`) so FLAC and hi-res files play without transcoding. */
    fun streamUrl(songId: String): String? {
        val s = _server.value ?: return null
        return url(s, "stream", "id" to songId.removePrefix(PREFIX), "format" to "raw").toString()
    }

    /** Direct cover art URL for [coverArtId] at [size] px. */
    fun coverUrl(coverArtId: String, size: Int = 600): String? {
        val s = _server.value ?: return null
        return url(s, "getCoverArt", "id" to coverArtId, "size" to size.toString()).toString()
    }

    /** Credential-free cover reference (`subsonic://cover/<id>`). */
    fun coverRef(coverId: String?): String? =
        coverId?.takeIf { it.isNotBlank() }?.let { "$COVER_PREFIX$it" }

    fun isCoverRef(url: String?): Boolean = url?.startsWith(COVER_PREFIX) == true

    fun resolveCover(url: String?, size: Int = 600): String? {
        if (!isCoverRef(url)) return url
        return coverUrl(url!!.removePrefix(COVER_PREFIX), size)
    }

    fun host(): String? = _server.value?.url?.toHttpUrlOrNull()?.host

    /** Tells the server a track is playing ([submission] false) or finished playing. */
    suspend fun scrobble(
        songId: String,
        timeMs: Long = System.currentTimeMillis(),
        submission: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        val s = _server.value ?: return@withContext
        val id = songId.removePrefix(PREFIX)
        runCatching {
            call(s, "scrobble", "id" to id, "time" to timeMs.toString(), "submission" to submission.toString())
        }
    }

    private suspend fun get(method: String, vararg params: Pair<String, String>): JsonObject = withContext(Dispatchers.IO) {
        val s = _server.value ?: throw IOException("No music server connected")
        call(s, method, *params)
    }

    private fun saveServer(server: Server) {
        prefs?.edit {
            putString(K_URL, server.url)
            putString(K_USER, server.user)
            putString(K_TOKEN, server.token)
            putString(K_SALT, server.salt)
            putString(K_TYPE, server.serverType)
        }
    }

    private fun call(s: Server, method: String, vararg params: Pair<String, String>): JsonObject {
        val request = Request.Builder().url(url(s, method, *params)).build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server answered HTTP ${response.code}")
            return parse(response.body?.string().orEmpty())
        }
    }

    internal fun parse(text: String): JsonObject {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: throw IOException("Not a valid Subsonic server response")
        val body = (root["subsonic-response"] as? JsonObject)
            ?: throw IOException("Missing subsonic-response")
        if (body["status"].string() != "ok") {
            val error = body["error"] as? JsonObject
            val code = (error?.get("code") as? JsonPrimitive)?.intOrNull
            val message = error?.get("message").string() ?: "Request failed"
            throw IOException(if (code == 40) "Wrong username or password" else message)
        }
        return body
    }

    internal fun url(s: Server, method: String, vararg params: Pair<String, String>): HttpUrl {
        val base = s.url.toHttpUrlOrNull() ?: throw IOException("Bad server address")
        return base.newBuilder()
            .addPathSegment("rest")
            .addPathSegment(method)
            .addQueryParameter("u", s.user)
            .addQueryParameter("t", s.token)
            .addQueryParameter("s", s.salt)
            .addQueryParameter("v", API_VERSION)
            .addQueryParameter("c", CLIENT)
            .addQueryParameter("f", "json")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()
    }

    internal fun baseUrls(address: String): List<String> {
        val trimmed = address.trim().trimEnd('/')
        if (trimmed.isEmpty()) return emptyList()
        val tries = if ("://" in trimmed) {
            listOf(trimmed)
        } else {
            listOf("https://$trimmed", "http://$trimmed")
        }
        return tries.mapNotNull { it.toHttpUrlOrNull()?.toString()?.trimEnd('/') }
    }

    internal fun md5(text: String): String =
        MessageDigest.getInstance("MD5")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun randomSalt(): String {
        val bytes = ByteArray(12).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    internal fun song(e: JsonElement): Song {
        val o = e.obj()
        val seconds = o["duration"].long()
        return Song(
            videoId = PREFIX + o["id"].string().orEmpty(),
            title = o["title"].string().orEmpty(),
            artist = o["artist"].string().orEmpty(),
            thumbnailUrl = coverRef(o["coverArt"].string()),
            durationText = seconds?.let(::formatDurationSeconds),
            albumName = o["album"].string(),
        )
    }

    private fun album(e: JsonElement): Album {
        val o = e.obj()
        return Album(
            id = o["id"].string().orEmpty(),
            name = o["name"].string() ?: o["title"].string().orEmpty(),
            artist = o["artist"].string().orEmpty(),
            artistId = o["artistId"].string(),
            cover = coverRef(o["coverArt"].string()),
            songCount = o["songCount"].int() ?: 0,
            year = o["year"].int(),
        )
    }

    private fun artist(e: JsonElement): Artist {
        val o = e.obj()
        return Artist(
            id = o["id"].string().orEmpty(),
            name = o["name"].string().orEmpty(),
            cover = coverRef(o["coverArt"].string()),
            albumCount = o["albumCount"].int() ?: 0,
        )
    }

    private fun playlist(e: JsonElement): Playlist {
        val o = e.obj()
        return Playlist(
            id = o["id"].string().orEmpty(),
            name = o["name"].string().orEmpty(),
            songCount = o["songCount"].int() ?: 0,
            cover = coverRef(o["coverArt"].string()),
        )
    }

    private fun formatDurationSeconds(seconds: Long): String {
        val total = seconds.coerceAtLeast(0L)
        val hours = total / 3600L
        val minutes = (total % 3600L) / 60L
        val secs = total % 60L
        return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, secs) else "%d:%02d".format(minutes, secs)
    }

    private fun JsonElement?.obj(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())

    /** Subsonic's JSON gives a lone child as an object rather than a one-item list. */
    private fun JsonElement?.list(): List<JsonElement> = when (this) {
        is JsonArray -> this
        is JsonObject -> listOf(this)
        else -> emptyList()
    }

    private fun JsonElement?.string(): String? =
        (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.int(): Int? =
        (this as? JsonPrimitive)?.intOrNull

    private fun JsonElement?.long(): Long? =
        (this as? JsonPrimitive)?.longOrNull

    private const val K_URL = "url"
    private const val K_USER = "user"
    private const val K_TOKEN = "token"
    private const val K_SALT = "salt"
    private const val K_TYPE = "type"
}

/** Shared UI bridge between FrostedMenus' native top-bar/menu and MelodicServerLibraryScreen. */
object SubsonicLibraryUiBridge {
    val searchOpen = MutableStateFlow(false)
    val gridView = MutableStateFlow(false)
    val albumFilter = MutableStateFlow("recent")
    val sortOrder = MutableStateFlow(0)
    val reloadTrigger = MutableStateFlow(0)

    fun toggleSearch() { searchOpen.value = !searchOpen.value }
    fun closeSearch() { searchOpen.value = false }
    fun toggleGridView() { gridView.value = !gridView.value }
    fun setAlbumFilter(filter: String) { albumFilter.value = filter }
    fun setSortOrder(order: Int) { sortOrder.value = order }
    fun reload() { reloadTrigger.value++ }
}
