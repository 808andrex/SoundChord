package com.soundchord.features.home.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class CachedHomeShelfItem(
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val videoId: String? = null,
    val browseId: String? = null,
    val isVideo: Boolean = false,
    val isExplicit: Boolean = false,
    val isOfficialAudio: Boolean? = null,
    val artistId: String? = null,
    val isOfficialMusicVideo: Boolean? = null,
    val isAlbum: Boolean = false,
    val durationText: String? = null,
) {
    fun toShelfItem(): ShelfItem = ShelfItem(
        title = title,
        subtitle = subtitle,
        thumbnailUrl = thumbnailUrl,
        videoId = videoId,
        browseId = browseId,
        isVideo = isVideo,
        isExplicit = isExplicit,
        isOfficialAudio = isOfficialAudio,
        artistId = artistId,
        isOfficialMusicVideo = isOfficialMusicVideo,
        isAlbum = isAlbum,
        durationText = durationText,
    )

    companion object {
        fun from(item: ShelfItem): CachedHomeShelfItem = CachedHomeShelfItem(
            title = item.title,
            subtitle = item.subtitle,
            thumbnailUrl = item.thumbnailUrl,
            videoId = item.videoId,
            browseId = item.browseId,
            isVideo = item.isVideo,
            isExplicit = item.isExplicit,
            isOfficialAudio = item.isOfficialAudio,
            artistId = item.artistId,
            isOfficialMusicVideo = item.isOfficialMusicVideo,
            isAlbum = item.isAlbum,
            durationText = item.durationText,
        )
    }
}

@Serializable
data class CachedHomeShelf(
    val title: String,
    val subtitle: String = "",
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
    val layoutName: String = ShelfLayout.CARDS.name,
    val items: List<CachedHomeShelfItem> = emptyList(),
) {
    fun toHomeShelf(): HomeShelf = HomeShelf(
        title = title,
        subtitle = subtitle,
        moreBrowseId = moreBrowseId,
        moreParams = moreParams,
        layout = runCatching { ShelfLayout.valueOf(layoutName) }.getOrDefault(ShelfLayout.CARDS),
        items = items.map { it.toShelfItem() },
    )

    companion object {
        fun from(shelf: HomeShelf): CachedHomeShelf = CachedHomeShelf(
            title = shelf.title,
            subtitle = shelf.subtitle,
            moreBrowseId = shelf.moreBrowseId,
            moreParams = shelf.moreParams,
            layoutName = shelf.layout.name,
            items = shelf.items.map { CachedHomeShelfItem.from(it) },
        )
    }
}

