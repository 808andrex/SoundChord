package com.music.bitchord.ui.components

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.player.additiveChrome
import com.music.bitchord.ui.theme.LiquidGlassClarity
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.TINTED_BORDER_WIDTH
import com.music.bitchord.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.roundToInt

/**
 * The menu a *held* item lifts into, in the shape Apple Music uses: the item
 * itself pops out of its list, the page behind it blurs, and the actions hang
 * off it.
 *
 * What lifts is the item exactly as it was drawn — see [HeldItem] — so a
 * grid tile comes up as that tile and a search row as that row. It sits on a
 * frosted plate so it reads as picked up rather than pasted over the blur.
 *
 * Only a hold opens this. The ⋮ opens the same actions hung off itself instead
 * (see [IosMenuPopover]) — the button is already where the finger is, while a
 * hold on the item itself is a gesture about *that item*, answered by lifting
 * it. The ⋮ is left out of the lifted picture: see [leftOutOfHeldPicture].
 *
 * [item] and [held] come and go together: non-null while the menu is wanted,
 * null once anything has closed it. The last pair is kept here so the menu can
 * play its way back into the list after the caller has already let go of it.
 *
 * Both of the app's accessibility switches are honoured: "Reduce animation"
 * (or the system's animator scale at zero) turns the lift into a short fade
 * with nothing moving, and "Reduce dynamic blur" swaps the blurred page for a
 * plain dimming scrim, which is also the cost that setting exists to remove.
 */
