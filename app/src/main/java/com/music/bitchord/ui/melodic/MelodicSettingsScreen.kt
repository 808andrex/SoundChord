package com.music.bitchord.ui.melodic

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.Account
import com.music.bitchord.ui.icons.SfIcons
import kotlin.math.roundToInt

private val MelodicSettingsBackground = Color(0xFF0D0D0D)
private val MelodicSettingsCardBg = Color(0xFF1A1A1A)
private val MelodicSettingsIconCircleBg = Color(0xFF28282B)
private val MelodicSettingsSearchBg = Color(0xFF1C1C1E)
private val MelodicSettingsSearchBorder = Color.White.copy(alpha = 0.08f)
private val MelodicSettingsAvatarBg = Color(0xFF1C1C1F)
private val MelodicSettingsHintColor = Color.White.copy(alpha = 0.52f)

private val ExpandedHeaderHeight = 122.dp
private val CollapsedHeaderHeight = 62.dp
private val CollapseDistance = 56.dp

/**
 * Root Settings screen for [AppVisualTheme.MELODIC_DARK].
 *
 * Keeps 0% GPU/Haze/AGSL shaders and uses [graphicsLayer] + offset interpolation
 * driven by [ScrollState] so the large title fades out while the pill search bar
 * docks beside the circular user avatar at 60/120 FPS.
 */
