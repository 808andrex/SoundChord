package com.music.bitchord.ui.replay.year

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.normalizedArtistName
import com.music.bitchord.data.settings.RemoteFeatureFlags
import com.music.bitchord.data.stats.ArtistFacts
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.data.stats.ReplayYearData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.time.LocalDate

/**
 * The cards of the Replay year story, in the order they are told.
 *
 * Built like a reveal rather than a report: the small numbers first, then the
 * artist, then the song, then the year laid out month by month, and the
 * summary last because it is the one people send.
 */
enum class YearSlide {
    OPENER, MINUTES, BUSIEST_DAY, CLOCK, GENRES, ARTIST_REVEAL, TOP_ARTISTS,
    SONG_REVEAL, TOP_SONGS, ALBUMS, MONTHS, DISCOVERY, PLAYLIST, SUMMARY;

    /**
     * How far into the card its big moment lands, in ms.
     *
     * The clip is started early by this much less the moment the chorus's
     * first word is sung, so the reveal and the hook arrive together. The
     * two countdown cards hold their reveal back for the suspense.
     */
    val revealAtMs: Long
        get() = when (this) {
            ARTIST_REVEAL -> 3_400L
            SONG_REVEAL -> 3_000L
            OPENER, PLAYLIST -> 1_200L
            else -> 1_600L
        }

    /** Where the card's palette is turned on the colour wheel, as the Replay story does. */
    val hue: Float
        get() = HUES[ordinal]

    private companion object {
        // Irregular steps for the reason in storyHue: an even walk looks like a demo.
        val HUES = floatArrayOf(0f, 40f, 75f, 120f, 160f, 205f, 235f, 270f, 300f, 330f, 20f, 100f, 35f, 180f)
    }
}

/** What the clock dial says about when someone listens. */
enum class ListeningPersonality { NIGHT_OWL, EARLY_BIRD, GOLDEN_HOUR, DAYTIME, ALL_DAY }

/**
 * Everything the year story draws, worked out once when it opens.
 *
 * Each card's song is chosen here rather than by the card so the whole run can
 * be planned together: the number-one song is kept back for its own reveal,
 * and the cards on either side of each other aren't scored by the same track.
 */
class ReplayYear(rawData: ReplayYearData) {
    val data: ReplayYearData = normalizeReplayYearArtists(rawData)
    val year: Int get() = data.year
    private val summary get() = data.summary

    // Before [slides]: whether the clock card is told depends on it.
    val personality: ListeningPersonality? = personalityOf(summary.hourOfDay)

    val slides: List<YearSlide> = YearSlide.entries.filter(::eligible)

    /** Each card's song, or null for one with nothing fitting to play. */
    val clips: Map<YearSlide, Song?> = planClips()

    private fun eligible(slide: YearSlide): Boolean = when (slide) {
        YearSlide.BUSIEST_DAY -> summary.busiestDay != null && summary.busiestDayMs > 0
        YearSlide.CLOCK -> personality != null
        YearSlide.GENRES -> summary.genres.isNotEmpty()
        YearSlide.ARTIST_REVEAL -> summary.artists.isNotEmpty()
        YearSlide.TOP_ARTISTS -> summary.artists.size >= 3
        YearSlide.TOP_SONGS -> summary.songs.size >= 3
        YearSlide.ALBUMS -> summary.albums.size >= 3
        YearSlide.MONTHS -> data.monthTops.size >= 2
        YearSlide.PLAYLIST -> summary.songs.isNotEmpty()
        else -> true
    }

