/*
 * The glass rendering itself is Kyant0/backdrop (Apache-2.0), vendored at
 * [com.music.bitchord.ui.components.backdrop] — see that package for the
 * upstream attribution. This file is the integration glue, adapted from
 * EchoMusicApp/Echo-Music's GlassEffectConfig/Modifier.liquidGlass
 * (GPL-3.0), cut down from Echo's full per-component/vibrancy-slider config
 * to the single on/off switch BitChord exposes in Settings. It is used by the
 * floating nav bar and, while enabled, the app-wide floating top controls.
 */
package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BlurQuality
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.highlight.HighlightElement
import com.music.bitchord.ui.components.backdrop.internal.ShapeProvider
import com.music.bitchord.ui.components.backdrop.shadow.InnerShadow
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LiquidGlassClarity
import com.music.bitchord.ui.theme.TINTED_BORDER_WIDTH
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** The backdrop content (app UI) that a liquid glass surface samples from. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { error("No AppBackdrop provided") }

/**
 * Where a [liquidGlass] surface composed under it also records the glass it
 * draws — the sampled, blurred and tinted backdrop, without its rim or shadow —
 * so a lens above it can refract that surface rather than the page behind it.
 * The tab bar's travelling selection pill is the one reader; see
 * [com.music.bitchord.ui.components.floatingtabbar.GlassSelectionPill].
 */
internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

/**
 * The backdrop blur pipeline requires [android.graphics.RenderEffect] on a
 * [android.graphics.RenderNode], available from Android 12 (API 31).
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

/** Zenith-calibrated defaults (GlassPreset.DEFAULT & GlassBarLayout.DEFAULT). */
private const val VIBRANCY = 1f
private const val BLUR_RADIUS_DP = 10f
private const val LENS_HEIGHT = 0.5f
private const val LENS_AMOUNT = 0.5f
private const val LENS_MAX_DP = 48f
private const val SURFACE_OPACITY = 0.30f

/**
 * Resolution fraction the glass surface records and processes its backdrop at.
 *
 * A third, which is what Echo's `glassResolutionScale` comes to at this blur
 * radius. It was briefly raised to a half while the sharp-text bug was being
 * chased — wrongly, as it turned out: the cause was a transparent backdrop, not
 * the resample (see MainActivity's `paintBackdrop`). A third is nine times fewer
 * pixels than full resolution through the colour matrix, the blur and the lens
 * shader, on as many as six surfaces at once in the middle of a fold, and the
 * blur is what hides the upscale.
 */
private const val GLASS_RESOLUTION_SCALE = 0.33f

/**
 * The blur and resolution under [AppSettings.glassPerformance]. With no lens to
 * bend what is behind it, the frost alone has to break up a page's text, so it
 * is twice the radius — and that wider blur hides a smaller recording, which
 * takes the surface from about 11% of its pixels to about 6%.
 */
private const val FROST_BLUR_RADIUS_DP = 16f
private const val FROST_RESOLUTION_SCALE = 0.25f

/**
 * The hairline along a bar's edge, and what stands in for the glass rim
 * wherever the glass itself is not drawn.
 *
 * A surface filled with the theme's own `surface` colour has no edge of its own
 * against a dark page — it is the same near-black the page is. The glass gets
 * its edge from [Highlight], and this is that edge for everything that does not.
 */
internal val GLASS_EDGE_WIDTH = 0.5.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.10f)

/**
 * Icon and label colour for content sitting on a glass surface.
 *
 * Glass shows whatever is behind it rather than the theme's surface colour, so
 * the usual onSurface greys have nothing dependable to sit against. Pure black
 * or white off the theme's luminance is the only tint that holds against
 * arbitrary artwork, and it is what Echo's own glass nav bar uses.
 */
@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

/**
 * Selected-tab indicator colour for a glass surface: white in both themes.
 *
 * In light theme that is the inverse of [glassContentColor], a bright lift
 * behind a dark glyph. In dark theme it is a faint white lift over the bar's
 * dark glass rather than a black scrim pressed into it — the selected tab is
 * raised out of the bar, as on iOS, not sunk.
 */
@Composable
fun glassIndicatorColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.White.copy(alpha = LIGHT_INDICATOR_OPACITY)
    } else {
        Color.White.copy(alpha = DARK_INDICATOR_OPACITY)
    }

