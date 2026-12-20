package com.music.bitchord.ui.melodic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.playback.audio.parametric.Biquad
import com.music.bitchord.playback.audio.parametric.ParametricEQBand
import com.music.bitchord.playback.audio.parametric.ParametricFilterType
import kotlin.math.roundToInt

/**
 * Bands tab for the Melodic Dark equalizer: vertical sliders sorted by frequency
 * that let the user draw the entire gain curve in a single horizontal sweep.
 */
@Composable
internal fun MelodicEqBandsSection(
    nodes: List<ParametricEQBand>,
    onGain: (index: Int, gain: Double) -> Unit,
) {
    MelodicEqCard(padding = 12.dp) {
        MelodicBandSlidersCanvas(nodes = nodes, onGain = onGain)
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.melodic_eq_bands_hint),
            fontSize = 12.sp,
            color = MelodicEqFaint,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun MelodicBandSlidersCanvas(
    nodes: List<ParametricEQBand>,
    onGain: (Int, Double) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val columns = remember(nodes) {
        nodes.indices
            .filter { nodes[it].filterType != ParametricFilterType.LPQ && nodes[it].filterType != ParametricFilterType.HPQ }
            .sortedBy { nodes[it].frequency }
    }
    val currentNodes by rememberUpdatedState(nodes)
    val currentColumns by rememberUpdatedState(columns)
    val currentOnGain by rememberUpdatedState(onGain)
    var active by remember { mutableIntStateOf(-1) }

    val valueStyle = remember {
        TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = MelodicEqSecondary)
    }
    val freqStyle = remember {
        TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = MelodicEqFaint)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MelodicEqStageBg)
            .border(1.dp, MelodicEqStageLine, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val top = 30.dp.toPx()
                    val bottom = size.height - 30.dp.toPx()
                    val cols = currentColumns
                    if (cols.isEmpty()) return@awaitEachGesture
                    val colW = size.width.toFloat() / cols.size

                    fun applyAt(pos: Offset) {
                        val col = (pos.x / colW).toInt().coerceIn(0, cols.lastIndex)
                        val nodeIdx = cols[col]
                        if (nodeIdx != active) {
                            active = nodeIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        val fraction = ((bottom - pos.y) / (bottom - top)).coerceIn(0f, 1f)
                        val gain = -Biquad.MaxGainDb + fraction * 2.0 * Biquad.MaxGainDb
                        val rounded = (gain * 2.0).roundToInt() / 2.0
                        if (currentNodes.getOrNull(nodeIdx)?.gain != rounded) {
                            currentOnGain(nodeIdx, rounded)
                        }
                    }

                    applyAt(down.position)
                    var pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) break
                        pointerId = change.id
                        change.consume()
                        applyAt(change.position)
                    }
                    active = -1
                }
            },
    ) {
        if (columns.isEmpty()) return@Canvas
        val top = 30.dp.toPx()
        val bottom = size.height - 30.dp.toPx()
        val midY = (top + bottom) / 2f
        val colW = size.width / columns.size

        // 0 dB center line
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(10.dp.toPx(), midY),
            end = Offset(size.width - 10.dp.toPx(), midY),
            strokeWidth = 1.dp.toPx(),
        )

        // Curve connecting knob centers
        val curvePath = Path()
        columns.forEachIndexed { colIdx, nodeIdx ->
            val band = nodes[nodeIdx]
            val cx = colIdx * colW + colW / 2f
            val ratio = ((band.gain.coerceIn(-Biquad.MaxGainDb, Biquad.MaxGainDb) + Biquad.MaxGainDb) /
                (2.0 * Biquad.MaxGainDb)).toFloat()
            val cy = bottom - ratio * (bottom - top)
            if (colIdx == 0) curvePath.moveTo(cx, cy) else curvePath.lineTo(cx, cy)
        }
        drawPath(
            path = curvePath,
            color = Color.White.copy(alpha = 0.35f),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )

        columns.forEachIndexed { colIdx, nodeIdx ->
            val band = nodes[nodeIdx]
            val cx = colIdx * colW + colW / 2f
            val ratio = ((band.gain.coerceIn(-Biquad.MaxGainDb, Biquad.MaxGainDb) + Biquad.MaxGainDb) /
                (2.0 * Biquad.MaxGainDb)).toFloat()
            val cy = bottom - ratio * (bottom - top)
            val color = melodicEqNodeColor(nodeIdx)
            val isActive = nodeIdx == active

            // Track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.1f),
                topLeft = Offset(cx - 2.dp.toPx(), top),
                size = Size(4.dp.toPx(), bottom - top),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )

            // Active fill from 0 dB to knob
            val fillTop = minOf(midY, cy)
            val fillHeight = kotlin.math.abs(cy - midY)
            if (fillHeight > 0.5f) {
                drawRoundRect(
                    color = color.copy(alpha = 0.8f),
                    topLeft = Offset(cx - 2.dp.toPx(), fillTop),
                    size = Size(4.dp.toPx(), fillHeight),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }

            // Knob
            val knobR = if (isActive) 8.dp.toPx() else 6.dp.toPx()
            if (isActive) {
                drawCircle(color = color.copy(alpha = 0.25f), radius = knobR + 5.dp.toPx(), center = Offset(cx, cy))
            }
            drawCircle(color = Color.White, radius = knobR, center = Offset(cx, cy))
            drawCircle(color = color, radius = knobR * 0.58f, center = Offset(cx, cy))

            // Gain label at top
            val gainText = (if (band.gain > 0.05) "+" else "") + band.gain.roundToInt()
            val measuredVal = measurer.measure(gainText, valueStyle)
            drawText(
                textLayoutResult = measuredVal,
                topLeft = Offset(cx - measuredVal.size.width / 2f, 8.dp.toPx()),
            )

            // Frequency label at bottom
            val freqText = formatEqFrequency(band.frequency)
            val measuredFreq = measurer.measure(freqText, freqStyle)
            drawText(
                textLayoutResult = measuredFreq,
                topLeft = Offset(cx - measuredFreq.size.width / 2f, bottom + 8.dp.toPx()),
            )
        }
    }
}
