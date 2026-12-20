package com.music.bitchord.ui.melodic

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.sources.DeviceCodecs
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.AudioRouting
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.mixer.MixerStore

private val SoundEngineBg = Color(0xFF0D0D0D)
private val SoundEngineCardBg = Color(0xFF1A1A1A)
private val SoundEngineSheetCardBg = Color(0xFF1E1E22)
private val SoundEngineBorder = Color.White.copy(alpha = 0.08f)
private val SoundEngineSketch = Color(0xFF6A6A70)
private val SoundEngineSecondary = Color(0xFF9A9AA2)
private val SoundEngineActiveDot = Color(0xFF8BE07A)
private val SoundEngineInactiveDot = Color(0xFF5C5C63)

/**
 * Melodic Dark Sound Engine hub screen (`SettingsCategory.AUDIO_REPRODUCTION`),
 * featuring 4 rounded cards with subtle right-side vector sketches that navigate
 * to dedicated Melodic Dark subscreens for Equalizer, Audio FX, Transitions, and DAC output.
 */
@Composable
fun MelodicSoundEngineScreen(
    onBack: () -> Unit,
    onEqualizer: () -> Unit,
    onAudioFx: () -> Unit,
    onTransition: () -> Unit,
    onDacOutput: () -> Unit,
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
    val stageSettings by AppSettings.stageSettings.collectAsStateWithLifecycle()
    val mixerState by MixerStore.state.collectAsStateWithLifecycle()
    val playbackSpeed by AppSettings.playbackSpeed.collectAsStateWithLifecycle()
    val preservePitch by AppSettings.playbackPreservePitch.collectAsStateWithLifecycle()
    val pitchSemitones by AppSettings.playbackPitchSemitones.collectAsStateWithLifecycle()
    val volumeCurve by AppSettings.volumeCurve.collectAsStateWithLifecycle()

    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()

    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()

    val eqStatusLabel = stringResource(
        if (equalizerEnabled) R.string.melodic_status_active else R.string.melodic_status_off,
    )

    val speedModified = playbackSpeed != 1f || !preservePitch || pitchSemitones != 0f
    val activeEffectLabels = buildList {
        if (stageSettings.enabled && !bitPerfectReady) add(stringResource(R.string.melodic_fx_stage_short))
        if (mixerState.enabled && !bitPerfectReady) add(stringResource(R.string.melodic_fx_mixer_short))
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
        smartFade -> stringResource(R.string.crossmix).uppercase()
        crossfade > 0 -> "${stringResource(R.string.crossfade).uppercase()} · ${crossfade}S"
        else -> stringResource(R.string.melodic_status_gapless)
    }

    val dacStatusLabel = when {
        bitPerfectStatus.active -> bitPerfectStatus.deviceName
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: bitPerfectModeLabel(bitPerfectMode).uppercase()
        bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isBitPerfectSupported() ->
            bitPerfectModeLabel(bitPerfectMode).uppercase()
        outputStatus.routeKind == AudioRouting.Kind.USB -> stringResource(R.string.dac_route_usb).uppercase()
        outputStatus.routeKind == AudioRouting.Kind.BLUETOOTH -> stringResource(R.string.dac_route_bluetooth).uppercase()
        outputStatus.routeKind == AudioRouting.Kind.WIRED -> stringResource(R.string.dac_route_jack_short)
        else -> stringResource(R.string.melodic_status_not_connected)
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
        // Circular '<' back button at top-left
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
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
            text = stringResource(R.string.melodic_sound_engine_title),
            color = palette.textPrimary,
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
                onClick = onTransition,
            ) {
                MelodicTransitionSketch(active = transitionActive)
            }

            // Card 4: Audio output & DAC
            MelodicSoundCompactCard(
                title = stringResource(R.string.melodic_sound_engine_dac),
                status = dacStatusLabel,
                onClick = onDacOutput,
            ) {
                MelodicDacPlugSketch(connected = outputStatus.isUsb || bitPerfectStatus.active)
            }
        }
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
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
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
                color = palette.textPrimary,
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
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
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
                color = palette.textPrimary,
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
                color = palette.textSecondary,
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
        val palette = rememberMelodicSettingsPalette()
        Text(
            text = status,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = palette.textSecondary,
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
