package com.music.bitchord.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.BuildConfig
import com.music.bitchord.R
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.melodic.MelodicSettingsPalette
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val REPOSITORY_URL = "https://github.com/808andrex/SoundChord"
private const val DISCUSSIONS_URL = "$REPOSITORY_URL/discussions"
private const val ISSUES_URL = "$REPOSITORY_URL/issues"
private const val DEVELOPER_URL = "https://github.com/808andrex"
private const val BASE_PROJECT_URL = "https://github.com/kushagrasinghx/BitChord"

private val AboutCardShape = RoundedCornerShape(24.dp)

private data class VersionDisplay(
    val major: String,
    val headline: String,
    val semver: String,
)

private fun parseVersionDisplay(raw: String): VersionDisplay {
    val token = raw.substringBefore(' ').trim().ifEmpty { "1.0.0" }
    val numeric = token.substringBefore('-')
    val major = numeric.substringBefore('.').ifBlank { token }
    val channelRaw = token.substringAfter('-', "").trim().ifEmpty {
        when {
            raw.contains("alpha", ignoreCase = true) -> "Alpha"
            raw.contains("beta", ignoreCase = true) -> "Beta"
            raw.contains("rc", ignoreCase = true) -> "RC"
            else -> "Stable"
        }
    }
    val channel = channelRaw.replaceFirstChar { it.uppercase() }
    return VersionDisplay(major = major, headline = "$major $channel", semver = numeric)
}

