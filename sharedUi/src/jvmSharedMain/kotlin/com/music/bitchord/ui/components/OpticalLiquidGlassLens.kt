package com.music.bitchord.ui.components

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Optical tuning presets for Theme 2 (`AppVisualTheme.LIQUID_GLASS`) surfaces.
 *
 * Each preset keeps the center crystal-clear (avoiding muddy opaque gray boxes) while
 * concentrating convex refraction, chromatic dispersion, beveled top/bottom specular
 * highlights, and subtle inner rim depth along the curved perimeter.
 */
enum class OpticalLensPreset {
    /** Floating navigation capsule and floating mini-player container. */
    FLOATING_BAR,

    /** Elevated interactive selection lens pill sliding over tabs. */
    SELECTION_PILL,

    /** Contextual popovers and frosted menus (`IosMenu`, `FrostedMenus`). */
    MENU_PANEL,

    /** Main player floating glass capsules and circular controls. */
    PLAYER_CONTROL,
}

@Immutable
internal data class OpticalLensParams(
    val refractionDepthDp: Dp,
    val refractionStrengthPx: Float,
    val chromaticAberration: Float,
    val specularTopAlphaLight: Float,
    val specularTopAlphaDark: Float,
    val specularBottomAlphaLight: Float,
    val specularBottomAlphaDark: Float,
    val innerShadowAlpha: Float,
    val crystalTintAlphaLight: Float,
    val crystalTintAlphaDark: Float,
    val rimStrokeDp: Dp,
)

internal fun opticalLensParamsFor(preset: OpticalLensPreset, elevated: Boolean): OpticalLensParams {
    val liftBoost = if (elevated) 1.35f else 1f
    return when (preset) {
        OpticalLensPreset.FLOATING_BAR -> OpticalLensParams(
            refractionDepthDp = 16.dp,
            refractionStrengthPx = 11f * liftBoost,
            chromaticAberration = 0.28f * liftBoost,
            specularTopAlphaLight = 0.78f,
            specularTopAlphaDark = 0.44f,
            specularBottomAlphaLight = 0.30f,
            specularBottomAlphaDark = 0.18f,
            innerShadowAlpha = 0.14f,
            crystalTintAlphaLight = 0.16f,
            crystalTintAlphaDark = 0.14f,
            rimStrokeDp = 1.dp,
        )

        OpticalLensPreset.SELECTION_PILL -> OpticalLensParams(
            refractionDepthDp = 18.dp,
            refractionStrengthPx = 15f * liftBoost,
            chromaticAberration = 0.42f * liftBoost,
            specularTopAlphaLight = 0.90f,
            specularTopAlphaDark = 0.58f,
            specularBottomAlphaLight = 0.38f,
            specularBottomAlphaDark = 0.24f,
            innerShadowAlpha = 0.16f,
            crystalTintAlphaLight = if (elevated) 0.22f else 0.18f,
            crystalTintAlphaDark = if (elevated) 0.18f else 0.13f,
            rimStrokeDp = 1.15.dp,
        )

        OpticalLensPreset.MENU_PANEL -> OpticalLensParams(
            refractionDepthDp = 14.dp,
            refractionStrengthPx = 8f * liftBoost,
            chromaticAberration = 0.20f * liftBoost,
            specularTopAlphaLight = 0.72f,
            specularTopAlphaDark = 0.36f,
            specularBottomAlphaLight = 0.24f,
            specularBottomAlphaDark = 0.14f,
            innerShadowAlpha = 0.12f,
            crystalTintAlphaLight = 0.10f,
            crystalTintAlphaDark = 0.08f,
            rimStrokeDp = 0.9.dp,
        )

        OpticalLensPreset.PLAYER_CONTROL -> OpticalLensParams(
            refractionDepthDp = 12.dp,
            refractionStrengthPx = 9f * liftBoost,
            chromaticAberration = 0.24f * liftBoost,
            specularTopAlphaLight = 0.56f,
            specularTopAlphaDark = 0.46f,
            specularBottomAlphaLight = 0.22f,
            specularBottomAlphaDark = 0.18f,
            innerShadowAlpha = 0.16f,
            crystalTintAlphaLight = 0.12f,
            crystalTintAlphaDark = 0.11f,
            rimStrokeDp = 0.85.dp,
        )
    }
}

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) optical convex lens modifier.
 *
 * - **Zero-cost isolation:** When `LocalSoundChordVisualConfig.current.visualTheme` is
 *   `EDITORIAL_MINIMAL`, this immediately returns `this` without creating any
 *   `RuntimeShader`, `RenderEffect`, `Haze`, or extra draw layers.
 * - **Android 13+ (API 33+):** Applies an AGSL `RuntimeShader` convex lens `RenderEffect`
 *   with perimeter curvature refraction, subtle RGB chromatic aberration, and crystal-clear
 *   center passthrough.
 * - **Android 10–12 (API 29–32) & Desktop JVM:** Falls back gracefully to the lightweight
 *   crystal translucent glaze + beveled top/bottom specular highlights + soft inner rim shadow.
 * - **Reduce motion:** Scales down dynamic lens distortion while retaining crisp glass bevels.
 */
