package com.music.bitchord.ui.melodic

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.translationLanguageName
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.CanvasProvider
import com.music.bitchord.data.settings.LyricsAnimationStyle
import com.music.bitchord.ui.components.CanvasProvidersDialog
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.LyricsAnimationSheet
import com.music.bitchord.ui.components.LyricsFontCard
import com.music.bitchord.ui.components.labelRes
import com.music.bitchord.ui.icons.SfIcons
import java.util.Locale

/**
 * Canvas & Lyrics settings screen matching [MelodicPlaybackScreen]'s card layout,
 * circular icon badges, and back button.
 */
@Composable
fun MelodicCanvasLyricsScreen(
    onBack: () -> Unit,
    onOpenCoverAnimation: () -> Unit,
    onEditSignatureApi: () -> Unit,
    onSpotifyCanvasAuth: () -> Unit,
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = rememberMelodicSettingsPalette()

    val coverSlide by AppSettings.coverSlideAnimation.collectAsStateWithLifecycle()
    val coverFluid by AppSettings.coverFluidAnimation.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val canvasProviderOrder by AppSettings.canvasProviderOrder.collectAsStateWithLifecycle()
    val enabledCanvasProviders by AppSettings.enabledCanvasProviders.collectAsStateWithLifecycle()
    val sharperAnimatedCovers by AppSettings.sharperAnimatedCovers.collectAsStateWithLifecycle()
    val keepAnimatedCovers by AppSettings.keepAnimatedCovers.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()

    val hideLyricsPreview by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val lyricsAnimationStyle by AppSettings.lyricsAnimationStyle.collectAsStateWithLifecycle()
    val romanizationAsPrimary by AppSettings.romanizationAsPrimary.collectAsStateWithLifecycle()
    val floatingLyrics by AppSettings.floatingLyrics.collectAsStateWithLifecycle()

    var showCanvasProvidersDialog by remember { mutableStateOf(false) }
    var showLyricsAnimationSheet by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        if (Settings.canDrawOverlays(context)) {
            AppSettings.setFloatingLyrics(true)
        }
    }
    val toggleFloatingLyrics: (Boolean) -> Unit = { enable ->
        if (!enable) {
            AppSettings.setFloatingLyrics(false)
        } else if (Settings.canDrawOverlays(context)) {
            AppSettings.setFloatingLyrics(true)
        } else {
            showOverlayPermissionDialog = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
                .border(1.dp, palette.border, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.settings_canvas_and_lyrics),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Group 1 — Canvas
        CanvasSectionTitle(stringResource(R.string.settings_group_cover_canvas))
        Spacer(Modifier.height(10.dp))
        CanvasCard {
            val coverAnimationValue = stringResource(
                when {
                    !coverSlide -> R.string.cover_animation_disabled
                    coverFluid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> R.string.cover_animation_fluid
                    else -> R.string.cover_animation_slide
                },
            )
            CanvasActionRow(
                icon = SfIcons.Animation,
                title = stringResource(R.string.cover_animation),
                subtitle = coverAnimationValue,
                onClick = {
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_COVER_ANIMATION_MENU)
                    onOpenCoverAnimation()
                },
            )
            if (fullBleedArtwork) {
                CanvasDivider()
                CanvasSwitchRow(
                    icon = SfIcons.Video,
                    title = stringResource(R.string.animated_cover_art),
                    subtitle = stringResource(R.string.animated_cover_art_subtitle),
                    checked = animatedCanvas,
                    onCheckedChange = AppSettings::setAnimatedCanvas,
                )
                if (animatedCanvas) {
                    CanvasDivider()
                    CanvasSwitchRow(
                        icon = SfIcons.SignalCellularAlt,
                        title = stringResource(R.string.play_animated_cover_over_cellular),
                        subtitle = stringResource(R.string.play_animated_cover_over_cellular_subtitle),
                        checked = canvasOverCellular,
                        onCheckedChange = AppSettings::setCanvasOverCellular,
                    )
                    CanvasDivider()
                    val canvasProvidersSummary = canvasProviderOrder
                        .filter { it in enabledCanvasProviders && it != CanvasProvider.TIDAL }
                        .joinToString(" → ") { context.getString(it.labelRes()) }
                        .ifEmpty { stringResource(R.string.no_canvas_providers_enabled) }
                    CanvasActionRow(
                        icon = SfIcons.Tune,
                        title = stringResource(R.string.canvas_providers),
                        subtitle = canvasProvidersSummary,
                        onClick = { showCanvasProvidersDialog = true },
                    )
                    CanvasDivider()
                    CanvasSwitchRow(
                        icon = SfIcons.Video,
                        title = stringResource(R.string.sharper_animated_covers),
                        subtitle = stringResource(R.string.sharper_animated_covers_subtitle),
                        checked = sharperAnimatedCovers,
                        onCheckedChange = AppSettings::setSharperAnimatedCovers,
                    )
                    CanvasDivider()
                    CanvasSwitchRow(
                        icon = SfIcons.Storage,
                        title = stringResource(R.string.keep_animated_covers),
                        subtitle = stringResource(R.string.keep_animated_covers_subtitle),
                        checked = keepAnimatedCovers,
                        onCheckedChange = AppSettings::setKeepAnimatedCovers,
                    )
                }
            }
            CanvasDivider()
            CanvasActionRow(
                icon = SfIcons.Key,
                title = stringResource(R.string.integrate_spotify_canvas),
                subtitle = stringResource(R.string.spotify_canvas_settings_subtitle),
                onClick = onSpotifyCanvasAuth,
            )
            CanvasDivider()
            CanvasSwitchRow(
                icon = SfIcons.Draw,
                title = stringResource(R.string.artist_signatures),
                subtitle = stringResource(R.string.artist_signatures_subtitle),
                checked = signatureApiEnabled,
                onCheckedChange = AppSettings::setSignatureApiEnabled,
            )
            if (signatureApiEnabled) {
                CanvasDivider()
                CanvasActionRow(
                    icon = SfIcons.Language,
                    title = stringResource(R.string.artist_signatures_url),
                    subtitle = signatureApiUrl.ifBlank { stringResource(R.string.artist_signatures_unconfigured) },
                    onClick = onEditSignatureApi,
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Group 2 — Lyrics
        CanvasSectionTitle(stringResource(R.string.settings_group_lyrics_translation))
        Spacer(Modifier.height(10.dp))
        LyricsFontCard()
        Spacer(Modifier.height(12.dp))
        CanvasCard {
            val setLyricsHidden: (Boolean) -> Unit = { hide ->
                AppSettings.markFeatureSeen(AppSettings.FEATURE_HIDE_LYRICS_PREVIEW)
                AppSettings.setHideLyricsPreview(hide)
            }
            CanvasSwitchRow(
                icon = SfIcons.VisibilityOff,
                title = stringResource(R.string.hide_lyrics_preview),
                subtitle = stringResource(R.string.hide_lyrics_preview_subtitle),
                checked = hideLyricsPreview,
                onCheckedChange = setLyricsHidden,
            )
            CanvasDivider()
            CanvasSwitchRow(
                icon = SfIcons.BlurOn,
                title = stringResource(R.string.blur_unfocused_lyrics),
                subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                checked = lyricsBlur,
                onCheckedChange = AppSettings::setLyricsBlur,
            )
            CanvasDivider()
            CanvasActionRow(
                icon = SfIcons.Language,
                title = stringResource(R.string.lyrics_sources),
                subtitle = lyricsSources
                    .sortedBy { it.ordinal }
                    .joinToString(", ") { it.label }
                    .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                onClick = onLyricsSources,
            )
            CanvasDivider()
            val translationSubtitle = if (translationLanguage.isBlank()) {
                stringResource(R.string.translation_language_subtitle)
            } else {
                translationLanguageName(
                    translationLanguage,
                    AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                )
            }
            CanvasActionRow(
                icon = SfIcons.Translate,
                title = stringResource(R.string.translation_language),
                subtitle = translationSubtitle,
                onClick = onTranslationLanguage,
            )
            CanvasDivider()
            CanvasActionRow(
                icon = SfIcons.Animation,
                title = stringResource(R.string.lyrics_animation_style),
                subtitle = stringResource(
                    when (lyricsAnimationStyle) {
                        LyricsAnimationStyle.FLUID -> R.string.lyrics_animation_fluid
                        LyricsAnimationStyle.GENTLE -> R.string.lyrics_animation_gentle
                        LyricsAnimationStyle.BASIC -> R.string.lyrics_animation_basic
                        LyricsAnimationStyle.SIMPLE -> R.string.lyrics_animation_simple
                    },
                ),
                onClick = { showLyricsAnimationSheet = true },
            )
            CanvasDivider()
            CanvasSwitchRow(
                icon = SfIcons.Translate,
                title = stringResource(R.string.romanization_as_primary),
                subtitle = stringResource(R.string.romanization_as_primary_subtitle),
                checked = romanizationAsPrimary,
                onCheckedChange = AppSettings::setRomanizationAsPrimary,
            )
            CanvasDivider()
            CanvasSwitchRow(
                icon = SfIcons.Fullscreen,
                title = stringResource(R.string.floating_lyrics),
                subtitle = stringResource(R.string.floating_lyrics_subtitle),
                checked = floatingLyrics,
                onCheckedChange = toggleFloatingLyrics,
            )
        }
    }

    if (showCanvasProvidersDialog) {
        CanvasProvidersDialog(
            onDismiss = { showCanvasProvidersDialog = false },
        )
    }

    if (showLyricsAnimationSheet) {
        LyricsAnimationSheet(
            onDismiss = { showLyricsAnimationSheet = false },
        )
    }

    if (showOverlayPermissionDialog) {
        MelodicConfirmationSheet(
            title = stringResource(R.string.floating_lyrics_permission_title),
            description = stringResource(R.string.floating_lyrics_permission_message),
            confirmLabel = stringResource(R.string.open_overlay_settings),
            onConfirm = {
                showOverlayPermissionDialog = false
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.fromParts("package", context.packageName, null),
                )
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                overlayPermissionLauncher.launch(
                    intent.takeIf { it.resolveActivity(context.packageManager) != null } ?: fallback,
                )
            },
            onDismiss = { showOverlayPermissionDialog = false },
            destructive = false,
        )
    }
}

@Composable
private fun CanvasSectionTitle(text: String) {
    val palette = rememberMelodicSettingsPalette()
    Text(
        text = text,
        color = palette.textPrimary.copy(alpha = 0.72f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun CanvasCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun CanvasDivider() {
    val palette = rememberMelodicSettingsPalette()
    HorizontalDivider(
        color = palette.border,
        thickness = 1.dp,
    )
}

@Composable
private fun CanvasSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(vertical = 12.dp),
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
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun CanvasActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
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
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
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

/**
 * Cover transition subpage ([SettingsChoiceKind.COVER_ANIMATION]) using the
 * unified Settings card layout, circular icon badges, and back button.
 */
@Composable
fun MelodicCoverTransitionScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val slide by AppSettings.coverSlideAnimation.collectAsStateWithLifecycle()
    val fluid by AppSettings.coverFluidAnimation.collectAsStateWithLifecycle()
    val mixOnly by AppSettings.coverMixOnlyEffects.collectAsStateWithLifecycle()
    val durationMs by AppSettings.coverTransitionDurationMs.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
                .border(1.dp, palette.border, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.cover_animation),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        CanvasSectionTitle(stringResource(R.string.cover_transition_section))
        Spacer(Modifier.height(10.dp))
        CanvasCard {
            CanvasSwitchRow(
                icon = SfIcons.Animation,
                title = stringResource(R.string.cover_animation_enabled),
                subtitle = stringResource(R.string.cover_animation_enabled_subtitle),
                checked = slide,
                onCheckedChange = {
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_COVER_ANIM_SLIDE)
                    AppSettings.setCoverSlideAnimation(it)
                },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                CanvasDivider()
                CanvasSwitchRow(
                    icon = SfIcons.Waves,
                    title = stringResource(R.string.fluid_cover_effect),
                    subtitle = stringResource(if (slide) R.string.fluid_cover_effect_subtitle else R.string.cover_fluid_locked),
                    checked = fluid,
                    enabled = slide,
                    onCheckedChange = {
                        if (!slide) return@CanvasSwitchRow
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_COVER_ANIM_FLUID)
                        AppSettings.setCoverFluidAnimation(it)
                    },
                )
            }
            CanvasDivider()
            CanvasSwitchRow(
                icon = SfIcons.AutoAwesome,
                title = stringResource(R.string.animate_only_during_mix),
                subtitle = stringResource(if (slide) R.string.animate_only_during_mix_subtitle else R.string.cover_fluid_locked),
                checked = mixOnly,
                enabled = slide,
                onCheckedChange = {
                    if (!slide) return@CanvasSwitchRow
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_COVER_ANIM_AUTOMIX)
                    AppSettings.setCoverMixOnlyEffects(it)
                },
            )
            CanvasDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (slide) 1f else 0.45f)
                    .padding(top = 12.dp, bottom = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            imageVector = SfIcons.Animation,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.cover_transition_duration),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f s", durationMs / 1000f),
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = durationMs.toFloat(),
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw / 500f) * 500f).toInt().coerceIn(500, 3000)
                        AppSettings.setCoverTransitionDurationMs(snapped)
                    },
                    valueRange = 500f..3000f,
                    steps = 4,
                    enabled = slide,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.textPrimary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier.padding(start = 52.dp),
                )
            }
        }
    }
}
