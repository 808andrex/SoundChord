package com.music.bitchord.ui.melodic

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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

private val ExpandedHeaderHeight = 166.dp
private val CollapsedHeaderHeight = 62.dp
private val CollapseDistance = 104.dp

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
        val aboutMatches = needle.isEmpty() || listOf(
            aboutTitle,
            stringResource(R.string.about_version_label),
            stringResource(R.string.about_whats_new),
            stringResource(R.string.about_check_updates),
            stringResource(R.string.about_auto_updates),
            stringResource(R.string.about_join_community),
            stringResource(R.string.about_star_github),
            stringResource(R.string.about_source_code),
            stringResource(R.string.about_base_project),
            stringResource(R.string.about_report_issue),
            stringResource(R.string.dev_playground_title),
            "soundchord",
            "bitchord",
            "808andrex",
            "github",
            "gpl",
            "versión",
            "version",
            "novedades",
            "actualizaciones",
            "updates",
        ).any { it.contains(needle, ignoreCase = true) }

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
            var hasPreviousCard = false
            if (soundEngineMatches) {
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.BarChart,
                    title = soundEngineTitle,
                    onClick = onOpenSoundEngine,
                )
                hasPreviousCard = true
            }
            if (audioQualityMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = audioQualityTitle,
                    onClick = onOpenAudioQuality,
                )
                hasPreviousCard = true
            }
            if (playbackMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.PlayArrow,
                    title = playbackTitle,
                    onClick = onOpenPlayback,
                )
                hasPreviousCard = true
            }
            if (canvasAndLyricsMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = canvasAndLyricsTitle,
                    onClick = onOpenCanvasAndLyrics,
                )
                hasPreviousCard = true
            }
            if (personalizationMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.Palette,
                    title = personalizationTitle,
                    onClick = onOpenPersonalization,
                )
                hasPreviousCard = true
            }
            if (storageMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = SfIcons.Storage,
                    title = storageTitle,
                    onClick = onOpenStorage,
                )
                hasPreviousCard = true
            }
            if (integrationsMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.Extension,
                    title = integrationsTitle,
                    onClick = onOpenIntegrations,
                )
                hasPreviousCard = true
            }
            if (appBehaviorMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = SfIcons.Performance,
                    title = appBehaviorTitle,
                    onClick = onOpenAppBehavior,
                )
                hasPreviousCard = true
            }
            if (aboutMatches) {
                if (hasPreviousCard) Spacer(Modifier.height(10.dp))
                MelodicSettingsCategoryCard(
                    icon = Icons.Rounded.Info,
                    title = aboutTitle,
                    onClick = onOpenAbout,
                )
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(640.dp),
            )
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
    val expandedSearchTopPx = remember(density) { with(density) { 108.dp.toPx() } }
    val collapsedSearchTopPx = remember(density) { with(density) { 8.dp.toPx() } }
    val titleTravelPx = remember(density) { with(density) { 22.dp.toPx() } }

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

        // Circular user avatar on the top-left (remains pinned at the top-left).
        val avatarUrl = account?.thumbnailUrl?.takeIf { signedIn && it.isNotBlank() }
        Box(
            modifier = Modifier
                .padding(start = 20.dp, top = 11.dp)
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

        // Large bold "Configuración" title — fades and slides up on scroll.
        Text(
            text = stringResource(R.string.melodic_settings_title),
            color = palette.textPrimary,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = 60.dp)
                .graphicsLayer {
                    val f = collapseFractionProvider()
                    alpha = (1f - f * 1.6f).coerceIn(0f, 1f)
                    translationY = -titleTravelPx * f
                    val scale = 1f - 0.04f * f
                    scaleX = scale
                    scaleY = scale
                },
        )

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

@Composable
private fun MelodicSettingsCategoryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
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
