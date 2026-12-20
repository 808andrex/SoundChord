package com.music.bitchord.ui.melodic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.music.bitchord.playback.audio.parametric.EightDAudioSettings
import com.music.bitchord.playback.audio.parametric.ReverbSettings
import com.music.bitchord.playback.audio.parametric.VolumeCurveSettings
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private val FxStageBg = Color(0xFF0E0E10)
private val FxStageBorder = Color(0xFF2E2E32)

@Composable
internal fun rememberFxAnimationClock(): Pair<Float, Float> {
    var isResumed by remember { mutableStateOf(false) }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var dt by remember { mutableFloatStateOf(0f) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastNanos = -1L
        while (isActive) {
            withFrameNanos { nanos ->
                val delta = if (lastNanos < 0L) 0f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                dt = delta
                elapsed += delta
            }
        }
    }

    return elapsed to dt
}

@Composable
internal fun MelodicFxStageCanvas(
    t: Float,
    modifier: Modifier = Modifier,
    draw: DrawScope.(t: Float) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(shape)
            .background(FxStageBg)
            .border(1.dp, FxStageBorder, shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            draw(t)
        }
    }
}

private class LoudnessBarHistory {
    val values = FloatArray(52)
    var head = 0
    var acc = 0f
}

@Composable
internal fun MelodicLoudnessPicture(enabled: Boolean, t: Float, dt: Float) {
    val on by animateFloatAsState(if (enabled) 1f else 0.25f, tween(350), label = "fxLoudOn")
    val history = remember { LoudnessBarHistory() }

    history.acc += dt
    if (history.acc > 1f / 24f) {
        history.acc = 0f
        val v = (0.20f + 0.14f * sin(t * 2.2f) + 0.10f * sin(t * 5.1f + 1.1f) + 0.06f * sin(t * 10.3f))
            .coerceIn(0.04f, 1.0f)
        history.values[history.head] = v
        history.head = (history.head + 1) % history.values.size
    }

    MelodicFxStageCanvas(t = t) {
        val w = size.width
        val h = size.height
        val top = 18.dp.toPx()
        val bottom = h - 14.dp.toPx()
        val mid = (top + bottom) / 2f
        val maxHalf = (bottom - top) / 2f

        val n = history.values.size
        val barW = (w - 24.dp.toPx()) / n
        for (k in 0 until n) {
            val v = history.values[(history.head + k) % n]
            val inHalf = maxHalf * v * 0.62f
            val outHalf = maxHalf * (v * (0.55f + 0.42f * on)).coerceAtMost(0.95f)
            val x = 12.dp.toPx() + k * barW
            drawRoundRect(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset(x, mid - inHalf),
                size = Size(barW * 0.6f, inHalf * 2f),
                cornerRadius = CornerRadius(barW * 0.3f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f + 0.55f * on),
                topLeft = Offset(x, mid - outHalf),
                size = Size(barW * 0.6f, outHalf * 2f),
                cornerRadius = CornerRadius(barW * 0.3f),
            )
        }

        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        val ceilOffset = maxHalf * 0.88f
        drawLine(
            color = Color.White.copy(alpha = 0.35f * on),
            start = Offset(10.dp.toPx(), mid - ceilOffset),
            end = Offset(w - 10.dp.toPx(), mid - ceilOffset),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.35f * on),
            start = Offset(10.dp.toPx(), mid + ceilOffset),
            end = Offset(w - 10.dp.toPx(), mid + ceilOffset),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash,
        )
    }
}

