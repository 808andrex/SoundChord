package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.auth.clearSpotifyWebSession
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.spotify_logo
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

private val IntegrationDangerRed = Color(0xFFF07A70)

/**
 * Integrations settings screen for SoundChord, styled after Mochy Music
 * (#1A1A1A cards, 24.dp corners, pill action buttons) and backed by SoundChord's
 * real account, scrobbling, and service callbacks.
 */
@Composable
fun MelodicIntegrationsScreen(
    signedIn: Boolean,
    account: Account?,
    channelName: String?,
    onSignIn: () -> Unit,
    onSwitchChannel: () -> Unit,
    onSignOut: () -> Unit,
    onOpenSpotify: () -> Unit,
    onOpenDiscord: () -> Unit,
    onOpenListenBrainzLogin: () -> Unit,
    onOpenLastfmLogin: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val youtubePremiumAudio by AppSettings.youtubePremiumAudio.collectAsStateWithLifecycle()
    val seenNewFeatures by AppSettings.seenNewFeatures.collectAsStateWithLifecycle()
    val youtubePremiumIsNew = AppSettings.FEATURE_YOUTUBE_PREMIUM_AUDIO !in seenNewFeatures

    val spotifyConnected by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    val discordToken by AppSettings.discordToken.collectAsStateWithLifecycle()
    val discordUsername by AppSettings.discordUsername.collectAsStateWithLifecycle()
    val discordRpcEnabled by AppSettings.discordRpcEnabled.collectAsStateWithLifecycle()

    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val listenBrainzPrimaryArtistOnly by AppSettings.listenBrainzPrimaryArtistOnly.collectAsStateWithLifecycle()

    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val lastfmPrimaryArtistOnly by AppSettings.lastfmPrimaryArtistOnly.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()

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
            text = stringResource(R.string.melodic_integrations_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Section: Google / YouTube Music Account
        Text(
            text = stringResource(R.string.melodic_integrations_account_section),
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        Spacer(Modifier.height(12.dp))

        IntegrationCardColumn(palette = palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = if (signedIn) onSwitchChannel else onSignIn)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!account?.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = account?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(0.75.dp, palette.border, CircleShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(palette.iconCircleBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SfIcons.Person,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account?.name
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = account?.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(
                                if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                            ),
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!signedIn) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (signedIn) {
                IntegrationDivider(palette)
                IntegrationActionRow(
                    icon = SfIcons.SwitchAccount,
                    title = stringResource(R.string.listen_as),
                    subtitle = channelName ?: stringResource(R.string.default_youtube_profile),
                    palette = palette,
                    onClick = onSwitchChannel,
                )
                IntegrationDivider(palette)
                IntegrationSwitchRow(
                    icon = SfIcons.AutoAwesome,
                    title = stringResource(R.string.youtube_premium_audio),
                    subtitle = stringResource(R.string.youtube_premium_audio_subtitle),
                    badge = stringResource(R.string.settings_badge_new).takeIf { youtubePremiumIsNew },
                    checked = youtubePremiumAudio,
                    onCheckedChange = { enabled ->
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_YOUTUBE_PREMIUM_AUDIO)
                        AppSettings.setYoutubePremiumAudio(enabled)
                    },
                    palette = palette,
                )
            }
        }

        if (signedIn) {
            Spacer(Modifier.height(10.dp))
            IntegrationPillButton(
                label = stringResource(R.string.sign_out),
                danger = true,
                palette = palette,
                onClick = onSignOut,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.account_profiles_help),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(26.dp))

        // Section: Spotify
        IntegrationSectionTitle(stringResource(R.string.spotify), palette)
        Spacer(Modifier.height(12.dp))
        IntegrationCardColumn(palette = palette) {
            IntegrationActionRow(
                iconPainter = painterResource(Res.drawable.spotify_logo),
                title = stringResource(R.string.spotify),
                subtitle = stringResource(
                    if (spotifyConnected.isNotBlank()) R.string.connected else R.string.tap_to_connect,
                ),
                palette = palette,
                onClick = onOpenSpotify,
            )
        }
        if (spotifyConnected.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            IntegrationPillButton(
                label = stringResource(R.string.spotify_disconnect),
                danger = true,
                palette = palette,
                onClick = {
                    clearSpotifyWebSession()
                    AppSettings.setSpotifySpdcToken("")
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        IntegrationFooterText(stringResource(R.string.spotify_connect_subtitle), palette)

        Spacer(Modifier.height(26.dp))

        // Section: Rich Presence (Discord)
        IntegrationSectionTitle(stringResource(R.string.rich_presence), palette)
        Spacer(Modifier.height(12.dp))
        IntegrationCardColumn(palette = palette) {
            IntegrationActionRow(
                icon = ImageVector.vectorResource(R.drawable.ic_discord),
                title = "Discord",
                subtitle = when {
                    discordToken.isEmpty() -> stringResource(R.string.tap_to_connect)
                    !discordRpcEnabled -> stringResource(R.string.connected_presence_off)
                    discordUsername.isNotEmpty() -> stringResource(R.string.sharing_as, discordUsername)
                    else -> stringResource(R.string.sharing_listens)
                },
                palette = palette,
                onClick = onOpenDiscord,
            )
        }
        Spacer(Modifier.height(10.dp))
        IntegrationFooterText(stringResource(R.string.rich_presence_footer), palette)

        Spacer(Modifier.height(26.dp))

        // Section: Scrobbling (ListenBrainz & Last.fm)
        IntegrationSectionTitle(stringResource(R.string.scrobbling), palette)
        Spacer(Modifier.height(12.dp))
        if (AppSettings.scrobblingAvailable) {
            IntegrationCardColumn(palette = palette) {
                IntegrationSwitchRow(
                    icon = SfIcons.Cloud,
                    title = "ListenBrainz",
                    subtitle = if (listenBrainzEnabled && listenBrainzToken.isNotBlank()) {
                        stringResource(R.string.connected)
                    } else {
                        stringResource(R.string.enter_token_to_enable)
                    },
                    checked = listenBrainzEnabled,
                    onCheckedChange = { checked ->
                        if (checked && listenBrainzToken.isBlank()) {
                            onOpenListenBrainzLogin()
                        } else {
                            AppSettings.setListenBrainzEnabled(checked)
                        }
                    },
                    onRowClick = onOpenListenBrainzLogin,
                    palette = palette,
                )
                if (listenBrainzEnabled && listenBrainzToken.isNotBlank()) {
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = SfIcons.GraphicEq,
                        title = stringResource(R.string.scrobble_primary_artist_only),
                        subtitle = stringResource(R.string.scrobble_primary_artist_only_subtitle),
                        checked = listenBrainzPrimaryArtistOnly,
                        onCheckedChange = AppSettings::setListenBrainzPrimaryArtistOnly,
                        palette = palette,
                    )
                }

                IntegrationDivider(palette)

                IntegrationSwitchRow(
                    icon = SfIcons.History,
                    title = "Last.fm",
                    subtitle = if (lastfmSessionKey.isNotBlank()) {
                        stringResource(R.string.signed_in_as, lastfmUsername)
                    } else {
                        stringResource(R.string.tap_to_sign_in)
                    },
                    checked = lastfmEnabled,
                    onCheckedChange = { checked ->
                        if (checked && lastfmSessionKey.isBlank()) {
                            onOpenLastfmLogin()
                        } else {
                            AppSettings.setLastfmEnabled(checked)
                        }
                    },
                    onRowClick = {
                        if (lastfmSessionKey.isBlank()) {
                            onOpenLastfmLogin()
                        } else {
                            AppSettings.setLastfmEnabled(!lastfmEnabled)
                        }
                    },
                    palette = palette,
                )
                if (lastfmEnabled && lastfmSessionKey.isNotBlank()) {
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = SfIcons.GraphicEq,
                        title = stringResource(R.string.scrobble_tracks),
                        subtitle = stringResource(R.string.scrobble_tracks_subtitle),
                        checked = lastfmScrobbleEnabled,
                        onCheckedChange = AppSettings::setLastfmScrobbleEnabled,
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = SfIcons.GraphicEq,
                        title = stringResource(R.string.scrobble_primary_artist_only),
                        subtitle = stringResource(R.string.scrobble_primary_artist_only_subtitle),
                        checked = lastfmPrimaryArtistOnly,
                        onCheckedChange = AppSettings::setLastfmPrimaryArtistOnly,
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSwitchRow(
                        icon = SfIcons.GraphicEq,
                        title = stringResource(R.string.now_playing),
                        subtitle = stringResource(R.string.lastfm_now_playing_subtitle),
                        checked = lastfmNowPlayingEnabled,
                        onCheckedChange = AppSettings::setLastfmNowPlaying,
                        palette = palette,
                    )
                }
            }

            if (lastfmSessionKey.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                IntegrationPillButton(
                    label = stringResource(R.string.sign_out),
                    danger = true,
                    palette = palette,
                    onClick = {
                        AppSettings.setLastfmSessionKey("")
                        AppSettings.setLastfmUsername("")
                        AppSettings.setLastfmEnabled(false)
                        AppSettings.setLastfmScrobbleEnabled(false)
                        AppSettings.setLastfmNowPlaying(false)
                    },
                )
            }

            Spacer(Modifier.height(10.dp))
            IntegrationFooterText(stringResource(R.string.scrobbling_footer), palette)

            if (lastfmEnabled && lastfmSessionKey.isNotBlank()) {
                Spacer(Modifier.height(22.dp))
                IntegrationSectionTitle(stringResource(R.string.scrobble_timing), palette)
                Spacer(Modifier.height(12.dp))
                IntegrationCardColumn(palette = palette) {
                    IntegrationSliderRow(
                        title = stringResource(R.string.min_song_duration),
                        subtitle = stringResource(R.string.min_song_duration_subtitle),
                        valueLabel = "${scrobbleMinDuration}s",
                        value = scrobbleMinDuration.toFloat(),
                        valueRange = 15f..120f,
                        onValueChange = { AppSettings.setScrobbleMinDuration(it.roundToInt()) },
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSliderRow(
                        title = stringResource(R.string.scrobble_delay),
                        subtitle = stringResource(R.string.scrobble_delay_subtitle),
                        valueLabel = "${(scrobbleDelayPercent * 100).roundToInt()}%",
                        value = scrobbleDelayPercent,
                        valueRange = 0.1f..1.0f,
                        onValueChange = { AppSettings.setScrobbleDelayPercent(it) },
                        palette = palette,
                    )
                    IntegrationDivider(palette)
                    IntegrationSliderRow(
                        title = stringResource(R.string.max_delay),
                        subtitle = stringResource(R.string.max_delay_subtitle),
                        valueLabel = "${scrobbleDelaySeconds}s",
                        value = scrobbleDelaySeconds.toFloat(),
                        valueRange = 30f..300f,
                        onValueChange = { AppSettings.setScrobbleDelaySeconds(it.roundToInt()) },
                        palette = palette,
                    )
                }
            }
        } else {
            IntegrationCardColumn(palette = palette) {
                IntegrationDisabledRow(
                    icon = SfIcons.Cloud,
                    title = "ListenBrainz",
                    subtitle = stringResource(R.string.back_in_future_version),
                    palette = palette,
                )
                IntegrationDivider(palette)
                IntegrationDisabledRow(
                    icon = SfIcons.History,
                    title = "Last.fm",
                    subtitle = stringResource(R.string.back_in_future_version),
                    palette = palette,
                )
            }
            Spacer(Modifier.height(10.dp))
            IntegrationFooterText(stringResource(R.string.scrobbling_paused_footer), palette)
        }
    }
}

@Composable
private fun IntegrationSectionTitle(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun IntegrationFooterText(text: String, palette: MelodicSettingsPalette) {
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun IntegrationCardColumn(
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
private fun IntegrationDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 2.dp),
        thickness = 0.75.dp,
        color = palette.border,
    )
}

@Composable
private fun IntegrationActionRow(
    title: String,
    subtitle: String?,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.iconCircleBg),
            contentAlignment = Alignment.Center,
        ) {
            if (iconPainter != null) {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(20.dp),
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }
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
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun IntegrationDisabledRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    palette: MelodicSettingsPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = 0.45f }
            .padding(vertical = 10.dp),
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
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun IntegrationSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: MelodicSettingsPalette,
    badge: String? = null,
    onRowClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (onRowClick != null) onRowClick() else onCheckedChange(!checked)
            }
            .padding(vertical = 10.dp),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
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
        )
    }
}

