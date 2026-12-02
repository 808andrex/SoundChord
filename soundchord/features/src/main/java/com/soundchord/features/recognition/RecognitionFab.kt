package com.soundchord.features.recognition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.components.OpticalLensPreset
import com.music.bitchord.ui.components.opticalLiquidGlassLens
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import com.soundchord.features.R

@Composable
fun RecognitionFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Optional backdrop-backed optical glass modifier provided by `:app` under
     * [AppVisualTheme.LIQUID_GLASS] so the circular button refracts live album
     * artwork behind it. When omitted in `LIQUID_GLASS`, falls back cleanly to
     * [opticalLiquidGlassLens] with [OpticalLensPreset.PLAYER_CONTROL].
     */
    glassSurfaceModifier: Modifier? = null,
) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier,
    ) {
        if (isLiquidGlass) {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed && !visualConfig.reduceMotion) 1.07f else 1f,
                animationSpec = if (visualConfig.reduceMotion) {
                    snap()
                } else {
                    spring(dampingRatio = 0.62f, stiffness = 420f)
                },
                label = "recognitionFabElasticScale",
            )
            val iconTint = if (lightTheme) Color.Black else Color.White

            val surfaceModifier = if (glassSurfaceModifier != null) {
                Modifier
                    .size(47.dp)
                    .then(glassSurfaceModifier)
                    .clip(CircleShape)
            } else {
                Modifier
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .size(47.dp)
                    .clip(CircleShape)
                    .opticalLiquidGlassLens(
                        shape = CircleShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        isLifted = pressed,
                        castLiftedShadow = true,
                    )
            }

            Box(
                modifier = surfaceModifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.recognition_open),
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            val fabSurface = if (lightTheme) {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
            } else {
                null
            }
            val fabBorder = if (lightTheme) {
                Color.Black.copy(alpha = 0.08f)
            } else {
                Color.White.copy(alpha = 0.20f)
            }
            Box(
                modifier = Modifier
                    .size(47.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .then(
                        if (fabSurface != null) Modifier.background(fabSurface)
                        else Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xE62B2D31),
                                    Color(0xCC17181B),
                                    Color(0xD9222428),
                                ),
                            ),
                        ),
                    )
                    .border(BorderStroke(1.dp, fabBorder), CircleShape),
            ) {
                FloatingActionButton(
                    onClick = onClick,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                    ),
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = stringResource(R.string.recognition_open))
                }
            }
        }
    }
}