@Composable
fun MelodicSettingsScreen(
    signedIn: Boolean,
    account: Account?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAvatarClick: () -> Unit,
    onOpenSoundEngine: () -> Unit,
    onOpenAudioQuality: () -> Unit,
    onOpenPlayback: () -> Unit,
    onOpenCanvasAndLyrics: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenDeviceConnection: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenAppBehavior: () -> Unit,
    onOpenAbout: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val density = LocalDensity.current
    val collapseDistancePx = remember(density) { with(density) { CollapseDistance.toPx() } }
    val palette = rememberMelodicSettingsPalette()

    val collapseFraction by remember(collapseDistancePx) {
        derivedStateOf {
            if (collapseDistancePx <= 0f) 0f
            else (scrollState.value / collapseDistancePx).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Scrollable body with Melodic Dark category cards.
        val needle = searchQuery.trim()
        val soundEngineTitle = stringResource(R.string.melodic_settings_sound_engine)
        val soundEngineMatches = needle.isEmpty() || listOf(
            soundEngineTitle,
            stringResource(R.string.melodic_sound_engine_title),
            stringResource(R.string.equalizer),
            stringResource(R.string.melodic_sound_engine_effects),
            stringResource(R.string.melodic_sound_engine_transition),
            stringResource(R.string.melodic_sound_engine_dac),
            stringResource(R.string.crossfade),
            stringResource(R.string.automix),
            stringResource(R.string.dolby_atmos),
            stringResource(R.string.bit_perfect_output),
        ).any { it.contains(needle, ignoreCase = true) }
        val audioQualityTitle = stringResource(R.string.audio_quality)
        val audioQualityMatches = needle.isEmpty() || listOf(
            audioQualityTitle,
            stringResource(R.string.melodic_audio_quality_streaming_options),
            stringResource(R.string.on_wifi),
            stringResource(R.string.on_mobile_data),
            stringResource(R.string.direct_source_stream),
            stringResource(R.string.upgrade_length_slack),
            stringResource(R.string.source),
            "lossless",
            "wi-fi",
            "wifi",
            "datos móviles",
            "mobile data",
            "jiosaavn",
            "webdav",
            "smb",
            "addon",
            "complemento",
        ).any { it.contains(needle, ignoreCase = true) }
        val playbackTitle = stringResource(R.string.playback)
        val playbackMatches = needle.isEmpty() || listOf(
            playbackTitle,
            stringResource(R.string.melodic_playback_keep_playing),
            stringResource(R.string.melodic_playback_allow_background),
            stringResource(R.string.melodic_playback_alongside_apps),
            stringResource(R.string.melodic_playback_resume_bluetooth),
            stringResource(R.string.melodic_playback_pause_mute),
            stringResource(R.string.melodic_playback_save_state),
            stringResource(R.string.melodic_playback_keep_shuffle),
            stringResource(R.string.skip_silence),
            stringResource(R.string.play_next_on_swipe),
            stringResource(R.string.dont_repeat_songs),
            stringResource(R.string.smart_version_alignment),
            stringResource(R.string.skip_unplayable_tracks),
        ).any { it.contains(needle, ignoreCase = true) }
        val canvasAndLyricsTitle = stringResource(R.string.settings_canvas_and_lyrics)
        val canvasAndLyricsMatches = needle.isEmpty() || listOf(
            canvasAndLyricsTitle,
            stringResource(R.string.settings_category_player_lyrics),
            stringResource(R.string.cover_animation),
            stringResource(R.string.canvas_providers),
            stringResource(R.string.sharper_animated_covers),
            stringResource(R.string.keep_animated_covers),
            stringResource(R.string.hide_lyrics_preview),
            stringResource(R.string.blur_unfocused_lyrics),
            stringResource(R.string.lyrics_sources),
            stringResource(R.string.translation_language),
            stringResource(R.string.lyrics_font),
            stringResource(R.string.lyrics_animation_style),
            stringResource(R.string.romanization_as_primary),
            stringResource(R.string.floating_lyrics),
            "canvas",
            "tidal",
            "spotify",
            "apple",
            "letras",
            "lyrics",
            "romanización",
            "romanization",
            "flotantes",
            "floating",
        ).any { it.contains(needle, ignoreCase = true) }
        val personalizationTitle = stringResource(R.string.melodic_settings_personalization)
        val personalizationMatches = needle.isEmpty() || listOf(
            personalizationTitle,
            stringResource(R.string.melodic_personalization_icons),
            stringResource(R.string.app_icon),
            stringResource(R.string.app_icon_default),
            stringResource(R.string.app_icon_monochrome),
            stringResource(R.string.app_icon_classic_red),
            stringResource(R.string.app_icon_spotify_green),
            stringResource(R.string.font),
            stringResource(R.string.font_default),
            stringResource(R.string.font_legacy),
            stringResource(R.string.accent_color),
            stringResource(R.string.settings_group_visual_style),
            stringResource(R.string.visual_theme_liquid_glass),
            stringResource(R.string.visual_theme_melodic_dark),
            stringResource(R.string.theme),
            stringResource(R.string.system),
            stringResource(R.string.light),
            stringResource(R.string.dark),
            stringResource(R.string.visual_theme_reduce_motion),
            stringResource(R.string.melodic_personalization_playlist_styles),
            stringResource(R.string.melodic_personalization_player_styles),
            stringResource(R.string.melodic_personalization_style_flow),
            stringResource(R.string.melodic_personalization_style_classic),
            stringResource(R.string.melodic_personalization_player_top_bar),
            stringResource(R.string.melodic_personalization_player_top_bar_desc),
            stringResource(R.string.hide_status_bar_in_player),
            stringResource(R.string.player_theme),
            stringResource(R.string.player_theme_default),
            stringResource(R.string.player_theme_legacy),
            stringResource(R.string.player_theme_simple),
            stringResource(R.string.hide_volume_bar),
            stringResource(R.string.hide_volume_bar_subtitle),
            stringResource(R.string.show_player_shuffle_repeat_buttons),
            stringResource(R.string.show_player_shuffle_repeat_buttons_subtitle),
            stringResource(R.string.show_listen_together_button),
            stringResource(R.string.show_best_part),
            stringResource(R.string.show_queue_history),
            stringResource(R.string.hide_song_status),
            stringResource(R.string.show_total_duration),
            stringResource(R.string.show_nerd_stats),
            stringResource(R.string.settings_apple_music_library_layout),
            stringResource(R.string.settings_apple_music_library_layout_subtitle),
            stringResource(R.string.melodic_personalization_blur),
            stringResource(R.string.melodic_personalization_progressive_blur),
            stringResource(R.string.melodic_personalization_blur_quality),
            stringResource(R.string.melodic_personalization_blur_strength),
            stringResource(R.string.melodic_personalization_element_blur),
            stringResource(R.string.melodic_personalization_gestures),
            stringResource(R.string.melodic_gestures_title),
            stringResource(R.string.melodic_gestures_swipe_right),
            stringResource(R.string.melodic_gestures_swipe_left),
            stringResource(R.string.melodic_gestures_swipe_down_anywhere),
            stringResource(R.string.melodic_gestures_drag_to_open),
        ).any { it.contains(needle, ignoreCase = true) }
        val storageTitle = stringResource(R.string.storage)
        val storageMatches = needle.isEmpty() || listOf(
            storageTitle,
            stringResource(R.string.melodic_storage_general),
            stringResource(R.string.melodic_storage_app_usage),
            stringResource(R.string.melodic_storage_legend_cache),
            stringResource(R.string.melodic_storage_legend_downloads_local),
            stringResource(R.string.melodic_storage_legend_database_data),
            stringResource(R.string.melodic_storage_free_up_space),
            stringResource(R.string.song_cache_limit),
            stringResource(R.string.show_cache_folder),
            stringResource(R.string.clear_song_cache),
            stringResource(R.string.clear_image_cache),
            stringResource(R.string.settings_group_downloads),
            stringResource(R.string.download_quality),
            stringResource(R.string.download_wifi_only),
            stringResource(R.string.export_compatible_downloads),
            stringResource(R.string.sync_downloaded_playlists),
            stringResource(R.string.download_liked_songs),
            stringResource(R.string.settings_group_local_music),
            stringResource(R.string.local_music_folder),
            stringResource(R.string.use_all_audio_folders),
            stringResource(R.string.filter_non_music_audio),
            "cache",
            "caché",
            "space",
            "espacio",
            "descargas",
            "downloads",
            "offline",
            "lossless",
            "wi-fi",
            "música local",
            "local music",
            "carpeta",
            "folder",
        ).any { it.contains(needle, ignoreCase = true) }
        val deviceConnectionTitle = stringResource(R.string.settings_device_connection)
        val deviceConnectionMatches = needle.isEmpty() || listOf(
            deviceConnectionTitle,
            stringResource(R.string.listen_together),
            "escuchar juntos",
            "listen together",
            "dispositivos",
            "devices",
            "tv",
            "cast",
        ).any { it.contains(needle, ignoreCase = true) }
        val integrationsTitle = stringResource(R.string.melodic_integrations_title)
        val integrationsMatches = needle.isEmpty() || listOf(
            integrationsTitle,
            stringResource(R.string.melodic_integrations_account_section),
            stringResource(R.string.account_integrations),
            stringResource(R.string.listen_as),
            stringResource(R.string.youtube_premium_audio),
            "integraciones",
            "integrations",
            "youtube music",
            "spotify",
            "discord",
            "listenbrainz",
            "servidor",
            "server",
            "subsonic",
            "opensubsonic",
            "navidrome",
            "flac",
            "música",
            "musica",
            "scrobbling",
            "replay",
            "copia de seguridad",
            "backup",
            "drive",
            "google",
        ).any { it.contains(needle, ignoreCase = true) }
        val appBehaviorTitle = stringResource(R.string.melodic_app_behavior_title)
        val appBehaviorMatches = needle.isEmpty() || listOf(
            appBehaviorTitle,
            stringResource(R.string.melodic_app_behavior_perf_language),
            stringResource(R.string.high_performance_mode),
            stringResource(R.string.refresh_rate),
            stringResource(R.string.app_language),
            stringResource(R.string.melodic_app_behavior_network_data),
            stringResource(R.string.melodic_offline_mode),
            stringResource(R.string.melodic_data_saver),
            stringResource(R.string.melodic_proxy),
            "hz",
            "fps",
            "idioma",
            "language",
            "offline",
            "sin conexión",
            "ahorro de datos",
            "data saver",
            "proxy",
            "socks",
            "http",
        ).any { it.contains(needle, ignoreCase = true) }
        val aboutTitle = stringResource(R.string.settings_category_about)
        val searchEntries = if (needle.isEmpty()) {
            emptyList()
        } else {
            val entries = listOf(
                // Sound Engine
                MelodicSearchEntry(stringResource(R.string.equalizer), soundEngineTitle, listOf("eq", "bandas", "bands"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.melodic_sound_engine_effects), soundEngineTitle, listOf("fx", "stage", "mixer", "dolby"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.dolby_atmos), soundEngineTitle, listOf("spatial", "atmos"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.melodic_sound_engine_transition), soundEngineTitle, listOf("crossfade", "automix", "gapless"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.crossfade), soundEngineTitle, listOf("fundido", "fade"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.automix), soundEngineTitle, listOf("mix", "bpm", "dj"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.melodic_sound_engine_dac), soundEngineTitle, listOf("bit perfect", "usb", "dac"), onOpenSoundEngine),
                MelodicSearchEntry(stringResource(R.string.bit_perfect_output), soundEngineTitle, listOf("dac", "usb", "lossless"), onOpenSoundEngine),
                // Audio Quality
                MelodicSearchEntry(stringResource(R.string.on_wifi), audioQualityTitle, listOf("wifi", "wi-fi", "calidad", "quality"), onOpenAudioQuality),
                MelodicSearchEntry(stringResource(R.string.on_mobile_data), audioQualityTitle, listOf("datos móviles", "mobile data", "cellular"), onOpenAudioQuality),
                MelodicSearchEntry(stringResource(R.string.direct_source_stream), audioQualityTitle, listOf("lossless", "flac"), onOpenAudioQuality),
                MelodicSearchEntry(stringResource(R.string.source), audioQualityTitle, listOf("jiosaavn", "webdav", "smb", "addon"), onOpenAudioQuality),
                // Playback
                MelodicSearchEntry(stringResource(R.string.melodic_playback_keep_playing), playbackTitle, listOf("background", "segundo plano"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.melodic_playback_resume_bluetooth), playbackTitle, listOf("bluetooth", "auriculares", "headphones"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.melodic_playback_pause_mute), playbackTitle, listOf("mute", "silenciar"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.melodic_playback_save_state), playbackTitle, listOf("cola", "queue"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.skip_silence), playbackTitle, listOf("silencios"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.play_next_on_swipe), playbackTitle, listOf("swipe", "deslizar"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.dont_repeat_songs), playbackTitle, listOf("repeat", "repetir"), onOpenPlayback),
                MelodicSearchEntry(stringResource(R.string.skip_unplayable_tracks), playbackTitle, listOf("unplayable", "saltar"), onOpenPlayback),
                // Canvas & Lyrics
                MelodicSearchEntry(stringResource(R.string.cover_animation), canvasAndLyricsTitle, listOf("transición", "portada", "canvas"), onOpenCanvasAndLyrics),
                MelodicSearchEntry(stringResource(R.string.canvas_providers), canvasAndLyricsTitle, listOf("spotify", "apple", "tidal"), onOpenCanvasAndLyrics),
                MelodicSearchEntry(stringResource(R.string.lyrics_sources), canvasAndLyricsTitle, listOf("letras", "lrclib", "musixmatch"), onOpenCanvasAndLyrics),
                MelodicSearchEntry(stringResource(R.string.translation_language), canvasAndLyricsTitle, listOf("traducir", "translate"), onOpenCanvasAndLyrics),
                MelodicSearchEntry(stringResource(R.string.lyrics_font), canvasAndLyricsTitle, listOf("fuente", "font"), onOpenCanvasAndLyrics),
                MelodicSearchEntry(stringResource(R.string.floating_lyrics), canvasAndLyricsTitle, listOf("flotantes", "overlay"), onOpenCanvasAndLyrics),
                // Personalization
                MelodicSearchEntry(stringResource(R.string.app_icon), personalizationTitle, listOf("icono", "icon"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.theme), personalizationTitle, listOf("oscuro", "claro", "dark", "light"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.accent_color), personalizationTitle, listOf("color", "acento"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.player_theme), personalizationTitle, listOf("reproductor", "player"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.hide_volume_bar), personalizationTitle, listOf("volumen", "volume"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.show_listen_together_button), personalizationTitle, listOf("escuchar juntos", "listen together"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.melodic_gestures_title), personalizationTitle, listOf("gestos", "swipe"), onOpenPersonalization),
                MelodicSearchEntry(stringResource(R.string.home_content_settings_title), personalizationTitle, listOf("inicio", "portadas", "videos", "editorial"), onOpenPersonalization),
                // Storage
                MelodicSearchEntry(stringResource(R.string.song_cache_limit), storageTitle, listOf("cache", "caché"), onOpenStorage),
                MelodicSearchEntry(stringResource(R.string.clear_song_cache), storageTitle, listOf("cache", "caché", "limpiar"), onOpenStorage),
                MelodicSearchEntry(stringResource(R.string.download_quality), storageTitle, listOf("descargas", "downloads", "offline"), onOpenStorage),
                MelodicSearchEntry(stringResource(R.string.download_wifi_only), storageTitle, listOf("wifi", "descargas"), onOpenStorage),
                MelodicSearchEntry(stringResource(R.string.local_music_folder), storageTitle, listOf("música local", "local music"), onOpenStorage),
                // Device connection
                MelodicSearchEntry(stringResource(R.string.listen_together), deviceConnectionTitle, listOf("party", "fiesta", "jam", "dispositivos"), onOpenDeviceConnection),
                // Integrations
                MelodicSearchEntry(stringResource(R.string.youtube_music_account), integrationsTitle, listOf("youtube", "cuenta", "account"), onOpenIntegrations),
                MelodicSearchEntry(stringResource(R.string.spotify), integrationsTitle, listOf("spotify"), onOpenIntegrations),
                MelodicSearchEntry("Discord", integrationsTitle, listOf("rpc", "rich presence"), onOpenIntegrations),
                MelodicSearchEntry(stringResource(R.string.scrobbling), integrationsTitle, listOf("listenbrainz", "last.fm", "lastfm"), onOpenIntegrations),
                MelodicSearchEntry(stringResource(R.string.melodic_server_title), integrationsTitle, listOf("subsonic", "navidrome", "servidor"), onOpenIntegrations),
                MelodicSearchEntry(stringResource(R.string.melodic_integrations_backup_replay), integrationsTitle, listOf("drive", "backup", "copia", "replay"), onOpenIntegrations),
                // App behavior
                MelodicSearchEntry(stringResource(R.string.high_performance_mode), appBehaviorTitle, listOf("rendimiento", "performance"), onOpenAppBehavior),
                MelodicSearchEntry(stringResource(R.string.refresh_rate), appBehaviorTitle, listOf("hz", "fps"), onOpenAppBehavior),
                MelodicSearchEntry(stringResource(R.string.app_language), appBehaviorTitle, listOf("idioma", "language"), onOpenAppBehavior),
                MelodicSearchEntry(stringResource(R.string.melodic_offline_mode), appBehaviorTitle, listOf("offline", "sin conexión"), onOpenAppBehavior),
                MelodicSearchEntry(stringResource(R.string.melodic_data_saver), appBehaviorTitle, listOf("ahorro de datos", "data saver"), onOpenAppBehavior),
                MelodicSearchEntry(stringResource(R.string.melodic_proxy), appBehaviorTitle, listOf("proxy", "socks", "http"), onOpenAppBehavior),
                // About
                MelodicSearchEntry(stringResource(R.string.about_whats_new), aboutTitle, listOf("novedades", "whats new"), onOpenAbout),
                MelodicSearchEntry(stringResource(R.string.about_check_updates), aboutTitle, listOf("actualizaciones", "updates"), onOpenAbout),
                MelodicSearchEntry(stringResource(R.string.about_licenses), aboutTitle, listOf("licencias", "gpl", "mit"), onOpenAbout),
                MelodicSearchEntry(stringResource(R.string.dev_playground_title), aboutTitle, listOf("github", "issues", "desarrolladores"), onOpenAbout),
            )
            entries.filter { entry ->
                entry.title.contains(needle, ignoreCase = true) ||
                    entry.category.contains(needle, ignoreCase = true) ||
                    entry.keywords.any { it.contains(needle, ignoreCase = true) }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = ExpandedHeaderHeight + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
        ) {
            if (needle.isNotEmpty()) {
                if (searchEntries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.melodic_settings_no_results),
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                    )
                } else {
                    val resultShape = RoundedCornerShape(24.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(resultShape)
                            .background(palette.cardBg)
                            .border(0.75.dp, palette.border, resultShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        searchEntries.forEachIndexed { index, entry ->
                            if (index > 0) {
                                HorizontalDivider(color = palette.border, thickness = 1.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = entry.onClick)
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        color = palette.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = entry.category,
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.BarChart,
                    title = soundEngineTitle,
                    onClick = onOpenSoundEngine,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = audioQualityTitle,
                    onClick = onOpenAudioQuality,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.PlayArrow,
                    title = playbackTitle,
                    onClick = onOpenPlayback,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    iconRes = R.drawable.ic_lucide_square_padding_bottom,
                    title = canvasAndLyricsTitle,
                    onClick = onOpenCanvasAndLyrics,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    iconRes = R.drawable.ic_lucide_palette,
                    title = personalizationTitle,
                    onClick = onOpenPersonalization,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = SfIcons.Storage,
                    title = storageTitle,
                    onClick = onOpenStorage,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Outlined.Devices,
                    title = deviceConnectionTitle,
                    onClick = onOpenDeviceConnection,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.Extension,
                    title = integrationsTitle,
                    onClick = onOpenIntegrations,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    iconRes = R.drawable.ic_lucide_wrench,
                    title = appBehaviorTitle,
                    onClick = onOpenAppBehavior,
                )
                Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    iconRes = R.drawable.ic_lucide_info,
                    title = aboutTitle,
                    onClick = onOpenAbout,
                )
            }
        }

        // Collapsible / pinned header.
        MelodicSettingsCollapsibleHeader(
            signedIn = signedIn,
            account = account,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onAvatarClick = onAvatarClick,
            collapseFractionProvider = { collapseFraction },
            palette = palette,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(2f),
        )
    }
}

@Composable
private fun MelodicSettingsCollapsibleHeader(
    signedIn: Boolean,
    account: Account?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAvatarClick: () -> Unit,
    collapseFractionProvider: () -> Float,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val expandedSearchTopPx = remember(density) { with(density) { 64.dp.toPx() } }
    val collapsedSearchTopPx = remember(density) { with(density) { 8.dp.toPx() } }
    val titleTravelPx = remember(density) { with(density) { 18.dp.toPx() } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ExpandedHeaderHeight),
    ) {
        // Compact header backdrop + soft bottom scrim that fades in as the user scrolls.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val f = collapseFractionProvider()
                    alpha = ((f - 0.15f) / 0.65f).coerceIn(0f, 1f)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CollapsedHeaderHeight)
                    .background(palette.background),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.background,
                                palette.background.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )
        }

        // Circular user avatar + "Configuración" title aligned horizontally on the same row.
        val avatarUrl = account?.thumbnailUrl?.takeIf { signedIn && it.isNotBlank() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        val f = collapseFractionProvider()
                        val scale = 1f - 0.05f * f
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(1.dp, palette.border, CircleShape)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarUrl != null) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = SfIcons.Person,
                        contentDescription = null,
                        tint = palette.textPrimary.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Large bold "Configuración" title — fades and slides up on scroll.
            Text(
                text = stringResource(R.string.melodic_settings_title),
                color = palette.textPrimary,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        val f = collapseFractionProvider()
                        alpha = (1f - f * 1.6f).coerceIn(0f, 1f)
                        translationY = -titleTravelPx * f
                        val scale = 1f - 0.04f * f
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }

        // Pill search bar — rises and docks next to the avatar when scrolled.
        val currentFraction = collapseFractionProvider()
        val searchStartPadding = lerp(20.dp, 72.dp, currentFraction)
        MelodicSettingsSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.melodic_settings_search_hint),
            palette = palette,
            modifier = Modifier
                .fillMaxWidth()
                .offset {
                    val f = collapseFractionProvider()
                    val y = expandedSearchTopPx + (collapsedSearchTopPx - expandedSearchTopPx) * f
                    IntOffset(0, y.roundToInt())
                }
                .padding(start = searchStartPadding, end = 20.dp),
        )
    }
}

@Composable
private fun MelodicSettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .height(46.dp)
            .clip(CircleShape)
            .background(palette.searchBg)
            .border(0.75.dp, palette.border, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = placeholder,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    color = palette.textPrimary,
                ),
                cursorBrush = SolidColor(palette.textPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private data class MelodicSearchEntry(
    val title: String,
    val category: String,
    val keywords: List<String>,
    val onClick: () -> Unit,
)

@Composable
private fun MelodicSettingsCategoryCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.iconCircleBg),
            contentAlignment = Alignment.Center,
        ) {
            when {
                iconRes != null -> Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
