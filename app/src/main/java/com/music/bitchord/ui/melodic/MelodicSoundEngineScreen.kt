package com.music.bitchord.ui.melodic

import android.media.AudioFormat
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.sources.DeviceCodecs
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.bitperfect.usb.UsbVolume
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.ui.components.CleanConfirmationAlert
import com.music.bitchord.ui.components.IosSwitch
import kotlin.math.roundToInt

private val SoundEngineBg = Color(0xFF0D0D0D)
private val SoundEngineCardBg = Color(0xFF1A1A1A)
private val SoundEngineSheetBg = Color(0xFF141416)
private val SoundEngineSheetCardBg = Color(0xFF1E1E22)
private val SoundEngineBorder = Color.White.copy(alpha = 0.08f)
private val SoundEngineSketch = Color(0xFF6A6A70)
private val SoundEngineSecondary = Color(0xFF9A9AA2)
private val SoundEngineActiveDot = Color(0xFF8BE07A)
private val SoundEngineInactiveDot = Color(0xFF5C5C63)

private enum class SoundEngineSheet {
    TRANSITION,
    DAC_OUTPUT,
}

/**
 * Melodic Dark Sound Engine hub screen (`SettingsCategory.AUDIO_REPRODUCTION`),
 * featuring 4 rounded cards with subtle right-side vector sketches and clean
 * 0%-shader bottom sheets for audio effects, transitions, and DAC output.
 */
