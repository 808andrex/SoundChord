/*
 * The selection pill's motion — the travel spring, the held lift, the
 * acceleration squash and the glass-to-flat hand-off, with their constants —
 * is ported from liquid_glass_easy's LiquidGlassAnimatedNavBar and
 * LiquidGlassLensMotion (pub.dev/packages/liquid_glass_easy, 4.3.4).
 * Copyright (c) 2025 Ahmed Gamil, MIT License.
 *
 * The rendering is BitChord's own, on the vendored backdrop library: the lens
 * refracts the tab bar's exported glass and its recorded tab row rather than a
 * screen capture.
 */
package com.music.bitchord.ui.components.floatingtabbar

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.shadow.InnerShadow
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.components.glassContentColor
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** How much taller than the bar the pill stands while it is lifted (Zenith calibrated). */
internal val PILL_GROW_HEIGHT = 17.dp

/**
 * Zenith's liquid droplet / jelly physics for the active-tab glass selection pill.
 *
 * Pure Compose [Animatable] springs:
 * - Position travels continuously with an elastic spring (`dampingRatio = 0.86f, stiffness = 560f`)
 *   so tapping any tab glides visibly across the bar instead of snapping.
 * - Width & height lift on under-damped springs (`0.6f / 250f` across, `0.7f / 250f` down)
 *   producing an organic jelly swell on takeoff and bouncy settle on landing.
 * - Velocity-driven horizontal stretch + vertical counter-squash deforms the droplet smoothly
 *   in transit, plus rubber-band stretch (`overAnim`) when dragged past the ends.
 * - Seamless crossfade (`blurMix` / `flatVisible`) between the lifted lens and resting pill.
 */
