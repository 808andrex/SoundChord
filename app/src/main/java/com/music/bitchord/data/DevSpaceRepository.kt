package com.music.bitchord.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.time.Instant
import java.time.format.DateTimeFormatter

data class DevIssue(
    val number: Int,
    val title: String,
    val open: Boolean,
    val labels: List<String>,
    val url: String,
    val createdAt: Instant,
) {
    /** A "bug" label, or the word in the title, since reporters don't always label. */
    val isBug: Boolean = labels.any { it.contains("bug", true) } || title.contains("bug", true)

    val isFeature: Boolean = !isBug && (
        labels.any { it.contains("enhancement", true) || it.contains("feature", true) } ||
            title.contains("feature", true) || title.contains("request", true)
        )
}

data class DevSpaceStats(
    val openTotal: Int = 0,
    val closedTotal: Int = 0,
    val newIssues: Int? = null,
    val newResolved: Int? = null,
    val commits: Int? = null,
    val releases: Int? = null,
    val issues: List<DevIssue> = emptyList(),
    val fetchedAt: Long = 0L,
) {
    val reportedTotal: Int get() = openTotal + closedTotal
}

/**
 * Fetches repository stats and issues for 808andrex/SoundChord from the public
 * GitHub REST API, reusing [Http.client] and `kotlinx.serialization` with a
 * 60-second in-memory cache and rate-limit handling.
 */
object DevSpaceRepository {
    private val stats = MutableStateFlow<DevSpaceStats?>(null)
    private val loadingFlag = MutableStateFlow(false)
    private val errorFlag = MutableStateFlow<String?>(null)
    private val mutex = Mutex()

    val current: StateFlow<DevSpaceStats?> = stats.asStateFlow()
    val loading: StateFlow<Boolean> = loadingFlag.asStateFlow()
    val error: StateFlow<String?> = errorFlag.asStateFlow()

    private const val API = "https://api.github.com"
    private const val REPO = "808andrex/SoundChord"
    private val json = Json { ignoreUnknownKeys = true }

    /** Fetches fresh stats unless [force] is false and cached data is newer than [maxAgeMs]. */
    suspend fun refresh(sinceMillis: Long, force: Boolean, maxAgeMs: Long = 60_000L) {
        val known = stats.value
        if (!force && known != null && System.currentTimeMillis() - known.fetchedAt < maxAgeMs) return
        if (force) mutex.lock() else if (!mutex.tryLock()) return
        loadingFlag.value = true
        try {
            val since = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(sinceMillis))
            val old = stats.value ?: DevSpaceStats()
            var failure: String? = null
            fun <T> guarded(block: () -> T): T? = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: RateLimited) {
                failure = "rate_limit"
                null
            } catch (_: Exception) {
                failure = failure ?: "network"
                null
            }

            val fresh = withContext(Dispatchers.IO) {
                coroutineScope {
                    val open = async { guarded { searchCount("is:open") } }
                    val closed = async { guarded { searchCount("is:closed") } }
                    val newIssues = async { guarded { searchCount("created:>=$since") } }
                    val newResolved = async { guarded { searchCount("is:closed closed:>=$since") } }
                    val commits = async { guarded { commitsSince(since) } }
                    val releases = async { guarded { releasesSince(sinceMillis) } }
                    val issues = async { guarded { latestIssues() } }
                    DevSpaceStats(
                        openTotal = open.await() ?: old.openTotal,
                        closedTotal = closed.await() ?: old.closedTotal,
                        newIssues = newIssues.await() ?: old.newIssues,
                        newResolved = newResolved.await() ?: old.newResolved,
                        commits = commits.await() ?: old.commits,
                        releases = releases.await() ?: old.releases,
                        issues = issues.await() ?: old.issues,
                        fetchedAt = System.currentTimeMillis(),
                    )
                }
            }
            stats.value = fresh
            errorFlag.value = failure
        } finally {
            loadingFlag.value = false
            mutex.unlock()
        }
    }

    private class RateLimited : Exception()

    private fun get(path: String): Pair<String, String?> {
        val request = Request.Builder()
            .url(API + path)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SoundChord")
            .build()
        Http.client.newCall(request).execute().use { response ->
            val code = response.code
            if (code == 403 || code == 429) throw RateLimited()
            if (code !in 200..299) error("GitHub returned HTTP $code")
            val body = response.body?.string() ?: error("Empty GitHub response")
            return body to response.header("Link")
        }
    }

    private fun searchCount(qualifiers: String): Int {
        val q = URLEncoder.encode("repo:$REPO is:issue $qualifiers", "UTF-8")
        val obj = json.parseToJsonElement(get("/search/issues?q=$q&per_page=1").first).jsonObject
        return obj["total_count"]?.jsonPrimitive?.intOrNull ?: 0
    }

    private fun commitsSince(since: String): Int {
        val (body, link) = get("/repos/$REPO/commits?since=$since&per_page=1")
        val last = link?.let {
            Regex("[?&]page=(\\d+)>; rel=\"last\"").find(it)?.groupValues?.get(1)?.toIntOrNull()
        }
        if (last != null) return last
        val arr = json.parseToJsonElement(body) as? JsonArray ?: return 0
        return arr.size
    }

    private fun releasesSince(sinceMillis: Long): Int {
        val arr = json.parseToJsonElement(get("/repos/$REPO/releases?per_page=100").first).jsonArray
        var count = 0
        for (item in arr) {
            val obj = item as? JsonObject ?: continue
            val at = obj["published_at"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            if (Instant.parse(at).toEpochMilli() >= sinceMillis) count++
        }
        return count
    }

    private fun latestIssues(): List<DevIssue> {
        val arr = json.parseToJsonElement(
            get("/repos/$REPO/issues?state=all&per_page=60&sort=created&direction=desc").first,
        ).jsonArray
        return buildList {
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                if (obj.containsKey("pull_request")) continue
                val number = obj["number"]?.jsonPrimitive?.intOrNull ?: continue
                val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: continue
                val state = obj["state"]?.jsonPrimitive?.contentOrNull
                val url = obj["html_url"]?.jsonPrimitive?.contentOrNull ?: continue
                val createdStr = obj["created_at"]?.jsonPrimitive?.contentOrNull ?: continue
                val labels = obj["labels"]?.let { element ->
                    (element as? JsonArray)?.mapNotNull { labelEl ->
                        (labelEl as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
                    }
                }.orEmpty()
                add(
                    DevIssue(
                        number = number,
                        title = title,
                        open = state == "open",
                        labels = labels,
                        url = url,
                        createdAt = Instant.parse(createdStr),
                    ),
                )
            }
        }
    }
}
