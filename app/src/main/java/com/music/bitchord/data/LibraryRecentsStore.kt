package com.music.bitchord.data

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.download.Downloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistent local timestamp store recording when albums and playlists were
 * added to or created in the user's library (`bookmarkedAt` / `addedAt`).
 *
 * Used by the Apple Music style Library screen to sort "Recently Added"
 * chronologically across both playlists and albums regardless of type.
 */
object LibraryRecentsStore {
    private const val PREF_NAME = "bitchord_library_recents"
    private const val KEY_TIMESTAMPS = "added_timestamps_json"

    private var prefs: SharedPreferences? = null
    private val lock = Any()

    private val _timestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val timestamps: StateFlow<Map<String, Long>> = _timestamps.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _timestamps.value = parseJson(sp.getString(KEY_TIMESTAMPS, null))
        }
    }

    /**
     * Records [atMs] (default [System.currentTimeMillis]) for every non-blank ID
     * and optional title alias of a newly bookmarked/created album or playlist.
     */
    fun recordAdded(
        ids: Collection<String?> = emptyList(),
        title: String? = null,
        atMs: Long = System.currentTimeMillis(),
    ) {
        val keys = collectKeys(ids, title)
        if (keys.isEmpty()) return
        synchronized(lock) {
            val next = _timestamps.value.toMutableMap()
            keys.forEach { key -> next[key] = atMs }
            _timestamps.value = next
            persistLocked(next)
        }
    }

    /** Removes recorded timestamps when an album or playlist is removed from the library. */
    fun remove(
        ids: Collection<String?> = emptyList(),
        title: String? = null,
    ) {
        val keys = collectKeys(ids, title)
        if (keys.isEmpty()) return
        synchronized(lock) {
            val current = _timestamps.value
            if (keys.none { it in current }) return
            val next = current.toMutableMap()
            keys.forEach { next.remove(it) }
            _timestamps.value = next
            persistLocked(next)
        }
    }

    /**
     * Returns the recorded `addedAt` timestamp (ms) for an item, checking its
     * normalized browse ID, downloaded record ID (if any), and normalized title.
     * Returns `0L` if the item has no locally recorded timestamp yet.
     */
    fun timestampFor(
        map: Map<String, Long>,
        browseId: String?,
        title: String?,
    ): Long {
        if (map.isEmpty()) return 0L
        var best = 0L
        normalizeId(browseId)?.let { key ->
            map[key]?.let { if (it > best) best = it }
        }
        browseId?.let { Downloads.recordIdOf(it) }?.let(::normalizeId)?.let { key ->
            map[key]?.let { if (it > best) best = it }
        }
        if (best == 0L) {
            normalizeTitle(title)?.let { key ->
                map[key]?.let { if (it > best) best = it }
            }
        }
        return best
    }

    private fun collectKeys(ids: Collection<String?>, title: String?): Set<String> {
        val out = LinkedHashSet<String>()
        ids.forEach { raw ->
            normalizeId(raw)?.let(out::add)
            raw?.let { Downloads.recordIdOf(it) }?.let(::normalizeId)?.let(out::add)
        }
        normalizeTitle(title)?.let(out::add)
        return out
    }

    private fun normalizeId(raw: String?): String? {
        val clean = raw?.trim()
            ?.removePrefix("local:playlist:")
            ?.removePrefix("VL")
            ?.trim()
            ?.lowercase()
        return clean?.takeIf { it.isNotEmpty() }
    }

    private fun normalizeTitle(raw: String?): String? {
        val clean = raw?.trim()?.lowercase()
        return clean?.takeIf { it.isNotEmpty() }?.let { "title:$it" }
    }

    private fun parseJson(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = LinkedHashMap<String, Long>(json.length())
            val iter = json.keys()
            while (iter.hasNext()) {
                val key = iter.next()
                val value = json.optLong(key, 0L)
                if (value > 0L) result[key] = value
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun persistLocked(map: Map<String, Long>) {
        val sp = prefs ?: return
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        sp.edit().putString(KEY_TIMESTAMPS, json.toString()).apply()
    }
}