    /**
     * The top five songs belong to the cards about them: the number one to its
     * own reveal and the closing summary, the two artist cards to those
     * artists' best songs, and the top-songs card to the rest of the five.
     * Every other card plays something from further down the year, each a
     * different song, so the run doesn't keep coming back to the same few.
     */
    private fun planClips(): Map<YearSlide, Song?> {
        val songs = summary.songs
        val first = songs.firstOrNull()?.song
        val top = songs.take(TOP_RESERVED).map { it.song.videoId }.toSet()
        val used = mutableSetOf<String>().apply { first?.let { add(it.videoId) } }
        fun claim(song: Song?): Song? = song?.also { used += it.videoId }
        // An artist whose only song is already taken still gets it, rather than silence.
        fun by(artist: String?): Song? = artist?.let { topSongBy(songs, it, used) ?: topSongBy(songs, it, emptySet()) }

        // The cards about the top songs and artists, which may use the top five.
        val artistReveal = claim(by(summary.artists.firstOrNull()?.title))
        val topArtists = claim(by(summary.artists.getOrNull(1)?.title))
        val topSongs = claim(songs.drop(1).take(TOP_RESERVED - 1).firstOrNull { it.song.videoId !in used }?.song)

        // Everyone else: below the top five, a different song each. A short
        // year with nothing down there falls back to the lower end of the five
        // rather than a silent card.
        val rest = songs.drop(TOP_RESERVED).map { it.song } + songs.drop(1).take(TOP_RESERVED - 1).reversed().map { it.song }
        fun free(song: Song?): Song? = song?.takeIf { it.videoId !in used && it.videoId !in top }
        fun next(): Song? = claim(rest.firstOrNull { it.videoId !in used })
        fun prefer(song: Song?): Song? = claim(free(song)) ?: next()

        val genreArtist = summary.genres.firstOrNull()?.title?.let { genre ->
            summary.artists.firstOrNull { genre in ArtistFacts.genresFor(it.title) }?.title
        }
        val topAlbum = summary.albums.firstOrNull()?.title
        fun byOutsideTop(artist: String?): Song? =
            artist?.let { topSongBy(songs, it, used + top) }

        val planned = HashMap<YearSlide, Song?>()
        planned[YearSlide.SONG_REVEAL] = first
        planned[YearSlide.SUMMARY] = first
        planned[YearSlide.ARTIST_REVEAL] = artistReveal
        planned[YearSlide.TOP_ARTISTS] = topArtists
        planned[YearSlide.TOP_SONGS] = topSongs
        // The cards with a song of their own to hand take it first, if it is
        // outside the top five; then the rest in the order they are told.
        if (YearSlide.BUSIEST_DAY in slides) planned[YearSlide.BUSIEST_DAY] = prefer(data.busiestDaySong)
        if (YearSlide.GENRES in slides) planned[YearSlide.GENRES] = prefer(byOutsideTop(genreArtist))
        if (YearSlide.ALBUMS in slides) {
            planned[YearSlide.ALBUMS] = prefer(songs.firstOrNull { it.song.albumName == topAlbum && free(it.song) != null }?.song)
        }
        if (YearSlide.MONTHS in slides) {
            planned[YearSlide.MONTHS] = prefer(data.monthTops.asReversed().firstOrNull { free(it.song.song) != null }?.song?.song)
        }
        if (YearSlide.PLAYLIST in slides) {
            planned[YearSlide.PLAYLIST] = prefer(songs.getOrNull(1)?.song) ?: first
        }
        slides.filter { it !in planned }.forEach { planned[it] = next() }

        return LinkedHashMap<YearSlide, Song?>().apply { slides.forEach { put(it, planned[it]) } }
    }

    companion object {
        /**
         * Which year's story the button opens on [today].
         *
         * Driven by [RemoteFeatureFlags.replay26Config] (falling back to [today.year]).
         */
        fun yearShown(today: LocalDate): Int =
            RemoteFeatureFlags.replay26Config.value.year.takeIf { it in 2020..2100 } ?: today.year

        /**
         * The song most played by [artist], other than any in [avoid].
         *
         * Matches any song in which [artist] appears after splitting multi-artist
         * collaboration credits into individual artists.
         */
        fun topSongBy(songs: List<RankedSong>, artist: String, avoid: Set<String>): Song? {
            val want = canonicalArtistGroupKey(artist)
            if (want.isEmpty()) return null
            return songs.firstOrNull { ranked ->
                ranked.song.videoId !in avoid &&
                    splitIndividualArtists(ranked.song).any { canonicalArtistGroupKey(it.name) == want }
            }?.song
        }

        /**
         * What a day's listening says about someone, from milliseconds per hour.
         *
         * A label only when a stretch of the day clearly leads: a third of the
         * listening after ten at night, or before ten in the morning, and so
         * on. Anything more even than that is all day. Null with nothing heard.
         */
        fun personalityOf(hours: List<Long>): ListeningPersonality? {
            val total = hours.sum().toDouble()
            if (total <= 0) return null
            fun share(range: IntRange) = range.sumOf { hours.getOrElse(it) { 0L } } / total
            val night = share(22..23) + share(0..3)
            val morning = share(5..9)
            val evening = share(17..21)
            val daytime = share(10..16)
            return when {
                night >= 0.30 -> ListeningPersonality.NIGHT_OWL
                morning >= 0.30 -> ListeningPersonality.EARLY_BIRD
                evening >= 0.40 -> ListeningPersonality.GOLDEN_HOUR
                daytime >= 0.50 -> ListeningPersonality.DAYTIME
                else -> ListeningPersonality.ALL_DAY
            }
        }
    }
}

