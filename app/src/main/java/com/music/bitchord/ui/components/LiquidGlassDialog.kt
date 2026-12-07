package com.music.bitchord.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.FLOATING_DIALOG_CORNER
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.theme.TINTED_BORDER_WIDTH
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/** Curved iOS 26 / Zenith modal glass corner radius used exclusively in [AppVisualTheme.LIQUID_GLASS]. */
internal val LIQUID_DIALOG_CORNER = FLOATING_DIALOG_CORNER

/**
 * Returns the canonical modal dialog shape for the active visual theme:
 * - [AppVisualTheme.LIQUID_GLASS]: `RoundedCornerShape(28.dp)` matching iOS-style glass popovers.
 * - [AppVisualTheme.EDITORIAL_MINIMAL]: crisp `RoundedCornerShape(fallbackCorner)`.
 */
@Composable
fun liquidGlassDialogShape(fallbackCorner: Dp = 14.dp): RoundedCornerShape {
    val visualConfig = LocalSoundChordVisualConfig.current
    val corner = if (visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS) {
        LIQUID_DIALOG_CORNER
    } else {
        fallbackCorner
    }
    return remember(corner) { RoundedCornerShape(corner) }
}

/**
 * Unified modal dialog & confirmation alert surface modifier for SoundChord:
 *
 * - **`AppVisualTheme.LIQUID_GLASS`:** Applies Zenith's optical crystal glass treatment matching
 *   contextual popovers (`FrostedLibrarySortMenu` / *Orden predeterminado*): dense smoked
 *   interior, curved-edge AGSL refraction & chromatic dispersion, soft inner depth, and crisp
 *   top/bottom beveled specular rim highlights.
 *   - When [inOwnWindow] is `false` (in-tree overlay in the Activity window), samples
 *     [LocalAppBackdrop] via [liquidGlass] on Android 12+ (or [opticalGlassBackdropSurface] on
 *     Android 10–11) for live frosted refraction of the content behind the dialog.
 *   - When [inOwnWindow] is `true` (separate Compose [Dialog] window), uses an opaque smoked
 *     crystal fill paired with [opticalLiquidGlassLens] (`OpticalLensPreset.MENU_PANEL`, lifted)
 *     and curved-corner prism bevels so cross-window coordinate mismatches never occur.
 * - **`AppVisualTheme.EDITORIAL_MINIMAL` (or reduced dynamic blur):** Zero shaders, zero Haze,
 *   zero LayerBackdrop — renders a crisp solid surface with a hairline `0.5.dp` border.
 */
@Composable
fun Modifier.liquidGlassDialogSurface(
    shape: CornerBasedShape,
    hazeState: HazeState? = null,
    inOwnWindow: Boolean = false,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS) {
        return this
            .clip(shape)
            .background(visualConfig.solidBarSurface, shape)
            .border(0.5.dp, visualConfig.solidBarBorder, shape)
    }

    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    if (visualConfig.isTintedGlass) {
        return this
            .clip(shape)
            .background(visualConfig.tintedBarSurface, shape)
            .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, shape)
    }

    if (!visualConfig.blurEnabled || reduceDynamicBlur) {
        val edgeColor = if (isLight) Color.Black.copy(alpha = 0.12f) else GLASS_EDGE_COLOR
        return this
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(GLASS_EDGE_WIDTH, edgeColor, shape)
    }

    val topSpec = Color.White.copy(alpha = if (isLight) 0.78f else 0.44f)
    val bottomSpec = Color.White.copy(alpha = if (isLight) 0.34f else 0.18f)
    val chromaticCool = Color(0xFF9EDBFF).copy(alpha = if (isLight) 0.16f else 0.15f)
    val chromaticWarm = Color(0xFFFFB5D8).copy(alpha = if (isLight) 0.14f else 0.13f)

    val bevelOverlay = Modifier.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val strokePx = 1.dp.toPx()
        val half = strokePx * 0.5f
        val maxR = minOf(w, h) * 0.5f
        val r = ((shape.topStart.toPx(size, this) + shape.bottomEnd.toPx(size, this)) * 0.5f)
            .coerceIn(0f, maxR)
        val insetR = (r - half).coerceAtLeast(0f)
        val strokeTopLeft = Offset(half, half)
        val strokeSize = Size((w - strokePx).coerceAtLeast(0f), (h - strokePx).coerceAtLeast(0f))
        val cornerRadius = CornerRadius(insetR, insetR)
        val bevelBrush = Brush.verticalGradient(
            0.0f to topSpec,
            0.24f to topSpec.copy(alpha = topSpec.alpha * 0.16f),
            0.76f to bottomSpec.copy(alpha = bottomSpec.alpha * 0.14f),
            1.0f to bottomSpec,
        )
        val chromaBrush = Brush.linearGradient(
            0.0f to chromaticCool,
            0.22f to Color.Transparent,
            0.78f to Color.Transparent,
            1.0f to chromaticWarm,
            start = Offset.Zero,
            end = Offset(w, h),
        )
        val bevelStroke = Stroke(width = strokePx)
        val chromaStroke = Stroke(width = strokePx * 1.15f)
        onDrawWithContent {
            drawContent()
            // Top & bottom beveled specular crystal rim (Zenith / iOS 26 signature)
            drawRoundRect(
                brush = bevelBrush,
                topLeft = strokeTopLeft,
                size = strokeSize,
                cornerRadius = cornerRadius,
                style = bevelStroke,
            )
            // Subtle curved-corner chromatic dispersion sheen along diagonal corners
            drawRoundRect(
                brush = chromaBrush,
                topLeft = strokeTopLeft,
                size = strokeSize,
                cornerRadius = cornerRadius,
                style = chromaStroke,
            )
        }
    }

    if (!inOwnWindow) {
        val smokedBackdropTint = if (isLight) {
            Color(0xFFF6F6FA)
        } else {
            Color(0xFF16161C)
        }
        val baseSurface = if (visualConfig.glassChromeEnabled && isGlassSupported()) {
            Modifier.liquidGlass(
                shape = shape,
                surfaceTint = smokedBackdropTint,
                edgeDepth = 1.65f,
                refractionWidthScale = 0.42f,
                refractionAmountScale = 0.90f,
                blurScaleOverride = 1.15f,
                shadowAlphaScale = if (isLight) 1.0f else 1.75f,
                highlightAlpha = if (isLight) 0.95f else 0.72f,
            )
        } else {
            // The lightweight backdrop fallback is capped at a translucent tint.
            // Modal text must remain isolated from bright content behind it, so
            // use the same opaque smoke fill and retain the shared bevel below.
            Modifier
                .clip(shape)
                .background(smokedBackdropTint, shape)
                .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
        }
        return this
            .then(baseSurface)
            .then(bevelOverlay)
    }

    // Own-window Dialog surface: smoked translucent crystal interior paired with
    // opticalLiquidGlassLens (beveled specular top/bottom rim, subtle curved-edge chromatic
    // shimmer, internal glass depth, and lifted shadow). `enableRuntimeLens = false` keeps
    // the dialog's own typography and hairline dividers 100% razor-sharp without self-refraction.
    // Dialog windows cannot sample the Activity's Haze backdrop. Keep the same
    // smoked tone as the in-tree alert, with a denser fill so screen content
    // behind a separate Dialog window cannot compete with its text.
    val ownWindowFill = if (isLight) Color(0xFFF6F6FA) else Color(0xFF16161C)
    return this
        .opticalLiquidGlassLens(
            shape = shape,
            preset = OpticalLensPreset.MENU_PANEL,
            isLifted = true,
            tintOverride = ownWindowFill,
            enableRuntimeLens = false,
            castLiftedShadow = true,
        )
}

