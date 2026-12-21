package com.music.bitchord.data.remote

import java.nio.charset.Charset
import java.util.Locale

/**
 * Text metadata (`title`, `artist`, `album`) extracted from remote audio files
 * using bounded ranged reads via [EmbeddedArt.Reader].
 *
 * Supports FLAC (`VORBIS_COMMENT`), ID3v2 (`TIT2`/`TPE1`/`TALB`), MP4/M4A
 * (`moov/udta/meta/ilst` both before and after `mdat`), and Ogg Vorbis/Opus
 * comment headers without downloading whole tracks.
 */
object RemoteTags {

    data class Tags(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
    ) {
        val isEmpty: Boolean get() = title == null && artist == null && album == null
    }

    private const val MAX_WALK_BYTES = 2 * 1024 * 1024
    private const val MAX_COMMENT_BLOCK_BYTES = 512 * 1024
    private const val MAX_MP4_BOX_SIZE = 1024L * 1024 * 1024
    private const val MAX_MP4_BOXES = 128

    fun extract(reader: EmbeddedArt.Reader): Tags? = runCatching {
        val magic = reader.read(0, 12)
        if (magic.size < 4) return null
        when {
            magic.size >= 10 &&
                magic[0] == 'I'.code.toByte() &&
                magic[1] == 'D'.code.toByte() &&
                magic[2] == '3'.code.toByte() -> id3(reader, magic)
            magic[0] == 'f'.code.toByte() &&
                magic[1] == 'L'.code.toByte() &&
                magic[2] == 'a'.code.toByte() &&
                magic[3] == 'C'.code.toByte() -> flac(reader)
            magic.size >= 8 &&
                magic[4] == 'f'.code.toByte() &&
                magic[5] == 't'.code.toByte() &&
                magic[6] == 'y'.code.toByte() &&
                magic[7] == 'p'.code.toByte() -> mp4(reader)
            magic[0] == 'O'.code.toByte() &&
                magic[1] == 'g'.code.toByte() &&
                magic[2] == 'g'.code.toByte() &&
                magic[3] == 'S'.code.toByte() -> ogg(reader)
            else -> null
        }
    }.getOrNull()?.takeUnless { it.isEmpty }

    private class Cursor(private val reader: EmbeddedArt.Reader) {
        private var windowStart = 0L
        private var window = ByteArray(0)
        var position = 0L
            private set

        fun seek(at: Long) {
            position = at
        }

        fun bytes(length: Int): ByteArray {
            if (length <= 0) return ByteArray(0)
            if (position < windowStart || position + length > windowStart + window.size) {
                val fetch = maxOf(length.toLong(), 64L * 1024)
                    .coerceAtMost((reader.size - position).coerceAtLeast(0L))
                windowStart = position
                window = if (fetch > 0) reader.read(position, fetch.toInt()) else ByteArray(0)
            }
            val from = (position - windowStart).toInt()
            val to = (from + length).coerceAtMost(window.size)
            position += (to - from)
            return if (from < to) window.copyOfRange(from, to) else ByteArray(0)
        }

        fun skip(length: Long) {
            position += length
        }
    }

    // ── FLAC (METADATA_BLOCK_VORBIS_COMMENT, type = 4) ───────────────────

    private fun flac(reader: EmbeddedArt.Reader): Tags? {
        val cursor = Cursor(reader)
        cursor.seek(4)
        var walked = 0L
        while (walked <= MAX_WALK_BYTES) {
            val head = cursor.bytes(4)
            if (head.size < 4) return null
            val last = head[0].toInt() and 0x80 != 0
            val type = head[0].toInt() and 0x7F
            val length = u24(head, 1).toLong()
            if (length < 0 || walked + length > MAX_WALK_BYTES) return null
            if (type == 4 && length in 8..MAX_COMMENT_BLOCK_BYTES) {
                val payload = cursor.bytes(length.toInt())
                if (payload.size == length.toInt()) {
                    return parseVorbisComment(payload, offset = 0)
                }
                return null
            } else {
                cursor.skip(length)
            }
            walked += 4 + length
            if (last) break
        }
        return null
    }