@Composable
fun AboutScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onShowWhatsNew: () -> Unit,
    onShowUpdateDialog: () -> Unit,
    onOpenDevSpace: () -> Unit,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = rememberMelodicSettingsPalette()
    val autoUpdates by AppSettings.autoUpdateCheck.collectAsState()
    val availableUpdate by AppUpdateChecker.available.collectAsState()
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<AppUpdateChecker.CheckResult?>(null) }
    val currentVersion = BuildConfig.VERSION_NAME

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
            text = stringResource(R.string.settings_category_about),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            VersionHeroCard(
                palette = palette,
                hasUpdate = availableUpdate != null,
                onClick = {
                    if (availableUpdate != null) onShowUpdateDialog() else onShowWhatsNew()
                },
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SupportProjectTile(
                    palette = palette,
                    onClick = { openUrl(context, REPOSITORY_URL) },
                    modifier = Modifier.weight(1f),
                )
                DevZoneTile(
                    palette = palette,
                    onClick = onOpenDevSpace,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                WhatsNewTile(
                    palette = palette,
                    onClick = onShowWhatsNew,
                    modifier = Modifier.weight(1f),
                )
                JoinCommunityTile(
                    palette = palette,
                    onClick = { openUrl(context, DISCUSSIONS_URL) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Actualizaciones
        AboutSectionTitle(palette = palette, text = stringResource(R.string.about_updates))
        Spacer(Modifier.height(10.dp))
        AboutGroupCard(palette = palette) {
            AboutActionRow(
                palette = palette,
                iconRes = R.drawable.ic_lucide_rectangle_vertical_arrow_down,
                title = stringResource(R.string.about_check_updates),
                subtitle = stringResource(R.string.about_current_version, currentVersion),
                trailing = {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                onClick = {
                    if (!checking) {
                        checking = true
                        checkResult = null
                        scope.launch {
                            val result = AppUpdateChecker.check()
                            checking = false
                            checkResult = result
                            if (result == AppUpdateChecker.CheckResult.UPDATE_AVAILABLE) onShowUpdateDialog()
                        }
                    }
                },
            )
            checkResult?.let { result ->
                Text(
                    text = stringResource(
                        when (result) {
                            AppUpdateChecker.CheckResult.UPDATE_AVAILABLE -> R.string.about_update_found
                            AppUpdateChecker.CheckResult.UP_TO_DATE -> R.string.about_up_to_date
                            AppUpdateChecker.CheckResult.FAILED -> R.string.about_update_check_failed
                        },
                    ),
                    fontSize = 12.sp,
                    color = if (result == AppUpdateChecker.CheckResult.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(start = 52.dp, bottom = 10.dp),
                )
            }
            AboutGroupDivider(palette = palette)
            AboutSwitchRow(
                palette = palette,
                icon = SfIcons.Clock,
                title = stringResource(R.string.about_auto_updates),
                subtitle = stringResource(R.string.about_auto_updates_subtitle),
                checked = autoUpdates,
                onCheckedChange = AppSettings::setAutoUpdateCheck,
            )
        }

        Spacer(Modifier.height(22.dp))

        // Desarrolladores
        AboutSectionTitle(palette = palette, text = stringResource(R.string.about_developers))
        Spacer(Modifier.height(10.dp))
        AboutGroupCard(palette = palette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openUrl(context, DEVELOPER_URL) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = "https://github.com/808andrex.png",
                    contentDescription = stringResource(R.string.about_developer_avatar),
                    placeholder = painterResource(R.drawable.ic_settings_about),
                    error = painterResource(R.drawable.ic_settings_about),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.iconCircleBg),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "808andrex",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.about_developer_subtitle),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.iconCircleBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = stringResource(R.string.about_github_profile),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            AboutGroupDivider(palette = palette)
            AboutActionRow(
                palette = palette,
                icon = SfIcons.Info,
                title = stringResource(R.string.about_base_project),
                subtitle = stringResource(R.string.about_base_project_subtitle),
                onClick = { openUrl(context, BASE_PROJECT_URL) },
            )
            AboutGroupDivider(palette = palette)
            AboutActionRow(
                palette = palette,
                iconRes = R.drawable.ic_lucide_code_xml,
                title = stringResource(R.string.about_source_code),
                subtitle = stringResource(R.string.about_source_code_subtitle),
                onClick = { openUrl(context, REPOSITORY_URL) },
            )
        }

        Spacer(Modifier.height(22.dp))

        // Ayuda
        AboutSectionTitle(palette = palette, text = stringResource(R.string.about_help))
        Spacer(Modifier.height(10.dp))
        AboutGroupCard(palette = palette) {
            AboutActionRow(
                palette = palette,
                icon = SfIcons.Bug,
                title = stringResource(R.string.about_report_issue),
                subtitle = stringResource(R.string.about_report_issue_subtitle),
                onClick = { openUrl(context, ISSUES_URL) },
            )
            AboutGroupDivider(palette = palette)
            AboutActionRow(
                palette = palette,
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.about_licenses),
                subtitle = stringResource(R.string.about_licenses_subtitle),
                onClick = onOpenLicenses,
            )
        }
    }
}

@Composable
private fun AboutSectionTitle(palette: MelodicSettingsPalette, text: String) {
    Text(
        text = text,
        color = palette.textPrimary.copy(alpha = 0.72f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun AboutGroupCard(
    palette: MelodicSettingsPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AboutCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, AboutCardShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun AboutGroupDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(color = palette.border, thickness = 1.dp)
}

@Composable
private fun AboutActionRow(
    palette: MelodicSettingsPalette,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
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
            when {
                iconRes != null -> Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
                icon != null -> Icon(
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AboutSwitchRow(
    palette: MelodicSettingsPalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun VersionHeroCard(
    palette: MelodicSettingsPalette,
    hasUpdate: Boolean,
    onClick: () -> Unit,
) {
    val version = remember { parseVersionDisplay(BuildConfig.VERSION_NAME) }
    val watermarkMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AboutCardShape)
            .clipToBounds()
            .background(palette.cardBg)
            .clickable(onClick = onClick),
    ) {
        val k = (maxWidth.value / 360f).coerceIn(0.85f, 1.25f)
        val watermarkSizeSp = with(density) { (186f * k).dp.toSp() }
        val headlineSizeSp = with(density) { (42f * k).dp.toSp() }
        val semverSizeSp = with(density) { (12.5f * k).dp.toSp() }
        val watermarkColor = palette.textPrimary.copy(alpha = if (palette.isLight) 0.06f else 0.055f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val layout = watermarkMeasurer.measure(
                        text = version.major,
                        style = TextStyle(
                            fontWeight = FontWeight.Black,
                            fontSize = watermarkSizeSp,
                            letterSpacing = (-10f * k).sp,
                            color = watermarkColor,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        softWrap = false,
                        maxLines = 1,
                    )
                    val x = size.width * 0.58f
                    val y = size.height * 0.22f - layout.size.height * 0.15f
                    onDrawBehind {
                        drawText(layout, topLeft = Offset(x, y))
                    }
                }
                .border(1.dp, cardBorder, AboutCardShape)
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(width = 22.dp, height = 16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.about_version_label),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = palette.textSecondary,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = version.headline,
                        style = TextStyle(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = headlineSizeSp,
                            lineHeight = headlineSizeSp,
                            letterSpacing = (-1.6).sp,
                            color = palette.textPrimary,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "/${version.semver}",
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Normal,
                            fontSize = semverSizeSp,
                            letterSpacing = 0.4.sp,
                            color = palette.textSecondary,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }

            AnimatedVisibility(
                visible = hasUpdate,
                enter = scaleIn(
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                    initialScale = 0.35f,
                ) + fadeIn(tween(durationMillis = 160)),
                exit = scaleOut(tween(durationMillis = 120)) + fadeOut(tween(durationMillis = 120)),
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Text(
                    text = stringResource(R.string.about_update_badge),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SupportProjectTile(
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColor = if (palette.isLight) Color(0xFFFFECB3) else Color(0xFF3A3522)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(AboutCardShape)
            .clipToBounds()
            .background(palette.cardBg)
            .drawWithCache {
                val star = buildRoundedStarPath(
                    center = Offset(size.width * 0.94f, size.height * 0.50f),
                    outerRadius = size.height * 0.62f,
                    innerRadius = size.height * 0.30f,
                    rotationDeg = 12f,
                )
                onDrawBehind {
                    drawPath(star, color = starColor)
                }
            }
            .border(1.dp, cardBorder, AboutCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_support_project_tile),
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun DevZoneTile(
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val triColor = if (palette.isLight) Color(0xFFE3E8EF) else Color(0xFF282F37)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(AboutCardShape)
            .clipToBounds()
            .background(palette.cardBg)
            .drawWithCache {
                val tri = buildRoundedPolygonPath(
                    center = Offset(size.width * 0.88f, size.height * 0.24f),
                    radius = size.height * 0.56f,
                    sides = 3,
                    rotationDeg = -22f,
                    cornerRatio = 0.28f,
                )
                onDrawBehind {
                    drawPath(tri, color = triColor)
                }
            }
            .border(1.dp, cardBorder, AboutCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_dev_zone_tile),
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun WhatsNewTile(
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sparkleColor = if (palette.isLight) Color(0xFFD6E9FF) else Color(0xFF1F3042)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(AboutCardShape)
            .clipToBounds()
            .background(palette.cardBg)
            .drawWithCache {
                val sparkle = buildRoundedStarPath(
                    center = Offset(size.width * 0.90f, size.height * 0.45f),
                    outerRadius = size.height * 0.56f,
                    innerRadius = size.height * 0.24f,
                    points = 4,
                    rotationDeg = 18f,
                )
                onDrawBehind {
                    drawPath(sparkle, color = sparkleColor)
                }
            }
            .border(1.dp, cardBorder, AboutCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_whats_new),
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun JoinCommunityTile(
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val communityColor = if (palette.isLight) Color(0xFFE8DDFF) else Color(0xFF2D2540)
    val cardBorder = if (palette.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(AboutCardShape)
            .clipToBounds()
            .background(palette.cardBg)
            .drawWithCache {
                val hex = buildRoundedPolygonPath(
                    center = Offset(size.width * 0.88f, size.height * 0.46f),
                    radius = size.height * 0.54f,
                    sides = 6,
                    rotationDeg = 15f,
                    cornerRatio = 0.28f,
                )
                onDrawBehind {
                    drawPath(hex, color = communityColor)
                }
            }
            .border(1.dp, cardBorder, AboutCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_join_community_tile),
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

private fun buildRoundedStarPath(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    points: Int = 5,
    rotationDeg: Float = 0f,
    cornerRatio: Float = 0.26f,
): Path {
    val total = points * 2
    val baseRad = rotationDeg * (PI / 180.0)
    val verts = Array(total) { i ->
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = baseRad - PI / 2.0 + i * (PI / points)
        Offset(center.x + (cos(angle) * r).toFloat(), center.y + (sin(angle) * r).toFloat())
    }
    return buildRoundedVertexPath(verts, cornerRatio)
}

private fun buildRoundedPolygonPath(
    center: Offset,
    radius: Float,
    sides: Int,
    rotationDeg: Float = 0f,
    cornerRatio: Float = 0.28f,
): Path {
    val baseRad = rotationDeg * (PI / 180.0)
    val verts = Array(sides) { i ->
        val angle = baseRad - PI / 2.0 + i * (2.0 * PI / sides)
        Offset(center.x + (cos(angle) * radius).toFloat(), center.y + (sin(angle) * radius).toFloat())
    }
    return buildRoundedVertexPath(verts, cornerRatio)
}

private fun buildRoundedVertexPath(verts: Array<Offset>, cornerRatio: Float): Path = Path().apply {
    val n = verts.size
    for (i in 0 until n) {
        val prev = verts[(i - 1 + n) % n]
        val curr = verts[i]
        val next = verts[(i + 1) % n]
        val pIn = Offset(curr.x + (prev.x - curr.x) * cornerRatio, curr.y + (prev.y - curr.y) * cornerRatio)
        val pOut = Offset(curr.x + (next.x - curr.x) * cornerRatio, curr.y + (next.y - curr.y) * cornerRatio)
        if (i == 0) moveTo(pIn.x, pIn.y) else lineTo(pIn.x, pIn.y)
        quadraticTo(curr.x, curr.y, pOut.x, pOut.y)
    }
    close()
}

@Composable
fun AboutWhatsNewOverlay(
    visible: Boolean,
    hazeState: HazeState,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    com.music.bitchord.ui.components.WhatsNewSheet(
        version = BuildConfig.VERSION_NAME,
        fromSettings = true,
        hazeState = hazeState,
        onDismiss = onDismiss,
    )
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
