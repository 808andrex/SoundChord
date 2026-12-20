package com.music.bitchord.ui.melodic

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.sources.DeviceCodecs
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.parametric.EightDAudioSettings
import com.music.bitchord.playback.audio.mixer.MixerStore
import com.music.bitchord.playback.audio.parametric.ReverbPresets
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.melodic.mixer.MelodicMixerCard
import com.music.bitchord.ui.melodic.stage.MelodicStageCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private val FxBg = Color(0xFF0D0D0D)
private val FxCardBg = Color(0xFF1A1A1A)
private val FxPanelBg = Color(0xFF141416)
private val FxChipBg = Color(0xFF232327)
private val FxBorder = Color.White.copy(alpha = 0.08f)
private val FxSecondary = Color(0xFF9A9AA2)

/**
 * Melodic Dark Audio FX screen (Stage 1):
 * - Loudness & Normalization
 * - Spatial Audio & Mono Audio
 * - Dolby Atmos & Surround (with live decoder / Android Spatializer diagnostics)
 * - Playback Speed & Pitch
 * - Exponential Volume Curve
 */
@Composable
fun MelodicAudioFxScreen(
    onBack: () -> Unit,
    onOpenStage: () -> Unit,
    onOpenMixer: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MixerStore.init(context) }
    val (t, dt) = rememberFxAnimationClock()

    val stageSettings by AppSettings.stageSettings.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val loudnessFx by AppSettings.loudnessFx.collectAsStateWithLifecycle()
    val eightDAudio by AppSettings.eightDAudio.collectAsStateWithLifecycle()
    val reverbSettings by AppSettings.reverbSettings.collectAsStateWithLifecycle()
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val monoAudio by AppSettings.monoAudio.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val dolbyAtmosSupported = DeviceCodecs.playsDolbyAtmos
    val playbackSpeed by AppSettings.playbackSpeed.collectAsStateWithLifecycle()
    val preservePitch by AppSettings.playbackPreservePitch.collectAsStateWithLifecycle()
    val pitchSemitones by AppSettings.playbackPitchSemitones.collectAsStateWithLifecycle()
    val volumeCurve by AppSettings.volumeCurve.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val playingDolbyAtmos = playingFormat?.isDolbyAtmos == true

    var spatializerStateRes by remember { mutableStateOf(R.string.melodic_fx_needs_android_12) }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            spatializerStateRes = withContext(Dispatchers.Default) {
                readSpatializerState(context)
            }
        }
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
        // Circular '<' back button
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
            text = stringResource(R.string.melodic_sound_engine_effects),
            color = palette.textPrimary,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // 0. 3D Simulation ("Stage")
            MelodicStageCard(
                settings = stageSettings,
                enabled = !bitPerfectReady,
                t = t,
                onOpenRoom = onOpenStage,
            )

            // 0'. Sound Mixer
            MelodicMixerCard(
                enabled = !bitPerfectReady,
                onOpenMixer = onOpenMixer,
            )

            // 0a. Reverb (Freeverb)
            FxEffectCard(
                enabled = !bitPerfectReady,
                picture = { MelodicReverbPicture(settings = reverbSettings, t = t) },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.melodic_fx_reverb_title),
                        checked = reverbSettings.enabled,
                        enabled = !bitPerfectReady,
                        onCheckedChange = { on -> AppSettings.updateReverb { it.copy(enabled = on) } },
                    )
                },
                expanded = reverbSettings.enabled,
                options = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReverbPresets.All.forEach { preset ->
                            FxChip(
                                label = reverbPresetLabel(preset.id),
                                selected = reverbSettings.presetId == preset.id,
                                onClick = { AppSettings.updateReverb { it.withPreset(preset) } },
                            )
                        }
                        if (reverbSettings.presetId == null) {
                            FxChip(
                                label = stringResource(R.string.melodic_fx_reverb_custom),
                                selected = true,
                                onClick = {},
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FxPanel {
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_mix),
                            valueText = "${(reverbSettings.mix * 100).roundToInt()}%",
                            value = reverbSettings.mix,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(mix = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_room_size),
                            valueText = "${(reverbSettings.roomSize * 100).roundToInt()}%",
                            value = reverbSettings.roomSize,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(roomSize = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_damping),
                            valueText = "${(reverbSettings.damping * 100).roundToInt()}%",
                            value = reverbSettings.damping,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(damping = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_wet),
                            valueText = "${(reverbSettings.wet * 100).roundToInt()}%",
                            value = reverbSettings.wet,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(wet = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_dry),
                            valueText = "${(reverbSettings.dry * 100).roundToInt()}%",
                            value = reverbSettings.dry,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(dry = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_width),
                            valueText = "${(reverbSettings.width * 100).roundToInt()}%",
                            value = reverbSettings.width,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(width = v, presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_pre_delay),
                            valueText = "${reverbSettings.preDelayMs.roundToInt()} ms",
                            value = reverbSettings.preDelayMs,
                            valueRange = 0f..120f,
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(preDelayMs = v.roundToInt().toFloat(), presetId = null) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_low_cut),
                            valueText = "${reverbSettings.lowCutHz.roundToInt()} Hz",
                            value = log10(reverbSettings.lowCutHz.coerceIn(20f, 1000f)),
                            valueRange = log10(20f)..log10(1000f),
                            onValueChange = { v -> AppSettings.updateReverb { it.copy(lowCutHz = 10f.pow(v).roundToInt().toFloat(), presetId = null) } },
                        )
                    }
                },
            )

            // 0b. 8D Audio
            FxEffectCard(
                enabled = !bitPerfectReady,
                picture = { MelodicEightDPicture(settings = eightDAudio, dt = dt, t = t) },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.melodic_fx_8d_title),
                        subtitle = stringResource(R.string.melodic_fx_8d_subtitle),
                        checked = eightDAudio.enabled,
                        enabled = !bitPerfectReady,
                        onCheckedChange = { on -> AppSettings.updateEightD { it.copy(enabled = on) } },
                    )
                },
                expanded = eightDAudio.enabled,
                options = {
                    val eightDPresets = listOf(
                        stringResource(R.string.melodic_fx_8d_chill) to EightDAudioSettings.Chill,
                        stringResource(R.string.melodic_fx_8d_balanced) to EightDAudioSettings.Balanced,
                        stringResource(R.string.melodic_fx_8d_extreme) to EightDAudioSettings.Extreme,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        eightDPresets.forEach { (label, preset) ->
                            val selected = eightDAudio.rotationSpeedHz == preset.rotationSpeedHz &&
                                eightDAudio.depth == preset.depth &&
                                eightDAudio.reverbLevel == preset.reverbLevel
                            FxChip(
                                label = label,
                                selected = selected,
                                onClick = { AppSettings.updateEightD { preset } },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FxPanel {
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_8d_rotation_speed),
                            valueText = stringResource(
                                R.string.melodic_fx_8d_rotation_value,
                                eightDAudio.rotationSpeedHz,
                                1f / eightDAudio.rotationSpeedHz.coerceAtLeast(0.05f),
                            ),
                            value = eightDAudio.rotationSpeedHz,
                            valueRange = 0.05f..0.5f,
                            onValueChange = { v ->
                                val rounded = (v * 20).roundToInt() / 20f
                                AppSettings.updateEightD { it.copy(rotationSpeedHz = rounded) }
                            },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_8d_spatial_depth),
                            valueText = "${(eightDAudio.depth * 100).roundToInt()}%",
                            value = eightDAudio.depth,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateEightD { it.copy(depth = v) } },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_8d_room_reverb),
                            valueText = "${(eightDAudio.reverbLevel * 100).roundToInt()}%",
                            value = eightDAudio.reverbLevel,
                            valueRange = 0f..1f,
                            onValueChange = { v -> AppSettings.updateEightD { it.copy(reverbLevel = v) } },
                        )
                    }
                },
            )

            // 1. Loudness & Normalization
            FxEffectCard(
                enabled = !bitPerfectReady,
                picture = {
                    MelodicLoudnessPicture(
                        enabled = (loudnessFx.enabled || loudnessNormalization) && !bitPerfectReady,
                        t = t,
                        dt = dt,
                    )
                },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.melodic_fx_loudness_boost_title),
                        checked = loudnessFx.enabled,
                        enabled = !bitPerfectReady,
                        onCheckedChange = { on -> AppSettings.updateLoudnessFx { it.copy(enabled = on) } },
                    )
                },
                expanded = loudnessFx.enabled,
                options = {
                    val loudnessPresets = listOf(
                        Triple(stringResource(R.string.melodic_fx_loudness_gentle), 2f, 0.15f),
                        Triple(stringResource(R.string.melodic_fx_loudness_punchy), 4f, 0.3f),
                        Triple(stringResource(R.string.melodic_fx_loudness_night), 3f, 0.85f),
                        Triple(stringResource(R.string.melodic_fx_loudness_max), 9f, 0.5f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        loudnessPresets.forEach { (label, boost, comp) ->
                            FxChip(
                                label = label,
                                selected = loudnessFx.boostDb == boost && loudnessFx.compression == comp,
                                onClick = { AppSettings.updateLoudnessFx { it.copy(boostDb = boost, compression = comp) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FxPanel {
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_boost),
                            valueText = "+${String.format(Locale.ROOT, "%.1f", loudnessFx.boostDb)} dB",
                            value = loudnessFx.boostDb,
                            valueRange = 0f..12f,
                            onValueChange = { v ->
                                val rounded = (v * 2).roundToInt() / 2f
                                AppSettings.updateLoudnessFx { it.copy(boostDb = rounded) }
                            },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_compression),
                            valueText = "${(loudnessFx.compression * 100).roundToInt()}%",
                            value = loudnessFx.compression,
                            valueRange = 0f..1f,
                            onValueChange = { v ->
                                val rounded = (v * 100).roundToInt() / 100f
                                AppSettings.updateLoudnessFx { it.copy(compression = rounded) }
                            },
                        )
                    }
                },
                footer = {
                    Spacer(Modifier.height(8.dp))
                    FxPanel {
                        FxToggleRow(
                            title = stringResource(R.string.loudness_normalization),
                            subtitle = stringResource(R.string.loudness_normalization_subtitle),
                            checked = loudnessNormalization,
                            enabled = !bitPerfectReady,
                            onCheckedChange = AppSettings::setLoudnessNormalization,
                        )
                        AnimatedVisibility(visible = loudnessNormalization) {
                            FxToggleRow(
                                title = stringResource(R.string.loudness_off_on_speaker),
                                checked = loudnessOffOnSpeaker,
                                enabled = !bitPerfectReady,
                                onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                            )
                        }
                    }
                },
            )

            // 2. Spatial Audio
            FxEffectCard(
                enabled = !bitPerfectReady,
                picture = { MelodicSpatialPicture(enabled = spatialAudio && !bitPerfectReady, mono = monoAudio && !bitPerfectReady, t = t) },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.spatial_audio),
                        subtitle = stringResource(
                            if (playingDolbyAtmos) R.string.spatial_audio_atmos_subtitle else R.string.spatial_audio_subtitle,
                        ),
                        checked = spatialAudio,
                        enabled = !bitPerfectReady,
                        onCheckedChange = AppSettings::setSpatialAudio,
                    )
                },
                expanded = false,
                options = {},
            )

            // 2b. Compact Mono Audio Card
            FxCard(enabled = !bitPerfectReady, padding = 12.dp) {
                FxToggleRow(
                    title = stringResource(R.string.melodic_fx_mono_title),
                    subtitle = stringResource(R.string.melodic_fx_mono_subtitle),
                    checked = monoAudio,
                    enabled = !bitPerfectReady,
                    onCheckedChange = AppSettings::setMonoAudio,
                )
            }

            // 3. Dolby Atmos & Surround
            FxEffectCard(
                enabled = !bitPerfectReady && dolbyAtmosSupported,
                picture = { MelodicAtmosPicture(enabled = dolbyAtmos && !bitPerfectReady, supported = dolbyAtmosSupported, t = t) },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.melodic_fx_atmos_title),
                        subtitle = stringResource(
                            if (dolbyAtmosSupported) R.string.dolby_atmos_subtitle else R.string.dolby_atmos_unavailable,
                        ),
                        checked = dolbyAtmos && dolbyAtmosSupported,
                        enabled = !bitPerfectReady && dolbyAtmosSupported,
                        onCheckedChange = AppSettings::setDolbyAtmos,
                    )
                },
                expanded = true,
                options = {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        FxDiagnosticPill(
                            label = stringResource(R.string.melodic_fx_atmos_decoder),
                            value = stringResource(if (dolbyAtmosSupported) R.string.melodic_fx_yes else R.string.melodic_fx_no),
                        )
                        FxDiagnosticPill(
                            label = stringResource(R.string.melodic_fx_atmos_spatializer),
                            value = stringResource(spatializerStateRes),
                        )
                    }
                },
            )

            // 4. Playback Speed & Pitch
            val effectivePitch = if (preservePitch) 2f.pow(pitchSemitones / 12f) else playbackSpeed
            val isSpeedNormal = playbackSpeed == 1f && preservePitch && pitchSemitones == 0f
            FxEffectCard(
                picture = { MelodicSpeedPicture(speed = playbackSpeed, pitch = effectivePitch, dt = dt, t = t) },
                header = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.melodic_fx_speed_title),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    if (preservePitch) R.string.melodic_fx_pitch_stays else R.string.melodic_fx_pitch_follows,
                                ),
                                color = FxSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        FxStepButton("−") {
                            AppSettings.setPlaybackSpeed(((playbackSpeed - 0.05f) * 100).roundToInt() / 100f)
                        }
                        Text(
                            text = String.format(Locale.ROOT, "%.2f×", playbackSpeed),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                        FxStepButton("+") {
                            AppSettings.setPlaybackSpeed(((playbackSpeed + 0.05f) * 100).roundToInt() / 100f)
                        }
                    }
                },
                expanded = true,
                options = {
                    val speedPresets = listOf(
                        Triple("normal", stringResource(R.string.melodic_fx_speed_normal), 1f to true),
                        Triple("slowed", stringResource(R.string.melodic_fx_speed_slowed), 0.85f to false),
                        Triple("0.75", "0.75×", 0.75f to true),
                        Triple("1.25", "1.25×", 1.25f to true),
                        Triple("1.5", "1.5×", 1.5f to true),
                        Triple("nightcore", stringResource(R.string.melodic_fx_speed_nightcore), 1.25f to false),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        speedPresets.forEach { (_, label, pair) ->
                            val (sp, keepPitch) = pair
                            val active = playbackSpeed == sp && preservePitch == keepPitch && (!keepPitch || pitchSemitones == 0f)
                            FxChip(
                                label = label,
                                selected = active,
                                onClick = {
                                    AppSettings.setPlaybackSpeed(sp)
                                    AppSettings.setPlaybackPreservePitch(keepPitch)
                                    AppSettings.setPlaybackPitchSemitones(0f)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FxPanel {
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_speed_title),
                            valueText = String.format(Locale.ROOT, "%.2f×", playbackSpeed),
                            value = log10(playbackSpeed.coerceIn(0.5f, 2f)),
                            valueRange = log10(0.5f)..log10(2f),
                            onValueChange = { v ->
                                val next = (10f.pow(v) * 100).roundToInt() / 100f
                                AppSettings.setPlaybackSpeed(next)
                            },
                        )
                        FxToggleRow(
                            title = stringResource(R.string.melodic_fx_preserve_pitch),
                            checked = preservePitch,
                            onCheckedChange = AppSettings::setPlaybackPreservePitch,
                        )
                        AnimatedVisibility(visible = preservePitch) {
                            FxSliderRow(
                                label = stringResource(R.string.melodic_fx_pitch),
                                valueText = stringResource(
                                    R.string.melodic_fx_semitones,
                                    (if (pitchSemitones > 0) "+" else "") + pitchSemitones.roundToInt(),
                                ),
                                value = pitchSemitones,
                                valueRange = -12f..12f,
                                onValueChange = { v ->
                                    AppSettings.setPlaybackPitchSemitones(v.roundToInt().toFloat())
                                },
                            )
                        }
                    }
                    if (!isSpeedNormal) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(FxChipBg)
                                    .clickable {
                                        AppSettings.setPlaybackSpeed(1f)
                                        AppSettings.setPlaybackPreservePitch(true)
                                        AppSettings.setPlaybackPitchSemitones(0f)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.melodic_eq_reset),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                },
            )

            // 5. Exponential Volume Curve
            FxEffectCard(
                picture = { MelodicVolumeCurvePicture(settings = volumeCurve, t = t) },
                header = {
                    FxToggleRow(
                        title = stringResource(R.string.melodic_fx_volume_title),
                        checked = volumeCurve.enabled,
                        onCheckedChange = { on -> AppSettings.updateVolumeCurve { it.copy(enabled = on) } },
                    )
                },
                expanded = volumeCurve.enabled,
                options = {
                    val curves = listOf(
                        stringResource(R.string.melodic_fx_curve_gentle) to 1.6f,
                        stringResource(R.string.melodic_fx_curve_exponential) to 2.2f,
                        stringResource(R.string.melodic_fx_curve_steep) to 3.2f,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        curves.forEach { (label, exp) ->
                            FxChip(
                                label = label,
                                selected = volumeCurve.exponent == exp,
                                onClick = { AppSettings.updateVolumeCurve { it.copy(exponent = exp) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FxPanel {
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_curve_label),
                            valueText = String.format(Locale.ROOT, "x^%.1f", volumeCurve.exponent),
                            value = volumeCurve.exponent,
                            valueRange = 1f..4f,
                            onValueChange = { v ->
                                val rounded = (v * 10).roundToInt() / 10f
                                AppSettings.updateVolumeCurve { it.copy(exponent = rounded) }
                            },
                        )
                        FxSliderRow(
                            label = stringResource(R.string.melodic_fx_volume_limit),
                            valueText = "${(volumeCurve.limit * 100).roundToInt()}%",
                            value = volumeCurve.limit,
                            valueRange = 0.2f..1f,
                            onValueChange = { v ->
                                val rounded = (v * 100).roundToInt() / 100f
                                AppSettings.updateVolumeCurve { it.copy(limit = rounded) }
                            },
                        )
                        Text(
                            text = stringResource(R.string.melodic_fx_volume_note),
                            color = FxSecondary,
                            fontSize = 12.sp,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun FxEffectCard(
    enabled: Boolean = true,
    picture: @Composable () -> Unit,
    header: @Composable () -> Unit,
    expanded: Boolean,
    options: @Composable ColumnScope.() -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    FxCard(enabled = enabled, padding = 14.dp) {
        picture()
        Spacer(Modifier.height(10.dp))
        header()
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                options()
            }
        }
        footer?.invoke(this)
    }
}

@Composable
private fun FxCard(
    enabled: Boolean = true,
    padding: androidx.compose.ui.unit.Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
private fun FxPanel(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.rowBg)
            .border(0.5.dp, palette.border, shape)
            .padding(12.dp),
        content = content,
    )
}

@Composable
private fun FxToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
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
private fun FxSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.14f),
            ),
        )
    }
}