@Composable
private fun IntegrationPillButton(
    label: String,
    onClick: () -> Unit,
    palette: MelodicSettingsPalette,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = if (danger) IntegrationDangerRed else palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun IntegrationSliderRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    palette: MelodicSettingsPalette,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val sliderHeight = 28.dp
    val pillPx = with(density) { sliderHeight.toPx() }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val currentOnChange by rememberUpdatedState(onValueChange)
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val settledFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val trackColor = if (palette.isLight) Color(0xFFD1D1D6) else Color(0xFF3A3A3C)
    val fillColor = if (palette.isLight) Color(0xFF111113) else Color.White
    val gripColor = if (palette.isLight) Color.White.copy(alpha = 0.7f) else palette.cardBg.copy(alpha = 0.65f)

    fun fractionAt(x: Float, width: Int): Float =
        if (width <= pillPx) 0f else ((x - pillPx / 2f) / (width - pillPx)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.iconCircleBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SfIcons.Tune,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sliderHeight + 6.dp)
                .pointerInput(valueRange) {
                    detectTapGestures {
                        val f = fractionAt(it.x, size.width)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnChange(valueRange.start + f * span)
                    }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragFraction = fractionAt(it.x, size.width) },
                        onDragEnd = { dragFraction = -1f },
                        onDragCancel = { dragFraction = -1f },
                    ) { change, _ ->
                        dragFraction = fractionAt(change.position.x, size.width)
                        currentOnChange(valueRange.start + dragFraction * span)
                    }
                }
                .drawBehind {
                    val top = (size.height - pillPx) / 2f
                    val centerY = size.height / 2f
                    val round = CornerRadius(pillPx / 2f)
                    val fraction = if (dragFraction >= 0f) dragFraction else settledFraction
                    val fill = pillPx + fraction * (size.width - pillPx)
                    val gripX = fill - pillPx / 2f
                    drawRoundRect(trackColor, Offset(0f, top), Size(size.width, pillPx), round)
                    drawRoundRect(fillColor, Offset(0f, top), Size(fill, pillPx), round)
                    val gripWidth = 3.dp.toPx()
                    val gripHeight = pillPx * 0.42f
                    drawRoundRect(
                        color = gripColor,
                        topLeft = Offset(gripX - gripWidth / 2f, centerY - gripHeight / 2f),
                        size = Size(gripWidth, gripHeight),
                        cornerRadius = CornerRadius(gripWidth / 2f),
                    )
                },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = palette.textSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}