@Composable
internal fun MelodicSpatialPicture(enabled: Boolean, mono: Boolean, t: Float) {
    val on by animateFloatAsState(if (enabled && !mono) 1f else 0f, tween(400), label = "fxSpatialOn")
    val monoAnim by animateFloatAsState(if (mono) 1f else 0f, tween(350), label = "fxMonoOn")

    MelodicFxStageCanvas(t = t) { time ->
        val w = size.width
        val h = size.height
        val head = Offset(w / 2f, h * 0.64f)
        val r = 17.dp.toPx()
        val earL = Offset(head.x - r, head.y)
        val earR = Offset(head.x + r, head.y)

        // Head circle + nose up + ears
        drawCircle(Color.White.copy(alpha = 0.9f), r, head, style = Stroke(1.6.dp.toPx()))
        drawPath(
            Path().apply {
                moveTo(head.x - 4.dp.toPx(), head.y - r + 1.dp.toPx())
                lineTo(head.x, head.y - r - 6.dp.toPx())
                lineTo(head.x + 4.dp.toPx(), head.y - r + 1.dp.toPx())
            },
            color = Color.White.copy(alpha = 0.9f),
            style = Stroke(1.6.dp.toPx()),
        )
        drawCircle(Color.White, 3.dp.toPx(), earL)
        drawCircle(Color.White, 3.dp.toPx(), earR)

        // Mono center dot
        if (monoAnim > 0.01f) {
            val pulse = 0.5f + 0.5f * sin(time * 4f)
            drawCircle(
                color = Color.White.copy(alpha = 0.85f * monoAnim),
                radius = 5.dp.toPx() + 2.dp.toPx() * pulse,
                center = head,
            )
        }

        // Standard stereo dots inside head when spatial & mono are off
        val inside = (1f - on) * (1f - monoAnim)
        if (inside > 0.01f) {
            drawCircle(Color(0xFF6BBAF2).copy(alpha = 0.7f * inside), 5.dp.toPx(), Offset(head.x - r * 0.45f, head.y))
            drawCircle(Color(0xFFF28BA8).copy(alpha = 0.7f * inside), 5.dp.toPx(), Offset(head.x + r * 0.45f, head.y))
        }

        // Spatial waves + crossfeed arcs around head
        if (on > 0.01f) {
            val lift = r * 2.4f
            val pathL = Path().apply {
                moveTo(earL.x, earL.y - 4.dp.toPx())
                cubicTo(earL.x, earL.y - lift, earR.x, earR.y - lift, earR.x, earR.y - 4.dp.toPx())
            }
            val pathR = Path().apply {
                moveTo(earR.x, earR.y - 4.dp.toPx())
                cubicTo(earR.x, earR.y - lift, earL.x, earL.y - lift, earL.x, earL.y - 4.dp.toPx())
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()), -time * 40.dp.toPx())
            drawPath(pathL, Color(0xFF6BBAF2).copy(alpha = 0.65f * on), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
            drawPath(pathR, Color(0xFFF28BA8).copy(alpha = 0.65f * on), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))

            val pulse = 0.5f + 0.5f * sin(time * 3.5f)
            drawCircle(Color(0xFF6BBAF2).copy(alpha = 0.85f * on), 5.dp.toPx() + 2.dp.toPx() * pulse, Offset(earL.x - 12.dp.toPx(), earL.y))
            drawCircle(Color(0xFFF28BA8).copy(alpha = 0.85f * on), 5.dp.toPx() + 2.dp.toPx() * pulse, Offset(earR.x + 12.dp.toPx(), earR.y))
        }
    }
}

