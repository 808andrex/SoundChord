package com.music.bitchord.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize

/**
 * Android AGSL convex optical lens shader (API 33+ / Android 13+):
 *
 * - Uses an exact rounded-rectangle signed-distance field (`sdRoundedRect`) so pills,
 *   circles, and rounded panels refract uniformly along their actual curved silhouette.
 * - Keeps the center crystal-clear (`-sd >= refractionDepth`) with zero opaque blur mud.
 * - Bends light near the rim via a convex spherical lens curvature profile (`convexCurve`)
 *   and applies subtle RGB chromatic dispersion along the outer bevel.
 */
private const val OPTICAL_CONVEX_LENS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float4 cornerRadii;
uniform float refractionDepth;
uniform float refractionStrength;
uniform float chromaticAberration;
uniform float specularIntensity;

float radiusAt(float2 p, float4 radii) {
    float2 r = (p.x > 0.0) ? radii.xy : radii.zw;
    return (p.y > 0.0) ? r.x : r.y;
}

float sdRoundedRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 gradRoundedRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + r;
    float2 g;
    if (q.x > 0.0 && q.y > 0.0) {
        g = normalize(q);
    } else if (q.x > q.y) {
        g = float2(1.0, 0.0);
    } else {
        g = float2(0.0, 1.0);
    }
    float2 s = float2((p.x >= 0.0) ? 1.0 : -1.0, (p.y >= 0.0) ? 1.0 : -1.0);
    return g * s;
}

float convexCurve(float t) {
    float c = clamp(t, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - c * c));
}

half4 main(float2 coord) {
    float2 halfSize = resolution * 0.5;
    float2 p = coord - halfSize;
    float r = radiusAt(p, cornerRadii);
    float sd = sdRoundedRect(p, halfSize, r);

    // Crystal-clear center passthrough (zero muddying in the optical core)
    if (refractionDepth <= 0.5 || -sd >= refractionDepth) {
        return content.eval(coord);
    }

    float edgeDist = clamp(-sd / refractionDepth, 0.0, 1.0);
    float bend = convexCurve(1.0 - edgeDist) * refractionStrength;
    float2 normal = gradRoundedRect(p, halfSize, min(r * 1.25, min(halfSize.x, halfSize.y)));
    float2 radial = (length(p) > 0.001) ? normalize(p) : float2(0.0, 0.0);
    float2 refractDir = normalize(normal + radial * 0.25);

    float2 baseUv = clamp(coord - refractDir * bend, float2(0.0), resolution);

    // Subtle chromatic dispersion concentrated on the curved rim
    float dispScale = chromaticAberration * (1.0 - edgeDist) * (1.0 - edgeDist);
    float2 dispOffset = refractDir * (bend * 0.22 * dispScale);

    half4 sampleR = content.eval(clamp(baseUv + dispOffset, float2(0.0), resolution));
    half4 sampleG = content.eval(baseUv);
    half4 sampleB = content.eval(clamp(baseUv - dispOffset, float2(0.0), resolution));

    half4 color = half4(sampleR.r, sampleG.g, sampleB.b, sampleG.a);

    // Directional optical Fresnel bevel highlight (stronger top-left specular, softer bottom bounce)
    float fresnel = pow(1.0 - edgeDist, 2.2);
    float lightDir = clamp(-refractDir.y * 0.72 - refractDir.x * 0.28, 0.0, 1.0);
    float bounceDir = clamp(refractDir.y * 0.55 + refractDir.x * 0.20, 0.0, 1.0);
    float sheen = fresnel * specularIntensity * (lightDir * 0.85 + bounceDir * 0.30);

    color.rgb = clamp(color.rgb + half3(sheen), half3(0.0), half3(1.0));
    return color;
}
"""

@Composable
internal actual fun Modifier.platformOpticalConvexLensEffect(
    shape: CornerBasedShape,
    layoutDirection: LayoutDirection,
    refractionDepthPx: Float,
    refractionStrengthPx: Float,
    chromaticAberration: Float,
    specularIntensity: Float,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        // Android 10–12 lightweight fallback: zero RuntimeShader overhead; crystal bevels still draw cleanly.
        return this
    }
    return this.android13OpticalConvexLens(
        shape = shape,
        layoutDirection = layoutDirection,
        refractionDepthPx = refractionDepthPx,
        refractionStrengthPx = refractionStrengthPx,
        chromaticAberration = chromaticAberration,
        specularIntensity = specularIntensity,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.android13OpticalConvexLens(
    shape: CornerBasedShape,
    layoutDirection: LayoutDirection,
    refractionDepthPx: Float,
    refractionStrengthPx: Float,
    chromaticAberration: Float,
    specularIntensity: Float,
): Modifier {
    val density = LocalDensity.current
    var measuredSize by remember { mutableStateOf(Size.Zero) }
    val shader = remember {
        runCatching { RuntimeShader(OPTICAL_CONVEX_LENS_AGSL) }.getOrNull()
    } ?: return this

    val renderEffect = remember(
        shader,
        measuredSize,
        shape,
        layoutDirection,
        refractionDepthPx,
        refractionStrengthPx,
        chromaticAberration,
        specularIntensity,
    ) {
        if (measuredSize.width <= 1f || measuredSize.height <= 1f) {
            null
        } else {
            val maxR = minOf(measuredSize.width, measuredSize.height) * 0.5f
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val topLeft = (if (isLtr) shape.topStart else shape.topEnd).toPx(measuredSize, density).coerceAtMost(maxR)
            val topRight = (if (isLtr) shape.topEnd else shape.topStart).toPx(measuredSize, density).coerceAtMost(maxR)
            val bottomRight = (if (isLtr) shape.bottomEnd else shape.bottomStart).toPx(measuredSize, density).coerceAtMost(maxR)
            val bottomLeft = (if (isLtr) shape.bottomStart else shape.bottomEnd).toPx(measuredSize, density).coerceAtMost(maxR)

            // Order matches radiusAt(p, radii): (bottomRight, topRight, bottomLeft, topLeft)
            shader.setFloatUniform("resolution", measuredSize.width, measuredSize.height)
            shader.setFloatUniform("cornerRadii", bottomRight, topRight, bottomLeft, topLeft)
            shader.setFloatUniform(
                "refractionDepth",
                refractionDepthPx.coerceAtMost(maxR * 0.85f),
            )
            shader.setFloatUniform("refractionStrength", refractionStrengthPx)
            shader.setFloatUniform("chromaticAberration", chromaticAberration)
            shader.setFloatUniform("specularIntensity", specularIntensity)
            RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }

    return this
        .onSizeChanged { measuredSize = it.toSize() }
        .graphicsLayer {
            this.renderEffect = renderEffect
            clip = true
        }
}
