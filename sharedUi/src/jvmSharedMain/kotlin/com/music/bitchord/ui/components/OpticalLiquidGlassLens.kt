package com.music.bitchord.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.util.lerp
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Dual-state optical calibration constants ported from Zenith's Liquid Glass engine:
 * - Resting state (`isLifted = false`): subtle curved perimeter refraction (`0.45f`), 100%
 *   crystal-clear center, crisp top/bottom specular bevel, soft internal rim depth.
 * - Lifted/dragging state (`isLifted = true`): full edge refraction (`1.0f`), subtle spectral
 *   chromatic dispersion along the curved perimeter, elevated sheen, and soft diffused shadow.
 */
const val OPTICAL_REST_REFRACTION = 0.45f
const val OPTICAL_LIFTED_REFRACTION = 1.0f

/**
 * Optical tuning presets exclusively for Theme 2 (`AppVisualTheme.LIQUID_GLASS`).
 */
enum class OpticalLensPreset {
    /** Floating navigation capsule and floating mini-player container. */
    FLOATING_BAR,

    /** Elevated interactive selection lens pill sliding over tabs. */
    SELECTION_PILL,

    /** Contextual popovers and frosted menus (`IosMenu`, `FrostedMenus`, `AccountProfileSelector`). */
    MENU_PANEL,

    /** Main player floating glass capsules and circular controls. */
    PLAYER_CONTROL,
}

@Immutable
internal data class OpticalLensParams(
    val restRefractionDepthDp: Dp,
    val liftedRefractionDepthDp: Dp,
    val refractionStrengthPx: Float,
    val restChromaticAberration: Float,
    val liftedChromaticAberration: Float,
    val specularTopAlphaLight: Float,
    val specularTopAlphaDark: Float,
    val specularBottomAlphaLight: Float,
    val specularBottomAlphaDark: Float,
    val innerShadowAlpha: Float,
    val crystalTintAlphaLight: Float,
    val crystalTintAlphaDark: Float,
    val rimStrokeDp: Dp,
    val liftedShadowElevationDp: Dp,
)

internal fun opticalLensParamsFor(preset: OpticalLensPreset): OpticalLensParams = when (preset) {
    OpticalLensPreset.FLOATING_BAR -> OpticalLensParams(
        restRefractionDepthDp = 14.dp,
        liftedRefractionDepthDp = 19.dp,
        refractionStrengthPx = 14f,
        restChromaticAberration = 0.0f,
        liftedChromaticAberration = 0.22f,
        specularTopAlphaLight = 0.80f,
        specularTopAlphaDark = 0.46f,
        specularBottomAlphaLight = 0.30f,
        specularBottomAlphaDark = 0.20f,
        innerShadowAlpha = 0.14f,
        crystalTintAlphaLight = 0.0f,
        crystalTintAlphaDark = 0.0f,
        rimStrokeDp = 1.0.dp,
        liftedShadowElevationDp = 12.dp,
    )

    OpticalLensPreset.SELECTION_PILL -> OpticalLensParams(
        restRefractionDepthDp = 13.dp,
        liftedRefractionDepthDp = 19.dp,
        refractionStrengthPx = 20f,
        restChromaticAberration = 0.0f,
        liftedChromaticAberration = 0.34f,
        specularTopAlphaLight = 0.92f,
        specularTopAlphaDark = 0.62f,
        specularBottomAlphaLight = 0.40f,
        specularBottomAlphaDark = 0.28f,
        innerShadowAlpha = 0.16f,
        crystalTintAlphaLight = 0.0f,
        crystalTintAlphaDark = 0.0f,
        rimStrokeDp = 1.15.dp,
        liftedShadowElevationDp = 14.dp,
    )

    OpticalLensPreset.MENU_PANEL -> OpticalLensParams(
        restRefractionDepthDp = 14.dp,
        liftedRefractionDepthDp = 18.dp,
        refractionStrengthPx = 11f,
        restChromaticAberration = 0.0f,
        liftedChromaticAberration = 0.14f,
        specularTopAlphaLight = 0.74f,
        specularTopAlphaDark = 0.38f,
        specularBottomAlphaLight = 0.24f,
        specularBottomAlphaDark = 0.15f,
        innerShadowAlpha = 0.12f,
        crystalTintAlphaLight = 0.0f,
        crystalTintAlphaDark = 0.0f,
        rimStrokeDp = 0.95.dp,
        liftedShadowElevationDp = 16.dp,
    )

    OpticalLensPreset.PLAYER_CONTROL -> OpticalLensParams(
        restRefractionDepthDp = 11.dp,
        liftedRefractionDepthDp = 15.dp,
        refractionStrengthPx = 12f,
        restChromaticAberration = 0.0f,
        liftedChromaticAberration = 0.20f,
        specularTopAlphaLight = 0.60f,
        specularTopAlphaDark = 0.48f,
        specularBottomAlphaLight = 0.24f,
        specularBottomAlphaDark = 0.20f,
        innerShadowAlpha = 0.15f,
        crystalTintAlphaLight = 0.0f,
        crystalTintAlphaDark = 0.0f,
        rimStrokeDp = 0.90.dp,
        liftedShadowElevationDp = 10.dp,
    )
}

