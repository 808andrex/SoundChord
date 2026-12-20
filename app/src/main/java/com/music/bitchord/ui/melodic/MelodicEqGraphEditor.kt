package com.music.bitchord.ui.melodic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.music.bitchord.R
import com.music.bitchord.playback.audio.parametric.Biquad
import com.music.bitchord.playback.audio.parametric.ParametricAudioTap
import com.music.bitchord.playback.audio.parametric.ParametricEQBand
import com.music.bitchord.playback.audio.parametric.ParametricFilterType
import com.music.bitchord.playback.audio.parametric.ResponseCurve
import com.music.bitchord.playback.audio.parametric.SpectrumAnalyzer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private const val GRAPH_RANGE_DB = Biquad.MaxGainDb
private const val MIN_LOG = 1.30103 // log10(20)
private const val MAX_LOG = 4.30103 // log10(20000)

private val GraphFrequencies = ResponseCurve.logSpaced(220)
private val SpectrumBands = ResponseCurve.logSpaced(56, 24.0, 18_000.0)
private val SpectrumGradientColors = listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.01f))
private val GridFrequencies = listOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 20_000.0)
private val GridLabels = listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k")

internal val MelodicEqNodeColors = listOf(
    Color(0xFFF28BA8),
    Color(0xFFF2A46B),
    Color(0xFFF2D46B),
    Color(0xFF8FD98B),
    Color(0xFF6BD9C4),
    Color(0xFF6BBAF2),
    Color(0xFF8C9EF2),
    Color(0xFFB98CF2),
    Color(0xFFE08CF2),
    Color(0xFFF26B6B),
)

internal fun melodicEqNodeColor(index: Int): Color =
    MelodicEqNodeColors[index.mod(MelodicEqNodeColors.size)]

internal fun formatEqFrequency(freq: Double): String = if (freq >= 1000.0) {
    val khz = freq / 1000.0
    if (khz == khz.roundToInt().toDouble()) "${khz.roundToInt()}k"
    else String.format(Locale.ROOT, "%.1fk", khz)
} else {
    "${freq.roundToInt()}"
}

internal fun formatEqGain(gain: Double): String =
    (if (gain > 0.05) "+" else "") + String.format(Locale.ROOT, "%.1f dB", gain)

private class EqPlot(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val rangeDb: Double = GRAPH_RANGE_DB,
) {
    fun x(f: Double): Float =
        left + ((log10(f) - MIN_LOG) / (MAX_LOG - MIN_LOG)).toFloat() * (right - left)

    fun frequencyAt(x: Float): Double =
        10.0.pow(MIN_LOG + ((x - left) / (right - left)).coerceIn(0f, 1f) * (MAX_LOG - MIN_LOG))

    fun y(db: Double): Float =
        top + ((rangeDb - db) / (2 * rangeDb)).toFloat() * (bottom - top)

    fun gainAt(y: Float): Double =
        rangeDb - ((y - top) / (bottom - top)).coerceIn(0f, 1f) * 2 * rangeDb
}

private fun ParametricEQBand.nodeGain(): Double = when (filterType) {
    ParametricFilterType.LPQ, ParametricFilterType.HPQ -> 0.0
    else -> gain
}

@Composable
internal fun MelodicEqGraphSection(
    nodes: List<ParametricEQBand>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (index: Int, frequency: Double, gain: Double) -> Unit,
    onAdd: (frequency: Double, gain: Double) -> Unit,
    onUpdate: (index: Int, (ParametricEQBand) -> ParametricEQBand) -> Unit,
    onRemove: (Int) -> Unit,
    canAdd: Boolean,
) {
    val index = selected.coerceIn(0, (nodes.size - 1).coerceAtLeast(0))
    val node = nodes.getOrNull(index)

    MelodicEqCard(padding = 12.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.melodic_eq_freq_response),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = MelodicEqSecondary,
                modifier = Modifier.weight(1f),
            )
            if (node != null) {
                Text(
                    text = "${formatEqFrequency(node.frequency)} Hz · ${formatEqGain(node.nodeGain())}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = melodicEqNodeColor(index),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        MelodicEqGraphCanvas(
            nodes = nodes,
            selected = index,
            onSelect = onSelect,
            onMove = onMove,
            onAdd = onAdd,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.melodic_eq_graph_hint),
            fontSize = 12.sp,
            color = MelodicEqFaint,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }

    Spacer(Modifier.height(12.dp))

    // Band frequency chips + Add band button
    val order = remember(nodes) { nodes.indices.sortedBy { nodes[it].frequency } }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val palette = rememberMelodicSettingsPalette()
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            order.forEach { bandIdx ->
                val active = bandIdx == index
                val nodeColor = melodicEqNodeColor(bandIdx)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) nodeColor.copy(alpha = 0.22f) else palette.pillUnselectedBg)
                        .border(
                            width = if (active) 1.dp else 0.75.dp,
                            color = if (active) nodeColor else palette.border,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(bandIdx) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(nodeColor),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = formatEqFrequency(nodes[bandIdx].frequency),
                        color = if (active) palette.textPrimary else palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
        if (canAdd) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.pillUnselectedBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable { onAdd(freeFrequency(nodes), 0.0) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.melodic_eq_add_band),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    if (node != null) {
        Spacer(Modifier.height(12.dp))
        MelodicNodeDetailCard(
            node = node,
            color = melodicEqNodeColor(index),
            canRemove = nodes.size > 1,
            onUpdate = { onUpdate(index, it) },
            onRemove = { onRemove(index) },
        )
    }
}