/**
 * The year the button on Home offers, or null while there is none.
 *
 * Read a moment after Home appears rather than with it: Home's first frame is
 * the app opening, and a dozen month files are not worth a dropped frame of it.
 * Re-read whenever [active] comes back, so a year that grew while the app was
 * in the background is the year that opens.
 */
@Composable
fun rememberReplayYear(active: Boolean, open: Boolean = false): ReplayYear? {
    val replay26Active by RemoteFeatureFlags.isReplay26Active.collectAsStateWithLifecycle()
    val replay26Config by RemoteFeatureFlags.replay26Config.collectAsStateWithLifecycle()
    val shouldLoad = open || (active && replay26Active)
    var year by remember { mutableStateOf<ReplayYear?>(null) }
    LaunchedEffect(shouldLoad, open, replay26Active, replay26Config.year) {
        if (!shouldLoad) {
            if (!replay26Active) year = null
            return@LaunchedEffect
        }
        val shown = replay26Config.year.takeIf { it in 2020..2100 } ?: LocalDate.now().year
        if (year == null && !open) delay(HOME_SETTLE_MS)
        val data = ListeningStats.year(shown)
        val built = if (data.summary.isEmpty) null else ReplayYear(data)
        year = built

        if (open && built != null) {
            val resolveRequests = buildReplayArtistResolveRequests(built.data.summary)
            if (resolveRequests.isNotEmpty()) {
                launch {
                    ArtistFacts.resolveTopArtistsBatch(resolveRequests)
                }
            }
            merge(ArtistFacts.revision.drop(1), ListeningStats.peerRevision.drop(1)).collectLatest {
                delay(AVATAR_SETTLE_MS)
                val refreshed = ListeningStats.year(shown)
                year = if (refreshed.summary.isEmpty) null else ReplayYear(refreshed)
            }
        }
    }
    return year?.takeIf { open || replay26Active }
}

/**
 * One individual artist extracted from a track's credits.
 *
 * @property name Clean display name of the individual artist.
 * @property browseId Official channel id (`UC...`) if provably belonging to this individual artist.
 * @property isSoloCredit True when the track credited this artist alone (higher confidence for
 *   canonical display spelling and channel id).
 */
internal data class SplitArtistCredit(
    val name: String,
    val browseId: String? = null,
    val isSoloCredit: Boolean = false,
)

private class ArtistAccumulator(
    val key: String,
    var displayName: String,
    var displayFromSolo: Boolean,
    var displayHasDiacritics: Boolean,
    var displayBestMs: Long,
) {
    var totalMs: Long = 0L
    var totalPlays: Int = 0
    var soloBrowseId: String? = null
    var leadBrowseId: String? = null
    var fallbackBrowseId: String? = null
    val songs: MutableList<RankedSong> = mutableListOf()

    fun considerDisplayName(candidate: String, isSolo: Boolean, ms: Long) {
        val canonicalCompound = COMPOUND_ARTIST_ALIASES[normalizedArtistName(candidate)]
        if (canonicalCompound != null) {
            displayName = canonicalCompound
            displayFromSolo = true
            displayHasDiacritics = hasDiacritics(canonicalCompound)
            displayBestMs = Long.MAX_VALUE
            return
        }
        val candidateDiacritics = hasDiacritics(candidate)
        val better = when {
            isSolo && !displayFromSolo -> true
            !isSolo && displayFromSolo -> false
            candidateDiacritics && !displayHasDiacritics -> true
            !candidateDiacritics && displayHasDiacritics -> false
            else -> ms > displayBestMs
        }
        if (better) {
            displayName = candidate
            displayFromSolo = isSolo
            displayHasDiacritics = candidateDiacritics
            displayBestMs = ms
        }
    }
}

/**
 * Re-aggregates [raw]'s artist leaderboard so multi-artist collaborations (e.g.
 * `"Eladio Carrion y Bad Bunny"`, `"Drake y 21 Savage"`, `"Bad Bunny, Feid & Mora"`)
 * are split into individual artists and their listening time/plays are accumulated
 * onto each individual artist profile — while keeping legitimate compound artists
 * (such as `"Wisin & Yandel"` or `"Zion & Lennox"`) intact.
 */