@Stable
internal class GlassPillMotion(
    private val scope: CoroutineScope,
    initialIndex: Int,
) {
    private val valueSpec = spring<Float>(dampingRatio = 0.86f, stiffness = 560f, visibilityThreshold = 0.001f)
    private val pressSpec = spring<Float>(dampingRatio = 1f, stiffness = 900f, visibilityThreshold = 0.001f)
    private val liftXSpec = spring<Float>(dampingRatio = 0.6f, stiffness = 250f, visibilityThreshold = 0.001f)
    private val liftYSpec = spring<Float>(dampingRatio = 0.7f, stiffness = 250f, visibilityThreshold = 0.001f)
    private val stretchSpec = spring<Float>(dampingRatio = 0.5f, stiffness = 300f, visibilityThreshold = 0.05f)
    private val overSpec = spring<Float>(dampingRatio = 0.45f, stiffness = 320f, visibilityThreshold = 0.001f)

    private val valueAnim = Animatable(initialIndex.toFloat(), 0.001f)
    private val pressAnim = Animatable(0f, 0.001f)
    private val liftXAnim = Animatable(0f, 0.001f)
    private val liftYAnim = Animatable(0f, 0.001f)
    private val stretchAnim = Animatable(0f, 0.05f)
    private val overAnim = Animatable(0f, 0.001f)

    private var held = false
    private var liftJob: Job? = null
    private var dropJob: Job? = null
    private var settleJob: Job? = null
    private var lastDragPos = 0f
    private var lastDragNs = 0L

    /** Where the pill is drawn, in tab steps. */
    val position: Float get() = valueAnim.value

    /** The width lift, `0` at rest and `1` at the raised size; overshoots both. */
    val liftX: Float get() = liftXAnim.value

    /** The height lift; see [liftX]. */
    val liftY: Float get() = liftYAnim.value

    /** Rubber-band pull past either end of the bar, in tab steps. */
    val over: Float get() = overAnim.value

    /** Pull past the ends while a finger drags beyond the first/last tab. */
    fun pullOver(value: Float) {
        if (reduceMotion) return
        scope.launch { overAnim.snapTo(value) }
    }

    private fun releaseOver() {
        scope.launch { overAnim.animateTo(0f, overSpec) }
    }

    /** How much of the glass is on, `0`..`1`: quick with the press, gone only as the pill shrinks back. */
    val material: Float
        get() = maxOf(pressAnim.value, (liftXAnim.value + liftYAnim.value) / 2f).coerceIn(0f, 1f)

    /** How much of the pill still reads as lifted glass. */
    val glassPresence: Float get() = material

    /** How much of the resting pill shows through (`1` at rest, `0` when fully lifted). */
    val blurMix: Float get() = 1f - material

    /** Current speed stretch: width scales by `1 + this`, height by `1 - this / 3`. */
    val deviation: Float get() = stretch()

    /** True when nothing is left but the resting pill at rest size. */
    var isFlat by mutableStateOf(true)
        private set

    /** Discrete: false only while the lifted lens is fully up and the resting pill underneath isn't needed. */
    var flatVisible by mutableStateOf(true)
        private set

    /** The tab the pill is headed for. */
    var index: Int = initialIndex
        private set

    /** A finger is holding the pill up: a press or a drag that has not been released yet. */
    val isHeld: Boolean get() = held

    /** One tab step in dp. */
    var stepDp: Float = 0f

    /** "Reduce animation": every move lands at once, with no lift. */
    var reduceMotion: Boolean = false

    /** A tab was chosen: travel there, lifted. Re-choosing the current tab is a no-op. */
    fun animateTo(next: Int) {
        if (next == index && !held) {
            val settling = settleJob?.isActive == true || dropJob?.isActive == true
            val atRest = abs(valueAnim.value - next) < 0.001f && isFlat
            if (settling || atRest) return
        }
        if (reduceMotion) {
            snapTo(next)
            return
        }
        index = next
        held = false
        settleTo(next.toFloat(), null)
    }

    /** Place the pill on [target] at rest, with no travel and no lift. */
    fun snapTo(target: Int) {
        index = target
        held = false
        settleJob?.cancel()
        liftJob?.cancel()
        dropJob?.cancel()
        scope.launch {
            valueAnim.snapTo(target.toFloat())
            pressAnim.snapTo(0f)
            liftXAnim.snapTo(0f)
            liftYAnim.snapTo(0f)
            stretchAnim.snapTo(0f)
            overAnim.snapTo(0f)
            flatVisible = true
            isFlat = true
        }
    }

    /** Returning from the standalone Search tab: glide smoothly in from [from]. */
    fun enterFrom(from: Double, next: Int) {
        if (reduceMotion) {
            snapTo(next)
            return
        }
        index = next
        held = false
        settleTo(next.toFloat(), from.toFloat())
    }

    /** A finger has picked the pill up where it stands. */
    fun startDrag() {
        held = true
        settleJob?.cancel()
        scope.launch { valueAnim.stop() }
        lastDragPos = valueAnim.value
        lastDragNs = 0L
        if (!reduceMotion) raise()
    }

    /** The finger is over [position] tab steps. */
    fun dragTo(position: Float) {
        if (!held) return
        val now = System.nanoTime()
        if (lastDragNs != 0L) {
            val dt = (now - lastDragNs) / 1e9f
            if (dt > 0f) {
                val raw = (position - lastDragPos) / dt
                val smoothed = stretchAnim.value + (raw - stretchAnim.value) * 0.35f
                scope.launch { stretchAnim.snapTo(smoothed) }
            }
        }
        lastDragPos = position
        lastDragNs = now
        scope.launch { valueAnim.snapTo(position) }
    }

    /** The finger let go and the pill is to settle on [next]; it comes down as it lands. */
    fun release(next: Int) {
        if (!held) return
        held = false
        index = next
        releaseOver()
        if (reduceMotion) {
            snapTo(next)
            return
        }
        settleTo(next.toFloat(), null)
    }

    private fun settleTo(target: Float, from: Float?) {
        settleJob?.cancel()
        settleJob = scope.launch {
            raise()
            if (from != null) valueAnim.snapTo(from)
            var landed = false
            valueAnim.animateTo(target, valueSpec) {
                if (!landed && abs(value - target) < LAND_STEPS) {
                    landed = true
                    lower()
                }
            }
            if (!landed) lower()
        }
    }

    private fun raise() {
        dropJob?.cancel()
        liftJob?.cancel()
        isFlat = false
        liftJob = scope.launch {
            launch {
                pressAnim.animateTo(1f, pressSpec)
                flatVisible = false
            }
            launch { liftXAnim.animateTo(1f, liftXSpec) }
            launch { liftYAnim.animateTo(1f, liftYSpec) }
        }
    }

    private fun lower() {
        liftJob?.cancel()
        dropJob?.cancel()
        flatVisible = true
        dropJob = scope.launch {
            val a = launch { pressAnim.animateTo(0f, pressSpec) }
            val b = launch { liftXAnim.animateTo(0f, liftXSpec) }
            val c = launch { liftYAnim.animateTo(0f, liftYSpec) }
            val d = launch { stretchAnim.animateTo(0f, stretchSpec) }
            a.join()
            b.join()
            c.join()
            d.join()
            if (!held) isFlat = true
        }
    }

    /** Velocity-driven droplet stretch from either the travel spring or finger drag. */
    private fun stretch(): Float {
        if (valueAnim.value.isNaN()) return 0f
        val speed = abs(valueAnim.velocity) + abs(stretchAnim.value)
        return (speed * STRETCH_PER_STEP_PER_S).coerceAtMost(MAX_STRETCH)
    }

    /**
     * [liveSize] clamped to [rest] for [FlatSelectionPill] inside the bar,
     * keeping symmetric vertical margins so the resting pill never clips or flattens at edges.
     */
    fun flatSize(rest: Size, lifted: Size): Size {
        val s = liveSize(rest, lifted)
        return Size(
            s.width.coerceAtMost(rest.width),
            s.height.coerceAtMost(rest.height),
        )
    }

    /** The size the pill is drawn at this frame, between [rest] and [lifted]. */
    fun liveSize(rest: Size, lifted: Size): Size {
        val w = rest.width + (lifted.width - rest.width) * liftX
        val h = rest.height + (lifted.height - rest.height) * liftY
        val s = stretch()
        val o = abs(overAnim.value)
        return Size(
            w * (1f + s) + rest.width * OVER_WIDEN * o,
            h * (1f - s / 3f) * (1f - OVER_SQUASH * o),
        )
    }

    private companion object {
        const val STRETCH_PER_STEP_PER_S = 0.014f
        const val MAX_STRETCH = 0.14f
        const val LAND_STEPS = 0.06f
        const val OVER_WIDEN = 0.55f
        const val OVER_SQUASH = 0.12f
    }
}