@Composable
private fun FxChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.segmentThumb else palette.rowBg)
            .border(0.75.dp, if (selected) palette.pillSelectedBorder else palette.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) palette.segmentThumbText else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun FxStepButton(label: String, onClick: () -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(palette.rowBg)
            .border(0.5.dp, palette.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun FxDiagnosticPill(label: String, value: String) {
    val palette = rememberMelodicSettingsPalette()
    Column {
        Text(
            text = label.uppercase(Locale.ROOT),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = palette.textMuted,
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.S_V2)
private fun readSpatializerState(context: Context): Int = runCatching {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val spatializer = manager.spatializer
    when {
        !spatializer.isAvailable -> R.string.melodic_fx_state_unavailable
        spatializer.isEnabled -> R.string.melodic_fx_state_on
        else -> R.string.melodic_fx_state_off
    }
}.getOrDefault(R.string.melodic_fx_state_unavailable)

@Composable
private fun reverbPresetLabel(id: String): String = stringResource(
    when (id) {
        "studio" -> R.string.melodic_fx_reverb_studio
        "bathroom" -> R.string.melodic_fx_reverb_bathroom
        "plate" -> R.string.melodic_fx_reverb_plate
        "hall" -> R.string.melodic_fx_reverb_hall
        "cathedral" -> R.string.melodic_fx_reverb_cathedral
        "stadium" -> R.string.melodic_fx_reverb_stadium
        "dream" -> R.string.melodic_fx_reverb_dream
        else -> R.string.melodic_fx_reverb_room
    },
)