internal fun normalizeReplayYearArtists(raw: ReplayYearData): ReplayYearData {
    val summary = raw.summary
    if (summary.songs.isEmpty()) return raw

    // First pass: collect normalized keys of artists that already appear as standalone solo credits.
    val soloArtistKeys = HashSet<String>()
    summary.songs.forEach { ranked ->
        val rawCredit = ranked.song.artist.trim()
        if (rawCredit.isNotEmpty() && !hasAnyMultiArtistSeparator(rawCredit)) {
            val k = canonicalArtistGroupKey(rawCredit)
            if (k.isNotEmpty()) soloArtistKeys.add(k)
        }
        if (ranked.song.artists.size == 1) {
            val single = ranked.song.artists.first().name.trim()
            if (single.isNotEmpty() && !hasAnyMultiArtistSeparator(single)) {
                val k = canonicalArtistGroupKey(single)
                if (k.isNotEmpty()) soloArtistKeys.add(k)
            }
        }
    }

    val accumulators = LinkedHashMap<String, ArtistAccumulator>()
    summary.songs.forEach { ranked ->
        val participants = splitIndividualArtists(ranked.song, soloArtistKeys)
        participants.forEach { credit ->
            val groupKey = canonicalArtistGroupKey(credit.name)
            if (groupKey.isEmpty() || ListeningStats.isRadioArtist(credit.name)) return@forEach

            val canonicalName = COMPOUND_ARTIST_ALIASES[normalizedArtistName(credit.name)] ?: credit.name
            val acc = accumulators.getOrPut(groupKey) {
                ArtistAccumulator(
                    key = groupKey,
                    displayName = canonicalName,
                    displayFromSolo = credit.isSoloCredit,
                    displayHasDiacritics = hasDiacritics(canonicalName),
                    displayBestMs = ranked.ms,
                )
            }
            acc.totalMs += ranked.ms
            acc.totalPlays += ranked.plays
            acc.songs.add(ranked)
            acc.considerDisplayName(canonicalName, credit.isSoloCredit, ranked.ms)

            val candidateId = credit.browseId
            if (ArtistFacts.isValidArtistBrowseId(candidateId)) {
                if (credit.isSoloCredit && acc.soloBrowseId == null) {
                    acc.soloBrowseId = candidateId
                } else if (acc.leadBrowseId == null) {
                    acc.leadBrowseId = candidateId
                }
            } else if (!candidateId.isNullOrBlank() && acc.fallbackBrowseId == null) {
                acc.fallbackBrowseId = candidateId
            }
        }
    }

    if (accumulators.isEmpty()) return raw

    val splitArtists = accumulators.values.map { acc ->
        val trackArtKeys = acc.songs.mapNotNullTo(HashSet()) { ranked ->
            ArtistFacts.canonicalArtworkKey(ranked.song.thumbnailUrl)
        }
        val browseId = acc.soloBrowseId
            ?: acc.leadBrowseId
            ?: ArtistFacts.browseIdFor(acc.displayName)?.takeIf(ArtistFacts::isValidArtistBrowseId)
            ?: acc.fallbackBrowseId
            ?: ArtistFacts.browseIdFor(acc.displayName)
        val artworkUrl = ArtistFacts.validArtistImageFor(acc.displayName, trackArtKeys)

        RankedEntry(
            title = acc.displayName,
            subtitle = null,
            artworkUrl = artworkUrl,
            browseId = browseId,
            ms = acc.totalMs,
            plays = acc.totalPlays,
        )
    }.sortedWith(compareByDescending<RankedEntry> { it.ms }.thenByDescending { it.plays })

    val updatedSummary = summary.copy(
        artists = splitArtists,
        distinctArtists = splitArtists.size,
    )
    return raw.copy(summary = updatedSummary)
}

/**
 * Splits a [Song]'s artist attribution into individual artists:
 * 1. Uses relational [Song.artists] entries when populated.
 * 2. Otherwise splits [Song.artist] by standard multi-artist separators (`, `, ` y `,
 *    ` & `, ` feat. `, ` ft. `, ` featuring `, ` con `, ` x `, ` and `, ` with `, `; `)
 *    while preserving legitimate compound duos/bands (e.g. *Wisin & Yandel*, *Zion & Lennox*).
 *
 * Only the lead artist (index 0) inherits [Song.artistId] when relational [Song.artists]
 * are absent so secondary artists never inherit the lead artist's channel id.
 */
