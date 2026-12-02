package com.music.bitchord.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig

/**
 * Zenith's floating circular Liquid Glass disc surface for player lyrics controls.
 *
 * Samples the live scrolling lyrics recorded via [lyricsGlassSource] so lyrics text
 * bends cleanly through the narrow circular glass rim, with subtle specular edge and
 * jelly press physics ([glassJelly]).
 *
 * Strictly active only when [AppVisualTheme.LIQUID_GLASS] is selected, glass is
 * supported on the device, and Reduce Dynamic Blur is off. Returns `null` otherwise
 * (ensuring 0% GPU shader/backdrop cost under [AppVisualTheme.EDITORIAL_MINIMAL]).
 */
@Composable
fun lyricsGlassDiscSurface(active: Boolean, source: Backdrop): Modifier? {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS) return null
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    if (!LocalLiquidGlassEnabled.current || !isGlassSupported() || reduceDynamicBlur) return null
    val tint = Color.White.copy(alpha = if (active) 0.24f else 0.14f)
    return Modifier
        .glassJelly()
        .liquidGlass(
            shape = CircleShape,
            surfaceTint = tint,
            refract = !glassPerformance,
            source = source,
            // Narrow ~9dp refraction band on a 34dp circle keeps the icon crystal-clear
            // in the center while visibly bending lyrics along the curved rim.
            refractionWidthScale = 0.375f,
            refractionAmountScale = 0.72f,
            blurScaleOverride = 0.45f,
            shadowAlphaScale = 0.65f,
            highlightAlpha = if (active) 0.95f else 0.80f,
        )
}

/**
 * Records the lyrics list into [backdrop] so sibling [lyricsGlassDiscSurface] buttons
 * refract scrolling lyrics behind them. No-op when [AppVisualTheme.LIQUID_GLASS] is off.
 */
@Composable
fun lyricsGlassSource(content: Modifier, backdrop: LayerBackdrop): Modifier {
    val visualConfig = LocalSoundChordVisualConfig.current
    if (visualConfig.visualTheme != AppVisualTheme.LIQUID_GLASS) return content
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    if (!LocalLiquidGlassEnabled.current || !isGlassSupported() || reduceDynamicBlur) return content
    return content.layerBackdrop(backdrop)
}
