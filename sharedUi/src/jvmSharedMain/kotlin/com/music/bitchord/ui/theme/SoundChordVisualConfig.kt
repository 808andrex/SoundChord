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
 * Centralized visual & GPU performance configuration provided from the root theme
 * ([LocalSoundChordVisualConfig]).
 */
@Immutable
data class SoundChordVisualConfig(
    val visualTheme: AppVisualTheme = AppVisualTheme.EDITORIAL_MINIMAL,
    val darkTheme: Boolean = false,
    val reduceMotion: Boolean = false,
    val glassSupported: Boolean = false,
) {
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
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS

    /**
     * Whether backdrop-sampling glass shaders (`liquidGlass` / `layerBackdrop`) are active.
     */
    val glassChromeEnabled: Boolean
        get() = visualTheme == AppVisualTheme.LIQUID_GLASS && glassSupported

    /**
     * Solid bar/menu surface color when blur is bypassed:
     * `#000000` AMOLED in dark mode, `#FFFFFF` in light mode.
     */
    val solidBarSurface: Color
        get() = if (darkTheme) Color.Black else Color.White

    /** Crisp hairline border paired with [solidBarSurface]. */
    val solidBarBorder: Color
        get() = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
}

/**
 * Ambient visual configuration provided at the root of SoundChord's Compose tree.
 */
val LocalSoundChordVisualConfig = compositionLocalOf { SoundChordVisualConfig() }
