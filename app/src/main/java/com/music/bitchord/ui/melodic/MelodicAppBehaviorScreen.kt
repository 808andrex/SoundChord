package com.music.bitchord.ui.melodic

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.components.languageDisplayNameRes
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.supportedPerformanceRefreshRates
import java.util.Locale

private val AppBehaviorCardShape = RoundedCornerShape(24.dp)
private val ProxyFieldShape = RoundedCornerShape(16.dp)
private val ProxyErrorColor = Color(0xFFFF6961)

/**
 * App behavior settings screen for [AppVisualTheme.MELODIC_DARK]
 * (`SettingsCategory.LANGUAGE_PERFORMANCE`).
 *
 * Keeps 0% GPU/Haze/AGSL shaders using [rememberMelodicSettingsPalette] and
 * presents "Performance & language" alongside "Network & data".
 */
@Composable
fun MelodicAppBehaviorScreen(
    onBack: () -> Unit,
    onAppLanguage: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = rememberMelodicSettingsPalette()

    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    val offlineMode by AppSettings.offlineMode.collectAsStateWithLifecycle()
    val dataSaver by AppSettings.dataSaver.collectAsStateWithLifecycle()
    val proxyEnabled by AppSettings.proxyEnabled.collectAsStateWithLifecycle()
    val proxyType by AppSettings.proxyType.collectAsStateWithLifecycle()
    val proxyHost by AppSettings.proxyHost.collectAsStateWithLifecycle()
    val proxyPort by AppSettings.proxyPort.collectAsStateWithLifecycle()

    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    var showProxySheet by remember { mutableStateOf(false) }

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }

    val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
        ?: Locale.getDefault().toLanguageTag()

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
            text = stringResource(R.string.melodic_app_behavior_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(22.dp))

        // Section 1 — Performance & language
        AppBehaviorSectionTitle(stringResource(R.string.melodic_app_behavior_perf_language))
        Spacer(Modifier.height(10.dp))
        AppBehaviorCard {
            AppBehaviorSwitchRow(
                icon = SfIcons.Performance,
                title = stringResource(R.string.high_performance_mode),
                subtitle = if (highPerformanceMode) {
                    stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                } else {
                    stringResource(R.string.high_performance_subtitle)
                },
                checked = highPerformanceMode,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        showPerformanceWarning = true
                    } else {
                        AppSettings.setHighPerformanceMode(false)
                    }
                },
            )

            AnimatedVisibility(
                visible = highPerformanceMode,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntSize.VisibilityThreshold,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = IntSize.VisibilityThreshold,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(tween(140)),
            ) {
                Column {
                    AppBehaviorDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp),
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
                                imageVector = SfIcons.FrameRate,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.refresh_rate),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        supportedRefreshRates.forEach { hz ->
                            val selected = hz == selectedPerformanceRefreshRate
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) palette.pillSelectedBg else palette.pillUnselectedBg,
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) palette.pillSelectedBorder else palette.border,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { AppSettings.setPerformanceRefreshRate(hz) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$hz Hz",
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            AppBehaviorDivider()
            AppBehaviorActionRow(
                icon = SfIcons.Language,
                title = stringResource(R.string.app_language),
                subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                onClick = onAppLanguage,
            )
        }

        Spacer(Modifier.height(22.dp))

        // Section 2 — Network & data
        AppBehaviorSectionTitle(stringResource(R.string.melodic_app_behavior_network_data))
        Spacer(Modifier.height(10.dp))
        AppBehaviorCard {
            AppBehaviorSwitchRow(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(R.string.melodic_offline_mode),
                subtitle = stringResource(R.string.melodic_offline_mode_subtitle),
                checked = offlineMode,
                onCheckedChange = AppSettings::setOfflineMode,
            )
            AppBehaviorDivider()
            AppBehaviorSwitchRow(
                icon = Icons.Rounded.DataSaverOn,
                title = stringResource(R.string.melodic_data_saver),
                subtitle = stringResource(R.string.melodic_data_saver_subtitle),
                checked = dataSaver,
                onCheckedChange = AppSettings::setDataSaver,
            )
            AppBehaviorDivider()
            AppBehaviorActionRow(
                icon = Icons.Rounded.Dns,
                title = stringResource(R.string.melodic_proxy),
                subtitle = if (proxyEnabled && proxyHost.isNotBlank()) {
                    stringResource(R.string.melodic_proxy_active, proxyType, proxyHost, proxyPort)
                } else {
                    stringResource(R.string.melodic_proxy_disabled)
                },
                onClick = { showProxySheet = true },
            )
        }
    }

    if (showPerformanceWarning) {
        MelodicConfirmationSheet(
            title = stringResource(R.string.high_performance_before_enabling),
            description = stringResource(R.string.high_performance_battery_warning),
            confirmLabel = stringResource(R.string.open_battery_settings),
            onConfirm = {
                showPerformanceWarning = false
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                val settingsIntent = intent.takeIf {
                    it.resolveActivity(context.packageManager) != null
                } ?: Intent(Settings.ACTION_SETTINGS)
                batterySettingsLauncher.launch(settingsIntent)
            },
            onDismiss = { showPerformanceWarning = false },
            destructive = false,
        )
    }

    if (showPerformanceConfirmation) {
        MelodicConfirmationSheet(
            title = stringResource(R.string.enable_high_performance_title),
            description = stringResource(R.string.enable_high_performance_confirmation),
            confirmLabel = stringResource(R.string.enable),
            cancelLabel = stringResource(R.string.not_yet),
            onConfirm = {
                showPerformanceConfirmation = false
                AppSettings.setHighPerformanceMode(true)
            },
            onDismiss = { showPerformanceConfirmation = false },
            destructive = false,
        )
    }

    if (showProxySheet) {
        MelodicProxyBottomSheet(
            initialEnabled = proxyEnabled,
            initialType = proxyType,
            initialHost = proxyHost,
            initialPort = proxyPort,
            onDismiss = { showProxySheet = false },
            onSave = { enabled, type, host, port ->
                AppSettings.setProxyConfig(enabled, type, host, port)
                showProxySheet = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicProxyBottomSheet(
    initialEnabled: Boolean,
    initialType: String,
    initialHost: String,
    initialPort: Int,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, type: String, host: String, port: Int) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var enabled by remember { mutableStateOf(initialEnabled) }
    var protocol by remember { mutableStateOf(if (initialType == "SOCKS") "SOCKS" else "HTTP") }
    var host by remember { mutableStateOf(initialHost) }
    var portText by remember { mutableStateOf(initialPort.toString()) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.iconCircleBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.melodic_proxy),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.melodic_proxy_sheet_subtitle),
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(18.dp))

            // Enable switch row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ProxyFieldShape)
                    .background(palette.rowBg)
                    .border(1.dp, palette.border, ProxyFieldShape)
                    .clickable {
                        enabled = !enabled
                        errorRes = null
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.melodic_proxy_enable),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IosSwitch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        errorRes = null
                    },
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.melodic_proxy_protocol),
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("HTTP", "SOCKS").forEach { option ->
                    val selected = protocol == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.pillSelectedBg else palette.pillUnselectedBg)
                            .border(
                                width = 1.dp,
                                color = if (selected) palette.pillSelectedBorder else palette.border,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { protocol = option }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.melodic_proxy_host),
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            ProxyInputField(
                value = host,
                onValueChange = {
                    host = it
                    errorRes = null
                },
                placeholder = stringResource(R.string.melodic_proxy_host_hint),
                keyboardType = KeyboardType.Uri,
                palette = palette,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.melodic_proxy_port),
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            ProxyInputField(
                value = portText,
                onValueChange = { next ->
                    portText = next.filter { it.isDigit() }.take(5)
                    errorRes = null
                },
                placeholder = stringResource(R.string.melodic_proxy_port_hint),
                keyboardType = KeyboardType.Number,
                palette = palette,
            )

            val err = errorRes
            if (err != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(err),
                    color = ProxyErrorColor,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.rowBg)
                        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.textPrimary)
                        .clickable {
                            val trimmedHost = host.trim()
                            val parsedPort = portText.toIntOrNull()
                            if (enabled && trimmedHost.isEmpty()) {
                                errorRes = R.string.melodic_proxy_invalid_host
                                return@clickable
                            }
                            if (enabled && (parsedPort == null || parsedPort !in 1..65535)) {
                                errorRes = R.string.melodic_proxy_invalid_port
                                return@clickable
                            }
                            onSave(
                                enabled,
                                protocol,
                                trimmedHost,
                                (parsedPort ?: 8080).coerceIn(1, 65535),
                            )
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        color = palette.background,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProxyInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    palette: MelodicSettingsPalette,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ProxyFieldShape)
            .background(palette.rowBg)
            .border(1.dp, palette.border, ProxyFieldShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = palette.textMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            cursorBrush = SolidColor(palette.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AppBehaviorSectionTitle(text: String) {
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
private fun AppBehaviorCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppBehaviorCardShape)
            .background(palette.cardBg)
            .border(1.dp, palette.border, AppBehaviorCardShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun AppBehaviorDivider() {
    val palette = rememberMelodicSettingsPalette()
    HorizontalDivider(
        color = palette.border,
        thickness = 1.dp,
    )
}

@Composable
private fun AppBehaviorSwitchRow(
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
private fun AppBehaviorActionRow(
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
