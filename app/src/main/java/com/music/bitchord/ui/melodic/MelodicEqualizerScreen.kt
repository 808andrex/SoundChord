package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.audio.parametric.ParametricEQ
import com.music.bitchord.playback.audio.parametric.ParametricEQBand
import com.music.bitchord.playback.audio.parametric.ParametricEqPreset
import com.music.bitchord.playback.audio.parametric.ParametricEqPresets
import com.music.bitchord.playback.audio.parametric.ParametricEqSettings
import com.music.bitchord.playback.audio.parametric.ParametricFilterType
import com.music.bitchord.ui.components.IosSwitch
import java.util.Locale
import kotlin.math.roundToInt

internal val MelodicEqBg = Color(0xFF0D0D0D)
internal val MelodicEqCardBg = Color(0xFF1A1A1A)
internal val MelodicEqStageBg = Color(0xFF111113)
internal val MelodicEqStageLine = Color(0xFF28282D)
internal val MelodicEqChipBg = Color(0xFF232327)
internal val MelodicEqBorder = Color.White.copy(alpha = 0.08f)
internal val MelodicEqSecondary = Color(0xFF9A9AA2)
internal val MelodicEqFaint = Color(0xFF6A6A72)

private val MelodicEqActiveDot = Color(0xFF8BE07A)
private val MelodicEqInactiveDot = Color(0xFF5C5C63)

/**
 * Melodic Dark parametric equalizer screen (Stage 1):
 * - Graph tab (interactive log canvas, draggable nodes, double-tap to add, node detail)
 * - Bands tab (vertical sliders drawable in one horizontal sweep)
 * - AutoEQ tab (Stage 2 placeholder)
 * - Presets (built-in + user presets, Reset, + Save, Edit/Rename/Delete)
 * - Output section (Preamp -12..+6 dB + Auto-preamp)
 */