internal fun splitIndividualArtists(
    song: Song,
    soloArtistKeys: Set<String> = emptySet(),
): List<SplitArtistCredit> {
    if (song.artists.isNotEmpty()) {
        val out = ArrayList<SplitArtistCredit>()
        val seen = HashSet<String>()
        song.artists.forEachIndexed { index, ref ->
            val parts = splitArtistCreditString(ref.name, soloArtistKeys)
            val isSingleRef = song.artists.size == 1 && parts.size == 1
            parts.forEachIndexed { partIndex, name ->
                val groupKey = canonicalArtistGroupKey(name)
                if (groupKey.isNotEmpty() && !ListeningStats.isRadioArtist(name) && seen.add(groupKey)) {
                    val id = when {
                        parts.size == 1 -> ref.browseId ?: if (index == 0) song.artistId else null
                        partIndex == 0 -> ref.browseId ?: if (index == 0) song.artistId else null
                        else -> null
                    }
                    out.add(
                        SplitArtistCredit(
                            name = name,
                            browseId = id,
                            isSoloCredit = isSingleRef,
                        ),
                    )
                }
            }
        }
        if (out.isNotEmpty()) return out
    }

    val parts = splitArtistCreditString(song.artist, soloArtistKeys)
    if (parts.isEmpty()) return emptyList()
    val isSolo = parts.size == 1
    val out = ArrayList<SplitArtistCredit>(parts.size)
    val seen = HashSet<String>()
    parts.forEachIndexed { index, name ->
        val groupKey = canonicalArtistGroupKey(name)
        if (groupKey.isNotEmpty() && !ListeningStats.isRadioArtist(name) && seen.add(groupKey)) {
            out.add(
                SplitArtistCredit(
                    name = name,
                    browseId = if (index == 0) song.artistId else null,
                    isSoloCredit = isSolo,
                ),
            )
        }
    }
    return out
}

internal fun splitArtistCreditString(
    rawCredit: String,
    soloArtistKeys: Set<String> = emptySet(),
): List<String> {
    val trimmed = rawCredit.trim()
    if (trimmed.isEmpty()) return emptyList()

    // Fast path: the entire credit is already a known legitimate compound duo/band.
    val wholeNormalized = normalizedArtistName(trimmed)
    COMPOUND_ARTIST_ALIASES[wholeNormalized]?.let { return listOf(it) }
    if (isExistingSingleCompoundArtist(trimmed, soloArtistKeys)) {
        return listOf(trimmed)
    }

    // 1. Mask embedded legitimate compound names (e.g. "Wisin & Yandel, Bad Bunny",
    //    "Tyler, The Creator feat. Kali Uchis") so their internal separators stay intact.
    val maskedTokens = ArrayList<String>()
    var working = maskCompoundArtists(trimmed, maskedTokens)

    // 2. Unwrap parenthesised/bracketed feature clauses: "Bad Bunny (feat. Drake)" -> "Bad Bunny, Drake".
    working = PAREN_FEATURE_REGEX.replace(working) { ", ${it.groupValues[1]}" }

    // 3. Pass 1: split on primary delimiters (`,`, `;`, `•`, `·`, `&`, `feat.`, `ft.`, `con`, `with`, `x`, `×`).
    val pass1 = working.split(PRIMARY_CREDIT_SEPARATORS)

    // 4. Pass 2: split remaining segments on conjunctions (` y `, ` and `) while protecting
    //    Spanish band patterns ("y Su ...", "y Sus ...") and verified single compound artists.
    val results = ArrayList<String>()
    pass1.forEach { rawSegment ->
        val segment = unmaskCompoundArtists(rawSegment, maskedTokens).trim()
        if (segment.isEmpty()) return@forEach

        val segNorm = normalizedArtistName(segment)
        COMPOUND_ARTIST_ALIASES[segNorm]?.let {
            results.add(it)
            return@forEach
        }
        if (isExistingSingleCompoundArtist(segment, soloArtistKeys)) {
            results.add(segment)
            return@forEach
        }

        // Re-mask compound names inside this segment before Pass 2 conjunction splitting.
        val localTokens = ArrayList<String>()
        val localMasked = maskCompoundArtists(segment, localTokens)
        localMasked.split(CONJUNCTION_CREDIT_SEPARATORS).forEach { piece ->
            val cleaned = cleanArtistFragment(unmaskCompoundArtists(piece, localTokens))
            if (cleaned.isNotEmpty()) {
                val canonical = COMPOUND_ARTIST_ALIASES[normalizedArtistName(cleaned)] ?: cleaned
                results.add(canonical)
            }
        }
    }
    return results
}

private fun isExistingSingleCompoundArtist(
    credit: String,
    soloArtistKeys: Set<String>,
): Boolean {
    if (EXPLICIT_COLLAB_SEPARATORS.containsMatchIn(credit)) return false
    if (!SOFT_COMPOUND_SEPARATORS.containsMatchIn(credit)) return false
    val browseId = ArtistFacts.browseIdFor(credit)
    if (!ArtistFacts.isValidArtistBrowseId(browseId)) return false
    // Extra safety: if both halves already appear as standalone solo artists in the
    // listening history, treat the string as a collaboration unless it is in [COMPOUND_ARTIST_ALIASES].
    val halves = credit.split(SOFT_COMPOUND_SEPARATORS).map(::canonicalArtistGroupKey).filter { it.isNotEmpty() }
    if (halves.size >= 2 && halves.all { it in soloArtistKeys }) return false
    return true
}

