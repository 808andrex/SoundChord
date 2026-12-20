package com.music.bitchord.ui.melodic.mixer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.playback.audio.mixer.BusFocus
import com.music.bitchord.playback.audio.mixer.FxKind
import com.music.bitchord.playback.audio.mixer.FxKnob
import com.music.bitchord.playback.audio.mixer.KnobScale
import com.music.bitchord.playback.audio.mixer.MixBus
import com.music.bitchord.playback.audio.mixer.MixSlot
import com.music.bitchord.playback.audio.mixer.MixerNative
import com.music.bitchord.playback.audio.mixer.MixerState
import com.music.bitchord.playback.audio.mixer.MixerStore
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.melodic.rememberMelodicSettingsPalette
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val MixerBg = Color(0xFF0D0D0D)
private val MixerCardBg = Color(0xFF1A1A1A)
private val MixerPanelBg = Color(0xFF141416)
private val MixerChipBg = Color(0xFF232327)
private val MixerBorder = Color.White.copy(alpha = 0.08f)
private val MixerSecondary = Color(0xFF9A9AA2)
private val MeterGreen = Color(0xFF8FD98B)
private val MeterYellow = Color(0xFFF2D46B)
private val MeterRed = Color(0xFFF26B6B)

/**
 * Full-screen Melodic Dark Sound Mixer (`SettingsCategory.MELODIC_MIXER`), 0% GPU shaders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodicMixerScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        MixerStore.init(context)
        MixerStore.ensureLoaded()
    }

    val state by MixerStore.state.collectAsStateWithLifecycle()
    val presets by MixerStore.presets.collectAsStateWithLifecycle()
    val builtins by MixerStore.builtins.collectAsStateWithLifecycle()
    val meters = rememberMixerMeters(active = state.enabled)
    val palette = rememberMelodicSettingsPalette()

    var selectedBusId by rememberSaveable { mutableIntStateOf(state.buses.firstOrNull()?.id ?: MixerNative.Master) }
    val activeBus = state.bus(selectedBusId) ?: state.buses.firstOrNull() ?: state.master

    var showAddEffect by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var expandedSlotUid by rememberSaveable { mutableStateOf<Long?>(null) }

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
            text = stringResource(R.string.mixer_card_title),
            color = palette.textPrimary,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        // Master switch card
        MixerCardBox {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { MixerStore.setEnabled(!state.enabled) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mixer_switch),
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(if (state.enabled) R.string.melodic_status_active else R.string.melodic_status_off),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                IosSwitch(
                    checked = state.enabled,
                    onCheckedChange = MixerStore::setEnabled,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Mix presets card
        MixerCardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.mixer_mixes), color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.mixer_reset_mix),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { MixerStore.resetMix() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    text = stringResource(R.string.mixer_save_mix),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            saveName = ""
                            showSaveDialog = true
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (presets.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        val selected = state.presetId == preset.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else palette.pillUnselectedBg)
                                .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else palette.border, RoundedCornerShape(14.dp))
                                .clickable { MixerStore.loadMix(preset.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = preset.name,
                                color = if (selected) palette.textPrimary else palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { MixerStore.deleteMix(preset.id) },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Buses & live meters
        MixerCardBox(enabled = state.enabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.mixer_buses), color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (state.buses.size < MixerNative.MaxBuses) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = state.enabled) { MixerStore.addBus() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.mixer_add_bus), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                (state.buses + state.master).forEach { bus ->
                    BusStripTile(
                        bus = bus,
                        selected = bus.id == activeBus.id,
                        meters = meters,
                        enabled = state.enabled,
                        onSelect = { selectedBusId = bus.id },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Selected bus controls & effects
        BusDetailCard(
            bus = activeBus,
            state = state,
            enabled = state.enabled,
            expandedSlotUid = expandedSlotUid,
            onToggleSlotExpand = { uid -> expandedSlotUid = if (expandedSlotUid == uid) null else uid },
            onAddEffect = { showAddEffect = true },
        )

        Spacer(Modifier.height(12.dp))

        // Loudness metering card
        LoudnessMeterCard(meters = meters, enabled = state.enabled)
    }

    if (showAddEffect) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddEffect = false },
            sheetState = sheetState,
            containerColor = palette.cardBg,
            contentColor = palette.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            AddEffectSheet(
                builtins = builtins,
                onPick = { kind ->
                    val uid = MixerStore.addSlot(activeBus.id, kind)
                    if (uid != null) expandedSlotUid = uid
                    showAddEffect = false
                },
            )
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textPrimary,
            title = { Text(stringResource(R.string.mixer_save_mix)) },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.mixer_mix_name_hint)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MixerStore.saveMix(saveName)
                        showSaveDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun BusStripTile(
    bus: MixBus,
    selected: Boolean,
    meters: MixerMeterState,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val color = if (bus.isMaster && palette.isLight) palette.textPrimary else busColor(bus)
    val label = busLabel(bus)
    val borderColor by animateColorAsState(if (selected) color else palette.border, tween(160), label = "busBorder")
    Column(
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) color.copy(alpha = 0.14f) else palette.rowBg)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Canvas(
            modifier = Modifier
                .width(22.dp)
                .height(68.dp),
        ) {
            meters.tick.longValue
            val idx = if (bus.isMaster) MixerNative.Master else bus.id
            val dbL = meters.levelL[idx]
            val dbR = meters.levelR[idx]
            val w = (size.width - 4.dp.toPx()) / 2f
            val r = CornerRadius(w / 2f, w / 2f)
            listOf(dbL to 0f, dbR to (w + 4.dp.toPx())).forEach { (db, x) ->
                drawRoundRect(palette.textPrimary.copy(alpha = 0.08f), Offset(x, 0f), Size(w, size.height), r)
                val fill = ((db - MixerMeterState.Floor) / -MixerMeterState.Floor).coerceIn(0f, 1f)
                val h = size.height * maxOf(fill, 0.04f)
                val barColor = when {
                    db > -1f -> MeterRed
                    db > -10f -> MeterYellow
                    else -> MeterGreen
                }
                drawRoundRect(barColor, Offset(x, size.height - h), Size(w, h), r)
            }
        }
        Text(
            text = formatDb(bus.gainDb),
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (bus.mute) MiniBadge("M", Color(0xFFF26B6B))
            if (!bus.isMaster && bus.solo) MiniBadge("S", Color(0xFFF2D46B))
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.25f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BusDetailCard(
    bus: MixBus,
    state: MixerState,
    enabled: Boolean,
    expandedSlotUid: Long?,
    onToggleSlotExpand: (Long) -> Unit,
    onAddEffect: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val busDotColor = if (bus.isMaster && palette.isLight) palette.textPrimary else busColor(bus)
    MixerCardBox(enabled = enabled) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(busDotColor),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = busLabel(bus),
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (!bus.isMaster && state.buses.size > 1) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(enabled = enabled) { MixerStore.removeBus(bus.id) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Gain & Pan
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.rowBg)
                .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            MixerSliderRow(
                title = stringResource(R.string.mixer_gain),
                valueLabel = formatDb(bus.gainDb),
                value = bus.gainDb,
                valueRange = MixerStore.MinGainDb..MixerStore.MaxGainDb,
                enabled = enabled,
            ) { v -> MixerStore.setGain(bus.id, (v * 2).roundToInt() / 2f) }
            MixerSliderRow(
                title = stringResource(R.string.mixer_pan),
                valueLabel = when {
                    abs(bus.pan) < 0.02f -> "C"
                    bus.pan < 0f -> "L ${(-bus.pan * 100).roundToInt()}"
                    else -> "R ${(bus.pan * 100).roundToInt()}"
                },
                value = bus.pan,
                valueRange = -1f..1f,
                enabled = enabled,
            ) { v -> MixerStore.setPan(bus.id, (v * 20).roundToInt() / 20f) }
        }

        Spacer(Modifier.height(10.dp))

        // Mute / Solo / Song input
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MixerTogglePill(stringResource(R.string.stage_mute), bus.mute, enabled) { MixerStore.setMute(bus.id, !bus.mute) }
            if (!bus.isMaster) {
                MixerTogglePill(stringResource(R.string.stage_solo), bus.solo, enabled) { MixerStore.setSolo(bus.id, !bus.solo) }
                MixerTogglePill(stringResource(R.string.mixer_song_in), bus.songIn, enabled) { MixerStore.setSongIn(bus.id, !bus.songIn) }
            }
        }

        if (!bus.isMaster) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.mixer_focus), color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(BusFocus.All, BusFocus.Mid, BusFocus.Side, BusFocus.Left, BusFocus.Right).forEach { focus ->
                    val selected = bus.focus == focus
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.pillSelectedBg else palette.pillUnselectedBg)
                            .clickable(enabled = enabled) { MixerStore.setFocus(bus.id, focus) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = focus.name,
                            color = if (selected) {
                                if (palette.isLight) Color.White else Color.Black
                            } else {
                                palette.textSecondary
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = palette.border, thickness = 0.5.dp)
        Spacer(Modifier.height(12.dp))

        // Effects chain
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.mixer_effects_chain), color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (bus.slots.size < MixerStore.MaxSlots) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled, onClick = onAddEffect)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.mixer_add_effect), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (bus.slots.isEmpty()) {
            Text(
                text = stringResource(R.string.mixer_no_effects),
                color = palette.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bus.slots.forEachIndexed { index, slot ->
                    SlotCard(
                        busId = bus.id,
                        index = index,
                        count = bus.slots.size,
                        slot = slot,
                        kind = MixerStore.kindFor(slot),
                        expanded = expandedSlotUid == slot.uid,
                        enabled = enabled,
                        onToggleExpand = { onToggleSlotExpand(slot.uid) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotCard(
    busId: Int,
    index: Int,
    count: Int,
    slot: MixSlot,
    kind: FxKind?,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpand: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.rowBg)
            .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = kind?.name ?: slot.kind,
                    color = if (slot.bypass) palette.textSecondary else palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (kind != null && kind.category.isNotBlank()) {
                    Text(kind.category, color = palette.textSecondary, fontSize = 11.sp)
                }
            }
            if (index > 0) {
                Icon(
                    Icons.Rounded.KeyboardArrowUp,
                    null,
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(enabled = enabled) { MixerStore.moveSlot(busId, index, index - 1) },
                )
            }
            if (index < count - 1) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    null,
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(enabled = enabled) { MixerStore.moveSlot(busId, index, index + 1) },
                )
            }
            Spacer(Modifier.width(6.dp))
            IosSwitch(
                checked = !slot.bypass,
                onCheckedChange = { active -> MixerStore.setBypass(slot.uid, !active) },
                enabled = enabled,
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.delete),
                tint = Color(0xFFFF6B6B),
                modifier = Modifier
                    .size(18.dp)
                    .clickable(enabled = enabled) { MixerStore.removeSlot(slot.uid) },
            )
        }

        AnimatedVisibility(visible = expanded && kind != null) {
            if (kind != null) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (kind.presets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            kind.presets.forEach { preset ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.pillUnselectedBg)
                                        .clickable(enabled = enabled) { MixerStore.setValues(slot.uid, preset.values) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(preset.name, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    val fitted = kind.fit(slot.values)
                    kind.knobs.forEachIndexed { knobIdx, knob ->
                        KnobControl(
                            knob = knob,
                            value = fitted[knobIdx],
                            enabled = enabled && !slot.bypass,
                            onChange = { v -> MixerStore.setValue(slot.uid, knobIdx, v) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KnobControl(
    knob: FxKnob,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    when (knob.scale) {
        KnobScale.Toggle -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(knob.name, color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IosSwitch(
                    checked = value >= 0.5f,
                    onCheckedChange = { on -> onChange(if (on) knob.max else knob.min) },
                    enabled = enabled,
                )
            }
        }

        KnobScale.Choice -> {
            Column(Modifier.fillMaxWidth()) {
                Text(knob.name, color = palette.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    knob.choices.forEachIndexed { idx, label ->
                        val selected = value.roundToInt() == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.pillSelectedBg else palette.pillUnselectedBg)
                                .clickable(enabled = enabled) { onChange(idx.toFloat()) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                label,
                                color = if (selected) {
                                    if (palette.isLight) Color.White else Color.Black
                                } else {
                                    palette.textSecondary
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        KnobScale.Linear, KnobScale.Log, KnobScale.Int -> {
            val fraction = knob.toFraction(value)
            val display = buildString {
                if (knob.scale == KnobScale.Int) {
                    append(value.roundToInt())
                } else {
                    append(String.format(Locale.US, if (abs(value) >= 100f) "%.0f" else "%.1f", value))
                }
                if (knob.unit.isNotBlank()) append(" ${knob.unit}")
            }
            MixerSliderRow(
                title = knob.name,
                valueLabel = display,
                value = fraction,
                valueRange = 0f..1f,
                enabled = enabled,
            ) { f -> onChange(knob.fromFraction(f)) }
        }
    }
}

@Composable
private fun LoudnessMeterCard(meters: MixerMeterState, enabled: Boolean) {
    val palette = rememberMelodicSettingsPalette()
    MixerCardBox(enabled = enabled) {
        meters.tick.longValue
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.mixer_loudness), color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.mixer_reset_mix),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled) { meters.resetLoudness() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LoudnessStat("Momentary", formatLufs(meters.loudness[0]))
            LoudnessStat("Short-term", formatLufs(meters.loudness[1]))
            LoudnessStat("Integrated", formatLufs(meters.loudness[2]))
            LoudnessStat("True peak", formatTruePeak(meters.loudness[4]))
        }
    }
}

@Composable
private fun LoudnessStat(label: String, value: String) {
    val palette = rememberMelodicSettingsPalette()
    Column {
        Text(label, color = palette.textSecondary, fontSize = 11.sp)
        Text(value, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddEffectSheet(builtins: List<FxKind>, onPick: (FxKind) -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val grouped = builtins.groupBy { it.category.ifBlank { "Effects" } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.mixer_add_effect), color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        grouped.forEach { (category, kinds) ->
            Text(category, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            kinds.forEach { kind ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.rowBg)
                        .border(0.75.dp, palette.border, RoundedCornerShape(18.dp))
                        .clickable { onPick(kind) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(kind.name, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (kind.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(kind.description, color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MixerCardBox(enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun MixerSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(valueLabel, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.textPrimary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
private fun MixerTogglePill(label: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val palette = rememberMelodicSettingsPalette()
    val selectedFg = if (palette.isLight) Color.White else Color.Black
    val bg by animateColorAsState(if (on) palette.pillSelectedBg else palette.pillUnselectedBg, tween(160), label = "mixPillBg")
    val fg by animateColorAsState(if (on) selectedFg else palette.textPrimary, tween(160), label = "mixPillFg")
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun busLabel(bus: MixBus): String = when {
    bus.isMaster -> stringResource(R.string.mixer_master)
    bus.name.isNotBlank() -> bus.name
    else -> stringResource(R.string.mixer_bus_numbered, bus.id + 1)
}

private fun formatDb(db: Float): String =
    (if (db > 0.05f) "+" else if (db < -0.05f) "−" else "") + String.format(Locale.US, "%.1f dB", abs(db))

private fun formatLufs(v: Float): String =
    if (v <= MixerMeterState.None + 10f) "—" else String.format(Locale.US, "%.1f LUFS", v)

private fun formatTruePeak(v: Float): String =
    if (v <= MixerMeterState.None + 10f) "—" else String.format(Locale.US, "%.1f dBTP", v)