@Composable
internal fun MelodicAtmosPicture(enabled: Boolean, supported: Boolean, t: Float) {
    val active = enabled && supported
    val on by animateFloatAsState(if (active) 1f else 0f, tween(450), label = "fxAtmosOn")

    MelodicFxStageCanvas(t = t) { time ->
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h * 0.74f)
        val rx = w * 0.36f
        val ry = h * 0.2f
        val dome = h * 0.56f
        val line = Color.White.copy(alpha = 0.12f + 0.22f * on)

        drawOval(line, Offset(c.x - rx, c.y - ry), Size(rx * 2, ry * 2), style = Stroke(1.dp.toPx()))
        val domePath = Path().apply {
            moveTo(c.x - rx, c.y)
            cubicTo(c.x - rx, c.y - dome * 1.3f, c.x + rx, c.y - dome * 1.3f, c.x + rx, c.y)
        }
        drawPath(
            domePath,
            line.copy(alpha = line.alpha * on),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))),
        )

        val bed = listOf(-30f, 30f, 0f, -110f, 110f, -150f, 150f)
        bed.forEach { az ->
            val a = Math.toRadians(az.toDouble() - 90)
            val p = Offset(c.x + (cos(a) * rx).toFloat(), c.y + (sin(a) * ry).toFloat())
            drawCircle(Color.White.copy(alpha = 0.25f + 0.45f * on), 2.5.dp.toPx(), p)
        }
        if (on > 0.01f) {
            listOf(-45f, 45f, -135f, 135f).forEach { az ->
                val a = Math.toRadians(az.toDouble() - 90)
                val p = Offset(
                    c.x + (cos(a) * rx * 0.62f).toFloat(),
                    c.y + (sin(a) * ry * 0.62f).toFloat() - dome * 0.72f,
                )
                drawCircle(Color.White.copy(alpha = 0.55f * on), 2.5.dp.toPx(), p)
            }
        }

        drawCircle(Color.White.copy(alpha = 0.9f), 9.dp.toPx(), Offset(c.x, c.y - 4.dp.toPx()), style = Stroke(1.5.dp.toPx()))

        val colors = listOf(Color(0xFF6BBAF2), Color(0xFFF28BA8), Color(0xFF8FD98B))
        colors.forEachIndexed { k, color ->
            val speed = 0.35f + k * 0.17f
            val phase = time * speed + k * 2.1f
            val height = (0.25f + 0.5f * (0.5f + 0.5f * sin(phase * 1.3f + k))) * dome * on
            val x = c.x + cos(phase) * rx * 0.82f * (0.35f + 0.65f * on)
            val depth = sin(phase)
            val y = c.y + depth * ry * 0.82f * on - height - 4.dp.toPx() * (1f - on)
            val scale = 1f + 0.35f * depth * on
            drawCircle(color.copy(alpha = 0.25f), 9.dp.toPx() * scale, Offset(x, y))
            drawCircle(color, 4.dp.toPx() * scale, Offset(x, y))
            if (on > 0.01f) {
                drawLine(color.copy(alpha = 0.35f * on), Offset(x, y), Offset(c.x, c.y - 4.dp.toPx()), 1.dp.toPx())
            }
        }
    }
}

private class VinylSpin {
    var angle = 0f
    var phase = 0f
}

@Composable
internal fun MelodicSpeedPicture(speed: Float, pitch: Float, dt: Float, t: Float) {
    val animSpeed by animateFloatAsState(speed, spring(dampingRatio = 0.9f, stiffness = 80f), label = "fxSpeed")
    val animPitch by animateFloatAsState(pitch, spring(dampingRatio = 0.9f, stiffness = 80f), label = "fxPitch")
    val spin = remember { VinylSpin() }
    spin.angle = (spin.angle + dt * 200f * animSpeed) % 360f
    spin.phase += dt * 2.4f * animSpeed

    MelodicFxStageCanvas(t = t) {
        val h = size.height
        val w = size.width
        val disc = h * 0.36f
        val c = Offset(disc + 18.dp.toPx(), h / 2f)

        drawCircle(Color(0xFF16161A), disc, c)
        for (g in 1..5) {
            drawCircle(Color.White.copy(alpha = 0.06f), disc * (0.45f + g * 0.1f), c, style = Stroke(1.dp.toPx()))
        }
        rotate(spin.angle, c) {
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent), c),
                startAngle = 0f,
                sweepAngle = 70f,
                useCenter = true,
                topLeft = Offset(c.x - disc, c.y - disc),
                size = Size(disc * 2, disc * 2),
            )
            drawCircle(Color.White.copy(alpha = 0.9f), disc * 0.3f, c)
            drawCircle(Color.Black, disc * 0.06f, Offset(c.x, c.y - disc * 0.16f))
        }
        drawCircle(Color.Black, disc * 0.05f, c)

        val left = c.x + disc + 22.dp.toPx()
        val right = w - 16.dp.toPx()
        val amp = h * 0.22f
        val cycles = 2.5f * animPitch
        val path = Path()
        var x = left
        while (x <= right) {
            val p = (x - left) / (right - left)
            val env = sin(p * PI.toFloat())
            val y = h / 2f + sin((p * cycles * 2f * PI.toFloat()) - spin.phase) * amp * env
            if (x == left) path.moveTo(x, y) else path.lineTo(x, y)
            x += 2.dp.toPx()
        }
        drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
