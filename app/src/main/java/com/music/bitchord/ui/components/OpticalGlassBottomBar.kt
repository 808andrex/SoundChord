package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.MusicOnlyPlayback
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.shadow.InnerShadow
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.AndroidMusicVideo
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.TINTED_BORDER_WIDTH
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val OPTICAL_BAR_HEIGHT = 64.dp
private val OPTICAL_INLINE_HEIGHT = 54.dp
private val OPTICAL_MINI_HEIGHT = 56.dp
private val OPTICAL_ART_CORNER = 10.dp

// Zenith-calibrated selection pill optical constants (ported from Zenith GlassSelectionPill.kt)
private val ZENITH_PILL_LENS_HEIGHT = 16.dp
private val ZENITH_PILL_LENS_AMOUNT = 32.dp
private const val ZENITH_PILL_CHROMATIC_STRENGTH = 0.16f
private const val ZENITH_STRETCH_PER_STEP_PER_S = 0.014f
private const val ZENITH_MAX_STRETCH = 0.16f
private const val ZENITH_LIFT_SCALE = 1.08f
private const val ZENITH_ICON_ZOOM_LIFTED = 1.15f

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) Zenith-calibrated optical glass surface
 * modifier bridging Android 12+ live backdrop refraction (`LocalAppBackdrop` + Android 13+
 * AGSL convex lens with calibrated 7-band dispersion) with `:sharedUi`'s dual-state specular
 * bevels & soft inner shadow (`opticalLiquidGlassLens`), plus a crisp fallback for Android 10–11.
 *
 * Strictly returns `this` immediately when `EDITORIAL_MINIMAL` is active (0% GPU cost).
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.opticalGlassBackdropSurface(
    shape: CornerBasedShape,
    preset: OpticalLensPreset = OpticalLensPreset.FLOATING_BAR,
    hazeState: HazeState? = null,
    isLifted: Boolean = false,
    elevated: Boolean = false,
    refractionScale: Float = 1f,
    castShadow: Boolean = true,
    exportedBackdrop: LayerBackdrop? = null,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.isLiquidGlass) return this
    if (visualConfig.isTintedGlass) {
        val isControl = preset == OpticalLensPreset.PLAYER_CONTROL || preset == OpticalLensPreset.SELECTION_PILL
        val fill = if (isControl) visualConfig.tintedControlSurface else visualConfig.tintedBarSurface
        val border = if (isControl) visualConfig.tintedControlBorder else visualConfig.tintedBarBorder
        return this
            .clip(shape)
            .background(fill, shape)
            .border(TINTED_BORDER_WIDTH, border, shape)
    }

    val lifted = isLifted || elevated
    val dark = visualConfig.darkTheme
    val reduceMotion = visualConfig.reduceMotion
    val clarity = visualConfig.glassClarity
    val density = LocalDensity.current

    val liftProgress by animateFloatAsState(
        targetValue = if (lifted && !reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "opticalBackdropLift",
    )

    val stateRefraction = lerp(OPTICAL_REST_REFRACTION, OPTICAL_LIFTED_REFRACTION, liftProgress)
    val motionScale = if (reduceMotion) 0.35f else 1f
    val effectiveScale = (refractionScale * stateRefraction * clarity.lensScale * motionScale)
        .coerceIn(0f, 2f)

    // Zenith-calibrated crystal tint: keeps the optical center clear instead of a muddy gray slab
    val surfaceTint = when (preset) {
        OpticalLensPreset.FLOATING_BAR -> if (dark) {
            Color(0xFF121216).copy(alpha = (0.24f * clarity.tintScale).coerceIn(0.08f, 0.56f))
        } else {
            Color(0xFFF4F4F8).copy(alpha = (0.34f * clarity.tintScale).coerceIn(0.16f, 0.68f))
        }

        OpticalLensPreset.SELECTION_PILL -> if (dark) {
            Color.White.copy(
                alpha = (lerp(0.13f, 0.18f, liftProgress) * clarity.tintScale).coerceIn(0.06f, 0.30f),
            )
        } else {
            Color.White.copy(
                alpha = (lerp(0.46f, 0.60f, liftProgress) * clarity.tintScale).coerceIn(0.24f, 0.74f),
            )
        }

        OpticalLensPreset.MENU_PANEL -> if (dark) {
            Color(0xFF16161B).copy(alpha = (0.44f * clarity.tintScale).coerceIn(0.24f, 0.72f))
        } else {
            Color(0xFFF6F6FA).copy(alpha = (0.50f * clarity.tintScale).coerceIn(0.28f, 0.78f))
        }

        OpticalLensPreset.PLAYER_CONTROL -> if (dark) {
            Color.White.copy(alpha = (0.11f * clarity.tintScale).coerceIn(0.05f, 0.24f))
        } else {
            Color.White.copy(alpha = (0.22f * clarity.tintScale).coerceIn(0.10f, 0.42f))
        }
    }

    if (visualConfig.glassChromeEnabled && isGlassSupported()) {
        val backdrop = LocalAppBackdrop.current
        val resolution = clarity.resolutionScale.coerceIn(0.25f, 0.80f)
        val baseBlurDp = when (preset) {
            OpticalLensPreset.FLOATING_BAR -> 9.0f
            OpticalLensPreset.SELECTION_PILL -> lerp(6.0f, 2.2f, liftProgress)
            OpticalLensPreset.MENU_PANEL -> 18.0f
            OpticalLensPreset.PLAYER_CONTROL -> 7.0f
        }
        val blurPx = with(density) { (baseBlurDp * clarity.blurScale).dp.toPx() } * resolution
        val lensHeightPx = with(density) {
            lerp(15f, 22f, liftProgress).dp.toPx()
        } * resolution
        val lensAmountPx = with(density) {
            (lerp(16f, 26f, liftProgress) * effectiveScale).dp.toPx()
        } * resolution
        val chromaticStrength = if (reduceMotion || preset == OpticalLensPreset.MENU_PANEL) {
            0f
        } else {
            clarity.chromaticStrength * lerp(0.15f, 1.0f, liftProgress)
        }
        val rimAlpha = (if (dark) 0.57f else 0.92f) * lerp(0.85f, 1.15f, liftProgress)
        val highlightSpec = Highlight.Default.copy(
            width = lerp(1.0f, 1.35f, liftProgress).dp,
            blurRadius = 0.6.dp,
            alpha = rimAlpha.coerceIn(0f, 1f),
        )
        val innerGlow = InnerShadow(
            radius = lerp(6f, 10f, liftProgress).dp,
            offset = DpOffset.Zero,
            color = Color.White.copy(alpha = if (dark) 0.12f else 0.28f),
        )

        val shadowSpec = remember(castShadow, dark, liftProgress) {
            if (castShadow) {
                Shadow(
                    radius = lerp(14f, 20f, liftProgress).dp,
                    offset = DpOffset(0.dp, lerp(2f, 5f, liftProgress).dp),
                    color = Color.Black.copy(
                        alpha = (if (dark) 0.30f else 0.15f) * lerp(0.90f, 1.25f, liftProgress),
                    ),
                )
            } else {
                null
            }
        }
        val shapeLambda = remember(shape) { { shape } }
        val effectsBlock = remember<com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit>(
            clarity.saturation,
            blurPx,
            effectiveScale,
            lensHeightPx,
            lensAmountPx,
            chromaticStrength,
        ) {
            {
                colorControls(saturation = clarity.saturation)
                blur(blurPx)
                if (effectiveScale > 0.04f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lens(
                        refractionHeight = lensHeightPx,
                        refractionAmount = lensAmountPx,
                        depthEffect = true,
                        chromaticAberration = chromaticStrength > 0.01f,
                        chromaticStrength = chromaticStrength,
                    )
                }
            }
        }
        val highlightBlock = remember(highlightSpec) { { highlightSpec } }
        val shadowBlock = remember(shadowSpec) { shadowSpec?.let { spec -> { spec } } }
        val innerGlowBlock = remember(innerGlow) { { innerGlow } }
        val surfaceBlock = remember<androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit>(surfaceTint) {
            { drawRect(surfaceTint) }
        }

        // Single unified optical backdrop pass (refraction, blur, specular bevel, inner glow,
        // and outer shadow) — never stack a second opticalLiquidGlassLens draw pass on top,
        // which would clip the drop shadow and cause double-layer compositing flicker on drag.
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = shapeLambda,
            effects = effectsBlock,
            highlight = highlightBlock,
            shadow = shadowBlock,
            innerShadow = innerGlowBlock,
            onDrawSurface = surfaceBlock,
            exportedBackdrop = exportedBackdrop,
            backdropScale = resolution,
        )
    }

    // Lightweight Android 10–11 fallback: zero RenderEffect crash, crisp translucent crystal glaze
    val fallbackShadow = if (castShadow) {
        Modifier.shadow(
            elevation = lerp(8f, 15f, liftProgress).dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (dark) 0.40f else 0.16f),
            spotColor = Color.Black.copy(alpha = if (dark) 0.40f else 0.16f),
        )
    } else {
        Modifier
    }
    val hazeModifier = if (hazeState != null) {
        Modifier.optimizedHazeEffect(
            state = hazeState,
            style = HazeMaterials.ultraThin(MaterialTheme.colorScheme.surface),
        )
    } else {
        Modifier
    }
    return this
        .then(fallbackShadow)
        .clip(shape)
        .then(hazeModifier)
        .background(surfaceTint, shape)
        .opticalLiquidGlassLens(
            shape = shape,
            preset = preset,
            refractionScale = refractionScale,
            isLifted = lifted,
            tintOverride = Color.Transparent,
            enableRuntimeLens = false,
        )
}

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) Zenith-ported floating bottom navigation &
 * mini-player bar.
 *
 * Features ported directly from Zenith:
 * - Floating crystal optical glass capsule with live backdrop refraction, exported glass layer,
 *   and Zenith's dual-state selection lens (`restRefraction = 0.45f` -> `liftedRefraction = 1.0f`).
 * - Continuous press-and-drag across all 5 tabs (`pointerInput`): lens lifts (`1.08f`), stretches
 *   dynamically with gesture velocity/distance (`Stretch while moving`), rubber-stretches at ends,
 *   zooms the hovered icon (`1.15f`), fires tick haptics per tab crossing, and springs home on release.
 * - Collapsed while scrolling (`scrollConnection.isInline`): morphs with Zenith's rubber-pull
 *   spring into a compact 3-piece glass row: active-tab circular pill + compact floating glass
 *   mini-player + circular Search glass button. Tapping the active-tab pill or scrolling up
 *   expands the full bar smoothly.
 */
