package com.soundchord.features.editorial.data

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
data class CachedExploreShelfItem(
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val videoId: String? = null,
    val browseId: String? = null,
    val isVideo: Boolean = false,
) {
    fun toShelfItem(): ShelfItem = ShelfItem(
        title = title,
        subtitle = subtitle,
        thumbnailUrl = thumbnailUrl,
        videoId = videoId,
        browseId = browseId,
        isVideo = isVideo,
    )

    companion object {
        fun from(item: ShelfItem): CachedExploreShelfItem = CachedExploreShelfItem(
            title = item.title,
            subtitle = item.subtitle,
            thumbnailUrl = item.thumbnailUrl,
            videoId = item.videoId,
            browseId = item.browseId,
            isVideo = item.isVideo,
        )
    }
}

@Serializable
data class CachedExploreShelf(
    val title: String,
    val subtitle: String = "",
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
    val layoutName: String = ShelfLayout.CARDS.name,
    val items: List<CachedExploreShelfItem> = emptyList(),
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
        fun from(shelf: HomeShelf): CachedExploreShelf = CachedExploreShelf(
            title = shelf.title,
            subtitle = shelf.subtitle,
            moreBrowseId = shelf.moreBrowseId,
            moreParams = shelf.moreParams,
            layoutName = shelf.layout.name,
            items = shelf.items.map { CachedExploreShelfItem.from(it) },
        )
    }
}