    // ── MP4 / M4A (moov -> udta -> meta -> ilst) ─────────────────────────

    private data class Mp4Box(val start: Long, val end: Long)

    private fun mp4(reader: EmbeddedArt.Reader): Tags? {
        val cursor = Cursor(reader)
        val moov = findMp4Box(cursor, 0L, reader.size, "moov", depth = 0) ?: return null
        val udta = findMp4Box(cursor, moov.start, moov.end, "udta", depth = 1) ?: return null
        val meta = findMp4Box(cursor, udta.start, udta.end, "meta", depth = 2) ?: return null
        // `meta` is a FullBox: 4 version/flags bytes before child atoms.
        val ilst = findMp4Box(cursor, meta.start + 4, meta.end, "ilst", depth = 3) ?: return null
        return parseIlst(cursor, ilst.start, ilst.end)
    }

    private fun mp4BoxHeader(cursor: Cursor, at: Long): Triple<String, Long, Long>? {
        cursor.seek(at)
        val head = cursor.bytes(8)
        if (head.size < 8) return null
        var size = u32(head, 0).toLong() and 0xFFFF_FFFFL
        val type = String(head, 4, 4, Charset.forName("ISO-8859-1"))
        var headerLen = 8L
        if (size == 1L) {
            val ext = cursor.bytes(8)
            if (ext.size < 8) return null
            size = u64(ext, 0)
            headerLen = 16L
            if (size < headerLen) return null
        } else if (size == 0L) {
            size = MAX_WALK_BYTES.toLong()
        }
        if (size < headerLen || size > MAX_MP4_BOX_SIZE) return null
        return Triple(type, at + headerLen, at + size)
    }

    private fun findMp4Box(
        cursor: Cursor,
        from: Long,
        until: Long,
        want: String,
        depth: Int,
    ): Mp4Box? {
        if (depth > 8 || from >= until) return null
        var at = from
        var count = 0
        while (at + 8 <= until && count++ < MAX_MP4_BOXES) {
            val (type, payloadStart, payloadEnd) = mp4BoxHeader(cursor, at) ?: return null
            if (type == want) return Mp4Box(payloadStart, payloadEnd)
            at = payloadEnd
        }
        return null
    }

    private fun parseIlst(cursor: Cursor, from: Long, until: Long): Tags? {
        var title: String? = null
        var artist: String? = null
        var albumArtist: String? = null
        var album: String? = null

        var at = from
        var count = 0
        while (at + 8 <= until && count++ < MAX_MP4_BOXES) {
            val (type, payloadStart, payloadEnd) = mp4BoxHeader(cursor, at) ?: break
            when (type) {
                "\u00A9nam" -> if (title == null) title = readIlstText(cursor, payloadStart, payloadEnd)
                "\u00A9ART" -> if (artist == null) artist = readIlstText(cursor, payloadStart, payloadEnd)
                "aART" -> if (albumArtist == null) albumArtist = readIlstText(cursor, payloadStart, payloadEnd)
                "\u00A9alb" -> if (album == null) album = readIlstText(cursor, payloadStart, payloadEnd)
            }
            at = payloadEnd
        }

        return Tags(
            title = title,
            artist = artist ?: albumArtist,
            album = album,
        )
    }

    private fun readIlstText(cursor: Cursor, from: Long, until: Long): String? {
        val data = findMp4Box(cursor, from, until, "data", depth = 5) ?: return null
        val textLen = (data.end - data.start - 8).toInt()
        if (textLen <= 0 || textLen > MAX_COMMENT_BLOCK_BYTES) return null
        cursor.seek(data.start)
        val head = cursor.bytes(8)
        if (head.size < 8) return null
        val kind = u32(head, 0)
        val payload = cursor.bytes(textLen)
        if (payload.size != textLen) return null
        val charset = if (kind == 2) Charsets.UTF_16BE else Charsets.UTF_8
        return String(payload, charset)
            .trim { it == '\u0000' || it.isWhitespace() }
            .takeIf { it.isNotEmpty() }
    }