/**
 * Places a pill-sized child centred on [center] at [size], inside a parent it
 * matches the size of — so the pill can move and grow past that parent's
 * edges without ever changing its measured size. Both read on layout, not
 * composition, so a frame of motion is a relayout and nothing more.
 */
internal fun Modifier.pillPlacement(center: () -> Offset, size: () -> Size): Modifier =
    layout { measurable, constraints ->
        val s = size()
        val w = s.width.roundToInt().coerceAtLeast(1)
        val h = s.height.roundToInt().coerceAtLeast(1)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(constraints.minWidth, constraints.minHeight) {
            val c = center()
            placeable.place((c.x - w / 2f).roundToInt(), (c.y - h / 2f).roundToInt())
        }
    }

/**
 * The resting active-tab oval pill, styled after Zenith's illuminated crystal indicator:
 * subtle lens curvature at rest, illuminated ambient specular rim, sculpted inner depth,
 * and translucent accent-tinted smoked fill (falls back cleanly to a flat fill under
 * reduceDynamicBlur / glassPerformance / non-LIQUID_GLASS).
 */
@Composable
internal fun FlatSelectionPill(
    color: Color,
    modifier: Modifier,
    barGlass: LayerBackdrop? = null,
) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    if (!visualConfig.isLiquidGlass || !visualConfig.glassChromeEnabled || reduceDynamicBlur || glassPerformance || !isGlassSupported()) {
        Box(modifier.background(color, shape))
        return
    }
    val page = LocalAppBackdrop.current
    val darkGlass = glassContentColor() == Color.White
    val density = LocalDensity.current
    val blurPx = with(density) {
        (INDICATOR_BLUR * if (darkGlass) 0.43f else 1.0f).toPx()
    } * PILL_BACKDROP_SCALE
    val lensHeightPx = with(density) {
        PILL_LENS_HEIGHT.toPx() * if (darkGlass) 0.66f else 1.40f
    } * PILL_BACKDROP_SCALE
    val lensAmountPx = with(density) {
        PILL_LENS_AMOUNT.toPx() * if (darkGlass) 1.13f else 1.60f
    } * PILL_BACKDROP_SCALE
    val backdrop = remember(page, barGlass) { PageAndBarBackdrop(page, barGlass) }
    val shapeLambda = remember(shape) { { shape } }
    val effectsBlock = remember<com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit>(
        darkGlass,
        blurPx,
        lensHeightPx,
        lensAmountPx,
    ) {
        {
            colorControls(
                brightness = INDICATOR_BRIGHTNESS * if (darkGlass) 1.57f else 1.0f,
                saturation = INDICATOR_SATURATION * if (darkGlass) 0.63f else 2.16f,
            )
            blur(blurPx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = false,
                )
            }
        }
    }
    val highlightSpec = remember(darkGlass) {
        Highlight.Ambient.copy(
            width = 1.dp,
            alpha = if (darkGlass) REST_RIM_ALPHA_DARK else REST_RIM_ALPHA_LIGHT,
        )
    }
    val highlightBlock = remember(highlightSpec) { { highlightSpec } }
    val innerShadowSpec = remember(darkGlass) {
        InnerShadow(
            radius = REST_INNER_RADIUS,
            offset = DpOffset(0.dp, 0.dp),
            alpha = if (darkGlass) REST_INNER_ALPHA_DARK else REST_INNER_ALPHA_LIGHT,
        )
    }
    val innerShadowBlock = remember(innerShadowSpec) { { innerShadowSpec } }
    val surfaceBlock = remember<DrawScope.() -> Unit>(color) {
        { drawRect(color = color, size = size) }
    }
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = shapeLambda,
            effects = effectsBlock,
            highlight = highlightBlock,
            shadow = null,
            innerShadow = innerShadowBlock,
            onDrawSurface = surfaceBlock,
            backdropScale = PILL_BACKDROP_SCALE,
        ),
    )
}

