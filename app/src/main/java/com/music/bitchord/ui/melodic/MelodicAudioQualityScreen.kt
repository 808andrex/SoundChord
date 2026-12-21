package com.music.bitchord.ui.melodic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.RemoteFeatureFlags
import com.music.bitchord.data.smb.SmbRepository
import com.music.bitchord.data.sources.AddonSource
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.webdav.WebDavRepository
import com.music.bitchord.playback.audio.LosslessOutput
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.SettingsChoiceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val AudioQualityCardShape = RoundedCornerShape(24.dp)

/**
 * Audio Quality settings screen for [AppVisualTheme.MELODIC_DARK].
 *
 * Keeps 0% GPU/Haze/AGSL shaders using [rememberMelodicSettingsPalette] and
 * presents streaming options, the reorderable source priority board, and
 * WebDAV / SMB remote libraries.
 */
@Composable
fun MelodicAudioQualityScreen(
    onBack: () -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onEditSource: (SourceConfig) -> Unit,
    onChooseSourceQuality: (SourceConfig) -> Unit,
    onExplainOutdatedAddon: (SourceConfig) -> Unit,
    onEditWebDav: () -> Unit,
    onEditSmb: () -> Unit,
    onConfirmJioSaavn: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    val upgradeLengthSlackSeconds by AppSettings.upgradeLengthSlackSeconds.collectAsStateWithLifecycle()
    val party by ListenTogether.state.collectAsStateWithLifecycle()

    val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val losslessOutput by LosslessOutput.state.collectAsStateWithLifecycle()
    val health = remember { mutableStateMapOf<String, SourceHealth>() }

    val probeKey = configs.filter { it.kind.needsServer }
        .joinToString { "${it.id}@${it.baseUrl}@${it.checkValidLossless}" } + "@${losslessOutput.capable}"
    LaunchedEffect(probeKey) {
        configs.filter { it.kind.needsServer && it.isComplete && !it.awaitsLosslessOutput }.forEach { config ->
            val source = SourceRegistry.instance(config.id) ?: return@forEach
            health[config.id] = withContext(Dispatchers.IO) {
                runCatching { source.health() }
                    .getOrElse { SourceHealth.Unreachable(it.message ?: "Failed") }
            }
            if (source is AddonSource) {
                val named = withContext(Dispatchers.IO) { runCatching { source.manifestName() }.getOrNull() }
                val iconUrl = withContext(Dispatchers.IO) { runCatching { source.manifestIconUrl() }.getOrNull() }
                val current = SourceRegistry.config(config.id)
                if (current != null && ((named != null && named != current.label) || (iconUrl != null && iconUrl != current.iconUrl))) {
                    SourceRegistry.update(
                        current.copy(
                            label = named ?: current.label,
                            iconUrl = iconUrl ?: current.iconUrl,
                        ),
                    )
                }
            }
        }
    }

    val ceiling = if (metered == true) cellularQuality else wifiQuality
    val monochromeConfig by RemoteFeatureFlags.monochromeConfig.collectAsStateWithLifecycle()
    val addons = remember(configs) { configs.filter { it.kind.isUserAdded } }
    val fixed = remember(configs, monochromeConfig.enabled) {
        configs.filterNot { it.kind.isUserAdded }
            .filter { it.kind != SourceKind.MONOCHROME || monochromeConfig.enabled }
            .sortedBy { it.kind.rank }
    }

    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val webdavUsername by AppSettings.webdavUsername.collectAsStateWithLifecycle()
    val webdavPassword by AppSettings.webdavPassword.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val smbShare by AppSettings.smbShare.collectAsStateWithLifecycle()
    val smbUsername by AppSettings.smbUsername.collectAsStateWithLifecycle()
    val smbPassword by AppSettings.smbPassword.collectAsStateWithLifecycle()
    var qualityPickerTarget by remember { mutableStateOf<SettingsChoiceKind?>(null) }
    var addonQualitySheetConfig by remember { mutableStateOf<SourceConfig?>(null) }
    var showMonochromeMirrorSheet by remember { mutableStateOf(false) }
    val monochromeCustomUrl by AppSettings.monochromeCustomUrl.collectAsStateWithLifecycle()

    if (showMonochromeMirrorSheet) {
        MelodicMonochromeMirrorSheet(
            initialUrl = monochromeCustomUrl,
            onSave = { url ->
                AppSettings.setMonochromeCustomUrl(url)
                showMonochromeMirrorSheet = false
            },
            onDismiss = { showMonochromeMirrorSheet = false },
        )
    }

    qualityPickerTarget?.let { target ->
        val isWifi = target == SettingsChoiceKind.AUDIO_QUALITY_WIFI
        MelodicAudioQualityPickerDialog(
            isWifi = isWifi,
            selected = if (isWifi) wifiQuality else cellularQuality,
            onSelect = { quality ->
                if (isWifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                qualityPickerTarget = null
            },
            onDismiss = { qualityPickerTarget = null },
        )
    }

    addonQualitySheetConfig?.let { sheetConfig ->
        val liveConfig = configs.firstOrNull { it.id == sheetConfig.id } ?: sheetConfig
        MelodicAddonQualitySheet(
            config = liveConfig,
            onSelect = { option ->
                SourceRegistry.config(liveConfig.id)?.let {
                    SourceRegistry.update(it.copy(pickedQuality = option.value))
                }
                addonQualitySheetConfig = null
            },
            onOpenSettings = {
                addonQualitySheetConfig = null
                if (liveConfig.kind == SourceKind.MONOCHROME) {
                    showMonochromeMirrorSheet = true
                } else {
                    onEditSource(liveConfig)
                }
            },
            onDismiss = { addonQualitySheetConfig = null },
        )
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
            text = stringResource(R.string.audio_quality),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        Text(
            text = stringResource(R.string.melodic_audio_quality_streaming_options),
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )

        AudioQualityCard(palette = palette) {
            AudioQualityChoiceRow(
                icon = SfIcons.Wifi,
                title = stringResource(R.string.on_wifi),
                value = wifiQuality.localizedLabel(),
                inUse = metered == false,
                palette = palette,
                onClick = { qualityPickerTarget = SettingsChoiceKind.AUDIO_QUALITY_WIFI },
            )
            AudioQualityDivider(palette)
            AudioQualityChoiceRow(
                icon = SfIcons.SignalCellularAlt,
                title = stringResource(R.string.on_mobile_data),
                value = cellularQuality.localizedLabel(),
                inUse = metered == true,
                palette = palette,
                onClick = { qualityPickerTarget = SettingsChoiceKind.AUDIO_QUALITY_CELLULAR },
            )
            AudioQualityDivider(palette)
            AudioQualitySwitchRow(
                icon = SfIcons.Extension,
                title = stringResource(R.string.direct_source_stream),
                subtitle = stringResource(R.string.direct_source_stream_in_party).takeIf { party.inParty },
                checked = directSourceStream && !party.inParty,
                enabled = !party.inParty,
                palette = palette,
                onCheckedChange = AppSettings::setDirectSourceStream,
            )
            AudioQualityDivider(palette)
            AudioQualitySliderRow(
                icon = SfIcons.Tune,
                title = stringResource(R.string.upgrade_length_slack),
                subtitle = stringResource(R.string.upgrade_length_slack_subtitle),
                valueLabel = stringResource(R.string.seconds_short, upgradeLengthSlackSeconds),
                value = upgradeLengthSlackSeconds.toFloat(),
                valueRange = AppSettings.MIN_UPGRADE_LENGTH_SLACK_SECONDS.toFloat()..
                    AppSettings.MAX_UPGRADE_LENGTH_SLACK_SECONDS.toFloat(),
                steps = (AppSettings.MAX_UPGRADE_LENGTH_SLACK_SECONDS - AppSettings.MIN_UPGRADE_LENGTH_SLACK_SECONDS - 1)
                    .coerceAtLeast(0),
                palette = palette,
                onValueChange = { AppSettings.setUpgradeLengthSlackSeconds(it.roundToInt()) },
            )
        }

        Spacer(Modifier.height(24.dp))

        MelodicSourceOrderSection(
            addons = addons,
            fixed = fixed,
            health = health,
            ceiling = ceiling,
            losslessOutput = losslessOutput,
            palette = palette,
            onAddAddon = { onEditSource(SourceConfig(kind = SourceKind.ADDON)) },
            onReorderAddons = { reordered -> SourceRegistry.reorderAddons(reordered.map(SourceConfig::id)) },
            onEditSource = onEditSource,
            onChooseSourceQuality = { addonQualitySheetConfig = it },
            onExplainOutdatedAddon = onExplainOutdatedAddon,
            onToggleSource = { config, enabled ->
                if (config.kind == SourceKind.JIOSAAVN && enabled && !config.enabled) {
                    onConfirmJioSaavn()
                } else {
                    SourceRegistry.setEnabled(config.id, enabled)
                }
            },
        )

        Spacer(Modifier.height(24.dp))

        MelodicRemoteLibraryCard(
            icon = SfIcons.Cloud,
            title = stringResource(R.string.webdav),
            description = stringResource(R.string.webdav_description),
            statusLine = if (webdavUrl.isBlank()) {
                stringResource(R.string.webdav_not_configured)
            } else if (webdavUsername.isNotBlank()) {
                "$webdavUrl · $webdavUsername"
            } else {
                webdavUrl
            },
            configured = webdavUrl.isNotBlank(),
            testFailedRes = R.string.webdav_test_failed,
            palette = palette,
            onEdit = onEditWebDav,
            onTest = { WebDavRepository.testConnection(webdavUrl, webdavUsername, webdavPassword) },
            onDisconnect = { AppSettings.clearWebDav() },
        )

        Spacer(Modifier.height(14.dp))

        MelodicRemoteLibraryCard(
            icon = SfIcons.Storage,
            title = stringResource(R.string.smb),
            description = stringResource(R.string.smb_description),
            statusLine = if (smbHost.isBlank() || smbShare.isBlank()) {
                stringResource(R.string.smb_not_configured)
            } else if (smbUsername.isNotBlank()) {
                "$smbHost · $smbShare · $smbUsername"
            } else {
                "$smbHost · $smbShare"
            },
            configured = smbHost.isNotBlank() && smbShare.isNotBlank(),
            testFailedRes = R.string.smb_test_failed,
            palette = palette,
            onEdit = onEditSmb,
            onTest = {
                SmbRepository.testConnection(
                    smbHost,
                    smbShare,
                    AppSettings.smbBasePath.value,
                    smbUsername,
                    smbPassword,
                )
            },
            onDisconnect = { AppSettings.clearSmb() },
        )
    }
}

@Composable
private fun AudioQualityCard(
    palette: MelodicSettingsPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AudioQualityCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, AudioQualityCardShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun AudioQualityDivider(palette: MelodicSettingsPalette) {
    HorizontalDivider(
        color = palette.border,
        thickness = 1.dp,
    )
}

@Composable
private fun AudioQualityIconCircle(
    icon: ImageVector,
    palette: MelodicSettingsPalette,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(palette.iconCircleBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textPrimary,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun AudioQualityChoiceRow(
    icon: ImageVector,
    title: String,
    value: String,
    inUse: Boolean,
    palette: MelodicSettingsPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioQualityIconCircle(icon = icon, palette = palette)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (inUse) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.pillSelectedBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.in_use),
                            color = palette.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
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

@Composable
private fun AudioQualitySwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    palette: MelodicSettingsPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioQualityIconCircle(icon = icon, palette = palette)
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
private fun AudioQualitySliderRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    palette: MelodicSettingsPalette,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(modifier = Modifier.padding(top = 2.dp)) {
            AudioQualityIconCircle(icon = icon, palette = palette)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = valueLabel,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                colors = SliderDefaults.colors(
                    thumbColor = palette.textPrimary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun MelodicRemoteLibraryCard(
    icon: ImageVector,
    title: String,
    description: String,
    statusLine: String,
    configured: Boolean,
    testFailedRes: Int,
    palette: MelodicSettingsPalette,
    onEdit: () -> Unit,
    onTest: suspend () -> Result<Unit>,
    onDisconnect: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AudioQualityCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, AudioQualityCardShape)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AudioQualityIconCircle(icon = icon, palette = palette)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = statusLine,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = description,
            color = palette.textSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

        testResult?.let { (ok, message) ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = if (ok) Color(0xFF8BE07A) else Color(0xFFFF6961),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RemoteActionPill(
                label = stringResource(
                    if (configured) R.string.melodic_audio_quality_edit else R.string.melodic_audio_quality_connect,
                ),
                palette = palette,
                highlighted = !configured,
                onClick = onEdit,
            )
            if (configured) {
                RemoteActionPill(
                    label = if (testing) {
                        stringResource(R.string.testing)
                    } else {
                        stringResource(R.string.melodic_audio_quality_test_connection)
                    },
                    palette = palette,
                    enabled = !testing,
                    onClick = {
                        testing = true
                        testResult = null
                        scope.launch {
                            onTest().fold(
                                onSuccess = {
                                    testResult = true to context.getString(R.string.connected)
                                },
                                onFailure = {
                                    testResult = false to context.getString(
                                        testFailedRes,
                                        it.message ?: context.getString(R.string.failed),
                                    )
                                },
                            )
                            testing = false
                        }
                    },
                )
                RemoteActionPill(
                    label = stringResource(R.string.webdav_disconnect),
                    palette = palette,
                    destructive = true,
                    onClick = {
                        onDisconnect()
                        testResult = null
                    },
                )
            }
        }
    }
}

@Composable
private fun RemoteActionPill(
    label: String,
    palette: MelodicSettingsPalette,
    highlighted: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = when {
        destructive -> Color(0xFF3E181B)
        highlighted -> palette.pillSelectedBg
        else -> palette.rowBg
    }
    val textColor = when {
        destructive -> Color(0xFFFF6961)
        else -> palette.textPrimary
    }
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)
