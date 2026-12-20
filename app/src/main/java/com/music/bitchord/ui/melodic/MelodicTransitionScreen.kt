package com.music.bitchord.ui.melodic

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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.music.bitchord.data.settings.AutomixPerformanceMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.settings.TransportFadeEffect
import com.music.bitchord.playback.AudioOutputStatus
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.ui.components.CleanConfirmationAlert
import com.music.bitchord.ui.components.IosSwitch
import kotlin.math.roundToInt

private val TransitionBg = Color(0xFF0D0D0D)
private val TransitionCardBg = Color(0xFF1A1A1A)
private val TransitionChipBg = Color(0xFF232327)
private val TransitionBorder = Color.White.copy(alpha = 0.08f)
private val TransitionSecondary = Color(0xFF9A9AA2)

/**
 * Full-screen Melodic Dark Transition settings screen (Stage 1),
 * featuring animated Canvas cards for Gapless, Crossfade, and Automix,
 * plus same-album gapless preservation, skip silence, and sleep timer fade-out.
 */
@Composable
fun MelodicTransitionScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val crossfadeOnSkip by AppSettings.crossfadeOnSkip.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixModels by AutomixModels.state.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val keepGaplessAlbums by AppSettings.keepGaplessAlbums.collectAsStateWithLifecycle()
    val transportFadeEnabled by AppSettings.transportFadeEnabled.collectAsStateWithLifecycle()
    val transportFadeSkipBlend by AppSettings.transportFadeSkipBlend.collectAsStateWithLifecycle()
    val transportFadeSeconds by AppSettings.transportFadeSeconds.collectAsStateWithLifecycle()
    val transportFadeEffect by AppSettings.transportFadeEffect.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val isFloatPcm = outputStatus.requestedPcmMode == OutputPcmMode.FLOAT_32

    var confirmDeleteAutomixModel by remember { mutableStateOf(false) }

    val selectedMode = when {
        smartFade -> MelodicTransitionMode.AUTOMIX
        crossfade > 0 -> MelodicTransitionMode.CROSSFADE
        else -> MelodicTransitionMode.GAPLESS
    }

    fun selectMode(mode: MelodicTransitionMode) {
        when (mode) {
            MelodicTransitionMode.GAPLESS -> {
                AppSettings.setSmartFadeEnabled(false)
                AppSettings.setCrossfadeSeconds(0)
            }
            MelodicTransitionMode.CROSSFADE -> {
                AppSettings.setSmartFadeEnabled(false)
                if (crossfade == 0) AppSettings.setCrossfadeSeconds(5)
            }
            MelodicTransitionMode.AUTOMIX -> {
                AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                AppSettings.setSmartFadeEnabled(true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TransitionBg)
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
                .background(TransitionChipBg)
                .border(0.75.dp, TransitionBorder, CircleShape)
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
            text = stringResource(R.string.melodic_sound_engine_transition),
            color = Color.White,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Top Gapless toggle
            TransitionCard(enabled = !bitPerfectReady) {
                TransitionSwitchRow(
                    title = stringResource(R.string.transition_gapless),
                    checked = selectedMode == MelodicTransitionMode.GAPLESS,
                    enabled = !bitPerfectReady,
                    onCheckedChange = { gapless ->
                        selectMode(if (gapless) MelodicTransitionMode.GAPLESS else MelodicTransitionMode.CROSSFADE)
                    },
                )
            }

            // 3-card animated TransitionModeGrid
            MelodicTransitionModeGrid(selected = selectedMode) { mode, opened ->
                val selected = mode == selectedMode
                when (mode) {
                    MelodicTransitionMode.GAPLESS -> MelodicTransitionModeCard(
                        title = stringResource(R.string.transition_gapless_short),
                        selected = selected,
                        opened = opened,
                        enabled = !bitPerfectReady,
                        onSelect = { selectMode(MelodicTransitionMode.GAPLESS) },
                        picture = {
                            MelodicTransitionPicture(
                                style = MelodicTransitionMode.GAPLESS,
                                overlap = 0.08f,
                                active = selected && !bitPerfectReady,
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.transition_gapless_desc),
                            color = TransitionSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    MelodicTransitionMode.CROSSFADE -> MelodicTransitionModeCard(
                        title = stringResource(R.string.crossfade),
                        selected = selected,
                        opened = opened,
                        enabled = !bitPerfectReady,
                        onSelect = { selectMode(MelodicTransitionMode.CROSSFADE) },
                        picture = {
                            val overlap = 0.14f + 0.36f * (crossfade.coerceIn(1, 12) / 12f)
                            MelodicTransitionPicture(
                                style = MelodicTransitionMode.CROSSFADE,
                                overlap = overlap,
                                active = selected && !bitPerfectReady,
                            )
                        },
                    ) {
                        TransitionSliderRow(
                            title = stringResource(R.string.crossfade),
                            subtitle = stringResource(R.string.crossfade_subtitle),
                            valueLabel = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                            value = crossfade.toFloat(),
                            valueRange = 0f..12f,
                            steps = 11,
                            enabled = !bitPerfectReady,
                            onValueChange = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                        )
                        TransitionDivider()
                        TransitionSwitchRow(
                            title = stringResource(R.string.crossfade_on_skip),
                            subtitle = stringResource(R.string.crossfade_on_skip_subtitle),
                            checked = crossfadeOnSkip,
                            enabled = !bitPerfectReady,
                            onCheckedChange = {
                                AppSettings.markFeatureSeen(AppSettings.FEATURE_CROSSFADE_ON_NEXT)
                                AppSettings.setCrossfadeOnSkip(it)
                            },
                        )
                    }

                    MelodicTransitionMode.AUTOMIX -> MelodicTransitionModeCard(
                        title = stringResource(R.string.automix),
                        selected = selected,
                        opened = opened,
                        enabled = !bitPerfectReady,
                        onSelect = { selectMode(MelodicTransitionMode.AUTOMIX) },
                        picture = {
                            MelodicTransitionPicture(
                                style = MelodicTransitionMode.AUTOMIX,
                                overlap = 0.42f,
                                active = selected && !bitPerfectReady,
                            )
                        },
                    ) {
                        val modelMb = (AutomixModels.totalBytes / 1_000_000).toInt()
                        val (modelSubtitle, modelAction, actionColor, onModelClick) = when (val model = automixModels) {
                            is AutomixModels.State.Downloading -> TransitionModelUi(
                                stringResource(R.string.automix_models_downloading, modelMb, (model.fraction * 100).toInt()),
                                null,
                                Color.White,
                                null,
                            )
                            AutomixModels.State.Failed -> TransitionModelUi(
                                stringResource(R.string.automix_models_failed),
                                stringResource(R.string.retry),
                                MaterialTheme.colorScheme.primary,
                                {
                                    AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                                    AutomixModels.download()
                                },
                            )
                            AutomixModels.State.Ready -> TransitionModelUi(
                                stringResource(R.string.automix_model_ready, modelMb),
                                stringResource(R.string.delete),
                                MaterialTheme.colorScheme.error,
                                {
                                    AppSettings.markFeatureSeen(AppSettings.FEATURE_AUTOMIX_MODEL)
                                    confirmDeleteAutomixModel = true
                                },
                            )
                            AutomixModels.State.Missing -> TransitionModelUi(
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
                                .padding(horizontal = 4.dp, vertical = 8.dp),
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
                                color = TransitionSecondary,
                                fontSize = 12.sp,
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

                        TransitionDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp),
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
                                color = TransitionSecondary,
                                fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            TransitionChipRow(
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
                }
            }

            // Keep gapless albums intact
            AnimatedVisibility(
                visible = selectedMode != MelodicTransitionMode.GAPLESS,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                TransitionCard(enabled = !bitPerfectReady) {
                    TransitionSwitchRow(
                        title = stringResource(R.string.transition_keep_gapless_albums),
                        subtitle = stringResource(R.string.transition_keep_gapless_albums_subtitle),
                        checked = keepGaplessAlbums,
                        enabled = !bitPerfectReady,
                        onCheckedChange = AppSettings::setKeepGaplessAlbums,
                    )
                }
            }

            // Transport transitions (pause, play, forward, back)
            Text(
                text = stringResource(R.string.transition_transport_heading),
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )
            TransitionCard(enabled = !bitPerfectReady) {
                Spacer(Modifier.height(10.dp))
                FadeCurvePicture(
                    enabled = transportFadeEnabled && !bitPerfectReady,
                    seconds = transportFadeSeconds,
                    effect = if (transportFadeEnabled) transportFadeEffect else TransportFadeEffect.OFF,
                )
                Spacer(Modifier.height(6.dp))
                TransitionSwitchRow(
                    title = stringResource(R.string.transition_fade_title),
                    checked = transportFadeEnabled,
                    enabled = !bitPerfectReady,
                    onCheckedChange = AppSettings::setTransportFadeEnabled,
                )
                TransitionDivider()
                TransitionSwitchRow(
                    title = stringResource(R.string.transition_skip_blend),
                    subtitle = stringResource(R.string.transition_skip_blend_subtitle),
                    checked = transportFadeSkipBlend,
                    enabled = !bitPerfectReady,
                    onCheckedChange = AppSettings::setTransportFadeSkipBlend,
                )
                AnimatedVisibility(
                    visible = transportFadeEnabled || transportFadeSkipBlend,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        TransitionDivider()
                        TransitionSliderRow(
                            title = stringResource(R.string.transition_fade_duration),
                            subtitle = stringResource(R.string.transition_fade_duration_subtitle),
                            valueLabel = if (transportFadeSeconds % 1f == 0f) {
                                "${transportFadeSeconds.toInt()} s"
                            } else {
                                "${"%.1f".format(transportFadeSeconds)} s"
                            },
                            value = transportFadeSeconds,
                            valueRange = 0.5f..10f,
                            steps = 18,
                            enabled = !bitPerfectReady,
                            onValueChange = AppSettings::setTransportFadeSeconds,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = transportFadeEnabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        TransitionDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.transition_layered_effect),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.transition_layered_effect_subtitle),
                            color = TransitionSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        TransitionChipRow(
                            options = listOf(
                                stringResource(R.string.transition_effect_none),
                                stringResource(R.string.transition_effect_echo),
                                stringResource(R.string.transition_effect_vinyl),
                            ),
                            selectedIndex = TransportFadeEffect.entries.indexOf(transportFadeEffect),
                            enabled = !bitPerfectReady,
                            onSelect = { AppSettings.setTransportFadeEffect(TransportFadeEffect.entries[it]) },
                        )
                    }
                }
            }

            // Skip silence & sleep timer fade-out
            TransitionCard {
                TransitionSwitchRow(
                    title = stringResource(R.string.skip_silence),
                    subtitle = stringResource(
                        if (isFloatPcm) R.string.skip_silence_float_subtitle else R.string.skip_silence_subtitle,
                    ),
                    checked = skipSilence,
                    enabled = !bitPerfectReady,
                    onCheckedChange = AppSettings::setSkipSilence,
                )
                TransitionDivider()
                TransitionSwitchRow(
                    title = stringResource(R.string.sleep_timer_fade_out),
                    subtitle = stringResource(R.string.sleep_timer_fade_out_subtitle),
                    checked = sleepTimerFadeOut,
                    onCheckedChange = {
                        AppSettings.markFeatureSeen(AppSettings.FEATURE_SLEEP_TIMER_FADE_OUT)
                        AppSettings.setSleepTimerFadeOut(it)
                    },
                )
            }

            if (bitPerfectReady) {
                Text(
                    text = stringResource(R.string.bit_perfect_bypassed_footer),
                    color = TransitionSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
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
private fun TransitionCard(
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(TransitionCardBg)
            .border(0.75.dp, TransitionBorder, shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun TransitionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 4.dp),
        thickness = 0.5.dp,
        color = Color.White.copy(alpha = 0.08f),
    )
}

@Composable
private fun TransitionSwitchRow(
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
            .padding(horizontal = 4.dp, vertical = 12.dp),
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
                    color = TransitionSecondary,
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
private fun TransitionSliderRow(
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
            .padding(horizontal = 4.dp, vertical = 8.dp),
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
                    color = TransitionSecondary,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = valueLabel,
                color = TransitionSecondary,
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
private fun TransitionChipRow(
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
            val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else TransitionChipBg
            val border = if (selected) MaterialTheme.colorScheme.primary else TransitionBorder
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
                    color = if (selected) Color.White else TransitionSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class TransitionModelUi(
    val subtitle: String,
    val action: String?,
    val actionColor: Color,
    val onAction: (() -> Unit)?,
)
