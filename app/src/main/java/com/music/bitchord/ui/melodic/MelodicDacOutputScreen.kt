package com.music.bitchord.ui.melodic

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.AudioRouting
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.mixer.MixerStore
import com.music.bitchord.ui.components.IosSwitch
import java.util.Locale

private val DacBg = Color(0xFF0D0D0D)
private val DacCardBg = Color(0xFF1A1A1A)
private val DacPanelBg = Color(0xFF141416)
private val DacChipBg = Color(0xFF232327)
private val DacBorder = Color.White.copy(alpha = 0.08f)
private val DacSecondary = Color(0xFF9A9AA2)
private val SignalGood = Color(0xFF8BE07A)
private val SignalWarn = Color(0xFFF2D46B)

/**
 * Melodic Dark Audio output & DAC screen:
 * Status card (route, codec, Android mixer rate), 2-column Options (USB DAC, Hi-Res PCM),
 * Exclusive Bit-Perfect mode, hardware DAC controls, and live collapsible Signal Path.
 */
@Composable
fun MelodicDacOutputScreen(
    onBack: () -> Unit,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()

    val parametricEq by AppSettings.parametricEqSettings.collectAsStateWithLifecycle()
    val reverbSettings by AppSettings.reverbSettings.collectAsStateWithLifecycle()
    val eightDAudio by AppSettings.eightDAudio.collectAsStateWithLifecycle()
    val loudnessFx by AppSettings.loudnessFx.collectAsStateWithLifecycle()
    val stageSettings by AppSettings.stageSettings.collectAsStateWithLifecycle()
    val mixerState by MixerStore.state.collectAsStateWithLifecycle()
    val loudnessNorm by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()

    var showSignalPath by rememberSaveable { mutableStateOf(true) }
    var showPcmSelector by rememberSaveable { mutableStateOf(false) }

    val activeDsps = buildList {
        if (parametricEq.enabled) add(stringResource(R.string.equalizer))
        if (stageSettings.enabled) add(stringResource(R.string.stage_card_title))
        if (mixerState.enabled) add(stringResource(R.string.mixer_card_title))
        if (reverbSettings.enabled) add(stringResource(R.string.melodic_fx_reverb_short))
        if (eightDAudio.enabled) add(stringResource(R.string.melodic_fx_8d_short))
        if (loudnessNorm || loudnessFx.enabled) add(stringResource(R.string.melodic_fx_normalization))
        if (spatialAudio) add(stringResource(R.string.melodic_fx_spatial))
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
                .background(palette.iconCircleBg)
                .border(0.75.dp, palette.border, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = palette.textPrimary,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.melodic_sound_engine_dac),
            color = palette.textPrimary,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 1. Status Card
            OutputStatusCard(outputStatus = outputStatus, bitPerfectStatus = bitPerfectStatus)

            // 2. Options (2 side-by-side cards)
            DacSectionHeading(stringResource(R.string.dac_section_options))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OptionTileCard(
                    title = stringResource(R.string.dac_option_prefer_usb),
                    subtitle = if (outputStatus.isUsb) stringResource(R.string.connected) else outputPcmMode.label,
                    checked = preferUsbDac,
                    onCheckedChange = AppSettings::setPreferUsbDac,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                OptionTileCard(
                    title = stringResource(R.string.dac_option_hires),
                    subtitle = outputPcmMode.label,
                    checked = outputPcmMode != OutputPcmMode.PCM_16,
                    onCheckedChange = { hiRes ->
                        AppSettings.setOutputPcmMode(if (hiRes) OutputPcmMode.FLOAT_32 else OutputPcmMode.PCM_16)
                    },
                    onCardClick = { showPcmSelector = !showPcmSelector },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            AnimatedVisibility(
                visible = showPcmSelector || outputPcmMode != OutputPcmMode.PCM_16,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                DacCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.output_precision),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = AudioOutputStatus.encodingLabel(outputStatus),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        DacChipRow(
                            options = OutputPcmMode.entries.map(OutputPcmMode::label),
                            selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                            onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                        )
                    }
                }
            }

            // 3. Exclusive Mode (Bit-Perfect + Hardware DAC + Signal Path)
            DacSectionHeading(stringResource(R.string.dac_section_exclusive))

            DacCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bit_perfect_output),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (bitPerfectStatus.fallbackReason != null && bitPerfectMode != BitPerfectMode.OFF) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.bit_perfect_status_unavailable, bitPerfectStatus.fallbackReason!!),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    if (bitPerfectMode != BitPerfectMode.OFF && activeDsps.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (bitPerfectReady) R.string.dac_dsp_bypassed_list else R.string.dac_dsp_blocking_list,
                                activeDsps.joinToString(", "),
                            ),
                            color = SignalWarn,
                            fontSize = 12.sp,
                        )
                    }
                }
                BitPerfectMode.entries.forEach { mode ->
                    val supported = mode.isBitPerfectSupported()
                    val selected = mode == bitPerfectMode
                    DacDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (supported) 1f else 0.45f)
                            .clickable(enabled = supported) {
                                if (mode == BitPerfectMode.OFF) {
                                    AppSettings.setBitPerfectMode(mode)
                                } else if (mode != bitPerfectMode) {
                                    onConfirmBitPerfect(mode)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = bitPerfectModeLabel(mode),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Text(
                                text = bitPerfectModeDescription(mode),
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (selected) {
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            val vol = dacVolume
            if (vol != null || bitPerfectMode == BitPerfectMode.USB_DIRECT ||
                (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isBitPerfectSupported())
            ) {
                DacCard {
                    var needsDivider = false
                    if (vol != null) {
                        DacSliderRow(
                            title = stringResource(R.string.dac_volume),
                            subtitle = stringResource(R.string.dac_volume_subtitle),
                            valueLabel = "%.1f dB".format(vol.currentDb),
                            value = vol.currentDb.toFloat(),
                            valueRange = vol.minDb.toFloat()..vol.maxDb.toFloat(),
                            steps = 0,
                            onValueChange = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                        )
                        needsDivider = true
                    }
                    if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                        if (needsDivider) DacDivider()
                        DacSwitchRow(
                            title = stringResource(R.string.usb_allow_fixed_volume),
                            subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                            checked = usbAllowFixedVolume,
                            onCheckedChange = { on ->
                                if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                            },
                        )
                        needsDivider = true
                    }
                    if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isBitPerfectSupported()) {
                        if (needsDivider) DacDivider()
                        DacSwitchRow(
                            title = stringResource(R.string.convert_for_limited_dac),
                            subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                            checked = convertForLimitedDac,
                            onCheckedChange = AppSettings::setConvertForLimitedDac,
                        )
                    }
                }
            }

            // 4. Signal Path Card (collapsible)
            DacCard {
                DacSwitchRow(
                    title = stringResource(R.string.signal_path_title),
                    subtitle = stringResource(R.string.signal_path_subtitle),
                    checked = showSignalPath,
                    onCheckedChange = { showSignalPath = it },
                )
                AnimatedVisibility(
                    visible = showSignalPath,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    ) {
                        SignalPathPanel(
                            playing = playingFormat,
                            outputStatus = outputStatus,
                            bitPerfectReady = bitPerfectReady,
                            activeDsps = activeDsps,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputStatusCard(
    outputStatus: AudioOutputStatus.Snapshot,
    bitPerfectStatus: BitPerfectOutput.Status,
) {
    val (routeTitle, routeIcon) = routeInfo(outputStatus)
    val btCodec = outputStatus.bluetoothTelemetry
        ?.takeIf { outputStatus.routeKind == AudioRouting.Kind.BLUETOOTH && it.codecName.isNotBlank() && it.codecName != "Unknown" }
        ?.codecName
    val currentRateHz = outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull()
    val palette = rememberMelodicSettingsPalette()
    val mixerRateHz = outputStatus.systemMixerRateHz

    DacCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(routeIcon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (btCodec != null) "$routeTitle · $btCodec" else routeTitle,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = bitPerfectStatus.deviceName?.takeIf { bitPerfectStatus.active && it.isNotBlank() }
                            ?: outputStatus.deviceName,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            DacDivider(horizontalPadding = 0.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusMetric(
                    label = stringResource(R.string.dac_metric_output),
                    value = currentRateHz?.let(::formatKhz) ?: "—",
                )
                StatusMetric(
                    label = stringResource(R.string.dac_metric_android_mixer),
                    value = if (bitPerfectStatus.active) {
                        stringResource(R.string.signal_badge_bypassed)
                    } else {
                        mixerRateHz?.let(::formatKhz) ?: "48 kHz"
                    },
                )
                StatusMetric(
                    label = stringResource(R.string.dac_metric_encoding),
                    value = AudioOutputStatus.encodingLabel(outputStatus),
                )
            }
        }
    }
}

@Composable
private fun StatusMetric(label: String, value: String) {
    val palette = rememberMelodicSettingsPalette()
    Column {
        Text(label, color = palette.textSecondary, fontSize = 11.sp)
        Text(value, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OptionTileCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onCardClick: (() -> Unit)? = null,
) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .clickable { onCardClick?.invoke() ?: onCheckedChange(!checked) }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = subtitle,
                color = if (checked) SignalGood else palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            IosSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun SignalPathPanel(
    playing: NerdStats.Snapshot?,
    outputStatus: AudioOutputStatus.Snapshot,
    bitPerfectReady: Boolean,
    activeDsps: List<String>,
) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.rowBg)
            .border(0.75.dp, palette.border, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (playing == null) {
            Text(
                text = stringResource(R.string.signal_path_idle),
                color = palette.textSecondary,
                fontSize = 13.sp,
            )
            return
        }

        val sourceLabel = buildString {
            append(playing.container ?: playing.mimeType?.substringAfter('/')?.uppercase() ?: "PCM")
            playing.bitDepth?.let { append(" · ${it}-bit") }
            playing.sampleRateHz?.let { append(" · ${formatKhz(it)}") }
        }
        SignalStageRow(
            stage = stringResource(R.string.signal_stage_source),
            detail = sourceLabel,
            badge = playing.sourceName ?: stringResource(R.string.signal_badge_source),
            good = true,
        )
        SignalStageRow(
            stage = stringResource(R.string.signal_stage_decoder),
            detail = listOfNotNull(
                outputStatus.decoderName,
                outputStatus.decoderOutputEncoding,
            ).joinToString(" · ").ifBlank { outputStatus.dspFormat },
            badge = stringResource(R.string.signal_badge_exact),
            good = true,
        )
        val dspBypassed = bitPerfectReady || !outputStatus.dspAvailable || activeDsps.isEmpty()
        SignalStageRow(
            stage = stringResource(R.string.signal_stage_dsp),
            detail = if (dspBypassed) {
                outputStatus.dspFormat
            } else {
                "${outputStatus.dspFormat} · ${activeDsps.joinToString(", ")}"
            },
            badge = stringResource(
                if (dspBypassed) R.string.signal_badge_bypassed else R.string.signal_badge_processed,
            ),
            good = dspBypassed,
        )
        val (routeTitle, _) = routeInfo(outputStatus)
        SignalStageRow(
            stage = stringResource(R.string.signal_stage_output),
            detail = listOfNotNull(
                routeTitle,
                (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())?.let(::formatKhz),
                AudioOutputStatus.encodingLabel(outputStatus),
            ).joinToString(" · "),
            badge = if (bitPerfectReady || outputStatus.directPlaybackActual) {
                stringResource(R.string.signal_badge_bitperfect)
            } else {
                stringResource(R.string.signal_badge_mixer)
            },
            good = bitPerfectReady || outputStatus.directPlaybackActual,
        )
    }
}

@Composable
private fun SignalStageRow(
    stage: String,
    detail: String,
    badge: String,
    good: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val palette = rememberMelodicSettingsPalette()
            Text(stage, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background((if (good) SignalGood else SignalWarn).copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = badge,
                color = if (good) SignalGood else SignalWarn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun routeInfo(status: AudioOutputStatus.Snapshot): Pair<String, ImageVector> = when (status.routeKind) {
    AudioRouting.Kind.USB -> stringResource(R.string.dac_route_usb) to Icons.Rounded.Usb
    AudioRouting.Kind.BLUETOOTH -> stringResource(R.string.dac_route_bluetooth) to Icons.Rounded.BluetoothAudio
    AudioRouting.Kind.WIRED -> stringResource(R.string.dac_route_jack) to Icons.Rounded.Headphones
    AudioRouting.Kind.HDMI, AudioRouting.Kind.OTHER -> stringResource(R.string.stage_output_hdmi) to Icons.Rounded.Speaker
    AudioRouting.Kind.PHONE -> stringResource(R.string.dac_route_speaker) to Icons.Rounded.Speaker
}

private fun formatKhz(hz: Int): String =
    if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.US, "%.1f kHz", hz / 1000.0)

@Composable
private fun DacSectionHeading(text: String) {
    val palette = rememberMelodicSettingsPalette()
    Text(
        text = text,
        color = palette.textPrimary.copy(alpha = 0.82f),
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun DacCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape),
        content = content,
    )
}

@Composable
private fun DacDivider(horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp) {
    val palette = rememberMelodicSettingsPalette()
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = horizontalPadding),
        thickness = 0.5.dp,
        color = palette.border,
    )
}

@Composable
private fun DacSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val palette = rememberMelodicSettingsPalette()
            Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = palette.textSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DacSliderRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = palette.textSecondary, fontSize = 12.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(valueLabel, color = palette.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
private fun DacChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else palette.pillUnselectedBg
            val border = if (selected) MaterialTheme.colorScheme.primary else palette.border
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(14.dp))
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) palette.textPrimary else palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun BitPerfectMode.isBitPerfectSupported(): Boolean = when (this) {
    BitPerfectMode.OFF -> true
    BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
    BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
    BitPerfectMode.USB_DIRECT -> true
}

@Composable
private fun bitPerfectModeLabel(mode: BitPerfectMode): String = stringResource(
    when (mode) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

@Composable
private fun bitPerfectModeDescription(mode: BitPerfectMode): String = stringResource(
    when {
        mode == BitPerfectMode.USB_ANDROID && !mode.isBitPerfectSupported() -> R.string.bit_perfect_requires_android_14
        mode == BitPerfectMode.DAP_EXCLUSIVE && !mode.isBitPerfectSupported() -> R.string.bit_perfect_requires_android_8_1
        mode == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        mode == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        mode == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)
