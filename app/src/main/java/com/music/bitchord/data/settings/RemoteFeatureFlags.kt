package com.music.bitchord.data.settings

import android.util.Log
import com.music.bitchord.data.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight remote feature-flag client backed by GitHub (`feature-flags.json`),
 * with local SharedPreferences caching via [AppSettings] and short timeouts so
 * startup is never blocked when offline.
 */
object RemoteFeatureFlags {

    private const val TAG = "RemoteFeatureFlags"
    private const val FLAGS_URL =
        "https://raw.githubusercontent.com/808andrex/SoundChord/main/feature-flags.json"
    private const val MIN_REFRESH_INTERVAL_MS = 90L * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    private val client by lazy {
        Http.client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private val lastSyncedAt = AtomicLong(0L)

    @Serializable
    private data class FlagsPayload(
        val replay26: Replay26Flag? = null,
        val monochrome: MonochromeFlag? = null,
    )

    @Serializable
    private data class Replay26Flag(
        val enabled: Boolean = false,
        val startDate: String = DEFAULT_REPLAY26_START_DATE,
        val year: Int = DEFAULT_REPLAY26_YEAR,
    )

    @Serializable
    private data class MonochromeFlag(
        val enabled: Boolean = false,
        val baseUrl: String = DEFAULT_MONOCHROME_BASE_URL,
        val kind: String = DEFAULT_MONOCHROME_KIND,
    )

    data class Replay26Config(
        val enabled: Boolean = false,
        val startDate: String = DEFAULT_REPLAY26_START_DATE,
        val year: Int = DEFAULT_REPLAY26_YEAR,
    )

    data class MonochromeRemoteConfig(
        val enabled: Boolean = false,
        val baseUrl: String = DEFAULT_MONOCHROME_BASE_URL,
        val kind: String = DEFAULT_MONOCHROME_KIND,
    )

    private val _replay26Config = MutableStateFlow(Replay26Config())
    val replay26Config: StateFlow<Replay26Config> = _replay26Config.asStateFlow()

    private val _monochromeConfig = MutableStateFlow(MonochromeRemoteConfig())
    val monochromeConfig: StateFlow<MonochromeRemoteConfig> = _monochromeConfig.asStateFlow()

    private val _isReplay26RemotelyEnabled = MutableStateFlow(false)

    /**
     * Whether Replay '26 is remotely active from GitHub (`enabled == true` or
     * `LocalDate.now() >= startDate`), independent of the user's local hide switch.
     */
    val isReplay26RemotelyEnabled: StateFlow<Boolean> = _isReplay26RemotelyEnabled.asStateFlow()

    private val _isReplay26Active = MutableStateFlow(false)

    /**
     * Effective activation state for Replay '26 across Home (`REPLAY'26 ►` pill + Hero card)
     * and Explore (Replay '26 Hero card + "Top Songs of 2026" shelf).
     */
    val isReplay26Active: StateFlow<Boolean> = _isReplay26Active.asStateFlow()

    private val _replay26ActivatedAtMs = MutableStateFlow(0L)

    /**
     * Timestamp (epoch millis) when [isReplay26Active] became active, persisted via [AppSettings].
     * Anchors Explore's 5-day Hero rotation so Day 1 (first 24 hours) always appears at index 0.
     */
    val replay26ActivatedAtMs: StateFlow<Long> = _replay26ActivatedAtMs.asStateFlow()

    /** Loads cached remote flags from [AppSettings] and computes initial activation state. */
    fun init() {
        _replay26Config.value = Replay26Config(
            enabled = AppSettings.remoteReplay26Enabled.value,
            startDate = AppSettings.remoteReplay26StartDate.value,
            year = AppSettings.remoteReplay26Year.value,
        )
        _replay26ActivatedAtMs.value = AppSettings.remoteReplay26ActivatedAtMs.value
        _monochromeConfig.value = MonochromeRemoteConfig(
            enabled = AppSettings.remoteMonochromeEnabled.value,
            baseUrl = AppSettings.remoteMonochromeBaseUrl.value,
            kind = AppSettings.remoteMonochromeKind.value,
        )
        recompute()
    }

    /**
     * Re-evaluates [isReplay26RemotelyEnabled] and [isReplay26Active] using the
     * cached/remote config, current local date, and the user's local switch in [AppSettings].
     */
    fun recompute(today: LocalDate = LocalDate.now()) {
        val cfg = _replay26Config.value
        val remoteActive = cfg.enabled || isDateReached(cfg.startDate, today)
        _isReplay26RemotelyEnabled.value = remoteActive
        val userOverride = AppSettings.homeReplayShortcutOverride.value
        val effective = remoteActive && (userOverride ?: true)
        _isReplay26Active.value = effective
        if (effective) {
            val existing = AppSettings.remoteReplay26ActivatedAtMs.value
            val activatedAt = if (existing > 0L) existing else System.currentTimeMillis().also {
                AppSettings.setRemoteReplay26ActivatedAtMs(it)
            }
            _replay26ActivatedAtMs.value = activatedAt
        } else {
            if (AppSettings.remoteReplay26ActivatedAtMs.value != 0L) {
                AppSettings.setRemoteReplay26ActivatedAtMs(0L)
            }
            _replay26ActivatedAtMs.value = 0L
        }
        if (userOverride == null && AppSettings.showHomeReplayShortcut.value != effective) {
            AppSettings.syncEffectiveHomeReplayShortcut(effective)
        }
    }

    /**
     * Fetches `feature-flags.json` from GitHub off the main thread, persists to local cache,
     * and updates [isReplay26Active]. Silently keeps cached values if offline or timed out.
     */
    suspend fun sync(force: Boolean = false) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSyncedAt.get() < MIN_REFRESH_INTERVAL_MS) {
            recompute()
            return@withContext
        }
        try {
            val request = Request.Builder()
                .url(FLAGS_URL)
                .header("Cache-Control", "no-cache")
                .build()
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext
                response.body?.string()
            } ?: return@withContext