@Composable
fun <T : Any> HeldContextMenu(
    item: T?,
    held: HeldItem?,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    /** Tapping the lifted item — open what it stands for. Null leaves it inert. */
    onPreviewClick: ((T) -> Unit)?,
    backdrop: Backdrop? = null,
    artworkUrlOf: (T) -> String? = { null },
    actions: @Composable (T) -> Unit,
) {
    val requested = if (item != null && held != null) item to held else null
    var last by remember { mutableStateOf<Pair<T, HeldItem>?>(null) }
    if (requested != null && requested != last) {
        SideEffect { last = requested }
    }
    val shown = requested ?: last ?: return
    val (menuItem, heldItem) = shown
    val open = requested != null

    val context = LocalContext.current
    val appReduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val systemAnimationsOff = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val reduceMotion = appReduceAnimation || systemAnimationsOff
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()

    val progress = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            progress.animateTo(
                1f,
                if (reduceMotion) {
                    tween(durationMillis = 140, easing = LinearEasing)
                } else {
                    // Under-damped on purpose: the small overshoot is the "pop"
                    // of the item coming off the page.
                    spring(dampingRatio = 0.72f, stiffness = 420f)
                },
            )
        } else {
            progress.animateTo(
                0f,
                tween(durationMillis = if (reduceMotion) 110 else 230, easing = FastOutSlowInEasing),
            )
            last = null
        }
    }

    BackHandler(enabled = open, onBack = onDismiss)

    val visualConfig = LocalSoundChordVisualConfig.current
    val clarity = visualConfig.glassClarity
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val plain by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val cardCorner = if (visualConfig.isLiquidGlass) LIQUID_MENU_CORNER else CARD_RADIUS
    val cardShape = RoundedCornerShape(cardCorner)
    val platePadding = 8.dp
    // The picture's corners run parallel to the plate's. It is taken inside
    // whatever clip the item had, so a card rounded by a parent comes up
    // square — and a square on a rounded plate reads as cut out of it.
    val pictureShape = RoundedCornerShape(cardCorner - platePadding)
    val cardSurfaceModifier = when {
        !visualConfig.isLiquidGlass -> Modifier
            .then(if (reduceMotion) Modifier else Modifier.shadow(20.dp, cardShape, clip = false))
            .clip(cardShape)
            .background(visualConfig.solidBarSurface, cardShape)
            .border(0.5.dp, visualConfig.solidBarBorder, cardShape)

        visualConfig.isTintedGlass -> Modifier
            .then(
                if (reduceMotion) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = 18.dp,
                        shape = cardShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.18f),
                        spotColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.18f),
                    )
                },
            )
            .clip(cardShape)
            .background(visualConfig.tintedBarSurface, cardShape)
            .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, cardShape)

        reduceDynamicBlur -> {
            val tintedFill = if (dark) {
                Color(0xFF18181E).copy(alpha = 0.92f)
            } else {
                Color(0xFFF4F4F8).copy(alpha = 0.92f)
            }
            val specularRim = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (!dark) 0.78f else 0.44f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = if (!dark) 0.24f else 0.18f),
                ),
            )
            Modifier
                .then(
                    if (reduceMotion) {
                        Modifier
                    } else {
                        Modifier.shadow(
                            elevation = 24.dp,
                            shape = cardShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = if (dark) 0.48f else 0.24f),
                            spotColor = Color.Black.copy(alpha = if (dark) 0.48f else 0.24f),
                        )
                    },
                )
                .clip(cardShape)
                .background(tintedFill, cardShape)
                .border(1.dp, specularRim, cardShape)
        }

        else -> {
            val glassFill = if (dark) {
                Color(0xFF18181E).copy(alpha = if (clarity == LiquidGlassClarity.CRYSTAL) 0.64f else 0.76f)
            } else {
                Color(0xFFF4F4F8).copy(alpha = if (clarity == LiquidGlassClarity.CRYSTAL) 0.70f else 0.80f)
            }
            Modifier
                .then(
                    if (reduceMotion) {
                        Modifier
                    } else {
                        Modifier.shadow(
                            elevation = 24.dp,
                            shape = cardShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = if (dark) 0.48f else 0.24f),
                            spotColor = Color.Black.copy(alpha = if (dark) 0.48f else 0.24f),
                        )
                    },
                )
                .clip(cardShape)
                .background(glassFill, cardShape)
                .opticalLiquidGlassLens(
                    shape = cardShape,
                    preset = OpticalLensPreset.MENU_PANEL,
                    isLifted = true,
                    tintOverride = Color.Transparent,
                    enableRuntimeLens = false,
                )
        }
    }

    val insets = WindowInsets.safeDrawing
    var overlayOffset by remember { mutableStateOf(Offset.Zero) }

    Layout(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOffset = it.positionInWindow() }
            // Once it is on its way out nothing on it answers any more — a
            // second tap on a row mid-exit would run its action twice.
            .then(if (open) Modifier else Modifier.pointerInput(Unit) { swallowAll() }),
        content = {
            // The page, pushed back behind a full-screen blurred dark veil +
            // subtle ambient artwork wash so the menu isolates cleanly over grids,
            // mini-player and bottom navigation.
            ContextMenuBackdrop(
                alphaProvider = { progress.value.coerceIn(0f, 1f) },
                backdrop = backdrop,
                hazeState = hazeState,
                artworkUrl = artworkUrlOf(menuItem),
                enabled = open,
                onDismiss = onDismiss,
            )
            // The held item, on its plate. Sized by the layout below to the
            // item's own bounds plus the plate's margin.
            Box(
                Modifier
                    .then(cardSurfaceModifier)
                    .pointerInput(Unit) {}
                    .then(
                        if (onPreviewClick != null) {
                            Modifier.clickable(enabled = open) { onPreviewClick(menuItem) }
                        } else {
                            Modifier
                        },
                    )
                    .padding(platePadding),
            ) {
                heldItem.image?.let { image ->
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize().clip(pictureShape),
                    )
                }
            }
            Column(
                Modifier
                    // Taps between rows land on the menu, not the scrim under it.
                    .pointerInput(Unit) {}
                    .iosMenuPanel(
                        translucent = true,
                        backdrop = backdrop,
                        hazeState = hazeState,
                        castsShadow = !reduceMotion,
                    )
                    .padding(vertical = 8.dp),
            ) {
                // Added onto the plate, on a dark one only: see [IosMenuPopover].
                Column(Modifier.additiveChrome(dark && !plain)) {
                    actions(menuItem)
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 12.dp.roundToPx()
        val gap = 10.dp.roundToPx()
        val pad = platePadding.roundToPx()
        val top = insets.getTop(this) + 8.dp.roundToPx()
        val bottom = height - insets.getBottom(this) - 8.dp.roundToPx()

        val backdrop = measurables[0].measure(Constraints.fixed(width, height))

        // The held item, in this layout's own coordinates.
        val itemBounds = heldItem.bounds.translate(-overlayOffset)
        // The plate at the item's own size, so at rest the picture on it is
        // pixel for pixel what was held; a full-width row is then scaled down
        // just enough for the plate to clear the screen edges.
        val plateW = (itemBounds.width.roundToInt() + pad * 2).coerceAtLeast(1)
        val plateH = (itemBounds.height.roundToInt() + pad * 2).coerceAtLeast(1)
        val card = measurables[1].measure(Constraints.fixed(plateW, plateH))
        val liftScale = ((width - margin * 2f) / plateW).coerceAtMost(1f)
        val visualW = plateW * liftScale
        val visualH = plateH * liftScale

        val menuWidth = (width - margin * 2).coerceAtMost(IosMenuWidth.roundToPx()).coerceAtLeast(0)
        val menuMaxHeight = (bottom - top - visualH.roundToInt() - gap).coerceAtLeast(0)
        val menu = measurables[2].measure(
            Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = menuMaxHeight),
        )

        // Where the lifted item rests. It stays where it was held whenever the
        // menu fits beside it; the menu goes below by preference and above
        // when the item is low on screen, and only when neither fits does the
        // item climb to make room.
        val visualLeft = (itemBounds.center.x - visualW / 2f)
            .coerceIn(margin.toFloat(), (width - margin - visualW).coerceAtLeast(margin.toFloat()))
        var visualTop = (itemBounds.center.y - visualH / 2f)
            .coerceIn(top.toFloat(), (bottom - visualH).coerceAtLeast(top.toFloat()))
        val menuBelow: Boolean
        when {
            visualTop + visualH + gap + menu.height <= bottom -> menuBelow = true
            visualTop - gap - menu.height >= top -> menuBelow = false
            else -> {
                menuBelow = true
                visualTop = (bottom - menu.height - gap - visualH).coerceAtLeast(top.toFloat())
            }
        }
        val visualCenterX = visualLeft + visualW / 2f
        val visualCenterY = visualTop + visualH / 2f

        // The menu hangs off the item's nearer edge: its start for an item on
        // the left of the screen, its end for one on the right — a grid's
        // right-hand column keeps its menu under itself.
        val alignEnd = visualCenterX > width / 2f
        val menuX = (if (alignEnd) visualLeft + visualW - menuWidth else visualLeft).roundToInt()
            .coerceIn(margin, (width - margin - menuWidth).coerceAtLeast(margin))
        val menuY = if (menuBelow) {
            (visualTop + visualH + gap).roundToInt()
        } else {
            (visualTop - gap - menu.height).roundToInt()
        }

        // The card is placed at its natural size and scaled about its centre,
        // so its centre is where the visual rectangle's is.
        val cardX = (visualCenterX - plateW / 2f).roundToInt()
        val cardY = (visualCenterY - plateH / 2f).roundToInt()
        // How far the card travels back to sit over what was held. At rest
        // in the list it is unscaled, so the picture lands exactly on the item.
        val fromDx = itemBounds.center.x - visualCenterX
        val fromDy = itemBounds.center.y - visualCenterY

        layout(width, height) {
            backdrop.place(0, 0)
            card.placeWithLayer(cardX, cardY) {
                val p = progress.value
                if (reduceMotion) {
                    scaleX = liftScale
                    scaleY = liftScale
                    alpha = p.coerceIn(0f, 1f)
                } else {
                    val scale = lerp(1f, liftScale, p)
                    scaleX = scale
                    scaleY = scale
                    translationX = lerp(fromDx, 0f, p)
                    translationY = lerp(fromDy, 0f, p)
                    // Quick, because it starts over the very item it copies:
                    // only the plate and shadow arriving are new.
                    alpha = (p * 3f).coerceIn(0f, 1f)
                }
            }
            menu.placeWithLayer(menuX, menuY) {
                val p = progress.value
                alpha = ((p - 0.1f) / 0.9f).coerceIn(0f, 1f)
                if (!reduceMotion) {
                    // Grows out of the corner nearest the item, and travels
                    // with it.
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (alignEnd) 1f else 0f,
                        pivotFractionY = if (menuBelow) 0f else 1f,
                    )
                    val scale = lerp(0.55f, 1f, p)
                    scaleX = scale
                    scaleY = scale
                    translationX = lerp(fromDx, 0f, p)
                    translationY = lerp(fromDy, 0f, p)
                }
            }
        }
    }
}