/** The selected tab's pill in dark theme, a step whiter than the bar. */
private const val DARK_INDICATOR_OPACITY = 0.24f

/** The selected tab's pill in light theme (Zenith default). */
private const val LIGHT_INDICATOR_OPACITY = 0.65f

/**
 * A lightweight visual match for liquid glass over a stable background.
 *
 * This keeps the same translucent tint, directional highlight and hairline as
 * [liquidGlass], but intentionally performs no backdrop capture, blur, lens
 * refraction or shadow rendering. When Liquid Glass is disabled or unsupported,
 * [fallbackColor] preserves the control's existing filled appearance.
 */
@Composable
fun Modifier.lightweightLiquidGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.isTintedGlass && LocalLiquidGlassEnabled.current) {
        return clip(shape)
            .background(visualConfig.tintedControlSurface, shape)
            .border(TINTED_BORDER_WIDTH, visualConfig.tintedControlBorder, shape)
    }
    val blurEnabled by AppSettings.blurEnabled.collectAsStateWithLifecycle()
    val elementBlur by AppSettings.elementBlur.collectAsStateWithLifecycle()
    val useGlass = LocalLiquidGlassEnabled.current && blurEnabled && elementBlur && isGlassSupported()
    val glassTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val shapeProvider = ShapeProvider { shape }

    return clip(shape)
        .background(
            color = if (useGlass) glassTint.copy(alpha = SURFACE_OPACITY) else fallbackColor,
            shape = shape,
        )
        .then(
            if (useGlass) {
                HighlightElement(
                    shapeProvider = shapeProvider,
                    highlight = { Highlight.Default },
                )
            } else {
                Modifier
            },
        )
        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

/**
 * Just the rim of liquid glass — the directional [Highlight] that catches the
 * light along a glass edge — for a control that keeps its own fill.
 *
 * Over a flat, stable page the blur and lens of [liquidGlass] would sample a
 * single colour and change nothing a reader could see; the rim is the part
 * that reads as glass. No backdrop capture, so it costs a stroke. Nothing at
 * all while Liquid Glass is off or unsupported.
 */
@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.glassChromeEnabled || !LocalLiquidGlassEnabled.current || !isGlassSupported()) return this
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    return then(
        HighlightElement(
            shapeProvider = shapeProvider,
            highlight = { Highlight.Default },
        ),
    )
}

