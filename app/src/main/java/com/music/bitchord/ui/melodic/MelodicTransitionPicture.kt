package com.music.bitchord.ui.melodic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.settings.TransportFadeEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class MelodicTransitionMode { GAPLESS, CROSSFADE, AUTOMIX }

private val CardGap = 10.dp
private val SmallCardHeight = 136.dp
private val CardSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 360f)

private class CardMotion(
    val x: State<Float>,
    val width: State<Float>,
    val row: State<Float>,
    val opened: State<Float>,
)

/**
 * 3-card animated transition mode grid: the selected mode expands full width
 * underneath the other two side-by-side compact cards.
 */
@Composable
internal fun MelodicTransitionModeGrid(
    selected: MelodicTransitionMode,
    modifier: Modifier = Modifier,
    card: @Composable (mode: MelodicTransitionMode, opened: State<Float>) -> Unit,
) {
    val modes = MelodicTransitionMode.entries
    val side = modes.filter { it != selected }
    val motions = modes.map { mode ->
        val isWide = mode == selected
        CardMotion(
            x = animateFloatAsState(if (isWide) 0f else side.indexOf(mode) * 0.5f, CardSpring, label = "txCardX"),
            width = animateFloatAsState(if (isWide) 1f else 0.5f, CardSpring, label = "txCardWidth"),
            row = animateFloatAsState(if (isWide) 1f else 0f, CardSpring, label = "txCardRow"),
            opened = animateFloatAsState(if (isWide) 1f else 0f, CardSpring, label = "txCardOpen"),
        )
    }

    Layout(
        content = { modes.forEachIndexed { i, mode -> card(mode, motions[i].opened) } },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val total = constraints.maxWidth
        val gap = CardGap.roundToPx()
        val rowStep = (SmallCardHeight + CardGap).toPx()
        val placeables = measurables.mapIndexed { i, measurable ->
            val width = (motions[i].width.value * (total + gap) - gap).roundToInt().coerceIn(1, total)
            measurable.measure(Constraints.fixedWidth(width))
        }
        val tops = motions.map { (it.row.value * rowStep).roundToInt() }
        val height = placeables.indices.maxOf { tops[it] + placeables[it].height }
        layout(total, height) {
            placeables.forEachIndexed { i, placeable ->
                placeable.place(
                    x = (motions[i].x.value * (total + gap)).roundToInt(),
                    y = tops[i],
                    zIndex = if (modes[i] == selected) 1f else 0f,
                )
            }
        }
    }
}

@Composable
internal fun MelodicTransitionModeCard(
    title: String,
    selected: Boolean,
    opened: State<Float>,
    enabled: Boolean,
    onSelect: () -> Unit,
    picture: @Composable () -> Unit,
    options: @Composable ColumnScope.() -> Unit = {},
) {
    val shape = RoundedCornerShape(24.dp)
    val stageShape = RoundedCornerShape(18.dp)
    val palette = rememberMelodicSettingsPalette()
    val stageHeight = (44f + (132f - 44f) * opened.value).dp
    val selectedLabel = stringResource(R.string.transition_selected).uppercase()

    Column(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(palette.cardBg)
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) palette.pillSelectedBorder else palette.border,
                shape = shape,
            )
            .clickable(enabled = enabled && !selected, onClick = onSelect)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (opened.value > 0.2f) {
                Text(
                    text = selectedLabel,
                    color = if (palette.isLight) Color(0xFF1E8E3E) else Color(0xFF8BE07A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.alpha(opened.value),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
                .clip(stageShape)
                .background(Color(0xFF0E0E10))
                .border(1.dp, Color(0xFF2E2E32), stageShape),
        ) {
            picture()
        }

        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(200)) + expandVertically(tween(240)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                content = options,
            )
        }
    }
}

/**
 * Animated waveform & crossover curves Canvas for Gapless, Crossfade, and Automix.
 * Uses [rememberFxAnimationClock] (`LifecycleResumeEffect`) so CPU usage is 0% off-screen.
 */