@Composable
fun OpticalGlassBottomBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollConnection: FloatingTabBarScrollConnection,
    hazeState: HazeState,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    controlsLocked: Boolean = false,
    onBlockedControl: () -> Unit = {},
    dock: PlayerDock? = null,
    pull: MiniPlayerPull? = null,
    onActiveTabTap: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.isLiquidGlass) return

    val haptics = rememberHaptics()
    val density = LocalDensity.current
    // Scroll-collapse disabled per v1.3.2 bottom bar restoration: always keep full 5-tab bar.
    val isInline = false
    val reduceMotion = visualConfig.reduceMotion

    // Zenith rubber-pull anticipation when morphing between expanded and scroll-collapsed states
    val morphPull = remember { Animatable(0f) }
    val morphPullPx = remember(density) { with(density) { 18.dp.toPx() } }
    var shownInline by remember { mutableStateOf(isInline) }

    LaunchedEffect(isInline, reduceMotion) {
        if (reduceMotion) {
            morphPull.snapTo(0f)
            shownInline = isInline
            return@LaunchedEffect
        }
        if (isInline == shownInline) {
            morphPull.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 320f))
            return@LaunchedEffect
        }
        val amplitude = if (isInline) 0.75f else -0.55f
        morphPull.animateTo(amplitude, tween(130, easing = FastOutSlowInEasing))
        shownInline = isInline
        morphPull.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 240f))
    }

    Box(
        modifier = modifier
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth()
            .graphicsLayer {
                val p = morphPull.value
                if (abs(p) > 0.001f) {
                    transformOrigin = TransformOrigin(0.5f, if (p >= 0f) 1f else 0f)
                    translationY = -morphPullPx * p
                    scaleY = 1f + 0.08f * abs(p)
                    scaleX = 1f - 0.03f * abs(p)
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = shownInline,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (fadeIn(tween(190, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.92f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                            animationSpec = spring(dampingRatio = 0.66f, stiffness = 340f),
                        )) togetherWith (
                        fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                            scaleOut(
                                targetScale = 0.92f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = tween(140, easing = FastOutSlowInEasing),
                            )
                        )
                }
            },
            contentAlignment = Alignment.BottomCenter,
            label = "opticalGlassScrollCollapse",
        ) { collapsed ->
            if (collapsed) {
                OpticalCollapsedBottomRow(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    hazeState = hazeState,
                    song = song,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    controlsLocked = controlsLocked,
                    dock = dock,
                    pull = pull,
                    onExpandBar = {
                        haptics.play(Haptic.Expand)
                        scrollConnection.expand()
                    },
                    onSelectTab = { idx ->
                        haptics.play(Haptic.Select)
                        scrollConnection.expand()
                        onTabSelected(idx)
                    },
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpandPlayer = onExpand,
                    onBlockedControl = onBlockedControl,
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (song != null) {
                        OpticalFloatingMiniPlayer(
                            song = song,
                            isInline = false,
                            isPlaying = isPlaying,
                            isLoading = isLoading,
                            hazeState = hazeState,
                            controlsLocked = controlsLocked,
                            dock = dock,
                            pull = pull,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onExpand = onExpand,
                            onBlockedControl = onBlockedControl,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OpticalDraggableTabCapsule(
                        tabs = tabs,
                        selectedIndex = selectedIndex,
                        hazeState = hazeState,
                        onTabSelected = onTabSelected,
                        onActiveTabTap = onActiveTabTap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (dock != null && !reduceMotion) {
                                    val open = dock.openFraction().coerceIn(0f, 1f)
                                    val barT = (open / 0.36f).coerceIn(0f, 1f)
                                    alpha = 1f - barT
                                    translationY = 36.dp.toPx() * barT
                                    val s = lerp(1f, 0.94f, barT)
                                    scaleX = s
                                    scaleY = s
                                }
                            },
                    )
                }
            }
        }
    }
}