@Composable
fun MelodicEqualizerScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val eq by AppSettings.parametricEqSettings.collectAsStateWithLifecycle()
    val userPresets by AppSettings.parametricEqPresets.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedNode by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var editingPresetId by remember { mutableStateOf<String?>(null) }

    val tabs = listOf(
        stringResource(R.string.melodic_eq_tab_graph),
        stringResource(R.string.melodic_eq_tab_bands),
        stringResource(R.string.melodic_eq_tab_autoeq),
    )

    val headroom = remember(eq.nodes, eq.correction, eq.correctionEnabled) {
        val activeCorrection = eq.correction?.takeIf { eq.correctionEnabled }
        val combined = if (activeCorrection != null) eq.nodes + activeCorrection.filters else eq.nodes
        AppSettings.parametricAutoHeadroomDb(combined)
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
            text = stringResource(R.string.equalizer),
            color = palette.textPrimary,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )

        // Master switch card
        MelodicEqCard(padding = 14.dp) {
            val dotColor by animateColorAsState(
                targetValue = if (eq.enabled) MelodicEqActiveDot else MelodicEqInactiveDot,
                animationSpec = tween(250),
                label = "eqMasterDot",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettings.setParametricEqEnabled(!eq.enabled) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.equalizer),
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = eqStatusSubtitle(eq, userPresets),
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                IosSwitch(
                    checked = eq.enabled,
                    onCheckedChange = AppSettings::setParametricEqEnabled,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Segmented 3-tab selector (Gráfico | Bandas | AutoEQ)
        MelodicEqSegmentedTabs(
            options = tabs,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
        )

        Spacer(Modifier.height(18.dp))

        val contentAlpha by animateFloatAsState(
            targetValue = if (eq.enabled) 1f else 0.45f,
            animationSpec = tween(220),
            label = "eqDimAlpha",
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(200, 40)) + slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { it / 10 * dir }) togetherWith fadeOut(tween(120))
                },
                label = "melodicEqTab",
            ) { tab ->
                Column(Modifier.fillMaxWidth()) {
                    when (tab) {
                        0, 1 -> {
                            MelodicEqPresetsRow(
                                eq = eq,
                                userPresets = userPresets,
                                onPick = { presetId ->
                                    val user = userPresets.firstOrNull { it.id == presetId }
                                    if (user != null) {
                                        AppSettings.updateParametricEq {
                                            it.copy(
                                                enabled = true,
                                                nodes = user.nodes,
                                                preamp = user.preamp,
                                                presetId = user.id,
                                            )
                                        }
                                    } else {
                                        val builtIn = ParametricEqPresets.BuiltIn.firstOrNull { it.id == presetId }
                                        if (builtIn != null) {
                                            AppSettings.updateParametricEq {
                                                it.copy(
                                                    enabled = true,
                                                    nodes = builtIn.nodes,
                                                    preamp = 0.0,
                                                    presetId = builtIn.id,
                                                )
                                            }
                                        }
                                    }
                                },
                                onReset = {
                                    AppSettings.updateParametricEq {
                                        it.copy(
                                            nodes = ParametricEqPresets.flatNodes(),
                                            preamp = 0.0,
                                            presetId = ParametricEqPresets.FLAT_ID,
                                        )
                                    }
                                    selectedNode = 0
                                },
                                onSave = { showSaveDialog = true },
                                onEdit = { id -> editingPresetId = id },
                            )
                            Spacer(Modifier.height(16.dp))
                            if (tab == 0) {
                                MelodicEqGraphSection(
                                    nodes = eq.nodes,
                                    selected = selectedNode,
                                    onSelect = { selectedNode = it },
                                    onMove = { idx, freq, gain ->
                                        AppSettings.updateParametricEq { state ->
                                            if (idx !in state.nodes.indices) return@updateParametricEq state
                                            val updated = state.nodes.toMutableList()
                                            updated[idx] = updated[idx].copy(frequency = freq, gain = gain)
                                            state.copy(nodes = updated, presetId = null)
                                        }
                                    },
                                    onAdd = { freq, gain ->
                                        if (eq.nodes.size < ParametricEQ.MAX_BANDS) {
                                            val newIdx = eq.nodes.size
                                            AppSettings.updateParametricEq { state ->
                                                if (state.nodes.size >= ParametricEQ.MAX_BANDS) return@updateParametricEq state
                                                state.copy(
                                                    nodes = state.nodes + ParametricEQBand(
                                                        frequency = freq,
                                                        gain = gain,
                                                        q = 1.41,
                                                        filterType = ParametricFilterType.PK,
                                                    ),
                                                    presetId = null,
                                                )
                                            }
                                            selectedNode = newIdx
                                        }
                                    },
                                    onUpdate = { idx, transform ->
                                        AppSettings.updateParametricEq { state ->
                                            if (idx !in state.nodes.indices) return@updateParametricEq state
                                            val updated = state.nodes.toMutableList()
                                            updated[idx] = transform(updated[idx])
                                            state.copy(nodes = updated, presetId = null)
                                        }
                                    },
                                    onRemove = { idx ->
                                        AppSettings.updateParametricEq { state ->
                                            if (state.nodes.size <= 1 || idx !in state.nodes.indices) return@updateParametricEq state
                                            val updated = state.nodes.toMutableList().apply { removeAt(idx) }
                                            state.copy(nodes = updated, presetId = null)
                                        }
                                        selectedNode = (idx - 1).coerceAtLeast(0)
                                    },
                                    canAdd = eq.nodes.size < ParametricEQ.MAX_BANDS,
                                )
                            } else {
                                MelodicEqBandsSection(
                                    nodes = eq.nodes,
                                    onGain = { idx, gain ->
                                        AppSettings.updateParametricEq { state ->
                                            if (idx !in state.nodes.indices) return@updateParametricEq state
                                            val updated = state.nodes.toMutableList()
                                            updated[idx] = updated[idx].copy(gain = gain)
                                            state.copy(nodes = updated, presetId = null)
                                        }
                                    },
                                )
                            }
                        }

                        else -> {
                            MelodicAutoEqTab(eq = eq)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Output section (Preamp + Auto-preamp)
            MelodicEqSectionHeader(title = stringResource(R.string.melodic_eq_output))
            Spacer(Modifier.height(8.dp))
            MelodicEqCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.melodic_eq_preamp),
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = (if (eq.preamp > 0.05) "+" else "") + String.format(Locale.ROOT, "%.1f dB", eq.preamp),
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = eq.preamp.toFloat().coerceIn(-12f, 6f),
                    onValueChange = { raw ->
                        val stepped = (raw * 2.0).roundToInt() / 2.0
                        AppSettings.updateParametricEq { it.copy(preamp = stepped) }
                    },
                    valueRange = -12f..6f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.textPrimary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = palette.textPrimary.copy(alpha = 0.14f),
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            AppSettings.updateParametricEq { it.copy(autoPreamp = !it.autoPreamp) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.melodic_eq_auto_preamp),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (eq.autoPreamp) {
                                if (headroom < -0.05) {
                                    stringResource(
                                        R.string.melodic_eq_auto_preamp_lowering,
                                        String.format(Locale.ROOT, "%.1f", -headroom),
                                    )
                                } else {
                                    stringResource(R.string.melodic_eq_auto_preamp_nothing)
                                }
                            } else {
                                stringResource(R.string.melodic_eq_status_off)
                            },
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IosSwitch(
                        checked = eq.autoPreamp,
                        onCheckedChange = { enabled ->
                            AppSettings.updateParametricEq { it.copy(autoPreamp = enabled) }
                        },
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        MelodicPresetNameDialog(
            title = stringResource(R.string.melodic_eq_save_preset_title),
            initialName = "",
            confirmLabel = stringResource(R.string.save),
            onConfirm = { name ->
                AppSettings.saveParametricEqPreset(name)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    editingPresetId?.let { id ->
        val preset = userPresets.firstOrNull { it.id == id }
        if (preset == null) {
            editingPresetId = null
        } else {
            MelodicPresetNameDialog(
                title = stringResource(R.string.melodic_eq_edit_preset_title),
                initialName = preset.name,
                confirmLabel = stringResource(R.string.melodic_eq_rename),
                onDelete = {
                    AppSettings.deleteParametricEqPreset(id)
                    editingPresetId = null
                },
                onConfirm = { name ->
                    AppSettings.renameParametricEqPreset(id, name)
                    editingPresetId = null
                },
                onDismiss = { editingPresetId = null },
            )
        }
    }
}

@Composable
private fun eqStatusSubtitle(eq: ParametricEqSettings, userPresets: List<ParametricEqPreset>): String {
    if (!eq.enabled) return stringResource(R.string.melodic_eq_status_off)
    val presetName = eq.presetId?.let { id ->
        userPresets.firstOrNull { it.id == id }?.name ?: builtInPresetLabel(id)
    } ?: stringResource(R.string.melodic_eq_custom)
    val corr = eq.correction?.takeIf { eq.correctionEnabled }?.model
    val summary = if (corr != null) "$presetName + $corr" else presetName
    return "${stringResource(R.string.melodic_eq_status_on)} · $summary"
}

@Composable
private fun MelodicEqSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) palette.pillSelectedBg else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) palette.textPrimary else palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MelodicEqPresetsRow(
    eq: ParametricEqSettings,
    userPresets: List<ParametricEqPreset>,
    onPick: (String) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val ownSelected = eq.presetId?.takeIf { id -> userPresets.any { it.id == id } }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.melodic_eq_presets),
            color = MelodicEqSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.melodic_eq_reset),
            color = MelodicEqSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onReset)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (ownSelected != null) {
            Text(
                text = stringResource(R.string.melodic_eq_edit),
                color = MelodicEqSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onEdit(ownSelected) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Text(
            text = stringResource(R.string.melodic_eq_save),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(CircleShape)
                .background(MelodicEqChipBg)
                .clickable(onClick = onSave)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }

    Spacer(Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (eq.presetId == null) {
            MelodicPresetChip(
                label = stringResource(R.string.melodic_eq_custom),
                selected = true,
                hasUserDot = false,
                onClick = {},
            )
        }
        userPresets.forEach { preset ->
            MelodicPresetChip(
                label = preset.name,
                selected = eq.presetId == preset.id,
                hasUserDot = true,
                onClick = { onPick(preset.id) },
                onLongClick = { onEdit(preset.id) },
            )
        }
        ParametricEqPresets.BuiltIn.forEach { preset ->
            MelodicPresetChip(
                label = builtInPresetLabel(preset.id) ?: preset.name,
                selected = eq.presetId == preset.id,
                hasUserDot = false,
                onClick = { onPick(preset.id) },
            )
        }
    }
}

@Composable
private fun MelodicPresetChip(
    label: String,
    selected: Boolean,
    hasUserDot: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = rememberMelodicSettingsPalette()
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.segmentThumb else palette.rowBg)
            .border(
                width = 0.75.dp,
                color = if (selected) palette.pillSelectedBorder else palette.border,
                shape = CircleShape,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasUserDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.segmentThumbText else palette.textPrimary),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = if (selected) palette.segmentThumbText else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun MelodicAutoEqPlaceholderCard() {
    MelodicEqCard(padding = 22.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MelodicEqChipBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.melodic_eq_autoeq_coming_soon),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.melodic_eq_autoeq_coming_soon_subtitle),
                color = MelodicEqSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun MelodicEqCard(
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .border(0.75.dp, palette.border, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
private fun MelodicEqSectionHeader(title: String) {
    val palette = rememberMelodicSettingsPalette()
    Text(
        text = title.uppercase(Locale.ROOT),
        color = palette.textSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun MelodicPresetNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDelete: (() -> Unit)? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold)
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.melodic_eq_preset_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim()) },
            ) {
                Text(confirmLabel, color = palette.textPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete), color = Color(0xFFFF6B6B))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
                }
            }
        },
    )
}