@Composable
internal fun MelodicTransitionPicture(
    style: MelodicTransitionMode,
    overlap: Float,
    active: Boolean,
) {
    val span by animateFloatAsState(overlap, spring(dampingRatio = 0.85f, stiffness = 200f), label = "overlap")
    val on by animateFloatAsState(if (active) 1f else 0f, tween(500), label = "txActive")
    val (t, _) = rememberFxAnimationClock()
    val tools = remember { PictureTools() }

    Canvas(Modifier.fillMaxSize()) {
        tools.fitTo(density)
        val left = (size.width * 0.06f).coerceIn(10.dp.toPx(), 22.dp.toPx())
        val right = size.width - left
        val wide = right - left
        val shape = Shape(
            left = left,
            right = right,
            cy = size.height / 2f,
            half = size.height * 0.3f,
            fadeStart = left + wide * (1f - span) / 2f,
            fade = (wide * span).coerceAtLeast(1f),
            manual = style == MelodicTransitionMode.CROSSFADE,
        )
        val sweep = if (active) left + ((t * 0.16f) % 1f * 1.3f - 0.15f) * wide else left - wide
        val breath = if (active) 0.96f + 0.06f * sin(t * 2.2f) else 0.94f

        drawWaveBars(shape, sweep, glow = on, breath = breath)
        if (style == MelodicTransitionMode.AUTOMIX) {
            val punch = 0.5f + 0.5f * sin(t * 3.1f)
            drawKnot(tools, shape, t, on, punch)
        }
        drawCrossLines(tools, shape, alpha = 0.5f + 0.3f * on)
    }
}

private class Shape(
    val left: Float,
    val right: Float,
    val cy: Float,
    val half: Float,
    val fadeStart: Float,
    val fade: Float,
    val manual: Boolean,
) {
    val mid = left + (right - left) / 2f

    fun opening(x: Float): Float {
        val p = ((x - fadeStart) / fade).coerceIn(0f, 1f)
        val eased = if (manual) 0.35f * p + 0.65f * smoothStep(p) else smootherStep(p)
        return 1f - 2f * eased
    }
}

private class PictureTools {
    val upper = Path()
    val lower = Path()
    val strands = List(3) { Path() }
    var line = Stroke(1f)
        private set
    var haze = Stroke(1f)
        private set
    var strand = Stroke(1f)
        private set
    var strandHaze = Stroke(1f)
        private set
    private var fittedDensity = 0f
    private var glow: Brush? = null
    private var glowCenter = Offset.Zero
    private var glowRadius = 0f

    fun fitTo(density: Float) {
        if (density == fittedDensity) return
        fittedDensity = density
        line = Stroke(1.6f * density, cap = StrokeCap.Round)
        haze = Stroke(5f * density, cap = StrokeCap.Round)
        strand = Stroke(1.1f * density, cap = StrokeCap.Round)
        strandHaze = Stroke(6f * density, cap = StrokeCap.Round)
    }

    fun glowAt(center: Offset, radius: Float): Brush {
        val cached = glow
        if (cached != null && center == glowCenter && radius == glowRadius) return cached
        glowCenter = center
        glowRadius = radius
        return Brush.radialGradient(
            0f to Color.White,
            0.45f to Color.White.copy(alpha = 0.35f),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ).also { glow = it }
    }
}

private fun DrawScope.drawWaveBars(shape: Shape, sweep: Float, glow: Float, breath: Float) {
    val step = 4.5.dp.toPx()
    val barWidth = 1.8.dp.toPx()
    val wide = shape.right - shape.left
    val count = ((wide - step) / step).toInt().coerceAtLeast(1)
    val start = shape.left + (wide - count * step) / 2f
    val sweepWidth = wide * 0.08f
    val tiny = 0.8.dp.toPx()
    for (i in 0..count) {
        val x = start + i * step
        val u = (x - shape.left) / wide
        val open = abs(shape.opening(x))
        val loud = barLevel(i, if (x < shape.mid) 0f else 2.9f)
        val near = if (glow > 0.01f) exp(-square((x - sweep) / sweepWidth)) * glow else 0f
        val edge = smoothStep((u / 0.08f).coerceIn(0f, 1f)) * smoothStep(((1f - u) / 0.08f).coerceIn(0f, 1f))
        val reach = max(shape.half * open * loud * (breath + 0.14f * near), tiny)
        val alpha = ((0.22f + 0.5f * open) * edge + 0.35f * near).coerceAtMost(1f)
        drawLine(Color.White.copy(alpha = alpha), Offset(x, shape.cy - reach), Offset(x, shape.cy + reach), barWidth, StrokeCap.Round)
    }
}

