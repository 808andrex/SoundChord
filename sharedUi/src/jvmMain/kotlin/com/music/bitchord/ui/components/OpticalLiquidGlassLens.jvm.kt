package com.music.bitchord.ui.components

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection

@Composable
internal actual fun Modifier.platformOpticalConvexLensEffect(
    shape: CornerBasedShape,
    layoutDirection: LayoutDirection,
    refractionDepthPx: Float,
    refractionStrengthPx: Float,
    chromaticAberration: Float,
    specularIntensity: Float,
    liftProgress: Float,
): Modifier = this
