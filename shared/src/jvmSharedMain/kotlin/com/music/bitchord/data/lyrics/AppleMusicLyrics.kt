package com.music.bitchord.data.lyrics

import com.music.bitchord.data.Http
import com.music.bitchord.data.canvas.AppleMusicTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.util.Locale
import kotlin.math.abs

/**
 * Apple Music lyrics provider modeled after `apple-music.sflx` (`Mornye`):
 *
 * 1. Resolves the exact Apple Music catalog track (`trackId`, `isrc`, canonical
 *    `name`/`artistName`/`albumName`, `durationInMillis`) using the anonymous web
 *    player developer token from [AppleMusicTokenProvider].
 * 2. Fetches Apple Music's syllable-synced TTML for that exact recording (via
 *    [LrcRed] / [BiniLyrics] by ISRC, falling back to [BetterLyrics] with the
 *    canonical Apple Music metadata when no ISRC hit is available).
 */
object AppleMusicLyrics {

    private const val AMP_BASE = "https://amp-api.music.apple.com/v1/catalog"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val storefront: String by lazy {
        Locale.getDefault().country.takeIf { it.length == 2 }?.lowercase(Locale.ROOT) ?: "us"
    }

    private data class AppleTrackMatch(
        val id: String,
        val name: String,
        val artistName: String,
        val albumName: String?,
        val durationMs: Long,
        val isrc: String?,
        val hasLyrics: Boolean?,
    )

    suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
        get: suspend (String) -> String? = { lyricsGet(it) },
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        val match = findBestTrack(title, artist, album, durationMs)
        val resolvedIsrc = match?.isrc ?: isrc?.takeIf { it.isNotBlank() }

        if (!resolvedIsrc.isNullOrBlank()) {
            LrcRed.lyrics(
                title = match?.name ?: title,
                artist = match?.artistName ?: artist,
                durationMs = match?.durationMs ?: durationMs,
                isrc = resolvedIsrc,
                get = get,
            )?.takeIf(::isValidLyrics)?.let { return@withContext it }

            val hit = BiniLyrics.identify(
                title = match?.name ?: title,
                artist = match?.artistName ?: artist,
                durationMs = match?.durationMs ?: durationMs,
                album = match?.albumName ?: album,
                isrc = resolvedIsrc,
            )
            if (hit != null) {
                BiniLyrics.lyricsFor(hit, get)?.lines
                    ?.takeIf(::isValidLyrics)
                    ?.let { return@withContext it }
            }
        }

        if (match != null && match.hasLyrics != false) {
            BetterLyrics.lyrics(
                title = match.name,
                artist = match.artistName,
                durationMs = match.durationMs.takeIf { it > 0L } ?: durationMs,
                album = match.albumName ?: album,
            )?.takeIf(::isValidLyrics)?.let { return@withContext it }
        }

        null
    }

    private fun findBestTrack(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): AppleTrackMatch? {
        val term = "$title $artist".trim()
        if (term.isBlank()) return null

        var bearer = AppleMusicTokenProvider.token() ?: return null
        var retried = false

        while (true) {
            val url = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", term)
                .addQueryParameter("types", "songs")
                .addQueryParameter("limit", "10")
                .build()

            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $bearer")
                .header("Origin", "https://music.apple.com")
                .header("Referer", "https://music.apple.com/")
                .header("User-Agent", USER_AGENT)
                .build()

            val (code, body) = runCatching {
                Http.client.newCall(req).execute().use { res ->
                    res.code to if (res.isSuccessful) res.body?.string() else null
                }
            }.getOrDefault(-1 to null)

            if (code == 401 && !retried) {
                AppleMusicTokenProvider.invalidateToken(bearer)
                bearer = AppleMusicTokenProvider.token() ?: return null
                retried = true
                continue
            }

            if (body == null) return null
            val root = runCatching { lyricsJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val songs = root["results"]?.jsonObject
                ?.get("songs")?.jsonObject
                ?.get("data")?.jsonArray
                ?.mapNotNull { it as? JsonObject }
                .orEmpty()
            return selectBestMatch(songs, title, artist, album, durationMs)
        }
    }

    private fun selectBestMatch(
        items: List<JsonObject>,
        wantTitle: String,
        wantArtist: String,
        wantAlbum: String?,
        wantDurationMs: Long,
    ): AppleTrackMatch? {
        val normTitle = normalize(wantTitle)
        val normArtist = normalize(wantArtist)
        val normAlbum = wantAlbum?.let(::normalize).orEmpty()

        var best: AppleTrackMatch? = null
        var bestScore = Int.MIN_VALUE

        for (item in items) {
            val id = item["id"]?.jsonPrimitive?.contentOrNull ?: continue
            val attrs = item["attributes"]?.jsonObject ?: continue
            val name = attrs["name"]?.jsonPrimitive?.contentOrNull ?: continue
            val artistName = attrs["artistName"]?.jsonPrimitive?.contentOrNull ?: continue
            val albumName = attrs["albumName"]?.jsonPrimitive?.contentOrNull
            val durationMs = attrs["durationInMillis"]?.jsonPrimitive?.longOrNull ?: 0L
            val isrc = attrs["isrc"]?.jsonPrimitive?.contentOrNull
            val hasLyrics = attrs["hasLyrics"]?.jsonPrimitive?.booleanOrNull

            if (wantDurationMs > 0L && durationMs > 0L && abs(durationMs - wantDurationMs) > 20_000L) {
                continue
            }

            var score = 0
            val gotTitle = normalize(name)
            val gotArtist = normalize(artistName)
            when {
                gotTitle == normTitle -> score += 40
                gotTitle.contains(normTitle) || normTitle.contains(gotTitle) -> score += 20
                else -> continue
            }
            if (gotArtist == normArtist || gotArtist.contains(normArtist) || normArtist.contains(gotArtist)) {
                score += 30
            }
            if (normAlbum.isNotBlank() && !albumName.isNullOrBlank()) {
                val gotAlbum = normalize(albumName)
                if (gotAlbum == normAlbum || gotAlbum.contains(normAlbum)) score += 15
            }
            if (wantDurationMs > 0L && durationMs > 0L) {
                val diff = abs(durationMs - wantDurationMs)
                score += when {
                    diff <= 2_000L -> 15
                    diff <= 5_000L -> 8
                    else -> 0
                }
            }
            if (hasLyrics == true) score += 5

            if (score > bestScore) {
                bestScore = score
                best = AppleTrackMatch(
                    id = id,
                    name = name,
                    artistName = artistName,
                    albumName = albumName,
                    durationMs = durationMs,
                    isrc = isrc,
                    hasLyrics = hasLyrics,
                )
            }
        }
        return best
    }

    private fun isValidLyrics(lines: List<LyricLine>): Boolean {
        val sung = lines.filter { !it.isGap && it.text.isNotBlank() }
        if (sung.isEmpty()) return false
        val totalChars = sung.sumOf { it.text.length }
        if (sung.size <= 2 && totalChars > 350) return false
        return true
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ")
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
