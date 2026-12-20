package com.music.bitchord.ui.melodic

import android.os.Build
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.ui.components.IosSwitch

private val DacBg = Color(0xFF0D0D0D)
private val DacCardBg = Color(0xFF1A1A1A)
private val DacChipBg = Color(0xFF232327)
private val DacBorder = Color.White.copy(alpha = 0.08f)
private val DacSecondary = Color(0xFF9A9AA2)

/**
 * Melodic Dark Audio output & DAC subscreen:
 * Output PCM precision, Prefer USB DAC, Bit-Perfect output mode,
 * DAC hardware volume, USB fixed volume, and resample for limited DACs.
 */
@Composable
fun MelodicDacOutputScreen(
    onBack: () -> Unit,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()

    val outputSummary = buildString {
        append(outputStatus.sink)
        append(" · ")
        append(outputStatus.deviceName)
        (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
            ?.let { append(" · ${it / 1000.0} kHz") }
        append(" · ")
        append(AudioOutputStatus.encodingLabel(outputStatus))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DacBg)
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
                .background(DacChipBg)
                .border(0.75.dp, DacBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.melodic_sound_engine_dac),
            color = Color.White,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Output precision & Prefer USB DAC
            DacCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.output_precision),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = outputSummary,
                        color = DacSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutputPcmMode.entries.forEach { mode ->
                            val selected = mode == outputPcmMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color.White else DacChipBg)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (selected) Color.White else DacBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { AppSettings.setOutputPcmMode(mode) }
                                    .padding(vertical = 9.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) Color.Black else DacSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                DacDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { AppSettings.setPreferUsbDac(!preferUsbDac) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.prefer_usb_dac),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (outputStatus.isUsb) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.connected).uppercase(),
                                    color = Color(0xFF8BE07A),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF8BE07A).copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    IosSwitch(
                        checked = preferUsbDac,
                        onCheckedChange = AppSettings::setPreferUsbDac,
                    )
                }
            }

            // Bit-Perfect mode card
            DacCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.bit_perfect_output),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (bitPerfectStatus.fallbackReason != null && bitPerfectMode != BitPerfectMode.OFF) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.bit_perfect_status_unavailable, bitPerfectStatus.fallbackReason!!),
                            color = DacSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                BitPerfectMode.entries.forEach { mode ->
                    val supported = mode.isSupportedInMelodic()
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
                                text = bitPerfectLabel(mode),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Text(
                                text = bitPerfectDesc(mode),
                                color = DacSecondary,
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

            // Conditional DAC volume, fixed volume & limited DAC conversion
            val hasExtraDacOptions = dacVolume != null ||
                bitPerfectMode == BitPerfectMode.USB_DIRECT ||
                (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupportedInMelodic())
            if (hasExtraDacOptions) {
                DacCard {
                    var needsDivider = false
                    dacVolume?.let { volume ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.dac_volume),
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.dac_volume_subtitle),
                                        color = DacSecondary,
                                        fontSize = 12.sp,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "%.1f dB".format(volume.currentDb),
                                    color = DacSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = volume.currentDb.toFloat(),
                                onValueChange = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                                valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                                ),
                            )
                        }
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
                    if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupportedInMelodic()) {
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
        }
    }
}

@Composable
private fun DacCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DacCardBg)
            .border(0.75.dp, DacBorder, shape),
        content = content,
    )
}

@Composable
private fun DacDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = Color.White.copy(alpha = 0.08f),
    )
}

@Composable
private fun DacSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = DacSecondary,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

private fun BitPerfectMode.isSupportedInMelodic(): Boolean = when (this) {
    BitPerfectMode.OFF -> true
    BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
    BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
    BitPerfectMode.USB_DIRECT -> true
}

@Composable
private fun bitPerfectLabel(mode: BitPerfectMode): String = stringResource(
    when (mode) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

@Composable
private fun bitPerfectDesc(mode: BitPerfectMode): String = stringResource(
    when {
        mode == BitPerfectMode.USB_ANDROID && !mode.isSupportedInMelodic() -> R.string.bit_perfect_requires_android_14
        mode == BitPerfectMode.DAP_EXCLUSIVE && !mode.isSupportedInMelodic() -> R.string.bit_perfect_requires_android_8_1
        mode == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        mode == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        mode == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)
