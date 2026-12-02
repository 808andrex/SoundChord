package com.music.bitchord.data

import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.spotify.LocalPlaylist
import com.music.bitchord.data.spotify.LocalPlaylistStore
import java.time.LocalDateTime
import java.util.Locale

/**
 * Snapshot of the user's live Library playlist state used by [FeaturedLibraryPlaylistResolver]
 * to select, hydrate, and reactively reconcile the Hero "Featured playlist" (`Playlist destacada`)
 * card in Home's `Top Picks for You` carousel (Ticket #98).
 */
data class LibraryFeaturedSnapshot(
    val remotePlaylists: List<UserPlaylist>,
    val localPlaylists: List<LocalPlaylist>,
    val motionEntries: Map<String, PlaylistMotionEntry>,
    val customCovers: Map<String, String>,
    val ownedPlaylists: Map<String, Boolean> = emptyMap(),
    val optimisticCounts: Map<String, Int> = emptyMap(),
    val pendingDeletedIds: Set<String> = emptySet(),
    val remotePlaylistsLoaded: Boolean = true,
    val listenerDisplayName: String? = null,
)

/**
 * Resolves and reconciles the Library-backed "Featured playlist" (`Playlist destacada`) card
 * inside Home's Hero carousel (`TopPicksShelf`).
 *
 * Guarantees:
 * 1. Official / custom covers (`PlaylistCovers`, `LocalPlaylist.customCoverUri`,
 *    `PlaylistMotionStore.coverUrl`, `LocalPlaylist.coverUrl`, and `cover_replay_26` for
 *    annual Replay playlists) ALWAYS take precedence over generic 4-song collages.
 * 2. Editorial / system playlists (`CuratedPlaylistClassifier.classify != NONE`) NEVER fall back
 *    to YouTube's auto-generated 4-song collage and NEVER attribute authorship to the user.
 * 3. User-created playlists fall back to a 4-song collage ONLY when no custom cover is assigned,
 *    and display the user's name only when the playlist genuinely belongs to the user.
 * 4. Deleting a playlist from Library immediately invalidates and replaces (or hides) the Hero
 *    card and repairs any stale cached snapshot.
 */
object FeaturedLibraryPlaylistResolver {

    private val NON_FEATUREABLE_YT_PREFIXES = listOf("LM", "SE", "RD", "OLAK", "MPRE")

    private val GENERIC_SUBTITLE_MARKERS = setOf(
        "playlist",
        "lista de reproducción",
        "lista de reproduccion",
        "auto playlist",
        "auto-playlist",
        "lista automática",
        "lista automatica",
        "playlist automática",
        "playlist automatica",
        "lista de reproducción automática",
        "lista de reproduccion automatica",
        "daftar putar",
        "danh sách phát",
        "再生リスト",
        "재생목록",
    )

    private val TRACK_COUNT_WORDS = listOf(
        "tracks", "track",
        "pistas", "pista",
        "songs", "song",
        "canciones", "canción", "cancion",
        "morceaux", "morceau",
        "brani", "brano",
        "músicas", "música", "musicas", "musica",
        "titel", "utworów", "utwory", "utwór",
        "треков", "трека", "трек",
        "bài hát", "lagu", "şarkı", "שירים", "गाने", "曲", "곡",
    )

    private val VIEW_COUNT_WORDS = listOf(
        "views", "view", "vistas", "visualizaciones", "plays", "play", "reproducciones",
    )