/**
 * Renders this composable as a liquid glass surface sampling [LocalAppBackdrop]:
 * vibrancy, blur and lens refraction, then a theme-adaptive surface tint (light
 * glass on light theme, dark on dark). Returns the receiver unchanged on devices
 * without RenderEffect support — callers should still gate on [isGlassSupported]
 * to fall back to the regular Haze treatment there.
 *
 * Under "reduce dynamic blur" the surface is filled solid instead, which is what
 * that setting promises everywhere else in the app. It is checked here rather
 * than at each call site so there is one answer to it: [MainActivity] also stops
 * recording the backdrop layer when it is on, and a surface that still tried to
 * sample would be sampling a layer nothing is drawing into.
 *
 * Under [AppSettings.glassPerformance] the lens goes and the blur frosts instead,
 * for phones that can't spare the refraction shader. The vibrancy, tint, rim and
 * shadow are the same either way.
 *
 * [shape] is restricted to [CornerBasedShape] because the backdrop's lens effect
 * throws for any other shape type.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    /** Drawn over the glass in place of the theme's default tint, when set. */
    surfaceTint: Color? = null,
    /** False keeps blur, tint and specular rim without bending what sits behind. */
    refract: Boolean = true,
    /** Optional backdrop sampled instead of [LocalAppBackdrop] (e.g., lyrics list behind discs). */
    source: Backdrop? = null,
    /** 1 = default bevel edge; larger widens rim refraction and adds a soft inner glow. */
    edgeDepth: Float = 1f,
    /** Scales lens refraction band width (useful on compact 34dp discs). */
    refractionWidthScale: Float = 1f,
    /** Scales lens refraction displacement amount. */
    refractionAmountScale: Float = 1f,
    /** Optional explicit blur scale overriding clarity preset blur. */
    blurScaleOverride: Float? = null,
    /** Scales outer shadow opacity (e.g., 0f disables outer drop shadow). */
    shadowAlphaScale: Float = 1f,
    /** Specular rim highlight alpha multiplier. */
    highlightAlpha: Float = 1f,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.isTintedGlass) {
        return clip(shape)
            .background(visualConfig.tintedBarSurface, shape)
            .border(TINTED_BORDER_WIDTH, visualConfig.tintedBarBorder, shape)
    }
    if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS || !visualConfig.glassChromeEnabled) {
        return background(visualConfig.solidBarSurface, shape)
            .border(0.5.dp, visualConfig.solidBarBorder, shape)
    }
    if (!isGlassSupported()) return this
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val blurEnabled by AppSettings.blurEnabled.collectAsStateWithLifecycle()
    if (reduceDynamicBlur || !blurEnabled) {
        return background(MaterialTheme.colorScheme.surface, shape)
            .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
    }
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val blurQuality by AppSettings.blurQuality.collectAsStateWithLifecycle()
    val blurStrengthPx by AppSettings.blurStrengthPx.collectAsStateWithLifecycle()
    val clarity = visualConfig.glassClarity
    val backdrop = source ?: LocalAppBackdrop.current
    val exportedBackdrop = if (source == null) LocalGlassExport.current else null
    val density = LocalDensity.current
    val resolutionScale = when {
        glassPerformance -> FROST_RESOLUTION_SCALE
        blurQuality == BlurQuality.LOW -> minOf(clarity.resolutionScale, 0.45f)
        else -> clarity.resolutionScale
    }
    val blurRadiusDp = if (glassPerformance) FROST_BLUR_RADIUS_DP else BLUR_RADIUS_DP
    val blurFactor = blurScaleOverride ?: if (glassPerformance) 1f else clarity.blurScale
    val strengthScale = (blurStrengthPx / 25f).coerceIn(0.4f, 2f)
    val blurPx = with(density) { blurRadiusDp.dp.toPx() } * resolutionScale * blurFactor * strengthScale
    val edgeBoost = edgeDepth.coerceAtLeast(1f)
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } *
        resolutionScale * edgeBoost * refractionWidthScale
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } *
        resolutionScale * clarity.lensScale * (1f + (edgeBoost - 1f) * 0.5f) * refractionAmountScale
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val themeTint = if (isLightTheme) {
        Color(0xFFF2F2F7)
    } else {
        Color(0xFF121212)
    }
    val calibratedAlpha = (SURFACE_OPACITY * clarity.tintScale).coerceIn(0.08f, 0.72f)
    val surfaceTintColor = surfaceTint
        ?: themeTint.copy(alpha = if (isLightTheme) maxOf(calibratedAlpha, 0.52f) else calibratedAlpha)
    val edgeColor = if (isLightTheme) {
        Color.Black.copy(alpha = 0.12f)
    } else {
        GLASS_EDGE_COLOR
    }
    val highlightSpec = remember(edgeBoost, highlightAlpha) {
        val rimWidth = Highlight.Default.width * (1f + (edgeBoost - 1f) * 0.6f)
        Highlight.Default.copy(
            width = rimWidth,
            blurRadius = rimWidth / 2f,
            alpha = highlightAlpha.coerceIn(0f, 1f),
        )
    }
    val innerGlow = remember(edgeBoost, isLightTheme) {
        if (edgeBoost > 1f) {
            InnerShadow(
                radius = 8.dp,
                offset = DpOffset(0.dp, 0.dp),
                color = Color.White.copy(alpha = if (isLightTheme) 0.30f else 0.12f),
            )
        } else {
            null
        }
    }
    val shadowSpec = remember(isLightTheme, shadowAlphaScale) {
        val alpha = ((if (isLightTheme) 0.16f else 0.10f) * shadowAlphaScale).coerceIn(0f, 1f)
        if (alpha <= 0.001f) null else Shadow.Default.copy(color = Color.Black.copy(alpha = alpha))
    }

    val chromaticStrength = if (visualConfig.reduceMotion) 0f else maxOf(clarity.chromaticStrength, 0.16f)
    val saturation = if (glassPerformance) 1.15f else clarity.saturation
    val shapeLambda = remember(shape) { { shape } }
    val effectsBlock = remember<com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit>(
        saturation,
        blurPx,
        glassPerformance,
        refract,
        lensHeightPx,
        lensAmountPx,
        chromaticStrength,
    ) {
        {
            colorControls(saturation = saturation)
            if (blurPx > 0.1f) {
                blur(blurPx)
            }
            if (!glassPerformance && refract && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = chromaticStrength > 0f,
                    chromaticStrength = chromaticStrength,
                )
            }
        }
    }
    val highlightBlock = remember(highlightSpec) { { highlightSpec } }
    val shadowBlock = remember(shadowSpec) { { shadowSpec } }
    val innerShadowBlock = remember(innerGlow) { innerGlow?.let { glow -> { glow } } }
    val onDrawSurfaceBlock = remember<DrawScope.() -> Unit>(surfaceTintColor) {
        { drawRect(color = surfaceTintColor, size = size) }
    }

    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeLambda,
        effects = effectsBlock,
        highlight = highlightBlock,
        shadow = shadowBlock,
        innerShadow = innerShadowBlock,
        onDrawSurface = onDrawSurfaceBlock,
        exportedBackdrop = exportedBackdrop,
        backdropScale = resolutionScale,
    ).border(GLASS_EDGE_WIDTH, edgeColor, shape)
}

