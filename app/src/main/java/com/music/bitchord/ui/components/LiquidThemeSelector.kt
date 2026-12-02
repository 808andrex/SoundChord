package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.components.backdrop.backdrops.emptyBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.shadow.InnerShadow
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zenith's optical Liquid Glass System / Light / Dark theme selector.
 *
 * Strictly active only under [AppVisualTheme.LIQUID_GLASS]: records the track and
 * minimalist monitor/sun/moon glyphs into a local [LayerBackdrop] (avoiding feedback
 * loops inside Settings) and slides an optical lens pill with velocity stretch,
 * spring overshoot, rubber-band edge pull, and chromatic aberration while dragging.
 */
@Composable
fun LiquidThemeSelector(
    selectedTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = remember { ThemeMode.entries.toList() }
    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp)
    LiquidSegmentedControl(
        count = modes.size,
        selection = modes.indexOf(selectedTheme),
        onSelect = { onThemeSelected(modes[it]) },
        modifier = modifier,
    ) { index, color ->
        ThemeSegmentContent(modes[index], color, labelStyle)
    }
}

/**
 * Generic optical Liquid Glass segmented control: translucent track + draggable
 * refracting lens pill. Used by [LiquidThemeSelector] and [GlassSegmentedControl]
 * exclusively when [AppVisualTheme.LIQUID_GLASS] is active.
 */