            val payload = json.decodeFromString(FlagsPayload.serializer(), body)
            payload.replay26?.let { flag ->
                val cleanDate = flag.startDate.trim()
                val cleanYear = flag.year.takeIf { it in 2020..2100 } ?: DEFAULT_REPLAY26_YEAR

                AppSettings.setRemoteReplay26Flags(
                    enabled = flag.enabled,
                    startDate = cleanDate,
                    year = cleanYear,
                )
                _replay26Config.value = Replay26Config(
                    enabled = flag.enabled,
                    startDate = cleanDate,
                    year = cleanYear,
                )
            }
            val mono = payload.monochrome
            val monoEnabled = mono?.enabled ?: false
            val monoUrl = mono?.baseUrl?.trim()?.trimEnd('/')?.ifBlank { DEFAULT_MONOCHROME_BASE_URL }
                ?: DEFAULT_MONOCHROME_BASE_URL
            val monoKind = mono?.kind?.trim()?.lowercase()?.ifBlank { DEFAULT_MONOCHROME_KIND }
                ?: DEFAULT_MONOCHROME_KIND
            AppSettings.setRemoteMonochromeFlags(
                enabled = monoEnabled,
                baseUrl = monoUrl,
                kind = monoKind,
            )
            _monochromeConfig.value = MonochromeRemoteConfig(
                enabled = monoEnabled,
                baseUrl = monoUrl,
                kind = monoKind,
            )
            lastSyncedAt.set(now)
            recompute()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Using cached feature flags (sync skipped: ${e.message})")
            recompute()
        }
    }

    internal fun isDateReached(startDate: String, today: LocalDate): Boolean {
        if (startDate.isBlank()) return false
        val parsed = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull() ?: return false
        return !today.isBefore(parsed)
    }

    const val DEFAULT_REPLAY26_START_DATE = "2026-12-15"
    const val DEFAULT_REPLAY26_YEAR = 2026
    const val DEFAULT_MONOCHROME_BASE_URL = "https://conductor.monochrome.st"
    const val DEFAULT_MONOCHROME_KIND = "conductor"
}