private fun hasAnyMultiArtistSeparator(credit: String): Boolean =
    PRIMARY_CREDIT_SEPARATORS.containsMatchIn(credit) ||
        CONJUNCTION_CREDIT_SEPARATORS.containsMatchIn(credit) ||
        PAREN_FEATURE_REGEX.containsMatchIn(credit)

private fun maskCompoundArtists(input: String, store: MutableList<String>): String {
    var current = input
    for ((aliasKey, canonicalName) in SORTED_COMPOUND_ALIASES) {
        if (current.length < aliasKey.length) continue
        var folded = foldOneToOne(current)
        var searchFrom = 0
        while (searchFrom <= folded.length - aliasKey.length) {
            val idx = folded.indexOf(aliasKey, searchFrom)
            if (idx < 0) break
            val end = idx + aliasKey.length
            val startOk = idx == 0 || !folded[idx - 1].isLetterOrDigit()
            val endOk = end == folded.length || !folded[end].isLetterOrDigit()
            if (startOk && endOk) {
                val tokenIndex = store.size
                store.add(canonicalName)
                val sentinel = "$SENTINEL_CHAR$tokenIndex$SENTINEL_CHAR"
                current = current.substring(0, idx) + sentinel + current.substring(end)
                folded = foldOneToOne(current)
                searchFrom = idx + sentinel.length
            } else {
                searchFrom = idx + 1
            }
        }
    }
    return current
}

private fun unmaskCompoundArtists(input: String, store: List<String>): String {
    if (store.isEmpty() || SENTINEL_CHAR !in input) return input
    return SENTINEL_REGEX.replace(input) { match ->
        val idx = match.groupValues[1].toIntOrNull()
        if (idx != null && idx in store.indices) store[idx] else match.value
    }
}

/** 1-to-1 lowercase + diacritic-stripped folding that preserves string length and indices. */
private fun foldOneToOne(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        val base = if (ch.code < 128) {
            ch.lowercaseChar()
        } else {
            val nfd = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            nfd.firstOrNull { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
                ?.lowercaseChar()
                ?: ch.lowercaseChar()
        }
        sb.append(base)
    }
    return sb.toString()
}

private fun cleanArtistFragment(raw: String): String =
    raw.trim()
        .trim(',', ';', '•', '·', '(', ')', '[', ']')
        .replace(REPEATED_WHITESPACE, " ")
        .trim()

private fun hasDiacritics(text: String): Boolean =
    Normalizer.normalize(text, Normalizer.Form.NFD) != text

internal fun canonicalArtistGroupKey(name: String): String {
    val norm = normalizedArtistName(name)
    val compound = COMPOUND_ARTIST_ALIASES[norm]
    return if (compound != null) normalizedArtistName(compound) else norm
}

/**
 * Builds parallel avatar resolution requests for the top [limit] artists in [summary],
 * carrying each individual artist's listened track/album titles (for Apple Music
 * catalogue proof) and canonical artwork keys (so any song/album cover stored by
 * mistake is detected as contaminated and replaced with the artist's official portrait).
 */