@Composable
fun MelodicSoundEngineScreen(
    onBack: () -> Unit,
    onEqualizer: () -> Unit,
    onAudioFx: () -> Unit,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val parametricEq by AppSettings.parametricEqSettings.collectAsStateWithLifecycle()
    val equalizerEnabled = parametricEq.enabled
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessFx by AppSettings.loudnessFx.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val dolbyAtmosSupported = DeviceCodecs.playsDolbyAtmos
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val monoAudio by AppSettings.monoAudio.collectAsStateWithLifecycle()
    val eightDAudio by AppSettings.eightDAudio.collectAsStateWithLifecycle()
    val reverbSettings by AppSettings.reverbSettings.collectAsStateWithLifecycle()
    val playbackSpeed by AppSettings.playbackSpeed.collectAsStateWithLifecycle()
    val preservePitch by AppSettings.playbackPreservePitch.collectAsStateWithLifecycle()
    val pitchSemitones by AppSettings.playbackPitchSemitones.collectAsStateWithLifecycle()
    val volumeCurve by AppSettings.volumeCurve.collectAsStateWithLifecycle()

    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val crossfadeOnSkip by AppSettings.crossfadeOnSkip.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixModels by AutomixModels.state.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()

    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()

    var activeSheet by remember { mutableStateOf<SoundEngineSheet?>(null) }
    var confirmDeleteAutomixModel by remember { mutableStateOf(false) }

    val eqStatusLabel = stringResource(
        if (equalizerEnabled) R.string.melodic_status_active else R.string.melodic_status_off,
    )

    val speedModified = playbackSpeed != 1f || !preservePitch || pitchSemitones != 0f
    val activeEffectLabels = buildList {
        if ((loudnessNormalization || loudnessFx.enabled) && !bitPerfectReady) add(stringResource(R.string.melodic_fx_normalization))
        if (eightDAudio.enabled && !bitPerfectReady) add(stringResource(R.string.melodic_fx_8d_short))
        if (reverbSettings.enabled && !bitPerfectReady) add(stringResource(R.string.melodic_fx_reverb_short))
        if (spatialAudio && !bitPerfectReady) add(stringResource(R.string.melodic_fx_spatial))
        if (monoAudio && !bitPerfectReady) add(stringResource(R.string.melodic_fx_mono_short))
        if (dolbyAtmos && dolbyAtmosSupported && !bitPerfectReady) add(stringResource(R.string.melodic_fx_dolby_atmos))
        if (speedModified) add(stringResource(R.string.melodic_fx_speed_short))
        if (volumeCurve.enabled) add(stringResource(R.string.melodic_fx_volume_short))
    }
    val fxActive = activeEffectLabels.isNotEmpty()
    val fxStatusLabel = when {
        activeEffectLabels.isEmpty() -> stringResource(R.string.melodic_status_off)
        activeEffectLabels.size <= 2 -> activeEffectLabels.joinToString(" · ")
        else -> "${activeEffectLabels.take(2).joinToString(" · ")} +${activeEffectLabels.size - 2}"
    }

    val transitionActive = !bitPerfectReady && (smartFade || crossfade > 0)
    val transitionStatusLabel = when {
        smartFade -> stringResource(R.string.automix).uppercase()
        crossfade > 0 -> "${stringResource(R.string.crossfade).uppercase()} · ${crossfade}S"
        else -> stringResource(R.string.melodic_status_disabled)
    }

    val dacStatusLabel = when {
        bitPerfectStatus.active -> bitPerfectStatus.deviceName
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: bitPerfectModeLabel(bitPerfectMode).uppercase()
        bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isBitPerfectSupported() ->
            bitPerfectModeLabel(bitPerfectMode).uppercase()
        outputStatus.isUsb -> stringResource(R.string.melodic_status_connected)
        else -> stringResource(R.string.melodic_status_not_connected)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SoundEngineBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        // Circular '<' back button at top-left
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(SoundEngineSheetCardBg)
                .border(0.75.dp, SoundEngineBorder, CircleShape)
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
            text = stringResource(R.string.melodic_sound_engine_title),
            color = Color.White,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 22.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Card 1: Equalizer
            MelodicSoundBigCard(
                title = stringResource(R.string.equalizer),
                status = eqStatusLabel,
                active = equalizerEnabled,
                onClick = onEqualizer,
            ) {
                MelodicEqualizerSketch(enabled = equalizerEnabled)
            }

            // Card 2: Audio effects
            MelodicSoundBigCard(
                title = stringResource(R.string.melodic_sound_engine_effects),
                status = fxStatusLabel,
                active = fxActive,
                onClick = onAudioFx,
            ) {
                MelodicFxSketch(active = fxActive)
            }

            // Card 3: Transition
            MelodicSoundCompactCard(
                title = stringResource(R.string.melodic_sound_engine_transition),
                status = transitionStatusLabel,
                onClick = { activeSheet = SoundEngineSheet.TRANSITION },
            ) {
                MelodicTransitionSketch(active = transitionActive)
            }

            // Card 4: Audio output & DAC
            MelodicSoundCompactCard(
                title = stringResource(R.string.melodic_sound_engine_dac),
                status = dacStatusLabel,
                onClick = { activeSheet = SoundEngineSheet.DAC_OUTPUT },
            ) {
                MelodicDacPlugSketch(connected = outputStatus.isUsb || bitPerfectStatus.active)
            }
        }
    }

    when (activeSheet) {
        SoundEngineSheet.TRANSITION -> MelodicTransitionSheet(
            bitPerfectReady = bitPerfectReady,
            crossfade = crossfade,
            crossfadeOnSkip = crossfadeOnSkip,
            smartFade = smartFade,
            automixModels = automixModels,
            automixPerformance = automixPerformance,
            sleepTimerFadeOut = sleepTimerFadeOut,
            onRequestDeleteAutomixModel = { confirmDeleteAutomixModel = true },
            onDismiss = { activeSheet = null },
        )

        SoundEngineSheet.DAC_OUTPUT -> MelodicDacOutputSheet(
            outputStatus = outputStatus,
            outputPcmMode = outputPcmMode,
            preferUsbDac = preferUsbDac,
            bitPerfectMode = bitPerfectMode,
            bitPerfectStatus = bitPerfectStatus,
            dacVolume = dacVolume,
            usbAllowFixedVolume = usbAllowFixedVolume,
            convertForLimitedDac = convertForLimitedDac,
            onConfirmBitPerfect = onConfirmBitPerfect,
            onConfirmFixedVolume = onConfirmFixedVolume,
            onDismiss = { activeSheet = null },
        )

        null -> Unit
    }

    if (confirmDeleteAutomixModel) {
        CleanConfirmationAlert(
            title = stringResource(R.string.automix_model_delete_title),
            description = stringResource(
                R.string.automix_model_delete_warning,
                (AutomixModels.totalBytes / 1_000_000).toInt(),
            ),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                confirmDeleteAutomixModel = false
                AppSettings.setSmartFadeEnabled(false)
                AutomixModels.delete()
            },
            onDismiss = { confirmDeleteAutomixModel = false },
            destructive = true,
        )
    }
}

