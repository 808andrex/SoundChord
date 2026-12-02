package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.shadow.InnerShadow
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Zenith's iOS 26 Liquid Glass switch ported cleanly to SoundChord:
 *
 * - Under `AppVisualTheme.LIQUID_GLASS`: pressing, dragging, or toggling lifts the thumb 1.5x
 *   into crystal refracting glass over the recorded track (`layerBackdrop` -> AGSL `lens` +
 *   `Highlight.Ambient` + `InnerShadow`).
 * - At rest (and always under `AppVisualTheme.EDITORIAL_MINIMAL`): zero `RenderEffect` and zero
 *   backdrop capture — draws a lightweight plain pill thumb.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") colors: SwitchColors? = null,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    val glassOk = visualConfig.isLiquidGlass && visualConfig.glassChromeEnabled && isGlassSupported()
    val clarity = visualConfig.glassClarity

    val accent = if (dark) Color(0xFF30D158) else Color(0xFF34C759)
    val trackOff = if (dark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787878).copy(alpha = 0.2f)
    val dragWidthPx = with(density) { (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx() }

    var didDrag by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val anim = remember(scope, dragWidthPx, rtl) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = if (checked) 1f else 0f,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            consumeDown = true,
            onDragStarted = {
                didDrag = false
                dragFraction = requestedValue
            },
            onDrag = { _, dragAmount ->
                didDrag = true
                val step = (if (rtl) -dragAmount.x else dragAmount.x) / dragWidthPx
                dragFraction = (dragFraction + step).coerceIn(0f, 1f)
                updateValue(dragFraction)
            },
            onDragStopped = {
                if (didDrag) {
                    val target = dragFraction >= 0.5f
                    updateValue(if (target) 1f else 0f)
                    if (target != currentChecked) currentOnChange?.invoke(target)
                } else {
                    animateToValue(if (currentChecked) 0f else 1f)
                    currentOnChange?.invoke(!currentChecked)
                }
                didDrag = false
            },
            onDragCancelled = {
                didDrag = false
                updateValue(if (currentChecked) 1f else 0f)
            },
        )
    }

    val haptics = rememberHaptics()
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(checked, anim) {
        val target = if (checked) 1f else 0f
        if (settled) haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
        if (anim.requestedValue != target) anim.animateToValue(target)
        settled = true
    }

    val trackBackdrop = rememberLayerBackdrop()
    val capsule = remember { RoundedCornerShape(percent = 50) }
    val glass = glassOk && anim.isActive

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .semantics {
                            role = Role.Switch
                            toggleableState = ToggleableState(checked)
                            if (enabled) onClick {
                                currentOnChange?.invoke(!currentChecked)
                                true
                            }
                        }
                        .then(if (enabled) anim.modifier else Modifier)
                } else {
                    Modifier
                },
            )
            .size(TrackWidth, TrackHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .then(if (glass) Modifier.layerBackdrop(trackBackdrop) else Modifier)
                .clip(CircleShape)
                .drawBehind { drawRect(lerp(trackOff, accent, anim.value.coerceIn(0f, 1f))) }
                .size(TrackWidth, TrackHeight),
        )

        if (glass) {
            val thumbBackdrop = rememberBackdrop(trackBackdrop) { drawTrack ->
                val p = anim.pressProgress
                scale(lerp(2f / 3f, 0.75f, p), lerp(0f, 0.75f, p)) {
                    drawTrack()
                }
            }
            Box(
                Modifier
                    .graphicsLayer { switchThumbX(anim.value, dragWidthPx, rtl) }
                    .drawBackdrop(
                        backdrop = thumbBackdrop,
                        shape = { capsule },
                        effects = {
                            val p = anim.pressProgress
                            blur(8f.dp.toPx() * (1f - p) * clarity.blurScale)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                lens(
                                    refractionHeight = 5f.dp.toPx() * p,
                                    refractionAmount = 10f.dp.toPx() * p * clarity.lensScale,
                                    depthEffect = true,
                                    chromaticAberration = !visualConfig.reduceMotion,
                                    chromaticStrength = clarity.chromaticStrength,
                                )
                            }
                        },
                        highlight = {
                            val p = anim.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = p,
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 4f.dp,
                                color = Color.Black.copy(alpha = 0.08f),
                            )
                        },
                        innerShadow = {
                            val p = anim.pressProgress
                            InnerShadow(
                                radius = 4f.dp * p,
                                alpha = p,
                            )
                        },
                        layerBlock = { dampedThumbScale(anim, 50f) },
                        onDrawSurface = {
                            drawRect(Color.White.copy(alpha = (1f - anim.pressProgress).coerceIn(0f, 1f)))
                        },
                    )
                    .size(ThumbWidth, ThumbHeight),
            )
        } else {
            RestingGlassThumb(
                Modifier
                    .graphicsLayer {
                        switchThumbX(anim.value, dragWidthPx, rtl)
                        dampedThumbScale(anim, 50f)
                    }
                    .size(ThumbWidth, ThumbHeight),
            )
        }
    }
}

private fun GraphicsLayerScope.switchThumbX(fraction: Float, dragPx: Float, rtl: Boolean) {
    val padding = ThumbPadding.toPx()
    val f = fraction.coerceIn(0f, 1f)
    translationX =
        if (rtl) lerp(-padding, -(padding + dragPx), f)
        else lerp(padding, padding + dragPx, f)
}

private val TrackWidth = 64.dp
private val TrackHeight = 28.dp
private val ThumbWidth = 40.dp
private val ThumbHeight = 24.dp
private val ThumbPadding = 2.dp
