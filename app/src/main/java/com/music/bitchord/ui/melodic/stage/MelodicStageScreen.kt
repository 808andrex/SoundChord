package com.music.bitchord.ui.melodic.stage

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.music.bitchord.playback.AudioRouting
import com.music.bitchord.playback.audio.stage.StageBox
import com.music.bitchord.playback.audio.stage.StageListener
import com.music.bitchord.playback.audio.stage.StageLiveState
import com.music.bitchord.playback.audio.stage.StageNative
import com.music.bitchord.playback.audio.stage.StageObject
import com.music.bitchord.playback.audio.stage.StageOutput
import com.music.bitchord.playback.audio.stage.StagePresets
import com.music.bitchord.playback.audio.stage.StageSettings
import com.music.bitchord.playback.audio.stage.StageSource
import com.music.bitchord.playback.audio.stage.StageSpeakers
import com.music.bitchord.playback.audio.stage.StageWalls
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import kotlin.math.abs
import kotlin.math.roundToInt

private val StageBg = Color(0xFF0D0D0D)
private val StageCardBg = Color(0xFF1A1A1A)
private val StagePanelBg = Color(0xFF141416)
private val StageChipBg = Color(0xFF232327)
private val StageBorder = Color.White.copy(alpha = 0.08f)
private val StageSecondary = Color(0xFF9A9AA2)