@Composable
private fun builtInPresetLabel(id: String): String? {
    val res = when (id) {
        "flat" -> R.string.melodic_eq_preset_flat
        "acoustic" -> R.string.melodic_eq_preset_acoustic
        "bass_boost" -> R.string.melodic_eq_preset_bass_boost
        "bass_cut" -> R.string.melodic_eq_preset_bass_cut
        "classical" -> R.string.melodic_eq_preset_classical
        "dance" -> R.string.melodic_eq_preset_dance
        "deep" -> R.string.melodic_eq_preset_deep
        "electronic" -> R.string.melodic_eq_preset_electronic
        "hiphop" -> R.string.melodic_eq_preset_hiphop
        "jazz" -> R.string.melodic_eq_preset_jazz
        "loudness" -> R.string.melodic_eq_preset_loudness
        "lounge" -> R.string.melodic_eq_preset_lounge
        "piano" -> R.string.melodic_eq_preset_piano
        "pop" -> R.string.melodic_eq_preset_pop
        "rnb" -> R.string.melodic_eq_preset_rnb
        "rock" -> R.string.melodic_eq_preset_rock
        "small_speakers" -> R.string.melodic_eq_preset_small_speakers
        "spoken" -> R.string.melodic_eq_preset_spoken
        "treble_boost" -> R.string.melodic_eq_preset_treble_boost
        "treble_cut" -> R.string.melodic_eq_preset_treble_cut
        "vocal" -> R.string.melodic_eq_preset_vocal
        else -> return null
    }
    return stringResource(res)
}