private fun freeFrequency(nodes: List<ParametricEQBand>): Double {
    val logs = (nodes.map { log10(it.frequency) } + MIN_LOG + MAX_LOG).sorted()
    var best = 3.0
    var widest = -1.0
    for (i in 0 until logs.size - 1) {
        val gap = logs[i + 1] - logs[i]
        if (gap > widest) {
            widest = gap
            best = (logs[i] + logs[i + 1]) / 2.0
        }
    }
    return 10.0.pow(best).roundToInt().toDouble()
}

@Composable
private fun MelodicEqGraphCanvas(
    nodes: List<ParametricEQBand>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (index: Int, frequency: Double, gain: Double) -> Unit,
    onAdd: (frequency: Double, gain: Double) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val curve = remember { ResponseCurve(GraphFrequencies) }
    val perNode = remember(nodes) {
        nodes.map { n -> DoubleArray(GraphFrequencies.size).also { if (n.enabled) curve.accumulate(n, it) } }
    }
    val total = remember(perNode) {
        DoubleArray(GraphFrequencies.size).also { sum ->
            perNode.forEach { r -> for (i in sum.indices) sum[i] += r[i] }
        }
    }

    val analyzer = remember { SpectrumAnalyzer(SpectrumBands) }
    var isResumed by remember { mutableStateOf(false) }
    var spectrumTick by remember { mutableLongStateOf(0L) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        ParametricAudioTap.listen()
        onPauseOrDispose {
            isResumed = false
            ParametricAudioTap.stopListening()
        }
    }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            if (ParametricAudioTap.isLive || analyzer.levels.any { it > -89f }) {
                withFrameNanos { frameTime ->
                    analyzer.update()
                    spectrumTick = frameTime
                }
            } else {
                delay(120)
            }
        }
    }

    val currentNodes by rememberUpdatedState(nodes)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnAdd by rememberUpdatedState(onAdd)
    var dragging by remember { mutableIntStateOf(-1) }
    val dragPulse by animateFloatAsState(
        targetValue = if (dragging >= 0) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "eqNodeDrag",
    )

    val labelStyle = remember { TextStyle(fontSize = 10.sp, color = MelodicEqFaint) }
    val density = LocalDensity.current
    val nodeStroke = remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }) }
    val totalStroke = remember(density) {
        Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val selectedStroke = remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }) }
    val spectrumStroke = remember(density) { Stroke(width = with(density) { 1.dp.toPx() }) }
    val scratchCurve = remember { Path() }
    val scratchFill = remember { Path() }
    val scratchSpectrum = remember { Path() }
    val scratchSpectrumLine = remember { Path() }

    val plotOf: DrawScope.() -> EqPlot = {
        EqPlot(
            left = 30.dp.toPx(),
            top = 12.dp.toPx(),
            right = size.width - 10.dp.toPx(),
            bottom = size.height - 24.dp.toPx(),
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MelodicEqStageBg)
            .border(1.dp, MelodicEqStageLine, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { pos ->
                        val plot = EqPlot(
                            left = 30.dp.toPx(),
                            top = 12.dp.toPx(),
                            right = size.width - 10.dp.toPx(),
                            bottom = size.height - 24.dp.toPx(),
                        )
                        val f = plot.frequencyAt(pos.x).coerceIn(20.0, 20_000.0)
                        val g = (plot.gainAt(pos.y).coerceIn(-GRAPH_RANGE_DB, GRAPH_RANGE_DB) * 10).roundToInt() / 10.0
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnAdd(f, g)
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val plot = EqPlot(
                        left = 30.dp.toPx(),
                        top = 12.dp.toPx(),
                        right = size.width - 10.dp.toPx(),
                        bottom = size.height - 24.dp.toPx(),
                    )
                    val hitRadius = 28.dp.toPx()
                    var nearest = -1
                    var bestDist = Float.MAX_VALUE
                    currentNodes.forEachIndexed { idx, n ->
                        val dist = hypot(
                            plot.x(n.frequency) - down.position.x,
                            plot.y(n.nodeGain()) - down.position.y,
                        )
                        if (dist < hitRadius && dist < bestDist) {
                            bestDist = dist
                            nearest = idx
                        }
                    }
                    if (nearest >= 0) {
                        down.consume()
                        dragging = nearest
                        currentOnSelect(nearest)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            pointerId = change.id
                            change.consume()
                            val f = plot.frequencyAt(change.position.x).coerceIn(20.0, 20_000.0)
                            val g = (plot.gainAt(change.position.y).coerceIn(-GRAPH_RANGE_DB, GRAPH_RANGE_DB) * 10).roundToInt() / 10.0
                            currentOnMove(nearest, f, g)
                        }
                        dragging = -1
                    }
                }
            },
    ) {
        val plot = plotOf()
        val zeroY = plot.y(0.0)

        // Vertical frequency grid & labels
        GridFrequencies.forEachIndexed { i, freq ->
            val x = plot.x(freq)
            drawLine(
                color = MelodicEqStageLine.copy(alpha = 0.65f),
                start = Offset(x, plot.top),
                end = Offset(x, plot.bottom),
                strokeWidth = 0.75.dp.toPx(),
            )
            val measured = measurer.measure(GridLabels[i], labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    (x - measured.size.width / 2f).coerceIn(plot.left, plot.right - measured.size.width),
                    plot.bottom + 6.dp.toPx(),
                ),
            )
        }

        // Horizontal dB lines (+12, +6, 0, -6, -12)
        listOf(12.0, 6.0, 0.0, -6.0, -12.0).forEach { db ->
            val y = plot.y(db)
            val isZero = db == 0.0
            drawLine(
                color = if (isZero) Color.White.copy(alpha = 0.25f) else MelodicEqStageLine.copy(alpha = 0.65f),
                start = Offset(plot.left, y),
                end = Offset(plot.right, y),
                strokeWidth = if (isZero) 1.2.dp.toPx() else 0.75.dp.toPx(),
            )
            val label = if (db > 0) "+${db.toInt()}" else "${db.toInt()}"
            val measured = measurer.measure(label, labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    (plot.left - measured.size.width - 5.dp.toPx()).coerceAtLeast(2.dp.toPx()),
                    y - measured.size.height / 2f,
                ),
            )
        }

        // Live spectrum silhouette behind the frequency response curve
        @Suppress("UNUSED_EXPRESSION")
        spectrumTick
        clipRect(plot.left, plot.top, plot.right, plot.bottom) {
            drawSpectrum(
                plot = plot,
                levels = analyzer.levels,
                path = scratchSpectrum,
                strokePath = scratchSpectrumLine,
                stroke = spectrumStroke,
            )
        }

        // Total frequency response curve + gradient fill
        clipRect(plot.left, plot.top, plot.right, plot.bottom) {
            scratchCurve.reset()
            scratchFill.reset()
            GraphFrequencies.forEachIndexed { idx, freq ->
                val x = plot.x(freq)
                val y = plot.y(total[idx].coerceIn(-GRAPH_RANGE_DB, GRAPH_RANGE_DB))
                if (idx == 0) {
                    scratchCurve.moveTo(x, y)
                    scratchFill.moveTo(x, zeroY)
                    scratchFill.lineTo(x, y)
                } else {
                    scratchCurve.lineTo(x, y)
                    scratchFill.lineTo(x, y)
                }
            }
            scratchFill.lineTo(plot.right, zeroY)
            scratchFill.close()
            drawPath(
                path = scratchFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.02f),
                    ),
                    startY = plot.top,
                    endY = plot.bottom,
                ),
            )
            drawPath(
                path = scratchCurve,
                color = Color.White,
                style = totalStroke,
            )
        }

        // Band nodes
        nodes.forEachIndexed { idx, band ->
            val cx = plot.x(band.frequency)
            val cy = plot.y(band.nodeGain().coerceIn(-GRAPH_RANGE_DB, GRAPH_RANGE_DB))
            val color = melodicEqNodeColor(idx)
            val isSelected = idx == selected
            val radius = if (isSelected) 7.5.dp.toPx() + 2.dp.toPx() * dragPulse else 5.5.dp.toPx()
            if (isSelected) {
                drawCircle(
                    color = color.copy(alpha = 0.25f),
                    radius = radius + 6.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = radius + 1.5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = selectedStroke,
                )
            }
            drawCircle(color = MelodicEqStageBg, radius = radius, center = Offset(cx, cy))
            drawCircle(
                color = color.copy(alpha = if (band.enabled) 1f else 0.35f),
                radius = radius,
                center = Offset(cx, cy),
                style = nodeStroke,
            )
            drawCircle(
                color = color.copy(alpha = if (band.enabled) 0.85f else 0.25f),
                radius = radius * 0.55f,
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
private fun MelodicNodeDetailCard(
    node: ParametricEQBand,
    color: Color,
    canRemove: Boolean,
    onUpdate: ((ParametricEQBand) -> ParametricEQBand) -> Unit,
    onRemove: () -> Unit,
) {
    MelodicEqCard(padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val palette = rememberMelodicSettingsPalette()
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.melodic_eq_node_detail),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (canRemove) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.pillUnselectedBg)
                        .clickable(onClick = onRemove)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF6B6B),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.melodic_eq_remove_node),
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val palette = rememberMelodicSettingsPalette()
        Text(
            text = stringResource(R.string.melodic_eq_filter_type),
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ParametricFilterType.entries.forEach { type ->
                val active = node.filterType == type
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) color.copy(alpha = 0.22f) else palette.pillUnselectedBg)
                        .border(
                            width = if (active) 1.dp else 0.75.dp,
                            color = if (active) color else palette.border,
                            shape = CircleShape,
                        )
                        .clickable { onUpdate { it.copy(filterType = type) } }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = stringResource(filterTypeLabelRes(type)),
                        color = if (active) palette.textPrimary else palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        if (node.filterType != ParametricFilterType.LPQ && node.filterType != ParametricFilterType.HPQ) {
            Spacer(Modifier.height(12.dp))
            MelodicEqParamSlider(
                label = stringResource(R.string.melodic_eq_gain),
                valueText = formatEqGain(node.gain),
                value = node.gain.toFloat(),
                valueRange = -12f..12f,
                accent = color,
                onValueChange = { v ->
                    val rounded = (v * 10.0).roundToInt() / 10.0
                    onUpdate { it.copy(gain = rounded) }
                },
            )
        }

        Spacer(Modifier.height(8.dp))
        val logFreq = log10(node.frequency.coerceIn(20.0, 20_000.0)).toFloat()
        MelodicEqParamSlider(
            label = stringResource(R.string.melodic_eq_frequency),
            valueText = "${formatEqFrequency(node.frequency)} Hz",
            value = logFreq,
            valueRange = MIN_LOG.toFloat()..MAX_LOG.toFloat(),
            accent = color,
            onValueChange = { v ->
                val f = 10.0.pow(v.toDouble()).roundToInt().toDouble().coerceIn(20.0, 20_000.0)
                onUpdate { it.copy(frequency = f) }
            },
        )

        Spacer(Modifier.height(8.dp))
        MelodicEqParamSlider(
            label = stringResource(R.string.melodic_eq_q),
            valueText = String.format(Locale.ROOT, "%.2f", node.q),
            value = node.q.toFloat().coerceIn(0.1f, 12f),
            valueRange = 0.1f..12f,
            accent = color,
            onValueChange = { v ->
                val q = (v * 20.0).roundToInt() / 20.0
                onUpdate { it.copy(q = q.coerceIn(0.1, 12.0)) }
            },
        )
    }
}