private fun DrawScope.drawCrossLines(tools: PictureTools, shape: Shape, alpha: Float) {
    drawCrossLine(tools, tools.upper, shape, sign = 1f, alpha = alpha)
    drawCrossLine(tools, tools.lower, shape, sign = -1f, alpha = alpha)
}

private fun DrawScope.drawCrossLine(tools: PictureTools, path: Path, shape: Shape, sign: Float, alpha: Float) {
    val step = 1.5.dp.toPx()
    path.reset()
    var x = shape.left
    path.moveTo(x, shape.cy - sign * shape.half * shape.opening(x))
    while (x < shape.right) {
        x = min(x + step, shape.right)
        path.lineTo(x, shape.cy - sign * shape.half * shape.opening(x))
    }
    drawPath(path, Color.White.copy(alpha = alpha * 0.1f), style = tools.haze)
    drawPath(path, Color.White.copy(alpha = alpha), style = tools.line)
}

private fun DrawScope.drawKnot(tools: PictureTools, shape: Shape, time: Float, on: Float, punch: Float) {
    val center = Offset(shape.mid, shape.cy)
    val radius = max(shape.fade * 0.5f, size.height * 0.45f)
    val light = 0.07f + 0.08f * on + 0.16f * punch * on
    drawCircle(tools.glowAt(center, radius), radius, center, alpha = light)

    val reach = shape.fade * 0.55f + 8.dp.toPx()
    val step = 1.5.dp.toPx()
    tools.strands.forEachIndexed { k, path ->
        path.reset()
        val phase = k * 2.0944f + time * 1.4f
        var x = shape.mid - reach
        path.moveTo(x, shape.cy)
        while (x < shape.mid + reach) {
            x = min(x + step, shape.mid + reach)
            val d = (x - shape.mid) / reach
            val bell = square(1f - d * d)
            path.lineTo(x, shape.cy + shape.half * 0.5f * bell * sin(d * 7.5f + phase))
        }
        drawPath(path, Color.White.copy(alpha = 0.05f + 0.04f * on), style = tools.strandHaze)
        drawPath(path, Color.White.copy(alpha = 0.14f + 0.16f * on), style = tools.strand)
    }
}

private fun barLevel(index: Int, seed: Float): Float {
    val swell = 0.5f + 0.5f * sin(index * 0.31f + seed)
    val ripple = 0.5f + 0.5f * sin(index * 0.83f + seed * 1.7f)
    return 0.38f + 0.36f * swell + 0.16f * ripple + 0.1f * grain(index + (seed * 100f).toInt())
}