/**
 * Full-screen Melodic Dark 3D Room editor ("Abrir la sala"), 0% GPU shaders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicStageScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val stageState = AppSettings.stageSettings.collectAsStateWithLifecycle()
    val stage = stageState.value
    val activeOutput by StageLiveState.activeOutput.collectAsStateWithLifecycle()
    val palette = rememberMelodicSettingsPalette()
    var selected by rememberSaveable { mutableStateOf<Int?>(stage.objects.firstOrNull()?.id) }
    var showAddSheet by remember { mutableStateOf(false) }

    val shownSelection by remember {
        derivedStateOf {
            selected?.takeIf { it == ListenerKey || stageState.value.objects.any { o -> o.id == it } }
        }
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
            text = stringResource(R.string.stage_card_title),
            color = palette.textPrimary,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        StageRoom(
            stage = stageState,
            selected = shownSelection,
            onSelect = { selected = it },
            onMove = { key, spot ->
                if (key == ListenerKey) {
                    AppSettings.updateStage {
                        it.copy(listener = it.listener.copy(x = spot.x, y = spot.y, z = spot.z), presetId = null)
                    }
                } else {
                    updateStageObject(key) { it.copy(x = spot.x, y = spot.y, z = spot.z) }
                }
            },
            levels = StageLiveState.levels,
            isPlaying = { StageLiveState.levels.any { it > 1e-5f } },
            onAdd = { showAddSheet = true },
        )

        Spacer(Modifier.height(14.dp))

        StageControlsCard(
            stage = stage,
            selected = shownSelection,
            onSelect = { selected = it },
        )

        Spacer(Modifier.height(14.dp))

        PresetsCard(stage = stage)

        Spacer(Modifier.height(14.dp))

        RoomCard(stage = stage)

        Spacer(Modifier.height(14.dp))

        OutputCard(stage = stage, output = activeOutput)

        Spacer(Modifier.height(14.dp))

        StageFootnote(stringResource(R.string.stage_surround_note))
        StageFootnote(stringResource(R.string.stage_credit))
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            containerColor = palette.cardBg,
            contentColor = palette.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            StageAddPicker(
                stage = stage,
                onPick = { source ->
                    addStageObject(source)?.let { selected = it }
                    showAddSheet = false
                },
            )
        }
    }
}

@Composable
private fun StageControlsCard(
    stage: StageSettings,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    StageCardContainer {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { AppSettings.updateStage { it.copy(enabled = !it.enabled) } }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.stage_card_title),
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(
                checked = stage.enabled,
                onCheckedChange = { on -> AppSettings.updateStage { it.copy(enabled = on) } },
            )
        }

        Spacer(Modifier.height(12.dp))
        SourceChips(stage = stage, selected = selected, onSelect = onSelect)
        Spacer(Modifier.height(12.dp))

        if (selected == ListenerKey) {
            ListenerControls(stage)
        } else if (selected != null) {
            ObjectControls(stage, selected)
        }
    }
}

@Composable
private fun SourceChips(
    stage: StageSettings,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    val objects = stage.objects.map { it.id to it.source }
    val names = StageSource.entries.associateWith { stringResource(sourceName(it)) }
    val labels = labelsOf(objects, names, stringResource(R.string.stage_source_numbered))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        objects.forEach { (id, source) ->
            StageSourceChip(
                label = labels.getValue(id),
                dotColor = sourceColor(source),
                selected = selected == id,
                onClick = { onSelect(id) },
            )
        }
        val palette = rememberMelodicSettingsPalette()
        StageSourceChip(
            label = stringResource(R.string.stage_you),
            dotColor = palette.textPrimary,
            selected = selected == ListenerKey,
            onClick = { onSelect(ListenerKey) },
        )
    }
}

@Composable
private fun StageSourceChip(
    label: String,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val selectedFg = if (palette.isLight) Color.White else Color.Black
    val bg by animateColorAsState(if (selected) palette.pillSelectedBg else palette.pillUnselectedBg, tween(180), label = "chipBg")
    val fg by animateColorAsState(if (selected) selectedFg else palette.textPrimary, tween(180), label = "chipFg")
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, if (selected) palette.pillSelectedBorder else palette.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (selected && dotColor == palette.textPrimary) selectedFg else dotColor),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ObjectControls(stage: StageSettings, id: Int) {
    val o = stage.objects.firstOrNull { it.id == id } ?: return
    val box = stage.box
    val removable = stage.objects.count { it.source == o.source } > 1
    fun change(transform: (StageObject) -> StageObject) = updateStageObject(id, transform)

    StagePanelContainer {
        StageSliderRow(stringResource(R.string.stage_axis_side), sideText(o.x, box), o.x, -1f..1f) { v -> change { it.copy(x = v) } }
        StageSliderRow(stringResource(R.string.stage_axis_height), heightText(o.y, box), o.y, 0f..1f) { v -> change { it.copy(y = v) } }
        StageSliderRow(stringResource(R.string.stage_axis_depth), depthText(o.z, box), o.z, -1f..1f) { v -> change { it.copy(z = v) } }
        StageSliderRow(stringResource(R.string.stage_level), dbText(o.levelDb), o.levelDb, -24f..6f) { v ->
            change { it.copy(levelDb = (v * 2).roundToInt() / 2f) }
        }
        if (o.source == StageSource.Ambience) {
            StageSliderRow(stringResource(R.string.stage_width), "${(o.width * 100).roundToInt()}%", o.width, 0f..1f) { v ->
                change { it.copy(width = v) }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StagePill(stringResource(R.string.stage_mute), o.muted) { change { it.copy(muted = !it.muted) } }
        StagePill(stringResource(R.string.stage_solo), o.solo) { change { it.copy(solo = !it.solo) } }
        Spacer(Modifier.weight(1f))
        if (removable) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { removeStageObject(id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.stage_remove), color = Color(0xFFFF6B6B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ListenerControls(stage: StageSettings) {
    val listener = stage.listener
    val box = stage.box
    fun change(transform: (StageListener) -> StageListener) {
        AppSettings.updateStage { it.copy(listener = transform(it.listener), presetId = null) }
    }

    StagePanelContainer {
        StageSliderRow(stringResource(R.string.stage_axis_side), sideText(listener.x, box), listener.x, -1f..1f) { v -> change { it.copy(x = v) } }
        StageSliderRow(stringResource(R.string.stage_axis_height), heightText(listener.y, box), listener.y, 0f..1f) { v -> change { it.copy(y = v) } }
        StageSliderRow(stringResource(R.string.stage_axis_depth), depthText(listener.z, box), listener.z, -1f..1f) { v -> change { it.copy(z = v) } }
        StageSliderRow(stringResource(R.string.stage_facing), facingText(listener.yaw), listener.yaw, -180f..180f) { v ->
            change { it.copy(yaw = v.roundToInt().toFloat()) }
        }
    }
}

@Composable
private fun PresetsCard(stage: StageSettings) {
    val palette = rememberMelodicSettingsPalette()
    StageCardContainer {
        StageSectionLabel(stringResource(R.string.stage_presets))
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StagePresets.All.forEach { preset ->
                val selected = stage.presetId == preset.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else palette.pillUnselectedBg)
                        .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else palette.border, RoundedCornerShape(14.dp))
                        .clickable { AppSettings.updateStage { StagePresets.apply(it, preset) } }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(preset.name),
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomCard(stage: StageSettings) {
    val box = stage.box
    StageCardContainer {
        StageSectionLabel(stringResource(R.string.stage_room))
        Spacer(Modifier.height(10.dp))
        StageSegmented(
            options = listOf(
                stringResource(R.string.stage_walls_soft),
                stringResource(R.string.stage_walls_wood),
                stringResource(R.string.stage_walls_concrete),
            ),
            selectedIndex = stage.walls.ordinal,
            onSelect = { i -> AppSettings.updateStage { it.copy(walls = StageWalls.entries[i], presetId = null) } },
        )
        Spacer(Modifier.height(12.dp))
        StagePanelContainer {
            StageSliderRow(
                title = stringResource(R.string.stage_room_size),
                valueLabel = stringResource(R.string.stage_room_size_value, box.width.roundToInt().toString(), box.depth.roundToInt().toString()),
                value = stage.roomSize,
                valueRange = 0f..1f,
            ) { v -> AppSettings.updateStage { it.copy(roomSize = v, presetId = null) } }
            StageSliderRow(
                title = stringResource(R.string.stage_room_amount),
                valueLabel = "${(stage.roomAmount * 100).roundToInt()}%",
                value = stage.roomAmount,
                valueRange = 0f..1f,
            ) { v -> AppSettings.updateStage { it.copy(roomAmount = v, presetId = null) } }
            StageSliderRow(
                title = stringResource(R.string.stage_output_level),
                valueLabel = dbText(stage.levelDb),
                value = stage.levelDb,
                valueRange = -12f..6f,
            ) { v -> AppSettings.updateStage { it.copy(levelDb = (v * 2).roundToInt() / 2f) } }
        }
    }
}

@Composable
private fun OutputCard(stage: StageSettings, output: StageOutput) {
    val palette = rememberMelodicSettingsPalette()
    val chosen = stage.outputKinds[output.key]
    val speaker = chosen ?: output.guessedSpeaker

    StageCardContainer {
        Text(stringResource(R.string.stage_output), fontSize = 12.sp, color = palette.textSecondary)
        Text(outputName(output), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = palette.textPrimary)
        Spacer(Modifier.height(10.dp))
        StageSegmented(
            options = listOf(stringResource(R.string.stage_kind_headphones), stringResource(R.string.stage_kind_speaker)),
            selectedIndex = if (speaker) 1 else 0,
            onSelect = { i -> setOutputKind(output.key, i == 1) },
        )
        if (chosen == null) {
            StageFootnote(stringResource(R.string.stage_output_guessed))
        } else {
            StageFootnote(stringResource(R.string.stage_output_set))
            Text(
                text = stringResource(R.string.stage_output_reset),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { setOutputKind(output.key, null) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        StageSectionLabel(stringResource(R.string.stage_on_speakers))
        Spacer(Modifier.height(8.dp))
        StageSegmented(
            options = listOf(
                stringResource(R.string.stage_speakers_off),
                stringResource(R.string.stage_speakers_stereo),
                stringResource(R.string.stage_speakers_3d),
            ),
            selectedIndex = stage.onSpeakers.ordinal,
            onSelect = { i -> AppSettings.updateStage { it.copy(onSpeakers = StageSpeakers.entries[i]) } },
        )
        StageFootnote(stringResource(R.string.stage_speakers_note))
    }
}

@Composable
private fun StageAddPicker(stage: StageSettings, onPick: (StageSource) -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val counts = StageSource.entries.associateWith { s -> stage.objects.count { it.source == s } }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.stage_add_title),
            color = palette.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        for (source in StageSource.entries) {
            val count = counts[source] ?: 0
            val full = count >= StageNative.Copies
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (full) 0.45f else 1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.rowBg)
                    .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                    .clickable(enabled = !full) { onPick(source) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(if (source == StageSource.Sub) RoundedCornerShape(4.dp) else CircleShape)
                        .background(sourceColor(source)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(sourceName(source)), color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (full) stringResource(R.string.stage_add_full, StageNative.Copies)
                        else stringResource(R.string.stage_add_count, count, StageNative.Copies),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun StagePill(label: String, on: Boolean, onClick: () -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val selectedFg = if (palette.isLight) Color.White else Color.Black
    val background by animateColorAsState(if (on) palette.pillSelectedBg else palette.pillUnselectedBg, tween(180), label = "pillBg")
    val foreground by animateColorAsState(if (on) selectedFg else palette.textPrimary, tween(180), label = "pillFg")
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = foreground)
    }
}

@Composable
private fun StageCardContainer(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun StagePanelContainer(content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.rowBg)
            .border(0.75.dp, palette.border, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun StageSectionLabel(text: String) {
    val palette = rememberMelodicSettingsPalette()
    Text(
        text = text,
        color = palette.textSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun StageSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.segmentTrack)
            .border(0.75.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.segmentThumb else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) palette.segmentThumbText else palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StageSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(valueLabel, color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
private fun StageFootnote(text: String) {
    val palette = rememberMelodicSettingsPalette()
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = palette.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
private fun outputName(output: StageOutput): String = output.name.ifBlank {
    stringResource(
        when (output.kind) {
            AudioRouting.Kind.PHONE -> R.string.stage_output_phone
            AudioRouting.Kind.WIRED -> R.string.stage_output_wired
            AudioRouting.Kind.USB -> R.string.stage_output_usb
            AudioRouting.Kind.BLUETOOTH -> R.string.stage_output_bluetooth
            AudioRouting.Kind.HDMI, AudioRouting.Kind.OTHER -> R.string.stage_output_hdmi
        },
    )
}

private fun updateStageObject(id: Int, transform: (StageObject) -> StageObject) {
    AppSettings.updateStage { s ->
        s.copy(
            objects = s.objects.map { if (it.id == id) transform(it) else it },
            presetId = null,
        )
    }
}

private fun addStageObject(source: StageSource): Int? {
    var createdId: Int? = null
    AppSettings.updateStage { s ->
        val count = s.objects.count { it.source == source }
        if (count >= StageNative.Copies) return@updateStage s
        val nextId = (s.objects.maxOfOrNull { it.id } ?: -1) + 1
        val ref = s.objects.firstOrNull { it.source == source }
        val offset = ((count % 2) * 2 - 1) * 0.25f
        val newObj = StageObject(
            id = nextId,
            source = source,
            x = ((ref?.x ?: 0f) + offset).coerceIn(-0.9f, 0.9f),
            y = ref?.y ?: if (source == StageSource.Sub) 0.06f else 0.4f,
            z = ref?.z ?: 0.4f,
            width = ref?.width ?: 0.6f,
        )
        createdId = nextId
        s.copy(objects = s.objects + newObj, presetId = null)
    }
    return createdId
}

private fun removeStageObject(id: Int) {
    AppSettings.updateStage { s ->
        val target = s.objects.firstOrNull { it.id == id } ?: return@updateStage s
        if (s.objects.count { it.source == target.source } <= 1) return@updateStage s
        s.copy(objects = s.objects.filterNot { it.id == id }, presetId = null)
    }
}

private fun setOutputKind(key: String, speaker: Boolean?) {
    AppSettings.updateStage { s ->
        val next = s.outputKinds.toMutableMap()
        if (speaker == null) next.remove(key) else next[key] = speaker
        s.copy(outputKinds = next)
    }
}

private fun meters(value: Float) = String.format("%.1f", value)

@Composable
private fun sideText(x: Float, box: StageBox): String {
    val m = x * box.width / 2
    return when {
        abs(m) < 0.05f -> stringResource(R.string.stage_middle)
        m < 0 -> stringResource(R.string.stage_meters_left, meters(-m))
        else -> stringResource(R.string.stage_meters_right, meters(m))
    }
}

@Composable
private fun heightText(y: Float, box: StageBox): String =
    stringResource(R.string.stage_meters_up, meters(y * box.height))

@Composable
private fun depthText(z: Float, box: StageBox): String {
    val m = z * box.depth / 2
    return when {
        abs(m) < 0.05f -> stringResource(R.string.stage_middle)
        m < 0 -> stringResource(R.string.stage_meters_back, meters(-m))
        else -> stringResource(R.string.stage_meters_front, meters(m))
    }
}

@Composable
private fun facingText(yaw: Float): String {
    val degrees = yaw.roundToInt()
    return when {
        degrees == 0 -> stringResource(R.string.stage_facing_ahead)
        degrees < 0 -> stringResource(R.string.stage_facing_left, -degrees)
        else -> stringResource(R.string.stage_facing_right, degrees)
    }
}

private fun dbText(db: Float): String =
    (if (db > 0) "+" else if (db < 0) "−" else "") + String.format("%.1f dB", abs(db))
