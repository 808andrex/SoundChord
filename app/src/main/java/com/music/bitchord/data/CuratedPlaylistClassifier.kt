package com.music.bitchord.data

import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.spotify.LocalPlaylist
import com.music.bitchord.data.spotify.LocalPlaylistStore
import java.util.Locale

/**
 * Distinguishes system-generated or editorial playlists from user-created playlists so that
 * playlist detail headers and `•••` contextual menus only offer editing, renaming, and reordering
 * on playlists the user genuinely owns and curates.
 */
enum class CuratedPlaylistKind {
    NONE,
    REPLAY_ANNUAL,
    APPLE_MUSIC_EDITORIAL,
}

object CuratedPlaylistClassifier {

    private const val APPLE_PAGE_PREFIX = "apple:playlist:"
    private const val APPLE_SHORT_PREFIX = "apple:"
    private const val AM_COLON_PREFIX = "am:"
    private const val AM_UNDERSCORE_PREFIX = "am_"
    private const val APPLE_UNDERSCORE_PREFIX = "apple_"
    private const val APPLE_PL_PREFIX = "pl."
    private const val SOUNDCHORD_ORIGIN = "soundchord"
    private const val SOUNDCHORD_REPLAY_ORIGIN = "soundchord replay"
    private const val APPLE_MUSIC_CURATOR_PREFIX = "apple music"

    /** Normalizes a playlist or browse ID by stripping `local:playlist:` and `VL` prefixes. */
    fun normalizePlaylistKey(id: String?): String =
        id?.trim()
            ?.removePrefix("local:playlist:")
            ?.removePrefix("VL")
            .orEmpty()