internal fun MelodicVolumeCurvePicture(settings: VolumeCurveSettings, t: Float) {
    val exponent by animateFloatAsState(
        if (settings.enabled) settings.exponent else 1f,
        spring(dampingRatio = 0.85f, stiffness = 160f),
        label = "fxVolExp",
    )
    val limit by animateFloatAsState(
        if (settings.enabled) settings.limit else 1f,
        tween(300),
        label = "fxVolLimit",
    )

    MelodicFxStageCanvas(t = t) { time ->
        val w = size.width
        val h = size.height
        val plot = Rect(16.dp.toPx(), 14.dp.toPx(), w - 16.dp.toPx(), h - 14.dp.toPx())
        fun at(p: Float) = Offset(plot.left + p * plot.width, plot.bottom - limit * p.pow(exponent) * plot.height)

        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(plot.left, plot.bottom),
            end = Offset(plot.right, plot.top),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
        if (limit < 0.999f) {
            val y = plot.bottom - limit * plot.height
            drawLine(
                color = Color.White.copy(alpha = 0.3f),
                start = Offset(plot.left, y),
                end = Offset(plot.right, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())),
            )
        }

        val curve = Path()
        val fill = Path().apply { moveTo(plot.left, plot.bottom) }
        for (i in 0..60) {
            val p = at(i / 60f)
            if (i == 0) curve.moveTo(p.x, p.y) else curve.lineTo(p.x, p.y)
            fill.lineTo(p.x, p.y)
        }
        fill.lineTo(plot.right, plot.bottom)
        fill.close()

        drawPath(fill, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent), plot.top, plot.bottom))
        drawPath(curve, Color.White, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))

        for (i in 1..9) {
            val p = at(i / 10f)
            drawLine(Color.White.copy(alpha = 0.25f), Offset(p.x, plot.bottom), Offset(p.x, p.y), 1.dp.toPx())
        }

        val pulse = 0.5f + 0.5f * sin(time * 3f)
        val dot = at(0.65f)
        drawCircle(Color.White.copy(alpha = 0.18f + 0.15f * pulse), 10.dp.toPx(), dot)
        drawCircle(Color.White, 5.dp.toPx(), dot)
    }
}

private class RoomBounceWaves {
    val born = FloatArray(14) { -100f }
    val strength = FloatArray(14)
    var next = 0
    var nextEmit = 0f

    fun emit(t: Float, s: Float) {
        born[next] = t
        strength[next] = s
        next = (next + 1) % born.size
    }
}