@Composable
private fun MelodicEqParamSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    val palette = rememberMelodicSettingsPalette()
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
                activeTrackColor = accent,
                inactiveTrackColor = palette.textPrimary.copy(alpha = 0.14f),
            ),
        )
    }
}

private fun filterTypeLabelRes(type: ParametricFilterType): Int = when (type) {
    ParametricFilterType.PK -> R.string.melodic_eq_filter_peak
    ParametricFilterType.LSC -> R.string.melodic_eq_filter_low_shelf
    ParametricFilterType.HSC -> R.string.melodic_eq_filter_high_shelf
    ParametricFilterType.LPQ -> R.string.melodic_eq_filter_low_pass
    ParametricFilterType.HPQ -> R.string.melodic_eq_filter_high_pass
}

private fun DrawScope.drawSpectrum(
    plot: EqPlot,
    levels: FloatArray,
    path: Path,
    strokePath: Path,
    stroke: Stroke,
) {
    val height = (plot.bottom - plot.top) * 0.58f
    path.reset()
    var any = false
    for (i in levels.indices) {
        val v = ((levels[i] + 78f) / 66f).coerceIn(0f, 1f)
        if (v > 0.01f) any = true
        val x = plot.x(SpectrumBands[i])
        val y = plot.bottom - v * height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (!any) return
    strokePath.reset()
    strokePath.addPath(path)
    path.lineTo(plot.right, plot.bottom)
    path.lineTo(plot.left, plot.bottom)
    path.close()
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = SpectrumGradientColors,
            startY = plot.bottom - height,
            endY = plot.bottom,
        ),
    )
    drawPath(
        path = strokePath,
        color = Color.White.copy(alpha = 0.15f),
        style = stroke,
    )
}