internal fun buildReplayArtistResolveRequests(
    summary: ReplaySummary,
    limit: Int = TOP_ARTISTS_RESOLVE_LIMIT,
): List<ArtistFacts.ArtistResolveRequest> {
    if (summary.artists.isEmpty()) return emptyList()
    val soloArtistKeys = HashSet<String>()
    summary.songs.forEach { ranked ->
        val rawCredit = ranked.song.artist.trim()
        if (rawCredit.isNotEmpty() && !hasAnyMultiArtistSeparator(rawCredit)) {
            val k = canonicalArtistGroupKey(rawCredit)
            if (k.isNotEmpty()) soloArtistKeys.add(k)
        }
    }
    val songsByArtist = HashMap<String, MutableList<RankedSong>>()
    summary.songs.forEach { ranked ->
        splitIndividualArtists(ranked.song, soloArtistKeys).forEach { credit ->
            val key = canonicalArtistGroupKey(credit.name)
            if (key.isNotEmpty()) {
                songsByArtist.getOrPut(key) { mutableListOf() }.add(ranked)
            }
        }
    }
    val albumsByArtist = HashMap<String, MutableList<RankedEntry>>()
    summary.albums.forEach { album ->
        val subtitle = album.subtitle.orEmpty()
        if (subtitle.isNotBlank()) {
            splitArtistCreditString(subtitle, soloArtistKeys).forEach { artistName ->
                val key = canonicalArtistGroupKey(artistName)
                if (key.isNotEmpty()) {
                    albumsByArtist.getOrPut(key) { mutableListOf() }.add(album)
                }
            }
        }
    }
    return summary.artists.take(limit).map { artist ->
        val key = canonicalArtistGroupKey(artist.title)
        val artistSongs = songsByArtist[key].orEmpty()
        val artistAlbums = albumsByArtist[key].orEmpty()

        val titles = LinkedHashSet<String>()
        artistSongs.forEach { ranked ->
            if (ranked.song.title.isNotBlank()) titles.add(ranked.song.title)
            ranked.song.albumName?.takeIf { it.isNotBlank() }?.let { titles.add(it) }
        }
        artistAlbums.forEach { album ->
            if (album.title.isNotBlank()) titles.add(album.title)
        }

        val disallowedKeys = HashSet<String>()
        artistSongs.forEach { ranked ->
            ArtistFacts.canonicalArtworkKey(ranked.song.thumbnailUrl)?.let { disallowedKeys.add(it) }
        }
        artistAlbums.forEach { album ->
            ArtistFacts.canonicalArtworkKey(album.artworkUrl)?.let { disallowedKeys.add(it) }
        }

        ArtistFacts.ArtistResolveRequest(
            name = artist.title,
            browseId = artist.browseId,
            catalogueTitles = titles,
            disallowedArtworkKeys = disallowedKeys,
        )
    }
}

private val COMPOUND_ARTIST_ALIASES: Map<String, String> = mapOf(
    // Latin / Urbano / Reggaetón / Regional / Pop en español
    "wisin & yandel" to "Wisin & Yandel",
    "wisin y yandel" to "Wisin & Yandel",
    "zion & lennox" to "Zion & Lennox",
    "zion y lennox" to "Zion & Lennox",
    "jowell & randy" to "Jowell & Randy",
    "jowell y randy" to "Jowell & Randy",
    "alexis & fido" to "Alexis & Fido",
    "alexis y fido" to "Alexis & Fido",
    "angel & khriz" to "Ángel & Khriz",
    "angel y khriz" to "Ángel & Khriz",
    "rkm & ken-y" to "R.K.M & Ken-Y",
    "rkm y ken-y" to "R.K.M & Ken-Y",
    "r.k.m & ken-y" to "R.K.M & Ken-Y",
    "r.k.m y ken-y" to "R.K.M & Ken-Y",
    "rakim & ken-y" to "R.K.M & Ken-Y",
    "chino & nacho" to "Chino & Nacho",
    "chino y nacho" to "Chino & Nacho",
    "chyno & nacho" to "Chino & Nacho",
    "chyno y nacho" to "Chino & Nacho",
    "jesse & joy" to "Jesse & Joy",
    "jesse y joy" to "Jesse & Joy",
    "mau y ricky" to "Mau y Ricky",
    "mau & ricky" to "Mau y Ricky",
    "cali y el dandee" to "Cali y El Dandee",
    "cali & el dandee" to "Cali y El Dandee",
    "baby rasta & gringo" to "Baby Rasta & Gringo",
    "baby rasta y gringo" to "Baby Rasta & Gringo",
    "hector & tito" to "Héctor & Tito",
    "hector y tito" to "Héctor & Tito",
    "nova & jory" to "Nova & Jory",
    "nova y jory" to "Nova & Jory",
    "yaga & mackie" to "Yaga & Mackie",
    "yaga y mackie" to "Yaga & Mackie",
    "magnate & valentino" to "Magnate & Valentino",
    "magnate y valentino" to "Magnate & Valentino",
    "lito & polaco" to "Lito & Polaco",
    "lito y polaco" to "Lito & Polaco",
    "j-king & maximan" to "J-King & Maximan",
    "j-king y maximan" to "J-King & Maximan",
    "ca7riel & paco amoroso" to "CA7RIEL & Paco Amoroso",
    "ca7riel y paco amoroso" to "CA7RIEL & Paco Amoroso",
    "carlos y jose" to "Carlos y José",
    "carlos & jose" to "Carlos y José",
    "selena y los dinos" to "Selena y Los Dinos",
    "ramon ayala y sus bravos del norte" to "Ramón Ayala y Sus Bravos del Norte",
    // Global Pop / Hip-Hop / R&B / Rock / Electronic
    "tyler, the creator" to "Tyler, The Creator",
    "earth, wind & fire" to "Earth, Wind & Fire",
    "earth, wind and fire" to "Earth, Wind & Fire",
    "simon & garfunkel" to "Simon & Garfunkel",
    "simon and garfunkel" to "Simon & Garfunkel",
    "hall & oates" to "Hall & Oates",
    "daryl hall & john oates" to "Daryl Hall & John Oates",
    "above & beyond" to "Above & Beyond",
    "florence + the machine" to "Florence + the Machine",
    "florence and the machine" to "Florence + the Machine",
    "florence & the machine" to "Florence + the Machine",
    "nick cave & the bad seeds" to "Nick Cave & the Bad Seeds",
    "nick cave and the bad seeds" to "Nick Cave & the Bad Seeds",
    "bob marley & the wailers" to "Bob Marley & The Wailers",
    "bob marley and the wailers" to "Bob Marley & The Wailers",
    "tom petty and the heartbreakers" to "Tom Petty and the Heartbreakers",
    "tom petty & the heartbreakers" to "Tom Petty and the Heartbreakers",
    "kool & the gang" to "Kool & The Gang",
    "kool and the gang" to "Kool & The Gang",
    "kc and the sunshine band" to "KC and the Sunshine Band",
    "kc & the sunshine band" to "KC and the Sunshine Band",
    "sly & the family stone" to "Sly & the Family Stone",
    "sly and the family stone" to "Sly & the Family Stone",
    "prince and the revolution" to "Prince and the Revolution",
    "prince & the revolution" to "Prince and the Revolution",
    "mumford & sons" to "Mumford & Sons",
    "of monsters and men" to "Of Monsters and Men",
    "tegan and sara" to "Tegan and Sara",
    "angus & julia stone" to "Angus & Julia Stone",
    "brooks & dunn" to "Brooks & Dunn",
    "dan + shay" to "Dan + Shay",
    "chase & status" to "Chase & Status",
    "crosby, stills & nash" to "Crosby, Stills & Nash",
    "crosby, stills, nash & young" to "Crosby, Stills, Nash & Young",
    "peter, paul and mary" to "Peter, Paul and Mary",
    "martha and the vandellas" to "Martha and the Vandellas",
    "smokey robinson & the miracles" to "Smokey Robinson & The Miracles",
    "gladys knight & the pips" to "Gladys Knight & The Pips",
    "bruce springsteen & the e street band" to "Bruce Springsteen & The E Street Band",
    "huey lewis & the news" to "Huey Lewis & The News",
    "huey lewis and the news" to "Huey Lewis & The News",
    "diana ross & the supremes" to "Diana Ross & The Supremes",
    "frankie valli & the four seasons" to "Frankie Valli & The Four Seasons",
)

