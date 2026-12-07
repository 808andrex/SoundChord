package com.music.bitchord.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Uniform subtle border width for Apple Music Android-style Tinted ("Tintado") surfaces. */
val TINTED_BORDER_WIDTH = 0.8.dp

/** Standard iOS-style organic corner radii for floating UI containers (Ticket #126). */
val FLOATING_MENU_CORNER = 30.dp
val FLOATING_DIALOG_CORNER = 28.dp
val FLOATING_SHEET_CORNER = 28.dp
val FLOATING_CARD_CORNER = 24.dp
val FLOATING_SECTION_CORNER = 22.dp

/**
 * SoundChord's global visual rendering mode (Ticket #103 / #129).
 *
 * - [EDITORIAL_MINIMAL] (default): zero GPU Haze/blur/glass shader passes; clean solid
 *   surfaces (`#FFFFFF` light / `#000000` AMOLED dark) optimized for low-end devices.
 * - [LIQUID_GLASS]: glass/frosted chrome pipeline, preserving existing glass behavior
 *   until the optical AGSL engine arrives in Ticket #106.
 * - [MELODIC_DARK]: dark editorial `#121214` home presentation inspired by Your Melodic Journey,
 *   with zero GPU Haze/AGSL blur overhead.
 */
enum class AppVisualTheme {
    EDITORIAL_MINIMAL,
    LIQUID_GLASS,
    MELODIC_DARK,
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

    /**
     * Apple Music Android-style clean solid-tinted finish ("Tintado"):
     * zero live blur/haze/refraction, uniform 0.8.dp border, and no intense specular gradient.
     */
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
    /**
     * Tintado is an Apple Music Android-style clean solid-tinted surface with a subtle uniform
     * 0.8.dp border and zero backdrop processing/blur/refraction.
     */
    val isTintedGlass: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS && glassClarity == LiquidGlassClarity.FROSTED

    /** Floating bar, mini-player, and floating card surface under Tintado. */
    val tintedBarSurface: Color
        get() = if (darkTheme) Color(0xFF1F1F23).copy(alpha = 0.95f) else Color(0xFFF2F2F7).copy(alpha = 0.95f)

    /** Uniform subtle border for floating bars and cards under Tintado. */
    val tintedBarBorder: Color
        get() = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    /** Top action capsule and circular button surface under Tintado. */
    val tintedControlSurface: Color
        get() = if (darkTheme) Color(0xFF28282D).copy(alpha = 0.86f) else Color(0xFFE5E5EA).copy(alpha = 0.88f)

    /** Subtle translucent tint for circular buttons resting over colored artwork gradients. */
    val tintedArtworkControlSurface: Color
        get() = if (darkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFE5E5EA).copy(alpha = 0.88f)

    /** Uniform subtle border for top capsules and circular controls under Tintado. */
    val tintedControlBorder: Color
        get() = if (darkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    /** True when the zero-blur Editorial Minimal mode is active. */
    val isEditorialMinimal: Boolean
        get() = visualTheme == AppVisualTheme.EDITORIAL_MINIMAL

    /** True only when Liquid Glass is selected. */
    val isLiquidGlass: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS

    /** True only when Melodic Dark is selected. */
    val isMelodicDark: Boolean
        get() = visualTheme == AppVisualTheme.MELODIC_DARK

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