@Serializable
private data class CachedHomeShelvesPayload(
    val shelves: List<CachedHomeShelf> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Snapshot of the pinned native Home shelves persisted in SQLite for instant cold-start rendering.
 */
data class PinnedNativeHomeSnapshot(
    val songMixes: HomeShelf? = null,
    val discoveriesFavorites: HomeShelf? = null,
    val dailyDiscovery: HomeShelf? = null,
    val forgottenFavorites: HomeShelf? = null,
)

/**
 * Persistent SQLite hybrid cache for Home native shelves and "Mixes de canciones" (Ticket #93).
 *
 * Stored in its own dedicated database (`home_hybrid_cache.db`) keyed by account hash so it is
 * completely isolated from Daypart pruning and TTL expirations.
 *
 * Implements Stale-While-Revalidate (SWR):
 * - Cold start immediately paints the last valid native Home shelves + 4×4 "Mixes de canciones".
 * - Stale rows are never deleted on read.
 * - Updates only occur when fresh, valid, non-empty shelves arrive.
 */
class HomeHybridDatabaseCache private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "home_hybrid_cache.db"
        private const val DB_VERSION = 1
        private const val TABLE_NAME = "home_hybrid_cache"
        private const val COL_ACCOUNT_KEY = "account_key"
        private const val COL_SLOT_KEY = "slot_key"
        private const val COL_JSON_DATA = "json_data"
        private const val COL_UPDATED_AT = "updated_at"

        const val SLOT_NATIVE_SHELVES = "native_shelves"
        const val SLOT_SONG_MIXES = "song_mixes"
        const val SLOT_DISCOVERIES_FAVORITES = "discoveries_favorites"
        const val SLOT_DAILY_DISCOVERY = "daily_discovery"
        const val SLOT_FORGOTTEN_FAVORITES = "forgotten_favorites"

        /** Target size for "Mixes de canciones": 5 columns × 4 tracks = 20 items. */
        const val SONG_MIXES_MAX_ITEMS = 20
        const val SONG_MIXES_COLUMN_SIZE = 4

        private val KidsJunkTerms = listOf(
            "biper", "gallina pintadita", "patito juan", "luli pampin", "cocomelon", "baby shark",
            "plim plim", "vaca lola", "reino infantil", "zenón", "zenon", "cantajuego", "pinkfong",
            "canciones infantiles", "canción infantil", "cancion infantil", "infantil", "infantiles",
            "canciones de cuna", "cancion de cuna", "lullaby", "lullabies", "nursery rhyme", "nursery rhymes",
            "para dormir bebés", "para dormir bebes", "música infantil", "musica infantil", "para niños", "para ninos",
            "kids songs", "super simple songs", "chuchu tv", "toobys", "toddler", "canciones para niños",
        )

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        @Volatile
        private var instance: HomeHybridDatabaseCache? = null

        fun init(context: Context) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        instance = HomeHybridDatabaseCache(context)
                    }
                }
            }
        }

        fun getNativeShelves(accountKey: String): List<HomeShelf> =
            getShelves(accountKey, SLOT_NATIVE_SHELVES)

        fun putNativeShelves(accountKey: String, shelves: List<HomeShelf>) {
            val valid = shelves.filter { it.items.isNotEmpty() }.take(24)
            if (valid.isEmpty()) return
            putShelves(accountKey, SLOT_NATIVE_SHELVES, valid)
            extractValidSongMixesShelf(valid)?.let { mixes ->
                putSongMixes(accountKey, mixes)
            }
        }

        fun getSongMixes(accountKey: String): HomeShelf? =
            getShelves(accountKey, SLOT_SONG_MIXES)
                .firstOrNull()
                ?.let(::normalizeSongMixesShelf)

        /**
         * Persists the latest valid "Mixes de canciones" (5 columns × 4 tracks = 20 items).
         * Never overwrites a valid cached shelf with fewer than 4 clean tracks, and always trims
         * strictly to the largest exact multiple of 4 so no column ever renders partial or empty rows.
         * If an incoming valid shelf has 4..19 tracks while the cached shelf already holds
         * more valid tracks, merges fresh tracks at the front up to 20 (5×4) so the carousel
         * stays rich and never shrinks into a short stub.
         */
        fun putSongMixes(accountKey: String, candidate: HomeShelf) {
            val normalized = normalizeSongMixesShelf(candidate) ?: return
            val existing = getSongMixes(accountKey)
            val finalShelf = if (existing != null && normalized.items.size < SONG_MIXES_MAX_ITEMS && existing.items.size > normalized.items.size) {
                mergeSongMixesItems(normalized, existing.items) ?: normalized
            } else {
                normalized
            }
            putShelves(accountKey, SLOT_SONG_MIXES, listOf(finalShelf))
        }

        /**
         * Combines [base] with [extraTracks] (e.g. personalized radio, Quick picks, or recent
         * history), filtering out invalid/blank/video/kids items, deduplicating by videoId and
         * normalized title+artist, and trimming strictly to the largest multiple of 4 up to 20
         * (5 complete columns × 4 rows).
         */
        fun mergeSongMixesItems(base: HomeShelf, extraTracks: List<ShelfItem>): HomeShelf? {
            val combined = (base.items + extraTracks)
                .filter { isCleanSongMixTrack(it) }
                .distinctBy { it.videoId }
                .distinctBy { "${it.title.trim().lowercase(Locale.ROOT)}:${it.subtitle.trim().lowercase(Locale.ROOT)}" }
            val exactCount = minOf((combined.size / SONG_MIXES_COLUMN_SIZE) * SONG_MIXES_COLUMN_SIZE, SONG_MIXES_MAX_ITEMS)
            if (exactCount < SONG_MIXES_COLUMN_SIZE) return null
            return base.copy(
                items = combined.take(exactCount),
                layout = ShelfLayout.LIST,
            )
        }

        fun putPinnedShelf(accountKey: String, slotKey: String, shelf: HomeShelf) {
            if (shelf.items.isEmpty()) return
            if (slotKey == SLOT_SONG_MIXES) {
                putSongMixes(accountKey, shelf)
            } else {
                putShelves(accountKey, slotKey, listOf(shelf))
            }
        }

        fun getPinnedSnapshot(accountKey: String): PinnedNativeHomeSnapshot =
            PinnedNativeHomeSnapshot(
                songMixes = getSongMixes(accountKey),
                discoveriesFavorites = getShelves(accountKey, SLOT_DISCOVERIES_FAVORITES).firstOrNull(),
                dailyDiscovery = getShelves(accountKey, SLOT_DAILY_DISCOVERY).firstOrNull(),
                forgottenFavorites = getShelves(accountKey, SLOT_FORGOTTEN_FAVORITES).firstOrNull(),
            )

        /**
         * Immediately purges deleted Library playlists from every cached Home shelf slot
         * (`SLOT_NATIVE_SHELVES` and pinned shelves) for [accountKey] so a removed playlist
         * never reappears on Home cold start or SWR hydration (Ticket #98).
         */
        fun removePlaylists(accountKey: String, playlistIdsOrBrowseIds: Collection<String>) {
            val dbHelper = instance ?: return
            val normalizedTargets = playlistIdsOrBrowseIds
                .map(::normalizeBrowseKey)
                .filter { it.isNotEmpty() }
                .toSet()
            if (normalizedTargets.isEmpty()) return

            val slotsToClean = listOf(
                SLOT_NATIVE_SHELVES,
                SLOT_DISCOVERIES_FAVORITES,
                SLOT_DAILY_DISCOVERY,
                SLOT_FORGOTTEN_FAVORITES,
            )
            for (slotKey in slotsToClean) {
                val cached = getShelves(accountKey, slotKey)
                if (cached.isEmpty()) continue
                var changed = false
                val cleaned = cached.mapNotNull { shelf ->
                    val filteredItems = shelf.items.filterNot { item ->
                        val itemKey = item.browseId?.let(::normalizeBrowseKey).orEmpty()
                        itemKey.isNotEmpty() && itemKey in normalizedTargets
                    }
                    if (filteredItems.size != shelf.items.size) changed = true
                    if (filteredItems.isEmpty()) null else shelf.copy(items = filteredItems)
                }
                if (!changed) continue
                if (cleaned.isEmpty()) {
                    runCatching {
                        dbHelper.writableDatabase.delete(
                            TABLE_NAME,
                            "$COL_ACCOUNT_KEY = ? AND $COL_SLOT_KEY = ?",
                            arrayOf(accountKey, slotKey),
                        )
                    }
                } else {
                    putShelves(accountKey, slotKey, cleaned)
                }
            }
        }

        private fun normalizeBrowseKey(id: String): String {
            var clean = id.trim()
            if (clean.startsWith("VL")) clean = clean.removePrefix("VL")
            clean = clean
                .removePrefix("local:playlist:")
                .removePrefix("local:offline:")
            if (clean.startsWith("VL")) clean = clean.removePrefix("VL")
            return clean.lowercase(Locale.ROOT)
        }

        private fun getShelves(accountKey: String, slotKey: String): List<HomeShelf> {
            val dbHelper = instance ?: return emptyList()
            return runCatching {
                val db = dbHelper.readableDatabase
                val cursor = db.query(
                    TABLE_NAME,
                    arrayOf(COL_JSON_DATA),
                    "$COL_ACCOUNT_KEY = ? AND $COL_SLOT_KEY = ?",
                    arrayOf(accountKey, slotKey),
                    null,
                    null,
                    null,
                )
                cursor.use { c ->
                    if (c.moveToFirst()) {
                        val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                        val payload = json.decodeFromString<CachedHomeShelvesPayload>(raw)
                        payload.shelves.map { it.toHomeShelf() }.filter { it.items.isNotEmpty() }
                    } else {
                        emptyList()
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun putShelves(accountKey: String, slotKey: String, shelves: List<HomeShelf>) {
            val dbHelper = instance ?: return
            val valid = shelves.filter { it.items.isNotEmpty() }
            if (valid.isEmpty()) return
            runCatching {
                val payload = CachedHomeShelvesPayload(
                    shelves = valid.map { CachedHomeShelf.from(it) },
                    updatedAt = System.currentTimeMillis(),
                )
                val encoded = json.encodeToString(payload)
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put(COL_ACCOUNT_KEY, accountKey)
                    put(COL_SLOT_KEY, slotKey)
                    put(COL_JSON_DATA, encoded)
                    put(COL_UPDATED_AT, payload.updatedAt)
                }
                db.insertWithOnConflict(
                    TABLE_NAME,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
        }

        /**
         * Finds the best Song Mixes source shelf and ALL of its clean individual tracks
         * (untrimmed) so callers can top up a partial response (e.g. 10 tracks) to the full
         * 20-track target (5 columns × 4 rows) without losing tracks 9–10 before enrichment.
         */
        fun extractRawSongMixesCandidate(shelves: List<HomeShelf>): Pair<HomeShelf?, List<ShelfItem>> {
            var bestSource: HomeShelf? = null
            var bestTracks: List<ShelfItem> = emptyList()
            var bestScore = Int.MIN_VALUE

            for (shelf in shelves) {
                if (shelf.layout == ShelfLayout.VIDEO) continue
                val t = shelf.title.trim().lowercase(Locale.ROOT)
                if (isExcludedFromSongMixes(t)) continue

                val cleanSongs = shelf.items
                    .filter { isCleanSongMixTrack(it) }
                    .distinctBy { it.videoId }
                    .distinctBy { "${it.title.trim().lowercase(Locale.ROOT)}:${it.subtitle.trim().lowercase(Locale.ROOT)}" }
                if (cleanSongs.size < SONG_MIXES_COLUMN_SIZE) continue

                val isSongMixTitle = t.contains("quick") || t.contains("picks") ||
                    t.contains("selección") || t.contains("seleccion") ||
                    t.contains("song mix") || t.contains("mixes de canciones") ||
                    t.contains("start radio") || t.contains("empezar una radio") ||
                    t.contains("para empezar") || t.contains("dành riêng") ||
                    t.contains("mixes para ti") || t.contains("mixed")

                val tierScore = when {
                    shelf.layout == ShelfLayout.LIST && isSongMixTitle -> 300
                    shelf.layout == ShelfLayout.LIST -> 200
                    isSongMixTitle -> 100
                    else -> continue
                }

                val score = tierScore + minOf(cleanSongs.size, SONG_MIXES_MAX_ITEMS)
                if (score > bestScore) {
                    bestScore = score
                    bestSource = shelf
                    bestTracks = cleanSongs
                }
            }
            return bestSource to bestTracks
        }

        /**
         * Extracts the best valid "Mixes de canciones" (5 columns × 4 tracks = up to 20 items)
         * shelf from a Home shelves list, strictly trimmed to the largest exact multiple of 4.
         */
        fun extractValidSongMixesShelf(shelves: List<HomeShelf>): HomeShelf? {
            val (source, cleanSongs) = extractRawSongMixesCandidate(shelves)
            if (source == null || cleanSongs.size < SONG_MIXES_COLUMN_SIZE) return null
            val exactCount = minOf((cleanSongs.size / SONG_MIXES_COLUMN_SIZE) * SONG_MIXES_COLUMN_SIZE, SONG_MIXES_MAX_ITEMS)
            if (exactCount < SONG_MIXES_COLUMN_SIZE) return null
            return source.copy(
                items = cleanSongs.take(exactCount),
                layout = ShelfLayout.LIST,
            )
        }

        fun normalizeSongMixesShelf(shelf: HomeShelf): HomeShelf? {
            val clean = shelf.items
                .filter { isCleanSongMixTrack(it) }
                .distinctBy { it.videoId }
                .distinctBy { "${it.title.trim().lowercase(Locale.ROOT)}:${it.subtitle.trim().lowercase(Locale.ROOT)}" }
            val exactCount = minOf((clean.size / SONG_MIXES_COLUMN_SIZE) * SONG_MIXES_COLUMN_SIZE, SONG_MIXES_MAX_ITEMS)
            if (exactCount < SONG_MIXES_COLUMN_SIZE) return null
            return shelf.copy(items = clean.take(exactCount), layout = ShelfLayout.LIST)
        }

        private fun isExcludedFromSongMixes(titleLower: String): Boolean {
            return titleLower == "recents" || titleLower == "recently played" || titleLower == "recientes" ||
                titleLower == "listen again" || titleLower == "vuelve a escuchar" ||
                titleLower == "escuchar de nuevo" || titleLower.contains("listen again") ||
                titleLower.contains("vuelve a escuchar") ||
                titleLower.contains("video") || titleLower.contains("vídeo") ||
                titleLower.contains("podcast") || titleLower.contains("programa") ||
                titleLower.contains("new release") || titleLower.contains("novedades") ||
                titleLower.contains("lanzamientos") || titleLower.contains("albums & singles") ||
                titleLower.contains("álbumes y singles")
        }

        fun isCleanSongMixTrack(item: ShelfItem): Boolean {
            if (item.videoId.isNullOrBlank()) return false
            if (item.title.isBlank()) return false
            if (item.isVideo) return false
            val t = item.title.lowercase(Locale.ROOT)
            val s = item.subtitle.lowercase(Locale.ROOT)
            if (s.contains("visualizaciones") || s.contains("views") || s.contains("vistas") ||
                s.contains("lượt xem") || s.contains("m de visualizaciones") || s.contains("k de visualizaciones")
            ) {
                return false
            }
            if (t.contains("(official video)") || t.contains("(video oficial)") ||
                t.contains("(official music video)") || t.contains("(video musical oficial)") ||
                t.contains("happy birthday") || t.contains("cumpleaños feliz")
            ) {
                return false
            }
            if (KidsJunkTerms.any { t.contains(it) || s.contains(it) }) return false
            val bId = item.browseId?.lowercase(Locale.ROOT)
            if (bId != null && (bId.startsWith("vl") || bId.startsWith("rd") || bId.startsWith("mp") || bId.startsWith("uc"))) {
                return false
            }
            return true
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                $COL_ACCOUNT_KEY TEXT NOT NULL,
                $COL_SLOT_KEY TEXT NOT NULL,
                $COL_JSON_DATA TEXT NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                PRIMARY KEY ($COL_ACCOUNT_KEY, $COL_SLOT_KEY)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_home_hybrid_ts ON $TABLE_NAME($COL_UPDATED_AT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }
}
