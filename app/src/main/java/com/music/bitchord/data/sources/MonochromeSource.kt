package com.music.bitchord.data.sources

import android.util.Log
import com.music.bitchord.data.Http
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.RemoteFeatureFlags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import kotlin.concurrent.thread

private const val TAG = "BitChord"

/**
 * Built-in Monochrome lossless FLAC source controlled by [RemoteFeatureFlags.monochromeConfig],
 * with optional user-configured mirror override in [AppSettings.monochromeCustomUrl].
 *
 * Supports `conductor` (API v2), `streamer`, and `relay` modes using OkHttp + kotlinx.serialization.
 * If a server responds 401 (Turnstile verification required), returns unavailable/null so
 * [SourceResolver] falls back to the next source without opening an interactive WebView.
 */
class MonochromeSource(
    override val config: SourceConfig,
) : MusicSource, SourceRegistry.ConfigBacked {

    internal enum class Kind {
        Conductor,
        Streamer,
        Relay;

        companion object {
            fun fromConfig(raw: String): Kind = when (raw.trim().lowercase(Locale.ROOT)) {
                "streamer" -> Streamer
                "relay" -> Relay
                else -> Conductor
            }
        }
    }

    internal data class FlacInfo(val bitDepth: Int, val sampleRateHz: Int) {
        val hiRes: Boolean get() = bitDepth > 16 || sampleRateHz > 48_000
    }

    private val json = Json { ignoreUnknownKeys = true }

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.MONOCHROME
    override val displayName: String get() = config.label.ifBlank { SourceKind.MONOCHROME.label }

    private fun isRemotelyEnabled(): Boolean = RemoteFeatureFlags.monochromeConfig.value.enabled

    private fun activeEndpoint(): Pair<String, Kind>? {
        if (!isRemotelyEnabled()) return null
        val remote = RemoteFeatureFlags.monochromeConfig.value
        val custom = AppSettings.monochromeCustomUrl.value.trim().trimEnd('/')
        val base = (if (custom.isNotEmpty()) custom else remote.baseUrl.trim().trimEnd('/'))
            .let { if ("://" in it) it else "https://$it" }
            .trimEnd('/')
        if (base.isBlank()) return null
        return base to Kind.fromConfig(remote.kind)
    }

    override suspend fun health(): SourceHealth = withContext(Dispatchers.IO) {
        val (base, serverKind) = activeEndpoint()
            ?: return@withContext SourceHealth.Unreachable("Disabled")
        val url = searchUrl(base, serverKind, "test", 1)
        val req = buildRequest(url, serverKind)
        runCatching {
            Http.client.newCall(req).execute().use { res ->
                when {
                    res.isSuccessful -> SourceHealth.Ok(serverKind.name)
                    res.code == 401 || res.code == 403 -> SourceHealth.Rejected("Verification required (${res.code})")
                    else -> SourceHealth.Unreachable("HTTP ${res.code}")
                }
            }
        }.getOrElse { SourceHealth.Unreachable(it.message ?: "Unreachable") }
    }

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
    ): List<Song> = withContext(Dispatchers.IO) {
        val (base, serverKind) = activeEndpoint() ?: return@withContext emptyList()
        if (request != null && request !is StreamRequest.Lossless) {
            return@withContext emptyList()
        }
        val url = searchUrl(base, serverKind, query, limit.coerceIn(1, 25))
        val req = buildRequest(url, serverKind)
        val body = runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(LOG_TAG, "search HTTP ${res.code} for url=$url")
                    TrackLog.w(TAG, "  ✗ Monochrome search HTTP ${res.code}")
                    return@withContext emptyList()
                }
                res.body?.string()
            }
        }.getOrElse {
            Log.w(LOG_TAG, "search exception for url=$url: ${it.message}", it)
            TrackLog.w(TAG, "  ✗ Monochrome search failed: ${it.message}")
            return@withContext emptyList()
        } ?: return@withContext emptyList()

        parseTracks(serverKind, body).take(limit).map { row ->
            Song(
                videoId = SourceRegistry.trackKey(config.id, row.id),
                title = row.title,
                artist = row.artist,
                albumName = row.album,
                thumbnailUrl = row.artworkUrl,
                durationText = row.durationMs?.let { ms ->
                    val totalSec = (ms / 1000L).toInt().coerceAtLeast(0)
                    String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60)
                },
                sourceQuality = "LOSSLESS",
            )
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? = withContext(Dispatchers.IO) {
        if (request !is StreamRequest.Lossless) return@withContext null
        val (base, serverKind) = activeEndpoint() ?: return@withContext null

        when (serverKind) {
            Kind.Conductor -> openConductor(base, trackId)
            Kind.Streamer -> openStreamer(base, trackId)
            Kind.Relay -> openRelay(base, trackId)
        }
    }

    private fun openConductor(base: String, trackId: String): SourceStream? {
        var failedRid: String? = null
        for (attempt in 0 until MAX_PLAY_ATTEMPTS) {
            val currentFailed = failedRid
            val query = buildString {
                append("q=lossless")
                if (!currentFailed.isNullOrEmpty()) append("&failed=").append(enc(currentFailed))
            }
            val playUrl = "$base/v2/play/${enc(trackId)}?$query"
            val playReq = buildRequest(playUrl, Kind.Conductor)
            val playBody = runCatching {
                Http.client.newCall(playReq).execute().use { res ->
                    if (res.code == 401 || res.code == 403 || res.code == 404 || res.code == 429) {
                        Log.w(LOG_TAG, "/v2/play HTTP ${res.code} for trackId=$trackId url=$playUrl")
                        TrackLog.w(TAG, "  ✗ Monochrome conductor HTTP ${res.code} for $trackId")
                        return null
                    }
                    if (!res.isSuccessful) {
                        Log.w(LOG_TAG, "/v2/play failed HTTP ${res.code} for trackId=$trackId url=$playUrl")
                        return null
                    }
                    res.body?.string()
                }
            }.getOrElse {
                Log.w(LOG_TAG, "/v2/play exception for trackId=$trackId: ${it.message}", it)
                null
            } ?: return null

            val root = runCatching { json.parseToJsonElement(playBody) as? JsonObject }.getOrNull() ?: return null
            val rawUrl = root.string("url")?.takeIf { it.isNotBlank() } ?: return null
            val audioUrl = resolveUrl(base, rawUrl) ?: return null
            val rid = root.string("rid")?.takeIf { it.isNotBlank() }

            val startedAt = System.currentTimeMillis()
            val headBytes = probeFlacHead(audioUrl)
            val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            val info = headBytes?.let(::parseFlacInfo)

            if (info != null) {
                if (rid != null) reportPlay(base, rid, ok = true, ms = elapsedMs, lossless = true)
                return SourceStream(
                    url = audioUrl,
                    format = StreamFormat(
                        codec = "flac",
                        sampleRateHz = info.sampleRateHz,
                        bitDepth = info.bitDepth,
                    ),
                )
            }

            if (rid != null) reportPlay(base, rid, ok = false, ms = elapsedMs, lossless = false)
            if (rid == null) return null
            failedRid = rid
        }
        return null
    }

    private fun openStreamer(base: String, trackId: String): SourceStream? {
        val url = "$base/track/${enc(trackId)}"
        val head = probeFlacHead(url) ?: return null
        val info = parseFlacInfo(head) ?: return null
        return SourceStream(
            url = url,
            format = StreamFormat(
                codec = "flac",
                sampleRateHz = info.sampleRateHz,
                bitDepth = info.bitDepth,
            ),
        )
    }

    private fun openRelay(base: String, trackId: String): SourceStream? {
        val req = Request.Builder()
            .url("$base/s/${enc(trackId)}?q=flac")
            .header("Accept", "application/json")
            .header("X-Relay-Client", RELAY_CLIENT)
            .header("Range", HEAD_RANGE)
            .build()
        return runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val link = res.header("X-Relay-Stream") ?: return null
                val resolved = resolveUrl(base, link) ?: return null
                val bytes = res.body?.bytes()
                val info = bytes?.let(::parseFlacInfo) ?: FlacInfo(16, 44_100)
                SourceStream(
                    url = resolved,
                    format = StreamFormat(
                        codec = "flac",
                        sampleRateHz = info.sampleRateHz,
                        bitDepth = info.bitDepth,
                    ),
                )
            }
        }.getOrNull()
    }

    private fun probeFlacHead(url: String): ByteArray? {
        val req = Request.Builder()
            .url(url)
            .header("Range", HEAD_RANGE)
            .build()
        return runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(LOG_TAG, "probeFlacHead HTTP ${res.code} for url=$url")
                    return null
                }
                res.body?.bytes()
            }
        }.getOrElse {
            Log.w(LOG_TAG, "probeFlacHead exception for url=$url: ${it.message}", it)
            null
        }
    }

    private fun reportPlay(base: String, rid: String, ok: Boolean, ms: Long, lossless: Boolean) {
        val payload = buildJsonObject {
            put("ok", ok)
            put("ms", ms)
            put("lossless", lossless)
        }.toString()
        thread(name = "MonochromeReport", isDaemon = true) {
            runCatching {
                val req = Request.Builder()
                    .url("$base/v2/report/${enc(rid)}")
                    .post(payload.toRequestBody("text/plain".toMediaType()))
                    .build()
                Http.client.newCall(req).execute().close()
            }
        }
    }

    private fun searchUrl(base: String, kind: Kind, query: String, limit: Int): String = when (kind) {
        Kind.Conductor -> "$base/catalog/search/tracks?q=${enc(query)}&limit=$limit"
        Kind.Streamer -> "$base/search/tracks?q=${enc(query)}&limit=$limit"
        Kind.Relay -> "$base/search?q=${enc(query)}&n=$limit"
    }

    private fun buildRequest(url: String, kind: Kind): Request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .apply {
            if (kind == Kind.Relay) header("X-Relay-Client", RELAY_CLIENT)
        }
        .build()

    private data class ParsedRow(
        val id: String,
        val title: String,
        val artist: String,
        val album: String?,
        val artworkUrl: String?,
        val durationMs: Long?,
    )

    private fun parseTracks(kind: Kind, text: String): List<ParsedRow> {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
        val array = when (kind) {
            Kind.Conductor, Kind.Streamer -> root["tracks"] as? JsonArray
            Kind.Relay -> root["data"] as? JsonArray
        } ?: return emptyList()

        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            if (kind != Kind.Relay && (obj["playable"] as? JsonPrimitive)?.booleanOrNull == false) {
                return@mapNotNull null
            }
            val id = obj.string("trackId") ?: obj.string("id") ?: return@mapNotNull null
            val title = obj.string("title") ?: return@mapNotNull null

            val artist = when (kind) {
                Kind.Relay -> obj.string("artist")?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                Kind.Conductor, Kind.Streamer -> {
                    val names = (obj["artistNames"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
                        ?.takeIf { it.isNotEmpty() }
                        ?: (obj["artists"] as? JsonArray)
                            ?.mapNotNull { el ->
                                (el as? JsonObject)?.let { it.string("displayName") ?: it.string("name") }
                                    ?.takeIf(String::isNotBlank)
                            }
                            .orEmpty()
                    names.joinToString(", ").ifBlank { "Unknown Artist" }
                }
            }

            val rawDuration = (obj["duration"] as? JsonPrimitive)?.longOrNull
            val durationMs = rawDuration?.let { d ->
                if (kind == Kind.Relay) d * 1000L else if (d > 10_000L) d else d * 1000L
            }

            val album = obj.string("albumTitle")
                ?: (obj["album"] as? JsonObject)?.string("title")
                ?: obj.string("album")

            val artwork = obj.string("coverUrl")
                ?: obj.string("artworkUrl")
                ?: obj.string("cover")

            ParsedRow(
                id = id,
                title = title,
                artist = artist,
                album = album?.takeIf { it.isNotBlank() },
                artworkUrl = artwork?.takeIf { it.isNotBlank() },
                durationMs = durationMs,
            )
        }
    }

    internal fun parseFlacInfo(bytes: ByteArray): FlacInfo? {
        if (bytes.size < 4 || bytes.copyOfRange(0, 4).decodeToString() != "fLaC") return null
        if (bytes.size < 4 + 4 + 18) return FlacInfo(16, 44_100)
        val b = bytes.copyOfRange(8, 26).map { it.toInt() and 0xff }
        val sampleRate = (b[10] shl 12) or (b[11] shl 4) or (b[12] shr 4)
        val bits = (((b[12] and 0x01) shl 4) or (b[13] shr 4)) + 1
        return if (sampleRate in 8_000..768_000 && bits in 8..32) {
            FlacInfo(bits, sampleRate)
        } else {
            FlacInfo(16, 44_100)
        }
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun resolveUrl(base: String, target: String): String? =
        runCatching { URI("$base/").resolve(target).toString() }.getOrNull()

    private fun enc(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    companion object {
        private const val LOG_TAG = "MonochromeSource"
        private const val MAX_PLAY_ATTEMPTS = 3
        private const val HEAD_RANGE = "bytes=0-41"
        private const val RELAY_CLIENT = "relay/2"
    }
}