@Composable
fun LiquidSegmentedControl(
    count: Int,
    selection: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
    draggable: Boolean = true,
    dragOnlyFromPill: Boolean = false,
    edgeScroll: ScrollState? = null,
    viewportPx: Float = 0f,
    drawRim: Boolean = true,
    content: @Composable (index: Int, color: Color) -> Unit,
) {
    if (count <= 0) return
    val modes = remember(count) { List(count) { it } }
    val selectedIndex = selection.coerceIn(0, (count - 1).coerceAtLeast(0))
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelected by rememberUpdatedState(onSelect)
    val currentDisabled by rememberUpdatedState(disabled)

    val visualConfig = LocalSoundChordVisualConfig.current
    val clarity = visualConfig.glassClarity
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val glassOn = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS &&
        isGlassSupported() &&
        !reduceDynamicBlur &&
        LocalLiquidGlassEnabled.current

    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val labelColor = glassContentColor()
    val dimColor = labelColor.copy(alpha = 0.55f)
    val disabledColor = labelColor.copy(alpha = 0.28f)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val shape = remember { RoundedCornerShape(percent = 50) }
    val trackBackdrop = rememberLayerBackdrop()

    val position = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, reduceAnimation) {
        val target = selectedIndex.toFloat()
        if (reduceAnimation) {
            position.snapTo(target)
        } else {
            position.animateTo(
                target,
                spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }

    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(selectedIndex) { dragIndex = -1 }

    val sources = remember(count) { List(modes.size) { MutableInteractionSource() } }
    val pressedStates = sources.map { it.collectIsPressedAsState() }
    val anyPressed = pressedStates.any { it.value }
    val pressProgress = animateFloatAsState(
        targetValue = if ((anyPressed || isDragging) && !reduceAnimation) 1f else 0f,
        animationSpec = if (reduceAnimation) snap() else spring(0.7f, 500f),
        label = "themePillPress",
    )
    val energy = {
        max(pressProgress.value, (abs(position.velocity) / 6f).coerceIn(0f, 1f))
    }

    val trackBrush = Brush.verticalGradient(
        listOf(
            TRACK_FILL.copy(alpha = if (light) 0.20f else 0.34f),
            TRACK_FILL.copy(alpha = if (light) 0.09f else 0.18f),
        ),
    )
    val pillTint = Color.White
    val pillRestAlpha = if (light) 0.72f else 0.18f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(SELECTOR_HEIGHT),
    ) {
        val slot = (maxWidth - SELECTOR_INSET * 2) / modes.size
        val slotPx = with(density) { slot.toPx() }

        // 1) Track + labels recorded into the local backdrop so the glass pill refracts them.
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .then(
                    if (glassOn) {
                        Modifier.drawWithContent {
                            val r = liquidPillRect(
                                size = size,
                                slotPx = slotPx,
                                insetPx = SELECTOR_INSET.toPx(),
                                position = position.value,
                                velocity = position.velocity,
                                press = pressProgress.value,
                                isLtr = isLtr,
                            )
                            val hole = Path().apply {
                                addRoundRect(RoundRect(r, CornerRadius(r.height / 2f)))
                            }
                            clipPath(hole, ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(if (glassOn) Modifier.layerBackdrop(trackBackdrop) else Modifier)
                .background(trackBrush)
                .then(
                    if (glassOn) {
                        Modifier.drawBehind {
                            val r = liquidPillRect(
                                size = size,
                                slotPx = slotPx,
                                insetPx = SELECTOR_INSET.toPx(),
                                position = position.value,
                                velocity = position.velocity,
                                press = pressProgress.value,
                                isLtr = isLtr,
                            )
                            val e = energy()
                            drawRoundRect(
                                color = pillTint.copy(alpha = pillRestAlpha * (1f - 0.85f * e)),
                                topLeft = r.topLeft,
                                size = r.size,
                                cornerRadius = CornerRadius(r.height / 2f),
                            )
                        }
                    } else {
                        Modifier.drawBehind {
                            val r = liquidPillRect(
                                size = size,
                                slotPx = slotPx,
                                insetPx = SELECTOR_INSET.toPx(),
                                position = position.value,
                                velocity = position.velocity,
                                press = pressProgress.value,
                                isLtr = isLtr,
                            )
                            drawRoundRect(
                                color = if (light) Color.White else FALLBACK_DARK_PILL,
                                topLeft = r.topLeft,
                                size = r.size,
                                cornerRadius = CornerRadius(r.height / 2f),
                            )
                        }
                    },
                )
                .padding(SELECTOR_INSET),
        ) {
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                modes.forEachIndexed { index, _ ->
                    val near = (1f - abs(position.value - index)).coerceIn(0f, 1f)
                    val trackColor = if (index in disabled) {
                        disabledColor
                    } else {
                        androidx.compose.ui.graphics.lerp(dimColor, labelColor, near)
                    }
                    SegmentBox(Modifier.weight(1f)) {
                        content(index, trackColor)
                    }
                }
            }
        }

        // 2) Floating refracting lens pill.
        val pillBase = Modifier
            .align(Alignment.CenterStart)
            .padding(start = SELECTOR_INSET)
            .graphicsLayer {
                translationX = (if (isLtr) 1f else -1f) * position.value * slotPx
            }
        val pill = if (glassOn) {
            pillBase.drawBackdrop(
                backdrop = trackBackdrop,
                shape = { shape },
                effects = {
                    val e = energy()
                    val g = max(e, REST_GLASS)
                    colorControls(saturation = 1f + 0.35f * g)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && e > 0.02f) {
                        lens(
                            refractionHeight = 12.dp.toPx() * e,
                            refractionAmount = 14.dp.toPx() * e * clarity.lensScale,
                            depthEffect = true,
                            chromaticAberration = e > 0.5f && !reduceAnimation,
                            chromaticStrength = clarity.chromaticStrength,
                        )
                    }
                },
                highlight = { Highlight.Ambient.copy(alpha = 0.55f + 0.45f * energy()) },
                shadow = {
                    Shadow(
                        radius = 8.dp,
                        offset = DpOffset(0.dp, 2.dp),
                        color = Color.Black.copy(alpha = if (light) 0.12f else 0.30f),
                    )
                },
                innerShadow = {
                    InnerShadow(
                        radius = 4.dp,
                        offset = DpOffset(0.dp, 1.dp),
                        color = Color.Black.copy(alpha = if (light) 0.10f else 0.25f),
                        alpha = 0.6f,
                    )
                },
                layerBlock = {
                    val stretch = (abs(position.velocity) / 8f).coerceIn(0f, 1f)
                    val pop = 1f + 0.05f * pressProgress.value
                    scaleX = pop * (1f + 0.16f * stretch)
                    scaleY = pop * (1f - 0.07f * stretch)
                },
                onDrawSurface = {
                    val e = energy()
                    val w = 1.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.45f * e),
                        topLeft = Offset(w / 2f, w / 2f),
                        size = Size(size.width - w, size.height - w),
                        cornerRadius = CornerRadius(size.height / 2f),
                        style = Stroke(w),
                    )
                },
            )
        } else {
            pillBase
        }

        // 3) Outer glass rim drawn under the pill so a dragged pill floats above it.
        if (drawRim) SegmentedRim(Modifier.matchParentSize(), shape, light, glassOn)

        Box(pill.size(slot, SELECTOR_HEIGHT - SELECTOR_INSET * 2))

        // 4) Interactive gesture and semantics overlay.
        Row(
            Modifier
                .matchParentSize()
                .pointerInput(slotPx, isLtr, reduceAnimation, enabled, draggable, dragOnlyFromPill, edgeScroll, viewportPx) {
                    if (!enabled || !draggable) return@pointerInput
                    val dir = if (isLtr) 1f else -1f
                    val maxIndex = (modes.size - 1).toFloat()
                    val tracker = VelocityTracker()
                    var origin = 0f
                    var travelled = 0f
                    var lastIndex = 0
                    var fingerView = 0f
                    var autoJob: Job? = null
                    val maxSpeedPx = 520.dp.toPx()

                    fun applyTarget() {
                        val target = rubberBand(origin + travelled, maxIndex)
                        val idx = target.roundToInt().coerceIn(0, modes.lastIndex)
                        if (idx != lastIndex) {
                            lastIndex = idx
                            dragIndex = idx
                            if (idx !in currentDisabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        scope.launch {
                            if (reduceAnimation) {
                                position.snapTo(target)
                            } else {
                                position.animateTo(
                                    target,
                                    spring(
                                        dampingRatio = 0.9f,
                                        stiffness = 1000f,
                                        visibilityThreshold = 0.001f,
                                    ),
                                )
                            }
                        }
                    }

                    fun edgePush(): Float {
                        if (edgeScroll == null || !isLtr || viewportPx <= 0f) return 0f
                        val edge = minOf(slotPx * 0.9f, viewportPx * 0.25f)
                        if (edge <= 0f) return 0f
                        return when {
                            fingerView < edge -> -((edge - fingerView) / edge).coerceIn(0f, 1f)
                            fingerView > viewportPx - edge ->
                                ((fingerView - (viewportPx - edge)) / edge).coerceIn(0f, 1f)
                            else -> 0f
                        }
                    }

                    fun stopAuto() {
                        autoJob?.cancel()
                        autoJob = null
                    }

                    fun startAuto() {
                        val sc = edgeScroll ?: return
                        if (autoJob?.isActive == true) return
                        autoJob = scope.launch {
                            var last = withFrameNanos { it }
                            while (isActive) {
                                val now = withFrameNanos { it }
                                val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
                                last = now
                                val push = edgePush()
                                if (push == 0f) break
                                val consumed = sc.scrollBy(push * maxSpeedPx * dt)
                                if (consumed == 0f) break
                                travelled += consumed / slotPx
                                applyTarget()
                            }
                            autoJob = null
                        }
                    }

                    fun settleTo(idx: Int) {
                        scope.launch {
                            if (reduceAnimation) {
                                position.snapTo(idx.toFloat())
                            } else {
                                position.animateTo(
                                    idx.toFloat(),
                                    spring(
                                        dampingRatio = 0.62f,
                                        stiffness = Spring.StiffnessMediumLow,
                                        visibilityThreshold = 0.001f,
                                    ),
                                )
                            }
                        }
                    }

                    detectPillDragGestures(
                        startAllowed = { p ->
                            if (!dragOnlyFromPill) {
                                true
                            } else {
                                val centre = (position.value + 0.5f) * slotPx
                                val centreX = if (isLtr) {
                                    SELECTOR_INSET.toPx() + centre
                                } else {
                                    size.width - SELECTOR_INSET.toPx() - centre
                                }
                                abs(p.x - centreX) <= slotPx / 2f
                            }
                        },
                        onDragStart = {
                            tracker.resetTracking()
                            stopAuto()
                            fingerView = it.x - (edgeScroll?.value ?: 0)
                            origin = position.value
                            travelled = 0f
                            lastIndex = position.value.roundToInt().coerceIn(0, modes.lastIndex)
                            dragIndex = lastIndex
                            isDragging = true
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            travelled += dragAmount * dir / slotPx
                            fingerView = change.position.x - (edgeScroll?.value ?: 0)
                            applyTarget()
                            if (edgePush() != 0f) startAuto()
                        },
                        onDragEnd = {
                            stopAuto()
                            val v = tracker.calculateVelocity().x * dir / slotPx
                            val rawIdx = (position.value + v * 0.12f)
                                .roundToInt()
                                .coerceIn(0, modes.lastIndex)
                            val idx = if (rawIdx in currentDisabled) currentSelected else rawIdx
                            isDragging = false
                            if (idx != currentSelected) {
                                dragIndex = idx
                                currentOnSelected(modes[idx])
                            } else {
                                dragIndex = -1
                            }
                            settleTo(idx)
                        },
                        onDragCancel = {
                            stopAuto()
                            isDragging = false
                            dragIndex = -1
                            settleTo(currentSelected.coerceIn(0, modes.lastIndex))
                        },
                    )
                }
                .padding(SELECTOR_INSET)
                .graphicsLayer {
                    alpha = 0f
                },
        ) {
            modes.forEachIndexed { index, mode ->
                val selected = index == (if (dragIndex >= 0) dragIndex else selectedIndex)
                val itemEnabled = enabled && index !in disabled
                val color by animateColorAsState(
                    targetValue = if (selected) labelColor else labelColor.copy(alpha = 0f),
                    animationSpec = if (reduceAnimation) snap() else tween(180),
                    label = "themeLabelColor",
                )
                val pressed by pressedStates[index]
                val labelScale = animateFloatAsState(
                    targetValue = if (pressed && !reduceAnimation) 0.94f else 1f,
                    animationSpec = if (reduceAnimation) snap() else spring(0.75f, 700f),
                    label = "themeLabelScale",
                )
                SegmentBox(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .selectable(
                            selected = selected,
                            enabled = itemEnabled,
                            interactionSource = sources[index],
                            indication = null,
                            role = Role.RadioButton,
                            onClick = {
                                if (mode != currentSelected && itemEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSelected(mode)
                                }
                            },
                        ),
                ) {
                    Box(
                        Modifier.graphicsLayer {
                            val s = labelScale.value
                            scaleX = s
                            scaleY = s
                        },
                    ) {
                        content(index, color)
                    }
                }
            }
        }
    }
}

/**
 * Scrollable variant of [LiquidSegmentedControl] for options that cannot fit evenly
 * within the viewport width. Keeps the glass rim stationary over the viewport while
 * the pill and track scroll horizontally.
 */
@Composable
fun LiquidScrollSegmentedControl(
    count: Int,
    selection: Int,
    onSelect: (Int) -> Unit,
    minSegmentWidth: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
    content: @Composable (index: Int, color: Color) -> Unit,
) {
    val density = LocalDensity.current
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val placed = remember { booleanArrayOf(false) }
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val glassOn = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS &&
        isGlassSupported() &&
        !reduceDynamicBlur &&
        LocalLiquidGlassEnabled.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val natural = minSegmentWidth * count + SELECTOR_INSET * 2
        if (natural <= maxWidth) {
            LiquidSegmentedControl(
                count = count,
                selection = selection,
                onSelect = onSelect,
                enabled = enabled,
                disabled = disabled,
                content = content,
            )
            return@BoxWithConstraints
        }
        val segmentPx = with(density) { minSegmentWidth.toPx() }
        val insetPx = with(density) { SELECTOR_INSET.toPx() }
        val viewportPx = with(density) { maxWidth.toPx() }
        LaunchedEffect(selection, segmentPx, viewportPx, reduceAnimation) {
            val maxScroll = (segmentPx * count + insetPx * 2f - viewportPx).coerceAtLeast(0f)
            val target = (insetPx + segmentPx * (selection + 0.5f) - viewportPx / 2f)
                .coerceIn(0f, maxScroll)
                .roundToInt()
            if (placed[0] && !reduceAnimation) scroll.animateScrollTo(target) else scroll.scrollTo(target)
            placed[0] = true
        }
        SegmentedRim(Modifier.matchParentSize(), RoundedCornerShape(percent = 50), light, glassOn)
        Box(Modifier.clip(RoundedCornerShape(percent = 50)).horizontalScroll(scroll)) {
            LiquidSegmentedControl(
                count = count,
                selection = selection,
                onSelect = onSelect,
                modifier = Modifier.width(natural),
                enabled = enabled,
                disabled = disabled,
                dragOnlyFromPill = true,
                edgeScroll = scroll,
                viewportPx = viewportPx,
                drawRim = false,
                content = content,
            )
        }
    }
}