/**
 * Canonical own-window modal dialog shell for SoundChord.
 *
 * Automatically renders with Zenith's optical crystal glass surface when
 * `LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.LIQUID_GLASS` and falls back
 * to a clean solid Editorial surface (0% shaders/Haze) under `AppVisualTheme.EDITORIAL_MINIMAL`.
 */
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    width: Dp = 270.dp,
    dismissOnClickOutside: Boolean = true,
    shape: CornerBasedShape? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedShape = shape ?: liquidGlassDialogShape()
    Dialog(
        onDismissRequest = { if (dismissOnClickOutside) onDismissRequest() },
        properties = DialogProperties(
            dismissOnBackPress = dismissOnClickOutside,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }

        val scope = rememberCoroutineScope()
        var closing by remember { mutableStateOf(false) }
        val pop = remember { Animatable(0.90f) }
        val fade = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            launch { fade.animateTo(1f, tween(160, easing = FastOutSlowInEasing)) }
            launch { pop.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 420f)) }
        }

        val closeWithAnimation: () -> Unit = {
            if (!closing && dismissOnClickOutside) {
                closing = true
                scope.launch {
                    launch { fade.animateTo(0f, tween(135, easing = FastOutLinearInEasing)) }
                    pop.animateTo(0.90f, tween(135, easing = FastOutSlowInEasing))
                    onDismissRequest()
                }
            }
        }

        BackHandler(enabled = !closing && dismissOnClickOutside) { closeWithAnimation() }

        val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
        val scrimColor = Color.Black.copy(alpha = if (lightTheme) 0.25f else 0.58f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(scrimColor.copy(alpha = scrimColor.alpha * fade.value.coerceIn(0f, 1f)))
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = { if (dismissOnClickOutside) closeWithAnimation() },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(width)
                    .graphicsLayer {
                        val s = pop.value.coerceAtLeast(0f)
                        scaleX = s
                        scaleY = s
                        alpha = fade.value.coerceIn(0f, 1f)
                    }
                    .liquidGlassDialogSurface(shape = resolvedShape, inOwnWindow = true)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {},
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

/** Fine `0.5.dp` translucent internal hairline divider matching iOS / Zenith dialog rules. */
@Composable
fun LiquidGlassDialogDivider(modifier: Modifier = Modifier) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isLight) 0.14f else 0.16f),
    )
}

/** Full-width `44.dp` iOS-style modal dialog action button with crisp contrast over glass. */
@Composable
fun LiquidGlassDialogButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val accentColor = when {
        destructive || emphasised -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val contentColor = if (enabled) accentColor else accentColor.copy(alpha = 0.38f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 17.sp,
                fontWeight = if (emphasised || destructive) FontWeight.W600 else FontWeight.Normal,
            ),
            color = contentColor,
        )
    }
}