/** What the resting indicator samples: the page, then the bar's own exported glass over it. */
private class PageAndBarBackdrop(
    private val page: Backdrop,
    private val bar: Backdrop?,
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock) }
        bar?.let { with(it) { drawBackdrop(density, coordinates, layerBlock) } }
    }
}

/**
 * The lifted pill: a lens over the tab bar that refracts the bar's own glass
 * and its tab row, drawn above both and free to stand past the bar's edges.
 *
 * Keeps BitChord's exact [GlassPillMotion] physics untouched while applying Zenith's
 * calibrated lens strength, subtle chromatic edge sheen, illuminated ambient rim,
 * and sculpted inner depth.
 */
@Composable
internal fun GlassSelectionPill(
    motion: GlassPillMotion,
    fillColor: Color,
    barGlass: LayerBackdrop,
    tabRow: LayerBackdrop,
    modifier: Modifier,
) {
    val page = LocalAppBackdrop.current
    val shape = remember { RoundedCornerShape(percent = 50) }
    val darkGlass = glassContentColor() == Color.White
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val backdrop = remember(page, barGlass, tabRow, fillColor, glassPerformance) {
        SelectionPillBackdrop(page, barGlass, tabRow) {
            if (glassPerformance) fillColor
            else fillColor.copy(alpha = fillColor.alpha * (1f - motion.material))
        }
    }
    val restRim = if (darkGlass) REST_RIM_ALPHA_DARK else REST_RIM_ALPHA_LIGHT
    val restInner = if (darkGlass) REST_INNER_ALPHA_DARK else REST_INNER_ALPHA_LIGHT
    val shapeLambda = remember(shape) { { shape } }
    val effectsBlock = remember<com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit>(
        glassPerformance,
        darkGlass,
        motion,
    ) {
        {
            if (!glassPerformance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val restHeight = PILL_LENS_HEIGHT.toPx() * (if (darkGlass) 0.66f else 1.40f) * PILL_BACKDROP_SCALE
                val restAmount = PILL_LENS_AMOUNT.toPx() * (if (darkGlass) 1.13f else 1.60f) * PILL_BACKDROP_SCALE
                val liftHeight = PILL_LENS_HEIGHT.toPx() * 0.48f * PILL_BACKDROP_SCALE
                val liftAmount = PILL_LENS_AMOUNT.toPx() * 0.93f * PILL_BACKDROP_SCALE
                lens(
                    refractionHeight = restHeight + (liftHeight - restHeight) * motion.glassPresence,
                    refractionAmount = restAmount + (liftAmount - restAmount) * motion.material,
                    depthEffect = true,
                    chromaticAberration = true,
                    chromaticStrength = PILL_CHROMATIC_STRENGTH * motion.material,
                )
            }
        }
    }
    val highlightBlock = remember<() -> Highlight?>(motion, restRim) {
        {
            val live = motion.material * rimOf(motion.glassPresence)
            Highlight.Ambient.copy(
                width = 1.dp,
                alpha = restBlend(restRim, live),
            )
        }
    }
    val shadowBlock = remember<() -> Shadow?>(motion) {
        {
            val alpha = motion.material * rimOf(motion.glassPresence)
            if (alpha > 0f) PILL_SHADOW.copy(alpha = alpha) else null
        }
    }
    val innerShadowBlock = remember<() -> InnerShadow?>(motion, restInner) {
        {
            val live = motion.material * rimOf(motion.glassPresence)
            InnerShadow(
                radius = REST_INNER_RADIUS + (LIFT_INNER_RADIUS - REST_INNER_RADIUS) * live,
                offset = DpOffset(0.dp, 0.dp),
                alpha = restBlend(restInner, live),
            )
        }
    }
    Box(
        modifier
            .graphicsLayer { alpha = (1f - motion.blurMix).coerceIn(0f, 1f) }
            .drawBackdrop(
                backdrop = backdrop,
                shape = shapeLambda,
                effects = effectsBlock,
                highlight = highlightBlock,
                shadow = shadowBlock,
                innerShadow = innerShadowBlock,
                backdropScale = PILL_BACKDROP_SCALE,
            ),
    )
}

