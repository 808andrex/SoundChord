package com.music.bitchord.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * SoundChord's global visual rendering mode (Ticket #103).
 *
 * - [EDITORIAL_MINIMAL] (default): zero GPU Haze/blur/glass shader passes; clean solid
 *   surfaces (`#FFFFFF` light / `#000000` AMOLED dark) optimized for low-end devices.
 * - [LIQUID_GLASS]: glass/frosted chrome pipeline, preserving existing glass behavior
 *   until the optical AGSL engine arrives in Ticket #106.
 */
enum class AppVisualTheme {
    EDITORIAL_MINIMAL,
    LIQUID_GLASS,
}

/**
 * Calibrated clarity presets exclusively for [AppVisualTheme.LIQUID_GLASS],
 * ported from Zenith's `GlassClarity` & `GlassPreset.DEFAULT` tuning without exposing
 * dozens of technical sliders.
 *
 * Ignored completely under [AppVisualTheme.EDITORIAL_MINIMAL] (0% GPU blur/shader cost).
 */
enum class LiquidGlassClarity(
    val tintScale: Float,
    val blurScale: Float,
    val saturation: Float,
    val resolutionScale: Float,
    val lensScale: Float,
    val chromaticStrength: Float,
) {
    /** Crystal-clear optical glass: ultra-light blur, crisp curved refraction, zero gray mud. */
    CRYSTAL(
        tintScale = 0.55f,
        blurScale = 0.25f,
        saturation = 1.42f,
        resolutionScale = 0.38f,
        lensScale = 0.85f,
        chromaticStrength = 0.14f,
    ),

    /** Zenith-calibrated default balance between live backdrop refraction and legibility. */
    BALANCED(
        tintScale = 1.0f,
        blurScale = 0.72f,
        saturation = 1.50f,
        resolutionScale = 0.30f,
        lensScale = 1.0f,
        chromaticStrength = 0.22f,
    ),

    /** Richer frosted translucency for maximum contrast over bright/busy artwork. */
    FROSTED(
        tintScale = 3.0f,
        blurScale = 0f,
        saturation = 1.0f,
        resolutionScale = 0.25f,
        lensScale = 0f,
        chromaticStrength = 0f,
    ),
}

/**
 * Centralized visual & GPU performance configuration provided from the root theme
 * ([LocalSoundChordVisualConfig]).
 */
@Immutable
data class SoundChordVisualConfig(
    val visualTheme: AppVisualTheme = AppVisualTheme.EDITORIAL_MINIMAL,
    val darkTheme: Boolean = false,
    val reduceMotion: Boolean = false,
    val glassSupported: Boolean = false,
    val glassClarity: LiquidGlassClarity = LiquidGlassClarity.BALANCED,
) {
    /** Tintado is a solid tinted surface with a specular rim and no backdrop processing. */
    val isTintedGlass: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS && glassClarity == LiquidGlassClarity.FROSTED

    /** True when the zero-blur Editorial Minimal mode is active. */
    val isEditorialMinimal: Boolean
        get() = visualTheme == AppVisualTheme.EDITORIAL_MINIMAL

    /** True only when Liquid Glass is selected. */
    val isLiquidGlass: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS

    /**
     * Whether GPU Haze / backdrop blur passes are allowed to register and execute.
     * Always `false` under [AppVisualTheme.EDITORIAL_MINIMAL] so zero GPU blur nodes are created.
     */
    val blurEnabled: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS && !isTintedGlass

    /**
     * Whether backdrop-sampling glass shaders (`liquidGlass` / `layerBackdrop`) are active.
     */
    val glassChromeEnabled: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS && glassSupported && !isTintedGlass

    /**
     * Pure Editorial Minimal background (`#FFFFFF` light / `#000000` AMOLED dark).
     */
    val editorialBackground: Color
        get() = if (darkTheme) Color(0xFF000000) else Color(0xFFFFFFFF)

    /**
     * High-contrast primary foreground for Editorial Minimal (`#0A0A0A` light / `#FFFFFF` dark).
     */
    val editorialOnBackground: Color
        get() = if (darkTheme) Color(0xFFFFFFFF) else Color(0xFF0A0A0A)

    /**
     * Secondary editorial metadata text (`#6E6E73` light / `#8E8E93` dark).
     */
    val editorialSecondaryText: Color
        get() = if (darkTheme) Color(0xFF8E8E93) else Color(0xFF6E6E73)

    /**
     * Ultra-thin 0.5.dp divider hairline (`#E5E5EA` light / `#1C1C1E` dark).
     */
    val editorialDivider: Color
        get() = if (darkTheme) Color(0xFF1C1C1E) else Color(0xFFE5E5EA)

    /**
     * Default vibrant editorial red accent (`#FF2424`).
     */
    val editorialAccent: Color
        get() = Color(0xFFFF2424)

    /**
     * Solid bar/menu surface color when blur is bypassed:
     * `#000000` AMOLED in dark mode, `#FFFFFF` in light mode.
     */
    val solidBarSurface: Color
        get() = editorialBackground

    /** Crisp hairline border paired with [solidBarSurface]. */
    val solidBarBorder: Color
        get() = editorialDivider
}

/**
 * Ambient visual configuration provided at the root of SoundChord's Compose tree.
 */
val LocalSoundChordVisualConfig = compositionLocalOf { SoundChordVisualConfig() }