@Composable
internal fun MelodicReverbPicture(settings: ReverbSettings, t: Float) {
    val room by animateFloatAsState(settings.roomSize, spring(dampingRatio = 0.8f, stiffness = 120f), label = "fxReverbRoom")
    val on by animateFloatAsState(if (settings.enabled) 1f else 0f, tween(350), label = "fxReverbOn")
    val waves = remember { RoomBounceWaves() }

    if (t >= waves.nextEmit) {
        waves.emit(t, 0.78f)
        waves.nextEmit = t + 1.15f
    }

    MelodicFxStageCanvas(t = t) { time ->
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val speakerX = w * 0.15f
        val backX = w * 0.05f
        val wallX = w * (0.52f + 0.4f * room)
        val speed = w * 0.42f

        val reflectivity = (0.35f + 0.55f * settings.roomSize) * (1f - 0.55f * settings.damping)
        val echoAlpha = on * (0.35f + 0.65f * settings.wet) * (0.4f + 0.6f * settings.mix)
        var flash = 0f
        val span = (wallX - backX).coerceAtLeast(1f)

        for (i in waves.born.indices) {
            val age = time - waves.born[i]
            if (age < 0f || age > 8f) continue
            val d = age * speed
            val first = wallX - speakerX
            if (d <= first || on < 0.01f) {
                val x = speakerX + d
                if (x > w + 20f) continue
                val a = waves.strength[i] * exp(-d / (w * 1.6f))
                drawReverbWave(x, cy, h, d, a * (if (d > first) 1f - on else 1f), rightward = true, softness = 0f)
                continue
            }
            val past = d - first
            val bounces = 1 + (past / span).toInt()
            val inLeg = past % span
            val rightward = bounces % 2 == 0
            val x = if (rightward) backX + inLeg else wallX - inLeg
            val a = waves.strength[i] * reflectivity.pow(bounces) * exp(-d / (w * 2.2f)) * echoAlpha
            if (a < 0.02f) continue
            if (inLeg < span * 0.08f && !rightward) flash = max(flash, a * (1f - inLeg / (span * 0.08f)))
            drawReverbWave(x, cy, h, d, a, rightward, softness = settings.damping)
        }

        val wallH = h * 0.62f
        drawRoundRect(
            color = Color.White.copy(alpha = (0.18f + 0.55f * on + 0.6f * flash).coerceAtMost(1f)),
            topLeft = Offset(wallX, cy - wallH / 2f),
            size = Size(5.dp.toPx(), wallH),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        drawReverbSpeaker(Offset(speakerX, cy))
    }
}

private fun DrawScope.drawReverbWave(
    x: Float,
    cy: Float,
    h: Float,
    travelled: Float,
    alpha: Float,
    rightward: Boolean,
    softness: Float,
) {
    if (alpha <= 0.005f) return
    val reach = min(h * 0.42f, 14.dp.toPx() + travelled * 0.18f)
    val bulge = reach * 0.42f * if (rightward) 1f else -1f
    val path = Path().apply {
        moveTo(x - bulge * 0.2f, cy - reach)
        quadraticTo(x + bulge, cy, x - bulge * 0.2f, cy + reach)
    }
    if (softness > 0.15f) {
        drawPath(
            path,
            Color.White.copy(alpha = alpha * 0.25f * softness),
            style = Stroke(7.dp.toPx() * softness, cap = StrokeCap.Round),
        )
    }
    drawPath(
        path,
        Color.White.copy(alpha = alpha.coerceAtMost(1f)),
        style = Stroke((2.2f - softness).dp.toPx(), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawReverbSpeaker(center: Offset) {
    val s = 9.dp.toPx()
    val body = Path().apply {
        moveTo(center.x - s * 1.1f, center.y - s * 0.45f)
        lineTo(center.x - s * 0.4f, center.y - s * 0.45f)
        lineTo(center.x + s * 0.5f, center.y - s * 1.1f)
        lineTo(center.x + s * 0.5f, center.y + s * 1.1f)
        lineTo(center.x - s * 0.4f, center.y + s * 0.45f)
        lineTo(center.x - s * 1.1f, center.y + s * 0.45f)
        close()
    }
    drawPath(body, Color.White.copy(alpha = 0.92f), style = Stroke(1.6.dp.toPx()))
}

private class OrbitAngleState {
    var angle = 0f
}

@Composable
internal fun MelodicEightDPicture(settings: EightDAudioSettings, dt: Float, t: Float) {
    val orbit = remember { OrbitAngleState() }
    if (settings.enabled) {
        orbit.angle = (orbit.angle + dt * 360f * settings.rotationSpeedHz) % 360f
    } else {
        orbit.angle = 0f
    }

    MelodicFxStageCanvas(t = t) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width * 0.34f, size.height * 0.43f)
        val line = FxStageBorder

        repeat(3) { index ->
            drawCircle(
                color = line,
                radius = radius * (index + 1) / 3f,
                center = center,
                style = Stroke(1.dp.toPx()),
            )
        }
        drawLine(line, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.dp.toPx())
        drawLine(line, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1.dp.toPx())

        val radians = (orbit.angle - 90f) * PI.toFloat() / 180f
        val orbitRadius = radius * (0.25f + settings.depth * 0.75f)
        val source = Offset(
            center.x + cos(radians) * orbitRadius,
            center.y + sin(radians) * orbitRadius,
        )
        drawLine(
            color = Color.White.copy(alpha = if (settings.enabled) 0.35f else 0.12f),
            start = center,
            end = source,
            strokeWidth = 1.dp.toPx(),
        )
        if (settings.enabled) {
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = 10.dp.toPx(),
                center = source,
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = if (settings.enabled) 1f else 0.35f),
            radius = 5.dp.toPx(),
            center = source,
        )

        val headsetRadius = radius * 0.22f
        drawArc(
            color = Color.White,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x - headsetRadius, center.y - headsetRadius),
            size = Size(headsetRadius * 2f, headsetRadius * 2f),
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(center.x - headsetRadius, center.y - 2.dp.toPx()),
            size = Size(4.5.dp.toPx(), 12.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(center.x + headsetRadius - 4.5.dp.toPx(), center.y - 2.dp.toPx()),
            size = Size(4.5.dp.toPx(), 12.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
}