/** The rim and its shadow are gone by the time the hand-off is 55% through. */
private fun rimOf(presence: Float): Float = ((presence - 0.45f) / 0.55f).coerceIn(0f, 1f)

/** Blends from [rest] at `live = 0` up to `1f` at `live = 1`. */
private fun restBlend(rest: Float, live: Float): Float = (rest + (1f - rest) * live).coerceIn(0f, 1f)

private val INDICATOR_BLUR = 10.dp
private const val PILL_BACKDROP_SCALE = 0.33f
private const val INDICATOR_SATURATION = 2.4f
private const val INDICATOR_BRIGHTNESS = 0.05f
private const val REST_RIM_ALPHA_DARK = 0.48f
private const val REST_RIM_ALPHA_LIGHT = 0.62f
private val REST_INNER_RADIUS = 5.dp
private val LIFT_INNER_RADIUS = 10.dp
private const val REST_INNER_ALPHA_DARK = 0.85f
private const val REST_INNER_ALPHA_LIGHT = 0.55f

private val PILL_LENS_HEIGHT = 16.dp
private val PILL_LENS_AMOUNT = 32.dp
private const val PILL_CHROMATIC_STRENGTH = 0.20f

private val PILL_SHADOW = Shadow(
    radius = 12.dp,
    offset = DpOffset(0.dp, 2.dp),
    color = Color.Black.copy(alpha = 0.3f),
)

/**
 * What the pill refracts, bottom to top: the page, the bar's glass, the
 * selection fill, and the tab row. The fill sits under the tabs here for the
 * same reason the flat pill does — over them it would grey the glyphs.
 */
private class SelectionPillBackdrop(
    private val page: Backdrop,
    private val bar: Backdrop,
    private val tabs: Backdrop,
    private val fill: () -> Color,
) : Backdrop {

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock) }
        with(bar) { drawBackdrop(density, coordinates, layerBlock) }
        val color = fill()
        if (color.alpha > 0f) {
            // Past every edge: the recorded area includes the lens's padding.
            drawRect(
                color = color,
                topLeft = Offset(-size.width, -size.height),
                size = Size(size.width * 3, size.height * 3),
            )
        }
        with(tabs) { drawBackdrop(density, coordinates, layerBlock) }
    }
}