/**
 * Expanded Zenith-style floating optical glass navigation capsule with:
 * - Exported bar glass backdrop (`barGlass`) refracted by the travelling selection lens.
 * - Dual-state spring physics (`dampingRatio = 0.72f`, `stiffness = 360f`): subtle rest lens
 *   (`restRefraction = 0.45f`) -> lifted refractive lens (`liftedRefraction = 1.0f`, `scale = 1.08f`,
 *   subtle 7-band chromatic rim dispersion, soft diffused shadow).
 * - Dynamic velocity/distance stretch (`Stretch while moving`) + rubber edge pull + `1.15f` icon zoom.
 */
@Composable
private fun OpticalDraggableTabCapsule(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    hazeState: HazeState,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceMotion = visualConfig.reduceMotion
    val dark = visualConfig.darkTheme
    val clarity = visualConfig.glassClarity
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val barGlass = rememberLayerBackdrop()

    val contentColor = if (dark) Color.White else Color(0xFF0A0A0A)
    val selectedColor = if (dark) {
        lerp(MaterialTheme.colorScheme.primary, Color.White, 0.14f)
    } else {
        MaterialTheme.colorScheme.primary
    }
    val unselectedColor = contentColor.copy(alpha = if (dark) 0.72f else 0.64f)

    var trackSize by remember { mutableStateOf(IntSize.Zero) }
    var isHolding by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFractionIndex by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragVelocityStepsPerSec by remember { mutableFloatStateOf(0f) }
    var lastHapticTab by remember { mutableIntStateOf(selectedIndex) }
    val edgeOverPull = remember { Animatable(0f) }

    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentTabsCount by rememberUpdatedState(tabs.size)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentOnActiveTabTap by rememberUpdatedState(onActiveTabTap)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)

    val safeSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val targetIndexFloat = if (isDragging) dragFractionIndex else safeSelected.toFloat()

    val travelSpec = if (reduceMotion) {
        snap<Float>()
    } else {
        spring(dampingRatio = 0.72f, stiffness = 360f)
    }

    val animatedIndex by animateFloatAsState(
        targetValue = targetIndexFloat,
        animationSpec = travelSpec,
        label = "opticalLensTabIndex",
    )

    // Dual-state lift interpolation (Zenith spring: dampingRatio = 0.72f, stiffness = 360f)
    val travelLag = abs(targetIndexFloat - animatedIndex).coerceIn(0f, 1.5f)
    val lensLifted = !reduceMotion && (isHolding || isDragging || travelLag > 0.05f)
    val liftProgress by animateFloatAsState(
        targetValue = if (lensLifted) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "opticalLensLift",
    )

    // Zenith velocity + distance horizontal elastic stretch (`Stretch while moving`)
    val velocityStretch = (abs(dragVelocityStepsPerSec) * ZENITH_STRETCH_PER_STEP_PER_S)
        .coerceAtMost(ZENITH_MAX_STRETCH)
    val rawStretch = if (reduceMotion) {
        0f
    } else {
        (velocityStretch + travelLag * 0.14f + if (isDragging) 0.04f else 0f)
            .coerceIn(0f, ZENITH_MAX_STRETCH + 0.06f)
    }
    val stretch by animateFloatAsState(
        targetValue = rawStretch,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.56f, stiffness = 320f),
        label = "opticalLensStretch",
    )

    val hoveredIndex = animatedIndex.roundToInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .height(OPTICAL_BAR_HEIGHT)
            // Zenith whole-capsule subtle swell while the optical selection lens is lifted
            .graphicsLayer {
                val swell = if (reduceMotion) 0f else liftProgress
                scaleX = 1f + 0.02f * swell
                scaleY = 1f + 0.04f * swell
            }
            .opticalGlassBackdropSurface(
                shape = pillShape,
                preset = OpticalLensPreset.FLOATING_BAR,
                hazeState = hazeState,
                isLifted = false,
                refractionScale = 1f,
                exportedBackdrop = barGlass,
            )
            .padding(4.dp)
            .onSizeChanged { trackSize = it }
            .pointerInput(tabs.size) {
                val touchSlopPx = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val count = currentTabsCount
                    if (count <= 0 || size.width <= 0) return@awaitEachGesture

                    val step = size.width.toFloat() / count.toFloat()
                    val startX = down.position.x
                    val initialTab = (startX / step).toInt().coerceIn(0, count - 1)

                    isHolding = true
                    isDragging = false
                    dragFractionIndex = currentSelected.toFloat()
                    dragVelocityStepsPerSec = 0f
                    lastHapticTab = currentSelected

                    var lastX = startX
                    var lastTimeNs = System.nanoTime()
                    var movedBeyondSlop = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val finalTab = if (movedBeyondSlop) {
                                (lastX / step).toInt().coerceIn(0, count - 1)
                            } else {
                                initialTab
                            }
                            isHolding = false
                            isDragging = false
                            dragVelocityStepsPerSec = 0f
                            scope.launch {
                                edgeOverPull.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 320f))
                            }
                            haptics.play(Haptic.Select)
                            currentOnTabSelected(finalTab)
                            if (finalTab == currentSelected) {
                                currentOnActiveTabTap()
                            }
                            break
                        }

                        val currentX = change.position.x
                        if (!movedBeyondSlop && abs(currentX - startX) > touchSlopPx) {
                            movedBeyondSlop = true
                            isDragging = true
                            if (!currentReduceMotion) {
                                haptics.play(Haptic.Tick)
                            }
                        }

                        if (movedBeyondSlop) {
                            change.consume()
                            val nowNs = System.nanoTime()
                            val dtSec = ((nowNs - lastTimeNs) / 1e9f).coerceAtLeast(0.004f)
                            val rawPos = (currentX - step * 0.5f) / step
                            val clampedPos = rawPos.coerceIn(0f, (count - 1).toFloat())
                            val instantVel = ((currentX - lastX) / step) / dtSec
                            // Zenith smoothed velocity blend (0.35f) avoids jittery acceleration noise
                            dragVelocityStepsPerSec += (instantVel - dragVelocityStepsPerSec) * 0.35f

                            // Zenith rubber overscroll past the first/last tab
                            val overscroll = when {
                                rawPos < 0f -> rawPos * 0.22f
                                rawPos > (count - 1).toFloat() -> (rawPos - (count - 1).toFloat()) * 0.22f
                                else -> 0f
                            }.coerceIn(-0.18f, 0.18f)
                            if (!currentReduceMotion) {
                                scope.launch { edgeOverPull.snapTo(overscroll) }
                            }

                            dragFractionIndex = clampedPos
                            lastX = currentX
                            lastTimeNs = nowNs

                            val overTab = (currentX / step).toInt().coerceIn(0, count - 1)
                            if (overTab != lastHapticTab) {
                                lastHapticTab = overTab
                                haptics.play(Haptic.Tick)
                            }
                        }
                    }
                    isHolding = false
                    isDragging = false
                    dragVelocityStepsPerSec = 0f
                    scope.launch {
                        edgeOverPull.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 320f))
                    }
                }
            },
    ) {
        val count = tabs.size.coerceAtLeast(1)
        val tabWidthPx = if (trackSize.width > 0) trackSize.width.toFloat() / count.toFloat() else 0f
        val tabWidthDp = with(density) { tabWidthPx.toDp() }

        // Travelling Zenith optical selection lens pill (refracts both page + exported barGlass)
        if (tabWidthPx > 0f) {
            val pageBackdrop = LocalAppBackdrop.current
            val combinedBackdrop = remember(pageBackdrop, barGlass) {
                ZenithBarOverlayBackdrop(pageBackdrop, barGlass)
            }
            val liftScaleBonus = ZENITH_LIFT_SCALE - 1f
            val pillSurfaceModifier = if (visualConfig.glassChromeEnabled && isGlassSupported()) {
                val pillFillAlpha = if (dark) {
                    lerp(0.18f, 0.08f, liftProgress)
                } else {
                    lerp(0.56f, 0.22f, liftProgress)
                }
                val restHeightPx = with(density) { ZENITH_PILL_LENS_HEIGHT.toPx() * 0.65f }
                val liftHeightPx = with(density) { ZENITH_PILL_LENS_HEIGHT.toPx() }
                val restAmountPx = with(density) { ZENITH_PILL_LENS_AMOUNT.toPx() * OPTICAL_REST_REFRACTION }
                val liftAmountPx = with(density) { ZENITH_PILL_LENS_AMOUNT.toPx() * OPTICAL_LIFTED_REFRACTION }

                Modifier.drawBackdrop(
                    backdrop = combinedBackdrop,
                    shape = { pillShape },
                    effects = {
                        colorControls(
                            brightness = if (dark) 0.04f else 0.02f,
                            saturation = clarity.saturation * 1.15f,
                        )
                        blur(with(density) { lerp(5f, 1.2f, liftProgress).dp.toPx() } * clarity.blurScale)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            lens(
                                refractionHeight = lerp(restHeightPx, liftHeightPx, liftProgress),
                                refractionAmount = lerp(restAmountPx, liftAmountPx, liftProgress) * clarity.lensScale,
                                depthEffect = true,
                                chromaticAberration = !reduceMotion && liftProgress > 0.04f,
                                chromaticStrength = ZENITH_PILL_CHROMATIC_STRENGTH * liftProgress,
                            )
                        }
                    },
                    highlight = {
                        Highlight.Ambient.copy(
                            width = 1.dp,
                            alpha = lerp(0.45f, 1.0f, liftProgress),
                        )
                    },
                    shadow = {
                        if (liftProgress > 0.04f) {
                            Shadow(
                                radius = lerp(4f, 14f, liftProgress).dp,
                                offset = DpOffset(0.dp, (2f * liftProgress).dp),
                                color = Color.Black.copy(alpha = (if (dark) 0.34f else 0.20f) * liftProgress),
                            )
                        } else {
                            null
                        }
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = lerp(5f, 10f, liftProgress).dp,
                            offset = DpOffset.Zero,
                            alpha = lerp(0.50f, 0.90f, liftProgress),
                        )
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = pillFillAlpha))
                    },
                )
            } else {
                Modifier.opticalLiquidGlassLens(
                    shape = pillShape,
                    preset = OpticalLensPreset.SELECTION_PILL,
                    refractionScale = 1f,
                    isLifted = lensLifted,
                    tintOverride = if (dark) {
                        Color.White.copy(alpha = lerp(0.14f, 0.22f, liftProgress))
                    } else {
                        Color.White.copy(alpha = lerp(0.50f, 0.66f, liftProgress))
                    },
                    enableRuntimeLens = true,
                    castLiftedShadow = true,
                )
            }

            Box(
                modifier = Modifier
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val over = edgeOverPull.value
                        val absOver = abs(over)
                        translationX = animatedIndex * tabWidthPx + over * tabWidthPx * 0.45f
                        scaleX = 1f + stretch + (liftProgress * liftScaleBonus) + absOver * 0.40f
                        scaleY = (1f - stretch / 3f) + (liftProgress * liftScaleBonus) - absOver * 0.12f
                    }
                    .then(pillSurfaceModifier),
            )
        }

        // Crisp foreground tab icons + labels with Zenith's 1.15f icon zoom while lifted
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val proximity = (1f - abs(animatedIndex - index)).coerceIn(0f, 1f)
                val isHighlighted = index == hoveredIndex
                val iconTint = lerp(unselectedColor, selectedColor, proximity)
                val iconScale by animateFloatAsState(
                    targetValue = when {
                        reduceMotion -> 1f
                        isHighlighted && (isHolding || isDragging) -> ZENITH_ICON_ZOOM_LIFTED
                        isHighlighted -> 1.04f
                        else -> 0.96f
                    },
                    animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.66f, stiffness = 360f),
                    label = "opticalTabIconScale",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = iconTint,
                        modifier = Modifier
                            .size(TAB_ICON_SIZE - 2.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = tab.label,
                        style = tabLabelStyle().copy(
                            fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = iconTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Combines the page backdrop with the bar's own exported glass so the selection lens refracts both. */
private class ZenithBarOverlayBackdrop(
    private val page: Backdrop,
    private val bar: LayerBackdrop,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock) }
        with(bar) { drawBackdrop(density, coordinates, layerBlock) }
    }
}