@Composable
fun Modifier.opticalLiquidGlassLens(
    shape: CornerBasedShape,
    preset: OpticalLensPreset = OpticalLensPreset.FLOATING_BAR,
    refractionScale: Float = 1f,
    elevated: Boolean = false,
    tintOverride: Color? = null,
    enableRuntimeLens: Boolean = true,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.isLiquidGlass) return this

    val params = remember(preset, elevated) { opticalLensParamsFor(preset, elevated) }
    val motionScale = if (visualConfig.reduceMotion) 0.35f else 1f
    val effectiveRefraction = (refractionScale * motionScale).coerceIn(0f, 2f)
    val dark = visualConfig.darkTheme
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val crystalTint = tintOverride ?: if (dark) {
        Color.White.copy(alpha = params.crystalTintAlphaDark)
    } else {
        Color.White.copy(alpha = params.crystalTintAlphaLight)
    }
    val topSpecular = Color.White.copy(
        alpha = (if (dark) params.specularTopAlphaDark else params.specularTopAlphaLight) *
            if (elevated) 1.12f else 1f,
    )
    val bottomSpecular = Color.White.copy(
        alpha = if (dark) params.specularBottomAlphaDark else params.specularBottomAlphaLight,
    )
    val innerShadow = Color.Black.copy(
        alpha = if (dark) params.innerShadowAlpha * 1.4f else params.innerShadowAlpha,
    )
    val refractionDepthPx = with(density) { params.refractionDepthDp.toPx() }
    val rimStrokePx = with(density) { params.rimStrokeDp.toPx() }

    val lensEffectModifier = if (enableRuntimeLens && effectiveRefraction > 0.01f) {
        Modifier.platformOpticalConvexLensEffect(
            shape = shape,
            layoutDirection = layoutDirection,
            refractionDepthPx = refractionDepthPx,
            refractionStrengthPx = params.refractionStrengthPx * effectiveRefraction,
            chromaticAberration = params.chromaticAberration * effectiveRefraction,
            specularIntensity = if (dark) 0.24f else 0.34f,
        )
    } else {
        Modifier
    }

    return this
        .clip(shape)
        .then(lensEffectModifier)
        .drawWithContent {
            // 1. Crystal-clear glaze (no muddy gray slab)
            drawRect(color = crystalTint)

            // 2. Content inside the lens
            drawContent()

            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@drawWithContent

            val maxR = minOf(w, h) * 0.5f
            val cornerR = resolveAverageCornerRadiusPx(shape, size, this, layoutDirection)
                .coerceIn(0f, maxR)
            val cr = CornerRadius(cornerR, cornerR)

            // 3. Soft internal rim shadow for optical glass thickness
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1.0f to innerShadow,
                ),
                cornerRadius = cr,
            )

            // 4. Subtle top internal convex specular sheen (light entering from above)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to topSpecular.copy(alpha = topSpecular.alpha * 0.22f),
                    0.26f to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
                cornerRadius = cr,
            )

            // 5. Beveled outer perimeter specular highlight (crisp top rim + softer bottom bounce)
            val halfStroke = rimStrokePx * 0.5f
            val insetSize = Size(
                (w - rimStrokePx).coerceAtLeast(0f),
                (h - rimStrokePx).coerceAtLeast(0f),
            )
            val insetRadius = CornerRadius(
                (cornerR - halfStroke).coerceAtLeast(0f),
                (cornerR - halfStroke).coerceAtLeast(0f),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to topSpecular,
                    0.32f to topSpecular.copy(alpha = topSpecular.alpha * 0.22f),
                    0.68f to bottomSpecular.copy(alpha = bottomSpecular.alpha * 0.18f),
                    1.0f to bottomSpecular,
                ),
                topLeft = Offset(halfStroke, halfStroke),
                size = insetSize,
                cornerRadius = insetRadius,
                style = Stroke(width = rimStrokePx),
            )
        }
}

private fun resolveAverageCornerRadiusPx(
    shape: CornerBasedShape,
    size: Size,
    density: androidx.compose.ui.unit.Density,
    layoutDirection: LayoutDirection,
): Float {
    val tl = shape.topStart.toPx(size, density)
    val tr = shape.topEnd.toPx(size, density)
    val br = shape.bottomEnd.toPx(size, density)
    val bl = shape.bottomStart.toPx(size, density)
    val avg = (tl + tr + br + bl) * 0.25f
    return if (layoutDirection == LayoutDirection.Ltr || layoutDirection == LayoutDirection.Rtl) avg else avg
}

/**
 * Platform-specific optical convex lens `RenderEffect` (AGSL `RuntimeShader` on Android 13+,
 * lightweight no-op fallback on Android 10–12 and Desktop JVM).
 */
@Composable
internal expect fun Modifier.platformOpticalConvexLensEffect(
    shape: CornerBasedShape,
    layoutDirection: LayoutDirection,
    refractionDepthPx: Float,
    refractionStrengthPx: Float,
    chromaticAberration: Float,
    specularIntensity: Float,
): Modifier
