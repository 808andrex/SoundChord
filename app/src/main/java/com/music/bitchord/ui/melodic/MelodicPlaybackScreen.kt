package com.music.bitchord.ui.melodic

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons

private val PlaybackBg = Color(0xFF0D0D0D)
private val PlaybackCardBg = Color(0xFF1A1A1A)
private val PlaybackIconBg = Color(0xFF28282B)
private val PlaybackBorder = Color.White.copy(alpha = 0.08f)
private val PlaybackSecondary = Color(0xFF9A9AA2)

/**
 * Playback settings screen for [AppVisualTheme.MELODIC_DARK].
 *
 * Groups "While listening" and "Queue & behavior" in clean #1A1A1A cards
 * without YouTube Up Next, queue moods, preloading, or related audio links.
 */
@Composable
fun MelodicPlaybackScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val playAlongsideOtherApps by AppSettings.playAlongsideOtherApps.collectAsStateWithLifecycle()
    val resumeOnBluetoothConnect by AppSettings.resumeOnBluetoothConnect.collectAsStateWithLifecycle()
    val pauseOnMediaMute by AppSettings.pauseOnMediaMute.collectAsStateWithLifecycle()
    val saveLastPlayerState by AppSettings.saveLastPlayerState.collectAsStateWithLifecycle()
    val keepShuffleEnabled by AppSettings.keepShuffleEnabled.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val skipUnplayableTracks by AppSettings.skipUnplayableTracks.collectAsStateWithLifecycle()

    val isIgnoringBattery = remember(context) {
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
    }
    val palette = rememberMelodicSettingsPalette()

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
            text = stringResource(R.string.playback),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Group 1 — While listening
        PlaybackSectionTitle(stringResource(R.string.melodic_playback_while_listening))
        Spacer(Modifier.height(10.dp))
        PlaybackCard {
            PlaybackSwitchRow(
                icon = SfIcons.PlayCircle,
                title = stringResource(R.string.melodic_playback_keep_playing),
                subtitle = stringResource(R.string.melodic_playback_keep_playing_subtitle),
                checked = !stopOnTaskRemoved,
                onCheckedChange = { keep -> AppSettings.setStopOnTaskRemoved(!keep) },
            )
            PlaybackDivider()
            PlaybackActionRow(
                icon = SfIcons.Performance,
                title = stringResource(R.string.melodic_playback_allow_background),
                subtitle = stringResource(
                    if (isIgnoringBattery) {
                        R.string.melodic_playback_allow_background_on
                    } else {
                        R.string.melodic_playback_allow_background_off
                    },
                ),
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    val target = intent.takeIf {
                        it.resolveActivity(context.packageManager) != null
                    } ?: Intent(Settings.ACTION_SETTINGS)
                    runCatching { context.startActivity(target) }
                },
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.melodic_playback_alongside_apps),
                subtitle = stringResource(R.string.melodic_playback_alongside_apps_subtitle),
                checked = playAlongsideOtherApps,
                onCheckedChange = AppSettings::setPlayAlongsideOtherApps,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.Bluetooth,
                title = stringResource(R.string.melodic_playback_resume_bluetooth),
                subtitle = stringResource(R.string.melodic_playback_resume_bluetooth_subtitle),
                checked = resumeOnBluetoothConnect,
                onCheckedChange = AppSettings::setResumeOnBluetoothConnect,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.VolumeOff,
                title = stringResource(R.string.melodic_playback_pause_mute),
                subtitle = stringResource(R.string.melodic_playback_pause_mute_subtitle),
                checked = pauseOnMediaMute,
                onCheckedChange = AppSettings::setPauseOnMediaMute,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.Bookmark,
                title = stringResource(R.string.melodic_playback_save_state),
                subtitle = stringResource(R.string.melodic_playback_save_state_subtitle),
                checked = saveLastPlayerState,
                onCheckedChange = AppSettings::setSaveLastPlayerState,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.Shuffle,
                title = stringResource(R.string.melodic_playback_keep_shuffle),
                subtitle = stringResource(R.string.melodic_playback_keep_shuffle_subtitle),
                checked = keepShuffleEnabled,
                onCheckedChange = AppSettings::setKeepShuffleEnabled,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = SfIcons.Waves,
                title = stringResource(R.string.skip_silence),
                subtitle = null,
                checked = skipSilence,
                onCheckedChange = AppSettings::setSkipSilence,
            )
        }

        Spacer(Modifier.height(22.dp))

        // Group 2 — Queue & behavior
        PlaybackSectionTitle(stringResource(R.string.melodic_playback_queue_behavior))
        Spacer(Modifier.height(10.dp))
        PlaybackCard {
            PlaybackSwitchRow(
                icon = SfIcons.PlaylistPlay,
                title = stringResource(R.string.play_next_on_swipe),
                subtitle = stringResource(
                    if (swipeToPlayNext) R.string.swipe_plays_next else R.string.swipe_adds_to_queue,
                ),
                checked = swipeToPlayNext,
                onCheckedChange = AppSettings::setSwipeToPlayNext,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = SfIcons.History,
                title = stringResource(R.string.dont_repeat_songs),
                subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                checked = dontRepeatSuggestions,
                onCheckedChange = AppSettings::setDontRepeatSuggestions,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = SfIcons.GraphicEq,
                title = stringResource(R.string.smart_version_alignment),
                subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                checked = smartVersionAlignment,
                onCheckedChange = AppSettings::setSmartVersionAlignment,
            )
            PlaybackDivider()
            PlaybackSwitchRow(
                icon = Icons.Rounded.SkipNext,
                title = stringResource(R.string.skip_unplayable_tracks),
                subtitle = stringResource(R.string.skip_unplayable_tracks_subtitle),
                checked = skipUnplayableTracks,
                onCheckedChange = AppSettings::setSkipUnplayableTracks,
            )
        }
    }
}

@Composable
private fun PlaybackSectionTitle(text: String) {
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
private fun PlaybackCard(content: @Composable ColumnScope.() -> Unit) {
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
private fun PlaybackDivider() {
    val palette = rememberMelodicSettingsPalette()
    HorizontalDivider(
        color = palette.border,
        thickness = 1.dp,
    )
}

@Composable
private fun PlaybackSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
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
        )
    }
}

@Composable
private fun PlaybackActionRow(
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
