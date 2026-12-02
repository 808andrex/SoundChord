package com.music.bitchord.data

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.download.Downloads
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Persistent local timestamp store recording when albums and playlists were
 * added to or created in the user's library (`bookmarkedAt` / `addedAt`).
 *
 * Used by the Apple Music style Library screen to sort "Recently Added"
 * chronologically across both playlists and albums regardless of type.
 *
 * All [SharedPreferences] reads/writes and JSON parsing/serialization run
 * exclusively on [Dispatchers.IO] so callers on the main thread never block.
 */
object LibraryRecentsStore {
    private const val PREF_NAME = "bitchord_library_recents"
    private const val KEY_TIMESTAMPS = "added_timestamps_json"

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val initStarted = AtomicBoolean(false)
    private val persistScheduled = AtomicBoolean(false)

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var initJob: Job? = null

    /** Protects only short in-memory map updates — never held across disk or JSON I/O. */
    private val stateLock = Any()
    private var diskLoaded = false
    private val pendingUpserts = HashMap<String, Long>()
    private val pendingRemovals = HashSet<String>()

    private val _timestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val timestamps: StateFlow<Map<String, Long>> = _timestamps.asStateFlow()

    fun init(context: Context) {
        if (!initStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        initJob = ioScope.launch {
            ioMutex.withLock {
                val sp = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                prefs = sp
                val loaded = parseJson(sp.getString(KEY_TIMESTAMPS, null))
                var shouldPersist = false
                val merged: Map<String, Long> = synchronized(stateLock) {
                    val combined = LinkedHashMap<String, Long>(loaded.size + pendingUpserts.size)
                    combined.putAll(loaded)
                    pendingRemovals.forEach { combined.remove(it) }
                    pendingUpserts.forEach { (k, v) -> combined[k] = v }
                    shouldPersist = pendingUpserts.isNotEmpty() || pendingRemovals.isNotEmpty()
                    pendingUpserts.clear()
                    pendingRemovals.clear()
                    diskLoaded = true
                    _timestamps.value = combined
                    combined
                }
                if (shouldPersist) {
                    persistOnIo(sp, merged)
                }
            }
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
        val readyToPersist = synchronized(stateLock) {
            val next = LinkedHashMap(_timestamps.value)
            keys.forEach { key -> next[key] = atMs }
            _timestamps.value = next
            if (!diskLoaded) {
                keys.forEach { key ->
                    pendingUpserts[key] = atMs
                    pendingRemovals.remove(key)
                }
            }
            diskLoaded
        }
        if (readyToPersist) {
            schedulePersist()
        }
    }

    /** Removes recorded timestamps when an album or playlist is removed from the library. */
    fun remove(
        ids: Collection<String?> = emptyList(),
        title: String? = null,
    ) {
        val keys = collectKeys(ids, title)
        if (keys.isEmpty()) return
        val readyToPersist = synchronized(stateLock) {
            val current = _timestamps.value
            val changed = keys.any { it in current }
            if (changed) {
                val next = LinkedHashMap(current)
                keys.forEach { next.remove(it) }
                _timestamps.value = next
            }
            if (!diskLoaded) {
                keys.forEach { key ->
                    pendingUpserts.remove(key)
                    pendingRemovals.add(key)
                }
            }
            diskLoaded && changed
        }
        if (readyToPersist) {
            schedulePersist()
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

    private fun schedulePersist() {
        if (!persistScheduled.compareAndSet(false, true)) return
        ioScope.launch {
            initJob?.join()
            ioMutex.withLock {
                persistScheduled.set(false)
                val sp = prefs ?: return@withLock
                val snapshot = synchronized(stateLock) { _timestamps.value }
                persistOnIo(sp, snapshot)
            }
        }
    }

    private fun persistOnIo(sp: SharedPreferences, map: Map<String, Long>) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        // commit() on Dispatchers.IO avoids adding work to Android's main-thread QueuedWork barrier.
        sp.edit().putString(KEY_TIMESTAMPS, json.toString()).commit()
    }
}
