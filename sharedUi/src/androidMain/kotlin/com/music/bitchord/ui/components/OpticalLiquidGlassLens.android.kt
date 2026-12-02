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
 * Android AGSL dual-state convex optical lens shader (API 33+ / Android 13+),
 * calibrated after Zenith's Kyant0/backdrop optical refraction & spectral dispersion:
 *
 * - Exact rounded-rectangle SDF (`sdRoundedRect`) for uniform perimeter curvature.
 * - Crystal-clear center passthrough (`-sd >= refractionDepth`) with zero gray blur mud.
 * - Smoothly interpolates between resting edge curvature (`liftProgress = 0`,
 *   `restRefraction = 0.45f`) and lifted/dragging lens refraction (`liftProgress = 1`,
 *   `liftedRefraction = 1.0f`) with subtle perimeter spectral dispersion (7-band Zenith curve).
 * - Directional Fresnel top/bottom specular bevel highlight built directly in the shader.
 */
private const val OPTICAL_CONVEX_LENS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float4 cornerRadii;
uniform float refractionDepth;
uniform float refractionStrength;
uniform float chromaticAberration;
uniform float specularIntensity;
uniform float liftProgress;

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

    // Crystal-clear optical core: zero blur muddying in the center
    if (refractionDepth <= 0.5 || -sd >= refractionDepth) {
        return content.eval(coord);
    }

    float edgeDist = clamp(-sd / refractionDepth, 0.0, 1.0);
    float bend = convexCurve(1.0 - edgeDist) * refractionStrength;
    float2 normal = gradRoundedRect(p, halfSize, min(r * 1.4, min(halfSize.x, halfSize.y)));
    float2 radial = (length(p) > 0.001) ? normalize(p) : float2(0.0, 0.0);
    float depthMix = mix(0.28, 0.55, clamp(liftProgress, 0.0, 1.0));
    float2 refractDir = normalize(normal + radial * depthMix);

    float2 baseUv = clamp(coord - refractDir * bend, float2(0.0), resolution);

    // Zenith-calibrated perimeter spectral chromatic dispersion (strongest when lifted)
    float cornerFactor = abs((p.x * p.y) / max(halfSize.x * halfSize.y, 1.0));
    float dispScale = chromaticAberration * (1.0 - edgeDist) * (0.45 + 0.55 * cornerFactor);
    half4 color;
    if (dispScale > 0.004) {
        float2 disp = refractDir * (bend * 0.28 * dispScale);
        color = half4(0.0);
        half4 red = content.eval(clamp(baseUv + disp, float2(0.0), resolution));
        half4 orange = content.eval(clamp(baseUv + disp * (2.0 / 3.0), float2(0.0), resolution));
        half4 yellow = content.eval(clamp(baseUv + disp * (1.0 / 3.0), float2(0.0), resolution));
        half4 green = content.eval(baseUv);
        half4 cyan = content.eval(clamp(baseUv - disp * (1.0 / 3.0), float2(0.0), resolution));
        half4 blue = content.eval(clamp(baseUv - disp * (2.0 / 3.0), float2(0.0), resolution));
        half4 purple = content.eval(clamp(baseUv - disp, float2(0.0), resolution));

        color.r = (red.r + orange.r + yellow.r) / 3.5 + purple.r / 7.0;
        color.g = (yellow.g + green.g + cyan.g) / 3.5 + orange.g / 7.0;
        color.b = (cyan.b + blue.b + purple.b) / 3.0;
        color.a = (red.a + orange.a + yellow.a + green.a + cyan.a + blue.a + purple.a) / 7.0;
    } else {
        color = content.eval(baseUv);
    }

    // Directional optical Fresnel bevel highlight (crisp top rim + soft bottom bounce)
    float fresnel = pow(1.0 - edgeDist, mix(2.3, 1.85, clamp(liftProgress, 0.0, 1.0)));
    float lightDir = clamp(-refractDir.y * 0.74 - refractDir.x * 0.26, 0.0, 1.0);
    float bounceDir = clamp(refractDir.y * 0.58 + refractDir.x * 0.20, 0.0, 1.0);
    float sheen = fresnel * specularIntensity * (lightDir * 0.88 + bounceDir * 0.34);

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
    liftProgress: Float,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        // Android 10–12 lightweight fallback: zero RuntimeShader crash; crystal bevels,
        // inner depth shadow, and dual-state elevation still render cleanly in drawWithContent.
        return this
    }
    return this.android13OpticalConvexLens(
        shape = shape,
        layoutDirection = layoutDirection,
        refractionDepthPx = refractionDepthPx,
        refractionStrengthPx = refractionStrengthPx,
        chromaticAberration = chromaticAberration,
        specularIntensity = specularIntensity,
        liftProgress = liftProgress,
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
    liftProgress: Float,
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
        liftProgress,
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
            shader.setFloatUniform("liftProgress", liftProgress.coerceIn(0f, 1f))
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
