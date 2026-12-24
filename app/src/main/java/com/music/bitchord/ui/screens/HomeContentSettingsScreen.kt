package com.music.bitchord.ui.screens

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

private val HomeContentCardShape = RoundedCornerShape(24.dp)

@Composable
fun HomeContentSettingsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val isLiquidGlass = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.LIQUID_GLASS
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideHomeEditorial by AppSettings.hideHomeEditorial.collectAsStateWithLifecycle()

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
            text = stringResource(R.string.home_content_settings_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Group 1: Content & covers
        HomeContentSectionTitle(
            palette = palette,
            text = stringResource(R.string.home_content_group_media),
        )
        Spacer(Modifier.height(10.dp))
        HomeContentCard(palette = palette) {
            HomeContentSwitchRow(
                palette = palette,
                icon = SfIcons.Video,
                title = stringResource(R.string.prefer_music_only),
                subtitle = stringResource(R.string.prefer_music_only_subtitle),
                checked = preferMusicOnly,
                onCheckedChange = AppSettings::setPreferMusicOnly,
            )
            HomeContentDivider(palette = palette)
            HomeContentSwitchRow(
                palette = palette,
                icon = SfIcons.VisibilityOff,
                title = stringResource(R.string.hide_home_videos),
                subtitle = stringResource(R.string.hide_home_videos_subtitle),
                checked = hideHomeVideos,
                onCheckedChange = AppSettings::setHideHomeVideos,
            )
            HomeContentDivider(palette = palette)
            HomeContentSwitchRow(
                palette = palette,
                icon = SfIcons.Apps,
                title = stringResource(R.string.square_video_thumbnails),
                subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                checked = squareVideoThumbnails,
                onCheckedChange = AppSettings::setSquareVideoThumbnails,
            )
        }

        Spacer(Modifier.height(22.dp))

        // Group 2: Home sections
        HomeContentSectionTitle(
            palette = palette,
            text = stringResource(R.string.settings_group_home_screen),
        )
        Spacer(Modifier.height(10.dp))
        HomeContentCard(palette = palette) {
            if (isLiquidGlass) {
                HomeContentSwitchRow(
                    palette = palette,
                    icon = SfIcons.VisibilityOff,
                    title = stringResource(R.string.hide_recents),
                    subtitle = null,
                    checked = hideRecents,
                    onCheckedChange = AppSettings::setHideRecents,
                )
                HomeContentDivider(palette = palette)
                HomeContentSwitchRow(
                    palette = palette,
                    icon = SfIcons.AutoAwesome,
                    title = stringResource(R.string.hide_top_picks),
                    subtitle = null,
                    checked = hideTopPicks,
                    onCheckedChange = AppSettings::setHideTopPicks,
                )
                HomeContentDivider(palette = palette)
                HomeContentSwitchRow(
                    palette = palette,
                    icon = SfIcons.Star,
                    title = stringResource(R.string.hide_home_moods),
                    subtitle = null,
                    checked = hideHomeMoods,
                    onCheckedChange = AppSettings::setHideHomeMoods,
                )
                HomeContentDivider(palette = palette)
            }
            HomeContentSwitchRow(
                palette = palette,
                icon = SfIcons.LibraryMusic,
                title = stringResource(R.string.settings_home_editorial),
                subtitle = stringResource(R.string.settings_home_editorial_subtitle),
                checked = !hideHomeEditorial,
                onCheckedChange = { checked ->
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_HOME_EDITORIAL)
                    AppSettings.setHideHomeEditorial(!checked)
                },
            )
        }
    }
}

@Composable
private fun HomeContentSectionTitle(palette: MelodicSettingsPalette, text: String) {
    Text(
        text = text,
        color = palette.textPrimary.copy(alpha = 0.72f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun HomeContentCard(
    palette: MelodicSettingsPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HomeContentCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, HomeContentCardShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun HomeContentDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(color = palette.border, thickness = 1.dp)
}

@Composable
private fun HomeContentSwitchRow(
    palette: MelodicSettingsPalette,
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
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