private fun grain(index: Int): Float {
    var h = index * 374761393 + 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

private fun square(x: Float) = x * x

private fun smoothStep(x: Float) = x * x * (3f - 2f * x)

private fun smootherStep(x: Float) = x * x * x * (x * (x * 6f - 15f) + 10f)

private val TransportEffectRed = Color(0xFFF26B6B)

/**
 * Animated fade curve & layered effect Canvas for pause/play/skip transport transitions.
 * Reuses [rememberFxAnimationClock] (`LifecycleResumeEffect`) for 0% CPU cost off-screen.
 */
@Composable
internal fun FadeCurvePicture(
    enabled: Boolean,
    seconds: Float,
    effect: TransportFadeEffect,
    modifier: Modifier = Modifier,
) {
    val softnessState = animateFloatAsState(
        if (enabled) 1f else 0f,
        spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "transportSoftness",
    )
    val spanState = animateFloatAsState(
        0.12f + 0.5f * ((seconds - 0.5f) / 9.5f).coerceIn(0f, 1f),
        spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "transportSpan",
    )
    val redOnState = animateFloatAsState(
        if (effect != TransportFadeEffect.OFF && enabled) 1f else 0f,
        tween(380),
        label = "transportRed",
    )
    var shown by remember { mutableStateOf(effect) }
    var previous by remember { mutableStateOf(effect) }
    val swap = remember { Animatable(1f) }
    LaunchedEffect(effect) {
        if (effect == shown) return@LaunchedEffect
        if (effect != TransportFadeEffect.OFF) {
            previous = shown
            shown = effect
            swap.snapTo(0f)
            swap.animateTo(1f, tween(420))
        }
    }
    val (t, _) = rememberFxAnimationClock()
    val scratchPath = remember { Path() }
    val density = LocalDensity.current
    val curveStroke = remember(density) { Stroke(with(density) { 1.6.dp.toPx() }, cap = StrokeCap.Round) }
    val stageShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp)
            .clip(stageShape)
            .background(Color(0xFF0E0E10))
            .border(1.dp, Color(0xFF2E2E32), stageShape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val softness = softnessState.value
            val span = spanState.value
            val redOn = redOnState.value
            val left = 24.dp.toPx()
            val right = size.width - 24.dp.toPx()
            val top = size.height * 0.27f
            val bottom = size.height * 0.72f
            val width = right - left
            val fadeWidth = width * span
            val fadeStart = left + (width - fadeWidth) * 0.48f

            fun u(x: Float) = (x - fadeStart) / fadeWidth
            fun white(x: Float): Float {
                val uVal = u(x).coerceIn(0f, 1f)
                val step = if (u(x) >= 0.5f) 1f else 0f
                return softness * smoothStep(uVal) + (1f - softness) * step
            }
            fun yOf(level: Float) = top + (bottom - top) * level

            val nudge = Offset(7.dp.toPx() * redOn, -10.dp.toPx() * redOn)
            if (redOn > 0.01f) {
                val oldAlpha = (1f - swap.value) * redOn
                if (oldAlpha > 0.01f && previous != TransportFadeEffect.OFF) {
                    drawFadeCurve(scratchPath, left, right, nudge, TransportEffectRed.copy(alpha = oldAlpha), curveStroke) {
                        yOf(redShape(previous, u(it), white(it)))
                    }
                }
                drawFadeCurve(scratchPath, left, right, nudge, TransportEffectRed.copy(alpha = redOn * swap.value), curveStroke) {
                    yOf(redShape(shown, u(it), white(it)))
                }
            }
            drawFadeCurve(scratchPath, left, right, Offset.Zero, Color.White, curveStroke) { yOf(white(it)) }

            if (enabled) {
                val loop = 1.4f + seconds.coerceAtMost(4f) * 0.35f
                val p = (t % loop) / loop
                val x = left + width * p
                val y = yOf(white(x))
                drawLine(Color.White.copy(alpha = 0.14f), Offset(x, top - 14.dp.toPx()), Offset(x, bottom + 14.dp.toPx()), 1.dp.toPx())
                drawCircle(Color.White, 3.dp.toPx(), Offset(x, y))
                if (redOn > 0.01f) {
                    val ry = yOf(redShape(shown, u(x), white(x)))
                    drawCircle(TransportEffectRed.copy(alpha = redOn), 2.5.dp.toPx(), Offset(x, ry) + nudge)
                }
            }
        }
    }
}

private fun DrawScope.drawFadeCurve(
    path: Path,
    left: Float,
    right: Float,
    offset: Offset,
    color: Color,
    stroke: Stroke,
    y: (Float) -> Float,
) {
    path.reset()
    var x = left
    path.moveTo(x + offset.x, y(x) + offset.y)
    val step = 1.5.dp.toPx()
    while (x < right) {
        x = (x + step).coerceAtMost(right)
        path.lineTo(x + offset.x, y(x) + offset.y)
    }
    drawPath(path, color, style = stroke)
}

private fun redShape(effect: TransportFadeEffect, u: Float, plain: Float): Float {
    val t = u.coerceIn(0f, 1f)
    return when (effect) {
        TransportFadeEffect.OFF -> plain
        TransportFadeEffect.ECHO -> {
            val after = (u - 0.55f).coerceAtLeast(0f)
            plain - 0.22f * exp(-3.2f * after) * abs(sin(after * 9f * PI.toFloat())) * if (u > 0.55f) 1f else 0f
        }
        TransportFadeEffect.VINYL_BRAKE -> t * t * t
    }
}