    // ── Ogg Vorbis / Opus ────────────────────────────────────────────────

    private fun ogg(reader: EmbeddedArt.Reader): Tags? {
        val cursor = Cursor(reader)
        val assembled = ByteArray(256 * 1024)
        var used = 0
        var pages = 0
        while (pages < 16 && used < assembled.size) {
            val header = cursor.bytes(27)
            if (header.size < 27 || header.decodeToString(0, 4) != "OggS") break
            val segments = header[26].toInt() and 0xFF
            val table = cursor.bytes(segments)
            if (table.size < segments) break
            val pagePayloadLen = table.sumOf { it.toInt() and 0xFF }
            val pageData = cursor.bytes(pagePayloadLen)
            if (pageData.size < pagePayloadLen) break
            val copyLen = minOf(pageData.size, assembled.size - used)
            System.arraycopy(pageData, 0, assembled, used, copyLen)
            used += copyLen
            pages++
            val vorbisIdx = indexOfMarker(assembled, used, byteArrayOf(3, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte()))
            if (vorbisIdx >= 0) {
                return parseVorbisComment(assembled.copyOf(used), vorbisIdx + 7)
            }
            val opusIdx = indexOfMarker(assembled, used, "OpusTags".encodeToByteArray())
            if (opusIdx >= 0) {
                return parseVorbisComment(assembled.copyOf(used), opusIdx + 8)
            }
        }
        return null
    }