@Composable
private fun SegmentBox(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun SegmentedRim(
    modifier: Modifier,
    shape: RoundedCornerShape,
    light: Boolean,
    glassOn: Boolean,
) {
    if (glassOn) {
        Box(
            modifier.drawBackdrop(
                backdrop = emptyBackdrop(),
                shape = { shape },
                effects = {},
                highlight = { Highlight.Ambient },
                shadow = {
                    Shadow(
                        radius = 10.dp,
                        color = Color.Black.copy(alpha = if (light) 0.06f else 0.25f),
                    )
                },
                innerShadow = {
                    InnerShadow(
                        radius = 6.dp,
                        offset = DpOffset(0.dp, 2.dp),
                        color = Color.Black.copy(alpha = if (light) 0.14f else 0.35f),
                        alpha = 0.6f,
                    )
                },
                onDrawFront = {
                    val w = 0.75f.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (light) 0.55f else 0.16f),
                        topLeft = Offset(w / 2f, w / 2f),
                        size = Size(size.width - w, size.height - w),
                        cornerRadius = CornerRadius((size.height - w) / 2f),
                        style = Stroke(w),
                    )
                },
            ),
        )
    } else {
        Box(modifier.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape))
    }
}

@Composable
private fun ThemeSegmentContent(
    mode: ThemeMode,
    color: Color,
    style: TextStyle,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeGlyph(mode, color)
        Text(
            text = stringResource(
                when (mode) {
                    ThemeMode.SYSTEM -> R.string.system
                    ThemeMode.LIGHT -> R.string.light
                    ThemeMode.DARK -> R.string.dark
                },
            ),
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/** Minimalist monitor / sun / moon line glyphs drawn on a 24-unit grid. */
@Composable
private fun ThemeGlyph(mode: ThemeMode, color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val u = size.minDimension / 24f
        val sw = 1.8f * u
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (mode) {
            ThemeMode.SYSTEM -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(2f * u, 3f * u),
                    size = Size(20f * u, 14f * u),
                    cornerRadius = CornerRadius(2f * u),
                    style = stroke,
                )
                drawLine(color, Offset(12f * u, 17f * u), Offset(12f * u, 21f * u), sw, StrokeCap.Round)
                drawLine(color, Offset(8f * u, 21f * u), Offset(16f * u, 21f * u), sw, StrokeCap.Round)
            }

            ThemeMode.LIGHT -> {
                val c = Offset(12f * u, 12f * u)
                drawCircle(color, radius = 4f * u, center = c, style = stroke)
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4.0
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    drawLine(
                        color,
                        Offset(c.x + dx * 7.6f * u, c.y + dy * 7.6f * u),
                        Offset(c.x + dx * 9.8f * u, c.y + dy * 9.8f * u),
                        sw,
                        StrokeCap.Round,
                    )
                }
            }

            ThemeMode.DARK -> {
                val outer = Path().apply {
                    addOval(Rect(Offset(4f * u, 4f * u), Size(16f * u, 16f * u)))
                }
                val cutter = Path().apply {
                    addOval(Rect(Offset(9.7f * u, 1.7f * u), Size(13.6f * u, 13.6f * u)))
                }
                drawPath(Path.combine(PathOperation.Difference, outer, cutter), color, style = stroke)
            }
        }
    }
}