    private val AUTO_SKIP_TITLES = setOf(
        "liked music",
        "música que me gusta",
        "musica que me gusta",
        "canciones que me gustan",
        "liked songs",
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

    private val DIGIT_RUN_REGEX = Regex("""\d[\d,.]*""")

    /**
     * Resolves all currently eligible Library playlists as Hero [TopPick] candidates, preserving
     * deterministic ordering and deduplicating playlists backed by both YouTube Music and
     * [LocalPlaylistStore].
     */
    fun resolveCandidates(
        snapshot: LibraryFeaturedSnapshot,
        excludedCatalogKeys: Set<String> = emptySet(),
        replayCoverProvider: ((Int) -> String?)? = null,
        formatTrackCount: (Int) -> String,
    ): List<TopPick> {
        val normalizedDeleted = snapshot.pendingDeletedIds
            .map { CuratedPlaylistClassifier.normalizePlaylistKey(it) }
            .filter { it.isNotEmpty() }
            .toSet()

        val normalizedExcluded = excludedCatalogKeys
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val result = mutableListOf<TopPick>()
        val seenLocalIds = HashSet<String>()
        val seenAppleIds = HashSet<String>()
        val seenBrowseKeys = HashSet<String>()

        // 1. Remote YouTube Music library playlists (merged with local + motion + custom cover metadata)
        for (remote in snapshot.remotePlaylists) {
            val normId = CuratedPlaylistClassifier.normalizePlaylistKey(remote.playlistId)
            if (normId.isEmpty() || normId in normalizedDeleted) continue
            if (isNonFeatureableSystemPlaylist(remote.browseId, remote.title)) continue

            val motion = CuratedPlaylistClassifier.lookupMotionEntry(remote.browseId, snapshot.motionEntries)
                ?: CuratedPlaylistClassifier.lookupMotionEntry(normId, snapshot.motionEntries)
            val appleId = motion?.applePlaylistId?.takeIf { it.isNotBlank() }
                ?: CuratedPlaylistClassifier.extractApplePlaylistId(remote.browseId)
            val matchingLocal = CuratedPlaylistClassifier.lookupLocalPlaylist(remote.browseId, snapshot.localPlaylists)
                ?: appleId?.let { id -> snapshot.localPlaylists.firstOrNull { it.applePlaylistId == id } }

            if (matchingLocal != null) {
                val localNorm = CuratedPlaylistClassifier.normalizePlaylistKey(matchingLocal.id)
                if (localNorm in normalizedDeleted) continue
                seenLocalIds += localNorm
            }

            val effectiveAppleId = appleId ?: matchingLocal?.applePlaylistId?.takeIf { it.isNotBlank() }
            if (isExcludedByCatalog(remote.browseId, normId, effectiveAppleId, remote.title, normalizedExcluded)) {
                if (effectiveAppleId != null) seenAppleIds += effectiveAppleId.lowercase(Locale.ROOT)
                continue
            }

            val pick = buildCandidatePick(
                browseId = remote.browseId,
                normalizedId = normId,
                title = remote.title,
                rawSubtitle = remote.subtitle,
                remoteThumbnailUrl = remote.thumbnailUrl,
                local = matchingLocal,
                motion = motion,
                snapshot = snapshot,
                replayCoverProvider = replayCoverProvider,
                formatTrackCount = formatTrackCount,
            ) ?: continue

            if (!seenBrowseKeys.add(normId.lowercase(Locale.ROOT))) continue
            if (effectiveAppleId != null) seenAppleIds += effectiveAppleId.lowercase(Locale.ROOT)
            result += pick
        }

        // 2. Local playlists (Replay '26, local Apple Music saves, imported / local user playlists)
        for (local in snapshot.localPlaylists) {
            val normId = CuratedPlaylistClassifier.normalizePlaylistKey(local.id)
            if (normId.isEmpty() || normId in normalizedDeleted || normId in seenLocalIds) continue
            if (isNonFeatureableSystemPlaylist(local.browseId, local.title)) continue

            val appleId = local.applePlaylistId?.takeIf { it.isNotBlank() }
            if (appleId != null && appleId.lowercase(Locale.ROOT) in seenAppleIds) continue
            if (isExcludedByCatalog(local.browseId, normId, appleId, local.title, normalizedExcluded)) continue

            val motion = CuratedPlaylistClassifier.lookupMotionEntry(local.browseId, snapshot.motionEntries)
                ?: CuratedPlaylistClassifier.lookupMotionEntry(normId, snapshot.motionEntries)
                ?: appleId?.let { CuratedPlaylistClassifier.lookupMotionEntry(it, snapshot.motionEntries) }

            val pick = buildCandidatePick(
                browseId = local.browseId,
                normalizedId = normId,
                title = local.title,
                rawSubtitle = local.author.orEmpty(),
                remoteThumbnailUrl = null,
                local = local,
                motion = motion,
                snapshot = snapshot,
                replayCoverProvider = replayCoverProvider,
                formatTrackCount = formatTrackCount,
            ) ?: continue

            if (!seenBrowseKeys.add(normId.lowercase(Locale.ROOT))) continue
            if (appleId != null) seenAppleIds += appleId.lowercase(Locale.ROOT)
            result += pick
        }

        return result
    }

    /** Selects the deterministic 2-hour Hero candidate from [candidates], or null when none exist. */
    fun selectForSlot(
        candidates: List<TopPick>,
        now: LocalDateTime = LocalDateTime.now(),
    ): TopPick? {
        if (candidates.isEmpty()) return null
        val slot2Hours = (now.dayOfYear * 12 + (now.hour / 2)).coerceAtLeast(0)
        return candidates[slot2Hours % candidates.size]
    }

    /** Convenience entry point for `TopPicks.libraryPlaylistHeroResolver`. */
    fun resolveFeaturedPick(
        snapshot: LibraryFeaturedSnapshot,
        now: LocalDateTime = LocalDateTime.now(),
        excludedCatalogKeys: Set<String> = emptySet(),
        replayCoverProvider: ((Int) -> String?)? = null,
        formatTrackCount: (Int) -> String,
    ): TopPick? {
        val candidates = resolveCandidates(
            snapshot = snapshot,
            excludedCatalogKeys = excludedCatalogKeys,
            replayCoverProvider = replayCoverProvider,
            formatTrackCount = formatTrackCount,
        )
        return selectForSlot(candidates, now)
    }

    /**
     * Reconciles an existing `TopPicks` list against the user's live Library snapshot:
     * - If the currently featured Library playlist still exists, refreshes its cover, title,
     *   real curator, and track count in-place (auto-repairing any pre-#98 cached card).
     * - If the currently featured Library playlist was deleted (or became ineligible), replaces it
     *   immediately in-place with another eligible Library playlist — or drops the card if none
     *   remain.
     * - Leaves all non-Library Hero cards (stations, moods, releases, artists, and live Apple
     *   Music catalog recommendations) completely untouched.
     */
    fun reconcileTopPicks(
        currentPicks: List<TopPick>,
        snapshot: LibraryFeaturedSnapshot,
        now: LocalDateTime = LocalDateTime.now(),
        replayCoverProvider: ((Int) -> String?)? = null,
        formatTrackCount: (Int) -> String,
    ): List<TopPick> {
        if (currentPicks.isEmpty()) return currentPicks

        val excludedCatalogKeys = extractCatalogEditorialKeys(currentPicks)
        val candidates = resolveCandidates(
            snapshot = snapshot,
            excludedCatalogKeys = excludedCatalogKeys,
            replayCoverProvider = replayCoverProvider,
            formatTrackCount = formatTrackCount,
        )
        val candidatesByNormId = candidates.associateBy {
            CuratedPlaylistClassifier.normalizePlaylistKey(it.browseId).lowercase(Locale.ROOT)
        }
        val normalizedDeleted = snapshot.pendingDeletedIds
            .map { CuratedPlaylistClassifier.normalizePlaylistKey(it).lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val result = ArrayList<TopPick>(currentPicks.size)
        var includedLibraryCard = false

        for (pick in currentPicks) {
            if (!pick.isLibraryFeaturedPlaylist) {
                result += pick
                continue
            }
            if (includedLibraryCard) {
                // Keep at most one Library-backed Featured Playlist card in the Hero row.
                continue
            }

            val normId = CuratedPlaylistClassifier.normalizePlaylistKey(pick.browseId)
            val normLower = normId.lowercase(Locale.ROOT)

            // 1. Explicitly pending deletion -> immediately replace or hide.
            if (normLower in normalizedDeleted) {
                selectForSlot(candidates, now)?.let { replacement ->
                    result += replacement
                    includedLibraryCard = true
                }
                continue
            }

            // 2. Live match in current Library candidates -> refresh metadata/cover/curator in-place.
            val liveMatch = candidatesByNormId[normLower]
                ?: findMatchingReplayCandidate(pick.browseId, candidates)
            if (liveMatch != null) {
                result += liveMatch
                includedLibraryCard = true
                continue
            }

            // 3. Local playlist not present in LocalPlaylistStore -> deleted immediately!
            val isLocalCard = pick.browseId?.startsWith("local:") == true
            if (isLocalCard || snapshot.remotePlaylistsLoaded) {
                selectForSlot(candidates, now)?.let { replacement ->
                    result += replacement
                    includedLibraryCard = true
                }
                continue
            }

            // 4. Cold start before remote YouTube playlists finish loading:
            //    repair curated cover/curator immediately if metadata is known locally,
            //    or discard if it's a curated playlist with no valid official cover.
            val repaired = repairPendingRemotePick(
                pick = pick,
                normalizedId = normId,
                snapshot = snapshot,
                replayCoverProvider = replayCoverProvider,
                formatTrackCount = formatTrackCount,
            )
            if (repaired != null) {
                result += repaired
                includedLibraryCard = true
            } else {
                selectForSlot(candidates, now)?.let { replacement ->
                    result += replacement
                    includedLibraryCard = true
                }
            }
        }

        return result
    }

    /** Extracts catalog editorial keys from non-library `EDITORIAL_PLAYLIST` cards to prevent duplicates. */
    fun extractCatalogEditorialKeys(picks: List<TopPick>): Set<String> = buildSet {
        for (pick in picks) {
            if (pick.kind == TopPickKind.EDITORIAL_PLAYLIST && !pick.isLibraryFeaturedPlaylist) {
                pick.browseId?.let { bid ->
                    val clean = bid.trim().lowercase(Locale.ROOT)
                    if (clean.isNotEmpty()) {
                        add(clean)
                        if (clean.contains(":")) add(clean.substringAfterLast(":"))
                    }
                }
                pick.title.trim().takeIf { it.isNotEmpty() }?.let { add(it.lowercase(Locale.ROOT)) }
            }
        }
    }

    private fun buildCandidatePick(
        browseId: String,
        normalizedId: String,
        title: String,
        rawSubtitle: String,
        remoteThumbnailUrl: String?,
        local: LocalPlaylist?,
        motion: PlaylistMotionEntry?,
        snapshot: LibraryFeaturedSnapshot,
        replayCoverProvider: ((Int) -> String?)?,
        formatTrackCount: (Int) -> String,
    ): TopPick? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null

        val kind = CuratedPlaylistClassifier.classify(
            browseId = browseId,
            title = cleanTitle,
            subtitle = rawSubtitle,
            localPlaylists = snapshot.localPlaylists,
            motionEntries = snapshot.motionEntries,
        )

        val trackCount = resolveTrackCount(normalizedId, rawSubtitle, local, snapshot.optimisticCounts)
        // Skip explicitly empty playlists (e.g. brand-new 0-track lists).
        if (trackCount == 0) return null

        val replayYear = if (kind == CuratedPlaylistKind.REPLAY_ANNUAL) {
            local?.let { LocalPlaylistStore.replayYearOf(it) }
                ?: LocalPlaylistStore.replayYearOfId(browseId)
                ?: LocalPlaylistStore.replayYearOfTitle(cleanTitle)
        } else null

        val images = resolveArtworkImages(
            kind = kind,
            normalizedId = normalizedId,
            replayYear = replayYear,
            remoteThumbnailUrl = remoteThumbnailUrl,
            local = local,
            motion = motion,
            customCovers = snapshot.customCovers,
            replayCoverProvider = replayCoverProvider,
        )
        if (images.isEmpty()) return null

        val curator = resolveCurator(
            kind = kind,
            browseId = browseId,
            normalizedId = normalizedId,
            title = cleanTitle,
            rawSubtitle = rawSubtitle,
            local = local,
            motion = motion,
            snapshot = snapshot,
        )

        val formattedSubtitle = buildFormattedSubtitle(
            curator = curator,
            trackCount = trackCount,
            formatTrackCount = formatTrackCount,
        )

        return TopPick(
            kind = TopPickKind.EDITORIAL_PLAYLIST,
            title = cleanTitle,
            subtitle = formattedSubtitle,
            images = images,
            browseId = browseId,
            isLibraryPlaylist = true,
        )
    }

    private fun repairPendingRemotePick(
        pick: TopPick,
        normalizedId: String,
        snapshot: LibraryFeaturedSnapshot,
        replayCoverProvider: ((Int) -> String?)?,
        formatTrackCount: (Int) -> String,
    ): TopPick? {
        val motion = CuratedPlaylistClassifier.lookupMotionEntry(pick.browseId, snapshot.motionEntries)
            ?: CuratedPlaylistClassifier.lookupMotionEntry(normalizedId, snapshot.motionEntries)
        val local = CuratedPlaylistClassifier.lookupLocalPlaylist(pick.browseId, snapshot.localPlaylists)
        val kind = CuratedPlaylistClassifier.classify(
            browseId = pick.browseId,
            title = pick.title,
            subtitle = pick.subtitle,
            localPlaylists = snapshot.localPlaylists,
            motionEntries = snapshot.motionEntries,
        )
        val replayYear = if (kind == CuratedPlaylistKind.REPLAY_ANNUAL) {
            local?.let { LocalPlaylistStore.replayYearOf(it) }
                ?: LocalPlaylistStore.replayYearOfId(pick.browseId)
                ?: LocalPlaylistStore.replayYearOfTitle(pick.title)
        } else null

        val images = resolveArtworkImages(
            kind = kind,
            normalizedId = normalizedId,
            replayYear = replayYear,
            remoteThumbnailUrl = pick.images.firstOrNull(),
            local = local,
            motion = motion,
            customCovers = snapshot.customCovers,
            replayCoverProvider = replayCoverProvider,
        )
        if (images.isEmpty()) return null

        val curator = resolveCurator(
            kind = kind,
            browseId = pick.browseId.orEmpty(),
            normalizedId = normalizedId,
            title = pick.title,
            rawSubtitle = pick.subtitle,
            local = local,
            motion = motion,
            snapshot = snapshot,
        )
        val trackCount = resolveTrackCount(normalizedId, pick.subtitle, local, snapshot.optimisticCounts)
        val subtitle = buildFormattedSubtitle(curator, trackCount, formatTrackCount)
            .ifBlank { pick.subtitle }

        return pick.copy(
            subtitle = subtitle,
            images = images,
            isLibraryPlaylist = true,
        )
    }

    private fun resolveArtworkImages(
        kind: CuratedPlaylistKind,
        normalizedId: String,
        replayYear: Int?,
        remoteThumbnailUrl: String?,
        local: LocalPlaylist?,
        motion: PlaylistMotionEntry?,
        customCovers: Map<String, String>,
        replayCoverProvider: ((Int) -> String?)?,
    ): List<String> {
        val canonicalReplayId = replayYear?.let { LocalPlaylistStore.replayYearId(it) }
        val appleId = motion?.applePlaylistId?.takeIf { it.isNotBlank() }
            ?: local?.applePlaylistId?.takeIf { it.isNotBlank() }

        fun lookupCustomCover(): String? {
            val keys = listOfNotNull(
                canonicalReplayId,
                normalizedId,
                local?.id,
                appleId,
            ).map { PlaylistCovers.normalizePlaylistId(it) }.distinct()
            for (k in keys) {
                val found = customCovers[k]?.takeIf(::isValidArtworkUrl)
                if (found != null) return found
            }
            return null
        }

        // 1. Annual Replay: always official cover_replay_26 / saved file cover, NEVER a 4-song collage.
        if (kind == CuratedPlaylistKind.REPLAY_ANNUAL) {
            val official = lookupCustomCover()
                ?: local?.customCoverUri?.takeIf(::isValidArtworkUrl)
                ?: local?.coverUrl?.takeIf(::isValidArtworkUrl)
                ?: motion?.coverUrl?.takeIf(::isValidArtworkUrl)
                ?: replayYear?.let { replayCoverProvider?.invoke(it) }?.takeIf(::isValidArtworkUrl)
            return listOfNotNull(official)
        }

        // 2. Apple Music Editorial: official saved cover ONLY; NEVER YouTube's 4-song collage.
        if (kind == CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL) {
            val official = lookupCustomCover()
                ?: motion?.coverUrl?.takeIf(::isValidArtworkUrl)
                ?: local?.customCoverUri?.takeIf(::isValidArtworkUrl)
                ?: local?.coverUrl?.takeIf(::isValidArtworkUrl)
                ?: remoteThumbnailUrl?.takeIf(::isOfficialEditorialCoverUrl)
            return listOfNotNull(official)
        }

        // 3. User-created (or non-Apple external) playlist:
        //    Prioritize custom / official cover first; fall back to 4-song collage ONLY if none exists.
        val assignedCover = lookupCustomCover()
            ?: local?.customCoverUri?.takeIf(::isValidArtworkUrl)
            ?: motion?.coverUrl?.takeIf(::isValidArtworkUrl)
            ?: local?.coverUrl?.takeIf(::isValidArtworkUrl)
        if (assignedCover != null) {
            return listOf(assignedCover)
        }

        // Fallback for a user's own local playlist with no custom cover: 4-song collage when 4+ distinct covers exist.
        if (local != null) {
            val songCovers = local.songs
                .mapNotNull { it.thumbnailUrl?.takeIf(::isValidArtworkUrl) }
                .distinct()
                .take(4)
            if (songCovers.size == 4) return songCovers
            if (songCovers.isNotEmpty()) return listOf(songCovers.first())
        }

        // Fallback for a YouTube user playlist without custom cover: YouTube's thumbnail.
        val remoteFallback = remoteThumbnailUrl?.takeIf(::isValidArtworkUrl)
        return listOfNotNull(remoteFallback)
    }

    private fun resolveCurator(
        kind: CuratedPlaylistKind,
        browseId: String,
        normalizedId: String,
        title: String,
        rawSubtitle: String,
        local: LocalPlaylist?,
        motion: PlaylistMotionEntry?,
        snapshot: LibraryFeaturedSnapshot,
    ): String? {
        val listenerName = snapshot.listenerDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        val rawAuthor = extractAuthorFromSubtitle(rawSubtitle)

        return when (kind) {
            CuratedPlaylistKind.REPLAY_ANNUAL -> {
                local?.author?.takeIf { CuratedPlaylistClassifier.isSoundChordSystemSource(it) }
                    ?: motion?.author?.takeIf { CuratedPlaylistClassifier.isSoundChordSystemSource(it) }
                    ?: "SoundChord"
            }

            CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL -> {
                motion?.author?.trim()?.takeIf { it.isNotEmpty() && !matchesListener(it, listenerName) }
                    ?: local?.author?.trim()?.takeIf { it.isNotEmpty() && !matchesListener(it, listenerName) }
                    ?: rawAuthor?.takeIf { CuratedPlaylistClassifier.isAppleMusicCurator(it) }
                    ?: "Apple Music"
            }

            CuratedPlaylistKind.NONE -> {
                val explicitOwnership = snapshot.ownedPlaylists[browseId]
                    ?: snapshot.ownedPlaylists["VL$normalizedId"]
                    ?: snapshot.ownedPlaylists[normalizedId]
                val isExternal = explicitOwnership == false ||
                    CuratedPlaylistClassifier.isAutoOrSystemReadOnlyPlaylist(browseId, title, rawSubtitle) ||
                    (!motion?.author.isNullOrBlank() && !matchesListener(motion?.author, listenerName)) ||
                    (!local?.author.isNullOrBlank() && !matchesListener(local?.author, listenerName))

                if (isExternal) {
                    motion?.author?.trim()?.takeIf { it.isNotEmpty() && !matchesListener(it, listenerName) }
                        ?: local?.author?.trim()?.takeIf { it.isNotEmpty() && !matchesListener(it, listenerName) }
                        ?: rawAuthor?.takeIf { !matchesListener(it, listenerName) }
                } else {
                    // Genuine user-created playlist: show user's real name.
                    rawAuthor?.takeIf { it.isNotEmpty() } ?: listenerName
                }
            }
        }
    }

    private fun buildFormattedSubtitle(
        curator: String?,
        trackCount: Int?,
        formatTrackCount: (Int) -> String,
    ): String {
        val parts = buildList {
            curator?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            if (trackCount != null && trackCount > 0) {
                add(formatTrackCount(trackCount))
            }
        }
        return parts.joinToString(" · ")
    }

    private fun resolveTrackCount(
        normalizedId: String,
        rawSubtitle: String,
        local: LocalPlaylist?,
        optimisticCounts: Map<String, Int>,
    ): Int? {
        optimisticCounts[normalizedId]?.let { return it }
        if (local != null && local.songs.isNotEmpty()) return local.songs.size
        val parsed = extractTrackCount(rawSubtitle)
        if (parsed != null) return parsed
        return local?.songs?.size
    }

    internal fun extractTrackCount(subtitle: String?): Int? {
        if (subtitle.isNullOrBlank()) return null
        val segments = subtitle.split("•", "·", "|").map { it.trim() }.filter { it.isNotEmpty() }
        for (segment in segments.asReversed()) {
            val lower = segment.lowercase(Locale.ROOT)
            if (VIEW_COUNT_WORDS.any { lower.contains(it) }) continue
            if (TRACK_COUNT_WORDS.any { lower.contains(it) }) {
                val digits = DIGIT_RUN_REGEX.find(segment)?.value?.filter(Char::isDigit)
                val parsed = digits?.toIntOrNull()
                if (parsed != null) return parsed
            }
        }
        return null
    }

    internal fun extractAuthorFromSubtitle(subtitle: String?): String? {
        if (subtitle.isNullOrBlank()) return null
        val segments = subtitle.split("•", "·", "|").map { it.trim() }.filter { it.isNotEmpty() }
        for (segment in segments) {
            val lower = segment.lowercase(Locale.ROOT)
            if (lower in GENERIC_SUBTITLE_MARKERS) continue
            if (TRACK_COUNT_WORDS.any { lower.contains(it) } && segment.any(Char::isDigit)) continue
            if (VIEW_COUNT_WORDS.any { lower.contains(it) } && segment.any(Char::isDigit)) continue
            if (segment.all { it.isDigit() || it == ',' || it == '.' }) continue
            return segment
        }
        return null
    }

    private fun isNonFeatureableSystemPlaylist(browseId: String?, title: String?): Boolean {
        val raw = browseId?.trim().orEmpty()
        val rawLower = raw.lowercase(Locale.ROOT)
        val clean = CuratedPlaylistClassifier.normalizePlaylistKey(browseId)
        val cleanUpper = clean.uppercase(Locale.ROOT)
        if (rawLower.startsWith("local:group:") ||
            rawLower == "${OfflinePlaylists.PREFIX}${OfflinePlaylists.LIKED_ID}" ||
            clean.equals(OfflinePlaylists.LIKED_ID, ignoreCase = true)
        ) {
            return true
        }
        if (NON_FEATUREABLE_YT_PREFIXES.any { cleanUpper.startsWith(it) }) {
            return true
        }
        val titleLower = title?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (titleLower in AUTO_SKIP_TITLES) {
            return true
        }
        return false
    }

    private fun isExcludedByCatalog(
        browseId: String,
        normalizedId: String,
        appleId: String?,
        title: String,
        normalizedExcluded: Set<String>,
    ): Boolean {
        if (normalizedExcluded.isEmpty()) return false
        if (browseId.trim().lowercase(Locale.ROOT) in normalizedExcluded) return true
        if (normalizedId.lowercase(Locale.ROOT) in normalizedExcluded) return true
        if (appleId != null && appleId.trim().lowercase(Locale.ROOT) in normalizedExcluded) return true
        if (title.trim().lowercase(Locale.ROOT) in normalizedExcluded) return true
        return false
    }

    private fun findMatchingReplayCandidate(browseId: String?, candidates: List<TopPick>): TopPick? {
        val year = LocalPlaylistStore.replayYearOfId(browseId) ?: return null
        return candidates.firstOrNull { LocalPlaylistStore.replayYearOfId(it.browseId) == year }
    }

    private fun matchesListener(candidate: String?, listenerName: String?): Boolean {
        if (candidate.isNullOrBlank() || listenerName.isNullOrBlank()) return false
        return candidate.trim().equals(listenerName.trim(), ignoreCase = true)
    }

    internal fun isValidArtworkUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed.contains("{") || trimmed.contains("}")) return false
        if (trimmed.startsWith("android.resource://", ignoreCase = true)) return false
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
    }

    private fun isOfficialEditorialCoverUrl(url: String?): Boolean {
        if (!isValidArtworkUrl(url)) return false
        val trimmed = url!!.trim().lowercase(Locale.ROOT)
        return trimmed.startsWith("file://") ||
            trimmed.startsWith("content://") ||
            "mzstatic.com" in trimmed
    }
}