    private fun indexOfMarker(haystack: ByteArray, limit: Int, needle: ByteArray): Int {
        if (limit < needle.size) return -1
        outer@ for (i in 0..(limit - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun parseVorbisComment(payload: ByteArray, offset: Int): Tags? {
        var pos = offset
        if (pos + 4 > payload.size) return null
        val vendorLen = u32le(payload, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > payload.size) return null
        pos += vendorLen
        val count = u32le(payload, pos)
        pos += 4
        if (count < 0 || count > 4096) return null

        var title: String? = null
        var artist: String? = null
        var albumArtist: String? = null
        var album: String? = null

        for (i in 0 until count) {
            if (pos + 4 > payload.size) break
            val len = u32le(payload, pos)
            pos += 4
            if (len < 0 || pos + len > payload.size) break
            val entry = payload.decodeToString(pos, pos + len)
            pos += len
            val eq = entry.indexOf('=')
            if (eq <= 0) continue
            val key = entry.substring(0, eq).trim().uppercase(Locale.ROOT)
            val value = entry.substring(eq + 1).trim().takeIf { it.isNotEmpty() } ?: continue
            when (key) {
                "TITLE" -> if (title == null) title = value
                "ARTIST" -> artist = if (artist == null) value else "$artist, $value"
                "ALBUMARTIST", "ALBUM ARTIST" -> if (albumArtist == null) albumArtist = value
                "ALBUM" -> if (album == null) album = value
            }
        }
        return Tags(
            title = title,
            artist = artist ?: albumArtist,
            album = album,
        )
    }

    // ── ID3v2 (MP3 / WAV / AIFF) ─────────────────────────────────────────

    private fun id3(reader: EmbeddedArt.Reader, magic: ByteArray): Tags? {
        val version = magic[3].toInt() and 0xFF
        if (version !in 2..4) return null
        val unsync = magic[5].toInt() and 0x80 != 0
        val tagSize = syncsafe(magic, 6).coerceAtMost(MAX_WALK_BYTES)
        if (tagSize <= 0) return null
        val tag = reader.read(10, tagSize)
        if (tag.isEmpty()) return null

        var pos = 0
        if (magic[5].toInt() and 0x40 != 0 && tag.size >= 4) {
            val declared = if (version == 4) syncsafe(tag, 0) else u32(tag, 0)
            pos = if (declared in 4..tag.size) declared else 0
        }

        var title: String? = null
        var artist: String? = null
        var albumArtist: String? = null
        var album: String? = null

        val idLen = if (version == 2) 3 else 4
        val headLen = if (version == 2) 6 else 10
        while (pos + headLen <= tag.size) {
            val id = tag.decodeToString(pos, pos + idLen)
            if (id.all { it == '\u0000' }) break
            if (!id.all { it.isLetterOrDigit() }) break
            val size = when (version) {
                2 -> u24(tag, pos + 3)
                4 -> syncsafe(tag, pos + 4)
                else -> u32(tag, pos + 4)
            }
            if (size <= 0 || pos + headLen + size > tag.size) break
            val raw = tag.copyOfRange(pos + headLen, pos + headLen + size)
            val payload = if (unsync) deunsync(raw) else raw
            when (id) {
                "TIT2", "TT2" -> if (title == null) title = decodeId3Text(payload)
                "TPE1", "TP1" -> if (artist == null) artist = decodeId3Text(payload)
                "TPE2", "TP2" -> if (albumArtist == null) albumArtist = decodeId3Text(payload)
                "TALB", "TAL" -> if (album == null) album = decodeId3Text(payload)
            }
            pos += headLen + size
        }
        return Tags(
            title = title,
            artist = artist ?: albumArtist,
            album = album,
        )
    }

    private fun decodeId3Text(payload: ByteArray): String? {
        if (payload.size <= 1) return null
        val encoding = payload[0].toInt() and 0xFF
        val data = payload.copyOfRange(1, payload.size)
        val raw = when (encoding) {
            0 -> String(data, Charset.forName("ISO-8859-1"))
            1 -> String(data, Charsets.UTF_16)
            2 -> String(data, Charsets.UTF_16BE)
            else -> String(data, Charsets.UTF_8)
        }
        return raw.trim { it == '\u0000' || it.isWhitespace() }.takeIf { it.isNotEmpty() }
    }

    private fun deunsync(tag: ByteArray): ByteArray {
        val out = ByteArray(tag.size)
        var w = 0
        var r = 0
        while (r < tag.size) {
            out[w++] = tag[r]
            if (tag[r] == 0xFF.toByte() && r + 1 < tag.size && tag[r + 1] == 0.toByte()) r++
            r++
        }
        return out.copyOf(w)
    }

    private fun u24(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 16) or
            ((b[at + 1].toInt() and 0xFF) shl 8) or
            (b[at + 2].toInt() and 0xFF)

    private fun u32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or
            ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or
            (b[at + 3].toInt() and 0xFF)

    private fun u32le(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF) or
            ((b[at + 1].toInt() and 0xFF) shl 8) or
            ((b[at + 2].toInt() and 0xFF) shl 16) or
            ((b[at + 3].toInt() and 0xFF) shl 24)

    private fun u64(b: ByteArray, at: Int): Long =
        ((b[at].toLong() and 0xFF) shl 56) or
            ((b[at + 1].toLong() and 0xFF) shl 48) or
            ((b[at + 2].toLong() and 0xFF) shl 40) or
            ((b[at + 3].toLong() and 0xFF) shl 32) or
            ((b[at + 4].toLong() and 0xFF) shl 24) or
            ((b[at + 5].toLong() and 0xFF) shl 16) or
            ((b[at + 6].toLong() and 0xFF) shl 8) or
            (b[at + 7].toLong() and 0xFF)

    private fun syncsafe(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0x7F) shl 21) or
            ((b[at + 1].toInt() and 0x7F) shl 14) or
            ((b[at + 2].toInt() and 0x7F) shl 7) or
            (b[at + 3].toInt() and 0x7F)
}