private val SORTED_COMPOUND_ALIASES: List<Pair<String, String>> =
    COMPOUND_ARTIST_ALIASES.entries
        .sortedByDescending { it.key.length }
        .map { it.key to it.value }

private val PAREN_FEATURE_REGEX = Regex(
    """[\(\[]\s*(?:feat\.?|ft\.?|featuring|con|with)\s+([^\)\]]+)[\)\]]""",
    RegexOption.IGNORE_CASE,
)

private val PRIMARY_CREDIT_SEPARATORS = Regex(
    """\s*,\s*|\s*;\s*|\s*•\s*|\s*·\s*|\s+&\s+|\s+＆\s+|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+con\s+|\s+with\s+|\s+[xX×]\s+""",
    RegexOption.IGNORE_CASE,
)

private val CONJUNCTION_CREDIT_SEPARATORS = Regex(
    """(?<=\S)\s+[yY]\s+(?!su\s|sus\s)(?=[\p{L}\p{N}])|(?<=\S)\s+and\s+(?=[\p{L}\p{N}])""",
    RegexOption.IGNORE_CASE,
)

private val EXPLICIT_COLLAB_SEPARATORS = Regex(
    """\s*,\s*|\s*;\s*|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+con\s+|\s+with\s+|\s+[xX×]\s+""",
    RegexOption.IGNORE_CASE,
)

private val SOFT_COMPOUND_SEPARATORS = Regex(
    """\s+&\s+|\s+＆\s+|\s+[yY]\s+|\s+and\s+""",
    RegexOption.IGNORE_CASE,
)

private const val SENTINEL_CHAR = '\u0001'
private val SENTINEL_REGEX = Regex("$SENTINEL_CHAR(\\d+)$SENTINEL_CHAR")
private val REPEATED_WHITESPACE = Regex("""\s+""")

private const val HOME_SETTLE_MS = 900L
private const val AVATAR_SETTLE_MS = 220L
private const val TOP_ARTISTS_RESOLVE_LIMIT = 20

/** How far down the chart counts as a top song, kept for the cards about them. */
private const val TOP_RESERVED = 5