private suspend fun PointerInputScope.detectPillDragGestures(
    startAllowed: (Offset) -> Boolean,
    onDragStart: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onHorizontalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!startAllowed(down.position)) return@awaitEachGesture
        var overSlop = 0f
        val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            overSlop = over
        } ?: return@awaitEachGesture
        onDragStart(first.position)
        onHorizontalDrag(first, overSlop)
        val completed = horizontalDrag(first.id) { change ->
            onHorizontalDrag(change, change.positionChange().x)
            change.consume()
        }
        if (completed) onDragEnd() else onDragCancel()
    }
}

private fun rubberBand(x: Float, maxIndex: Float): Float {
    val over = when {
        x < 0f -> -x
        x > maxIndex -> x - maxIndex
        else -> return x
    }
    val eased = over * 0.25f / (1f + 2f * over)
    return if (x < 0f) -eased else maxIndex + eased
}

private fun liquidPillRect(
    size: Size,
    slotPx: Float,
    insetPx: Float,
    position: Float,
    velocity: Float,
    press: Float,
    isLtr: Boolean,
): Rect {
    val stretch = (abs(velocity) / 8f).coerceIn(0f, 1f)
    val pop = 1f + 0.05f * press
    val w = slotPx * pop * (1f + 0.16f * stretch)
    val h = (size.height - insetPx * 2f) * pop * (1f - 0.07f * stretch)
    val left = if (isLtr) {
        insetPx + position * slotPx
    } else {
        size.width - insetPx - (position + 1f) * slotPx
    }
    val cx = left + slotPx / 2f
    val cy = size.height / 2f
    return Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
}

private val SELECTOR_HEIGHT = 50.dp
private val SELECTOR_INSET = 4.dp
private val TRACK_FILL = Color(0xFF767680)
private val FALLBACK_DARK_PILL = Color(0xFF636366)
private const val REST_GLASS = 0.35f