    /** True when [id] identifies an annual Replay playlist (`replay_year_*`, `replay_<year>`, etc.). */
    fun isReplayAnnualId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        if (LocalPlaylistStore.isReplayAnnualId(id)) return true
        val clean = normalizePlaylistKey(id).lowercase(Locale.ROOT)
        return clean.startsWith(LocalPlaylistStore.REPLAY_YEAR_ID_PREFIX)
    }

    /** True when [id] carries an Apple Music editorial prefix (`apple:playlist:`, `am_`, `apple_`, `pl.`, etc.). */
    fun isAppleEditorialId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val raw = id.trim().lowercase(Locale.ROOT)
        val clean = normalizePlaylistKey(id).lowercase(Locale.ROOT)
        return raw.startsWith(APPLE_PAGE_PREFIX) ||
            raw.startsWith(APPLE_SHORT_PREFIX) ||
            raw.startsWith(AM_COLON_PREFIX) ||
            clean.startsWith(AM_UNDERSCORE_PREFIX) ||
            clean.startsWith(APPLE_UNDERSCORE_PREFIX) ||
            clean.startsWith(APPLE_PL_PREFIX) ||
            clean.contains(":$APPLE_PL_PREFIX")
    }

    /** True when [authorOrSubtitle] names `SoundChord` as the playlist origin/curator. */
    fun isSoundChordSystemSource(authorOrSubtitle: String?): Boolean {
        if (authorOrSubtitle.isNullOrBlank()) return false
        return splitMetadataSegments(authorOrSubtitle).any { segment ->
            val lower = segment.lowercase(Locale.ROOT)
            lower == SOUNDCHORD_ORIGIN || lower == SOUNDCHORD_REPLAY_ORIGIN
        }
    }

    /** True when [authorOrSubtitle] names `Apple Music` (or an `Apple Music *` curator). */
    fun isAppleMusicCurator(authorOrSubtitle: String?): Boolean {
        if (authorOrSubtitle.isNullOrBlank()) return false
        return splitMetadataSegments(authorOrSubtitle).any { segment ->
            val lower = segment.lowercase(Locale.ROOT)
            lower == APPLE_MUSIC_CURATOR_PREFIX || lower.startsWith("$APPLE_MUSIC_CURATOR_PREFIX ")
        }
    }

    /**
     * Classifies a playlist using its ID, title/subtitle, persisted [LocalPlaylistStore] entry,
     * and [PlaylistMotionStore] editorial metadata.
     */
    fun classify(
        browseId: String?,
        title: String? = null,
        subtitle: String? = null,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
        isReplayFlag: Boolean = false,
    ): CuratedPlaylistKind {
        // 1. Annual Replay (`Replay ’26` / `ReplayYear`)
        if (isReplayFlag || isReplayAnnualId(browseId)) {
            return CuratedPlaylistKind.REPLAY_ANNUAL
        }

        val local = lookupLocalPlaylist(browseId, localPlaylists)
        if (local != null) {
            if (LocalPlaylistStore.replayYearOf(local) != null || isSoundChordSystemSource(local.author)) {
                return CuratedPlaylistKind.REPLAY_ANNUAL
            }
        }

        val motion = lookupMotionEntry(browseId, motionEntries)
        if (motion != null && isSoundChordSystemSource(motion.author)) {
            return CuratedPlaylistKind.REPLAY_ANNUAL
        }

        if (isSoundChordSystemSource(subtitle)) {
            return CuratedPlaylistKind.REPLAY_ANNUAL
        }

        if (LocalPlaylistStore.replayYearOfTitle(title) != null &&
            (browseId.isNullOrBlank() || browseId.startsWith("local:") || local != null)
        ) {
            return CuratedPlaylistKind.REPLAY_ANNUAL
        }

        // 2. Editorial Apple Music playlist (live, saved locally, or saved to YouTube Music)
        if (isAppleEditorialId(browseId)) {
            return CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL
        }

        if (local != null) {
            if (!local.applePlaylistId.isNullOrBlank() ||
                isAppleEditorialId(local.id) ||
                isAppleMusicCurator(local.author)
            ) {
                return CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL
            }
        }

        if (motion != null) {
            if (!motion.applePlaylistId.isNullOrBlank() ||
                isAppleMusicCurator(motion.author)
            ) {
                return CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL
            }
        }

        if (isAppleMusicCurator(subtitle)) {
            return CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL
        }

        return CuratedPlaylistKind.NONE
    }

    fun isCuratedNonEditable(
        browseId: String?,
        title: String? = null,
        subtitle: String? = null,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
        isReplayFlag: Boolean = false,
    ): Boolean = classify(
        browseId = browseId,
        title = title,
        subtitle = subtitle,
        localPlaylists = localPlaylists,
        motionEntries = motionEntries,
        isReplayFlag = isReplayFlag,
    ) != CuratedPlaylistKind.NONE

    /** Extracts a canonical Apple Music playlist ID (e.g. `pl.xxx`) from [browseId], if present. */
    fun extractApplePlaylistId(browseId: String?): String? {
        if (browseId.isNullOrBlank()) return null
        val raw = browseId.trim()
        return when {
            raw.startsWith(APPLE_PAGE_PREFIX, ignoreCase = true) -> {
                val rest = raw.substring(APPLE_PAGE_PREFIX.length)
                val id = if (rest.contains(":")) rest.substringAfter(":") else rest
                id.takeIf { it.isNotBlank() }
            }
            raw.startsWith(APPLE_SHORT_PREFIX, ignoreCase = true) -> {
                val rest = raw.substring(APPLE_SHORT_PREFIX.length)
                val id = if (rest.contains(":")) rest.substringAfter(":") else rest
                id.takeIf { it.isNotBlank() }
            }
            raw.startsWith(AM_COLON_PREFIX, ignoreCase = true) -> {
                raw.substring(AM_COLON_PREFIX.length).takeIf { it.isNotBlank() }
            }
            else -> {
                val clean = normalizePlaylistKey(raw)
                clean.takeIf { it.startsWith(APPLE_PL_PREFIX, ignoreCase = true) }
            }
        }
    }

    fun extractAppleStorefront(browseId: String?): String? {
        if (browseId.isNullOrBlank()) return null
        val raw = browseId.trim()
        if (raw.startsWith(APPLE_PAGE_PREFIX, ignoreCase = true)) {
            val rest = raw.substring(APPLE_PAGE_PREFIX.length)
            if (rest.contains(":")) {
                return rest.substringBefore(":").lowercase(Locale.ROOT).takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    fun resolveApplePlaylistId(
        browseId: String?,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
    ): String? {
        val local = lookupLocalPlaylist(browseId, localPlaylists)
        if (!local?.applePlaylistId.isNullOrBlank()) return local?.applePlaylistId
        val motion = lookupMotionEntry(browseId, motionEntries)
        if (!motion?.applePlaylistId.isNullOrBlank()) return motion?.applePlaylistId
        return extractApplePlaylistId(browseId)
    }

    fun resolveAppleShareUrl(
        browseId: String?,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
    ): String? {
        val appleId = resolveApplePlaylistId(browseId, localPlaylists, motionEntries) ?: return null
        val local = lookupLocalPlaylist(browseId, localPlaylists)
        val motion = lookupMotionEntry(browseId, motionEntries)
        val storefront = local?.storefront?.takeIf { it.isNotBlank() }
            ?: motion?.storefront?.takeIf { it.isNotBlank() }
            ?: extractAppleStorefront(browseId)
            ?: "us"
        return "https://music.apple.com/${storefront.lowercase(Locale.ROOT)}/playlist/$appleId"
    }

    fun lookupLocalPlaylist(
        browseId: String?,
        localPlaylists: List<LocalPlaylist>,
    ): LocalPlaylist? {
        if (browseId.isNullOrBlank()) return null
        val clean = normalizePlaylistKey(browseId)
        val direct = localPlaylists.firstOrNull {
            it.browseId == browseId ||
                it.id == browseId ||
                it.id == clean ||
                (!it.applePlaylistId.isNullOrBlank() && it.applePlaylistId == clean)
        }
        if (direct != null) return direct
        val replayYear = LocalPlaylistStore.replayYearOfId(clean) ?: return null
        return localPlaylists.firstOrNull { LocalPlaylistStore.replayYearOf(it) == replayYear }
    }

    fun lookupMotionEntry(
        browseId: String?,
        motionEntries: Map<String, PlaylistMotionEntry>,
    ): PlaylistMotionEntry? {
        if (browseId.isNullOrBlank()) return null
        val key = PlaylistMotionStore.normalizeId(browseId)
        return motionEntries[key]
            ?: motionEntries[browseId]
            ?: motionEntries["VL$key"]
    }

    private fun splitMetadataSegments(raw: String): List<String> =
        raw.split("•", "·", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