@Serializable
private data class CachedExploreShelvesPayload(
    val shelves: List<CachedExploreShelf> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Persistent SQLite Stale-While-Revalidate (SWR) cache for Explore (Ticket #93).
 *
 * Keyed by country-language locale (e.g. "EC-es", "US-en") so cold starts paint all editorial
 * shelves (Top 100 diario, Éxitos por ciudad, Para el camino, Éxitos por década, Hero, Canciones
 * nuevas, Playlists actualizadas, DJ Mixes, etc.) and YouTube Music Explore shelves instantaneously
 * without blank screens or scroll shrinkage.
 *
 * Stale entries are NEVER deleted on read — they stay available for instant SWR rendering and are
 * only replaced once valid, non-empty remote responses arrive.
 */
class ExploreDatabaseCache private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "explore_swr_cache.db"
        private const val DB_VERSION = 2

        private const val TABLE_EDITORIAL_FEED = "explore_editorial_feed"
        private const val COL_LOCALE_KEY = "locale_key"
        private const val COL_JSON_DATA = "json_data"
        private const val COL_UPDATED_AT = "updated_at"

        private const val TABLE_YTM_SHELVES = "explore_ytm_shelves"
        private const val COL_SHELF_GROUP = "shelf_group"

        private const val TABLE_REPLAY_CHARTS = "explore_replay_charts"
        private const val COL_CACHE_KEY = "cache_key"
        private const val REPLAY_CHARTS_CACHE_VERSION = "v2"

        private val yearTokenRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

        private fun isValidYearEndChartItem(item: AppleMusicEditorialItem, year: Int): Boolean {
            if (item.id.isBlank() || item.title.isBlank()) return false
            val art = item.thumbnailUrl
            if (art.isNullOrBlank() || !art.startsWith("https://") || art.contains("{") || art.contains("}")) {
                return false
            }
            val yearStr = year.toString()
            val yearsFound = yearTokenRegex.findAll(item.title).map { it.value }.toList()
            return yearsFound.isNotEmpty() && yearsFound.all { it == yearStr }
        }

        const val GROUP_NEW_RELEASES = "new_releases"
        const val GROUP_MUSIC_VIDEOS = "music_videos"
        const val GROUP_ALL_SHELVES = "all_shelves"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        @Volatile
        private var instance: ExploreDatabaseCache? = null

        fun init(context: Context) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) {
                        instance = ExploreDatabaseCache(context)
                    }
                }
            }
        }

        /** Builds the canonical locale cache key in COUNTRY-lang format (e.g. "EC-es", "US-en"). */
        fun localeKey(
            storefront: String = AppleMusicEditorialRepository.defaultStorefront(),
            language: String = Locale.getDefault().language,
        ): String {
            val country = storefront.trim().ifBlank { "us" }.uppercase(Locale.ROOT)
            val lang = language.trim().ifBlank { "en" }.lowercase(Locale.ROOT)
            return "$country-$lang"
        }

        /**
         * Reads the last valid editorial feed for [localeKey] without deleting stale rows.
         * Falls back to the most recent cached feed sharing the same language (e.g. "*-es")
         * if the exact country-language key has never been cached yet.
         */
        fun getFeed(localeKey: String = localeKey()): AppleMusicEditorialFeed? {
            val dbHelper = instance ?: return null
            return runCatching {
                val db = dbHelper.readableDatabase
                queryFeedByKey(db, localeKey) ?: run {
                    val langSuffix = localeKey.substringAfter("-", "")
                    if (langSuffix.isNotBlank()) {
                        queryLatestFeedByLanguage(db, langSuffix)
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }

        private fun queryFeedByKey(db: SQLiteDatabase, key: String): AppleMusicEditorialFeed? {
            val cursor = db.query(
                TABLE_EDITORIAL_FEED,
                arrayOf(COL_JSON_DATA),
                "$COL_LOCALE_KEY = ?",
                arrayOf(key),
                null,
                null,
                null,
            )
            return cursor.use { c ->
                if (c.moveToFirst()) {
                    val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                    runCatching { json.decodeFromString<AppleMusicEditorialFeed>(raw) }.getOrNull()
                } else {
                    null
                }
            }
        }

        private fun queryLatestFeedByLanguage(db: SQLiteDatabase, language: String): AppleMusicEditorialFeed? {
            val cursor = db.query(
                TABLE_EDITORIAL_FEED,
                arrayOf(COL_JSON_DATA),
                "$COL_LOCALE_KEY LIKE ?",
                arrayOf("%-$language"),
                null,
                null,
                "$COL_UPDATED_AT DESC",
                "1",
            )
            return cursor.use { c ->
                if (c.moveToFirst()) {
                    val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                    runCatching { json.decodeFromString<AppleMusicEditorialFeed>(raw) }.getOrNull()
                } else {
                    null
                }
            }
        }

        /**
         * Persists [feed] for [localeKey] only if it carries valid non-empty content.
         * Never overwrites a stored snapshot with an empty feed.
         */
        fun putFeed(localeKey: String = localeKey(), feed: AppleMusicEditorialFeed) {
            val dbHelper = instance ?: return
            if (!feed.hasAnyValidContent()) return
            runCatching {
                val encoded = json.encodeToString(AppleMusicEditorialFeed.serializer(), feed)
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put(COL_LOCALE_KEY, localeKey)
                    put(COL_JSON_DATA, encoded)
                    put(COL_UPDATED_AT, feed.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis())
                }
                db.insertWithOnConflict(
                    TABLE_EDITORIAL_FEED,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
        }

        /** Reads cached YouTube Music Explore shelves for [group] and [localeKey] (0ms cold start). */
        fun getYtmShelves(
            group: String,
            localeKey: String = localeKey(),
        ): List<HomeShelf> {
            val dbHelper = instance ?: return emptyList()
            return runCatching {
                val db = dbHelper.readableDatabase
                val cursor = db.query(
                    TABLE_YTM_SHELVES,
                    arrayOf(COL_JSON_DATA),
                    "$COL_LOCALE_KEY = ? AND $COL_SHELF_GROUP = ?",
                    arrayOf(localeKey, group),
                    null,
                    null,
                    null,
                )
                cursor.use { c ->
                    if (c.moveToFirst()) {
                        val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                        val payload = json.decodeFromString<CachedExploreShelvesPayload>(raw)
                        payload.shelves.map { it.toHomeShelf() }.filter { it.items.isNotEmpty() }
                    } else {
                        emptyList()
                    }
                }
            }.getOrDefault(emptyList())
        }

        /** Persists non-empty YouTube Music Explore shelves for [group] and [localeKey]. */
        fun putYtmShelves(
            group: String,
            shelves: List<HomeShelf>,
            localeKey: String = localeKey(),
        ) {
            val dbHelper = instance ?: return
            val valid = shelves.filter { it.items.isNotEmpty() }
            if (valid.isEmpty()) return
            runCatching {
                val payload = CachedExploreShelvesPayload(
                    shelves = valid.map { CachedExploreShelf.from(it) },
                    updatedAt = System.currentTimeMillis(),
                )
                val encoded = json.encodeToString(payload)
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put(COL_LOCALE_KEY, localeKey)
                    put(COL_SHELF_GROUP, group)
                    put(COL_JSON_DATA, encoded)
                    put(COL_UPDATED_AT, payload.updatedAt)
                }
                db.insertWithOnConflict(
                    TABLE_YTM_SHELVES,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
        }

        /**
         * Reads cached Replay year-end Apple Music charts ("Top canciones de 2026") for [year] and
         * [localeKey] at 0ms without deleting stale rows (SWR). Strictly rejects daily country
         * Top 100 charts that lack [year] in their title.
         */
        fun getReplayYearCharts(
            year: Int,
            localeKey: String = localeKey(),
        ): Pair<Long, List<AppleMusicEditorialItem>>? {
            val dbHelper = instance ?: return null
            val key = "$localeKey:$REPLAY_CHARTS_CACHE_VERSION:$year"
            return runCatching {
                val db = dbHelper.readableDatabase
                queryReplayChartsByKey(db, key, year) ?: run {
                    val langSuffix = localeKey.substringAfter("-", "")
                    if (langSuffix.isNotBlank()) {
                        queryLatestReplayChartsByLanguage(db, langSuffix, year)
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }

        private fun queryReplayChartsByKey(
            db: SQLiteDatabase,
            key: String,
            year: Int,
        ): Pair<Long, List<AppleMusicEditorialItem>>? {
            val cursor = db.query(
                TABLE_REPLAY_CHARTS,
                arrayOf(COL_JSON_DATA, COL_UPDATED_AT),
                "$COL_CACHE_KEY = ?",
                arrayOf(key),
                null,
                null,
                null,
            )
            return cursor.use { c ->
                if (c.moveToFirst()) {
                    val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                    val updatedAt = c.getLong(c.getColumnIndexOrThrow(COL_UPDATED_AT))
                    runCatching {
                        val payload = json.decodeFromString<ReplayChartsCachePayload>(raw)
                        val valid = payload.items.filter { isValidYearEndChartItem(it, year) }
                        if (valid.isEmpty()) null else (payload.timestamp.takeIf { it > 0L } ?: updatedAt) to valid
                    }.getOrNull()
                } else {
                    null
                }
            }
        }

        private fun queryLatestReplayChartsByLanguage(
            db: SQLiteDatabase,
            language: String,
            year: Int,
        ): Pair<Long, List<AppleMusicEditorialItem>>? {
            val cursor = db.query(
                TABLE_REPLAY_CHARTS,
                arrayOf(COL_JSON_DATA, COL_UPDATED_AT),
                "$COL_CACHE_KEY LIKE ?",
                arrayOf("%-$language:$REPLAY_CHARTS_CACHE_VERSION:$year"),
                null,
                null,
                "$COL_UPDATED_AT DESC",
                "1",
            )
            return cursor.use { c ->
                if (c.moveToFirst()) {
                    val raw = c.getString(c.getColumnIndexOrThrow(COL_JSON_DATA))
                    val updatedAt = c.getLong(c.getColumnIndexOrThrow(COL_UPDATED_AT))
                    runCatching {
                        val payload = json.decodeFromString<ReplayChartsCachePayload>(raw)
                        val valid = payload.items.filter { isValidYearEndChartItem(it, year) }
                        if (valid.isEmpty()) null else (payload.timestamp.takeIf { it > 0L } ?: updatedAt) to valid
                    }.getOrNull()
                } else {
                    null
                }
            }
        }

        /**
         * Persists Replay year-end Apple Music charts ("Top canciones de 2026") for [year] and
         * [localeKey]. Strictly persists only year-matching charts (never daily Top 100 by country)
         * and never overwrites valid cached charts with an empty list.
         */
        fun putReplayYearCharts(
            year: Int,
            items: List<AppleMusicEditorialItem>,
            localeKey: String = localeKey(),
            updatedAt: Long = System.currentTimeMillis(),
        ) {
            val dbHelper = instance ?: return
            val valid = items.filter { isValidYearEndChartItem(it, year) }
            if (valid.isEmpty()) return
            runCatching {
                val payload = ReplayChartsCachePayload(
                    timestamp = updatedAt,
                    items = valid,
                )
                val encoded = json.encodeToString(ReplayChartsCachePayload.serializer(), payload)
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put(COL_CACHE_KEY, "$localeKey:$REPLAY_CHARTS_CACHE_VERSION:$year")
                    put(COL_JSON_DATA, encoded)
                    put(COL_UPDATED_AT, updatedAt)
                }
                db.insertWithOnConflict(
                    TABLE_REPLAY_CHARTS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_EDITORIAL_FEED (
                $COL_LOCALE_KEY TEXT PRIMARY KEY,
                $COL_JSON_DATA TEXT NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_YTM_SHELVES (
                $COL_LOCALE_KEY TEXT NOT NULL,
                $COL_SHELF_GROUP TEXT NOT NULL,
                $COL_JSON_DATA TEXT NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                PRIMARY KEY ($COL_LOCALE_KEY, $COL_SHELF_GROUP)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_REPLAY_CHARTS (
                $COL_CACHE_KEY TEXT PRIMARY KEY,
                $COL_JSON_DATA TEXT NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_explore_feed_ts ON $TABLE_EDITORIAL_FEED($COL_UPDATED_AT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_REPLAY_CHARTS (
                    $COL_CACHE_KEY TEXT PRIMARY KEY,
                    $COL_JSON_DATA TEXT NOT NULL,
                    $COL_UPDATED_AT INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }
}

fun AppleMusicEditorialFeed.hasAnyValidContent(): Boolean =
    heroItems.isNotEmpty() ||
        newSongs.isNotEmpty() ||
        updatedPlaylists.isNotEmpty() ||
        dailyTop100.isNotEmpty() ||
        cityCharts.isNotEmpty() ||
        djMixes.isNotEmpty() ||
        decadeHits.isNotEmpty() ||
        roadTrip.isNotEmpty() ||
        everyoneIsListening.isNotEmpty() ||
        momentSongs.isNotEmpty() ||
        trendingSongs.isNotEmpty() ||
        topSongs.isNotEmpty() ||
        topAlbums.isNotEmpty() ||
        replayYearCharts.isNotEmpty()