/**
 * Isolated Theme 2 (`AppVisualTheme.LIQUID_GLASS`) dual-state optical convex lens modifier.
 *
 * - **Zero-cost isolation:** When `LocalSoundChordVisualConfig.current.visualTheme` is
 *   `EDITORIAL_MINIMAL`, immediately returns `this` without allocating any `RuntimeShader`,
 *   `RenderEffect`, `Haze`, or extra draw layers.
 * - **Dual-state optical spring (`dampingRatio = 0.72f`, `stiffness = 360f`):**
 *   Smoothly interpolates between resting state (`isLifted = false`, `restRefraction = 0.45f`,
 *   crystal-clear 100% transparent core, crisp top/bottom bevel, soft inner rim shadow) and
 *   lifted/dragging state (`isLifted = true`, `liftedRefraction = 1.0f`, subtle perimeter chromatic
 *   aberration, heightened specular edge, and soft diffused elevation shadow).
 * - **Android 13+ (API 33+):** Runs the AGSL `RuntimeShader` convex lens `RenderEffect`.
 * - **Android 10–12 (API 29–32) & Desktop JVM:** Lightweight fallback with identical dual-state
 *   beveled highlights, inner depth, and diffused shadow without `RuntimeShader`.
 */
@Composable
fun Modifier.opticalLiquidGlassLens(
    shape: CornerBasedShape,
    preset: OpticalLensPreset = OpticalLensPreset.FLOATING_BAR,
    refractionScale: Float = 1f,
    isLifted: Boolean = false,
    elevated: Boolean = false,
    tintOverride: Color? = null,
    enableRuntimeLens: Boolean = true,
    castLiftedShadow: Boolean = false,
): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (!visualConfig.isLiquidGlass) return this

    val lifted = isLifted || elevated
    val reduceMotion = visualConfig.reduceMotion
    val clarity = visualConfig.glassClarity
    val dark = visualConfig.darkTheme
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val params = remember(preset) { opticalLensParamsFor(preset) }

    val liftProgress by animateFloatAsState(
        targetValue = if (lifted && !reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "opticalGlassLift",
    )

    val stateRefraction = lerp(OPTICAL_REST_REFRACTION, OPTICAL_LIFTED_REFRACTION, liftProgress)
    val motionScale = if (reduceMotion) 0.35f else 1f
    val effectiveRefraction = (refractionScale * stateRefraction * clarity.lensScale * motionScale)
        .coerceIn(0f, 2f)
    val chromaticStrength = lerp(
        params.restChromaticAberration,
        params.liftedChromaticAberration,
        liftProgress,
    ) * (clarity.chromaticStrength / 0.22f) * motionScale

    // Crystal-clear center core by default (zero opaque gray tint) unless caller explicitly tints
    val crystalTint = tintOverride ?: if (dark) {
        Color.White.copy(alpha = params.crystalTintAlphaDark)
    } else {
        Color.White.copy(alpha = params.crystalTintAlphaLight)
    }
    val topSpecularAlpha = (if (dark) params.specularTopAlphaDark else params.specularTopAlphaLight) *
        lerp(1f, 1.18f, liftProgress)
    val bottomSpecularAlpha = (if (dark) params.specularBottomAlphaDark else params.specularBottomAlphaLight) *
        lerp(1f, 1.25f, liftProgress)
    val topSpecular = Color.White.copy(alpha = topSpecularAlpha.coerceIn(0f, 1f))
    val bottomSpecular = Color.White.copy(alpha = bottomSpecularAlpha.coerceIn(0f, 1f))
    val innerShadow = Color.Black.copy(
        alpha = (if (dark) params.innerShadowAlpha * 1.45f else params.innerShadowAlpha) *
            lerp(0.88f, 1.25f, liftProgress),
    )

    val refractionDepthPx = with(density) {
        lerp(params.restRefractionDepthDp.toPx(), params.liftedRefractionDepthDp.toPx(), liftProgress)
    }
    val rimStrokePx = with(density) {
        params.rimStrokeDp.toPx() * lerp(1f, 1.18f, liftProgress)
    }

    val liftedShadowModifier = if (castLiftedShadow && liftProgress > 0.02f) {
        val shadowAlpha = (if (dark) 0.34f else 0.18f) * liftProgress
        Modifier.shadow(
            elevation = (params.liftedShadowElevationDp.value * liftProgress).dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = shadowAlpha),
            spotColor = Color.Black.copy(alpha = shadowAlpha),
        )
    } else {
        Modifier
    }

    val lensEffectModifier = if (enableRuntimeLens && effectiveRefraction > 0.01f) {
        Modifier.platformOpticalConvexLensEffect(
            shape = shape,
            layoutDirection = layoutDirection,
            refractionDepthPx = refractionDepthPx,
            refractionStrengthPx = params.refractionStrengthPx * effectiveRefraction,
            chromaticAberration = chromaticStrength,
            specularIntensity = (if (dark) 0.24f else 0.34f) * lerp(0.85f, 1.25f, liftProgress),
            liftProgress = liftProgress,
        )
    } else {
        Modifier
    }

    return this
        .then(liftedShadowModifier)
        .clip(shape)
        .then(lensEffectModifier)
        .drawWithContent {
            // 1. Optional ultra-clear tint (transparent by default so core stays 100% crystalline)
            if (crystalTint.alpha > 0.001f) {
                drawRect(color = crystalTint)
            }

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
                    0.70f to Color.Transparent,
                    1.0f to innerShadow,
                ),
                cornerRadius = cr,
            )

            // 4. Subtle top internal convex specular sheen (light refracting across top edge)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to topSpecular.copy(alpha = topSpecular.alpha * lerp(0.18f, 0.30f, liftProgress)),
                    0.26f to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
                cornerRadius = cr,
            )

            // 5. Subtle perimeter chromatic rim shimmer on Android 10–12 fallback when lifted
            if (liftProgress > 0.05f && chromaticStrength > 0.02f) {
                val chromaAlpha = (0.14f * liftProgress).coerceIn(0f, 0.20f)
                val chromaStroke = rimStrokePx * 1.4f
                val halfChroma = chromaStroke * 0.5f
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF7AD7FF).copy(alpha = chromaAlpha),
                            Color.Transparent,
                            Color(0xFFFFA6C9).copy(alpha = chromaAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    topLeft = Offset(halfChroma, halfChroma),
                    size = Size((w - chromaStroke).coerceAtLeast(0f), (h - chromaStroke).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(
                        (cornerR - halfChroma).coerceAtLeast(0f),
                        (cornerR - halfChroma).coerceAtLeast(0f),
                    ),
                    style = Stroke(width = chromaStroke),
                )
            }

            // 6. Beveled outer perimeter specular highlight (crisp top rim + softer bottom bounce)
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
                    0.30f to topSpecular.copy(alpha = topSpecular.alpha * 0.22f),
                    0.70f to bottomSpecular.copy(alpha = bottomSpecular.alpha * 0.18f),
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
    liftProgress: Float,
): Modifier
