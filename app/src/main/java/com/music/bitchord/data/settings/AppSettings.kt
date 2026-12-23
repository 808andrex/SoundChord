package com.music.bitchord.data.settings

import com.music.bitchord.data.webdav.update
import com.music.bitchord.ui.components.VideoThumbnails
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.media3.common.Player
import com.music.bitchord.BuildConfig
import com.music.bitchord.auth.AuthStore
import com.music.bitchord.data.canvas.SpotifyToken
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.playback.EqLayout
import com.music.bitchord.playback.EqualizerPreset
import com.music.bitchord.playback.audio.parametric.EightDAudioSettings
import com.music.bitchord.playback.audio.parametric.LoudnessFxSettings
import com.music.bitchord.playback.audio.parametric.ParametricEQBand
import com.music.bitchord.playback.audio.parametric.ParametricEqPreset
import com.music.bitchord.playback.audio.parametric.ParametricEqPresets
import com.music.bitchord.playback.audio.parametric.ParametricEqSettings
import com.music.bitchord.playback.audio.parametric.PeakLimiter
import com.music.bitchord.playback.audio.parametric.ResponseCurve
import com.music.bitchord.playback.audio.parametric.ReverbSettings
import com.music.bitchord.playback.audio.stage.StageSettings
import com.music.bitchord.playback.crossmix.CrossmixLength
import com.music.bitchord.playback.crossmix.CrossmixSettings
import com.music.bitchord.playback.crossmix.CrossmixStyle
import com.music.bitchord.playback.crossmix.CrossmixTempoMatch
import com.music.bitchord.playback.audio.parametric.VolumeCurveSettings
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LiquidGlassClarity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.json.JSONArray
import kotlin.math.max
import kotlin.math.pow


/**
 * Whether a stream started under this ceiling may be served by [kind].
 *
 * Asked per stream rather than written into
 * [SourceConfig.enabled][com.music.bitchord.data.sources.SourceConfig.enabled],
 * which is what this used to do — an `applyQualityPreset` call flipped the
 * module and JioSaavn switches the moment a rung was picked. Two things
 * were wrong with that and both were reported together: picking a rung for
 * *mobile data* turned the sources off while sitting on Wi-Fi, and nothing
 * turned them back on when the connection changed, so a Wi-Fi ceiling of
 * Lossless still had no lossless source to reach. A ceiling is a property
 * of the connection in force; the switches on the Sources screen are the
 * user's standing choice. Storing the first in the second lost the second.
 *
 * [SourceKind.YOUTUBE] is permitted on every rung: it is what [maxKbps]
 * caps, and it is the only source that can answer at all when the ones
 * above it are skipped.
 */
fun AudioQuality.permits(kind: SourceKind): Boolean = when (this) {
    AudioQuality.LOSSLESS -> true
    // No lossless answer is wanted here, and a source that can serve one is
    // the slow half of the list: an addon fronting several catalogues walks
    // all of them before it answers, which is seconds spent to land on a
    // transcode JioSaavn already has at 320.
    AudioQuality.HIGH -> !kind.canServeLossless
    AudioQuality.MEDIUM, AudioQuality.LOW -> kind == SourceKind.YOUTUBE
}

/**
 * PCM format requested from Media3's AudioTrack sink.
 *
 * FLOAT_32 is not a cosmetic "hi-res" switch: it makes Media3 convert
 * high-resolution integer PCM to IEEE-754 float and configure AudioTrack for
 * PCM_FLOAT. Android may still route/resample it according to the selected
 * output device, which is why the player exposes the negotiated format.
 */
enum class OutputPcmMode(val label: String) {
    PCM_16("16-bit PCM"),
    FLOAT_32("32-bit float"),
}

/**
 * Which exclusive output, if any, a track is sent to unchanged. Declared in
 * the order the settings picker lists them; persisted by name, so the order
 * can change freely.
 *
 * Bit-perfect output bypasses the equalizer, loudness normalization,
 * crossfade, Automix, playback speed and software volume: any of them would
 * change the samples. Volume belongs to the DAC.
 *
 * See [com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput].
 */
enum class BitPerfectMode {
    OFF,

    /**
     * BitChord's own USB Audio Class driver on libusb: any Android version,
     * volume set on the DAC itself. Requires USB permission.
     */
    USB_DIRECT,

    /** An AAudio exclusive stream to a built-in DAC, for digital audio players. */
    DAP_EXCLUSIVE,

    /** Android 14's bit-perfect mixer for a USB DAC. */
    USB_ANDROID,
}

/**
 * What to keep when a track is saved to the device.
 *
 * Deliberately not [AudioQuality]. That enum budgets a *stream*, and is priced
 * per hour because the same bytes are spent again on every replay. A download is
 * the opposite trade — paid for once, kept, played from disk forever after — so
 * the figure that decides it is what one track costs, and the rung worth
 * defaulting to is the top one rather than the cheap one.
 *
 * The rungs themselves differ too. On the YouTube fallback path a download is
 * Opus-in-WebM (see
 * [StreamResolver.resolveForDownload][com.music.bitchord.data.innertube.StreamResolver.resolveForDownload]),
 * while configured sources can supply their own AAC or lossless copy. And
 * [LOSSLESS] has no streaming counterpart at all: it is the only rung that lets
 * a configured source's bit-exact file end up as a file on disk.
 */
