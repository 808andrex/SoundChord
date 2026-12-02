package com.music.bitchord.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.MusicOnlyPlayback
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.player.AndroidMusicVideo
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.abs
import kotlin.math.roundToInt

private const val OPTICAL_BACKDROP_SCALE = 0.35f
private val OPTICAL_BAR_HEIGHT = 64.dp
private val OPTICAL_INLINE_HEIGHT = 54.dp
private val OPTICAL_MINI_HEIGHT = 56.dp
private val OPTICAL_ART_CORNER = 10.dp

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) optical glass surface modifier bridging
 * Android 12+ live backdrop refraction (`LocalAppBackdrop` + AGSL convex lens dispersion on
 * Android 13+) with `:sharedUi`'s beveled specular rim & inner shadow (`opticalLiquidGlassLens`),
 * plus a clean lightweight fallback on Android 10–11.
 *
 * Strictly returns `this` when `EDITORIAL_MINIMAL` is active (zero GPU overhead).
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.opticalGlassBackdropSurface(
    shape: CornerBasedShape,
    preset: OpticalLensPreset = OpticalLensPreset.FLOATING_BAR,
    hazeState: HazeState? = null,
    elevated: Boolean = false,
    refractionScale: Float = 1f,
    castShadow: Boolean = true,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.isLiquidGlass) return this

    val dark = visualConfig.darkTheme
    val reduceMotion = visualConfig.reduceMotion
    val density = LocalDensity.current
    val effectiveScale = (refractionScale * if (reduceMotion) 0.35f else 1f).coerceIn(0f, 2f)

    // Crystal-clear center tint (avoids muddy opaque gray slabs)
    val surfaceTint = when (preset) {
        OpticalLensPreset.FLOATING_BAR -> if (dark) {
            Color(0xFF141418).copy(alpha = 0.28f)
        } else {
            Color.White.copy(alpha = 0.24f)
        }

        OpticalLensPreset.SELECTION_PILL -> if (dark) {
            Color.White.copy(alpha = if (elevated) 0.16f else 0.12f)
        } else {
            Color.White.copy(alpha = if (elevated) 0.56f else 0.46f)
        }

        OpticalLensPreset.MENU_PANEL -> if (dark) {
            Color(0xFF16161B).copy(alpha = 0.42f)
        } else {
            Color.White.copy(alpha = 0.48f)
        }

        OpticalLensPreset.PLAYER_CONTROL -> if (dark) {
            Color.White.copy(alpha = 0.12f)
        } else {
            Color.White.copy(alpha = 0.22f)
        }
    }

    val baseSurface = if (visualConfig.glassChromeEnabled && isGlassSupported()) {
        val backdrop = LocalAppBackdrop.current
        val blurDp = when (preset) {
            OpticalLensPreset.FLOATING_BAR -> 5.5f
            OpticalLensPreset.SELECTION_PILL -> if (elevated) 3.0f else 4.5f
            OpticalLensPreset.MENU_PANEL -> 16f
            OpticalLensPreset.PLAYER_CONTROL -> 6f
        }
        val blurPx = with(density) { blurDp.dp.toPx() } * OPTICAL_BACKDROP_SCALE
        val lensHeightPx = with(density) { (if (elevated) 22f else 16f).dp.toPx() } * OPTICAL_BACKDROP_SCALE
        val lensAmountPx = with(density) {
            ((if (elevated) 24f else 15f) * effectiveScale).dp.toPx()
        } * OPTICAL_BACKDROP_SCALE

        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                colorControls(saturation = if (dark) 1.35f else 1.45f)
                blur(blurPx)
                if (effectiveScale > 0.05f) {
                    lens(
                        refractionHeight = lensHeightPx,
                        refractionAmount = lensAmountPx,
                        depthEffect = true,
                        chromaticAberration = !reduceMotion && preset != OpticalLensPreset.MENU_PANEL,
                    )
                }
            },
            highlight = null,
            shadow = if (castShadow) {
                {
                    Shadow(
                        radius = if (elevated) 18.dp else 14.dp,
                        color = Color.Black.copy(alpha = if (dark) 0.32f else 0.14f),
                    )
                }
            } else {
                null
            },
            onDrawSurface = { drawRect(surfaceTint) },
            backdropScale = OPTICAL_BACKDROP_SCALE,
        )
    } else {
        // Lightweight Android 10–11 fallback: zero RenderEffect crash, crisp translucent crystal glaze
        val fallbackShadow = if (castShadow) {
            Modifier.shadow(
                elevation = if (elevated) 14.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.16f),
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
        this
            .then(fallbackShadow)
            .clip(shape)
            .then(hazeModifier)
            .background(surfaceTint, shape)
    }

    // Layer sharedUi beveled specular highlights + soft internal rim shadow (foreground text stays crisp)
    return baseSurface.opticalLiquidGlassLens(
        shape = shape,
        preset = preset,
        refractionScale = refractionScale,
        elevated = elevated,
        tintOverride = Color.Transparent,
        enableRuntimeLens = false,
    )
}

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) floating bottom navigation & mini-player bar
 * (Ticket #109).
 *
 * Features:
 * - Floating crystal optical glass capsule with beveled specular rims and AGSL lens refraction.
 * - Elastic draggable optical selection lens pill (`pointerInput` + spring inertia): pressing and
 *   dragging across tabs lifts the lens, stretches it with momentum, magnifies the hovered icon,
 *   and snaps cleanly into the destination tab on release.
 * - Collapse while scrolling (`scrollConnection.isInline`): scrolling down smoothly compacts the
 *   navigation bar into a compact side pill alongside the floating glass mini-player; scrolling up
 *   or tapping the compact side pill expands the full bar again.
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
    val isInline = scrollConnection.isInline
    val reduceMotion = visualConfig.reduceMotion

    Box(
        modifier = modifier
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = isInline,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.94f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
                        )) togetherWith (
                        fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                            scaleOut(
                                targetScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = tween(150, easing = FastOutSlowInEasing),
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
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Expanded floating optical glass navigation capsule with elastic horizontal drag & lifted
 * optical lens selection pill.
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
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val pillShape = remember { RoundedCornerShape(percent = 50) }

    // High-contrast ink over the illuminated optical lens: pure #FFFFFF in dark glass,
    // deep #0A0A0A over the bright white lens in light glass (avoids dark red on specular glare).
    val contentColor = if (dark) Color.White else Color(0xFF0A0A0A)
    val selectedColor = if (dark) Color.White else Color(0xFF0A0A0A)
    val unselectedColor = contentColor.copy(alpha = if (dark) 0.62f else 0.56f)

    var trackSize by remember { mutableStateOf(IntSize.Zero) }
    var isHolding by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFractionIndex by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var lastHapticTab by remember { mutableIntStateOf(selectedIndex) }

    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentTabsCount by rememberUpdatedState(tabs.size)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentOnActiveTabTap by rememberUpdatedState(onActiveTabTap)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)

    val safeSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val targetIndexFloat = if (isDragging) dragFractionIndex else safeSelected.toFloat()

    val elasticSpec = if (reduceMotion) {
        snap<Float>()
    } else {
        spring(dampingRatio = 0.68f, stiffness = 340f)
    }

    val animatedIndex by animateFloatAsState(
        targetValue = targetIndexFloat,
        animationSpec = elasticSpec,
        label = "opticalLensTabIndex",
    )

    // Elevation lift when finger holds or lens travels between tabs
    val travelLag = abs(targetIndexFloat - animatedIndex).coerceIn(0f, 1.5f)
    val lensLifted = !reduceMotion && (isHolding || isDragging || travelLag > 0.06f)
    val liftProgress by animateFloatAsState(
        targetValue = if (lensLifted) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "opticalLensLift",
    )

    // Horizontal elastic stretch with subtle vertical squash driven by motion inertia
    val rawStretch = if (reduceMotion) 0f else (travelLag * 0.20f + if (isDragging) 0.06f else 0f).coerceIn(0f, 0.24f)
    val stretch by animateFloatAsState(
        targetValue = rawStretch,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.64f, stiffness = 360f),
        label = "opticalLensStretch",
    )

    val hoveredIndex = animatedIndex.roundToInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .height(OPTICAL_BAR_HEIGHT)
            .opticalGlassBackdropSurface(
                shape = pillShape,
                preset = OpticalLensPreset.FLOATING_BAR,
                hazeState = hazeState,
                elevated = false,
                refractionScale = 1f,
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
                    lastHapticTab = currentSelected

                    var lastX = startX
                    var movedBeyondSlop = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            // Finger lifted: commit tapped or dragged tab
                            val finalTab = if (movedBeyondSlop) {
                                (lastX / step).toInt().coerceIn(0, count - 1)
                            } else {
                                initialTab
                            }
                            isHolding = false
                            isDragging = false
                            if (finalTab == currentSelected) {
                                haptics.play(Haptic.Select)
                                currentOnActiveTabTap()
                            } else {
                                haptics.play(Haptic.Select)
                                currentOnTabSelected(finalTab)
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
                            lastX = currentX
                            val continuous = ((currentX - step * 0.5f) / step)
                                .coerceIn(-0.12f, (count - 1) + 0.12f)
                            dragFractionIndex = continuous
                            val overTab = (currentX / step).toInt().coerceIn(0, count - 1)
                            if (overTab != lastHapticTab) {
                                lastHapticTab = overTab
                                haptics.play(Haptic.Tick)
                            }
                        }
                    }
                    isHolding = false
                    isDragging = false
                }
            },
    ) {
        val count = tabs.size.coerceAtLeast(1)
        val tabWidthPx = if (trackSize.width > 0) trackSize.width.toFloat() / count.toFloat() else 0f
        val tabWidthDp = with(density) { tabWidthPx.toDp() }

        // Travelling optical selection lens pill (with AGSL convex refraction on Android 13+)
        if (tabWidthPx > 0f) {
            Box(
                modifier = Modifier
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * tabWidthPx
                        scaleX = 1f + stretch + (liftProgress * 0.05f)
                        scaleY = (1f - stretch * 0.42f) + (liftProgress * 0.08f)
                    }
                    .opticalLiquidGlassLens(
                        shape = pillShape,
                        preset = OpticalLensPreset.SELECTION_PILL,
                        refractionScale = 1f + liftProgress * 0.55f,
                        elevated = lensLifted,
                        tintOverride = if (dark) {
                            Color.White.copy(alpha = 0.14f + liftProgress * 0.06f)
                        } else {
                            Color.White.copy(alpha = 0.52f + liftProgress * 0.14f)
                        },
                        enableRuntimeLens = true,
                    ),
            )
        }

        // Crisp foreground tab icons + labels (magnifies slightly under the moving lens)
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
                        isHighlighted && (isHolding || isDragging) -> 1.15f
                        isHighlighted -> 1.04f
                        else -> 0.96f
                    },
                    animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.66f, stiffness = 380f),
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

