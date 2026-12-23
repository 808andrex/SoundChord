package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.atomic.AtomicReference

/**
 * Syllable-timed lyrics from YouLyPlus (Lyrics+ v2 backend with multi-catalogue
 * aggregation: LyricsPlus, Musixmatch, Spotify, QQ Music, and Apple Music as
 * fallback). Reuses [LyricsPlus.Response] and [LyricsPlus.parse] for syllable
 * merging, duet alignment, and instrumental gaps.
 */
object YouLyPlus {

    private val MIRRORS = listOf(
        "https://lyricsplus.binimum.org",
        "https://lyricsplus.atomix.one",
        "https://lyricsplus.prjktla.my.id",
        "https://lyricsplus.prjktla.workers.dev",
        "https://lyricsplus-seven.vercel.app",
        "https://lyrics-plus-backend.vercel.app",
    )

    // Apple Music sits last so its spoken "track by track" commentaries never
    // preempt real lyrics from LyricsPlus / Musixmatch / Spotify / QQ.
    private const val PRIMARY_SOURCES = "lyricsplus,musixmatch,spotify,qq"
    private const val FALLBACK_SOURCES = "lyricsplus,musixmatch,spotify,qq,apple"
    private val COMMENTARY_MARKER = Regex(
        """(?i)(?:track by track|saludos a toda la familia de apple music|presentarles mi proyecto)""",
    )
    private val lastGood = AtomicReference<String?>(null)

    suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
    ): List<LyricLine>? = coroutineScope {
        val hosts = lastGood.get()
            ?.let { listOf(it) + MIRRORS.filterNot { mirror -> mirror == it } }
            ?: MIRRORS

        val pending = hosts.map { host ->
            host to async(Dispatchers.IO) { fetch(host, title, artist, durationMs, album, isrc) }
        }.toMutableList()

        try {
            while (pending.isNotEmpty()) {
                val (host, lines) = select {
                    pending.forEach { (host, job) -> job.onAwait { host to it } }
                }
                pending.removeAll { it.first == host }
                if (!lines.isNullOrEmpty()) {
                    lastGood.set(host)
                    return@coroutineScope lines
                }
            }
            null
        } finally {
            pending.forEach { it.second.cancel() }
        }
    }

    private suspend fun fetch(
        host: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        isrc: String?,
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        fetchWithSources(host, title, artist, durationMs, album, isrc, PRIMARY_SOURCES)
            ?: fetchWithSources(host, title, artist, durationMs, album, isrc, FALLBACK_SOURCES)
    }

    private fun fetchWithSources(
        host: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        isrc: String?,
        sourcesParam: String,
    ): List<LyricLine>? {
        val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .addQueryParameter("artist", artist)
            .addQueryParameter("source", sourcesParam)
            .apply {
                val seconds = durationMs / 1000
                if (seconds > 0) addQueryParameter("duration", seconds.toString())
                if (!album.isNullOrBlank()) addQueryParameter("album", album)
                if (!isrc.isNullOrBlank()) addQueryParameter("isrc", isrc)
            }
            .build()

        val body = lyricsGet(url.toString()) ?: return null
        val response = runCatching { lyricsJson.decodeFromString<LyricsPlus.Response>(body) }.getOrNull()
            ?: return null
        val parsed = LyricsPlus.parse(response)
        val sung = parsed.filter { !it.isGap && it.text.isNotBlank() }
        if (sung.isEmpty()) return null
        if (isSpokenCommentary(sung)) return null
        return parsed
    }

    private fun isSpokenCommentary(sung: List<LyricLine>): Boolean {
        val head = sung.take(3).joinToString(" ") { it.text }
        if (COMMENTARY_MARKER.containsMatchIn(head)) return true
        val totalChars = sung.sumOf { it.text.length }
        return sung.size <= 2 && totalChars > 350
    }
}