enum class DownloadQuality(
    /** Ceiling for the YouTube Opus ladder. [Int.MAX_VALUE] means "whichever rung is best". */
    val maxKbps: Int,
    val label: String,
    val detail: String,
    /** Roughly what one four-minute track costs at this rung, sans unit context. */
    val perTrack: String,
    /** Whether a source's bit-exact file is worth keeping, or a transcode will do. */
    val keepsLossless: Boolean,
) {
    STANDARD(128, "Standard", "~128 kbps Opus · fits more on the device", "~4 MB", false),
    HIGH(Int.MAX_VALUE, "High", "Best audio on offer; source quality first", "~8 MB", false),
    LOSSLESS(
        Int.MAX_VALUE,
        "Lossless",
        "Bit-exact if a source has it, best Opus if not",
        "~35 MB",
        true,
    ),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

/**
 * How the app's SF Pro Display is set. [DEFAULT] draws each weight one cut
 * lighter and spaces it to Apple Music's own screens; [LEGACY] is the cut the
 * app shipped with before that, every weight its own and spaced tight.
 */
enum class AppFont { DEFAULT, LEGACY }

/** Providers consulted for animated cover art / Canvas clips, in priority order. */
enum class CanvasProvider {
    APPLE,
    TIDAL,
    COMMUNITY,
    SPOTIFY;

    companion object {
        fun ordered(saved: List<CanvasProvider>): List<CanvasProvider> {
            val missing = entries.filter { it !in saved }
            return (saved.distinct() + missing)
        }
    }
}

enum class BlurQuality { LOW, HIGH }

/** Global interface accent, with separate foreground contrast for each theme. */
enum class AccentColor(
    val lightColor: Long,
    val darkColor: Long,
    val onLightColor: Long,
    val onDarkColor: Long,
) {
    DEFAULT(0xFF111113, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000),
    RED(0xFFFA243C, 0xFFFA243C, 0xFF000000, 0xFFFFFFFF),
    ORANGE(0xFFFF9500, 0xFFFF9F0A, 0xFF000000, 0xFF000000),
    YELLOW(0xFFE6B800, 0xFFFFD60A, 0xFF000000, 0xFF000000),
    GREEN(0xFF34C759, 0xFF30D158, 0xFF000000, 0xFF000000),
    TEAL(0xFF30B0C7, 0xFF40C8E0, 0xFF000000, 0xFF000000),
    BLUE(0xFF007AFF, 0xFF0A84FF, 0xFF000000, 0xFF000000),
    INDIGO(0xFF5856D6, 0xFF5E5CE6, 0xFFFFFFFF, 0xFFFFFFFF),
    PURPLE(0xFFAF52DE, 0xFFBF5AF2, 0xFFFFFFFF, 0xFFFFFFFF),
    PINK(0xFFFF2D55, 0xFFFF375F, 0xFF000000, 0xFF000000),
    GRAY(0xFF8E8E93, 0xFF98989D, 0xFF000000, 0xFF000000),
}

/**
 * Which of the equaliser's two tabs is driving the sound.
 *
 * One at a time rather than both at once: they are two ways of describing the
 * same curve, and summing them would mean a tone pad sitting at dead centre
 * still quietly altering whatever the sliders said.
 */
enum class EqualizerMode {
    /** The tone pad: tilt, contour, and how wide each is. */
    DYNAMIC,

    /** Seven sliders and a preset list. */
    MANUAL,
}

/** Stable persisted ordering for each on-device music library. */
enum class LocalMusicSort {
    TITLE_ASC,
    TITLE_DESC,
    DATE_ADDED,
    DATE_MODIFIED,
}

/**
 * Ordering for the track list on an album or playlist page — the same idea as
 * the Downloads folder's sort, with a date option for the one thing a
 * catalogue row can still be dated by: the position it sits at. A playlist's
 * running order is the order songs were added in — YouTube Music appends each
 * addition at the foot — so read backwards it *is* a date order, newest first.
 * DetailScreen.kt holds the sort itself. Persisted app-wide rather than per
 * page: one choice, kept until the user makes another.
 */
enum class SongSort {
    DEFAULT,

    /**
     * By the file's own track-number tag — only offered on a page whose rows
     * carry one, which in practice means an album off the device's files.
     */
    TRACK_NUMBER,
    TITLE_ASC,
    TITLE_DESC,
    DATE_ADDED_ASC,
    DATE_ADDED_DESC,
}

enum class TransportFadeEffect {
    OFF,
    ECHO,
    VINYL_BRAKE,
}

/**
 * App settings, backed by SharedPreferences and exposed as flows.
 *
 * PlaybackService runs in the same process as the UI, so it observes these
 * same flows and applies changes to the live ExoPlayer instance immediately —
 * no restart, no rebinding.
 */
object AppSettings {

    private val deferredInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secondarySettingsReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    private val localPlaylistsReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    const val FEATURE_YOUTUBE_PREMIUM_AUDIO = "youtube_premium_audio"
    const val FEATURE_DOWNLOAD_LIKED_SONGS = "download_liked_songs"
    const val FEATURE_BEST_PART = "show_best_part"
    const val FEATURE_SLEEP_TIMER_FADE_OUT = "sleep_timer_fade_out"
    const val FEATURE_COVER_ANIMATION_MENU = "cover_animation_menu"
    const val FEATURE_COVER_ANIM_SLIDE = "cover_anim_slide"
    const val FEATURE_COVER_ANIM_FLUID = "cover_anim_fluid"
    const val FEATURE_COVER_ANIM_AUTOMIX = "cover_anim_automix"
    const val FEATURE_CROSSFADE_ON_NEXT = "crossfade_on_next"
    const val FEATURE_ICON_MONOCHROME = "icon_monochrome"
    const val FEATURE_ICON_RED = "icon_red"
    const val FEATURE_ICON_GREEN = "icon_green"
    const val FEATURE_AUTOMIX_MODEL = "automix_model"
    const val FEATURE_DRIVE_BACKUP = "drive_backup"
    const val FEATURE_SHOW_TOTAL_DURATION = "show_total_duration"
    const val FEATURE_HIDE_LYRICS_PREVIEW = "hide_lyrics_preview"
    const val FEATURE_DISABLE_SPOTIFY_CANVAS = "disable_spotify_canvas"
    const val FEATURE_PLAYER_SHUFFLE_REPEAT = "player_shuffle_repeat"
    const val FEATURE_ALBUM_GAPLESS_PLAYBACK = "album_gapless_playback"
    const val FEATURE_HOME_EDITORIAL = "home_editorial"
    const val FEATURE_HOME_REPLAY_SHORTCUT = "show_home_replay_shortcut"
    const val FEATURE_APPLE_MUSIC_LIBRARY_LAYOUT = "apple_music_library_layout"
    const val FEATURE_MELODIC_DARK = "visual_theme_melodic_dark"

    private lateinit var prefs: SharedPreferences

    /** Only for the Discord, WebDAV and SMB secrets — everything else on here is plain prefs. */
    private lateinit var authStore: AuthStore

    /**
     * Quality ceilings, one per kind of connection — the point of the split is
     * that Wi-Fi can stay on Lossless while mobile data is capped. Both
     * default to Lossless; the mobile plan is the user's to budget, not ours
     * to assume.
     */
    val audioQualityWifi = MutableStateFlow(AudioQuality.LOSSLESS)
    val audioQualityCellular = MutableStateFlow(AudioQuality.LOSSLESS)

    /** Allowed duration difference when replacing a playing stream with one from a source. */
    val upgradeLengthSlackSeconds = MutableStateFlow(DEFAULT_UPGRADE_LENGTH_SLACK_SECONDS)

    /**
     * What a saved file should be, answered on its own terms.
     *
     * Kept apart from the two ceilings above on purpose. Those are about what
     * this minute's connection costs, and a download outlives the minute it was
     * started in — capping a permanent file at whichever network happened to be
     * in hand bakes a temporary decision into a lasting artefact, and the
     * reverse (a High ceiling on Wi-Fi implying 35MB FLACs of everything) is
     * just as wrong in the other direction.
     *
     * Data spend on a download is [wifiOnlyDownloads]' problem, not this
     * setting's, which is what lets this one be purely about the file.
     *
     * Defaults to [DownloadQuality.LOSSLESS] because that is what the download
     * path already did on an uncapped connection, and [migrateDownloadQuality]
     * keeps it that way for the people it didn't.
     */
    val downloadQuality = MutableStateFlow(DownloadQuality.LOSSLESS)

    /**
     * Refuse to start a download while the connection charges for data.
     *
     * Metered rather than literally-Wi-Fi, the same test [effectiveAudioQuality]
     * makes, because the thing worth protecting is the bill and not the radio: a
     * tethered hotspot is Wi-Fi that costs money, and an unmetered home
     * connection is worth using whether or not it arrives over Wi-Fi.
     *
     * On by default, and that is a deliberate change of behaviour for anyone
     * updating. [downloadQuality] defaulting to Lossless means a tap that used
     * to spend four megabytes of mobile data can now spend thirty-five, and of
     * the two ways to get that wrong — silently overspending a data plan, or
     * refusing with a sentence naming the switch that would allow it — only the
     * second is recoverable by the person it happens to.
     */
    val wifiOnlyDownloads = MutableStateFlow(true)

    /**
     * Keep ordinary downloads in Music/BitChord where other music apps can see
     * them. Off (the default) keeps downloads in this app's private storage.
     * HLS downloads always stay private because they are a playlist package,
     * not one portable audio file.
     */
    val exportDownloads = MutableStateFlow(false)

    /**
     * Check the playlists downloaded whole for newly added songs and download
     * them, in the background. Off by default: it spends data and storage
     * without being asked each time. See [com.music.bitchord.download.PlaylistSync].
     */
    val syncDownloadedPlaylists = MutableStateFlow(false)

    /**
     * Keep every liked song downloaded: the account's Liked Music is fetched
     * whole once, then each new like follows it. Off by default for the same
     * reason as [syncDownloadedPlaylists], which does the work for it — see
     * [com.music.bitchord.download.PlaylistSync].
     */
    val downloadLikedSongs = MutableStateFlow(false)

    /** Whether the active network charges for data. `null` while offline. */
    val meteredConnection = MutableStateFlow<Boolean?>(null)

    /** Blocks all outgoing HTTP traffic so only local downloads and cached media play. */
    val offlineMode = MutableStateFlow(false)

    /** Reduces stream quality on metered connections and skips queue precaching. */
    val dataSaver = MutableStateFlow(false)

    /** Enables custom HTTP/SOCKS proxy routing in [com.music.bitchord.data.Http]. */
    val proxyEnabled = MutableStateFlow(false)

    /** Proxy protocol: `"HTTP"` or `"SOCKS"`. */
    val proxyType = MutableStateFlow("HTTP")

    /** Proxy hostname or IP address. */
    val proxyHost = MutableStateFlow("")

    /** Proxy port number (1..65535). */
    val proxyPort = MutableStateFlow(8080)

    // `losslessAudio` used to live here, behind a "Prefer lossless" switch on
    // the Sources screen. It is gone: sources are asked for their best and each
    // degrades on its own terms, so the switch's only real effect was to ask a
    // module for a worse file than it was holding. See
    // [SourceResolver.requestForNow][com.music.bitchord.data.sources.SourceResolver.requestForNow],
    // which now reads [effectiveAudioQuality] and nothing else.

    val crossfadeSeconds = MutableStateFlow(0)
    /** Blend manually requested next/previous track changes, when possible. */
    val crossfadeOnSkip = MutableStateFlow(false)
    val keepGaplessAlbums = MutableStateFlow(true)
    val transportFadeEnabled = MutableStateFlow(true)
    val transportFadeSkipBlend = MutableStateFlow(false)
    val transportFadeSeconds = MutableStateFlow(1.5f)
    val transportFadeEffect = MutableStateFlow(TransportFadeEffect.OFF)
    val crossmixSettings = MutableStateFlow(CrossmixSettings.Default)

    /**
     * Lets Automix's analyzer decide the transition's timing and length
     * from each track's tempo, energy and structure, replacing the fixed
     * [crossfadeSeconds] window rather than needing it set to anything first
     * — [crossfadeSeconds] only matters here as a fallback while a pair is
     * still being analysed. Off by default: analysis costs a background
     * decode per track.
     *
     * See [com.music.bitchord.playback.smart.TransitionPlanner].
     */
    val smartFadeEnabled = MutableStateFlow(false)
    val albumGaplessPlayback = MutableStateFlow(true)
    val sleepTimerFadeOut = MutableStateFlow(false)

    /** The CPU budget used by Beat This! and vocal analysis for Automix. */
    val automixPerformanceMode = MutableStateFlow(AutomixPerformanceMode.BALANCED)
    val skipSilence = MutableStateFlow(false)

    /** Requested PCM representation at the Android AudioTrack boundary. */
    val outputPcmMode = MutableStateFlow(OutputPcmMode.PCM_16)

    /** Prefer an attached USB audio output over the system's normal route. */
    val preferUsbDac = MutableStateFlow(false)

    /** Unprocessed output to a DAC; see [BitPerfectMode]. */
    val bitPerfectMode = MutableStateFlow(BitPerfectMode.OFF)

    /**
     * Lets direct USB play to a DAC with no volume control BitChord can set:
     * full scale, with the DAC's own knob (if any) the only volume. Off unless
     * the listener accepts a second warning.
     */
    val usbAllowFixedVolume = MutableStateFlow(false)

    /**
     * Lets the exclusive output convert a track its DAC can't take as it is, to
     * the DAC's highest format. Off, such a track goes to normal output and no
     * sample on the exclusive path is ever changed.
     */
    val convertForLimitedDac = MutableStateFlow(false)

    /**
     * Level every track to the same loudness, using YouTube's own
     * normalization figure for it — see
     * [com.music.bitchord.playback.PlaybackService.setupLoudnessEnhancer].
     *
     * On by default, which is the one genuinely contentious thing about it.
     * The case for it: a queue drawn from several sources is a queue of
     * several mastering eras, and the gap between a 1980s CD transfer and a
     * modern master is routinely fifteen decibels — loud enough that the
     * listener's own volume control is the wrong tool, because the setting
     * that suits one track hurts at the next. Every streaming service
     * normalizes by default for the same reason.
     *
     * The case against it is that a constant gain is still a multiplication,
     * so this is the first thing in BitChord that is *on* out of the box and
     * alters samples. Rather than hide that, the Audio Pipeline readout names
     * it: its Bit-exact row reports the first stage in the chain that is
     * altering samples, and switching this off is the first thing a listener
     * chasing an untouched signal would do.
     */
    val loudnessNormalization = MutableStateFlow(true)

    /** Skip loudness normalization while the active output is the phone's own speaker. */
    val loudnessOffOnSpeaker = MutableStateFlow(true)

    /**
     * Whether a source offering a Dolby Atmos rendition is allowed to serve it.
     *
     * On by default: where the device can decode it, Atmos is the premium
     * rendition the catalogue holds and the one most people are paying a
     * subscription for.
     *
     * Off is a real preference and not just a safety valve. Atmos is E-AC-3,
     * which is *lossy* — a track with an Atmos master is frequently also held
     * as a FLAC, and someone listening on wired headphones may well prefer the
     * bit-exact stereo copy to a spatial mix their output can't render. Turning
     * this off is how they say so; see
     * [ModuleSource.unplayable][com.music.bitchord.data.sources.ModuleSource],
     * which is where the refusal is applied.
     *
     * Independent of whether the device *can* decode it — that question is
     * [DeviceCodecs.playsDolbyAtmos][com.music.bitchord.data.sources.DeviceCodecs],
     * and the two are deliberately not folded together: this one is the
     * listener's answer, is persisted, and must survive being read on a phone
     * that cannot honour it (a restored backup, a swapped device) without
     * quietly rewriting itself.
     */
    val dolbyAtmos = MutableStateFlow(true)

    /**
     * Play a YouTube-queued track straight from an addon ranked above YouTube,
     * rather than starting it on YouTube and swapping up mid-song.
     *
     * Also narrows read-ahead to the next track only, and only once the
     * playing one is within [DirectSourceGate.WINDOW_MS][com.music.bitchord.playback.DirectSourceGate.WINDOW_MS]
     * of its transition — see [DirectSourceGate][com.music.bitchord.playback.DirectSourceGate].
     * Automix analysis is untouched: it keeps reading its own YouTube Opus copy.
     */
    val directSourceStream = MutableStateFlow(false)

    /**
     * The listener's word that their YouTube account has Premium, and that
     * YouTube playback should take the signed-in route that reaches Premium's
     * ~256kbps Opus (itag 774) instead of the anonymous 251 — the route
     * age-restricted tracks already take. See
     * [InnerTubeXResolver.extract][com.music.bitchord.data.innertube.InnerTubeXResolver.extract].
     *
     * Off by default and asked rather than detected: nothing InnerTubeX
     * exposes confirms the entitlement, and claiming it for an account
     * without Premium only costs that account the faster anonymous route.
     */
    val youtubePremiumAudio = MutableStateFlow(false)
    val ytmReportPlaybackHistory = MutableStateFlow(true)
    val ytmPersonalizeFeeds = MutableStateFlow(true)
    val ytmSyncOnLaunch = MutableStateFlow(true)

    /**
     * Widens stereo output via [com.music.bitchord.playback.SpatialAudioProcessor],
     * a stereo widening + cross-feed effect running inside ExoPlayer's own
     * pipeline. Not true object-based spatial audio — YouTube only ever hands
     * us a stereo stream, so there's no Atmos-style source to render.
     */
    val spatialAudio = MutableStateFlow(false)

    /**
     * The app's own equaliser, master switch.
     *
     * Separate from the system equaliser row beside it, which is still there and
     * still opens the device's panel. The two stack rather than compete — this
     * one runs inside ExoPlayer before the sink, that one hangs off the audio
     * session after it — so someone who prefers their OEM's can leave this off
     * and lose nothing.
     */
    val equalizerEnabled = MutableStateFlow(false)

    /** Which tab is driving it. */
    val equalizerMode = MutableStateFlow(EqualizerMode.DYNAMIC)

    /** Tone pad, horizontal: warm at -5, bright at +5. */
    val equalizerToneX = MutableStateFlow(0)

    /** Tone pad, vertical: scooped at -5, mid-forward at +5. */
    val equalizerToneY = MutableStateFlow(0)

    /** Tone pad bandwidth: Broad when false, Focused when true. */
    val equalizerFocused = MutableStateFlow(false)

    /** Left/right trim, -1 hard left to +1 hard right. Applies to both tabs. */
    val equalizerBalance = MutableStateFlow(0f)

    /** The manual tab's seven gains, in decibels, low to high. */
    val equalizerBands = MutableStateFlow(EqualizerPreset.FLAT.bands)

    /**
     * Which preset the bands currently are, or [EqualizerPreset.CUSTOM].
     *
     * Derived from [equalizerBands] rather than independent of it — see
     * [setEqualizerBands] — so a slider dragged back to where a preset left it
     * makes the row say that preset's name again instead of "Custom" forever.
     */
    val equalizerPreset = MutableStateFlow(EqualizerPreset.FLAT)

    /** Melodic Dark parametric biquad equalizer settings & user presets. */
    val parametricEqSettings = MutableStateFlow(ParametricEqSettings())
    val parametricEqPresets = MutableStateFlow<List<ParametricEqPreset>>(emptyList())

    /** Melodic Dark Audio FX settings. */
    val monoAudio = MutableStateFlow(false)
    val playbackPreservePitch = MutableStateFlow(true)
    val playbackPitchSemitones = MutableStateFlow(0f)
    val volumeCurve = MutableStateFlow(VolumeCurveSettings())
    val eightDAudio = MutableStateFlow(EightDAudioSettings())
    val reverbSettings = MutableStateFlow(ReverbSettings())
    val loudnessFx = MutableStateFlow(LoudnessFxSettings())
    val stageSettings = MutableStateFlow(StageSettings())

    private val parametricJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val parametricHeadroomCurve by lazy { ResponseCurve(ResponseCurve.logSpaced(160)) }
    private val parametricBoostRoom by lazy {
        parametricHeadroomCurve.frequencies.map(PeakLimiter::boostRoomDb).toDoubleArray()
    }

    val playbackSpeed = MutableStateFlow(1.0f)
    val themeMode = MutableStateFlow(ThemeMode.DARK)
    val appFont = MutableStateFlow(AppFont.DEFAULT)
    val accentColor = MutableStateFlow(AccentColor.DEFAULT)
    val seenNewFeatures = MutableStateFlow<Set<String>>(emptySet())

    /** Keep playing similar music once the queue runs out. */
    val autoplay = MutableStateFlow(true)

    /** Whether the queue is held in shuffled order (Mix button). */
    val shuffleEnabled = MutableStateFlow(false)

    /** Repeat mode for the player — Off, All, or One. */
    val repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)

    /** Put the playing track's codec, bitrate and sample rate on the player. */
    val showNerdStats = MutableStateFlow(false)

    /**
     * The "Best Part" button on the player's artwork, which skips to the part of
     * the song listeners replay most. On unless turned off.
     */
    val showBestPart = MutableStateFlow(false)

    /** Show the output / Listen Together pill under the player's transport. */
    val showListenTogetherButton = MutableStateFlow(false)

    /** Freezes the main player's mesh gradient instead of letting it drift/crossfade. */
    val reduceAnimation = MutableStateFlow(false)

    /** Cover-to-cover transition preference and its scope. */
    val coverSlideAnimation = MutableStateFlow(false)
    val coverFluidAnimation = MutableStateFlow(false)
    val coverMixOnlyEffects = MutableStateFlow(false)
    val coverTransitionDurationMs = MutableStateFlow(1200)

    /**
     * Whether the welcome pages (party name, then YouTube sign-in) have been
     * through. Absent rather than true for anyone updating from a build that
     * had no onboarding, so they get it once too — they have no party name yet.
     */
    val onboardingComplete = MutableStateFlow(false)
    val onboardingArtists = MutableStateFlow<List<OnboardingArtist>>(emptyList())

    data class OnboardingArtist(val browseId: String, val name: String, val thumbnailUrl: String?)

    /** Whether the one-time Diwali 2026 greeting has been seen and dismissed. */
    val diwaliGreetingShown = MutableStateFlow(false)

    /** Requests a sustained high-refresh UI. Off keeps Android's automatic policy. */
    val highPerformanceMode = MutableStateFlow(false)

    /** Preferred UI refresh rate while [highPerformanceMode] is enabled. */
    val performanceRefreshRate = MutableStateFlow(DEFAULT_PERFORMANCE_REFRESH_RATE)

    /** Stop playback when the app is swiped away from the recent apps screen. */
    val stopOnTaskRemoved = MutableStateFlow(true)

    /** Melodic Dark: keep playing when another app requests audio focus. */
    val playAlongsideOtherApps = MutableStateFlow(false)

    /** Melodic Dark: resume paused playback when a Bluetooth audio device connects. */
    val resumeOnBluetoothConnect = MutableStateFlow(false)

    /** Melodic Dark: pause playback when media volume is muted to 0. */
    val pauseOnMediaMute = MutableStateFlow(false)

    /** Melodic Dark: persist and restore the last played track and position. */
    val saveLastPlayerState = MutableStateFlow(true)

    /** Melodic Dark: keep shuffle enabled when starting a new album or playlist. */
    val keepShuffleEnabled = MutableStateFlow(false)

    /** Hides the volume slider on the main player, leaving the rest of the layout to reflow. */
    val hideVolumeBar = MutableStateFlow(true)

    /** Hides the device status bar (clock, battery, notifications) while the main player is open. */
    val hideStatusBarInPlayer = MutableStateFlow(false)

    /** Hides the "Playing from" / "Played by" caption at the top of the main player. */
    val hideSongStatus = MutableStateFlow(false)

    /** Hides the lyrics preview strip on the main and mini player screens. */
    val hideLyricsPreview = MutableStateFlow(false)

    /** Style of the bottom lyrics preview card in the Melodic Dark player. */
    val melodicLyricsCardStyle = MutableStateFlow(MelodicLyricsCardStyle.STACK)

    /** Draws the SoundChord mark at the top of a shared lyrics card. */
    val lyricsCardLogo = MutableStateFlow(true)

    val showQueueHistory = MutableStateFlow(false)

    /** Swiping a song row plays it next instead of adding it to the end of the queue. */
    val swipeToPlayNext = MutableStateFlow(false)

    /** Action triggered when swiping a song row to the right. */
    val swipeRightAction = MutableStateFlow(SwipeAction.ADD_TO_LIBRARY)

    /** Action triggered when swiping a song row to the left. */
    val swipeLeftAction = MutableStateFlow(SwipeAction.ADD_TO_QUEUE)

    /** Allows swiping down anywhere on the expanded player to dismiss it. */
    val playerSwipeDownAnywhereToDismiss = MutableStateFlow(true)

    /** Allows dragging up on the mini-player bar to open the expanded player. */
    val playerDragToOpen = MutableStateFlow(false)

    /** Once a song has been suggested or played this session, AutoPlay won't offer it again. */
    val dontRepeatSuggestions = MutableStateFlow(false)

    /** Music videos play as their audio version — see [com.music.bitchord.playback.MusicOnlyPlayback]. */
    val preferMusicOnly = MutableStateFlow(false)

    /** Skip tracks the resolver has determined have no playable source. */
    val skipUnplayableTracks = MutableStateFlow(true)

    /** Home's Recents shelf. */
    val hideRecents = MutableStateFlow(false)

    /** Music videos come off the Home feed, along with any shelf left with nothing else on it. */
    val hideHomeVideos = MutableStateFlow(false)

    /** Home's Top Picks for You shelf. */
    val hideTopPicks = MutableStateFlow(false)

    /** Home's Find Your Mood shelf. Explore's moods are a page the listener opened, so they stay. */
    val hideHomeMoods = MutableStateFlow(false)

    /** Apple Music editorial shelves on Home (Updated Playlists and Daily Top 100). */
    val hideHomeEditorial = MutableStateFlow(false)

    /** Whether Apple Music editorial sections are enabled on Home (Ticket #66). Default: true. */
    val homeEditorialEnabled = MutableStateFlow(true)

    /** Alternative Apple Music style Library layout with vertical category list and Recently Added grid. Default: true. */
    val appleMusicLibraryLayout = MutableStateFlow(true)

    /** Music videos are square wherever they show — see [com.music.bitchord.ui.components.VideoThumbnails]. */
    val squareVideoThumbnails = MutableStateFlow(false)

    /** Checks GitHub releases on the periodic update worker and reports new versions. */
    val autoUpdateCheck = MutableStateFlow(true)

    /** Analyzes audio waveform/envelope to align matching playback moment between versions. */
    val smartVersionAlignment = MutableStateFlow(true)

    /**
     * Global visual rendering mode (Ticket #103 / #130).
     * Defaults to [AppVisualTheme.MELODIC_DARK] for zero GPU blur cost on low-end devices.
     */
    val visualTheme = MutableStateFlow(AppVisualTheme.MELODIC_DARK)

    /** Calibrated clarity preset exclusively for [AppVisualTheme.LIQUID_GLASS]. */
    val liquidGlassClarity = MutableStateFlow(LiquidGlassClarity.BALANCED)

    /** Derived compatibility flow: false under [AppVisualTheme.LIQUID_GLASS], true otherwise. */
    val reduceDynamicBlur = MutableStateFlow(true)

    /** Derived compatibility flow kept for player/menu blend consumers (always false; legacy toggle removed). */
    val disableBlendEffects = MutableStateFlow(false)

    /** Derived compatibility flow: true when [visualTheme] is [AppVisualTheme.LIQUID_GLASS]. */
    val liquidGlass = MutableStateFlow(false)

    /** Derived compatibility flow kept for Liquid Glass bridge until Ticket #106. */
    val glassPerformance = MutableStateFlow(false)

    /** Derived compatibility flow kept for Liquid Glass bridge until Ticket #106. */
    val progressiveBlur = MutableStateFlow(true)

    /** Master toggle for Liquid Glass backdrop blur. */
    val blurEnabled = MutableStateFlow(true)

    /** Sampling resolution quality for Liquid Glass backdrop blur. */
    val blurQuality = MutableStateFlow(BlurQuality.HIGH)

    /** Blur radius intensity in px (10f..50f, default 25f) for Liquid Glass surfaces. */
    val blurStrengthPx = MutableStateFlow(25f)

    /** Enables blur on secondary Liquid Glass elements and overlays. */
    val elementBlur = MutableStateFlow(true)

    /** Blurs unfocused lyric lines, keeping the active line sharp. */
    val lyricsBlur = MutableStateFlow(true)

    /** Typography family used exclusively for lyrics lines. */
    val lyricsFont = MutableStateFlow(LyricsFont.DEFAULT)

    /** Animation style for active/word-synced lyrics lines. */
    val lyricsAnimationStyle = MutableStateFlow(LyricsAnimationStyle.FLUID)

    /** When enabled and romanization is available, show romanized text as the primary line. */
    val romanizationAsPrimary = MutableStateFlow(false)

    /** Shows the current synced lyric line in the media notification subtitle. */
    val lyricsInNotification = MutableStateFlow(true)

    /** Displays a floating overlay pill with the current synced lyric line over other apps. */
    val floatingLyrics = MutableStateFlow(false)

    /** Positive values delay synced lyrics; negative values bring them forward. */
    val lyricsOffsetMs = MutableStateFlow(0)

    /**
     * Which language the lyrics translate button translates *into*.
     *
     * Blank — the default — means "whatever the app is set to", and is stored
     * as blank rather than resolved once: someone who has never touched this
     * has expressed no preference, and switching the app to Spanish should
     * carry their lyrics with it rather than leaving them on the English they
     * happened to be reading the day the setting was written.
     */
    val translationLanguage = MutableStateFlow("")

    /**
     * Plays a looping video behind the cover art on the player when one is
     * published for the track — Spotify's Canvas, Apple's motion artwork.
     *
     * Costs a video stream on top of the audio one and reaches three
     * services that have nothing to do with playback, so it stays a switch —
     * but it is the better default, and most tracks resolve to no canvas at
     * all. See [CanvasRepository][com.music.bitchord.data.canvas.CanvasRepository].
     */
    val animatedCanvas = MutableStateFlow(true)

    /**
     * Whether [animatedCanvas] is allowed to actually stream on a metered
     * connection, as distinct from the switch that turns the feature off
     * altogether.
     *
     * Off by default. A canvas clip loops for as long as its track plays,
     * and every loop past the first re-fetches the same few seconds of video
     * — see [CanvasCache][com.music.bitchord.data.canvas.CanvasCache] for why
     * that costs network at all rather than being answered from a buffer —
     * so a few-second clip behind a four-minute track on cellular is not a
     * flat video cost, it is that cost repeated dozens of times per song.
     * That is the shape of the reported 8GB day: still art costs nothing
     * here and stays up regardless of this setting.
     */
    val canvasOverCellular = MutableStateFlow(false)

    val disableSpotifyCanvas = MutableStateFlow(false)

    /** Automatically collapses the lower controls after Spotify Canvas settles. */
    val spotifyCanvasAutoHide = MutableStateFlow(true)

    /** Tries Spotify before Apple Music and the other animated-art providers. */
    val prioritizeSpotifyCanvas = MutableStateFlow(false)
    val effectiveSpotifyCanvasAutoHide = MutableStateFlow(true)
    val effectivePrioritizeSpotifyCanvas = MutableStateFlow(false)

    /** Priority order in which [CanvasRepository] queries animated cover providers. */
    val canvasProviderOrder = MutableStateFlow<List<CanvasProvider>>(CanvasProvider.entries)

    /** Enabled providers for animated cover art / Canvas lookup. */
    val enabledCanvasProviders = MutableStateFlow(CanvasProvider.entries.toSet())

    /** Bumped whenever Canvas provider order or toggles change so active players re-query. */
    val canvasProvidersVersion = MutableStateFlow(0)

    /** Forces ExoPlayer to select the highest supported resolution/bitrate for Canvas clips. */
    val sharperAnimatedCovers = MutableStateFlow(false)

    /** Stores Canvas clips in persistent storage (`filesDir`) with a larger quota instead of volatile `cacheDir`. */
    val keepAnimatedCovers = MutableStateFlow(false)

    private fun updateEffectiveSpotifyCanvasSettings() {
        effectiveSpotifyCanvasAutoHide.value = spotifyCanvasAutoHide.value && !disableSpotifyCanvas.value
        effectivePrioritizeSpotifyCanvas.value = prioritizeSpotifyCanvas.value && !disableSpotifyCanvas.value
    }

    /**
     * Secondary artist art: a user-hosted artist-signature API used only when
     * Apple Music has no title logo. Blank URL means unconfigured and the
     * lookup is skipped entirely — there is no hosted default.
     */
    val signatureApiEnabled = MutableStateFlow(false)
    val signatureApiUrl = MutableStateFlow("")

    /**
     * Blows the player's cover art out to a full-bleed banner running off the
     * top of the screen, rather than sitting it in a square card.
     *
     * The treatment motion artwork has always had, applied to still sleeves too.
     * Off restores the card: the sleeve keeps its corners, its shadow and its
     * shrink-while-paused, and only a clip goes full-bleed. Phones only either
     * way — see the hero notes in
     * [NowPlayingScreen][com.music.bitchord.ui.player.NowPlayingScreen].
     */
    val fullBleedArtwork = MutableStateFlow(true)

    /**
     * The album and playlist page's answer to [fullBleedArtwork]: the sleeve
     * runs edge to edge off the top of the screen and dissolves into the page
     * colour, instead of sitting framed in the middle. Everything under it —
     * the page colour, title, credit and buttons — stays as it is. Off by
     * default, the framed sleeve being the page's own look.
     */
    val fullBleedDetailArtwork = MutableStateFlow(true)

    /** Shows the track's total duration at the end of the player scrubber. */
    val showTotalDuration = MutableStateFlow(false)

    /** Shows shuffle and repeat buttons in the main transport controls row. */
    val showPlayerShuffleRepeatButtons = MutableStateFlow(false)

    /**
     * What the main player stands on below the artwork.
     *
     * [PlayerTheme.DEFAULT] because that is the look people asked to have back,
     * and because the alternatives each give something up: see
     * [ArtworkMesh][com.music.bitchord.ui.player.ArtworkMesh] for what
     * [PlayerTheme.LEGACY]'s quantiser does to a cover that is nine-tenths black
     * with a red stripe (a red screen), and
     * [ArtworkMeshBackdrop][com.music.bitchord.ui.player.ArtworkMeshBackdrop] for
     * its cost (blobs that drift are a full-screen blur redrawn while they move,
     * where a mesh is drawn once per track and then composited).
     */
    val playerTheme = MutableStateFlow(PlayerTheme.DEFAULT)

    /** Restores the expanded player to the surface the listener left open. */
    val lastPlayerScreen = MutableStateFlow(LastPlayerScreen.MAIN)

    /**
     * Time-synced lyrics on the player, lit up as they are sung.
     *
     * On by default — it is most of the point of the player screen — but it
     * reaches third-party lyric databases for every track played, so it stays
     * a switch, and [lyricsSources] narrows which of them get asked.
     */
    val syncedLyrics = MutableStateFlow(true)

    /** The databases [syncedLyrics] may ask. Empty is the same as off. */
    val lyricsSources = MutableStateFlow(LyricsSource.offered.toSet())

    /**
     * The order [lyricsSources] are asked in — see [LyricsRepository][com.music.bitchord.data.lyrics.LyricsRepository]:
     * every enabled source is asked at once, but a higher-priority one still
     * pending is never preempted by a lower one that happened to answer first.
     * Reordered from Settings, so this is a full permutation of
     * [LyricsSource.offered] rather than a subset — enabling and ordering are
     * independent choices.
     */
    val lyricsSourceOrder = MutableStateFlow<List<LyricsSource>>(LyricsSource.offered)

    /**
     * Off, the highest-priority source to answer at all is taken as the
     * lyrics, word-synced or not. On, a merely line-synced answer is held as
     * a fallback while the rest of [lyricsSourceOrder] is still checked for a
     * word-synced one — worth the extra network calls to some, not to others,
     * which is why it defaults off rather than being how [LyricsRepository]
     * always behaved.
     */
    val prioritizeSyllableSync = MutableStateFlow(false)

    /**
     * Disk budget for cached audio. [AudioCache][com.music.bitchord.playback.AudioCache] evicts past it.
     * [UNLIMITED_CACHE_LIMIT_BYTES] means no ceiling of the app's own.
     */
    val audioCacheLimitBytes = MutableStateFlow(DEFAULT_CACHE_LIMIT_BYTES)

    /**
     * Whether Library's "On device" shelf carries the Cached songs folder —
     * the YouTube and JioSaavn tracks the song cache is holding. Off by
     * default: the cache is an implementation detail most people never need
     * to look inside.
     */
    val showCacheFolder = MutableStateFlow(false)

    // ── Replay ──────────────────────────────────────────────────────────────

    /**
     * Whether Replay may work out a genre chart.
     *
     * Its own switch because it is the one part of Replay that isn't purely
     * local: everything else on that page is counted on this device and never
     * leaves it, while a genre has to be looked up by artist name — see
     * [ArtistFacts][com.music.bitchord.data.stats.ArtistFacts]. On by default,
     * since it sends a name and nothing else and the answer is what makes a
     * quarter of the page exist; off, the genre chart simply isn't drawn.
     */
    val replayGenres = MutableStateFlow(true)

    /** Show the Replay 'XX year-story pill and Hero card on Home (mirrors effective state or user override). */
    val showHomeReplayShortcut = MutableStateFlow(false)

    /**
     * Explicit user override for Replay '26 on Home:
     * - `null`: follows remote `feature-flags.json` (`enabled` or `startDate`).
     * - `true`: local preview override enabled manually by the user.
     * - `false`: manually hidden by the user even when remotely active.
     */
    val homeReplayShortcutOverride = MutableStateFlow<Boolean?>(null)

    /** Cached remote Replay '26 flags synced from GitHub `feature-flags.json`. */
    val remoteReplay26Enabled = MutableStateFlow(false)
    val remoteReplay26StartDate = MutableStateFlow(RemoteFeatureFlags.DEFAULT_REPLAY26_START_DATE)
    val remoteReplay26Year = MutableStateFlow(RemoteFeatureFlags.DEFAULT_REPLAY26_YEAR)
    /** Epoch millis when Replay '26 first became active (anchors Explore's 5-day Hero rotation). */
    val remoteReplay26ActivatedAtMs = MutableStateFlow(0L)

    /** Cached remote Monochrome config synced from GitHub `feature-flags.json`. */
    val remoteMonochromeEnabled = MutableStateFlow(false)
    val remoteMonochromeBaseUrl = MutableStateFlow(RemoteFeatureFlags.DEFAULT_MONOCHROME_BASE_URL)
    val remoteMonochromeKind = MutableStateFlow(RemoteFeatureFlags.DEFAULT_MONOCHROME_KIND)

    /** Optional user-configured Monochrome server/mirror URL; empty falls back to remote config. */
    val monochromeCustomUrl = MutableStateFlow("")

    // ── Library ─────────────────────────────────────────────────────────────

    /** Hides short clips, recorder output and non-music formats from Local Music. */
    val filterNonMusicAudio = MutableStateFlow(true)

    val localMusicSort = MutableStateFlow(LocalMusicSort.TITLE_ASC)
    val downloadedMusicSort = MutableStateFlow(LocalMusicSort.TITLE_ASC)
    val localMusicViewType = MutableStateFlow(LibraryViewType.LIST)
    val downloadedMusicViewType = MutableStateFlow(LibraryViewType.LIST)
    /** Layout used by the Recents shelf on Play; compact tracks are the default. */
    val librarySort = MutableStateFlow(LibrarySort.DEFAULT)
    val playlistLastPlayed = MutableStateFlow<Map<String, Long>>(emptyMap())

    /**
     * Each album/playlist page's track-list order, keyed by browse id —
     * Spotify-style, every page keeps its own. A page never touched reads as
     * [SongSort.DEFAULT].
     */
    val detailSongSorts = MutableStateFlow<Map<String, SongSort>>(emptyMap())

    /** Empty means every MediaStore folder; otherwise this is a persisted SAF tree URI. */
    val localMusicFolderUri = MutableStateFlow("")

    // ── WebDAV ────────────────────────────────────────────────────────────

    /**
     * Remote music library over WebDAV (e.g. Nextcloud's Music folder).
     *
     * The URL and username live in plain prefs like every other setting; the
     * password is mirrored out of [AuthStore] so it stays encrypted at rest
     * and out of backup exports — see [exportPrefs]. Empty URL means
     * unconfigured, and the library simply reads as empty.
     */
    val webdavUrl = MutableStateFlow("")
    val webdavUsername = MutableStateFlow("")
    val webdavPassword = MutableStateFlow("")

    // ── SMB ───────────────────────────────────────────────────────────────

    /**
     * Remote music library on an SMB file share (a NAS, a Windows box).
     *
     * Stored like the WebDAV settings: host, share, base folder and username
     * in plain prefs, the password mirrored out of [AuthStore] so it stays
     * encrypted at rest and out of backup exports. Empty host or share means
     * unconfigured, and the library simply reads as empty.
     */
    val smbHost = MutableStateFlow("")
    val smbShare = MutableStateFlow("")
    val smbBasePath = MutableStateFlow("")
    val smbUsername = MutableStateFlow("")
    val smbPassword = MutableStateFlow("")

    /**
     * Browse ids of the playlists pinned to the top of the Library tab, in the
     * order they were pinned.
     *
     * A [List] rather than a [Set]: pin order is part of what a pin means here —
     * the whole point is a small, hand-picked front row, and a set would leave
     * that order to hash iteration. Capped at [MAX_PINNED_PLAYLISTS] by
     * [togglePinnedPlaylist], the only way this is ever written.
     */
    val pinnedPlaylists = MutableStateFlow<List<String>>(emptyList())

    /** How many playlists [pinnedPlaylists] can hold at once. */
    const val MAX_PINNED_PLAYLISTS = 5

    // ── Scrobbling ──────────────────────────────────────────────────────

    /** One release gate shared by the settings UI and the playback service. */
    val scrobblingAvailable = true

    val lastfmEnabled = MutableStateFlow(false)
    val lastfmUsername = MutableStateFlow("")
    val lastfmSessionKey = MutableStateFlow("")
    val lastfmApiKey = MutableStateFlow("")
    val lastfmSecret = MutableStateFlow("")
    val lastfmEndpoint = MutableStateFlow("")
    val lastfmScrobbleEnabled = MutableStateFlow(false)
    val lastfmNowPlaying = MutableStateFlow(false)
    val lastfmPrimaryArtistOnly = MutableStateFlow(false)
    val scrobbleMinDuration = MutableStateFlow(30)
    val scrobbleDelayPercent = MutableStateFlow(0.5f)
    val scrobbleDelaySeconds = MutableStateFlow(180)
    val listenBrainzEnabled = MutableStateFlow(false)
    val listenBrainzToken = MutableStateFlow("")
    val listenBrainzUsername = MutableStateFlow("")
    val listenBrainzNowPlaying = MutableStateFlow(true)
    val listenBrainzSendLikes = MutableStateFlow(false)
    val listenBrainzPrimaryArtistOnly = MutableStateFlow(false)
    val spotifySpdcToken = MutableStateFlow("")

    // ── Discord Rich Presence ───────────────────────────────────────────

    /**
     * The connected Discord account's token, mirrored out of [AuthStore] so
     * [PlaybackService][com.music.bitchord.playback.PlaybackService] can pick
     * up a login without polling for one. Empty means not connected.
     *
     * Only the mirror is here — the persisted copy is encrypted, because unlike
     * a scrobbler key this one is the account itself.
     */
    val discordToken = MutableStateFlow("")

    /**
     * Who the token belongs to, cached at login. Kept so the settings screen
     * can show the account without a round trip every time it opens, and can
     * still show it offline.
     */
    val discordUsername = MutableStateFlow("")
    val discordName = MutableStateFlow("")
    val discordAvatar = MutableStateFlow("")

    val discordRpcEnabled = MutableStateFlow(true)

    /** Put the track title on the bold profile line, in place of the artist. */
    val discordUseDetails = MutableStateFlow(false)

    /** Show measured Hi-Res, Lossless, or Dolby specs on the presence card. */
    val discordShowAudioQuality = MutableStateFlow(true)

    /** Reveals the presence-shape controls: status, activity type/name, buttons. */
    val discordAdvancedMode = MutableStateFlow(false)

    val discordStatus = MutableStateFlow("online")
    val discordActivityType = MutableStateFlow("listening")

    /** Overrides the "Listening to ___" line; empty means the app's own name. */
    val discordActivityName = MutableStateFlow("")

    val discordButton1Text = MutableStateFlow("")
    val discordButton1Visible = MutableStateFlow(true)
    val discordButton2Text = MutableStateFlow("")
    val discordButton2Visible = MutableStateFlow(true)

    /** The notice about what connecting an account actually does has been read. */
    val discordInfoDismissed = MutableStateFlow(false)

    /** Published by PlaybackService so the UI can open the system equalizer. */
    val audioSessionId = MutableStateFlow(0)

    /**
     * True only while a Automix transition that is actually *mixing* is
     * audible — one that beat-matched, cued the incoming track into its
     * arrangement, or rode a filter.
     *
     * Deliberately not "a crossfade is running". The fallback case, where
     * neither track was analysed in time and the incoming one starts from 0:00
     * under a plain equal-power fade, is exactly what this must stay dark for:
     * the whole point is that seeing it means the analysis landed and did
     * something a plain crossfade could not.
     */
    val smartMixInProgress = MutableStateFlow(false)

    /**
     * The Automix blend in flight — its progress and the beat it runs on — or
     * null between blends. Published by the crossfade controller every fade
     * tick; read it in draw, not in composition.
     */
    val smartMixBlend = MutableStateFlow<MixBlend?>(null)

    /** The Automix blend in flight laid out for the mix popup, or null between blends. */
    val smartMixView = MutableStateFlow<MixTransitionView?>(null)

    /** How far through [smartMixView]'s blend playback is, 0..1. Read it in draw. */
    val smartMixProgress = MutableStateFlow(0f)
    /** Active crossfade metadata consumed by the cover transition UI. */
    val crossfadeRunning = MutableStateFlow(false)
    val skipCrossfadeMs = MutableStateFlow(0L)
    val mixFadeMs = MutableStateFlow(0L)
    val mixIncomingArtworkUrl = MutableStateFlow<String?>(null)
    val mixIncomingArtworkMediaId = MutableStateFlow<String?>(null)
    val mixIncomingArtworkDirection = MutableStateFlow(1f)
    val crossfadeProgress = MutableStateFlow(0f)

    /**
     * The *next* Automix transition laid out for the mix popup, as the plan
     * stands right now — for a popup opened by hand from the player's menu
     * between blends. Only published while [mixViewOpen], and null whenever
     * [smartMixView] has a blend to show instead.
     */
    val smartMixPreview = MutableStateFlow<MixTransitionView?>(null)

    /** The mix popup is up. Written by the player; tells the crossfade controller someone is looking. */
    val mixViewOpen = MutableStateFlow(false)

    /**
     * True while a version switch is fetching and analysing the other cut
     * before playback actually moves. Drains into the loading bar drawn along
     * the scrubber itself — `ThinSlider.loading` — so the wait reads as work
     * in progress rather than as a player frozen on a version that is about to
     * change, and lights the toggle button's spinner through the half of the
     * switch that has nothing else showing.
     */
    val versionAlignmentInProgress = MutableStateFlow(false)

    /**
     * How much of the *upcoming* transition has been analysed, for stats for
     * nerds. Published by the crossfade controller, which is the only thing
     * that knows which two tracks the next transition is between.
     */
    val smartAnalysis = MutableStateFlow(SmartAnalysis())

    /**
     * Automix's detailed line for stats for nerds: each song's analysis while
     * it waits, then the planned mix (a loop mix's loops and tempo ramp, a
     * blend's length and stretch, or why the pair isn't beatmatched). Published
     * by the crossfade controller; null while Automix is off.
     */
    val automixDetail = MutableStateFlow<String?>(null)

    /**
     * Where on the *playing* track the next transition is planned to happen, as
     * fractions of its duration, or null when there is nothing worth drawing.
     *
     * Only published once both tracks are measured. Before that the planner is
     * still working from a fallback window that moves as evidence arrives, and
     * a marker that slides around the bar would be worse than no marker.
     */
    val smartTransitionWindow = MutableStateFlow<TransitionWindow?>(null)

    /**
     * A temporary cap on [effectiveAudioQuality], for as long as something other
     * than this phone's own speaker is playing — the BitChord watch app, whose
     * audio goes over a Bluetooth link that cannot keep up with lossless. Never
     * persisted, never shown: the listener's own settings are untouched, and
     * apply again the moment the phone takes the music back.
     */
    val streamCeilingOverride = MutableStateFlow<AudioQuality?>(null)

    /** The ceiling that applies to a stream started right now. */
    val effectiveAudioQuality: AudioQuality
        get() = ceilingFor(
            wifi = audioQualityWifi.value,
            cellular = audioQualityCellular.value,
            metered = meteredConnection.value,
            override = streamCeilingOverride.value,
        )

    /**
     * [effectiveAudioQuality] from values a caller already holds — a screen
     * that collected the four flows so it recomposes when any of them moves.
     */
    fun ceilingFor(
        wifi: AudioQuality,
        cellular: AudioQuality,
        metered: Boolean?,
        override: AudioQuality?,
    ): AudioQuality {
        val chosen = if (metered == true) cellular else wifi
        val dataSaverCap = if (metered == true && dataSaver.value) AudioQuality.LOW else chosen
        val capped = if (chosen.ordinal > dataSaverCap.ordinal) dataSaverCap else chosen
        val cap = override ?: return capped
        return if (capped.ordinal > cap.ordinal) cap else capped
    }

    /**
     * Whether a download may start on the connection in hand.
     *
     * A null [meteredConnection] means there is no active network, and that is
     * deliberately allowed through: a download with nothing to download over
     * fails on the network and says so, which is true, where refusing it here
     * would blame a Wi-Fi setting for an outage.
     */
    val downloadsAllowedNow: Boolean
        get() = !wifiOnlyDownloads.value || meteredConnection.value != true

    /**
     * [authStore] is the application's own, passed in rather than opened again:
     * each open of the encrypted store is a keystore round trip, and a second
     * one here was a measurable slice of cold start.
     */
    fun init(context: Context, authStore: AuthStore) {
        prefs = context.getSharedPreferences("bitchord_settings", Context.MODE_PRIVATE)
        this.authStore = authStore
        readFirstFrameSettings()
        deferredInitScope.launch {
            try {
                moveSecretsOutOfSettings()
                readAll()
                com.music.bitchord.data.spotify.LocalPlaylistStore.init(context)
                com.music.bitchord.data.OfflinePlaylists.init(
                    context,
                    likedTitle = context.getString(com.music.bitchord.R.string.auto_liked),
                )
                localPlaylistsReady.complete(Unit)
                secondarySettingsReady.complete(Unit)
            } catch (error: Throwable) {
                localPlaylistsReady.completeExceptionally(error)
                secondarySettingsReady.completeExceptionally(error)
            }
        }
        watchConnection(context)
    }

    suspend fun awaitSecondarySettingsReady() = secondarySettingsReady.await()

    suspend fun awaitLocalPlaylistsReady() = localPlaylistsReady.await()

    /** Values consumed during initial composition, read before deferring the remaining settings. */
    private fun readFirstFrameSettings() {
        themeMode.value = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "DARK")
        }.getOrDefault(ThemeMode.DARK)
        appFont.value = runCatching {
            AppFont.valueOf(prefs.getString(KEY_APP_FONT, null) ?: AppFont.DEFAULT.name)
        }.getOrDefault(AppFont.DEFAULT)
        accentColor.value = runCatching {
            AccentColor.valueOf(prefs.getString(KEY_ACCENT_COLOR, null) ?: AccentColor.DEFAULT.name)
        }.getOrDefault(AccentColor.DEFAULT)
        visualTheme.value = parseVisualTheme(prefs.getString(KEY_VISUAL_THEME, null))
        syncVisualThemeFlags(visualTheme.value)
        blurEnabled.value = prefs.getBoolean(KEY_BLUR_ENABLED, true)
        progressiveBlur.value = prefs.getBoolean(KEY_PROGRESSIVE_BLUR, true)
        blurQuality.value = runCatching {
            BlurQuality.valueOf(prefs.getString(KEY_BLUR_QUALITY, null).orEmpty())
        }.getOrDefault(BlurQuality.HIGH)
        blurStrengthPx.value = prefs.getFloat(KEY_BLUR_STRENGTH_PX, 25f).coerceIn(10f, 50f)
        elementBlur.value = prefs.getBoolean(KEY_ELEMENT_BLUR, true)
        swipeRightAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_RIGHT_ACTION, null).orEmpty())
        }.getOrDefault(SwipeAction.ADD_TO_LIBRARY)
        swipeLeftAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_LEFT_ACTION, null).orEmpty())
        }.getOrElse {
            if (prefs.getBoolean(KEY_SWIPE_TO_PLAY_NEXT, false)) SwipeAction.PLAY_NEXT else SwipeAction.ADD_TO_QUEUE
        }
        playerSwipeDownAnywhereToDismiss.value = prefs.getBoolean(KEY_PLAYER_SWIPE_DOWN_ANYWHERE, true)
        playerDragToOpen.value = prefs.getBoolean(KEY_PLAYER_DRAG_TO_OPEN, false)
        liquidGlassClarity.value = runCatching {
            LiquidGlassClarity.valueOf(prefs.getString(KEY_LIQUID_GLASS_CLARITY, null).orEmpty())
        }.getOrDefault(LiquidGlassClarity.BALANCED)
        reduceAnimation.value = prefs.getBoolean(KEY_REDUCE_ANIMATION, false)
        highPerformanceMode.value = prefs.getBoolean(KEY_HIGH_PERFORMANCE_MODE, false)
        blurEnabled.value = prefs.getBoolean(KEY_BLUR_ENABLED, true)
        progressiveBlur.value = prefs.getBoolean(KEY_PROGRESSIVE_BLUR, true)
        blurQuality.value = runCatching {
            BlurQuality.valueOf(prefs.getString(KEY_BLUR_QUALITY, null).orEmpty())
        }.getOrDefault(BlurQuality.HIGH)
        blurStrengthPx.value = prefs.getFloat(KEY_BLUR_STRENGTH_PX, 25f).coerceIn(10f, 50f)
        elementBlur.value = prefs.getBoolean(KEY_ELEMENT_BLUR, true)
        swipeRightAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_RIGHT_ACTION, null).orEmpty())
        }.getOrDefault(SwipeAction.ADD_TO_LIBRARY)
        swipeLeftAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_LEFT_ACTION, null).orEmpty())
        }.getOrElse {
            if (prefs.getBoolean(KEY_SWIPE_TO_PLAY_NEXT, false)) SwipeAction.PLAY_NEXT else SwipeAction.ADD_TO_QUEUE
        }
        playerSwipeDownAnywhereToDismiss.value = prefs.getBoolean(KEY_PLAYER_SWIPE_DOWN_ANYWHERE, true)
        playerDragToOpen.value = prefs.getBoolean(KEY_PLAYER_DRAG_TO_OPEN, false)
    }

    /**
     * Re-reads every setting off disk.
     *
     * The one caller is an import ([Backup][com.music.bitchord.data.stats.Backup]),
     * which writes the whole preference file underneath these flows. Nothing
     * else in the app changes a preference without going through the setter
     * beside it, so nothing else has a reason to ask.
     *
     * Deliberately not re-registering the network callback: that watches the
     * device, not the preferences, and a second one would have both firing.
     */
    fun reload() {
        if (!this::prefs.isInitialized) return
        readAll()
    }

    /**
     * Credentials ([SECRETS]) live in [authStore]'s encrypted file, not this
     * one: this file is in Android's Auto Backup, so a scrobbler session key or
     * the Spotify cookie kept here was copied to the cloud in plain text and
     * came back on any phone restored from it.
     *
     * Older versions kept them here, so they are moved once — and also after an
     * Auto Backup restore from such a version, which writes them back. A value
     * already in the encrypted store wins: it is the one written since.
     */
    private fun moveSecretsOutOfSettings() {
        val stale = SECRETS.filter { prefs.contains(it) }
        if (stale.isEmpty()) return
        stale.forEach { key ->
            val value = prefs.getString(key, null)
            if (!value.isNullOrEmpty() && !authStore.hasSettingSecret(key)) {
                authStore.setSettingSecret(key, value)
            }
        }
        prefs.edit().apply { stale.forEach { remove(it) } }.apply()
    }

    private fun secret(key: String): String = authStore.settingSecret(key).orEmpty()

    private fun putSecret(key: String, value: String) = authStore.setSettingSecret(key, value)

    private fun readAll() {
        migrateSingleQuality()
        seenNewFeatures.value = prefs.getStringSet(KEY_SEEN_NEW_FEATURES, emptySet()).orEmpty().toSet()
        audioQualityWifi.value = readQuality(KEY_QUALITY_WIFI)
        audioQualityCellular.value = readQuality(KEY_QUALITY_CELLULAR)
        upgradeLengthSlackSeconds.value = prefs.getInt(
            KEY_UPGRADE_LENGTH_SLACK_SECONDS,
            DEFAULT_UPGRADE_LENGTH_SLACK_SECONDS,
        ).coerceIn(MIN_UPGRADE_LENGTH_SLACK_SECONDS, MAX_UPGRADE_LENGTH_SLACK_SECONDS)
        migrateDownloadQuality()
        downloadQuality.value = readDownloadQuality()
        wifiOnlyDownloads.value = prefs.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, true)
        exportDownloads.value = prefs.getBoolean(KEY_EXPORT_DOWNLOADS, false)
        syncDownloadedPlaylists.value = prefs.getBoolean(KEY_SYNC_DOWNLOADED_PLAYLISTS, false)
        downloadLikedSongs.value = prefs.getBoolean(KEY_DOWNLOAD_LIKED_SONGS, false)
        crossfadeSeconds.value = prefs.getInt(KEY_CROSSFADE, 0)
        crossfadeOnSkip.value = prefs.getBoolean(KEY_CROSSFADE_ON_SKIP, false)
        keepGaplessAlbums.value = prefs.getBoolean(KEY_KEEP_GAPLESS_ALBUMS, true)
        transportFadeEnabled.value = prefs.getBoolean(KEY_TRANSPORT_FADE_ENABLED, true)
        transportFadeSkipBlend.value = prefs.getBoolean(KEY_TRANSPORT_FADE_SKIP_BLEND, false)
        transportFadeSeconds.value = prefs.getFloat(KEY_TRANSPORT_FADE_SECONDS, 1.5f).coerceIn(0.5f, 10f)
        transportFadeEffect.value = runCatching {
            TransportFadeEffect.valueOf(prefs.getString(KEY_TRANSPORT_FADE_EFFECT, null) ?: "OFF")
        }.getOrDefault(TransportFadeEffect.OFF)
        crossmixSettings.value = CrossmixSettings(
            length = runCatching {
                CrossmixLength.valueOf(prefs.getString(KEY_CROSSMIX_LENGTH, null) ?: CrossmixLength.MEDIUM.name)
            }.getOrDefault(CrossmixLength.MEDIUM),
            tempoMatch = runCatching {
                CrossmixTempoMatch.valueOf(prefs.getString(KEY_CROSSMIX_TEMPO_MATCH, null) ?: CrossmixTempoMatch.FULL.name)
            }.getOrDefault(CrossmixTempoMatch.FULL),
            style = prefs.getString(KEY_CROSSMIX_STYLE, null)?.let { name ->
                runCatching { CrossmixStyle.valueOf(name) }.getOrNull()
            },
            stunts = prefs.getBoolean(KEY_CROSSMIX_STUNTS, true),
            alwaysMix = prefs.getBoolean(KEY_CROSSMIX_ALWAYS_MIX, true),
            stretches = prefs.getBoolean(KEY_CROSSMIX_STRETCHES, true),
        )
        smartFadeEnabled.value = prefs.getBoolean(KEY_SMART_FADE, false)
        albumGaplessPlayback.value = prefs.getBoolean(KEY_ALBUM_GAPLESS_PLAYBACK, true)
        sleepTimerFadeOut.value = prefs.getBoolean(KEY_SLEEP_TIMER_FADE_OUT, false)
        automixPerformanceMode.value = runCatching {
            AutomixPerformanceMode.valueOf(
                prefs.getString(KEY_AUTOMIX_PERFORMANCE_MODE, null) ?: AutomixPerformanceMode.BALANCED.name,
            )
        }.getOrDefault(AutomixPerformanceMode.BALANCED)
        skipSilence.value = prefs.getBoolean(KEY_SKIP_SILENCE, false)
        outputPcmMode.value = runCatching {
            OutputPcmMode.valueOf(
                prefs.getString(KEY_OUTPUT_PCM_MODE, OutputPcmMode.PCM_16.name)
                    ?: OutputPcmMode.PCM_16.name,
            )
        }.getOrDefault(OutputPcmMode.PCM_16)
        preferUsbDac.value = prefs.getBoolean(KEY_PREFER_USB_DAC, false)
        bitPerfectMode.value = runCatching {
            BitPerfectMode.valueOf(prefs.getString(KEY_BIT_PERFECT_MODE, null) ?: BitPerfectMode.OFF.name)
        }.getOrDefault(BitPerfectMode.OFF)
        usbAllowFixedVolume.value = prefs.getBoolean(KEY_USB_ALLOW_FIXED_VOLUME, false)
        convertForLimitedDac.value = prefs.getBoolean(KEY_CONVERT_FOR_LIMITED_DAC, false)
        loudnessNormalization.value = prefs.getBoolean(KEY_LOUDNESS_NORMALIZATION, true)
        loudnessOffOnSpeaker.value = prefs.getBoolean(KEY_LOUDNESS_OFF_ON_SPEAKER, true)
        dolbyAtmos.value = prefs.getBoolean(KEY_DOLBY_ATMOS, true)
        directSourceStream.value = prefs.getBoolean(KEY_DIRECT_SOURCE_STREAM, false)
        youtubePremiumAudio.value = prefs.getBoolean(KEY_YOUTUBE_PREMIUM_AUDIO, false)
        ytmReportPlaybackHistory.value = prefs.getBoolean(KEY_YTM_REPORT_PLAYBACK_HISTORY, true)
        ytmPersonalizeFeeds.value = prefs.getBoolean(KEY_YTM_PERSONALIZE_FEEDS, true)
        com.music.bitchord.data.innertube.Innertube.personalizeFeeds = ytmPersonalizeFeeds.value
        ytmSyncOnLaunch.value = prefs.getBoolean(KEY_YTM_SYNC_ON_LAUNCH, true)
        spatialAudio.value = prefs.getBoolean(KEY_SPATIAL_AUDIO, false)
        equalizerEnabled.value = prefs.getBoolean(KEY_EQ_ENABLED, false)
        equalizerMode.value = runCatching {
            EqualizerMode.valueOf(prefs.getString(KEY_EQ_MODE, null) ?: EqualizerMode.DYNAMIC.name)
        }.getOrDefault(EqualizerMode.DYNAMIC)
        equalizerToneX.value = prefs.getInt(KEY_EQ_TONE_X, 0).coerceIn(-EqLayout.TONE_STEPS, EqLayout.TONE_STEPS)
        equalizerToneY.value = prefs.getInt(KEY_EQ_TONE_Y, 0).coerceIn(-EqLayout.TONE_STEPS, EqLayout.TONE_STEPS)
        equalizerFocused.value = prefs.getBoolean(KEY_EQ_FOCUSED, false)
        equalizerBalance.value = prefs.getFloat(KEY_EQ_BALANCE, 0f).coerceIn(-1f, 1f)
        equalizerBands.value = readEqualizerBands()
        equalizerPreset.value = EqualizerPreset.matching(equalizerBands.value)
        parametricEqSettings.value = prefs.getString(KEY_PARAMETRIC_EQ_SETTINGS, null)?.let { raw ->
            runCatching { parametricJson.decodeFromString(ParametricEqSettings.serializer(), raw) }.getOrNull()
        } ?: ParametricEqSettings()
        parametricEqPresets.value = prefs.getString(KEY_PARAMETRIC_EQ_PRESETS, null)?.let { raw ->
            runCatching {
                parametricJson.decodeFromString(ListSerializer(ParametricEqPreset.serializer()), raw)
            }.getOrNull()
        } ?: emptyList()
        monoAudio.value = prefs.getBoolean(KEY_MONO_AUDIO, false)
        playbackPreservePitch.value = prefs.getBoolean(KEY_PLAYBACK_PRESERVE_PITCH, true)
        playbackPitchSemitones.value = prefs.getFloat(KEY_PLAYBACK_PITCH_SEMITONES, 0f).coerceIn(-12f, 12f)
        volumeCurve.value = VolumeCurveSettings(
            enabled = prefs.getBoolean(KEY_VOLUME_CURVE_ENABLED, false),
            exponent = prefs.getFloat(KEY_VOLUME_CURVE_EXPONENT, 2f).coerceIn(1f, 4f),
            limit = prefs.getFloat(KEY_VOLUME_CURVE_LIMIT, 1f).coerceIn(0.2f, 1f),
        )
        eightDAudio.value = prefs.getString(KEY_EIGHT_D_SETTINGS, null)?.let { raw ->
            runCatching { parametricJson.decodeFromString(EightDAudioSettings.serializer(), raw) }.getOrNull()
        }?.normalized() ?: EightDAudioSettings()
        reverbSettings.value = prefs.getString(KEY_REVERB_SETTINGS, null)?.let { raw ->
            runCatching { parametricJson.decodeFromString(ReverbSettings.serializer(), raw) }.getOrNull()
        } ?: ReverbSettings()
        loudnessFx.value = prefs.getString(KEY_LOUDNESS_FX_SETTINGS, null)?.let { raw ->
            runCatching { parametricJson.decodeFromString(LoudnessFxSettings.serializer(), raw) }.getOrNull()
        } ?: LoudnessFxSettings()
        stageSettings.value = prefs.getString(KEY_STAGE_SETTINGS, null)?.let { raw ->
            runCatching { parametricJson.decodeFromString(StageSettings.serializer(), raw) }.getOrNull()
        } ?: StageSettings()
        playbackSpeed.value = prefs.getFloat(KEY_SPEED, 1.0f)
        themeMode.value = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "DARK")
        }.getOrDefault(ThemeMode.DARK)
        appFont.value = runCatching {
            AppFont.valueOf(prefs.getString(KEY_APP_FONT, null) ?: AppFont.DEFAULT.name)
        }.getOrDefault(AppFont.DEFAULT)
        accentColor.value = runCatching {
            AccentColor.valueOf(prefs.getString(KEY_ACCENT_COLOR, null) ?: AccentColor.DEFAULT.name)
        }.getOrDefault(AccentColor.DEFAULT)
        autoplay.value = prefs.getBoolean(KEY_AUTOPLAY, true)
        shuffleEnabled.value = prefs.getBoolean(KEY_SHUFFLE_ENABLED, false)
        repeatMode.value = prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)
        showNerdStats.value = prefs.getBoolean(KEY_NERD_STATS, false)
        showBestPart.value = prefs.getBoolean(KEY_BEST_PART, false)
        showListenTogetherButton.value = prefs.getBoolean(KEY_LISTEN_TOGETHER_BUTTON, false)
        reduceAnimation.value = prefs.getBoolean(KEY_REDUCE_ANIMATION, false)
        coverSlideAnimation.value = prefs.getBoolean(KEY_COVER_SLIDE_ANIMATION, false)
        coverFluidAnimation.value = prefs.getBoolean(KEY_COVER_FLUID_ANIMATION, false)
        coverMixOnlyEffects.value = prefs.getBoolean(KEY_COVER_MIX_ONLY_EFFECTS, false)
        coverTransitionDurationMs.value = prefs.getInt(KEY_COVER_TRANSITION_DURATION_MS, 1200).coerceIn(500, 3000)
        onboardingComplete.value = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        onboardingArtists.value = runCatching {
            val array = JSONArray(prefs.getString(KEY_ONBOARDING_ARTISTS, "[]"))
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                OnboardingArtist(
                    browseId = item.getString("id"),
                    name = item.getString("name"),
                    thumbnailUrl = item.optString("thumbnail").takeIf(String::isNotBlank),
                )
            }
        }.getOrDefault(emptyList())
        diwaliGreetingShown.value = prefs.getBoolean(KEY_DIWALI_GREETING_SHOWN, false)
        highPerformanceMode.value = prefs.getBoolean(KEY_HIGH_PERFORMANCE_MODE, false)
        performanceRefreshRate.value = normalizePerformanceRefreshRate(
            prefs.getInt(KEY_PERFORMANCE_REFRESH_RATE, DEFAULT_PERFORMANCE_REFRESH_RATE),
        )
        stopOnTaskRemoved.value = prefs.getBoolean(KEY_STOP_ON_TASK_REMOVED, true)
        playAlongsideOtherApps.value = prefs.getBoolean(KEY_PLAY_ALONGSIDE_OTHER_APPS, false)
        resumeOnBluetoothConnect.value = prefs.getBoolean(KEY_RESUME_ON_BLUETOOTH_CONNECT, false)
        pauseOnMediaMute.value = prefs.getBoolean(KEY_PAUSE_ON_MEDIA_MUTE, false)
        saveLastPlayerState.value = prefs.getBoolean(KEY_SAVE_LAST_PLAYER_STATE, true)
        keepShuffleEnabled.value = prefs.getBoolean(KEY_KEEP_SHUFFLE_ENABLED, false)
        hideVolumeBar.value = prefs.getBoolean(KEY_HIDE_VOLUME_BAR, true)
        hideStatusBarInPlayer.value = prefs.getBoolean(KEY_HIDE_STATUS_BAR_IN_PLAYER, false)
        hideSongStatus.value = prefs.getBoolean(KEY_HIDE_SONG_STATUS, false)
        hideLyricsPreview.value = prefs.getBoolean(KEY_HIDE_LYRICS_PREVIEW, false)
        melodicLyricsCardStyle.value = runCatching {
            MelodicLyricsCardStyle.valueOf(
                prefs.getString(KEY_MELODIC_LYRICS_CARD_STYLE, MelodicLyricsCardStyle.STACK.name)
                    ?: MelodicLyricsCardStyle.STACK.name,
            )
        }.getOrDefault(MelodicLyricsCardStyle.STACK)
        lyricsCardLogo.value = prefs.getBoolean(KEY_LYRICS_CARD_LOGO, true)
        showQueueHistory.value = prefs.getBoolean(KEY_SHOW_QUEUE_HISTORY, false)
        swipeToPlayNext.value = prefs.getBoolean(KEY_SWIPE_TO_PLAY_NEXT, false)
        dontRepeatSuggestions.value = prefs.getBoolean(KEY_DONT_REPEAT_SUGGESTIONS, false)
        preferMusicOnly.value = prefs.getBoolean(KEY_PREFER_MUSIC_ONLY, false)
        skipUnplayableTracks.value = prefs.getBoolean(KEY_SKIP_UNPLAYABLE_TRACKS, true)
        hideRecents.value = prefs.getBoolean(KEY_HIDE_RECENTS, false)
        hideHomeVideos.value = prefs.getBoolean(KEY_HIDE_HOME_VIDEOS, false)
        hideTopPicks.value = prefs.getBoolean(KEY_HIDE_TOP_PICKS, false)
        hideHomeMoods.value = prefs.getBoolean(KEY_HIDE_HOME_MOODS, false)
        hideHomeEditorial.value = prefs.getBoolean(KEY_HIDE_HOME_EDITORIAL, false)
        homeEditorialEnabled.value = !hideHomeEditorial.value
        appleMusicLibraryLayout.value = prefs.getBoolean(KEY_APPLE_MUSIC_LIBRARY_LAYOUT, true)
        squareVideoThumbnails.value = prefs.getBoolean(KEY_SQUARE_VIDEO_THUMBNAILS, false)
        VideoThumbnails.square = squareVideoThumbnails.value
        autoUpdateCheck.value = prefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true)
        smartVersionAlignment.value = prefs.getBoolean(KEY_SMART_VERSION_ALIGNMENT, true)
        visualTheme.value = parseVisualTheme(prefs.getString(KEY_VISUAL_THEME, null))
        liquidGlassClarity.value = runCatching {
            LiquidGlassClarity.valueOf(prefs.getString(KEY_LIQUID_GLASS_CLARITY, null).orEmpty())
        }.getOrDefault(LiquidGlassClarity.BALANCED)
        syncVisualThemeFlags(visualTheme.value)
        blurEnabled.value = prefs.getBoolean(KEY_BLUR_ENABLED, true)
        progressiveBlur.value = prefs.getBoolean(KEY_PROGRESSIVE_BLUR, true)
        blurQuality.value = runCatching {
            BlurQuality.valueOf(prefs.getString(KEY_BLUR_QUALITY, null).orEmpty())
        }.getOrDefault(BlurQuality.HIGH)
        blurStrengthPx.value = prefs.getFloat(KEY_BLUR_STRENGTH_PX, 25f).coerceIn(10f, 50f)
        elementBlur.value = prefs.getBoolean(KEY_ELEMENT_BLUR, true)
        swipeRightAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_RIGHT_ACTION, null).orEmpty())
        }.getOrDefault(SwipeAction.ADD_TO_LIBRARY)
        swipeLeftAction.value = runCatching {
            SwipeAction.valueOf(prefs.getString(KEY_SWIPE_LEFT_ACTION, null).orEmpty())
        }.getOrElse {
            if (prefs.getBoolean(KEY_SWIPE_TO_PLAY_NEXT, false)) SwipeAction.PLAY_NEXT else SwipeAction.ADD_TO_QUEUE
        }
        playerSwipeDownAnywhereToDismiss.value = prefs.getBoolean(KEY_PLAYER_SWIPE_DOWN_ANYWHERE, true)
        playerDragToOpen.value = prefs.getBoolean(KEY_PLAYER_DRAG_TO_OPEN, false)
        lyricsBlur.value = prefs.getBoolean(KEY_LYRICS_BLUR, true)
        lyricsOffsetMs.value = prefs.getInt(KEY_LYRICS_OFFSET_MS, 0)
            .coerceIn(MIN_LYRICS_OFFSET_MS, MAX_LYRICS_OFFSET_MS)
        translationLanguage.value = prefs.getString(KEY_TRANSLATION_LANGUAGE, "").orEmpty()
        if (highPerformanceMode.value) {
            reduceAnimation.value = false
        }
        animatedCanvas.value = prefs.getBoolean(KEY_ANIMATED_CANVAS, true)
        canvasOverCellular.value = prefs.getBoolean(KEY_CANVAS_OVER_CELLULAR, false)
        offlineMode.value = prefs.getBoolean(KEY_OFFLINE_MODE, false)
        com.music.bitchord.data.Http.offlineMode = offlineMode.value
        dataSaver.value = prefs.getBoolean(KEY_DATA_SAVER, false)
        proxyEnabled.value = prefs.getBoolean(KEY_PROXY_ENABLED, false)
        proxyType.value = prefs.getString(KEY_PROXY_TYPE, "HTTP")
            ?.takeIf { it == "HTTP" || it == "SOCKS" }
            ?: "HTTP"
        proxyHost.value = prefs.getString(KEY_PROXY_HOST, "").orEmpty()
        proxyPort.value = prefs.getInt(KEY_PROXY_PORT, 8080).coerceIn(1, 65535)
        publishProxyToHttp()
        disableSpotifyCanvas.value = prefs.getBoolean(KEY_DISABLE_SPOTIFY_CANVAS, false)
        spotifyCanvasAutoHide.value = prefs.getBoolean(KEY_SPOTIFY_CANVAS_AUTO_HIDE, true)
        prioritizeSpotifyCanvas.value = prefs.getBoolean(KEY_PRIORITIZE_SPOTIFY_CANVAS, false)
        canvasProviderOrder.value = readCanvasProviderOrder()
        enabledCanvasProviders.value = readEnabledCanvasProviders()
        sharperAnimatedCovers.value = prefs.getBoolean(KEY_SHARPER_ANIMATED_COVERS, false)
        keepAnimatedCovers.value = prefs.getBoolean(KEY_KEEP_ANIMATED_COVERS, false)
        updateEffectiveSpotifyCanvasSettings()
        signatureApiEnabled.value = prefs.getBoolean(KEY_SIGNATURE_API_ENABLED, false)
        signatureApiUrl.value = normalizeSignatureApiUrl(prefs.getString(KEY_SIGNATURE_API_URL, "").orEmpty())
        fullBleedArtwork.value = prefs.getBoolean(KEY_FULL_BLEED_ARTWORK, true)
        fullBleedDetailArtwork.value = prefs.getBoolean(KEY_FULL_BLEED_DETAIL_ARTWORK, true)
        showTotalDuration.value = prefs.getBoolean(KEY_SHOW_TOTAL_DURATION, false)
        showPlayerShuffleRepeatButtons.value = prefs.getBoolean(KEY_SHOW_PLAYER_SHUFFLE_REPEAT_BUTTONS, false)
        // The old legacy mesh switch answers until a theme has been picked.
        playerTheme.value = runCatching {
            PlayerTheme.valueOf(prefs.getString(KEY_PLAYER_THEME, null).orEmpty())
        }.getOrElse {
            if (prefs.getBoolean(KEY_LEGACY_MESH_GRADIENT, false)) PlayerTheme.LEGACY else PlayerTheme.DEFAULT
        }
        lastPlayerScreen.value = runCatching {
            LastPlayerScreen.valueOf(
                prefs.getString(KEY_LAST_PLAYER_SCREEN, null) ?: LastPlayerScreen.MAIN.name,
            )
        }.getOrDefault(LastPlayerScreen.MAIN)
        syncedLyrics.value = true
        lyricsFont.value = runCatching {
            LyricsFont.valueOf(prefs.getString(KEY_LYRICS_FONT, null).orEmpty())
        }.getOrDefault(LyricsFont.DEFAULT)
        lyricsAnimationStyle.value = runCatching {
            LyricsAnimationStyle.valueOf(prefs.getString(KEY_LYRICS_ANIMATION_STYLE, null).orEmpty())
        }.getOrDefault(LyricsAnimationStyle.FLUID)
        romanizationAsPrimary.value = prefs.getBoolean(KEY_ROMANIZATION_AS_PRIMARY, false)
        lyricsInNotification.value = prefs.getBoolean(KEY_LYRICS_IN_NOTIFICATION, true)
        floatingLyrics.value = prefs.getBoolean(KEY_FLOATING_LYRICS, false)
        lyricsSources.value = readLyricsSources()
        lyricsSourceOrder.value = readLyricsSourceOrder()
        prioritizeSyllableSync.value = prefs.getBoolean(KEY_PRIORITIZE_SYLLABLE_SYNC, false)
        audioCacheLimitBytes.value = clampCacheLimit(prefs.getLong(KEY_CACHE_LIMIT, DEFAULT_CACHE_LIMIT_BYTES))
        showCacheFolder.value = prefs.getBoolean(KEY_SHOW_CACHE_FOLDER, false)
        lastfmEnabled.value = prefs.getBoolean(KEY_LASTFM_ENABLED, false)
        lastfmUsername.value = prefs.getString(KEY_LASTFM_USERNAME, "").orEmpty()
        lastfmSessionKey.value = secret(KEY_LASTFM_SESSION_KEY)
        lastfmApiKey.value = secret(KEY_LASTFM_API_KEY).ifBlank { BuildConfig.LASTFM_API_KEY }
        lastfmSecret.value = secret(KEY_LASTFM_SECRET).ifBlank { BuildConfig.LASTFM_SECRET }
        lastfmEndpoint.value = prefs.getString(KEY_LASTFM_ENDPOINT, "").orEmpty()
        lastfmScrobbleEnabled.value = prefs.getBoolean(KEY_LASTFM_SCROBBLE_ENABLED, false)
        lastfmNowPlaying.value = prefs.getBoolean(KEY_LASTFM_NOW_PLAYING, false) && lastfmScrobbleEnabled.value
        lastfmPrimaryArtistOnly.value = prefs.getBoolean(KEY_LASTFM_PRIMARY_ARTIST_ONLY, false)
        scrobbleMinDuration.value = prefs.getInt(KEY_SCROBBLE_MIN_DURATION, 30)
        scrobbleDelayPercent.value = prefs.getFloat(KEY_SCROBBLE_DELAY_PERCENT, 0.5f)
        scrobbleDelaySeconds.value = prefs.getInt(KEY_SCROBBLE_DELAY_SECONDS, 180)
        listenBrainzEnabled.value = prefs.getBoolean(KEY_LISTENBRAINZ_ENABLED, false)
        listenBrainzToken.value = secret(KEY_LISTENBRAINZ_TOKEN)
        listenBrainzUsername.value = prefs.getString(KEY_LISTENBRAINZ_USERNAME, "").orEmpty()
        listenBrainzNowPlaying.value = prefs.getBoolean(KEY_LISTENBRAINZ_NOW_PLAYING, true)
        listenBrainzSendLikes.value = prefs.getBoolean(KEY_LISTENBRAINZ_SEND_LIKES, false)
        listenBrainzPrimaryArtistOnly.value = prefs.getBoolean(KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY, false)
        spotifySpdcToken.value = secret(KEY_SPOTIFY_SPDC_TOKEN)
        com.music.bitchord.data.spotify.SpotifyLibrary.cacheStore =
            object : com.music.bitchord.data.spotify.SpotifyLibrary.CacheStore {
                override fun read(): String? = prefs.getString(KEY_SPOTIFY_PLAYLISTS_CACHE, null)
                override fun write(payload: String) {
                    prefs.edit().putString(KEY_SPOTIFY_PLAYLISTS_CACHE, payload).apply()
                }
            }
        replayGenres.value = prefs.getBoolean(KEY_REPLAY_GENRES, true)
        remoteReplay26Enabled.value = prefs.getBoolean(KEY_REMOTE_REPLAY26_ENABLED, false)
        remoteReplay26StartDate.value = prefs.getString(
            KEY_REMOTE_REPLAY26_START_DATE,
            RemoteFeatureFlags.DEFAULT_REPLAY26_START_DATE,
        ).orEmpty().ifBlank { RemoteFeatureFlags.DEFAULT_REPLAY26_START_DATE }
        remoteReplay26Year.value = prefs.getInt(
            KEY_REMOTE_REPLAY26_YEAR,
            RemoteFeatureFlags.DEFAULT_REPLAY26_YEAR,
        )
        remoteReplay26ActivatedAtMs.value = prefs.getLong(KEY_REMOTE_REPLAY26_ACTIVATED_AT_MS, 0L)
        val hasHomeReplayOverride = prefs.getBoolean(KEY_HOME_REPLAY_SHORTCUT_OVERRIDE_SET, false)
        val overrideValue = if (hasHomeReplayOverride) {
            prefs.getBoolean(KEY_SHOW_HOME_REPLAY_SHORTCUT, false)
        } else {
            null
        }
        homeReplayShortcutOverride.value = overrideValue
        showHomeReplayShortcut.value = overrideValue ?: false
        remoteMonochromeEnabled.value = prefs.getBoolean(KEY_REMOTE_MONOCHROME_ENABLED, false)
        remoteMonochromeBaseUrl.value = prefs.getString(
            KEY_REMOTE_MONOCHROME_BASE_URL,
            RemoteFeatureFlags.DEFAULT_MONOCHROME_BASE_URL,
        ).orEmpty().ifBlank { RemoteFeatureFlags.DEFAULT_MONOCHROME_BASE_URL }
        remoteMonochromeKind.value = prefs.getString(
            KEY_REMOTE_MONOCHROME_KIND,
            RemoteFeatureFlags.DEFAULT_MONOCHROME_KIND,
        ).orEmpty().ifBlank { RemoteFeatureFlags.DEFAULT_MONOCHROME_KIND }
        monochromeCustomUrl.value = prefs.getString(KEY_MONOCHROME_CUSTOM_URL, "").orEmpty()
        RemoteFeatureFlags.init()
        filterNonMusicAudio.value = prefs.getBoolean(KEY_FILTER_NON_MUSIC_AUDIO, true)
        localMusicSort.value = readLocalMusicSort(KEY_LOCAL_MUSIC_SORT)
        downloadedMusicSort.value = readLocalMusicSort(KEY_DOWNLOADED_MUSIC_SORT)
        localMusicViewType.value = readLibraryViewType(KEY_LOCAL_MUSIC_VIEW_TYPE)
        downloadedMusicViewType.value = readLibraryViewType(KEY_DOWNLOADED_MUSIC_VIEW_TYPE)
        librarySort.value = prefs.getString(KEY_LIBRARY_SORT, null)
            ?.let { saved -> LibrarySort.entries.firstOrNull { it.name == saved } }
            ?: LibrarySort.DEFAULT
        playlistLastPlayed.value = readPlaylistLastPlayed()
        detailSongSorts.value = readDetailSongSorts()
        localMusicFolderUri.value = prefs.getString(KEY_LOCAL_MUSIC_FOLDER_URI, "").orEmpty()
        webdavUrl.value = secret(KEY_WEBDAV_URL)
            .ifBlank { prefs.getString(KEY_WEBDAV_URL, "").orEmpty() }
        webdavUsername.value = secret(KEY_WEBDAV_USERNAME)
            .ifBlank { prefs.getString(KEY_WEBDAV_USERNAME, "").orEmpty() }
        webdavPassword.value = authStore.webdavPassword.orEmpty()
        smbHost.value = prefs.getString(KEY_SMB_HOST, "").orEmpty()
        smbShare.value = prefs.getString(KEY_SMB_SHARE, "").orEmpty()
        smbBasePath.value = prefs.getString(KEY_SMB_BASE_PATH, "").orEmpty()
        smbUsername.value = prefs.getString(KEY_SMB_USERNAME, "").orEmpty()
        smbPassword.value = authStore.smbPassword.orEmpty()
        com.music.bitchord.data.smb.SmbAuth.update(
            smbHost.value,
            smbShare.value,
            smbBasePath.value,
            smbUsername.value,
            smbPassword.value,
        )
        com.music.bitchord.data.webdav.WebDavAuth.update(
            webdavUrl.value,
            webdavUsername.value,
            webdavPassword.value,
        )
        pinnedPlaylists.value = readPinnedPlaylists()
        discordToken.value = authStore.discordToken.orEmpty()
        discordUsername.value = prefs.getString(KEY_DISCORD_USERNAME, "").orEmpty()
        discordName.value = prefs.getString(KEY_DISCORD_NAME, "").orEmpty()
        discordAvatar.value = prefs.getString(KEY_DISCORD_AVATAR, "").orEmpty()
        discordRpcEnabled.value = prefs.getBoolean(KEY_DISCORD_RPC_ENABLED, true)
        discordUseDetails.value = prefs.getBoolean(KEY_DISCORD_USE_DETAILS, false)
        discordShowAudioQuality.value = prefs.getBoolean(KEY_DISCORD_SHOW_AUDIO_QUALITY, true)
        discordAdvancedMode.value = prefs.getBoolean(KEY_DISCORD_ADVANCED_MODE, false)
        discordStatus.value = prefs.getString(KEY_DISCORD_STATUS, "online").orEmpty()
        discordActivityType.value = prefs.getString(KEY_DISCORD_ACTIVITY_TYPE, "listening").orEmpty()
        discordActivityName.value = prefs.getString(KEY_DISCORD_ACTIVITY_NAME, "").orEmpty()
        discordButton1Text.value = prefs.getString(KEY_DISCORD_BUTTON_1_TEXT, "").orEmpty()
        discordButton1Visible.value = prefs.getBoolean(KEY_DISCORD_BUTTON_1_VISIBLE, true)
        discordButton2Text.value = prefs.getString(KEY_DISCORD_BUTTON_2_TEXT, "").orEmpty()
        discordButton2Visible.value = prefs.getBoolean(KEY_DISCORD_BUTTON_2_VISIBLE, true)
        discordInfoDismissed.value = prefs.getBoolean(KEY_DISCORD_INFO_DISMISSED, false)
    }

    /**
     * True the first time this is called after [currentVersionCode] rises above
     * whatever was last recorded — i.e. once per update, on the first launch
     * after it installs. A fresh install has nothing to compare against, so
     * the very first call seeds the stored value from [currentVersionCode]
     * rather than reporting an update.
     *
     * BitChord ships sideloaded (see [com.music.bitchord.data.AppUpdateChecker]),
     * so installing a new APK over the old one is the only "update" there is —
     * app data, this pref included, survives it exactly like a Play Store
     * update. Call once per process start, before anything reads a cache that
     * an update should invalidate.
     */
    fun consumeVersionUpdate(currentVersionCode: Int): Boolean {
        val last = prefs.getInt(KEY_LAST_VERSION_CODE, currentVersionCode)
        if (last != currentVersionCode) {
            prefs.edit().putInt(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
        }
        return currentVersionCode > last
    }

    /**
     * A ceiling saved when there was only one applies to both connections.
     * Someone who picked Low to protect a data plan would not thank us for
     * quietly putting Wi-Fi *and* mobile back on High.
     */
    private fun migrateSingleQuality() {
        val legacy = prefs.getString(KEY_QUALITY_LEGACY, null) ?: return
        prefs.edit()
            .putString(KEY_QUALITY_WIFI, legacy)
            .putString(KEY_QUALITY_CELLULAR, legacy)
            .remove(KEY_QUALITY_LEGACY)
            .apply()
    }

    private fun readQuality(key: String): AudioQuality {
        val stored = prefs.getString(key, null) ?: return AudioQuality.LOSSLESS
        return runCatching { AudioQuality.valueOf(stored) }.getOrDefault(AudioQuality.LOSSLESS)
    }

    /**
     * Write down what the download path was already doing, before it starts
     * being asked instead.
     *
     * Download quality used to be derived rather than chosen: a lossless copy
     * was kept when `SourceResolver.requestForNow()` said Lossless, which meant
     * a download quietly turned on the lossless preference and off again with
     * it. Someone who switched that off on the Sources screen was getting AAC
     * downloads on purpose, and defaulting them to Lossless now would answer a
     * question they had already answered — with thirty-five megabytes a track.
     *
     * The ceilings are deliberately *not* consulted. They were only in that
     * derivation because there was nowhere else to say "not on mobile data",
     * and [wifiOnlyDownloads] is now where that is said.
     */
    private fun migrateDownloadQuality() {
        if (prefs.contains(KEY_QUALITY_DOWNLOAD)) return
        // Was derived from the old `losslessAudio` switch, which defaulted to
        // on; LOSSLESS is what that produced for all but the few installs that
        // had turned it off, and is the default a fresh install gets anyway.
        prefs.edit().putString(KEY_QUALITY_DOWNLOAD, DownloadQuality.LOSSLESS.name).apply()
    }

    private fun readDownloadQuality(): DownloadQuality {
        val stored = prefs.getString(KEY_QUALITY_DOWNLOAD, null) ?: return DownloadQuality.LOSSLESS
        return runCatching { DownloadQuality.valueOf(stored) }.getOrDefault(DownloadQuality.LOSSLESS)
    }

    /**
     * Track the active network so [effectiveAudioQuality] can answer without
     * touching ConnectivityManager. Stream resolution happens off the main
     * thread mid-playback; a callback keeps that lookup off the hot path and
     * lets the settings page show which ceiling is currently in force.
     */
    private fun watchConnection(context: Context) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val refresh = {
            meteredConnection.value = runCatching {
                if (manager.activeNetwork == null) null else manager.isActiveNetworkMetered
            }.getOrNull()
            com.music.bitchord.data.Http.setHasNetwork(meteredConnection.value != null)
        }
        refresh()
        runCatching {
            manager.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = refresh()
                    override fun onLost(network: Network) = refresh()
                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) = refresh()
                },
            )
        }
    }

    fun setAutoplay(value: Boolean) {
        autoplay.value = value
        prefs.edit().putBoolean(KEY_AUTOPLAY, value).apply()
    }

    fun setShuffleEnabled(value: Boolean) {
        shuffleEnabled.value = value
        prefs.edit().putBoolean(KEY_SHUFFLE_ENABLED, value).apply()
    }

    fun setRepeatMode(value: Int) {
        repeatMode.value = value
        prefs.edit().putInt(KEY_REPEAT_MODE, value).apply()
    }

    fun setAudioQualityWifi(value: AudioQuality) {
        audioQualityWifi.value = value
        prefs.edit().putString(KEY_QUALITY_WIFI, value.name).apply()
    }

    fun setAudioQualityCellular(value: AudioQuality) {
        audioQualityCellular.value = value
        prefs.edit().putString(KEY_QUALITY_CELLULAR, value.name).apply()
    }

    fun setUpgradeLengthSlackSeconds(value: Int) {
        val normalized = value.coerceIn(
            MIN_UPGRADE_LENGTH_SLACK_SECONDS,
            MAX_UPGRADE_LENGTH_SLACK_SECONDS,
        )
        upgradeLengthSlackSeconds.value = normalized
        prefs.edit().putInt(KEY_UPGRADE_LENGTH_SLACK_SECONDS, normalized).apply()
    }

    fun setDownloadQuality(value: DownloadQuality) {
        downloadQuality.value = value
        prefs.edit().putString(KEY_QUALITY_DOWNLOAD, value.name).apply()
    }

    fun setWifiOnlyDownloads(value: Boolean) {
        wifiOnlyDownloads.value = value
        prefs.edit().putBoolean(KEY_WIFI_ONLY_DOWNLOADS, value).apply()
    }

    fun setCrossfadeSeconds(value: Int) {
        crossfadeSeconds.value = value
        prefs.edit().putInt(KEY_CROSSFADE, value).apply()
    }

    fun setCrossfadeOnSkip(value: Boolean) {
        crossfadeOnSkip.value = value
        prefs.edit().putBoolean(KEY_CROSSFADE_ON_SKIP, value).apply()
    }

    fun setKeepGaplessAlbums(value: Boolean) {
        keepGaplessAlbums.value = value
        prefs.edit().putBoolean(KEY_KEEP_GAPLESS_ALBUMS, value).apply()
    }

    fun setTransportFadeEnabled(value: Boolean) {
        transportFadeEnabled.value = value
        prefs.edit().putBoolean(KEY_TRANSPORT_FADE_ENABLED, value).apply()
    }

    fun setTransportFadeSkipBlend(value: Boolean) {
        transportFadeSkipBlend.value = value
        prefs.edit().putBoolean(KEY_TRANSPORT_FADE_SKIP_BLEND, value).apply()
    }

    fun setTransportFadeSeconds(value: Float) {
        val clamped = (kotlin.math.round(value.coerceIn(0.5f, 10f) * 2f) / 2f).coerceIn(0.5f, 10f)
        transportFadeSeconds.value = clamped
        prefs.edit().putFloat(KEY_TRANSPORT_FADE_SECONDS, clamped).apply()
    }

    fun setTransportFadeEffect(effect: TransportFadeEffect) {
        transportFadeEffect.value = effect
        prefs.edit().putString(KEY_TRANSPORT_FADE_EFFECT, effect.name).apply()
    }

    fun updateCrossmix(transform: (CrossmixSettings) -> CrossmixSettings) {
        val next = transform(crossmixSettings.value)
        crossmixSettings.value = next
        prefs.edit()
            .putString(KEY_CROSSMIX_LENGTH, next.length.name)
            .putString(KEY_CROSSMIX_TEMPO_MATCH, next.tempoMatch.name)
            .putString(KEY_CROSSMIX_STYLE, next.style?.name)
            .putBoolean(KEY_CROSSMIX_STUNTS, next.stunts)
            .putBoolean(KEY_CROSSMIX_ALWAYS_MIX, next.alwaysMix)
            .putBoolean(KEY_CROSSMIX_STRETCHES, next.stretches)
            .apply()
    }

    fun setSmartFadeEnabled(value: Boolean) {
        smartFadeEnabled.value = value
        prefs.edit().putBoolean(KEY_SMART_FADE, value).apply()
    }

    fun setAlbumGaplessPlayback(value: Boolean) {
        albumGaplessPlayback.value = value
        prefs.edit().putBoolean(KEY_ALBUM_GAPLESS_PLAYBACK, value).apply()
    }

    fun setSleepTimerFadeOut(value: Boolean) {
        sleepTimerFadeOut.value = value
        prefs.edit().putBoolean(KEY_SLEEP_TIMER_FADE_OUT, value).apply()
    }

    fun setAutomixPerformanceMode(value: AutomixPerformanceMode) {
        automixPerformanceMode.value = value
        prefs.edit().putString(KEY_AUTOMIX_PERFORMANCE_MODE, value.name).apply()
    }

    fun setSkipSilence(value: Boolean) {
        skipSilence.value = value
        prefs.edit().putBoolean(KEY_SKIP_SILENCE, value).apply()
    }

    fun setDolbyAtmos(value: Boolean) {
        dolbyAtmos.value = value
        prefs.edit().putBoolean(KEY_DOLBY_ATMOS, value).apply()
    }

    fun setDirectSourceStream(value: Boolean) {
        directSourceStream.value = value
        prefs.edit().putBoolean(KEY_DIRECT_SOURCE_STREAM, value).apply()
    }

    fun setYoutubePremiumAudio(value: Boolean) {
        youtubePremiumAudio.value = value
        prefs.edit().putBoolean(KEY_YOUTUBE_PREMIUM_AUDIO, value).apply()
        // Remembered URLs were picked under the old route; the next play asks again.
        StreamResolver.forgetResolved()
    }

    fun setYtmReportPlaybackHistory(value: Boolean) {
        ytmReportPlaybackHistory.value = value
        prefs.edit().putBoolean(KEY_YTM_REPORT_PLAYBACK_HISTORY, value).apply()
    }

    fun setYtmPersonalizeFeeds(value: Boolean) {
        ytmPersonalizeFeeds.value = value
        com.music.bitchord.data.innertube.Innertube.personalizeFeeds = value
        prefs.edit().putBoolean(KEY_YTM_PERSONALIZE_FEEDS, value).apply()
    }

    fun setYtmSyncOnLaunch(value: Boolean) {
        ytmSyncOnLaunch.value = value
        prefs.edit().putBoolean(KEY_YTM_SYNC_ON_LAUNCH, value).apply()
    }

    fun setSpatialAudio(value: Boolean) {
        spatialAudio.value = value
        prefs.edit().putBoolean(KEY_SPATIAL_AUDIO, value).apply()
    }

    fun setEqualizerEnabled(value: Boolean) {
        equalizerEnabled.value = value
        prefs.edit().putBoolean(KEY_EQ_ENABLED, value).apply()
    }

    fun updateParametricEq(transform: (ParametricEqSettings) -> ParametricEqSettings) {
        val next = transform(parametricEqSettings.value)
        parametricEqSettings.value = next
        prefs.edit().putString(
            KEY_PARAMETRIC_EQ_SETTINGS,
            parametricJson.encodeToString(ParametricEqSettings.serializer(), next),
        ).apply()
    }

    fun setParametricEqEnabled(value: Boolean) {
        updateParametricEq { it.copy(enabled = value) }
    }

    fun setMonoAudio(value: Boolean) {
        monoAudio.value = value
        prefs.edit().putBoolean(KEY_MONO_AUDIO, value).apply()
    }

    fun setPlaybackPreservePitch(value: Boolean) {
        playbackPreservePitch.value = value
        prefs.edit().putBoolean(KEY_PLAYBACK_PRESERVE_PITCH, value).apply()
    }

    fun setPlaybackPitchSemitones(value: Float) {
        val clamped = value.coerceIn(-12f, 12f)
        playbackPitchSemitones.value = clamped
        prefs.edit().putFloat(KEY_PLAYBACK_PITCH_SEMITONES, clamped).apply()
    }

    fun updateVolumeCurve(transform: (VolumeCurveSettings) -> VolumeCurveSettings) {
        val next = transform(volumeCurve.value).let {
            it.copy(
                exponent = it.exponent.coerceIn(1f, 4f),
                limit = it.limit.coerceIn(0.2f, 1f),
            )
        }
        volumeCurve.value = next
        prefs.edit()
            .putBoolean(KEY_VOLUME_CURVE_ENABLED, next.enabled)
            .putFloat(KEY_VOLUME_CURVE_EXPONENT, next.exponent)
            .putFloat(KEY_VOLUME_CURVE_LIMIT, next.limit)
            .apply()
    }

    fun updateEightD(transform: (EightDAudioSettings) -> EightDAudioSettings) {
        val next = transform(eightDAudio.value).normalized()
        eightDAudio.value = next
        prefs.edit().putString(
            KEY_EIGHT_D_SETTINGS,
            parametricJson.encodeToString(EightDAudioSettings.serializer(), next),
        ).apply()
    }

    fun updateReverb(transform: (ReverbSettings) -> ReverbSettings) {
        val next = transform(reverbSettings.value)
        reverbSettings.value = next
        prefs.edit().putString(
            KEY_REVERB_SETTINGS,
            parametricJson.encodeToString(ReverbSettings.serializer(), next),
        ).apply()
    }

    fun updateStage(transform: (StageSettings) -> StageSettings) {
        val next = transform(stageSettings.value)
        stageSettings.value = next
        prefs.edit().putString(
            KEY_STAGE_SETTINGS,
            parametricJson.encodeToString(StageSettings.serializer(), next),
        ).apply()
    }

    fun updateLoudnessFx(transform: (LoudnessFxSettings) -> LoudnessFxSettings) {
        val next = transform(loudnessFx.value).let {
            it.copy(
                boostDb = it.boostDb.coerceIn(0f, 12f),
                compression = it.compression.coerceIn(0f, 1f),
            )
        }
        loudnessFx.value = next
        prefs.edit().putString(
            KEY_LOUDNESS_FX_SETTINGS,
            parametricJson.encodeToString(LoudnessFxSettings.serializer(), next),
        ).apply()
    }

    fun saveParametricEqPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = parametricEqSettings.value
        val id = "user_${System.currentTimeMillis()}"
        val preset = ParametricEqPreset(
            id = id,
            name = trimmed,
            nodes = current.nodes,
            preamp = current.preamp,
        )
        val nextPresets = parametricEqPresets.value + preset
        parametricEqPresets.value = nextPresets
        prefs.edit().putString(
            KEY_PARAMETRIC_EQ_PRESETS,
            parametricJson.encodeToString(ListSerializer(ParametricEqPreset.serializer()), nextPresets),
        ).apply()
        updateParametricEq { it.copy(presetId = id) }
    }

    fun renameParametricEqPreset(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val nextPresets = parametricEqPresets.value.map {
            if (it.id == id) it.copy(name = trimmed) else it
        }
        parametricEqPresets.value = nextPresets
        prefs.edit().putString(
            KEY_PARAMETRIC_EQ_PRESETS,
            parametricJson.encodeToString(ListSerializer(ParametricEqPreset.serializer()), nextPresets),
        ).apply()
    }

    fun deleteParametricEqPreset(id: String) {
        val nextPresets = parametricEqPresets.value.filterNot { it.id == id }
        parametricEqPresets.value = nextPresets
        prefs.edit().putString(
            KEY_PARAMETRIC_EQ_PRESETS,
            parametricJson.encodeToString(ListSerializer(ParametricEqPreset.serializer()), nextPresets),
        ).apply()
        if (parametricEqSettings.value.presetId == id) {
            updateParametricEq { it.copy(presetId = null) }
        }
    }

    fun parametricAutoHeadroomDb(nodes: List<ParametricEQBand>): Double {
        val response = parametricHeadroomCurve.response(nodes)
        var needed = 0.0
        for (i in response.indices) {
            needed = max(needed, response[i] - parametricBoostRoom[i])
        }
        return -needed
    }

    fun setEqualizerMode(value: EqualizerMode) {
        equalizerMode.value = value
        prefs.edit().putString(KEY_EQ_MODE, value.name).apply()
    }

    fun setEqualizerTone(x: Int, y: Int) {
        val steps = EqLayout.TONE_STEPS
        val clampedX = x.coerceIn(-steps, steps)
        val clampedY = y.coerceIn(-steps, steps)
        equalizerToneX.value = clampedX
        equalizerToneY.value = clampedY
        prefs.edit().putInt(KEY_EQ_TONE_X, clampedX).putInt(KEY_EQ_TONE_Y, clampedY).apply()
    }

    fun setEqualizerFocused(value: Boolean) {
        equalizerFocused.value = value
        prefs.edit().putBoolean(KEY_EQ_FOCUSED, value).apply()
    }

    fun setEqualizerBalance(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        equalizerBalance.value = clamped
        prefs.edit().putFloat(KEY_EQ_BALANCE, clamped).apply()
    }

    /**
     * Writes the manual tab's seven gains, and renames the preset row to suit.
     *
     * Stored as text rather than seven keys of their own so that a backup
     * carries them: [exportPrefs] copies the preference file as it stands, and
     * one string is one thing to keep in step rather than seven.
     */
    fun setEqualizerBands(values: List<Float>) {
        val clamped = List(EqLayout.MANUAL_COUNT) {
            values.getOrElse(it) { 0f }.coerceIn(-EqLayout.MANUAL_RANGE_DB, EqLayout.MANUAL_RANGE_DB)
        }
        equalizerBands.value = clamped
        equalizerPreset.value = EqualizerPreset.matching(clamped)
        prefs.edit().putString(KEY_EQ_BANDS, clamped.joinToString(",")).apply()
    }

    /** Applies a preset's curve. [EqualizerPreset.CUSTOM] carries none, so it does nothing. */
    fun setEqualizerPreset(preset: EqualizerPreset) {
        if (preset == EqualizerPreset.CUSTOM) return
        setEqualizerBands(preset.bands)
    }

    private fun readEqualizerBands(): List<Float> {
        val stored = prefs.getString(KEY_EQ_BANDS, null)
            ?.split(",")
            ?.mapNotNull { it.trim().toFloatOrNull() }
            .orEmpty()
        // Padded rather than rejected: a backup written by a build with a
        // different number of bands should restore the ones it does have.
        return List(EqLayout.MANUAL_COUNT) {
            stored.getOrElse(it) { 0f }.coerceIn(-EqLayout.MANUAL_RANGE_DB, EqLayout.MANUAL_RANGE_DB)
        }
    }

    fun setPlaybackSpeed(value: Float) {
        playbackSpeed.value = value
        prefs.edit().putFloat(KEY_SPEED, value).apply()
    }

    fun setShowNerdStats(value: Boolean) {
        showNerdStats.value = value
        prefs.edit().putBoolean(KEY_NERD_STATS, value).apply()
    }

    fun setShowBestPart(value: Boolean) {
        showBestPart.value = value
        prefs.edit().putBoolean(KEY_BEST_PART, value).apply()
    }

    fun setShowListenTogetherButton(value: Boolean) {
        showListenTogetherButton.value = value
        prefs.edit().putBoolean(KEY_LISTEN_TOGETHER_BUTTON, value).apply()
    }

    fun setThemeMode(value: ThemeMode) {
        themeMode.value = value
        prefs.edit().putString(KEY_THEME, value.name).apply()
    }

    fun setAppFont(value: AppFont) {
        appFont.value = value
        prefs.edit().putString(KEY_APP_FONT, value.name).apply()
    }

    fun setAccentColor(value: AccentColor) {
        accentColor.value = value
        prefs.edit().putString(KEY_ACCENT_COLOR, value.name).apply()
    }

    fun markFeatureSeen(featureKey: String) {
        if (featureKey in seenNewFeatures.value) return
        val updated = seenNewFeatures.value + featureKey
        seenNewFeatures.value = updated
        prefs.edit().putStringSet(KEY_SEEN_NEW_FEATURES, updated).apply()
    }

    fun isFeatureNew(featureKey: String): Boolean = featureKey !in seenNewFeatures.value

    fun setReduceAnimation(value: Boolean) {
        reduceAnimation.value = value
        if (value) highPerformanceMode.value = false
        val editor = prefs.edit().putBoolean(KEY_REDUCE_ANIMATION, value)
        if (value) editor.putBoolean(KEY_HIGH_PERFORMANCE_MODE, false)
        editor.apply()
    }

    fun setCoverSlideAnimation(value: Boolean) {
        coverSlideAnimation.value = value
        prefs.edit().putBoolean(KEY_COVER_SLIDE_ANIMATION, value).apply()
    }

    fun setCoverFluidAnimation(value: Boolean) {
        coverFluidAnimation.value = value
        prefs.edit().putBoolean(KEY_COVER_FLUID_ANIMATION, value).apply()
    }

    fun setCoverMixOnlyEffects(value: Boolean) {
        coverMixOnlyEffects.value = value
        prefs.edit().putBoolean(KEY_COVER_MIX_ONLY_EFFECTS, value).apply()
    }

    fun setCoverTransitionDurationMs(value: Int) {
        val clamped = value.coerceIn(500, 3000)
        coverTransitionDurationMs.value = clamped
        prefs.edit().putInt(KEY_COVER_TRANSITION_DURATION_MS, clamped).apply()
    }

    fun setOnboardingComplete() {
        onboardingComplete.value = true
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, true).apply()
    }

    fun setOnboardingArtists(artists: List<OnboardingArtist>) {
        val unique = artists.distinctBy { it.browseId }
        onboardingArtists.value = unique
        val array = JSONArray().apply {
            unique.forEach { artist ->
                put(org.json.JSONObject().apply {
                    put("id", artist.browseId)
                    put("name", artist.name)
                    put("thumbnail", artist.thumbnailUrl.orEmpty())
                })
            }
        }
        prefs.edit().putString(KEY_ONBOARDING_ARTISTS, array.toString()).apply()
    }

    fun setDiwaliGreetingShown() {
        diwaliGreetingShown.value = true
        prefs.edit().putBoolean(KEY_DIWALI_GREETING_SHOWN, true).apply()
    }

    fun setStopOnTaskRemoved(value: Boolean) {
        stopOnTaskRemoved.value = value
        prefs.edit().putBoolean(KEY_STOP_ON_TASK_REMOVED, value).apply()
    }

    fun setPlayAlongsideOtherApps(value: Boolean) {
        playAlongsideOtherApps.value = value
        prefs.edit().putBoolean(KEY_PLAY_ALONGSIDE_OTHER_APPS, value).apply()
    }

    fun setResumeOnBluetoothConnect(value: Boolean) {
        resumeOnBluetoothConnect.value = value
        prefs.edit().putBoolean(KEY_RESUME_ON_BLUETOOTH_CONNECT, value).apply()
    }

    fun setPauseOnMediaMute(value: Boolean) {
        pauseOnMediaMute.value = value
        prefs.edit().putBoolean(KEY_PAUSE_ON_MEDIA_MUTE, value).apply()
    }

    fun setSaveLastPlayerState(value: Boolean) {
        saveLastPlayerState.value = value
        prefs.edit().putBoolean(KEY_SAVE_LAST_PLAYER_STATE, value).apply()
    }

    fun setKeepShuffleEnabled(value: Boolean) {
        keepShuffleEnabled.value = value
        prefs.edit().putBoolean(KEY_KEEP_SHUFFLE_ENABLED, value).apply()
    }

    fun setHideVolumeBar(value: Boolean) {
        hideVolumeBar.value = value
        prefs.edit().putBoolean(KEY_HIDE_VOLUME_BAR, value).apply()
    }

    fun setHideStatusBarInPlayer(value: Boolean) {
        hideStatusBarInPlayer.value = value
        prefs.edit().putBoolean(KEY_HIDE_STATUS_BAR_IN_PLAYER, value).apply()
    }

    fun setHideSongStatus(value: Boolean) {
        hideSongStatus.value = value
        prefs.edit().putBoolean(KEY_HIDE_SONG_STATUS, value).apply()
    }

    fun setHideLyricsPreview(value: Boolean) {
        hideLyricsPreview.value = value
        prefs.edit().putBoolean(KEY_HIDE_LYRICS_PREVIEW, value).apply()
    }

    fun setMelodicLyricsCardStyle(style: MelodicLyricsCardStyle) {
        melodicLyricsCardStyle.value = style
        prefs.edit().putString(KEY_MELODIC_LYRICS_CARD_STYLE, style.name).apply()
    }

    fun setLyricsCardLogo(value: Boolean) {
        lyricsCardLogo.value = value
        prefs.edit().putBoolean(KEY_LYRICS_CARD_LOGO, value).apply()
    }

    fun setShowQueueHistory(value: Boolean) {
        showQueueHistory.value = value
        prefs.edit().putBoolean(KEY_SHOW_QUEUE_HISTORY, value).apply()
    }

    fun setSwipeToPlayNext(value: Boolean) {
        swipeToPlayNext.value = value
        prefs.edit().putBoolean(KEY_SWIPE_TO_PLAY_NEXT, value).apply()
    }

    fun setSwipeRightAction(action: SwipeAction) {
        swipeRightAction.value = action
        prefs.edit().putString(KEY_SWIPE_RIGHT_ACTION, action.name).apply()
    }

    fun setSwipeLeftAction(action: SwipeAction) {
        swipeLeftAction.value = action
        val playNext = action == SwipeAction.PLAY_NEXT
        swipeToPlayNext.value = playNext
        prefs.edit()
            .putString(KEY_SWIPE_LEFT_ACTION, action.name)
            .putBoolean(KEY_SWIPE_TO_PLAY_NEXT, playNext)
            .apply()
    }

    fun setPlayerSwipeDownAnywhereToDismiss(value: Boolean) {
        playerSwipeDownAnywhereToDismiss.value = value
        prefs.edit().putBoolean(KEY_PLAYER_SWIPE_DOWN_ANYWHERE, value).apply()
    }

    fun setPlayerDragToOpen(value: Boolean) {
        playerDragToOpen.value = value
        prefs.edit().putBoolean(KEY_PLAYER_DRAG_TO_OPEN, value).apply()
    }

    fun setDontRepeatSuggestions(value: Boolean) {
        dontRepeatSuggestions.value = value
        prefs.edit().putBoolean(KEY_DONT_REPEAT_SUGGESTIONS, value).apply()
    }

    fun setPreferMusicOnly(value: Boolean) {
        preferMusicOnly.value = value
        prefs.edit().putBoolean(KEY_PREFER_MUSIC_ONLY, value).apply()
    }

    fun setSkipUnplayableTracks(value: Boolean) {
        skipUnplayableTracks.value = value
        prefs.edit().putBoolean(KEY_SKIP_UNPLAYABLE_TRACKS, value).apply()
    }

    fun setHideRecents(value: Boolean) {
        hideRecents.value = value
        prefs.edit().putBoolean(KEY_HIDE_RECENTS, value).apply()
    }

    fun setHideHomeVideos(value: Boolean) {
        hideHomeVideos.value = value
        prefs.edit().putBoolean(KEY_HIDE_HOME_VIDEOS, value).apply()
    }

    fun setHideTopPicks(value: Boolean) {
        hideTopPicks.value = value
        prefs.edit().putBoolean(KEY_HIDE_TOP_PICKS, value).apply()
    }

    fun setHideHomeMoods(value: Boolean) {
        hideHomeMoods.value = value
        prefs.edit().putBoolean(KEY_HIDE_HOME_MOODS, value).apply()
    }

    fun setHideHomeEditorial(value: Boolean) {
        hideHomeEditorial.value = value
        homeEditorialEnabled.value = !value
        prefs.edit().putBoolean(KEY_HIDE_HOME_EDITORIAL, value).apply()
    }

    fun setHomeEditorialEnabled(enabled: Boolean) {
        setHideHomeEditorial(!enabled)
    }

    fun setAppleMusicLibraryLayout(enabled: Boolean) {
        appleMusicLibraryLayout.value = enabled
        prefs.edit().putBoolean(KEY_APPLE_MUSIC_LIBRARY_LAYOUT, enabled).apply()
    }

    fun setSquareVideoThumbnails(value: Boolean) {
        squareVideoThumbnails.value = value
        VideoThumbnails.square = value
        prefs.edit().putBoolean(KEY_SQUARE_VIDEO_THUMBNAILS, value).apply()
    }

    fun setAutoUpdateCheck(value: Boolean) {
        autoUpdateCheck.value = value
        prefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, value).apply()
    }

    fun setSmartVersionAlignment(value: Boolean) {
        smartVersionAlignment.value = value
        prefs.edit().putBoolean(KEY_SMART_VERSION_ALIGNMENT, value).apply()
    }

    private fun parseVisualTheme(raw: String?): AppVisualTheme = when (raw?.trim()?.uppercase()) {
        AppVisualTheme.LIQUID_GLASS.name -> AppVisualTheme.LIQUID_GLASS
        AppVisualTheme.MELODIC_DARK.name -> AppVisualTheme.MELODIC_DARK
        // Legacy EDITORIAL / EDITORIAL_MINIMAL values fall back cleanly to MELODIC_DARK
        else -> AppVisualTheme.MELODIC_DARK
    }

    private fun syncVisualThemeFlags(theme: AppVisualTheme) {
        val glass = theme == AppVisualTheme.LIQUID_GLASS
        liquidGlass.value = glass
        reduceDynamicBlur.value = !glass
        disableBlendEffects.value = false
        glassPerformance.value = false
    }

    fun setVisualTheme(theme: AppVisualTheme) {
        visualTheme.value = theme
        syncVisualThemeFlags(theme)
        prefs.edit()
            .putString(KEY_VISUAL_THEME, theme.name)
            .putBoolean(KEY_LIQUID_GLASS, theme == AppVisualTheme.LIQUID_GLASS)
            .apply()
    }

    fun setLiquidGlass(value: Boolean) {
        setVisualTheme(if (value) AppVisualTheme.LIQUID_GLASS else AppVisualTheme.MELODIC_DARK)
    }

    fun setLiquidGlassClarity(clarity: LiquidGlassClarity) {
        liquidGlassClarity.value = clarity
        prefs.edit().putString(KEY_LIQUID_GLASS_CLARITY, clarity.name).apply()
    }

    fun setBlurEnabled(value: Boolean) {
        blurEnabled.value = value
        prefs.edit().putBoolean(KEY_BLUR_ENABLED, value).apply()
    }

    fun setProgressiveBlur(value: Boolean) {
        progressiveBlur.value = value
        prefs.edit().putBoolean(KEY_PROGRESSIVE_BLUR, value).apply()
    }

    fun setBlurQuality(value: BlurQuality) {
        blurQuality.value = value
        prefs.edit().putString(KEY_BLUR_QUALITY, value.name).apply()
    }

    fun setBlurStrengthPx(value: Float) {
        val clamped = value.coerceIn(10f, 50f)
        blurStrengthPx.value = clamped
        prefs.edit().putFloat(KEY_BLUR_STRENGTH_PX, clamped).apply()
    }

    fun setElementBlur(value: Boolean) {
        elementBlur.value = value
        prefs.edit().putBoolean(KEY_ELEMENT_BLUR, value).apply()
    }

    fun setHighPerformanceMode(value: Boolean) {
        highPerformanceMode.value = value
        if (value) {
            reduceAnimation.value = false
        }
        val editor = prefs.edit().putBoolean(KEY_HIGH_PERFORMANCE_MODE, value)
        if (value) {
            editor.putBoolean(KEY_REDUCE_ANIMATION, false)
        }
        editor.apply()
    }

    fun setPerformanceRefreshRate(value: Int) {
        val normalized = normalizePerformanceRefreshRate(value)
        performanceRefreshRate.value = normalized
        prefs.edit().putInt(KEY_PERFORMANCE_REFRESH_RATE, normalized).apply()
    }

    fun setLyricsBlur(value: Boolean) {
        lyricsBlur.value = value
        prefs.edit().putBoolean(KEY_LYRICS_BLUR, value).apply()
    }

    fun setLyricsOffsetMs(value: Int) {
        val normalized = value.coerceIn(MIN_LYRICS_OFFSET_MS, MAX_LYRICS_OFFSET_MS)
        if (lyricsOffsetMs.value == normalized) return
        lyricsOffsetMs.value = normalized
        prefs.edit().putInt(KEY_LYRICS_OFFSET_MS, normalized).apply()
    }

    /** Blank restores "follow the app language"; see [translationLanguage]. */
    fun setTranslationLanguage(value: String) {
        translationLanguage.value = value
        prefs.edit().putString(KEY_TRANSLATION_LANGUAGE, value).apply()
    }

    fun setSyncedLyrics(value: Boolean) {
        syncedLyrics.value = value
        prefs.edit().putBoolean(KEY_SYNCED_LYRICS, value).apply()
    }

    fun setLyricsSources(value: Set<LyricsSource>) {
        lyricsSources.value = value
        prefs.edit()
            .putString(KEY_LYRICS_SOURCES, value.joinToString(",") { it.name })
            // Everything that was on the list this choice was made from, so a
            // later build can tell a source the user turned off from one they
            // have never been shown. See [readLyricsSources].
            .putString(KEY_LYRICS_SOURCES_SEEN, LyricsSource.offered.joinToString(",") { it.name })
            .apply()
    }

    /**
     * Stored as a joined list of names rather than a string set: a name that
     * no longer exists — a source dropped in a later build — has to fall out
     * quietly, and the default when nothing has been saved is "all of them",
     * which a missing key and an empty set would otherwise be unable to tell
     * apart.
     *
     * A source *added* by an upgrade is enabled rather than left out. Absence
     * from a saved list is a decision only about the sources that list was
     * chosen from; a new one was never on it, so its absence says nothing, and
     * treating it as "off" would ship a source nobody could discover without
     * first going and looking for it. [KEY_LYRICS_SOURCES_SEEN] is what makes
     * the two cases distinguishable — before it existed, [LEGACY_SOURCES]
     * stands in as the list of everything there was to have an opinion about.
     */
    private fun readLyricsSources(): Set<LyricsSource> {
        val stored = prefs.getString(KEY_LYRICS_SOURCES, null)
            ?: return LyricsSource.offered.toSet()
        val chosen = stored.split(",").toSources()
        val seen = prefs.getString(KEY_LYRICS_SOURCES_SEEN, null)
            ?.split(",")?.toSources()
            ?: LEGACY_SOURCES
        return (chosen + LyricsSource.entries.filter { it !in seen }).filterNot { it.hidden }.toSet()
    }

    private fun List<String>.toSources(): Set<LyricsSource> =
        mapNotNull { name -> LyricsSource.entries.firstOrNull { it.name == name } }.toSet()

    /**
     * The sources that existed before [KEY_LYRICS_SOURCES_SEEN] was written.
     * Fixed forever: it describes what an old build could have saved, so it
     * does not grow when [LyricsSource] does.
     */
    private val LEGACY_SOURCES = setOf(
        LyricsSource.LYRICS_PLUS,
        LyricsSource.BETTER_LYRICS,
        LyricsSource.SIMP_MUSIC,
        LyricsSource.KUGOU,
        LyricsSource.LRCLIB,
        LyricsSource.GENIUS,
    )

    fun setLyricsSourceOrder(value: List<LyricsSource>) {
        lyricsSourceOrder.value = value
        prefs.edit().putString(KEY_LYRICS_SOURCE_ORDER, value.joinToString(",") { it.name }).apply()
    }

    /**
     * A named source dropped from the stored order — an upgrade removed or
     * hid it since it was saved — falls out on read; one added since slots in
     * after its declared neighbour (see [LyricsSource.ordered]), so a fresh
     * install and an upgraded one agree on where a new source lands until the
     * user says otherwise.
     */
    private fun readLyricsSourceOrder(): List<LyricsSource> {
        val stored = prefs.getString(KEY_LYRICS_SOURCE_ORDER, null)
            ?: return LyricsSource.offered
        val saved = stored.split(",")
            .mapNotNull { name -> LyricsSource.entries.firstOrNull { it.name == name } }
        return LyricsSource.ordered(saved)
    }

    fun setPrioritizeSyllableSync(value: Boolean) {
        prioritizeSyllableSync.value = value
        prefs.edit().putBoolean(KEY_PRIORITIZE_SYLLABLE_SYNC, value).apply()
    }

    fun setLyricsFont(value: LyricsFont) {
        lyricsFont.value = value
        prefs.edit().putString(KEY_LYRICS_FONT, value.name).apply()
    }

    fun setLyricsAnimationStyle(value: LyricsAnimationStyle) {
        lyricsAnimationStyle.value = value
        prefs.edit().putString(KEY_LYRICS_ANIMATION_STYLE, value.name).apply()
    }

    fun setRomanizationAsPrimary(value: Boolean) {
        romanizationAsPrimary.value = value
        prefs.edit().putBoolean(KEY_ROMANIZATION_AS_PRIMARY, value).apply()
    }

    fun setLyricsInNotification(value: Boolean) {
        lyricsInNotification.value = value
        prefs.edit().putBoolean(KEY_LYRICS_IN_NOTIFICATION, value).apply()
    }

    fun setFloatingLyrics(value: Boolean) {
        floatingLyrics.value = value
        prefs.edit().putBoolean(KEY_FLOATING_LYRICS, value).apply()
    }

    /**
     * Puts the source list, its order and [prioritizeSyllableSync] back the
     * way a fresh install finds them. [syncedLyrics] itself is left alone —
     * this is "start over on *which* lyrics", not "turn lyrics off".
     */
    fun resetLyricsSourceSettings() {
        setLyricsSources(LyricsSource.offered.toSet())
        setLyricsSourceOrder(LyricsSource.offered)
        setPrioritizeSyllableSync(false)
    }

    fun setAnimatedCanvas(value: Boolean) {
        animatedCanvas.value = value
        prefs.edit().putBoolean(KEY_ANIMATED_CANVAS, value).apply()
    }

    fun setCanvasOverCellular(value: Boolean) {
        canvasOverCellular.value = value
        prefs.edit().putBoolean(KEY_CANVAS_OVER_CELLULAR, value).apply()
    }

    fun setOfflineMode(value: Boolean) {
        offlineMode.value = value
        com.music.bitchord.data.Http.offlineMode = value
        prefs.edit().putBoolean(KEY_OFFLINE_MODE, value).apply()
    }

    fun setDataSaver(value: Boolean) {
        dataSaver.value = value
        prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()
    }

    fun setProxyConfig(
        enabled: Boolean,
        type: String,
        host: String,
        port: Int,
    ) {
        val normalizedType = if (type == "SOCKS") "SOCKS" else "HTTP"
        val normalizedHost = host.trim()
        val normalizedPort = port.coerceIn(1, 65535)
        proxyEnabled.value = enabled
        proxyType.value = normalizedType
        proxyHost.value = normalizedHost
        proxyPort.value = normalizedPort
        publishProxyToHttp()
        prefs.edit()
            .putBoolean(KEY_PROXY_ENABLED, enabled)
            .putString(KEY_PROXY_TYPE, normalizedType)
            .putString(KEY_PROXY_HOST, normalizedHost)
            .putInt(KEY_PROXY_PORT, normalizedPort)
            .apply()
    }

    private fun publishProxyToHttp() {
        val host = proxyHost.value.trim()
        val port = proxyPort.value
        com.music.bitchord.data.Http.proxyConfig = if (proxyEnabled.value && host.isNotBlank() && port in 1..65535) {
            val javaType = if (proxyType.value == "SOCKS") {
                java.net.Proxy.Type.SOCKS
            } else {
                java.net.Proxy.Type.HTTP
            }
            com.music.bitchord.data.Http.ProxyConfig(javaType, host, port)
        } else {
            null
        }
    }

    fun setDisableSpotifyCanvas(value: Boolean) {
        disableSpotifyCanvas.value = value
        val currentEnabled = enabledCanvasProviders.value
        val updatedEnabled = if (value) currentEnabled - CanvasProvider.SPOTIFY else currentEnabled + CanvasProvider.SPOTIFY
        if (updatedEnabled != currentEnabled) {
            enabledCanvasProviders.value = updatedEnabled
            prefs.edit().putString(KEY_ENABLED_CANVAS_PROVIDERS, updatedEnabled.joinToString(",") { it.name }).apply()
        }
        updateEffectiveSpotifyCanvasSettings()
        com.music.bitchord.data.canvas.CanvasRepository.clearCache()
        canvasProvidersVersion.value++
        prefs.edit().putBoolean(KEY_DISABLE_SPOTIFY_CANVAS, value).apply()
    }

    fun setSpotifyCanvasAutoHide(value: Boolean) {
        spotifyCanvasAutoHide.value = value
        updateEffectiveSpotifyCanvasSettings()
        prefs.edit().putBoolean(KEY_SPOTIFY_CANVAS_AUTO_HIDE, value).apply()
    }

    fun setPrioritizeSpotifyCanvas(value: Boolean) {
        prioritizeSpotifyCanvas.value = value
        val currentOrder = canvasProviderOrder.value
        val updatedOrder = if (value) {
            listOf(CanvasProvider.SPOTIFY) + currentOrder.filter { it != CanvasProvider.SPOTIFY }
        } else {
            currentOrder.filter { it != CanvasProvider.SPOTIFY } + CanvasProvider.SPOTIFY
        }
        canvasProviderOrder.value = updatedOrder
        com.music.bitchord.data.canvas.CanvasRepository.clearCache()
        canvasProvidersVersion.value++
        prefs.edit().putString(KEY_CANVAS_PROVIDER_ORDER, updatedOrder.joinToString(",") { it.name }).apply()
        updateEffectiveSpotifyCanvasSettings()
        prefs.edit().putBoolean(KEY_PRIORITIZE_SPOTIFY_CANVAS, value).apply()
    }

    fun setCanvasProviderOrder(value: List<CanvasProvider>) {
        val normalized = CanvasProvider.ordered(value)
        canvasProviderOrder.value = normalized
        val spotifyFirst = normalized.firstOrNull() == CanvasProvider.SPOTIFY
        prioritizeSpotifyCanvas.value = spotifyFirst
        updateEffectiveSpotifyCanvasSettings()
        com.music.bitchord.data.canvas.CanvasRepository.clearCache()
        canvasProvidersVersion.value++
        prefs.edit()
            .putString(KEY_CANVAS_PROVIDER_ORDER, normalized.joinToString(",") { it.name })
            .putBoolean(KEY_PRIORITIZE_SPOTIFY_CANVAS, spotifyFirst)
            .apply()
    }

    fun setEnabledCanvasProviders(value: Set<CanvasProvider>) {
        enabledCanvasProviders.value = value
        val spotifyDisabled = CanvasProvider.SPOTIFY !in value
        disableSpotifyCanvas.value = spotifyDisabled
        updateEffectiveSpotifyCanvasSettings()
        com.music.bitchord.data.canvas.CanvasRepository.clearCache()
        canvasProvidersVersion.value++
        prefs.edit()
            .putString(KEY_ENABLED_CANVAS_PROVIDERS, value.joinToString(",") { it.name })
            .putBoolean(KEY_DISABLE_SPOTIFY_CANVAS, spotifyDisabled)
            .apply()
    }

    fun resetCanvasProviderSettings() {
        val active = CanvasProvider.entries.filter { it != CanvasProvider.TIDAL }
        setCanvasProviderOrder(active)
        setEnabledCanvasProviders(active.toSet())
    }

    private fun readCanvasProviderOrder(): List<CanvasProvider> {
        val stored = prefs.getString(KEY_CANVAS_PROVIDER_ORDER, null)
        if (stored == null) {
            return if (prioritizeSpotifyCanvas.value) {
                listOf(CanvasProvider.SPOTIFY, CanvasProvider.APPLE, CanvasProvider.COMMUNITY)
            } else {
                CanvasProvider.entries.filter { it != CanvasProvider.TIDAL }
            }
        }
        val saved = stored.split(",")
            .mapNotNull { name -> CanvasProvider.entries.firstOrNull { it.name == name } }
        return CanvasProvider.ordered(saved)
    }

    private fun readEnabledCanvasProviders(): Set<CanvasProvider> {
        val stored = prefs.getString(KEY_ENABLED_CANVAS_PROVIDERS, null)
        if (stored == null) {
            val base = CanvasProvider.entries.toSet() - CanvasProvider.TIDAL
            return if (disableSpotifyCanvas.value) {
                base - CanvasProvider.SPOTIFY
            } else {
                base
            }
        }
        if (stored.isBlank()) return emptySet()
        return stored.split(",")
            .mapNotNull { name -> CanvasProvider.entries.firstOrNull { it.name == name } }
            .toSet() - CanvasProvider.TIDAL
    }

    fun setSharperAnimatedCovers(value: Boolean) {
        sharperAnimatedCovers.value = value
        prefs.edit().putBoolean(KEY_SHARPER_ANIMATED_COVERS, value).apply()
    }

    fun setKeepAnimatedCovers(value: Boolean) {
        keepAnimatedCovers.value = value
        prefs.edit().putBoolean(KEY_KEEP_ANIMATED_COVERS, value).apply()
    }

    fun setSignatureApiEnabled(value: Boolean) {
        signatureApiEnabled.value = value
        prefs.edit().putBoolean(KEY_SIGNATURE_API_ENABLED, value).apply()
    }

    /** Normalizes (trim + strip trailing slash); blank forgets the provider. */
    fun setSignatureApiUrl(value: String) {
        val normalized = normalizeSignatureApiUrl(value)
        signatureApiUrl.value = normalized
        prefs.edit().putString(KEY_SIGNATURE_API_URL, normalized).apply()
    }

    fun setFullBleedArtwork(value: Boolean) {
        fullBleedArtwork.value = value
        prefs.edit().putBoolean(KEY_FULL_BLEED_ARTWORK, value).apply()
    }

    fun setFullBleedDetailArtwork(value: Boolean) {
        fullBleedDetailArtwork.value = value
        prefs.edit().putBoolean(KEY_FULL_BLEED_DETAIL_ARTWORK, value).apply()
    }

    fun setShowTotalDuration(value: Boolean) {
        showTotalDuration.value = value
        prefs.edit().putBoolean(KEY_SHOW_TOTAL_DURATION, value).apply()
    }

    fun setShowPlayerShuffleRepeatButtons(value: Boolean) {
        showPlayerShuffleRepeatButtons.value = value
        prefs.edit().putBoolean(KEY_SHOW_PLAYER_SHUFFLE_REPEAT_BUTTONS, value).apply()
    }

    fun setPlayerTheme(value: PlayerTheme) {
        playerTheme.value = value
        prefs.edit().putString(KEY_PLAYER_THEME, value.name).apply()
    }

    fun setLastPlayerScreen(value: LastPlayerScreen) {
        if (lastPlayerScreen.value == value) return
        lastPlayerScreen.value = value
        prefs.edit().putString(KEY_LAST_PLAYER_SCREEN, value.name).apply()
    }

    /**
     * Clamped to [DEFAULT_CACHE_LIMIT_BYTES]..[MAX_CACHE_LIMIT_BYTES] — the floor is the default, not zero.
     * Anything past [MAX_CACHE_LIMIT_BYTES] is [UNLIMITED_CACHE_LIMIT_BYTES].
     */
    fun setAudioCacheLimitBytes(value: Long) {
        val clamped = clampCacheLimit(value)
        audioCacheLimitBytes.value = clamped
        prefs.edit().putLong(KEY_CACHE_LIMIT, clamped).apply()
    }

    private fun clampCacheLimit(value: Long): Long =
        if (value > MAX_CACHE_LIMIT_BYTES) UNLIMITED_CACHE_LIMIT_BYTES
        else value.coerceAtLeast(DEFAULT_CACHE_LIMIT_BYTES)

    fun setShowCacheFolder(value: Boolean) {
        showCacheFolder.value = value
        prefs.edit().putBoolean(KEY_SHOW_CACHE_FOLDER, value).apply()
    }

    fun setLastfmEnabled(value: Boolean) {
        lastfmEnabled.value = value
        prefs.edit().putBoolean(KEY_LASTFM_ENABLED, value).apply()
    }

    fun setLastfmUsername(value: String) {
        lastfmUsername.value = value
        prefs.edit().putString(KEY_LASTFM_USERNAME, value).apply()
    }

    fun setLastfmSessionKey(value: String) {
        lastfmSessionKey.value = value
        putSecret(KEY_LASTFM_SESSION_KEY, value)
    }

    fun setLastfmApiKey(value: String) {
        lastfmApiKey.value = value
        putSecret(KEY_LASTFM_API_KEY, value)
    }

    fun setLastfmSecret(value: String) {
        lastfmSecret.value = value
        putSecret(KEY_LASTFM_SECRET, value)
    }

    fun setLastfmEndpoint(value: String) {
        lastfmEndpoint.value = value
        prefs.edit().putString(KEY_LASTFM_ENDPOINT, value).apply()
    }

    fun setSpotifySpdcToken(value: String) {
        spotifySpdcToken.value = value
        putSecret(KEY_SPOTIFY_SPDC_TOKEN, value)
        SpotifyToken.invalidate()
        if (value.isBlank()) {
            com.music.bitchord.data.spotify.SpotifyLibrary.clearCache()
        }
    }

    fun setLastfmScrobbleEnabled(value: Boolean) {
        lastfmScrobbleEnabled.value = value
        if (!value) lastfmNowPlaying.value = false
        prefs.edit()
            .putBoolean(KEY_LASTFM_SCROBBLE_ENABLED, value)
            .putBoolean(KEY_LASTFM_NOW_PLAYING, if (value) lastfmNowPlaying.value else false)
            .apply()
    }

    fun setLastfmNowPlaying(value: Boolean) {
        if (!lastfmScrobbleEnabled.value && value) return
        lastfmNowPlaying.value = value
        prefs.edit().putBoolean(KEY_LASTFM_NOW_PLAYING, value).apply()
    }

    fun setOutputPcmMode(value: OutputPcmMode) {
        outputPcmMode.value = value
        prefs.edit().putString(KEY_OUTPUT_PCM_MODE, value.name).apply()
    }

    fun setPreferUsbDac(value: Boolean) {
        preferUsbDac.value = value
        prefs.edit().putBoolean(KEY_PREFER_USB_DAC, value).apply()
    }

    fun setBitPerfectMode(value: BitPerfectMode) {
        bitPerfectMode.value = value
        prefs.edit().putString(KEY_BIT_PERFECT_MODE, value.name).apply()
    }

    fun setUsbAllowFixedVolume(value: Boolean) {
        usbAllowFixedVolume.value = value
        prefs.edit().putBoolean(KEY_USB_ALLOW_FIXED_VOLUME, value).apply()
    }

    fun setConvertForLimitedDac(value: Boolean) {
        convertForLimitedDac.value = value
        prefs.edit().putBoolean(KEY_CONVERT_FOR_LIMITED_DAC, value).apply()
    }

    fun setLoudnessOffOnSpeaker(value: Boolean) {
        loudnessOffOnSpeaker.value = value
        prefs.edit().putBoolean(KEY_LOUDNESS_OFF_ON_SPEAKER, value).apply()
    }

    fun setLoudnessNormalization(value: Boolean) {
        loudnessNormalization.value = value
        prefs.edit().putBoolean(KEY_LOUDNESS_NORMALIZATION, value).apply()
    }

    fun setExportDownloads(value: Boolean) {
        exportDownloads.value = value
        prefs.edit().putBoolean(KEY_EXPORT_DOWNLOADS, value).apply()
    }

    fun setSyncDownloadedPlaylists(value: Boolean) {
        syncDownloadedPlaylists.value = value
        prefs.edit().putBoolean(KEY_SYNC_DOWNLOADED_PLAYLISTS, value).apply()
    }

    fun setDownloadLikedSongs(value: Boolean) {
        downloadLikedSongs.value = value
        prefs.edit().putBoolean(KEY_DOWNLOAD_LIKED_SONGS, value).apply()
    }

    fun setLastfmPrimaryArtistOnly(value: Boolean) {
        lastfmPrimaryArtistOnly.value = value
        prefs.edit().putBoolean(KEY_LASTFM_PRIMARY_ARTIST_ONLY, value).apply()
    }

    fun setScrobbleMinDuration(value: Int) {
        scrobbleMinDuration.value = value
        prefs.edit().putInt(KEY_SCROBBLE_MIN_DURATION, value).apply()
    }

    fun setScrobbleDelayPercent(value: Float) {
        scrobbleDelayPercent.value = value
        prefs.edit().putFloat(KEY_SCROBBLE_DELAY_PERCENT, value).apply()
    }

    fun setScrobbleDelaySeconds(value: Int) {
        scrobbleDelaySeconds.value = value
        prefs.edit().putInt(KEY_SCROBBLE_DELAY_SECONDS, value).apply()
    }

    fun setListenBrainzEnabled(value: Boolean) {
        listenBrainzEnabled.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_ENABLED, value).apply()
    }

    fun setListenBrainzToken(value: String) {
        listenBrainzToken.value = value
        putSecret(KEY_LISTENBRAINZ_TOKEN, value)
    }

    fun setListenBrainzUsername(value: String) {
        listenBrainzUsername.value = value
        prefs.edit().putString(KEY_LISTENBRAINZ_USERNAME, value).apply()
    }

    fun setListenBrainzNowPlaying(value: Boolean) {
        listenBrainzNowPlaying.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_NOW_PLAYING, value).apply()
    }

    fun setListenBrainzSendLikes(value: Boolean) {
        listenBrainzSendLikes.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_SEND_LIKES, value).apply()
    }

    fun setListenBrainzPrimaryArtistOnly(value: Boolean) {
        listenBrainzPrimaryArtistOnly.value = value
        prefs.edit().putBoolean(KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY, value).apply()
    }

    /** Writes through to the encrypted store; pass "" to disconnect. */
    fun setDiscordToken(value: String) {
        discordToken.value = value
        authStore.discordToken = value.ifEmpty { null }
    }

    fun setDiscordAccount(username: String, name: String, avatar: String?) {
        discordUsername.value = username
        discordName.value = name
        discordAvatar.value = avatar.orEmpty()
        prefs.edit()
            .putString(KEY_DISCORD_USERNAME, username)
            .putString(KEY_DISCORD_NAME, name)
            .putString(KEY_DISCORD_AVATAR, avatar.orEmpty())
            .apply()
    }

    fun setDiscordRpcEnabled(value: Boolean) {
        discordRpcEnabled.value = value
        prefs.edit().putBoolean(KEY_DISCORD_RPC_ENABLED, value).apply()
    }

    fun setDiscordUseDetails(value: Boolean) {
        discordUseDetails.value = value
        prefs.edit().putBoolean(KEY_DISCORD_USE_DETAILS, value).apply()
    }

    fun setDiscordShowAudioQuality(value: Boolean) {
        discordShowAudioQuality.value = value
        prefs.edit().putBoolean(KEY_DISCORD_SHOW_AUDIO_QUALITY, value).apply()
    }

    fun setDiscordAdvancedMode(value: Boolean) {
        discordAdvancedMode.value = value
        prefs.edit().putBoolean(KEY_DISCORD_ADVANCED_MODE, value).apply()
    }

    fun setDiscordStatus(value: String) {
        discordStatus.value = value
        prefs.edit().putString(KEY_DISCORD_STATUS, value).apply()
    }

    fun setDiscordActivityType(value: String) {
        discordActivityType.value = value
        prefs.edit().putString(KEY_DISCORD_ACTIVITY_TYPE, value).apply()
    }

    fun setDiscordActivityName(value: String) {
        discordActivityName.value = value
        prefs.edit().putString(KEY_DISCORD_ACTIVITY_NAME, value).apply()
    }

    fun setDiscordButton1Text(value: String) {
        discordButton1Text.value = value
        prefs.edit().putString(KEY_DISCORD_BUTTON_1_TEXT, value).apply()
    }

    fun setDiscordButton1Visible(value: Boolean) {
        discordButton1Visible.value = value
        prefs.edit().putBoolean(KEY_DISCORD_BUTTON_1_VISIBLE, value).apply()
    }

    fun setDiscordButton2Text(value: String) {
        discordButton2Text.value = value
        prefs.edit().putString(KEY_DISCORD_BUTTON_2_TEXT, value).apply()
    }

    fun setDiscordButton2Visible(value: Boolean) {
        discordButton2Visible.value = value
        prefs.edit().putBoolean(KEY_DISCORD_BUTTON_2_VISIBLE, value).apply()
    }

    fun setDiscordInfoDismissed(value: Boolean) {
        discordInfoDismissed.value = value
        prefs.edit().putBoolean(KEY_DISCORD_INFO_DISMISSED, value).apply()
    }

    fun setReplayGenres(value: Boolean) {
        replayGenres.value = value
        prefs.edit().putBoolean(KEY_REPLAY_GENRES, value).apply()
    }

    fun setShowHomeReplayShortcut(value: Boolean) {
        homeReplayShortcutOverride.value = value
        showHomeReplayShortcut.value = value
        prefs.edit()
            .putBoolean(KEY_HOME_REPLAY_SHORTCUT_OVERRIDE_SET, true)
            .putBoolean(KEY_SHOW_HOME_REPLAY_SHORTCUT, value)
            .apply()
        RemoteFeatureFlags.recompute()
    }

    internal fun syncEffectiveHomeReplayShortcut(effective: Boolean) {
        showHomeReplayShortcut.value = effective
    }

    internal fun setRemoteReplay26Flags(enabled: Boolean, startDate: String, year: Int) {
        remoteReplay26Enabled.value = enabled
        remoteReplay26StartDate.value = startDate
        remoteReplay26Year.value = year
        prefs.edit()
            .putBoolean(KEY_REMOTE_REPLAY26_ENABLED, enabled)
            .putString(KEY_REMOTE_REPLAY26_START_DATE, startDate)
            .putInt(KEY_REMOTE_REPLAY26_YEAR, year)
            .apply()
    }

    internal fun setRemoteReplay26ActivatedAtMs(timestampMs: Long) {
        if (remoteReplay26ActivatedAtMs.value == timestampMs) return
        remoteReplay26ActivatedAtMs.value = timestampMs
        prefs.edit()
            .putLong(KEY_REMOTE_REPLAY26_ACTIVATED_AT_MS, timestampMs)
            .apply()
    }

    internal fun setRemoteMonochromeFlags(enabled: Boolean, baseUrl: String, kind: String) {
        remoteMonochromeEnabled.value = enabled
        remoteMonochromeBaseUrl.value = baseUrl
        remoteMonochromeKind.value = kind
        prefs.edit()
            .putBoolean(KEY_REMOTE_MONOCHROME_ENABLED, enabled)
            .putString(KEY_REMOTE_MONOCHROME_BASE_URL, baseUrl)
            .putString(KEY_REMOTE_MONOCHROME_KIND, kind)
            .apply()
    }

    fun setMonochromeCustomUrl(url: String) {
        val normalized = url.trim().trimEnd('/')
        monochromeCustomUrl.value = normalized
        prefs.edit().putString(KEY_MONOCHROME_CUSTOM_URL, normalized).apply()
    }

    fun setFilterNonMusicAudio(value: Boolean) {
        filterNonMusicAudio.value = value
        prefs.edit().putBoolean(KEY_FILTER_NON_MUSIC_AUDIO, value).apply()
    }

    fun setLocalMusicSort(value: LocalMusicSort) {
        localMusicSort.value = value
        prefs.edit().putString(KEY_LOCAL_MUSIC_SORT, value.name).apply()
    }

    fun setDownloadedMusicSort(value: LocalMusicSort) {
        downloadedMusicSort.value = value
        prefs.edit().putString(KEY_DOWNLOADED_MUSIC_SORT, value.name).apply()
    }

    fun setLibrarySort(value: LibrarySort) {
        librarySort.value = value
        prefs.edit().putString(KEY_LIBRARY_SORT, value.name).apply()
    }

    val melodicSectionSorts = MutableStateFlow<Map<String, String>>(emptyMap())

    fun getMelodicSectionSort(sectionKey: String, default: String): String =
        melodicSectionSorts.value[sectionKey] ?: if (::prefs.isInitialized) {
            prefs.getString("$KEY_MELODIC_SORT_PREFIX$sectionKey", null) ?: default
        } else {
            default
        }

    fun setMelodicSectionSort(sectionKey: String, value: String) {
        melodicSectionSorts.value = melodicSectionSorts.value + (sectionKey to value)
        if (::prefs.isInitialized) {
            prefs.edit().putString("$KEY_MELODIC_SORT_PREFIX$sectionKey", value).apply()
        }
    }

    fun recordPlaylistPlayed(browseId: String?) {
        val raw = browseId?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val normalized = raw.removePrefix("VL")
        val now = System.currentTimeMillis()
        val updated = playlistLastPlayed.value.toMutableMap().apply {
            this[normalized] = now
        }
        playlistLastPlayed.value = updated
        if (::prefs.isInitialized) {
            val encoded = updated.entries.joinToString(";") { (k, v) -> "$k=$v" }
            prefs.edit().putString(KEY_PLAYLIST_LAST_PLAYED, encoded).apply()
        }
    }

    fun lastPlayedAt(map: Map<String, Long>, browseId: String?): Long {
        val raw = browseId?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        return map[raw.removePrefix("VL")] ?: map[raw] ?: 0L
    }

    private fun readPlaylistLastPlayed(): Map<String, Long> {
        val raw = prefs.getString(KEY_PLAYLIST_LAST_PLAYED, null)?.takeIf { it.isNotBlank() } ?: return emptyMap()
        val out = LinkedHashMap<String, Long>()
        raw.split(';').forEach { entry ->
            val eq = entry.lastIndexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq)
                val ts = entry.substring(eq + 1).toLongOrNull()
                if (key.isNotEmpty() && ts != null) out[key] = ts
            }
        }
        return out
    }

    fun setDetailSongSort(browseId: String, value: SongSort) {
        detailSongSorts.value = detailSongSorts.value + (browseId to value)
        prefs.edit().putString(
            KEY_DETAIL_SONG_SORTS,
            detailSongSorts.value.entries.joinToString(",") { (id, sort) -> "$id=${sort.name}" },
        ).apply()
    }

    fun setLocalMusicViewType(value: LibraryViewType) {
        localMusicViewType.value = value
        prefs.edit().putString(KEY_LOCAL_MUSIC_VIEW_TYPE, value.name).apply()
    }

    fun setDownloadedMusicViewType(value: LibraryViewType) {
        downloadedMusicViewType.value = value
        prefs.edit().putString(KEY_DOWNLOADED_MUSIC_VIEW_TYPE, value.name).apply()
    }

    fun setLocalMusicFolderUri(value: String) {
        localMusicFolderUri.value = value
        prefs.edit().putString(KEY_LOCAL_MUSIC_FOLDER_URI, value).apply()
    }

    fun setWebDavUrl(value: String) {
        val normalized = value.trim().trimEnd('/')
        webdavUrl.value = normalized
        putSecret(KEY_WEBDAV_URL, normalized)
        prefs.edit().remove(KEY_WEBDAV_URL).commit()
        publishWebDavAuth()
    }

    fun setWebDavUsername(value: String) {
        val normalized = value.trim()
        webdavUsername.value = normalized
        putSecret(KEY_WEBDAV_USERNAME, normalized)
        prefs.edit().remove(KEY_WEBDAV_USERNAME).commit()
        publishWebDavAuth()
    }

    /** Writes through to the encrypted store; pass "" to forget. */
    fun setWebDavPassword(value: String) {
        webdavPassword.value = value
        authStore.webdavPassword = value.ifEmpty { null }
        publishWebDavAuth()
    }

    fun clearWebDav() {
        setWebDavUrl("")
        setWebDavUsername("")
        setWebDavPassword("")
    }

    fun setSmbHost(value: String) {
        val normalized = value.trim()
        smbHost.value = normalized
        prefs.edit().putString(KEY_SMB_HOST, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbShare(value: String) {
        val normalized = value.trim().trim('/')
        smbShare.value = normalized
        prefs.edit().putString(KEY_SMB_SHARE, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbBasePath(value: String) {
        val normalized = value.trim().trim('/')
        smbBasePath.value = normalized
        prefs.edit().putString(KEY_SMB_BASE_PATH, normalized).apply()
        publishSmbAuth()
    }

    fun setSmbUsername(value: String) {
        val normalized = value.trim()
        smbUsername.value = normalized
        prefs.edit().putString(KEY_SMB_USERNAME, normalized).apply()
        publishSmbAuth()
    }

    /** Writes through to the encrypted store; pass "" to forget. */
    fun setSmbPassword(value: String) {
        smbPassword.value = value
        authStore.smbPassword = value.ifEmpty { null }
        publishSmbAuth()
    }

    fun clearSmb() {
        setSmbHost("")
        setSmbShare("")
        setSmbBasePath("")
        setSmbUsername("")
        setSmbPassword("")
    }

    private fun publishSmbAuth() {
        if (!this::prefs.isInitialized || !this::authStore.isInitialized) return
        com.music.bitchord.data.smb.SmbAuth.update(
            smbHost.value,
            smbShare.value,
            smbBasePath.value,
            smbUsername.value,
            smbPassword.value,
        )
    }

    private fun publishWebDavAuth() {
        if (!this::prefs.isInitialized || !this::authStore.isInitialized) return
        com.music.bitchord.data.webdav.WebDavAuth.update(
            webdavUrl.value,
            webdavUsername.value,
            webdavPassword.value,
        )
    }

    private fun readLocalMusicSort(key: String): LocalMusicSort =
        prefs.getString(key, null)
            ?.let { saved -> LocalMusicSort.entries.firstOrNull { it.name == saved } }
            ?: LocalMusicSort.TITLE_ASC

    private fun readLibraryViewType(key: String): LibraryViewType =
        prefs.getString(key, null)
            ?.let { saved -> LibraryViewType.entries.firstOrNull { it.name == saved } }
            ?: LibraryViewType.LIST

    /**
     * Pins or unpins [browseId], returning whether it is pinned afterwards.
     *
     * Pinning past [MAX_PINNED_PLAYLISTS] is refused rather than evicting the
     * oldest pin: a silent swap would mean a playlist someone pinned on purpose
     * disappears from the row without them ever having touched it, the moment
     * they pin a sixth. Unpinning always succeeds.
     */
    fun togglePinnedPlaylist(browseId: String): Boolean {
        val current = pinnedPlaylists.value
        val updated = when {
            browseId in current -> current - browseId
            current.size >= MAX_PINNED_PLAYLISTS -> return false
            else -> current + browseId
        }
        pinnedPlaylists.value = updated
        prefs.edit().putString(KEY_PINNED_PLAYLISTS, updated.joinToString(",")).apply()
        return browseId in updated
    }

    private fun readDetailSongSorts(): Map<String, SongSort> =
        prefs.getString(KEY_DETAIL_SONG_SORTS, null)
            ?.split(",")
            ?.mapNotNull { entry ->
                val id = entry.substringBefore('=', "")
                val sort = SongSort.entries.firstOrNull { it.name == entry.substringAfter('=', "") }
                if (id.isBlank() || sort == null) null else id to sort
            }
            ?.toMap()
            ?: emptyMap()

    private fun readPinnedPlaylists(): List<String> {
        val stored = prefs.getString(KEY_PINNED_PLAYLISTS, null) ?: return emptyList()
        return stored.split(",").filter { it.isNotBlank() }
    }

    /** Forgets the account: token and cached profile. */
    fun clearDiscordAccount() {
        setDiscordToken("")
        setDiscordAccount("", "", null)
    }

    // ── Backup ──────────────────────────────────────────────────────────────

    /**
     * Every stored preference, for an export.
     *
     * Read off the preference file wholesale rather than assembled from the
     * flows above, so a setting added in a later build is in the backup the day
     * it is added instead of the day somebody remembers to list it here. What is
     * *left out* is therefore the part worth stating explicitly, and it is
     * [SECRETS]: an export is a file the user is about to put in Drive or a
     * chat, and a scrobbler session key or an API secret in it is a credential
     * that has left the device in plain text. Signing back in after a restore is
     * a minute; a leaked session key is not recoverable at all.
     *
     * The Discord token is not here for the same reason and one more: it never
     * reaches this file. It lives in the encrypted store — see [AuthStore] — and
     * so does the YouTube cookie, which means neither can be exported by
     * accident.
     */
    fun exportPrefs(): Map<String, Any?> {
        if (!this::prefs.isInitialized) return emptyMap()
        return prefs.all.filterKeys { it !in SECRETS && it !in DEVICE_LOCAL }
    }

    /**
     * Replaces the preference file with [values] and re-reads it.
     *
     * A replace, not a merge: a partial restore leaves a device holding half of
     * one configuration and half of another, which is the one outcome nobody
     * asked for. Keys in [SECRETS] survive untouched — they were never in the
     * file being restored from, and clearing them would sign the user out of
     * services the backup has nothing to say about.
     */
    fun importPrefs(values: Map<String, Any?>) {
        if (!this::prefs.isInitialized) return
        val kept = prefs.all.filterKeys { it in SECRETS || it in DEVICE_LOCAL }
        prefs.edit().apply {
            clear()
            val incoming = values.filterKeys { it !in SECRETS && it !in DEVICE_LOCAL }
            (kept + incoming).forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                    else -> Unit
                }
            }
        }.apply()
        reload()
    }

    /**
     * Preferences an export must not carry — credentials, not configuration.
     * See [exportPrefs].
     */
    private val SECRETS = setOf(
        KEY_LASTFM_SESSION_KEY,
        KEY_LASTFM_API_KEY,
        KEY_LASTFM_SECRET,
        KEY_LISTENBRAINZ_TOKEN,
        KEY_SPOTIFY_SPDC_TOKEN,
        KEY_WEBDAV_PASSWORD,
        KEY_WEBDAV_USERNAME,
        KEY_WEBDAV_URL,
    )

    /**
     * Preferences that describe *this device* rather than this configuration,
     * and so are neither exported nor overwritten by an import.
     *
     * [Downloads][com.music.bitchord.download.Downloads] keeps its record of
     * what is saved in this same preference file, and that record is a list of
     * files on this phone's storage. Carrying it into a backup would restore a
     * folder full of tracks that are not here; clearing it on import would leave
     * the files on disk with nothing pointing at them, which is worse — the
     * Downloads page would read as empty while the space stayed used.
     */
    private val DEVICE_LOCAL = setOf(
        "downloaded_tracks",
        "downloaded_tracks_metadata",
        "downloaded_collections",
        KEY_LOCAL_MUSIC_FOLDER_URI,
        KEY_LAST_VERSION_CODE,
        KEY_ONBOARDING_COMPLETE,
    )

    const val DEFAULT_CACHE_LIMIT_BYTES = 512L * 1024 * 1024
    const val MAX_CACHE_LIMIT_BYTES = 10L * 1024 * 1024 * 1024

    /** The cache limit with no ceiling: only free storage bounds it. */
    const val UNLIMITED_CACHE_LIMIT_BYTES = Long.MAX_VALUE

    const val MIN_LYRICS_OFFSET_MS = -5_000
    const val MAX_LYRICS_OFFSET_MS = 5_000

    const val DEFAULT_UPGRADE_LENGTH_SLACK_SECONDS = 5
    const val MIN_UPGRADE_LENGTH_SLACK_SECONDS = 0
    const val MAX_UPGRADE_LENGTH_SLACK_SECONDS = 10

    private const val DEFAULT_PERFORMANCE_REFRESH_RATE = 120

    private fun normalizePerformanceRefreshRate(value: Int): Int =
        value.takeIf { it in 50..240 } ?: DEFAULT_PERFORMANCE_REFRESH_RATE

    fun normalizeSignatureApiUrl(raw: String): String =
        raw.trim().trimEnd('/').take(500)

    private const val KEY_QUALITY_LEGACY = "audio_quality"
    private const val KEY_QUALITY_WIFI = "audio_quality_wifi"
    private const val KEY_QUALITY_CELLULAR = "audio_quality_cellular"
    private const val KEY_UPGRADE_LENGTH_SLACK_SECONDS = "upgrade_length_slack_seconds"
    private const val KEY_QUALITY_DOWNLOAD = "audio_quality_download"
    private const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
    private const val KEY_EXPORT_DOWNLOADS = "export_downloads"
    private const val KEY_SYNC_DOWNLOADED_PLAYLISTS = "sync_downloaded_playlists"
    private const val KEY_DOWNLOAD_LIKED_SONGS = "download_liked_songs"
    private const val KEY_CROSSFADE = "crossfade_seconds"
    private const val KEY_CROSSFADE_ON_SKIP = "crossfade_on_skip"
    private const val KEY_KEEP_GAPLESS_ALBUMS = "keep_gapless_albums"
    private const val KEY_TRANSPORT_FADE_ENABLED = "transport_fade_enabled"
    private const val KEY_TRANSPORT_FADE_SKIP_BLEND = "transport_fade_skip_blend"
    private const val KEY_TRANSPORT_FADE_SECONDS = "transport_fade_seconds"
    private const val KEY_TRANSPORT_FADE_EFFECT = "transport_fade_effect"
    private const val KEY_CROSSMIX_LENGTH = "crossmix_length"
    private const val KEY_CROSSMIX_TEMPO_MATCH = "crossmix_tempo_match"
    private const val KEY_CROSSMIX_STYLE = "crossmix_style"
    private const val KEY_CROSSMIX_STUNTS = "crossmix_stunts"
    private const val KEY_CROSSMIX_ALWAYS_MIX = "crossmix_always_mix"
    private const val KEY_CROSSMIX_STRETCHES = "crossmix_stretches"
    private const val KEY_SMART_FADE = "smart_fade_enabled"
    private const val KEY_ALBUM_GAPLESS_PLAYBACK = "album_gapless_playback"
    private const val KEY_SLEEP_TIMER_FADE_OUT = "sleep_timer_fade_out"
    private const val KEY_AUTOMIX_PERFORMANCE_MODE = "automix_performance_mode"
    private const val KEY_SKIP_SILENCE = "skip_silence"
    private const val KEY_OUTPUT_PCM_MODE = "output_pcm_mode"
    private const val KEY_PREFER_USB_DAC = "prefer_usb_dac"
    private const val KEY_BIT_PERFECT_MODE = "bit_perfect_mode"
    private const val KEY_USB_ALLOW_FIXED_VOLUME = "usb_allow_fixed_volume"
    private const val KEY_CONVERT_FOR_LIMITED_DAC = "convert_for_limited_dac"
    private const val KEY_LOUDNESS_NORMALIZATION = "loudness_normalization"
    private const val KEY_LOUDNESS_OFF_ON_SPEAKER = "loudness_off_on_speaker"
    private const val KEY_DOLBY_ATMOS = "dolby_atmos"
    private const val KEY_DIRECT_SOURCE_STREAM = "direct_source_stream"
    private const val KEY_YOUTUBE_PREMIUM_AUDIO = "youtube_premium_audio"
    private const val KEY_YTM_REPORT_PLAYBACK_HISTORY = "ytm_report_playback_history"
    private const val KEY_YTM_PERSONALIZE_FEEDS = "ytm_personalize_feeds"
    private const val KEY_YTM_SYNC_ON_LAUNCH = "ytm_sync_on_launch"
    private const val KEY_SPATIAL_AUDIO = "spatial_audio"
    private const val KEY_EQ_ENABLED = "equalizer_enabled"
    private const val KEY_EQ_MODE = "equalizer_mode"
    private const val KEY_EQ_TONE_X = "equalizer_tone_x"
    private const val KEY_EQ_TONE_Y = "equalizer_tone_y"
    private const val KEY_EQ_FOCUSED = "equalizer_focused"
    private const val KEY_EQ_BALANCE = "equalizer_balance"
    private const val KEY_EQ_BANDS = "equalizer_bands"
    private const val KEY_PARAMETRIC_EQ_SETTINGS = "parametric_eq_settings"
    private const val KEY_PARAMETRIC_EQ_PRESETS = "parametric_eq_presets"
    private const val KEY_MONO_AUDIO = "mono_audio"
    private const val KEY_PLAYBACK_PRESERVE_PITCH = "playback_preserve_pitch"
    private const val KEY_PLAYBACK_PITCH_SEMITONES = "playback_pitch_semitones"
    private const val KEY_VOLUME_CURVE_ENABLED = "volume_curve_enabled"
    private const val KEY_VOLUME_CURVE_EXPONENT = "volume_curve_exponent"
    private const val KEY_VOLUME_CURVE_LIMIT = "volume_curve_limit"
    private const val KEY_EIGHT_D_SETTINGS = "eight_d_settings"
    private const val KEY_REVERB_SETTINGS = "reverb_settings"
    private const val KEY_LOUDNESS_FX_SETTINGS = "loudness_fx_settings"
    private const val KEY_STAGE_SETTINGS = "stage_settings"
    private const val KEY_SPEED = "playback_speed"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_APP_FONT = "app_font"
    private const val KEY_ACCENT_COLOR = "accent_color"
    private const val KEY_SEEN_NEW_FEATURES = "seen_new_features"
    private const val KEY_AUTOPLAY = "autoplay"
    private const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
    private const val KEY_REPEAT_MODE = "repeat_mode"
    private const val KEY_NERD_STATS = "show_nerd_stats"
    private const val KEY_BEST_PART = "show_best_part"
    private const val KEY_LISTEN_TOGETHER_BUTTON = "show_listen_together_button"
    private const val KEY_CACHE_LIMIT = "audio_cache_limit_bytes"
    private const val KEY_REDUCE_ANIMATION = "reduce_animation"
    private const val KEY_COVER_SLIDE_ANIMATION = "cover_slide_animation"
    private const val KEY_COVER_FLUID_ANIMATION = "cover_fluid_animation"
    private const val KEY_COVER_MIX_ONLY_EFFECTS = "cover_mix_only_effects"
    private const val KEY_COVER_TRANSITION_DURATION_MS = "cover_transition_duration_ms"
    private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    private const val KEY_ONBOARDING_ARTISTS = "onboarding_artists"
    private const val KEY_DIWALI_GREETING_SHOWN = "diwali_greeting_2026_shown"
    private const val KEY_HIGH_PERFORMANCE_MODE = "high_performance_mode"
    private const val KEY_PERFORMANCE_REFRESH_RATE = "performance_refresh_rate"
    private const val KEY_STOP_ON_TASK_REMOVED = "stop_on_task_removed"
    private const val KEY_PLAY_ALONGSIDE_OTHER_APPS = "play_alongside_other_apps"
    private const val KEY_RESUME_ON_BLUETOOTH_CONNECT = "resume_on_bluetooth_connect"
    private const val KEY_PAUSE_ON_MEDIA_MUTE = "pause_on_media_mute"
    private const val KEY_SAVE_LAST_PLAYER_STATE = "save_last_player_state"
    private const val KEY_KEEP_SHUFFLE_ENABLED = "keep_shuffle_enabled"
    private const val KEY_HIDE_VOLUME_BAR = "hide_volume_bar"
    private const val KEY_HIDE_STATUS_BAR_IN_PLAYER = "hide_status_bar_in_player"
    private const val KEY_HIDE_SONG_STATUS = "hide_song_status"
    private const val KEY_LYRICS_CARD_LOGO = "lyrics_card_logo"
    private const val KEY_SHOW_QUEUE_HISTORY = "show_queue_history"
    private const val KEY_SWIPE_TO_PLAY_NEXT = "swipe_to_play_next"
    private const val KEY_DONT_REPEAT_SUGGESTIONS = "dont_repeat_suggestions"
    private const val KEY_PREFER_MUSIC_ONLY = "prefer_music_only"
    private const val KEY_SKIP_UNPLAYABLE_TRACKS = "skip_unplayable_tracks"
    private const val KEY_HIDE_RECENTS = "hide_recents"
    private const val KEY_HIDE_HOME_VIDEOS = "hide_home_videos"
    private const val KEY_HIDE_TOP_PICKS = "hide_top_picks"
    private const val KEY_HIDE_HOME_MOODS = "hide_home_moods"
    private const val KEY_HIDE_HOME_EDITORIAL = "hide_home_editorial"
    private const val KEY_APPLE_MUSIC_LIBRARY_LAYOUT = "apple_music_library_layout"
    private const val KEY_SQUARE_VIDEO_THUMBNAILS = "square_video_thumbnails"
    private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
    private const val KEY_SMART_VERSION_ALIGNMENT = "smart_version_alignment"
    private const val KEY_VISUAL_THEME = "app_visual_theme"
    private const val KEY_LIQUID_GLASS_CLARITY = "liquid_glass_clarity"
    private const val KEY_LIQUID_GLASS = "liquid_glass"
    private const val KEY_BLUR_ENABLED = "blur_enabled"
    private const val KEY_PROGRESSIVE_BLUR = "progressive_blur"
    private const val KEY_BLUR_QUALITY = "blur_quality"
    private const val KEY_BLUR_STRENGTH_PX = "blur_strength_px"
    private const val KEY_ELEMENT_BLUR = "element_blur"
    private const val KEY_SWIPE_RIGHT_ACTION = "swipe_right_action"
    private const val KEY_SWIPE_LEFT_ACTION = "swipe_left_action"
    private const val KEY_PLAYER_SWIPE_DOWN_ANYWHERE = "player_swipe_down_anywhere"
    private const val KEY_PLAYER_DRAG_TO_OPEN = "player_drag_to_open"
    private const val KEY_LYRICS_BLUR = "lyrics_blur"
    private const val KEY_LYRICS_FONT = "lyrics_font"
    private const val KEY_LYRICS_ANIMATION_STYLE = "lyrics_animation_style"
    private const val KEY_ROMANIZATION_AS_PRIMARY = "romanization_as_primary"
    private const val KEY_LYRICS_IN_NOTIFICATION = "lyrics_in_notification"
    private const val KEY_FLOATING_LYRICS = "floating_lyrics"
    private const val KEY_LYRICS_OFFSET_MS = "lyrics_offset_ms"
    private const val KEY_TRANSLATION_LANGUAGE = "translation_language"
    private const val KEY_ANIMATED_CANVAS = "animated_canvas"
    private const val KEY_CANVAS_OVER_CELLULAR = "canvas_over_cellular"
    private const val KEY_OFFLINE_MODE = "offline_mode"
    private const val KEY_DATA_SAVER = "data_saver"
    private const val KEY_PROXY_ENABLED = "proxy_enabled"
    private const val KEY_PROXY_TYPE = "proxy_type"
    private const val KEY_PROXY_HOST = "proxy_host"
    private const val KEY_PROXY_PORT = "proxy_port"
    private const val KEY_DISABLE_SPOTIFY_CANVAS = "disable_spotify_canvas"
    private const val KEY_SPOTIFY_CANVAS_AUTO_HIDE = "spotify_canvas_auto_hide"
    private const val KEY_PRIORITIZE_SPOTIFY_CANVAS = "prioritize_spotify_canvas"
    private const val KEY_CANVAS_PROVIDER_ORDER = "canvas_provider_order"
    private const val KEY_ENABLED_CANVAS_PROVIDERS = "enabled_canvas_providers"
    private const val KEY_SHARPER_ANIMATED_COVERS = "sharper_animated_covers"
    private const val KEY_KEEP_ANIMATED_COVERS = "keep_animated_covers"
    private const val KEY_SIGNATURE_API_ENABLED = "signature_api_enabled"
    private const val KEY_SIGNATURE_API_URL = "signature_api_url"
    private const val KEY_FULL_BLEED_ARTWORK = "full_bleed_artwork"
    private const val KEY_FULL_BLEED_DETAIL_ARTWORK = "full_bleed_detail_artwork"
    private const val KEY_SHOW_TOTAL_DURATION = "show_total_duration"
    private const val KEY_SHOW_PLAYER_SHUFFLE_REPEAT_BUTTONS = "show_player_shuffle_repeat_buttons"
    private const val KEY_PLAYER_THEME = "player_theme"
    private const val KEY_LEGACY_MESH_GRADIENT = "legacy_mesh_gradient"
    private const val KEY_LAST_PLAYER_SCREEN = "last_player_screen"
    private const val KEY_SYNCED_LYRICS = "synced_lyrics"
    private const val KEY_HIDE_LYRICS_PREVIEW = "hide_lyrics_preview"
    private const val KEY_MELODIC_LYRICS_CARD_STYLE = "melodic_lyrics_card_style"
    private const val KEY_LYRICS_SOURCES = "lyrics_sources"
    private const val KEY_LYRICS_SOURCES_SEEN = "lyrics_sources_seen"
    private const val KEY_LYRICS_SOURCE_ORDER = "lyrics_source_order"
    private const val KEY_PRIORITIZE_SYLLABLE_SYNC = "prioritize_syllable_sync"
    private const val KEY_REPLAY_GENRES = "replay_genres"
    private const val KEY_SHOW_HOME_REPLAY_SHORTCUT = "show_home_replay_shortcut"
    private const val KEY_HOME_REPLAY_SHORTCUT_OVERRIDE_SET = "home_replay_shortcut_override_set"
    private const val KEY_REMOTE_REPLAY26_ENABLED = "remote_replay26_enabled"
    private const val KEY_REMOTE_REPLAY26_START_DATE = "remote_replay26_start_date"
    private const val KEY_REMOTE_REPLAY26_YEAR = "remote_replay26_year"
    private const val KEY_REMOTE_REPLAY26_ACTIVATED_AT_MS = "remote_replay26_activated_at_ms"
    private const val KEY_REMOTE_MONOCHROME_ENABLED = "remote_monochrome_enabled"
    private const val KEY_REMOTE_MONOCHROME_BASE_URL = "remote_monochrome_base_url"
    private const val KEY_REMOTE_MONOCHROME_KIND = "remote_monochrome_kind"
    private const val KEY_MONOCHROME_CUSTOM_URL = "monochrome_custom_url"
    private const val KEY_FILTER_NON_MUSIC_AUDIO = "filter_non_music_audio"
    private const val KEY_SHOW_CACHE_FOLDER = "show_cache_folder"
    private const val KEY_LOCAL_MUSIC_SORT = "local_music_sort"
    private const val KEY_DOWNLOADED_MUSIC_SORT = "downloaded_music_sort"
    private const val KEY_LIBRARY_SORT = "library_sort"
    private const val KEY_MELODIC_SORT_PREFIX = "melodic_sort_"
    private const val KEY_PLAYLIST_LAST_PLAYED = "playlist_last_played_v1"
    private const val KEY_SPOTIFY_PLAYLISTS_CACHE = "spotify_playlists_cache_v1"
    private const val KEY_DETAIL_SONG_SORTS = "detail_song_sorts"
    private const val KEY_LOCAL_MUSIC_VIEW_TYPE = "local_music_view_type"
    private const val KEY_DOWNLOADED_MUSIC_VIEW_TYPE = "downloaded_music_view_type"
    private const val KEY_LOCAL_MUSIC_FOLDER_URI = "local_music_folder_uri"
    private const val KEY_WEBDAV_URL = "webdav_url"
    private const val KEY_WEBDAV_USERNAME = "webdav_username"
    private const val KEY_WEBDAV_PASSWORD = "webdav_password"
    private const val KEY_SMB_HOST = "smb_host"
    private const val KEY_SMB_SHARE = "smb_share"
    private const val KEY_SMB_BASE_PATH = "smb_base_path"
    private const val KEY_SMB_USERNAME = "smb_username"
    private const val KEY_PINNED_PLAYLISTS = "pinned_playlists"

    private const val KEY_LASTFM_ENABLED = "lastfm_enabled"
    private const val KEY_LASTFM_USERNAME = "lastfm_username"
    private const val KEY_LASTFM_SESSION_KEY = "lastfm_session_key"
    private const val KEY_LASTFM_API_KEY = "lastfm_api_key"
    private const val KEY_LASTFM_SECRET = "lastfm_secret"
    private const val KEY_LASTFM_ENDPOINT = "lastfm_endpoint"
    private const val KEY_LASTFM_SCROBBLE_ENABLED = "lastfm_scrobble_enabled"
    private const val KEY_LASTFM_NOW_PLAYING = "lastfm_now_playing"
    private const val KEY_LASTFM_PRIMARY_ARTIST_ONLY = "lastfm_primary_artist_only"
    private const val KEY_SCROBBLE_MIN_DURATION = "scrobble_min_duration"
    private const val KEY_SCROBBLE_DELAY_PERCENT = "scrobble_delay_percent"
    private const val KEY_SCROBBLE_DELAY_SECONDS = "scrobble_delay_seconds"
    private const val KEY_LISTENBRAINZ_ENABLED = "listenbrainz_enabled"
    private const val KEY_LISTENBRAINZ_TOKEN = "listenbrainz_token"
    private const val KEY_LISTENBRAINZ_USERNAME = "listenbrainz_username"
    private const val KEY_LISTENBRAINZ_NOW_PLAYING = "listenbrainz_now_playing"
    private const val KEY_LISTENBRAINZ_SEND_LIKES = "listenbrainz_send_likes"
    private const val KEY_LISTENBRAINZ_PRIMARY_ARTIST_ONLY = "listenbrainz_primary_artist_only"
    private const val KEY_SPOTIFY_SPDC_TOKEN = "spotify_spdc_token"

    private const val KEY_DISCORD_USERNAME = "discord_username"
    private const val KEY_DISCORD_NAME = "discord_name"
    private const val KEY_DISCORD_AVATAR = "discord_avatar"
    private const val KEY_DISCORD_RPC_ENABLED = "discord_rpc_enabled"
    private const val KEY_DISCORD_USE_DETAILS = "discord_use_details"
    private const val KEY_DISCORD_SHOW_AUDIO_QUALITY = "discord_show_audio_quality"
    private const val KEY_DISCORD_ADVANCED_MODE = "discord_advanced_mode"
    private const val KEY_DISCORD_STATUS = "discord_status"
    private const val KEY_DISCORD_ACTIVITY_TYPE = "discord_activity_type"
    private const val KEY_DISCORD_ACTIVITY_NAME = "discord_activity_name"
    private const val KEY_DISCORD_BUTTON_1_TEXT = "discord_button_1_text"
    private const val KEY_DISCORD_BUTTON_1_VISIBLE = "discord_button_1_visible"
    private const val KEY_DISCORD_BUTTON_2_TEXT = "discord_button_2_text"
    private const val KEY_DISCORD_BUTTON_2_VISIBLE = "discord_button_2_visible"
    private const val KEY_DISCORD_INFO_DISMISSED = "discord_info_dismissed"
    private const val KEY_LAST_VERSION_CODE = "last_version_code"
}