/**
 * Compact collapsed state while scrolling down (`Collapsed while scrolling`):
 * a compact side glass pill with the active tab icon (tap to expand) beside the compact
 * floating glass mini-player (or Search circle if nothing is playing).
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
    val activeTabTint = if (dark) Color.White else Color(0xFF0A0A0A)

    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed && !visualConfig.reduceMotion) 0.92f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "collapsedTabPillScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(OPTICAL_INLINE_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Left compact active-tab glass pill: tap expands full bottom bar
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
                    elevated = true,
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

        if (song != null) {
            // Compact floating optical glass mini-player alongside the side pill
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
            // Compact label pill when idle + optional quick Search lens circle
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

            if (searchTab != null && searchTabIndex != null) {
                Box(
                    modifier = Modifier
                        .size(OPTICAL_INLINE_HEIGHT)
                        .opticalGlassBackdropSurface(
                            shape = CircleShape,
                            preset = OpticalLensPreset.FLOATING_BAR,
                            hazeState = hazeState,
                        )
                        .clickable { onSelectTab(searchTabIndex) },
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
}

/**
 * Floating crystal optical glass mini-player pill used in both expanded and scroll-collapsed
 * states under Theme 2 (`AppVisualTheme.LIQUID_GLASS`).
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
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !visualConfig.reduceMotion) 0.98f else 1f,
        animationSpec = if (visualConfig.reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 400f),
        label = "opticalMiniPressScale",
    )

    val showsPicture = song.isVideo && MusicOnlyPlayback.showsPicture(song.videoId)
    val artSize = if (isInline) 36.dp else 40.dp
    val artWidth by animateDpAsState(
        targetValue = if (showsPicture && !VideoThumbnails.square) (artSize * 1.6f) else artSize,
        label = "opticalMiniArtWidth",
    )

    Box(
        modifier = modifier
            .height(if (isInline) OPTICAL_INLINE_HEIGHT else OPTICAL_MINI_HEIGHT)
            .miniPlayerGestures(
                pull = pull,
                onNext = onNext,
                onPrevious = onPrevious,
                locked = controlsLocked,
                onBlocked = onBlockedControl,
            )
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .opticalGlassBackdropSurface(
                shape = pillShape,
                preset = OpticalLensPreset.FLOATING_BAR,
                hazeState = hazeState,
                elevated = isInline,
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
                            fontSize = if (isInline) 13.5.sp else 14.5.sp,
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
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                        tint = contentColor,
                        modifier = Modifier.size(if (isInline) 26.dp else 29.dp),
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