@Composable
private fun MelodicSoundBigCard(
    title: String,
    status: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sketch: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .clip(shape)
            .background(SoundEngineCardBg)
            .border(0.75.dp, SoundEngineBorder, shape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.matchParentSize()) { sketch() }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 18.dp),
        ) {
            MelodicStatusLine(
                status = status,
                active = active,
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(Modifier.height(30.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MelodicSoundCompactCard(
    title: String,
    status: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sketch: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(SoundEngineCardBg)
            .border(0.75.dp, SoundEngineBorder, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.matchParentSize()) { sketch() }
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .fillMaxWidth(0.68f),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = status,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = SoundEngineSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MelodicStatusLine(
    status: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val dotColor by animateColorAsState(
        targetValue = if (active) SoundEngineActiveDot else SoundEngineInactiveDot,
        animationSpec = tween(250),
        label = "melodicStatusDot",
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = status,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = SoundEngineSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BoxScope.MelodicEqualizerSketch(enabled: Boolean) {
    val density = LocalDensity.current
    val panelStroke = remember(density) { Stroke(with(density) { 3.dp.toPx() }) }
    val knobStroke = remember(density) { Stroke(with(density) { 3.5.dp.toPx() }) }
    Canvas(Modifier.fillMaxSize()) {
        val panel = size.height * 1.02f
        val origin = Offset(size.width - panel * 0.76f, size.height * 0.06f)
        rotate(-14f, Offset(origin.x + panel / 2f, origin.y + panel / 2f)) {
            drawRoundRect(
                color = SoundEngineSketch,
                topLeft = origin,
                size = Size(panel, panel),
                cornerRadius = CornerRadius(panel * 0.2f),
                style = panelStroke,
            )
            val top = origin.y + panel * 0.17f
            val bottom = origin.y + panel * 0.83f
            val midY = (top + bottom) / 2f
            val halfSpan = (bottom - top) / 2f
            val lineW = 3.5.dp.toPx()
            val knobR = 10.dp.toPx()
            val knobColor = if (enabled) Color(0xFFB5B5BC) else SoundEngineSketch
            val offsets = if (enabled) floatArrayOf(0.32f, -0.22f, 0.45f) else floatArrayOf(0f, 0f, 0f)
            for (i in 0..2) {
                val x = origin.x + panel * (0.25f + i * 0.22f)
                drawLine(SoundEngineSketch, Offset(x, top), Offset(x, bottom), lineW, StrokeCap.Round)
                val y = midY - offsets[i] * halfSpan
                drawCircle(SoundEngineCardBg, knobR, Offset(x, y))
                drawCircle(knobColor, knobR, Offset(x, y), style = knobStroke)
            }
        }
    }
}

@Composable
private fun BoxScope.MelodicFxSketch(active: Boolean) {
    val measurer = rememberTextMeasurer()
    val strokeColor = if (active) Color.White.copy(alpha = 0.55f) else SoundEngineSketch
    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val style = TextStyle(
                    fontWeight = FontWeight.Light,
                    fontStyle = FontStyle.Italic,
                    fontSize = (size.height / density * 1.02f).sp,
                    drawStyle = Stroke(width = 1.6.dp.toPx()),
                )
                val layout = measurer.measure("FX", style)
                val topLeft = Offset(
                    x = size.width - layout.size.width * 0.88f,
                    y = (size.height - layout.size.height) / 2f + size.height * 0.06f,
                )
                onDrawBehind {
                    drawText(layout, color = strokeColor, topLeft = topLeft)
                }
            },
    )
}

@Composable
private fun BoxScope.MelodicTransitionSketch(active: Boolean) {
    val color = if (active) Color.White.copy(alpha = 0.65f) else SoundEngineSketch.copy(alpha = 0.7f)
    Canvas(
        Modifier
            .fillMaxHeight()
            .width(56.dp)
            .align(Alignment.CenterEnd)
            .padding(end = 18.dp, top = 20.dp, bottom = 20.dp),
    ) {
        val w = size.width
        val h = size.height
        val out = Path().apply {
            moveTo(0f, 0f)
            cubicTo(w * 0.5f, 0f, w * 0.5f, h, w, h)
        }
        val inn = Path().apply {
            moveTo(0f, h)
            cubicTo(w * 0.5f, h, w * 0.5f, 0f, w, 0f)
        }
        drawPath(out, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(inn, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun BoxScope.MelodicDacPlugSketch(connected: Boolean) {
    val color = if (connected) Color.White.copy(alpha = 0.75f) else SoundEngineSketch.copy(alpha = 0.65f)
    val density = LocalDensity.current
    val headStroke = remember(density) { Stroke(with(density) { 1.6.dp.toPx() }) }
    val bodyStroke = remember(density) { Stroke(with(density) { 2.dp.toPx() }) }
    Canvas(
        Modifier
            .fillMaxHeight()
            .width(72.dp)
            .align(Alignment.CenterEnd)
            .padding(end = 18.dp, top = 22.dp, bottom = 22.dp),
    ) {
        val mid = size.height / 2f
        val head = Size(size.width * 0.18f, size.height * 0.36f)
        drawRoundRect(color, Offset(0f, mid - head.height / 2f), head, CornerRadius(1.5.dp.toPx()), style = headStroke)
        val body = Size(size.width * 0.42f, size.height * 0.62f)
        drawRoundRect(color, Offset(head.width, mid - body.height / 2f), body, CornerRadius(4.dp.toPx()), style = bodyStroke)
        drawLine(color, Offset(head.width + body.width, mid), Offset(size.width, mid), 2.dp.toPx(), StrokeCap.Round)
    }
}

// ---- Bottom Sheets ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicEngineModalSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SoundEngineSheetBg,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            content()
        }
    }
}

@Composable
private fun MelodicEffectsSheet(
    bitPerfectReady: Boolean,
    loudnessNormalization: Boolean,
    loudnessOffOnSpeaker: Boolean,
    dolbyAtmos: Boolean,
    dolbyAtmosSupported: Boolean,
    spatialAudio: Boolean,
    playingDolbyAtmos: Boolean,
    skipSilence: Boolean,
    isFloatPcm: Boolean,
    onDismiss: () -> Unit,
) {
    MelodicEngineModalSheet(
        title = stringResource(R.string.melodic_sound_engine_effects),
        onDismiss = onDismiss,
    ) {
        MelodicSheetCard(enabled = !bitPerfectReady) {
            MelodicSwitchRow(
                title = stringResource(R.string.loudness_normalization),
                subtitle = stringResource(R.string.loudness_normalization_subtitle),
                checked = loudnessNormalization,
                enabled = !bitPerfectReady,
                onCheckedChange = AppSettings::setLoudnessNormalization,
            )
            MelodicSheetDivider()
            MelodicSwitchRow(
                title = stringResource(R.string.loudness_off_on_speaker),
                checked = loudnessOffOnSpeaker,
                enabled = !bitPerfectReady,
                onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
            )
            MelodicSheetDivider()
            MelodicSwitchRow(
                title = stringResource(R.string.dolby_atmos),
                subtitle = stringResource(
                    if (dolbyAtmosSupported) R.string.dolby_atmos_subtitle else R.string.dolby_atmos_unavailable,
                ),
                checked = dolbyAtmos && dolbyAtmosSupported,
                enabled = !bitPerfectReady && dolbyAtmosSupported,
                onCheckedChange = AppSettings::setDolbyAtmos,
            )
            MelodicSheetDivider()
            MelodicSwitchRow(
                title = stringResource(R.string.spatial_audio),
                subtitle = stringResource(
                    if (playingDolbyAtmos) R.string.spatial_audio_atmos_subtitle else R.string.spatial_audio_subtitle,
                ),
                checked = spatialAudio,
                enabled = !bitPerfectReady,
                onCheckedChange = AppSettings::setSpatialAudio,
            )
            MelodicSheetDivider()
            MelodicSwitchRow(
                title = stringResource(R.string.skip_silence),
                subtitle = stringResource(
                    if (isFloatPcm) R.string.skip_silence_float_subtitle else R.string.skip_silence_subtitle,
                ),
                checked = skipSilence,
                enabled = !bitPerfectReady,
                onCheckedChange = AppSettings::setSkipSilence,
            )
        }
        if (bitPerfectReady) {
            Text(
                text = stringResource(R.string.bit_perfect_bypassed_footer),
                color = SoundEngineSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun MelodicTransitionSheet(
    bitPerfectReady: Boolean,
    crossfade: Int,
    crossfadeOnSkip: Boolean,
    smartFade: Boolean,
    automixModels: AutomixModels.State,
    automixPerformance: AutomixPerformanceMode,
    sleepTimerFadeOut: Boolean,
    onRequestDeleteAutomixModel: () -> Unit,
    onDismiss: () -> Unit,
) {
    MelodicEngineModalSheet(
        title = stringResource(R.string.melodic_sound_engine_transition),
        onDismiss = onDismiss,
    ) {
        MelodicSheetCard(enabled = !bitPerfectReady) {
            if (!smartFade) {
                MelodicSliderRow(
                    title = stringResource(R.string.crossfade),
                    subtitle = stringResource(R.string.crossfade_subtitle),
                    valueLabel = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                    value = crossfade.toFloat(),
                    valueRange = 0f..12f,
                    steps = 11,
                    enabled = !bitPerfectReady,
                    onValueChange = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                )
                MelodicSheetDivider()
            }
            MelodicSwitchRow(
                title = stringResource(R.string.crossfade_on_skip),
                subtitle = stringResource(R.string.crossfade_on_skip_subtitle),
                checked = crossfadeOnSkip,
                enabled = !bitPerfectReady,
                onCheckedChange = {
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_CROSSFADE_ON_NEXT)
                    AppSettings.setCrossfadeOnSkip(it)
                },
            )
            MelodicSheetDivider()
            MelodicSwitchRow(
                title = stringResource(R.string.automix),
                subtitle = stringResource(
                    if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle,
                ),
                checked = smartFade,
                enabled = !bitPerfectReady,
                onCheckedChange = { on ->
                    if (on) AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                    AppSettings.setSmartFadeEnabled(on)
                },
            )
        }

        // Automix ONNX model & performance card
        val modelMb = (AutomixModels.totalBytes / 1_000_000).toInt()
        MelodicSheetCard {
            val (modelSubtitle, modelAction, actionColor, onModelClick) = when (val model = automixModels) {
                is AutomixModels.State.Downloading -> Quad(
                    stringResource(R.string.automix_models_downloading, modelMb, (model.fraction * 100).toInt()),
                    null,
                    Color.White,
                    null,
                )
                AutomixModels.State.Failed -> Quad(
                    stringResource(R.string.automix_models_failed),
                    stringResource(R.string.retry),
                    MaterialTheme.colorScheme.primary,
                    {
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                        AutomixModels.download()
                    },
                )
                AutomixModels.State.Ready -> Quad(
                    stringResource(R.string.automix_model_ready, modelMb),
                    stringResource(R.string.delete),
                    MaterialTheme.colorScheme.error,
                    {
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                        onRequestDeleteAutomixModel()
                    },
                )
                AutomixModels.State.Missing -> Quad(
                    stringResource(R.string.automix_model_missing),
                    stringResource(R.string.automix_model_download, modelMb),
                    MaterialTheme.colorScheme.primary,
                    {
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                        AutomixModels.download()
                    },
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onModelClick != null) Modifier.clickable(onClick = onModelClick) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.automix_model),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = modelSubtitle,
                    color = SoundEngineSecondary,
                    fontSize = 13.sp,
                )
                if (modelAction != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = modelAction,
                        color = actionColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            MelodicSheetDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (bitPerfectReady) 0.45f else 1f)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.automix_performance),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.automix_performance_subtitle),
                    color = SoundEngineSecondary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                MelodicChipRow(
                    options = AutomixPerformanceMode.entries.map {
                        when (it) {
                            AutomixPerformanceMode.EFFICIENT -> stringResource(R.string.automix_mode_efficient)
                            AutomixPerformanceMode.BALANCED -> stringResource(R.string.automix_mode_balanced)
                            AutomixPerformanceMode.PERFORMANCE -> stringResource(R.string.automix_mode_performance)
                        }
                    },
                    selectedIndex = AutomixPerformanceMode.entries.indexOf(automixPerformance),
                    enabled = !bitPerfectReady,
                    onSelect = { AppSettings.setAutomixPerformanceMode(AutomixPerformanceMode.entries[it]) },
                )
            }
        }

        MelodicSheetCard {
            MelodicSwitchRow(
                title = stringResource(R.string.sleep_timer_fade_out),
                subtitle = stringResource(R.string.sleep_timer_fade_out_subtitle),
                checked = sleepTimerFadeOut,
                onCheckedChange = {
                    AppSettings.markFeatureSeen(AppSettings.FEATURE_SLEEP_TIMER_FADE_OUT)
                    AppSettings.setSleepTimerFadeOut(it)
                },
            )
        }
    }
}

@Composable
private fun MelodicDacOutputSheet(
    outputStatus: AudioOutputStatus.Snapshot,
    outputPcmMode: OutputPcmMode,
    preferUsbDac: Boolean,
    bitPerfectMode: BitPerfectMode,
    bitPerfectStatus: BitPerfectOutput.Status,
    dacVolume: UsbVolume.Snapshot?,
    usbAllowFixedVolume: Boolean,
    convertForLimitedDac: Boolean,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    onDismiss: () -> Unit,
) {
    MelodicEngineModalSheet(
        title = stringResource(R.string.melodic_sound_engine_dac),
        onDismiss = onDismiss,
    ) {
        val outputSummary = buildString {
            append(outputStatus.sink)
            append(" · ")
            append(outputStatus.deviceName)
            (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                ?.let { append(" · ${it / 1000.0} kHz") }
            append(" · ")
            append(AudioOutputStatus.encodingLabel(outputStatus))
        }

        MelodicSheetCard {
            MelodicSwitchRow(
                title = stringResource(R.string.prefer_usb_dac),
                subtitle = if (outputStatus.isUsb) stringResource(R.string.connected) else null,
                checked = preferUsbDac,
                onCheckedChange = AppSettings::setPreferUsbDac,
            )
            MelodicSheetDivider()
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
                    color = SoundEngineSecondary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                MelodicChipRow(
                    options = OutputPcmMode.entries.map(OutputPcmMode::label),
                    selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                    onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                )
            }
        }

        // Bit-Perfect mode card
        MelodicSheetCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        color = SoundEngineSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            BitPerfectMode.entries.forEach { mode ->
                val supported = mode.isBitPerfectSupported()
                val selected = mode == bitPerfectMode
                MelodicSheetDivider()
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
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            text = bitPerfectModeDescription(mode),
                            color = SoundEngineSecondary,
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

        if (dacVolume != null || bitPerfectMode == BitPerfectMode.USB_DIRECT ||
            (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isBitPerfectSupported())
        ) {
            MelodicSheetCard {
                var needsDivider = false
                if (dacVolume != null) {
                    MelodicSliderRow(
                        title = stringResource(R.string.dac_volume),
                        subtitle = stringResource(R.string.dac_volume_subtitle),
                        valueLabel = "%.1f dB".format(dacVolume.currentDb),
                        value = dacVolume.currentDb.toFloat(),
                        valueRange = dacVolume.minDb.toFloat()..dacVolume.maxDb.toFloat(),
                        steps = 0,
                        onValueChange = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                    )
                    needsDivider = true
                }
                if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                    if (needsDivider) MelodicSheetDivider()
                    MelodicSwitchRow(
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
                    if (needsDivider) MelodicSheetDivider()
                    MelodicSwitchRow(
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

@Composable
private fun MelodicSheetCard(
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(SoundEngineSheetCardBg)
            .border(0.75.dp, SoundEngineBorder, shape),
        content = content,
    )
}

@Composable
private fun MelodicSheetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = Color.White.copy(alpha = 0.08f),
    )
}

@Composable
private fun MelodicSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = SoundEngineSecondary,
                    fontSize = 12.sp,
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
private fun MelodicSliderRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = subtitle,
                    color = SoundEngineSecondary,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = valueLabel,
                color = SoundEngineSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
private fun MelodicChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else SoundEngineCardBg
            val border = if (selected) MaterialTheme.colorScheme.primary else SoundEngineBorder
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { onSelect(index) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else SoundEngineSecondary,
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
