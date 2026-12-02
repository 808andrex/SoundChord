package com.music.bitchord.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Android Liquid Glass disc surface provider for the floating circular lyrics
 * controls (globe/provider selector, romanize, translate). Provided by `:app`
 * (`PlayerSheetContainer`) strictly when `AppVisualTheme.LIQUID_GLASS` is active;
 * returns `null` under `EDITORIAL_MINIMAL`, when glass is unsupported, or on desktop.
 */
val LocalLyricsGlassDisc = staticCompositionLocalOf<
    (@Composable (Boolean) -> Modifier?)?
> { null }

/**
 * Android Liquid Glass backdrop recorder for the lyrics list so the floating
 * circular sibling controls refract the live scrolling lyrics behind their rim.
 * Returns the modifier unchanged when `AppVisualTheme.LIQUID_GLASS` is off.
 */
val LocalLyricsGlassSource = staticCompositionLocalOf<
    (@Composable (Modifier) -> Modifier)?
> { null }