/**
 * Full-screen dark blurred backdrop with a subtle ambient artwork tint used by
 * [HeldContextMenu] and [IosMenuPopover] (`blurBackground = true`) to isolate
 * contextual menus above the grid, mini-player and bottom navigation bar.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun ContextMenuBackdrop(
    alphaProvider: () -> Float,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    artworkUrl: String?,
    enabled: Boolean,
    onDismiss: () -> Unit,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canBlur = visualConfig.isLiquidGlass && visualConfig.blurEnabled && !reduceDynamicBlur
    val useSnapshotBlur = canBlur && backdrop != null && isGlassSupported()
    val useHazeBlur = canBlur && !useSnapshotBlur && hazeState != null
    val resolvedArtworkUrl = artworkUrl?.takeIf { visualConfig.isLiquidGlass && it.isNotBlank() }
    val artworkPalette = rememberArtworkPalette(imageUrl = resolvedArtworkUrl, dark = true)
    val ambientWashColor = if (resolvedArtworkUrl == null) {
        Color.Transparent
    } else {
        artworkPalette.wash.copy(alpha = if (canBlur) 0.24f else 0.18f)
    }
    val scrimColor = when {
        canBlur && dark -> Color.Black.copy(alpha = 0.74f)
        canBlur -> Color.Black.copy(alpha = 0.72f)
        dark -> Color.Black.copy(alpha = 0.78f)
        else -> Color.Black.copy(alpha = 0.74f)
    }

    Box(
        Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onDismiss,
            ),
    ) {
        if (useSnapshotBlur && backdrop != null) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = alphaProvider() }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = {
                            colorControls(saturation = 1.20f)
                            blur(CONTEXT_BACKDROP_BLUR.toPx() * CONTEXT_BACKDROP_SCALE)
                        },
                        highlight = null,
                        shadow = null,
                        innerShadow = null,
                        backdropScale = CONTEXT_BACKDROP_SCALE,
                    ),
            )
        } else if (useHazeBlur && hazeState != null) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .optimizedHazeEffect(
                        state = hazeState,
                        style = HazeMaterials.ultraThin(MaterialTheme.colorScheme.background),
                    ) {
                        alpha = alphaProvider()
                    },
            )
        }

        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = alphaProvider() }
                .drawWithCache {
                    val ambientBrush = if (ambientWashColor.alpha > 0.001f && size.width > 0f && size.height > 0f) {
                        Brush.radialGradient(
                            colors = listOf(
                                ambientWashColor,
                                ambientWashColor.copy(alpha = ambientWashColor.alpha * 0.45f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.36f),
                            radius = maxOf(size.width, size.height) * 0.78f,
                        )
                    } else {
                        null
                    }
                    onDrawBehind {
                        drawRect(scrimColor)
                        if (ambientBrush != null) {
                            drawRect(ambientBrush)
                        }
                    }
                },
        )
    }
}

private val CONTEXT_BACKDROP_BLUR = 28.dp
private const val CONTEXT_BACKDROP_SCALE = 0.25f
private val CARD_RADIUS = 20.dp

private suspend fun PointerInputScope.swallowAll() {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}
