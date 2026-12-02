package com.music.bitchord.data

import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.model.UserPlaylist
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
    private const val SPOTIFY_PREFIX = "spotify:"
    private const val LOCAL_GROUP_PREFIX = "local:group:"
    private const val SOUNDCHORD_ORIGIN = "soundchord"
    private const val SOUNDCHORD_REPLAY_ORIGIN = "soundchord replay"
    private const val APPLE_MUSIC_CURATOR_PREFIX = "apple music"

    /** Playlist ID prefixes on YouTube Music that are automatic or non-editable. */
    private val NON_EDITABLE_YT_PREFIXES = listOf("LM", "SE", "RD", "OLAK", "MPRE")

    private val AUTO_PLAYLIST_SUBTITLE_MARKERS = setOf(
        "auto playlist",
        "auto-playlist",
        "lista automática",
        "lista automatica",
        "playlist automática",
        "playlist automatica",
        "lista de reproducción automática",
        "lista de reproduccion automatica",
    )

    private val EXTERNAL_CURATOR_MARKERS = setOf(
        "youtube music",
        "youtube",
        "spotify",
    )

    private val AUTO_EPISODES_TITLES = setOf(
        "new episodes",
        "nuevos episodios",
        "nuevas episodios",
        "episodios nuevos",
        "new podcasts",
        "nuevos capítulos",
        "nuevos capitulos",
        "episodes for later",
        "episodios para más tarde",
        "episodios para mas tarde",
    )

    private val AUTO_LIKED_TITLES = setOf(
        "liked music",
        "música que me gusta",
        "musica que me gusta",
        "canciones que me gustan",
        "liked songs",
    )

    /** Normalizes a playlist or browse ID by stripping `VL`, `local:playlist:`, and `local:offline:` prefixes. */
    fun normalizePlaylistKey(id: String?): String {
        var clean = id?.trim().orEmpty()
        if (clean.startsWith("VL")) clean = clean.removePrefix("VL")
        clean = clean
            .removePrefix("local:playlist:")
            .removePrefix(OfflinePlaylists.PREFIX)
        if (clean.startsWith("VL")) clean = clean.removePrefix("VL")
        return clean
    }

    /** True when [id] identifies an annual Replay playlist (`replay_year_*`, `replay_<year>`, etc.). */
    fun isReplayAnnualId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        if (LocalPlaylistStore.isReplayAnnualId(id)) return true
        val clean = normalizePlaylistKey(id).lowercase(Locale.ROOT)
        return clean.startsWith(LocalPlaylistStore.REPLAY_YEAR_ID_PREFIX) ||
            LocalPlaylistStore.isReplayAnnualId(clean)
    }

    /** True when [id] carries an Apple Music editorial prefix (`apple:playlist:`, `am_`, `apple_`, `pl.`, etc.). */
    fun isAppleEditorialId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val raw = id.trim().lowercase(Locale.ROOT)
        val clean = normalizePlaylistKey(id).lowercase(Locale.ROOT)
        return raw.startsWith(APPLE_PAGE_PREFIX) ||
            raw.startsWith(APPLE_SHORT_PREFIX) ||
            raw.startsWith(AM_COLON_PREFIX) ||
            clean.startsWith(APPLE_PAGE_PREFIX) ||
            clean.startsWith(APPLE_SHORT_PREFIX) ||
            clean.startsWith(AM_COLON_PREFIX) ||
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

    /**
     * True when [browseId], [title], or [subtitle] identifies an automatic, system-generated, or
     * external read-only playlist (e.g. Liked Music / `LM`, New Episodes / `SE`, YouTube mixes
     * `RD*`, offline `liked`, or official YouTube Music / Spotify curated playlists).
     */
    fun isAutoOrSystemReadOnlyPlaylist(
        browseId: String?,
        title: String? = null,
        subtitle: String? = null,
    ): Boolean {
        val raw = browseId?.trim().orEmpty()
        val rawLower = raw.lowercase(Locale.ROOT)
        val clean = normalizePlaylistKey(browseId)
        val cleanLower = clean.lowercase(Locale.ROOT)
        val cleanUpper = clean.uppercase(Locale.ROOT)

        if (rawLower.startsWith(SPOTIFY_PREFIX) ||
            cleanLower.startsWith(SPOTIFY_PREFIX) ||
            rawLower.startsWith(LOCAL_GROUP_PREFIX) ||
            rawLower == "${OfflinePlaylists.PREFIX}${OfflinePlaylists.LIKED_ID}" ||
            cleanLower == OfflinePlaylists.LIKED_ID
        ) {
            return true
        }

        if (NON_EDITABLE_YT_PREFIXES.any { cleanUpper.startsWith(it) }) {
            return true
        }

        if (!subtitle.isNullOrBlank()) {
            val segments = splitMetadataSegments(subtitle)
            if (segments.any { seg ->
                    val lower = seg.lowercase(Locale.ROOT)
                    lower in AUTO_PLAYLIST_SUBTITLE_MARKERS || lower in EXTERNAL_CURATOR_MARKERS
                }
            ) {
                return true
            }
        }

        val normalizedTitle = title?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalizedTitle in AUTO_EPISODES_TITLES) {
            return true
        }
        if (normalizedTitle in AUTO_LIKED_TITLES &&
            (clean.isBlank() || !cleanUpper.startsWith("PL"))
        ) {
            return true
        }

        return false
    }

    /**
     * True when a playlist is a genuine user-owned, editable destination suitable for the
     * "Add to playlist" (`Añadir a la lista`) modal selector.
     *
     * Excludes:
     * - Editorial Apple Music playlists (live, local, or saved to YouTube Music)
     * - Annual Replay playlists (`Replay ’26` / `replay_year_*`)
     * - Automatic or read-only system/external playlists (`Liked Music`, `New Episodes`, `RD*`,
     *   offline `liked`, `YouTube Music` / `Spotify` curated playlists, etc.)
     * - Playlists whose ownership is explicitly known to be `false` in [ownedPlaylists]
     * - Local or motion-tracked playlists attributed to an external curator
     */
    fun isEditableUserPlaylistDestination(
        browseId: String?,
        title: String? = null,
        subtitle: String? = null,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
        ownedPlaylists: Map<String, Boolean> = emptyMap(),
    ): Boolean {
        if (browseId.isNullOrBlank()) return false

        if (isCuratedNonEditable(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                localPlaylists = localPlaylists,
                motionEntries = motionEntries,
            )
        ) {
            return false
        }

        if (isAutoOrSystemReadOnlyPlaylist(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
            )
        ) {
            return false
        }

        val clean = normalizePlaylistKey(browseId)
        val explicitOwnership = ownedPlaylists[browseId]
            ?: ownedPlaylists["VL$clean"]
            ?: ownedPlaylists[clean]
        if (explicitOwnership == false) return false

        val local = lookupLocalPlaylist(browseId, localPlaylists)
        if (local != null && (!local.applePlaylistId.isNullOrBlank() || !local.author.isNullOrBlank())) {
            return false
        }

        val motion = lookupMotionEntry(browseId, motionEntries)
        if (motion != null && (!motion.applePlaylistId.isNullOrBlank() || !motion.author.isNullOrBlank())) {
            return false
        }

        return true
    }

    /**
     * Filters [playlists] down to exclusively the user's own editable playlists for the
     * "Add to playlist" (`Añadir a la lista`) modal selector, preserving the original order.
     */
    fun filterEditableUserPlaylists(
        playlists: List<UserPlaylist>,
        localPlaylists: List<LocalPlaylist> = LocalPlaylistStore.playlists.value,
        motionEntries: Map<String, PlaylistMotionEntry> = PlaylistMotionStore.entryMap.value,
        ownedPlaylists: Map<String, Boolean> = emptyMap(),
    ): List<UserPlaylist> = playlists.filter { playlist ->
        isEditableUserPlaylistDestination(
            browseId = playlist.playlistId,
            title = playlist.title,
            subtitle = playlist.subtitle,
            localPlaylists = localPlaylists,
            motionEntries = motionEntries,
            ownedPlaylists = ownedPlaylists,
        )
    }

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
        val clean = normalizePlaylistKey(browseId)
        return motionEntries[key]
            ?: motionEntries[clean]
            ?: motionEntries[browseId]
            ?: motionEntries["VL$key"]
            ?: motionEntries["VL$clean"]
    }

    private fun splitMetadataSegments(raw: String): List<String> =
        raw.split("•", "·", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