/**
 * Zenith-calibrated crystal glass bar surface (`GlassPreset.DEFAULT` + `edgeDepth = 1.9f`)
 * exclusively for [AppVisualTheme.LIQUID_GLASS] floating capsules (mini-player, bottom nav
 * pill, and circular search button):
 * - Smoked translucent crystal interior (`0.28` dark / `0.58` light) with crisp subtle blur (`0.66x`)
 * - Perimeter AGSL refraction (`refractionWidthScale = 0.36f * 1.9f`, `refractionAmountScale = 0.99f`)
 *   and subtle chromatic sheen on curved corners (Android 13+)
 * - Top/bottom beveled specular rim highlight + soft white inner glass glow
 * - Zero layout/animation changes and 0% GPU shaders under [AppVisualTheme.EDITORIAL_MINIMAL].
 */
@Composable
fun Modifier.zenithGlassBarSurface(shape: CornerBasedShape): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.isTintedGlass) return liquidGlass(shape)
    if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS || !visualConfig.glassChromeEnabled) {
        return background(visualConfig.solidBarSurface, shape)
            .border(0.5.dp, visualConfig.solidBarBorder, shape)
    }
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val blurEnabled by AppSettings.blurEnabled.collectAsStateWithLifecycle()
    if (reduceDynamicBlur || !blurEnabled || !isGlassSupported()) {
        return background(MaterialTheme.colorScheme.surface, shape)
            .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
    }
    val clarity = visualConfig.glassClarity
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val smokedTint = if (isLight) {
        Color(0xFFF2F2F7).copy(alpha = (0.58f * clarity.tintScale).coerceIn(0.32f, 0.72f))
    } else {
        Color(0xFF121216).copy(alpha = (0.28f * clarity.tintScale).coerceIn(0.14f, 0.42f))
    }
    val barBlurScale = (0.66f * (clarity.blurScale / LiquidGlassClarity.BALANCED.blurScale))
        .coerceIn(0.20f, 1.0f)
    val topSpec = Color.White.copy(alpha = if (isLight) 0.72f else 0.42f)
    val bottomSpec = Color.White.copy(alpha = if (isLight) 0.30f else 0.16f)

    return this
        .liquidGlass(
            shape = shape,
            surfaceTint = smokedTint,
            edgeDepth = 1.9f,
            refractionWidthScale = 0.36f,
            refractionAmountScale = 0.99f,
            blurScaleOverride = barBlurScale,
            shadowAlphaScale = if (isLight) 1.0f else 1.68f,
            highlightAlpha = if (isLight) 1.0f else 0.62f,
        )
        .drawWithCache {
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
            val bevelBrush = Brush.verticalGradient(
                0.0f to topSpec,
                0.28f to topSpec.copy(alpha = topSpec.alpha * 0.16f),
                0.72f to bottomSpec.copy(alpha = bottomSpec.alpha * 0.14f),
                1.0f to bottomSpec,
            )
            val strokeTopLeft = Offset(half, half)
            val strokeSize = Size((w - strokePx).coerceAtLeast(0f), (h - strokePx).coerceAtLeast(0f))
            val cornerRadius = CornerRadius(insetR, insetR)
            val strokeStyle = Stroke(width = strokePx)
            onDrawWithContent {
                drawContent()
                drawRoundRect(
                    brush = bevelBrush,
                    topLeft = strokeTopLeft,
                    size = strokeSize,
                    cornerRadius = cornerRadius,
                    style = strokeStyle,
                )
            }
        }
}