/**
 * Compact Zenith collapsed state while scrolling down (`Collapsed while scrolling`):
 * `[ActiveTabCircle]  [CompactFloatingMiniPlayer / ActiveLabel]  [SearchCircle]`.
 *
 * Tapping the active-tab circular pill (or scrolling back up) smoothly expands the full bar;
 * tapping the circular Search pill opens Search and expands the bar.
 */
@Composable
private fun OpticalCollapsedBottomRow(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    hazeState: HazeState,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    controlsLocked: Boolean,
    dock: PlayerDock?,
    pull: MiniPlayerPull?,
    onExpandBar: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpandPlayer: () -> Unit,
    onBlockedControl: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val dark = visualConfig.darkTheme
    val activeTab = tabs.getOrNull(selectedIndex) ?: tabs.firstOrNull() ?: return
    val searchTabIndex = tabs.lastIndex.takeIf { it > 0 && it != selectedIndex }
    val searchTab = searchTabIndex?.let { tabs.getOrNull(it) }
    val contentColor = if (dark) Color.White else Color(0xFF0A0A0A)
    val activeTabTint = if (dark) {
        lerp(MaterialTheme.colorScheme.primary, Color.White, 0.14f)
    } else {
        MaterialTheme.colorScheme.primary
    }

    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed && !visualConfig.reduceMotion) 1.06f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "collapsedTabPillScale",
    )

    val searchInteraction = remember { MutableInteractionSource() }
    val searchPressed by searchInteraction.collectIsPressedAsState()
    val searchScale by animateFloatAsState(
        targetValue = if (searchPressed && !visualConfig.reduceMotion) 1.06f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "collapsedSearchPillScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(OPTICAL_INLINE_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Left compact circular glass pill showing active tab icon (tap expands full bar)
        Box(
            modifier = Modifier
                .size(OPTICAL_INLINE_HEIGHT)
                .graphicsLayer {
                    scaleX = pillScale
                    scaleY = pillScale
                }
                .opticalGlassBackdropSurface(
                    shape = CircleShape,
                    preset = OpticalLensPreset.SELECTION_PILL,
                    hazeState = hazeState,
                    isLifted = pillPressed,
                )
                .clickable(
                    interactionSource = pillInteraction,
                    indication = null,
                    onClick = onExpandBar,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = activeTab.icon,
                contentDescription = activeTab.label,
                tint = activeTabTint,
                modifier = Modifier.size(24.dp),
            )
        }

        // 2. Center floating optical glass mini-player (or compact active tab label when idle)
        if (song != null) {
            OpticalFloatingMiniPlayer(
                song = song,
                isInline = true,
                isPlaying = isPlaying,
                isLoading = isLoading,
                hazeState = hazeState,
                controlsLocked = controlsLocked,
                dock = dock,
                pull = pull,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onExpand = onExpandPlayer,
                onBlockedControl = onBlockedControl,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        } else {
            val labelShape = remember { RoundedCornerShape(percent = 50) }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .opticalGlassBackdropSurface(
                        shape = labelShape,
                        preset = OpticalLensPreset.FLOATING_BAR,
                        hazeState = hazeState,
                    )
                    .clickable(onClick = onExpandBar)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = activeTab.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Right circular Search glass lens button (always accessible in collapsed mode, matching Zenith)
        if (searchTab != null && searchTabIndex != null) {
            Box(
                modifier = Modifier
                    .size(OPTICAL_INLINE_HEIGHT)
                    .graphicsLayer {
                        scaleX = searchScale
                        scaleY = searchScale
                    }
                    .opticalGlassBackdropSurface(
                        shape = CircleShape,
                        preset = OpticalLensPreset.FLOATING_BAR,
                        hazeState = hazeState,
                        isLifted = searchPressed,
                    )
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null,
                        onClick = { onSelectTab(searchTabIndex) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = searchTab.icon,
                    contentDescription = searchTab.label,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Floating crystal optical glass mini-player pill used in both expanded and scroll-collapsed
 * states under Theme 2 (`AppVisualTheme.LIQUID_GLASS`), with Zenith elastic press swell.
 */
@Composable
private fun OpticalFloatingMiniPlayer(
    song: Song,
    isInline: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    hazeState: HazeState,
    controlsLocked: Boolean,
    dock: PlayerDock?,
    pull: MiniPlayerPull?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    onBlockedControl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val dark = visualConfig.darkTheme
    val haptics = rememberHaptics()
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val contentColor = if (dark) Color.White else Color(0xFF0A0A0A)
    val secondaryColor = contentColor.copy(alpha = 0.68f)

    val pressInteraction = remember { MutableInteractionSource() }
    val pressed by pressInteraction.collectIsPressedAsState()
    // Zenith GlassNowPlaying press swell (`1.04f` when touched, critically damped spring)
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !visualConfig.reduceMotion) 1.035f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "opticalMiniPressScale",
    )

    val showsPicture = song.isVideo && MusicOnlyPlayback.showsPicture(song.videoId)
    val artSize = if (isInline) 34.dp else 40.dp
    val artWidth by animateDpAsState(
        targetValue = if (showsPicture && !VideoThumbnails.square) (artSize * 1.6f) else artSize,
        label = "opticalMiniArtWidth",
    )

    Box(
        modifier = modifier
            .height(if (isInline) OPTICAL_INLINE_HEIGHT else OPTICAL_MINI_HEIGHT)
            .miniPlayerGestures(
                pull = pull,
                onNext = {
                    haptics.play(Haptic.SkipNext)
                    onNext()
                },
                onPrevious = {
                    haptics.play(Haptic.SkipPrevious)
                    onPrevious()
                },
                locked = controlsLocked,
                onBlocked = onBlockedControl,
            )
            .graphicsLayer {
                if (dock != null && !visualConfig.reduceMotion) {
                    val open = dock.openFraction().coerceIn(0f, 1f)
                    val morphT = (open / 0.28f).coerceIn(0f, 1f)
                    alpha = 1f - morphT
                    translationY = -14.dp.toPx() * morphT
                    scaleX = lerp(pressScale, 1.04f, morphT)
                    scaleY = lerp(pressScale, 1.06f, morphT)
                } else {
                    val factor = if (dock?.attached == true) 1f else pressScale
                    scaleX = factor
                    scaleY = factor
                }
            }
            .opticalGlassBackdropSurface(
                shape = pillShape,
                preset = OpticalLensPreset.FLOATING_BAR,
                hazeState = hazeState,
                isLifted = pressed || isInline,
            )
            .clickable(
                interactionSource = pressInteraction,
                indication = null,
                onClick = onExpand,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isInline) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = artWidth, height = artSize)
                    .playerDockArt(dock, OPTICAL_ART_CORNER)
                    .clip(RoundedCornerShape(OPTICAL_ART_CORNER))
                    .thumbnailBorder(RoundedCornerShape(OPTICAL_ART_CORNER))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = rememberRemoteArtworkUrl(song)?.artworkAt(ROW_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showsPicture) {
                    AndroidMusicVideo(
                        videoId = song.videoId,
                        fit = false,
                        onRenderedChanged = {},
                        modifier = Modifier.fillMaxSize(),
                        priority = 0,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            TrackTextSwitch(song, Modifier.weight(1f)) { currentSong ->
                Column {
                    ExplicitSongTitle(
                        song = currentSong,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = if (isInline) 13.sp else 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = contentColor,
                        badgeColor = secondaryColor,
                        fadeOverflow = true,
                    )
                    if (!isInline) {
                        FadingLine(
                            text = currentSong.artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = secondaryColor,
                        )
                    }
                }
            }

            if (isLoading) {
                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                    modifier = Modifier.size(if (isInline) 34.dp else 38.dp),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                        tint = contentColor,
                        modifier = Modifier.size(if (isInline) 24.dp else 29.dp),
                    )
                }
            }

            if (!isInline) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    },
                    enabled = !controlsLocked,
                    modifier = Modifier.size(38.dp),
                ) {
                    MiniPlayerNextGlyph(
                        tint = contentColor.copy(alpha = if (controlsLocked) 0.32f else 1f),
                    )
                }
            }
        }
    }
}
